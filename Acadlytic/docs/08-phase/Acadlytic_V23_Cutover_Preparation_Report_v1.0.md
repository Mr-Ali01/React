# Acadlytic — Phase 08 V23 Cutover Preparation Report v1.0

**Phase:** 08 — Result Validation & Correction  
**Repository:** `C:\React\Acadlytic`  
**Current Persistent Baseline:** MySQL `8.4.0`, `127.0.0.1:3306/acadlytic`, Flyway `V22`, `76` base tables, `22` successful migrations, `0` failed migrations  
**Target Baseline:** Flyway `V23`, `83` base tables, `23` successful migrations  
**Authorization Scope:** PREPARATION ONLY (persistent database and runtime configuration remain unchanged)  
**Recommendation:** **READY FOR SEPARATELY AUTHORIZED V23 LOCAL DEVELOPMENT CUTOVER**  

---

## 1. Read-Only Persistent V22 Preflight & V1–V22 Checksum Verification

Executed read-only SQL queries against `127.0.0.1:3306/acadlytic`:
- **Server Identity:** `@@version = 8.4.0`, `@@port = 3306`, `@@datadir = C:\ProgramData\MySQL\MySQL Server 8.4\Data\`
- **Base Tables:** `76` (`information_schema.tables` where `table_schema = 'acadlytic'` and `table_type = 'BASE TABLE'`)
- **Flyway History (`flyway_schema_history`):** `22` successful migrations (`installed_rank` `1`..`22`, `success = 1`), `0` failed migrations.
- **Active Writers (`SHOW PROCESSLIST`):** `0` active application writers (only the read-only inspection session `Id 67`).
- **V1–V22 Checksum Consistency:** Verified `V18` (`-684405562`), `V19` (`-2015290105`), `V20` (`-1631955670`), `V21` (`-195491117`), and `V22` (`-2131268909`) checksums match identically between persistent `127.0.0.1:3306/acadlytic` and isolated V23 `acadlytic_88_2goe0bytp0` on `127.0.0.1:33371` (`V23` checksum: `-964311926`).

---

## 2. `V23__result_validation_foundation.sql` Migration Assessment

- **Strictly Additive Schema:** Creates 7 new tables (`result_validation_outbox`, `result_validation_run`, `result_validation_issue`, `result_correction_revision`, `result_correction_entry`, `result_warning_acknowledgment`, `result_partition_readiness`) bringing `76 -> 83` base tables. Zero `ALTER`/`DROP` on V1–V22 tables.
- **Tenant-Qualified Foreign Keys:** All 7 tables enforce `(college_id)` / `(candidate_id, college_id)` / `(policy_version_id, college_id)` foreign keys and exact `DECIMAL(24,10)` precision.
- **Existing-Data Compatibility:** Persistent `acadlytic` currently has `0` rows in `result_policy_version`, `result_source`, `result_candidate`, `result_observation`, `result_confirmation_receipt`, and `result_mapping_profile`; legacy `colleges` (`10`), `courses` (`2`), `curricula` (`2`), `students` (`4`), and `student_enrollments` (`4`) are untouched.
- **MySQL DDL Implicit-Commit Risk:** MySQL 8.4.0 implicitly commits after each `CREATE TABLE`. A mid-script failure in `V23` cannot be rolled back transactionally and requires restoring the pre-cutover backup (never `flyway clean`/`repair`/`baseline`).

---

## 3. `OBS-88-01–03` Mandatory Evidence Reconciliation

| Observation | Disposition | Reconciled Evidence |
|---|---|---|
| **OBS-88-01** — Shared Dataset direct execution vs equivalent integration coverage | **VERIFIED** | **Direct Dataset Execution:** `SharedDatasetStage1VerificationTest` (`3/3 PASS`) validates all Stage 1 `DS-F01`–`08` artifacts/checksums/parser compatibility, and `SharedDatasetStage2AndPhase08ClosureIntegrationTest` (`3/3 PASS`) validates `stage2_validation_scenarios.json` (`18` scenarios) + live V23 loading/staging/validation/correction/ack/handoff (`DS-V01`, `DS-V08`, `DS-V10`, `DS-V14`, `DS-V15`, `DS-V17`, `DS-V18`). **Equivalent Integration Coverage:** `DS-V02`–`07`, `DS-V09`, `DS-V11`–`13`, `DS-V16` are verified with equivalent synthetic fixtures in `ResultPolicyValidationEngineIntegrationTest` (`5/5`), `ResultCompletenessAndConflictIntegrationTest` (`4/4`), `ResultCorrectionAndIssueIntegrationTest` (`4/4`), `ResultBulkAndReimportReconciliationIntegrationTest` (`3/3`), and `ResultValidationOrchestrationAndReadinessIntegrationTest` (`3/3`). |
| **OBS-88-02** — Final source timestamps, test reports & V22 feature-disabled compatibility | **VERIFIED** | All `43/43` backend tests (`task-2233` + `task-2252`) and `18/18` frontend Vitest + `tsc -b` + `npm run build` (`task-2223`) ran **after** the final `REV-87-08` and `REV-87-09` edits. `SharedDatasetStage2AndPhase08ClosureIntegrationTest#rev8708FeatureDisabledByDefaultPreventsV22MissingTableErrors` proves `ResultValidationController` is not registered when `app.results.validation.enabled=false` while `ResultCandidateController` remains active. |
| **OBS-88-03** — Original `OBS-87-01–06` & `DV-08-04` reconciliation | **VERIFIED** | `OBS-87-01`–`06` remain mapped individually in `Acadlytic_Module_8.7_Final_Focused_Verification_Report_v1.1.md`, and `DV-08-04` remains preserved as the multi-instance outbox worker profiling deployment gate without silent closure. |

---

## 4. Preparation Backup & Deterministic Pre-Cutover Fingerprints

- **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v23_20261219_0723.sql`
- **Timestamp:** `2026-12-19 07:23 AM` (local)
- **Size:** `611,344` bytes
- **SHA-256 Checksum:** `2af19132b3f21b27408f71fa9c7941718f032e4dd283138f72508ee7e2975279`
- **Backup Command (credentials omitted):** `mysqldump --host=127.0.0.1 --port=3306 --user=<local-db-user> --no-tablespaces --single-transaction --routines --triggers --databases acadlytic --result-file=C:\Users\91846\Documents\dumps\acadlytic_pre_v23_20261219_0723.sql` (exit code `0`).
- **Mandatory Cutover Rule:** A fresh final backup and isolated restore validation on a disposable MySQL `8.4.0` instance remain mandatory immediately before actual V23 migration.

| Table | Row Count | Deterministic SHA-256 Fingerprint (`V22` Preflight) |
|---|---:|---|
| `colleges` | `10` | `df7ccd763d0076339f7c70c1ddf04e128736425ced734d0ee044e7b5dc57eba5` |
| `courses` | `2` | `e2a1ff3ce5f2c41c7d55b3dd39ebc598c2396b2517a58279e3fc1fbcc6e909a2` |
| `curricula` | `2` | `4b2014bfbf08a870a337eb2a1078ca64807acda154321679c32b15f8904fa471` |
| `students` | `4` | `eb16518e84bcb5515c5aa9672ebb6a90f5d29c69c6b7aaa594760513a593bf2d` |
| `student_enrollments` | `4` | `772d73b8bd11fa3f961d65916b418f78283becef12db0c9b8326dc375cf6b14d` |
| `result_policy_version`..`result_mapping_profile` | `0` | Empty (`0` rows across all 6 V19–V22 result tables) |

---

## 5. Proposed V23 Runtime Configuration Plan (Not Applied)

After separately authorized V23 persistent cutover succeeds:
- Local `application-dev.yml`:
  - `spring.flyway` target `23` (or explicit `FLYWAY_TARGET=23` during cutover; preserve explicit production migration-target control per `CUT-OBS-04`).
  - `app.results.validation.enabled: ${APP_RESULTS_VALIDATION_ENABLED:true}` (post-cutover only).
  - `app.results.validation.auto-worker.enabled: false` (remains disabled by default).
  - `app.results.staging.retention-cleanup.enabled: false` (remains disabled).
  - All Phase 07 flags (`references`, `policies`, `governance`, `staging`, `import`, `manual`) preserved.
  - Zero Phase 09 processing/calculation flags enabled.

---

## 6. Ordered Future Cutover Execution Procedure & Recovery Safeguards

1. **Quiesce Writers & Reverify V22 Baseline:** Stop local backend/frontend dev processes; confirm `SHOW PROCESSLIST` has zero writers and `76` tables / `22` Flyway migrations match Section 1.
2. **Fresh Final Backup:** Create a fresh timestamped `mysqldump --no-tablespaces --single-transaction --routines --triggers` dump and record SHA-256.
3. **Isolated Restore Validation:** Restore the exact final backup into a disposable MySQL `8.4.0` instance (`127.0.0.1:33372` or equivalent non-`3306` port) and verify `76` tables + matching fingerprints. Stop if restore validation fails.
4. **Apply Flyway V23 Migration:** Execute Flyway migration against `127.0.0.1:3306/acadlytic` with `FLYWAY_TARGET=23` (no `clean`, `repair`, or `baseline`).
5. **Post-Cutover Schema Verification:** Verify `23` successful migrations (`0` failed), `83` base tables, and Hibernate `ddl-auto=validate` startup pass.
6. **Pre/Post-Cutover Integrity:** Re-run Section 4 fingerprint queries and confirm identical counts and SHA-256 digests across all legacy/student/result tables.
7. **Enable V23 Local Runtime Flags:** Apply Section 5 `application-dev.yml` updates (`validation.enabled=true`, `auto-worker.enabled=false`, `retention-cleanup.enabled=false`).
8. **Read-Only Authenticated API Smoke Checks:** Using existing authorized accounts (zero synthetic writes), verify `GET /api/v1/college/results/validation/summary`, `GET /validation/readiness`, `GET /validation/outbox`, and Phase 06–07 compatibility.
9. **Failure Triggers & Owner-Authorized Recovery:** On any schema/checksum/fingerprint failure, halt immediately and execute Owner-authorized restore from the verified final `mysqldump` backup (no automatic destructive recovery).

---

## 7. Preserved Registers & Recommendation

- **Preserved Registers:** `DV-08-04`, `DV-08-11`, `DS-OBS-01`–`05` (resolved), `CUT-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `0/6` university export verification, and SPPU contradiction blocker remain preserved.
- **Recommendation:** **READY FOR SEPARATELY AUTHORIZED V23 LOCAL DEVELOPMENT CUTOVER**.
