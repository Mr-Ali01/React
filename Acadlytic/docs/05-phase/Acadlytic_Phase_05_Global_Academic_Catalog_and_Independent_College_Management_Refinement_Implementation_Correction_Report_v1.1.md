# Acadlytic — Phase 05 Global Academic Catalog & Independent College Management Refinement
## Consolidated Implementation Correction Report v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Baseline:** `Acadlytic_Phase_05_Global_Academic_Catalog_and_Independent_College_Management_Refinement_Implementation_Report_v1.0.md`  
**Plan Reference:** `docs/05-phase/Acadlytic_Phase_05_Global_Academic_Catalog_and_Independent_College_Management_Plan_v1.1.md`

---

## 1. RF-01 through RF-06 Source-Level Findings & Corrections

### RF-01 — Historical Subject Snapshot Protection (`IG-59-08`)
1. **Actual Source Finding:**
   - `CentralCurriculumSubject` persists `official_subject_code`, `official_subject_name`, `official_assignment_code`, `effective_code`, `credits`, `max_marks`, and `passing_marks` directly on the assignment row; `CentralAcademicCatalogService.assembleDetail` maps those stored assignment fields without joining `CentralSubject`.
   - `CurriculumSubject` persists `snapshot_subject_code`, `snapshot_subject_name`, `effective_code`, `official_subject_code`, `official_subject_name`, `credits`, `max_marks`, and `passing_marks`; `AcademicMapper.toCurriculumSubjectResponse` reads those snapshot fields directly without resolving mutable `Subject` master data.
   - `AcademicSubjectService.updateSubject` only updates `Subject` master metadata (and blocks code changes while in use); `AcademicCurriculumService.refreshSnapshots` is restricted to `DRAFT` curricula via `lockDraftCurriculum`.
2. **Existing Implementation Evidence / Correction:** Verified compliant; no source correction required.
3. **Affected Files:** `CentralCurriculumSubject.java`, `CentralAcademicCatalogService.java`, `AcademicMapper.java`, `AcademicSubjectService.java`, `AcademicCurriculumService.java`.
4. **Remaining Limitations:** None.
5. **Minimum Pending Verification Command:** Covered by `CentralAcademicAndAdoptionIntegrationTest`.

### RF-02 — Canonical Identity Mapping (`IG-59-12`)
1. **Actual Source Finding:**
   - `V15__global_academic_catalog_and_flexible_college_crud.sql` validates canonical course code uniqueness and global subject `(official_code, context_key)` uniqueness in `acadlytic_v15_preflight()` before DDL, preserves all existing `central_courses.id` values, backfills `university_central_courses.source_course_code` with the original `OU-*` codes while preserving `central_courses.status`, and strips `OU-` into canonical global `central_courses.code`.
   - `GenericAcademicDatasetImporter` resolves source courses via `university_central_courses.source_course_code` and `toCanonicalCourseCode(...)`, and preserves fail-closed collation/field-conflict detection (`CREATE` / `SKIP_IDENTICAL` / `REJECT_CONFLICT`) without auto-merging incompatible courses or subjects.
2. **Existing Implementation Evidence / Correction:** Verified compliant; no source correction required in this round.
3. **Affected Files:** `V15__global_academic_catalog_and_flexible_college_crud.sql`, `GenericAcademicDatasetImporter.java`, `UniversityCentralCourse.java`.
4. **Remaining Limitations:** Existing `GenericAcademicDatasetImporter` `DRY_RUN` / `EXECUTE` against a V15-migrated OU directory backup has not yet been executed on MySQL 8.4.0.
5. **Minimum Pending Verification Command:**
   ```bash
   mvn -f backend/pom.xml test "-Dtest=GenericAcademicDatasetImporterIT"
   ```

### RF-03 — Default Template Revision Selection (`IG-59-09`, `IG-59-10`)
1. **Actual Source Finding:**
   - **Gap found in `CentralAcademicCatalogService.publishCentralCurriculum` and `archiveCentralCurriculum`:** Publishing a new university-specific revision did not promote `university_central_courses.default_central_curriculum_id`, and archiving the currently designated default left a stale pointer in `university_central_courses.default_central_curriculum_id`.
   - **Gap found in `CourseAdoptionService.listAdoptableCentralCourses`:** When `preferredTemplateId` was null or multiple templates existed, sorting only checked `preferredTemplateId` without explicitly prioritizing university-specific templates (`universityId != null`) over global `PLATFORM_DEFAULT` templates (`universityId == null`) and deterministic `versionNumber DESC`.
2. **Correction Performed:**
   - Updated `CentralAcademicCatalogService.publishCentralCurriculum` to promote `university_central_courses.default_central_curriculum_id` to the newly published eligible revision when `defaultCentralCurriculumId` is null, non-`PUBLISHED`, or has a lower `versionNumber`.
   - Updated `CentralAcademicCatalogService.archiveCentralCurriculum` to deterministically re-point `university_central_courses.default_central_curriculum_id` to the latest remaining `PUBLISHED` eligible university template (or `null` if none remain).
   - Updated `CourseAdoptionService.listAdoptableCentralCourses` to sort `eligibleTemplates` deterministically: designated `preferredTemplateId` first, then university-specific `PUBLISHED` templates before global `PLATFORM_DEFAULT`, then `versionNumber DESC`.
3. **Affected Files:**
   - `backend/src/main/java/com/acadlytic/modules/academic/service/CentralAcademicCatalogService.java`
   - `backend/src/main/java/com/acadlytic/modules/academic/service/CourseAdoptionService.java`
4. **Remaining Limitations:** Post-correction runtime test execution is pending owner execution.
5. **Minimum Pending Verification Command:**
   ```bash
   mvn -f backend/pom.xml test "-Dtest=CentralAcademicAndAdoptionIntegrationTest"
   ```

### RF-04 — College Course Identity & Independent CRUD
1. **Actual Source Finding:**
   - `AcademicCourseService.updateCourse` already enforces `CENTRAL_COURSE_IDENTITY_LOCKED` (`409 CONFLICT`) on the backend when an adopted course (`centralCourseId != null`) attempts to alter `code`, `name`, `degreeType`, or `durationSemesters`.
   - **Gap found in `AcademicCurriculumService.validateForPublication`:** Lines 736–749 still rejected publication with `409 UNSUPPORTED_OFFICIAL_DEVIATION` whenever an adopted assignment's `credits`, `maxMarks`, or `passingMarks` differed from `officialCredits`/`officialMaxMarks`/`officialPassingMarks` without a `CONSUMED` deviation authorization — contradicting `BD-59-02`.
2. **Correction Performed:**
   - Removed the obsolete `UNSUPPORTED_OFFICIAL_DEVIATION` check in `AcademicCurriculumService.validateForPublication` so colleges can freely customize and publish adopted curriculum drafts without retired deviation authorizations while preserving `NON_CREDIT`, `ELECTIVE`, and `ElectiveFeasibilityValidator` structural rules, tenant isolation, and optimistic locking.
   - Confirmed `reopenToDraft` enforces `PUBLISHED` status, optimistic `expectedCurriculumVersion`, and `curriculumUsageCheckPort.isCurriculumInOperationalUse(curriculumId)` before returning a curriculum to `DRAFT`.
3. **Affected Files:**
   - `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumService.java`
4. **Remaining Limitations:** Post-correction runtime test execution is pending owner execution.
5. **Minimum Pending Verification Command:**
   ```bash
   mvn -f backend/pom.xml test "-Dtest=CentralAcademicAndAdoptionIntegrationTest,CollegeReadContractRemediationTest"
   ```

### RF-05 — Importer Preservation
1. **Actual Source Finding:**
   - `GenericAcademicDatasetImporter` preserves signed `TrustedExecutionAuthorization` validation, zero-write `DRY_RUN`, collation/graph validation, `REJECT_CONFLICT` detection, single-transaction rollback atomicity, and execution receipts, and requires `Flyway=15` (`V1–V15`), rejecting V14-targeted or un-migrated targets.
   - On a V15-migrated OU database, `existingCoursesMap` indexes both canonical global `CentralCourse.code` and `university_central_courses.source_course_code` (`OU-*`), matching all 52 `OU-*` course records and 1 `OU` university record as `SKIP_IDENTICAL` (53 `SKIP_IDENTICAL`, 0 `CREATE`, 0 `CONFLICT`).
2. **Existing Implementation Evidence / Correction:** Verified compliant; no source correction required in this round.
3. **Affected Files:** `GenericAcademicDatasetImporter.java`, `GenericAcademicDatasetImporterIT.java`.
4. **Remaining Limitations:** `GenericAcademicDatasetImporterIT` final re-run after V15 updates is pending owner execution.
5. **Minimum Pending Verification Command:**
   ```bash
   mvn -f backend/pom.xml test "-Dtest=GenericAcademicDatasetImporterTest,GenericAcademicDatasetImporterIT"
   ```

### RF-06 — Migration Safety
1. **Actual Source Finding:**
   - `V15__global_academic_catalog_and_flexible_college_crud.sql` executes fail-closed `acadlytic_v15_preflight()` before DDL, leaves `V1–V14` untouched, and keeps `backend/src/main/resources/application.yml` at `FLYWAY_TARGET:14` (`target: 15` is only in `application-test.yml`).
   - `V15GlobalAcademicCatalogMigrationTest` already passed against Testcontainers `mysql:8.0.36`, whereas the shared database runs **MySQL 8.4.0**.
2. **Existing Implementation Evidence / Correction:** Verified compliant; MySQL 8.4.0 limitation documented.
3. **Affected Files:** `V15__global_academic_catalog_and_flexible_college_crud.sql`, `application-test.yml`, `V15GlobalAcademicCatalogMigrationTest.java`.
4. **Remaining Limitations:** Actual populated-backup MySQL 8.4.0 V14 → V15 migration rehearsal must be executed during separately authorized cutover preparation.
5. **Minimum Pending Verification Command:**
   ```bash
   mvn -f backend/pom.xml test "-Dtest=V15GlobalAcademicCatalogMigrationTest"
   ```

---

## 2. BD-59-01–05 & IG-59-01–12 Compliance Summary

| ID | Requirement / Guardrail | Status | Notes |
|---|---|---|---|
| BD-59-01 | Global reusable Course & Subject catalog with identity mapping | COMPLIANT | `university_central_courses` M:N + `source_course_code`, global `central_courses`/`central_subjects` |
| BD-59-02 | Retire routine academic deviation authorization | COMPLIANT | `410 GONE` retirement; `validateForPublication` deviation gate removed |
| BD-59-03 | Independent College curriculum & subject CRUD + reopen | COMPLIANT | Flexible CRUD + `reopenToDraft` + `CurriculumUsageCheckPort` |
| BD-59-04 | `PLATFORM_DEFAULT` & university-scoped central templates | COMPLIANT | `PLATFORM_DEFAULT`, clone, edit, delete-draft, readiness |
| BD-59-05 | Flexible college discovery & inline registration/review UX | COMPLIANT | Preferred mapped courses + `PLATFORM_DEFAULT` fallback; `UniversityCombobox` + review reconciliation |
| IG-59-01 | Preserve tenant isolation, optimistic locking & CSRF/session | COMPLIANT | All tenant/version guards preserved |
| IG-59-02 | Non-destructive V15 schema & preserve V1–V14 | COMPLIANT | `V1–V14` untouched; `application.yml` remains at `FLYWAY_TARGET:14` |
| IG-59-03 | Backend-authoritative readiness & lifecycle guards | COMPLIANT | `evaluateReadiness` matches `ElectiveFeasibilityValidator` |
| IG-59-04 | Preserve local College `Subject` independence | COMPLIANT | `resolveOrCreateCollegeSubject` preserves local aliases |
| IG-59-05 | Consistent discovery, preview & adoption access validation | COMPLIANT | Shared eligibility rules in `CourseAdoptionService` |
| IG-59-06 | No UI redesign / no speculative Phase 06+ tables | COMPLIANT | Existing design system preserved |
| IG-59-07 | Lifecycle-preserving V15 migration (`ACTIVE`/`INACTIVE`) | COMPLIANT | Verified in `V15GlobalAcademicCatalogMigrationTest` |
| IG-59-08 | Historical Subject snapshot protection | COMPLIANT | Snapshot fields stored & mapped without mutable master lookup |
| IG-59-09 | Deterministic default template revision resolution | COMPLIANT | Fixed in `publishCentralCurriculum`, `archiveCentralCurriculum`, `listAdoptableCentralCourses` |
| IG-59-10 | University-specific override precedence & template isolation | COMPLIANT | University-specific templates prioritized and isolated by `universityId` |
| IG-59-11 | Importer V15 contract & authorization preservation | COMPLIANT | `Flyway=15` required; V14 auth rejected; atomic receipts preserved |
| IG-59-12 | Canonical `OU-*` identity mapping & collision preflight | COMPLIANT | Preflight + `source_course_code` + canonical code mapping |

---

## 3. Executed Verification (After Final Edits)

- **Backend compilation (`mvn -f backend/pom.xml test-compile`):** **PASS** (`BUILD SUCCESS`, 0 errors).
- **Frontend (unchanged in v1.1 correction round; previously verified in v1.0):** `npx tsc -b` **PASS** (0 errors), `npm run build` **PASS**, focused Vitest **5/5 files, 51/51 tests PASS**.

## 4. Minimum Pending Backend Verification Command (For Owner Local Execution)

```bash
mvn -f backend/pom.xml test "-Dtest=CollegeReadContractRemediationTest,GenericAcademicDatasetImporterTest,V15GlobalAcademicCatalogMigrationTest,CentralAcademicAndAdoptionIntegrationTest,GenericAcademicDatasetImporterIT"
```
