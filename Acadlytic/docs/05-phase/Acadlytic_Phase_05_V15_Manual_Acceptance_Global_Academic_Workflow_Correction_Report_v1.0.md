# Acadlytic — Phase 05 V15 Manual Acceptance
## Global Academic Workflow Correction Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Predecessor:** `Acadlytic_Phase_05_V15_Manual_Acceptance_Global_Academic_Workflow_Investigation_Report_v1.0.md`

---

## 1. F-01 through F-04 Corrections

### F-01 — Global Course Creation
- **Frontend (`CentralCourseFormModal.tsx`):**
  - Replaced `'Select University...'` with `'Global Course (No specific university)'`.
  - Removed automatic first-University selection (`defaultUniversityId ?? (universities[0]?.id || 0)` → `defaultUniversityId ?? ''`).
  - Replaced `label="Owning University *"` with `label="Initial University Association (Optional)"` in create mode and updated modal description copy.
- **Backend (`CentralAcademicCatalogService.createCentralCourse`):**
  - Persists `cc.setUniversityId(null)` unconditionally so newly created `central_courses` rows are always globally owned master records; when an optional `universityId` is provided, creates only the `UniversityCentralCourse` association row.

### F-02 — Global Course Editing
- **Frontend (`CentralCourseFormModal.tsx`):**
  - Fixed edit-mode initialization (`universityId: initialCourse.universityId ?? ''`) so migrated global courses (`universityId = null`, e.g., `BA-EPP`) display `Global Course (No specific university)` instead of falling back to `Osmania University (OU)`.
  - Replaced `Owning University *` with `Course Ownership Scope` in edit mode and updated modal/catalog guidance (`CentralCoursesCatalogPage.tsx`) to reflect global Course ownership and separate University–Course association management.

### F-03 — Global Subject and Lab Creation
- **Frontend (`CentralSubjectFormModal.tsx`):**
  - Removed automatic first-University selection (`defaultUniversityId ?? (universities[0]?.id || 0)` → `defaultUniversityId ?? ''`) so creation defaults to `'Global Subject (No specific university)'`.
  - Fixed edit-mode initialization (`universityId: initialSubject.universityId ?? ''`).
  - Replaced `label="Owning University *"` with `label="University Scope (Optional)"`.
- **Backend (`CentralAcademicCatalogService.createCentralSubject`):**
  - Persists `cs.setUniversityId(null)` so newly created `central_subjects` records remain globally owned and reusable across courses and universities.

### F-04 — Global Platform Curriculum Template Scope/Provenance Contract
- **Frontend (`CentralCurriculumFormModal.tsx`):**
  - Added `watch('universityId')` + `useEffect`: selecting a specific University automatically unchecks and disables `Mark as Platform Default template` (`(global templates only)`).
- **Backend (`CentralAcademicCatalogService.java`):**
  - Enforced backend scope/provenance invariants across `createCentralCurriculum`, `updateCentralCurriculum`, `cloneCentralCurriculum`, `verifyCentralCurriculum`, and `markAsPlatformDefault`:
    - `PLATFORM_DEFAULT` templates must have `universityId == null` (`400 VALIDATION_ERROR` otherwise).
    - `markAsPlatformDefault` is rejected if `universityId != null`.
    - `verifyCentralCurriculum` (`VERIFIED_OFFICIAL`) is rejected if `universityId == null` (global platform defaults cannot be represented as official University-certified syllabi).

---

## 2. Exact Modified Files

- `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
- `frontend/src/components/central-academic/CentralCourseFormModal.tsx`
- `frontend/src/components/central-academic/CentralSubjectFormModal.tsx`
- `frontend/src/components/central-academic/CentralCurriculumFormModal.tsx`
- `frontend/src/pages/admin/academic/CentralCoursesCatalogPage.tsx`

---

## 3. Final Functional Behaviour

- **Add Central Course / Subject / Lab:** Defaults to `Global Course` / `Global Subject` (`universityId = null`), never auto-selecting the first University; optional initial association on Course creation creates only a `university_central_courses` row while keeping `central_courses.university_id = NULL`.
- **Edit Migrated Global Course (e.g. `BA-EPP`):** Displays `Global Course (No specific university)` in the locked `Course Ownership Scope` field; preserves all protected identity fields and optimistic locking.
- **New Central Curriculum Version:** `Global / Platform Template` allows `Mark as Platform Default template` (`universityId = NULL`, `PLATFORM_DEFAULT`); selecting a specific University disables `platformDefault` and requires `VERIFIED_OFFICIAL` provenance.

---

## 4. Compilation & Build Results (After Final Edits)

- **Backend (`mvn -f backend/pom.xml test-compile`):** **PASS** (`BUILD SUCCESS`, 0 errors).
- **Frontend (`npx tsc -b && npm run build`):** **PASS** (`0` TypeScript errors; Vite production bundle built in `13.27s`).

---

## 5. Remaining Limitations & Existing Tests Requiring Later Adjustment

- **Existing Test Adjustment Note:** In `CentralAcademicAndAdoptionIntegrationTest.java`, `globalCourseReusePlatformDefaultDiscoveryAndReopenWorkflow` and `createAndPublishCentralTemplate` already pass `universityId = null` for `PLATFORM_DEFAULT` and `universityId = univ.id()` for `VERIFIED_OFFICIAL`. Any existing frontend test in `central-academic-group-a.test.tsx` that asserts the old `'Owning University *'` label (if any) should be updated when frontend tests are next run.
- **Live Backend Restart Needed for Manual Acceptance:** If the running backend on port `8080` was started prior to these Java changes, restart it so the updated `CentralAcademicCatalogService` bytecode is active during manual acceptance.

---

## 6. Original Database Preservation Confirmation

Read-only verification against `localhost:3306/acadlytic` after all code edits confirmed:
- `central_courses`: `52` rows, **`52/52` with `university_id IS NULL`** (Course `14` `BA-EPP` intact at `version = 0`).
- `university_central_courses`: `52` rows intact.
- Runtime Flyway target remains `15` (`FLYWAY_TARGET:15`), `V1–V15` migrations untouched, `acadlytic_manual_verify` untouched.

---

## 7. Pending Manual Acceptance Workflows

1. Create a Global Course on `/admin/central-catalog/courses` (confirm `Global Course (No specific university)` default and `Global` display).
2. Edit `BA-EPP` (confirm `Course Ownership Scope` displays `Global Course (No specific university)`).
3. Create a Global Subject and Global Lab (confirm `Global Subject (No specific university)` default).
4. Create a Global `PLATFORM_DEFAULT` Curriculum template, verify automatic Semester generation, assign global Subjects/Labs, publish, and test College discovery & adoption.
