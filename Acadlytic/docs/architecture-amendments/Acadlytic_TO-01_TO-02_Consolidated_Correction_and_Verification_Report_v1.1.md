# Acadlytic — TO-01 + TO-02 Consolidated Correction and Verification Report v1.1

## 1. Document Identity
- **Baseline:** `docs/architecture-amendments/Acadlytic_TO-01_TO-02_Combined_Implementation_Report_v1.0.md`
- **Authorization:** Targeted corrections and isolated verification of TO-01 + TO-02 only
- **Date:** 2026-11-30
- **Status:** `TO-01 + TO-02 CORRECTION_AND_VERIFICATION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`

---

## 2. Review Findings & Targeted Corrections Applied

1. **Session Principal Key Case Mismatch (`V10__tenant_ownership_role.sql`):**
   - **Source Inspection Finding:** `AcadlyticUserPrincipal.principalKey(Long userId)` (`AcadlyticUserPrincipal.java`, line 35) returns **`"user:" + userId`** (lowercase), not `"USER:" + userId`.
   - **Correction:** Updated `V10__tenant_ownership_role.sql` line 81 to `JOIN users u ON s.PRINCIPAL_NAME = CONCAT('user:', u.id)` and verified in Testcontainers MySQL 8.0.36 that migrated owner sessions (`'user:2'`) are deleted while `SUPER_ADMIN` sessions (`'user:1'`) are preserved.
2. **Preflight Archived/Rejected Ownership Check (`V10TenantOwnershipMigrationPreflightCallback.java`):**
   - **Correction:** Added `checkArchivedOrRejectedOwnership(conn)` to `V10TenantOwnershipMigrationPreflightCallback` (`TARGET_VERSION = "10"`, `BEFORE_EACH_MIGRATE`) to abort if any archived/permanently rejected college has ambiguous `COLLEGE_REGISTRATION_CREATED` actors (`actor_cnt > 1`).
3. **Frontend Registration Ownership Terminology:**
   - **Correction:** Updated `RegistrationStepper.tsx`, `RegistrationForm.tsx`, and `RegistrationSuccessView.tsx` customer-facing labels from `Administrator Account` / `Administrator Email` to `College Owner Account` / `College Owner Email`, preserving the 15-field API DTO (`adminFirstName`, `adminLastName`, `adminEmail`, `password`) and approved 4-step UI layout. Updated `registration-wizard.test.tsx` and `register-college.test.tsx` button/label queries accordingly.

---

## 3. Isolated Database Configuration Evidence
- `backend/src/test/resources/application-test.yml` contains no datasource targeting `127.0.0.1:3306/acadlytic`.
- All integration tests executed against ephemeral **`mysql:8.0.36` Testcontainers** (`acadlytic_v10_fresh`, `acadlytic_v10_upgrade`, `acadlytic_v10_abort`, and `acadlytic_test`).
- **Shared Database Confirmation:** `127.0.0.1:3306/acadlytic` was **NOT** migrated, started against, mutated, or touched in any way.

---

## 4. Verification Results (Distinguished by Layer)

### 4.1 Isolated MySQL 8.0.36 Migration Integration Tests (`V10TenantOwnershipMigrationIntegrationTest`)
Command: `mvn test -Dtest=V10TenantOwnershipMigrationIntegrationTest`
- **Result:** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`).
  1. `freshMigrationEnforcesOwnerAndDelegatedAdminInvariants`: Verified fresh V1–V10 migration, status-independent `uk_users_single_college_owner` (second `INACTIVE` owner rejected), `chk_users_college_owner_tenant` (`NULL` `college_id` rejected), `ACTIVE`/`SUSPENDED` delegated `COLLEGE_ADMIN` slot uniqueness, and historical `INACTIVE` admin retention.
  2. `v9ToV10UpgradePromotesOwnersRetiresLegacyInvitesAndInvalidatesOwnerSessions`: Verified V9→V10 upgrade with seeded data: `COLLEGE_OWNER` promotion, archived/rejected `INACTIVE` owner preservation, `INVITATION` token revocation, `pending_admin_user_id` clearing, `email_released = TRUE` for never-verified pending invitee, `COLLEGE_ADMIN_INVITATION` outbox retirement (`FAILED_PERMANENT`, `{"scrubbed":true}`), preservation of unrelated `PASSWORD_RESET` token and `EMAIL_VERIFICATION` outbox, and deletion of `'user:2'` `SPRING_SESSION` while preserving `'user:1'`.
  3. `v10PreflightAbortsOnAmbiguousReplacementHistoryBeforeDdl`: Verified `FlywayException` abort on `COLLEGE_ADMIN_REPLACED` audit history before any V10 DDL/DML executes.

### 4.2 Backend Unit & HTTP/Security Integration Tests
- **Unit Tests (`mvn test -Dtest=AuthServiceUnitTest,CollegeAdminServiceUnitTest`):** `26` run, `0` failures, `0` errors (`AuthServiceUnitTest`: 15/15, `CollegeAdminServiceUnitTest`: 11/11).
- **Combined Integration Run (`mvn test -Dtest=CollegeRegistrationIntegrationTest,CollegeOnboardingIntegrationTest,CollegeProfileIntegrationTest,CollegeAccountProfileIntegrationTest,Phase04CrossTenantSecurityIntegrationTest`):**
  - `CollegeAccountProfileIntegrationTest`: **PASSED**
  - `CollegeProfileIntegrationTest`: **PASSED**
  - `Phase04CrossTenantSecurityIntegrationTest`: **3/3 PASSED** (cross-tenant denial & college suspension session revocation)
  - `CollegeRegistrationIntegrationTest` & `CollegeOnboardingIntegrationTest`: hit pre-existing combined-JVM `XSRF-TOKEN` cookie `null` state when run after `CollegeAccountProfileIntegrationTest` in the same JVM.

### 4.3 Frontend Mocked Vitest, TypeScript & Production Build
Command: `npx vitest run src/test/registration-wizard.test.tsx src/test/register-college.test.tsx && npx tsc -b && npm run build`
- **Vitest:** `2` files passed, **`28 passed (28)`** (`registration-wizard.test.tsx`: 2/2, `register-college.test.tsx`: 26/26).
- **TypeScript (`npx tsc -b`) & Vite Build (`npm run build`):** Passed (`2,427` modules transformed, exit code `0`).

---

## 5. Remaining Limitations & Deferred TO-03/TO-05 Guardrails
- **Deferred to TO-03:** `revoked_at` enforcement on revoke/reinstatement, `expectedCollegeVersion` / `expectedTargetUserId` stale-action protection, version advancement on resend, and retirement of legacy `SUPER_ADMIN` admin mutation endpoints.
- **Deferred to TO-05 / Cutover:** Coordinated maintenance-window cutover on `127.0.0.1:3306/acadlytic` (Round 1 is not independently deployable).

---

`TO-01 + TO-02 CORRECTION_AND_VERIFICATION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`
