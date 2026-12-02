# Acadlytic — APP-UI-01 + APP-UI-03 Combined Implementation Plan v1.1

**Baseline:** `Acadlytic_APP-UI-01_APP-UI-03_Combined_Implementation_Plan_v1.0.md`  
**Milestone:** Internal Application UI/UX Refinement — SaaS-Level Workflow and Responsive Design  
**Round:** Round 1 (`APP-UI-01` + `APP-UI-03`)  
**Date:** 2026-12-01  
**Status:** `APP-UI-01 + APP-UI-03 COMBINED PLAN v1.1 — READY FOR FINAL REVIEW`

---

## 1. Revision History
- **v1.0 (2026-12-01):** Initial combined planning baseline (`UX-BD-01`–`UX-BD-10`), AS-IS inspection, and initial structured correction proposal.
- **v1.1 (2026-12-01):** Consolidated final planning correction recording `UX-BD-11` and `UX-BD-12`, and resolving Findings 01–05 (allowlisted `INFO_ISSUE` validation, correction resolution lifecycle, conditional document gates, correction target integrity, and V11 migration/compatibility).

---

## 2. Newly Approved Business Decisions (`UX-BD-11` & `UX-BD-12`)
`UX-BD-01` through `UX-BD-10` remain unchanged.
- **`UX-BD-11`:** Every new `ACTION_REQUIRED` decision must contain at least one valid structured correction item. Existing historical free-text-only `ACTION_REQUIRED` applications must remain supported.
- **`UX-BD-12`:** Add `INSTITUTIONAL_AUTHORIZATION_LETTER` as a dedicated conditional document category. Retain the 10 MB per-file limit and maximum 5 active documents.

| Category | Requirement |
|---|---|
| `UNIVERSITY_AFFILIATION_CERTIFICATE` | Mandatory |
| `AUTHORIZED_SIGNATORY_ID` | Mandatory |
| `INSTITUTION_REGISTRATION_PROOF` | Conditional |
| `INSTITUTIONAL_AUTHORIZATION_LETTER` | Conditional |
| `ADDITIONAL_SUPPORTING_DOCUMENT` | Conditional |

---

## 3. Resolution of Findings 01–05

### Finding 01 — Information Correction Validation (`INFO_ISSUE`)
- **Allowlisted Targets:** Only canonical editable application fields/logical sections are permitted:
  - Individual fields: `collegeName`, `collegeCode`, `affiliatedUniversityName`, `accreditationDetails`, `addressLine1`, `addressLine2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `websiteUrl`, `establishedYear`.
  - Logical sections: `INSTITUTIONAL_PROFILE`, `UNIVERSITY_AFFILIATION`, `CONTACT_AND_ADDRESS`.
  - Arbitrary frontend-supplied field names or immutable/system fields (`id`, `status`, `approvalStatus`, `version`, `ownerEmail`) are rejected (`400 INVALID_CORRECTION_TARGET`).
- **Validation Against Source Revision:** On `POST /submit` of a `CORRECTION_DRAFT`, the backend compares the draft's field values against the source `ACTION_REQUIRED` revision. For field-level `INFO_ISSUE`, the target field must differ from the source revision (or for a logical section, at least one field in that section must differ), **unless** the owner provides an explicit `applicantExplanation` (e.g., when a reviewer requested clarification rather than a value change).
- **Completion vs. Acceptance:** Applicant completion (`addressed = true` / changed value) is distinct from reviewer acceptance. A changed field never automatically becomes verified; the reviewer must explicitly verify and `APPROVE` (or issue another `ACTION_REQUIRED`).

### Finding 02 — Correction Resolution Lifecycle
`resolved_in_revision_id` is **not** set on resubmission alone.
- **Lifecycle Stages:**
  1. **Correction Requested:** `ACTION_REQUIRED` creates `college_correction_requests` rows scoped to `source_registration_id` with `resolution_status = 'OPEN'`.
  2. **Correction Draft In Progress:** `POST /correction-draft` creates the next `CollegeRegistration` revision; open correction items remain `OPEN`.
  3. **Resubmitted:** `POST /submit` validates all `OPEN` items are addressed by the applicant (setting `addressed_in_revision_id = draft.id` and optional `applicant_explanation`), transitioning the application to `RESUBMITTED` while `resolution_status` remains `PENDING_REVIEW`.
  4. **Reviewer Re-Verification:** Super Admin reviews the `RESUBMITTED` revision.
  5. **Accepted or Further Correction Required:**
     - `APPROVE` marks all `PENDING_REVIEW` items `ACCEPTED` and sets `resolved_in_revision_id = current_registration_id`.
     - Another `ACTION_REQUIRED` carries forward any unaccepted/still-applicable conditional requirements and creates new `OPEN` items for the new cycle, preserving full per-revision traceability.

### Finding 03 — Conditional Document Enforcement
- **Resubmission Gate (`POST /submit`):**
  - Both baseline mandatory categories (`UNIVERSITY_AFFILIATION_CERTIFICATE`, `AUTHORIZED_SIGNATORY_ID`) must have an active non-purged document.
  - Every `OPEN` `ADDITIONAL_DOCUMENT` request must have an active non-purged document in the requested category.
  - Every `OPEN` `DOCUMENT_ISSUE` targeting a `REJECTED` document must have a replacement active document uploaded in that category (previously `REJECTED` or `purgedAt != null` documents do not satisfy the gate).
  - Max 5 active documents and 10 MB per-file limits remain enforced.
- **Final Approval Gate (`POST /{collegeId}/decision` with `APPROVE`):**
  - Both baseline mandatory categories must be `ACCEPTED`.
  - Every applicable requested conditional document category must have an `ACCEPTED` active document.
  - Any `PENDING` or `REJECTED` required document blocks `APPROVE` (`409` / `DOCUMENTS_REJECTED` DEF-01 protection preserved).
- **Repeated Correction Cycles:** Unresolved `ADDITIONAL_DOCUMENT` requirements carry forward across subsequent `ACTION_REQUIRED` cycles until `APPROVE`. Unchanged `ACCEPTED` documents carry forward; replacement documents reset to `PENDING` for fresh verification.

### Finding 04 — Correction Target Integrity
- **`DOCUMENT_ISSUE`:** `target_document_id` must belong to `college_id` and the reviewed `registration_id`, and must not be purged.
- **`INFO_ISSUE`:** `target_section_or_field` must be in the server-side allowlist; `target_document_id` and `target_document_category` must be `NULL`.
- **`ADDITIONAL_DOCUMENT`:** `target_document_category` must be one of the 3 conditional categories (`INSTITUTION_REGISTRATION_PROOF`, `INSTITUTIONAL_AUTHORIZATION_LETTER`, `ADDITIONAL_SUPPORTING_DOCUMENT`), and total required categories must not exceed the 5-document active limit.
- **Shared Constraints:**
  - `reason` and `instructions` are mandatory non-blank strings.
  - Duplicate targets within the same `ACTION_REQUIRED` decision are rejected (`400 DUPLICATE_CORRECTION_TARGET`).
  - Zero structured items on a new `ACTION_REQUIRED` decision is rejected (`400 CORRECTION_ITEMS_REQUIRED`, `UX-BD-11`).
  - Optimistic locking (`expectedVersion`) and atomic transaction rollback apply across decision + correction-item persistence.

### Finding 05 — V11 Migration and Backward Compatibility
- **Migration (`V11__structured_correction_requests.sql`):**
  - Alters `college_registration_documents` `CHECK` constraint (originally in `V4__college_registration_schema.sql`) to include `INSTITUTIONAL_AUTHORIZATION_LETTER`.
  - Creates `college_correction_requests` with FKs to `colleges(id)`, `college_registrations(id)` (`source_registration_id`, `addressed_in_revision_id`, `resolved_in_revision_id`), `college_registration_documents(id)` (`target_document_id`), `users(id)` (`created_by_user_id`), `CHECK` constraints on `target_type` and `resolution_status`, and indexes on `(college_id, source_registration_id)` and `(college_id, resolution_status)`.
- **Backward Compatibility:** Historical `ACTION_REQUIRED` applications, `CORRECTION_DRAFT`s, `ACCEPTED`/`REJECTED` documents, `SUBMITTED`, `APPROVED`, and `REJECTED` applications are untouched. No fake structured rows are fabricated from historical free-text notes; legacy `ACTION_REQUIRED` drafts without `college_correction_requests` rows remain operable under existing rules.
- **Cutover Safety:** Isolated V10-to-V11 Testcontainers MySQL 8.0.36 verification is required before any separately authorized `127.0.0.1:3306/acadlytic` backup, preflight, and cutover.

---

## 4. Exact Proposed API and DTO Changes
- `POST /api/v1/super-admin/colleges/reviews/{collegeId}/decision`: Add `List<CorrectionRequestInput> correctionRequests` (required non-empty when `decision == ACTION_REQUIRED`).
- `GET /api/v1/college-registrations/my-application` & `GET /api/v1/super-admin/colleges/reviews/{collegeId}`: Include `List<CorrectionRequestDto> correctionRequests`.
- `PUT /api/v1/college-registrations/my-application` / `POST /submit`: Support optional `Map<Long, String> correctionExplanations` for `INFO_ISSUE` clarification cases.
- `GET /api/v1/super-admin/colleges/reviews`: Add status filter (`PENDING_REVIEW`, `RESUBMITTED`, `ACTION_REQUIRED`, `COMPLETED`) and oldest-eligible-pending-first default sort.

---

## 5. Updated Frontend Workflow Integration
- Retains all v1.0 UI/UX decisions: guided `COLLEGE_OWNER` workspace, category-wise document cards (now 2 mandatory + 3 conditional), read-only under-review state, structured correction task panel with completion indicators, task-oriented `SUPER_ADMIN` queue, balanced review workspace, large responsive `DocumentPreviewReviewModal`, Light/Dark/System themes, and `360px`–`4K` responsiveness.

---

## 6. Updated Focused Verification Strategy
- Isolated V10-to-V11 migration + `INSTITUTIONAL_AUTHORIZATION_LETTER` constraint test.
- Mandatory structured correction enforcement (`UX-BD-11`) & historical free-text compatibility.
- `INFO_ISSUE` allowlist & unchanged-field validation.
- `DOCUMENT_ISSUE` replacement & `ADDITIONAL_DOCUMENT` resubmission/approval gates.
- Repeated correction-cycle carry-forward, cross-tenant/cross-revision target rejection, duplicate-target rejection, transaction rollback, and optimistic locking.
- Focused frontend Vitest tests + `mvn compile`, `tsc -b`, and `vite build`. (Broader UI acceptance deferred to `APP-UI-05`; full regression deferred to Phase 13.)

---

## 7. Final Implementation Sequence
1. `V11__structured_correction_requests.sql` + `DocumentCategory` + `CollegeCorrectionRequest` entity/repository.
2. Backend validation & lifecycle (`CollegeReviewService`, `CollegeOnboardingService`, queue query).
3. Shared frontend types, status badges, and document requirement cards.
4. `APP-UI-01` College Owner onboarding workspace & correction task panel.
5. `APP-UI-03` Super Admin queue, review workspace, and `DocumentPreviewReviewModal`.
6. Focused backend/frontend tests and build verification.

---

## 8. Remaining Material Blockers
- None. Visual reference designs will be finalized separately before implementation authorization.
