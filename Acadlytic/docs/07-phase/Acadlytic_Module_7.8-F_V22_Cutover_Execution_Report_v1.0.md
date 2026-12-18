# Acadlytic — Stage 7.8-F V22 Persistent Database Cutover Execution Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Authorization:** OWNER APPROVED — ACTUAL LOCAL DEVELOPMENT CUTOVER  
**Verdict:** **V22 PERSISTENT LOCAL DEVELOPMENT CUTOVER COMPLETE — READY FOR PHASE 07 DEVELOPMENT CLOSURE**

---

## 1. Preflight & Writer-Quiescence Evidence (`127.0.0.1:3306/acadlytic`)
- **Persistent Server Identity:** MySQL `8.4.0`, port `3306`, schema `acadlytic`, datadir `C:\ProgramData\MySQL\MySQL Server 8.4\Data\`.
- **Writer Quiescence:** Ports `8080` and `5173` were free; `SHOW FULL PROCESSLIST` showed only the read-only preflight query connection.
- **Pre-Cutover Baseline:** `44` base tables, `17` successful Flyway migrations (`V1`–`V17`, `0` failed), `0` partial `V18`–`V22` tables.

## 2. Final Backup Identity, Checksum & Isolated Restore Validation
- **Final Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v22_20261218_1803.sql`
- **Size & Timestamp:** `538,714` bytes (`-- Dump completed on 2026-12-18 18:00:58`)
- **SHA-256 Checksum:** `733f88b4a24430bc42ce2ac398060daa7db87b6a3963bbc3e38cd7a67a1aa0af`
- **Isolated Restore Validation (`127.0.0.1:33372` / `acadlytic_restore`, owner-managed MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-v22-restore\data\`):**
  - Restored via `SOURCE C:/Users/91846/Documents/dumps/acadlytic_pre_v22_20261218_1803.sql;` (exit code `0`).
  - Verified `44` base tables, `17` successful Flyway migrations (`0` failed), and 100% SHA-256 data fingerprint match across `colleges`, `courses`, `curricula`, `students`, `student_enrollments`, and `subjects`.

## 3. Exact Migration Execution & Outcome
- **Command:** `set FLYWAY_TARGET=22&& set SERVER_PORT=18082&& set APP_SCHEDULING_ENABLED=false&& mvn -B spring-boot:run` (executed against `127.0.0.1:3306/acadlytic` with `dev` profile, scheduler disabled).
- **Outcome:** **PASS** — `Started AcadlyticApplication in 26.57 seconds`; Flyway applied `V18`–`V22` cleanly and Hibernate `ddl-auto: validate` passed. Temporary port `18082` process was stopped cleanly before runtime configuration update.

## 4. Pre/Post-Cutover Schema & Data-Integrity Comparison

| Check / Table | Pre-Cutover (V17) | Isolated Restore (V17) | Post-Cutover (V22) | Status |
|---|---|---|---|---|
| Base tables | `44` | `44` | `76` | **PASS** |
| Flyway successful migrations | `17` (`0` failed) | `17` (`0` failed) | `22` (`0` failed) | **PASS** |
| `colleges_fp` (SHA-256) | `7a5a4ca333c500152d93e9dac5dc9c5d23e73d2514f9a14216cbfb02c7b5b4bd` | Exact match | Exact match | **PASS** |
| `courses_fp` (SHA-256) | `7f9e0d90ba987d9f1797ab56871c9c16dc84b03233b30921fc6ac9adfa82d1d6` | Exact match | Exact match | **PASS** |
| `curricula_fp` (SHA-256) | `c2bd637882668edde44184634c1a9f60e3c81b05d9788a50c4e1b00f234c90b8` | Exact match | Exact match | **PASS** |
| `students_fp` (SHA-256) | `e566d6834be6fde648f6405fe8e0d7fff459b2a5eddf6d7915efdfcb518b6238` | Exact match | Exact match | **PASS** |
| `enrollments_fp` (SHA-256) | `869675e192097d077d04a145ef5cad95fda502f93795e25ed3938bd13bf7c03e` | Exact match | Exact match | **PASS** |
| `subjects_fp` (SHA-256) | `255ca52ed3a43356149a4791ce9c6774f25ebdc95e2d22412b977e7926990725` | Exact match | Exact match | **PASS** |
| All 32 `result_*` tables (`V18`–`V22`) | N/A | N/A | `0` rows across all 32 tables | **PASS** |

## 5. `CUT-07-01`–`05` Verification Matrix

| ID | Safeguard | Evidence | Outcome |
|---|---|---|---|
| `CUT-07-01` | Pre-cutover quiescence, verified backup & isolated restore validation | `SHOW FULL PROCESSLIST`, `acadlytic_pre_v22_20261218_1803.sql` (`733f88...`), restored `44` tables & matching fingerprints on `127.0.0.1:33372` | **PASS** |
| `CUT-07-02` | Additive Flyway `V18`–`V22` execution without `clean`/`repair`/`baseline` | Spring Boot Flyway applied `V18`–`V22` (`22` ok, `0` failed), Hibernate `validate` passed | **PASS** |
| `CUT-07-03` | Exact preservation of `V1`–`V17` academic/student/leading-zero records | All 6 SHA-256 record fingerprints 100% identical pre/post-cutover; `0` unexpected `result_*` rows | **PASS** |
| `CUT-07-04` | Authorized local dev runtime configuration & retention cleanup disabled | `application.yml` (`FLYWAY_TARGET: 22`); `application-dev.yml` Phase 07 feature gates `true`, `retention-cleanup.enabled: false` | **PASS** |
| `CUT-07-05` | Post-cutover runtime health, auth boundary & frontend proxy smoke checks | `8080/api/v1/health` `200 UP`, protected Phase 06/07 routes `401 AUTH_UNAUTHENTICATED`, `5173` Vite proxy `200 UP` | **PASS** |

## 6. Actual Configuration Changes & Feature Gate States
- [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml): Updated `spring.flyway.target` from `${FLYWAY_TARGET:17}` to `${FLYWAY_TARGET:22}`.
- [application-dev.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application-dev.yml): Enabled Phase 07 local `dev` feature gates (`app.results.references.enabled`, `app.results.policies.enabled`, `app.results.governance.enabled`, `app.results.staging.enabled`, `app.results.import.enabled`, `app.results.manual.enabled` defaulting to `true` in `dev`) and explicitly set `app.results.staging.retention-cleanup.enabled: false`.

## 7. Smoke Verification Results
- `GET http://localhost:8080/api/v1/health` → `HTTP/1.1 200` (`"status":"UP"`, `"database":"CONNECTED"`, `"environment":"dev"`) — **PASS**
- `GET http://localhost:8080/api/v1/college/results/setup-readiness` (unauthenticated) → `HTTP/1.1 401` (`"errorCode":"AUTH_UNAUTHENTICATED"`) — **PASS** (Result controller active & auth-protected)
- `GET http://localhost:8080/api/v1/college/academic-years` (unauthenticated) → `HTTP/1.1 401` (`"errorCode":"AUTH_UNAUTHENTICATED"`) — **PASS**
- `GET http://localhost:5173/api/v1/health` → `200` (`"status":"UP"`, `"database":"CONNECTED"`) — **PASS** (Vite proxy verified)
- `GET http://localhost:5173/` → **PASS** (Frontend dev server active)
- Authenticated seeded-user reads & live browser E2E: **NOT_EXECUTED** (no synthetic data created on persistent DB; Owner manual browser acceptance deferred until Phase 09 completion).

## 8. Final Process States
- **Persistent MySQL (`127.0.0.1:3306/acadlytic`):** Running at **Flyway V22** (`76` base tables).
- **Disposable MySQL (`127.0.0.1:33372`):** Left running for owner-managed shutdown per instruction.
- **Local Dev Backend (`http://localhost:8080`):** Running (`task-941`, `dev` profile, `FLYWAY_TARGET=22`, Phase 07 feature gates enabled, retention cleanup disabled).
- **Local Dev Frontend (`http://localhost:5173`):** Running (`task-942`, Vite dev server proxying `/api/v1` to `localhost:8080`).

## 9. Remaining Limitations & Stage 7.8-G Readiness
- **Preserved Limitations:** `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` actual university export evidence, SPPU conversion contradiction blocker, `IG-07-01`–`10`, and Owner manual browser acceptance deferred until Phase 09 completion.
- **Stage 7.8-G Readiness:** Persistent local development database and runtime are operational at **V22** (`76` base tables). Ready for **Stage 7.8-G Phase 07 Development Closure**.
