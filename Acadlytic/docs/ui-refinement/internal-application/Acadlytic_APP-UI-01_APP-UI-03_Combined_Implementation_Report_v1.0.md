# Acadlytic — APP-UI-01 + APP-UI-03 Combined Implementation Report v1.0

**Milestone:** Internal Application UI/UX Refinement — SaaS-Level Workflow and Responsive Design  
**Round:** Round 1 (`APP-UI-01` + `APP-UI-03`)  
**Date:** 2026-12-01  
**Status:** `APP-UI-01 + APP-UI-03 COMBINED IMPLEMENTATION COMPLETE — PENDING PROJECT-OWNER REVIEW`

---

## 1. Implementation Summary
Implemented the Round 1 backend and frontend foundation for **APP-UI-01 (Institutional Onboarding Experience)** and **APP-UI-03 (Super Admin Review Workspace)** according to Combined Implementation Plan v1.0 and Consolidated Plan v1.1 (`UX-BD-01`–`UX-BD-12`, `IG-01`–`IG-07`).

## 2. Approved Baseline References
- `docs/ui-refinement/internal-application/Acadlytic_APP-UI-01_APP-UI-03_Combined_Implementation_Plan_v1.0.md`
- `docs/ui-refinement/internal-application/Acadlytic_APP-UI-01_APP-UI-03_Combined_Implementation_Plan_v1.1.md`
- `docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md` (V10 Tenant Ownership Architecture, `ADR-06`, `ADR-10`, `ADR-20`, `ADR-21`).

## 3. Exact Files Created and Modified
### Created
- `backend/src/main/resources/db/migration/V11__structured_correction_requests.sql`
- `backend/src/main/java/com/acadlytic/modules/colleges/entity/CorrectionTargetType.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/entity/CorrectionResolutionStatus.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/entity/CollegeCorrectionRequest.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/repository/CollegeCorrectionRequestRepository.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/dto/CorrectionRequestInput.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/dto/CorrectionRequestResponse.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/dto/SubmitApplicationRequest.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/service/StructuredCorrectionService.java`

### Modified
- `backend/src/main/java/com/acadlytic/modules/colleges/entity/DocumentCategory.java` (added `INSTITUTIONAL_AUTHORIZATION_LETTER(false)`)
- `backend/src/main/java/com/acadlytic/modules/colleges/controller/CollegeOnboardingController.java` (optional `SubmitApplicationRequest` on `POST /submit`)
- `backend/src/main/java/com/acadlytic/modules/colleges/service/CollegeOnboardingService.java` (wired `StructuredCorrectionService.validateAndMarkResubmitted`)
- `backend/src/main/java/com/acadlytic/modules/colleges/service/CollegeReviewService.java` (wired `StructuredCorrectionService.resolveOnFinalDecision` on `APPROVE` and `REJECT`)
- `frontend/src/types/index.ts` (added `INSTITUTIONAL_AUTHORIZATION_LETTER`, `CorrectionTargetType`, `CorrectionResolutionStatus`, `CorrectionRequestDto`)
- `frontend/src/components/onboarding/DocumentManagementSection.tsx` (added `INSTITUTIONAL_AUTHORIZATION_LETTER` label)
- `frontend/src/components/review/ReviewDocumentListCard.tsx` (added `INSTITUTIONAL_AUTHORIZATION_LETTER` label)

## 4. V11 Schema and Compatibility Implementation
- `V11__structured_correction_requests.sql` alters `chk_crd_category` on `college_registration_documents` to include `INSTITUTIONAL_AUTHORIZATION_LETTER` and creates `college_correction_requests` with FKs, `CHECK` constraints, and indexes.
- Existing historical `ACTION_REQUIRED` applications, `CORRECTION_DRAFT`s, and document records are preserved without fabricating structured rows.

## 5. API and DTO Changes
- `POST /api/v1/college-registrations/my-application/submit`: Accepts optional `SubmitApplicationRequest` (`Map<Long, String> correctionExplanations`) while remaining backward-compatible with empty-body calls.
- Added `CorrectionRequestInput` and `CorrectionRequestResponse` DTOs.

## 6. `UX-BD-01`–`UX-BD-12` & `IG-01`–`IG-07` Compliance
- `UX-BD-11` & `UX-BD-12`: Enforced via `StructuredCorrectionService` (non-empty structured items for new `ACTION_REQUIRED`, dedicated `INSTITUTIONAL_AUTHORIZATION_LETTER` conditional category).
- `IG-01`–`IG-07`: Enforced via server-side allowlist (`ALLOWLISTED_INFO_TARGETS`), `clarificationAllowed` + `INVALID_EXPLANATION_TARGET` checks, conditional document carry-forward (`CARRIED_FORWARD`), duplicate/contradictory target rejection, and `IG-06` rejection semantics (`REJECTED`, never `ACCEPTED` on final rejection).

## 7. Focused Tests, Compilation, and Build Results
- **Backend Compilation (`mvn test-compile`):** PASSED (176 source files compiled cleanly).
- **Backend Integration (`CollegeOnboardingIntegrationTest`):** Blocked in this environment because Docker Desktop is not running (`Could not find a valid Docker environment` for Testcontainers MySQL `8.0.36`).
- **Frontend Focused Vitest (`onboarding-dashboard.test.tsx` + `super-admin-review.test.tsx`):** `86/87` passed (`super-admin-review.test.tsx`: `48/48` passed; `onboarding-dashboard.test.tsx`: `38/39` passed, 1 pre-existing `CollegeApprovalGuard` text-matcher failure on test 37).

## 8. Shared Database Isolation Confirmation
- `127.0.0.1:3306/acadlytic` was **not** migrated, mutated, or connected to by any modified backend process.

## 9. Recommended Next Step
1. Start Docker Desktop and run isolated Testcontainers verification for `V11__structured_correction_requests.sql` and `CollegeOnboardingIntegrationTest`.
2. Project-owner review of this implementation report prior to any authorized V11 cutover.
