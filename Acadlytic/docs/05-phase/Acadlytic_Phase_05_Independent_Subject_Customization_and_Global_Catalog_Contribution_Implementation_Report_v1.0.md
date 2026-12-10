# Acadlytic — Phase 05 Independent Subject Customization & Global Catalog Contribution — Implementation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Scope:** Business Decisions `BD-59-06` through `BD-59-12` (preserving `BD-59-01`–`05` and `IG-59-01`–`12`)  
**Default Runtime Flyway Target:** `15` (unchanged; `acadlytic` and `acadlytic_manual_verify` preserved at V15)  

---

## 1. Implemented Functionality

### 1.1 College Subject Customization (`CurriculumSubject`)
- Added assignment-specific Subject name customization (`assignment_name` / `effective_name`) alongside existing `assignment_code` / `effective_code` in `CurriculumSubject`, DTOs, `AcademicMapper`, `AcademicCurriculumConfigService`, and `CurriculumBuilderPage` / `CurriculumSubjectAssignmentModal`.
- Added Subject replacement on existing `DRAFT` curriculum assignments (`UpdateCurriculumSubjectRequest.replacementSubjectId`), validating tenant ownership, `ACTIVE` status, semester duplicate prevention, and `effectiveCode` uniqueness while preserving adopted template provenance (`sourceCentralCsId`, `officialSubjectCode`, `officialSubjectName`, `officialCredits`, `officialMaxMarks`, `officialPassingMarks`, `isMandatoryOfficial`).
- Preserved `assignmentName` across `cloneCurriculum` and kept `PUBLISHED` / `ARCHIVED` historical structures immutable.

### 1.2 Inline Local Subject / Lab Creation
- Added `POST /api/v1/academic/semesters/{semesterId}/subjects/inline` (`AcademicCurriculumController.createAndAssignSubject` -> `AcademicCurriculumConfigService.createAndAssignSubject`).
- Transactionally creates the reusable local `Subject` (`ACTIVE`, immediately usable without Super Admin approval) and the `CurriculumSubject` semester assignment in one transaction, enforcing College-level code uniqueness (`SUBJECT_CODE_ALREADY_EXISTS`) and semester `effectiveCode` uniqueness.
- Updated `CurriculumSubjectAssignmentModal.tsx` with a `+ Create New Local Subject/Lab` toggle that prefills the searched name and allows manual editing of catalog code, name, default unit type, and assignment fields without leaving the Curriculum Builder.

### 1.3 Global Catalog Contribution & Super Admin Review
- Added `CentralSubjectContributionService.suggestGlobalSubjectIfAbsent`, triggered automatically upon local Subject/Lab creation in both `AcademicSubjectService.createSubject` and `AcademicCurriculumConfigService.createAndAssignSubject`.
- Skips suggestion if an equivalent `CentralSubject` already exists (`officialCode` + `COMMON`, or normalized `officialName` + `defaultUnitType`).
- Consolidates equivalent `PENDING` suggestions via `uq_csr_pending_dedup` (`normalized_code::context_key::unit_type`) and pessimistic locking (`request_count`, `last_requested_by_college_id`, `last_requested_at`), preventing duplicate pending rows and duplicate notifications. Search activity never generates requests.
- Added `SUPER_ADMIN`-only endpoints under `/api/v1/super-admin/central-catalog/subject-requests`:
  - `GET /central-catalog/subject-requests` (filterable by `status`, `unitType`, `search`)
  - `GET /central-catalog/subject-requests/pending-count`
  - `POST /central-catalog/subject-requests/{id}/approve` (creates global `CentralSubject` with `universityId = null`, `status = ACTIVE`)
  - `POST /central-catalog/subject-requests/{id}/match` (links to existing `CentralSubject`)
  - `POST /central-catalog/subject-requests/{id}/reject` (requires `rejectionReason`)
- Preserves request history, reviewer identity, timestamps, optimistic `@Version`, and audit events (`CENTRAL_SUBJECT_REQUEST_*`). Approval/matching never overwrites, merges, or relinks existing College records and does not imply official University syllabus certification.
- Added `CentralSubjectRequestsPage.tsx`, route `/admin/central-catalog/subject-requests`, and pending-count badge in `Sidebar.tsx`.

---

## 2. Database Changes (V16 Forward Migration)

- **Migration File:** `backend/src/main/resources/db/migration/V16__independent_subject_customization_and_global_requests.sql`
  - `curriculum_subjects`: added `assignment_name VARCHAR(200) NULL` and generated `effective_name VARCHAR(200) GENERATED ALWAYS AS (COALESCE(assignment_name, snapshot_subject_name)) STORED`.
  - `central_subject_requests`: created table with FKs to `colleges`, `subjects`, `users`, `central_subjects`, generated `pending_dedup_key` + `UNIQUE (pending_dedup_key)`, unit/status/count checks, and status/college indexes.
- **Fail-Closed Guard:** `V16SubjectCustomizationPreflightCallback.java` + `app.flyway.v16` in `application.yml` (`cutover-authorized: ${ACADLYTIC_V16_CUTOVER_AUTHORIZED:false}`).
- **Safety:** `V1`–`V15` untouched; `spring.flyway.target` remains `${FLYWAY_TARGET:15}`; neither `acadlytic` nor `acadlytic_manual_verify` was migrated or mutated.

---

## 3. Modified & Added Files

### Backend
- `backend/src/main/resources/db/migration/V16__independent_subject_customization_and_global_requests.sql`
- `backend/src/main/resources/application.yml`
- `backend/src/main/java/com/acadlytic/modules/academic/migration/V16SubjectCustomizationPreflightCallback.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CurriculumSubject.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralSubjectRequestStatus.java`
- `backend/src/main/java/com/acadlytic/modules/academic/entity/CentralSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRequestRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralCurriculumRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CreateCurriculumSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/UpdateCurriculumSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/InlineCreateCurriculumSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CurriculumSubjectResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/CentralSubjectRequestResponse.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/ApproveCentralSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/MatchCentralSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/RejectCentralSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicTenantSupport.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicMapper.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CentralSubjectContributionService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicSubjectService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumConfigService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/controller/AcademicCurriculumController.java`
- `backend/src/main/java/com/acadlytic/modules/academic/controller/SuperAdminCentralCatalogController.java`
- `backend/src/test/java/com/acadlytic/support/AbstractMySqlIntegrationTest.java`
- `backend/src/test/java/com/acadlytic/modules/academic/V16SubjectCustomizationMigrationTest.java`
- `backend/src/test/java/com/acadlytic/modules/academic/IndependentSubjectCustomizationIntegrationTest.java`

### Frontend
- `frontend/src/types/academic.ts`
- `frontend/src/types/centralAcademic.ts`
- `frontend/src/schemas/academicSchemas.ts`
- `frontend/src/services/academicService.ts`
- `frontend/src/services/centralAcademicService.ts`
- `frontend/src/hooks/useAcademic.ts`
- `frontend/src/hooks/useCentralAcademic.ts`
- `frontend/src/components/academic/CurriculumSubjectAssignmentModal.tsx`
- `frontend/src/components/academic/SubjectCatalogFormModal.tsx`
- `frontend/src/pages/academic/CurriculumBuilderPage.tsx`
- `frontend/src/pages/admin/academic/CentralSubjectRequestsPage.tsx`
- `frontend/src/components/navigation/Sidebar.tsx`
- `frontend/src/config/navigation.ts`
- `frontend/src/routes/index.tsx`

---

## 4. BD-59-06–12 Compliance

- **College Subject Customization:** Assignment-specific `assignmentName` & `assignmentCode`, subject replacement preserving provenance, editable credits/marks/unitType/requirement/elective group, published curriculum immutability.
- **Inline Subject/Lab Creation:** Local catalog search + prefilled inline creation + atomic Subject & assignment persistence + immediate usability + duplicate code prevention.
- **Global Catalog Contribution:** Automatic suggestion on local creation (inline & catalog), equivalence check, pending deduplication/consolidation, `SUPER_ADMIN` review/approve/match/reject UI & pending badge, no auto-overwrite of college records, no implied syllabus certification.

---

## 5. Actual Compilation & Verification Results

- **Backend Main & Test Compilation:** `mvn -f backend/pom.xml test-compile` (70 test files + 329+ main files) — **PASS**.
- **Disposable V16 Migration Test (`V16SubjectCustomizationMigrationTest` on Testcontainers MySQL `8.4.0`):**
  - `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` — **PASS** (verifies Hibernate failure on V15, fail-closed V16 guard without authorization, V15 -> V16 upgrade, Hibernate `validate` pass on V16, `central_subject_requests` table, and `assignment_name`/`effective_name` columns).
- **Focused Feature Integration Test (`IndependentSubjectCustomizationIntegrationTest` on Testcontainers MySQL `8.0.36`):**
  - `Tests run: 1, Failures: 0, Errors: 0, Skipped: 0` — **PASS** (verifies inline creation, duplicate local code rejection, cross-college request consolidation, tenant isolation on replacement, provenance preservation, published curriculum immutability, `SUPER_ADMIN` authorization, non-overwrite approval, duplicate approval rejection, and rejection with reason).
- **Frontend TypeScript & Production Build (`cd frontend && npx tsc -b && npm run build`):**
  - `0` TypeScript errors; Vite production build succeeded in `14.39s` — **PASS**.

---

## 6. Remaining Limitations & Pending Manual Acceptance

- **V16 Database Cutover Pending:** `acadlytic` and `acadlytic_manual_verify` remain at **V15** (`spring.flyway.target: 15`). Shared or manual-verification V16 cutover requires separate explicit authorization.
- **Pending Manual UI Acceptance:** Interactive verification of Curriculum Builder inline creation, assignment name/code override, Subject replacement, and Super Admin `Subject Requests` review workflow after authorized V16 cutover.
- **Recommended Local Verification Command (when needed):**
  ```bash
  mvn -f backend/pom.xml test "-Dtest=V16SubjectCustomizationMigrationTest,IndependentSubjectCustomizationIntegrationTest"
  ```
