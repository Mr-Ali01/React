# Acadlytic — TO-01 + TO-02 Combined Implementation Report v1.0

## 1. Document Identity
- **Milestone:** Tenant Ownership, Administration & Access Control Architecture Amendment
- **Modules:** TO-01 (Role & Database Migration Foundation) + TO-02 (Registration, Authentication & Access Control Alignment)
- **Approved Baselines:**
  - `docs/architecture-amendments/Acadlytic_Tenant_Ownership_Architecture_Impact_Inspection_and_Module_Breakdown_v1.0.md`
  - `docs/architecture-amendments/Acadlytic_Tenant_Ownership_Architecture_Impact_Inspection_and_Module_Breakdown_v1.1.md`
- **Date:** 2026-11-30
- **Status:** `TO-01 + TO-02 IMPLEMENTATION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`

---

## 2. Executive Summary
Combined Round 1 (**TO-01 + TO-02**) has been implemented across backend and frontend without touching the shared development database (`127.0.0.1:3306/acadlytic`).
- **TO-01** introduces `Role.COLLEGE_OWNER`, adds `User.revokedAt`, creates `V10__tenant_ownership_role.sql`, and adds version-scoped `V10TenantOwnershipMigrationPreflightCallback.java`.
- **TO-02** aligns registration (`COLLEGE_OWNER`), authentication/hydration, `CollegeAccessGuard`, `SessionValidationFilter`, restricted onboarding, `resendVerification` (owner-only), shared college/account profile endpoints, review/lifecycle owner lookups, and frontend `UserRole`, route guards, navigation, `LoginPage`, and `VerifyEmailPage`.

---

## 3–9. TO-01 Implementation Details
- **Migration Version & Schema (`backend/src/main/resources/db/migration/V10__tenant_ownership_role.sql`):**
  1. Extends `chk_users_role` to include `'COLLEGE_OWNER'` and adds `users.revoked_at TIMESTAMP NULL`.
  2. Deterministically promotes unambiguous `ACTIVE` `COLLEGE_ADMIN` accounts on non-archived, non-permanently-rejected colleges to `COLLEGE_OWNER`, and promotes original `COLLEGE_REGISTRATION_CREATED.actor_user_id` accounts on archived/permanently rejected colleges without reactivating `INACTIVE` accounts or mutating `email_released`.
  3. **BD-12 Legacy Invitation Retirement:** Revokes unused `INVITATION` tokens in `auth_tokens`, releases `email_released = TRUE` for never-verified `INACTIVE` pending invitees, clears `colleges.pending_admin_user_id = NULL`, and marks `PENDING`/`PROCESSING` `COLLEGE_ADMIN_INVITATION` rows in `outbox_emails` as `FAILED_PERMANENT` with `{"scrubbed":true}`.
  4. **Session Invalidation:** Deletes `SPRING_SESSION` rows matching `CONCAT('USER:', u.id)` for migrated `COLLEGE_OWNER` accounts while preserving `SUPER_ADMIN` sessions.
  5. **Ownership & Delegated Slot Invariants:** Adds `chk_users_college_owner_tenant` (`role <> 'COLLEGE_OWNER' OR college_id IS NOT NULL`), status-independent `college_owner_college_id` virtual column + `uk_users_single_college_owner`, and updates `active_college_admin_college_id` to `role = 'COLLEGE_ADMIN' AND status IN ('ACTIVE', 'SUSPENDED')`.
- **Preflight & Abort Safety (`V10TenantOwnershipMigrationPreflightCallback.java`):** Version-scoped to `TARGET_VERSION = "10"` (`BEFORE_EACH_MIGRATE`). Aborts before any DDL/DML if any `COLLEGE_ADMIN` has `college_id IS NULL`, any non-archived/non-rejected college has `COLLEGE_ADMIN_REPLACED` audit history, or any non-archived/non-rejected college has `!= 1` `ACTIVE` `COLLEGE_ADMIN`.
- **Lifecycle Metadata Contract (`User.revokedAt`):** Reserved for explicit administrative revocation in **TO-03** (`BD-11`); never backfilled indiscriminately for existing `INACTIVE` users.

---

## 10–14. TO-02 Implementation Details
- **Registration (`CollegeRegistrationService.java`):** Initial registrant created with `Role.COLLEGE_OWNER` and `AuditEventType.COLLEGE_REGISTRATION_CREATED` recorded with `Role.COLLEGE_OWNER`, preserving existing 15-field request/response DTOs.
- **Authentication & Guards (`AuthService.java`, `CollegeAccessGuard.java`, `SessionValidationFilter.java`):**
  - `AuthService.login`, `getCurrentUser`, and `forgotPassword` hydrate/validate college state for both `COLLEGE_OWNER` and `COLLEGE_ADMIN`.
  - `AuthService.resendVerification` restricted to `Role.COLLEGE_OWNER`.
  - `CollegeAccessGuard.requireSameTenant` allows `COLLEGE_OWNER` and `COLLEGE_ADMIN`; `requireRestrictedOnboardingAccess` restricts to `COLLEGE_OWNER`; added `requireApprovedAndActiveOwnerCollege()` for TO-03.
  - `SessionValidationFilter` enforces live college lifecycle checks (`SUSPENDED`, `INACTIVE`, `permanentlyRejected`) for both `COLLEGE_OWNER` and `COLLEGE_ADMIN`.
- **Shared Profile & Review/Lifecycle Lookups:**
  - `CollegeProfileController`, `CollegeAccountProfileController`, and `CollegeAccountProfileService` widened to `COLLEGE_OWNER` and `COLLEGE_ADMIN`.
  - `CollegeReviewService`, `CollegeManagementService`, and `CollegeLifecycleService` primary institutional contact queries updated to `Role.COLLEGE_OWNER`.
- **Frontend Alignment (`types/index.ts`, `routes/index.tsx`, `CollegeApprovalGuard.tsx`, `navigation.ts`, `AccountDropdown.tsx`, `LoginPage.tsx`, `VerifyEmailPage.tsx`):**
  - `UserRole` updated to `'SUPER_ADMIN' | 'COLLEGE_OWNER' | 'COLLEGE_ADMIN'`.
  - `/onboarding-status` and registration `VerifyEmailPage` `canResend` restricted to `COLLEGE_OWNER`; `/college/dashboard`, `/college/profile`, `/college/settings/profile` shared by `COLLEGE_OWNER` and `COLLEGE_ADMIN`; unapproved `COLLEGE_ADMIN` routed to `/unauthorized` (never `/onboarding-status`).

---

## 15–16. Files Created & Modified
- **Created:**
  - `backend/src/main/resources/db/migration/V10__tenant_ownership_role.sql`
  - `backend/src/main/java/com/acadlytic/modules/colleges/migration/V10TenantOwnershipMigrationPreflightCallback.java`
  - `docs/architecture-amendments/Acadlytic_TO-01_TO-02_Combined_Implementation_Report_v1.0.md`
- **Modified (Backend):** `Role.java`, `User.java`, `CollegeAccessGuard.java`, `SessionValidationFilter.java`, `AuthService.java`, `CollegeAccountProfileController.java`, `CollegeAccountProfileService.java`, `CollegeProfileController.java`, `CollegeProfileService.java`, `CollegeRegistrationService.java`, `CollegeOnboardingService.java`, `CollegeLifecycleService.java`, `CollegeManagementService.java`, `CollegeReviewService.java`, `AuthServiceUnitTest.java`.
- **Modified (Frontend):** `types/index.ts`, `routes/index.tsx`, `CollegeApprovalGuard.tsx`, `navigation.ts`, `AccountDropdown.tsx`, `LoginPage.tsx`, `VerifyEmailPage.tsx`, `auth-token-workflows.test.tsx`, `email-verification.test.tsx`, `college-approval-guard.test.tsx`, `phase04-route-guards.test.tsx`, `ui-foundation.test.tsx`.

---

## 17. Six-Guardrail Compliance Matrix
- **A (Credential/token/session invalidation on revoke):** Schema (`revoked_at`) + V10 session cleanup implemented; revoke endpoint deferred to TO-03.
- **B (No security-suspension bypass):** `active_college_admin_college_id` updated to `status IN ('ACTIVE', 'SUSPENDED')`; `revoked_at` contract established.
- **C (Stale invitation protection):** Deferred to TO-03/TO-04.
- **D (Evidence-based migration without hard-coded IDs):** Implemented in `V10__tenant_ownership_role.sql` + `V10TenantOwnershipMigrationPreflightCallback.java`.
- **E (Owner-only onboarding & role-appropriate nav):** Implemented in `CollegeAccessGuard`, `routes/index.tsx`, `CollegeApprovalGuard.tsx`, `navigation.ts`, `LoginPage.tsx`.
- **F (Coordinated cutover & shared DB safety):** Shared `127.0.0.1:3306/acadlytic` untouched.

---

## 18–22. Verification Results & Database Isolation Evidence
- **Database Isolation:** Inspected `backend/src/test/resources/application-test.yml` (no datasource URL pointing to `127.0.0.1:3306`). No Flyway migrate/clean/repair or backend startup was executed against `127.0.0.1:3306/acadlytic`; the shared database remains **100% untouched**.
- **Backend Compile (`mvn test-compile -q`):** Passed (exit code `0`).
- **Backend Focused Unit Tests (`mvn test -Dtest=AuthServiceUnitTest,CollegeAdminServiceUnitTest`):** `26` tests run, `0` failures, `0` errors (`AuthServiceUnitTest`: 15/15, `CollegeAdminServiceUnitTest`: 11/11; exit code `0`).
- **Isolated V10 Testcontainers Migration Integration Test:** *Not executed in this round* (pending TO-03/TO-05 Testcontainers integration suite).
- **Frontend Focused Vitest (`npx vitest run src/test/auth-token-workflows.test.tsx src/test/email-verification.test.tsx src/test/auth-recovery.test.tsx src/test/reset-password-validation.test.tsx src/test/college-approval-guard.test.tsx src/test/phase04-route-guards.test.tsx src/test/role-guard.test.tsx src/test/ui-foundation.test.tsx src/test/registration-wizard.test.tsx`):** `9` files passed, **`80 passed (80)`** (exit code `0`).
- **Frontend TypeScript & Build (`npx tsc -b && npm run build`):** Passed (`2,427` modules transformed, exit code `0`).

---

## 23–25. Remaining Dependencies & Deferred Items
- **TO-03:** Tenant-scoped `COLLEGE_OWNER` admin management APIs (`/api/v1/college/administrators/**`), `BD-11` reinstatement, `expectedCollegeVersion` stale protection, and retirement of legacy `SUPER_ADMIN` admin mutation endpoints.
- **TO-04:** Frontend `CollegeAdministratorsPage`, owner-only nav, and removal of routine admin controls from `SuperAdminCollegeDetailPage`.
- **TO-05 & Cutover:** Testcontainers V10 upgrade/preflight-abort integration tests, consolidated regressions, and project-owner-authorized cutover on `127.0.0.1:3306/acadlytic`.

---

`TO-01 + TO-02 IMPLEMENTATION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`
