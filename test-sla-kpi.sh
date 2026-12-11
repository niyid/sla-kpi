#!/usr/bin/env bash
# End-to-end smoke test: starts the server against a THROWAWAY PostgreSQL database, exercises auth, catalog
# writes and sync over HTTP, then tears everything down. Optionally installs the debug APK on a device/emulator.
# Usage: ./test-sla-kpi.sh            # server smoke test
#        ./test-sla-kpi.sh --install  # ...then adb install + launch the app
#        PORT=8099 ./test-sla-kpi.sh  # use another port if 8080 is taken (the server is started with SERVER_PORT=$PORT)
# Needs: PostgreSQL running locally, sudo access to the postgres user, curl, python3.
#
# Safety: nothing is stopped or dropped unless this script started/created it. If a check fails before that
# (psql missing, port busy) it exits without touching other processes or databases and without asking for sudo.
set -u
cd "$(dirname "$0")"
LOG=~/git/sla-kpi-test.log
PORT="${PORT:-8080}"; BASE="http://localhost:$PORT"
TRIES="${TRIES:-120}"            # health polls, 2 s apart (120 = 4 minutes)
DB=slakpi_smoke; DBU=slakpi_smoke; DBPW="smoke-$(openssl rand -hex 8)"
ADMIN_PW="smoke-admin-$(openssl rand -hex 4)"
PASS=0; FAIL=0; SRV_PID=""; DB_TOUCHED=0
: > "$LOG"

ok()   { echo "  PASS  $1" | tee -a "$LOG"; PASS=$((PASS+1)); }
bad()  { echo "  FAIL  $1  ($2)" | tee -a "$LOG"; FAIL=$((FAIL+1)); }
jget() { python3 -c 'import sys,json; d=json.load(sys.stdin)
for k in sys.argv[1].split("."): d=d[k]
print(d)' "$1" 2>/dev/null; }
code() { curl -s -o /tmp/smoke.body -w '%{http_code}' "$@"; }

cleanup() {
  if [ -n "$SRV_PID" ]; then
    # the server runs in its own process group (setsid below): stop that whole group, and nothing else
    kill -- "-$SRV_PID" 2>/dev/null
    sleep 2
    kill -9 -- "-$SRV_PID" 2>/dev/null
  fi
  if [ "$DB_TOUCHED" -eq 1 ]; then
    sudo -u postgres psql -qc "DROP DATABASE IF EXISTS $DB" -c "DROP ROLE IF EXISTS $DBU" >>"$LOG" 2>&1
  fi
}

# --- checks that must not trigger any cleanup -----------------------------------------------------------------
command -v psql >/dev/null || { echo "psql not found: sudo apt install postgresql"; exit 2; }
if ss -ltn 2>/dev/null | grep -q ":$PORT "; then
  echo "Port $PORT is already in use by another program (nothing was stopped or changed)."
  echo "See what it is:  ss -ltnp | grep ':$PORT '    Or use another port:  PORT=8099 $0"
  exit 2
fi
trap cleanup EXIT

echo "== database ==" | tee -a "$LOG"
DB_TOUCHED=1
sudo -u postgres psql -qc "DROP DATABASE IF EXISTS $DB" -c "DROP ROLE IF EXISTS $DBU" \
  -c "CREATE ROLE $DBU LOGIN PASSWORD '$DBPW'" -c "CREATE DATABASE $DB OWNER $DBU" >>"$LOG" 2>&1 \
  && ok "throwaway database created" || { bad "database setup" "see $LOG"; exit 1; }

echo "== server ==" | tee -a "$LOG"
export SLAKPI_DB_URL="jdbc:postgresql://localhost:5432/$DB" SLAKPI_DB_USER="$DBU" SLAKPI_DB_PASSWORD="$DBPW"
export SLAKPI_JWT_SECRET="$(openssl rand -base64 48)" SLAKPI_BOOTSTRAP_ADMIN_PASSWORD="$ADMIN_PW"
export SERVER_PORT="$PORT"
setsid ./gradlew :server:bootRun >>"$LOG" 2>&1 &
SRV_PID=$!
for i in $(seq 1 "$TRIES"); do
  [ "$(code $BASE/actuator/health)" = "200" ] && break
  kill -0 "$SRV_PID" 2>/dev/null || { bad "server start" "process exited; see $LOG"; exit 1; }
  sleep 2
done
grep -q '"status":"UP"' /tmp/smoke.body && ok "health UP (Flyway migrations applied)" || { bad "health" "server did not come up in $((TRIES*2)) s"; exit 1; }

echo "== auth ==" | tee -a "$LOG"
[ "$(code $BASE/api/v1/sync/changes)" = "401" ] && ok "unauthenticated request rejected (401)" || bad "unauthenticated" "$(cat /tmp/smoke.body)"
C=$(code -X POST $BASE/api/v1/auth/login -H 'Content-Type: application/json' -d '{"username":"admin","password":"wrong-password"}')
[ "$C" = "401" ] && ok "bad password rejected (401)" || bad "bad password" "got $C"
C=$(code -X POST $BASE/api/v1/auth/login -H 'Content-Type: application/json' -d "{\"username\":\"admin\",\"password\":\"$ADMIN_PW\",\"deviceId\":\"smoke\"}")
if [ "$C" = "200" ]; then
  TOK=$(jget accessToken </tmp/smoke.body); REF=$(jget refreshToken </tmp/smoke.body)
  [ "$(jget user.role </tmp/smoke.body)" = "ADMIN" ] && ok "admin login, role ADMIN" || bad "admin role" "$(cat /tmp/smoke.body)"
else bad "admin login" "got $C: $(cat /tmp/smoke.body)"; exit 1; fi
AUTH=(-H "Authorization: Bearer $TOK" -H 'Content-Type: application/json')

C=$(code -X POST $BASE/api/v1/auth/refresh -H 'Content-Type: application/json' -d "{\"refreshToken\":\"$REF\"}")
[ "$C" = "200" ] && ok "refresh token rotates" || bad "refresh" "got $C"
C=$(code -X POST $BASE/api/v1/auth/refresh -H 'Content-Type: application/json' -d "{\"refreshToken\":\"$REF\"}")
[ "$C" != "200" ] && ok "old refresh token rejected after use (got $C)" || bad "refresh reuse" "old token still accepted"

echo "== catalog + sync ==" | tee -a "$LOG"
C=$(code -X POST $BASE/api/v1/catalog/clients "${AUTH[@]}" -d '{"clientName":"Smoke Client"}')
[ "$C" = "200" ] && CID=$(jget id </tmp/smoke.body) && ok "create client (id $CID)" || { bad "create client" "got $C: $(cat /tmp/smoke.body)"; exit 1; }
C=$(code -X POST $BASE/api/v1/catalog/sites "${AUTH[@]}" -d "{\"clientId\":$CID,\"siteName\":\"Smoke Site\",\"lat\":6.2,\"lon\":6.7,\"geofenceRadiusM\":200}")
[ "$C" = "200" ] && SID=$(jget id </tmp/smoke.body) && ok "create site (id $SID)" || { bad "create site" "got $C: $(cat /tmp/smoke.body)"; exit 1; }
C=$(code -X POST $BASE/api/v1/catalog/sites "${AUTH[@]}" -d "{\"clientId\":$CID,\"siteName\":\"Bad Site\",\"lat\":999,\"lon\":6.7}")
[ "$C" = "422" ] && ok "invalid latitude rejected (422)" || bad "lat validation" "got $C"
C=$(code -X POST $BASE/api/v1/catalog/slas "${AUTH[@]}" -d "{\"siteId\":$SID,\"documentName\":\"Smoke SLA\",\"compliancePctTarget\":95}")
[ "$C" = "200" ] && ok "create SLA" || bad "create SLA" "got $C: $(cat /tmp/smoke.body)"

C=$(code "${AUTH[@]}" "$BASE/api/v1/sync/changes?since=0")
if [ "$C" = "200" ] && grep -q "Smoke Site" /tmp/smoke.body && grep -q "Smoke SLA" /tmp/smoke.body; then ok "sync/changes returns the new site and SLA"; else bad "sync" "got $C"; fi

echo "== summary ==" | tee -a "$LOG"
echo "passed: $PASS   failed: $FAIL   (full log: $LOG)" | tee -a "$LOG"

if [ "${1:-}" = "--install" ]; then
  APK=app/build/outputs/apk/debug/app-debug.apk
  if ! command -v adb >/dev/null || [ -z "$(adb devices | sed 1d | grep -w device)" ]; then
    echo "No adb device/emulator connected; skipping install."
  elif [ ! -f "$APK" ]; then echo "$APK missing; run ./gradlew :app:assembleDebug first."
  else
    adb install -r "$APK" && adb shell monkey -p com.vasworks.slakpi.debug -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 \
      && echo "Installed and launched. Emulator server URL: http://10.0.2.2:$PORT/ (start the server separately to sign in)."
  fi
fi
[ "$FAIL" -eq 0 ]
