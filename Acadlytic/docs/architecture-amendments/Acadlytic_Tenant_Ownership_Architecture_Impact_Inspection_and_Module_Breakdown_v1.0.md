# Acadlytic — Tenant Ownership Architecture Impact Inspection & Module Breakdown v1.0

## 1. Executive Summary
- **Project:** Acadlytic — Academic Intelligence Platform
- **Document Classification:** Read-Only Business Architecture Amendment, Dependency Inspection and Implementation Planning
- **Date:** 2026-11-30
- **Status:** `TENANT OWNERSHIP ARCHITECTURE IMPACT INSPECTION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`

Acadlytic currently models every institutional account as `COLLEGE_ADMIN` (`Role.java`, `V3__auth_core_schema.sql`) and routes routine administrator assignment, replacement, and invitation resend through `SUPER_ADMIN` (`SuperAdminCollegeController.java`, `CollegeAdminService.java`, `SuperAdminCollegeDetailPage.tsx`). Per the project owner's locked business decisions (**BD-01 through BD-10**), Acadlytic is amending its multi-tenant SaaS ownership model so that:
1. The initial institutional registrant becomes **`COLLEGE_OWNER`** (exactly one per college).
2. Each approved, active college may optionally delegate operations to at most one active **`COLLEGE_ADMIN`** (and at most one pending invitation) via **tenant-scoped self-service** controlled exclusively by `COLLEGE_OWNER`.
3. `SUPER_ADMIN` retains platform governance (registration review/approval, college lifecycle status transitions, read-only institutional/ownership visibility, audit) and **retires** routine college administrator assignment, replacement, and invitation resend.

This report documents the verified repository impact across backend, database schema, authentication/sessions, frontend, and architecture documentation, and defines a 5-module implementation plan (**TO-01 through TO-05**) with a safe preflight-gated data migration strategy.

---

## 2. Locked Business Decisions (`BD-01` – `BD-10`)
- **BD-01 — Initial Account Ownership:** Initial registration creates `COLLEGE_OWNER` (not `COLLEGE_ADMIN`), controlling onboarding and the college dashboard.
- **BD-02 — Account Cardinality:** Per college: exactly 1 `COLLEGE_OWNER`, maximum 1 active delegated `COLLEGE_ADMIN` (optional), maximum 1 pending administrator invitation; historical `INACTIVE`/revoked admins retained.
- **BD-03 — Tenant-Controlled Administration:** Routine admin management belongs exclusively to `COLLEGE_OWNER`; `SUPER_ADMIN` must not routinely invite, replace, revoke, or resend invitations for college admins.
- **BD-04 — Separate Administrator Operations:** Separate tenant-scoped operations for Invite, Resend, Cancel Pending Invitation, and Revoke Active Admin Access, with immediate session revocation and no implicit ownership transfer.
- **BD-05 — Account Identity:** Separate individual user identities; users manage their own passwords and login emails; replacing/revoking an admin never overwrites another user's identity; institutional contact email remains distinct from login email.
- **BD-06 — Ownership Transfer Scope:** Self-service ownership transfer is deferred post-MVP; existing password recovery and email-change flows remain individual; exceptional ownership recovery is a controlled support requirement (not implemented in this amendment).
- **BD-07 — Administrator Invitation Eligibility:** `COLLEGE_OWNER` may manage admin invitations only when the college is `APPROVED` and `ACTIVE` (no bypassing restricted onboarding, `SUSPENDED`, or `INACTIVE` states).
- **BD-08 — College Lifecycle Restrictions:** Suspension, deactivation, approval, and operational locks apply equally to `COLLEGE_OWNER` and `COLLEGE_ADMIN`, preserving immediate session revocation (`ADR-10`).
- **BD-09 — Shared College Application:** `COLLEGE_OWNER` and `COLLEGE_ADMIN` share the existing College Dashboard and `AppLayout` shell; owner-only features are enforced by backend authorization and frontend route/nav guards.
- **BD-10 — Controlled Existing Data Migration:** Existing colleges, users, applications, tokens, sessions, and audit logs must be preserved via deterministic preflight classification; ambiguous ownership cases abort migration until explicitly resolved.

---

## 3. Current Architecture Findings (Verified Source Evidence)
- **Roles (`Role.java` lines 9–21; `frontend/src/types/index.ts` line 22):** Only `SUPER_ADMIN` and `COLLEGE_ADMIN` are active in MVP (`isActiveInMvp()`). `COLLEGE_OWNER` does not exist.
- **Database Schema (`V3__auth_core_schema.sql` lines 55–80; `V8__college_admin_invitation.sql` lines 10–21):**
  - `users.role` has `CHECK (role IN ('SUPER_ADMIN', 'COLLEGE_ADMIN', 'ACADEMIC_STAFF', 'STUDENT'))`.
  - ADR-06 single-active-admin constraint is enforced by `VIRTUAL` column `active_college_admin_college_id` (`CASE WHEN role = 'COLLEGE_ADMIN' AND status = 'ACTIVE' THEN college_id ELSE NULL END`) + `UNIQUE (active_college_admin_college_id)`.
  - `colleges.pending_admin_user_id` is a nullable `UNIQUE` FK to `users(id)`.
- **Security & Guards (`CollegeAccessGuard.java` lines 48, 110; `SessionValidationFilter.java` line 115):**
  - `CollegeAccessGuard.requireSameTenant` and `requireRestrictedOnboardingAccess` check `principal.getRole() != Role.COLLEGE_ADMIN`.
  - `SessionValidationFilter` enforces live college lifecycle checks only when `user.getRole() == Role.COLLEGE_ADMIN`.
- **Registration & Onboarding (`CollegeRegistrationService.java` line 171; `CollegeOnboardingService.java`; `CollegeReviewService.java`):**
  - Registration creates `User` with `Role.COLLEGE_ADMIN` and `UserStatus.ACTIVE`.
  - Onboarding, review, and lifecycle services query `userRepository.findByCollegeIdAndRoleAndStatus(collegeId, Role.COLLEGE_ADMIN, UserStatus.ACTIVE)` to identify the college's primary contact.
- **Super Admin Routine Admin Management (`SuperAdminCollegeController.java` lines 136–172; `CollegeAdminService.java` lines 115–455; `SuperAdminCollegeDetailPage.tsx` lines 80–340):**
  - `PUT /api/v1/super-admin/colleges/{id}/admin` assigns/replaces `COLLEGE_ADMIN` (deactivating outgoing `ACTIVE` admin, creating/reusing `INACTIVE` pending user, queuing `COLLEGE_ADMIN_INVITATION` 72h token, revoking outgoing sessions).
  - `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation` resends pending invitation under 60s DB cooldown + rate limits.
  - `SuperAdminCollegeDetailResponse.java` returns only `activeAdmin` (`UserStatus.ACTIVE`) and omits `pendingAdminUserId`, which caused the AUTH-UI-04 visibility limitation documented in `Acadlytic_AUTH-UI-04_Targeted_Admin_Invitation_Visibility_Fix_Report_v1.0.md` (currently ON HOLD; superseded by this amendment).

---

## 4. Complete Role-Dependency Inventory (`COLLEGE_ADMIN`)

### 4.1 Backend Java Dependencies (`backend/src/main/java`)

| File & Line(s) | Current Behavior | Classification | Target Role(s) |
| :--- | :--- | :--- | :--- |
| `modules/auth/entity/Role.java` (11, 16) | Active MVP enum `SUPER_ADMIN, COLLEGE_ADMIN` | **Foundation Enum** | Add `COLLEGE_OWNER` to `Role` & `isActiveInMvp()` |
| `security/CollegeAccessGuard.java` (48, 110) | `requireSameTenant` checks `COLLEGE_ADMIN`; `requireRestrictedOnboardingAccess` checks `COLLEGE_ADMIN` | **Shared Tenant / Owner Onboarding** | `requireSameTenant`: `COLLEGE_OWNER` or `COLLEGE_ADMIN`; `requireRestrictedOnboardingAccess`: `COLLEGE_OWNER` only (per BD-01/BD-07) |
| `security/SessionValidationFilter.java` (115) | Live college suspension/inactive/rejected check for `COLLEGE_ADMIN` | **College Lifecycle** | Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` (BD-08) |
| `modules/auth/service/AuthService.java` (217, 254, 329) | Login & `getMe()` college status / `managementUnlocked` hydration for `COLLEGE_ADMIN` | **Authentication & Lifecycle** | Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` |
| `modules/auth/service/AuthService.java` (749) | `resendVerification` requires `role == COLLEGE_ADMIN` | **Owner Onboarding** | `COLLEGE_OWNER` (plus `COLLEGE_ADMIN` if ever unverified, though invited admins verify on acceptance) |
| `modules/auth/service/AuthService.java` (854, 909, 936) | `acceptInvitation` checks `role == COLLEGE_ADMIN` & single active `COLLEGE_ADMIN` | **Delegated Admin** | Remains `COLLEGE_ADMIN` (with `COLLEGE_OWNER` slot unaffected) |
| `modules/auth/controller/CollegeAccountProfileController.java` (23) & `CollegeAccountProfileService.java` (61) | `@PreAuthorize("hasRole('COLLEGE_ADMIN')")` & service role check for personal profile | **Individual Account Self-Service** | Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` |
| `modules/colleges/controller/CollegeProfileController.java` (25) & `CollegeProfileService.java` (172) | `@PreAuthorize("hasRole('COLLEGE_ADMIN')")` for institutional profile `GET/PUT` | **Shared Approved-College Operations** | Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` |
| `modules/colleges/controller/CollegeOnboardingController.java` (38) & `CollegeOnboardingService.java` (363, 592, 699, 779, 829) | Onboarding application endpoints & audit role | **Restricted Owner Onboarding** | `COLLEGE_OWNER` only (guard + audit role) |
| `modules/colleges/service/CollegeRegistrationService.java` (171, 197) | Creates initial registrant user as `COLLEGE_ADMIN` | **Registration** | Change to `COLLEGE_OWNER` (BD-01) |
| `modules/colleges/service/CollegeReviewService.java` (215, 304, 626) | Queries `COLLEGE_ADMIN` for review detail & notification email | **Platform Governance / Review** | Query `COLLEGE_OWNER` (primary institutional contact) |
| `modules/colleges/service/CollegeLifecycleService.java` (289, 351, 450) | Permanent rejection, abandonment cleanup, audit events | **College Lifecycle** | Deactivate/notify `COLLEGE_OWNER` (and all college users) |
| `modules/colleges/service/CollegeManagementService.java` (151, 327, 361, 513) | Directory & detail `activeAdmin` lookup + status-change email | **Platform Governance (Read-Only)** | Expose institutional owner summary + optional active `COLLEGE_ADMIN` summary; notify `COLLEGE_OWNER` (and active `COLLEGE_ADMIN` if present) |
| `modules/colleges/service/CollegeAdminService.java` (144–448) & `SuperAdminCollegeController.java` (136–172) | `SUPER_ADMIN` assign/replace/resend `COLLEGE_ADMIN` | **Superseded / Retired** | Retire `SUPER_ADMIN` endpoints; refactor/extract logic into tenant-scoped `TenantAdminManagementService` for `COLLEGE_OWNER` |
| `modules/outbox/service/EmailTemplateRenderer.java` (145) | `COLLEGE_ADMIN_INVITATION` copy | **Delegated Admin** | Keep/clarify wording ("invited by your institution's College Owner") |
| `common/exception/GlobalExceptionHandler.java` (79) | Maps `ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS` / `uk_users_single_active_college_admin` | **DB Constraint Handling** | Preserve + add `uk_users_single_college_owner` handling |

### 4.2 Frontend Dependencies (`frontend/src`)

| File & Line(s) | Current Behavior | Classification | Target Role(s) |
| :--- | :--- | :--- | :--- |
| `types/index.ts` (22) | `UserRole = 'SUPER_ADMIN' \| 'COLLEGE_ADMIN'` | **Foundation Type** | `'SUPER_ADMIN' \| 'COLLEGE_OWNER' \| 'COLLEGE_ADMIN'` |
| `routes/index.tsx` (189, 215) | `RoleGuard allowedRoles={['COLLEGE_ADMIN']}` for `/onboarding-status`, `/college/*` | **Route Guards** | `/onboarding-status`: `['COLLEGE_OWNER']`; shared `/college/dashboard`, `/college/profile`, `/college/settings/profile`: `['COLLEGE_OWNER', 'COLLEGE_ADMIN']`; new `/college/administrators`: `['COLLEGE_OWNER']` |
| `routes/guards/CollegeApprovalGuard.tsx` (31) | Enforces approval/active/unlocked for `COLLEGE_ADMIN` | **Shared Lifecycle Guard** | Apply to both `COLLEGE_OWNER` and `COLLEGE_ADMIN` |
| `config/navigation.ts` (156–288) | `COLLEGE_ADMIN_RESTRICTED_NAV_GROUPS` & `COLLEGE_ADMIN_APPROVED_NAV_GROUPS` | **Navigation** | Owner restricted nav; shared approved nav + owner-only "Team / Administrators" link |
| `components/navigation/AccountDropdown.tsx` (49) | Checks `user.role === 'COLLEGE_ADMIN'` for profile link | **Shared UI** | `COLLEGE_OWNER` or `COLLEGE_ADMIN` |
| `pages/auth/LoginPage.tsx` (105) | Redirects `!user.managementUnlocked` `COLLEGE_ADMIN` to `/onboarding-status` | **Auth Routing** | `COLLEGE_OWNER` or `COLLEGE_ADMIN` |
| `pages/auth/VerifyEmailPage.tsx` (18) & `hooks/useEmailVerification.ts` (126) | `canResend` requires `user?.role === 'COLLEGE_ADMIN'` | **Owner Onboarding** | `COLLEGE_OWNER` (or `COLLEGE_OWNER \|\| COLLEGE_ADMIN`) |
| `pages/HomePage.tsx` (150) | Lists two active roles | **Informational Copy** | Update to `SUPER_ADMIN`, `COLLEGE_OWNER`, `COLLEGE_ADMIN` |
| `pages/admin/SuperAdminCollegeDetailPage.tsx` & `AssignCollegeAdminModal.tsx` | Routine `Assign / Replace Admin` & `Resend Pending Invitation` | **Retired Super Admin UI** | Remove routine invite/replace/resend controls from Super Admin UI; display read-only Owner & Delegated Admin summaries |

*(Test files in `frontend/src/test/*` using `role: 'COLLEGE_ADMIN'` will be selectively updated where they test owner registration/onboarding vs. delegated admin workflows.)*

---

## 5. Final Proposed Permission Matrix

| Capability Category | `SUPER_ADMIN` | `COLLEGE_OWNER` | `COLLEGE_ADMIN` | Backend Enforcement | Frontend Guard / Visibility |
| :--- | :---: | :---: | :---: | :--- | :--- |
| **1. Platform-Only Governance** (Review queue, approve/reject/action-required, college directory, suspend/reactivate/deactivate college, Super Admin profile) | **Allow** | Deny (`403`) | Deny (`403`) | `@PreAuthorize("hasRole('SUPER_ADMIN')")` + `CollegeAccessGuard.requireSuperAdmin()` | `RoleGuard allowedRoles={['SUPER_ADMIN']}` |
| **2. Owner-Only Institutional Governance** (List admin/pending state, invite `COLLEGE_ADMIN`, resend/cancel pending invite, revoke active `COLLEGE_ADMIN`) | **Deny (`403`/Retired)** | **Allow** (when `APPROVED` & `ACTIVE`) | **Deny (`403`)** | `@PreAuthorize("hasRole('COLLEGE_OWNER')")` + `CollegeAccessGuard.requireApprovedAndActiveOwnerCollege()` | `RoleGuard allowedRoles={['COLLEGE_OWNER']}` + `CollegeApprovalGuard` + owner-only nav item |
| **3. Shared Approved-College Operations** (College Dashboard, `GET/PUT /api/v1/college/profile` permitted operational fields) | Deny (`403` on college `PUT`; read-only via `/super-admin/colleges/{id}`) | **Allow** (when `APPROVED` & `ACTIVE`) | **Allow** (when `APPROVED` & `ACTIVE`) | `@PreAuthorize("hasAnyRole('COLLEGE_OWNER','COLLEGE_ADMIN')")` + `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` | `RoleGuard allowedRoles={['COLLEGE_OWNER','COLLEGE_ADMIN']}` + `CollegeApprovalGuard` |
| **4. Restricted Owner Onboarding** (`/onboarding-status`, `GET/PUT /api/v1/college-registrations/my-application`, docs, submit, resend verification email) | Deny (`403`) | **Allow** | Deny (`403`) | `CollegeAccessGuard.requireRestrictedOnboardingAccess()` (`COLLEGE_OWNER` only) | `RoleGuard allowedRoles={['COLLEGE_OWNER']}` |
| **5. Individual Account Self-Service** (`/auth/me`, `/auth/logout`, `/auth/change-password`, `/auth/change-email`, `/college/account/profile`) | Own Super Admin profile/auth | **Allow** | **Allow** | Authenticated principal (`userId` from session) + role check for college account profile (`hasAnyRole('COLLEGE_OWNER','COLLEGE_ADMIN')`) | `ProtectedRoute` |
| **6. Future Academic Permissions** (Phases 05–12: Academic Structure, Students, Results, Backlogs, Passports, Analytics) | Platform read/governance per phase spec | **Allow** (tenant-scoped) | **Allow** (tenant-scoped) | `hasAnyRole('COLLEGE_OWNER','COLLEGE_ADMIN')` + `requireApprovedAndActiveCurrentCollege()` | Shared College shell |

**Note on Authorization vs. UI Visibility:** All role and tenant boundaries are enforced authoritatively on the backend (`@PreAuthorize`, `CollegeAccessGuard`, `SessionValidationFilter`); frontend `RoleGuard` and navigation filtering only control UI visibility and routing UX.

---

## 6. Database and Migration Impact Analysis

### 6.1 Current Schema & Proposed Constraints
From `V3__auth_core_schema.sql` and `V8__college_admin_invitation.sql`:
1. **`users.role` constraint:** Currently `chk_users_role CHECK (role IN ('SUPER_ADMIN', 'COLLEGE_ADMIN', 'ACADEMIC_STAFF', 'STUDENT'))`.
   - **Proposed:** Update `chk_users_role` to include `'COLLEGE_OWNER'`.
2. **One `COLLEGE_OWNER` per college (BD-02):**
   - **Proposed:** Add MySQL 8 `VIRTUAL` generated column on `users`:
     ```sql
     college_owner_college_id BIGINT GENERATED ALWAYS AS (
         CASE WHEN role = 'COLLEGE_OWNER' AND status = 'ACTIVE' THEN college_id ELSE NULL END
     ) VIRTUAL
     ```
     (or without `status = 'ACTIVE'` if permanently rejected/archived colleges retain their `INACTIVE` owner row — **recommended:** `CASE WHEN role = 'COLLEGE_OWNER' AND status = 'ACTIVE' THEN college_id ELSE NULL END` OR `CASE WHEN role = 'COLLEGE_OWNER' AND email_released = FALSE THEN college_id ELSE NULL END`, plus `uk_users_single_college_owner UNIQUE (college_owner_college_id)`). Note: Using `role = 'COLLEGE_OWNER' AND status = 'ACTIVE'` aligns symmetrically with `active_college_admin_college_id`, while transactional service logic ensures no college has multiple `COLLEGE_OWNER` rows.
3. **Max 1 active delegated `COLLEGE_ADMIN` per college (BD-02):**
   - **Existing:** `active_college_admin_college_id` + `uk_users_single_active_college_admin` in `V3` already enforces this atomically at the DB level! Historical `INACTIVE` / revoked admins have `NULL` in this virtual column and are preserved.
4. **Max 1 pending administrator invitation per college (BD-02):**
   - **Existing:** `colleges.pending_admin_user_id` (`UNIQUE`, FK to `users.id`) in `V8` already enforces at most 1 pending invitee pointer per college!
5. **Tenant-consistent user relationships & historical retention:**
   - Enforced by `fk_users_college_id` + `fk_colleges_pending_admin_user`, and transactional locking (`College -> User(s) ascending ID -> AuthToken`) verifying `pendingUser.collegeId == college.id`, `pendingUser.role == COLLEGE_ADMIN`, and `pendingUser.status == INACTIVE`.

### 6.2 DB-Enforced vs. Transactional-Service Invariants
- **DB-Enforced:** Uniqueness of active `COLLEGE_OWNER` per college (`uk_users_single_college_owner`), uniqueness of active `COLLEGE_ADMIN` per college (`uk_users_single_active_college_admin`), uniqueness of `pending_admin_user_id` per college (`uq_colleges_pending_admin_user`), active email uniqueness (`uq_users_active_email`), single-use token hash uniqueness (`uq_auth_tokens_hash`).
- **Transactional-Service Enforced:** Preventing `COLLEGE_OWNER` from inviting themselves or an already-active user, verifying `college.approvalStatus == APPROVED && college.status == ACTIVE` before invite/resend/cancel/revoke, revoking superseded `INVITATION` tokens, and revoking Spring Session JDBC sessions on revoke/suspension.

---

## 7. Existing Account Classification and Controlled Migration Strategy (`BD-10`)

A **read-only preflight classification** (`BeforeEachMigrate` Flyway callback or pre-migration SQL diagnostic) must classify every college before any role mutation:

| College / Account Scenario | Deterministic Migration Treatment |
| :--- | :--- |
| **1. Newly registered, unverified (`PENDING_VERIFICATION`, `ACTIVE` user)** | Promote the single active `COLLEGE_ADMIN` user (matching initial registrant) to `COLLEGE_OWNER`. |
| **2. `PENDING` or `ACTION_REQUIRED` registrations** | Promote the single active `COLLEGE_ADMIN` user to `COLLEGE_OWNER`. |
| **3. `APPROVED` college with original registrant still `ACTIVE` `COLLEGE_ADMIN` (no replacement history)** | Promote that `ACTIVE` `COLLEGE_ADMIN` user to `COLLEGE_OWNER`. |
| **4. `APPROVED` college where admin was previously replaced (`COLLEGE_ADMIN_REPLACED` audit history)** | **Do NOT blindly promote** the replacement `COLLEGE_ADMIN` if ownership authority is ambiguous, and **do NOT** automatically reactivate the historical `INACTIVE` registrant! Flag as **AMBIGUOUS** in preflight unless an explicit, deterministic ownership mapping table/override is provided by the project owner. |
| **5. College with outstanding `pending_admin_user_id` (`INACTIVE` `COLLEGE_ADMIN`)** | Keep the pending invitee as `INACTIVE` `COLLEGE_ADMIN` (pending invitation token remains valid for `COLLEGE_ADMIN` acceptance!). Ownership of the college itself is resolved via cases 3 or 4 above. |
| **6. `SUSPENDED` or `INACTIVE` approved college** | Preserve `SUSPENDED`/`INACTIVE` status; promote unambiguous single `ACTIVE` `COLLEGE_ADMIN` to `COLLEGE_OWNER` without changing college status or reactivating inactive accounts. |
| **7. Permanently rejected or archived college (`permanently_rejected = TRUE` or `archived_at IS NOT NULL`)** | Preserve all `INACTIVE` users and `email_released = TRUE` as-is; **do not** reactivate or mutate released emails. |
| **8. Missing or multiple `COLLEGE_ADMIN` rows / missing `college_id`** | **ABORT MIGRATION** immediately in preflight callback. |

**Migration Abort Conditions:**
1. Any non-archived, non-permanently-rejected college has `0` or `>1` `ACTIVE` `COLLEGE_ADMIN` users without an explicit owner resolution.
2. Any college has `COLLEGE_ADMIN_REPLACED` audit events where the rightful `COLLEGE_OWNER` cannot be deterministically identified without operator confirmation.
3. Any user with `role = 'COLLEGE_ADMIN'` has `college_id IS NULL`.

**Session & Token Treatment During Migration:**
- Preserve all `users.id` values and historical `audit_events` rows verbatim.
- Revoke active Spring Session JDBC sessions for any user whose `role` changes from `COLLEGE_ADMIN` to `COLLEGE_OWNER` during migration (so `AcadlyticUserPrincipal.role` in serialized `SPRING_SESSION_ATTRIBUTES` is never stale — users re-authenticate cleanly with `ROLE_COLLEGE_OWNER`).
- Preserve existing `EMAIL_VERIFICATION`, `PASSWORD_RESET`, `EMAIL_CHANGE`, and `INVITATION` tokens in `auth_tokens` (their `user_id` is unchanged; `INVITATION` targets remain `COLLEGE_ADMIN`).

---

## 8. Registration and Onboarding Impact
- **Initial Account Role (`CollegeRegistrationService.java` line 171):** Create the initial registrant user with `Role.COLLEGE_OWNER` (and record `AuditEventType.COLLEGE_REGISTRATION_CREATED` with `Role.COLLEGE_OWNER`).
- **Backward-Compatible DTO Contracts:** Keep `RegisterCollegeRequest` (`adminFirstName`, `adminLastName`, `adminEmail`, `password`) and `CollegeRegistrationResponse` (`adminEmail`) field names intact in MVP to avoid breaking existing API clients and registration tests, while updating UI labels/copy in the 4-step wizard (`Administrator Account` -> `College Owner Account` or clarifying `"Primary Institutional Owner Account"`) and `RegistrationSuccessView` / `VerifyEmailPage` guidance.
- **Onboarding & Approval:** `CollegeOnboardingController` / `CollegeOnboardingService` and `CollegeReviewService` operate on the college's `COLLEGE_OWNER` (instead of `COLLEGE_ADMIN`), preserving all revision, document review, and approval workflows.

---

## 9. Tenant-Scoped Administrator Management API Proposals
Derive tenant strictly from `securityContextService.requireCurrentCollegeId()` (never from a URL/body `collegeId`) under `@PreAuthorize("hasRole('COLLEGE_OWNER')")` and `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` (enforcing **BD-07**):

| Method & Path | Purpose | Reuse / Behavior |
| :--- | :--- | :--- |
| `GET /api/v1/college/administrators` | Authoritative state: `owner`, `activeAdmin` (nullable), `pendingInvitation` (nullable with `email`, `firstName`, `lastName`, `invitationExpiresAt`, `expired` flag) | Solves browser-refresh state loss authoritatively from DB (`college.getPendingAdminUserId()` + latest `INVITATION` token `expiresAt`) |
| `POST /api/v1/college/administrators/invite` | Invite a delegated `COLLEGE_ADMIN` (`email`, `firstName`, `lastName`) | Reuses `CollegeAdminService` lock order (`College -> User(s) -> AuthToken`), 72h `INVITATION` token + outbox; **rejects (`409`) if an active `COLLEGE_ADMIN` or pending invitation already exists** (BD-04 separate operations, no implicit replacement!) |
| `POST /api/v1/college/administrators/pending-invitation/resend` | Resend pending invitation | Reuses `CollegeAdminService.resendInvitation` (60s DB cooldown `429`, rate limits, revokes prior `INVITATION` token, queues fresh 72h token) |
| `DELETE /api/v1/college/administrators/pending-invitation` | Cancel pending invitation | Locks `College -> pendingUser -> AuthTokens`; revokes active `INVITATION` tokens (`revokedAt = now`), clears `colleges.pending_admin_user_id = null`, releases email if never verified (`emailReleased = true` only if `emailVerifiedAt == null`), records audit event |
| `POST /api/v1/college/administrators/active/revoke` | Revoke active delegated `COLLEGE_ADMIN` access (optional `reason`) | Locks `College -> activeAdmin`; sets `status = INACTIVE` (preserving identity & audit history), records audit event, and immediately calls `sessionRevocationService.revokeAllSessionsForUser(admin.getId())` (BD-04, BD-05) |

---

## 10. Administrator Lifecycle State Model
- **States:** `NO_DELEGATED_ADMIN` -> `PENDING_INVITATION` -> (`EXPIRED_INVITATION` | `RESENT_INVITATION` | `CANCELLED_INVITATION` | `ACTIVE_ADMIN` -> `REVOKED_ADMIN`).
- **Edge-Case Rules:**
  - *Invite when `activeAdmin` exists:* Reject `409 ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS` (must revoke active admin first per BD-04).
  - *Invite when `pendingInvitation` exists:* Reject `409 PENDING_INVITATION_ALREADY_EXISTS` (must cancel or resend existing pending invite per BD-04).
  - *Accept after cancel / after resend:* `INVITATION` token was revoked (`revokedAt != null`), so `AuthService.acceptInvitation` rejects with `400 INVALID_OR_EXPIRED_TOKEN`.
  - *Accept when college suspended/inactive:* Rejected (`403 COLLEGE_SUSPENDED` / `409 COLLEGE_INACTIVE`), token preserved or rejected per existing `AuthService.acceptInvitation` (`validateCollegeAllowsLogin`).
  - *Accept when slot already occupied:* Rejected `409 ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS`.
  - *Repeated revoke or cancel:* Return idempotent/clear `409 NO_ACTIVE_COLLEGE_ADMIN` / `409 NO_PENDING_ADMIN_INVITATION`.
  - *Previously revoked admin re-invited by same email:* Permitted if `emailReleased == false && collegeId == currentCollegeId && role == COLLEGE_ADMIN && status == INACTIVE` (sets `pending_admin_user_id` and issues 72h `INVITATION` token; `acceptInvitation` reactivates user).
- **Material Unresolved Decision (Beyond BD-01–BD-10):**
  - *Can a `COLLEGE_OWNER` re-invite a previously revoked `COLLEGE_ADMIN` of the same college, vs. requiring a brand-new invitation?* Current `CollegeAdminService` supports reusing an `INACTIVE` same-tenant `COLLEGE_ADMIN`. **Recommendation:** Preserve reuse for same-tenant `INACTIVE` non-suspended `COLLEGE_ADMIN` (with a fresh 72h invitation password setup) so revoked admins can be reinstated without email-release collisions.

---

## 11. Super Admin Governance Boundary
- **Retire Endpoints:** Remove or return explicit `403 FORBIDDEN` / `410 GONE` (consistent with `SuperAdminCollegeController.updateCollegeProfile` returning `403 FORBIDDEN` in the Phase 04 Permission Amendment) on:
  - `PUT /api/v1/super-admin/colleges/{id}/admin`
  - `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`
  *(Recommendation: Remove the controller mappings or fail closed with `403 FORBIDDEN` `"Routine College Administrator management is restricted to the College Owner."` so no unauthorized Super Admin capability remains.)*
- **Retire UI Controls (`SuperAdminCollegeDetailPage.tsx`):** Remove `Assign / Replace Admin` button, `AssignCollegeAdminModal`, and `Resend Pending Invitation` button.
- **Retain Read-Only Governance:** `SuperAdminCollegeDetailResponse` displays read-only `collegeOwner` summary and optional `activeAdmin` / `hasPendingInvitation` status for platform oversight, alongside `Change Status`, College Directory, Review Queue, Super Admin Profile, and Audit Logs.

---

## 12. Authentication and Session Impact
- **Login & `getMe()` (`AuthService.java`, `LoginPage.tsx`):** Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` hydrate `collegeApprovalStatus`, `collegeStatus`, and `managementUnlocked`, and route to `/onboarding-status` (owner when `!managementUnlocked`) or `/college/dashboard` (owner/admin when approved & active).
- **`SessionValidationFilter` (`SessionValidationFilter.java` line 115):** Change `if (user.getRole() == Role.COLLEGE_ADMIN)` to `if (user.getRole() == Role.COLLEGE_OWNER || user.getRole() == Role.COLLEGE_ADMIN)` so college suspension/deactivation/permanent rejection blocks **both** roles immediately (**BD-08**).
- **Email Verification & Password/Email Flows:** `resendVerification` allows `COLLEGE_OWNER` (and unverified `COLLEGE_ADMIN`); `forgot-password`, `reset-password`, `change-password`, `change-email`, `verify-email-change` remain user-ID scoped and unaffected.
- **AcceptInvitationPage (`AcceptInvitationPage.tsx`):** Update expired/invalid-token guidance from *"contact your Super Admin"* to *"contact your institution's College Owner"*.
- **Session Revocation:** Revoking active `COLLEGE_ADMIN` calls `revokeAllSessionsForUser`; suspending/deactivating college calls `revokeAllSessionsForCollege` (affecting both owner and admin); migrating existing `COLLEGE_ADMIN -> COLLEGE_OWNER` revokes active sessions of migrated users so no stale `ROLE_COLLEGE_ADMIN` principal remains cached in Spring Session JDBC.

---

## 13. Frontend Architecture Impact
- **Types (`types/index.ts`):** `UserRole = 'SUPER_ADMIN' | 'COLLEGE_OWNER' | 'COLLEGE_ADMIN'`.
- **Routes & Guards (`routes/index.tsx`, `CollegeApprovalGuard.tsx`):**
  - `/onboarding-status`: `RoleGuard allowedRoles={['COLLEGE_OWNER']}`.
  - `/college/dashboard`, `/college/profile`, `/college/settings/profile`: `RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']}` + `CollegeApprovalGuard`.
  - `/college/administrators` (new): `RoleGuard allowedRoles={['COLLEGE_OWNER']}` + `CollegeApprovalGuard`.
- **Navigation (`config/navigation.ts`):** Restricted nav for `COLLEGE_OWNER`; shared approved nav for both, with **Administrators** (`/college/administrators`) visible only when `user.role === 'COLLEGE_OWNER'`.
- **New Owner Page (`CollegeAdministratorsPage.tsx`):** Displays Institutional Owner card (read-only), Delegated Administrator card (or empty state + Invite button), Pending Invitation banner (with Resend & Cancel actions), and Revoke Access confirmation modal (with session revocation warning).

---

## 14. Existing Implementation Reuse Matrix
- **Reused Verbatim:** `AuthLayout`, `LoginPage` form, `ForgotPasswordPage`, `ResetPasswordPage`, `ChangePasswordPage`, `VerifyEmailChangePage`, `CollegeProfileService`, `CollegeAccountProfileService` (with role expression widened to `COLLEGE_OWNER, COLLEGE_ADMIN`), `AuthTokenService`, `OutboxEmailService`, `SessionRevocationService`.
- **Parameterized:** `CollegeAccessGuard`, `SessionValidationFilter`, `CollegeRegistrationService`, `CollegeOnboardingService`, `CollegeReviewService`, `CollegeLifecycleService`, `RoleGuard`, `CollegeApprovalGuard`, `navigation.ts`.
- **Refactored:** `CollegeAdminService` -> `TenantAdminManagementService` (split `assign` into `invite` + `revoke`, add `cancel`, keep `resend`).
- **Retired:** `SuperAdminCollegeController` `/admin` & `/admin/resend-invitation` endpoints, `AssignCollegeAdminModal.tsx`, `SuperAdminCollegeDetailPage` admin-mutation controls.

---

## 15. Security and Data-Integrity Risks
1. **Delegated Admin Privilege Escalation:** If an existing `@PreAuthorize("hasRole('COLLEGE_ADMIN')")` or missing guard is reused on new owner-only endpoints, a delegated admin could revoke/invite admins. *Mitigation:* Strict `@PreAuthorize("hasRole('COLLEGE_OWNER')")` + `CollegeAccessGuard.requireApprovedAndActiveOwnerCollege()` deriving `collegeId` strictly from `principal`.
2. **Stale Session Principal After Migration:** Serialized `AcadlyticUserPrincipal` in `SPRING_SESSION_ATTRIBUTES` would retain `ROLE_COLLEGE_ADMIN` after DB migration. *Mitigation:* Clear/revoke `SPRING_SESSION` entries for migrated accounts during migration.
3. **Concurrent Invite / Revoke / Accept Race:** Simultaneous `accept-invitation` and `cancel`/`revoke` could leave inconsistent state. *Mitigation:* Canonical pessimistic lock order (`College -> User(s) ascending ID -> AuthToken`) preserved across all operations.
4. **Ambiguous Ownership Migration:** Blindly promoting a replacement `COLLEGE_ADMIN` to `COLLEGE_OWNER` could grant ownership to a delegated operator. *Mitigation:* Preflight aborts on colleges with `COLLEGE_ADMIN_REPLACED` history unless explicitly mapped.

---

## 16. ADR and Documentation Impact
- **ADR-06 (`docs/09-development/implementation-notes/authentication-implementation.md`, `authentication.md`):** **Amend / Supersede** ADR-06 with a new **ADR-20 (Institutional Ownership & Delegated Administrator Cardinality)** and **ADR-21 (Tenant-Scoped Self-Service Administrator Lifecycle)**:
  - ADR-06's single-active-`COLLEGE_ADMIN` DB mechanism (`active_college_admin_college_id` + `uk_users_single_active_college_admin`) is **preserved for the optional delegated `COLLEGE_ADMIN` slot** and extended with `uk_users_single_college_owner`.
  - Super Admin-controlled succession (Phase 04 Module 4.4/4.5) is formally marked **Superseded** by `ACADLYTIC_MASTER_CONTEXT.md` amendment after implementation, while historical Phase 03/04/AUTH-UI reports remain immutable for audit traceability.

---

## 17. Final Module Breakdown & 18. Dependency Sequence

| Module | Objective | Scope (Backend + Frontend) | Dependencies | Key Files | Focused Verification | Exclusions |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TO-01: Role & DB Migration Foundation** | Introduce `COLLEGE_OWNER`, DB constraints, & preflight-gated migration | `Role.java`, Flyway migration (`chk_users_role`, `uk_users_single_college_owner`), preflight callback, `SessionValidationFilter`, `CollegeAccessGuard` | None | `Role.java`, `V10__tenant_ownership_role.sql`, `CollegeAccessGuard.java`, `SessionValidationFilter.java` | Preflight classification tests, constraint uniqueness tests, `SessionValidationFilter` for both roles | New endpoints, UI pages |
| **TO-02: Registration, Onboarding & Auth Alignment** | Register initial user as `COLLEGE_OWNER` & align auth/onboarding/review/profile | `CollegeRegistrationService`, `CollegeOnboardingService`, `CollegeReviewService`, `CollegeLifecycleService`, `AuthService`, `CollegeProfileController`, `CollegeAccountProfileController`, frontend `UserRole`, `routes/index.tsx`, `LoginPage`, `VerifyEmailPage`, registration copy | **TO-01** | `CollegeRegistrationService.java`, `AuthService.java`, `types/index.ts`, `routes/index.tsx`, `navigation.ts` | Registration creates `COLLEGE_OWNER`, onboarding denied to `COLLEGE_ADMIN`, shared profile/dashboard access for both | Tenant admin invite UI/API |
| **TO-03: Tenant-Scoped Admin Management & Super Admin Retirement** | Implement `COLLEGE_OWNER` invite/resend/cancel/revoke APIs & retire Super Admin admin mutation APIs | `TenantAdminManagementController/Service`, `CollegeAdminService` retirement, `SuperAdminCollegeDetailResponse` read-only owner+admin summary | **TO-01, TO-02** | `TenantAdminManagementController.java`, `TenantAdminManagementService.java`, `SuperAdminCollegeController.java`, `CollegeManagementService.java` | Invite/resend/cancel/revoke lifecycle, `409` slot conflicts, `403` for `COLLEGE_ADMIN` & `SUPER_ADMIN`, session revocation on revoke, cross-tenant denial | Frontend admin management page |
| **TO-04: Frontend Owner Admin UI & Super Admin Cleanup** | Build `/college/administrators`, update `AcceptInvitationPage`, & remove Super Admin routine controls | `CollegeAdministratorsPage.tsx`, `navigation.ts` owner-only link, `AcceptInvitationPage.tsx` copy, remove `AssignCollegeAdminModal` & resend button from `SuperAdminCollegeDetailPage.tsx` | **TO-02, TO-03** | `CollegeAdministratorsPage.tsx`, `SuperAdminCollegeDetailPage.tsx`, `AcceptInvitationPage.tsx`, `useCollegeAdministrators.ts` | Owner sees invite/resend/cancel/revoke; `COLLEGE_ADMIN` blocked by `RoleGuard`; Super Admin detail read-only for admin; `tsc -b` & `vite build` | Phase 05, visual redesign |
| **TO-05: Consolidated Verification & Documentation Closure** | End-to-end targeted regressions & Master Context / ADR updates | Focused backend + frontend regressions, `ADR-20`/`ADR-21` documentation, Master Context update | **TO-01..TO-04** | Docs & targeted test suites | Full checklist in §19 | Full-project Phase 13 suite |

**Safe Transition Strategy:** Deploy TO-01 + TO-02 together with the preflight-gated migration (and session cleanup for migrated principals) before enabling TO-03/TO-04 endpoints, ensuring no institution lacks a `COLLEGE_OWNER` and no stale `ROLE_COLLEGE_ADMIN` principal bypasses owner/admin checks.

---

## 19. Focused Verification Strategy
Execute focused unit/integration/Vitest specs for:
1. Preflight migration classification & abort on ambiguous replacement history.
2. `COLLEGE_OWNER` registration, email verification, restricted onboarding, and Super Admin approval.
3. `COLLEGE_OWNER` invite, resend, cancel, and active `COLLEGE_ADMIN` revocation with immediate Spring Session JDBC revocation.
4. `POST /api/v1/auth/accept-invitation` (valid, expired, superseded by resend, cancelled, suspended college, occupied slot).
5. Cross-tenant denial (`403`) and delegated `COLLEGE_ADMIN` denial (`403`) on owner-only endpoints and routes.
6. `SUPER_ADMIN` denial (`403`/`404`) on retired routine admin assignment/resend endpoints.
7. College suspension/deactivation blocking both `COLLEGE_OWNER` and `COLLEGE_ADMIN` (`ADR-10`).
8. Shared College Dashboard, College Profile, Account Profile, password recovery, and email-change workflows.

---

## 20. Material Unresolved Decisions / Blockers
1. **Pre-existing Replaced-Admin Ownership Resolution (Migration Blocker for Ambiguous Tenants):** Any existing college in the database with `COLLEGE_ADMIN_REPLACED` audit history has an ambiguous owner (`BD-10`). Project owner must confirm whether to map those via an explicit SQL override map before running the TO-01 migration.
2. **Re-inviting a Previously Revoked Same-Tenant Admin:** Recommended to allow re-inviting an `INACTIVE` non-suspended same-tenant `COLLEGE_ADMIN` (with fresh 72h token); awaiting confirmation if project owner prefers blocking reuse.

---

## 21. Recommended Implementation Readiness Verdict
**READY FOR PROJECT OWNER REVIEW & APPROVAL.** The repository boundaries, database virtual-column constraints (`ADR-06`, `V8`), session revocation (`ADR-05`, `ADR-10`), and frontend route/nav architecture cleanly support introducing `COLLEGE_OWNER` and tenant-scoped administration in 5 minimal modules (**TO-01 through TO-05**) without breaking existing Phase 03/04 or AUTH-UI foundations.

---

`TENANT OWNERSHIP ARCHITECTURE IMPACT INSPECTION_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`
