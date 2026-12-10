# Acadlytic — Phase 05: Global Academic Catalog & Independent College Academic Management Refinement — Consolidated Implementation Plan v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Parent Phase:** Phase 05 — Academic Structure  
**Baseline:** `Acadlytic_Phase_05_Global_Academic_Catalog_and_Independent_College_Management_Plan_v1.0.md` *(preserved unchanged)*  
**Status:** **`READY FOR FINAL ARCHITECTURAL REVIEW`** *(Planning and read-only inspection only; no code, migrations, or databases modified.)*

---

## 1. Executive Summary & v1.0 → v1.1 Correction Matrix

This v1.1 revision incorporates all owner-approved business decisions (`BD-59-01` through `BD-59-05`) and mandatory implementation guardrails (`IG-59-01` through `IG-59-06`) into the Phase 05 Global Academic Catalog & Independent College Academic Management Refinement Plan.

| Area | v1.0 Proposal | v1.1 Approved Correction |
| :--- | :--- | :--- |
| **Global Course Identity (`BD-59-01`, `IG-59-02`)** | Global `central_courses.code` without explicit OU-prefix mapping strategy. | Preserve all 52 imported OU Courses (`OU-*` codes in `courses.json`); map canonical global `central_courses.code` cleanly while storing University-specific source codes (`OU-BSC-MPCS`, etc.) in `university_central_courses.source_course_code` for importer idempotency (`53/53 SKIP_IDENTICAL`) and fail-closed V15 collision checks. |
| **Routine Deviation Retirement (`BD-59-02`)** | Retire routine official-value locks and `AcademicDeviationsPage`. | Also retire `CENTRAL_SUBJECT_CODE_LOCKED` on local `Subject`, ensure previously issued `ACTIVE` `AcademicDeviationAuthorization` rows cannot remain callable via obsolete endpoints, and preserve `academic_deviation_authorizations` read-only for auditability. |
| **Course Identity Protection (`BD-59-03`)** | Lock `Course.code` and `Course.name`. | Explicitly lock `Course.code`, `Course.name`, and `Course.centralCourseId` on centrally adopted College Courses; decouple local `Subject.code`/`Subject.name` and `Curriculum` labels so College snapshots never dynamically mutate when Super Admin edits global masters. |
| **Curriculum Lifecycle (`BD-59-04`)** | Keep College `PUBLISHED` curricula unconditionally immutable. | **College:** `DRAFT` (full CRUD), `PUBLISHED` **without operational usage** (controlled `reopenToDraft`), `PUBLISHED` **with operational usage** (`cloneToDraft` only), `ARCHIVED` (read-only + `cloneToDraft`). **Central:** Keep `PUBLISHED`/`ARCHIVED` immutable + add `cloneCentralCurriculum` to new `DRAFT`. |
| **Course Discovery (`BD-59-05`, `IG-59-03`)** | Restrict College discovery strictly to `university_central_courses` of reconciled `university_id`. | **Flexible Global Discovery:** University-mapped Courses are preferred and badged; all other `ACTIVE` global Courses with `PLATFORM_DEFAULT` complete `PUBLISHED` templates remain discoverable/selectable (including for newly created Universities with 0 mappings and unreconciled/unlisted Colleges). University-specific templates remain strictly scoped to their University. |
| **Publication Readiness (`IG-59-05`)** | Client-side parity check only. | **Backend-Authoritative Readiness Contract:** Expose readiness findings from backend (`CentralCurriculumReadinessResponse` embedded in detail/readiness endpoint) + matching frontend panel, plus full edit/delete for central elective groups/assignments and `v{versionNumber}` vs. `v{version}` fix. |
| **Importer & V15 Preflight (`IG-59-01`, `IG-59-02`)** | General V15 DDL steps. | Fail-closed V15 preflight checks (code/context collisions, ambiguous mappings, FK integrity), non-transactional MySQL DDL recovery plan, and V15-bound importer execution authorization (V14 tokens rejected for V15). |

---

## 2. Approved Business Decisions & Mandatory Guardrails

### 2.1 Approved Business Decisions (`BD-59-01` – `BD-59-05`)
- **`BD-59-01` — Global Course Identity:** Courses and Subjects/Labs are globally reusable across Universities. Preserve all 52 imported OU Courses (`29` UG, `23` PG), meaningful Course families/variants/degree levels, and distinct `context_key` Subjects without blindly promoting `OU-*` prefixes into canonical global codes.
- **`BD-59-02` — Retire Routine Academic Deviation Authorization:** Remove `OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`, `COLLEGE_COURSE_ADOPTION_REQUIRED`, and `CENTRAL_SUBJECT_CODE_LOCKED`. Retire `AcademicDeviationsPage` and obsolete deviation mutation endpoints while preserving existing `academic_deviation_authorizations` rows and audit logs read-only.
- **`BD-59-03` — Central Course Identity Protection:** College Owner/Admin cannot modify centrally adopted `Course.name`, `Course.code`, or `Course.centralCourseId`. Existing College `Course` snapshots do not dynamically change if Super Admin updates global master records.
- **`BD-59-04` — Convenient Curriculum Editing & Historical Protection:**
  - *College `Curriculum`:* `DRAFT` allows full CRUD; `PUBLISHED` without operational usage may be reopened to `DRAFT` (`PUBLISHED -> DRAFT`) with optimistic locking and audit logging; `PUBLISHED` with operational usage is locked and uses `cloneCurriculum` (`-> DRAFT`); `ARCHIVED` is read-only with `cloneCurriculum`.
  - *Future Student/Result Boundary:* Define `CurriculumUsageCheckPort` / `CurriculumOperationalUsageService` returning `false` in Phase 05 (checking only whether future Student Enrollment / Exam Result tables reference `curriculum_id` once implemented, without creating speculative tables now).
  - *Central `CentralCurriculum`:* Retain `PUBLISHED`/`ARCHIVED` immutability; add `cloneCentralCurriculum` (`-> DRAFT`, copying semesters, elective groups, and assignments) and full `DRAFT` CRUD. Central revisions affect future selections only.
- **`BD-59-05` — Flexible Global Course Discovery:** University–Course associations are preferential/informational, not a hard eligibility gate. Colleges can select:
  1. **University-Mapped Courses** (badged as associated with their reconciled University, using University-specific `PUBLISHED` template or `PLATFORM_DEFAULT`).
  2. **Global Catalog Courses (Fallback)** using `PLATFORM_DEFAULT` complete `PUBLISHED` templates (never exposing another University's University-specific `VERIFIED_OFFICIAL` / restricted template, and never falsely labeling unmapped/platform-default offerings as verified University offerings).
  3. **Offering-Scope Guard Preserved:** `CAMPUS_ONLY` Courses remain excluded from College discovery (`AFFILIATED_COLLEGE` / `ALL` only).

### 2.2 Mandatory Implementation Guardrails (`IG-59-01` – `IG-59-06`)
- **`IG-59-01` — Importer Compatibility & Security:** Preserve `CREATE` / `SKIP_IDENTICAL` / `CONFLICT`, zero-write dry-run, exact graph verification, signed execution authorization, target DB/schema verification, release/migration fingerprints, backup evidence, and expiration checks. **V14 execution authorizations must be rejected under V15** (migration fingerprint mismatch).
- **`IG-59-02` — Data-Preserving V15 Migration:** Forward-only `V15__global_academic_catalog_and_flexible_college_crud.sql` (V1–V14 untouched) with fail-closed preflight checks, explicit replacement FKs/UQs, and non-transactional MySQL DDL backup/recovery steps.
- **`IG-59-03` — Template Eligibility & Concurrency:** Deterministic resolution: (a) University-mapped `default_central_curriculum_id` (if `PUBLISHED` & complete), else (b) University-scoped `PUBLISHED` template for `(centralCourseId, college.universityId)`, else (c) global `PLATFORM_DEFAULT` `PUBLISHED` template (`university_id IS NULL`). Pessimistic locking (`findByIdWithLock`) on `CentralCourse`, `CentralCurriculum`, and `College` prevents mixed-revision or partial copies during concurrent archival/deactivation/adoption.
- **`IG-59-04` — Complete College Snapshot Independence:** `AcademicMapper` reads operational Course/Curriculum/Subject/Assignment fields strictly from local College tables (`Course`, `Curriculum`, `Subject`, `CurriculumSubject`); `sourceUniversityCode`/`sourceUniversityName` on `CourseSummaryResponse`/`CourseDetailResponse` are informational provenance only. During `adoptTemplate`, `resolveOrCreateCollegeSubject` reuses an existing College `Subject` linked to `centralSubjectId` **without** overwriting the College's customized `Subject.name` or `Subject.code`, while materializing the new `CurriculumSubject` assignment from the selected template's values.
- **`IG-59-05` — Backend-Authoritative Publication Readiness:** Compute readiness server-side via `CentralAcademicCatalogService.evaluateReadiness(CentralCurriculum)` reusing `ElectiveFeasibilityValidator` and expose structured `CentralCurriculumReadinessResponse` (`ready`, `issues[]` with `semesterNumber`, `electiveGroupCode`, `code`, `message`) so frontend never shows false-green readiness. Fix `v{versionNumber}` vs. `v{version}` display and `ARCHIVED` messaging.
- **`IG-59-06` — Flexible Subject CRUD with Historical Protection:** College Owner/Admin can edit local `Subject.code` (when no `curriculum_subjects` reference it, or via assignment-level `assignmentCode` alias), `Subject.name`, and `defaultUnitType`, and add/remove/replace assignments in `DRAFT` curricula. `PUBLISHED`/`ARCHIVED` `curriculum_subjects` retain immutable `snapshot_subject_code` and `snapshot_subject_name` so catalog edits never silently alter historical published structures.

---

## 3. Target Domain Model & V15 Schema Strategy

### 3.1 Target Entity Relationships

```mermaid
erDiagram
    UNIVERSITIES ||--o{ UNIVERSITY_CENTRAL_COURSES : "prefers_or_maps"
    CENTRAL_COURSES ||--o{ UNIVERSITY_CENTRAL_COURSES : "mapped_to"
    CENTRAL_COURSES ||--o{ CENTRAL_CURRICULA : "has_templates"
    CENTRAL_CURRICULA ||--o{ CENTRAL_SEMESTERS : "contains"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_ELECTIVE_GROUPS : "defines"
    CENTRAL_SEMESTERS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "assigns"
    CENTRAL_SUBJECTS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "referenced_by"
    CENTRAL_ELECTIVE_GROUPS ||--o{ CENTRAL_CURRICULUM_SUBJECTS : "groups"
    CENTRAL_CURRICULA ||--o| UNIVERSITY_CENTRAL_COURSES : "optional_default_template"

    COLLEGES }o--o| UNIVERSITIES : "affiliated_reconciled"
    COLLEGES ||--o{ COURSES : "owns_snapshot"
    COURSES }o--o| CENTRAL_COURSES : "origin_course"
    COURSES ||--o{ CURRICULA : "owns"
    CURRICULA }o--o| CENTRAL_CURRICULA : "origin_template"
    COLLEGES ||--o{ SUBJECTS : "owns_reusable"
    SUBJECTS }o--o| CENTRAL_SUBJECTS : "origin_subject"
```

### 3.2 Exact V15 Schema Changes (`V15__global_academic_catalog_and_flexible_college_crud.sql`)
1. **Preflight Validation (Fail-Closed Stored Check / Assert Block in V15 or Pre-Migration Script):**
   - Verify zero duplicate canonical `central_courses` codes after `OU-` normalization (if any collision exists, fail closed rather than auto-merging).
   - Verify zero `(official_code, context_key)` collisions across `central_subjects`.
   - Verify all `courses.central_course_id`, `curricula.source_central_curriculum_id`, `subjects.central_subject_id`, and `curriculum_subjects.source_central_cs_id` FKs are valid.
2. **Create `university_central_courses`:**
   - `id BIGINT AUTO_INCREMENT PRIMARY KEY`, `university_id BIGINT NOT NULL`, `central_course_id BIGINT NOT NULL`, `source_course_code VARCHAR(50) NULL` *(stores University-specific legacy/source code e.g. `OU-BSC-MPCS`)*, `status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'`, `default_central_curriculum_id BIGINT NULL`, `version BIGINT NOT NULL DEFAULT 0`, `created_at`, `updated_at`.
   - Constraints: `uq_ucc_univ_course (university_id, central_course_id)`, `uq_ucc_univ_source_code (university_id, source_course_code)`, FKs to `universities(id)`, `central_courses(id)`, and `central_curricula(id)` (`ON DELETE RESTRICT`).
   - Backfill: Insert 1 row per existing `central_courses` row (`university_id`, `id`, `source_course_code = code`, `status = 'ACTIVE'`), preserving all 52 OU Course mappings.
3. **Globalize `central_courses` & `central_subjects`:**
   - Drop composite FKs referencing `(id, university_id)` on `central_curricula` and `central_curriculum_subjects`; replace with single-column FKs `central_curricula(central_course_id) -> central_courses(id)` and `central_curriculum_subjects(central_subject_id) -> central_subjects(id)` (`ON DELETE RESTRICT`).
   - Drop `fk_cc_university`, `uq_cc_university_code`, `uq_cc_id_university` on `central_courses`; make `university_id BIGINT NULL`; normalize canonical `code` (explicit mapping table/rule for `OU-*` -> canonical global code while keeping `source_course_code` in `university_central_courses`); add `uq_cc_global_code (code)`.
   - Drop `fk_csubj_university`, `uq_csubj_univ_code_ctx`, `uq_csubj_id_university` on `central_subjects`; make `university_id BIGINT NULL`; add `uq_csubj_global_code_ctx (official_code, context_key)`.
4. **Update `central_curricula` & Children:**
   - Make `central_curricula.university_id` (and `university_id` on `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`) **nullable** (`NULL` = global `PLATFORM_DEFAULT` template; non-null = University-specific template), retaining `central_curriculum_id` ownership FKs (`uq_csem_curr_number`, `fk_ceg_sem`, `fk_ccs_sem`, `fk_ccs_eg` — using `central_curriculum_id` + entity ID composite FKs so cross-curriculum assignment leakage remains impossible at the DB level).
   - Add `cloned_from_central_curriculum_id BIGINT NULL` (`FK -> central_curricula(id)`).
   - Support `PLATFORM_DEFAULT` in `verification_status` (`VARCHAR(30)` in V14 — verify/retain `PLATFORM_DEFAULT`, `VERIFIED_OFFICIAL`, `UNVERIFIED`).
5. **Non-Transactional MySQL DDL Recovery:** Take full `mysqldump` prior to V15; run V15 on disposable Testcontainers MySQL 8.4 first; if partial DDL fails on target, restore pre-V15 dump rather than attempting partial manual rollback.

---

## 4. Detailed Functional & Contract Changes

### 4.1 Global Identity, Discovery & Template Resolution (`BD-59-01`, `BD-59-05`, `IG-59-03`)
- **Discovery (`GET /api/v1/academic/central-catalog/courses`):**
  - Does **not** block unreconciled or unlisted Colleges from viewing `PLATFORM_DEFAULT` global Courses.
  - Returns `List<CentralCatalogDiscoveryResponse>` with `universityMapped: boolean`, `mappedUniversityName`, and eligible `publishedTemplates` filtered strictly by:
    - `CentralCourse.status == ACTIVE` AND `offeringScope IN (AFFILIATED_COLLEGE, ALL)`.
    - Template `status == PUBLISHED`, `validateCentralStructureComplete` passes, AND either `(template.universityId == null && template.verificationStatus == PLATFORM_DEFAULT)` OR `(college.universityId != null && template.universityId == college.universityId && university.status == ACTIVE)`.
  - Sort order: University-mapped Courses first, then global catalog Courses alphabetically.
- **Importer (`IG-59-01`):**
  - Resolves `universityCode` -> `University`; resolves each `courses.json` entry by `university_central_courses(university_id, source_course_code)` first, then global `central_courses(code)`.
  - Existing `acadlytic_directory_dry_run.json` (`OU` + 52 `OU-*` Courses) evaluates as `53/53 SKIP_IDENTICAL` post-V15.
  - Importer `MigrationFingerprint` updates to require V15; any V14 signed authorization fails closed.

### 4.2 Central Template CRUD, Auto-Semesters, Readiness & Lifecycle (`BD-59-04`, `IG-59-05`)
- **Auto-Semester Generation:** `CentralAcademicCatalogService.createCentralCurriculum` automatically creates `1..durationSemesters` `CentralSemester` rows (`"Semester 1"`..`"Semester N"`).
- **Draft CRUD & Clone:** Add `updateCentralCurriculum`, `deleteDraftCentralCurriculum`, `updateCentralSemester`, `deleteCentralSemester`, `updateCentralElectiveGroup`, `deleteCentralElectiveGroup`, `updateCentralAssignment`, `removeCentralAssignment`, and `cloneCentralCurriculum` (`POST .../curricula/{id}/clone`).
- **Backend-Authoritative Readiness:** `CentralCurriculumDetailResponse` includes `readiness: CentralCurriculumReadinessResponse` (`ready: boolean`, `issues: List<ReadinessIssue>` covering missing/empty semesters, empty elective groups, `n < maxSelect`, `n < minSelect`, credit infeasibility, invalid credits/marks, and `UNVERIFIED` provenance). `CentralCurriculumBuilderPage` renders these exact backend `issues` instead of the 3 incomplete client-side booleans, fixes `Template Version` to `v{curriculum.versionNumber}`, and shows an explicit `ARCHIVED` banner with `Clone to New Draft`.

### 4.3 College Lifecycle, Flexible CRUD & Historical Protection (`BD-59-02`, `BD-59-03`, `BD-59-04`, `IG-59-06`)
- **College `Curriculum` Lifecycle:**
  - `DRAFT`: Full CRUD (`updateDraftMetadata`, `createSemester`, `updateSemester`, `deleteSemester`, `createElectiveGroup`, `updateElectiveGroup`, `deleteElectiveGroup`, `assignSubject`, `updateAssignment`, `removeAssignment`).
  - `PUBLISHED` -> `reopenToDraft` (`POST /api/v1/academic/curricula/{id}/reopen`, gated by `CurriculumUsageCheckPort.hasOperationalUsage(id) == false`, optimistic `expectedVersion`, `ACADEMIC_CURRICULUM_REOPENED` audit event). If `hasOperationalUsage(id) == true`, returns `409 CURRICULUM_IN_OPERATIONAL_USE` directing user to `cloneCurriculum`.
  - `ARCHIVED`: Read-only + `cloneCurriculum`.
- **Retire Locks:** Remove `OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`, `COLLEGE_COURSE_ADOPTION_REQUIRED`, and `CENTRAL_SUBJECT_CODE_LOCKED`. Keep `Course.code`/`Course.name`/`centralCourseId` locked on centrally adopted Courses (`BD-59-03`). Retire `AcademicDeviationService` mutation endpoints (`410 GONE` / removed) and `AcademicDeviationsPage`.

### 4.4 Registration & Affiliation Reconciliation (`BR-09`)
- **`RegistrationForm.tsx`:** Replace split `Search University` `<Input>` + `<Select>` with an integrated `UniversityCombobox`: opens active list immediately on focus, filters as the user types, and shows `Other University` (when selected, reveals required `Affiliated University Name` prefilled with the search query + optional `Affiliation Request Note`, setting `universityId: null`).
- **`CollegeReviewDetailPage.tsx`:** Embed `CollegeUniversityReconciliationCard` so Super Admin can reconcile unlisted University requests directly during application review before approval.

---

## 5. Focused Implementation Sequence & Verification Acceptance Criteria

| Step | Scope | Acceptance Criteria |
| :--- | :--- | :--- |
| **1. V15 Migration & Entities** | `V15__global_academic_catalog_and_flexible_college_crud.sql`, `UniversityCentralCourse`, updated `Central*` entities & repos. | Testcontainers MySQL V14 → V15 migration succeeds with 52 OU courses preserved, backfilled in `university_central_courses`, zero orphan FKs. |
| **2. Importer & Central Catalog Service** | `GenericAcademicDatasetImporter` (V15 fingerprint + source-code mapping), `CentralAcademicCatalogService` (global CRUD, auto-semesters, clone, readiness, `PLATFORM_DEFAULT`). | Importer IT passes; 52-course OU release is `53/53 SKIP_IDENTICAL`; V14 auth rejected; `ElectiveFeasibilityValidator` + readiness DTO block empty elective groups identically. |
| **3. Discovery, Adoption & Flexible College CRUD** | `CourseAdoptionService` (`BD-59-05` fallback + `IG-59-03` scoping), `Academic*Service` (remove routine locks, add `reopenToDraft` + `CurriculumUsageCheckPort`, keep `Course` identity lock). | Integration tests verify global discovery, cross-university template isolation, independent snapshot preservation, `reopenToDraft`, and retired deviation endpoints. |
| **4. Frontend Refinement** | `CentralCurriculumBuilderPage`, `CentralCourseDetailPage`, `CentralCoursesCatalogPage`, `CentralSubjectsCatalogPage`, `UniversityDetailPage`, `CurriculumBuilderPage`, `CourseDetailPage`, `RegistrationForm`, `CollegeReviewDetailPage`. | Vitest focused suites + `npx tsc -b` (0 errors) + `npm run build` PASS. |

**Unresolved Material Blockers:** None. All business decisions (`BD-59-01` – `BD-59-05`) and guardrails (`IG-59-01` – `IG-59-06`) are reconciled and ready for final architectural review.
