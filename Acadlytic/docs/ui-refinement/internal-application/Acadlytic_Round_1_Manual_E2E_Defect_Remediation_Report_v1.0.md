# Acadlytic — Round 1 Manual E2E Defect Remediation Report v1.0

**Scope:** `APP-UI-01` + `APP-UI-03`  
**Date:** 2026-12-02  
**Status:** Source remediations implemented and verified in isolated Testcontainers MySQL 8.0.36 + Vitest/Vite build; **live local backend process (`localhost:8080`, PID `21548`) requires restart** to pick up the Round 1 + `DEF-MV-01` backend build.

---

## 1. Actual Runtime & Flyway Migration Baseline

| Component | Observed Baseline |
|---|---|
| Backend Port `8080` | Running on PID `21548`, `/actuator/health` = `{"status":"UP"}` |
| Backend OpenAPI (`/api-docs`, `65,689` bytes) | **OUTDATED PRE-ROUND-1 BUILD**: `correctionRequests = False`, `expectedDraftVersion = False`, `documentReadiness = False` |
| Frontend Port `5173` | Running on PID `39432` (Vite dev server) |
| Local DB (`127.0.0.1:3306/acadlytic`) `flyway_schema_history` | **V1–V11 applied (`success = 1`)**; rank `11` (`structured correction requests`) installed at `2026-12-01 15:49:12` |
| Local DB `college_correction_requests` | `0` rows (read-only `SELECT` confirmed); `college_registrations` rows `12` & `13` (`DEF01-TEST-004`, `ACTION_REQUIRED`) have only `review_notes` |

---

## 2. Exact Root Causes

### `DEF-MV-01` — Document Review Decision Publication
- **Root Cause (Backend Source Defect):** In `CollegeOnboardingService.toDocumentResponse(CollegeRegistrationDocument)` (called by `getMyApplication()` and `getActiveDraftDocuments()`), `verificationStatus`, `verificationProvenance`, `rejectionReason`, `lastReviewedAt`, and `lastReviewedByUserId` were returned unconditionally to `COLLEGE_OWNER` even while `latestRevision` was submitted and awaiting final application-level decision (`submittedForReviewAt != null && status == PENDING`).

### `DEF-MV-02` — Missing Structured Correction Tasks
- **Root Cause (Runtime Environment Mismatch):** The live backend process on `http://localhost:8080` (PID `21548`) is an **outdated pre-Round-1 build** whose `/api-docs` schema does not contain `correctionRequests`, `expectedDraftVersion`, or `documentReadiness`. During the manual E2E run (`2026-12-02 11:59:19` / `12:34:40` on `DEF01-TEST-004`), the outdated backend silently ignored `correctionRequests[]` in `ReviewDecisionRequest`, saved only `review_notes`, and persisted `0` rows in `college_correction_requests`.
- **Current Source Verification:** Tracing and executing the current Round 1 backend + frontend (`StructuredCorrectionWorkflowIntegrationTest` + `round1-integration.test.tsx` `G5.4`, `G5.5`) confirms structured `correctionRequests[]` persist atomically into `college_correction_requests`, hydrate into `MyApplicationResponse.correctionRequests`, and survive `createCorrectionDraft()`.

---

## 3. Implemented Corrections

1. **`DEF-MV-01` Backend Publication Boundary (`CollegeOnboardingService.java`):**
   - Added `computeActiveDocuments(docs, isFrozenInReview)` and `toOwnerDocumentResponse(doc, maskUnpublishedReview)`.
   - While `isFrozenInReview` is `true` (`latestRevision.getSubmittedForReviewAt() != null && latestRevision.getStatus() == CollegeApprovalStatus.PENDING`), any document whose `verificationProvenance != DocumentVerificationProvenance.CARRIED_FORWARD` is masked in owner-facing responses (`getMyApplication()`, `getActiveDraftDocuments()`) as:
     - `verificationStatus = PENDING`
     - `verificationProvenance = NOT_REVIEWED`
     - `rejectionReason = null`, `lastReviewedAt = null`, `lastReviewedByUserId = null`
   - Previously published `CARRIED_FORWARD` documents from earlier decided cycles remain visible.
   - As soon as `SUPER_ADMIN` commits `APPROVE`, `REQUEST_ACTION`, or `REJECT`, `latestRevision.getStatus()` leaves `PENDING` (`isFrozenInReview = false`) and all document review results on that revision publish automatically without any schema migration.
2. **Minor UI Corrections:**
   - **Theme-aware Reviewer Feedback Boxes:** Replaced `bg-white/70 dark:bg-surface/80` in `ReviewFeedbackCard.tsx` with `bg-surface/90`, and added dark-mode semantic tokens to `RevisionHistoryTimelineCard.tsx` and `DocumentReviewHistoryModal.tsx`.
   - **`SubmitApplicationModal.tsx`:** Made warning callout and checklist box theme-aware (`dark:bg-amber-950/35`, `bg-subtle`, `border-line`, `text-content-primary/secondary`), replaced `"Administrator email verified"` with `"College Owner email verified"`, and removed hardcoded `bg-indigo-600 hover:bg-indigo-700` so `variant="primary"` uses the approved Acadlytic primary color.
   - **`OnboardingStatusPage.tsx`:** Updated checklist prompt `"Verify your administrator email address."` → `"Verify your College Owner email address."`.
   - **`DocumentPreviewReviewModal.tsx`:**
     - Added `effectiveVersion` tracking updated from `result.version` and reset `selectedAction` to `null` after a successful `ACCEPT` or `REJECT` decision to prevent accidental duplicate confirmation while still allowing deliberate subsequent decisions on permitted states.
     - Aligned displayed & validated limits with `DocumentReviewDecisionRequest.java` (`@Size(max = 1000)`): `rejectionReason` (`10–1000 chars`), `notes` (`max 1000 chars`), and `Replacement Instructions` (`max 1000 chars`).
   - **`ApplicationStatusPage.tsx`:** Clarified upload progress label as `Required Documents Uploaded:` and `{docProgressPercent}% uploaded` so upload completion is never presented as document acceptance.

---

## 4. Modified Files

- `backend/src/main/java/com/acadlytic/modules/colleges/service/CollegeOnboardingService.java`
- `backend/src/test/java/com/acadlytic/modules/colleges/StructuredCorrectionWorkflowIntegrationTest.java`
- `frontend/src/components/onboarding/ReviewFeedbackCard.tsx`
- `frontend/src/components/onboarding/SubmitApplicationModal.tsx`
- `frontend/src/components/review/DocumentPreviewReviewModal.tsx`
- `frontend/src/components/review/DocumentReviewHistoryModal.tsx`
- `frontend/src/components/review/RevisionHistoryTimelineCard.tsx`
- `frontend/src/pages/ApplicationStatusPage.tsx`
- `frontend/src/pages/OnboardingStatusPage.tsx`
- `frontend/src/test/round1-integration.test.tsx`
- `docs/ui-refinement/internal-application/Acadlytic_Round_1_Manual_E2E_Defect_Remediation_Report_v1.0.md` (this report)

---

## 5. Focused Verification Results

| Check | Exact Command | Result | Exit Code |
|---|---|---|---|
| Backend `DEF-MV-01` & `DEF-MV-02` Integration | `cmd /c "cd backend && mvn test -Dtest=StructuredCorrectionWorkflowIntegrationTest"` (Testcontainers MySQL 8.0.36) | `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`62.80 s`, `BUILD SUCCESS`) | `0` |
| Backend Compile | `cmd /c "cd backend && mvn -DskipTests compile"` | `BUILD SUCCESS` (`9.998 s`) | `0` |
| Focused Frontend Suite + Typecheck + Build | `cmd /c "cd frontend && npx vitest run src/test/round1-integration.test.tsx && npx tsc -b && npm run build"` | Vitest: `7 passed (7)` (`4.91s` tests / `21.87s` total); Vite build: `2436 modules transformed`, `✓ built in 14.97s` | `0` |

Verified assertions:
- `StructuredCorrectionWorkflowIntegrationTest.requestActionValidationAndMultiCycleLifecycle`:
  - While `PENDING`, `getReviewDetail()` sees `sigDoc=REJECTED` & `affDoc=ACCEPTED`, whereas `getMyApplication()` and `getActiveDraftDocuments()` mask both as `PENDING` / `NOT_REVIEWED` (`rejectionReason == null`).
  - After `REQUEST_ACTION` and Cycle 2 resubmission, `CARRIED_FORWARD` `aff.pdf` remains visible (`ACCEPTED`) to `COLLEGE_OWNER` while Cycle 2's unpublished `sig_v2_b.pdf` remains masked `PENDING`.
  - Structured corrections persist atomically and legacy free-text compatibility remains intact.
- `round1-integration.test.tsx` (`G5.7`): `DocumentPreviewReviewModal` disables `Save Review` after successful `ACCEPT` (`selectedAction` reset), allows deliberate subsequent `REJECT` using updated `version: 1`, and displays `10–1000 chars` / `0 / 1000` limits.

---

## 6. Remaining Blocker for Live Retest

- **Live Backend Restart Required:** The currently running Java process on port `8080` (PID `21548`) is still the outdated pre-Round-1 build. Restarting the backend from `C:\React\Acadlytic\backend` (`mvn spring-boot:run`) is required before manual browser retesting so `localhost:8080` serves the Round 1 + `DEF-MV-01` code. (No shared DB changes are needed because V11 is already applied.)

---

## 7. Short Manual Retest Instructions

1. **Restart Backend:** Stop PID `21548` on port `8080` and start the latest Round 1 backend (`mvn spring-boot:run`), then confirm `/api-docs` includes `correctionRequests` and `expectedDraftVersion`.
2. **Test `DEF-MV-01` (Publication Boundary):** Submit a new college application, log in as `SUPER_ADMIN` at `/admin/colleges/reviews/:collegeId`, record `Accept Document` / `Reject Document` on individual files **without** making the final application decision; verify `COLLEGE_OWNER` at `/onboarding-status/documents` still sees Under Review (`PENDING`), then commit `Request Corrections` / `Approve` and confirm the owner now sees the published document decisions.
3. **Test `DEF-MV-02` (Structured Corrections):** On a `PENDING` application, open `Request Corrections`, add `INFO_ISSUE` / `DOCUMENT_ISSUE` / `ADDITIONAL_DOCUMENT` items, click `Send Action Request`, log in as `COLLEGE_OWNER` at `/onboarding-status/corrections`, verify structured tasks + progress render, click **Start Correction Draft**, and verify tasks remain intact.
4. **Test Minor UI Fixes:** Toggle Dark Mode on `ReviewFeedbackCard`, `RevisionHistoryTimelineCard`, and `SubmitApplicationModal`; confirm `"College Owner email verified"`, primary button color, `1000`-char limits, and post-decision duplicate prevention in `DocumentPreviewReviewModal`.
