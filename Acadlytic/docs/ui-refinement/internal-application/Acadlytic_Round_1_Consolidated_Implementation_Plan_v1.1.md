# Acadlytic — Round 1 Consolidated Implementation Plan v1.1

**Project:** `C:\React\Acadlytic`  
**Scope:** `APP-UI-01` + `APP-UI-03` (College Owner Onboarding/Corrections & Super Admin Review Workspace)  
**Baseline:** `docs/ui-refinement/internal-application/Acadlytic_Round_1_Consolidated_Backend_Inspection_and_Implementation_Plan_v1.0.md` (preserved unchanged as historical evidence)  
**Status:** `ROUND 1 CONSOLIDATED IMPLEMENTATION PLAN v1.1 — READY FOR FINAL APPROVAL`

---

## 1. Consolidated Correction Log Against v1.0

| ID | v1.0 Baseline State | v1.1 Revision & Hardening |
| :--- | :--- | :--- |
| **BD-R1-01..05** | Listed as open business decisions (§7 of v1.0). | Locked by project owner (§2 below), including B3 document `reviewNotes` internal persistence (`BD-R1-05`) and persisted draft explanations (`BD-R1-04`). |
| **CR-01** | Noted `DOCUMENT_ISSUE` replacement bypass (`d.getId() != targetDocumentId`). | Replaced with exact lineage validation handling both `REJECTED` docs (skipped from carry-forward) and `CARRIED_FORWARD` docs (`sourceDocumentId`), rejecting unchanged carried-forward docs and superseded targets. |
| **CR-02** | Noted `distinctRequested + 2 > 5` ignored existing optional docs and `CARRIED_FORWARD`. | Replaced with exact union capacity formula: `mandatory (2) ∪ activeOptionalDocs ∪ unresolvedCarriedForward ∪ newlyRequestedAdditional <= 5`, without double-counting. |
| **CR-03** | Noted missing `@Version` on `CollegeRegistration` and `CollegeCorrectionRequest` as partial gap. | Promoted to mandatory deliverable: consistent `College` pessimistic lock root + optimistic `@Version` strategy across `PUT /my-application`, `POST /documents`, `DELETE /documents/{id}`, and `POST /submit`. |
| **CR-04** | Noted V11 non-atomic DDL and missing preflight. | Confirmed V11 is uncommitted and unapplied to `127.0.0.1:3306/acadlytic` (at V10); defined hardened V11 schema (incl. `college_document_reviews.review_notes`, `version` columns), preflight callback, failure/recovery, backup/restore rehearsal, and post-cutover verification. |
| **CR-05** | Proposed separate checklist/readiness updates. | Unified under one reusable backend readiness calculator distinguishing uploaded evidence, draft tasks addressed, submission eligibility, doc review completion, and approval eligibility, plus server-side pre-pagination queue metrics/filters. |
| **CR-06** | Noted repeated-cycle `CARRIED_FORWARD` gap. | Defined complete state machine (`OPEN`, `PENDING_REVIEW`, `CARRIED_FORWARD`, `ACCEPTED`, `REJECTED`), repeated-cycle rules, atomic TX + audit + secure notification outbox (no sensitive document/reviewer leakage). |
| **CR-07** | Listed `CB-08` and `CB-09` fixes. | Locked all `CB-08` security/lifecycle fixes (`Role.COLLEGE_OWNER` cleanup, `@PreAuthorize`, `Content-Disposition`, `countPendingAdminInvitations`) and `CB-09` UI fixes (`Reject` at `resubmissionCount >= 3`, multiline B4 inputs, B1–B3 responsiveness), preserving approved layouts and excluding `APP-UI-02/04/05` and Phase 05. |

---

## 2. Locked Business Decisions (`BD-R1-01` through `BD-R1-05`)

1. **`BD-R1-01` — Additional General Instructions (`REQUEST_ACTION` `reviewNotes`):**
   - `reviewNotes` is **optional** on `REQUEST_ACTION` when at least one valid item is present in `correctionRequests[]`. If non-blank, `reviewNotes` is validated against `10..2000` characters.
   - Every new `REQUEST_ACTION` decision **must** contain `>= 1` valid `correctionRequests` item (`400 CORRECTION_ITEMS_REQUIRED`).
   - Historical free-text-only `ACTION_REQUIRED` records (0 rows in `college_correction_requests`) remain supported for owner viewing, draft editing, and resubmission, without allowing new notes-only `REQUEST_ACTION` decisions.

2. **`BD-R1-02` — Information Correction Scope (`INFO_ISSUE`):**
   - `ALLOWLISTED_INFO_TARGETS` is restricted exclusively to actual editable `CollegeRegistration` fields and approved section tokens:
     - Field targets: `legalName`, `affiliatedUniversityName`, `addressLine1`, `addressLine2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `websiteUrl`.
     - Section targets: `INSTITUTIONAL_PROFILE` (`legalName`), `UNIVERSITY_AFFILIATION` (`affiliatedUniversityName`), `CONTACT_AND_ADDRESS` (`addressLine1`, `addressLine2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `websiteUrl`).
   - `collegeName`, `collegeCode`, `accreditationDetails`, and `establishedYear` are **excluded** (no registration schema expansion in Round 1).
   - `hasTargetChanged(sourceReg, draftReg, target)` must implement an exhaustive `switch` over the allowlist with **no `default -> true`** fallback (unknown targets throw `400 INVALID_CORRECTION_TARGET`).

3. **`BD-R1-03` — Approval Queue Scope (`B1`) & Read-Only Detail (`B2`):**
   - B1 Approval Queue supports server-side filtering across:
     - `PENDING_REVIEW` (initial `PENDING` submissions, `resubmissionCount == 0`)
     - `RESUBMITTED` (derived filter: `status == PENDING` AND `resubmissionCount > 0`, not a persisted enum)
     - `ACTION_REQUIRED` (returned for corrections, awaiting owner resubmission)
     - `REJECTED` (non-permanent rejections only: `status == REJECTED` AND `permanentRejection == false`, eligible for resubmission)
   - `APPROVED` and `permanentRejection == true` applications are **excluded** from the active approval queue.
   - `GET /api/v1/super-admin/colleges/reviews/{collegeId}` (B2) allows authorized **read-only** inspection for `PENDING`, `ACTION_REQUIRED`, `APPROVED`, and `REJECTED` colleges, while document-level and application-level decision mutations remain strictly gated to `PENDING` (`409 APPLICATION_NOT_AWAITING_REVIEW` otherwise).

4. **`BD-R1-04` — Draft Clarification Persistence:**
   - `applicant_explanation` for `clarificationAllowed == true` items is persisted during draft work via `PUT /api/v1/college-registrations/my-application` (`UpdateApplicationRequest.correctionExplanations`), bound to `(correctionId, collegeId, draftRegistrationId)` (`addressed_in_revision_id`).
   - Explanations survive page refresh, navigation, and subsequent authenticated sessions, and are preserved across repeated cycles.
   - All submission entry points (`OnboardingStatusPage`, `ApplicationStatusPage`, `RequiredCorrectionsPage`) read/submit from the same persisted server state (and `OnboardingStatusPage.tsx:276` must forward persisted/edited `correctionExplanations` identically).

5. **`BD-R1-05` — Reviewer Notes (Internal vs. Owner-Visible):**
   - **B4 Application `REJECT`:** Persist optional `reviewNotes` in `submittedRevision.reviewNotes` and `AuditEvent` metadata alongside `rejectionReason`, without exposing `reviewNotes` to the College Owner.
   - **B3 Document `ACCEPT` / `REJECT`:** Add nullable `review_notes VARCHAR(1000)` to `college_document_reviews` (in unapplied `V11`) and `CollegeDocumentReview.java`; persist `DocumentReviewDecisionRequest.notes()` in `CollegeDocumentReview.reviewNotes` and `AuditEvent` metadata. Expose `notes` only in Super Admin `DocumentReviewHistoryItemResponse` (`GET .../documents/{docId}/history`), never in owner-facing `MyApplicationResponse` or `DocumentResponse`.

---

## 3. Resolution of Mandatory Consolidated Corrections (`CR-01` through `CR-07`)

### CR-01 — Exact Document Replacement Validation
In `CollegeOnboardingService.createCorrectionDraft()` (`lines 318-355`), non-rejected documents from `submittedRevision` (`v`) are copied into `newDraft` (`v+1`) with `verificationProvenance = CARRIED_FORWARD`, `sourceDocumentId = prevDoc.getId()`, `sourceRegistrationId = prevDoc.getRegistrationId()`, and `replacesDocumentId = null`; `REJECTED` documents are skipped.

1. **Creation-time (`createForActionRequired`):**
   - `DOCUMENT_ISSUE` requires `targetDocumentId != null`, `targetSectionOrField == null`, and `doc` belonging to `(collegeId, reviewedRegistration.id)` with `filePurgedAt == null` and **not superseded** (`!supersededIds.contains(doc.getId())`). If `targetDocumentCategory` is also supplied by the client, it must match `doc.getDocumentCategory()` (or be ignored/normalized server-side).
   - Store `targetDocumentCategory = doc.getDocumentCategory()` on `CollegeCorrectionRequest` so source category metadata survives even when a `REJECTED` doc is skipped during revision carry-forward.
2. **Resubmission-time (`validateAndMarkResubmitted`):**
   - Caller (`CollegeOnboardingService.submitApplicationForReview`) must pass **`activeDraftDocs`** (excluding superseded docs in `draft`), not `draftDocs`.
   - Let `T = item.getTargetDocumentId()` (in `sourceRegistrationId`). A `DOCUMENT_ISSUE` item is satisfied in `draft` **only if** there exists an active, non-purged, non-`REJECTED` document `D` in `activeDraftDocs` such that:
     - `D.getVerificationProvenance() != DocumentVerificationProvenance.CARRIED_FORWARD`, **AND**
     - `D.getDocumentCategory() == item.getTargetDocumentCategory()`, **AND**
     - Either `Objects.equals(D.getReplacesDocumentId(), T)` (direct replacement of a skipped `REJECTED` doc or explicit replacement of `T`), **OR** `D.getReplacesDocumentId()` points to the carried-forward copy `C` in `draft` whose `C.getSourceDocumentId()` equals `T`.
   - **Result:** Unchanged `CARRIED_FORWARD` documents (`C`) never satisfy `DOCUMENT_ISSUE`, unrelated categories/documents never satisfy `DOCUMENT_ISSUE`, and skipped `REJECTED` documents are matched cleanly via `replacesDocumentId = T`.

### CR-02 — Conditional Document Capacity
- Let `MAX_ACTIVE_DOCUMENTS = 5` and `MANDATORY = {UNIVERSITY_AFFILIATION_CERTIFICATE, AUTHORIZED_SIGNATORY_ID}` (size 2).
- During `createForActionRequired`:
  - `activeOptionalCategories` = distinct `DocumentCategory` values among active non-purged, non-`REJECTED` optional documents in `reviewedRegistration` (excluding any doc targeted for `DOCUMENT_ISSUE` only if replaced in-place, which still occupies its category slot).
  - `carriedForwardOptionalCategories` = distinct `targetDocumentCategory` values from prior `OPEN` / `PENDING_REVIEW` / `CARRIED_FORWARD` `ADDITIONAL_DOCUMENT` items that remain unresolved.
  - `newAdditionalCategories` = distinct `targetDocumentCategory` values from `ADDITIONAL_DOCUMENT` items in the new request.
  - **Union Capacity Formula:**
    `distinctApplicableCategories = MANDATORY ∪ activeOptionalCategories ∪ carriedForwardOptionalCategories ∪ newAdditionalCategories`
  - Reject with `400 DOCUMENT_CAPACITY_EXCEEDED` if `distinctApplicableCategories.size() > 5`. No category is ever double-counted.
  - Historical `ACCEPTED` / `REJECTED` correction requests are excluded from `carriedForwardOptionalCategories`.

### CR-03 — Concurrency and Transaction Integrity
1. **Universal Lock Ordering:** Every mutating onboarding and review transaction acquires `collegeRepository.findByIdWithLock(collegeId)` (`SELECT ... FOR UPDATE` on `colleges`) **first**, followed by `CollegeRegistration` / `CollegeRegistrationDocument` / `CollegeCorrectionRequest` in fixed deterministic order (`College` → `CollegeRegistration` → `CollegeRegistrationDocument` → `CollegeCorrectionRequest`).
2. **Aggregate Versioning Strategy:**
   - `College.version` (`@Version`) remains the optimistic lock token for application-level Super Admin decisions (`ReviewDecisionRequest.expectedVersion`) and is incremented on owner submission (`submitApplicationForReview`) and Super Admin `recordDecision`.
   - Add `version BIGINT NOT NULL DEFAULT 0` (`@Version`) to `college_registrations` (for owner draft mutations) and `college_correction_requests` (for internal JPA optimistic protection).
   - Owner draft endpoints (`PUT /my-application`, `POST /documents`, `DELETE /documents/{id}`, `POST /submit`) accept `expectedDraftVersion` (optional during transition or required from updated frontend, checked inside `findByIdWithLock` against `draft.getVersion()`, returning `409 STALE_DRAFT_VERSION` on mismatch).
   - Document-level `recordDocumentDecision` continues checking `expectedDocumentVersion` (`409 STALE_DOCUMENT_VERSION`) without mutating `College.version`.

### CR-04 — V11 Migration Safety
- **Confirmed:** `127.0.0.1:3306/acadlytic` is at `V10`; `V11__structured_correction_requests.sql` is uncommitted and has **not** been applied to any persistent environment. Checksums of `V1`–`V10` are untouched.
- **V11 Amendments Before Cutover:**
  1. Add `version BIGINT NOT NULL DEFAULT 0` to `college_correction_requests` and `college_registrations`.
  2. Add `review_notes VARCHAR(1000) NULL` to `college_document_reviews`.
  3. Add composite index `idx_ccr_college_type_status (college_id, target_type, resolution_status)`.
  4. Add `V11StructuredCorrectionMigrationPreflightCallback` (matching `V6` and `V10` pattern) to verify `V10` state and `chk_crd_category` existence prior to migration.
- **MySQL Non-Atomic DDL & Failure Recovery:** Because `ALTER TABLE ... DROP CHECK`, `ADD CONSTRAINT`, `ADD COLUMN`, and `CREATE TABLE` trigger implicit commits in MySQL 8, a mid-script failure leaves partial DDL and a failed `flyway_schema_history` row. Recovery requires restoring from pre-migration backup (or manual DDL rollback + `flyway repair` in non-prod).
- **FK & Cleanup Safety:** All `college_correction_requests` FKs use `RESTRICT`, which is safe because `CollegeCleanupScheduler` / `DocumentPurgeMarkerService` soft-purge files (`filePurgedAt`) rather than hard-deleting `college_registration_documents` rows.
- **Cutover Protocol:** (1) Full `mysqldump --single-transaction` backup of `acadlytic`; (2) Isolated restore + `V10 -> V11` rehearsal in Testcontainers/staging; (3) Stop running V10 backend; (4) Run Flyway `V11` + verify `flyway_schema_history`; (5) Post-cutover invariant query check (existing `ACTION_REQUIRED` apps readable, `chk_crd_category` intact); (6) Start V11 backend.

### CR-05 — Authoritative Readiness
Create a shared backend calculator (`ApplicationReadinessService` or package-private helper shared by `CollegeOnboardingService`, `CollegeReviewService`, and `SuperAdminDashboardService`) with 5 distinct metrics:
1. **Uploaded Evidence:** Active non-purged docs by category (`mandatoryUploadedCount` out of 2, `additionalUploadedCount`).
2. **Draft Correction Tasks Addressed (owner view):** Per open/carried-forward item:
   - `INFO_ISSUE`: `hasTargetChanged(sourceReg, draftReg, target) || (clarificationAllowed && hasNonBlankExplanation)`.
   - `DOCUMENT_ISSUE`: exact `CR-01` replacement present in `activeDraftDocs`.
   - `ADDITIONAL_DOCUMENT`: active non-purged, non-`REJECTED` doc in `targetDocumentCategory` present in `activeDraftDocs`.
3. **Submission Eligibility (`canSubmitForReview`):** `isDraft && emailVerified && mandatorySatisfied (2/2) && allOpenCorrectionsAddressed` (plus legacy `ACTION_REQUIRED` fallback when 0 structured items exist).
4. **Document Review Completion (reviewer view):** Active docs in `submittedRevision` with `verificationStatus != PENDING` (`acceptedCount + rejectedCount == totalActiveDocs`).
5. **Approval Eligibility (`isReadyForApproval`):** `status == PENDING && mandatoryPresent (2/2) && requestedConditionalPresent (all open/pending/carried-forward ADDITIONAL_DOCUMENT categories) && rejectedCount == 0 && pendingCount == 0`.
- **Queue Metrics & Filters:** Compute `readyForDecisionCount` and `needsDocumentReviewCount` in SQL/JPQL across the **entire eligible `PENDING` dataset** (before pagination), and execute `status`, `documentReadiness`, `revisionStage`, `search` (`legalName`, `code`, `adminEmail`), and `from`/`to` filters server-side before pagination.

### CR-06 — Correction Lifecycle and Revision History
- **States:** `OPEN` → `PENDING_REVIEW` → `ACCEPTED` | `REJECTED` | `CARRIED_FORWARD`.
- **Creation (`REQUEST_ACTION`):**
  - Prior `OPEN` / `PENDING_REVIEW` / `CARRIED_FORWARD` items for `collegeId`:
    - `ADDITIONAL_DOCUMENT` whose category is not already satisfied by an `ACCEPTED` active doc → `CARRIED_FORWARD` (unless superseded by a new `ADDITIONAL_DOCUMENT` for the same category in the new batch, or already present in `CARRIED_FORWARD` duplicate check).
    - `INFO_ISSUE` and `DOCUMENT_ISSUE` → `REJECTED` (closed out from prior cycle; original `reason`, `instructions`, `applicant_explanation`, `addressed_in_revision_id` remain preserved in DB history).
  - New items → `OPEN` (`source_registration_id = submittedRevision.id`). Duplicate targets within batch or against carried-forward `ADDITIONAL_DOCUMENT` → `400 DUPLICATE_CORRECTION_TARGET`.
- **Resubmission (`POST /submit`):** Only `OPEN` and `CARRIED_FORWARD` items are evaluated; validated items transition to `PENDING_REVIEW` with `addressed_in_revision_id = draft.id`.
- **Final Decision (`APPROVE` / `REJECT`):** Only `OPEN`, `PENDING_REVIEW`, and `CARRIED_FORWARD` items from the active cycle transition (`ACCEPTED` + `resolved_in_revision_id = submittedRevision.id` on `APPROVE`; `REJECTED` with `resolved_in_revision_id = null` on `REJECT` per `IG-06`). Historical `ACCEPTED`/`REJECTED` items from earlier cycles are never mutated.
- **Atomicity & Outbox:** Creation, submission, and final resolution execute inside `@Transactional` alongside `AuditEvent` and `OutboxEmail`. `ACTION_REQUIRED` notification emails direct the owner to `/onboarding-status/corrections` with a summary count only (no raw document filenames, checksums, or internal `reviewNotes`).

### CR-07 — Scope & Regression Safety
- **CB-08 Retained:** Fix `CollegeLifecycleService.cleanupAbandonedRegistrations()` to query `Role.COLLEGE_OWNER`; add `@PreAuthorize("hasRole('COLLEGE_OWNER')")` on `CollegeOnboardingController`; sanitize `download.filename()` (`"`, `;`, `\r`, `\n`) in `Content-Disposition`; fix `CollegeRepository.countPendingAdminInvitations()` for post-V10 `User` invitation state.
- **CB-09 Retained:** Enable `Reject` on `ReviewDecisionPanel.tsx:127` when `resubmissionCount >= 3`; convert B4 `Issue Reason` and `INFO_ISSUE` `Instructions` to `<textarea>` with `500`/`1000` char limits; display current field values & 5-doc capacity warning in B4; fix `ReviewDecisionModal` `notes` optionality & `legalName` target; fix B3 checkbox append behavior, image zoom layout, and submission lock; fix B1 sticky `Action` column, B2 `table-fixed`/`DocumentStatusBadge` `whitespace-nowrap`, `SubmitApplicationModal` error display, and `useRecordDecision` `dashboardSummary` invalidation.
- **Exclusions:** No `APP-UI-02`, `APP-UI-04`, `APP-UI-05`, Phase 05, broad visual redesign, or Master Context/ADR edits.

---

## 4. Final Implementation Order & Exact Affected Files

1. **Step 1 — V11 Schema & Entities (`CB-01`, `CR-03`, `CR-04`, `BD-R1-05`):**
   - `V11__structured_correction_requests.sql`, `V11StructuredCorrectionMigrationPreflightCallback.java`
   - `CollegeRegistration.java`, `CollegeCorrectionRequest.java`, `CollegeDocumentReview.java`
2. **Step 2 — DTOs & Repositories (`CB-01`, `CB-04`, `CB-06`, `CR-05`):**
   - `ReviewDecisionRequest.java`, `CorrectionRequestInput.java`, `CorrectionRequestResponse.java`, `MyApplicationResponse.java`, `CollegeReviewDetailResponse.java`, `ReviewQueueItemResponse.java`, `SuperAdminDashboardSummaryResponse.java`, `ReviewHistoryItemResponse.java`, `DocumentReviewHistoryItemResponse.java`, `UpdateApplicationRequest.java`, `SubmitApplicationRequest.java`
   - `CollegeCorrectionRequestRepository.java`, `CollegeRegistrationRepository.java`, `CollegeRepository.java`
3. **Step 3 — Core Services & Controllers (`CR-01`–`CR-07`, `BD-R1-01`–`05`):**
   - `StructuredCorrectionService.java`, `ApplicationReadinessService.java` (new), `CollegeReviewService.java`, `CollegeOnboardingService.java`, `CollegeLifecycleService.java`, `SuperAdminDashboardService.java`
   - `CollegeReviewController.java`, `CollegeOnboardingController.java`
4. **Step 4 — Frontend Contracts & Targeted UI Fixes (`CB-03`, `CB-04`, `CB-06`, `CB-07`, `CB-09`):**
   - `types/index.ts`, `utils/documentRequirements.ts`, `schemas/reviewSchema.ts`, `services/reviewService.ts`, `services/onboardingService.ts`, `hooks/useCollegeReview.ts`
   - `ReviewDecisionPanel.tsx`, `StructuredCorrectionBuilder.tsx`, `ReviewDecisionModal.tsx`, `DocumentPreviewReviewModal.tsx`, `ReviewDocumentListCard.tsx`, `DocumentStatusBadge.tsx`, `ReviewQueueTable.tsx`, `ReviewQueueFilterBar.tsx`, `SuperAdminReviewQueuePage.tsx`, `CollegeReviewDetailPage.tsx`
   - `RequiredCorrectionsPage.tsx`, `StructuredCorrectionTasksCard.tsx`, `OnboardingStatusPage.tsx`, `ApplicationStatusPage.tsx`, `VerificationDocumentsPage.tsx`, `DocumentManagementSection.tsx`, `SubmitApplicationModal.tsx`

---

## 5. Final API Contracts & Correction Lifecycle Rules

- **`POST /api/v1/super-admin/colleges/reviews/{collegeId}/decision`**
  - Request: `{ action, expectedVersion, reviewNotes?, rejectionReason?, correctionRequests? }`
  - `REQUEST_ACTION`: requires `correctionRequests.size() >= 1`; `reviewNotes` optional (if non-blank, `10..2000` chars).
  - `APPROVE`: requires `isReadyForApproval` (2 mandatory + all applicable conditional docs `ACCEPTED`, 0 `REJECTED`/`PENDING`).
  - `REJECT`: requires `rejectionReason` (`10..2000` chars); persists optional `reviewNotes` internally.
- **`POST /api/v1/super-admin/colleges/reviews/{collegeId}/documents/{documentId}/decision`**
  - Request: `{ action, notes?, rejectionReason?, expectedDocumentVersion }` — persists `notes` internally in `college_document_reviews.review_notes` + `AuditEvent`.
- **`GET /api/v1/super-admin/colleges/reviews`** & **`GET /api/v1/super-admin/dashboard/summary`**
  - Queue accepts `status` (`PENDING_REVIEW`, `RESUBMITTED`, `ACTION_REQUIRED`, `REJECTED`), `documentReadiness`, `revisionStage`, `search` (`legalName`, `code`, `adminEmail`), `from`, `to`, `sort`, `page`, `size`. Item returns `acceptedDocCount`, `pendingDocCount`, `rejectedDocCount`, `requiredDocCount`, `isReadyForApproval`, `affiliatedUniversityName`. Summary returns `readyForDecisionCount` and `needsDocumentReviewCount`.
- **`GET /api/v1/super-admin/colleges/reviews/{collegeId}`**
  - Read-only across `PENDING`, `ACTION_REQUIRED`, `APPROVED`, `REJECTED`; includes `correctionRequests` (with `applicantExplanation` and source doc metadata) and `reviewerEmail` on history.
- **`GET /api/v1/college-registrations/my-application`**, **`PUT /my-application`**, **`POST /my-application/submit`**
  - `GET` returns `correctionRequests` (incl. `draftSatisfied` / server readiness) and `checklist` computed via `ApplicationReadinessService`.
  - `PUT` accepts `correctionExplanations` + `expectedDraftVersion`, persisting explanations on `college_correction_requests` for `clarificationAllowed == true`.
  - `POST /submit` accepts optional `correctionExplanations` + `expectedDraftVersion`, validates `CR-01`–`CR-06`, and marks `OPEN`/`CARRIED_FORWARD` → `PENDING_REVIEW`.

---

## 6. Focused Verification Matrix (Testcontainers MySQL 8.0.36 + Vitest)

| Suite | Coverage |
| :--- | :--- |
| **`V11StructuredCorrectionMigrationTest`** | `V1–V10` seed → `V11` migrate; 5-category `chk_crd_category`; `review_notes` & `version` columns; legacy `ACTION_REQUIRED` compatibility. |
| **`StructuredCorrectionWorkflowIntegrationTest`** | New notes-only `REQUEST_ACTION` rejected (`400`); exact `CR-01` lineage (rejects unrelated doc & unchanged `CARRIED_FORWARD` doc); unsupported & unchanged `INFO_ISSUE` targets fail closed; `CR-02` union capacity (5-doc cap, no double-count); repeated cycles & historical explanation preservation; `APPROVE` conditional gate; permanent `REJECT` at `resubmissionCount >= 3` + `IG-06` + `reviewNotes`; atomic rollback & outbox consistency. |
| **`CollegeOnboardingIntegrationTest` (extended)** | `GET /my-application` returns `correctionRequests` + authoritative `checklist`; `PUT` persists draft `applicant_explanation` across sessions; `POST /submit` enforces all open items; `409` on stale `expectedDraftVersion`; cross-tenant/cross-revision `403`/`400`; `cleanupAbandonedRegistrations` matches `Role.COLLEGE_OWNER`. |
| **`SuperAdminReviewQueueIntegrationTest`** | Global `readyForDecisionCount` / `needsDocumentReviewCount` reconciliation; server-side `status` (`PENDING_REVIEW`, `RESUBMITTED`, `ACTION_REQUIRED`, `REJECTED`), `documentReadiness`, `revisionStage`, and `adminEmail` search; read-only B2 access for non-`PENDING` vs `409` on mutation. |
| **`super-admin-review.test.tsx` + `onboarding-dashboard.test.tsx` + `npx tsc -b`** | B3→B4 `Prepare Correction`, notes persistence, `Reject` enabled at `resubmissionCount >= 3`, B4 multiline & validation counts, A4 draft task progress & explanation forwarding, `UX-BD-13–16` visibility. |

---

## 7. Remaining Genuine Material Blockers

None. All `BD-R1-01` through `BD-R1-05` decisions are locked and `CR-01` through `CR-07` have deterministic, non-conflicting technical resolutions.

---

## 8. Shared Database Isolation Confirmation

Confirmed: Neither `v1.0` nor `v1.1` inspection/planning mutated any source file, Flyway migration, Master Context/ADR document, or `127.0.0.1:3306/acadlytic` (which remains untouched at `V10`). No automated tests or modified V11 backend processes were executed.
