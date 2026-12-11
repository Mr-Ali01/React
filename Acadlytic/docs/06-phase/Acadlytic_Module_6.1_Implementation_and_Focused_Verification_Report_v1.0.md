# Acadlytic — Module 6.1 Implementation & Focused Verification Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Module:** Phase 06 — Module 6.1 (`V17 Schema Foundation & Academic Years`)  
**Baseline:** Phase 05 `APPROVED & CLOSED` (`638e895`, MySQL `8.4.0`, Flyway `V16`, `30` tables)  

---

## 1. Implemented Changes

### 1.1 V17 Schema Foundation & Fail-Closed Preflight
- **[V17__student_records_and_enrollment_schema.sql](file:///C:/React/Acadlytic/backend/src/main/resources/db/migration/V17__student_records_and_enrollment_schema.sql):** Complete `14`-table Phase 06 DDL (`academic_years`, `course_batches`, `batch_sections`, `mentors`, `section_mentor_allocations`, `student_id_sequences`, `students`, `student_documents`, `student_enrollments`, `student_semester_enrollments`, `student_subject_allocations`, `student_lifecycle_events`, `student_import_jobs`, `student_import_rows`) with `ON DELETE RESTRICT`, composite tenant FKs, single-current-year generated column (`current_year_college_id`), College-wide Hall Ticket uniqueness (`uq_se_college_hall_ticket`), and immutable Student ID prefix uniqueness (`uq_sis_college_prefix`).
- **[V17StudentRecordsPreflightCallback.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/migration/V17StudentRecordsPreflightCallback.java):** Fail-closed Flyway `BEFORE_EACH_MIGRATE` callback requiring `app.flyway.v17.cutover-authorized=true`, single-host JDBC URL match, active schema match, `7` V16 prerequisite tables, and absence of all `14` V17 tables.
- **[application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml):** Added `app.flyway.v17.*` properties (`cutover-authorized: false` by default) while keeping `spring.flyway.target: ${FLYWAY_TARGET:16}`.

### 1.2 Academic Year Backend (`com.acadlytic.modules.students`)
- **Entity & Repository:** [AcademicYear.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/entity/AcademicYear.java), [AcademicYearStatus.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/entity/AcademicYearStatus.java), [AcademicYearRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/repository/AcademicYearRepository.java) (including `findByIdAndCollegeIdWithLock` and `hasOperationalReferences`).
- **DTOs:** `AcademicYearResponse`, `AcademicYearSummaryResponse`, `CreateAcademicYearRequest`, `UpdateAcademicYearRequest`, `AcademicYearVersionRequest`.
- **Service & Controller:** [AcademicYearService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/service/AcademicYearService.java) and [CollegeAcademicYearController.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/students/controller/CollegeAcademicYearController.java) exposing `/api/v1/college/academic-years` (`GET /summary`, `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `POST /{id}/set-current`, `POST /{id}/close`) restricted to `COLLEGE_OWNER` / `COLLEGE_ADMIN`, with `@Version` checks, `College`-first locking, date validation (`endDate >= startDate`), single-current-year clearing before promotion, closure protection for `isCurrent` / `CLOSED` years, code-edit lock when referenced, and [AuditEventType.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java) audit logging.

### 1.3 Academic Year Frontend
- **Types, API & Hooks:** [academicYears.ts](file:///C:/React/Acadlytic/frontend/src/types/academicYears.ts), [academicYearService.ts](file:///C:/React/Acadlytic/frontend/src/services/academicYearService.ts), [queryKeys.ts](file:///C:/React/Acadlytic/frontend/src/services/queryKeys.ts), [useAcademicYears.ts](file:///C:/React/Acadlytic/frontend/src/hooks/useAcademicYears.ts).
- **UI & Routing:** [AcademicYearsPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/academic/AcademicYearsPage.tsx) (summary KPI cards, search/status filters, pagination, View-only `Actions` column, Create modal, and Details modal with eligible Edit, Set as Current, and Close confirmation), wired into [navigation.ts](file:///C:/React/Acadlytic/frontend/src/config/navigation.ts) (`ca-academic-years` under College `Academic Structure` only) and [index.tsx](file:///C:/React/Acadlytic/frontend/src/routes/index.tsx) (`/college/academic/academic-years`).

---

## 2. V16 Runtime Compatibility Implications (Important)

- [application-dev.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application-dev.yml) configures `spring.jpa.hibernate.ddl-auto: validate`, while [application.yml](file:///C:/React/Acadlytic/backend/src/main/resources/application.yml) preserves `spring.flyway.target: ${FLYWAY_TARGET:16}` and `app.flyway.v17.cutover-authorized: false`.
- Because `AcademicYear` (`academic_years`) is now registered under `com.acadlytic.modules.students.entity`, booting the Spring Boot runtime against a **V16** database with `ddl-auto: validate` will fail Hibernate schema validation (`missing table [academic_years]`) until **V17** is authorized and applied to that environment.
- Existing persistent databases (`acadlytic`, `acadlytic_manual_verify`) were **not** mutated and remain at V16.

---

## 3. Focused Verification Results

| Check | Scope | Result | Notes |
|---|---|---|---|
| Backend Compile (`main` + `test`) | `341` main + `72` test Java files | **PASS** | Compiled cleanly with Java 21 |
| `V17StudentRecordsMigrationTest` | Fail-closed guard, V16→V17, Hibernate `validate`, 14 tables, `academic_years` constraints | **BLOCKED (Docker offline)** | `//./pipe/dockerDesktopLinuxEngine` unavailable (`Docker Desktop` not running) |
| `AcademicYearIntegrationTest` | Lifecycle, single-current concurrency, stale version, tenant isolation, `SUPER_ADMIN` `403` | **BLOCKED (Docker offline)** | Requires Docker Desktop for Testcontainers MySQL |
| Frontend Focused Tests | [academic-years.test.tsx](file:///C:/React/Acadlytic/frontend/src/test/academic-years.test.tsx) (`4` tests) | **4/4 PASS** | Summary cards, View-only actions, date validation, Set Current/Close, nav scope |
| Frontend TypeScript (`npx tsc -b`) | All frontend TS projects | **0 errors (PASS)** | — |
| Frontend Production Build (`npm run build`) | `tsc && vite build` | **PASS** | `dist/` built cleanly |

---

## 4. Limitations & Next Steps Before Manual Acceptance

1. **Docker Desktop Required for Backend Testcontainers Verification:** Start Docker Desktop and execute:
   ```powershell
   mvn -f backend/pom.xml test "-Dtest=V17StudentRecordsMigrationTest,AcademicYearIntegrationTest"
   ```
2. **Manual Acceptance Checklist (after V17 cutover to an isolated DB):**
   - Verify `SUPER_ADMIN` receives `403` on `/api/v1/college/academic-years` and does not see Academic Years in navigation.
   - Create two Academic Years as `COLLEGE_OWNER` / `COLLEGE_ADMIN`, verify invalid date range rejection, and confirm only one year is `Current`.
   - Open Details via `View`, test `Set as Current`, verify `Close Academic Year` blocks closing the current year and succeeds for a non-current year.
   - Confirm closed years cannot be edited or set as current.
