# Acadlytic — Round 1 Consolidated Backend Inspection & Implementation Plan v1.0

**Project:** `C:\React\Acadlytic`  
**Scope:** `APP-UI-01` + `APP-UI-03` (College Owner Onboarding/Corrections & Super Admin Review Workspace)  
**Classification:** Consolidated Non-Mutating Source-Code Inspection & Implementation Plan  
**Status:** `ROUND 1 CONSOLIDATED INSPECTION COMPLETE — READY FOR IMPLEMENTATION PLAN APPROVAL`

---

## 1. Executive Summary

This consolidated inspection audited the actual backend source code, Flyway migrations (`V1`–`V11`), frontend (`A1`–`A4` and `B1`–`B4`), and authoritative architecture/planning baselines (`ACADLYTIC_MASTER_CONTEXT.md`, `Combined_Implementation_Plan_v1.0.md`, `Combined_Implementation_Plan_v1.1.md`, `Final_Implementation_Completion_Report_v1.2.md`).

**Core Finding:** Although `Final_Implementation_Completion_Report_v1.2.md` reported V11 structured corrections and `APP-UI-01` / `APP-UI-03` integration as complete, **direct code inspection proves the structured correction pipeline is disconnected end-to-end**:
1. **Write-path disconnect (`CB-01`, `CB-02`, `CB-07`):** `V11__structured_correction_requests.sql` and `StructuredCorrectionService.java` exist as **uncommitted** files in the working tree, but `ReviewDecisionRequest.java` still has only `(action, expectedVersion, reviewNotes, rejectionReason)` and `CollegeReviewService.recordDecision()` (`REQUEST_ACTION`) **never invokes** `StructuredCorrectionService.createForActionRequired(...)`. Because Spring Boot's Jackson configuration ignores unknown JSON properties, `correctionRequests[]` sent by `ReviewDecisionModal.tsx` is silently dropped and **zero rows are ever persisted** in `college_correction_requests`.
2. **Read-path disconnect (`CB-04`, `CB-06`):** Neither `MyApplicationResponse.java` nor `CollegeReviewDetailResponse.java` exposes `correctionRequests`, so `StructuredCorrectionTasksCard.tsx` and `RequiredCorrectionsPage.tsx` receive `[]` from the backend, and Super Admin reviewers cannot view prior structured corrections or applicant explanations on `v2+` resubmissions.
3. **Approval/Submission gate disconnect (`CB-03`, `CB-05`):** Backend `APPROVE` and `checklist` readiness only enforce the 2 baseline mandatory categories (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`); `StructuredCorrectionService.getRequiredConditionalCategories(...)` has **zero callers**, and `validateAndMarkResubmitted(...)` contains target-matching and `draftDocs`-vs-`activeDocs` bugs that allow unresolved `DOCUMENT_ISSUE` / `INFO_ISSUE` items to pass.
4. **Target/Field & Persistence mismatches (`CB-02`, `CB-04`, `CB-07`):** Backend `ALLOWLISTED_INFO_TARGETS` uses `collegeName`, `accreditationDetails`, `establishedYear`, and `collegeCode`, whereas `CollegeRegistration` uses `legalName` (and lacks `accreditationDetails`/`establishedYear`), and `hasTargetChanged()` falls through `default -> true`. `applicant_explanation` is ephemeral React state until `POST /submit` (lost on navigation/refresh, and dropped by `OnboardingStatusPage.tsx:276`).
5. **B1 Queue Metrics & Filters (`CB-06`):** Two of four B1 summary cards (`Ready for Decision`, `Needs Document Review`), per-row document verification readiness, `status`/readiness/stage filters, and owner-email search remain unimplemented or `PENDING`-locked on the backend.
6. **Security & Lifecycle regressions (`CB-08`, `CB-09`):** Post-V10 `CollegeLifecycleService.cleanupAbandonedRegistrations()` still queries `Role.COLLEGE_ADMIN` instead of `Role.COLLEGE_OWNER` (matching zero new registrations); `CollegeRegistration` and `CollegeCorrectionRequest` lack `@Version` optimistic locking; `ReviewDecisionPanel.tsx:127` disables `Reject` when `resubmissionCount >= 3`, blocking permanent rejection from the UI.

No source code, migration files, Master Context/ADRs, or databases (`127.0.0.1:3306/acadlytic`) were modified during this inspection.

---

## 2. Actual Current Implementation Status

| Area | Claimed in Report v1.2 | Verified Actual State |
| :--- | :--- | :--- |
| **Git / Working Tree** | Integrated V11 + frontend | Head commit `3db567c` is pre-V11. `V11__structured_correction_requests.sql`, `CollegeCorrectionRequest`, `StructuredCorrectionService`, `SubmitApplicationRequest`, etc. are **uncommitted (`??`)**; `CollegeOnboardingController`, `DocumentCategory`, `CollegeOnboardingService`, `CollegeReviewService` are **modified (`M`)**. `ReviewDecisionRequest`, `MyApplicationResponse`, `CollegeReviewDetailResponse` are **unmodified**. |
| **Database (`127.0.0.1:3306/acadlytic`)** | Untouched (at V10) | **VERIFIED:** Shared DB remains at `V10`; `V11` has not been applied to the shared DB. |
| **A1–A4 Frontend Views** | Visually approved | **VERIFIED_EXISTING** visually; functionally blocked on `correctionRequests` read/write contracts, draft progress indicators, and explanation persistence (`CB-04`). |
| **B1–B4 Frontend Views** | B1–B3 approved, B4 implemented | **PARTIALLY_IMPLEMENTED:** B3→B4 handoff works locally in React state, but B4 payload is dropped by backend, `Reject` button is disabled on final revision (`resubmissionCount >= 3`), and targeted UI issues remain (`CB-09`). |
| **Backend Integration Tests** | `10/10` passing | **PARTIALLY_IMPLEMENTED:** `CollegeOnboardingIntegrationTest` runs 10 pre-existing Module 3.3 tests; it does not clean or exercise `college_correction_requests` or V11 structured corrections. |

---

## 3. Evidence-Based Findings (`CB-01` through `CB-09`)

### CB-01 — V11 Migration & Backend Compatibility

1. **`DEFECT` — `ReviewDecisionRequest.java` lacks `correctionRequests[]`:**
   - **Evidence:** `backend/src/main/java/com/acadlytic/modules/colleges/dto/ReviewDecisionRequest.java:10-23` defines only `(action, expectedVersion, reviewNotes, rejectionReason)`. Meanwhile `frontend/src/services/reviewService.ts:325-336` sends `correctionRequests`. No `FAIL_ON_UNKNOWN_PROPERTIES` override exists in `backend/src/main/resources/application*.yml` or `backend/src/main/java/**/*.java`, so Jackson silently discards `correctionRequests[]`.
2. **`VERIFIED_EXISTING` (Environment Separation Matrix):**
   - **Current backend source tree (working copy):** Has `V11__structured_correction_requests.sql`, `CollegeCorrectionRequest`, `CorrectionRequestInput`, `CorrectionRequestResponse`, `StructuredCorrectionService`, `SubmitApplicationRequest`, and `DocumentCategory.INSTITUTIONAL_AUTHORIZATION_LETTER`, but `ReviewDecisionRequest`, `MyApplicationResponse`, `CollegeReviewDetailResponse`, and `CollegeReviewService.recordDecision` (`REQUEST_ACTION`) are **not wired** to structured corrections.
   - **Committed HEAD (`3db567c`) / Running V10 backend process:** Pre-V11; has 4 document categories and no `college_correction_requests` support.
   - **Shared database (`127.0.0.1:3306/acadlytic`):** At `V10` (unmodified).
   - **V11 isolated Testcontainers schema:** `application-dev.yml:18-31` (`ddl-auto: validate`, `flyway.enabled: true`, `baseline-on-migrate: true`) applies `V1`–`V11`, creating `college_correction_requests` and the 5-value `chk_crd_category` constraint, but `college_correction_requests` remains empty in tests.
3. **`PARTIALLY_IMPLEMENTED` — `V11__structured_correction_requests.sql` migration safety & constraints:**
   - **Evidence:** `backend/src/main/resources/db/migration/V11__structured_correction_requests.sql:1-57`.
   - **Good:** Widens `chk_crd_category` (`lines 1-13`) to include `INSTITUTIONAL_AUTHORIZATION_LETTER` without invalidating V4 categories; creates `college_correction_requests` (`lines 15-54`) with FKs (`fk_ccr_college`, `fk_ccr_source_reg`, `fk_ccr_target_doc`, `fk_ccr_addressed_reg`, `fk_ccr_resolved_reg`, `fk_ccr_created_by`), check constraints (`chk_ccr_target_type`, `chk_ccr_resolution_status`, `chk_ccr_target_doc_cat`), and indexes (`idx_ccr_college_source_reg`, `idx_ccr_college_status`).
   - **Risks:**
     - **Non-atomic MySQL DDL:** `ALTER TABLE ... DROP CHECK`, `ALTER TABLE ... ADD CONSTRAINT`, and `CREATE TABLE` trigger implicit commits in MySQL 8. If `ADD CONSTRAINT` fails after `DROP CHECK`, `chk_crd_category` is left dropped and Flyway enters a failed state.
     - **Missing preflight callback:** Unlike `V6` and `V10` (`modules/colleges/migration/V6*`, `V10*`), `V11` has no preflight callback to verify schema preconditions.
     - **No `version` column:** `college_correction_requests` (`lines 15-32`) lacks a `version` column for optimistic locking.
     - **Strict `RESTRICT` FKs:** All 6 FKs omit `ON DELETE`, preventing hard-deletion of referenced documents/registrations (safe if soft-purge `filePurgedAt` is always used, but blocks hard cleanup).
     - **No legacy backfill:** Pre-V11 `ACTION_REQUIRED` applications have 0 rows in `college_correction_requests` (acceptable under `UX-BD-11` legacy compatibility, provided code handles empty lists cleanly).
   - **Strategy:** Since `V11` is uncommitted and not applied to any persistent environment (`127.0.0.1:3306/acadlytic` is at `V10`), V11 can still be hardened (e.g., adding `version BIGINT NOT NULL DEFAULT 0`, adding cross-column target check or index `(college_id, target_type, resolution_status)`) before cutover, or kept additive + accompanied by a preflight callback.

---

### CB-02 — Structured Correction Lifecycle

1. **`DEFECT` — Creation and Read APIs are dead code:**
   - `StructuredCorrectionService.createForActionRequired` (`lines 39-87`), `getRequiredConditionalCategories` (`lines 220-230`), and `CorrectionRequestResponse` (`lines 10-44`) have **zero callers** across `backend/src/main/java`.
   - `CollegeReviewService.recordDecision()` (`lines 471-501`) only validates `reviewNotes` (`10..2000` chars) and transitions status without calling `createForActionRequired`.
   - `CollegeLifecycleService.onActionRequired()` (`lines 186-208`) outbox payload only sends `firstName`, `legalName`, `reviewNotes`, `actionRequiredCount` (no structured items).
2. **`PARTIALLY_IMPLEMENTED` — Lifecycle States (`OPEN`, `PENDING_REVIEW`, `ACCEPTED`, `REJECTED`, `CARRIED_FORWARD`):**
   - `CorrectionResolutionStatus.java:3-9` defines all 5 states.
   - `validateAndMarkResubmitted` (`lines 139-203`) transitions `OPEN`/`CARRIED_FORWARD` → `PENDING_REVIEW` and sets `addressedInRevisionId`; `resolveOnFinalDecision` (`lines 205-218`) sets `ACCEPTED` + `resolvedInRevisionId` on `APPROVE`, and `REJECTED` (preserving `IG-06`) on `REJECT`.
   - **Repeated cycle defect (`StructuredCorrectionService.java:51-64`):** `createForActionRequired` only queries `OPEN` and `PENDING_REVIEW` items, ignoring `CARRIED_FORWARD`. Thus an `ADDITIONAL_DOCUMENT` carried forward once could be duplicated in a 3rd cycle, and a previously `CARRIED_FORWARD` item won't be re-evaluated cleanly if not included in the duplicate check.
3. **`DEFECT` — `INFO_ISSUE` Allowlist & `hasTargetChanged()` mismatch:**
   - `ALLOWLISTED_INFO_TARGETS` (`StructuredCorrectionService.java:17-22`) includes `collegeName`, `collegeCode`, `accreditationDetails`, `establishedYear`, `INSTITUTIONAL_PROFILE`, `UNIVERSITY_AFFILIATION`, `CONTACT_AND_ADDRESS`, etc.
   - **Mismatch:** `CollegeRegistration.java:39-67` and `UpdateApplicationRequest.java:10-48` use `legalName` (missing from allowlist!), and do **not** have `collegeName`, `accreditationDetails`, or `establishedYear`; `collegeCode` is immutable during onboarding.
   - **Bypass:** `hasTargetChanged()` (`lines 232-254`) only compares `affiliatedUniversityName`/`UNIVERSITY_AFFILIATION` and address/contact fields (`CONTACT_AND_ADDRESS`), hitting `default -> true;` (`line 253`) for `collegeName`, `collegeCode`, `accreditationDetails`, `establishedYear`, and `INSTITUTIONAL_PROFILE` — silently accepting unchanged fields.
4. **`DEFECT` — `DOCUMENT_ISSUE` Identity, Superseded Docs & Resubmission Bypass:**
   - `validateInput` (`lines 98-111`) checks `collegeId`, `registrationId`, and `filePurgedAt == null`, but does **not** reject already-superseded docs (`supersededByDocumentId != null`) or non-null `targetDocumentCategory` (note `ReviewDecisionModal.tsx:206` sends `targetDocumentCategory` on `DOCUMENT_ISSUE`).
   - `CollegeOnboardingService.submitApplicationForReview` (`line 769`) passes `draftDocs` (including superseded docs) instead of `activeDocs` to `validateAndMarkResubmitted`.
   - `validateAndMarkResubmitted` (`lines 171-177`) checks `activeDocs.stream().anyMatch(d -> d.getFilePurgedAt() == null && !d.getId().equals(item.getTargetDocumentId()) && d.getDocumentCategory() != null)` — which matches **any** unrelated active document (e.g., an accepted mandatory doc)! Meanwhile `createCorrectionDraft()` (`CollegeOnboardingService.java:320-324`) does not carry forward `REJECTED` docs into `v+1`, so `targetStillRejected` is always `false` in `v+1`, effectively disabling `DOCUMENT_CORRECTION_REQUIRED`.
5. **`DEFECT` — `ADDITIONAL_DOCUMENT` Capacity & Duplicate Check:**
   - `validateInput` (`lines 131-134`) checks `distinctRequestedCategories + 2 > MAX_ACTIVE_DOCUMENTS` (`5`), ignoring already-uploaded optional active docs and existing `CARRIED_FORWARD` requests.
6. **`DEFECT` — Validation & Transaction Boundaries:**
   - `CorrectionRequestInput.java:6-14` lacks Bean Validation annotations (`@NotNull`, `@NotBlank`, `@Size(max=500/1000)`).
   - `SubmitApplicationRequest.java:5-7` and `CollegeOnboardingController.submitApplication` (`lines 149-154`) lack `@Valid` and `@Size(max=1000)` on `correctionExplanations` values; `StructuredCorrectionService.java:151-158` allows explanation keys for `DOCUMENT_ISSUE`/`ADDITIONAL_DOCUMENT` even though `lines 162-182` only consume explanations for `INFO_ISSUE`.
   - `StructuredCorrectionService` has no `@Transactional` annotation (relies on caller TX).

---

### CB-03 — Document Requirement Enforcement (`UX-BD-13`–`16`)

1. **`VERIFIED_EXISTING` (Frontend Visibility & Readiness Rules):**
   - `frontend/src/utils/documentRequirements.ts:8-137` implements 2 mandatory categories (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`) and 3 conditional categories (`INSTITUTION_REGISTRATION_PROOF`, `INSTITUTIONAL_AUTHORIZATION_LETTER`, `ADDITIONAL_SUPPORTING_DOCUMENT`). Unrequested/unuploaded conditional categories are hidden (`DocumentManagementSection.tsx:563-585`, `ApplicationStatusPage.tsx:388-392`); unrequested optional uploads do not inflate `requiredTotalCount` (`L111-115`).
2. **`DEFECT` — Backend Ignores Requested Conditional Categories in Checklist & Approval Gate:**
   - `CollegeOnboardingService.getMyApplication()` (`lines 141-150`) computes `requiredDocumentsUploaded` and `canSubmitForReview` from only the 2 mandatory categories.
   - `CollegeReviewService.recordDecision` `APPROVE` (`lines 555-602`) only checks the 2 mandatory categories + active uploaded docs; `structuredCorrectionService.getRequiredConditionalCategories(...)` is **never called**. Frontend `assessDocumentReadiness` (`ReviewDocumentListCard.tsx:97-195`) has the same gap.
3. **`PARTIALLY_IMPLEMENTED` — Frontend UX-BD-13–16 Edge Cases:**
   - `documentRequirements.ts:50-58, 79-84`: `requestedAdditionalSet` ignores `resolutionStatus` (includes historical `ACCEPTED`/`REJECTED`), while `hasOpenAdditionalRequests` checks `OPEN || REJECTED` and omits `CARRIED_FORWARD`.
   - `OnboardingStatusPage.tsx:299-304` and `ApplicationStatusPage.tsx:345-350` compute `mandatoryDocsCount` via raw `activeDocuments.filter(...).length` (counting `REJECTED` docs) instead of `docReqs.mandatoryUploadedCount`.
   - `RequiredCorrectionsPage.tsx:995-1000` omits `allowedCategories` on `<DocumentUploadModal>`; `OnboardingStatusPage.tsx:806-813` omits `corrections` on A3 `<DocumentManagementSection>`; `DocumentManagementSection.tsx:402` omits `isEmailVerified` on `Replace`/`Delete` buttons.

---

### CB-04 — College Owner Correction & Resubmission (`A1`–`A4`)

1. **`MISSING` — `GET /api/v1/college-registrations/my-application` does not return `correctionRequests`:**
   - `MyApplicationResponse.java:10-18` has 7 fields and omits `correctionRequests`. `CollegeOnboardingService.getMyApplication()` (`lines 112-203`) never queries `CollegeCorrectionRequestRepository`. Thus `StructuredCorrectionTasksCard.tsx:86-88` returns `null` and `RequiredCorrectionsPage.tsx` falls back to legacy free-text guidance.
2. **`DEFECT` — Draft Correction Progress Indicators Do Not Reflect Draft Work:**
   - `RequiredCorrectionsPage.tsx:351-364` and `StructuredCorrectionTasksCard.tsx:103-105, 182-188` compute progress strictly from `resolutionStatus === 'ACCEPTED' || 'PENDING_REVIEW'`. Because backend keeps items `OPEN` / `CARRIED_FORWARD` until `POST /submit`, completing profile edits or uploading replacement/additional documents in a draft leaves all A4 counters at **`0 of N (0%)` / `Open`**.
3. **`DEFECT` — `applicant_explanation` is Ephemeral & Dropped on Overview:**
   - `correctionExplanations` lives only in React state (`RequiredCorrectionsPage.tsx:72-74`, `OnboardingStatusPage.tsx:74`) and is lost on refresh/navigation (`UpdateApplicationRequest.java` has no explanation field).
   - `OnboardingStatusPage.tsx:276` calls `submitApplication(undefined, ...)`, dropping `correctionExplanations` even if entered.
4. **`DEFECT` — Resubmission Eligibility & Submit Modal Error Handling:**
   - Because `checklist.canSubmitForReview` ignores structured corrections, `"Resubmit for Review"` is enabled even with unresolved tasks, causing `400` errors on submit.
   - `RequiredCorrectionsPage.tsx:288-294`, `OnboardingStatusPage.tsx:280-286`, and `ApplicationStatusPage.tsx:286-292` render `actionError` behind the still-open `SubmitApplicationModal` (and `SubmitApplicationModal.tsx:44-62` hardcodes 3 green checkmarks ignoring `checklist`).
5. **`VERIFIED_EXISTING` — Read-Only Submitted State & Resubmission Limits:**
   - `isDraftEditable` and `isApplicationFrozenInReview` (`useOnboarding.ts:22-64`) properly enforce read-only UI while `PENDING`; backend `actionRequiredCount < 10` and `resubmissionCount < 3` limits are enforced.

---

### CB-05 — Super Admin Approval & Decision Lifecycle

1. **`VERIFIED_EXISTING` — Document-Level `ACCEPT` / `REJECT` Isolation & Locking:**
   - `CollegeReviewService.recordDocumentDecision` (`lines 748-968`) retries up to 3x on `PessimisticLockingFailureException`, locks `College` → `CollegeRegistrationDocument`, enforces `doc.getRegistrationId().equals(submittedRevision.getId())`, validates `expectedDocumentVersion` (`409 STALE_DOCUMENT_VERSION`) with idempotency, appends `CollegeDocumentReview`, and **does not mutate `College.version` or `College.approvalStatus`**.
2. **`DEFECT` — `REQUEST_ACTION` & `APPROVE` Gaps:**
   - `REQUEST_ACTION` (`CollegeReviewService.java:471-501`) requires `reviewNotes` (`10..2000` chars) and ignores `correctionRequests[]`.
   - `APPROVE` (`lines 531-624`) checks only 2 mandatory categories + active uploaded docs, ignoring requested conditional categories from `StructuredCorrectionService`.
   - `REJECT` (`lines 502-530`) discards `reviewNotes` (only persists `rejectionReason`), whereas `ReviewDecisionModal.tsx` implies `notes` are recorded in audit history.
3. **`VERIFIED_EXISTING` — Optimistic Locking & `IG-06` Final Resolution:**
   - `recordDecision` enforces `expectedVersion` (`409 STALE_APPLICATION_VERSION`), runs `@Transactional` with `AuditEvent` and `OutboxEmail`, and calls `structuredCorrectionService.resolveOnFinalDecision` (`APPROVE` → `ACCEPTED`, `REJECT` → `REJECTED`).

---

### CB-06 — B1 Approval Queue Metrics, Filters & B2 Detail Gaps

1. **`PARTIALLY_IMPLEMENTED` — B1 Global Summary Metrics:**
   - `SuperAdminDashboardService.getSummary()` (`lines 28-52`) supplies `pendingApprovals` (`Awaiting Review`) and `actionRequiredApplications` (`Action Required Follow-ups`).
   - **Missing:** `Ready for Decision` and `Needs Document Review` metrics (currently `—` placeholders in `SuperAdminReviewQueuePage.tsx:204-247`). Also `CollegeRepository.countPendingAdminInvitations()` (`lines 98-106`) still counts `c.pendingAdminUserId` which V10 cleared to `NULL`.
2. **`PARTIALLY_IMPLEMENTED` — B1 Per-Application Info & Server-Side Filtering:**
   - `CollegeReviewService.getPendingReviewQueue` (`lines 145-274`) avoids N+1 (5 bounded batch queries) and supports `search`, `from`, `to`, `sort`, `page`, `size`.
   - **Missing:**
     - `ReviewQueueItemResponse` (`lines 10-23`) lacks `acceptedDocCount`, `pendingDocCount`, `rejectedDocCount`, `requiredDocCount`, `isReadyForApproval`, `affiliatedUniversityName` (even though `allDocs` is already loaded in `lines 223-242`!).
     - `CollegeRegistrationRepository.findPendingReviewQueue` (`lines 22-46`) hardcodes `PENDING` status and only searches `cr.legalName` and `c.code` (omitting `adminEmail` despite B1's placeholder `"Search colleges by name, code, or owner email..."`).
     - No server-side `status`, `documentReadiness`, or `revisionStage` filter parameters.
3. **`PARTIALLY_IMPLEMENTED` — B2 Detail Response (`CollegeReviewDetailResponse`):**
   - `CollegeReviewService.getReviewDetail` (`lines 282-365`) throws `409 APPLICATION_NOT_AWAITING_REVIEW` for non-`PENDING` colleges (blocking read-only inspection of `ACTION_REQUIRED`, `APPROVED`, `REJECTED`).
   - `CollegeReviewDetailResponse.java:8-15` omits `correctionRequests` (`List<CorrectionRequestResponse>`).
   - `ReviewHistoryItemResponse.java:10-22` omits `reviewerEmail`/`reviewerName`, document counts, and snapshot details.
   - `RawReviewAdminUserResponse` omits `phone` and boolean `emailVerified`.

---

### CB-07 — B3 / B4 Functional Integration

1. **`VERIFIED_EXISTING` (Local B3 → B4 Handoff & Non-Mutation):**
   - `DocumentPreviewReviewModal.tsx:141-167` validates `rejectionReason.trim().length >= 10`, closes B3 without mutating document/application state, and passes a `DOCUMENT_ISSUE` `StructuredCorrectionDraftItem` to `CollegeReviewDetailPage.handlePrepareReplacement` (`lines 85-102`), which deduplicates by `targetDocumentId` and opens `ReviewDecisionModal` (`REQUEST_ACTION`).
   - Cancel/`X`/backdrop/`Escape` do not submit mutations.
2. **`DEFECT` — B4 Payload, Validation & Cache Invalidation Mismatches:**
   - `ReviewDecisionModal.tsx:454, 470` marks `notes` optional (`0` chars), while backend `CollegeReviewService.java:472-479` rejects `reviewNotes < 10` chars with `400 VALIDATION_ERROR`.
   - `StructuredCorrectionBuilder.tsx:35` sends `'legalName'`, which backend `ALLOWLISTED_INFO_TARGETS` rejects.
   - `StructuredCorrectionBuilder.tsx` does not check `documents.length + addedAdditionalDocs <= 5`.
   - `useRecordDecision` (`useCollegeReview.ts:49-54`) does not invalidate `queryKeys.colleges.dashboardSummary()`, leaving B1 summary cards stale for up to 2 minutes (`App.tsx:26`).
3. **`DEFECT` — B3 Issue Reason Checkboxes & Notes Persistence:**
   - Toggling any checkbox in `DocumentPreviewReviewModal.tsx:938-952, 1020-1034` overwrites `rejectionReason`, wiping custom text; switching between `REQUEST_REPLACEMENT` and `REJECT` does not clear `selectedIssueIds`/`rejectionReason`/`notes`.
   - B3 `REJECT` `notes` (`L432`) and B4 `REJECT` `reviewNotes` (`CollegeReviewService.java:502-530`) are silently discarded by the backend.

---

### CB-08 — Security & Data Integrity

1. **`VERIFIED_EXISTING` (Tenant & Revision Boundaries):**
   - `CollegeReviewController` enforces `@PreAuthorize("hasRole('SUPER_ADMIN')")`; `CollegeAccessGuard.requireRestrictedOnboardingAccess()` restricts onboarding to `Role.COLLEGE_OWNER`.
   - Document review, download, delete, and replacement enforce `collegeId` and `registrationId` ownership (`CollegeReviewService.java:829-842`, `CollegeOnboardingService.java:482-540, 633, 669`).
2. **`DEFECT` — Critical Post-V10 Abandoned Registration Cleanup Bug:**
   - `CollegeLifecycleService.cleanupAbandonedRegistrations()` (`lines 446-456`) queries `collegeRepository.findAbandonedRegistrations(..., Role.COLLEGE_ADMIN, ...)` (`line 450`), whereas `CollegeRegistrationService.registerInternal()` (`line 171`) assigns `Role.COLLEGE_OWNER`. Scheduled archival/purging silently matches zero new unverified registrations.
3. **`PARTIALLY_IMPLEMENTED` — Defense-in-Depth & Concurrency Gaps:**
   - `CollegeOnboardingController` (`lines 41-156`) has no class/method `@PreAuthorize("hasRole('COLLEGE_OWNER')")` annotation (relies solely on `CollegeAccessGuard`).
   - `CollegeRegistration` (`lines 21-110`) and `CollegeCorrectionRequest` (`lines 6-64`) lack `@Version`, and `UpdateApplicationRequest` / `SubmitApplicationRequest` carry no `expectedVersion` (two open owner tabs can overwrite/submit sequentially without `409`).
   - `CollegeOnboardingController.java:125` and `CollegeReviewController.java:104` interpolate `download.filename()` into `Content-Disposition` without stripping `"`, `;`, `\r`, `\n`.
   - `StructuredCorrectionService.validateInput` (`lines 102-106`) does not reject superseded documents (`supersededByDocumentId != null`).

---

### CB-09 — Remaining Targeted UI Corrections

1. **`DEFECT` — `ReviewDecisionPanel.tsx:127` Disables `Reject` on Final Revision:**
   - `disabled={disabled || isFinalRevision || !hasValidVersion}` disables `Reject` whenever `resubmissionCount >= 3`, preventing permanent rejection from the UI despite explicit support in `ReviewDecisionModal.tsx:151-152, 372-395` and `CollegeReviewService.java:512`.
2. **`DEFECT` — B4 Single-Line Inputs & Misleading Counts (`StructuredCorrectionBuilder.tsx`, `ReviewDecisionModal.tsx`):**
   - `Issue Reason *` in all 3 sections (`L264-272`, `L425-433`, `L535-543`) and `Requested Change / Instructions *` (`L278-286`) use `<input type="text">` instead of multiline `<textarea>`, clipping long reasons.
   - Green `"N corrections prepared"` / `"N structured corrections ready"` badges render even when `reason`/`instructions` are empty.
   - `"Send Action Request"` (`L504`) stays enabled with 0/invalid items and shows `correctionValidation` above the fold while scrolled; `rejectionReason` `maxLength={1000}` (`L437`) is tighter than backend `2000`.
   - Populated `INFO_ISSUE` does not display the college's current value; populated `ADDITIONAL_DOCUMENT` does not show upload status or 5-doc limit warning; disabled `"Add ..."` buttons lack tooltips/helper text.
3. **`DEFECT` — B1 & B2 Table Responsiveness (`ReviewQueueTable.tsx`, `ReviewDocumentListCard.tsx`):**
   - `ReviewQueueTable.tsx:166-262` (`md:block overflow-x-auto`) pushes the non-sticky `Action` column off-screen on `768px–1279px` viewports.
   - `ReviewDocumentListCard.tsx:404-535` (`w-full table-fixed`, `14%` columns) squeezes `"Mandatory"`, `DocumentStatusBadge` (`"Pending Verification"` lacks `whitespace-nowrap` in `DocumentStatusBadge.tsx:50`), and `"Review ->"` at `1280px` inside `lg:col-span-8`. Mobile cards (`L538-617`) omit `Replaces #...` and `Integrity lockout` indicators.
4. **`DEFECT` — B3 Image Zoom, Responsive Cards & Submission Lock (`DocumentPreviewReviewModal.tsx`):**
   - Image zoom (`L647, L701-707`) uses CSS `transform: scale(...)` which clips zoomed edges outside scroll bounds.
   - `sm:grid-cols-3` action cards (`L848`) squeeze at `1024px`.
   - `Escape` (`L187-194`) and backdrop click (`L481`) are not blocked while `isSubmittingDecision` is true.
5. **`DEFECT` — A4 Empty Filter Pills (`StructuredCorrectionTasksCard.tsx:194-220`):**
   - 0-count filter tabs remain clickable and show blank space.

---

## 4. Exact Affected Source Files & API Contracts

### Backend Files
- **Migration:** `backend/src/main/resources/db/migration/V11__structured_correction_requests.sql` (+ new `V11` preflight callback under `modules/colleges/migration/`)
- **Entities:** `CollegeCorrectionRequest.java`, `CollegeRegistration.java` (add `@Version` if optimistic locking added for owner drafts)
- **DTOs:** `ReviewDecisionRequest.java` (add `@Valid List<CorrectionRequestInput> correctionRequests`), `CorrectionRequestInput.java` (add Bean Validation), `CorrectionRequestResponse.java`, `MyApplicationResponse.java` (add `correctionRequests`), `CollegeReviewDetailResponse.java` (add `correctionRequests`), `ReviewQueueItemResponse.java` (add `affiliatedUniversityName`, `acceptedDocCount`, `pendingDocCount`, `rejectedDocCount`, `requiredDocCount`, `isReadyForApproval`), `SuperAdminDashboardSummaryResponse.java` (add `readyForDecisionCount`, `needsDocumentReviewCount`), `ReviewHistoryItemResponse.java` (add `reviewerEmail`), `SubmitApplicationRequest.java` (add `@Valid` / `@Size`), `UpdateApplicationRequest.java` (optional `correctionExplanations` + `expectedVersion`)
- **Repositories:** `CollegeCorrectionRequestRepository.java`, `CollegeRegistrationRepository.java` (queue filters + email search + summary counts), `CollegeRepository.java` (fix `Role.COLLEGE_OWNER` in `findAbandonedRegistrations`, fix `countPendingAdminInvitations`)
- **Services:** `StructuredCorrectionService.java`, `CollegeReviewService.java`, `CollegeOnboardingService.java`, `CollegeLifecycleService.java`, `SuperAdminDashboardService.java`
- **Controllers:** `CollegeReviewController.java`, `CollegeOnboardingController.java` (`@PreAuthorize("hasRole('COLLEGE_OWNER')")`, safe `Content-Disposition`)

### Frontend Files
- `frontend/src/types/index.ts`, `frontend/src/utils/documentRequirements.ts`, `frontend/src/schemas/reviewSchema.ts`
- `frontend/src/services/reviewService.ts`, `frontend/src/services/onboardingService.ts`, `frontend/src/hooks/useCollegeReview.ts`
- `frontend/src/pages/OnboardingStatusPage.tsx`, `ApplicationStatusPage.tsx`, `RequiredCorrectionsPage.tsx`, `VerificationDocumentsPage.tsx`
- `frontend/src/components/onboarding/StructuredCorrectionTasksCard.tsx`, `DocumentManagementSection.tsx`, `SubmitApplicationModal.tsx`
- `frontend/src/pages/admin/SuperAdminReviewQueuePage.tsx`, `CollegeReviewDetailPage.tsx`
- `frontend/src/components/review/ReviewQueueTable.tsx`, `ReviewQueueFilterBar.tsx`, `ReviewDocumentListCard.tsx`, `DocumentPreviewReviewModal.tsx`, `ReviewDecisionModal.tsx`, `StructuredCorrectionBuilder.tsx`, `ReviewDecisionPanel.tsx`, `DocumentStatusBadge.tsx`

---

## 5. Existing Functionality That Can Be Reused

- `V11__structured_correction_requests.sql` schema, `CollegeCorrectionRequest` entity, `CorrectionResolutionStatus` / `CorrectionTargetType` enums, and `CollegeCorrectionRequestRepository`.
- `StructuredCorrectionService.java` skeleton (cycle resolution, `resolveOnFinalDecision`, `getRequiredConditionalCategories`).
- `CollegeReviewService.recordDocumentDecision` pessimistic locking, `STALE_DOCUMENT_VERSION` idempotency, and append-only `CollegeDocumentReview` audit trail.
- `CollegeReviewService.getPendingReviewQueue` O(1) batch-loading pattern (no N+1).
- `frontend/src/utils/documentRequirements.ts` (`computeDocumentRequirements`) as the single source of truth for `UX-BD-13`–`16`.
- `DocumentPreviewReviewModal` → `CollegeReviewDetailPage.handlePrepareReplacement` → `ReviewDecisionModal` state handoff and deduplication.

---

## 6. Material Gaps & Proposed Corrections

1. **Wire `ReviewDecisionRequest` → `CollegeReviewService.recordDecision` → `StructuredCorrectionService`:** Add `@Valid List<CorrectionRequestInput> correctionRequests` to `ReviewDecisionRequest.java`; invoke `structuredCorrectionService.createForActionRequired(...)` inside `REQUEST_ACTION`; include structured items in `AuditEvent` metadata and `CollegeLifecycleService.onActionRequired` outbox payload.
2. **Fix `StructuredCorrectionService` Validation & Cycle Logic:**
   - Replace `collegeName` with `legalName` in `ALLOWLISTED_INFO_TARGETS`; align editable fields (`affiliatedUniversityName`, `addressLine1/2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `websiteUrl`, `legalName`, plus section tokens) and implement real field-by-field comparison in `hasTargetChanged()` (remove `default -> true`).
   - Fix `DOCUMENT_ISSUE`: reject `supersededByDocumentId != null` at creation; pass `activeDocs` (not `draftDocs`) from `CollegeOnboardingService.submitApplicationForReview`; verify replacement via `d.getReplacesDocumentId().equals(targetDocId)` OR active non-rejected doc in the same category (and carry forward or reference prior `REJECTED` doc metadata accurately).
   - Fix `ADDITIONAL_DOCUMENT` capacity check to count `existingActiveOptionalDocs + carriedForwardAdditionalCategories + newAdditionalCategories <= 5` (with 2 mandatory slots).
   - Include `CARRIED_FORWARD` in duplicate checks across cycles.
3. **Expose `correctionRequests` & Enforce Conditional Docs:**
   - Populate `correctionRequests` in `MyApplicationResponse` and `CollegeReviewDetailResponse` (plus `reviewerEmail` in `ReviewHistoryItemResponse`).
   - Enforce `structuredCorrectionService.getRequiredConditionalCategories(collegeId)` in both `CollegeOnboardingService.getMyApplication()` (`canSubmitForReview`) and `CollegeReviewService.recordDecision` (`APPROVE`), plus frontend `assessDocumentReadiness`.
4. **Fix Draft Progress & Explanation Persistence (`A4`):**
   - Compute A4 task completion in `StructuredCorrectionTasksCard` / `RequiredCorrectionsPage` from **actual draft state** (profile field changed or `clarificationAllowed` explanation entered for `INFO_ISSUE`; non-rejected replacement/new doc uploaded in draft for `DOCUMENT_ISSUE` / `ADDITIONAL_DOCUMENT`) in addition to `PENDING_REVIEW`/`ACCEPTED`.
   - Persist `applicant_explanation` on draft save (`PUT /my-application`) or `POST /my-application/explanations`, and fix `OnboardingStatusPage.tsx:276` to forward `correctionExplanations`.
5. **B1 Queue Metrics, Per-Row Readiness & Server-Side Filters (`CB-06`):**
   - Extend `SuperAdminDashboardSummaryResponse` with `readyForDecisionCount` and `needsDocumentReviewCount` (computed server-side across `PENDING` applications).
   - Extend `ReviewQueueItemResponse` with `acceptedDocCount`, `pendingDocCount`, `rejectedDocCount`, `requiredDocCount`, `isReadyForApproval`, `affiliatedUniversityName` (reusing already-loaded `allDocs`).
   - Extend `findPendingReviewQueue` search to include `adminEmail` / `adminName`, and add server-side `status`, `documentReadiness`, and `revisionStage` filters.
6. **Security & Lifecycle Fixes (`CB-08`):**
   - Fix `CollegeLifecycleService.cleanupAbandonedRegistrations()` to query `Role.COLLEGE_OWNER`.
   - Add `@PreAuthorize("hasRole('COLLEGE_OWNER')")` on `CollegeOnboardingController`.
   - Sanitize `download.filename()` in `Content-Disposition` headers.
   - Add `@Version` to `CollegeRegistration` and `CollegeCorrectionRequest` (optional `expectedVersion` on owner draft/submit).
7. **Targeted UI Corrections (`CB-09`):**
   - Fix `ReviewDecisionPanel.tsx:127` so `Reject` remains enabled on `resubmissionCount >= 3` (permanent rejection).
   - Convert B4 `Issue Reason` and `INFO_ISSUE` `Instructions` to `<textarea>` with DB char limits (`500`/`1000`), show current field values & 5-doc limit warnings, and gate green `"ready"` badges on valid non-empty items.
   - Fix B1 sticky `Action` column / `lg:table`, B2 column widths + `DocumentStatusBadge` `whitespace-nowrap`, B3 zoom layout sizing + submission lock, and B3 checkbox append/preserve behavior.

---

## 7. Genuine Business Decisions Requiring Project-Owner Approval

1. **`BD-R1-01` — `REQUEST_ACTION` `reviewNotes` Requirement:** When structured `correctionRequests[]` are provided, should `reviewNotes` ("Additional General Instructions") become **optional** on the backend (requiring `10..2000` chars only if non-blank, matching the current B4 modal UI), or remain **mandatory (`>= 10` chars)**? *(Recommended: Optional when `correctionRequests[]` is non-empty; mandatory `>= 10` chars only for legacy/fallback).*
2. **`BD-R1-02` — `INFO_ISSUE` Editable Field Scope:** `StructuredCorrectionService.ALLOWLISTED_INFO_TARGETS` lists `collegeName`, `accreditationDetails`, and `establishedYear`, which do not exist on `CollegeRegistration` / `UpdateApplicationRequest` (which use `legalName` instead). Should we align the allowlist strictly to existing `CollegeRegistration` fields (`legalName` + contact/address/university fields), or add `accreditationDetails` and `establishedYear` to the registration schema/form? *(Recommended: Align to existing `CollegeRegistration` fields + `legalName` in Round 1 to avoid unnecessary schema expansion).*
3. **`BD-R1-03` — B1 Approval Queue Status Filter Scope & B2 Non-`PENDING` Access:** Should the B1 Approval Queue `status` filter and B2 detail page remain scoped to active reviewable applications (`PENDING` + `ACTION_REQUIRED`), or also allow inspecting `APPROVED` and `REJECTED` applications from the queue? *(Recommended: Support `PENDING`, `RESUBMITTED` [filter on `PENDING` with `resubmissionCount > 0`], `ACTION_REQUIRED`, and `REJECTED` [non-permanent/recent] in B1, and allow read-only B2 inspection for `ACTION_REQUIRED` / `APPROVED` / `REJECTED`).*
4. **`BD-R1-04` — Draft Persistence of `applicant_explanation`:** Should `PUT /api/v1/college-registrations/my-application` persist `correctionExplanations` in `college_correction_requests.applicant_explanation` while in draft so progress survives page refresh/navigation? *(Recommended: Yes, persist draft explanations on `PUT /my-application`).*
5. **`BD-R1-05` — `REJECT` Application `reviewNotes` Persistence:** Should `CollegeReviewService.recordDecision` (`REJECT`) persist optional `reviewNotes` alongside `rejectionReason` (or remove the `Reviewer Notes` input from B4 `REJECT` mode)? *(Recommended: Persist optional `reviewNotes` on `REJECT` in `submittedRevision.reviewNotes` and audit metadata).*

---

## 8. Consolidated Implementation Order & Dependencies

1. **Phase 1 — Migration & DTO/Schema Foundation (`CB-01`, `CB-08`):**
   - Harden `V11__structured_correction_requests.sql` (add `version` on `college_correction_requests`, add `V11` preflight callback; optionally add `VERSION` on `CollegeRegistration`).
   - Update `ReviewDecisionRequest`, `CorrectionRequestInput`, `SubmitApplicationRequest`, `MyApplicationResponse`, `CollegeReviewDetailResponse`, `ReviewQueueItemResponse`, `SuperAdminDashboardSummaryResponse`, `ReviewHistoryItemResponse`.
2. **Phase 2 — Backend Core Logic, Lifecycle & Security (`CB-02`, `CB-03`, `CB-05`, `CB-08`):**
   - Fix `StructuredCorrectionService` (`ALLOWLISTED_INFO_TARGETS`, `hasTargetChanged()`, `DOCUMENT_ISSUE` superseded/replacement checks, `ADDITIONAL_DOCUMENT` capacity with `CARRIED_FORWARD`).
   - Wire `CollegeReviewService.recordDecision` (`REQUEST_ACTION` → `createForActionRequired`; `APPROVE` → `getRequiredConditionalCategories`; `REJECT` → `reviewNotes`; outbox/audit metadata).
   - Wire `CollegeOnboardingService.getMyApplication` (`correctionRequests` + conditional checklist) and `submitApplicationForReview` (`activeDocs`), plus draft `correctionExplanations` persistence.
   - Fix `CollegeLifecycleService.cleanupAbandonedRegistrations` (`Role.COLLEGE_OWNER`), `CollegeOnboardingController` `@PreAuthorize`, and `Content-Disposition` sanitization.
3. **Phase 3 — Backend Queue Metrics, Filters & Detail APIs (`CB-06`):**
   - Update `SuperAdminDashboardService` (`readyForDecisionCount`, `needsDocumentReviewCount`, fix `countPendingAdminInvitations`).
   - Update `CollegeReviewService.getPendingReviewQueue` & `CollegeRegistrationRepository` (search `adminEmail`, status/readiness/revision filters, per-row doc counts).
   - Allow read-only `getReviewDetail` for non-`PENDING` statuses (per `BD-R1-03`) and populate `correctionRequests` + `reviewerEmail`.
4. **Phase 4 — Frontend Integration & Targeted UI Corrections (`CB-03`, `CB-04`, `CB-06`, `CB-07`, `CB-09`):**
   - Align `types/index.ts`, `documentRequirements.ts`, `reviewSchema.ts`, `reviewService.ts`, `useCollegeReview.ts` (invalidate `dashboardSummary`).
   - Fix `ReviewDecisionPanel.tsx:127` (`Reject` enabled on final revision), `StructuredCorrectionBuilder.tsx` (multiline `<textarea>`, `legalName`, current field values, 5-doc warning, accurate counts), `ReviewDecisionModal.tsx` (notes/validation/limits), and `DocumentPreviewReviewModal.tsx` (checkbox append, zoom bounds, submit lock).
   - Update `SuperAdminReviewQueuePage.tsx`, `ReviewQueueFilterBar.tsx`, `ReviewQueueTable.tsx`, `ReviewDocumentListCard.tsx`, `DocumentStatusBadge.tsx`.
   - Update `RequiredCorrectionsPage.tsx`, `StructuredCorrectionTasksCard.tsx`, `OnboardingStatusPage.tsx`, `ApplicationStatusPage.tsx`, `SubmitApplicationModal.tsx` (draft progress calculation, explanation persistence, `allowedCategories`, error visibility).
5. **Phase 5 — Focused Verification & Controlled Cutover** (see §§9–10).

---

## 9. Minimal Focused Verification Matrix

Run in isolated **Testcontainers MySQL 8.0.36** (`Flyway V1–V11`) and **Vitest**; defer full-project regression to Phase 13.

| Group | Scenarios Covered | Target Suite |
| :--- | :--- | :--- |
| **G1: V11 Migration & Cutover** | `V1`–`V10` seed → `V11` migrate; 5-category `chk_crd_category`; `college_correction_requests` constraints; legacy `ACTION_REQUIRED` compatibility. | `V11StructuredCorrectionMigrationTest` (Testcontainers) |
| **G2: Structured Correction Lifecycle & Gates** | `REQUEST_ACTION` creates `INFO_ISSUE` / `DOCUMENT_ISSUE` / `ADDITIONAL_DOCUMENT`; min-1 validation; allowlist + `hasTargetChanged()`; duplicate & 5-doc capacity checks; repeated cycle `CARRIED_FORWARD`; `APPROVE` blocked until conditional docs `ACCEPTED`; `IG-06` on `REJECT`; atomic TX + outbox + `STALE_APPLICATION_VERSION`. | `StructuredCorrectionWorkflowIntegrationTest` (Testcontainers) |
| **G3: Owner Draft, Resubmission & Security** | `GET /my-application` returns `correctionRequests`; `PUT` persists draft explanations; `POST /submit` enforces `DOCUMENT_ISSUE` replacement + `ADDITIONAL_DOCUMENT` + `INFO_ISSUE` change/explanation; cross-tenant/cross-revision `403`/`400`; `cleanupAbandonedRegistrations` matches `Role.COLLEGE_OWNER`. | `CollegeOnboardingIntegrationTest` (extended, Testcontainers) |
| **G4: B1 Queue Metrics & Filters** | Global `Ready for Decision` / `Needs Document Review` counts; per-row doc readiness; server-side `search` (name/code/email), `status`, `documentReadiness`, `revisionStage` filters + pagination. | `SuperAdminReviewQueueIntegrationTest` (Testcontainers) |
| **G5: Frontend B1–B4 & A1–A4 Integration** | B3 Request Replacement → B4 `Prepare Correction` deduplication & cancel non-mutation; `Reject` enabled on `resubmissionCount >= 3`; A4 draft progress calculation; `UX-BD-13`–`16` conditional visibility; `npx tsc -b`. | `super-admin-review.test.tsx`, `onboarding-dashboard.test.tsx`, `npx tsc -b` |

---

## 10. V11 Migration & Controlled Cutover Prerequisites

1. **Commit & Freeze Working Tree:** Review and finalize all uncommitted `V11` and `StructuredCorrectionService` changes before cutover.
2. **Preflight & Backup:** Take a full logical backup (`mysqldump --single-transaction`) of `127.0.0.1:3306/acadlytic` (currently at `V10`) before running `V11` against any persistent environment.
3. **Zero-Downtime / Maintenance Window:** Because `V11` executes non-atomic MySQL DDL (`DROP CHECK`, `ADD CONSTRAINT`, `CREATE TABLE`), stop the running V10 backend before applying `V11`, verify `flyway_schema_history` shows `V11` `success = 1`, then start the V11 backend.
4. **Post-Cutover Smoke Check:** Verify existing `V10` `ACTION_REQUIRED` applications remain readable and resubmittable (`UX-BD-11`), and verify `cleanupAbandonedRegistrations` only archives genuinely abandoned `COLLEGE_OWNER` registrations.

---

## 11. Explicit Scope Exclusions

- No changes to `APP-UI-02`, `APP-UI-04`, `APP-UI-05`, or `Phase 05` features.
- No broad visual redesign of approved `A1`–`A4` or `B1`–`B4` desktop, Dark Mode, or Mobile layouts.
- No edits to `ACADLYTIC_MASTER_CONTEXT.md` or ADR documents during Round 1 implementation planning.
- No full-project regression test suite execution until Phase 13.

---

## 12. Non-Mutation Confirmation

Confirmed: During this inspection and planning task, **no application source code, no migration files, no Master Context/ADR documents, and no database (`127.0.0.1:3306/acadlytic`) were modified or mutated**, and no test suites were executed. The only file created is this report at `docs/ui-refinement/internal-application/Acadlytic_Round_1_Consolidated_Backend_Inspection_and_Implementation_Plan_v1.0.md`.
