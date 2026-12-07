# Acadlytic — Phase 05 Central Academic Management & College Course Adoption Refinement Plan v1.0

**Date:** 2026-12-06  
**Phase:** Phase 05 — Academic Structure (Refinement Planning)  
**Baseline:** MySQL `8.4.0`, Flyway `V13` (`courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects`), Modules 5.1–5.3 & 5.4 Stage A Approved (`29/29 PASS`), Stage B `ON HOLD` (`collegeId=10`).  
**Status:** `PHASE 05 CENTRAL ACADEMIC MANAGEMENT REFINEMENT PLAN v1.0 — READY FOR OWNER REVIEW`  

---

## 1. Existing Architecture Inspection

- **Database & Backend (`V13`):** Six tenant-scoped academic tables (`courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects`) with composite `(id, college_id)` FKs, `ON DELETE RESTRICT`, `STORED GENERATED` `effective_code = COALESCE(assignment_code, snapshot_subject_code)`, aggregate `Curriculum.version` locking, and `College -> Course -> Curriculum -> Subject` canonical lock ordering.
- **College University Affiliation (`colleges.affiliated_university_name`):** Currently a free-text `VARCHAR(255)` column. Live read-only inspection of `127.0.0.1:3306/acadlytic` (`10` colleges) shows: `Private Affiliated College` (`4`), `<BLANK>` (`2`), `Osmania University` (`2`), `Osmania Verification University` (`1`), `Private Affiliated College1` (`1`).
- **Super Admin Sidebar (`frontend/src/config/navigation.ts`):** `Academic Management` currently has `Universities` (`available: false`) and `Academic Catalog` (`available: false`) with children `Programs`, `Regulations`, `Subjects & Credits`, and `Grading Systems`.
- **Frontend Academic UI:** `CoursesManagementPage` (free-text `CourseFormModal`), `CourseDetailPage`, `CurriculumBuilderPage`, and `SubjectsCatalogPage` with `authGeneration` isolation (`FV-01`), failed-refetch lock/recovery (`FV-02`), and `CloneCurriculumModal` reconciliation (`FV-03`).

---

## 2. Owner Requirements & Refined Business Rules

Replace independent free-text College Course creation with a **Hybrid Central-Tenant Architecture**:
1. **Super Admin University Master:** Manage structured Universities (`OU` Osmania University initially; extensible without code changes) and reconcile College-to-University affiliations safely.
2. **Central Course Catalog:** Super Admin manages University-specific Courses across `UG`, `PG`, `DIPLOMA`, `CERTIFICATE` (extensible), capturing **course family** (`BCA`, `MCA`, `BCOM`, `BSC`, `BE`, `BTECH`, `MSC`), **specialization / engineering branch / approved subject combination**, duration, and `AFFILIATED_COLLEGE` vs `CAMPUS_ONLY` / `AUTONOMOUS` scope.
3. **Central Curriculum Templates:** Versioned (`DRAFT`, `PUBLISHED`, `ARCHIVED`) University schemes with semesters, official subject codes/names, unit types, credits, optional official marks, elective groups, and syllabus source metadata. Courses may exist before a `PUBLISHED` template is ready (`curriculumReady` indicator). Central updates never mutate already-adopted College curricula.
4. **College Course Adoption:** College Owner/Admin searches their affiliated University's `PUBLISHED` templates, previews structure, and atomically adopts a Course (`DRAFT` local Curriculum + Semesters + reusable Subjects + Elective Groups + Assignments). Duplicate adoption of the same central Course variant is blocked; self-confirmation is used (no per-adoption Super Admin approval gate).
5. **Controlled Local Customization:** Colleges can customize local display names, local assignment codes/aliases, marks/credits (within rules), exclude optional subjects, or add College-specific subjects — **without overwriting immutable official University identifiers** (`official_subject_code`, `central_subject_id`) required for Phase 07–09 University result matching.

---

## 3. Existing Approved Decisions Requiring Amendment

| Decision | Prior Approved Rule (`v1.1`) | Proposed Refinement |
| :--- | :--- | :--- |
| **`BD-05-04` (University Affiliation)** | Option A: Free-text `colleges.affiliated_university_name`; no `universities` table. | **Amend to Structured `universities` Master + `colleges.university_id` FK** with explicit Super Admin affiliation reconciliation; retain `affiliated_university_name` as read-only legacy/display text until reconciled. |
| **`BD-05-02` (Subject Catalog)** | College-entered `subjects` catalog only. | **Extend** to link adopted College `subjects` to `central_subjects` (`central_subject_id`) for reuse across Courses without auto-merging distinct official codes by name. |
| **`BD-05-01` (Terminology)** | `Courses` terminology for College UI; Super Admin nav had `Programs`. | **Align Super Admin nav** `Programs` -> `Courses` (`/admin/academic-catalog/courses`) alongside `Universities` and `Subjects & Credits`. |
| **`BD-05-03`, `BD-05-05`–`BD-05-08`** | Curriculum semesters, credits/marks, versioning, lifecycle, tenant access. | **Preserved unchanged** (including Stage A `FV-01`–`FV-03` and `BV-01`–`BV-04` guarantees). |

---

## 4. Central vs. Tenant Academic Data Ownership

- **Platform / Super Admin Owned (Global/University-scoped):** `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`.
- **College / Tenant Owned (`college_id`-scoped):** `courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects` (preserving all existing tenant-safe composite FKs and `ON DELETE RESTRICT`).

---

## 5. Proposed Entity Relationship Model

```mermaid
erDiagram
    UNIVERSITIES ||--o{ COLLEGES : "affiliates (university_id)"
    UNIVERSITIES ||--o{ CENTRAL_COURSES : "defines"
    UNIVERSITIES ||--o{ CENTRAL_SUBJECTS : "defines"
    CENTRAL_COURSES ||--o{ CENTRAL_CURRICULA : "templates"
    CENTRAL_CURRICULA ||--o{ CENTRAL_SEMESTERS : "contains"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_ELECTIVE_GROUPS : "groups"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "maps"
    CENTRAL_ELECTIVE_GROUPS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "optional"
    CENTRAL_SUBJECTS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "references"

    CENTRAL_COURSES ||--o{ COURSES : "adopted as (central_course_id)"
    CENTRAL_CURRICULA ||--o{ CURRICULA : "adopted from (source_central_curriculum_id)"
    CENTRAL_SUBJECTS ||--o{ SUBJECTS : "linked (central_subject_id)"
    COLLEGES ||--o{ COURSES : "owns"
    COLLEGES ||--o{ SUBJECTS : "owns"
```

---

## 6. Existing Database & Migration Impact (`V14+` Forward-Only)

- **`V1`–`V13`:** **UNMODIFIED** (checksums preserved).
- **`V14__central_university_and_catalog_schema.sql`:**
  - `universities` (`id`, `code` UNIQUE, `name`, `short_name`, `location`, `university_type`, `status`, `version`).
  - `colleges.university_id` (`BIGINT NULL`, FK -> `universities(id)` `ON DELETE RESTRICT`), `affiliation_reconciled_at` (`TIMESTAMP NULL`). *Existing `affiliated_university_name` preserved intact.*
  - `central_courses` (`id`, `university_id`, `code`, `name`, `degree_type`, `course_family`, `specialization_or_combination`, `offering_scope`, `duration_semesters`, `status`, `version`; `UNIQUE (university_id, code)`).
  - `central_subjects` (`id`, `university_id`, `official_code`, `official_name`, `default_unit_type`, `status`, `version`; `UNIQUE (university_id, official_code)`).
  - `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects` mirroring `V13` structure plus `scheme_label`, `academic_year_ref`, `syllabus_source_url`, `syllabus_source_title`, `verification_status`, and `is_mandatory_official` (`BOOLEAN NOT NULL DEFAULT TRUE`).
- **`V15__college_course_adoption_links.sql`:**
  - `courses`: add `central_course_id BIGINT NULL` (FK -> `central_courses(id)`), `adopted_at TIMESTAMP NULL`, `UNIQUE (college_id, central_course_id)` (NULLs allowed for legacy/custom courses).
  - `curricula`: add `source_central_curriculum_id BIGINT NULL` (FK -> `central_curricula(id)`), `source_scheme_label VARCHAR(64) NULL`.
  - `subjects`: add `central_subject_id BIGINT NULL`, `official_subject_code VARCHAR(32) NULL`, `UNIQUE (college_id, central_subject_id)`.
  - `curriculum_subjects`: add `source_central_cs_id BIGINT NULL`, `official_subject_code VARCHAR(32) NULL`, `official_subject_name VARCHAR(200) NULL`, `is_mandatory_official BOOLEAN NOT NULL DEFAULT FALSE`, `customization_origin VARCHAR(30) NOT NULL DEFAULT 'LOCAL_CUSTOM'`.

---

## 7. Super Admin Functionality & Navigation

- **Navigation (`SUPER_ADMIN_NAV_GROUPS`):**
  - Enable `Universities` (`/admin/academic/universities`).
  - Enable `Academic Catalog` -> `Courses` (renamed from `Programs`, `/admin/academic-catalog/courses`) and `Subjects & Credits` (`/admin/academic-catalog/subjects`).
  - Keep `Regulations` and `Grading Systems` as `SOON` (`available: false`).
- **College Affiliation Reconciliation:** In Super Admin College Directory/Detail, surface unresolved/legacy `affiliated_university_name` values (e.g., `Private Affiliated College`, `<BLANK>`, `Osmania Verification University`) and provide explicit University assignment (`PATCH /api/v1/super-admin/colleges/{id}/university`). Require structured `universityId` on new College registration/approval.

---

## 8. College Course Adoption & Subjects Workflow

1. **Add Course Selector (`CoursesManagementPage`):** Replace free-text `CourseFormModal` with `AdoptCourseModal`: lists `central_courses` for the College's reconciled `university_id` (`offering_scope` in `AFFILIATED_COLLEGE`, `ALL`), filterable by `degree_type` / `course_family`, searchable by name/specialization/combination, marking already-adopted courses, and previewing `PUBLISHED` curriculum templates before atomic `POST /api/v1/academic/courses/adopt`.
2. **Atomic Adoption:** Under `College -> Course -> Curriculum` lock, creates `courses` row, `DRAFT` `curricula` row, `semesters`, upserts/reuses `subjects` by `(college_id, central_subject_id)`, creates `elective_groups`, and populates `curriculum_subjects` with immutable `official_subject_code` / `official_subject_name` + initial `snapshot_subject_code` / `snapshot_subject_name`.
3. **Subjects & Labs Workflow:** Guided empty state with "Adopt Course" CTA when College has 0 courses. **Recommendation:** Soft-discourage (guided banner) rather than hard-blocking direct local Subject creation, preserving legitimate College-specific add-on labs without artificial DB coupling.

---

## 9. Customization Permission Matrix

| Subject Origin / State | Edit Local Display Name (`snapshot_subject_name`) | Edit Local `assignment_code` / Alias | Edit Credits / Marks | Remove / Exclude from `DRAFT` | Modify Official Code (`official_subject_code`) | Structural Edit in `PUBLISHED` / `ARCHIVED` |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Mandatory Official (`is_mandatory_official=true`)** | Allowed (`DRAFT`) | Allowed (`DRAFT`) | Configurable (`DRAFT`)* | **Blocked** (`409`) | **Immutable** | **Blocked** (`409`) |
| **Elective Official (`ELECTIVE`)** | Allowed (`DRAFT`) | Allowed (`DRAFT`) | Configurable (`DRAFT`)* | Allowed if group remains feasible | **Immutable** | **Blocked** (`409`) |
| **Optional Official (`is_mandatory_official=false`)** | Allowed (`DRAFT`) | Allowed (`DRAFT`) | Configurable (`DRAFT`)* | Allowed (`DRAFT`) | **Immutable** | **Blocked** (`409`) |
| **College-Specific (`LOCAL_CUSTOM`)** | Allowed (`DRAFT`) | Allowed (`DRAFT`) | Allowed (`DRAFT`) | Allowed (`DRAFT`) | N/A (`NULL`) | **Blocked** (`409`) |

*\*Owner decision noted in §15 on whether local credits for mandatory official subjects should be locked or warning-flagged.*

---

## 10. Osmania University Dataset Strategy

- **Authoritative Sources:** Official Osmania University CBCS Syllabi Portal (`https://www.osmania.ac.in` -> *Academics > Syllabi*, covering Faculty of Informatics `BCA`/`MCA`, Faculty of Commerce `B.Com` General/Computer Applications/Honours, Faculty of Science `B.Sc` combinations & `M.Sc`, plus Engineering `B.E./B.Tech`) and Examination Branch (`https://www.ouexams.in`).
- **Separation of Directory vs. Templates:** Maintain an external versioned JSON/YAML dataset under `backend/src/main/resources/datasets/osmania/` (or importable CLI/admin JSON bundle — **not** hardcoded in Java/React). Separate the full **Course Directory** (`AFFILIATED_COLLEGE` vs `CAMPUS_ONLY`/`AUTONOMOUS`) from **Verified Curriculum Templates** (`verification_status = VERIFIED_OFFICIAL`, storing `syllabus_source_url`, `syllabus_source_title`, `academic_year_ref`). Never invent missing codes, credits, or marks.

---

## 11. Existing Implementation Reuse Matrix

| Component | Classification | Rationale |
| :--- | :---: | :--- |
| `V1`–`V13` SQL & `V13AcademicStructurePreflightCallback` | **REUSE_UNCHANGED** | Applied V13 baseline must not be altered. |
| `AcademicCreditCalculator`, `ElectiveFeasibilityValidator`, `AcademicTenantSupport` | **REUSE_UNCHANGED** | Credit totals, subset-sum feasibility, and canonical locking remain valid. |
| `Course`, `Curriculum`, `Subject`, `CurriculumSubject`, `College` entities/repos | **EXTEND** | Add nullable central/university linkage fields (`V14`/`V15`). |
| `AcademicCourseService`, `AcademicCurriculumService`, `AcademicCurriculumConfigService` | **EXTEND** | Add `adoptCourse`, `adoptTemplateVersion`, and `is_mandatory_official` / official-code guards. |
| `GlobalExceptionHandler`, `authStore.ts` (`authGeneration`), `useAuth.ts`, `useAcademic.ts` (`FV-01`–`FV-03`) | **REUSE_UNCHANGED / EXTEND** | Preserve Stage A fixes; add central catalog hooks. |
| `CourseFormModal.tsx` (free-text Add Course) | **REPLACE** (for creation) | Replace Add Course flow with `AdoptCourseModal`; retain metadata edit modal for adopted courses. |
| `navigation.ts`, `SuperAdminCollegeDetailPage`, `CollegeRegistrationPage` | **EXTEND** | Enable Super Admin Academic nav + University selector/reconciliation. |
| Super Admin University/Catalog/Template UI & Services | **NEW_COMPONENT** | New `centralacademic` backend/frontend modules. |

---

## 12. Streamlined Module Breakdown & Dependencies

Combining the 6 initial work items into **4 cohesive, dependency-ordered modules**:
1. **Module 5.5 — University Master, Affiliation Reconciliation & Central Catalog/Template Backend (`V14`–`V15`):** `universities`, `colleges.university_id`, `central_*` tables/entities/services, Super Admin APIs, and `V14`/`V15` fail-closed preflight callbacks.
2. **Module 5.6 — Super Admin Catalog UI & College Course Adoption / Customization:** Super Admin Universities/Courses/Templates UI, affiliation reconciliation UI, College `AdoptCourseModal` (atomic adoption + subject reuse), guided Subjects empty state, and `is_mandatory_official` / `official_subject_code` customization guards.
3. **Module 5.7 — Osmania University Official Dataset Preparation & Idempotent Importer:** Curated external JSON/YAML dataset from `osmania.ac.in` / `ouexams.in` + Super Admin idempotent import/preview service (directory + verified `PUBLISHED` templates).
4. **Module 5.8 — Consolidated Refinement Verification:** Focused backend/frontend automated verification + Stage B live functional & visual acceptance (resuming from `collegeId=10` once reconciled) before Phase 05 closure.

---

## 13. API, Frontend & Downstream Phase Impact

- **New Super Admin APIs:** `/api/v1/super-admin/universities/**`, `/api/v1/super-admin/central-catalog/**`, `PATCH /api/v1/super-admin/colleges/{id}/university`.
- **New/Extended College APIs:** `GET /api/v1/academic/central-catalog/courses`, `POST /api/v1/academic/courses/adopt`, `POST /api/v1/academic/courses/{courseId}/adopt-template`.
- **Downstream Phases (06–12):** Phase 06 (`student_enrollments`) continues binding strictly to College-level `PUBLISHED` `curricula.id`; Phases 07–09 (`Result Import/Validation/Processing`) match University marksheets using `(curriculum_id, semester_id)` + `COALESCE(official_subject_code, effective_code)` so College display-name/code customization never breaks official result matching; Phases 10–12 remain insulated from central template edits.

---

## 14. Focused Verification Strategy

- Reuse Stage A (`BV-01`–`BV-04`, `FV-01`–`FV-03`) evidence unchanged.
- Add focused tests in Module 5.8 for: Super Admin role enforcement, affiliation gating, atomic Course adoption & duplicate prevention, `(college_id, central_subject_id)` subject reuse, `official_subject_code` immutability + `is_mandatory_official` delete protection, central template update non-retroactivity, and existing registration/auth regressions. Stage B live acceptance remains on hold until Modules 5.5–5.7 are implemented.

---

## 15. Material Decisions Requiring Owner Review

1. **Mandatory Official Subject Credits/Marks Overrides:** In `DRAFT`, should Colleges be permitted to adjust `credits`/`marks` on `is_mandatory_official = true` subjects (with a warning), or should official credits on mandatory University subjects be locked by default?
2. **Direct Local Subject Creation (`Subjects & Labs`):** Confirm the recommendation to **soft-discourage** (guided empty-state CTA to Adopt Course) rather than hard-blocking local Subject creation before a Course is adopted.
3. **Legacy College Affiliations (`colleges.university_id`):** Confirm that existing Colleges (`1`–`10`) remain operational during transition with `university_id = NULL` until reconciled by Super Admin, while **Course Adoption** requires a reconciled `university_id`.
4. **Streamlined 4-Module Delivery (5.5–5.8):** Approve consolidating the initial 6 items into Modules 5.5–5.8.

---

## 16. Authorization Boundary Compliance

- Backend/frontend implementation, `V14`+ migrations, shared DB modifications, dataset seeding, `V1`–`V13` edits, Master Context/ADR/roadmap updates, Stage B resumption, and Phase 05 closure: **NOT_PERFORMED / NOT_AUTHORIZED**.
