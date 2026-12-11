# Acadlytic — Phase 06 Scope, Dependency Inspection & Recommended Module Breakdown Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Phase 05 `APPROVED & CLOSED` (`2026-12-10`, Git checkpoint `638e895`, MySQL `8.4.0`, Flyway `V16`)  
**Phase 06 Status:** `NOT_STARTED` (Read-Only Inspection Complete)  
**Approved Business Decisions:** `BD-06-01` through `BD-06-18`  

---

## 1. Current Repository & Phase 06 Baseline

- **Backend (`backend/src/main/java/com/acadlytic/modules/`):** Active modules are `academic`, `auth`, `colleges`, and `outbox`. No `students` module, entities, repositories, services, or controllers exist.
- **Database (`V1`–`V16`):** `30` base tables, `16` successful Flyway migrations, `application.yml` default `spring.flyway.target: ${FLYWAY_TARGET:16}`. No `academic_years`, `batches`, `sections`, `mentors`, or `students` tables exist.
- **Frontend (`frontend/src/pages/`):** Active page folders are `academic`, `admin`, `auth`, `college`, and `dashboard`. No Student or Enrollment pages exist.
- **Navigation Placeholders (`frontend/src/config/navigation.ts` lines 295–303):** `COLLEGE_ADMIN_APPROVED_NAV_GROUPS` already reserves `Students` (`ca-students`, `available: false`) with children `Student Directory` (`/college/students`) and `Enrollments` (`/college/students/enrollments`).

---

## 2. Existing Reusable Implementation & Identified Gaps

### 2.1 Reusable Infrastructure Confirmed in Repository
- **Tenant Locking, Normalization & Audit:** `AcademicTenantSupport` (`backend/src/main/java/com/acadlytic/modules/academic/service/AcademicTenantSupport.java`) provides `requireEligibleCollegeForRead()`, `requireLockedEligibleCollege()`, `verifyExpectedVersion(...)`, code/text normalization, and `recordAudit(...)` (`AuditEventService` + `AuditEventType`).
- **Role & Route Security:** `CollegeAccessGuard`, `SecurityContextService`, `ProtectedRoute`, `RoleGuard` (`COLLEGE_OWNER`, `COLLEGE_ADMIN`), `CollegeApprovalGuard`, and `SpaCsrfTokenRequestHandler` (CSRF mandatory on all state-changing routes).
- **Pagination & Error Envelope:** `PageResponse<T>` (`com.acadlytic.common.dto.PageResponse`) and `AppException` (`GlobalExceptionHandler`).
- **Elective Feasibility & Validation:** `ElectiveFeasibilityValidator` (`modules/academic/service/ElectiveFeasibilityValidator.java`) provides exact hundredths-precision credit/count validation bounds.
- **Secure Document Storage:** `LocalFileSystemDocumentStorageService` and `DocumentValidator` (`modules/colleges/service/`) support outside-webroot storage, magic-byte/MIME validation, and transaction-rollback cleanup (`DocumentStorageCompensationHandler`), reusable for Student documents (`BD-06-12`) and bulk import file staging (`BD-06-11`).

### 2.2 Identified Gaps
1. **Spreadsheet Libraries Missing (`backend/pom.xml`):** Neither Apache POI (`poi-ooxml`) nor OpenCSV is currently declared in `backend/pom.xml`. Both must be added (with owner dependency approval) for `BD-06-11` XLSX/CSV template generation and parsing.
2. **Older Spec/Roadmap Drift (`roadmap.md`, `tasks.md`, `student-management.md`):**
   - Older docs reference `program_id` / `programs` and `COLLEGE_ADMIN`-only access. Actual Phase 05 uses `courses`, `curricula`, `semesters`, `elective_groups`, `curriculum_subjects`, and `COLLEGE_OWNER` + `COLLEGE_ADMIN` roles (`V10` / `ADR-20`).
   - `STUDENT` and `ACADEMIC_STAFF` logins remain **Post-MVP** (Phases 15–16); `SUPER_ADMIN` must not directly manage College Student personal records (`BD-06-17`).
3. **Operational Curriculum Usage Stub:** `DefaultCurriculumUsageCheckService` (`modules/academic/service/DefaultCurriculumUsageCheckService.java`) currently returns `false` unconditionally for `CurriculumUsageCheckPort.hasOperationalUsage(collegeId, curriculumId)`.

---

## 3. Phase 05 Dependency Integration Requirements

- **Course & Pinned Curriculum (`V13__academic_structure_schema.sql`):**
  - `courses` (`uq_courses_id_college`), `curricula` (`uq_curricula_id_college_course`, `status = 'PUBLISHED'`), `semesters` (`uq_semesters_id_college_curriculum`), `elective_groups` (`uq_eg_id_semester_owner`), and `curriculum_subjects` (with V15/V16 `effective_code` and `effective_name` snapshots).
  - Per `BD-06-02` and `BD-06-14`, admission Batches and Student Enrollments must pin a specific `PUBLISHED` `curriculum_id` (never auto-upgrading to newer Curriculum versions).
- **Subject Allocation Snapshots (`BD-06-13`, `BD-06-16`):**
  - `student_subject_allocations` must snapshot `effective_code`, `effective_name`, `unit_type`, `requirement_type`, `credits`, `max_marks`, and `passing_marks` at allocation time so later catalog edits never mutate historical student allocations.
- **Operational Usage Protection (`BD-06-16`):**
  - `AcademicCurriculumService.reopenToDraft` (`lines 194–232`) already locks the `Curriculum` row (`findByIdAndCollegeIdWithLock`) and checks `usageCheckPort.hasOperationalUsage(college.getId(), curriculum.getId())`.
  - Phase 06 must replace `DefaultCurriculumUsageCheckService` with an implementation checking `course_batches` and `student_enrollments` referencing `curriculum_id`, **and** Batch/Enrollment creation must acquire `curriculumRepository.findByIdAndCollegeIdWithLock(...)` so concurrent `reopenToDraft` and Batch/Enrollment creation serialize cleanly without TOCTOU races.

---

## 4. Recommended Database Architecture & Migration Strategy (`V17`)

Use a single forward-only migration `V17__student_records_and_enrollment_schema.sql` paired with a fail-closed `V17` Flyway preflight callback (`app.flyway.v17.cutover-authorized: false` by default). All tenant tables must enforce `(id, college_id)` composite FKs with `ON DELETE RESTRICT` and `@Version` optimistic locking:

1. **`academic_years`:** `college_id`, `code`, `name`, `start_date`, `end_date`, `is_current`, `status` (`ACTIVE`/`CLOSED`), generated `current_year_college_id` (`CASE WHEN is_current = 1 THEN college_id ELSE NULL END`) + `UNIQUE(current_year_college_id)` to enforce at most one current Academic Year per College.
2. **`course_batches`:** `college_id`, `course_id`, `curriculum_id` (FK -> `curricula(id, college_id, course_id)`), `academic_year_id` (FK -> `academic_years(id, college_id)`), `code`, `name`, `intake_capacity`, `status` (`ACTIVE`/`CLOSED`), `UNIQUE(college_id, course_id, code)`.
3. **`batch_sections`:** `college_id`, `batch_id` (FK -> `course_batches(id, college_id)`), `code`, `name`, `capacity`, `status`, `UNIQUE(batch_id, code)`.
4. **`mentors`:** `college_id`, `staff_code`, `full_name`, `email`, `phone`, `department`, `status`, nullable `linked_user_id` (reusable College-scoped Mentor identity for future Faculty Management deduplication per `BD-06-05`, `UNIQUE(college_id, staff_code)`).
5. **`section_mentor_allocations`:** `college_id`, `section_id`, `mentor_id`, `roll_start`, `roll_end`, `status`, `CHECK (roll_start >= 1 AND roll_end >= roll_start)` (overlap and `roll_end <= section.capacity` enforced under pessimistic `batch_sections` lock).
6. **`student_id_sequences`:** `college_id`, `course_code`, `batch_code`, `last_sequence`, `UNIQUE(college_id, course_code, batch_code)` for atomic `<COURSE>-<BATCH>-<0001>` generation (`BD-06-07`).
7. **`students`:** Permanent reusable Student Profile (`BD-06-09`): `college_id`, immutable `student_code` (`UNIQUE(college_id, student_code)`), `full_name`, `date_of_birth`, `gender`, optional `email`, `phone`, guardian/address/university identifier fields, `status` (`DRAFT`/`ACTIVE`/`INACTIVE`).
8. **`student_documents`:** `college_id`, `student_id`, `document_type`, `storage_key`, `original_filename`, `content_type`, `file_size`, `sha256`, `uploaded_by_user_id`.
9. **`student_enrollments`:** `college_id`, `student_id`, `course_id`, `curriculum_id`, `academic_year_id`, `batch_id`, `section_id` (nullable), `hall_ticket_number` (`VARCHAR(64) NULL`, `UNIQUE(college_id, hall_ticket_number)` — allows `NULL` in `DRAFT` while enforcing College-wide uniqueness on non-null Hall Ticket Numbers per `BD-06-08`), `section_roll_number` (`INT NULL`, `UNIQUE(section_id, section_roll_number)`), `admission_date`, `starting_semester_number`, `current_semester_number`, `lifecycle_status` (`DRAFT`/`ADMITTED`/`ACTIVE`/`ON_HOLD`/`DISCONTINUED`/`TRANSFERRED`/`COMPLETED`).
10. **`student_semester_enrollments`:** `college_id`, `enrollment_id`, `semester_id`, `semester_number`, `academic_year_id`, `section_id`, `status` (`ACTIVE`/`PROMOTED`/`COMPLETED`/`DISCONTINUED`), `promoted_at`, `promoted_by_user_id`, `UNIQUE(enrollment_id, semester_number)`.
11. **`student_subject_allocations`:** `college_id`, `semester_enrollment_id`, `curriculum_subject_id`, snapshot `subject_code`, `subject_name`, `unit_type`, `requirement_type`, `elective_group_id`, `credits`, `max_marks`, `passing_marks`, `allocation_source` (`AUTO_MANDATORY`/`ELECTIVE_SELECTED`), `UNIQUE(semester_enrollment_id, curriculum_subject_id)`.
12. **`student_lifecycle_events`:** Append-only history for lifecycle transitions, Hall Ticket corrections, Section transfers, and Semester promotions.
13. **`student_import_jobs` & `student_import_rows`:** Staging and per-row error reporting for `BD-06-11`.

---

## 5. Material Security, Concurrency & Historical Protection Safeguards

- **Concurrent Student ID Generation (`BD-06-07`):** Acquire `PESSIMISTIC_WRITE` lock on `student_id_sequences` (or atomic `INSERT ... ON DUPLICATE KEY UPDATE last_sequence = LAST_INSERT_ID(last_seq + 1)`) inside the Student creation transaction so concurrent individual registrations and bulk imports never collide.
- **Hall Ticket Number Uniqueness & Correction (`BD-06-08`):** Preserve exact casing/leading zeros (trim-only, no numeric coercion); enforce `UNIQUE(college_id, hall_ticket_number)` in MySQL; reject `ADMITTED+` registration without Hall Ticket Number; record before/after audit events in `student_lifecycle_events` & `audit_events` on controlled corrections.
- **Concurrent Batch & Section Capacity (`BD-06-02`, `BD-06-03`):** Lock `course_batches` and `batch_sections` (`PESSIMISTIC_WRITE`) in canonical lock order (`College -> Course -> Curriculum -> Batch -> Section -> Student`) before admitting or transferring students.
- **Mentor Range Validation (`BD-06-04`):** Lock `batch_sections` before mutating `section_mentor_allocations`; enforce `1 <= roll_start <= roll_end <= section.capacity` and interval non-overlap (`existing.start <= new.end AND new.start <= existing.end`).
- **Bulk Import Consistency & Security (`BD-06-11`):** Zero-write validation preview; per-student transactional execution after explicit confirmation; formula-injection neutralization on downloadable CSV/XLSX error reports; bounded file size & row limits; `college_id` strictly derived from `SecurityContextService`.
- **Tenant Isolation & Role Boundaries (`BD-06-17`):** `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` + `CollegeAccessGuard`; `SUPER_ADMIN` blocked from College Student mutations (`403`).
- **Historical Protection (`BD-06-15`, `BD-06-16`):** Block hard deletion of operationally used (`ADMITTED+` / enrolled) Students; allow eligible `DRAFT` deletion only; freeze snapshots on `student_subject_allocations` and prevent reopening `PUBLISHED` curricula in use.

---

## 6. Final Recommended Module Breakdown & Dependency Order

The preliminary 6.1–6.7 breakdown aligns well with actual source dependencies, with **V17 schema + `CurriculumUsageCheckPort` integration** pulled forward into **6.1 / 6.2** so `course_batches` and `student_enrollments` are protected from day one:

1. **Module 6.1 — V17 Schema Foundation & Academic Year Management:** `V17` migration + fail-closed preflight callback, `academic_years` CRUD, current-year selection, closure, and view-only listing (`BD-06-01`, `BD-06-06`).
2. **Module 6.2 — Batch, Section, Mentor Management & Usage Protection:** `course_batches` (pinned to `PUBLISHED` Curriculum), `batch_sections`, `mentors`, non-overlapping `section_mentor_allocations`, and `CurriculumUsageCheckPort` batch-usage integration (`BD-06-02`–`06`, `BD-06-16`).
3. **Module 6.3 — Student Identity, Admission & Comprehensive Profile:** Reusable `students` profile, atomic `student_id_sequences`, `student_enrollments` (`Save Draft`, `Register`, `Register & Enroll`), mandatory Hall Ticket Number enforcement & audited correction, `student_documents`, and view-only Student Directory + Profile (`BD-06-06`–`10`, `BD-06-12`, `BD-06-17`).
4. **Module 6.4 — Bulk Student Import & Validation:** `poi-ooxml` + `opencsv` integration, XLSX/CSV template download with College reference data, zero-write validation preview, custom column mapping, per-student transactional import, and downloadable error reports (`BD-06-10`, `BD-06-11`).
5. **Module 6.5 — Enrollment, Automatic Subject/Lab Allocation & Electives:** `student_semester_enrollments` (including senior-student lateral Semester admission), automatic mandatory Subject/Lab/non-credit allocation from pinned Curriculum, `ElectiveFeasibilityValidator`-backed elective selection, and `CurriculumUsageCheckPort` enrollment-usage protection (`BD-06-13`, `BD-06-16`).
6. **Module 6.6 — Semester Promotion & Student Lifecycle:** Individual and bulk Semester promotion with preview & next-Semester allocation using pinned Curriculum, lifecycle transitions (`DRAFT` -> `ADMITTED` -> `ACTIVE` -> `ON_HOLD` / `DISCONTINUED` / `TRANSFERRED` / `COMPLETED`), eligible draft deletion, and `student_lifecycle_events` timeline (`BD-06-14`, `BD-06-15`).
7. **Module 6.7 — Operational Usage Protection & Consolidated Verification:** Cross-tenant IDOR, concurrent Student ID / capacity / mentor-range / curriculum-reopen race tests, frontend route-guard & build verification, and Phase 06 closure readiness (`BD-06-16`, `BD-06-17`).

---

## 7. Minimal Verification Strategy

- **Backend:** Focused Testcontainers MySQL `8.4.0` / `8.0.36` migration test (`V17Subject...` -> `V17StudentRecordsMigrationTest`), per-module service/controller integration tests (covering tenant isolation, atomic Student ID concurrency, capacity/range locks, Hall Ticket uniqueness, bulk import rollback, and `CurriculumUsageCheckPort` protection).
- **Frontend:** Focused Vitest tests for routes/guards and critical forms, plus `npx tsc -b` and `npm run build` after each module.
- **Full Regression:** Deferred to Phase 13 per project policy.

---

## 8. Genuine Unresolved Business Decisions

None blocking planning. Two minor defaults are recommended for confirmation in the consolidated Phase 06 implementation plan:
1. **Student ID Sequence Scope (`BD-06-07`):** Recommend scoping `student_id_sequences` by `(college_id, course_code, admission_year_or_batch_code)` using the admission Batch's year/code token so `<COURSE>-<BATCH>-<0001>` never collides across Batches.
2. **Hall Ticket Number Uniqueness Scope (`BD-06-08`):** Recommend College-wide `UNIQUE(college_id, hall_ticket_number)` (allowing `NULL` for `DRAFT`) so result matching in Phases 07–09 resolves students unambiguously across the College.

---

## 9. Implementation Readiness Verdict

**`READY_FOR_CONSOLIDATED_PLANNING`** — All Phase 05 dependencies (`V16`) are closed and verified; Phase 06 is ready for one consolidated implementation plan (`6.1`–`6.7`) and dependency approval (`poi-ooxml`, `opencsv`) prior to `V17` implementation.
