# Acadlytic — Module 6.1 Git Checkpoint & V17 Cutover Preparation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Stage A:** Pre-Cutover Git Checkpoint  
**Stage B:** V17 Controlled Cutover Preparation (`NOT_EXECUTED` against any persistent DB)  

---

## 1. Stage A — Pre-Cutover Git Checkpoint

- **Branch:** `main`
- **Previous Approved Checkpoint:** `638e89533a53015d658371452ce71e7a06c4a37a` (`638e895`)
- **New Local Commit SHA:** `ba4e89135e487cc3220d995e47bbe9a6e31667a1` (`ba4e891`)
- **Commit Message:** `feat(students): implement V17 schema foundation and academic year management`
- **Scope Committed:** `30` files (`3,417 insertions`, `1 deletion`) covering Module 6.1 backend (`com.acadlytic.modules.students.*`, `AuditEventType.java`, `application.yml`, `V17__student_records_and_enrollment_schema.sql`, `AbstractMySqlIntegrationTest.java`, `V17StudentRecordsMigrationTest.java`, `AcademicYearIntegrationTest.java`), frontend (`AcademicYearsPage.tsx`, `academicYearService.ts`, `useAcademicYears.ts`, `academicYears.ts`, `queryKeys.ts`, `navigation.ts`, `routes/index.tsx`, `academic-years.test.tsx`), and `docs/06-phase/` deliverables.
- **V1–V16 Integrity:** `git diff --name-only 638e895 -- backend/src/main/resources/db/migration` returned zero modifications to V1–V16.
- **Excluded / Untouched Working-Tree Items:** `docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md` and `docs/05-phase/Acadlytic_Phase_05_Formal_Closure_and_Git_Checkpoint_Report_v1.0.md` were excluded as requested; no credentials, dumps, or generated artifacts were staged; no push was performed.

---

## 2. Stage B — Original `acadlytic` V16 Database Baseline

Inspected read-only against `localhost:3306/acadlytic`:
- **MySQL Version:** `8.4.0`
- **Flyway Version:** `16` (`16` successful migrations, `0` failed migrations)
- **Existing Tables:** `30`
- **V17 Tables Present:** `0` (`academic_years` .. `student_import_rows` all absent)
- **Critical Table Counts:**
  - `universities`: `1`
  - `central_courses`: `52`
  - `university_central_courses`: `52`
  - `central_subjects`: `0`
  - `central_curricula`: `0`
  - `colleges`: `10`
  - `users`: `12`
  - `courses`: `1`
  - `curricula`: `1`
  - `subjects`: `0`
- **`acadlytic_manual_verify`:** Preserved untouched (`acadlytic_user` has no access/mutations).

---

## 3. V16 Backup & Isolated Restore Verification

- **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v17.sql` (outside repository)
- **Backup Command:** `mysqldump --single-transaction --routines --triggers --events --set-gtid-purged=OFF --no-tablespaces`
- **Size:** `193,115` bytes
- **SHA-256:** `0760f5fce7ca0b3bc6726a4b2275a6e97c2d00afad43b0ae2a1ab83d3d543278`
- **Isolated Restore Verification (`acadlytic_v17_rehearsal` in disposable MySQL `8.4.0` container, subsequently removed):**
  - `mysql_version`: `8.4.0`
  - `total_tables`: `30`
  - `triggers_count`: `2`
  - `flyway_success_count`: `16` (`MAX(installed_rank) = 16`)
  - All critical data counts matched the original `acadlytic` baseline identically (`1` university, `52` central_courses, `52` university_central_courses, `10` colleges, `12` users, `1` course, `1` curriculum).

---

## 4. Controlled V17 Cutover & Recovery Procedures

### 4.1 Expected Post-V17 Invariants
- **Total Tables:** `44` (`30` existing + `14` new Phase 06 tables)
- **Flyway Migrations:** `17` successful (`0` failed)
- **Existing V16 Data:** Preserved unchanged (`universities=1`, `central_courses=52`, `university_central_courses=52`, `colleges=10`, `users=12`, `courses=1`, `curricula=1`).
- **Fail-Closed Callback:** [V17StudentRecordsPreflightCallback.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/migration/V17StudentRecordsPreflightCallback.java) blocks execution unless `app.flyway.v17.cutover-authorized=true`, single-host JDBC URL matches, `SELECT DATABASE()` matches `authorized-schema`, all `7` V16 prerequisite tables exist, and all `14` V17 tables are absent.

### 4.2 Exact Controlled Cutover Procedure (When Authorized)
1. Stop any running backend/frontend writers against `localhost:3306/acadlytic`.
2. Re-verify backup integrity (`0760f5fce7ca0b3bc6726a4b2275a6e97c2d00afad43b0ae2a1ab83d3d543278`) and confirm no writes occurred since backup.
3. Start the Spring Boot backend with temporary environment overrides (without modifying `application.yml` defaults):
   ```powershell
   $env:FLYWAY_TARGET = "17"
   $env:ACADLYTIC_V17_CUTOVER_AUTHORIZED = "true"
   $env:ACADLYTIC_V17_AUTHORIZED_JDBC_URL = "jdbc:mysql://localhost:3306/acadlytic"
   $env:ACADLYTIC_V17_AUTHORIZED_SCHEMA = "acadlytic"
   mvn -f backend/pom.xml spring-boot:run
   ```
4. Confirm startup logs show `V17 Student Records preflight validation passed`, `Successfully applied 1 migration ... now at version v17`, and Hibernate `ddl-auto: validate` succeeds.
5. Clear the temporary authorization env vars (`ACADLYTIC_V17_CUTOVER_AUTHORIZED`, `ACADLYTIC_V17_AUTHORIZED_JDBC_URL`, `ACADLYTIC_V17_AUTHORIZED_SCHEMA`). Keep `FLYWAY_TARGET=17` only for V17-compatible runtime startup.
6. Run post-cutover SQL verification:
   ```sql
   SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'acadlytic'; -- expect 44
   SELECT version, success FROM acadlytic.flyway_schema_history ORDER BY installed_rank DESC LIMIT 3; -- expect 17, 1
   ```

### 4.3 Failure Recovery Procedure (MySQL DDL Implicit-Commit Aware)
Because MySQL `8.4.0` executes DDL (`CREATE TABLE`) with **implicit commits**, a partial V17 failure does **not** roll back earlier `CREATE TABLE` statements in `V17__student_records_and_enrollment_schema.sql` (and Flyway records `success = 0` in `flyway_schema_history`). Never attempt `flyway repair` over partially created V17 tables; restore cleanly from the verified V16 backup:
1. Stop the backend immediately.
2. Drop and recreate `acadlytic` cleanly (removing any partial V17 tables):
   ```sql
   DROP DATABASE acadlytic;
   CREATE DATABASE acadlytic CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
3. Restore `C:\Users\91846\Documents\dumps\acadlytic_pre_v17.sql` (after verifying SHA-256 `0760f5fce7ca0b3bc6726a4b2275a6e97c2d00afad43b0ae2a1ab83d3d543278`).
4. Verify `30` tables, `16` successful Flyway rows, and `0` V17 tables.
5. For code rollback to V16-compatible runtime, check out `638e895` (`git checkout 638e895`).

---

## 5. Readiness Verdict

**READY FOR CONTROLLED V17 CUTOVER (UPON OWNER AUTHORIZATION).**
- Git checkpoint `ba4e891` is cleanly committed on `main`.
- Original `acadlytic` remains untouched at V16 (`30` tables, `16` migrations).
- Verified V16 backup (`193,115` bytes, SHA-256 verified) and isolated MySQL `8.4.0` restore passed with `0` discrepancies.
