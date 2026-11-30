# Acadlytic — TO-03 + TO-04 Combined Implementation Report v1.0

## 1. Document Identity
- **Milestone:** Tenant Ownership, Administration & Access Control Architecture Amendment
- **Modules:** TO-03 (Tenant Administrator Management APIs & Super Admin Retirement) + TO-04 (Frontend Owner Administration Integration)
- **Date:** 2026-11-30
- **Status:** `TO-03 + TO-04 IMPLEMENTATION_COMPLETE — ALL CONSOLIDATED TESTING DEFERRED TO TO-05 — PENDING PROJECT OWNER REVIEW`

---

## 2. Executive Summary
Combined Round 2 (**TO-03 + TO-04**) has been implemented across backend and frontend. In accordance with project-owner direction, **all backend and frontend test executions are deferred to TO-05**; only `mvn test-compile`, `npx tsc -b`, and `npm run build` were executed. The shared development database (`127.0.0.1:3306/acadlytic`) remains **completely untouched**.

---

## 3. TO-03 Backend Implementation
- **Tenant-Scoped API (`TenantAdminManagementController.java`, `TenantAdminManagementService.java`):**
  - `GET /api/v1/college/administrators` → `TenantAdminStateResponse` (owner, nullable active/suspended delegated admin, nullable pending invitation with expiry, `collegeVersion`, `canManageAdministrators`).
  - `POST /api/v1/college/administrators/invite` → Invites new `INACTIVE` `COLLEGE_ADMIN` or reinstates eligible revoked same-tenant `COLLEGE_ADMIN` (`BD-11`), enforcing `expectedCollegeVersion`, `PENDING_INVITATION_ALREADY_EXISTS`, and `ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS` (`409`).
  - `POST /api/v1/college/administrators/pending-invitation/resend` → Requires `expectedCollegeVersion` + `expectedTargetUserId`, enforces 60s DB cooldown (`429`) and rate limits, revokes prior `INVITATION` token, issues fresh 72h token, and synchronously advances `college.version`.
  - `DELETE /api/v1/college/administrators/pending-invitation` → Requires `expectedCollegeVersion` + `expectedTargetUserId`, revokes `INVITATION` tokens, clears `pending_admin_user_id`, releases email only when never-verified and never-revoked (`revokedAt == null`), and records `COLLEGE_ADMIN_INVITATION_CANCELLED`.
  - `POST /api/v1/college/administrators/active/revoke` → Requires `expectedCollegeVersion` + `expectedTargetUserId`, sets `status = INACTIVE`, sets `revokedAt = now` **only** when `status == ACTIVE` (preserving security-suspension lock so `SUSPENDED -> revoke -> reinstate` is impossible), replaces `passwordHash` with unusable random hash, clears `pendingEmail`, revokes all `AuthToken`s, advances `college.version`, records `COLLEGE_ADMIN_REVOKED`, and revokes all Spring Session JDBC sessions via `SessionRevocationService.revokeAllSessionsForUser`.
- **Authorization & Concurrency:** `@PreAuthorize("hasRole('COLLEGE_OWNER')")` + `CollegeAccessGuard.requireApprovedAndActiveOwnerCollege()`; canonical lock order `College -> User(s) -> AuthToken(s)`.
- **Invitation Acceptance (`AuthService.acceptInvitation`):** Clears `user.setRevokedAt(null)` and revokes incompatible `PASSWORD_RESET` / `EMAIL_CHANGE` tokens upon acceptance.
- **Legacy Super Admin Retirement (`SuperAdminCollegeController.java`):** `PUT /api/v1/super-admin/colleges/{id}/admin` and `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation` now fail closed with `403 FORBIDDEN`.
- **Super Admin Read-Only Ownership Visibility (`SuperAdminCollegeDetailResponse.java`, `CollegeManagementService.java`):** Exposes `collegeOwner`, `activeAdmin` (`ACTIVE` or `SUSPENDED`), and `pendingInvitation`.
- **Outbox & Audit (`AuditEventType.java`, `EmailTemplateRenderer.java`):** Added `COLLEGE_ADMIN_INVITATION_CANCELLED`, `COLLEGE_ADMIN_REVOKED`, `COLLEGE_ADMIN_REINSTATED`; updated `COLLEGE_ADMIN_INVITATION` email copy to reference the institution's College Owner.

---

## 4. TO-04 Frontend Implementation
- **Owner-Only Administrators Page (`frontend/src/pages/college/CollegeAdministratorsPage.tsx`):**
  - Mounted at `/college/administrators` (`routes/index.tsx`) behind `RoleGuard allowedRoles={['COLLEGE_OWNER']}` + `CollegeApprovalGuard`.
  - Displays read-only **Institutional Owner**, **Delegated Administrator** (with `Invite Administrator` modal or `Revoke Access` confirmation), and **Pending Invitation** (with `Resend Invitation` and `Cancel Invitation` confirmations), handling `409 STALE_COLLEGE_VERSION` / `STALE_ADMIN_STATE` via authoritative refetch.
- **Navigation (`frontend/src/config/navigation.ts`):** Added `Administrators` (`/college/administrators`) under `Administration` exclusively for `COLLEGE_OWNER`.
- **API & Hooks (`frontend/src/services/tenantAdminService.ts`, `frontend/src/hooks/useTenantAdministrators.ts`, `frontend/src/types/index.ts`):** Typed endpoints and TanStack Query hooks.
- **Super Admin Cleanup (`frontend/src/pages/admin/SuperAdminCollegeDetailPage.tsx`):** Removed `Assign / Replace Admin`, `AssignCollegeAdminModal`, `Resend Pending Invitation`, and `useResendAdminInvitation`; replaced with read-only **College Owner**, **Delegated Administrator**, and **Pending Administrator Invitation** status.
- **Invitation Acceptance Copy (`frontend/src/pages/auth/AcceptInvitationPage.tsx`):** Updated expired/invalid guidance to reference the institution's College Owner.

---

## 5. Build Verification Outcomes (Executed)
- **Backend (`mvn test-compile -q`):** Passed (exit code `0`).
- **Frontend TypeScript & Build (`npx tsc -b && npm run build`):** Passed (`2,430` modules transformed, `dist/` built cleanly, exit code `0`).
- **Shared Database (`127.0.0.1:3306/acadlytic`):** Untouched.

---

## 6. Deferred Verification (To Be Executed in TO-05)
All backend unit/integration tests, V10 Testcontainers migration tests, `CollegeRegistrationIntegrationTest` (standalone), `CollegeOnboardingIntegrationTest` (standalone), and frontend Vitest suites (including new `CollegeAdministratorsPage` and updated `SuperAdminCollegeDetailPage` tests) are deferred to **TO-05**.

---

`TO-03 + TO-04 IMPLEMENTATION_COMPLETE — ALL CONSOLIDATED TESTING DEFERRED TO TO-05 — PENDING PROJECT OWNER REVIEW`
