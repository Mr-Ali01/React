# Acadlytic — V13 Controlled Database Cutover Preparation Report v1.0

**Date:** 2026-12-05  
**Target Database:** `127.0.0.1:3306/acadlytic`  
**Expected / Verified Current Schema Version:** `V12`  
**Target Migration Version:** `V13` (`V13__academic_structure_schema.sql`)  
**Actual Shared Database Migration:** `NOT_AUTHORIZED` / `NOT_PERFORMED`  
**Final Preparation Status:** `V13 CONTROLLED CUTOVER PREPARATION COMPLETED — READY FOR OWNER MIGRATION AUTHORIZATION`

---

## 1. Executive Summary

Controlled cutover preparation for **Migration V13 (Academic Structure Schema Foundation)** has been completed against the shared development database (`127.0.0.1:3306/acadlytic`) without modifying any shared database records, migration files, source code, or authorization settings.

Key findings:
1. **Target Identity & V12 Baseline Confirmed:** `127.0.0.1:3306/acadlytic` is running **MySQL Community Server 8.4.0** (`@@hostname = TAUFIQALI`, `utf8mb4` / `utf8mb4_0900_ai_ci`) at **Flyway V12** with all 12 migrations (`V1`–`V12`) recorded as `success = 1`, zero failed entries, and all 6 V13 academic tables absent.
2. **Consistent Backup Verified:** A complete logical backup (`129,036` bytes, SHA-256 `7fe9e3a6db99b9b38e8e45d4c6b604896a65241abb7910b2a4cc8b3710ffef5e`) was created outside the Git repository using `mysqldump 8.4.0` (`--single-transaction --no-tablespaces --routines --triggers --events --databases acadlytic`).
3. **Isolated Restore Rehearsal Passed:** Restoring the backup into a disposable, isolated **MySQL 8.4.0** Docker container (`127.0.0.1:54983`, `acadlytic-v12-rehearsal-20261205`) succeeded with exit code `0`. Source-versus-restored comparisons matched 100% across all 14 table row counts, 24 foreign keys, 98 indexes, 2 triggers, zero orphan records, and deterministic `BIT_XOR(CRC32(...))` structural checksums. The rehearsal instance remained at **V12** and was removed after verification.
4. **Read-Only V13 Preflight Passed:** Prerequisite table `college_correction_explanations` exists, `colleges.id` is signed `BIGINT NOT NULL PRI` (`InnoDB`, `utf8mb4_unicode_ci`), no conflicting table or constraint names exist, `acadlytic_user` holds `ALL PRIVILEGES ON acadlytic.*`, and `67.29 GB` of disk space is free on `C:`.
5. **Important Cutover Configuration Detail:** `V13AcademicStructurePreflightCallback` compares host, port, and schema strictly between the active JDBC URL and `app.flyway.v13.authorized-jdbc-url`. Because `application-dev.yml` defaults `SPRING_DATASOURCE_URL` to `localhost:3306/acadlytic`, the authorized cutover invocation must explicitly set `SPRING_DATASOURCE_URL` to `jdbc:mysql://127.0.0.1:3306/acadlytic?...` alongside `ACADLYTIC_V13_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3306/acadlytic`.

---

## 2. Actual Shared Database Identity and MySQL Version

| Attribute | Verified Value |
| :--- | :--- |
| **Connection Target** | `127.0.0.1:3306` |
| **Active Schema (`DATABASE()`)** | `acadlytic` |
| **MySQL Server Version (`VERSION()`)** | `8.4.0` (`MySQL Community Server - GPL`) |
| **Server Hostname (`@@hostname`)** | `TAUFIQALI` |
| **Server Port (`@@port`)** | `3306` |
| **Server Data Directory (`@@datadir`)** | `C:\ProgramData\MySQL\MySQL Server 8.4\Data\` |
| **Schema Character Set / Collation** | `utf8mb4` / `utf8mb4_0900_ai_ci` |
| **Active Sessions During Inspection** | Only the read-only inspection session (`acadlytic_user`, no active app writers) |

---

## 3. Current Flyway Migration History

Queried read-only from `acadlytic.flyway_schema_history`:

| `installed_rank` | `version` | `description` | `script` | `checksum` | `installed_on` | `success` |
| :---: | :---: | :--- | :--- | :---: | :---: | :---: |
| 1 | 1 | init schema | `V1__init_schema.sql` | `-683798424` | 2026-11-17 19:50:18 | `1` |
| 2 | 2 | spring session jdbc | `V2__spring_session_jdbc.sql` | `-1294933548` | 2026-11-19 08:48:13 | `1` |
| 3 | 3 | auth core schema | `V3__auth_core_schema.sql` | `-1282294422` | 2026-11-19 08:48:14 | `1` |
| 4 | 4 | college registration schema | `V4__college_registration_schema.sql` | `1612136185` | 2026-11-25 18:54:12 | `1` |
| 5 | 5 | crd file purged at | `V5__crd_file_purged_at.sql` | `-1766672401` | 2026-11-25 18:54:12 | `1` |
| 6 | 6 | document level review | `V6__document_level_review.sql` | `-1501462205` | 2026-11-27 09:27:23 | `1` |
| 7 | 7 | add college profile fields | `V7__add_college_profile_fields.sql` | `-1391012821` | 2026-11-28 19:37:55 | `1` |
| 8 | 8 | college admin invitation | `V8__college_admin_invitation.sql` | `1593109696` | 2026-11-29 12:51:18 | `1` |
| 9 | 9 | add user contact phone | `V9__add_user_contact_phone.sql` | `-2047305035` | 2026-11-29 17:16:06 | `1` |
| 10 | 10 | tenant ownership role | `V10__tenant_ownership_role.sql` | `-2137551122` | 2026-11-30 22:08:40 | `1` |
| 11 | 11 | structured correction requests | `V11__structured_correction_requests.sql` | `934156028` | 2026-12-01 15:49:12 | `1` |
| 12 | 12 | structured correction v1 1 schema | `V12__structured_correction_v1_1_schema.sql` | `857720661` | 2026-12-02 20:32:30 | `1` |

- **Current Schema Version:** `12` (`V12`)
- **Failed / Inconsistent Entries:** None (`0`)
- **V13 Applied Status:** Absent (`NOT_APPLIED`)

---

## 4. V1–V13 Migration & Configuration Integrity Status

Inspected read-only in `backend/src/main/resources/` and `V13AcademicStructurePreflightCallback.java`:
- **Flyway Default Target (`application.yml`):** `spring.flyway.target: ${FLYWAY_TARGET:12}` (defaults to `12`).
- **V13 Authorization Defaults (`application.yml`):**
  - `app.flyway.v13.cutover-authorized: ${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}`
  - `app.flyway.v13.authorized-jdbc-url: ${ACADLYTIC_V13_AUTHORIZED_JDBC_URL:}`
  - `app.flyway.v13.authorized-schema: ${ACADLYTIC_V13_AUTHORIZED_SCHEMA:}`
- **Authorization Mechanism (`V13AcademicStructurePreflightCallback.java`):**
  - Hooks `BEFORE_EACH_MIGRATE` for version `"13"`.
  - Fails closed if `cutover-authorized` is `false`, or if `authorized-jdbc-url` / `authorized-schema` are blank.
  - Enforces single-host `jdbc:mysql://<host>:<port>/<schema>` parsing (`parseSingleHostMysqlTarget`) and requires exact equality of `(host, port, schema)` between `authorized-jdbc-url` and the live `Connection` URL, plus exact match with `SELECT DATABASE()`.
  - Verifies `college_correction_explanations` exists and all 6 V13 tables are absent.
- **Hibernate Schema Validation:** `spring.jpa.hibernate.ddl-auto: validate` in both `application-dev.yml` and `application-prod.yml`.
- **Migration Files V1–V13:** All 13 SQL scripts (`V1__init_schema.sql` through `V13__academic_structure_schema.sql`, `9,356` bytes for V13) are present and unmodified.

---

## 5. Backup Location, Size, Timestamp & SHA-256 Checksum

| Property | Value |
| :--- | :--- |
| **Backup File Path** | `C:\Users\91846\Acadlytic_Backups\v13_cutover_prep_20261205_192600\acadlytic_v12_backup_20261205_192700.sql` |
| **Creation Timestamp** | `2026-12-05T13:57:37.306Z` (`2026-12-05 19:27:37` local) |
| **File Size** | `129,036` bytes (~126.01 KB) |
| **SHA-256 Checksum** | `7fe9e3a6db99b9b38e8e45d4c6b604896a65241abb7910b2a4cc8b3710ffef5e` |
| **Redacted Backup Command** | `& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysqldump.exe" --host=127.0.0.1 --port=3306 --user=acadlytic_user --password=<REDACTED> --single-transaction --no-tablespaces --routines --triggers --events --databases acadlytic --default-character-set=utf8mb4 --set-gtid-purged=OFF --result-file="C:\Users\91846\Acadlytic_Backups\v13_cutover_prep_20261205_192600\acadlytic_v12_backup_20261205_192700.sql"` |
| **Execution Result** | Exit code `0` (`--no-tablespaces` used because `acadlytic_user` lacks global `PROCESS` privilege; InnoDB data, triggers, routines, events, and schema definitions dumped cleanly). |

---

## 6. Backup Verification Results

- Structural inspection of the dump file confirmed:
  - `14/14` `CREATE TABLE` statements present.
  - `2/2` `TRIGGER` definitions present (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update`).
  - Clean footer `-- Dump completed on 2026-12-05 19:27:37`.
- Full restoreability was proven via the isolated restore rehearsal (Section 8 & 9).

---

## 7. Isolated Restore Environment Identity

| Property | Value |
| :--- | :--- |
| **Container Name** | `acadlytic-v12-rehearsal-20261205` (disposable, removed after verification) |
| **Docker Image** | `mysql:8.4.0` (exact major/minor/patch match to shared `8.4.0` server) |
| **Connection Target** | `127.0.0.1:54983` (dynamically mapped host port; isolated from `3306`) |
| **Container Hostname (`@@hostname`)** | `d2c27718a570` |
| **Container Data Dir (`@@datadir`)** | `/var/lib/mysql/` (ephemeral container storage; zero shared volumes) |
| **Post-Rehearsal Schema Version** | `V12` (V13 **NOT_EXECUTED**) |

---

## 8. Actual Restore Rehearsal Results

- **Redacted Restore Command:**
  `& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" --default-character-set=utf8mb4 -h 127.0.0.1 -P 54983 -u root -p<REDACTED> -e "source C:/Users/91846/Acadlytic_Backups/v13_cutover_prep_20261205_192600/acadlytic_v12_backup_20261205_192700.sql"`
- **Execution Result:** Exit code `0`, zero SQL errors.
- **Cleanup:** Disposable container `acadlytic-v12-rehearsal-20261205` removed via `docker rm -f -v acadlytic-v12-rehearsal-20261205`.

---

## 9. Source-versus-Restored Database Integrity Comparison

| Check / Table | Shared Source (`127.0.0.1:3306`) | Restored Rehearsal (`127.0.0.1:54983`) | Match |
| :--- | :---: | :---: | :---: |
| **Schema Charset / Collation** | `utf8mb4` / `utf8mb4_0900_ai_ci` | `utf8mb4` / `utf8mb4_0900_ai_ci` | MATCH |
| **Flyway History Entries / Checksums** | 12 rows (`V1`–`V12`, all `success=1`) | 12 rows (`V1`–`V12`, exact checksums) | MATCH |
| **Foreign Keys / Indexes / Triggers** | `24` FKs / `98` Indexes / `2` Triggers | `24` FKs / `98` Indexes / `2` Triggers | MATCH |
| `audit_events` row count | `264` | `264` | MATCH |
| `auth_tokens` row count | `17` | `17` | MATCH |
| `college_correction_explanations` row count | `0` | `0` | MATCH |
| `college_correction_requests` row count | `2` | `2` | MATCH |
| `college_document_reviews` row count | `32` | `32` | MATCH |
| `college_registration_documents` row count | `47` | `47` | MATCH |
| `college_registrations` row count | `15` | `15` | MATCH |
| `colleges` row count | `9` (`ACTIVE: 7`, `PENDING_VERIFICATION: 2`) | `9` (`ACTIVE: 7`, `PENDING_VERIFICATION: 2`) | MATCH |
| `flyway_schema_history` row count | `12` | `12` | MATCH |
| `outbox_emails` row count | `32` | `32` | MATCH |
| `spring_session` / `spring_session_attributes` | `0` / `0` | `0` / `0` | MATCH |
| `system_metadata` row count | `3` | `3` | MATCH |
| `users` row count | `11` (`COLLEGE_ADMIN: 1`, `COLLEGE_OWNER: 9`, `SUPER_ADMIN: 1`) | `11` (`COLLEGE_ADMIN: 1`, `COLLEGE_OWNER: 9`, `SUPER_ADMIN: 1`) | MATCH |
| **Orphan FK Checks** (`users->colleges`, `regs->colleges`, `corr_req->regs`, `colleges->curr_reg`) | `0` / `0` / `0` / `0` | `0` / `0` / `0` / `0` | MATCH |
| **Deterministic Structural `BIT_XOR(CRC32(...))`** (`colleges`, `users`, `college_registrations`, `college_correction_requests`) | `2154997380` / `3839383184` / `3960680536` / `1201699536` | `2154997380` / `3839383184` / `3960680536` / `1201699536` | MATCH |

---

## 10. Read-Only V13 Preflight Results

All checks performed read-only against `127.0.0.1:3306/acadlytic`:
- **V12 Prerequisite (`college_correction_explanations`):** Present (`InnoDB`, `utf8mb4_unicode_ci`).
- **Expected 6 V13 Tables Absent:** Confirmed `0` rows returned for `courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects`.
- **Parent Column Compatibility (`colleges.id`):** `bigint` (signed), `IS_NULLABLE = NO`, `COLUMN_KEY = PRI`, `InnoDB`, `utf8mb4_unicode_ci` — matches `college_id BIGINT NOT NULL` and `REFERENCES colleges (id) ON DELETE RESTRICT` in `V13`.
- **Constraint Name Collisions:** Zero existing constraints in `acadlytic` collide with V13 FK/unique names (`fk_courses_college_id`, `uq_courses_id_college`, `fk_curricula_*`, `fk_semesters_*`, `fk_subjects_*`, `fk_eg_*`, `fk_cs_*`).
- **Existing Data Impact:** `V13__academic_structure_schema.sql` contains only `CREATE TABLE` and `CREATE INDEX` statements for the 6 new tables; it does not alter, delete, or overwrite any existing institutional, registration, correction, or authentication tables/data.
- **Privileges (`acadlytic_user@127.0.0.1`):** `GRANT ALL PRIVILEGES ON acadlytic.*` (includes `CREATE`, `INDEX`, `REFERENCES`, `ALTER`, `SELECT`, `INSERT`, `UPDATE`).
- **Disk Capacity:** `67.29 GB` free on `C:` (`475.44 GB` total).

---

## 11. Database Server Compatibility Findings

- **Server Version Difference:** Isolated Module 5.1/5.2 Testcontainers verification ran on **MySQL 8.0.36**, whereas the shared target database runs **MySQL 8.4.0**.
- **DDL Compatibility:** `V13__academic_structure_schema.sql` uses standard MySQL 8.0+ InnoDB features (`GENERATED ALWAYS AS (...) STORED`, `CHECK` constraints, `utf8mb4_unicode_ci`, composite FKs with `ON DELETE RESTRICT`), which are supported in MySQL 8.4.0.
- **Tooling Warning Risk:** Spring Boot `3.3.4` (`pom.xml`) manages Flyway 10.x and `mysql-connector-j`. Against MySQL `8.4.0`, Flyway `flyway-mysql` may emit a version-support warning if `8.4.0` exceeds its tested version matrix, though MySQL 8.x SQL execution remains compatible.
- **Unverified Runtime Execution on 8.4.0:** Because V13 execution was prohibited during preparation (including against the rehearsal container), V13 DDL + `V13AcademicStructurePreflightCallback` has **not** yet been executed at runtime against MySQL `8.4.0`.

---

## 12. Proposed Controlled Migration Procedure (Do Not Execute)

1. **Application Write-Quiescence:** Confirm no Spring Boot backend instances or admin scripts are connected to `127.0.0.1:3306/acadlytic` (`SELECT * FROM information_schema.PROCESSLIST WHERE DB = 'acadlytic';`).
2. **Fresh Backup & Preflight Validity:** If any writes occurred after this preparation, take a fresh `mysqldump --single-transaction --no-tablespaces --routines --triggers --events --databases acadlytic` backup and verify `flyway_schema_history` is still at `V12`.
3. **Target Identity Verification:** Confirm `SELECT VERSION(), DATABASE(), @@hostname, @@port;` returns `8.4.0`, `acadlytic`, `TAUFIQALI`, `3306`.
4. **Temporary Flyway Authorization Settings (one-shot environment variables for cutover invocation only):**
   - `SPRING_DATASOURCE_URL=jdbc:mysql://127.0.0.1:3306/acadlytic?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true`
   - `SPRING_DATASOURCE_USERNAME=acadlytic_user`
   - `SPRING_DATASOURCE_PASSWORD=<SECRET>`
   - `FLYWAY_TARGET=13`
   - `ACADLYTIC_V13_CUTOVER_AUTHORIZED=true`
   - `ACADLYTIC_V13_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3306/acadlytic`
   - `ACADLYTIC_V13_AUTHORIZED_SCHEMA=acadlytic`
   *(Note: Both `SPRING_DATASOURCE_URL` and `ACADLYTIC_V13_AUTHORIZED_JDBC_URL` must use `127.0.0.1:3306/acadlytic`, not `localhost`, because `V13AcademicStructurePreflightCallback` enforces exact host string equality.)*
5. **Proposed V12-to-V13 Migration Command:** Start the backend once with the above temporary environment variables (e.g., `mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=dev` or the packaged JAR) so Flyway runs `V13AcademicStructurePreflightCallback` -> `V13__academic_structure_schema.sql` -> Hibernate `ddl-auto: validate`.
6. **Expected Output:**
   - Log line: `V13 Academic Structure preflight validation passed for schema 'acadlytic'.`
   - Flyway migrates `acadlytic` from version `12` to `13` (`Successfully applied 1 migration to schema ... (execution time ...)`).
   - Hibernate `ddl-auto: validate` passes and Spring Boot starts cleanly.

---

## 13. Post-Cutover Verification & Safe Configuration

1. **Schema Verification:** Verify all 6 tables (`courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects`) exist with `InnoDB` and `utf8mb4_unicode_ci`, and `flyway_schema_history` shows `version = '13'`, `success = 1`.
2. **Existing Data Integrity Verification:** Re-run row counts and `BIT_XOR(CRC32(...))` checks on `colleges`, `users`, `college_registrations`, and `college_correction_requests` to confirm zero unintended changes.
3. **Safe Post-Cutover Flyway Configuration:**
   - Because `application.yml` currently defaults `spring.flyway.target: ${FLYWAY_TARGET:12}`, starting the backend normally after V13 is applied with `FLYWAY_TARGET=12` can cause Flyway target mismatch or block startup.
   - **Recommended post-cutover baseline update (owner-authorized):** Update `application.yml` default `spring.flyway.target` from `12` to `13` (or set `FLYWAY_TARGET=13` in runtime env) **while keeping `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false` and `ACADLYTIC_V13_AUTHORIZED_JDBC_URL` / `ACADLYTIC_V13_AUTHORIZED_SCHEMA` blank** so V13 remains locked against unintended re-execution while normal backend startup (`ddl-auto: validate`) succeeds.
4. **Backend Startup Verification:** Restart the backend with `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false` and `FLYWAY_TARGET=13` and verify `/actuator/health` is `UP`.

---

## 14. Recovery Procedure (If Migration Fails)

- **MySQL DDL Caveat:** MySQL `CREATE TABLE` / `CREATE INDEX` DDL statements cause implicit commits and are **not** transactionally rolled back on failure. A mid-script V13 failure may leave partial tables (e.g., `courses`, `curricula`) created while `flyway_schema_history` records a failed `V13` (`success = 0`) entry or no entry.
- **Recovery Steps:**
  1. Immediately stop the backend process and maintain write-quiescence.
  2. Inspect `flyway_schema_history` and `information_schema.TABLES` to determine which partial V13 tables exist.
  3. **Obtain separate owner authorization** before any destructive recovery (dropping partial V13 tables, `flyway repair`, or restoring the verified V12 backup `acadlytic_v12_backup_20261205_192700.sql` over `acadlytic`).
  4. Never run `flyway repair` or manual DDL cleanup without owner approval.

---

## 15. Remaining Risks or Blockers

- **No Material Preparation Blockers:** Backup, integrity verification, isolated 8.4.0 restore rehearsal, and read-only preflight all passed.
- **Residual Risk (Low):** V13 DDL + Flyway 10.x execution against **MySQL 8.4.0** (vs. tested 8.0.36) has not been executed at runtime yet due to the strict prohibition on running V13 during preparation.
- **Configuration Note:** Remember to pass `127.0.0.1` (not `localhost`) in `SPRING_DATASOURCE_URL` during the authorized cutover run to match `ACADLYTIC_V13_AUTHORIZED_JDBC_URL=jdbc:mysql://127.0.0.1:3306/acadlytic`.

---

## 16. Authorization Boundary Compliance & Verification Matrix

| Check | Status | Notes |
| :--- | :---: | :--- |
| Inspect V13 SQL, preflight callback & Flyway config | **PASS** | Unmodified; fail-closed defaults verified |
| Read-only inspection of `127.0.0.1:3306/acadlytic` | **PASS** | MySQL `8.4.0`, Flyway `V12`, 0 failed migrations |
| Complete V12 logical backup (`mysqldump 8.4.0`) | **PASS** | `129,036` bytes, SHA-256 verified |
| Isolated `mysql:8.4.0` restore rehearsal (`127.0.0.1:54983`) | **PASS** | Exit `0`, 100% schema/count/checksum match, stayed at `V12` |
| Read-only V13 preflight checks | **PASS** | V12 prereq present, 6 V13 tables absent, FKs/privileges/disk OK |
| Actual V13 execution on `127.0.0.1:3306/acadlytic` | **NOT_EXECUTED** | Prohibited until separate owner authorization |
| Actual V13 execution on rehearsal container | **NOT_EXECUTED** | Prohibited by preparation scope |

**Explicit Compliance Confirmations:**
- **Shared database V13 migration:** `NOT_PERFORMED`
- **Shared database records:** `NOT_MODIFIED`
- **Shared schema version:** `V12` (independently verified)
- **Migration authorization settings:** `UNCHANGED`
- **Master Context:** `NOT_MODIFIED`
- **Module 5.4:** `NOT_STARTED`
