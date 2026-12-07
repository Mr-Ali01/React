# Acadlytic — V14 Controlled Cutover Preparation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-06  
**Target Shared Database:** `127.0.0.1:3306/acadlytic`  
**Expected / Verified Current Schema Version:** `V13`  
**Target Migration Version:** `V14` (`V14__central_academic_catalog_and_adoption_schema.sql`)  
**Shared V14 Migration Execution:** `NOT_AUTHORIZED` / `NOT_EXECUTED`  
**Final Preparation Status:** `V14 CONTROLLED CUTOVER PREPARATION COMPLETE — READY FOR EXPLICIT SHARED MIGRATION AUTHORIZATION`

---

## 1. Executive Summary

Controlled cutover preparation for **Migration V14 (Central Academic Catalog & Adoption Schema)** has been completed against `127.0.0.1:3306/acadlytic` in full compliance with all authorization boundaries:

- **P01–P08 All PASS:** The shared database is healthy at **MySQL 8.4.0** (`lower_case_table_names = 1`, `utf8mb4` / `utf8mb4_0900_ai_ci`) and **Flyway V13** (`20` tables, `34` foreign keys, `163` indexes, `2` triggers, `0` failed migrations).
- **Verified Backup & Restore:** A complete logical backup (`154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`) was created outside the Git repository and successfully restored into a disposable **MySQL 8.4.0** container (`acadlytic-v14-prep-20261206`, `127.0.0.1:55693`) with 100% matching table counts, foreign keys, indexes, triggers, and `BIT_XOR(CRC32(...))` checksums.
- **Fail-Closed Authorization Verified:** All 5 negative test cases (disabled authorization, missing target, `localhost` vs `127.0.0.1` mismatch, wrong schema, and partial V14 schema) rejected before DDL execution.
- **Isolated V14 Rehearsal & Backend Runtime Verified:** Authorized isolated migration (`V13 -> V14`) succeeded in `2.045s` (`28` tables, `0` rows in new V14 tables, `0` non-null `colleges.university_id` guesses, `100%` existing row-count and checksum preservation). The packaged backend (`acadlytic-backend-0.0.1-SNAPSHOT.jar`) started cleanly against the migrated V14 schema with Hibernate `ddl-auto=validate`, `/actuator/health` `UP`, and `/api/v1/health` `UP`, including subsequent restart with `app.flyway.v14.cutover-authorized=false`.
- **Shared Database Untouched:** Final P08 inspection confirmed `127.0.0.1:3306/acadlytic` remains at **V13** with `20` tables and identical row counts and checksums.

---

## 2. Preparation Checklist Summary (P01–P08)

| Step | Description | Status | Evidence Summary |
| :--- | :--- | :---: | :--- |
| **P01** | Shared Database Preflight | **PASS** | MySQL `8.4.0`, `lower_case_table_names=1`, Flyway V1–V13 (`success=1`, `0` failed), `20` tables, `34` FKs, `163` indexes, `2` triggers, `0` active writers. |
| **P02** | Backup Creation | **PASS** | `mysqldump 8.4.0` exit `0`, `154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`, `20` `CREATE TABLE` statements. |
| **P03** | Backup Restoration | **PASS** | Restored to isolated MySQL `8.4.0` (`127.0.0.1:55693`, `acadlytic-v14-prep-20261206`) with `RESTORE_EXIT=0`; 20/20 row counts, FKs, indexes, triggers, and 6/6 checksums matched. |
| **P04** | Fail-Closed Authorization Verification | **PASS** | Cases A–E all rejected pre-DDL by `V14CentralAcademicPreflightCallback`; isolated `acadlytic` remained at V13 (`20` tables). |
| **P05** | Isolated Migration Rehearsal | **PASS** | Authorized V14 migration succeeded (`00:02.045s`), Flyway `version=14`, checksum `2079933386`, `success=1`. |
| **P06** | Post-Migration Integrity | **PASS** | `28` tables (`8` new empty V14 tables + `20` existing), extended columns & `uq_curricula_direct_template_adoption` verified, all 19 non-Flyway table counts & 6/6 checksums unchanged. |
| **P07** | Backend Runtime Verification | **PASS** | Spring Boot started with Hibernate `ddl-auto=validate`, `/actuator/health` `UP`, `/api/v1/health` `UP`, and restarted cleanly with `cutover-authorized=false`. |
| **P08** | Shared Database Non-Mutation | **PASS** | Shared `127.0.0.1:3306/acadlytic` remains at `V13` (`20` tables, `13` Flyway rows, identical row counts and checksums); default `spring.flyway.target` remains `13`. |

---

## 3. Approved Module 5.5 Baseline

- `docs/05-phase/Acadlytic_Phase_05_Central_Academic_Management_Refinement_Plan_v1.1.md`
- `docs/05-phase/Acadlytic_Module_5.5_Central_Academic_Backend_Implementation_Report_v1.0.md`
- `docs/05-phase/Acadlytic_Module_5.5_Consolidated_Correction_and_Final_Verification_Report_v1.1.md` (`13/13 PASS` focused verification; `mvn.cmd -f backend/pom.xml package -DskipTests -o` `BUILD SUCCESS`).

---

## 4. P01 — Shared Database Preflight

- **Connection Target:** `127.0.0.1:3306` / `acadlytic`
- **MySQL Version:** `8.4.0` (`@@hostname = TAUFIQALI`, `@@port = 3306`, `@@lower_case_table_names = 1`, `utf8mb4` / `utf8mb4_0900_ai_ci`)
- **Active Writers:** None (`SHOW PROCESSLIST` showed only the read-only `acadlytic_user` inspection session).
- **Flyway History:** `13` rows (`V1`–`V13`), all `success = 1`, `0` failed entries, `V14` absent.
- **Schema Objects:** `20` InnoDB tables, `34` foreign keys, `163` indexes, `2` triggers (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update` on `college_document_reviews`), `0` views, `0` routines.
- **V14 Migration File:** `backend/src/main/resources/db/migration/V14__central_academic_catalog_and_adoption_schema.sql`
  - **SHA-256:** `e60eb6d15e021885d769c583116e6a2d1683c212ab82289d422321076272bc64`
- **Default Configuration (`application.yml`):**
  - `spring.flyway.target: ${FLYWAY_TARGET:13}`
  - `app.flyway.v14.cutover-authorized: ${ACADLYTIC_V14_CUTOVER_AUTHORIZED:false}`
  - `app.flyway.v14.authorized-jdbc-url: ${ACADLYTIC_V14_AUTHORIZED_JDBC_URL:}`
  - `app.flyway.v14.authorized-schema: ${ACADLYTIC_V14_AUTHORIZED_SCHEMA:}`

---

## 5. P02 — Backup Creation Evidence

| Attribute | Value |
| :--- | :--- |
| **Backup File Path** | `C:\Users\91846\Acadlytic_Backups\v14_cutover_prep_20261206_142000\acadlytic_v13_backup_20261206_142000.sql` |
| **Timestamp** | `2026-12-06` (`14:20` local) |
| **File Size** | `154,391` bytes |
| **SHA-256** | `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5` |
| **Tool Version** | `mysqldump Ver 8.4.0 for Win64 on x86_64 (MySQL Community Server - GPL)` |
| **Sanitized Command** | `"C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqldump.exe" --host=127.0.0.1 --port=3306 --user=acadlytic_user --single-transaction --no-tablespaces --routines --triggers --events --databases acadlytic --default-character-set=utf8mb4 --set-gtid-purged=OFF --result-file="<BACKUP_FILE>"` |
| **Exit Status** | `0` (`20` `CREATE TABLE` statements verified; stored outside Git repository) |

---

## 6. P03 — Isolated Restoration Verification

- **Disposable Container:** `acadlytic-v14-prep-20261206` (`mysql:8.4.0`, `--lower-case-table-names=1 --log-bin-trust-function-creators=1 --character-set-server=utf8mb4 --collation-server=utf8mb4_0900_ai_ci`, dynamic port `127.0.0.1:55693`, isolated credentials).
- **Restore Exit Status:** `0` (`RESTORE_EXIT=0`).
- **Verification Coverage:** Compared table counts (`20`), foreign keys (`34`), indexes (`163`), triggers (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update`), Flyway history (`max_ver=13`, `rows=13`), all 20 application table row counts, `collegeId=10`, `non_null_affiliated_univ_names=16`, and 6 deterministic `BIT_XOR(CRC32(...))` checksums (`colleges`, `users`, `courses`, `curricula`, `subjects`, `curriculum_subjects`). All matched 100% (selected-column checksum coverage, not byte-for-byte full-row dump diff).

---

## 7. P04 — Fail-Closed Authorization Test Results

All 5 negative tests executed against disposable isolated MySQL (`127.0.0.1:55693`) using `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` with `--spring.flyway.target=14`:

- **Case A (Authorization Disabled, `cutover-authorized=false`):** Rejected pre-DDL: `FlywayException: V14 migration aborted (fail-closed): app.flyway.v14.cutover-authorized is false.`
- **Case B (Missing Authorized Target, blank URL/schema):** Rejected pre-DDL: `FlywayException: V14 migration aborted (fail-closed): authorized JDBC URL and authorized schema must both be explicitly configured.`
- **Case C (Incorrect JDBC URL, `localhost` vs `127.0.0.1`):** Rejected pre-DDL: `FlywayException: V14 migration aborted (fail-closed): connection target [jdbc:mysql://127.0.0.1:55693/acadlytic] does not match authorized target [jdbc:mysql://localhost:55693/acadlytic].`
- **Case D (Incorrect Authorized Schema, `wrong_schema`):** Rejected pre-DDL: `FlywayException: V14 migration aborted (fail-closed): active schema [acadlytic] does not match authorized schema [wrong_schema].`
- **Case E (Invalid Precondition, partial V14 `universities` table in `acadlytic_case_e`):** Rejected pre-DDL: `FlywayException: V14 preflight abort: table universities already exists.`
- **Post-P04 Isolated DB Check:** `max_ver = 13`, `rows_cnt = 13`, `table_count = 20`.

---

## 8. P05 & P06 — Isolated V14 Migration Rehearsal & Post-Migration Integrity

- **P05 Sanitized Invocation:** `java -jar backend\target\acadlytic-backend-0.0.1-SNAPSHOT.jar --server.port=18089 --app.scheduling.enabled=false --app.bootstrap.super-admin.enabled=false --spring.flyway.target=14 "--spring.datasource.url=jdbc:mysql://127.0.0.1:55693/acadlytic?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true" --spring.datasource.username=<REDACTED> --spring.datasource.password=<REDACTED> --app.flyway.v14.cutover-authorized=true --app.flyway.v14.authorized-jdbc-url=jdbc:mysql://127.0.0.1:55693/acadlytic --app.flyway.v14.authorized-schema=acadlytic`
- **P05 Migration Log Evidence:**
  - `Successfully validated 14 migrations (execution time 00:00.064s)`
  - `V14 Central Academic preflight validation passed for schema 'acadlytic'.`
  - `Successfully applied 1 migration to schema acadlytic, now at version v14 (execution time 00:02.045s)`
  - Rehearsed Flyway checksum: `2079933386` (`success = 1`).
  - Non-blocking MySQL 8.4 DDL warning: `Integer display width is deprecated and will be removed in a future release (Error Code: 1681)`.
- **P06 Integrity Results:**
  - Total tables: `28` (`20` existing + `8` new V14 tables: `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`, `academic_deviation_authorizations`, all `0` rows).
  - Extended columns verified on `colleges`, `courses`, `curricula` (including generated column `is_direct_adoption` and unique index `uq_curricula_direct_template_adoption`), `subjects`, and `curriculum_subjects`.
  - `colleges_with_non_null_univ_id = 0` (no affiliation guessed); `non_null_affiliated_univ_names = 16`; `collegeId=10` (`VERIF-P05-20261205`, `APPROVED`, `ACTIVE`) preserved.

### Pre/Post Table Row-Count & Checksum Comparison

| Table / Checksum | P01 Shared V13 | P03 Restored V13 | P06 Isolated V14 | P08 Shared V13 (Final) |
| :--- | :---: | :---: | :---: | :---: |
| `flyway_schema_history` | 13 | 13 | 14 | 13 |
| `audit_events` | 293 | 293 | 293 | 293 |
| `auth_tokens` | 19 | 19 | 19 | 19 |
| `college_correction_explanations` | 0 | 0 | 0 | 0 |
| `college_correction_requests` | 2 | 2 | 2 | 2 |
| `college_document_reviews` | 34 | 34 | 34 | 34 |
| `college_registration_documents` | 49 | 49 | 49 | 49 |
| `college_registrations` | 16 | 16 | 16 | 16 |
| `colleges` | 10 | 10 | 10 | 10 |
| `courses` | 1 | 1 | 1 | 1 |
| `curricula` | 1 | 1 | 1 | 1 |
| `curriculum_subjects` | 0 | 0 | 0 | 0 |
| `elective_groups` | 0 | 0 | 0 | 0 |
| `outbox_emails` | 35 | 35 | 35 | 35 |
| `semesters` | 1 | 1 | 1 | 1 |
| `spring_session` | 2 | 2 | 2 | 2 |
| `spring_session_attributes` | 4 | 4 | 4 | 4 |
| `subjects` | 0 | 0 | 0 | 0 |
| `system_metadata` | 3 | 3 | 3 | 3 |
| `users` | 12 | 12 | 12 | 12 |
| `chk_colleges` | `2876632915` | `2876632915` | `2876632915` | `2876632915` |
| `chk_users` | `34994203` | `34994203` | `34994203` | `34994203` |
| `chk_courses` | `61748967` | `61748967` | `61748967` | `61748967` |
| `chk_curricula` | `1557117433` | `1557117433` | `1557117433` | `1557117433` |

---

## 9. P07 — Isolated Backend Runtime Verification

- **Initial Migrated Startup (Port `18089`):** `Started AcadlyticApplication in 19.424 seconds`; `/actuator/health` returned `{"status":"UP"}`; `/api/v1/health` returned `{"success":true,...,"data":{"database":"CONNECTED",...,"status":"UP"}}`.
- **Post-Cutover Restart with V14 Auth Disabled (Port `18090`, `--app.flyway.v14.cutover-authorized=false --spring.flyway.target=14`):**
  - `Successfully validated 14 migrations (execution time 00:00.072s)`
  - `Current version of schema acadlytic: 14`
  - `Schema acadlytic is up to date. No migration necessary.`
  - Hibernate `ddl-auto=validate` succeeded; `Started AcadlyticApplication in 17.609 seconds`; `/actuator/health` returned `{"status":"UP"}`.
- All isolated backend processes were cleanly terminated after verification.

---

## 10. P08 — Shared Database Non-Mutation Evidence

- Final read-only query against `127.0.0.1:3306/acadlytic` confirmed `max_ver = 13`, `flyway_rows = 13`, `table_count = 20`, `collegeId = 10` intact, and all 20 row counts and 6 checksums identical to P01.
- `application.yml` retains `spring.flyway.target: ${FLYWAY_TARGET:13}` and `app.flyway.v14.cutover-authorized: ${ACADLYTIC_V14_CUTOVER_AUTHORIZED:false}`.
- `V1`–`V13` migration files and `V14` source remained untouched throughout preparation.

---

## 11. Recovery Readiness

- **Verified Backup:** `C:\Users\91846\Acadlytic_Backups\v14_cutover_prep_20261206_142000\acadlytic_v13_backup_20261206_142000.sql` (`154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`), verified via P03 isolated restoration.
- **Failure Handling Protocol:** Because MySQL DDL commits implicitly, a partially failed V14 migration cannot be assumed to roll back transactionally. If a future shared V14 migration fails: (1) stop all application writers immediately, (2) preserve diagnostic logs and schema state for investigation, (3) do not run `flyway repair` or delete `flyway_schema_history` rows automatically, and (4) obtain explicit project-owner authorization before executing destructive database restoration from the verified V13 backup.

---

## 12. Recorded Limitations, Warnings & Cleanup

- **Preserved Module 5.5 Limitations:** University deactivation vs. adoption race, Central Curriculum archival vs. adoption race, full registration submission-to-approval University association, and historical test fixture updates remain deferred to Module 5.8 as documented.
- **Cleanup Executed:** Stopped and removed disposable backend processes (`task-3136`, `task-3151`) and disposable container `acadlytic-v14-prep-20261206`; preserved verified backup `acadlytic_v13_backup_20261206_142000.sql`. Shared MySQL service and data files were untouched.

---

## 13. Authorization Boundary Compliance & Final Verdict

- **Shared Database:** `V13`, `UNMODIFIED`.
- **Default Flyway Target:** `13`.
- **V14 Shared Migration:** `NOT_EXECUTED`.
- **Dataset Seeding:** `NOT_PERFORMED`.
- **Master Context / Stage B:** `NOT_MODIFIED` / `ON_HOLD`.

**Verdict:** `V14 CONTROLLED CUTOVER PREPARATION COMPLETE — READY FOR EXPLICIT SHARED MIGRATION AUTHORIZATION`
