# Acadlytic — Academic Catalog Expansion
## Stage 06 Manual Acceptance Correction Report v1.2

**Date:** 2026-12-12  
**Scope:** Consolidated correction and focused verification for Stage 06 manual acceptance findings **ACE-UI-01**, **ACE-UI-02**, and **ACE-UI-03**.  
**Status:** **READY FOR OWNER RETEST** (Automated backend, frontend, TypeScript, and production build checks pass; persistent database preserved untouched; live authenticated API/UI retest pending owner login).

---

## 1. Confirmed Root Causes & Implemented Fixes

### ACE-UI-01 — Central Subject Catalog Filtering
- **Root Cause:**
  1. `SuperAdminCentralCatalogController.listCentralSubjects`, `CentralAcademicCatalogService.listCentralSubjects`, and `CentralSubjectRepository.search` did not accept or filter by `unitType` (`AcademicUnitType`).
  2. `CentralSubjectsCatalogPage.tsx` omitted `unitType` from the `useCentralSubjects` request and instead filtered `subjectsPage?.content` client-side *after* server-side pagination (`page=0, size=10`). Consequently, `Theory` displayed page-0 theory rows while still reporting `740` total elements, and `Lab`/`Practical`/`Project`/`Seminar` showed `0` rows when none appeared on page 0. Tab clicks also did not reset `page` to `0`.
- **Fix Implemented:**
  - Added optional `unitType` (`AcademicUnitType`) predicate (`AND (:unitType IS NULL OR s.defaultUnitType = :unitType)`) to `CentralSubjectRepository.search`, `CentralAcademicCatalogService.listCentralSubjects`, and `SuperAdminCentralCatalogController.listCentralSubjects` so filtering occurs **before** pagination at the database query level.
  - Preserved `(:universityId IS NULL OR s.universityId = :universityId)` so `All Universities` continues to include global Subject records (`university_id IS NULL`).
  - Updated `CentralSubjectListParams` (`frontend/src/types/centralAcademic.ts`) and `centralAcademicService.listCentralSubjects` to pass `unitType`, which is automatically included in `queryKeys.centralAcademic.subjects(params)`.
  - Updated `CentralSubjectsCatalogPage.tsx` to pass `unitType: unitTypeFilter || undefined` to `useCentralSubjects`, remove client-side post-pagination filtering, reset `page` to `0` on tab selection, and keep the top KPI cards (`Total`, `Active`, `Inactive`, `Universities`) reflecting overall/university totals while the pagination footer reflects filtered `totalElements`.

### ACE-UI-02 — Course Detail University Display
- **Root Cause:**
  - In `CentralCourseDetailPage.tsx`, Course header metadata evaluated `{university ? university.name : \`University #${course.universityId}\`}`. Because all 52 Global Courses have `universityId = null` (omitted/null in JSON) in V15+, `university` resolved to `null` and rendered `University #undefined`.
  - Additionally, `CentralAcademicCatalogService.listCentralCourses` and `getCentralCourse` returned `universityMapped = false` and `mappedUniversityName = null` instead of resolving active `university_central_courses` associations.
- **Fix Implemented:**
  - Added batch association resolution (`resolveMappedUniversities`) in `CentralAcademicCatalogService` using `UniversityCentralCourseRepository.findAllByCentralCourseIdInOrderByIdAsc` and `UniversityRepository.findAllById` to populate `universityMapped` and `mappedUniversityName` on `CentralCourseResponse` without assigning `university_id` on `CentralCourse`.
  - Updated `CentralCourseDetailPage.tsx` to distinguish `Catalog Scope: Global` vs `Associated Universities: <names | None>`, distinguish per-curriculum `Scope` (`Global` vs University name) in the Curriculum Versions table, and display `Ready for Adoption` / `Draft Pending` / `No Curriculum` accurately in `Course Overview`.
  - Updated `CentralCoursesCatalogPage.tsx` to show `Global` with `Associated: <names>` subtext when mapped.

### ACE-UI-03 — Reference Curriculum Assignment Labels
- **Root Cause:**
  - `CentralCurriculumBuilderPage.tsx` rendered `Mandatory Official` (emerald) unconditionally whenever `item.isMandatoryOfficial` was `true`, even when the parent `CentralCurriculum` had `verificationStatus` = `UNVERIFIED` or `PLATFORM_DEFAULT`.
- **Fix Implemented:**
  - Preserved `isMandatoryOfficial` backend semantics, provenance, and College-local customization safeguards untouched.
  - Updated `CentralCurriculumBuilderPage.tsx` so `isMandatoryOfficial` renders:
    - `Mandatory Official` (emerald) when `curriculum.verificationStatus === 'VERIFIED_OFFICIAL'`
    - `Mandatory Reference` (sky/blue) when `curriculum.verificationStatus === 'PLATFORM_DEFAULT'`
    - `Mandatory Core (Unverified Draft)` (amber) when `curriculum.verificationStatus === 'UNVERIFIED'`
  - Updated the Add/Edit Assignment modal checkbox label similarly to distinguish verified official requirements from reference-template requirements.

---

## 2. Modified & Created Files

- **Modified (Backend):**
  - `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRepository.java`
  - `backend/src/main/java/com/acadlytic/modules/academic/repository/UniversityCentralCourseRepository.java`
  - `backend/src/main/java/com/acadlytic/modules/academic/controller/SuperAdminCentralCatalogController.java`
  - `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
- **Modified (Frontend):**
  - `frontend/src/types/centralAcademic.ts`
  - `frontend/src/services/centralAcademicService.ts`
  - `frontend/src/pages/admin/academic/CentralSubjectsCatalogPage.tsx`
  - `frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx`
  - `frontend/src/pages/admin/academic/CentralCoursesCatalogPage.tsx`
  - `frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`
- **Created (Tests & Report):**
  - `backend/src/test/java/com/acadlytic/modules/academic/AceStage06UiCorrectionsIntegrationTest.java`
  - `frontend/src/test/ace-stage06-ui-corrections.test.tsx`
  - `docs/academic-catalog-expansion/Acadlytic_Academic_Catalog_Expansion_Stage_06_Manual_Acceptance_Correction_Report_v1.2.md`

---

## 3. Focused Verification Results

| Check | Command | Result |
|---|---|---|
| Backend Integration (`ACE-UI-01..02`) | `mvn -f backend/pom.xml test "-Dtest=AceStage06UiCorrectionsIntegrationTest"` | **PASS** (`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0`, MySQL 8.4.0 Testcontainers, Flyway V17) |
| Frontend Tests (`ACE-UI-01..03`) | `npx vitest run src/test/ace-stage06-ui-corrections.test.tsx` | **PASS** (`1` file, `3/3` tests passed) |
| Frontend TypeScript Check | `npx tsc -b` | **PASS** (exit code `0`) |
| Frontend Production Build | `npm run build` (`tsc && vite build`) | **PASS** (exit code `0`) |

---

## 4. Persistent Database Preservation & Subject Unit-Type Counts

Verified via read-only MySQL query on `127.0.0.1:3306/acadlytic` after all code edits and test runs:

### Catalog Preservation
- `universities`: **1**
- `central_courses`: **52**
- `university_central_courses`: **52**
- `central_subjects`: **740**
- `central_curricula`: **14** (**14** `DRAFT` and `UNVERIFIED`, **0** published)
- `central_semesters`: **72**
- `central_elective_groups`: **94**
- `central_curriculum_subjects`: **634**

### Central Subject Counts & Expected Pagination (Page Size = 10)

| Unit Type Tab | Verified DB Count | Expected Pages (size 10) |
|---|---:|---:|
| All Units | 740 | 74 |
| THEORY | 631 | 64 |
| LAB | 79 | 8 |
| PRACTICAL | 10 | 1 |
| PROJECT | 16 | 2 |
| SEMINAR | 4 | 1 |

---

## 5. Remaining Limitations & Owner Retest Checklist

- **Live Authenticated API/UI Limitation:** `.env` has an empty `SUPER_ADMIN_PASSWORD`, so authenticated live browser/API checks could not be executed automatically.
- **Owner Retest Checklist:**
  1. Open `/admin/central-catalog/subjects` and switch across all 6 tabs (`All Units`, `Theory`, `Lab`, `Practical`, `Project`, `Seminar`); verify counts (`740`, `631`, `79`, `10`, `16`, `4`), page counts (`74`, `64`, `8`, `1`, `2`, `1` at 10/page), combined search/status/university filtering, and `Reset`.
  2. Open `/admin/central-catalog/courses/:id` for `BA-EPP` and `BCA-REG`; verify `Catalog Scope: Global`, `Associated Universities: Osmania University` (no `University #undefined`), and `No Curriculum` readiness badge.
  3. Open `/admin/central-catalog/curricula/:id` for the imported `M.Sc. Computer Science` `DRAFT` / `UNVERIFIED` template; verify core Subject and Lab assignments display `Mandatory Core (Unverified Draft)` rather than `Mandatory Official`.
