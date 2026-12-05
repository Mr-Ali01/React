# Acadlytic — V13 Controlled Database Cutover Execution Report v1.0

**Date:** 2026-12-05  
**Target Database:** `127.0.0.1:3306/acadlytic`  
**Database Engine:** MySQL Community Server `8.4.0` (`@@hostname = TAUFIQALI`, `@@lower_case_table_names = 1`)  
**Prior Schema Version:** `V12`  
**Current Schema Version:** `V13`  
**Final Execution Status:** `V13 CONTROLLED DATABASE CUTOVER COMPLETED — PENDING OWNER FINAL APPROVAL`

---

## 1. Executive Summary & Actual Execution Status

Controlled V12-to-V13 database cutover on `127.0.0.1:3306/acadlytic` **succeeded** under guardrails `CG-13-01` through `CG-13-05`:
1. **Isolated MySQL 8.4.0 Rehearsal (`CG-13-01`):** Verified backup integrity (`129,036` bytes, SHA-256 `7fe9e3a6db99b9b38e8e45d4c6b604896a65241abb7910b2a4cc8b3710ffef5e`), resolved a Linux-vs-Windows `lower_case_table_names` discrepancy in the disposable container, and executed `V13__academic_structure_schema.sql` via Flyway + `V13AcademicStructurePreflightCallback` + Hibernate `ddl-auto: validate` cleanly on `mysql:8.4.0` (`127.0.0.1:55377`).
2. **Fresh Shared Preflight (`CG-13-02`):** Confirmed `127.0.0.1:3306/acadlytic` (`MySQL 8.4.0`), write-quiescence (zero Acadlytic backend processes, port `8080` closed, zero other active DB sessions), `V1`–`V12` Flyway checksums matching, and 100% consistency with the verified V12 backup.
3. **Controlled Shared Cutover (`CG-13-03` & `CG-13-04`):** Executed V13 migration (`00:00.338s`) via `V13AcademicStructurePreflightCallback` and Hibernate `ddl-auto: validate` with process-scoped authorization.
4. **Post-Cutover Verification & Safe Startup (`CG-13-05`):** Confirmed 20 total tables (6 new empty academic tables, `V13` `success = 1`), 100% preservation of all existing V12 data and checksums, and clean normal `dev` backend startup on port `8080` with `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false` and `FLYWAY_TARGET=13` (`/actuator/health` -> `200 {"status":"UP"}`), followed by clean shutdown.

---

## 2. Formal Authorization Scope

Owner-authorized scope:
- Isolated MySQL 8.4.0 V13 migration rehearsal (`CG-13-01`).
- Fresh backup validity verification and fresh read-only shared database preflight (`CG-13-02`).
- Conditional shared V12-to-V13 migration (`CG-13-03`, `CG-13-04`).
- Immediate post-cutover schema and data integrity verification.
- Safe normal backend startup with V13 migration authorization disabled (`CG-13-05`).
- Prohibited and **NOT_EXECUTED**: destructive recovery, `flyway repair`, permanent `application.yml` edits, V1–V13 SQL edits, Master Context updates, Module 5.4 execution, or full regression testing.

---

## 3. Approved Preparation Baseline

Baseline from `docs/05-phase/Acadlytic_V13_Controlled_Cutover_Preparation_Report_v1.0.md`:
- Shared target: `127.0.0.1:3306/acadlytic` (`MySQL 8.4.0`, Flyway `V12`, `12` successful migrations, `0` failed, `14` tables, `0` V13 tables).
- Verified backup: `C:\Users\91846\Acadlytic_Backups\v13_cutover_prep_20261205_192600\acadlytic_v12_backup_20261205_192700.sql`.

---

## 4. Backup Integrity & Freshness Verification

- **File Exists & Readable:** `true`
- **File Size:** `129,036` bytes (matches expected `129036` bytes).
- **SHA-256 Checksum:** `7fe9e3a6db99b9b38e8e45d4c6b604896a65241abb7910b2a4cc8b3710ffef5e` (exact match).
- **Freshness vs. Shared DB:** All 14 table row counts, all 12 `flyway_schema_history` checksums, and all 4 deterministic `BIT_XOR(CRC32(...))` structural checksums (`2154997380` / `3839383184` / `3960680536` / `1201699536`) matched the shared DB pre-migration state 100%, confirming the backup was current.

---

## 5. Isolated MySQL 8.4.0 Environment Identity & Rehearsal Troubleshooting

### Initial Rehearsal Finding & Root Cause
- **Initial Container (`acadlytic-v13-rehearsal-20261205`, `127.0.0.1:49241`):** V13 Flyway migration and Hibernate `ddl-auto: validate` succeeded (`v13`, checksum `-724201971`, `00:00.476s`), confirming `127.0.0.1:49241` was isolated from `127.0.0.1:3306`. However, Spring Session's background cleanup task (`DELETE FROM SPRING_SESSION WHERE EXPIRY_TIME < ?`) logged `Table 'acadlytic.SPRING_SESSION' doesn't exist` every minute and kept the JVM alive.
- **Confirmed Root Cause:**
  1. Windows MySQL (`127.0.0.1:3306`, `TAUFIQALI`) runs with `@@lower_case_table_names = 1` (case-insensitive; stores `spring_session` lowercase), whereas Linux Docker `mysql:8.4.0` defaulted to `@@lower_case_table_names = 0` (case-sensitive), causing uppercase `SPRING_SESSION` queries to fail against restored `spring_session`.
  2. `JdbcIndexedSessionRepository` runs its own scheduled thread pool independent of `app.scheduling.enabled=false`.
- **Corrective Action (Isolated Rehearsal Only):** Removed `acadlytic-v13-rehearsal-20261205`, created a fresh disposable `mysql:8.4.0` container initialized with `--lower-case-table-names=1`, restored the verified V12 backup, disabled Spring Session cleanup (`SPRING_SESSION_JDBC_CLEANUP_CRON=-`), and used a bounded Node process runner that terminated the rehearsal JVM immediately after `Started AcadlyticApplication`.

### Final Isolated Rehearsal Environment Identity
- **Container Name:** `acadlytic-v13-rehearsal-lctn1-20261205` (removed after verification via `docker rm -f -v`)
- **Image:** `mysql:8.4.0`
- **Mapped Target:** `127.0.0.1:55377/acadlytic` (`@@hostname = fd435b0a2056`, `@@lower_case_table_names = 1`)

---

## 6. Isolated V12 Restoration Result

- Restored `acadlytic_v12_backup_20261205_192700.sql` into `127.0.0.1:55377` with exit code `0`, zero SQL errors.

---

## 7. Actual Isolated V13 Migration & Callback Evidence

- `Database: jdbc:mysql://127.0.0.1:55377/acadlytic (MySQL 8.4)`
- `Successfully validated 13 migrations (execution time 00:00.063s)`
- `Current version of schema acadlytic: 12`
- `V13 Academic Structure preflight validation passed for schema 'acadlytic'.`
- `Migrating schema acadlytic to version "13 - academic structure schema"`
- `Successfully applied 1 migration to schema acadlytic, now at version v13 (execution time 00:00.516s)`
- Zero `SPRING_SESSION` errors.

---

## 8. Isolated Schema & Hibernate Validation Results

- Hibernate `ddl-auto: validate` (`Initialized JPA EntityManagerFactory for persistence unit 'default'`) passed (`Started AcadlyticApplication in 11.893 seconds`).
- Verified in `127.0.0.1:55377/acadlytic`: `total_tables = 20`, `flyway_schema_history` `V13` (`checksum = -724201971`, `success = 1`), all 6 new tables `InnoDB` / `utf8mb4_unicode_ci` with `0` rows, `effective_code` (`STORED GENERATED`), `10` V13 FKs, `18` V13 CHECK constraints.

---

## 9. Fresh Shared Database Preflight

- **Identity (`127.0.0.1:3306/acadlytic`):** `MySQL 8.4.0`, `@@hostname = TAUFIQALI`, `@@lower_case_table_names = 1`.
- **Schema Baseline:** `14` tables, `V1`–`V12` `success = 1`, `0` failed migrations, all 6 V13 tables absent, `college_correction_explanations` present.

---

## 10. Actual V1–V12 Checksum Validation Evidence

- `flyway_schema_history` on `127.0.0.1:3306/acadlytic` matched the `V1`–`V12` checksums verified by Flyway `DbValidate` (`Successfully validated 13 migrations` during isolated rehearsal and `00:00.042s` during the controlled shared migration invocation).

---

## 11. Write-Quiescence Confirmation

- `information_schema.PROCESSLIST` on `127.0.0.1:3306/acadlytic`: only the read-only inspection session was present.
- Windows process check (`tasklist.exe` + `Get-CimInstance Win32_Process`): only one `java.exe` (PID `30424`, `redhat.java` IDE JDT Language Server) was running; zero Acadlytic backend processes; port `8080` returned `ECONNREFUSED`.

---

## 12. Final Recovery Backup Details

- **Path:** `C:\Users\91846\Acadlytic_Backups\v13_cutover_prep_20261205_192600\acadlytic_v12_backup_20261205_192700.sql`
- **Timestamp:** `2026-12-05T13:57:37.306Z` (`2026-12-05 19:27:37` local)
- **Size:** `129,036` bytes
- **SHA-256:** `7fe9e3a6db99b9b38e8e45d4c6b604896a65241abb7910b2a4cc8b3710ffef5e`

---

## 13. Shared Migration Command (Secrets Redacted)

Process-scoped environment variables (`CG-13-03`):
```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:mysql://127.0.0.1:3306/acadlytic?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:SPRING_DATASOURCE_USERNAME = "acadlytic_user"
$env:SPRING_DATASOURCE_PASSWORD = "<REDACTED>"
$env:FLYWAY_TARGET = "13"
$env:ACADLYTIC_V13_CUTOVER_AUTHORIZED = "true"
$env:ACADLYTIC_V13_AUTHORIZED_JDBC_URL = "jdbc:mysql://127.0.0.1:3306/acadlytic"
$env:ACADLYTIC_V13_AUTHORIZED_SCHEMA = "acadlytic"
$env:SPRING_MAIN_WEB_APPLICATION_TYPE = "none"
$env:APP_SCHEDULING_ENABLED = "false"
$env:SPRING_SESSION_JDBC_CLEANUP_CRON = "-"
$env:APP_BOOTSTRAP_SUPER_ADMIN_ENABLED = "false"
mvn -f backend/pom.xml spring-boot:run -o
```
*(Executed under a bounded Node wrapper that stopped the process cleanly immediately after `Started AcadlyticApplication`.)*

---

## 14. Actual Shared Migration & Callback Output

- `Database: jdbc:mysql://127.0.0.1:3306/acadlytic (MySQL 8.4)`
- `WARN: Flyway upgrade recommended: MySQL 8.4 is newer than this version of Flyway and support has not been tested. The latest supported version of MySQL is 8.1.`
- `Successfully validated 13 migrations (execution time 00:00.042s)`
- `Current version of schema acadlytic: 12`
- `V13 Academic Structure preflight validation passed for schema 'acadlytic'.`
- `Migrating schema acadlytic to version "13 - academic structure schema"`
- `Successfully applied 1 migration to schema acadlytic, now at version v13 (execution time 00:00.338s)`
- `Initialized JPA EntityManagerFactory for persistence unit 'default'` (Hibernate `ddl-auto: validate` passed)
- `Started AcadlyticApplication in 8.496 seconds` (Exit code `0`, total command duration `16s`)

---

## 15. Post-Migration Flyway History (`127.0.0.1:3306/acadlytic`)

- **Total rows:** `13` (`V1`–`V12` unchanged; `V13` added at `installed_rank = 13`, `description = academic structure schema`, `checksum = -724201971`, `success = 1`).
- **Failed migrations:** `0`.

---

## 16. Six-Table Academic Schema Verification

Verified read-only on `127.0.0.1:3306/acadlytic`:
- **Total Tables in `acadlytic`:** `20` (up from `14`).
- **New Tables (`InnoDB`, `utf8mb4_unicode_ci`, `0` rows each):** `courses`, `curricula`, `curriculum_subjects`, `elective_groups`, `semesters`, `subjects`.
- **Generated Column (`curriculum_subjects.effective_code`):** `coalesce(\`assignment_code\`,\`snapshot_subject_code\`)` (`STORED GENERATED`).
- **Constraints:** `10` V13 foreign key constraints (including composite tenant-safe FKs) and `18` V13 `CHECK` constraints.

---

## 17. Existing Schema & Data Preservation Comparison

| Table / Check | Pre-Migration (`V12`) | Post-Migration (`V13`) | Status |
| :--- | :---: | :---: | :---: |
| `audit_events` | `264` | `264` | PRESERVED |
| `auth_tokens` | `17` | `17` | PRESERVED |
| `college_correction_explanations` | `0` | `0` | PRESERVED |
| `college_correction_requests` | `2` | `2` | PRESERVED |
| `college_document_reviews` | `32` | `32` | PRESERVED |
| `college_registration_documents` | `47` | `47` | PRESERVED |
| `college_registrations` | `15` | `15` | PRESERVED |
| `colleges` | `9` | `9` | PRESERVED |
| `flyway_schema_history` | `12` | `13` | EXPECTED (+1 V13) |
| `outbox_emails` | `32` | `32` | PRESERVED |
| `spring_session` / `spring_session_attributes` | `0` / `0` | `0` / `0` | PRESERVED |
| `system_metadata` | `3` | `3` | PRESERVED |
| `users` | `11` | `11` | PRESERVED |
| `BIT_XOR(CRC32(...))` (`colleges`, `users`, `college_registrations`, `college_correction_requests`) | `2154997380` / `3839383184` / `3960680536` / `1201699536` | `2154997380` / `3839383184` / `3960680536` / `1201699536` | IDENTICAL |

---

## 18. CG-13-01 through CG-13-05 Compliance

- **CG-13-01:** Isolated `mysql:8.4.0` rehearsal passed prior to shared migration.
- **CG-13-02:** Fresh shared preflight, write-quiescence, checksum validation, and backup freshness passed.
- **CG-13-03:** Strict process-scoped target authorization (`127.0.0.1:3306/acadlytic`) used for cutover only.
- **CG-13-04:** Controlled V12-to-V13 migration executed once via Flyway + `V13AcademicStructurePreflightCallback`.
- **CG-13-05:** Authorization variables disabled (`ACADLYTIC_V13_CUTOVER_AUTHORIZED=false`, blank URL/schema); normal startup verified with process-scoped `FLYWAY_TARGET=13`.

---

## 19. Migration Authorization Cleanup

- No machine-wide or permanent authorization environment variables were set.
- `application.yml`, `application-dev.yml`, `application-prod.yml`, and `V1`–`V13` SQL files remain completely unmodified (`spring.flyway.target` default remains `12`; `cutover-authorized` default remains `false`).

---

## 20. Safe Normal Runtime Configuration

Process-scoped runtime configuration used for normal `dev` backend startup:
- `FLYWAY_TARGET=13`
- `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false`
- `ACADLYTIC_V13_AUTHORIZED_JDBC_URL=`
- `ACADLYTIC_V13_AUTHORIZED_SCHEMA=`
- `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` (from `application-dev.yml`)

---

## 21. Reusable PowerShell Backend Startup Commands

```powershell
$env:FLYWAY_TARGET = "13"
$env:ACADLYTIC_V13_CUTOVER_AUTHORIZED = "false"
$env:ACADLYTIC_V13_AUTHORIZED_JDBC_URL = ""
$env:ACADLYTIC_V13_AUTHORIZED_SCHEMA = ""
mvn -f C:\React\Acadlytic\backend\pom.xml spring-boot:run -o
```

---

## 22. Actual Backend Startup & Health Result

- **Database:** `jdbc:mysql://127.0.0.1:3306/acadlytic (MySQL 8.4)`
- **Flyway Validation:** `Successfully validated 13 migrations (execution time 00:00.041s)` -> `Current version of schema acadlytic: 13` -> `Schema acadlytic is up to date. No migration necessary.`
- **Hibernate Validation:** `Initialized JPA EntityManagerFactory for persistence unit 'default'`
- **Server:** `Tomcat started on port 8080 (http) with context path '/'` (`Started AcadlyticApplication in 8.228 seconds`)
- **Health Probe:** `GET http://127.0.0.1:8080/actuator/health` -> `200 {"status":"UP"}`
- **Process State After Verification:** **Stopped** cleanly after health check (port `8080` released).

---

## 23. Warnings, Deviations & Remaining Blockers

- **Flyway MySQL 8.4 Warning (Informational):** `Flyway upgrade recommended: MySQL 8.4 is newer than this version of Flyway and support has not been tested. The latest supported version of MySQL is 8.1.` — did not prevent clean validation or migration.
- **Hibernate Deprecation Warning (Informational):** `HHH90000025: MySQLDialect does not need to be specified explicitly using 'hibernate.dialect'`.
- **Remaining Blockers:** None.

---

## 24. Authorization Boundary Compliance

- `V1`–`V13` migration files: **UNMODIFIED**
- Permanent application configuration (`application*.yml`): **UNCHANGED**
- Master Context: **NOT_MODIFIED**
- Module 5.4: **NOT_STARTED**
- Destructive recovery / `flyway repair`: **NOT_PERFORMED**

---

## 25. Module 5.4 Handoff Readiness & Verification Matrix

| Check | Status |
| :--- | :---: |
| Backup integrity & SHA-256 verification (`CG-13-01`) | **PASS** |
| Isolated `mysql:8.4.0` (`lower_case_table_names=1`) V13 rehearsal (`CG-13-01`) | **PASS** |
| Fresh shared preflight, write-quiescence & Flyway validation (`CG-13-02`) | **PASS** |
| Controlled shared V12-to-V13 migration (`CG-13-03`, `CG-13-04`) | **PASS** |
| Post-cutover 6-table schema & existing data preservation | **PASS** |
| Safe `dev` backend startup (`FLYWAY_TARGET=13`, auth disabled) & `/actuator/health` (`CG-13-05`) | **PASS** |
| Module 5.4 / Full regression / Master Context updates | **NOT_EXECUTED** |

Shared database `127.0.0.1:3306/acadlytic` is now cleanly at **V13** and ready for owner final approval and subsequent Module 5.4 handoff.
