# Acadlytic — Round 1 Failed Frontend Tests & Manual Verification Inventory v1.0

**Scope:** `APP-UI-01` + `APP-UI-03`  
**Date:** 2026-12-02  
**Sources Inspected (Read-Only):**
- `frontend/src/test/onboarding-dashboard.test.tsx` (27 failed tests) — failure log `task-1107.log`
- `frontend/src/test/super-admin-review.test.tsx` (32 failed tests) — failure log `task-1108.log`
- `frontend/src/routes/index.tsx` and current A1–A4 / B1–B4 UI components

> [!NOTE]
> Per instructions, **no test suites were re-executed** and **no source code, test files, database schemas, Master Context, or ADRs were modified**. Every failure message below is taken verbatim from the previously generated Vitest failure logs (`task-1107.log` and `task-1108.log`).

---

## 1. Executive Summary & Classification Breakdown

Across the two legacy frontend test suites, **59 tests failed** after the A1–A4 (College Owner Onboarding) and B1–B4 (Super Admin Review) UI/workflow redesigns:

| Suite | Failed Tests | Passed Tests | Obsolete UI Selector | Intentionally Changed Workflow | Outdated API Contract / Fixture | Actual Functional Defect | Requires Further Verification |
|---|---:|---:|---:|---:|---:|---:|---:|
| `onboarding-dashboard.test.tsx` | 27 | 12 | 11 | 16 | 0 | 0 | 0 |
| `super-admin-review.test.tsx` | 32 | 16 | 29 | 3 | 0 | 0 | 0 |
| **Total** | **59** | **28** | **40** | **19** | **0** | **0** | **0** |

> [!IMPORTANT]
> Selector failures in legacy tests **do not prove** that the underlying browser functionality works. The **16 consolidated manual verification scenarios (`MV-01`–`MV-16`)** below allow the project owner to verify every affected workflow end-to-end in the live browser without repeating duplicate checks.

---

## 2. Consolidated Manual Verification Scenarios (`MV-01` – `MV-16`)

### `MV-01` — College Owner: Initial Draft Overview, Unverified Email & Checklist Readiness
- **Route:** `/onboarding-status` and `/onboarding-status/application-status`
- **Requires:** Browser testing (plus API verification for email resend).
- **Steps:**
  1. Log in as a `COLLEGE_OWNER` whose email is unverified (`DRAFT` / `PENDING` v1).
  2. Open `/onboarding-status`; verify the welcome/status banner, college name/code, and unverified email warning with **Resend Verification** action.
  3. Confirm document upload and submission are gated until email is verified.
  4. Verify email, reload `/onboarding-status/application-status`, and confirm all checklist prerequisites show completed and **Submit Application** is unlocked.
- **Expected Result:** Status banner reflects draft state; email verification gate blocks premature submission; once verified + profile + mandatory docs are complete, submission is enabled.

### `MV-02` — College Owner: Frozen-in-Review Lock State
- **Route:** `/onboarding-status` and `/onboarding-status/institution`
- **Requires:** Browser testing.
- **Steps:**
  1. Log in as a `COLLEGE_OWNER` whose application has been submitted (`submittedForReviewAt != null`, `isDraft = false`, `status = PENDING`).
  2. Visit `/onboarding-status` and `/onboarding-status/institution`.
- **Expected Result:** Frozen/under-review banner is shown; **Edit Profile**, **Upload Document**, **Replace**, and **Delete** controls are disabled or hidden.

### `MV-03` — College Owner: Institutional Profile Display & Edit Profile Modal
- **Route:** `/onboarding-status/institution`
- **Requires:** Browser testing + API testing (`PUT /api/v1/college-registrations/my-application`).
- **Steps:**
  1. Navigate to `/onboarding-status/institution` on an editable draft.
  2. Verify full institutional address, phone, website, affiliated university, and immutable college code are displayed.
  3. Click **Edit Profile**, confirm the modal is pre-filled and College Code is read-only/disabled.
  4. Modify a field (e.g., legal name or phone) and save; verify `PUT` succeeds (`expectedDraftVersion` increments) and UI updates.
  5. Submit invalid data (e.g., blank required field) to confirm inline/server validation errors display inside the modal.
- **Expected Result:** Profile displays accurately; edits persist without mutating immutable college code; server validation errors render clearly.

### `MV-04` — College Owner: Active Documents Table, 5-Doc Limit, Download & Delete
- **Route:** `/onboarding-status/institution` (or `/onboarding-status/documents`)
- **Requires:** Browser testing + API testing (`GET` / `DELETE /documents/{id}`).
- **Steps:**
  1. Open `/onboarding-status/institution` with active documents uploaded.
  2. Verify document filenames, category badges, sizes, and replacement lineage display.
  3. Click **Download** on a document and confirm file download starts.
  4. Click **Delete**, cancel the confirmation prompt (verify no API call / doc remains), then click **Delete** and confirm (verify doc is removed and predecessor, if any, restores).
  5. Upload up to 5 active documents and verify **Upload Document** disables at the `5` active document limit.
- **Expected Result:** Document list, download, delete confirmation/cancellation, predecessor restoration, and 5-document cap work as designed.

### `MV-05` — College Owner: Document Upload Modal Validation & Replace Mode
- **Route:** `/onboarding-status/institution` (or `/onboarding-status/documents`)
- **Requires:** Browser testing + API testing (`POST /documents`).
- **Steps:**
  1. Click **Upload Document**; test selecting a >10 MB file, an invalid extension (e.g., `.exe`), and a spoofed/corrupt file failing magic-byte validation — confirm client-side validation blocks upload before API call.
  2. Select a valid PDF/JPEG/PNG and submit; confirm modal closes and document appears.
  3. Click **Replace** on an existing document; confirm modal opens in replace mode with category locked/pre-filled and `replacesDocumentId` sent on upload.
- **Expected Result:** Client validation rejects invalid size/type/magic bytes; valid upload and replacement succeed with `expectedDraftVersion`.

### `MV-06` — College Owner: Revision History & Audit Trail
- **Route:** `/onboarding-status/history`
- **Requires:** Browser testing.
- **Steps:**
  1. Log in as a `COLLEGE_OWNER` with at least one prior submitted revision (`v1`, `v2`).
  2. Navigate to `/onboarding-status/history` (or open Revision History).
- **Expected Result:** Past submitted revisions, timestamps, statuses, and reviewer feedback (excluding internal `reviewNotes`) are displayed chronologically.

### `MV-07` — College Owner: Action Required, Rejected, Approved Transitions & Dashboard Redirect
- **Route:** `/onboarding-status`, `/onboarding-status/corrections`, `/college/dashboard`
- **Requires:** Browser testing + API testing.
- **Steps:**
  1. View an `ACTION_REQUIRED` application on `/onboarding-status` and `/onboarding-status/corrections` — verify structured correction items and **Start Correction Draft** / explanation inputs appear.
  2. View a non-permanent `REJECTED` application — verify rejection reason and **Start Correction Draft** appear.
  3. View an `APPROVED` application — verify approval status and automatic sync/redirect to `/college/dashboard` without React runtime errors.
- **Expected Result:** All lifecycle states render accurately and `PENDING -> APPROVED` transition redirects cleanly to `/college/dashboard`.

### `MV-08` — Super Admin: B1 Approval Queue Search, Filters, Sort, Reset & Navigation
- **Route:** `/admin/colleges/reviews`
- **Requires:** Browser testing + API testing (`GET /api/v1/super-admin/colleges/reviews`).
- **Steps:**
  1. Open `/admin/colleges/reviews`; verify 4 KPI summary cards, search input, filter bar (status, readiness, revision stage, date range), sort selector, and queue table.
  2. Enter a search query (college name, code, or owner email) and confirm table filters and resets to page `0`.
  3. Test invalid vs valid date range, change sort order, and click **Clear Filters** / Reset to confirm all filters clear.
  4. Verify Initial Submission (`v1`) vs Resubmission (`v2`–`v4`) badges and click **Review** on a row to navigate to `/admin/colleges/reviews/:collegeId`.
- **Expected Result:** Queue search, filters, sorting, reset, revision badges, and detail navigation work cleanly.

### `MV-09` — Super Admin: B2 Application Review Dossier, Checksum, Download & Audit History
- **Route:** `/admin/colleges/reviews/:collegeId`
- **Requires:** Browser testing + API testing.
- **Steps:**
  1. Open `/admin/colleges/reviews/:collegeId` for a pending application.
  2. Verify Header, Owner Contact, Institutional Profile Snapshot, Readiness Checklist, Document Review & Verification table (including empty-documents state if `0`), and Revision History.
  3. Verify truncated SHA-256 checksum with full-hash tooltip, and trigger document download.
- **Expected Result:** Full B2 workspace renders without crashes (including 0-document edge case), checksum tooltip is accurate, and secure download works.

### `MV-10` — Super Admin: B4 Approve Decision Modal & Queue Cache Refresh
- **Route:** `/admin/colleges/reviews/:collegeId` → `/admin/colleges/reviews`
- **Requires:** Browser testing + API testing + Database verification.
- **Steps:**
  1. On a ready `PENDING` application (all documents `ACCEPTED`), click **Approve**.
  2. Verify the Approve modal shows concurrency version (`expectedVersion`) and guidance.
  3. Confirm approval; verify success feedback and return to `/admin/colleges/reviews` with updated queue metrics.
- **Expected Result:** Application is approved, queue cache invalidates, and college leaves the active pending queue.

### `MV-11` — Super Admin: B4 Structured Request Corrections Workflow (Changed from Notes-Only)
- **Route:** `/admin/colleges/reviews/:collegeId`
- **Requires:** Browser testing + API testing + Database verification (`college_correction_requests`).
- **Steps:**
  1. Click **Request Corrections** on a `PENDING` application.
  2. Attempt to submit with only general notes (0 structured items) — verify UI/backend blocks submission (`BD-R1-01`).
  3. Add at least one Information Correction or Document Correction, optionally add Additional General Instructions, and submit (`Send Action Request`).
  4. Verify on an application with `actionRequiredCount >= 10` (max ceiling) that **Request Corrections** is disabled.
- **Expected Result:** Notes-only `REQUEST_ACTION` is blocked; structured corrections submit with `expectedVersion` and optional notes; ceiling disables further `REQUEST_ACTION`.

### `MV-12` — Super Admin: B4 Permanent Rejection Warning & Read-Only Approved Detail
- **Route:** `/admin/colleges/reviews/:collegeId`
- **Requires:** Browser testing + API testing.
- **Steps:**
  1. Open a `PENDING` application at `resubmissionCount = 3` (`v4`) and click **Reject**; verify permanent-rejection warning is displayed.
  2. Open an already `APPROVED` (or `ACTION_REQUIRED`) application at `/admin/colleges/reviews/:collegeId`; verify decision action buttons are disabled / read-only banner is shown.
- **Expected Result:** Permanent rejection warning appears at `resubmissionCount >= 3`; non-pending applications are strictly read-only.

### `MV-13` — Super Admin: B2 Document Table Compact Actions & Provenance Removal
- **Route:** `/admin/colleges/reviews/:collegeId`
- **Requires:** Browser testing.
- **Steps:**
  1. Inspect the Document Review & Verification table on `/admin/colleges/reviews/:collegeId`.
  2. Verify each row shows verification status badge (without legacy `Direct Review` provenance clutter) and opens the B3 modal via **Review Document** (plus optional history icon button).
- **Expected Result:** Table is compact, readable, and opens the B3 Document Review modal cleanly.

### `MV-14` — Super Admin: B3 Document Preview Modal (PDF, Image, Unsupported & Stream Error)
- **Route:** `/admin/colleges/reviews/:collegeId` (B3 Document Review Modal)
- **Requires:** Browser testing.
- **Steps:**
  1. Open **Review Document** on a PDF document — verify inline PDF preview renders.
  2. Open on an image (`.jpg`/`.png`) — verify inline `<img>` preview renders.
  3. Open on a non-renderable MIME type or simulated stream failure — verify unsupported/error fallback state with **Download** button renders cleanly.
- **Expected Result:** PDF and image previews render inline; unsupported types and stream errors degrade gracefully with download fallback.

### `MV-15` — Super Admin: B3 Document Review Decisions (Accept, v0, Reject Validation & 409 Conflict)
- **Route:** `/admin/colleges/reviews/:collegeId` (B3 Document Review Modal)
- **Requires:** Browser testing + API testing (`POST .../documents/{documentId}/decision`).
- **Steps:**
  1. Open a `v0` document in B3 modal; select **Accept Document** and click **Save Review** — confirm `expectedDocumentVersion: 0` is sent and succeeds.
  2. Select **Reject Document** (or **Request Replacement**); verify validation requires 10–2000 chars reason/guidance, then submit `Reject Document` and confirm status updates.
  3. Simulate stale document version (`409 STALE_DOCUMENT_VERSION`) — confirm conflict alert displays and triggers refresh.
- **Expected Result:** `v0` accepts cleanly, reject validation enforces 10–2000 chars, and `409` conflict prompts/refreshes cleanly.

### `MV-16` — Super Admin: B3 Read-Only Frozen Decisions & History Tab
- **Route:** `/admin/colleges/reviews/:collegeId` (B3 Document Review Modal)
- **Requires:** Browser testing + API testing (`GET .../documents/{documentId}/history`).
- **Steps:**
  1. Open a document on a non-`PENDING` application (`ACTION_REQUIRED` or `APPROVED`) — verify decision actions are disabled/locked.
  2. Switch to the **History** tab (`role="tab"`) inside B3 modal — verify chronological document decision history (including internal reviewer notes) loads and displays.
- **Expected Result:** Mutations are locked on non-pending applications while document review history remains accessible.

---

## 3. Mapping: All 59 Failed Tests → Consolidated Scenarios (`MV-01` – `MV-16`)

| Suite | Failed Test #s | Consolidated Scenario |
|---|---|---|
| `onboarding-dashboard.test.tsx` | `#1, #7, #8, #31, #32` (5) | `MV-01` |
| `onboarding-dashboard.test.tsx` | `#3, #33` (2) | `MV-02` |
| `onboarding-dashboard.test.tsx` | `#9, #10, #11, #12` (4) | `MV-03` |
| `onboarding-dashboard.test.tsx` | `#13, #14, #15, #16, #17` (5) | `MV-04` |
| `onboarding-dashboard.test.tsx` | `#18, #19, #20, #21, #22, #23` (6) | `MV-05` |
| `onboarding-dashboard.test.tsx` | `#26` (1) | `MV-06` |
| `onboarding-dashboard.test.tsx` | `#34, #35, #36, #39` (4) | `MV-07` |
| `super-admin-review.test.tsx` | `#1, #3, #4, #5, #6, #7, #26` (7) | `MV-08` |
| `super-admin-review.test.tsx` | `#8, #9, #10, #11, #29, #31` (6) | `MV-09` |
| `super-admin-review.test.tsx` | `#12, #22` (2) | `MV-10` |
| `super-admin-review.test.tsx` | `#14, #15, #16` (3) | `MV-11` |
| `super-admin-review.test.tsx` | `#19, #23` (2) | `MV-12` |
| `super-admin-review.test.tsx` | `#34, #35` (2) | `MV-13` |
| `super-admin-review.test.tsx` | `#36, #37, #38, #39` (4) | `MV-14` |
| `super-admin-review.test.tsx` | `#41, #42, #43, #44` (4) | `MV-15` |
| `super-admin-review.test.tsx` | `#45, #46` (2) | `MV-16` |
| **Total** | **59 failed tests** | **16 scenarios (`MV-01`–`MV-16`)** |

---

## 4. Detailed Inventory — `onboarding-dashboard.test.tsx` (27 Failed Tests)

### `OD-01` (Test `1`) — `1. renders draft application v1 with college summary, code, and editing open`
- **Feature / Workflow:** College Owner initial draft summary & revision badge display.
- **Original Expected Behavior:** Renders college name, code, and exact text `/Revision v1/`.
- **Actual Reported Failure:** `Unable to find an element with the text: /Revision v1/.`
- **Exact Reason for Failure:** A1 redesign split/updated the revision badge copy in `OnboardingStatusBanner` / overview header.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` (`OnboardingStatusPage`, `section="overview"`).
- **Manual Verification:** Follow **`MV-01`**.
- **Expected Current Result:** Draft overview displays college name, code, and current revision `v1` indicator.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-02` (Test `3`) — `3. renders frozen-in-review state with locked banner and disabled actions`
- **Feature / Workflow:** Frozen application lock when `submittedForReviewAt != null` and `isDraft = false`.
- **Original Expected Behavior:** Renders locked banner and disabled `Upload Document` button on default page.
- **Actual Reported Failure:** `Unable to find an accessible element with the role "button" and name /upload document/i`
- **Exact Reason for Failure:** A1–A2 separated document management from `section="overview"` to `section="institution"` (`/onboarding-status/institution`).
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` and `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-02`**.
- **Expected Current Result:** Frozen banner appears on overview; upload/edit actions are locked/disabled on institution/documents views.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-03` (Test `7`) — `7. displays Step 1 unverified email alert and ResendVerificationButton if user email is unverified`
- **Feature / Workflow:** Unverified email warning & resend verification action.
- **Original Expected Behavior:** Displays exact heading `/Step 1: Administrator Email Verification/i` and `ResendVerificationButton`.
- **Actual Reported Failure:** `Unable to find an element with the text: /Step 1: Administrator Email Verification/i.`
- **Exact Reason for Failure:** A1/A3 `OnboardingChecklistCard` redesigned checklist step titles.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` and `/onboarding-status/application-status`.
- **Manual Verification:** Follow **`MV-01`**.
- **Expected Current Result:** Unverified email alert and resend verification button appear when `emailVerified = false`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `OD-04` (Test `8`) — `8. unlocks review submission button when all 4 checklist steps are satisfied`
- **Feature / Workflow:** Submission readiness checklist & unlock of Submit Application button.
- **Original Expected Behavior:** Displays exact text `/All prerequisites satisfied! You can now submit your application/i`.
- **Actual Reported Failure:** `Unable to find an element with the text: /All prerequisites satisfied! You can now submit your application/i.`
- **Exact Reason for Failure:** A1/A3 checklist banner copy was updated.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` and `/onboarding-status/application-status`.
- **Manual Verification:** Follow **`MV-01`**.
- **Expected Current Result:** Submit button unlocks once email, profile, and mandatory documents are satisfied.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-05` (Test `9`) — `9. displays complete profile fields and permanent immutable college code`
- **Feature / Workflow:** Institutional profile fields & immutable college code display.
- **Original Expected Behavior:** Renders full address string `123 Education Lane, Suite 400, Metropolis, NY 10001, United States` on default `OnboardingStatusPage`.
- **Actual Reported Failure:** `Unable to find an element with the text: 123 Education Lane, Suite 400, Metropolis, NY 10001, United States.`
- **Exact Reason for Failure:** `CollegeProfileCard` moved from `section="overview"` to `section="institution"` (`/onboarding-status/institution`).
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-03`**.
- **Expected Current Result:** Full institutional profile and immutable college code display on `/onboarding-status/institution`.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-06` (Test `10`) — `10. opens EditProfileModal pre-filled with profile data and code disabled`
- **Feature / Workflow:** Opening Edit Profile modal with pre-filled fields & disabled code.
- **Original Expected Behavior:** Finds `Edit Profile` button on default overview page and opens modal.
- **Actual Reported Failure:** `Unable to find role="button" and name /edit profile/i`
- **Exact Reason for Failure:** `Edit Profile` button resides on `section="institution"` (`/onboarding-status/institution`), not `section="overview"`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-03`**.
- **Expected Current Result:** `Edit Profile` opens pre-filled modal with college code disabled.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-07` (Test `11`) — `11. submits profile edits and updates query cache without optimistic tenant sync`
- **Feature / Workflow:** Saving institutional profile edits via `PUT /my-application`.
- **Original Expected Behavior:** Clicks `Edit Profile` on default page, edits fields, submits `PUT`.
- **Actual Reported Failure:** `Unable to find role="button" and name /edit profile/i`
- **Exact Reason for Failure:** `Edit Profile` moved to `/onboarding-status/institution`.
- **Still Applicable?** Yes (and now sends `expectedDraftVersion`).
- **Current Page / Route:** `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-03`**.
- **Expected Current Result:** Profile edits save with `expectedDraftVersion` and refresh application state.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-08` (Test `12`) — `12. displays server validation errors in EditProfileModal on PUT failure`
- **Feature / Workflow:** Server validation error display in `EditProfileModal`.
- **Original Expected Behavior:** Opens `Edit Profile` on default page and displays server error on `PUT` 400.
- **Actual Reported Failure:** `Unable to find role="button" and name /edit profile/i`
- **Exact Reason for Failure:** `Edit Profile` moved to `/onboarding-status/institution`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-03`**.
- **Expected Current Result:** Server validation errors display inline in `EditProfileModal`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-09` (Test `13`) — `13. renders active documents table with category badges, sizes, and lineage info`
- **Feature / Workflow:** Active verification documents table display.
- **Original Expected Behavior:** Renders `registration_charter.pdf`, category badges, sizes, and lineage on default overview.
- **Actual Reported Failure:** `Unable to find an element with the text: registration_charter.pdf.`
- **Exact Reason for Failure:** `DocumentManagementSection` moved to `section="institution"` / `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-04`**.
- **Expected Current Result:** Documents table renders filenames, categories, sizes, and replacement lineage.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-10` (Test `14`) — `14. disables Upload Document button when active document limit (5) is reached`
- **Feature / Workflow:** Enforcing maximum 5 active documents in UI.
- **Original Expected Behavior:** Displays `5 / 5 Active` and disables `Upload Document` on default overview.
- **Actual Reported Failure:** `Unable to find an element with the text: 5 / 5 Active.`
- **Exact Reason for Failure:** Document management moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-04`**.
- **Expected Current Result:** Upload button disables when 5 active documents exist.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-11` (Test `15`) — `15. triggers document download via onboardingService.downloadDocument`
- **Feature / Workflow:** Owner document download.
- **Original Expected Behavior:** Finds `registration_charter.pdf` on default overview and clicks Download.
- **Actual Reported Failure:** `Unable to find an element with the text: registration_charter.pdf.`
- **Exact Reason for Failure:** Document table moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-04`**.
- **Expected Current Result:** Clicking download streams the document file.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-12` (Test `16`) — `16. prompts confirmation and deletes document with predecessor restoration notice`
- **Feature / Workflow:** Owner document deletion with confirmation & predecessor restoration.
- **Original Expected Behavior:** Finds `registration_charter.pdf` on default overview, confirms delete, triggers `DELETE`.
- **Actual Reported Failure:** `Unable to find an element with the text: registration_charter.pdf.`
- **Exact Reason for Failure:** Document table moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes (now passes `expectedDraftVersion`).
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-04`**.
- **Expected Current Result:** Confirming delete removes document (with `expectedDraftVersion`) and restores predecessor if applicable.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-13` (Test `17`) — `17. cancels document deletion if confirmation is declined`
- **Feature / Workflow:** Canceling document deletion.
- **Original Expected Behavior:** Finds `registration_charter.pdf` on default overview and cancels delete prompt.
- **Actual Reported Failure:** `Unable to find an element with the text: registration_charter.pdf.`
- **Exact Reason for Failure:** Document table moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-04`**.
- **Expected Current Result:** Declining confirmation leaves document untouched with no `DELETE` call.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-14` (Test `18`) — `18. opens DocumentUploadModal and validates file selection`
- **Feature / Workflow:** Opening upload modal & requiring file selection.
- **Original Expected Behavior:** Finds `Upload Document` button on default overview.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload modal trigger moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Upload modal opens and validates file selection before submission.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-15` (Test `19`) — `19. rejects files exceeding 10MB in upload modal with client validation error`
- **Feature / Workflow:** Client-side >10 MB file size guard.
- **Original Expected Behavior:** Finds `Upload Document` on default overview and validates 10 MB limit.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload modal trigger moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Files >10 MB are rejected client-side with validation error.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-16` (Test `20`) — `20. rejects files with invalid extension in upload modal`
- **Feature / Workflow:** Client-side extension allowlist guard.
- **Original Expected Behavior:** Finds `Upload Document` on default overview and rejects invalid extension.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload modal trigger moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Disallowed file extensions are rejected client-side.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-17` (Test `21`) — `21. rejects files failing binary magic byte probe before making API call`
- **Feature / Workflow:** Client-side binary magic-byte verification.
- **Original Expected Behavior:** Finds `Upload Document` on default overview and blocks spoofed MIME/extension files.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload modal trigger moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Files failing magic-byte probe are blocked before API upload.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-18` (Test `22`) — `22. successfully uploads valid document and closes modal`
- **Feature / Workflow:** Valid document upload flow.
- **Original Expected Behavior:** Finds `Upload Document` on default overview, uploads file, and closes modal.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload modal trigger moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes (now sends `expectedDraftVersion`).
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Valid file uploads with `expectedDraftVersion`, modal closes, and table updates.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-19` (Test `23`) — `23. opens upload modal in replace mode with pre-filled category and replacesDocumentId`
- **Feature / Workflow:** Document replacement flow with `replacesDocumentId`.
- **Original Expected Behavior:** Finds `registration_charter.pdf` on default overview and clicks Replace.
- **Actual Reported Failure:** `Unable to find an element with the text: registration_charter.pdf.`
- **Exact Reason for Failure:** Document table moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-05`**.
- **Expected Current Result:** Replace opens modal with pre-filled category and sends `replacesDocumentId` + `expectedDraftVersion`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `OD-20` (Test `26`) — `26. opens RevisionHistoryDrawer and displays past submitted revisions audit trail`
- **Feature / Workflow:** Revision history & audit trail view.
- **Original Expected Behavior:** Finds button `/revision history \(1\)/i` on default overview and opens drawer.
- **Actual Reported Failure:** `Unable to find role="button" and name /revision history \(1\)/i`
- **Exact Reason for Failure:** Revision history moved to dedicated `section="history"` (`/onboarding-status/history`) and updated button copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/history`.
- **Manual Verification:** Follow **`MV-06`**.
- **Expected Current Result:** Past submitted revisions and audit statuses display cleanly.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-21` (Test `31`) — `31. renders initial draft with omitted timestamp: banner is Draft, upload is enabled, Step 4 is incomplete`
- **Feature / Workflow:** Initial draft state when `submittedForReviewAt` is omitted.
- **Original Expected Behavior:** Renders exact banner text `Draft — Pending Submission`.
- **Actual Reported Failure:** `Unable to find an element with the text: Draft — Pending Submission.`
- **Exact Reason for Failure:** A1 `OnboardingStatusBanner` updated draft status label copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status`.
- **Manual Verification:** Follow **`MV-01`**.
- **Expected Current Result:** Draft status displays without treating omitted `submittedForReviewAt` as frozen.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-22` (Test `32`) — `32. disables upload action with tooltip when email is unverified on initial draft`
- **Feature / Workflow:** Gating upload action when email is unverified.
- **Original Expected Behavior:** Finds `Upload Document` button disabled on default overview when email unverified.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload controls moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status/institution` and `/onboarding-status/documents`.
- **Manual Verification:** Follow **`MV-01`**.
- **Expected Current Result:** Upload action is gated/disabled until email verification completes.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-23` (Test `33`) — `33. presents Under Review — Application Frozen and disables upload when revision is frozen`
- **Feature / Workflow:** Frozen-in-review upload lock.
- **Original Expected Behavior:** Finds disabled `Upload Document` on default overview when frozen.
- **Actual Reported Failure:** `Unable to find role="button" and name /upload document/i`
- **Exact Reason for Failure:** Upload controls moved to `/onboarding-status/institution` & `/onboarding-status/documents`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` and `/onboarding-status/institution`.
- **Manual Verification:** Follow **`MV-02`**.
- **Expected Current Result:** Frozen banner displays and upload/edit actions are disabled.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-24` (Test `34`) — `34. displays Action Required banner and correction guidance when corrections requested`
- **Feature / Workflow:** `ACTION_REQUIRED` banner & correction guidance display.
- **Original Expected Behavior:** Displays exact text `/Super Admin requested corrections\. Create a correction draft to proceed\./i`.
- **Actual Reported Failure:** `Unable to find an element with the text: /Super Admin requested corrections\. Create a correction draft to proceed\./i.`
- **Exact Reason for Failure:** A1/A4 redesigned `OnboardingStatusBanner` and `RequiredCorrectionsPage` copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` and `/onboarding-status/corrections`.
- **Manual Verification:** Follow **`MV-07`**.
- **Expected Current Result:** `ACTION_REQUIRED` banner and structured correction items display.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-25` (Test `35`) — `35. displays Application Rejected presentation when status is REJECTED`
- **Feature / Workflow:** Non-permanent `REJECTED` banner & correction draft prompt.
- **Original Expected Behavior:** Displays exact text `Revision rejected by Super Admin. Start a correction draft to resubmit.`.
- **Actual Reported Failure:** `Unable to find an element with the text: Revision rejected by Super Admin. Start a correction draft to resubmit..`
- **Exact Reason for Failure:** A1 `OnboardingStatusBanner` updated rejection banner copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status`.
- **Manual Verification:** Follow **`MV-07`**.
- **Expected Current Result:** Rejection banner, reason, and Start Correction Draft action display.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-26` (Test `36`) — `36. displays Application Approved presentation when status is APPROVED`
- **Feature / Workflow:** `APPROVED` banner display prior to dashboard redirect.
- **Original Expected Behavior:** Displays exact text `Application approved by Super Admin.`.
- **Actual Reported Failure:** `Unable to find an element with the text: Application approved by Super Admin..`
- **Exact Reason for Failure:** A1 `OnboardingStatusBanner` updated approved banner copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status`.
- **Manual Verification:** Follow **`MV-07`**.
- **Expected Current Result:** Approval banner displays and transitions user to `/college/dashboard`.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `OD-27` (Test `39`) — `39. dynamic transition from PENDING to APPROVED while mounted executes all hooks unconditionally and navigates to /college/dashboard without React Hooks runtime error`
- **Feature / Workflow:** Live `PENDING -> APPROVED` transition & React hook safety.
- **Original Expected Behavior:** Asserts initial `Draft — Pending Submission` text before transitioning to `APPROVED`.
- **Actual Reported Failure:** `Unable to find an element with the text: Draft — Pending Submission.`
- **Exact Reason for Failure:** Legacy `Draft — Pending Submission` banner copy changed in A1. (Note: Hook ordering across transitions was independently verified by `G5.6 (DEF-R1-02)`.)
- **Still Applicable?** Yes.
- **Current Page / Route:** `/onboarding-status` → `/college/dashboard`.
- **Manual Verification:** Follow **`MV-07`**.
- **Expected Current Result:** Transitioning to `APPROVED` syncs auth state and redirects to `/college/dashboard` without runtime errors.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

---

## 5. Detailed Inventory — `super-admin-review.test.tsx` (32 Failed Tests)

### `SAR-01` (Test `1`) — `1. renders review queue page with title, search, filter bar, and pending applications`
- **Feature / Workflow:** B1 Approval Queue initial render.
- **Original Expected Behavior:** Finds search input with placeholder `/search by college name, code, or admin email/i`.
- **Actual Reported Failure:** `Unable to find an element with the placeholder text of: /search by college name, code, or admin email/i`
- **Exact Reason for Failure:** B1 `ReviewQueueFilterBar` updated search placeholder copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Queue page renders KPI cards, search input, filters, and application rows.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-02` (Test `3`) — `3. dispatches search query and resets pagination to page 0`
- **Feature / Workflow:** Queue search & pagination reset.
- **Original Expected Behavior:** Queries unique `getByText('Horizon Institute of Technology')` before typing search query.
- **Actual Reported Failure:** `Found multiple elements with the text: Horizon Institute of Technology`
- **Exact Reason for Failure:** B1 redesigned `ReviewQueueTable` / responsive cards render college name in both desktop and mobile/card DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Searching filters queue results and resets page to `0`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-03` (Test `4`) — `4. validates date range client-side and dispatches ISO-8601 instants when valid`
- **Feature / Workflow:** Queue date-range validation & ISO-8601 query params.
- **Original Expected Behavior:** Uses unique `getByText('Horizon Institute of Technology')` before testing date range.
- **Actual Reported Failure:** `Found multiple elements with the text: Horizon Institute of Technology`
- **Exact Reason for Failure:** B1 responsive table renders college name in multiple DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Invalid date range shows validation error; valid range dispatches `from`/`to` instants.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-04` (Test `5`) — `5. changes sort order and triggers sorted fetch`
- **Feature / Workflow:** Queue sort order selection.
- **Original Expected Behavior:** Uses unique `getByText('Horizon Institute of Technology')` before changing sort.
- **Actual Reported Failure:** `Found multiple elements with the text: Horizon Institute of Technology`
- **Exact Reason for Failure:** B1 responsive table renders college name in multiple DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Changing sort dispatches updated `sort` parameter.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-05` (Test `6`) — `6. resets all filters and page when Reset button is clicked`
- **Feature / Workflow:** Resetting all queue filters.
- **Original Expected Behavior:** Uses unique `getByText('Horizon Institute of Technology')` before resetting filters.
- **Actual Reported Failure:** `Found multiple elements with the text: Horizon Institute of Technology`
- **Exact Reason for Failure:** B1 responsive table renders college name in multiple DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Clicking Clear Filters / Reset clears search/filters and resets page to `0`.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-06` (Test `7`) — `7. renders resubmission semantics correctly in queue items (v1 vs v4 final)`
- **Feature / Workflow:** Initial submission vs resubmission badges in queue.
- **Original Expected Behavior:** Finds exact text `Initial Submission (v1)`.
- **Actual Reported Failure:** `Unable to find an element with the text: Initial Submission (v1).`
- **Exact Reason for Failure:** B1 `ReviewQueueTable` updated revision badge formatting.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Queue rows clearly distinguish initial `v1` submissions from `v2`–`v4` resubmissions.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-07` (Test `8`) — `8. renders full review detail dossier (header, admin, profile, documents, history)`
- **Feature / Workflow:** B2 Application Review Workspace sections.
- **Original Expected Behavior:** Finds exact heading `Proposed College Administrator`.
- **Actual Reported Failure:** `Unable to find an element with the text: Proposed College Administrator.`
- **Exact Reason for Failure:** B2 `CollegeReviewDetailPage` / `CollegeReviewHeader` renamed section to `Owner Contact`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Header, Owner Contact, Application Summary, Institutional Profile Snapshot, Readiness Checklist, Documents, and Revision History render.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-08` (Test `9`) — `9. renders SHA-256 checksum with truncation and full hash in title tooltip`
- **Feature / Workflow:** Document SHA-256 checksum display & tooltip.
- **Original Expected Behavior:** Uses unique `getByText('charter_certificate.pdf')`.
- **Actual Reported Failure:** `Found multiple elements with the text: charter_certificate.pdf`
- **Exact Reason for Failure:** B2 `ReviewDocumentListCard` renders filename in both desktop table and responsive card view.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Truncated SHA-256 checksum and full hash tooltip display in document details/list.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-09` (Test `10`) — `10. triggers secure document streaming download with collegeId and documentId`
- **Feature / Workflow:** Super Admin document download.
- **Original Expected Behavior:** Uses unique `getByText('charter_certificate.pdf')` to locate download action.
- **Actual Reported Failure:** `Found multiple elements with the text: charter_certificate.pdf`
- **Exact Reason for Failure:** B2 `ReviewDocumentListCard` renders filename in multiple responsive nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Download triggers `GET /api/v1/super-admin/colleges/reviews/{collegeId}/documents/{documentId}`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-10` (Test `11`) — `11. displays previous audit history with decision badges and reviewer emails`
- **Feature / Workflow:** B2 Revision & Audit History display.
- **Original Expected Behavior:** Finds exact badge text `Action Requested`.
- **Actual Reported Failure:** `Unable to find an element with the text: Action Requested.`
- **Exact Reason for Failure:** B2 updated status/decision badge copy in `CollegeReviewDetailPage`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Previous revisions, decisions, and reviewer metadata display in Revision History.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-11` (Test `12`) — `12. opens APPROVE decision modal with approval guidance and optimistic version info`
- **Feature / Workflow:** Opening B4 Approve modal with `expectedVersion`.
- **Original Expected Behavior:** Finds exact modal title `/Approve College Registration — Horizon Institute of Technology/i`.
- **Actual Reported Failure:** `Unable to find an element with the text: /Approve College Registration — Horizon Institute of Technology/i.`
- **Exact Reason for Failure:** B4 `ReviewDecisionModal` updated modal heading layout.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-10`**.
- **Expected Current Result:** Approve modal opens showing college context, version lock, and confirmation action.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-12` (Test `14`) — `14. validates REQUEST_ACTION requires review notes of at least 10 characters`
- **Feature / Workflow:** `REQUEST_ACTION` validation rules.
- **Original Expected Behavior:** Clicks `Request Action` and validates >=10 char free-text notes.
- **Actual Reported Failure:** `Unable to find role="button" and name /request action/i`
- **Exact Reason for Failure:** Button renamed to `Request Corrections` in B2/B4, AND `BD-R1-01` intentionally replaced notes-only `REQUEST_ACTION` with mandatory structured `correctionRequests[]` and optional general instructions.
- **Still Applicable?** Replaced by `BD-R1-01` structured correction validation.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-11`**.
- **Expected Current Result:** Notes-only submission is blocked; at least 1 structured correction item is required.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Intentionally changed workflow`.

### `SAR-13` (Test `15`) — `15. submits REQUEST_ACTION decision with notes and expectedVersion`
- **Feature / Workflow:** Submitting `REQUEST_ACTION` decision.
- **Original Expected Behavior:** Clicks `Request Action` and submits notes-only payload.
- **Actual Reported Failure:** `Unable to find role="button" and name /request action/i`
- **Exact Reason for Failure:** Button renamed to `Request Corrections`, AND `BD-R1-01` requires structured `correctionRequests[]` in `ReviewDecisionRequest`.
- **Still Applicable?** Replaced by `BD-R1-01` structured correction submission.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-11`**.
- **Expected Current Result:** Submitting `Request Corrections` sends `correctionRequests[]` + `expectedVersion` (+ optional `reviewNotes`).
- **Verification Type:** Browser testing + API testing + Database verification.
- **Classification:** `Intentionally changed workflow`.

### `SAR-14` (Test `16`) — `16. disables REQUEST_ACTION button when actionRequiredCount reaches ceiling of 10`
- **Feature / Workflow:** `actionRequiredCount >= 10` ceiling enforcement.
- **Original Expected Behavior:** Queries button named `/request action/i` and checks `disabled`.
- **Actual Reported Failure:** `Unable to find role="button" and name /request action/i`
- **Exact Reason for Failure:** Button renamed to `Request Corrections` in B2 `ReviewDecisionPanel`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-11`**.
- **Expected Current Result:** `Request Corrections` button is disabled when `actionRequiredCount >= 10`.
- **Verification Type:** Browser testing.
- **Classification:** `Intentionally changed workflow`.

### `SAR-15` (Test `19`) — `19. displays permanent rejection warning on revision v4 when resubmissionCount = 3`
- **Feature / Workflow:** Permanent rejection warning at `resubmissionCount >= 3`.
- **Original Expected Behavior:** Queries button `/reject \(permanent\)/i`.
- **Actual Reported Failure:** `Unable to find role="button" and name /reject \(permanent\)/i`
- **Exact Reason for Failure:** B2 `ReviewDecisionPanel` uses button label `Reject` (with permanent-rejection badge/warning inside modal/panel).
- **Still Applicable?** Yes (also verified by `G5.2` in `round1-integration.test.tsx`).
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-12`**.
- **Expected Current Result:** `Reject` opens permanent rejection warning when `resubmissionCount >= 3`.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-16` (Test `22`) — `22. invalidates queueRoot and displays decision success confirmation without refetching review detail`
- **Feature / Workflow:** Post-decision confirmation & queue cache invalidation.
- **Original Expected Behavior:** Finds button `/return to review queue/i` after decision succeeds.
- **Actual Reported Failure:** `Unable to find an accessible element with the role "button" and name /return to review queue/i`
- **Exact Reason for Failure:** B2 updated post-decision confirmation button label.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-10`**.
- **Expected Current Result:** Decision completion view appears and navigates cleanly back to `/admin/colleges/reviews`.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-17` (Test `23`) — `23. disables decision action buttons when college is already APPROVED`
- **Feature / Workflow:** Read-only B2 detail for already `APPROVED` applications.
- **Original Expected Behavior:** Finds exact text `/Application is APPROVED. Review decisions can only be made on PENDING applications./i`.
- **Actual Reported Failure:** `Unable to find an element with the text: /Application is APPROVED. Review decisions can only be made on PENDING applications./i.`
- **Exact Reason for Failure:** B2 `ReviewDecisionPanel` updated read-only banner copy.
- **Still Applicable?** Yes (`BD-R1-03`).
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-12`**.
- **Expected Current Result:** Decision buttons are disabled and read-only status notice is shown.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-18` (Test `26`) — `26. navigates from queue to detail page on Review button click and back via Back button`
- **Feature / Workflow:** Queue ↔ Detail navigation.
- **Original Expected Behavior:** Uses unique `getByText('Horizon Institute of Technology')` on queue page.
- **Actual Reported Failure:** `Found multiple elements with the text: Horizon Institute of Technology`
- **Exact Reason for Failure:** B1 responsive queue renders college name in both desktop and mobile/card DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews` ↔ `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-08`**.
- **Expected Current Result:** Clicking Review navigates to detail; Back to Approval Queue returns to queue.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-19` (Test `29`) — `29. renders Review Detail page with real backend wire format without crashing`
- **Feature / Workflow:** B2 wire-format hydration.
- **Original Expected Behavior:** Uses unique `getByText('AVCAS-TEST-01')`.
- **Actual Reported Failure:** `Found multiple elements with the text: AVCAS-TEST-01`
- **Exact Reason for Failure:** B2 displays college code in both Header and Institutional Profile Snapshot.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Detail page hydrates real backend payload cleanly without crashing.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-20` (Test `31`) — `31. ReviewDocumentListCard renders gracefully when documents prop is undefined or empty`
- **Feature / Workflow:** Empty/undefined documents list guard.
- **Original Expected Behavior:** Finds exact heading `Active Verification Documents (0)`.
- **Actual Reported Failure:** `Unable to find an element with the text: Active Verification Documents (0).`
- **Exact Reason for Failure:** B2 `ReviewDocumentListCard` renamed heading to `Document Review & Verification` with filter tabs (`All Documents (0)`).
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-09`**.
- **Expected Current Result:** Empty state renders gracefully with `0` documents.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-21` (Test `34`) — `34. renders exactly one Review button per document row and no separate action buttons in table`
- **Feature / Workflow:** Compact document table action column.
- **Original Expected Behavior:** Asserts exact `<button>` count of `2` across the entire card.
- **Actual Reported Failure:** `expected [ <button …(3)>…(1)</button>, …(3) ] to have a length of 2 but got 4`
- **Exact Reason for Failure:** B2 `ReviewDocumentListCard` added filter/history buttons in the card/rows.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-13`**.
- **Expected Current Result:** Table rows stay compact with Review Document action opening B3 modal.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-22` (Test `35`) — `35. renders verification status badge and completely removes Direct Review provenance badge from table rows`
- **Feature / Workflow:** Verification status badge display & provenance cleanup.
- **Original Expected Behavior:** Uses unique `getByText('Pending Verification')`.
- **Actual Reported Failure:** `Found multiple elements with the text: Pending Verification`
- **Exact Reason for Failure:** B2 `ReviewDocumentListCard` renders both desktop table and responsive card DOM nodes.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId`.
- **Manual Verification:** Follow **`MV-13`**.
- **Expected Current Result:** Verification status badge renders cleanly without legacy provenance clutter.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-23` (Test `36`) — `36. clicking Review opens DocumentPreviewReviewModal and renders PDF stream inside iframe`
- **Feature / Workflow:** B3 PDF inline preview.
- **Original Expected Behavior:** Finds iframe with `title` matching `/preview of signatory_id\.pdf/i`.
- **Actual Reported Failure:** `Unable to find an element with the title: /preview of signatory_id\.pdf/i.`
- **Exact Reason for Failure:** B3 `DocumentPreviewReviewModal` updated iframe/viewer attributes and Preview tab structure.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-14`**.
- **Expected Current Result:** Opening Review Document on a PDF renders inline PDF preview.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-24` (Test `37`) — `37. renders image preview in DocumentPreviewReviewModal when stream returns image`
- **Feature / Workflow:** B3 image inline preview.
- **Original Expected Behavior:** Finds `<img>` with `alt` matching `/document signatory_photo\.jpg/i`.
- **Actual Reported Failure:** `Unable to find an element with the alt text: /document signatory_photo\.jpg/i`
- **Exact Reason for Failure:** B3 `DocumentPreviewReviewModal` updated image `alt` attribute.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-14`**.
- **Expected Current Result:** Opening Review Document on an image renders inline image preview with zoom controls.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-25` (Test `38`) — `38. displays unsupported format state and fallback download in modal for non-renderable MIME type`
- **Feature / Workflow:** Unsupported MIME fallback in B3 modal.
- **Original Expected Behavior:** Finds exact text `Format Not Renderable Inline`.
- **Actual Reported Failure:** `Unable to find an element with the text: Format Not Renderable Inline.`
- **Exact Reason for Failure:** B3 `DocumentPreviewReviewModal` updated fallback copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-14`**.
- **Expected Current Result:** Non-renderable files display fallback notice and working Download button.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-26` (Test `39`) — `39. displays error state in DocumentPreviewReviewModal when document stream fails`
- **Feature / Workflow:** Stream failure error state in B3 modal.
- **Original Expected Behavior:** Finds exact text `Preview Unavailable`.
- **Actual Reported Failure:** `Unable to find an element with the text: Preview Unavailable.`
- **Exact Reason for Failure:** B3 `DocumentPreviewReviewModal` updated stream error copy.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-14`**.
- **Expected Current Result:** Stream errors display error state with retry/download fallback.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-27` (Test `41`) — `41. records ACCEPT decision inside DocumentPreviewReviewModal with expectedDocumentVersion bound strictly to document version`
- **Feature / Workflow:** B3 Accept Document decision with `expectedDocumentVersion`.
- **Original Expected Behavior:** Clicks button `/accept signatory_id\.pdf/i`.
- **Actual Reported Failure:** `Unable to find role="button" and name /accept signatory_id\.pdf/i`
- **Exact Reason for Failure:** B3 redesigned action selection into 3 cards (`Accept Document`, `Request Replacement`, `Reject Document`) + `Save Review` footer button.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-15`**.
- **Expected Current Result:** Selecting `Accept Document` and clicking `Save Review` sends `ACCEPT` with `expectedDocumentVersion`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-28` (Test `42`) — `42. treats document version 0 as authoritative and valid for ACCEPT inside DocumentPreviewReviewModal`
- **Feature / Workflow:** Authoritative handling of `version === 0` on documents.
- **Original Expected Behavior:** Finds exact text `Version #0`.
- **Actual Reported Failure:** `Unable to find an element with the text: Version #0.`
- **Exact Reason for Failure:** B3 header/details display `v0` instead of `Version #0`.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-15`**.
- **Expected Current Result:** `v0` displays accurately and `expectedDocumentVersion: 0` submits cleanly.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-29` (Test `43`) — `43. validates rejection reason length (10-2000 chars) and records REJECT decision inside DocumentPreviewReviewModal`
- **Feature / Workflow:** B3 Reject Document validation (10–2000 chars) & submission.
- **Original Expected Behavior:** Clicks button `/reject signatory_id\.pdf/i`.
- **Actual Reported Failure:** `Unable to find role="button" and name /reject signatory_id\.pdf/i`
- **Exact Reason for Failure:** B3 uses `Reject Document` card + `Save Review` footer button.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-15`**.
- **Expected Current Result:** Selecting `Reject Document` enforces 10–2000 char reason and submits `REJECT` via `Save Review`.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-30` (Test `44`) — `44. handles 409 STALE_DOCUMENT_VERSION conflict in DocumentPreviewReviewModal and triggers conflict refresh`
- **Feature / Workflow:** `409 STALE_DOCUMENT_VERSION` handling in B3 modal.
- **Original Expected Behavior:** Clicks `/reject signatory_id\.pdf/i` and checks 409 conflict banner/refresh.
- **Actual Reported Failure:** `Unable to find role="button" and name /reject signatory_id\.pdf/i`
- **Exact Reason for Failure:** B3 uses `Reject Document` card + `Save Review` footer button.
- **Still Applicable?** Yes.
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-15`**.
- **Expected Current Result:** 409 conflict displays clear error message and refreshes stale document state.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-31` (Test `45`) — `45. freezes document review decisions in DocumentPreviewReviewModal when college approval status is not PENDING, but preserves history access`
- **Feature / Workflow:** Read-only B3 decisions on non-pending applications while keeping History accessible.
- **Original Expected Behavior:** Checks `/accept signatory_id\.pdf/i` is disabled/absent.
- **Actual Reported Failure:** `Unable to find role="button" and name /accept signatory_id\.pdf/i`
- **Exact Reason for Failure:** B3 uses `Accept Document` card / `Save Review` footer.
- **Still Applicable?** Yes (`BD-R1-03`).
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-16`**.
- **Expected Current Result:** Decision controls are locked on non-pending applications; History tab remains accessible.
- **Verification Type:** Browser testing.
- **Classification:** `Obsolete UI selector`.

### `SAR-32` (Test `46`) — `46. displays chronological decision history inside DocumentPreviewReviewModal history tab`
- **Feature / Workflow:** Document Review History tab inside B3 modal.
- **Original Expected Behavior:** Finds `role="button"` named `/^history$/i`.
- **Actual Reported Failure:** `Unable to find an accessible element with the role "button" and name /^history$/i`
- **Exact Reason for Failure:** B3 `DocumentPreviewReviewModal` uses `role="tab"` (not `role="button"`) for `Preview` and `History` tabs.
- **Still Applicable?** Yes (`BD-R1-05`).
- **Current Page / Route:** `/admin/colleges/reviews/:collegeId` (B3 Modal).
- **Manual Verification:** Follow **`MV-16`**.
- **Expected Current Result:** Clicking the `History` tab loads chronological document review decisions and internal reviewer notes.
- **Verification Type:** Browser testing + API testing.
- **Classification:** `Obsolete UI selector`.
