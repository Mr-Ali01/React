# Acadlytic — Phase 06 Consolidated Implementation Plan v1.1 — Final Consolidated Correction Edition

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Phase 05 `APPROVED & CLOSED` (`638e895`, MySQL `8.4.0`, Flyway `V16`, `30` tables)  
**Target Phase:** Phase 06 — Student Records & Enrollment (`BD-06-01`–`BD-06-18`, `IG-06-09`–`IG-06-14`)  
**Status:** Planning Only (`NOT_AUTHORIZED` for implementation until owner approval)  

---

## 1. Cross-Cutting Architecture & Mandatory Guardrails

### 1.1 Dependency, Security & Compatibility Verification (`IG-06-14`)
- **Backend Module:** `com.acadlytic.modules.students` (`entity`, `repository`, `dto`, `service`, `controller`, `migration`).
- **Spreadsheet Dependencies (`backend/pom.xml` — requires owner approval):**
  - `org.apache.poi:poi-ooxml:5.5.1` (Java 21 / Spring Boot 3.3.4 compatible; natively includes the `CVE-2025-31672` duplicate-ZIP-entry fix introduced in POI 5.4.0). Harden with `ZipSecureFile.setMinInflateRatio(0.01)` / `setMaxEntrySize(...)` against zip bombs and XXE-disabled SAX/DOM XML parsing.
  - `com.opencsv:opencsv:5.12.0` (no direct library-specific CVEs published; inspect `mvn dependency:tree` upon installation to ensure no vulnerable transitive `commons-beanutils` / `commons-text` versions are resolved). Neutralize CSV formula-injection prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`) on exported error reports.
- **Role, Tenant & Concurrency Boundaries (`BD-06-17`):**
  - All `/api/v1/college/...` endpoints secured with `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`, `CollegeAccessGuard`, and `SecurityContextService.requireCurrentCollegeId()`.
  - `SUPER_ADMIN` blocked (`403 ACCESS_DENIED`) from Student personal records, documents, and exports.
  - State-changing endpoints require CSRF (`X-XSRF-TOKEN`) and optimistic `@Version` checks (`409 STALE_ACADEMIC_VERSION` / `STALE_STUDENT_VERSION`).

### 1.2 Database Migration & Cutover Boundaries (`IG-06-14`)
- **Migration:** `V17__student_records_and_enrollment_schema.sql` (forward-only; `V1`–`V16` untouched; all tenant tables use `BIGINT` PK, composite `(id, college_id)` UQs/FKs, `ON DELETE RESTRICT`, `utf8mb4_unicode_ci`). All cross-module V17 constraints are finalized before Module 6.1 implementation begins.
- **Fail-Closed Guard:** `V17StudentRecordsPreflightCallback` verifies `app.flyway.v17.cutover-authorized` (`false` by default), single-host JDBC URL + schema match, `V16` prerequisite tables, and absence of `academic_years` / `students`.
- **Runtime Default:** Keep `application.yml` `spring.flyway.target: ${FLYWAY_TARGET:16}` until V17 cutover is separately authorized after backup (`mysqldump --single-transaction --routines --triggers`) and isolated MySQL `8.4.0` restore rehearsal.

### 1.3 Consistent Locking Order & Operational Curriculum Visibility (`IG-06-14`)
- **Global Pessimistic Lock Order:** Acquire `PESSIMISTIC_WRITE` locks strictly top-down to prevent deadlocks:
  `College` → `Course` → `Curriculum` → `AcademicYear` → `CourseBatch` → `BatchSection` → `Student` → `StudentEnrollment`.
- **Draft vs Operational Usage (`BD-06-16`):** `OperationalCurriculumUsageCheckService` (replacing `DefaultCurriculumUsageCheckService`) returns `true` whenever `course_batches` or `student_enrollments` reference `(collegeId, curriculumId)`.
- **Transaction Visibility:** Both `createBatch` and `AcademicCurriculumService.reopenToDraft` run at `READ_COMMITTED` and lock `Curriculum` (`findByIdAndCollegeIdWithLock`) before reading or mutating. `createBatch` commits the `course_batches` row before releasing the lock, ensuring any concurrent `reopenToDraft` sees the committed batch and fails with `409 CURRICULUM_IN_USE`.

---

## 2. Dependency-Ordered Module Breakdown

### Module 6.1 — V17 Schema Foundation & Academic Years
- **Scope:** Complete finalized `V17` DDL (`14` tables: `academic_years`, `course_batches`, `batch_sections`, `mentors`, `section_mentor_allocations`, `student_id_sequences`, `students`, `student_documents`, `student_enrollments`, `student_semester_enrollments`, `student_subject_allocations`, `student_lifecycle_events`, `student_import_jobs`, `student_import_rows`), `V17StudentRecordsPreflightCallback`, and Academic Year CRUD (`BD-06-01`, `BD-06-06`).
- **Schema / Constraints:**
  - `academic_years`: `id`, `college_id`, `code` (`UNIQUE(college_id, code)`), `name`, `start_date`, `end_date` (`CHECK(end_date >= start_date)`), `is_current`, `status` (`ACTIVE`/`CLOSED`), generated `current_year_college_id` (`CASE WHEN is_current = 1 THEN college_id ELSE NULL END`, `UNIQUE(current_year_college_id)`), `UNIQUE(id, college_id)`, `version`.
- **APIs (`/api/v1/college/academic-years`):** `GET`, `GET /{id}`, `POST`, `PUT /{id}`, `POST /{id}/set-current`, `POST /{id}/close`.
- **Frontend Pages:** `AcademicYearsPage.tsx` (View-only `Actions` column per `BD-06-06`), `AcademicYearDetailPage.tsx`.
- **Focused Tests:** `V17StudentRecordsMigrationTest` (Testcontainers MySQL `8.4.0`: fail-closed guard, V16→V17 upgrade, Hibernate `validate`, composite FKs/checks), `AcademicYearIntegrationTest`.

---

### Module 6.2 — Batch, Section & Mentor Management + Operational Curriculum Usage Protection
- **Scope:** Course Batches pinned to `PUBLISHED` Curricula, configurable Batch Sections (`IG-06-11`), reusable College-scoped Mentor directory, non-overlapping Roll Number range Mentor allocations, and `OperationalCurriculumUsageCheckService` (`BD-06-02`–`06`, `BD-06-16`).
- **Relational Integrity & Constraints (`IG-06-11`):**
  - `course_batches`: `college_id`, `course_id`, `curriculum_id`, `academic_year_id`, `code`, `name`, `intake_capacity` (`CHECK >= 1`), `section_required` (`BOOLEAN NOT NULL DEFAULT FALSE`), `status` (`ACTIVE`/`CLOSED`). Composite FK `(curriculum_id, college_id, course_id)` → `curricula(id, college_id, course_id)`; FK `(academic_year_id, college_id)` → `academic_years(id, college_id)`; `UNIQUE(id, college_id, course_id, curriculum_id, academic_year_id)`.
  - `batch_sections`: `college_id`, `batch_id`, `code`, `name`, `capacity` (`CHECK >= 1`), `status` (`ACTIVE`/`INACTIVE`). Composite FK `(batch_id, college_id)` → `course_batches(id, college_id)`; `UNIQUE(id, college_id, batch_id)`.
  - `mentors`: `college_id`, `staff_code` (`UNIQUE(college_id, staff_code)`), `full_name`, `email`, `phone`, `department`, `status`, nullable `linked_user_id` (`BD-06-05`).
  - `section_mentor_allocations`: `college_id`, `section_id`, `mentor_id`, `roll_start`, `roll_end` (`CHECK(roll_start >= 1 AND roll_end >= roll_start)`), `status` (`ACTIVE`/`INACTIVE`), `effective_from`, `effective_to`.
- **Safeguards (`IG-06-11`):**
  - **Dependency-Aware Capacity & CRUD:** Decreasing `batch_sections.capacity` below `max(active_enrolled_count, max_active_mentor_roll_end)` or increasing sum of active Section capacities above `course_batches.intake_capacity` is rejected (`409 CAPACITY_CONFLICT`). Decreasing `intake_capacity` below active enrollment count or total active Section capacity is also rejected. Sections referenced by enrollments/allocations/events cannot be hard-deleted (deactivate to `INACTIVE`).
  - **Historical Mentor Preservation:** Reassigning/removing a Mentor closes the existing allocation (`status = 'INACTIVE'`, `effective_to = NOW()`) instead of deleting or overwriting historical rows.
- **APIs & Frontend:** `/api/v1/college/batches`, `/api/v1/college/batches/{batchId}/sections`, `/api/v1/college/mentors`, `/api/v1/college/sections/{sectionId}/mentors`; `BatchesPage.tsx` (View-only), `BatchDetailPage.tsx`, `SectionDetailPage.tsx`, `MentorsPage.tsx`.
- **Focused Tests:** `BatchSectionMentorIntegrationTest` (mentor range overlap, dependency-aware capacity shrink rejection, `reopenToDraft` vs `createBatch` lock visibility, historical mentor deactivation).

---

### Module 6.3 — Student Identity, Admission Foundation & Profile (No Incomplete Final Registration)
- **Scope:** Reusable Student Profile (`students`), atomic Student ID sequence (`student_id_sequences`), Enrollment identity/Hall Ticket schema (`student_enrollments`), Student documents (`student_documents`), Student Directory (Hall Ticket column, View Profile only), and Comprehensive Student Profile (`BD-06-06`–`09`, `BD-06-12`, `BD-06-17`).
- **Boundary Guardrail (`IG-06-14`):** Module 6.3 **does not** expose any final registration endpoint; final admission/enrollment is exposed exclusively in Module 6.4 via `StudentAdmissionAndEnrollmentService`.
- **Student Identity & Atomic Sequence (`IG-06-09`):**
  - `student_id_sequences`: `college_id`, `course_id`, `admission_academic_year_id`, `id_prefix` (`VARCHAR(40)`), `last_sequence` (`INT UNSIGNED`), `UNIQUE(college_id, course_id, admission_academic_year_id)`, `UNIQUE(college_id, id_prefix)`.
  - **Immutable Collision-Safe Prefix:** On first use for `(college_id, course_id, admission_academic_year_id)`, compute `id_prefix` from sanitized `course.code` + `academic_year.start_date` year; if another `course_id` in the same College already owns that prefix, append a deterministic `course_id` discriminator. Existing `id_prefix` values never change if `courses.code` is later edited.
  - **Corrected Atomic Sequence Algorithm (MySQL 8.4.0):** Execute on the same connection/transaction:
    1. `INSERT IGNORE INTO student_id_sequences (college_id, course_id, admission_academic_year_id, id_prefix, last_sequence) VALUES (?, ?, ?, ?, 0)`
    2. `UPDATE student_id_sequences SET last_sequence = LAST_INSERT_ID(last_sequence + 1) WHERE college_id = ? AND course_id = ? AND admission_academic_year_id = ?`
    3. `SELECT LAST_INSERT_ID()`
    This guarantees concurrent first-use initialization returns `1, 2, ...` cleanly with zero missed initial values or collisions.
  - **Draft & Subsequent Enrollment Behavior:** `students.student_code` is `NULL` while `status = 'DRAFT'` (`UNIQUE(college_id, student_code)` permits multiple `NULL`s) and is assigned **only** on first final registration so abandoned/deleted drafts never burn sequence numbers. Subsequent Course enrollments (e.g., BCA → MCA) reuse the existing `students` row and its original immutable `student_code`.
- **Hall Ticket Integrity (`IG-06-10`):**
  - `student_enrollments.hall_ticket_number` (`VARCHAR(64) NULL`, `utf8mb4_unicode_ci`): `UNIQUE(college_id, hall_ticket_number)` enforces College-wide uniqueness; `trim()` whitespace and normalize blank strings to `NULL` (`NULL` permitted only in `DRAFT`; mandatory on final registration). Preserve exact trimmed casing and leading zeros (`024101`), while case-insensitive collation blocks case-variant duplicates.
  - **Enrollment-Specific Correction:** `POST /api/v1/college/enrollments/{enrollmentId}/hall-ticket` (with `@Version`, new `hallTicketNumber`, mandatory `reason`) validates College-wide uniqueness and records `student_lifecycle_events` (`enrollment_id`, old/new values, actor, reason) + `audit_events`.
- **APIs & Frontend:** `/api/v1/college/students` (read/search/directory), `/api/v1/college/students/{id}`, `/api/v1/college/students/{id}/documents`, `/api/v1/college/enrollments/{enrollmentId}/hall-ticket`; `StudentsDirectoryPage.tsx`, `StudentProfilePage.tsx`.
- **Focused Tests:** `StudentIdentityAndProfileIntegrationTest` (concurrent first-use sequence generation `1, 2, ...`, immutable prefix after `courses.code` edit, `DRAFT` `NULL` `student_code`, BCA→MCA ID reuse, enrollment-specific Hall Ticket correction, `SUPER_ADMIN` `403`, tenant isolation).

---

### Module 6.4 — Enrollment, Subject Allocation, Electives & Complete Individual Registration
- **Scope:** Shared transactional `StudentAdmissionAndEnrollmentService` (`SAVE_DRAFT`, `REGISTER`, `REGISTER_AND_ENROLL`), `student_enrollments` + `student_semester_enrollments` + `student_subject_allocations` (auto `CORE`/`NON_CREDIT` with immutable snapshots + validated `ELECTIVE`s), lateral senior-student Semester admission, and subsequent Course enrollment (`BD-06-09`, `BD-06-10`, `BD-06-13`).
- **Relational Integrity (`IG-06-11`):**
  - `student_enrollments`: composite FK `(batch_id, college_id, course_id, curriculum_id, academic_year_id)` → `course_batches(...)` ensures Course, Curriculum, and admission Academic Year match the Batch; nullable composite FK `(section_id, college_id, batch_id)` → `batch_sections(id, college_id, batch_id)` ensures Section belongs to the exact Batch. Reject `section_id IS NULL` on final registration if `course_batches.section_required = TRUE`.
  - `student_semester_enrollments`: composite FK `(enrollment_id, college_id)` → `student_enrollments(id, college_id)` and `(semester_id, college_id, curriculum_id)` → `semesters(id, college_id, curriculum_id)`; stores `section_id`, `section_code_snapshot`, `section_name_snapshot`, and `section_roll_number` for historical preservation.
- **Shared Transactional Flow:** Acquire locks in strict global order (`College` → `Course` → `Curriculum` → `AcademicYear` → `CourseBatch` → `BatchSection` → `Student`) → assign `student_code` if first final registration → persist `student_enrollments` → create `student_semester_enrollments` at `starting_semester_number` (without fabricating prior Semesters for senior lateral entries) → auto-allocate `CORE`/`NON_CREDIT` `curriculum_subjects` with immutable snapshots and validate `ELECTIVE` selections via `ElectiveFeasibilityValidator`.
- **APIs & Frontend:** `POST /api/v1/college/students/registrations`, `POST /api/v1/college/enrollments/{enrollmentId}/semesters/{semesterNumber}/subjects`, `POST /api/v1/college/students/{studentId}/enrollments`; `StudentRegistrationPage.tsx`.
- **Focused Tests:** `EnrollmentAndSubjectAllocationIntegrationTest` (draft vs final registration, `section_required` enforcement, auto-allocation snapshots surviving catalog edits, elective bounds, lateral Semester 3 admission, BCA→MCA reuse, capacity race).

---

### Module 6.5 — Bulk Student Import & Validation
- **Scope:** Text-formatted XLSX & CSV template generation, zero-write upload/preview (`student_import_jobs`, `student_import_rows`), strict Hall Ticket cell validation, durable per-row execution, and restart-safe confirmation (`BD-06-11`, `IG-06-10`, `IG-06-12`).
- **Hall Ticket XLSX Protection (`IG-06-10`):**
  - Generated XLSX templates format the `hall_ticket_number` column as Text (`@`).
  - During XLSX import parsing, **reject** any `hall_ticket_number` cell with `CellType.NUMERIC` or `CellType.FORMULA` (where Excel may have already stripped leading zeros or applied scientific notation) with an explicit validation error instead of using `DataFormatter` to guess lost identifiers.
- **Execution Recovery & Duplicate Prevention (`IG-06-12`):**
  - **Zero-Write Preview:** Preview writes strictly to `student_import_jobs` (`PREVIEWED`) and `student_import_rows` (`validation_status`, `execution_status = 'PENDING'`).
  - **Atomic Per-Row Execution:** Confirm locks `student_import_jobs` (`PESSIMISTIC_WRITE`), rejects `COMPLETED` / `COMPLETED_WITH_ERRORS` (`409 IMPORT_ALREADY_EXECUTED`), transitions `PREVIEWED → EXECUTING`, and processes only rows with `validation_status = 'VALID' AND execution_status = 'PENDING'`. Each row runs in `REQUIRES_NEW` invoking `StudentAdmissionAndEnrollmentService` **and** updating `student_import_rows` (`SUCCEEDED`, `created_student_id`, `created_enrollment_id`, `executed_at`) in the same transaction; failures roll back admission and record `FAILED` + `error_code`/`error_message` in `REQUIRES_NEW`.
  - **Restart-Safe Resume:** Interrupted `EXECUTING` jobs can be resumed safely after stale-lock timeout via `POST /api/v1/college/students/import/{jobId}/confirm?resume=true` (or dedicated `/resume`), skipping all `SUCCEEDED` rows so no duplicate admissions occur.
  - **Bounded Retention & Access:** Enforce max file size/row limits, scheduled/manual purge of expired unconfirmed staging jobs, and strict `college_id` scoping on all job/error endpoints.
- **APIs & Frontend:** `GET /api/v1/college/students/import/template?format=xlsx|csv`, `POST /api/v1/college/students/import/preview`, `POST /api/v1/college/students/import/{jobId}/confirm`, `POST /api/v1/college/students/import/{jobId}/resume`, `GET /api/v1/college/students/import/{jobId}/errors`; `BulkStudentImportPage.tsx`.
- **Focused Tests:** `BulkStudentImportIntegrationTest` (XLSX `NUMERIC`/`FORMULA` Hall Ticket cell rejection, zero-write preview, atomic admission + `SUCCEEDED` row persistence, interrupted-job recovery skipping `SUCCEEDED` rows, repeat-confirm `409`, `SUPER_ADMIN` `403`).

---

### Module 6.6 — Semester Promotion & Student Lifecycle
- **Scope:** Individual and bulk Semester promotion (`BD-06-14`, `IG-06-13`), controlled Section transfer (`BD-06-03`, `IG-06-11`), lifecycle transitions (`DRAFT`, `ADMITTED`, `ACTIVE`, `ON_HOLD`, `DISCONTINUED`, `TRANSFERRED`, `COMPLETED`), unused `DRAFT` deletion (`BD-06-15`), and `student_lifecycle_events`.
- **Semester Promotion Rules (`IG-06-13`):**
  - Require `targetAcademicYearId` (`ACTIVE` Academic Year in the same College) in promotion preview & confirm.
  - Lock `student_enrollments` (`PESSIMISTIC_WRITE`), enforce `expectedCurrentSemesterNumber` + `@Version` (rejecting repeat confirmations with `409 ALREADY_PROMOTED` / `STALE_STUDENT_VERSION`), mark current `student_semester_enrollments` as `PROMOTED` while preserving its `section_id`, `section_code_snapshot`, `section_name_snapshot`, `section_roll_number`, and `student_subject_allocations`, and create the next Semester (`current_semester_number + 1`) in `targetAcademicYearId` using the **pinned `curriculum_id`**.
  - Auto-allocate all `CORE` and `NON_CREDIT` `curriculum_subjects` for the next Semester; accept optional `electiveSelections` in promotion confirm (validated via `ElectiveFeasibilityValidator`) or leave electives `PENDING_SELECTION` to be allocated later via Module 6.4's subject allocation endpoint.
  - Exclude examination result, backlog, and fee gates; block promotion past `curriculum.duration_semesters` or for `ON_HOLD` / `DISCONTINUED` / `TRANSFERRED` / `COMPLETED` enrollments.
- **Section Transfer & Lifecycle Deletion (`IG-06-11`):** Section transfers update active placement while preserving prior `student_semester_enrollments` history and writing `student_lifecycle_events` (`from_section_id`, `to_section_id`, `from_roll_number`, `to_roll_number`). Hard deletion is allowed only for unused `DRAFT` records (`409 STUDENT_IN_OPERATIONAL_USE` otherwise).
- **APIs & Frontend:** `POST /api/v1/college/enrollments/promotions/preview`, `POST /api/v1/college/enrollments/promotions/confirm`, `POST /api/v1/college/enrollments/{id}/lifecycle`, `POST /api/v1/college/enrollments/{id}/transfer-section`, `DELETE /api/v1/college/students/{id}`; `SemesterPromotionPage.tsx`, `StudentProfilePage.tsx`.
- **Focused Tests:** `SemesterPromotionAndLifecycleIntegrationTest` (target Academic Year promotion preserving pinned Curriculum & prior Semester `section_id`/`roll_number`/`allocations`, next-Semester `CORE` auto-allocation + optional `ELECTIVE` handling, repeat-confirmation `409` rejection, lifecycle & delete guards).

---

### Module 6.7 — Consolidated Verification & Operational Hardening
- **Scope:** Cross-module concurrency, tenant isolation, operational Curriculum protection verification (`BD-06-16`, `BD-06-17`), navigation activation (`ca-students`), frontend route guards, and Phase 06 closure readiness.
- **Focused Verification:**
  - `Phase06CrossTenantAndConcurrencyIntegrationTest`: College A vs College B IDOR across all Student/Batch/Section/Mentor/Import endpoints; `SUPER_ADMIN` `403` enforcement; concurrent `reopenToDraft` vs `createBatch`/`registerAndEnroll`; concurrent Student ID generation, Hall Ticket uniqueness, and Section capacity races.
  - Frontend: `phase06-route-guards.test.tsx`, `npx tsc -b`, `npm run build`.

---

## 3. Non-Blocking Defaults (To Lock on Approval)
1. `student_id_sequences` scoped by `(college_id, course_id, admission_academic_year_id)` with immutable collision-safe `id_prefix`.
2. `hall_ticket_number` uniqueness enforced College-wide (`UNIQUE(college_id, hall_ticket_number)`), nullable only in `DRAFT`.
3. `course_batches.section_required` defaults to `FALSE` (optional Sections unless explicitly enabled per Batch).
