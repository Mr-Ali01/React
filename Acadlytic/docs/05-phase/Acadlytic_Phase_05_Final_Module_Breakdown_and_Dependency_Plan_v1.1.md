# Acadlytic — Phase 05 Final Module Breakdown & Dependency Plan v1.1

**Document ID:** `Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md`  
**Date:** `2026-12-04`  
**Supersedes:** `Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.0.md`  
**Phase:** Phase 05 — Academic Structure (Courses, Curricula, Semesters, Subjects & Credits)  
**Implementation Status:** `NOT_STARTED`  
**Classification:** Consolidated Technical Planning & Documentation Only (no code, migrations, or tests modified/executed)  

---

## 1. Executive Summary

This consolidated `v1.1` plan incorporates all five technical planning corrections (`COR-05-01` through `COR-05-05`) onto the accepted six-table academic architecture and four-module delivery structure for **Phase 05 — Academic Structure (Courses, Curricula, Semesters, Subjects & Credits)**, while preserving all eight owner-approved business decisions (`BD-05-01` through `BD-05-08`).

### Correction Traceability Table (`COR-05-01` – `COR-05-05`)

| Correction ID | Finding Resolved | Key `v1.1` Resolution | Target Sections |
|---|---|---|---|
| **`COR-05-01`** | Ambiguous `COALESCE(assignment_code, snapshot_subject_code)` uniqueness | Added `GENERATED ALWAYS AS (COALESCE(assignment_code, snapshot_subject_code)) STORED` column `effective_code` with `UNIQUE (semester_id, effective_code)`; explicit semester-scoped matching rule for Phases 07–09 | §4.6, §5 |
| **`COR-05-02`** | Insufficient elective feasibility check (`SUM >= required_credits`) | Added publication-time option-count check (`N >= max_select_count`) and exact subset-sum feasibility check (`k` in `[min_select_count, max_select_count]` summing to `required_credits`) | §6.1, §7 |
| **`COR-05-03`** | Missing aggregate versioning protocol & concurrency lock ordering | Defined 5-step `Curriculum` aggregate locking/versioning protocol, `@Version` force-increment semantics, top-down lock ordering (`College -> Course -> Curriculum -> Subject`), and 5 race resolutions | §9 |
| **`COR-05-04`** | Clone lineage FK, snapshot determinism, duration & safe draft deletion | Added composite self-FK `fk_curricula_cloned_from`, deterministic snapshot & clone rules (including inactive catalog subjects), controlled reverse-order draft deletion, and explicit Phase 06 enrollment binding | §4.2, §6 |
| **`COR-05-05`** | NULL-safe marks `CHECK`, missing draft update/delete contracts & `V13` startup safeguard | Fixed 3-branch NULL-safe SQL `CHECK` for marks, added `PUT /curricula/{id}` & `refresh-snapshots`, standardized `expectedCurriculumVersion` + deletion audit events, and added `V13` startup/preflight safeguard | §4.6, §9, §10, §13 |

---

## 2. Approved Business Decisions (`BD-05-01` – `BD-05-08`)

All eight decisions remain formally approved (`2026-12-04`) and unchanged:

1. **`BD-05-01` — Courses Terminology:** Standardize on `courses` (DB), `Course` (Java), `/api/v1/academic/courses` (API), `/college/academic/courses` (UI route), `Courses` (navigation), and `Active Courses` (dashboard KPI). Historical `Programs` references in `roadmap.md`, `tasks.md`, `functional-requirements.md`, `navigation.ts`, and `CollegeAdminDashboardPage.tsx` will be reconciled during Phase 05 execution.
2. **`BD-05-02` — Subject Catalog + Curriculum Mapping (Option C):** College-scoped reusable `subjects` catalog separated from `curriculum_subjects` configuration. Subjects are never auto-merged by name.
3. **`BD-05-03` — Curriculum Semesters Only (Option A):** Ordered curriculum terms (`1..N`) only; academic years and operational cohorts deferred to Phases 06–07.
4. **`BD-05-04` — Existing University Affiliation (Option A):** Reuse `colleges.affiliated_university`; no `universities` table or `SUPER_ADMIN` university management.
5. **`BD-05-05` — Configurable Subjects, Labs, Credits & Marks:** `DECIMAL(4,2)` / `BigDecimal` credits; editable UI presets (UG Theory `4.00`, UG Lab `2.00`, PG Theory `4.00`, PG Lab `4.00` / `1.50`); separated `unit_type` (`THEORY`, `PRACTICAL`, `LAB`, `PROJECT`, `SEMINAR`) and `requirement_type` (`CORE`, `ELECTIVE`, `NON_CREDIT`); unified backend for **Add Subject** and **Add Lab**; optional marks; minimal `elective_groups`.
6. **`BD-05-06` — Basic Curriculum Versioning:** `Course` -> `Curriculum` (`DRAFT`, `PUBLISHED`, `ARCHIVED`) -> `Semester` -> `CurriculumSubject`, with cloning and historical snapshot protection.
7. **`BD-05-07` — Academic Record Lifecycle:** Dependency-aware edit, delete (`ON DELETE RESTRICT`), activation/deactivation, and archival rules.
8. **`BD-05-08` — Tenant Academic Access (Option A):** `COLLEGE_OWNER` and `COLLEGE_ADMIN` of an `APPROVED` and `ACTIVE` college only; `SUPER_ADMIN` excluded (`403`); server-derived `collegeId`.

---

## 3. Final Domain Architecture & ER Diagram

```mermaid
erDiagram
    COLLEGES ||--o{ COURSES : "owns (college_id)"
    COLLEGES ||--o{ SUBJECTS : "owns catalog (college_id)"
    COURSES ||--o{ CURRICULA : "versions (course_id)"
    CURRICULA ||--o{ CURRICULA : "cloned_from (optional)"
    CURRICULA ||--o{ SEMESTERS : "contains (curriculum_id)"
    SEMESTERS ||--o{ ELECTIVE_GROUPS : "defines (semester_id)"
    SEMESTERS ||--o{ CURRICULUM_SUBJECTS : "assigns (semester_id)"
    ELECTIVE_GROUPS ||--o{ CURRICULUM_SUBJECTS : "groups optional (elective_group_id)"
    SUBJECTS ||--o{ CURRICULUM_SUBJECTS : "referenced by (subject_id)"
```

---

## 4. Proposed Database Schema (`V13`) & Integrity Constraints

All tables use `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci`, `BIGINT AUTO_INCREMENT` PKs, UTC `TIMESTAMP` (`created_at`, `updated_at`), `version BIGINT NOT NULL DEFAULT 0` (`@Version`), and `ON DELETE RESTRICT` on all foreign keys.

### 4.1 `courses`
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(200) NOT NULL`), `degree_type` (`VARCHAR(30) NOT NULL`), `duration_semesters` (`INT NOT NULL`), `status` (`VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:** `uq_courses_id_college UNIQUE (id, college_id)`, `uq_courses_college_code UNIQUE (college_id, code)`, `chk_courses_duration CHECK (duration_semesters BETWEEN 1 AND 20)`, `chk_courses_status CHECK (status IN ('ACTIVE', 'INACTIVE'))`, `idx_courses_college_status (college_id, status)`.

### 4.2 `curricula`
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `course_id` (`BIGINT NOT NULL`), `version_number` (`INT NOT NULL`), `version_label` (`VARCHAR(64) NOT NULL`), `duration_semesters` (`INT NOT NULL`), `status` (`VARCHAR(20) NOT NULL DEFAULT 'DRAFT'`), `cloned_from_curriculum_id` (`BIGINT NULL`), `published_at` (`TIMESTAMP NULL`), `archived_at` (`TIMESTAMP NULL`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_curricula_course_college FOREIGN KEY (course_id, college_id) REFERENCES courses (id, college_id) ON DELETE RESTRICT`
  - `uq_curricula_id_college UNIQUE (id, college_id)`
  - `uq_curricula_id_college_course UNIQUE (id, college_id, course_id)`
  - `fk_curricula_cloned_from FOREIGN KEY (cloned_from_curriculum_id, college_id, course_id) REFERENCES curricula (id, college_id, course_id) ON DELETE RESTRICT` *(enforces same-college, same-course clone lineage when non-null)*
  - `uq_curricula_course_version UNIQUE (course_id, version_number)`
  - `chk_curricula_version_number CHECK (version_number >= 1)`
  - `chk_curricula_duration CHECK (duration_semesters BETWEEN 1 AND 20)`
  - `chk_curricula_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))`
  - `idx_curricula_college_course_status (college_id, course_id, status)`

### 4.3 `semesters`
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_number` (`INT NOT NULL`), `name` (`VARCHAR(100) NOT NULL`), `version`, `created_at`, `updated_at`.
- **Constraints:** `fk_semesters_curriculum_college FOREIGN KEY (curriculum_id, college_id) REFERENCES curricula (id, college_id) ON DELETE RESTRICT`, `uq_semesters_id_college_curriculum UNIQUE (id, college_id, curriculum_id)`, `uq_semesters_curriculum_number UNIQUE (curriculum_id, semester_number)`, `chk_semesters_number CHECK (semester_number >= 1)`.

### 4.4 `elective_groups`
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_id` (`BIGINT NOT NULL`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(120) NOT NULL`), `min_select_count` (`INT NOT NULL DEFAULT 1`), `max_select_count` (`INT NOT NULL DEFAULT 1`), `required_credits` (`DECIMAL(5,2) NOT NULL`), `version`, `created_at`, `updated_at`.
- **Constraints:** `fk_eg_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id) REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT`, `uq_eg_id_semester_owner UNIQUE (id, college_id, curriculum_id, semester_id)`, `uq_eg_semester_code UNIQUE (semester_id, code)`, `chk_eg_counts CHECK (min_select_count >= 1 AND max_select_count >= min_select_count)`, `chk_eg_required_credits CHECK (required_credits >= 0)`.

### 4.5 `subjects`
- **Columns:** `id` (PK), `college_id` (FK -> `colleges(id)`), `code` (`VARCHAR(32) NOT NULL`), `name` (`VARCHAR(200) NOT NULL`), `default_unit_type` (`VARCHAR(20) NOT NULL DEFAULT 'THEORY'`), `status` (`VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:** `uq_subjects_id_college UNIQUE (id, college_id)`, `uq_subjects_college_code UNIQUE (college_id, code)`, `chk_subjects_unit_type CHECK (default_unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR'))`, `chk_subjects_status CHECK (status IN ('ACTIVE', 'INACTIVE'))`, `idx_subjects_college_status (college_id, status)`.

### 4.6 `curriculum_subjects`
- **Columns:** `id` (PK), `college_id` (`BIGINT NOT NULL`), `curriculum_id` (`BIGINT NOT NULL`), `semester_id` (`BIGINT NOT NULL`), `subject_id` (`BIGINT NOT NULL`), `elective_group_id` (`BIGINT NULL`), `assignment_code` (`VARCHAR(32) NULL`), `snapshot_subject_code` (`VARCHAR(32) NOT NULL`), `snapshot_subject_name` (`VARCHAR(200) NOT NULL`), `effective_code` (`VARCHAR(32) GENERATED ALWAYS AS (COALESCE(assignment_code, snapshot_subject_code)) STORED`), `unit_type` (`VARCHAR(20) NOT NULL`), `requirement_type` (`VARCHAR(20) NOT NULL`), `credits` (`DECIMAL(4,2) NOT NULL`), `max_marks` (`DECIMAL(6,2) NULL`), `passing_marks` (`DECIMAL(6,2) NULL`), `display_order` (`INT NOT NULL DEFAULT 1`), `version`, `created_at`, `updated_at`.
- **Constraints & Indexes:**
  - `fk_cs_semester_owner FOREIGN KEY (semester_id, college_id, curriculum_id) REFERENCES semesters (id, college_id, curriculum_id) ON DELETE RESTRICT`
  - `fk_cs_subject_college FOREIGN KEY (subject_id, college_id) REFERENCES subjects (id, college_id) ON DELETE RESTRICT`
  - `fk_cs_elective_group_owner FOREIGN KEY (elective_group_id, college_id, curriculum_id, semester_id) REFERENCES elective_groups (id, college_id, curriculum_id, semester_id) ON DELETE RESTRICT`
  - `uq_cs_semester_subject UNIQUE (semester_id, subject_id)`
  - `uq_cs_semester_effective_code UNIQUE (semester_id, effective_code)` *(enforces unambiguous paper identity per semester across both explicit `assignment_code` and fallback `snapshot_subject_code`)*
  - `chk_cs_unit_type CHECK (unit_type IN ('THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR'))`
  - `chk_cs_requirement_type CHECK (requirement_type IN ('CORE', 'ELECTIVE', 'NON_CREDIT'))`
  - `chk_cs_credits CHECK (credits >= 0 AND (requirement_type <> 'NON_CREDIT' OR credits = 0))`
  - `chk_cs_elective_group_link CHECK ((requirement_type = 'ELECTIVE' AND elective_group_id IS NOT NULL) OR (requirement_type <> 'ELECTIVE' AND elective_group_id IS NULL))`
  - `chk_cs_marks CHECK ((max_marks IS NULL AND passing_marks IS NULL) OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NULL) OR (max_marks IS NOT NULL AND max_marks > 0 AND passing_marks IS NOT NULL AND passing_marks >= 0 AND passing_marks <= max_marks))`
  - `idx_cs_curriculum_effective_code (curriculum_id, effective_code)`

---

## 5. Identity & Uniqueness Rules

- **Normalization:** All `code` and `assignment_code` values are trimmed and uppercased before persistence and uniqueness checks. Blank `assignment_code` is normalized to `NULL`.
- **Course & Subject Catalog Codes:** Unique per college (`(college_id, code)`). Identical subject names with distinct codes are never auto-merged.
- **Effective Result Matching Identity (`COR-05-01`):**
  - The generated column `effective_code = COALESCE(assignment_code, snapshot_subject_code)` is guaranteed unique at the **curriculum-semester** boundary via `uq_cs_semester_effective_code UNIQUE (semester_id, effective_code)`.
  - Explicit `assignment_code` and fallback `snapshot_subject_code` cannot collide within the same semester (`409 EFFECTIVE_SUBJECT_CODE_CONFLICT`).
  - Repeated paper codes across *different* semesters of the same curriculum (e.g., `SEMINAR` or multi-part lab/project codes) are permitted, and a catalog `subject_id` may be assigned to multiple semesters with independent configurations.
  - **Future Result Matching Contract (Phases 07–09):** Result import and matching **must** include `(curriculum_id, semester_id)` context alongside `effective_code` when resolving `curriculum_subjects`.

---

## 6. Curriculum Lifecycle & Historical Preservation

### 6.1 State Transitions & Publication Validation
- `DRAFT -> PUBLISHED`: Allowed only when:
  1. Parent `Course.status == ACTIVE`.
  2. `semesters` count equals `curricula.duration_semesters` and semester numbers form a contiguous `1..duration_semesters` sequence.
  3. Every semester has `>= 1` `curriculum_subjects` row.
  4. Every `elective_group` passes **Option Count & Credit Feasibility** (`§7`).
- `PUBLISHED -> ARCHIVED`: Allowed at any time; archived curricula remain readable (`GET`) and valid for existing Phase 06+ enrollments, but unavailable for new enrollments.
- **Immutability:** `PUBLISHED` and `ARCHIVED` curricula reject all structural edits (`409 CURRICULUM_IMMUTABLE`).
- **Future Enrollment Binding (`COR-05-04`):** Multiple `PUBLISHED` curricula may coexist on a `Course` (e.g., cohort-specific revisions). Future Phase 06 `student_enrollments` **must** explicitly bind to a specific `curriculum_id` (must not silently infer the latest version when multiple published curricula exist).

### 6.2 Deterministic Snapshot & Clone Semantics (`COR-05-04`)
- **Snapshot Capture:** Assigning a catalog `Subject` to a `DRAFT` semester copies `subjects.code` -> `snapshot_subject_code` and `subjects.name` -> `snapshot_subject_name`.
- **No Silent Mutation:** Editing `subjects.name` (or `code` when unreferenced) **never** alters `PUBLISHED` or `ARCHIVED` snapshots, nor does it silently mutate `DRAFT` snapshots. `PUBLISHED`/`ARCHIVED` reads return `snapshot_subject_code` and `snapshot_subject_name` exclusively.
- **Explicit Draft Snapshot Refresh:** `POST /api/v1/academic/curricula/{curriculumId}/refresh-snapshots` explicitly syncs `DRAFT` `curriculum_subjects` snapshots from their linked `subjects` catalog rows (subject to `uq_cs_semester_effective_code`).
- **Clone Semantics (`POST /api/v1/academic/curricula/{curriculumId}/clone`):**
  - Deep-copies source `duration_semesters`, `semesters`, `elective_groups`, and `curriculum_subjects` into a new `DRAFT` (`version_number = MAX + 1`, `cloned_from_curriculum_id = source.id`).
  - Preserves source `snapshot_subject_code`, `snapshot_subject_name`, `assignment_code`, `credits`, `max_marks`, `passing_marks`, `unit_type`, `requirement_type`, and `display_order` verbatim (never substituting current catalog values).
  - Generates new IDs and remaps `elective_group_id` via an in-memory `oldGroupId -> newGroupId` map.
  - **Inactive Catalog Subjects:** Cloning **permits** preserving historical `curriculum_subjects` whose `subject_id` is now `INACTIVE` in `subjects`, whereas creating a **new** assignment in a `DRAFT` requires `subject.status == ACTIVE`.
- **Curriculum Duration:** `curricula.duration_semesters` defaults to `course.duration_semesters` on creation and may be revised on a `DRAFT` via `PUT /api/v1/academic/curricula/{curriculumId}` without altering `Course` or any `PUBLISHED`/`ARCHIVED` curriculum.
- **Safe Draft Deletion (`ON DELETE RESTRICT`):** `DELETE /api/v1/academic/curricula/{curriculumId}` is allowed only when `status == DRAFT` (and 0 Phase 06+ enrollments exist). Under the `PESSIMISTIC_WRITE` curriculum lock, the service deletes children in strict reverse-dependency order (`curriculum_subjects` -> `elective_groups` -> `semesters` -> `curricula`). `PUBLISHED` and `ARCHIVED` curricula can never be deleted (`409 CURRICULUM_DELETE_FORBIDDEN`).

### 6.3 Operation-by-Operation Lifecycle Matrix

| Entity | Edit Metadata / Config | Change Code | Delete | Deactivate / Archive |
|---|---|---|---|---|
| **Course** | Allowed (`ACTIVE` or `INACTIVE`); `duration_semesters` change does not alter existing `curricula` | Allowed only if 0 `curricula` exist (`409`) | Allowed only if 0 `curricula` exist (`409`) | `ACTIVE <-> INACTIVE`; `INACTIVE` blocks new `DRAFT`/clone/publish & Phase 06 enrollment; no child cascade |
| **Curriculum** | `version_label` & `duration_semesters` editable in `DRAFT` only | `version_number` immutable | `DRAFT` only (controlled aggregate delete) | `DRAFT -> PUBLISHED -> ARCHIVED` |
| **Semester** | Editable in `DRAFT` only | `semester_number` editable in `DRAFT` only | `DRAFT` only (when 0 child groups/subjects) | Governed by parent `Curriculum` |
| **Elective Group** | Editable in `DRAFT` only | `code` editable in `DRAFT` only | `DRAFT` only (when 0 subjects linked) | Governed by parent `Curriculum` |
| **Subject (Catalog)** | `name` / `default_unit_type` editable; never mutates `PUBLISHED`/`ARCHIVED` snapshots | Allowed only if 0 `curriculum_subjects` reference it (`409`) | Allowed only if 0 `curriculum_subjects` reference it (`409`) | `ACTIVE <-> INACTIVE`; `INACTIVE` blocks new `DRAFT` assignments; cloning existing history allowed |
| **Curriculum Subject** | Editable in `DRAFT` only | `assignment_code` editable in `DRAFT` only | `DRAFT` only | Governed by parent `Curriculum` |

---

## 7. Credit, Marks & Elective Configuration

- **Credits (`DECIMAL(4,2)` / `BigDecimal`):** `0.00` to `99.99`. `NON_CREDIT` requires `0.00`; `CORE` and `ELECTIVE` permit `>= 0.00`. UI presets (UG Theory `4.00`, UG Lab `2.00`, PG Theory `4.00`, PG Lab `4.00` / `1.50`) populate draft forms only.
- **Marks (`DECIMAL(6,2)` / `BigDecimal`):** Optional; enforced by `chk_cs_marks` and DTO `@AssertTrue` validation (both null, or `max_marks > 0` with `passing_marks` null or `0 <= passing_marks <= max_marks`).
- **Elective Feasibility (`COR-05-02`):**
  - Draft elective groups may be incomplete while editing.
  - At `publish`, for each `elective_group` with `N` assigned `curriculum_subjects`:
    1. **Count Feasibility:** `N >= max_select_count` (ensures both `min_select_count` and `max_select_count` are achievable from available options).
    2. **Subset-Sum Credit Feasibility:** Scaling `BigDecimal` credits to integer hundredths, there must exist at least one subset of size `k` (`min_select_count <= k <= max_select_count`) whose credits sum to **exactly `required_credits`**. Infeasible groups fail publication with `400 CURRICULUM_ELECTIVE_GROUP_INFEASIBLE`.
  - **Totals:** `semester.requiredCredits = SUM(CORE credits) + SUM(elective_group.required_credits)`; `semester.availableElectiveCredits = SUM(ELECTIVE credits)`.

---

## 8. Tenant Isolation & Role Permissions

- `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on all `/api/v1/academic/**` endpoints; `SUPER_ADMIN` receives `403`.
- Every service call invokes `collegeAccessGuard.requireApprovedAndActiveCurrentCollege()` (server-derived `collegeId`, `APPROVED` + `ACTIVE`, `!permanentlyRejected`, `archivedAt == null`).
- Frontend `/college/academic/**` routes wrapped in `ProtectedRoute` -> `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` -> `CollegeApprovalGuard`.
- Stateful JDBC sessions (`SessionValidationFilter`) and SPA `X-XSRF-TOKEN` CSRF protection apply to all state-changing requests.

---

## 9. Transaction & Concurrency Strategy (`COR-05-03`)

### 9.1 Five-Step Curriculum Aggregate Protocol
Every structural mutation on a `Curriculum` (`PUT /curricula/{id}`, `refresh-snapshots`, semester/elective-group/subject-assignment create/update/delete, `publish`, `archive`, `DELETE /curricula/{id}`) executes inside `@Transactional(rollbackFor = Exception.class)`:
1. Acquire `PESSIMISTIC_WRITE` lock (`3000ms` timeout) on `curricula` row.
2. Verify `college_id == currentCollegeId`, required lifecycle (`DRAFT` for edits/publish/delete; `PUBLISHED` for archive), and `curriculum.version == expectedCurriculumVersion` (`409 STALE_CURRICULUM_VERSION` on mismatch).
3. Apply the mutation transactionally.
4. Advance `curriculum.version` (using `LockModeType.OPTIMISTIC_FORCE_INCREMENT` or explicit parent touch so Hibernate increments `curricula.version` even when only child rows change).
5. Return the updated authoritative `curriculumVersion` in the response payload.

### 9.2 Lock Ordering & Race Prevention
- **Canonical Lock Ordering:** `College` (guard) -> `Course` (`PESSIMISTIC_WRITE`) -> `Curriculum` (`PESSIMISTIC_WRITE`, ascending `id` on clone) -> `Subject` (`PESSIMISTIC_WRITE`).
- **Covered Races:**
  - *Course deactivation vs. create/clone/publish:* Lock `Course` first and verify `course.status == ACTIVE` (`409 COURSE_INACTIVE`).
  - *Concurrent `version_number` allocation:* Lock `Course` before computing `MAX(version_number) + 1`.
  - *Subject deactivation/code-change vs. new assignment:* Lock `Subject` (after `Curriculum`) and verify `subject.status == ACTIVE` on new assignment; lock `Subject` before reference-count checks on code-change/deactivation/delete.
  - *Publication vs. structural modification:* Both lock `Curriculum` and check `expectedCurriculumVersion`; any intervening edit invalidates stale `publish` with `409`.
  - *Cloning from concurrently modified draft:* Lock `Course` then source `Curriculum` before reading and cloning its tree.

### 9.3 Audit Events
Compatible with `V3` `audit_events.event_type VARCHAR(64)` (no DB `CHECK` constraint): `ACADEMIC_COURSE_CREATED`, `ACADEMIC_COURSE_UPDATED`, `ACADEMIC_COURSE_STATUS_CHANGED`, `ACADEMIC_COURSE_DELETED`, `ACADEMIC_CURRICULUM_CREATED`, `ACADEMIC_CURRICULUM_UPDATED`, `ACADEMIC_CURRICULUM_CLONED`, `ACADEMIC_CURRICULUM_PUBLISHED`, `ACADEMIC_CURRICULUM_ARCHIVED`, `ACADEMIC_CURRICULUM_DELETED`, `ACADEMIC_CURRICULUM_STRUCTURE_UPDATED`, `ACADEMIC_SUBJECT_CREATED`, `ACADEMIC_SUBJECT_UPDATED`, `ACADEMIC_SUBJECT_STATUS_CHANGED`, `ACADEMIC_SUBJECT_DELETED`.

---

## 10. Proposed REST API Inventory

All endpoints use `ApiResponse<T>` (`PageResponse<T>` for lists), `@Valid`, `COLLEGE_OWNER`/`COLLEGE_ADMIN` roles, and server-derived `collegeId`:

| Method & Path | Responsibility | Version / Lock Contract | Key Errors |
|---|---|---|---|
| `GET /api/v1/academic/summary` | Active courses, curricula, and subjects counts | Read-only | `403` |
| `GET /api/v1/academic/courses` | Paginated/filtered courses | Read-only | `403` |
| `POST /api/v1/academic/courses` | Create course | `(college_id, code)` unique | `400`, `403`, `409` |
| `GET /api/v1/academic/courses/{courseId}` | Course details + curriculum versions | Read-only | `403`, `404` |
| `PUT /api/v1/academic/courses/{courseId}` | Update course metadata / code (if 0 curricula) | `expectedVersion` -> `version` | `400`, `403`, `404`, `409` |
| `PATCH /api/v1/academic/courses/{courseId}/status` | Activate / deactivate course | `expectedVersion` -> `version` | `400`, `403`, `404`, `409` |
| `DELETE /api/v1/academic/courses/{courseId}` | Delete unused course (0 curricula) | `expectedVersion` | `403`, `404`, `409` |
| `POST /api/v1/academic/courses/{courseId}/curricula` | Create `DRAFT` curriculum | Lock `Course` (`ACTIVE`) | `400`, `403`, `404`, `409` |
| `GET /api/v1/academic/curricula/{curriculumId}` | Full curriculum tree + credit totals | Read-only (uses frozen snapshots if non-`DRAFT`) | `403`, `404` |
| `PUT /api/v1/academic/curricula/{curriculumId}` | Update `DRAFT` `versionLabel` / `durationSemesters` | `expectedCurriculumVersion` -> `curriculumVersion` | `400`, `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/refresh-snapshots` | Explicitly refresh `DRAFT` snapshots from catalog | `expectedCurriculumVersion` -> `curriculumVersion` | `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/clone` | Clone into new `DRAFT` (preserves source snapshots) | Lock `Course` (`ACTIVE`) + source `Curriculum` | `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/publish` | Validate completeness & elective feasibility -> `PUBLISHED` | `PESSIMISTIC_WRITE` + `expectedCurriculumVersion` -> `curriculumVersion` | `400`, `403`, `404`, `409` |
| `POST /api/v1/academic/curricula/{curriculumId}/archive` | Archive `PUBLISHED` -> `ARCHIVED` | `PESSIMISTIC_WRITE` + `expectedCurriculumVersion` -> `curriculumVersion` | `403`, `404`, `409` |
| `DELETE /api/v1/academic/curricula/{curriculumId}` | Controlled aggregate delete (`DRAFT` only) | `PESSIMISTIC_WRITE` + `expectedCurriculumVersion` | `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/curricula/{curriculumId}/semesters[/{semesterId}]` | Create/update/delete semester in `DRAFT` | `expectedCurriculumVersion` (+ `expectedVersion` on PUT/DELETE) -> `curriculumVersion` | `400`, `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/elective-groups[/{groupId}]` | Create/update/delete elective group in `DRAFT` | `expectedCurriculumVersion` (+ `expectedVersion` on PUT/DELETE) -> `curriculumVersion` | `400`, `403`, `404`, `409` |
| `POST/PUT/DELETE /api/v1/academic/semesters/{semesterId}/subjects[/{assignmentId}]` | Assign/update/remove catalog subject or lab in `DRAFT` | `expectedCurriculumVersion` (+ `expectedVersion` on PUT/DELETE) -> `curriculumVersion` | `400`, `403`, `404`, `409` |
| `GET/POST /api/v1/academic/subjects` | List/search & create catalog subjects/labs | `(college_id, code)` unique | `400`, `403`, `409` |
| `PUT/PATCH/DELETE /api/v1/academic/subjects/{subjectId}[/status]` | Update, activate/deactivate, or delete unreferenced subject | `expectedVersion` -> `version` | `400`, `403`, `404`, `409` |

---

## 11. Frontend Management Workspace Inventory

Three coherent workspaces under `/college/academic/*` (visual designs reviewed separately before Module 5.3):
1. **Courses & Curricula (`/college/academic/courses`):** Course CRUD/status, curriculum versions list, Create Draft & Clone actions.
2. **Curriculum Builder Workspace (`/college/academic/courses/:courseId/curricula/:curriculumId`):** Draft metadata & duration editor, Semesters, Elective Groups, **Add Subject** & **Add Lab** actions (unified modal with editable UG/PG credit presets), marks config, explicit **Refresh Draft Snapshots**, live **Required vs. Available Credit Totals**, and **Publish** / **Archive** / **Delete Draft** controls.
3. **Subject & Lab Catalog (`/college/academic/subjects`):** Reusable catalog CRUD & `ACTIVE`/`INACTIVE` lifecycle.
4. **Navigation & Dashboard:** Update `navigation.ts` (`Programs` -> `Courses`, `Subjects & Credits` -> `/college/academic/subjects`, keep `Regulations` `SOON`); wire `CollegeAdminDashboardPage` `Active Courses` KPI and `Manage Courses` quick action to `/api/v1/academic/summary`.

---

## 12. Final Four-Module Breakdown & Dependency Order

1. **Module 5.1 — Academic Structure Schema & Entity Foundation:** `V13__academic_structure_schema.sql`, `V13AcademicStructurePreflightCallback`, JPA entities/enums, repositories (`PESSIMISTIC_WRITE`), `AuditEventType` constants. *Accepts:* `V13` clean on Testcontainers MySQL `8.0.36`, constraints verified, `V1`–`V12` untouched.
2. **Module 5.2 — Academic Structure Backend Services & REST APIs:** Cohesive service/controller groups (Courses/Curricula/Lifecycle, Subject/Lab Catalog, Semesters/ElectiveGroups/CurriculumSubjects/Summary), 5-step aggregate concurrency, subset-sum elective validator, audit logging. *Accepts:* All API, lifecycle, snapshot, elective, concurrency, and `403`/`409` invariants enforced.
3. **Module 5.3 — Academic Structure Frontend Management UI:** Three workspaces, `navigation.ts` updates, real `Active Courses` KPI, loading/empty/error/`409` states, Light/Dark/System themes, responsive layout. *Accepts:* Complete E2E UI flows work for `COLLEGE_OWNER`/`COLLEGE_ADMIN`; `tsc -b` & `npm run build` clean.
4. **Module 5.4 — Focused Integrated Verification:** Focused Testcontainers MySQL `8.0.36` tests, focused Vitest tests, and owner manual acceptance (full regression & 59 legacy tests deferred to Phase 13).

---

## 13. Migration Safety Strategy (`COR-05-05`)

- **Baseline & Immutability:** `V12` is the current baseline; `V1`–`V12` are strictly immutable. Next migration: `V13__academic_structure_schema.sql`.
- **Executable Startup Safeguard:**
  1. Pin `spring.flyway.target: ${FLYWAY_TARGET:12}` in `application-dev.yml` until authorized cutover, **and**
  2. Enforce `V13AcademicStructurePreflightCallback` (`Event.BEFORE_EACH_MIGRATE` for version `13`) requiring `app.flyway.v13.cutover-authorized=true` (`${ACADLYTIC_V13_CUTOVER_AUTHORIZED:false}`), which defaults to `false` in `dev` and is enabled only in Testcontainers `@DynamicPropertySource` and during the authorized cutover command.
- **Shared DB Cutover Gate:** Requires explicit owner authorization, verified DB backup, restore rehearsal, and passing read-only preflight—preserving the recorded `V12` historical limitation.

---

## 14. Minimal Verification Strategy

- **Focused Backend (Testcontainers MySQL `8.0.36`):** `V13` schema & `chk_cs_marks`/`uq_cs_semester_effective_code` checks; `COLLEGE_OWNER`/`COLLEGE_ADMIN` vs `SUPER_ADMIN`/cross-tenant/inactive `403`; elective subset-sum feasibility; `PUBLISHED` snapshot immutability & clone fidelity; `publish` vs `DRAFT` edit `409` races; controlled `DRAFT` deletion.
- **Focused Frontend:** Vitest tests for Phase 05 workspaces/hooks + `tsc -b` + `npm run build`.
- **Phase 13 Deferral Preserved:** Comprehensive full-project regression and modernization of the 59 legacy frontend tests (`onboarding-dashboard.test.tsx`, `super-admin-review.test.tsx`) remain deferred to **Phase 13**.

---

## 15. Material Blockers

- **Technical / Architectural Blockers:** **None.**
- **Pre-Implementation Gate:** Owner approval of this `v1.1` consolidated plan (with separate visual design review prior to Module 5.3).

PHASE 05 FINAL CONSOLIDATED PLAN v1.1 — READY FOR IMPLEMENTATION APPROVAL
