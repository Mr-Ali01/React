# Acadlytic — APP-UI-01 + APP-UI-03 Combined Implementation Plan v1.0

**Milestone:** Internal Application UI/UX Refinement — SaaS-Level Workflow and Responsive Design  
**Round:** Round 1 (`APP-UI-01` Institutional Onboarding Experience + `APP-UI-03` Super Admin Review Workspace)  
**Date:** 2026-12-01  
**Status:** `APP-UI-01 + APP-UI-03 COMBINED PLAN — READY FOR PROJECT-OWNER REVIEW`

---

## 1. Executive Summary
This plan defines the Round 1 UI/UX refinement for:
- **APP-UI-01 (Institutional Onboarding Experience):** Upgrades the `COLLEGE_OWNER` onboarding experience into a persistent, task-oriented guided workspace with category-wise document management, clear state-specific views, and structured correction task resolution.
- **APP-UI-03 (Super Admin Review Workspace):** Upgrades the `SUPER_ADMIN` approval queue and application review workspace with compact task-oriented filtering, oldest-pending-first default ordering, a large responsive document review dialog, and structured correction requests (`ACTION_REQUIRED`).

All approved V10 ownership (`COLLEGE_OWNER` / `COLLEGE_ADMIN` / `SUPER_ADMIN`), authentication, session/CSRF, and tenant-isolation guarantees remain preserved.

---

## 2. Actual Current Implementation Inspection (AS-IS)
- **Backend Onboarding (`CollegeOnboardingController` — `/api/v1/college-registrations/my-application`):**
  - `GET /api/v1/college-registrations/my-application`, `PUT /api/v1/college-registrations/my-application` (draft/correction-draft profile update), `POST /correction-draft`, `POST /documents` (multipart upload), `GET /documents`, `GET /documents/{documentId}` (authenticated stream), `DELETE /documents/{documentId}`, `POST /submit`.
  - Enforces `COLLEGE_OWNER`-only access, optimistic `@Version`, 10 MB file limit, 5 active documents max, and mandatory categories (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`).
- **Backend Super Admin Review (`CollegeReviewController` — `/api/v1/super-admin/colleges/reviews`):**
  - `GET /api/v1/super-admin/colleges/reviews`, `GET /{collegeId}`, `GET /{collegeId}/documents/{documentId}`, `POST /{collegeId}/decision` (`APPROVE`, `ACTION_REQUIRED`, `REJECT`), `POST /{collegeId}/documents/{documentId}/decision` (`ACCEPT`, `REJECT`), `GET /{collegeId}/documents/{documentId}/history`.
  - Enforces document verification gate on `APPROVE`, optimistic locking (`expectedVersion`), and `CollegeLifecycleService` approval/rejection/action-required transitions.
- **Frontend:**
  - `OnboardingStatusPage.tsx` (status banner, checklist, profile card, document section, submit modal, revision history drawer).
  - `SuperAdminReviewQueuePage.tsx` (queue table) and `CollegeReviewDetailPage.tsx` (review details + `DocumentPreviewReviewModal.tsx`).

---

## 3. Approved Business Decisions (`UX-BD-01`–`UX-BD-10`)
- `UX-BD-01`: Guided onboarding workspace instead of another compulsory wizard.
- `UX-BD-02`: Two baseline mandatory verification documents (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`).
- `UX-BD-03`: Additional documents required only when applicable or explicitly requested.
- `UX-BD-04`: Category-wise uploads with individual document status and replacement controls.
- `UX-BD-05`: Submitted applications remain read-only while under review.
- `UX-BD-06`: Task-oriented Super Admin review queue with compact filters.
- `UX-BD-07`: Large responsive document review dialog (selected over separate route to preserve review context and minimize navigation overhead).
- `UX-BD-08`: Structured document-specific and information-specific correction requests.
- `UX-BD-09`: Document verification and final application decisions remain separate.
- `UX-BD-10`: Preserve existing approval gates, revision history, resubmission limits, and tenant security.

---

## 4. Identified Workflow and UI Gaps
1. **Onboarding Workspace:** Current `OnboardingStatusPage` lacks a cohesive task-oriented layout distinguishing setup progress, primary next action, and category-wise document requirement cards.
2. **Structured Corrections:** `ACTION_REQUIRED` currently relies on free-text reviewer notes and individual document rejections without a persisted, revision-scoped structured correction request model (target field/section, target document/category, or requested additional document).
3. **Conditional Document Enforcement:** `DocumentCategory` currently marks only the 2 baseline categories as `required = true`; explicitly requested additional documents during `ACTION_REQUIRED` are not yet enforced by backend resubmission validation.
4. **Queue Filtering & Ordering:** `SuperAdminReviewQueuePage` needs compact task-oriented filters (Pending Review, Resubmitted, Awaiting Corrections, Completed) and oldest-eligible-pending-first default ordering.

---

## 5. Proposed End-to-End Lifecycle
Maps presentation states strictly to existing persisted `CollegeApprovalStatus` / `RegistrationStatus` / `User.emailVerified` values without inventing fake persisted statuses:
- **Email Verification Required** (`!emailVerified`): Verification prompt + owner-only resend.
- **Draft / Setup In Progress** (`DRAFT` / `CORRECTION_DRAFT` with incomplete requirements): Editable institutional info + category-wise document upload.
- **Ready to Submit** (`DRAFT` / `CORRECTION_DRAFT` with all mandatory + requested items satisfied): Primary `Submit Application` action enabled.
- **Submitted / Under Review** (`SUBMITTED` / `RESUBMITTED`): Strictly read-only institutional info and documents; no edit/replace/delete/submit actions.
- **Action Required** (`ACTION_REQUIRED`): Displays structured correction tasks; `Start Correction` (`POST /correction-draft`) unlocks editing.
- **Approved** (`APPROVED`): Unlocks full College Dashboard when `CollegeStatus == ACTIVE`.
- **Rejected** (`REJECTED`): Read-only terminal decision view with reviewer reason.

---

## 6. Document Requirement Model
- **Baseline Mandatory (2):** `UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`.
- **Optional / Conditionally Requested:** `INSTITUTION_REGISTRATION_PROOF`, `ADDITIONAL_SUPPORTING_DOCUMENT`.
- **Constraints Preserved:** Max 5 active documents per revision, 10 MB max file size, accepted MIME types (PDF, PNG, JPEG, WEBP), authenticated streaming endpoints only.
- **Presentation Statuses Mapped to Backend:**
  - `Not Uploaded` (no active doc in category)
  - `Uploaded / Awaiting Verification` (`PENDING`)
  - `Verified` (`ACCEPTED`)
  - `Correction Required` (`REJECTED`)
  - `Replaced / Superseded` (historical `purgedAt` / replaced doc)

---

## 7. Structured Correction Request Model
To avoid fragile free-text parsing (`UX-BD-08`) and ensure backend resubmission validation:
- **New Entity / Table (`college_correction_requests`):**
  - `id`, `college_id`, `registration_id` (scoped to the `ACTION_REQUIRED` revision), `target_type` (`DOCUMENT_ISSUE`, `INFO_ISSUE`, `ADDITIONAL_DOCUMENT`), `target_document_category` (nullable), `target_document_id` (nullable), `target_section_or_field` (nullable), `reason`, `instructions`, `resolved_in_revision_id` (nullable), `created_by_user_id`, `created_at`.
- **Lifecycle:**
  - Created atomically when Super Admin submits `ACTION_REQUIRED` decision.
  - Surfaced to `COLLEGE_OWNER` as actionable correction tasks in `APP-UI-01`.
  - Validated on `POST /submit` for `CORRECTION_DRAFT`: any `ADDITIONAL_DOCUMENT` request requires an active uploaded document in that category; any `DOCUMENT_ISSUE` requires replacement upload if the target document is `REJECTED`.
  - Unchanged `ACCEPTED` documents carry forward their verification status; replaced documents reset to `PENDING` for reviewer re-verification.

---

## 8. Backend, API, and Database Impact
- **Database Migration (`V11__structured_correction_requests.sql`):**
  - Backward-compatible, non-destructive `CREATE TABLE college_correction_requests (...)` with foreign keys to `colleges(id)` and `college_registrations(id)`.
  - Existing `ACTION_REQUIRED` applications without rows in `college_correction_requests` continue to work using existing `reviewNotes` + document rejections (graceful fallback).
- **API Extensions:**
  - `POST /api/v1/super-admin/colleges/reviews/{collegeId}/decision`: Optional `correctionRequests[]` list when `decision == ACTION_REQUIRED`.
  - `GET /api/v1/college-registrations/my-application` & `GET /api/v1/super-admin/colleges/reviews/{collegeId}`: Include `correctionRequests[]` for the active/previous revision.
  - `GET /api/v1/super-admin/colleges/reviews`: Support filter tabs (`PENDING_REVIEW`, `RESUBMITTED`, `ACTION_REQUIRED`, `COMPLETED`) and default oldest-pending-first sort.

---

## 9. College Owner Page and Component Plan (`APP-UI-01`)
- **`OnboardingStatusPage.tsx`:** Guided workspace with header (institution identity, status badge, progress bar, primary next action), 2-column desktop layout (main task sections + sticky summary/history sidebar on desktop, stacked on mobile).
- **Category-Wise Document Cards:** Dedicated card per mandatory/requested category showing requirement explanation, accepted formats/10 MB limit, upload/replace/delete controls (only when editable), preview button, verification badge, and reviewer correction reason.
- **Correction Tasks Panel:** Lists structured `DOCUMENT_ISSUE`, `INFO_ISSUE`, and `ADDITIONAL_DOCUMENT` items with direct jump/action links.

---

## 10. Super Admin Page and Component Plan (`APP-UI-03`)
- **`SuperAdminReviewQueuePage.tsx`:** Compact search, status filter pills, resubmission/revision badges, submission date, institution name/code, affiliated university, pagination, and `Review` action.
- **`CollegeReviewDetailPage.tsx`:** Application header + balanced 2-column review workspace (Institutional Info, University Affiliation, Authorized Representative, Verification Documents, Revision History + Review Summary & Decision Panel).
- **`DocumentPreviewReviewModal.tsx`:** Large responsive dialog (`max-w-5xl`) with scrollable PDF/image preview, metadata, verification status, `Accept` / `Reject` actions with mandatory reason on reject, keyboard accessibility, and loading/unsupported-preview states.

---

## 11. Responsive and Theme Strategy
- Breakpoints covered: `360px`/`390px` mobile, `768px` tablet, `1024px` small desktop, `1440px` standard, `1920px` large, `3840px` 4K (`max-w-7xl` container cap).
- Semantic Tailwind CSS tokens (`bg-background`, `bg-card`, `text-foreground`, `border-border`) supporting Light, Dark, and System themes with zero hard-coded light-mode colors.

---

## 12. Security and Data-Integrity Guardrails
- `COLLEGE_OWNER`-only onboarding mutations; `COLLEGE_ADMIN` and `SUPER_ADMIN` blocked from onboarding endpoints.
- Under-review (`SUBMITTED` / `RESUBMITTED`) applications strictly read-only on both backend and frontend.
- Authenticated document streaming only (no public URLs).
- Optimistic locking (`@Version`) and document approval gate on `APPROVE` preserved.

---

## 13. Existing Application Compatibility
- Existing `ACTION_REQUIRED` applications without structured `college_correction_requests` rows fall back cleanly to `reviewNotes` and document-level `REJECTED` reasons.

---

## 14. Combined Implementation Sequence
1. Shared workflow contracts and `college_correction_requests` model (`V11` migration + JPA entity/repository).
2. Backend extensions (`CollegeReviewService`, `CollegeOnboardingService`, queue query/sort).
3. Shared frontend components (status badges, document requirement card, correction task list).
4. `APP-UI-01` College Owner onboarding workspace.
5. `APP-UI-03` Super Admin approval queue and application review workspace.
6. `DocumentPreviewReviewModal` and structured correction request integration.
7. Focused integration, compilation, and build checks.

---

## 15. Minimal Focused Verification Strategy
- Focused backend integration tests for: `V11` migration, structured correction request creation & resubmission validation, conditional document enforcement, under-review read-only enforcement, and optimistic locking.
- Focused frontend Vitest tests for `APP-UI-01` and `APP-UI-03` workflows.
- `mvn compile`, `tsc -b`, and `vite build`.
- Broader responsive/theme/UI acceptance deferred to `APP-UI-05`; full regression deferred to Phase 13.

---

## 16. Material Unresolved Business Decisions
1. **Free-text `ACTION_REQUIRED` compatibility:** Confirm whether `ACTION_REQUIRED` decisions may still be submitted with `reviewNotes` alone (zero structured `correctionRequests[]`) or if at least one structured correction item should be mandatory going forward.
2. **Additional Document Category:** Confirm whether `INSTITUTION_REGISTRATION_PROOF` and `ADDITIONAL_SUPPORTING_DOCUMENT` are sufficient for conditional requests, or if a dedicated `INSTITUTIONAL_AUTHORIZATION_LETTER` enum value should be added in `DocumentCategory`.

---

## 17. Implementation Readiness Verdict
**Verdict:** `READY FOR PROJECT-OWNER REVIEW` — Implementation may begin upon approval of this plan and resolution of the two material decisions in Section 16.
