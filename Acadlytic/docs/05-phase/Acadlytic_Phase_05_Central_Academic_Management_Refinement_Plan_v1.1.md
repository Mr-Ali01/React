# Acadlytic — Central Academic Management Refinement Plan v1.1

**Date:** 2026-12-06  
**Phase:** Phase 05 — Academic Structure Refinement  
**Supersedes / Revises:** `Acadlytic_Phase_05_Central_Academic_Management_Refinement_Plan_v1.0.md` *(v1.0 preserved unchanged)*  
**Baseline:** MySQL `8.4.0`, Flyway `V13` (`127.0.0.1:3306/acadlytic`), Modules 5.1–5.3 & 5.4 Stage A Approved (`29/29 PASS`), Stage B `ON HOLD` (`collegeId=10`).  
**Status:** `PHASE 05 CENTRAL ACADEMIC MANAGEMENT REFINEMENT PLAN v1.1 — READY FOR FINAL ARCHITECTURE APPROVAL`  

---

## 1. Executive Summary

This consolidated `v1.1` plan incorporates all four owner-approved business decisions (`BD-AR-01`–`BD-AR-04`) and seven architectural guardrails (`AR-G01`–`AR-G07`) onto the Phase 05 hybrid Central University Catalog + College Adoption architecture. It resolves `v1.0` open questions without reopening completed Phase 03–04 or Module 5.1–5.4 Stage A work, and defines a single forward-only migration boundary (`V14`) and four backend-first delivery modules (**5.5–5.8**).

---

## 2. `v1.0`-to-`v1.1` Consolidated Revision Log

| Item | `v1.0` Baseline | `v1.1` Final Resolution | Authority |
| :--- | :--- | :--- | :--- |
| Mandatory credits/marks | Open question (§15 #1) | **Locked by default**; controlled deviation requires explicit permission, policy validation, reason, provenance, audit, and UI badge. | `BD-AR-01` |
| Direct local Subject creation | Soft-discouraged (§15 #2) | **Course-first hard prerequisite** in both UI and backend APIs (`409 COLLEGE_COURSE_ADOPTION_REQUIRED` when 0 eligible Courses exist). | `BD-AR-02` |
| Arbitrary local Course creation | UI replaced; API open | **Retired at API & service layers** (`410/403 CENTRAL_COURSE_ADOPTION_REQUIRED`); legacy Courses preserved. | `AR-G01` |
| Central Subject uniqueness | `UNIQUE(university_id, official_code)` | **Removed naive code uniqueness**; internal `central_subjects.id` + `(university_id, official_code, academic_context_key)` namespace. | `AR-G03` |
| University affiliation & lock | `university_id` nullable | Narrow audited Super Admin reconciliation; `CollegeProfileService` locked post-reconciliation; reassignment blocked once adopted deps exist. | `BD-AR-03`, `AR-G05` |
| Result-matching identity | `COALESCE(official, effective)` | Full composite contract: `(college_id, published_curriculum_id, semester_id, official_subject_id, official_code, local_alias)` + ambiguity rejection. | `AR-G07` |
| Migration boundary | Split `V14` + `V15` | **Consolidated single `V14`** forward-only migration with fail-closed `V14CentralAcademicPreflightCallback`. | §16 |
| Module breakdown | 5.5–5.8 (mixed) | **Backend-first 5.5–5.8** (`5.5` Schema+Backend, `5.6` UI, `5.7` OU Dataset+Importer, `5.8` Verification+Stage B). | `BD-AR-04` |

---

## 3. Approved Business Decisions (`BD-AR-01`–`BD-AR-04`)

- **`BD-AR-01` — Controlled Official Academic Value Overrides:** Separate immutable official University source values, adopted College values, and explicitly authorized deviations (permission + policy + reason + provenance + audit + badge).
- **`BD-AR-02` — Course-First Guided Workflow:** Colleges with 0 adopted eligible Courses see an empty state with **Add Course** CTA and have standalone Subject/Lab creation disabled in UI **and** rejected by backend (`409`). After first adoption, reusable College Subjects/Labs are auto-populated and additional College-specific Subjects/Labs are allowed.
- **`BD-AR-03` — Controlled University Affiliation Reconciliation:** Unreconciled Colleges remain operational (`university_id = NULL`), never auto-assigned to Osmania University or auto-suspended. Adoption requires reconciled `university_id`. New registrations use active University selection (with an explicit "University unavailable / request reconciliation" flag, no complex ticket engine).
- **`BD-AR-04` — Four-Module Backend-First Delivery:** **5.5** Complete Schema & Backend -> **5.6** Super Admin & College UI -> **5.7** Osmania University Dataset & Importer -> **5.8** Consolidated Verification & Stage B.

---

## 4. Architectural Guardrails (`AR-G01`–`AR-G07`) Mapping

| Guardrail | Architectural Resolution |
| :--- | :--- |
| **`AR-G01`** | Retire `POST /api/v1/academic/courses` (`403/410 CENTRAL_COURSE_ADOPTION_REQUIRED`); lock adopted `courses.central_course_id`, `degree_type`, `specialization` against `PUT /courses/{id}`. Preserve legacy courses read/edit metadata. |
| **`AR-G02`** | Enforce composite `(id, university_id)` FKs across `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`; enforce `offering_scope` (`AFFILIATED_COLLEGE`, `ALL` only for College adoption; `CAMPUS_ONLY`/`AUTONOMOUS` blocked). |
| **`AR-G03`** | Internal `central_subjects.id` + `(university_id, official_code, context_key)` instead of `UNIQUE(university_id, official_code)`. Never merge by name or code without verified equivalence; preserve `official_subject_code` even if local `subjects.code` needs deterministic suffixing on collision. |
| **`AR-G04`** | Enforce `is_mandatory_official` & source-requirement guards on assignment delete, semester delete, requirement change, `NON_CREDIT` conversion, `subjectId` swap, elective group delete/reduction, duration edit, cloning, template adoption, and publication. |
| **`AR-G05`** | Lock `CollegeProfileService` affiliation edits once `university_id` is set; Super Admin `PATCH /api/v1/super-admin/colleges/{id}/university` rejects reassignment (`409`) once adopted Courses/Curricula exist. |
| **`AR-G06`** | `central_curricula` `DRAFT`/`PUBLISHED`/`ARCHIVED` immutability; 14-step atomic adoption under deterministic lock order (`College` -> `CentralCourse`/`CentralCurriculum` -> `Course` -> `Curriculum`); `UNIQUE(college_id, central_course_id)` + idempotency; `adopt-template` creates a new `DRAFT` without altering existing Curricula. |
| **`AR-G07`** | Store immutable `source_central_cs_id`, `central_subject_id`, `official_subject_code`, `official_subject_name` alongside `assignment_code`/`effective_code` on `curriculum_subjects` so Phases 07–09 resolve `(college_id, curriculum_id, semester_id)` using both official and local codes and reject ambiguities. |

---

## 5. Central & Tenant Ownership Architecture

- **Platform / Super Admin (`university_id`-scoped):** `universities`, `central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`. `SUPER_ADMIN` cannot perform tenant academic CRUD.
- **College / Tenant (`college_id`-scoped):** `courses`, `curricula`, `semesters`, `subjects`, `elective_groups`, `curriculum_subjects` (retaining all V13 composite tenant FKs and `ON DELETE RESTRICT`).

---

## 6. Revised Entity Relationship Model

```mermaid
erDiagram
    UNIVERSITIES ||--o{ COLLEGES : "affiliates (university_id)"
    UNIVERSITIES ||--o{ CENTRAL_COURSES : "owns (id, university_id)"
    UNIVERSITIES ||--o{ CENTRAL_SUBJECTS : "owns (id, university_id)"
    CENTRAL_COURSES ||--o{ CENTRAL_CURRICULA : "versions (central_course_id, university_id)"
    CENTRAL_CURRICULA ||--o{ CENTRAL_SEMESTERS : "contains"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_ELECTIVE_GROUPS : "groups"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "maps"
    CENTRAL_ELECTIVE_GROUPS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "optional"
    CENTRAL_SUBJECTS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "references (central_subject_id, university_id)"

    CENTRAL_COURSES ||--o{ COURSES : "adopted_from (central_course_id)"
    CENTRAL_CURRICULA ||--o{ CURRICULA : "adopted_from (source_central_curriculum_id)"
    CENTRAL_SUBJECTS ||--o{ SUBJECTS : "linked (central_subject_id)"
    CENTRAL_CURRICULUM_SUBJECTS ||--o{ CURRICULUM_SUBJECTS : "source_central_cs_id"
    COLLEGES ||--o{ COURSES : "owns"
    COLLEGES ||--o{ SUBJECTS : "owns"
```

---

## 7. Proposed Table Definitions & Relationship Constraints (`V14`)

- **`universities`:** `id`, `code` (`UNIQUE`), `name`, `short_name`, `location`, `university_type`, `status` (`ACTIVE`/`INACTIVE`), `version`, timestamps.
- **`colleges` (altered):** `university_id` (`BIGINT NULL`, FK -> `universities(id)` `ON DELETE RESTRICT`), `affiliation_reconciled_at` (`TIMESTAMP NULL`), `affiliation_reconciled_by` (`BIGINT NULL`), `affiliation_request_note` (`VARCHAR(255) NULL`). Legacy `affiliated_university_name` preserved.
- **`central_courses`:** `id`, `university_id`, `code`, `name`, `degree_type`, `course_family`, `variant_name` (specialization/branch/subject combination), `offering_scope` (`AFFILIATED_COLLEGE`, `CAMPUS_ONLY`, `AUTONOMOUS`, `ALL`), `duration_semesters`, `status`, `version`; `UNIQUE (id, university_id)`, `UNIQUE (university_id, code)`.
- **`central_subjects`:** `id`, `university_id`, `official_code`, `official_name`, `context_key` (`VARCHAR(64) NOT NULL DEFAULT 'DEFAULT'`), `default_unit_type`, `status`, `version`; `UNIQUE (id, university_id)`, `UNIQUE (university_id, official_code, context_key)` *(per `AR-G03`)*.
- **`central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`:** Mirror `V13` composite `(id, university_id, ...)` FKs and `CHECK` constraints, adding `scheme_label`, `academic_year_ref`, `syllabus_source_title`, `syllabus_source_url`, `verification_status` (`UNVERIFIED`, `VERIFIED_OFFICIAL`), `is_mandatory_official` (`BOOLEAN`), and `official_credits`/`official_max_marks`/`official_passing_marks`.
- **College Tables (`courses`, `curricula`, `subjects`, `curriculum_subjects` altered):** Add nullable central links (`central_course_id`, `source_central_curriculum_id`, `central_subject_id`, `source_central_cs_id`), immutable official snapshots (`official_subject_code`, `official_subject_name`, `official_credits`, `official_max_marks`, `official_passing_marks`, `is_mandatory_official`), and controlled deviation columns (`deviation_authorized`, `deviation_reason`, `deviation_authorized_by`, `deviation_authorized_at`, `customization_origin`).

---

## 8. Official Subject Identity & Code-Namespace Strategy (`AR-G03`)

- Central subjects use `central_subjects.id` + `(university_id, official_code, context_key)` so the same official code used across distinct schemes/faculties is never conflated, and same-name subjects are never auto-merged.
- During adoption into `subjects` (`UNIQUE (college_id, code)`):
  1. Reuse existing College `subjects` row if `(college_id, central_subject_id)` matches.
  2. If a distinct `central_subject_id` collides on `(college_id, code)` with an unrelated local/central subject, generate a deterministic local catalog alias (e.g., `CS101-V2`) for `subjects.code` while **preserving `official_subject_code = 'CS101'`** on `curriculum_subjects` and `subjects`!

---

## 9. University Affiliation Reconciliation Policy (`BD-AR-03`, `AR-G05`)

| College State | Operational Access | Course Adoption | Affiliation Change Rule |
| :--- | :---: | :---: | :--- |
| Unreconciled, 0 adopted Courses | Allowed (legacy read/edit) | **Blocked** (`409 AFFILIATION_RECONCILIATION_REQUIRED`) | Super Admin sets `university_id` (`PATCH .../university`, audited). |
| Reconciled, 0 adopted Courses | Allowed | Allowed | Super Admin may correct `university_id` (`expectedVersion`); `CollegeProfileService` locked (`409`). |
| Any adopted Courses (`DRAFT`/`PUBLISHED`/`ARCHIVED`) | Allowed | Allowed | **Reassignment blocked** (`409 AFFILIATION_LOCKED_BY_ADOPTED_COURSES`); deferred to future transfer workflow. |
| Legacy records (`central_course_id IS NULL`) | Allowed (read/edit/publish/clone) | N/A | Preserved untouched; excluded from Course-first "adopted" count unless adopted. |

---

## 10. Central Template Lifecycle (`AR-G06`)

- `DRAFT` -> `PUBLISHED` -> `ARCHIVED`. `PUBLISHED` and `ARCHIVED` central structures are immutable.
- Adoption requires: `University.status == ACTIVE`, `CentralCourse.status == ACTIVE`, `offering_scope IN ('AFFILIATED_COLLEGE', 'ALL')`, `CentralCurriculum.status == PUBLISHED`, and `verification_status == VERIFIED_OFFICIAL` (or complete validated structure).

---

## 11. College Course Adoption Transaction & Locking (`AR-G06`)

1. Derive `collegeId` from authenticated session; acquire `PESSIMISTIC_WRITE` on `College` (`APPROVED` + `ACTIVE` + reconciled `university_id`).
2. Read `CentralCourse` & `CentralCurriculum` (verify eligibility, university match, `PUBLISHED`, `offering_scope`).
3. Check `UNIQUE (college_id, central_course_id)` (and idempotency key / duplicate request -> `409 COURSE_ALREADY_ADOPTED`).
4. Create `Course`, `DRAFT` `Curriculum`, `Semesters`, upsert/reuse `Subjects`, create `ElectiveGroups`, and populate `CurriculumSubjects` with official snapshots.
5. Record `ACADEMIC_COURSE_ADOPTED` audit event and commit atomically.
- **Newer Template Version (`POST /api/v1/academic/courses/{courseId}/adopt-template`):** Acquires `College -> Course` lock and creates a **new independent `DRAFT` `Curriculum`** (`version_number = MAX + 1`, `source_central_curriculum_id = newTemplate.id`) without touching existing `PUBLISHED`/`ARCHIVED` curricula or enrollments.

---

## 12. Local Customization & Controlled Deviation Matrix (`BD-AR-01`)

| Origin / Classification | Display Name (`snapshot_subject_name`) | Local Alias (`assignment_code`) | Credits / Marks | Remove / Exclude (`DRAFT`) | Official Code / `subjectId` | `PUBLISHED` / `ARCHIVED` |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Mandatory Official** | Editable (`DRAFT`) | Editable (`DRAFT`) | **Locked to official** unless `ACADEMIC_DEVIATION_AUTHORIZED` + policy + reason + audit | **Blocked** (`409`) | **Immutable** | **Blocked** (`409`) |
| **Elective Official** | Editable (`DRAFT`) | Editable (`DRAFT`) | Locked by default; controlled deviation if authorized | Allowed if group stays feasible | **Immutable** | **Blocked** (`409`) |
| **Optional Official** | Editable (`DRAFT`) | Editable (`DRAFT`) | Editable if official undefined, else controlled deviation | Allowed (`DRAFT`) | **Immutable** | **Blocked** (`409`) |
| **College-Custom (`LOCAL_CUSTOM`)** | Editable (`DRAFT`) | Editable (`DRAFT`) | Editable (`DECIMAL(4,2)`, NULL-safe marks) | Allowed (`DRAFT`) | N/A | **Blocked** (`409`) |

---

## 13. Mandatory Official Requirement Validation (`AR-G04`)

Blocked (`409 OFFICIAL_REQUIREMENT_PROTECTED`) across all indirect paths:
- Deleting a `CurriculumSubject` or `Semester` containing `is_mandatory_official = true`.
- Changing `requirement_type` of a mandatory credit-bearing official assignment to `NON_CREDIT` or `ELECTIVE`, or replacing its `subjectId`.
- Deleting an `ElectiveGroup` or reducing `min_select_count`/`required_credits` below official source minimums without authorized deviation.
- Reducing `curricula.duration_semesters` below the highest semester containing mandatory official assignments.
- Cloning preserves `is_mandatory_official` and official source snapshots identically.
- Publication re-validates all mandatory official requirements against source template + authorized deviations.

---

## 14. Existing Implementation Reuse & Compatibility Matrix

| Component | Classification | Notes |
| :--- | :---: | :--- |
| `V1`–`V13` SQL, `V13AcademicStructurePreflightCallback` | **REUSE_UNCHANGED** | Applied V13 baseline untouched. |
| `AcademicCreditCalculator`, `ElectiveFeasibilityValidator`, `GlobalExceptionHandler` | **REUSE_UNCHANGED / EXTEND** | Add new `409`/`410` error codes; preserve `LOCK_CONFLICT`. |
| `AcademicCourseService`, `AcademicCurriculumService`, `AcademicCurriculumConfigService`, `AcademicSemesterService`, `AcademicSubjectService` | **REFACTOR / EXTEND** | Retire `createCourse`; add `adoptCourse`, `adoptTemplate`, Course-first Subject prerequisite, `AR-G04` & `BD-AR-01` guards. |
| `CollegeProfileService`, `CollegeRegistrationService`, `SuperAdminCollegeService` | **EXTEND** | Structured `universityId` selection, reconciliation endpoint, and profile affiliation lock (`AR-G05`). |
| `authStore.ts` (`authGeneration`), `useAuth.ts`, `useAcademic.ts` (`FV-01`–`FV-03`) | **REUSE_UNCHANGED / EXTEND** | Preserve Stage A fixes; add central catalog & adoption hooks. |
| `CourseFormModal.tsx` (creation), `navigation.ts` | **REPLACE / EXTEND** | Replace Add Course with `AdoptCourseModal`; enable SA nav (`Universities`, `Courses`, `Subjects & Credits`). |

---

## 15. Revised API & Frontend Scope

- **Super Admin:** `/api/v1/super-admin/universities/**`, `/api/v1/super-admin/central-catalog/**` (courses, subjects, templates, publish/archive), `PATCH /api/v1/super-admin/colleges/{id}/university`. Sidebar enables `Universities`, `Academic Catalog > Courses` (renamed from `Programs`), and `Subjects & Credits`; `Regulations` & `Grading Systems` remain `SOON`.
- **College:** `GET /api/v1/academic/central-catalog/courses`, `POST /api/v1/academic/courses/adopt`, `POST /api/v1/academic/courses/{courseId}/adopt-template`, `POST /api/v1/academic/courses` retired (`410`/`403`). College `Regulations` remains `SOON`.

---

## 16. Osmania University Dataset Strategy

Two separately verifiable external JSON/YAML deliverables under `backend/src/main/resources/datasets/osmania/` (not hardcoded in Java/React):
1. **Official Course Directory:** UG/PG offerings (`BCA`, `MCA`, `B.Com` variants, `B.Sc` approved combinations, `B.E./B.Tech` branches, `M.Sc` specializations) tagged with `AFFILIATED_COLLEGE` vs `CAMPUS_ONLY`/`AUTONOMOUS`.
2. **Verified Curriculum Templates:** Scheme/version, admission-year ref, semesters, official codes/names, credits, marks (where defined), elective rules, `syllabus_source_title`, `syllabus_source_url` (`osmania.ac.in` / `ouexams.in`), and `verification_status`.
- **Controlled Importer:** Preview diff + validation + idempotent upsert for `DRAFT`s; **never** overwrites `PUBLISHED` templates; incomplete courses expose `curriculumReady = false` and cannot be auto-adopted.

---

## 17. Final Migration Proposal (`V14`)

- Consolidate into **one forward-only migration `V14__central_academic_catalog_and_adoption_schema.sql`** (creating `universities`, `central_*` tables, `colleges.university_id`, and nullable adoption/official/deviation columns on `courses`, `curricula`, `subjects`, `curriculum_subjects`).
- Keep `spring.flyway.target` at `13` until Module 5.5 cutover authorization; protect `V14` with fail-closed `V14CentralAcademicPreflightCallback`.

---

## 18. Four-Module Dependency-Ordered Delivery Plan (`BD-AR-04`)

1. **Module 5.5 — Central Academic Schema & Complete Backend Services:** `V14`, preflight callback, central & affiliation entities/repos/services, Course adoption, Course-first Subject prerequisite, `AR-G04`/`BD-AR-01` guards, and all REST APIs.
2. **Module 5.6 — Super Admin & College Academic Management UI:** Super Admin Universities/Catalog/Templates/Reconciliation UI, structured registration selector, College `AdoptCourseModal`, Course-first `Subjects & Labs` empty state, and controlled deviation UI (visual designs approved before new screens).
3. **Module 5.7 — Osmania University Official Dataset & Controlled Importer:** Curated external directory + verified `PUBLISHED` templates + idempotent preview/import service.
4. **Module 5.8 — Consolidated Verification & Live Acceptance:** Focused backend/frontend automated verification (`§18` matrix) + Stage B live functional & visual acceptance (`collegeId=10` after reconciliation).

---

## 19. Focused Verification Strategy

Verify all 23 targeted scenarios in Module 5.8 (reusing Stage A `BV-01`–`BV-04` & `FV-01`–`FV-03` evidence): Super Admin auth & College denial on central APIs, cross-University FK constraints, affiliation reconciliation & lock, legacy College compatibility, Course-first Subject prerequisite (`409`), retired `POST /courses`, searchable discovery, atomic adoption & concurrent duplicate prevention, template archival/eligibility races, `AR-G03` code namespace/collision preservation, `AR-G04` mandatory protection, `BD-AR-01` controlled deviations, new template adoption, idempotent dataset import, auth/registration regressions, and Stage B live + 7+ visual acceptance.

---

## 20. Remaining Material Risks or Blockers

- **Material Blockers:** **None.** All `BD-AR-01`–`BD-AR-04` and `AR-G01`–`AR-G07` constraints are resolved.
- **Controlled Execution Risk:** Osmania University official PDF coverage varies by faculty/scheme; incomplete schemes will be marked `curriculumReady = false` rather than inventing missing syllabus data.

---

## 21. Authorization Boundary Compliance

- **Implementation (Backend/Frontend):** `NOT_STARTED`
- **Shared Database (`127.0.0.1:3306/acadlytic`):** `V13`, `UNMODIFIED`
- **Master Context / ADR / Roadmap / Tasks:** `NOT_MODIFIED`
- **Stage B Live Acceptance:** `ON_HOLD`
- **Phase 05 Final Closure:** `NOT_AUTHORIZED`
