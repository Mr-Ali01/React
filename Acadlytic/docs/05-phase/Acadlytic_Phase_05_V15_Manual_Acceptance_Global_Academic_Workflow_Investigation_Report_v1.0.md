# Acadlytic — Phase 05 V15 Manual Acceptance
## Global Academic Workflow Investigation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Task Classification:** Read-Only Source & Database Investigation (Zero source or DB modifications)

---

## 1. Read-Only Database Evidence (`localhost:3306/acadlytic`, V15)

- `central_courses`: `52` rows total, **`52/52` with `university_id IS NULL`** (`CC_TOTAL=52|CC_UNIV_NULL=52`).
- `university_central_courses`: `52` rows total (`UCC_TOTAL=52`), all referencing `university_id = 1` (`OU`).
- **Course ID `14` (`BA-EPP`):**
  - `central_courses`: `id=14`, `university_id=null`, `code=BA-EPP`, `name=Bachelor of Arts (Economics, Political Science, Public Administration)`, `degree_type=UG`, `course_family=B.A.`, `variant_name=Economics - Political Science - Public Administration (EPP)`, `offering_scope=AFFILIATED_COLLEGE`, `duration_semesters=6`, `status=ACTIVE`, `version=0`.
  - `university_central_courses`: `id=14`, `university_id=1`, `central_course_id=14`, `source_course_code=OU-BA-EPP`, `status=ACTIVE`, `default_central_curriculum_id=null`, `version=0`.
- **Schema Constraints:** `central_courses` enforces `uq_cc_global_code (code)`; `central_subjects` enforces `uq_csubj_global_code_ctx (official_code, context_key)`; `university_central_courses` enforces `uq_ucc_univ_course` and `uq_ucc_univ_source_code`.

---

## 2. Finding F-01 — Global Course Creation Option Missing

- **Actual Observed Behaviour:** On `/admin/central-catalog/courses`, the Add Central Course modal displays `Owning University *`, automatically selects `Osmania University (OU)`, and offers only `Select University...` and `Osmania University (OU)` with no explicit Global Course option.
- **Exact Root Cause (Confirmed Frontend Defect):**
  1. `CentralCourseFormModal.tsx` L85 labels the empty option `'Select University...'` instead of `'Global Course (No specific university)'`.
  2. `CentralCourseFormModal.tsx` L97 & L124 initialize `universityId: defaultUniversityId ?? (universities[0]?.id || 0)`, automatically pre-selecting the first University (`Osmania University`).
  3. `CentralCourseFormModal.tsx` L163 renders `label="Owning University *"`, falsely indicating University ownership is mandatory.
- **Frontend-to-Backend Trace:**
  - `CentralCoursesCatalogPage.tsx` L153–157 maps `''`/`null` to `universityId: null`.
  - `CreateCentralCourseRequest.java` L13 has nullable `Long universityId` (no `@NotNull`).
  - `CentralAcademicCatalogService.createCentralCourse` L147–187 accepts `req.universityId() == null`, persists `CentralCourse` globally (`universityId = null`), and creates a `UniversityCentralCourse` link only when `req.universityId() != null`.
  - *(Note on `CentralAcademicCatalogService.java` L161)*: When `req.universityId() != null`, `cc.setUniversityId(univ.getId())` still populates the legacy `central_courses.university_id` column in addition to creating `UniversityCentralCourse`; keeping `cc.setUniversityId(null)` ensures all new courses remain strictly global while associations live in `university_central_courses`.
- **Classification:** Confirmed frontend defect (plus minor legacy `cc.setUniversityId` write on optional association in backend).
- **Minimum Correction Required:** Default `universityId` to `''` when `defaultUniversityId` is unset, rename option `''` to `'Global Course (No specific university)'`, rename label to `'Initial University Association (Optional)'`, and set `cc.setUniversityId(null)` in `CentralAcademicCatalogService.createCentralCourse`.

---

## 3. Finding F-02 — Migrated Global Course Edit Inconsistency

- **Actual Observed Behaviour:** Central Courses table lists `BA-EPP` (`id=14`) as `Global`, but opening its Edit Central Course modal displays `Owning University *` with `Osmania University (OU)` selected and disabled.
- **Exact Root Cause (Confirmed Frontend Initialization Defect):**
  - `CentralAcademicCatalogService.toCourseResponse` (L1185–1190) returns `universityId = null` accurately from `central_courses.university_id = NULL`.
  - In `CentralCourseFormModal.tsx`, `useForm` initializes `defaultValues.universityId` to `universities[0]?.id || 0` (`1` = Osmania University) at L97. When editing `BA-EPP`, L113 calls `reset({ universityId: initialCourse.universityId, ... })` passing `null` (not `''`). Because `universityOptions` uses string `''` for the empty option on an uncontrolled `<select {...register('universityId')}>`, passing `null` fails to clear the DOM `<select>` value back to `''`, leaving `Osmania University (OU)` displayed in the disabled control.
- **Classification:** Frontend-only initialization & labeling defect (backend data and API response are accurate).
- **Minimum Correction Required:** Use `universityId: initialCourse.universityId != null ? String(initialCourse.universityId) : ''` in `CentralCourseFormModal.tsx` L113, and label the empty option `'Global Course (No specific university)'`.

---

## 4. Finding F-03 — Global Subject and Lab Creation

- **Actual Observed Behaviour:** The Add Central Subject / Lab modal includes `'Global Subject (No specific university)'`, but automatically selects `Osmania University (OU)` by default and displays `Owning University *` as required.
- **Exact Root Cause (Confirmed Frontend Defect):**
  - `CentralSubjectFormModal.tsx` L77 & L98 auto-select `defaultUniversityId ?? (universities[0]?.id || 0)`.
  - `CentralSubjectFormModal.tsx` L136 renders `label="Owning University *"`.
  - `CentralSubjectFormModal.tsx` L90 passes `initialSubject.universityId` (`null` for global subjects) without `?? ''` coercion in edit mode.
- **Frontend-to-Backend Trace:**
  - `CentralSubjectsCatalogPage.tsx` L153–156 converts `''`/`null` to `universityId: null`.
  - `CreateCentralSubjectRequest.java` L10 (`Long universityId`, nullable) and `CentralAcademicCatalogService.createCentralSubject` L335–361 persist `universityId = null` and enforce global uniqueness on `(official_code, context_key)` (`uq_csubj_global_code_ctx`).
  - `CentralCurriculumBuilderPage.tsx` L68–71 fetches `{ status: 'ACTIVE', page: 0, size: 200 }` with no `universityId` filter, and `assignCentralSubject` (`CentralAcademicCatalogService.java` L746–800) assigns any active global `CentralSubject` regardless of `universityId`.
- **Classification:** Frontend-only initialization & labeling defect; backend global Subject persistence and cross-template reuse are intact.
- **Minimum Correction Required:** Default `universityId` to `''` when `defaultUniversityId` is unset, coerce `initialSubject.universityId != null ? String(initialSubject.universityId) : ''` on edit, and rename label to `'University Scope (Optional)'`.

---

## 5. Finding F-04 — Global Platform Curriculum Template

- **Source-Level Trace & Evidence:**
  1. **`university_id = NULL` & `PLATFORM_DEFAULT`:** `CentralCurriculumFormModal.tsx` submits `universityId: values.universityId ? Number(values.universityId) : null` and `platformDefault: Boolean(values.platformDefault)`. `CentralAcademicCatalogService.createCentralCurriculum` (L406–451) persists `universityId = null` and sets `verificationStatus = PLATFORM_DEFAULT` when `platformDefault` is true (or `markAsPlatformDefault` L872–879 can promote an unverified draft).
  2. **Automatic Semester Generation:** `createCentralCurriculum` L439–447 automatically creates `1..durationSemesters` `CentralSemester` rows (`Semester 1` .. `Semester N`).
  3. **Global Subject Selection & Assignment:** `CentralCurriculumBuilderPage.tsx` L68–71 loads active global subjects without `universityId` filtering; `assignCentralSubject` (L746–800) snapshots `officialSubjectCode`/`officialSubjectName` onto `CentralCurriculumSubject` with `ccs.universityId = c.getUniversityId()` (`null`).
  4. **Publication Eligibility:** `CentralAcademicCatalogService.publishCentralCurriculum` (L882–916) allows publication when `verificationStatus` is `PLATFORM_DEFAULT` or `VERIFIED_OFFICIAL` (rejecting only `UNVERIFIED`), without requiring university-specific syllabus verification.
  5. **College Discovery & Adoption:** `CourseAdoptionService.listAdoptableCentralCourses` (L126–205) and `validateEligibleCentralAccess` (L391–435) expose `PUBLISHED` + `PLATFORM_DEFAULT` templates to approved active colleges (with or without `university_central_courses` mappings), and `materializeCentralCurriculum` creates independent college `Course`, `Curriculum`, `Semester`, `ElectiveGroup`, `CurriculumSubject`, and `Subject` snapshot records.
- **Minor UX Edge Case Identified:** In `CentralCurriculumFormModal.tsx` L66–72, `platformDefault` defaults to `true` when `defaultUniversityId` is null; if an admin selects a specific University in `University Scope (Optional)` without unchecking `Mark as Platform Default template`, `CourseAdoptionService.isTemplateVisibleToCollege` (L385–388) still restricts `universityId != null` templates to that university.
- **Unverified Runtime Functionality:** Live manual UI execution of global platform template creation, global Subject assignment, `PLATFORM_DEFAULT` publication, and College adoption on the newly migrated `acadlytic` V15 database (`central_curricula = 0`, `central_subjects = 0`) has not yet been performed.

---

## 6. Cross-Cutting Findings Summary

| Category | Item | Location |
|---|---|---|
| **Confirmed Defects** | Auto-selecting `universities[0]?.id` instead of `''` (Global) | `CentralCourseFormModal.tsx` L97, L124; `CentralSubjectFormModal.tsx` L77, L98 |
| **Confirmed Defects** | Passing raw `null` instead of `''` to `<select>` in Edit mode | `CentralCourseFormModal.tsx` L113; `CentralSubjectFormModal.tsx` L90 |
| **Confirmed Defects** | Setting `cc.setUniversityId(univ.getId())` on optional initial association | `CentralAcademicCatalogService.java` L161 |
| **Obsolete Terminology** | `Owning University *` & `Select University...` labels | `CentralCourseFormModal.tsx` L85, L163; `CentralSubjectFormModal.tsx` L136 |
| **Obsolete Terminology** | Legacy university-ownership copy in descriptions/guidance | `CentralCoursesCatalogPage.tsx` L242; `UniversityDetailPage.tsx` L376–386 |
| **Unverified Runtime** | End-to-end global template creation → `PLATFORM_DEFAULT` publish → College adoption on live V15 `acadlytic` | Live UI / `localhost:3306/acadlytic` |
