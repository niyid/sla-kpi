# Analysis of the legacy project

## What it was
A Struts 2 / JSP / Spring / JPA field-inspection app, split into `sla-kpi-web`, a near-duplicate `sla-kpi-web-mobile`,
`sla-kpi-domain` (services, JPA) and `sla-kpi-common` (entities). Workflow: an inspector arrives at a site (GPS match within a fixed
200 m, or by location code), records a KPI measurement with notes, a 0–100 slider, a photo and a signature; reports incidents;
supervisors add comments. Roles: ADMIN, SUPERVISOR, OPERATOR, MEMBER. Domain model: Client → Site → SiteLocation → SiteLocationSpec
(schedule window + active weekdays) → KPI, plus SLA documents with revision history, critical success factors and FM categories.

It depends on an external `vasworks-common` library (users, DAO base, countries) that is not in the repository, so it cannot be built
or run from this repo alone, and it exposes no API, only server-rendered pages with a session cookie.

## Defects and gaps found (all addressed in the new design unless noted)
| # | Finding | Impact | Resolution |
|---|---|---|---|
| 1 | `saveMeasurement` never sets the **KPI**, **photo** or **signature**, though the form collects them | Measurements are not tied to any KPI; evidence silently discarded | KPI is mandatory; photo & signature stored and served |
| 2 | Seven service methods are `TODO` stubs returning `null`/empty (`saveSla`, `saveSlaRevision`, `saveLocationSpec`, `saveCsf`, `saveFmCategory`, `saveKpi`, `listMeasurement`) | The entire SLA/KPI configuration layer did not exist; callers risk NPEs | Implemented (`CatalogController`, SLA revisions) |
| 3 | **No KPI maths anywhere**: no target, no pass/fail, no compliance %, no coverage | An "SLA KPI" tool that cannot say whether an SLA is met | `core` engine: targets (≥, ≤, =±tol, range), PASS/WARN/FAIL, compliance, coverage, RAG, trends |
| 4 | Offline JavaScript removes queued items from `localStorage` **before** confirming the upload | Data loss on any failed send | Transactional outbox in Room, deleted only after server ack; idempotent by client UUID |
| 5 | `/download/**` is `permitAll`; photos and signatures are fetched from it | Evidence images and signatures publicly reachable | `/attachments/{id}` requires a token and is scoped to the caller's client |
| 6 | Credentials (database, LDAP, and a mail account password) are committed in `application.properties` | Anyone with repo access has them; they remain in git history | **Not changed by me. Rotate them now and purge history.** Server reads all secrets from the environment |
| 7 | Signature check rejects exactly 2 strokes (`>2 || (1 stroke && >20 pts)`) | Valid signatures refused | `≥2 strokes` accepted; tested |
| 8 | Site matching radius hard-coded at 200 m, no accuracy check | GPS drift gives false on/off-site | Per-site geofence, GPS-accuracy-aware verification (Within/Outside/LowAccuracy), tested |
| 9 | Compiled `build/` classes and Eclipse metadata committed; daily `refresh.txt` commits | Noise, stale artifacts | `.gitignore` added; legacy projects left untouched |
| 10 | `web` and `web-mobile` are near copies | Double maintenance | Single Android client |

## Things I could not determine
* The shape of the production database (Hibernate-generated). A legacy-data import script needs a schema dump; the mapping is
  straightforward (entities → tables in `V1__schema.sql`) and I'm happy to write it once I can see the real tables.
* Which parts of `vasworks-common` (user management, LDAP login) you want to keep. The new server has its own `users` table with
  BCrypt, account lockout and rotating refresh tokens; swap `AuthController` for LDAP/SSO if you need it.
