# Acadlytic — Subject Customization Final Targeted Review & Correction Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Scope:** `RF-SC-01` through `RF-SC-04`  
**Default Runtime Flyway Target:** `15` (`acadlytic` and `acadlytic_manual_verify` preserved unchanged at V15)  

---

## 1. Findings & Corrections

### RF-SC-01 — Template Provenance Preservation on Subject Replacement
- **Finding:** `AcademicCurriculumConfigService.updateAssignment` preserved `sourceCentralCsId` and `officialSubject*` fields when replacing `subjectId`, but kept `customizationOrigin` as `OFFICIAL_ADOPTED`, and `CurriculumBuilderPage.tsx` still displayed a plain `From Template` badge even when the assigned Subject differed from the official template Subject.
- **Correction:**
  - Added `applySubjectReplacement(CurriculumSubject, Subject)` in `AcademicCurriculumConfigService.java` to transition `OFFICIAL_ADOPTED` to `DEVIATION_AUTHORIZED` upon replacement while preserving `sourceCentralCsId`, `officialSubjectCode`, `officialSubjectName`, `officialCredits`, `officialMaxMarks`, `officialPassingMarks`, and `isMandatoryOfficial`.
  - Updated `CurriculumBuilderPage.tsx` to display `Replaced (Template Slot)` when `snapshotSubjectCode !== officialSubjectCode || snapshotSubjectName !== officialSubjectName`, keeping current assignment identity (`effectiveName` / `effectiveCode`) and original template provenance (`Official: ...`) clearly separated.

### RF-SC-02 — Academic Equivalence & Request Deduplication
- **Finding:**
  1. `CentralSubjectRepository.existsEquivalentGlobalSubject` matched `(UPPER(officialCode) = UPPER(:code) AND contextKey = 'COMMON')` without checking `officialName` or `defaultUnitType`.
  2. `V16` `pending_dedup_key` only hashed `(normalized_code, context_key, unit_type)`, omitting `normalized_name`.
- **Correction:**
  - Updated `CentralSubjectRepository.existsEquivalentGlobalSubject` to require matching normalized `officialName`, `defaultUnitType`, `contextKey = 'COMMON'`, and `officialCode`.
  - Updated `V16__independent_subject_customization_and_global_requests.sql` `pending_dedup_key` to `SHA2(CONCAT(normalized_code, '::', normalized_name, '::', context_key, '::', unit_type), 256)` (`VARCHAR(64)`) and updated `CentralSubjectRequestRepository.findPendingForConsolidationWithLock` to include `normalizedName`.

### RF-SC-03 — Concurrency-Safe Consolidation Without Transaction Poisoning
- **Finding:** `CentralSubjectContributionService.suggestGlobalSubjectIfAbsent` previously caught `DataIntegrityViolationException` from `saveAndFlush` inside the outer local Subject creation transaction, which would mark the outer Hibernate/Spring transaction rollback-only under simultaneous creation.
- **Correction:**
  - Replaced `saveAndFlush` + `catch (DataIntegrityViolationException)` with atomic MySQL `INSERT INTO central_subject_requests (...) VALUES (...) ON DUPLICATE KEY UPDATE request_count = request_count + 1, last_requested_by_college_id = VALUES(last_requested_by_college_id), last_requested_at = VALUES(last_requested_at)` via `EntityManager` native query, recording `CENTRAL_SUBJECT_REQUEST_CREATED` on fresh inserts (`affectedRows == 1`) without risking outer transaction rollback.

### RF-SC-04 — Edit Assignment Inline Subject Creation & Replacement
- **Finding:** Edit Assignment only allowed replacing with an existing local catalog Subject, not creating a new local Subject inline.
- **Correction:**
  - Added `InlineReplaceCurriculumSubjectRequest.java`, `AcademicCurriculumConfigService.replaceAssignmentWithNewSubject`, and `PUT /api/v1/academic/semesters/{semesterId}/subjects/{assignmentId}/replace-inline` in `AcademicCurriculumController.java` (transactional local Subject creation + provenance-preserving assignment replacement + automatic global contribution).
  - Updated `CurriculumSubjectAssignmentModal.tsx`, `CurriculumBuilderPage.tsx`, `academicService.ts`, `useAcademic.ts`, and `academic.ts` so Edit Assignment's `Replace Subject` panel includes `+ Create New Local Subject/Lab` with prefilled search text.

---

## 2. Modified & Added Files

### Backend
- `backend/src/main/resources/db/migration/V16__independent_subject_customization_and_global_requests.sql`
- `backend/src/main/java/com/acadlytic/modules/academic/dto/InlineReplaceCurriculumSubjectRequest.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/repository/CentralSubjectRequestRepository.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/CentralSubjectContributionService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/service/AcademicCurriculumConfigService.java`
- `backend/src/main/java/com/acadlytic/modules/academic/controller/AcademicCurriculumController.java`
- `backend/src/test/java/com/acadlytic/modules/academic/IndependentSubjectCustomizationIntegrationTest.java`

### Frontend
- `frontend/src/types/academic.ts`
- `frontend/src/services/academicService.ts`
- `frontend/src/hooks/useAcademic.ts`
- `frontend/src/components/academic/CurriculumSubjectAssignmentModal.tsx`
- `frontend/src/pages/academic/CurriculumBuilderPage.tsx`

---

## 3. Verification Results

- **Backend Integration & Migration Tests (disposable Testcontainers MySQL `8.0.36` & `8.4.0`):**
  - `mvn -f backend/pom.xml test "-Dtest=V16SubjectCustomizationMigrationTest,IndependentSubjectCustomizationIntegrationTest"`
  - Result: `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).
  - Covers `V15 -> V16` migration, fail-closed V16 guard, Hibernate `validate`, inline creation, inline replacement preserving provenance, published curriculum immutability, tenant isolation, code-only non-equivalence (`RF-SC-02`), consolidation, `SUPER_ADMIN` approval/rejection authorization, and non-overwrite of college records.
- **Frontend TypeScript & Production Build (`cd frontend && npx tsc -b && npm run build`):**
  - Result: `0` TypeScript errors, Vite production build succeeded in `22.19s`.

---

## 4. Remaining Limitations

- Shared (`acadlytic`) and manual-verification (`acadlytic_manual_verify`) databases remain at **V15** (`spring.flyway.target: 15`); V16 cutover requires separate explicit authorization.
- Full end-to-end interactive UI acceptance of inline replacement and Super Admin Subject Requests remains pending manual verification after authorized V16 cutover.
