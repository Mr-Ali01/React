# Acadlytic — Stage 7.8-F V22 Cutover Preparation Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Authorization Scope:** PREPARATION ONLY (Zero persistent schema or data mutations executed)  
**Verdict:** **V22 CUTOVER PREPARATION COMPLETE — AWAITING EXPLICIT OWNER EXECUTION AUTHORIZATION**

---

## 1. Persistent Database Identity & Preflight Matrix (`localhost:3306/acadlytic`)

All preflight checks were executed using **read-only SQL queries** against the persistent database:

| Preflight Check | Observed Value / Outcome | Status |
|---|---|---|
| MySQL Server Version & Port | `8.4.0` on `127.0.0.1:3306` | **PASS** |
| Database & Datadir | `acadlytic` (`C:\ProgramData\MySQL\MySQL Server 8.4\Data\`) | **PASS** |
| Base Table Count | `44` base tables (`V17` baseline exact match) | **PASS** |
| Flyway Schema History | `17` successful migrations (`V1`–`V17`, `0` failed, `0` partial `V18`–`V22`) | **PASS** |
| Partial `V18`–`V22` Table Check | `0` unexpected `result_*`, `policy_*`, or Phase 07 tables present | **PASS** |
| Active Writers (`SHOW PROCESSLIST`) | Only the read-only preflight session active | **PASS** |
| Academic & Student Data Snapshot | `colleges=10`, `courses=2`, `curricula=2` (`PUBLISHED=1`), `subjects=38`, `students=4`, `student_enrollments=4`, `leading_zero_ht=3` | **PASS** |
| Runtime Baseline (`application.yml`) | `spring.flyway.target: ${FLYWAY_TARGET:17}` preserved; Phase 07 feature gates disabled by default | **PASS** |

---

## 2. Migration Compatibility & Data-Preservation Assessment (`V18`–`V22`)

- **Migrations Inspected:** `V18__result_domain_foundation.sql`, `V19__result_policy_configuration.sql`, `V20__result_policy_governance.sql`, `V21__result_staging_foundation.sql`, `V22__result_import_foundation.sql`.
- **Compatibility:** All five migrations are purely additive (`CREATE TABLE` + tenant-qualified foreign keys and indexes); zero destructive `DROP`/`TRUNCATE`/`ALTER` mutations on existing `V1`–`V17` academic, student, enrollment, or curriculum tables.
- **Prior Isolated Verification (Reused from `Module 7.8-B`):**
  - Fresh `V1`–`V22` and populated `V17`-to-`V22` upgrades verified on disposable MySQL `8.4.0` (`76` base tables, Hibernate `ddl-auto: validate` PASS).
  - Phase 07 backend integration: **56/56 PASS**; Phase 07 frontend: **11/11 PASS**; Phase 06 import regression: **11/11 PASS**; Phase 05 academic regression: **5/6 PASS** (`DV-07-06` stale nav expectation); `tsc` & `vite build` **PASS**.
- **MySQL DDL Implicit-Commit Risk:** MySQL DDL statements (`CREATE TABLE`, `ALTER TABLE`, `CREATE INDEX`) trigger **implicit commits**. A partially applied `V18`–`V22` migration **cannot** be rolled back via SQL transaction rollback and must be recovered via full database restore from a verified backup.

---

## 3. Backup & Validation Evidence

- **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v22.sql`
- **Timestamp:** `2026-12-18 17:57:33`
- **Size:** `538,714` bytes
- **SHA-256 Checksum:** `984a3b468765eda436755e58dd28d04750c3b3de9e12ef53088a0045b5cdd0fd`
- **Backup Method (credentials omitted):** `mysqldump --host=127.0.0.1 --port=3306 --no-tablespaces --single-transaction --routines --triggers --events --set-gtid-purged=OFF acadlytic`
- **Dump Integrity:** Exit code `0`; verified trailing `-- Dump completed on 2026-12-18 17:57:33` marker.
- **Isolated Restore Validation:** **NOT_EXECUTED** in this step (owner-managed disposable MySQL `127.0.0.1:33371` was shut down after `Module 7.8-B`).
- **Fresh-Backup Rule:** This preparation backup **must not** be used as the final cutover backup if any persistent writes occur before execution; refresh the dump immediately prior to executing Step 4 below.

---

## 4. Ordered Future Cutover Execution Procedure (Requires Separate Authorization)

*Local development cutover is strictly distinct from production deployment readiness (`DV-06-05`, `DV-06-11`).*

1. **Reverify Identity & V17 Baseline:** Run read-only SQL on `127.0.0.1:3306/acadlytic` confirming `8.4.0`, `44` base tables, and `17` successful Flyway migrations.
2. **Quiesce Writers & Maintenance Window:** Confirm backend port `8080` is stopped and `SHOW PROCESSLIST` shows zero active application writers.
3. **Final Consistent Backup:** Run `mysqldump --no-tablespaces --single-transaction --routines --triggers --events --set-gtid-purged=OFF` to a timestamped `.sql` file and record its SHA-256 checksum.
4. **Apply `V18`–`V22` via Flyway:** Start Spring Boot against `127.0.0.1:3306/acadlytic` with temporary `FLYWAY_TARGET=22` (and authorized cutover flags per approved execution scope), letting Flyway apply `V18`–`V22` and Hibernate `validate` verify all entities.
5. **Verify Migration & Schema:** Confirm `22` successful migrations (`0` failed) in `flyway_schema_history` and `76` base tables in `information_schema.tables`.
6. **Compare Data Invariants:** Confirm pre/post-cutover counts match for `colleges`, `courses`, `curricula`, `published_curricula`, `subjects`, `students`, `student_enrollments`, and `leading_zero_ht`.
7. **Startup & Phase 06 Compatibility:** Confirm `/api/v1/health` returns `200 OK` (`database: CONNECTED`, `status: UP`) and Phase 06 academic/student endpoints respond normally.
8. **Feature Gates:** Enable Phase 07 feature gates **only** if explicitly included in the separate execution authorization; otherwise update runtime default `FLYWAY_TARGET` to `22` with feature gates controlled as authorized.
9. **Targeted Result API Smoke Checks:** Execute read-only/authenticated smoke checks on `/api/v1/college/results/setup-readiness` and `/api/v1/college/results/policies` (when enabled).
10. **Failure Trigger:** On any migration failure, count mismatch, or Hibernate validation failure, immediately stop Spring Boot and execute the Recovery Procedure below.

---

## 5. Post-Cutover Verification Checklist
- [ ] `flyway_schema_history`: `22` rows, all `success = 1`, `0` failed.
- [ ] `information_schema.tables`: `76` base tables in `acadlytic`.
- [ ] Academic & Student invariants unchanged (`colleges`, `courses`, `curricula`, `subjects`, `students`, `enrollments`, leading-zero Hall Tickets).
- [ ] Spring Boot `ddl-auto: validate` passes and `/api/v1/health` is `UP`.
- [ ] Phase 06 compatibility verified; Phase 07 feature gates match authorized state.

---

## 6. Recovery Procedure & Failure Triggers
- **Failure Triggers:** Flyway migration error, checksum mismatch, `< 76` base tables, Hibernate `SchemaManagementException`, or any loss/mutation of `V17` academic/student rows.
- **Recovery Steps:**
  1. Stop the Spring Boot process immediately.
  2. Verify target server identity (`127.0.0.1:3306`, `acadlytic`) and verify the pre-cutover dump SHA-256 checksum.
  3. Drop and recreate `acadlytic` (to clear any partially committed `V18`–`V22` DDL tables caused by MySQL implicit commit).
  4. Restore the verified pre-cutover `.sql` backup into `acadlytic`.
  5. Confirm `44` base tables, `17` successful Flyway migrations, and exact `V17` data counts, then restart Spring Boot with `FLYWAY_TARGET=17`.

---

## 7. Remaining Limitations & Persistent Baseline Confirmation
- **Persistent Database Status:** Confirmed **still at Flyway V17** (`44` base tables, zero persistent mutations).
- **Preserved Limitations & Deferrals:** `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05` (multi-instance parser profiling), `DV-06-11` (deployment remediation), `0/6` actual university export verification, SPPU conversion contradiction blocker, `IG-07-01`–`10`, and Owner manual browser acceptance deferred until Phase 09 completion.
