# Acadlytic — Phase 05 Controlled V15 Database Cutover Preparation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Status:** PREPARED — AWAITING OWNER FRESH BACKUP & ISOLATED MYSQL 8.4.0 REHEARSAL  
**Shared Cutover Status:** NOT EXECUTED (Separate explicit owner authorization required)

---

## 1. Original Database Baseline Evidence (Read-Only Inspection)

Read-only inspection (`Connection.setReadOnly(true)`) executed against the original database (`localhost:3306`):

| Check | Observed Value | Expected | Status |
|---|---|---|---|
| MySQL Engine Version | `8.4.0` | `8.4.0` | PASS |
| Active Schema | `acadlytic` | `acadlytic` | PASS |
| Total Tables | `28` | `28` | PASS |
| Flyway Baseline | `V14` (`central academic catalog and adoption schema`, `success=true`, `2026-12-06 14:36:18`) | `V14` | PASS |
| Universities | `1` (`id=1`, `code=OU`, `name=Osmania University`, `status=ACTIVE`) | `1` (Osmania University) | PASS |
| Central Courses Total | `52` (IDs `1..52`, all `university_id=1`, all `status=ACTIVE`, all `OU-*` prefixed) | `52` | PASS |
| Central Courses Breakdown | `29 UG` (`ACTIVE`), `23 PG` (`ACTIVE`) | `29 UG`, `23 PG` | PASS |
| Central Curricula | `0` | `0` | PASS |
| Central Subjects | `0` | `0` | PASS |
| Existing College Data | `colleges=10`, `courses=1`, `curricula=1`, `college_registrations=16`, `users=12` | Preserved | PASS |
| FK Integrity | `orphan_central_curricula=0`, `orphan_college_courses=0` | `0` orphans | PASS |
| Active Connections (`PROCESSLIST`) | Only our read-only inspection session active on `acadlytic` (`Sleep` idle connections from local client/pool observed via `netstat` on port `3306`) | Maintenance window required before backup/cutover | RECORDED |

### Captured Existing `central_courses` IDs & Source Codes (IDs `1..52`)
- **UG (`29`):** `1: OU-BSC-MPCS`, `2: OU-BSC-BZC`, `3: OU-BCOM-GEN`, `4: OU-BCOM-CA`, `5: OU-BCOM-BA`, `6: OU-BCA-REG`, `9: OU-LLB-3Y`, `10: OU-BALLB-5Y`, `11: OU-BCOMLLB-5Y`, `12: OU-BBALLB-5Y`, `13: OU-BA-HEP`, `14: OU-BA-EPP`, `15: OU-BSC-MPC`, `16: OU-BSC-MSCS`, `17: OU-BSC-BBC`, `18: OU-BCOM-HONS`, `19: OU-BBA-REG`, `20: OU-BBA-BA`, `21: OU-BBA-RET`, `32: OU-BE-CSE`, `33: OU-BE-ECE`, `34: OU-BE-EEE`, `35: OU-BE-MECH`, `36: OU-BE-CIVIL`, `37: OU-BED-REG`, `38: OU-BPHARM-REG`, `39: OU-BHMCT-REG`, `47: OU-BE-IT`, `50: OU-BPED-REG`.
- **PG (`23`):** `7: OU-MCA-REG`, `8: OU-MBA-DAY`, `22: OU-MA-ENG`, `23: OU-MA-ECO`, `24: OU-MA-HIS`, `25: OU-MA-POL`, `26: OU-MSC-CS`, `27: OU-MSC-DS`, `28: OU-MSC-MATH`, `29: OU-MSC-PHY`, `30: OU-MSC-CHEM`, `31: OU-MCOM-REG`, `40: OU-MSW-REG`, `41: OU-MA-TEL`, `42: OU-MA-PSY`, `43: OU-MSC-BOT`, `44: OU-MSC-ZOO`, `45: OU-MSC-MIC`, `46: OU-MSC-ELE`, `48: OU-LLM-REG`, `49: OU-MED-REG`, `51: OU-MPED-REG`, `52: OU-MPHARM-REG`.

### Maintenance Window Requirement
Before taking the fresh V14 backup and before any eventual V15 cutover, stop the Spring Boot backend application and close idle MySQL Workbench / client sessions against `acadlytic` so there are zero concurrent writes during backup and DDL execution.

---

## 2. V15 Cutover Authorization Guard Verification

### Implementation Added
- Created `backend/src/main/java/com/acadlytic/modules/academic/migration/V15GlobalAcademicCatalogPreflightCallback.java`:
  - Implements Flyway `Callback` (`Event.BEFORE_EACH_MIGRATE`, `TARGET_VERSION = "15"`).
  - Enforces `app.flyway.v15.cutover-authorized=true` (fail-closed default `false`).
  - Requires explicit non-blank `app.flyway.v15.authorized-jdbc-url` (single-host `jdbc:mysql://host:port/schema`, rejecting multi-host/failover URLs) and `app.flyway.v15.authorized-schema`.
  - Verifies actual JDBC connection metadata URL and `SELECT DATABASE()` match the authorized target exactly.
  - Verifies V14 prerequisite tables (`universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`) exist and `university_central_courses` does not already exist.
- Updated `backend/src/main/resources/application.yml`:
  - Preserved `spring.flyway.target: ${FLYWAY_TARGET:14}`.
  - Added `app.flyway.v15.cutover-authorized: ${ACADLYTIC_V15_CUTOVER_AUTHORIZED:false}`, `authorized-jdbc-url: ${ACADLYTIC_V15_AUTHORIZED_JDBC_URL:}`, `authorized-schema: ${ACADLYTIC_V15_AUTHORIZED_SCHEMA:}`.
- Updated `AbstractMySqlIntegrationTest.java`, `GenericAcademicDatasetImporterIT.java`, and `V15GlobalAcademicCatalogMigrationTest.java` to test and authorize V15 in isolated Testcontainers tests only.

### Verification Result
- Executed `mvn -f backend/pom.xml test "-Dtest=V15GlobalAcademicCatalogMigrationTest"`: **1/1 PASS** (`BUILD SUCCESS`).
  - Confirmed unauthorized V15 attempt throws `FlywayException: V15 migration aborted (fail-closed): app.flyway.v15.cutover-authorized is false.` prior to any DDL.
  - Confirmed authorized V15 attempt applies V15 cleanly and passes Hibernate `hbm2ddl.auto=validate`.

---

## 3. Fresh V14 Database Backup Instructions (Owner Action Required)

Creating a fresh, consistent backup of `acadlytic` (MySQL 8.4.0) requires owner execution during a brief maintenance window (stop backend application first). Do not reuse older backups.

### Option A — `mysqldump` Command (Recommended)
Run from a terminal with MySQL 8.4 `mysqldump` on PATH (or full path to `MySQL Server 8.4\bin\mysqldump.exe`) using your MySQL admin/backup credentials (prompted securely via `-p`):
```bat
mkdir backups\v15-cutover-prep 2>nul
mysqldump -h localhost -P 3306 -u <BACKUP_USER> -p ^
  --single-transaction --routines --triggers --events ^
  --hex-blob --set-gtid-purged=OFF --no-tablespaces ^
  --databases acadlytic > backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql
```

### Option B — MySQL Workbench Procedure
1. Open **MySQL Workbench** → connect to the MySQL 8.4.0 (`localhost:3306`) instance.
2. Go to **Server → Data Export**.
3. Select schema **`acadlytic`** (all 28 tables, including `flyway_schema_history`).
4. Check **Dump Stored Procedures and Functions**, **Dump Events**, and **Dump Triggers**.
5. Select **Export to Self-Contained File**: `C:\React\Acadlytic\backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql`.
6. Check **Include Create Schema** and **Single Transaction** (Advanced Options), then click **Start Export**.

### Required Backup Verification (Size & SHA-256)
Verify non-empty file size and record the SHA-256 checksum before proceeding:
```powershell
Get-Item .\backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql | Select-Object FullName, Length, LastWriteTime
Get-FileHash .\backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql -Algorithm SHA256
```

---

## 4. Isolated MySQL 8.4.0 Migration Rehearsal Procedure & Status

**Status:** BLOCKED ON OWNER FRESH BACKUP (`backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql` not yet created).

Once the fresh V14 backup file is available, execute the isolated MySQL 8.4.0 rehearsal using a disposable `mysql:8.4.0` container (never against `acadlytic` or `acadlytic_manual_verify`):

1. **Start disposable MySQL 8.4.0 container** (ephemeral port, e.g. `3315`) and restore the fresh V14 backup into `acadlytic_rehearsal`:
   ```bat
   docker run -d --name acadlytic-v15-rehearsal -p 3315:3306 ^
     -e MYSQL_ROOT_PASSWORD=<TEMP_ROOT_PASS> ^
     -e MYSQL_DATABASE=acadlytic_rehearsal ^
     mysql:8.4.0 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci --default-time-zone=+00:00 --log-bin-trust-function-creators=1
   ```
   (Strip/rewrite `CREATE DATABASE` / `USE acadlytic` if restoring into `acadlytic_rehearsal`, or restore into `acadlytic` inside the isolated container.)
2. **Verify restored V14 baseline:** Confirm 28 tables, `flyway_schema_history` at `V14`, 1 `OU`, 52 `central_courses` (`29 UG`, `23 PG`), 0 `central_curricula`.
3. **Execute V15 against the isolated container only** with explicit V15 cutover authorization:
   - `FLYWAY_TARGET=15`
   - `ACADLYTIC_V15_CUTOVER_AUTHORIZED=true`
   - `ACADLYTIC_V15_AUTHORIZED_JDBC_URL=jdbc:mysql://localhost:3315/acadlytic`
   - `ACADLYTIC_V15_AUTHORIZED_SCHEMA=acadlytic`
4. **Verify post-V15 data preservation & Hibernate compatibility:**
   - All 52 `central_courses.id` (`1..52`) preserved, `university_id IS NULL`, `OU-` stripped (`BCA-REG`, `BSC-MPCS`, etc.), `status='ACTIVE'`.
   - `university_central_courses` has 52 rows with `university_id=1`, `source_course_code='OU-...'`, `status='ACTIVE'`.
   - Existing `colleges` (`10`), `courses` (`1`), `curricula` (`1`) intact; zero FK orphans; `spring.jpa.hibernate.ddl-auto=validate` passes.
5. **Run OU Directory Release (`datasets/canonical-releases/osmania-university/02-course-directory-v2`) in zero-write `DRY_RUN` mode** against the isolated container and confirm:
   - `SKIP_IDENTICAL`: `53` (`1 University` + `52 CentralCourse`)
   - `CREATE`: `0`
   - `CONFLICT`: `0`
   - Database mutations: `0`

---

## 5. Rollback & Partial V15 DDL Failure Recovery Strategy

Because MySQL 8.4 DDL statements (`ALTER TABLE`, `CREATE TABLE`, `DROP FOREIGN KEY`) cause implicit commits and cannot be rolled back atomically by a transaction:
1. **Before DDL (`acadlytic_v15_preflight()` & `V15GlobalAcademicCatalogPreflightCallback`):** Both guards run prior to any DDL; if either fails, zero schema changes occur and no restore is needed.
2. **If V15 fails mid-DDL on a target database:**
   - Stop the Spring Boot application immediately.
   - Do **not** manually edit `flyway_schema_history` or attempt ad-hoc partial DDL fixes.
   - Verify backup SHA-256 (`Get-FileHash`), then drop and recreate the schema from the verified V14 backup:
     ```sql
     DROP DATABASE IF EXISTS acadlytic;
     CREATE DATABASE acadlytic CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
     ```
     followed by `mysql -h localhost -P 3306 -u <BACKUP_USER> -p acadlytic < backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql`.
   - Confirm `flyway_schema_history` is back at `V14` with `FLYWAY_TARGET=14`.

---

## 6. Exact Owner Actions Required & Cutover Readiness Verdict

1. **Stop backend & idle DB sessions** on `acadlytic` (`localhost:3306`) and create the fresh V14 backup (`backups\v15-cutover-prep\acadlytic_v14_pre_v15.sql`) with SHA-256 verification.
2. **Provide/confirm the fresh backup** so the isolated MySQL 8.4.0 rehearsal (Section 4, including the `53 SKIP_IDENTICAL` importer `DRY_RUN`) can be executed and evidenced with actual results.
3. **Cutover Readiness Verdict:** **NOT_READY_FOR_SHARED_CUTOVER (BLOCKED ON OWNER FRESH BACKUP & ISOLATED MYSQL 8.4.0 REHEARSAL).** Original `acadlytic` database remains untouched at `V14`.
