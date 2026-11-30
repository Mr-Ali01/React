# Acadlytic — Targeted Administrator Invitation Visibility Fix Report v1.0

## 1. Task Identity
- **Project:** Acadlytic — Academic Intelligence Platform
- **Affected Route:** `/admin/colleges/:collegeId` (e.g., `/admin/colleges/6`)
- **Date:** 2026-11-30
- **Status:** `PENDING PROJECT OWNER REVIEW & APPROVAL`

---

## 2. Root Cause
In `frontend/src/pages/admin/SuperAdminCollegeDetailPage.tsx`, the **Resend Pending Invitation** button inside the **College Administrator** card was rendered **unconditionally** whenever the page loaded (`disabled={!canAssignAdmin || resendMutation.isPending}`), with no check on whether an eligible pending administrator invitation existed.

As a result, colleges with an **ACTIVE and Verified** administrator (or with no administrator and no pending invitation) displayed the `Resend Pending Invitation` button, and clicking it triggered `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`, which the backend rejected with HTTP `409 Conflict` (`NO_PENDING_ADMIN_INVITATION`: *"This college does not have a pending College Admin invitation."*).

---

## 3. Backend Eligibility Rules & DTO Contract Limitation

### 3.1 Actual Backend Eligibility Rules (`CollegeAdminService.java`)
`CollegeAdminService.resendInvitation(collegeId, httpRequest)` permits invitation reissue only when:
1. The college is eligible for admin management (`validateCollegeEligibleForAdminManagement`: not `permanentlyRejected`, `archivedAt == null`, `approvalStatus == APPROVED`, `status != PENDING_VERIFICATION`, `status != INACTIVE`).
2. `college.getPendingAdminUserId() != null`.
3. The referenced `pendingUser` exists, has `status == UserStatus.INACTIVE`, `!isEmailReleased()`, `role == Role.COLLEGE_ADMIN`, and belongs to `college.getId()`. (Expired invitation tokens remain eligible for reissue as long as the pending user is `INACTIVE`.)

### 3.2 Exact DTO Contract Limitation & Proposed Smallest Solution
- **Limitation Observed:** `GET /api/v1/super-admin/colleges/{id}` returns `SuperAdminCollegeDetailResponse.java`, which exposes only `activeAdmin: ActiveAdminSummary` (queried via `UserStatus.ACTIVE`) and **omits** `college.getPendingAdminUserId()` / `pendingAdmin`. Only `POST /api/v1/super-admin/colleges/{id}/admin/assign` returns `pendingAdmin: PendingAdminSummary` (`AssignCollegeAdminResponse`).
- **Impact Without Backend Change:** Within the same client session after **Assign / Replace Admin**, `SuperAdminCollegeDetailPage` holds `pendingAdmin` in local state and can determine eligibility accurately. Across a full browser reload or new session, however, the frontend cannot distinguish from `GET /api/v1/super-admin/colleges/{id}` alone whether a college has a pre-existing unaccepted `pendingAdminUserId` or none at all.
- **Smallest Necessary Proposed Solution (Deferred — Not Applied Without Authorization):** Add a nullable `PendingAdminSummary pendingAdmin` field to `SuperAdminCollegeDetailResponse` (populated in `CollegeManagementService.buildDetailResponse` when `college.getPendingAdminUserId() != null` and that user is `INACTIVE`), and initialize/sync `SuperAdminCollegeDetailPage` from `college.pendingAdmin ?? localPendingAdmin`.

---

## 4. Targeted Frontend Correction Applied

### Files Modified
1. `frontend/src/pages/admin/SuperAdminCollegeDetailPage.tsx`
   - Derived `isPendingAcceptedInDetail` so that if `college.activeAdmin` refreshes to `ACTIVE` with the pending admin's `userId` or `email`, the stale local `pendingAdmin` state is suppressed (`activePendingAdmin = null`).
   - Added fail-closed visibility condition:
     ```ts
     const canResendInvitation = Boolean(
       canAssignAdmin &&
         activePendingAdmin &&
         activePendingAdmin.status === 'INACTIVE'
     );
     ```
   - Conditionally rendered the `Resend Pending Invitation` button **only** when `canResendInvitation` is `true`, and gated `handleResendInvitation` on `canResendInvitation`.
   - On `NO_PENDING_ADMIN_INVITATION` or `INVITATION_ALREADY_ACCEPTED` error responses, cleared `pendingAdmin` and called `refetch()` so stale eligibility immediately clears.
   - Preserved all existing **Assign / Replace Admin** and **Change Status** controls and backend HTTP `409` validation.
2. `frontend/src/test/super-admin-colleges.test.tsx`
   - Added tests verifying that `Resend Pending Invitation` is hidden for active verified administrators and for colleges with no administrator.
   - Updated the `429 INVITATION_RESEND_COOLDOWN` test to assign an eligible pending (and expired `invitationExpiresAt`) `INACTIVE` admin before testing resend.
   - Added verification that after invitation acceptance (`NO_PENDING_ADMIN_INVITATION` / detail refresh to `ACTIVE` admin), both the pending banner and `Resend Pending Invitation` button disappear.

---

## 5. Verification Results
Executed from `c:\React\Acadlytic\frontend` after final edits:
```text
npx vitest run src/test/super-admin-colleges.test.tsx && npx tsc -b && npm run build
```
- **Vitest (`src/test/super-admin-colleges.test.tsx`):** `1` test file, **`9 passed (9)`** (`Exit code 0`).
- **TypeScript (`npx tsc -b`):** Passed (`Exit code 0`).
- **Production Build (`npm run build`):** `tsc && vite build` transformed 2,427 modules cleanly (`dist/assets/index-DfAwhotN.js`, `Exit code 0`).
- **Constraints Respected:** No backend changes, no database/migration changes, no new dependencies, no Master Context update, no Phase 05 work, and no unrelated UI redesign.

---

`PENDING PROJECT OWNER REVIEW & APPROVAL`
