# Acadlytic — Phase 06 Consolidated Implementation Plan v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Phase 05 `APPROVED & CLOSED` (`638e895`, MySQL `8.4.0`, Flyway `V16`, `30` tables)  
**Target Phase:** Phase 06 — Student Records & Enrollment (`BD-06-01`–`BD-06-18`)  
**Status:** Planning Only (`NOT_AUTHORIZED` for implementation until owner approval)  

---

## 1. Cross-Cutting Architecture & Mandatory Guardrails

### 1.1 Dependency & Package Strategy
- **Backend Module:** `com.acadlytic.modules.students` (`entity`, `repository`, `dto`, `service`, `controller`, `migration`).
- **Spreadsheet Dependencies (`backend/pom.xml` — requires owner approval):**
  - `org.apache.poi:poi-ooxml:5.5.1` (Java 21 compatible; avoids breaking 6.x major shifts; configure `ZipSecureFile.setMinInflateRatio(0.01)` and `setMaxEntrySize(...)` against zip bombs; parse OOXML with XXE-disabled SAX/DOM defaults).
  - `com.opencsv:opencsv:5.12.0` (RFC-4180 parsing/writing; neutralize formula-injection prefixes `=`, `+`, `-`, `@`, `\t`, `\r` on exported error reports).
- **Security & Role Boundaries (`BD-06-17`):**
  - All `/api/v1/college/...` endpoints secured with `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`, `CollegeAccessGuard`, and `SecurityContextService.requireCurrentCollegeId()`.
  - `SUPER_ADMIN` blocked (`403 ACCESS_DENIED`) from Student personal records, documents, and exports.
  - All state-changing endpoints require CSRF (`X-XSRF-TOKEN`) and optimistic `@Version` checks (`409 STALE_ACADEMIC_VERSION` / `STALE_STUDENT_VERSION`).

### 1.2 Database Migration & Cutover Strategy (`V17`)
- **Migration:** `V17__student_records_and_enrollment_schema.sql` (forward-only; `V1`–`V16` untouched; all tenant tables use `BIGINT` PK, `(id, college_id)` composite UQs/FKs, `ON DELETE RESTRICT`, `utf8mb4_unicode_ci`).
- **Fail-Closed Guard:** `V17StudentRecordsPreflightCallback` checking `app.flyway.v17.cutover-authorized` (`false` by default in `application.yml`), single-host JDBC URL + schema match, `V16` prerequisite tables, and absence of `academic_years` / `students`.
- **Runtime Default:** Keep `application.yml` `spring.flyway.target: ${FLYWAY_TARGET:16}` until V17 cutover is separately authorized after backup (`mysqldump --single-transaction --routines --triggers`) and disposable MySQL `8.4.0` restore rehearsal.

---

## 2. Dependency-Ordered Module Breakdown

### Module 6.1 — V17 Schema Foundation & Academic Years
- **Scope:** Establish complete `V17` DDL (`14` tables: `academic_years`, `course_batches`, `batch_sections`, `mentors`, `section_mentor_allocations`, `student_id_sequences`, `students`, `student_documents`, `student_enrollments`, `student_semester_enrollments`, `student_subject_allocations`, `student_lifecycle_events`, `student_import_jobs`, `student_import_rows`), `V17StudentRecordsPreflightCallback`, and Academic Year CRUD (`BD-06-01`, `BD-06-06`).
- **Dependencies:** Phase 05 `V16` schema (`colleges`, `courses`, `curricula`, `semesters`, `elective_groups`, `curriculum_subjects`).
- **Schema / Domain:**
  - `academic_years`: `id`, `college_id`, `code` (`UNIQUE(college_id, code)`), `name`, `start_date`, `end_date` (`CHECK(end_date >= start_date)`), `is_current`, `status` (`ACTIVE`/`CLOSED`), generated `current_year_college_id` (`CASE WHEN is_current = 1 THEN college_id ELSE NULL END`, `UNIQUE(current_year_college_id)`), `version`.
- **APIs (`/api/v1/college/academic-years`):** `GET` (paginated/filterable), `GET /{id}`, `POST`, `PUT /{id}`, `POST /{id}/set-current`, `POST /{id}/close`.
- **Frontend Pages:** `AcademicYearsPage.tsx` (View-only `Actions` column per `BD-06-06`), `AcademicYearDetailPage.tsx` (edit, set current, close).
- **Safeguards:** Lock `College` first; closing an Academic Year requires `is_current = false` (or clears current flag cleanly) and blocks edits on `CLOSED` years; protect years referenced by `course_batches` or `student_enrollments` from deletion.
- **Focused Tests:** `V17StudentRecordsMigrationTest` (Testcontainers MySQL `8.4.0`: fail-closed guard, V16→V17 upgrade, Hibernate `validate`), `AcademicYearIntegrationTest` (single-current uniqueness, closure protection, tenant isolation).
- **Acceptance:** `V17` validates cleanly; Colleges can create, edit, set single current, and close Academic Years with View-only listing.

---

### Module 6.2 — Batch, Section & Mentor Management + Operational Curriculum Usage Protection
- **Scope:** Course Batches pinned to `PUBLISHED` Curricula, optional Batch Sections with capacity, reusable College-scoped Mentor directory, non-overlapping Roll Number range Mentor allocations, and live `CurriculumUsageCheckPort` integration (`BD-06-02`–`06`, `BD-06-16`).
- **Dependencies:** Module 6.1 (`academic_years`, `V17` tables), Phase 05 `CourseRepository`, `CurriculumRepository`, `CurriculumUsageCheckPort`.
- **Schema / Domain:**
  - `course_batches`: `college_id`, `course_id`, `curriculum_id` (FK → `curricula(id, college_id, course_id)`), `academic_year_id`, `code`, `name`, `intake_capacity` (`CHECK >= 1`), `status` (`ACTIVE`/`CLOSED`).
  - `batch_sections`: `college_id`, `batch_id`, `code`, `name`, `capacity` (`CHECK >= 1`), `status` (`ACTIVE`/`INACTIVE`).
  - `mentors`: `college_id`, `staff_code` (`UNIQUE(college_id, staff_code)`), `full_name`, `email`, `phone`, `department`, `status`, nullable `linked_user_id` (`BD-06-05`).
  - `section_mentor_allocations`: `college_id`, `section_id`, `mentor_id`, `roll_start`, `roll_end` (`CHECK(roll_start >= 1 AND roll_end >= roll_start)`), `status` (`ACTIVE`/`INACTIVE`), `effective_from`, `effective_to`.
- **Operational Curriculum Protection (`BD-06-16`):**
  - Replace `DefaultCurriculumUsageCheckService` with `OperationalCurriculumUsageCheckService` returning `true` if `course_batches` or `student_enrollments` reference `(collegeId, curriculumId)`.
  - Batch creation/update acquires `curriculumRepository.findByIdAndCollegeIdWithLock(...)` before checking `status == PUBLISHED` — serializing against `AcademicCurriculumService.reopenToDraft` (`findByIdAndCollegeIdWithLock`) to eliminate TOCTOU races.
- **APIs:** `/api/v1/college/batches`, `/api/v1/college/batches/{batchId}/sections`, `/api/v1/college/mentors`, `/api/v1/college/sections/{sectionId}/mentors`.
- **Frontend Pages:** `BatchesPage.tsx` (View-only), `BatchDetailPage.tsx` (Sections tab, edit/close), `SectionDetailPage.tsx` (capacity, Mentor range allocations), `MentorsPage.tsx`.
- **Safeguards:** Lock `batch_sections` (`PESSIMISTIC_WRITE`) before mentor allocation; reject `roll_end > section.capacity` and interval overlaps (`a.start <= b.end && b.start <= a.end`); sum of active Section capacities validated against Batch `intake_capacity` if configured; preserve Batch pinned `curriculum_id` even when newer Curriculum versions are published.
- **Focused Tests:** `BatchSectionMentorIntegrationTest` (mentor range overlap rejection, capacity bounds, concurrent `reopenToDraft` vs `createBatch` serialization, tenant isolation).
- **Acceptance:** Batches pin published Curricula and block reopening; Sections and non-overlapping Mentor roll ranges work with View-only listings.

---

### Module 6.3 — Student Identity, Admission Foundation & Comprehensive Profile
- **Scope:** Reusable Student Profile (`students`), atomic Student ID sequence (`student_id_sequences`), Enrollment identity/Hall Ticket storage (`student_enrollments`), Student documents (`student_documents`), Student Directory (displaying Hall Ticket Number, View Profile action only), and Comprehensive Student Profile (`BD-06-06`–`10`, `BD-06-12`, `BD-06-17`).
- **Dependencies:** Modules 6.1–6.2 (`academic_years`, `course_batches`, `batch_sections`), `LocalFileSystemDocumentStorageService` / `DocumentValidator`.
- **Schema / Domain:**
  - `student_id_sequences`: `college_id`, `course_code`, `batch_year_key`, `last_sequence`, `UNIQUE(college_id, course_code, batch_year_key)`.
  - `students`: `college_id`, immutable `student_code` (`<COURSE>-<BATCH>-<0001>`, `UNIQUE(college_id, student_code)`), `full_name`, `date_of_birth`, `gender`, `email`, `phone`, optional guardian/address/university identifier fields, `status` (`DRAFT`/`ACTIVE`/`INACTIVE`).
  - `student_enrollments`: `college_id`, `student_id`, `course_id`, `curriculum_id`, `academic_year_id`, `batch_id`, `section_id` (nullable), `hall_ticket_number` (`VARCHAR(64) NULL`, `UNIQUE(college_id, hall_ticket_number)`), `section_roll_number` (`INT NULL`, `UNIQUE(section_id, section_roll_number)`), `admission_date`, `starting_semester_number`, `current_semester_number`, `lifecycle_status`.
- **Safeguards (Guardrails 2 & 3):**
  - **Student ID Sequence:** Atomic MySQL `INSERT INTO student_id_sequences (...) VALUES (..., 1) ON DUPLICATE KEY UPDATE last_sequence = LAST_INSERT_ID(last_sequence + 1)` + `SELECT LAST_INSERT_ID()` — collision-safe on concurrent first-use initialization and bulk import; sequence key uses immutable Course code + admission Batch year/code.
  - **Hall Ticket Number:** Trim whitespace only; preserve case & leading zeros (no numeric parsing/Excel `.0` coercion); `NULL` allowed only in `DRAFT`; mandatory & College-wide unique (`UNIQUE(college_id, hall_ticket_number)`) on final registration; controlled correction endpoint requires reason and writes `student_lifecycle_events` + `audit_events` diff.
- **APIs:** `/api/v1/college/students` (search by Student ID / Hall Ticket / Name, filter by Course/Batch/Section/Status), `/api/v1/college/students/{id}`, `/api/v1/college/students/{id}/hall-ticket`, `/api/v1/college/students/{id}/documents` (upload/download/delete).
- **Frontend Pages:** `StudentsDirectoryPage.tsx` (Hall Ticket column, View Profile only), `StudentProfilePage.tsx` (Personal, Academic Placement, Guardians, Documents, Enrollments, Subject Allocations, Lifecycle & Activity Timeline).
- **Focused Tests:** `StudentIdentityAndProfileIntegrationTest` (concurrent Student ID generation, Hall Ticket leading-zero preservation + uniqueness + audited correction, `SUPER_ADMIN` `403` denial, tenant isolation).
- **Acceptance:** Reusable Student Profiles with immutable Student IDs, mandatory/unique Hall Ticket Numbers on final registration, secure documents, and View-Profile-only Directory.

---

### Module 6.4 — Enrollment, Subject Allocation, Electives & Complete Individual Registration
- **Scope:** Shared transactional `StudentAdmissionAndEnrollmentService` powering `Save Draft`, `Register Student`, and `Register & Enroll` (`BD-06-10`, `BD-06-13`), creating `student_enrollments` + `student_semester_enrollments` + `student_subject_allocations` (auto mandatory Subjects/Labs/non-credit + validated Electives), plus lateral senior-student Semester admission and subsequent Course enrollment (e.g., BCA → MCA reusing `students` profile per `BD-06-09`).
- **Dependencies:** Module 6.3 (`students`, `student_id_sequences`, `student_enrollments`), Phase 05 `Semester`, `ElectiveGroup`, `CurriculumSubject`, `ElectiveFeasibilityValidator`.
- **Shared Transactional Engine (Guardrail 1):**
  1. Lock `College` → `Course` → `Curriculum` (verify `PUBLISHED`) → `CourseBatch` (verify `ACTIVE`, check `intake_capacity`) → `BatchSection` (if provided, verify `ACTIVE`, belongs to Batch, check `capacity` & unique `section_roll_number`).
  2. Create or reuse `Student` (assigning immutable `student_code` on first profile creation via atomic sequence).
  3. Persist `student_enrollments` (if `DRAFT`, Hall Ticket optional & no Semester/Subject allocation yet; if final `Register` / `Register & Enroll`, validate all 9 mandatory fields including Hall Ticket Number and allocate `starting_semester_number` using pinned `curriculum_id`).
  4. Auto-allocate all `CORE` and `NON_CREDIT` `curriculum_subjects` for the target Semester with immutable snapshots (`subject_code`, `subject_name`, `unit_type`, `requirement_type`, `credits`, `max_marks`, `passing_marks`); validate selected `ELECTIVE` IDs against each `elective_groups` `min_select_count`/`max_select_count`/`required_credits` without duplicating existing allocations.
  5. Senior-student admission (`starting_semester_number > 1`): enroll directly in the target Semester without fabricating prior Semester records.
- **APIs:** `POST /api/v1/college/students/registrations` (`mode: SAVE_DRAFT | REGISTER | REGISTER_AND_ENROLL`), `POST /api/v1/college/enrollments/{enrollmentId}/semesters/{semesterNumber}/subjects` (allocate/update electives), `POST /api/v1/college/students/{studentId}/enrollments` (subsequent Course enrollment).
- **Frontend Pages:** `StudentRegistrationPage.tsx` (individual registration + Save Draft / Register / Register & Enroll + elective picker), `StudentProfilePage.tsx` enrollment & Subject allocation tabs.
- **Focused Tests:** `EnrollmentAndSubjectAllocationIntegrationTest` (draft vs final registration validation, auto-allocation snapshots surviving later catalog edits, elective bound validation, senior-student Semester 3 admission, reusable profile BCA → MCA, batch/section capacity race).
- **Acceptance:** Single authoritative transactional admission/enrollment engine operational end-to-end for individual registration, draft completion, and Subject/Elective allocation.

---

### Module 6.5 — Bulk Student Import & Validation
- **Scope:** XLSX & CSV template generation (with College-specific Courses, Batches, Sections reference sheet + instructions), zero-write upload/parse/mapping preview (`student_import_jobs`, `student_import_rows`), duplicate & Hall Ticket validation, and explicit confirmation executing **per-student transactions** via Module 6.4's shared `StudentAdmissionAndEnrollmentService` (`BD-06-11`).
- **Dependencies:** Module 6.4 (`StudentAdmissionAndEnrollmentService`), `poi-ooxml:5.5.1`, `opencsv:5.12.0`.
- **Safeguards (Guardrails 3 & 6):**
  - **Zero-Write Preview:** Upload/preview writes ONLY to `student_import_jobs` (`PREVIEWED`) and `student_import_rows` — zero writes to `students`, `student_enrollments`, or `student_id_sequences` during preview!
  - **Text Coercion Prevention:** Force Apache POI `DataFormatter` / `CELL_TYPE_STRING` extraction for Hall Ticket Numbers and dates so leading zeros are never stripped and numeric `.0` suffixes are never introduced.
  - **Confirmation & Idempotency:** Lock `student_import_jobs` (`PESSIMISTIC_WRITE`) on confirm (`PREVIEWED → EXECUTING → COMPLETED`); reject duplicate confirm (`409 IMPORT_ALREADY_EXECUTED`); revalidate every valid row under live locks before invoking `StudentAdmissionAndEnrollmentService` in `REQUIRES_NEW` per row so one row failure never rolls back valid rows, and generate downloadable CSV/XLSX error report with formula-injection neutralization.
- **APIs:** `GET /api/v1/college/students/import/template?format=xlsx|csv`, `POST /api/v1/college/students/import/preview`, `POST /api/v1/college/students/import/{jobId}/confirm`, `GET /api/v1/college/students/import/{jobId}`, `GET /api/v1/college/students/import/{jobId}/errors`.
- **Frontend Pages:** `BulkStudentImportPage.tsx` (template download, upload, custom column mapping, zero-write preview table, confirm import, error report download).
- **Focused Tests:** `BulkStudentImportIntegrationTest` (zero-write preview verification, missing/duplicate Hall Ticket rejection, leading-zero preservation, per-row transactional isolation, duplicate confirmation rejection, `SUPER_ADMIN` `403`).
- **Acceptance:** Bulk XLSX/CSV import previews cleanly without mutating operational tables/sequences, confirms idempotently, and delegates all admissions to the shared engine.

---

### Module 6.6 — Semester Promotion & Student Lifecycle
- **Scope:** Individual and bulk Semester promotion (`BD-06-14`) using the student's pinned Curriculum (without examination/backlog/fee gates), controlled Section transfer (`BD-06-03`), lifecycle state transitions (`DRAFT`, `ADMITTED`, `ACTIVE`, `ON_HOLD`, `DISCONTINUED`, `TRANSFERRED`, `COMPLETED`), eligible unused `DRAFT` deletion (`BD-06-15`), and `student_lifecycle_events` history.
- **Dependencies:** Modules 6.4–6.5.
- **Safeguards (Guardrail 7):**
  - **Promotion:** Preview eligible students; confirm inside transaction locking `student_enrollments`, marking current `student_semester_enrollments` as `PROMOTED` (preserving history & allocations), creating next Semester enrollment (`current_semester_number + 1`) from the **pinned `curriculum_id`**, and auto-allocating next Semester mandatory Subjects/Labs; reject promotion past `curriculum.duration_semesters` (use `COMPLETED` lifecycle transition instead) or for `ON_HOLD` / `DISCONTINUED` / `TRANSFERRED` enrollments.
  - **Lifecycle & Deletion:** Reject hard deletion (`409 STUDENT_IN_OPERATIONAL_USE`) if any enrollment is `ADMITTED+` or has Semester/Subject records; allow hard deletion only for unused `DRAFT` records. Record actor, timestamp, and reason in `student_lifecycle_events` + `audit_events`.
- **APIs:** `POST /api/v1/college/enrollments/promotions/preview`, `POST /api/v1/college/enrollments/promotions/confirm`, `POST /api/v1/college/enrollments/{id}/lifecycle`, `POST /api/v1/college/enrollments/{id}/transfer-section`, `DELETE /api/v1/college/students/{id}` (unused draft only).
- **Frontend Pages:** `SemesterPromotionPage.tsx` (preview & bulk/individual promotion), `StudentProfilePage.tsx` lifecycle actions, Section transfer dialog, and timeline tab.
- **Focused Tests:** `SemesterPromotionAndLifecycleIntegrationTest` (pinned curriculum preserved during promotion even when newer curriculum published, prior semester preserved, lifecycle transition guards, unused draft delete vs operational delete rejection).
- **Acceptance:** Individual & bulk promotions, Section transfers, and lifecycle transitions preserve full historical records.

---

### Module 6.7 — Consolidated Verification & Operational Hardening
- **Scope:** Cross-module concurrency, tenant isolation, and operational Curriculum protection verification (`BD-06-16`, `BD-06-17`), navigation activation (`ca-students` in `navigation.ts`), frontend route guards, and Phase 06 closure readiness.
- **Dependencies:** Modules 6.1–6.6.
- **Focused Verification:**
  - `Phase06CrossTenantAndConcurrencyIntegrationTest`: College A vs College B IDOR across all Student/Batch/Section/Mentor/Import endpoints; `SUPER_ADMIN` blocked (`403`) on Student personal/document/export endpoints; concurrent `reopenToDraft` vs `createBatch`/`registerAndEnroll`; concurrent Student ID generation & Section capacity races.
  - Frontend: `phase06-route-guards.test.tsx`, `npx tsc -b`, `npm run build`.
- **Acceptance:** All Phase 06 focused backend/frontend tests and builds pass; ready for isolated V17 cutover rehearsal and owner manual acceptance.

---

## 3. Genuine Unresolved Items (None Blocking)

- **No architectural blockers.** Confirm `poi-ooxml:5.5.1` and `opencsv:5.12.0` addition to `backend/pom.xml` upon plan approval.
- **Recommended Defaults (to lock on approval):**
  1. `student_id_sequences` scoped by `(college_id, course_code, batch_year_key)` (`<COURSE>-<BATCH_YEAR>-<0001>`).
  2. `hall_ticket_number` uniqueness enforced College-wide (`UNIQUE(college_id, hall_ticket_number)`), nullable only in `DRAFT`.
