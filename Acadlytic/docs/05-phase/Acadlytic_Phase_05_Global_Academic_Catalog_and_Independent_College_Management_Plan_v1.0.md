# Acadlytic — Phase 05: Global Academic Catalog & Independent College Academic Management Refinement — Consolidated Implementation Plan v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-09  
**Parent Phase:** Phase 05 — Academic Structure  
**Task Classification:** Architectural Inspection, Business Requirements Reconciliation & Consolidated Implementation Planning  
**Status:** **`READY FOR ARCHITECTURAL REVIEW`** *(No production code, migrations, or databases were modified.)*

---

## 1. Executive Summary

Manual acceptance during Module 5.8-C exposed friction in the V14 university-scoped, official-value-locked central catalog model. Under V14, every `CentralCourse` and `CentralSubject` is bound to a single `university_id`, published/archived central templates cannot be cloned or edited, `CentralCurriculumBuilderPage` shows false-green readiness for empty elective groups, College Owner/Admin users are blocked by `OFFICIAL_VALUE_LOCKED` / `MANDATORY_OFFICIAL_REQUIREMENT` / `AcademicDeviationService` gates from routine curriculum edits, and `RegistrationForm` separates university search from selection.

This plan defines a **backward-compatible, data-preserving V15 evolution** that:
1. Promotes **Courses** (`central_courses`) and **Subjects/Labs** (`central_subjects`) to a **globally reusable catalog** independent of any single University, while preserving all 52 imported Osmania University Courses and `context_key` subject disambiguation.
2. Introduces a many-to-many **University–Course association** (`university_central_courses`) with optional per-university default template override, so new Universities reuse existing global Courses without duplicating master records.
3. Distinguishes **Platform Default** templates from **Verified Official** syllabi (`PLATFORM_DEFAULT` vs. `VERIFIED_OFFICIAL`), auto-generates `1..durationSemesters` semesters on template creation, adds full draft CRUD + **clone-to-draft revisioning** for published/archived templates, and aligns frontend readiness checks with `ElectiveFeasibilityValidator`.
4. Preserves **atomic transactional Course selection** (`adoptCourse` / `adoptTemplate`) into independent College records while **retiring routine official-value locks and deviation gates**, giving Colleges full pre-use academic CRUD under strict `college_id` tenant isolation while central updates affect future selections only.
5. Replaces the split search+select registration UX with an **integrated searchable University combobox + `Other University` prefill flow** and embeds affiliation reconciliation into `CollegeReviewDetailPage`.

---

## 2. Current Implementation vs. Revised Business Requirements

| Requirement | Current V14 Implementation | Revised Target Architecture (V15) |
| :--- | :--- | :--- |
| **BR-01: Global Course Catalog** | `central_courses.university_id NOT NULL` (`uq_cc_university_code`). | Global `central_courses` (`uq_cc_global_code`); existing 52 OU courses preserved and auto-linked to OU via `university_central_courses`. |
| **BR-02: Global Subject & Lab Catalog** | `central_subjects.university_id NOT NULL` (`uq_csubj_univ_code_ctx`). | Global `central_subjects` (`uq_csubj_global_code_ctx` preserving `context_key` disambiguation); credits/marks/semesters stay on assignments. |
| **BR-03: University–Course Association** | 1:N `university_id` on `central_courses`. | M:N `university_central_courses` (`university_id`, `central_course_id`, `status`, optional `default_central_curriculum_id` override). |
| **BR-04: Default Academic Templates** | Manual semester creation; binary `UNVERIFIED`/`VERIFIED_OFFICIAL`; no draft edit/delete. | Auto-create `1..N` semesters; `PLATFORM_DEFAULT` vs. `VERIFIED_OFFICIAL` provenance; full draft CRUD. |
| **BR-05: Independent College Selection** | `adoptCourse` / `adoptTemplate` copies tree + sets `OFFICIAL_ADOPTED` & `sourceCentralCsId`. | Retains atomic transactional copy and provenance (`centralCourseId`, `sourceCentralCurriculumId`), with College owning operational values. |
| **BR-06: Flexible College CRUD** | Blocked by `OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`. | Retire routine official-value & deviation gates; full CRUD on College `DRAFT` curricula/semesters/groups/assignments; `PUBLISHED`/`ARCHIVED` remain immutable. |
| **BR-07: Strict Tenant Independence** | `college_id` scoping via `AcademicTenantSupport` + composite V13 FKs. | Preserved unchanged; College edits never mutate global catalog, templates, or other Colleges. |
| **BR-08: Central Updates Affect Future Only** | Snapshot copy at adoption; no auto-push. | Preserved; central edits/new template versions affect only future selections. |
| **BR-09: Registration University Selection** | Separate `Search University` `<Input>` + `<Select>` + toggle; reconciliation only on `SuperAdminCollegeDetailPage`. | Integrated searchable combobox with `Other University` option prefilling unsuccessful search text; reconciliation also embedded in `CollegeReviewDetailPage`. |
| **BR-10: Elective Validation & Readiness** | Backend `ElectiveFeasibilityValidator` rejects empty group (`400`), while `CentralCurriculumBuilderPage` shows green. | Keep strict backend validation; align frontend readiness panel to validate elective group option counts & credits identically. |
| **BR-11: Curriculum Lifecycle** | `PUBLISHED`/`ARCHIVED` read-only; no clone/edit/delete; summary card renders `v{version}` (optimistic lock). | Keep `PUBLISHED`/`ARCHIVED` immutable + add `cloneCentralCurriculum` to new `DRAFT`; fix `v{versionNumber}` display and `ARCHIVED` messaging. |

---

## 3. Exact Source-Backed Architectural Findings

### 3.1 Confirmed Defects (Independent of Business Refinement)
1. **BR-10 False-Green Readiness (`CentralCurriculumBuilderPage.tsx` L133–155, L707–744):** Frontend readiness only checks `configuredSemesters === durationSemesters`, `sem.subjects.length > 0`, and `verificationStatus === 'VERIFIED_OFFICIAL'`. It performs **zero** validation on `sem.electiveGroups`, whereas `CentralAcademicCatalogService.validateCentralStructureComplete` (L493–510) invokes `ElectiveFeasibilityValidator.validatePublicationGroups` (L41–58), throwing `400 BAD_REQUEST` (`CURRICULUM_ELECTIVE_GROUP_INFEASIBLE`: `"Semester 2 — Elective group 123: requires up to 1 selections, but only 0 option(s) are assigned."`).
2. **BR-11 Version Display Defect (`CentralCurriculumBuilderPage.tsx` L682–685):** The summary card displays `v{curriculum.version}` (the JPA optimistic-lock token) as `Template Version` instead of `v{curriculum.versionNumber}` (the academic version).
3. **BR-11 Missing Template Lifecycle & CRUD Operations (`CentralAcademicCatalogService.java`, `centralAcademicService.ts` L219–300):** No `cloneCentralCurriculum`, `updateCentralCurriculum`, `deleteDraftCentralCurriculum`, or edit/delete operations exist for central semesters, elective groups, or subject assignments. `ARCHIVED` templates share the same generic banner as `PUBLISHED` templates with no clone-to-draft action.
4. **Missing Single-Course Read Endpoint (`useCentralAcademic.ts` L254–276):** `useCentralCourseById` paginates `listCentralCourses({ page, size: 100 })` client-side because no `GET /api/v1/super-admin/central-catalog/courses/{id}` endpoint exists.

### 3.2 Structural Coupling & Importer Findings (Business-Refinement Drivers)
1. **V14 University Scoping (`V14__central_academic_catalog_and_adoption_schema.sql` L39–193):** `central_courses.university_id` and `central_subjects.university_id` are `NOT NULL` with composite FKs (`fk_ccs_subj_univ`, `fk_ccurr_course_univ`) enforcing single-university ownership.
2. **College Official-Value Locks (`AcademicCurriculumConfigService.java` L345–417, L475–480; `AcademicCurriculumService.java` L101–120, L169–175; `AcademicCourseService.java` L121–127; `AcademicSubjectService.java` L100–107):** Adopted courses reject blank curriculum creation (`CENTRAL_TEMPLATE_ADOPTION_REQUIRED`), duration edits (`OFFICIAL_CURRICULUM_DURATION_LOCKED`), mandatory assignment removal/downgrade (`MANDATORY_OFFICIAL_REQUIREMENT`), and credit/marks edits without a single-use `AcademicDeviationAuthorization` (`OFFICIAL_VALUE_LOCKED`).
3. **Importer Coupling (`GenericAcademicDatasetImporter.java` L210–476; `DatasetContractValidator.java` L22–111):** The importer resolves `bundle.university().code()` (`"OU"`) and sets `universityId` on `CentralCourse`, `CentralSubject`, and `CentralCurriculum`. Existing `datasets/canonical-releases/osmania-university/02-course-directory-v2/courses.json` (`52` Courses) relies on `"universityCode": "OU"`.
4. **Database Baseline Status:** Live MySQL `acadlytic` / `acadlytic_manual_verify` queries could not be executed in this sandboxed environment (`mysql` CLI unavailable); baseline facts are sourced from `V14`, `acadlytic_directory_dry_run.json`, and Stage A/B reports (`Flyway V14`, `1` Osmania University, `52` Central Courses [`29` UG, `23` PG], `0` Central Curricula).

---

## 4. Proposed Target Domain Model & Entity Relationships

```mermaid
erDiagram
    UNIVERSITIES ||--o{ UNIVERSITY_CENTRAL_COURSES : "offers"
    CENTRAL_COURSES ||--o{ UNIVERSITY_CENTRAL_COURSES : "associated_with"
    CENTRAL_COURSES ||--o{ CENTRAL_CURRICULA : "has_default_templates"
    CENTRAL_CURRICULA ||--o{ CENTRAL_SEMESTERS : "contains"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_ELECTIVE_GROUPS : "defines"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "assigns"
    CENTRAL_SUBJECTS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "referenced_by"
    CENTRAL_ELECTIVE_GROUPS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "groups"
    CENTRAL_CURRICULA ||--o| UNIVERSITY_CENTRAL_COURSES : "optional_univ_default"

    COLLEGES }o--o| UNIVERSITIES : "reconciled_to"
    COLLEGES ||--o{ COURSES : "owns"
    COURSES }o--o| CENTRAL_COURSES : "copied_from"
    COURSES ||--o{ CURRICULA : "owns"
    CURRICULA }o--o| CENTRAL_CURRICULA : "source_template"
    COLLEGES ||--o{ SUBJECTS : "owns"
    SUBJECTS }o--o| CENTRAL_SUBJECTS : "copied_from"
```

- **Global `central_courses`:** Independent of `university_id` (`code` globally unique; `degree_type`, `course_family`, `variant_name`, `offering_scope`, `duration_semesters`, `status`).
- **Global `central_subjects`:** Independent of `university_id` (`(official_code, context_key)` globally unique; `official_name`, `default_unit_type`, `status`).
- **Join `university_central_courses`:** Links `university_id` ↔ `central_course_id` with `status` (`ACTIVE`/`INACTIVE`) and nullable `default_central_curriculum_id` (allowing a University to point to a duration/structure variant template without duplicating the global `central_courses` row).
- **`central_curricula`:** `university_id` becomes **nullable** (`NULL` = platform-wide global default template; non-null = university-specific template variant). `verification_status` adds `PLATFORM_DEFAULT` alongside `UNVERIFIED` and `VERIFIED_OFFICIAL`. Added `cloned_from_central_curriculum_id` for revision lineage.

---

## 5. Working Flows

### 5.1 Super Admin Working Flow
1. **Universities:** Create/manage Universities independently; associate/dissociate existing global `CentralCourse` records via `university_central_courses` (optionally pinning a university-specific `default_central_curriculum_id`).
2. **Global Courses & Subjects:** Create/manage reusable `CentralCourse` and `CentralSubject` records once across all Universities (`context_key` distinguishes homonymous subjects).
3. **Default Academic Templates:** Creating a `CentralCurriculum` automatically generates `1..durationSemesters` `CentralSemester` rows. Super Admin edits metadata, adds/edits/removes assignments and elective groups on `DRAFT` templates, marks `PLATFORM_DEFAULT` (or `VERIFIED_OFFICIAL` when backed by official syllabus provenance), sees accurate elective-group readiness, and publishes. To revise a `PUBLISHED` or `ARCHIVED` template, Super Admin clicks **Clone to New Draft**.

### 5.2 College Owner/Admin Working Flow
1. **Discover & Select Course:** Approved, reconciled Colleges browse `ACTIVE` global Courses associated with their University (`university_central_courses`) that have an eligible `PUBLISHED` template (university override or global default), preview the structure, and confirm selection.
2. **Transactional Snapshot:** `CourseAdoptionService` atomically copies Course, Curriculum (`DRAFT`), Semesters, ElectiveGroups, Subjects (with collision-safe aliasing), and Assignments into the College's tenant tables.
3. **Flexible Local CRUD:** College Owner/Admin freely edits local subject names, assignment codes, credits, max/passing marks, adds/removes subjects & labs, manages semesters & elective groups, creates additional local curriculum versions, clones, and publishes—without Super Admin deviation tokens.

### 5.3 Registration & Affiliation Flow (BR-09)
- `RegistrationForm` replaces the separate search `<Input>` + `<Select>` with a single **integrated searchable University combobox** showing active Universities immediately on open, filtering as the user types, and always providing **Other University**.
- Selecting **Other University** reveals the required `Affiliated University Name` field **prefilled with the user's unsuccessful search text** (editable) + optional `Affiliation Request Note`, submitting `universityId: null`.
- `CollegeReviewDetailPage` embeds `CollegeUniversityReconciliationCard` so Super Admin can reconcile unlisted University requests directly during application review before approval.

---

## 6. Data-Preserving V15 Migration Strategy

Create forward-only `backend/src/main/resources/db/migration/V15__global_academic_catalog_and_flexible_college_crud.sql` (preserving V1–V14 unchanged):
1. **Create `university_central_courses`:** Columns `id`, `university_id`, `central_course_id`, `status` (`ACTIVE`/`INACTIVE`), `default_central_curriculum_id` (nullable), `version`, `created_at`, `updated_at`; unique `(university_id, central_course_id)`.
2. **Backfill `university_central_courses`:** `INSERT INTO university_central_courses (university_id, central_course_id, status, ...) SELECT university_id, id, 'ACTIVE', ... FROM central_courses;` — preserves all 52 imported OU Courses under Osmania University with zero data loss.
3. **Globalize `central_courses`:** Drop `fk_cc_university`, `uq_cc_university_code`, and composite `uq_cc_id_university` (after updating dependent FKs); make `central_courses.university_id` nullable (deprecated legacy column for rollback safety) and add `uq_cc_global_code (code)`.
4. **Globalize `central_subjects`:** Drop `fk_csubj_university` and `uq_csubj_univ_code_ctx` (after updating `central_curriculum_subjects` FK to reference `central_subjects(id)`); make `central_subjects.university_id` nullable and add `uq_csubj_global_code_ctx (official_code, context_key)`.
5. **Update `central_curricula` & children:** Make `central_curricula.university_id` nullable (existing rows keep their `university_id`, global defaults use `NULL`); add `cloned_from_central_curriculum_id` FK -> `central_curricula(id)`; expand `verification_status` / provenance check if enum/VARCHAR constraint exists to allow `PLATFORM_DEFAULT`. Update `central_semesters`, `central_elective_groups`, and `central_curriculum_subjects` FKs so `university_id` is nullable or removed from composite FKs while retaining `central_curriculum_id` ownership FKs.
6. **Retain `academic_deviation_authorizations` & origin columns:** Do **not** drop V14 columns (`source_central_cs_id`, `official_*`, `customization_origin`) or `academic_deviation_authorizations` so existing historical rows and audit trails remain intact.

---

## 7. Existing Importer Compatibility Strategy

- **Preserve `GenericAcademicDatasetImporter` & `02-course-directory-v2`:** Keep `universityCode` in `CanonicalDatasetModels` / `DatasetContractValidator` / `acadlytic_directory_dry_run.json`.
- **Update Importer Execution (`GenericAcademicDatasetImporter.java`):**
  - Look up global `CentralCourse` by `code` (`findByCode`) instead of `findAllByUniversityId`; upsert global `CentralCourse` AND ensure an `ACTIVE` `university_central_courses` association exists for the bundle's `University`.
  - Look up global `CentralSubject` by `(officialCode, contextKey)` instead of `universityId`.
  - Set `CentralCurriculum.verificationStatus` from explicit dataset provenance (`VERIFIED_OFFICIAL` only for certified official releases; `PLATFORM_DEFAULT` for default templates).
- **Idempotency:** Existing 52 OU Courses remain `SKIP_IDENTICAL` on re-run because their `code` and `university_central_courses` link match.

---

## 8. Backend & Frontend Change Summary

### 8.1 Backend Changes
- **New Entities/Repos:** `UniversityCentralCourse`, `UniversityCentralCourseRepository`; update `CentralCourseRepository` (`findByCode`), `CentralSubjectRepository` (`findByOfficialCodeAndContextKey`), `CentralCurriculumRepository`.
- **`CentralAcademicCatalogService` & `SuperAdminCentralCatalogController`:**
  - Remove mandatory `universityId` from `CreateCentralCourseRequest` & `CreateCentralSubjectRequest` (keep optional `associateUniversityIds` on course creation if desired).
  - Add `GET /super-admin/central-catalog/courses/{id}`, `POST/PATCH/DELETE` for `university_central_courses` associations, `PUT/DELETE` for draft `CentralCurriculum` / `CentralSemester` / `CentralElectiveGroup` / `CentralCurriculumSubject`, `POST .../curricula/{id}/clone`, and auto-generate `1..durationSemesters` in `createCentralCurriculum`.
  - Support `PLATFORM_DEFAULT` and `VERIFIED_OFFICIAL` as publishable/adoptable statuses.
- **`CourseAdoptionService`:** Query `university_central_courses` (`ACTIVE`) for the College's `universityId` and resolve eligible `PUBLISHED` templates (preferring `default_central_curriculum_id` if set, or course-level global/university templates).
- **Retire Routine Official-Value Locks (`AcademicCourseService`, `AcademicSubjectService`, `AcademicCurriculumService`, `AcademicCurriculumConfigService`, `AcademicSemesterService`):**
  - Remove `OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`, and `COLLEGE_COURSE_ADOPTION_REQUIRED` blocks on College `DRAFT` mutations (keeping `Course.code`/`centralCourseId` governance, `PUBLISHED`/`ARCHIVED` immutability, `college_id` tenant guards, and optimistic version checks).
  - Mark `AcademicDeviationService` endpoints deprecated/retired for routine edits.

### 8.2 Frontend Changes
- **Preserve:** Design system, auth/role guards, `ElectiveFeasibilityValidator` parity, `AdoptCourseModal` / `AdoptTemplateModal` committed-refresh-recovery pattern, `CourseDetailPage` `if (!course)` fix, `CurriculumBuilderPage` stale-refresh lock.
- **Modify:**
  - `CentralCurriculumBuilderPage.tsx` & `CentralCourseDetailPage.tsx`: Fix `v{versionNumber}` display, distinct `ARCHIVED` banner, **elective group readiness validation** matching `ElectiveFeasibilityValidator`, draft CRUD modals (edit/delete semester, group, assignment, curriculum metadata), and **Clone to New Draft** button.
  - `CentralCoursesCatalogPage.tsx` & `CentralSubjectsCatalogPage.tsx`: Remove mandatory `universityId` requirement for creation; add University–Course association management in `UniversityDetailPage.tsx` / `CentralCourseDetailPage.tsx`.
  - `CurriculumBuilderPage.tsx` & `CurriculumSubjectAssignmentModal.tsx` & `CourseDetailPage.tsx`: Remove `Mandatory Official` remove lock and deviation-authorization dependency chips; allow `Create Curriculum Version` and full `DRAFT` editing on adopted courses.
  - `RegistrationForm.tsx`: Replace split search input + `<Select>` with an integrated `UniversityCombobox` supporting immediate active list, live type-filtering, and `Other University` prefilling unsuccessful search text.
  - `CollegeReviewDetailPage.tsx`: Embed `CollegeUniversityReconciliationCard` for inline reconciliation during review.
- **Retire:** `AcademicDeviationsPage.tsx` route/nav link (or replace with read-only historical notice if existing audit records exist).

---

## 9. Essential Security, Guardrails & Implementation Sequence

- **Security & Data-Integrity Guardrails:** Preserve `SUPER_ADMIN` / `COLLEGE_OWNER` / `COLLEGE_ADMIN` `@PreAuthorize` boundaries, `college_id` tenant scoping on all College queries/mutations, `PUBLISHED`/`ARCHIVED` curriculum immutability, `Course.centralCourseId` / `sourceUniversityId` governance, and `RestTemplate`/CSRF/session protections.
- **Implementation Sequence:**
  1. **Step 1 (Schema & Domain):** Add `V15` migration + `UniversityCentralCourse` entity/repo + update `CentralCourse`/`CentralSubject`/`CentralCurriculum` entities & repos.
  2. **Step 2 (Super Admin Catalog & Lifecycle):** Update `CentralAcademicCatalogService` (global CRUD, auto-semesters, clone-to-draft, `PLATFORM_DEFAULT` provenance, M:N associations) + importer compatibility.
  3. **Step 3 (Adoption & Flexible College CRUD):** Update `CourseAdoptionService` (M:N discovery) and lift routine official-value/deviation locks in `Academic*Service`.
  4. **Step 4 (Frontend Catalog, Builder, Registration & Review):** Update Central Builder readiness/CRUD/clone/version display, College Builder/Detail flexible CRUD, `RegistrationForm` combobox, and `CollegeReviewDetailPage` reconciliation.
  5. **Step 5 (Focused Verification):** Testcontainers MySQL V15 migration + global catalog/adoption/flexible CRUD/importer integration tests + Vitest (`central-academic-group-a/b/c`, `curriculum-builder`, `register-college`, `tsc -b`, `npm run build`).

---

## 10. Outstanding Business Decisions Requiring Explicit Owner Approval

| ID | Decision Needed | Proposed Default |
| :--- | :--- | :--- |
| **BD-59-01** | **Global `CentralCourse.code` Uniqueness Across Universities:** When `central_courses` becomes global, should `code` be globally unique (e.g., `BCA`, `OU-BCA-REG`), and should University-specific duration differences (e.g., 6 vs. 8 semesters for a degree) be modeled via `university_central_courses.default_central_curriculum_id` pointing to distinct `CentralCurriculum` templates on the same global Course? | **Yes** — keep global `CentralCourse` unique by `code`, and support University duration/structure variants via `CentralCurriculum` + `university_central_courses.default_central_curriculum_id`. |
| **BD-59-02** | **Retirement of `AcademicDeviationService` & `AcademicDeviationsPage`:** Confirm whether routine `AcademicDeviationAuthorization` gates should be fully retired for College `DRAFT` curricula while retaining the `academic_deviation_authorizations` table read-only for historical auditability. | **Yes** — retire runtime deviation gates and UI page; preserve historical table/records. |
| **BD-59-03** | **Course Identity Mutability on Adopted Courses:** When a College selects a global Course, should `Course.code` and `Course.name` remain locked to the central Course identity (`BR-06`: "must not modify the centrally governed Course identity or main Course heading"), while `Subject` names/codes and `Curriculum` labels/structures are freely editable? | **Yes** — lock `Course.code` and `Course.name` for centrally adopted courses; allow full editing of `Subject`, `Curriculum`, `Semester`, `ElectiveGroup`, and `CurriculumSubject`. |
| **BD-59-04** | **Pre-Use vs. In-Use Historical Protection:** Since Student Records / Results modules are future phases, confirm that `PUBLISHED`/`ARCHIVED` immutability + `DRAFT`-only editing is the sole historical protection boundary in Phase 05 (without adding speculative student/result tables). | **Yes** — enforce `PUBLISHED`/`ARCHIVED` immutability on `curricula` and defer enrollment/result FK checks to future Student/Result phases. |
| **BD-59-05** | **Unassociated / Newly Created Universities Discovery:** If a College is reconciled to a University that has zero `university_central_courses` associations yet, confirm Colleges see a clear empty state rather than falling back to all global Courses across other Universities. | **Yes** — restrict College discovery strictly to `ACTIVE` global Courses associated with the College's reconciled `university_id`. |

---

## 11. Risks, Migration Considerations & Rollback Strategy

- **Migration Risk:** Dropping `NOT NULL` / composite FKs on `central_courses`, `central_subjects`, and `central_curricula` in V15 requires careful FK drop-and-recreate ordering in MySQL 8.4 (validated against Testcontainers MySQL 8.4 before shared DB cutover).
- **Data Safety:** All 52 existing Osmania University `central_courses` rows are preserved in-place and automatically linked in `university_central_courses`; no rows are deleted.
- **Rollback Strategy:** Take a pre-V15 MySQL dump before cutover. Because `central_courses.university_id` and `central_subjects.university_id` are retained as nullable columns in V15 (not dropped immediately) and `academic_deviation_authorizations` is preserved, restoring the pre-V15 snapshot + reverting the application artifact cleanly restores V14 if needed.
