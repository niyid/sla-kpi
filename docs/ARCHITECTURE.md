# Architecture

```
┌────────────── Android app ───────────────┐         ┌──────────── Server ─────────────┐
│ Compose UI → ViewModels → Repositories    │  HTTPS  │ Spring Boot REST (stateless JWT) │
│        │                    │             │ ◄─────► │  Auth · Sync · Field · Catalog    │
│   Room (source of truth)  Outbox          │  JSON   │  PostgreSQL (Flyway)             │
│        ▲                    │             │         │                                   │
│   SyncWorker (WorkManager) ─┘             │         └─────────────────────────────────┘
│            └────────── :core (pure Kotlin, shared with server) ─────────────┘
└───────────────────────────────────────────┘
```

## `core` (verified: 61 tests)
`KpiEvaluator` (headroom-based PASS/WARN/FAIL), `ScheduleWindow` (overnight windows, all-day, weekday sets),
`ComplianceCalculator` (compliance, coverage vs expected inspections, volume-weighted roll-up, RAG, trends),
`DashboardCalculator`, `InspectionTracker` (due/closing/missed/done), `Geo` + `SiteVerifier`, `MeasurementValidator`,
`IncidentWorkflow` + `IncidentSla`, `SyncPolicy`, `Csv` (formula-injection safe), `Role`/`Permission`.

Key definitions
* **Headroom** = how far inside the limit a value sits (negative = missed). Status: `<0` FAIL, `<warnMargin` WARN, else PASS.
* **Compliance** = (PASS+WARN)/measurements. **Coverage** = inspected days / expected days (window closed, per spec).
  **Score** = compliance × coverage, so a missed inspection counts against the service level. RAG compares the score to the SLA's
  target (default 95%), amber within 10 points.
* Voided measurements never count. Empty weekday set = every day.

## Offline-first and sync
* Room is the UI's only source of truth; screens never wait for the network.
* Every user action (measure, comment, void, incident, status change) is written **with an outbox row in one transaction**.
* `SyncWorker` (network-constrained, plus 15-min periodic) pushes FIFO then pulls. Push stops at the first transient failure so a
  comment can't overtake its measurement. Outcomes: 2xx/409 → delete from outbox; 401 → stop, ask to sign in; 4xx → mark FAILED and
  surface on the Sync screen (Retry / Discard); network/5xx/429 → exponential backoff (30 s … 1 h), parked as FAILED after 8 attempts.
* Ids for measurements/incidents/comments are client UUIDs → retries are idempotent (server answers 409 with the stored record).
* Pull: `GET /sync/changes?since=cursor`, cursor = server-side strictly increasing `seq` maintained by DB trigger, paged
  (`hasMore`), at-least-once with a small overlap. Pull never overwrites a record that still has a queued local action.
* Measurements are immutable once recorded. Corrections are *void + new record*; voids are audited.
* The server **recomputes** status, on-site flag and window flag; client verdicts are advisory.

## Security
JWT access (15 min) + single-use rotating refresh tokens stored hashed; reuse of a rotated token revokes all sessions.
BCrypt(12), constant-time-ish login, lockout after 5 failures. Role permissions in `core.Role`, enforced on the server.
MEMBER users are scoped to one client in every query (404 rather than 403 to avoid revealing existence). Attachments require a
token; JPEG/PNG magic bytes verified. Android: tokens in EncryptedSharedPreferences, no cloud backup, release builds HTTPS-only,
`FLAG_SECURE`, optional biometric/screen-lock with timeout, local wipe on sign-out/user change, never destructive DB migration.

## Status: what is verified and what is not
**Verified here:** `core` compiles and passes 61 tests (and the harness was mutation-tested); `contract` type-checks;
`api/openapi.yaml` passes spec validation; `V1__schema.sql` applies on PostgreSQL 16, its triggers and constraints were exercised;
the server's sync, scoping, lockout and write-path SQL were run against that database as prepared statements.

**Not verified (no Android SDK / Maven access in the authoring environment):** the `app` and `server` Kotlin sources were checked for
syntax and structure only; they have **not been compiled**. Expect a first-build round of small fixes (imports, API drift in newer
library versions, a Hilt/Room annotation here or there). The Gradle build files are likewise untested.
No UI was rendered or run on a device or emulator.

## Not done / next
* Push notifications (FCM): alerts today are local (reminders, incident SLA breaches evaluated after each sync).
* Catalog administration is online-only (by design; the server validates).
* User management and LDAP/SSO; legacy-data import (needs your DB schema).
* Photo storage is a `bytea` column, fine for tens of thousands of images; move to object storage beyond that.
* Add instrumented tests (Room migrations, sync against MockWebServer) and server integration tests (Testcontainers).
