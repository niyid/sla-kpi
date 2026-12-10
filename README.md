# SLA KPI

Field-inspection and service-level-compliance platform for facilities management.
Inspectors visit a site, record KPI measurements (with photo, signature and GPS proof), and log incidents; supervisors review,
comment and void; clients see compliance. This repository now contains an **Android (Kotlin) app**, a **REST API server**,
and the original Struts/JSP web app (kept for reference, no longer part of the build).

| Module | What it is |
|---|---|
| `app/` | Android app: Kotlin, Jetpack Compose, Hilt, Room (offline-first), WorkManager, Retrofit |
| `server/` | Spring Boot (Kotlin) REST API + PostgreSQL schema (Flyway) replacing the Struts layer |
| `core/` | Pure-Kotlin engine shared by app and server: KPI evaluation, schedules, compliance/RAG, geo, validation, sync policy, CSV |
| `contract/` | The wire DTOs shared by app and server (one definition, so they cannot drift) |
| `api/openapi.yaml` | The HTTP contract (validated) |
| `sla-kpi*` | Legacy Eclipse/Struts projects. Not built. See `docs/ANALYSIS.md` |

## Run it

**Android app, no server needed:** open the repo in Android Studio → run `app` → tap **Operator / Supervisor / Admin** under
"No server yet?". It loads demo data (3 sites around Asaba, 3 weeks of history) stored only on the device.

**With the server:**
```bash
createdb slakpi
export SLAKPI_DB_PASSWORD=...  SLAKPI_JWT_SECRET="$(openssl rand -base64 48)"
export SLAKPI_BOOTSTRAP_ADMIN_PASSWORD='at-least-12-chars'      # first run only, creates user "admin"
gradle :server:bootRun
```
In the app's sign-in screen use `http://10.0.2.2:8080/` from the emulator (debug builds allow cleartext to that host only).
Put the server behind HTTPS for anything real; release builds refuse plain HTTP.

**First-time setup notes**
* Run `gradle wrapper --gradle-version 8.10.2` once (the wrapper jar can't be generated offline), or let Android Studio do it.
* Dependency versions in `gradle/libs.versions.toml` were current when written. Bump to latest stable on first open.
* Maps: put `MAPS_API_KEY` in `local.properties` (see `local.properties.example`). Optional.
* Tests: `gradle :core:test` (61 tests).

## Documentation
* `docs/ANALYSIS.md` – what the legacy project did, and the defects found in it
* `docs/ARCHITECTURE.md` – design, sync protocol, security model, what is and isn't done
