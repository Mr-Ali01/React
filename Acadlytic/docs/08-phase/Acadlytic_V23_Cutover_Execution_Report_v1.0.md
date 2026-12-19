# Acadlytic — V23 Persistent Local Development Database Cutover Execution Report v1.0

**Phase:** 08 — Result Validation & Correction  
**Repository:** `C:\React\Acadlytic`  
**Source Baseline:** MySQL `8.4.0`, `127.0.0.1:3306/acadlytic`, Flyway `V22`, `76` base tables  
**Target Baseline:** Flyway `V23`, `83` base tables, `23` successful migrations  
**Completion Verdict:** **V23 LOCAL DEVELOPMENT CUTOVER COMPLETE — READY FOR SEPARATELY AUTHORIZED PHASE 08 DEVELOPMENT CLOSURE**  

---

## 1. `CUT-08-01–05` Dispositions

| Safeguard | Scope | Disposition | Verification Evidence |
|---|---|---|---|
| **CUT-08-01** | Persistent V22 preflight & individual `V1`–`V22` checksum verification | **PASS** | Verified `8.4.0`, `3306`, `C:\ProgramData\MySQL\MySQL Server 8.4\Data\`, `76` base tables, `22` successful migrations (`0` failed), and 100% checksum match for `V1`–`V22` against isolated `acadlytic_88_2goe0bytp0`. `OBS-88-02` V22 compatibility resolved via `app.results.validation.enabled=false` (`SharedDatasetStage2AndPhase08ClosureIntegrationTest#rev8708FeatureDisabledByDefaultPreventsV22MissingTableErrors`). |
| **CUT-08-02** | Writer quiescence, fresh final backup & isolated restore validation | **PASS** | `SHOW FULL PROCESSLIST` confirmed `0` active application writers. Created `C:\Users\91846\Documents\dumps\acadlytic_pre_v23_final_20261219_0727.sql` (`611,177` bytes, SHA-256 `3c67d4cfa9aff1fefeb83e5940ce8f8cf72e0b25931f55eefe3691f97c12e59a`) and restored into `127.0.0.1:33371/acadlytic_v22_restore_check` (`76` tables, `22` Flyway rows). |
| **CUT-08-03** | Pre-cutover data & relationship integrity comparison | **PASS** | Exact count and SHA-256 fingerprint match across all `14` checked business/result tables between `127.0.0.1:3306/acadlytic` and `127.0.0.1:33371/acadlytic_v22_restore_check`. |
| **CUT-08-04** | Authorized `V23` migration (`FLYWAY_TARGET=23`), Hibernate validation & post-cutover integrity | **PASS** | Applied `V23__result_validation_foundation.sql` (`0.484s`), Hibernate `ddl-auto=validate` passed (`Started AcadlyticApplication in 11.602 seconds`), `83` base tables, `23` successful migrations (`0` failed), `7` new V23 tables, `V1`–`V22` checksums unchanged, all `14` business fingerprints identical, `0` unexpected Phase 08 rows. |
| **CUT-08-05** | Local runtime activation & read-only smoke verification | **PASS (with `CUT-OBS-01` preserved)** | Activated `app.results.validation.enabled=true` (`auto-worker.enabled=false`, `retention-cleanup.enabled=false`) in `application-dev.yml`. Backend (`8080`) and frontend (`5173`) started cleanly; `/actuator/health` `200 UP`, `/` `200`, proxy & API `401` boundaries verified. Authenticated functional smoke checks remain `NOT_EXECUTED` (no plaintext credentials stored; zero synthetic writes). |

---

## 2. Final Backup & Isolated Restore Validation Evidence

- **Final Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v23_final_20261219_0727.sql`
- **Timestamp:** `2026-12-19 07:26 AM` (local)
- **Size:** `611,177` bytes
- **SHA-256:** `3c67d4cfa9aff1fefeb83e5940ce8f8cf72e0b25931f55eefe3691f97c12e59a`
- **Dump Command (credentials omitted):** `mysqldump --host=127.0.0.1 --port=3306 --user=<local-db-user> --no-tablespaces --single-transaction --routines --triggers --events acadlytic --result-file=C:\Users\91846\Documents\dumps\acadlytic_pre_v23_final_20261219_0727.sql` (exit code `0`).
- **Isolated Restore Target:** `127.0.0.1:33371/acadlytic_v22_restore_check` (MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`) -> `76` base tables, `22` successful migrations, exit code `0`.

---

## 3. Individual `V1`–`V23` Checksum & Schema Verification

- `installed_rank` `1`..`22` (`V1`..`V22`) checksums on `127.0.0.1:3306/acadlytic` verified unchanged before and after migration (`-683798424`, `-1294933548`, `-1282294422`, `1612136185`, `-1766672401`, `-1501462205`, `-1391012821`, `1593109696`, `-2047305035`, `-2137551122`, `934156028`, `857720661`, `-724201971`, `2079933386`, `654665506`, `291063656`, `678025918`, `-684405562`, `-2015290105`, `-1631955670`, `-195491117`, `-2131268909`, all `success=1`).
- `installed_rank` `23` (`V23 - result validation foundation`, checksum `-964311926`, `success=1`).
- **Migration Command Executed (`task-2327`):** `FLYWAY_TARGET=23`, `SPRING_PROFILES_ACTIVE=dev`, `SPRING_MAIN_WEB_APPLICATION_TYPE=none`, `SPRING_FLYWAY_TARGET=23`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`, `APP_RESULTS_VALIDATION_ENABLED=false`, `APP_RESULTS_VALIDATION_AUTO_WORKER_ENABLED=false`, `APP_RESULTS_STAGING_RETENTION_CLEANUP_ENABLED=false` via `mvn -B spring-boot:run`.
- **New V23 Tables Verified (`7`):** `result_correction_entry`, `result_correction_revision`, `result_partition_readiness`, `result_validation_issue`, `result_validation_outbox`, `result_validation_run`, `result_warning_acknowledgment` (`83` total base tables).

---

## 4. Pre/Post-Migration Business-Data Fingerprint Comparison

| Table | Restored V22 (`33371`) | Pre-Cutover V22 (`3306`) | Post-Cutover V23 (`3306`) | Match |
|---|---:|---:|---:|---|
| `colleges` | `10` (`df7ccd...`) | `10` (`df7ccd...`) | `10` (`df7ccd...`) | **EXACT MATCH** |
| `users` | `12` (`efe1b3...`) | `12` (`efe1b3...`) | `12` (`efe1b3...`) | **EXACT MATCH** |
| `academic_years` | `4` (`b5a858...`) | `4` (`b5a858...`) | `4` (`b5a858...`) | **EXACT MATCH** |
| `courses` | `2` (`e2a1ff...`) | `2` (`e2a1ff...`) | `2` (`e2a1ff...`) | **EXACT MATCH** |
| `curricula` | `2` (`4b2014...`) | `2` (`4b2014...`) | `2` (`4b2014...`) | **EXACT MATCH** |
| `students` | `4` (`eb1651...`) | `4` (`eb1651...`) | `4` (`eb1651...`) | **EXACT MATCH** |
| `student_enrollments` | `4` (`772d73...`) | `4` (`772d73...`) | `4` (`772d73...`) | **EXACT MATCH** |
| `student_subject_allocations` | `32` (`cab844...`) | `32` (`cab844...`) | `32` (`cab844...`) | **EXACT MATCH** |
| `result_policy_version`..`result_mapping_profile` | `0` | `0` | `0` | **EXACT MATCH** |
| `result_validation_outbox` / `result_partition_readiness` | N/A | N/A | `0` / `0` | **CLEAN V23** |

---

## 5. Runtime Configuration Changes & Read-Only Smoke Verification

- **Modified File:** `backend/src/main/resources/application-dev.yml` (`app.results.validation.enabled: ${APP_RESULTS_VALIDATION_ENABLED:true}`, `app.results.validation.auto-worker.enabled: false`; `retention-cleanup.enabled: false` and all Phase 07 flags preserved; `application.yml` production defaults unchanged per `CUT-OBS-04`).
- **Active Processes:**
  - Local dev backend (`task-2341`, port `8080`): **RUNNING** (`Started AcadlyticApplication in 16.12 seconds`).
  - Local dev frontend (`task-2342`, port `5173`): **RUNNING**.
  - Disposable MySQL (`task-2106`, `127.0.0.1:33371`): **RUNNING** (owner-managed cleanup).
- **Smoke Check Outcomes:**
  - `GET http://127.0.0.1:8080/actuator/health`: **PASS** (`{"status":"UP"} HTTP:200`)
  - `GET http://127.0.0.1:5173/`: **PASS** (`HTTP:200`)
  - `GET http://127.0.0.1:5173/api/v1/college/results/validation/summary`: **PASS (auth boundary)** (`HTTP:401`)
  - `GET http://127.0.0.1:8080/api/v1/college/results/validation/{summary,readiness,outbox}` & `/api/v1/college/academic/courses`: **PASS (auth boundary)** (`HTTP:401`)
  - Authenticated Phase 06–08 functional smoke checks: **NOT_EXECUTED** (no plaintext credentials stored in repo; zero synthetic records or password resets performed per `CUT-OBS-01`).

---

## 6. Preserved Limitations & Phase 08 Closure Readiness

- **Preserved Registers:** `CUT-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DS-OBS-01`–`05` (resolved in Stage 2), `0/6` university export verification, and SPPU contradiction blocker remain preserved.
- **Verdict:** **V23 PERSISTENT LOCAL DEVELOPMENT CUTOVER COMPLETE — READY FOR SEPARATELY AUTHORIZED PHASE 08 DEVELOPMENT CLOSURE**.
