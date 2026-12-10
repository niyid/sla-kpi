#!/usr/bin/env bash
# Builds core, server and app, and captures everything into one log file.
# Usage: bash build-sla-kpi.sh [project-dir]

cd "${1:-$HOME/git/sla-kpi}" || exit 1
[ -x ./gradlew ] || { echo "gradlew not found in $PWD"; exit 1; }

LOG="$PWD/../sla-kpi-build.log"
TMP=$(mktemp -d)
SUMMARY="$TMP/summary"
failed=0
: > "$LOG"

run() {
    local name=$1; shift
    echo "===== $name: ./gradlew $* =====" | tee -a "$LOG"
    ./gradlew "$@" 2>&1 | tee "$TMP/$name.log" | tee -a "$LOG"
    local status=${PIPESTATUS[0]}
    if [ "$status" -eq 0 ]; then
        echo "$name: OK" >> "$SUMMARY"
    else
        failed=1
        echo "$name: FAILED (exit $status)" >> "$SUMMARY"
        {
            echo "--- $name errors ---"
            grep '^e:' "$TMP/$name.log" | head -60
            sed -n '/What went wrong/,/\* Try:/p' "$TMP/$name.log" | head -40
        } >> "$TMP/errors"
    fi
}

run core   :core:test
run server :server:compileKotlin --continue
run app    :app:assembleDebug --continue

{
    echo
    echo "===== SUMMARY ====="
    cat "$SUMMARY"
    [ -f "$TMP/errors" ] && cat "$TMP/errors"
} | tee -a "$LOG"

rm -rf "$TMP"
echo
echo "Full log: $(realpath "$LOG")"
exit $failed
