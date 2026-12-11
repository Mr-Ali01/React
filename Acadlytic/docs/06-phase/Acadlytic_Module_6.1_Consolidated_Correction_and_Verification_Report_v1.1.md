# Acadlytic — Module 6.1 Consolidated Correction & Verification Report v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Module 6.1 Implementation & Focused Verification Report v1.0 (`FLYWAY_TARGET: 16` preserved)  

---

## 1. Root Cause & Pre-Change Confirmation
- **Persistent Database Confirmation:** V17 has **not** been applied to persistent databases (`application.yml` remains at `spring.flyway.target: ${FLYWAY_TARGET:16}` and `app.flyway.v17.cutover-authorized: false`; no persistent DB mutations were performed).
- **Root Cause Identified:** In [V17__student_records_and_enrollment_schema.sql](file:///C:/React/Acadlytic/backend/src/main/resources/db/migration/V17__student_records_and_enrollment_schema.sql), `student_import_rows.row_number` used `ROW_NUMBER`, a MySQL 8.0+ reserved window-function keyword, causing Flyway V17 migration (`SQLSyntaxErrorException`, Error Code `1064`) to fail in both `V17StudentRecordsMigrationTest` and `AcademicYearIntegrationTest` (`ApplicationContext` startup).

---

## 2. Exact Changes Applied

1. **[V17__student_records_and_enrollment_schema.sql](file:///C:/React/Acadlytic/backend/src/main/resources/db/migration/V17__student_records_and_enrollment_schema.sql):**
   - Renamed `student_import_rows.row_number` → `import_row_number INT NOT NULL`.
   - Updated unique constraint `uq_sir_job_row` → `UNIQUE (job_id, import_row_number)`.
   - Audited all `14` V17 tables against MySQL 8.4.0 reserved keywords; no other reserved-identifier conflicts were found.
2. **[V17StudentRecordsMigrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/students/V17StudentRecordsMigrationTest.java):**
   - Updated the test `INSERT INTO colleges` seed to use the actual `colleges` columns (`id, name, code, approval_status, status`).
3. **[AcademicYearIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/students/AcademicYearIntegrationTest.java):**
   - Cleared `SecurityContextHolder` before `loginAs(...)` and encoded the test password with `passwordEncoder.encode("StrongPassphrase!2026")` so the `SUPER_ADMIN` `403` MockMvc check authenticates cleanly through `/api/v1/auth/login`.

---

## 3. Focused Backend Verification Results

Executed against fresh disposable Testcontainers MySQL instances (`mvn -f backend/pom.xml test "-Dtest=V17StudentRecordsMigrationTest,AcademicYearIntegrationTest"`):

| Test Class | Tests | Failures | Errors | Skipped | Result |
|---|---:|---:|---:|---:|---|
| `V17StudentRecordsMigrationTest` (MySQL `8.4.0`) | 1 | 0 | 0 | 0 | **PASS** |
| `AcademicYearIntegrationTest` (MySQL `8.0.36` Testcontainers) | 3 | 0 | 0 | 0 | **PASS** |
| **Total** | **4** | **0** | **0** | **0** | **BUILD SUCCESS** |

Verified behaviors include:
- Fail-closed V17 preflight guard (`cutoverAuthorized=false` and mismatched schema rejection).
- Clean `V16` → `V17` migration on MySQL `8.4.0`, `14/14` V17 tables created, Hibernate `validate` passing on V17 (and failing on V16 as expected), and `academic_years` `chk_ay_dates`, `chk_ay_closed_not_current`, and `uq_ay_current_college` constraints enforced.
- Academic Year lifecycle, optimistic `@Version` conflict detection, single-current-year concurrency serialization, tenant isolation, `SUPER_ADMIN` `403` denial, and audit logging.

---

## 4. Boundaries Preserved
- Default `spring.flyway.target` remains `16`; `app.flyway.v17.cutover-authorized` remains `false`.
- No persistent databases, `ACADLYTIC_MASTER_CONTEXT.md`, or Git commits were modified; frontend tests (`4/4 PASS`, `tsc -b` `0` errors, `vite build` `PASS` from v1.0) were not repeated.
