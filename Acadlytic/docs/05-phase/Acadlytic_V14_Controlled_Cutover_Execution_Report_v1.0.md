# Acadlytic — V14 Controlled Cutover Execution Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-06  
**Target Shared Database:** `127.0.0.1:3306/acadlytic`  
**Task Classification:** Authorized Controlled Shared Database Migration and Post-Cutover Verification  
**Permanent Runtime Baseline Update:** `NOT_AUTHORIZED` (`spring.flyway.target` remains `${FLYWAY_TARGET:13}`)  
**Final Execution Status:** `V14 CONTROLLED CUTOVER COMPLETE — READY FOR OWNER REVIEW AND RUNTIME BASELINE UPDATE AUTHORIZATION`

---

## 1. Executive Summary

Controlled Flyway **V14 (`V14__central_academic_catalog_and_adoption_schema.sql`)** migration on the shared development database (`127.0.0.1:3306/acadlytic`) has been executed and verified end-to-end:

- **E01–E07 All PASS:** Fresh preflight confirmed `MySQL 8.4.0` (`TAUFIQALI`, `lower_case_table_names=1`, `utf8mb4` / `utf8mb4_0900_ai_ci`) at V13 with zero active writers. The verified V13 backup (`154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`) was confirmed intact and fresh.
- **Controlled Migration Succeeded:** Using process-scoped authorization (`FLYWAY_TARGET=14`, `ACADLYTIC_V14_CUTOVER_AUTHORIZED=true`, `ACADLYTIC_V14_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3306/acadlytic`, `ACADLYTIC_V14_AUTHORIZED_SCHEMA=acadlytic`), Flyway validated V1–V13, passed `V14CentralAcademicPreflightCallback`, and applied V14 in `1.824s` (Flyway checksum `2079933386`, `success = 1`).
- **Schema & Data Preserved:** Post-cutover inspection confirmed `28` tables (`20` existing + `8` new empty V14 tables), `50` foreign keys, `244` indexes, `2` existing triggers, `0` failed migrations, `0` non-null `colleges.university_id` rows, `100%` matching row counts across all 19 non-Flyway tables, `100%` matching 6/6 `BIT_XOR(CRC32(...))` checksums, and preserved `collegeId=10` (`VERIF-P05-20261205`).
- **Runtime Verification with Auth Disabled:** Restarting the packaged backend with `FLYWAY_TARGET=14` and `ACADLYTIC_V14_CUTOVER_AUTHORIZED=false` validated all 14 migrations, passed Hibernate `ddl-auto=validate`, and reported `/actuator/health` `UP` and `/api/v1/health` `UP` (`CONNECTED`).

---

## 2. Execution Checklist Summary (E01–E07)

| Step | Description | Status | Evidence Summary |
| :--- | :--- | :---: | :--- |
| **E01** | Fresh Read-Only Preflight | **PASS** | `127.0.0.1:3306/acadlytic`, MySQL `8.4.0`, `TAUFIQALI`, `lower_case_table_names=1`, V1–V13 (`success=1`, `0` failed), `20` tables, `34` FKs, `163` indexes, `2` triggers, `0` partial V14 objects, V14 source & JAR SHA-256 `e60eb6d15e021885d769c583116e6a2d1683c212ab82289d422321076272bc64`, `0` active writers. |
| **E02** | Backup Integrity & Freshness | **PASS** | Backup exists (`154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`), matches all 20 E01 row counts and 6 checksums with zero intervening writers. |
| **E03** | Controlled Shared V14 Migration | **PASS** | `V14CentralAcademicPreflightCallback` passed; Flyway applied V14 in `00:01.824s`; checksum `2079933386`; `success=1`; Hibernate `ddl-auto=validate` succeeded; `Started AcadlyticApplication in 19.571s`. |
| **E04** | Post-Migration Schema Integrity | **PASS** | Flyway v14 (`14` entries, `0` failed), `28` tables (`8` new empty V14 tables), `50` FKs, `244` indexes, `2` triggers, `is_direct_adoption` & `uq_curricula_direct_template_adoption` verified. |
| **E05** | Existing Data Preservation | **PASS** | 19/19 non-Flyway table row counts and 6/6 `BIT_XOR(CRC32(...))` checksums match E01 100%; `collegeId=10`, Course `1`, Curriculum `1`, Semester `1`, and `16` registration affiliation strings preserved; `colleges.university_id` remains `NULL`. |
| **E06** | Backend Runtime Verification (Auth Disabled) | **PASS** | With `FLYWAY_TARGET=14` and `ACADLYTIC_V14_CUTOVER_AUTHORIZED=false`, Flyway validated 14 migrations (`00:00.049s`), Hibernate `ddl-auto=validate` succeeded, `/actuator/health` `UP`, `/api/v1/health` `UP` (`CONNECTED`). |
| **E07** | Configuration & Authorization Cleanup | **PASS** | Temporary backend processes terminated; no `FLYWAY_TARGET` or `ACADLYTIC_V14_*` vars persisted; `application.yml` defaults remain `FLYWAY_TARGET:13` and `cutover-authorized:false`; V13 backup preserved. |

---

## 3. Explicit Owner Authorization

- Conditionally authorized on 2026-12-06 for `127.0.0.1:3306/acadlytic` only, based on approved Module 5.5 Implementation Report v1.0, Consolidated Correction & Final Verification Report v1.1 (`13/13 PASS`), and V14 Controlled Cutover Preparation Report v1.0 (`8/8 PASS`).
- Permanent runtime baseline update (`spring.flyway.target` in `application.yml`) remains `NOT_AUTHORIZED`.

---

## 4. E01 — Fresh Read-Only Preflight & Discrepancy Clarifications

### 4.1 Verified Shared Database State (Pre-Migration)
- **Target:** `127.0.0.1:3306` / `acadlytic` (`MySQL 8.4.0`, `@@hostname = TAUFIQALI`, `lower_case_table_names = 1`, `utf8mb4` / `utf8mb4_0900_ai_ci`)
- **Flyway History:** `13` rows (`V1`–`V13`, all `success = 1`, `0` failed, `V14` absent)
- **Schema Inventory:** `20` tables, `34` FKs, `163` indexes, `2` triggers (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update`), `0` partial V14 tables/columns
- **V14 File & JAR Provenance:** Both `backend/src/main/resources/db/migration/V14__central_academic_catalog_and_adoption_schema.sql` and `BOOT-INF/classes/db/migration/V14__central_academic_catalog_and_adoption_schema.sql` inside `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` matched SHA-256 `e60eb6d15e021885d769c583116e6a2d1683c212ab82289d422321076272bc64`.

### 4.2 Clarification of Preparation Report v1.0 Discrepancies
1. **Six Checksum Results (Empty Table Handling):** All six selected-column `BIT_XOR(CRC32(...))` checksums were computed using `COALESCE(..., 0)`:
   - `chk_colleges = 2876632915` (`10` rows)
   - `chk_users = 34994203` (`12` rows)
   - `chk_courses = 61748967` (`1` row)
   - `chk_curricula = 1557117433` (`1` row)
   - `chk_subjects = 0` (`0` rows — empty table)
   - `chk_curriculum_subjects = 0` (`0` rows — empty table)
2. **Explanation of `non_null_affiliated_univ_names = 16` vs. `10` Colleges:**
   - `colleges` contains `10` rows (`total_colleges = 10`).
   - `college_registrations` contains `16` revision rows across those `10` distinct colleges (`total_registrations = 16`, `distinct_registered_colleges = 10`), because colleges can have multiple registration/resubmission revisions. All `16` registration rows carry a non-null `affiliated_university_name`.

---

## 5. E02 — Verified Backup Integrity and Freshness

- **Path:** `C:\Users\91846\Acadlytic_Backups\v14_cutover_prep_20261206_142000\acadlytic_v13_backup_20261206_142000.sql`
- **Size:** `154,391` bytes (verified readable)
- **SHA-256:** `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`
- **Freshness:** All 20 E01 row counts and all 6 deterministic checksums matched the P01/P03 backup baseline 100%, and `SHOW PROCESSLIST` showed zero intervening writers.

---

## 6. E03 — Controlled Shared V14 Migration Execution

### 6.1 Sanitized Process-Scoped Execution Command
```bat
set FLYWAY_TARGET=14
set ACADLYTIC_V14_CUTOVER_AUTHORIZED=true
set ACADLYTIC_V14_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3306/acadlytic
set ACADLYTIC_V14_AUTHORIZED_SCHEMA=acadlytic
set SPRING_DATASOURCE_URL=jdbc:mysql://127.0.0.1:3306/acadlytic?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
set SPRING_DATASOURCE_USERNAME=<REDACTED>
set SPRING_DATASOURCE_PASSWORD=<REDACTED>
java -jar backend\target\acadlytic-backend-0.0.1-SNAPSHOT.jar --server.port=18091 --app.scheduling.enabled=false --app.bootstrap.super-admin.enabled=false
```

### 6.2 Observed Execution Evidence
- `Successfully validated 14 migrations (execution time 00:00.060s)`
- `Current version of schema acadlytic: 13`
- `V14 Central Academic preflight validation passed for schema 'acadlytic'.`
- `Migrating schema acadlytic to version "14 - central academic catalog and adoption schema"`
- `Successfully applied 1 migration to schema acadlytic, now at version v14 (execution time 00:01.824s)`
- `Initialized JPA EntityManagerFactory for persistence unit 'default'` (Hibernate `ddl-auto=validate`)
- `Started AcadlyticApplication in 19.571 seconds`
- `/actuator/health` returned `{"status":"UP"}` before clean process termination.

---

## 7. E04 — Post-Migration Schema Integrity

- **Flyway State:** `installed_rank = 14`, `version = 14`, `script = V14__central_academic_catalog_and_adoption_schema.sql`, `checksum = 2079933386`, `success = 1`, `failed_migrations = 0`.
- **Table Count:** `28` (`20` existing + `8` new V14 tables, all with `0` rows: `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`, `academic_deviation_authorizations`).
- **Constraints & Indexes:** `50` foreign keys (`+16`), `244` indexes (`+81`), `2` preserved V6 triggers (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update`).
- **Generated Column & Index:** `curricula.is_direct_adoption` (`TINYINT(1)` stored generated expression) and `uq_curricula_direct_template_adoption` on `(course_id, source_central_curriculum_id, is_direct_adoption)` verified.

---

## 8. E05 — Existing Data Preservation (Pre vs. Post)

| Table / Metric | E01 Pre-V14 | E05 Post-V14 | Status |
| :--- | :---: | :---: | :---: |
| `flyway_schema_history` | 13 | 14 | Expected (+V14) |
| `audit_events` | 293 | 293 | Match |
| `auth_tokens` | 19 | 19 | Match |
| `college_correction_explanations` | 0 | 0 | Match |
| `college_correction_requests` | 2 | 2 | Match |
| `college_document_reviews` | 34 | 34 | Match |
| `college_registration_documents` | 49 | 49 | Match |
| `college_registrations` | 16 | 16 | Match |
| `colleges` | 10 | 10 | Match |
| `courses` | 1 | 1 | Match |
| `curricula` | 1 | 1 | Match |
| `curriculum_subjects` | 0 | 0 | Match |
| `elective_groups` | 0 | 0 | Match |
| `outbox_emails` | 35 | 35 | Match |
| `semesters` | 1 | 1 | Match |
| `spring_session` | 2 | 2 | Match |
| `spring_session_attributes` | 4 | 4 | Match |
| `subjects` | 0 | 0 | Match |
| `system_metadata` | 3 | 3 | Match |
| `users` | 12 | 12 | Match |
| `chk_colleges` | `2876632915` | `2876632915` | Match |
| `chk_users` | `34994203` | `34994203` | Match |
| `chk_courses` | `61748967` | `61748967` | Match |
| `chk_curricula` | `1557117433` | `1557117433` | Match |
| `chk_subjects` | `0` | `0` | Match (Empty) |
| `chk_curriculum_subjects` | `0` | `0` | Match (Empty) |

- **Preserved Reference Records:**
  - College `id=10`: `code=VERIF-P05-20261205`, `approval_status=APPROVED`, `status=ACTIVE`, `university_id=NULL` (`colleges_with_non_null_univ_id = 0`).
  - Course `id=1`: `college_id=10`, `code=NISM-TEST-2026-01`, `name=bca`, `central_course_id=NULL`, `source_university_id=NULL`.
  - Curriculum `id=1`: `college_id=10`, `course_id=1`, `version_number=1`, `version_label=2026`, `status=DRAFT`, `source_central_curriculum_id=NULL`.
  - Semester `id=1`: `college_id=10`, `curriculum_id=1`, `semester_number=1`, `name=Semester 1`.
  - `non_null_reg_affiliated_univ_names = 16` preserved.
- *Note: Deterministic `BIT_XOR(CRC32(...))` checksums cover selected structural/identity columns rather than complete full-row byte equivalence.*

---

## 9. E06 — Backend Runtime Verification with Authorization Disabled

- Started `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` on `--server.port=18092` with process-scoped `FLYWAY_TARGET=14`, `ACADLYTIC_V14_CUTOVER_AUTHORIZED=false`, blank authorized JDBC URL/schema, `--app.scheduling.enabled=false`, and `--app.bootstrap.super-admin.enabled=false`.
- **Observed Logs & Health:**
  - `Successfully validated 14 migrations (execution time 00:00.049s)`
  - `Current version of schema acadlytic: 14`
  - `Schema acadlytic is up to date. No migration necessary.`
  - `Initialized JPA EntityManagerFactory for persistence unit 'default'` (`ddl-auto=validate`)
  - `Started AcadlyticApplication in 17.609 seconds`
  - `GET /actuator/health` -> `{"status":"UP"}`
  - `GET /api/v1/health` -> `{"success":true,"message":"Platform is operational","data":{"environment":"dev","database":"CONNECTED",...,"status":"UP"}}`
- Process cleanly terminated after verification.

---

## 10. E07 — Configuration and Authorization Cleanup

- No migration-enabled or verification backend process remains running.
- No `FLYWAY_TARGET`, `ACADLYTIC_V14_CUTOVER_AUTHORIZED`, `ACADLYTIC_V14_AUTHORIZED_JDBC_URL`, or `ACADLYTIC_V14_AUTHORIZED_SCHEMA` values exist in the persistent environment.
- `application.yml` defaults remain `spring.flyway.target: ${FLYWAY_TARGET:13}` and `app.flyway.v14.cutover-authorized: ${ACADLYTIC_V14_CUTOVER_AUTHORIZED:false}`.
- Verified V13 backup (`acadlytic_v13_backup_20261206_142000.sql`) remains preserved.
- **Temporary Runtime Mismatch Notice:** The shared database is now at **V14**, while the permanent default `spring.flyway.target` in `application.yml` remains **13**. Updating the permanent runtime baseline to `14` requires separate owner authorization; normal backend startup without `FLYWAY_TARGET=14` is not yet updated.

---

## 11. Backup & Recovery Readiness, Warnings & Boundaries

- **Backup Preserved:** `C:\Users\91846\Acadlytic_Backups\v14_cutover_prep_20261206_142000\acadlytic_v13_backup_20261206_142000.sql` (`154,391` bytes, SHA-256 `8a2b439adbc957c14cb38c86b21cc258079c9d60d0968f688b2a6c0eabd13ad5`).
- **Non-Blocking Warnings:** MySQL 8.4 integer display-width deprecation warning (`Error Code: 1681`) during V14 DDL; Flyway 10 advisory notice for MySQL 8.4 vs 8.1.
- **Authorization Boundaries:** No `V1`–`V14` files modified, no `application.yml` edits, no dataset seeding, no affiliation reconciliation, no frontend work, no Master Context/roadmap/ADR updates, no Stage B resumption, and no Phase 05 closure performed.

**Verdict:** `V14 CONTROLLED CUTOVER COMPLETE — READY FOR OWNER REVIEW AND RUNTIME BASELINE UPDATE AUTHORIZATION`
