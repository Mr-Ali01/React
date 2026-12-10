# Acadlytic — Phase 05 Global Academic Catalog & Independent College Management Refinement Implementation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Plan Reference:** `docs/05-phase/Acadlytic_Phase_05_Global_Academic_Catalog_and_Independent_College_Management_Plan_v1.1.md`  
**Decisions & Guardrails:** `BD-59-01` through `BD-59-05`, `IG-59-01` through `IG-59-12`

---

## 1. Completed Implementation Stages

### Stage A — Schema & Domain (V15)
- Created forward-only Flyway migration `V15__global_academic_catalog_and_flexible_college_crud.sql` with fail-closed `acadlytic_v15_preflight()` validation before destructive DDL.
- Added `university_central_courses` M:N association table (`source_course_code`, `status`, `default_central_curriculum_id`, `version`) and backfilled existing university-course links while preserving `central_courses.status` (`ACTIVE`/`INACTIVE`, `IG-59-07`).
- Globalized `central_courses` (`university_id` nullable and nulled on migrated rows, `OU-` prefix stripped to canonical global codes with `uq_cc_global_code`) and `central_subjects` (`university_id` nullable and nulled on migrated rows, `uq_csubj_global_code_ctx`).
- Updated `central_curricula` (`university_id` nullable, `cloned_from_central_curriculum_id`, `PLATFORM_DEFAULT` verification status, `university_scope_key` generated column + `uq_ccurr_course_scope_version` allowing multiple universities to maintain independent versions for the same global course) and replaced composite university-scoped FKs on `central_semesters`, `central_elective_groups`, and `central_curriculum_subjects` with curriculum-scoped FKs.
- Kept `backend/src/main/resources/application.yml` at `FLYWAY_TARGET:14` and set `flyway.target: 15` only in `backend/src/test/resources/application-test.yml`.
- Updated JPA entities and repositories (`CentralCourse`, `CentralSubject`, `CentralCurriculum`, `CentralSemester`, `CentralElectiveGroup`, `CentralCurriculumSubject`, `CentralTemplateVerificationStatus`, `UniversityCentralCourse`, `UniversityCentralCourseRepository`).

### Stage B — Super Admin Catalog, Lifecycle, Readiness & Importer
- Updated `CentralAcademicCatalogService` and `SuperAdminCentralCatalogController` to support:
  - Global Course and Subject creation with optional `universityId`, plus `getCentralCourse(id)`.
  - M:N University–Course association CRUD (`listUniversityCourses`, `associateUniversityCourse`, `updateUniversityCourseAssociation`, `removeUniversityCourseAssociation` with default curriculum validation).
  - Auto-creation of `1..durationSemesters` `CentralSemester` rows on `createCentralCurriculum`.
  - Full draft/template editing and lifecycle operations: `updateCentralCurriculum`, `deleteDraftCentralCurriculum`, `cloneCentralCurriculum` (cloning semesters, elective groups, and subject assignments), `updateCentralSemester`, `deleteCentralSemester`, `updateCentralElectiveGroup`, `deleteCentralElectiveGroup`, `updateCentralAssignment`, `removeCentralAssignment`, `markAsPlatformDefault`, and `publishCentralCurriculum` (supporting `VERIFIED_OFFICIAL` or `PLATFORM_DEFAULT`).
  - Backend-authoritative `evaluateReadiness` matching `ElectiveFeasibilityValidator`.
  - Retirement of `POST /api/v1/super-admin/central-catalog/colleges/{collegeId}/curricula/{curriculumId}/deviations` (`410 GONE`, `DEVIATION_AUTHORIZATION_RETIRED`, `BD-59-02`).
- Updated `GenericAcademicDatasetImporter` to require `V1-V15` (`Flyway=15`), resolve/create global `CentralCourse` and `CentralSubject` records (`universityId = null`), create `UniversityCentralCourse` associations with `sourceCourseCode`, and scope `CentralCurriculum` lookups by `university_id`.

### Stage C — Independent College Academic Management
- Added `CurriculumUsageCheckPort` and `DefaultCurriculumUsageCheckService` (Phase 05 operational-usage boundary returning `false`).
- Updated `CourseAdoptionService` (`BD-59-05`) so `listAdoptableCentralCourses` returns university-mapped courses and global `PLATFORM_DEFAULT` fallback eligibility while keeping university-specific templates isolated to their affiliated university; preserved local `Subject` independence in `resolveOrCreateCollegeSubject` (`IG-59-04`).
- Updated `AcademicCurriculumService`, `AcademicCurriculumController`, `AcademicCurriculumConfigService`, `AcademicSemesterService`, `AcademicSubjectService`, and `AcademicSummaryService` (`BD-59-02`, `BD-59-03`) to:
  - Retire `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_VALUE_LOCKED`, and `CENTRAL_SUBJECT_CODE_LOCKED` restrictions.
  - Preserve college-configured credits and marks on `cloneCurriculum`.
  - Expose `POST /api/v1/academic/curricula/{curriculumId}/reopen` (`reopenToDraft`) for unused `PUBLISHED` curricula.
  - Allow `manualSubjectCreationAllowed` once an active/adopted course exists without blocking on `universityReconciled`.

### Stage D — Registration & Frontend Integration
- Updated central academic types, services, hooks, and labels (`centralAcademic.ts`, `centralAcademicService.ts`, `useCentralAcademic.ts`, `academicService.ts`, `useAcademic.ts`, `centralAcademicLabels.ts`).
- Updated Super Admin UI:
  - `CentralCourseFormModal`, `CentralSubjectFormModal`, `CentralCoursesCatalogPage`, `CentralSubjectsCatalogPage`: optional `universityId`, global catalog creation enabled without requiring pre-existing universities.
  - `CentralCurriculumFormModal`, `CentralCourseDetailPage`, `CentralCurriculumBuilderPage`: `PLATFORM_DEFAULT` creation/marking, `Clone`, `Delete Draft`, backend-authoritative `readiness` issues display, and edit/delete for elective groups and subject assignments.
  - `UniversityDetailPage`: M:N associated global courses management panel.
  - `AcademicDeviationsPage`: `BD-59-02` retirement notice and disabled grant submission form.
- Updated College UI:
  - `AdoptCourseModal`: `University-Mapped` badge and `Platform Default` vs `Verified Official` template badge.
  - `CourseDetailPage`: enabled `Create Curriculum Version` on both adopted and legacy courses.
  - `CurriculumBuilderPage`: removed routine official-value lock/deviation alerts and `Mandatory Official` remove locks; added `Reopen as Draft` action on `PUBLISHED` curricula.
- Updated Registration & Review UI:
  - `RegistrationForm`: integrated searchable `UniversityCombobox` (`role="combobox"`) displaying active universities on focus, live filtering, and `Other University (Not Listed)` fallback with searched-text prefill into `Affiliated University Name`.
  - `CollegeReviewDetailPage`: embedded `CollegeUniversityReconciliationCard` for inline affiliation reconciliation during review.

---

## 2. Actual Modified and Created Files

### Backend — Modified
- `backend/src/main/java/com/acadlytic/modules/academic/controller/AcademicCurriculumController.java`
- `backend/src/main/java/com/acadlytic/modules/academic/controller/SuperAdminCentralCatalogController.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CentralCourseResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CentralCurriculumDetailResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CreateCentralCourseRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CreateCentralCurriculumRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CreateCentralSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralCourse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralCurriculum.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralCurriculumSubject.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralElectiveGroup.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralSemester.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralSubject.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralTemplateVerificationStatus.java`
- `backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralCourseRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralCurriculumRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralCurriculumSubjectRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralElectiveGroupRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSemesterRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CurriculumRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumConfigService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicSemesterService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicSubjectService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicSummaryService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CourseAdoptionService.java`
- `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java`
- `backend/src/test/java/com/acadlytic/modules/academic/CentralAcademicAndAdoptionIntegrationTest.java`
- `backend/src/test/java/com/acadlytic/modules/academic/CollegeReadContractRemediationTest.java`
- `backend/src/test/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporterIT.java`
- `backend/src/test/resources/application-test.yml`

### Backend — Created
- `backend/src/main/java/com/acadlytic/modules/academic/dto/AssociateUniversityCourseRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CentralCurriculumReadinessResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CloneCentralCurriculumRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UniversityCentralCourseResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateCentralCurriculumRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateCentralCurriculumSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateCentralElectiveGroupRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateCentralSemesterRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateUniversityCourseAssociationRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/UniversityCentralCourse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/UniversityCentralCourseRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CurriculumUsageCheckPort.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/DefaultCurriculumUsageCheckService.java`
- `backend/src/main/resources/db/migration/V15__global_academic_catalog_and_flexible_college_crud.sql`
- `backend/src/test/java/com/acadlytic/modules/academic/V15GlobalAcademicCatalogMigrationTest.java`

### Frontend — Modified
- `frontend/src/components/academic/AdoptCourseModal.tsx`
- `frontend/src/components/central-academic/CentralCourseFormModal.tsx`
- `frontend/src/components/central-academic/CentralCurriculumFormModal.tsx`
- `frontend/src/components/central-academic/CentralSubjectFormModal.tsx`
- `frontend/src/components/central-academic/centralAcademicLabels.ts`
- `frontend/src/components/registration/RegistrationForm.tsx`
- `frontend/src/hooks/useAcademic.ts`
- `frontend/src/hooks/useCentralAcademic.ts`
- `frontend/src/pages/academic/CourseDetailPage.tsx`
- `frontend/src/pages/academic/CurriculumBuilderPage.tsx`
- `frontend/src/pages/admin/CollegeReviewDetailPage.tsx`
- `frontend/src/pages/admin/academic/AcademicDeviationsPage.tsx`
- `frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx`
- `frontend/src/pages/admin/academic/CentralCoursesCatalogPage.tsx`
- `frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`
- `frontend/src/pages/admin/academic/CentralSubjectsCatalogPage.tsx`
- `frontend/src/pages/admin/academic/UniversityDetailPage.tsx`
- `frontend/src/services/academicService.ts`
- `frontend/src/services/centralAcademicService.ts`
- `frontend/src/test/central-academic-group-a.test.tsx`
- `frontend/src/test/central-academic-group-b.test.tsx`
- `frontend/src/test/central-academic-group-c.test.tsx`
- `frontend/src/test/register-college.test.tsx`
- `frontend/src/types/centralAcademic.ts`

---

## 3. Compilation, Build, and Previously Executed Test Results

### Compilation & Production Build (Verified After Final Edits)
- **Backend compilation (`mvn -f backend/pom.xml test-compile`):** **PASS** (0 errors across main and test sources).
- **Frontend TypeScript (`cd frontend && npx tsc -b`):** **PASS** (0 errors).
- **Frontend production build (`cd frontend && npm run build`):** **PASS** (`tsc && vite build`, built in 29.03s).

### Frontend Focused Vitest Results (Executed After Final Frontend Edits)
- Command: `npx vitest run src/test/central-academic-group-a.test.tsx src/test/central-academic-group-b.test.tsx src/test/central-academic-group-c.test.tsx src/test/register-college.test.tsx src/test/curriculum-builder.test.tsx --reporter=basic`
- Result: **5/5 test files PASS, 51/51 tests PASS**.

### Previously Completed Backend Test Results (Testcontainers MySQL 8.0.36)
- **`V15GlobalAcademicCatalogMigrationTest`:** **1/1 PASS** — verified V14 → V15 Flyway upgrade, `ACTIVE`/`INACTIVE` course status preservation, `OU-` prefix stripping into canonical global codes, `university_central_courses` backfill with `source_course_code`, and Hibernate `hbm2ddl.auto=validate` pass on MySQL 8.0.36.
- **`GenericAcademicDatasetImporterTest`:** **5 run, 0 failures, 0 errors, 1 skipped** (Windows symbolic-link assumption).
- **`CollegeReadContractRemediationTest`, `CentralAcademicAndAdoptionIntegrationTest`, `GenericAcademicDatasetImporterIT`:**
  - In the preceding run (`task-5430`), `V15GlobalAcademicCatalogMigrationTest` and `GenericAcademicDatasetImporterTest` passed, `CollegeReadContractRemediationTest` had 1 test-stub error (`existsByUniversityIdAndCentralCourseIdAndStatus` on mock, subsequently fixed), `CentralAcademicAndAdoptionIntegrationTest` had 1 test-script error (`t2Draft` auto-created semester collision, subsequently fixed), and `GenericAcademicDatasetImporterIT` had 1 test-script `IndexOutOfBounds` (`findAllByUniversityId` on globalized course, subsequently fixed).
  - The post-fix re-run (`task-5439`) was canceled per project-owner directive; all 3 test files compile cleanly (`mvn test-compile` PASS), and final execution of those 3 updated suites remains pending.

---

## 4. Pending Verification & Limitations

1. **Pending Backend Test Execution:** Re-execution of `CollegeReadContractRemediationTest`, `CentralAcademicAndAdoptionIntegrationTest`, and `GenericAcademicDatasetImporterIT` after the final 3 test-file fixes was canceled at owner request and remains pending.
2. **Shared Database & Manual Acceptance:** Shared database (`acadlytic`) remains untouched at V14 (`spring.flyway.target: 14`). Shared V15 cutover, dataset import, and end-to-end UI workflow acceptance remain pending owner review.
3. **Background Task Check:** Confirmed zero Maven, Vitest, or Testcontainers task-owned background processes remain running.
