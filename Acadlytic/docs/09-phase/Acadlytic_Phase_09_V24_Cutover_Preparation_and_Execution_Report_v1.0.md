# Acadlytic — Phase 09 V24 Cutover Preparation and Execution Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase:** 09 — Result Processing & Calculation  
**Target Database:** Persistent Local Development MySQL `8.4.0` (`127.0.0.1:3306/acadlytic`)  
**Source Baseline:** Flyway `V23`, `83` base tables  
**Target Baseline:** Flyway `V24`, `98` base tables  
**Status:** **V24 PERSISTENT CUTOVER & LOCAL DEV RUNTIME ACTIVATION COMPLETE (PHASE 09 NOT FORMALLY CLOSED)**

---

## 1. Stage A — Pre-Cutover Mandatory Verification Summary

- Reconciled `DS-P01`–`DS-P28` against [Acadlytic_Shared_Testing_Dataset_Roadmap_v1.0.md](file:///C:/React/Acadlytic/docs/07-phase/Acadlytic_Shared_Testing_Dataset_Roadmap_v1.0.md) (`v1.2` deferred Stage 3 to Phase 09; `DS-P01`–`28` were introduced in Stage 3 `stage3_processing_scenarios.json`).
- Completed `OBS-98-06` (`REV-97C-04`) read-only immutability verification across all `BE-97-01`–`08` endpoints, explicitly including `discrepancyDetail` and `runDetail`, in `ResultStage97AReadApiIntegrationTest.allReadApiExtensions_be97_01_to_08_securityAndIntegrity` (`4/4 PASS` against isolated `V24` `127.0.0.1:33371`, `task-4142`).
- See [Acadlytic_Module_9.8_Final_Safeguards_Addendum_v1.2.md](file:///C:/React/Acadlytic/docs/09-phase/Acadlytic_Module_9.8_Final_Safeguards_Addendum_v1.2.md) for full `OBS-98` reconciliation.

---

## 2. Stage B — Persistent Preflight, Backup & Isolated Restore Validation

### 2.1 Persistent Identity & Writer Quiescence
- **Server:** MySQL `8.4.0`, `127.0.0.1:3306`, schema `acadlytic`, datadir `C:\ProgramData\MySQL\MySQL Server 8.4\Data\`.
- **Pre-Cutover Baseline:** `83` base tables, `23` successful Flyway migrations (`V1`–`V23`), `0` failed migrations.
- **Writer Quiescence:** Stopped running local Java backend (`PID 35744`, `task-2341`); `SHOW PROCESSLIST` confirmed zero active application writers before dump and migration.
- **V24 Additive Inspection:** Verified `V24__result_processing_foundation.sql` creates `15` additive tables (`result_policy_processing_rule`, `result_processing_request`, `result_exam_attempt`, `result_recalculation_run`, `result_authoritative_revision`, `result_processing_partition_outcome`, `result_revision_source_partition`, `result_subject_outcome`, `result_component_outcome`, `result_effective_contribution`, `result_semester_aggregate`, `result_effective_semester_aggregate`, `result_cumulative_aggregate`, `result_effective_cumulative_aggregate`, `result_discrepancy_review`) with no destructive DDL on `V1`–`V23`.

### 2.2 Backup & Disposable Restore Validation
- **Backup Command:** `mysqldump.exe -h 127.0.0.1 -P 3306 -u acadlytic_user --routines --triggers --events --single-transaction --no-tablespaces --set-gtid-purged=OFF acadlytic`
- **Backup Path:** `C:\Users\91846\acadlytic_backups\acadlytic_pre_v24_20261220_0050.sql`
- **Backup Size:** `636,380` bytes
- **Backup SHA-256:** `2a04b096c141a051b90e470e21487d3fa58e018e7586ba1ebb0d0a28928bf8d6`
- **Isolated Restore Target:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`, disposable schema `acadlytic_v24_restore_val` (`task-4163`).
- **Restored Verification:** `83` base tables, `23` Flyway migrations (`max=23`), exact SHA-256 fingerprint match on `colleges`, `users`, `students`, `student_enrollments`, and `student_subject_allocations`.

---

## 3. Stage C — Persistent V24 Cutover Execution & Post-Cutover Verification

- **Migration Command:** `mvn -f C:\React\Acadlytic\backend\pom.xml -B spring-boot:run "-Dspring-boot.run.arguments=--server.port=18080 --spring.flyway.target=24 --spring.jpa.hibernate.ddl-auto=validate --app.results.processing.enabled=false --app.results.records.enabled=false"` (`task-4169`, `Started AcadlyticApplication in 24.326 seconds`, then cleanly stopped).
- **Post-Cutover Schema & Flyway Verification:**
  - `BASE_TABLES = 98`
  - `flyway_schema_history`: `24` successful migrations, `0` failed migrations (`V24`: `result processing foundation`, checksum `1031086806`, `success=1`).
  - `V1`–`V23` checksum aggregate SHA-256: `8719234aa96104f870f8e3c81f81c0c0ec4f38cab857bbc1cfd82da2feae1ffc` (all 23 individual checksums unchanged).
  - All `15` new `V24` authoritative tables exist with `0` rows (zero synthetic or authoritative processing records).
  - Hibernate `ddl-auto=validate` succeeded.

### 3.1 Pre/Post Business-Data Fingerprints (`127.0.0.1:3306/acadlytic`)

| Table | Pre-V24 Count | Post-V24 Count | Pre & Post SHA-256 (Identical) |
| :--- | :---: | :---: | :--- |
| `colleges` | `10` | `10` | `73ab67d5fcc484429dc700090ab609f29111a55da67f2c5275680f95917f12bf` |
| `users` | `12` | `12` | `81aeea24008e682ce7128373ff0d72c3c796f2d83542b542184d888dd6d9f832` |
| `academic_years` | `4` | `4` | `2a6525da9f5623b183f174ca8bc5615bdf8f99e21cbf25ca181aef798f742a28` |
| `courses` | `2` | `2` | `4bec7c7a7d394f7cb35a1b3f41ac68cde28a6baf659ea6f9dbd7e46526237999` |
| `curricula` | `2` | `2` | `36a96095af81649e1e3cda4889aea8a041603aa43a4cd59bb5350599889e1f2d` |
| `semesters` | `5` | `5` | `9088573f528dc0117df2a538ca69a5ee9e9c27d5729efd115e3e19eac83f295d` |
| `subjects` | `38` | `38` | `799d6b902a6a08e11095278571ea5907e867e6de3e9de4390d2f55da2c9544a3` |
| `curriculum_subjects` | `38` | `38` | `e0ece5c6672c415bf50782d8be7f6490726aa43bd6e4f39a583f46325f70d111` |
| `course_batches` | `1` | `1` | `f064296caafbc5afe4824143a7d14902c6198df8bf1c363bc698b57fd42b0680` |
| `students` | `4` | `4` | `8b3b04c1aaa058dd684c1d88f36e52d9ae9fdbc6332e0b658c9e785ec319d730` |
| `student_enrollments` | `4` | `4` | `f545ad6adbab9f60051f57de0ba5c1f3cf4d3b6357d14f555419ef9a4b18f35c` |
| `student_semester_enrollments` | `4` | `4` | `a7ce5010b7eab85817d9b143836f0ea72b4f8fd8f1b364649f98b4538e4384fb` |
| `student_subject_allocations` | `32` | `32` | `be42d2cb4622024eef803fd4f6e4864c48acfc33896c7398f3e1263d93d8ac07` |

---

## 4. Stage D — Local Development Runtime Activation & Smoke Checks

- Updated [application-dev.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application-dev.yml):
  - `spring.flyway.target: ${FLYWAY_TARGET:24}`
  - `app.results.processing.enabled: ${APP_RESULTS_PROCESSING_ENABLED:true}`
  - `app.results.records.enabled: ${APP_RESULTS_RECORDS_ENABLED:true}`
  - Preserved `app.results.validation.auto-worker.enabled: false` and `app.results.staging.retention-cleanup.enabled: false`.
  - [application-prod.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application-prod.yml) left **unmodified**.
- Started local dev backend on port `8080` (`task-4188`); frontend dev server running on port `5173` (`PID 23224`).
- **Smoke Check Results:**
  - **Health:** `GET http://localhost:8080/actuator/health` -> `200 {"status":"UP"}`
  - **Frontend:** `GET http://localhost:5173/` -> `200` (Vite HTML served)
  - **Unauthenticated API Security Boundary (`401`):**
    - `GET http://localhost:8080/api/v1/college/results/processing/dashboard` -> `401`
    - `GET http://localhost:8080/api/v1/college/results/records/students` -> `401`
    - `GET http://localhost:8080/api/v1/college/results/recalculation/intents` -> `401`
    - `GET http://localhost:8080/api/v1/college/results/processing/discrepancies/queue` -> `401`
  - **Authenticated Functional Smoke Checks:** Not executed in this cycle (credentials preserved; Owner UAT deferred per approved testing governance).

---

## 5. Preserved Limitations & Boundaries

- Phase 09 is **NOT** formally closed; `ACADLYTIC_MASTER_CONTEXT.md` was not modified; no Git commit/push was performed; no Stage 4 synthetic data was loaded into `127.0.0.1:3306/acadlytic`.
- Open gates preserved: `EXT-07-01`, `EXT-07-02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `OBS-97B1-01` production-scale profiling, and combined Phase 07–09 Owner manual browser acceptance (UAT).
