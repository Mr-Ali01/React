# Acadlytic — DEF-MV-03 Document Correction Satisfaction Fix Report v1.0

**Date:** 2026-12-02  
**Affected College:** `DEF01-TEST-001` (`college_id = 5`, Correction Draft `v2`, `registration_id = 15`)  
**Status:** Frontend lineage fix & readiness UI corrections implemented and verified (`8/8` Vitest, `tsc && vite build` exit `0`, `mvn -DskipTests compile` exit `0`).

---

## 1. Exact Root Cause with Persisted Lineage Evidence

Read-only inspection of `127.0.0.1:3306/acadlytic` for `DEF01-TEST-001` (`college_id = 5`) revealed:

- **Source Revision `v1` (`id = 6`, `ACTION_REQUIRED`):**
  - `doc id = 19` (`INSTITUTION_REGISTRATION_PROOF`, `Resultpoint.png`, `REJECTED`, `DIRECT_REVIEW`)
  - `doc id = 20` (`AUTHORIZED_SIGNATORY_ID`, `ACCEPTED`), `doc id = 21` (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `ACCEPTED`)
- **Open Structured Corrections (`source_registration_id = 6`):**
  - `correction id = 1`: `INFO_ISSUE` (`affiliatedUniversityName`, `OPEN`)
  - `correction id = 2`: `DOCUMENT_ISSUE` (`INSTITUTION_REGISTRATION_PROOF`, `target_document_id = 19`, `OPEN`)
- **Correction Draft `v2` (`id = 15`, `draftVersion = 9`):**
  - `doc id = 47` (`source_document_id = 20`, `CARRIED_FORWARD`) and `doc id = 48` (`source_document_id = 21`, `CARRIED_FORWARD`)
  - `doc id = 19` (`REJECTED`) was **omitted during carry-forward** when `createCorrectionDraft()` ran (by design).
  - `doc id = 49` (`INSTITUTION_REGISTRATION_PROOF`): **`replaces_document_id = NULL`**, **`source_document_id = NULL`**
  - `doc id = 50` (`replaces_document_id = 49`) → `51` (`50`) → `52` (`51`) → `53` (`hero-section.png`, `replaces_document_id = 52`)

**Why `isDocumentIssueSatisfied()` returned `false`:**
1. Backend `CollegeOnboardingService.uploadDocument(...)` and `ApplicationReadinessService.isDocumentIssueSatisfied(...)` **already support** `replacesDocumentId = 19` (from `prevSubmitted` rev `6`) and multi-generation chains ending at `19`.
2. However, in `StructuredCorrectionTasksCard.tsx`, `findMatchingDocument(item)` looked for `item.targetDocumentId` (`19`) in `activeDocuments` of draft `v2` (`id = 15`). Because `id = 19` was skipped on carry-forward, `matchingDoc` was `undefined`, so the card rendered **Upload Institution Registration Proof** calling `onUploadDocument(category)` **without `item.targetDocumentId`**.
3. Consequently, `DocumentUploadModal` uploaded `doc id = 49` with `replacesDocumentId = undefined` (`NULL` in DB), and subsequent replacements (`50`–`53`) chained to `49` instead of `19`.

---

## 2. Implemented Source Corrections

1. **Propagate `targetDocumentId` for Omitted Rejected Source Documents:**
   - `StructuredCorrectionTasksCard.tsx`: Updated `onUploadDocument` signature to `(category?: DocumentCategory, replacesDocumentId?: number) => void` and passed `item.targetDocumentId ?? undefined` when uploading a `DOCUMENT_ISSUE` replacement with no active match yet.
   - `DocumentUploadModal.tsx`: Added `replacesDocumentIdOverride?: number | null` prop and used `existingReplacingDoc?.id ?? replacesDocumentIdOverride ?? undefined` on upload.
   - `RequiredCorrectionsPage.tsx`: Stored `replacingDocumentId` in `handleOpenUpload` and passed `replacesDocumentIdOverride={replacingDocumentId}` to `<DocumentUploadModal />`.
   - `VerificationDocumentsPage.tsx`: Added `replacesDocumentIdOverride` auto-resolution for open unaddressed `DOCUMENT_ISSUE` items in the uploaded category (and added missing `expectedDraftVersion={currentRevision.draftVersion ?? 0}`).
2. **Minor Readiness UI Corrections:**
   - `StructuredCorrectionTasksCard.tsx`: Updated `statusBadge(item)` and `renderTaskIcon(item)` to display an emerald applicant-facing **`Addressed`** badge when `item.draftAddressed` is `true` (on `OPEN` or `CARRIED_FORWARD` items), preserving underlying reviewer `resolutionStatus` semantics (`ACCEPTED`, `PENDING_REVIEW`, `REJECTED` unchanged).
   - `ApplicationStatusPage.tsx`: Added **Required Corrections (`addressedCorrectionCount`/`openCorrectionCount`)** to the Submission Readiness card for correction drafts, displayed a clear disabled explanation when open corrections remain unaddressed, and added a **View Required Corrections** button.

---

## 3. Modified Files

- `frontend/src/components/onboarding/StructuredCorrectionTasksCard.tsx`
- `frontend/src/components/onboarding/DocumentUploadModal.tsx`
- `frontend/src/pages/RequiredCorrectionsPage.tsx`
- `frontend/src/pages/VerificationDocumentsPage.tsx`
- `frontend/src/pages/ApplicationStatusPage.tsx`
- `frontend/src/test/round1-integration.test.tsx` (added `G5.8 (DEF-MV-03)`)
- `docs/ui-refinement/internal-application/Acadlytic_DEF_MV_03_Document_Correction_Satisfaction_Fix_Report_v1.0.md` (this report)

---

## 4. Focused Verification Results

| Check | Exact Command | Result | Exit Code |
|---|---|---|---|
| Focused Frontend Suite (`G5.1`–`G5.8`) + TypeScript + Production Build | `cmd /c "cd frontend && npx vitest run src/test/round1-integration.test.tsx && npx tsc -b && npm run build"` | Vitest: `Test Files 1 passed (1)`, `Tests 8 passed (8)` (`2.07s` tests / `6.67s` total); Vite: `2436 modules transformed`, `✓ built in 8.96s` | `0` |
| Backend Compile | `cmd /c "cd backend && mvn -DskipTests compile"` | `BUILD SUCCESS` (`6.794 s`) | `0` |

`G5.8 (DEF-MV-03)` verified:
- `INFO_ISSUE` with `draftAddressed: true` renders **`Addressed`** badge while `DOCUMENT_ISSUE` with `draftAddressed: false` renders **`Open`**.
- Clicking **Upload Institution Registration Proof** and submitting a valid PNG invokes `onboardingService.uploadDocument(file, 'INSTITUTION_REGISTRATION_PROOF', 19, 9)`.

---

## 5. Retesting `DEF01-TEST-001` & Backend Restart Status

- **Can `DEF01-TEST-001` (`v2`, `#15`) be retested without recreating the draft?**
  **Yes — with UI cleanup of the existing unlinked chain:** Because `doc id = 49` already has `replaces_document_id = NULL` in `acadlytic`, `53 -> 52 -> 51 -> 50 -> 49` does not link to `19` (and we must NOT bypass validation or mutate the DB manually). On the existing `v2 (#15)` draft, the College Owner can delete the active `INSTITUTION_REGISTRATION_PROOF` (`53`, then restored `52`, `51`, `50`, `49`) via the normal UI **Delete** button, and then click **Upload Institution Registration Proof** on `/onboarding-status/corrections` — the fixed frontend will send `replacesDocumentId = 19`, immediately advancing document correction progress to `1/1`, overall resolution progress to `100%`, and enabling **Resubmit for Review** (while keeping the uploaded file `Pending Verification` until Super Admin review).
- **Is a backend restart required?**
  **No** (no backend files were changed for `DEF-MV-03`; only the frontend dev server/build needs the updated TypeScript/React code).
- **Remaining Blockers:** None in source code.
