# Acadlytic — Phase 05 Final Module Breakdown & Dependency Plan v1.0

**Document ID:** `Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.0.md`  
**Date:** `2026-12-04`  
**Phase:** Phase 05 — Academic Structure (Courses, Curricula, Semesters, Subjects & Credits)  
**Implementation Status:** `NOT_STARTED`  
**Classification:** Consolidated Architectural Planning & Documentation Only (no code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This plan establishes the final, dependency-ordered architecture and 4-module execution blueprint for **Phase 05 — Academic Structure (Courses, Curricula, Semesters, Subjects & Credits)**, incorporating all eight project-owner-approved business decisions (`BD-05-01` through `BD-05-08`, approved `2026-12-04`) and the authoritative **V10 Tenant Ownership Architecture**.

Key architectural highlights:
- **Courses & Basic Curriculum Versioning (`BD-05-01`, `BD-05-06`):** Standardizes on `Course` / `courses` (`/api/v1/academic/courses`, `/college/academic/courses`) with multi-version `curricula` (`DRAFT`, `PUBLISHED`, `ARCHIVED`), cloning, and snapshot-protected historical immutability.
- **Reusable Subject Catalog + Curriculum Mapping (`BD-05-02`, `BD-05-05`):** Separates college-scoped `subjects` (catalog identity) from `curriculum_subjects` (semester placement, `DECIMAL(4,2)` credits, `unit_type`, `requirement_type`, optional marks, and assignment codes), with separate **Add Subject** and **Add Lab** UI flows backed by a single unified domain model.
- **Coherent Elective Credit Accounting (`BD-05-05`):** Introduces a minimal `elective_groups` table so required curriculum credits (`CORE` + `elective_groups.required_credits`) are cleanly distinguished from total available elective credits.
- **Strict Tenant Isolation & Aggregate Concurrency (`BD-05-08`):** Enforces `COLLEGE_OWNER` and `COLLEGE_ADMIN` shared operational access via `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()`, composite tenant-safe foreign keys, `ON DELETE RESTRICT`, `@Version` optimistic locking, and pessimistic curriculum-level locking during structural mutations and publication.
- **4-Module Delivery (`5.1`–`5.4`):** Forward-only `V13` schema foundation, unified backend APIs, coherent frontend workspaces with real `Active Courses` dashboard integration, and focused verification (preserving Phase 13 deferral for full regression and 59 legacy frontend tests).

---

## 2. Approved Business Decisions (`BD-05-01` – `BD-05-08`)

All eight decisions were formally approved on `2026-12-04` and supersede conflicting pre-V10 or `Program`-based proposals:

1. **`BD-05-01` — Courses Terminology:** Standardize on `courses` (DB), `Course` (Java), `/api/v1/academic/courses` (API), `/college/academic/courses` (UI route), `Courses` (navigation), and `Active Courses` (dashboard KPI). Historical references requiring later reconciliation: `docs/08-task-breakdown/roadmap.md` (`L254–268`), `docs/08-task-breakdown/tasks.md` (`L258–299`), `docs/03-prd/functional-requirements.md` (`FR-ACADEMIC-001`), `frontend/src/config/navigation.ts` (`ca-programs`), and `frontend/src/pages/dashboard/CollegeAdminDashboardPage.tsx` (`Active Programs`, `Manage Programs`).
2. **`BD-05-02` — Subject Catalog + Curriculum Mapping (Option C):** College-scoped reusable `subjects` catalog (identity, `code`, `name`, lifecycle) separated from `curriculum_subjects` (semester placement, `credits`, `unit_type`, `requirement_type`, `max_marks`, `passing_marks`, optional `assignment_code`). Subjects are never auto-merged by name.
3. **`BD-05-03` — Curriculum Semesters Only (Option A):** Phase 05 `semesters` represent ordered curriculum terms (`1..N`). Operational academic years, sessions, and cohorts are deferred to Phases 06–07; no `academic_years` table in Phase 05.
4. **`BD-05-04` — Existing University Affiliation (Option A):** Reuse `colleges.affiliated_university`. No `universities` table or `SUPER_ADMIN` university catalog management.
5. **`BD-05-05` — Configurable Subjects, Labs, Credits & Marks:** `DECIMAL(4,2)` / `BigDecimal` credits; editable UI presets (UG Theory `4.00`, UG Lab `2.00`, PG Theory `4.00`, PG Lab `4.00` / `1.50`); separated `unit_type` (`THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`) and `requirement_type` (`CORE`, `ELECTIVE`, `NON_CREDIT`); unified backend for **Add Subject** and **Add Lab**; optional marks; minimal `elective_groups` for accurate credit totals.
6. **`BD-05-06` — Basic Curriculum Versioning:** `Course` -> `Curriculum` (`DRAFT`, `PUBLISHED`, `ARCHIVED`) -> `Semester` -> `CurriculumSubject`. Supports cloning into a new `DRAFT`, immutable `PUBLISHED`/`ARCHIVED` structure, and snapshot fields protecting historical curricula from catalog edits.
7. **`BD-05-07` — Academic Record Lifecycle:** Unused records may be edited/deleted safely; referenced or published records are immutable/non-deletable (`ON DELETE RESTRICT`); Course deactivation blocks new publication/enrollment without cascading child mutations.
8. **`BD-05-08` — Tenant Academic Access (Option A):** Only `COLLEGE_OWNER` and `COLLEGE_ADMIN` of an `APPROVED` and `ACTIVE` college may access Phase 05 APIs/UI. `SUPER_ADMIN` receives `403`. Server-derived `collegeId` only.

---

## 3. Final Domain Architecture & ER Diagram

- **College** owns **Courses** and **Subject Catalog** entries.
- **Course** owns **Curriculum** versions (`DRAFT`, `PUBLISHED`, `ARCHIVED`).
- **Curriculum** owns **Semesters** (`1..N`) and **Elective Groups**.
- **Semester** contains **Curriculum Subject** assignments (optionally grouped under an **Elective Group**).
- **Curriculum Subject** references a **Subject Catalog** entry and stores snapshot identity fields.

```mermaid
erDiagram
    COLLEGES ||--o{ COURSES : "owns (college_id)"
    COLLEGES ||--o{ SUBJECTS : "owns catalog (college_id)"
    COURSES ||--o{ CURRICULA : "versions (course_id)"
    CURRICULA ||--o{ SEMESTERS : "contains (curriculum_id)"
    SEMESTERS ||--o{ ELECTIVE_GROUPS : "defines (semester_id)"
    SEMESTERS ||--o{ CURRICULUM_SUBJECTS : "assigns (semester_id)"
    ELECTIVE_GROUPS ||--o{ CURRICULUM_SUBJECTS : "groups optional (elective_group_id)"
    SUBJECTS ||--o{ CURRICULUM_SUBJECTS : "referenced by (subject_id)"
```

---

## 4. Proposed Database Schema (`V13`) & Integrity Constraints

All tables use `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci`, `BIGINT AUTO_INCREMENT` PKs, UTC `TIMESTAMP` (`created_at`, `updated_at`), `version BIGINT NOT NULL DEFAULT 0` (`@Version`), and `ON DELETE RESTRICT` on every foreign key. Composite unique keys `(id, college_id)` / `(id, college_id, curriculum_id)` prevent cross-tenant or cross-curriculum mismatches at the database level (consistent with `V6` composite FK conventions).

### 4.1 `courses`
- **Purpose:** Tenant-owned academic degree programs (e.g., BCA, MCA, B.Com).
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(200) NOT NULL`), `degree_type` (`VARCHAR(30) NOT NULL`, e.g., `UG`, `PG`, `DIPLOMA`, `CERTIFICATE`), `duration_semesters` (`INT NOT NULL`), `status` (`VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `uq_courses_id_college UNIQUE (id, college_id)` (supports composite child FKs)
  - `uq_courses_college_code UNIQUE (college_id, code)`
  - `chk_courses_duration CHECK (duration_semesters BETWEEN 1 AND 20)`
  - `chk_courses_status CHECK (status IN ('ACTIVE', 'INACTIVE'))`
  - `idx_courses_college_status (college_id, status)`

### 4.2 `curricula`
- **Purpose:** Versioned curriculum definitions for a `Course` (`DRAFT`, `PUBLISHED`, `ARCHIVED`).
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `course_id` (`BIGINT NOT NULL`), `version_number` (`INT NOT NULL`), `version_label` (`VARCHAR(64) NOT NULL`), `duration_semesters` (`INT NOT NULL` — copied from Course at creation so future Course duration edits do not alter historical curricula), `status` (`VARCHAR(20) NOT NULL DEFAULT 'DRAFT'`), `cloned_from_curriculum_id` (`BIGINT NULL` self-FK), `published_at` (`TIMESTAMP NULL`), `archived_at` (`TIMESTAMP NULL`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_curricula_course_college FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id) ON DELETE RESTRICT`
  - `uq_curricula_id_college UNIQUE (id, college_id)`
  - `uq_curricula_id_college_course UNIQUE (id, college_id, course_id)`
  - `uq_curricula_course_version UNIQUE (course_id, version_number)`
  - `chk_curricula_version_number CHECK (version_number >= 1)`
  - `chk_curricula_duration CHECK (duration_semesters BETWEEN 1 AND 20)`
  - `chk_curricula_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))`
  - `idx_curricula_college_course_status (college_id, course_id, status)`

### 4.3 `semesters`
- **Purpose:** Ordered curriculum terms (`1..duration_semesters`) belonging to a `Curriculum`.
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_number` (`INT NOT NULL`), `name` (`VARCHAR(100) NOT NULL`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_semesters_curriculum_college FOREIGN KEY (curriculum_id, college_id) REFERENCES curricula (id, college_id) ON DELETE RESTRICT`
  - `uq_semesters_id_college_curriculum UNIQUE (id, college_id, curriculum_id)`
  - `uq_semesters_curriculum_number UNIQUE (curriculum_id, semester_number)`
  - `chk_semesters_number CHECK (semester_number >= 1)`

### 4.4 `elective_groups`
- **Purpose:** Minimal grouping within a `Semester` so required elective credits are counted accurately without counting every available elective option.
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_id` (`BIGINT NOT NULL`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(120) NOT NULL`), `min_select_count` (`INT NOT NULL DEFAULT 1`), `max_select_count` (`INT NOT NULL DEFAULT 1`), `required_credits` (`DECIMAL(5,2) NOT NULL`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_eg_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id) REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT`
  - `uq_eg_id_semester_owner UNIQUE (id, college_id, curriculum_id, semester_id)`
  - `uq_eg_semester_code UNIQUE (semester_id, code)`
  - `chk_eg_counts CHECK (min_select_count >= 1 AND max_select_count >= min_select_count)`
  - `chk_eg_required_credits CHECK (required_credits >= 0)`

### 4.5 `subjects`
- **Purpose:** Reusable college-scoped Subject & Lab catalog.
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(200) NOT NULL`), `default_unit_type` (`VARCHAR(20) NOT NULL DEFAULT 'THEORY'`), `status` (`VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `uq_subjects_id_college UNIQUE (id, college_id)`
  - `uq_subjects_college_code UNIQUE (college_id, code)`
  - `chk_subjects_unit_type CHECK (default_unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR'))`
  - `chk_subjects_status CHECK (status IN ('ACTIVE', 'INACTIVE'))`
  - `idx_subjects_college_status (college_id, status)`

### 4.6 `curriculum_subjects`
- **Purpose:** Curriculum-specific assignment of a catalog `Subject` to a `Semester` with independent credits, classifications, marks, optional university/assignment code, and historical identity snapshots.
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_id` (`BIGINT NOT NULL`), `subject_id` (`BIGINT NOT NULL`), `elective_group_id` (`BIGINT NULL`), `assignment_code` (`VARCHAR(32) NULL`), `snapshot_subject_code` (`VARCHAR(32) NOT NULL`), `snapshot_subject_name` (`VARCHAR(200) NOT NULL`), `unit_type` (`VARCHAR(20) NOT NULL`), `requirement_type` (`VARCHAR(20) NOT NULL`), `credits` (`DECIMAL(4,2) NOT NULL`), `max_marks` (`DECIMAL(6,2) NULL`), `passing_marks` (`DECIMAL(6,2) NULL`), `display_order` (`INT NOT NULL DEFAULT 1`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_cs_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id) REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT`
  - `fk_cs_subject_college FOREIGN KEY (subject_id, college_id) REFERENCES subjects (id, college_id) ON DELETE RESTRICT`
  - `fk_cs_elective_group_owner FOREIGN KEY (elective_group_id, college_id, curriculum_id, semester_id) REFERENCES elective_groups (id, college_id, curriculum_id, semester_id) ON DELETE RESTRICT`
  - `uq_cs_semester_subject UNIQUE (semester_id, subject_id)`
  - `uq_cs_curriculum_assignment_code UNIQUE (curriculum_id, assignment_code)` *(MySQL allows multiple `NULL`s when `assignment_code` is omitted)*
  - `chk_cs_unit_type CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR'))`
  - `chk_cs_requirement_type CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT'))`
  - `chk_cs_credits CHECK (credits >= 0 AND (requirement_type <> 'NON_CREDIT' OR credits = 0))`
  - `chk_cs_elective_group_link CHECK ((requirement_type = 'ELECTIVE' AND elective_group_id IS NOT NULL) OR (requirement_type <> 'ELECTIVE' AND elective_group_id IS NULL))`
  - `chk_cs_marks CHECK ((max_marks IS NULL AND passing_marks IS NULL) OR (max_marks > 0 AND (passing_marks IS NULL OR (passing_marks >= 0 AND passing_marks <= max_marks))))`
  - `idx_cs_curriculum_code (curriculum_id, snapshot_subject_code)` *(indexed for future Phase 07–09 result matching)*

---

## 5. Identity & Uniqueness Rules

- **Normalization:** All `code` and `assignment_code` values are trimmed and uppercased before persistence and uniqueness checks.
- **Course Code:** Unique per college (`(college_id, code)`).
- **Subject Catalog Code:** Unique per college (`(college_id, code)`). Two subjects with identical names but distinct codes remain distinct catalog entries (never auto-merged).
- **Curriculum Subject Uniqueness:** A catalog subject may appear at most once per `Semester` (`(semester_id, subject_id)`), though it may appear in different curricula or different semesters with independent credits/marks/classifications.
- **Assignment Code Uniqueness:** Optional `assignment_code` (when a university-specific paper code differs from the catalog code) is unique per curriculum (`(curriculum_id, assignment_code)`). Future Phase 07–09 result matching resolves within a student's bound `curriculum_id` using `COALESCE(assignment_code, snapshot_subject_code)`—eliminating ambiguity.

---

## 6. Curriculum Lifecycle & Historical Preservation

### 6.1 State Transitions
- `DRAFT -> PUBLISHED`: Allowed only when parent `Course` is `ACTIVE`, `semesters` count equals `curricula.duration_semesters` (numbered `1..N`), every semester has `>= 1` subject assignment, and every `elective_group` has at least `min_select_count` assigned subjects and achievable `required_credits` (`SUM(group_subject_credits) >= required_credits`).
- `PUBLISHED -> ARCHIVED`: Allowed at any time. Archived curricula remain historically readable (`GET`) and valid for existing enrolled students, but cannot be selected for new enrollments in Phase 06+.
- `PUBLISHED` / `ARCHIVED` -> structural edits: **Blocked (`409 CURRICULUM_IMMUTABLE`)**. Changes require cloning into a new `DRAFT`.
- Multiple `PUBLISHED` curricula may coexist on a single `Course` to support different admission cohorts; Phase 06 `student_enrollments` will explicitly bind `curriculum_id` (defaulting to the latest published `version_number` if omitted).

### 6.2 Historical Snapshot Strategy
- `curriculum_subjects` stores `snapshot_subject_code` and `snapshot_subject_name`. While `Curriculum.status == 'DRAFT'`, catalog updates may optionally sync or refresh draft snapshots; once `Curriculum` transitions to `PUBLISHED` or `ARCHIVED`, `snapshot_subject_code`, `snapshot_subject_name`, `credits`, `unit_type`, `requirement_type`, `max_marks`, `passing_marks`, `assignment_code`, and `semester_id` are frozen permanently.

### 6.3 Operation-by-Operation Lifecycle Matrix

| Entity | Edit Metadata / Config | Change Code | Delete | Deactivate / Archive |
|---|---|---|---|---|
| **Course** | Allowed (`ACTIVE` or `INACTIVE`); `duration_semesters` edit does not alter existing `curricula` | Allowed only if 0 `curricula` exist (`409` otherwise) | Allowed only if 0 `curricula` exist (`409` otherwise) | `ACTIVE <-> INACTIVE`; `INACTIVE` blocks new curriculum `DRAFT`/publish & future Phase 06 enrollment; no child cascade |
| **Curriculum** | `version_label` editable in `DRAFT` only | `version_number` immutable | Allowed only in `DRAFT` (and 0 Phase 06+ enrollments) | `DRAFT -> PUBLISHED -> ARCHIVED` |
| **Semester** | Editable only when parent `Curriculum` is `DRAFT` | `semester_number` editable only in `DRAFT` | Allowed only in `DRAFT` when 0 `curriculum_subjects` & 0 `elective_groups` exist | Governed by parent `Curriculum` |
| **Elective Group** | Editable only in `DRAFT` | Editable only in `DRAFT` | Allowed only in `DRAFT` when 0 `curriculum_subjects` linked | Governed by parent `Curriculum` |
| **Subject (Catalog)** | `name` / `default_unit_type` editable; never mutates `PUBLISHED`/`ARCHIVED` snapshots | Allowed only if 0 `curriculum_subjects` reference it (`409` otherwise) | Allowed only if 0 `curriculum_subjects` reference it (`409` otherwise) | `ACTIVE <-> INACTIVE`; `INACTIVE` prevents new `DRAFT` assignments while preserving existing usages |
| **Curriculum Subject** | Editable only when parent `Curriculum` is `DRAFT` | `assignment_code` editable only in `DRAFT` | Allowed only when parent `Curriculum` is `DRAFT` | Governed by parent `Curriculum` |

---

## 7. Credit, Marks & Elective Configuration

- **Credits:** `DECIMAL(4,2)` (`0.00` to `99.99`).
  - `NON_CREDIT`: `credits` must equal `0.00`.
  - `CORE` & `ELECTIVE`: `credits >= 0.00` (zero-credit core/elective units permitted if explicitly configured).
  - UI convenience presets (UG Theory `4.00`, UG Lab `2.00`, PG Theory `4.00`, PG Lab `4.00` / `1.50`) populate draft forms only; persisted `curriculum_subjects.credits` are always authoritative.
- **Marks:** Optional `max_marks` and `passing_marks` (`DECIMAL(6,2)`). If `passing_marks` is set, `max_marks` is required; `max_marks > 0` and `0 <= passing_marks <= max_marks`.
- **Elective Grouping & Credit Totals:**
  - Every `ELECTIVE` assignment belongs to an `ElectiveGroup` on its `Semester`.
  - **Semester Required Credits** = `SUM(CORE credits)` + `SUM(elective_group.required_credits)`.
  - **Semester Available Elective Credits** = `SUM(ELECTIVE credits)`.
  - **Curriculum Required Credits** = sum of Semester Required Credits across all semesters.

---

## 8. Tenant Isolation & Role Permissions

- **Roles:** `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on all `/api/v1/academic/**` endpoints. `SUPER_ADMIN` receives `403`.
- **Guard:** Every service method starts with `College college = collegeAccessGuard.requireApprovedAndActiveCurrentCollege();` (deriving `collegeId` from `SecurityContextService`, enforcing `APPROVED` + `ACTIVE`, `!permanentlyRejected`, `archivedAt == null`).
- **Frontend:** `/college/academic/**` routes wrapped in `ProtectedRoute` -> `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` -> `CollegeApprovalGuard`.
- **Session & CSRF:** Inherits `SecurityConfig` JDBC session validation (`SessionValidationFilter`) and SPA `X-XSRF-TOKEN` enforcement.

---

## 9. Transaction & Concurrency Strategy

- **Aggregate Locking:** Structural mutations (`semesters`, `elective_groups`, `curriculum_subjects`) and lifecycle transitions (`publish`, `archive`) acquire a `PESSIMISTIC_WRITE` lock (`3000ms` timeout, matching `CollegeRepository`) on the parent `Curriculum` row within `@Transactional(rollbackFor = Exception.class)`, preventing concurrent `DRAFT` edits from racing with `publish`.
- **Optimistic Locking:** All mutable entities carry `@Version Long version`. Update/transition requests include `expectedVersion`; mismatches throw `AppException(409, "STALE_ACADEMIC_VERSION", ...)` (and `GlobalExceptionHandler` maps `ObjectOptimisticLockingFailureException` to `409`).
- **Audit Events:** Add `AuditEventType` constants (all `<= 64` chars, compatible with `V3` `audit_events.event_type VARCHAR(64)` which has no `CHECK` constraint): `ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`.

---

## 10. Proposed REST API Inventory

All endpoints use `ApiResponse<T>` (and `PageResponse<T>` for paginated lists), `@Valid`, `COLLEGE_OWNER`/`COLLEGE_ADMIN` authorization, and server-derived `collegeId`:

| Method & Path | Responsibility | Lifecycle / Concurrency | Key Errors |
|---|---|---|---|
| `GET /api/v1/academic/summary` | Active courses count, draft/published curricula count, active subjects count | Read-only | `403` |
| `GET /api/v1/academic/courses` | Paginated/filtered list of college courses | Read-only | `403` |
| `POST /api/v1/academic/courses` | Create course | Uniqueness `(college_id, code)` | `400`, `403`, `409` |
| `GET /api/v1/academic/courses/{courseId}` | Get course + curriculum versions summary | Tenant check | `403`, `404` |
| `PUT /api/v1/academic/courses/{courseId}` | Update course metadata / code (if no curricula) | `expectedVersion` (`409`) | `400`, `403`, `404`, `409` |
| `PATCH /api/v1/academic/courses/{courseId}/status` | Activate / Deactivate course | `expectedVersion` (`409`) | `400`, `403`, `404`, `409` |
| `DELETE /api/v1/academic/courses/{courseId}` | Delete unused course (0 curricula) | `expectedVersion` | `403`, `404`, `409` |
| `POST /api/v1/academic/courses/{courseId}/curricula` | Create new `DRAFT` curriculum | Course must be `ACTIVE` | `400`, `403`, `404`, `409` |
| `GET /api/v1/academic/curricula/{curriculumId}` | Full curriculum tree (semesters, elective groups, subjects, credit totals) | Tenant check | `403`, `404` |
| `POST /api/v1/academic/curricula/{curriculumId}/clone` | Clone curriculum into new `DRAFT` | Course must be `ACTIVE` | `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/publish` | Validate completeness & publish (`DRAFT -> PUBLISHED`) | `PESSIMISTIC_WRITE` + `expectedVersion` | `400`, `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/archive` | Archive published curriculum (`PUBLISHED -> ARCHIVED`) | `PESSIMISTIC_WRITE` + `expectedVersion` | `403`, `404`, `409` |
| `DELETE /api/v1/academic/curricula/{curriculumId}` | Delete unused `DRAFT` curriculum | `DRAFT` only + `expectedVersion` | `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/curricula/{curriculumId}/semesters[/{semesterId}]` | Configure semesters in `DRAFT` curriculum | `DRAFT` + `PESSIMISTIC_WRITE` + `expectedVersion` | `400`, `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/elective-groups[/{groupId}]` | Configure elective groups in `DRAFT` curriculum | `DRAFT` + `PESSIMISTIC_WRITE` + `expectedVersion` | `400`, `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/subjects[/{assignmentId}]` | Assign/update/remove catalog subject or lab in `DRAFT` semester | `DRAFT` + `PESSIMISTIC_WRITE` + `expectedVersion` | `400`, `403`, `404`, `409` |
| `GET/POST /api/v1/academic/subjects` | List/search & create catalog subjects/labs | Uniqueness `(college_id, code)` | `400`, `403`, `409` |
| `PUT/PATCH/DELETE /api/v1/academic/subjects/{subjectId}[/status]` | Update, activate/deactivate, or delete unreferenced catalog subject | `expectedVersion` + reference checks | `400`, `403`, `404`, `409` |

---

## 11. Frontend Management Workspace Inventory

Coherent workspaces under `/college/academic/*` (final visual designs to be reviewed separately before Module 5.3 implementation):
1. **Courses & Curricula (`/college/academic/courses`):** Course list/filter, Create/Edit/Activate/Deactivate/Delete Course modals, expandable or drawer curriculum version list with Create Draft & Clone actions.
2. **Curriculum Builder Workspace (`/college/academic/courses/:courseId/curricula/:curriculumId`):** Semester tabs/accordion, Elective Group management, **Add Subject** & **Add Lab** actions (sharing one modal/form with `unitType` & editable UG/PG credit presets), marks config, live **Required vs. Available Credit Totals**, and **Publish** / **Archive** controls.
3. **Subject & Lab Catalog (`/college/academic/subjects`):** College-wide reusable subject/lab table with **Add Subject** / **Add Lab** creation, edit, and `ACTIVE`/`INACTIVE` lifecycle controls.
4. **Navigation & Dashboard Integration (`navigation.ts`, `CollegeAdminDashboardPage.tsx`):** Rename `Programs` -> `Courses` (`/college/academic/courses`) and `Subjects & Credits` -> `/college/academic/subjects`; keep `Regulations` `SOON` (deferred); connect `Active Courses` KPI and `Manage Courses` quick action to `/api/v1/academic/summary`.

---

## 12. Final Four-Module Breakdown & Dependency Order

| Module | Dependencies | Deliverables | Exclusions | Essential Acceptance Criteria |
|---|---|---|---|---|
| **Module 5.1 — Academic Structure Schema & Entity Foundation** | Approved `BD-05-01`–`BD-05-08`; `V12` baseline | `V13__academic_structure_schema.sql`, JPA entities (`Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `Subject`, `CurriculumSubject`), enums, repositories (with `PESSIMISTIC_WRITE` curriculum lock), `AuditEventType` constants | Business services, REST controllers, frontend UI | `V13` applies cleanly on Testcontainers MySQL `8.0.36`; all FKs, composite tenant keys, `UNIQUE`/`CHECK` constraints verified; `V1`–`V12` untouched |
| **Module 5.2 — Academic Structure Backend Services & REST APIs** | Module 5.1, `CollegeAccessGuard`, `AuditEventService` | Cohesive service/controller groups for (a) Courses/Curricula/Lifecycle, (b) Subject & Lab Catalog, (c) Semesters/ElectiveGroups/CurriculumSubjects/Summary; `@Version` & `PESSIMISTIC_WRITE` concurrency; audit logging | Frontend UI, enrollment, result processing, `SUPER_ADMIN` CRUD | `COLLEGE_OWNER` & `COLLEGE_ADMIN` CRUD + clone/publish/archive work; cross-tenant, inactive/unapproved college & `SUPER_ADMIN` get `403`; duplicate codes, stale versions & `PUBLISHED` edits get `409`; credit/marks/elective rules enforced |
| **Module 5.3 — Academic Structure Frontend Management UI** | Module 5.2, separate visual design review, `CollegeApprovalGuard` | `/college/academic/courses`, `/college/academic/courses/:courseId/curricula/:curriculumId`, `/college/academic/subjects`; `navigation.ts` updates; `CollegeAdminDashboardPage` `Active Courses` KPI; loading/empty/error/409 conflict states; Light/Dark/System theme & responsive layout | Regulations page (`SOON`), student/exam/result UIs | Approved & active `COLLEGE_OWNER`/`COLLEGE_ADMIN` can complete full Course -> Curriculum -> Semester -> Subject/Lab -> Publish/Clone/Archive workflows; `tsc -b` & `npm run build` clean |
| **Module 5.4 — Focused Integrated Verification** | Modules 5.1–5.3 | Focused Testcontainers MySQL `8.0.36` tests (migration, lifecycle, snapshot immutability, credit/elective math, tenant isolation, role access, publish-vs-edit concurrency) + focused Vitest UI tests + owner manual acceptance | Full-project regression & 59 legacy frontend tests (deferred to Phase 13) | All Phase 05 focused backend & frontend tests pass; owner manual acceptance passes |

---

## 13. Migration Safety Strategy

- **Baseline:** `V12` (`V1`–`V12` strictly immutable). Next migration: `V13__academic_structure_schema.sql`.
- **Isolated Verification:** All `V13` development/CI verification runs exclusively against **Testcontainers MySQL `8.0.36`**.
- **Shared Local DB Cutover Gate:** Before applying `V13` to `127.0.0.1:3306/acadlytic`, require: (1) explicit owner cutover authorization, (2) verified DB backup, (3) restore rehearsal, and (4) passing read-only preflight—preserving the recorded `V12` historical limitation.

---

## 14. Minimal Verification Strategy

Focus strictly on module-specific automated tests and essential regressions:
- **Backend (Testcontainers MySQL `8.0.36`):** `V13` schema/constraint checks, `COLLEGE_OWNER`/`COLLEGE_ADMIN` shared access vs `SUPER_ADMIN`/cross-tenant/inactive `403`, duplicate code `409`, `PUBLISHED` snapshot immutability under catalog edits, `NON_CREDIT`/`ELECTIVE` credit totals, `publish` vs `DRAFT` edit concurrency (`409`), and `ON DELETE RESTRICT` deletion guards.
- **Frontend:** Focused Vitest tests for new academic workspaces/hooks + `tsc -b` and `npm run build`.
- **Phase 13 Deferral:** Comprehensive full-project regression and modernization of the 59 legacy frontend tests (`onboarding-dashboard.test.tsx`, `super-admin-review.test.tsx`) remain deferred to **Phase 13**.

---

## 15. Material Blockers

- **Technical / Architectural Blockers:** **None.**
- **Pre-Implementation Gate:** Owner approval of this consolidated plan (and separate visual design review prior to Module 5.3 frontend implementation).

PHASE 05 FINAL MODULE BREAKDOWN & DEPENDENCY PLAN — READY FOR OWNER APPROVAL
