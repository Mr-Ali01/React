# Acadlytic — Tenant Ownership Architecture Amendment: Consolidated Final Correction v1.1

## 1. Executive Summary
- **Project:** Acadlytic — Academic Intelligence Platform
- **Baseline:** `docs/architecture-amendments/Acadlytic_Tenant_Ownership_Architecture_Impact_Inspection_and_Module_Breakdown_v1.0.md`
- **Authorization:** Read-only architectural correction and actual database preflight inspection
- **Date:** 2026-11-30
- **Document Version:** v1.1
- **Status:** `TENANT OWNERSHIP ARCHITECTURE v1.1 — PENDING PROJECT OWNER REVIEW & APPROVAL`

This final consolidated revision incorporates locked decisions **BD-11** (delegated administrator reinstatement) and **BD-12** (legacy `SUPER_ADMIN` invitation retirement), resolves all v1.0 open alternatives into single final invariants, records the **actual read-only MySQL preflight inspection** of the local development database (`127.0.0.1:3306/acadlytic`), closes a subtle slot-occupancy gap for `SUSPENDED` administrators in `V3__auth_core_schema.sql`, and defines the coordinated deployment and failure-recovery boundary across **TO-01 through TO-05**.

---

## 2. Consolidated Correction Log (v1.0 → v1.1)
1. **Locked BD-11 & BD-12:** Formalized same-tenant revoked `COLLEGE_ADMIN` reinstatement rules and mandatory cutover revocation of legacy `SUPER_ADMIN`-generated `INVITATION` tokens.
2. **Resolved Owner Uniqueness Invariant:** Replaced v1.0's status-dependent alternative with a **status-independent** MySQL 8 `VIRTUAL` generated column (`CASE WHEN role = 'COLLEGE_OWNER' THEN college_id ELSE NULL END`) + `UNIQUE` constraint (`uk_users_single_college_owner`).
3. **Executed Actual Read-Only DB Preflight:** Inspected live local MySQL `127.0.0.1:3306/acadlytic` (`8` colleges, `9` users, `audit_events`, `auth_tokens`, `outbox_emails`); confirmed 0 ambiguous replacement cases, 0 active legacy invitation tokens, and 0 pending outbox emails in local dev.
4. **Closed Suspended-Admin Slot Gap:** Identified that `V3`'s `active_college_admin_college_id` (`status = 'ACTIVE'`) would prematurely free the delegated slot if an assigned admin became `SUSPENDED`; corrected to `status IN ('ACTIVE', 'SUSPENDED')`.
5. **Added `revoked_at` Lifecycle Metadata:** Proposed `users.revoked_at TIMESTAMP NULL` to distinguish administratively revoked `INACTIVE` accounts from unaccepted/archived `INACTIVE` accounts for BD-11 reinstatement.
6. **Resolved Authorization Alternatives & Stale-Request Protection:** Locked all 11 authorization rules, added `expectedCollegeVersion` / `expectedTargetUserId` stale-action guards, and defined MySQL DDL + Flyway + Outbox + Spring Session cutover safety.

---

## 3. Locked Business Decisions (`BD-01` – `BD-12`)
- **BD-01 – BD-10:** Formally approved and unchanged from v1.0 (Initial `COLLEGE_OWNER`, 1 owner + max 1 active `COLLEGE_ADMIN` + max 1 pending invite per college, tenant-controlled administration, separate Invite/Resend/Cancel/Revoke operations, separate identities, post-MVP ownership transfer, `APPROVED`+`ACTIVE` eligibility, shared lifecycle locks, shared College UI, controlled migration).
- **BD-11 — Administrator Reinstatement (LOCKED):** Allow re-invitation of an eligible, previously revoked same-tenant `COLLEGE_ADMIN` via a fresh `COLLEGE_OWNER`-authorized invitation, preserving user ID/identity and audit history without bypassing security restrictions (`SUSPENDED`/locked/released accounts excluded; fresh token + password setup required).
- **BD-12 — Legacy Invitation Retirement (LOCKED):** Revoke all outstanding legacy `SUPER_ADMIN`-generated `INVITATION` tokens during cutover and clear `colleges.pending_admin_user_id`; `COLLEGE_OWNER` must issue fresh invitations post-cutover.

---

## 4. Final Database Ownership Invariants

### 4.1 Institutional Owner Uniqueness (Status-Independent)
Replace v1.0's status-dependent expression with the final MySQL 8.0.36 `VIRTUAL` generated column and constraint on `users`:
```sql
ALTER TABLE users
    DROP CHECK chk_users_role,
    ADD CONSTRAINT chk_users_role CHECK (
        role IN ('SUPER_ADMIN', 'COLLEGE_OWNER', 'COLLEGE_ADMIN', 'ACADEMIC_STAFF', 'STUDENT')
    ),
    ADD COLUMN college_owner_college_id BIGINT GENERATED ALWAYS AS (
        CASE
            WHEN role = 'COLLEGE_OWNER' THEN college_id
            ELSE NULL
        END
    ) VIRTUAL,
    ADD CONSTRAINT uk_users_single_college_owner UNIQUE (college_owner_college_id);
```
- **Invariants Enforced:**
  1. **Maximum one `COLLEGE_OWNER` per college regardless of `status` or `email_released`:** Even `INACTIVE`, `SUSPENDED`, or `email_released = TRUE` historical owner rows retain uniqueness per `college_id`.
  2. **Valid non-null college association for `COLLEGE_OWNER`:** Enforced by `CHECK (role <> 'COLLEGE_OWNER' OR college_id IS NOT NULL)` (and service-layer validation).
  3. **DB-enforced max-one vs. Transactional required-one:** MySQL `UNIQUE` enforces *at most one* `COLLEGE_OWNER` per college; *at least one* owner for every active/approved/onboarding college is enforced by `CollegeRegistrationService` (creation), Flyway preflight (migration), and service invariants (no endpoint ever deletes or demotes `COLLEGE_OWNER` in MVP).
  4. **Archived & Permanently Rejected Colleges:** Retain their existing `INACTIVE` owner row (`college_id` preserved, `email_released = TRUE`, **not** reactivated). Because `active_email` becomes `NULL` when `email_released = TRUE`, the email address can be reused for a fresh registration, while the archived college still has at most one historical `COLLEGE_OWNER` row.

### 4.2 Delegated Administrator Slot Uniqueness
Update `active_college_admin_college_id` (Section 9 explains why `SUSPENDED` must remain slot-occupying):
```sql
CASE
    WHEN role = 'COLLEGE_ADMIN' AND status IN ('ACTIVE', 'SUSPENDED') THEN college_id
    ELSE NULL
END
```
Preserves `uk_users_single_active_college_admin` for at most one assigned (`ACTIVE` or `SUSPENDED`) delegated `COLLEGE_ADMIN` per college while permitting unlimited historical `INACTIVE` / revoked rows (`NULL`).

---

## 5. Actual Read-Only Database Preflight Results
Executed strictly read-only `SELECT` queries against local development MySQL **`127.0.0.1:3306/acadlytic`** on `2026-11-30` (excluding `password_hash`, `token_hash`, `SPRING_SESSION_ATTRIBUTES`, and unnecessary PII):

| College ID | Code | Approval / College Status | Archived / Perm. Rejected | Pending Ptr | Users (`user_id`, `role`, `status`, `verified`, `released`, `locked`) | Audit Evidence | Classification & Treatment |
| :---: | :--- | :--- | :---: | :---: | :--- | :--- | :--- |
| **1** | `AVCAS-TEST-001` | `APPROVED` / `ACTIVE` | `0` / `0` | `NULL` | `id=2`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Original Registrant** → Promote `user_id=2` to `COLLEGE_OWNER` |
| **2** | `AHIT-VERIF-001` | `APPROVED` / `ACTIVE` | `0` / `0` | `NULL` | `id=3`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Original Registrant** → Promote `user_id=3` to `COLLEGE_OWNER` |
| **3** | `NISM-TEST-2026-01` | `APPROVED` / `ACTIVE` | `0` / `0` | `NULL` | `id=4`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Original Registrant** → Promote `user_id=4` to `COLLEGE_OWNER` |
| **4** | `NISM-TEST-2026-02` | `APPROVED` / `ACTIVE` | `0` / `0` | `NULL` | `id=5`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Original Registrant** → Promote `user_id=5` to `COLLEGE_OWNER` |
| **5** | `DEF01-TEST-001` | `PENDING` / `PENDING_VERIFICATION` | `0` / `0` | `NULL` | `id=6`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Pending Onboarding** → Promote `user_id=6` to `COLLEGE_OWNER` |
| **6** | `DEF01-TEST-002` | `APPROVED` / `ACTIVE` | `0` / `0` | `NULL` | `id=7`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Original Registrant** → Promote `user_id=7` to `COLLEGE_OWNER` |
| **7** | `DEF01-TEST-003` | `PENDING` / `PENDING_VERIFICATION` | `0` / `0` | `NULL` | `id=8`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Pending Onboarding** → Promote `user_id=8` to `COLLEGE_OWNER` |
| **8** | `SIDDHARTH-0758` | `PENDING` / `PENDING_VERIFICATION` | `0` / `0` | `NULL` | `id=9`, `COLLEGE_ADMIN`, `ACTIVE`, `verified=1`, `released=0`, `NULL` | `COLLEGE_REGISTRATION_CREATED` (1), 0 replacements | **Unambiguous Pending Onboarding** → Promote `user_id=9` to `COLLEGE_OWNER` |

- **Platform Account:** `user_id=1`, `college_id=NULL`, `role=SUPER_ADMIN`, `status=ACTIVE`, `verified=1`.
- **Active Tokens (`auth_tokens`):** `0` active (`used_at IS NULL AND revoked_at IS NULL AND expires_at > NOW()`) tokens across all types.
- **Pending/Processing Outbox (`outbox_emails`):** `0` rows in `PENDING` or `PROCESSING`.
- **Local Dev Verdict:** All `8` colleges are 100% unambiguous with zero prior admin replacements, zero pending invitations, zero suspended/locked accounts, and zero in-flight invitation emails.

---

## 6. Ambiguous Ownership Resolution Requirements (For Any Environment)
For staging/production or future snapshots where non-trivial history exists, a Flyway `BEFORE_EACH_MIGRATE` preflight callback must **abort migration** before DDL/DML if any of the following occur:
1. **Colleges with `COLLEGE_ADMIN_REPLACED` audit history:** Ownership cannot be inferred automatically because the `ACTIVE` user is a replacement admin and the original registrant is `INACTIVE`. *Minimum Project-Owner Decision Required:* Explicit `college_id -> owner_user_id` mapping (either promote original registrant or confirm replacement as owner) supplied before migration.
2. **Non-archived, non-permanently-rejected colleges with `0` or `>1` `ACTIVE` `COLLEGE_ADMIN` users** (e.g., if `pending_admin_user_id` is the only user): Abort until owner identity is explicitly resolved.
3. **Any `COLLEGE_ADMIN` with `college_id IS NULL`:** Abort as orphaned tenant data.
4. **Archived / Permanently Rejected Colleges:** Retain historical `INACTIVE` users (`email_released = TRUE`) without reactivation; if exactly one original `COLLEGE_ADMIN` matches `COLLEGE_REGISTRATION_CREATED.actor_user_id`, assign `role = 'COLLEGE_OWNER'` (keeping `status = 'INACTIVE'` and `email_released = TRUE`), or abort if ambiguous.

---

## 7. Legacy Invitation & Queued-Email Migration Treatment (`BD-12`)
During the TO-01/TO-03 cutover maintenance window:
1. **Revoke Legacy `INVITATION` Tokens:** Update `auth_tokens` where `token_type = 'INVITATION' AND used_at IS NULL AND revoked_at IS NULL` setting `revoked_at = NOW()`. Prevents acceptance of any legacy `SUPER_ADMIN`-issued link (`AuthService.acceptInvitation` rejects revoked tokens with `400 INVALID_OR_EXPIRED_TOKEN`).
2. **Clear `colleges.pending_admin_user_id`:** Set `pending_admin_user_id = NULL` on all colleges that had a legacy pending invitee.
3. **Preserve Historical User Identities & Safe Email Semantics:** Legacy pending `INACTIVE` `COLLEGE_ADMIN` user rows keep their `id` and `audit_events` references; if `email_verified_at IS NULL` and `status = 'INACTIVE'`, mark `email_released = TRUE` (matching `CollegeAdminService` Decision 3) so that the college owner can freshly invite the same email address without `uk_users_active_email` conflicts.
4. **Outbox Worker Coordination (`OutboxEmailWorker.java`, `OutboxBatchClaimService.java`):**
   - `OutboxEmailWorker` polls every `10s` (`app.outbox.poll-delay-ms=10000`), claims batches via `FOR UPDATE SKIP LOCKED`, and retries failed deliveries for up to `5` attempts (`1m -> 5m -> 15m -> 60m -> 180m`).
   - **Cutover Rule:** Stop the backend / outbox worker before cutover, mark any `PENDING` or stale `PROCESSING` `outbox_emails` where `event_type = 'COLLEGE_ADMIN_INVITATION'` as `FAILED_PERMANENT` (with `last_error = 'Retired during BD-12 ownership cutover'` and `scrubSensitiveTokens` applied), so no in-flight legacy invitation email is sent post-cutover. Even if an email was already delivered prior to cutover, step 1 ensures its token is revoked and unusable.
5. **Preserve Other Token Types:** `PASSWORD_RESET`, `EMAIL_CHANGE`, and `EMAIL_VERIFICATION` tokens remain valid for their owners because `users.id` is preserved and those flows are user-scoped.

---

## 8. Administrator Reinstatement Eligibility (`BD-11`)
- **Schema Gap Identified:** Currently `users.status` (`ACTIVE | INACTIVE | SUSPENDED`) cannot distinguish an **administratively revoked** `COLLEGE_ADMIN` from an unaccepted pending invitee or a user deactivated via permanent rejection/abandonment.
- **Smallest Necessary Improvement:** Add nullable `revoked_at TIMESTAMP NULL` on `users`:
  - Set `revoked_at = now` (and `status = INACTIVE`, `email_released = FALSE`, `password_hash = <unusable random>`) when `COLLEGE_OWNER` revokes an active `COLLEGE_ADMIN`.
  - Clear `revoked_at = NULL` upon successful invitation acceptance.
- **Exact Reinstatement Eligibility Rules:** A `COLLEGE_OWNER` (of an `APPROVED` + `ACTIVE` college with no active `COLLEGE_ADMIN` and no pending invitation) may re-invite an existing `User` only if:
  1. `user.collegeId.equals(ownerCollegeId)` (same tenant).
  2. `user.role == Role.COLLEGE_ADMIN` (never `COLLEGE_OWNER` or `SUPER_ADMIN`).
  3. `user.status == UserStatus.INACTIVE && user.revokedAt != null && !user.isEmailReleased()` (explicitly revoked, **not** `SUSPENDED`, **not** `ACTIVE`).
  4. Fresh `INVITATION` token (72h TTL) issued, `pending_admin_user_id` set, `password_hash` remains unusable until acceptance, and fresh password setup is enforced on `/auth/accept-invitation`.
  5. Old passwords, revoked sessions, and prior tokens remain invalid before acceptance.

---

## 9. Administrator Slot and Assignment Lifecycle
Inspecting `AuthService.java` (lines 141–214) confirms that temporary login lockout sets `failed_login_attempts >= 5` and `locked_until` while leaving `status = 'ACTIVE'`, whereas security suspension sets `status = 'SUSPENDED'`.

| State | `users.status` | `users.revoked_at` | `colleges.pending_admin_user_id` | `active_college_admin_college_id` (Fixed) | Slot Occupied? |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Active Administrator** | `ACTIVE` | `NULL` | `NULL` | `college_id` | **Yes** |
| **Temporarily Locked Admin** | `ACTIVE` (`locked_until > now`) | `NULL` | `NULL` | `college_id` | **Yes** |
| **Security-Suspended Admin** | `SUSPENDED` | `NULL` | `NULL` | `college_id` (`status IN ('ACTIVE','SUSPENDED')`) | **Yes** (must explicitly revoke before replacement) |
| **Explicitly Revoked Admin** | `INACTIVE` | `<timestamp>` | `NULL` | `NULL` | **No** (historical record preserved; eligible for BD-11) |
| **Pending Invitation** | `INACTIVE` | `NULL` (or prior `<ts>` on reinstate) | `pending_user_id` | `NULL` | **Pending Slot Occupied** |
| **Cancelled Invitation** | `INACTIVE` | unchanged | `NULL` | `NULL` | **No** (`INVITATION` token `revoked_at` set) |
| **Expired Invitation** | `INACTIVE` | unchanged | `pending_user_id` | `NULL` | **Pending Slot Occupied** (eligible for Resend or Cancel) |

---

## 10. Corrected Authorization Matrix (All Alternatives Resolved)

| Operation / Endpoint | `SUPER_ADMIN` | `COLLEGE_OWNER` | `COLLEGE_ADMIN` | Locked Rule |
| :--- | :---: | :---: | :---: | :--- |
| Initial College Registration (`POST /college-registrations`) | Public | Creates `COLLEGE_OWNER` | — | **BD-01** |
| Restricted Onboarding (`/onboarding-status`, `/college-registrations/my-application/**`) | Deny (`403`) | **Allow** | Deny (`403`) | Owner-only |
| Registration Email-Verification Resend (`POST /auth/resend-verification`) | Deny (`403`) | **Allow** (if `ACTIVE` & `!emailVerified`) | Deny (`403`) | Owner-only (`COLLEGE_ADMIN` uses invite flow) |
| Accept Admin Invitation (`POST /auth/accept-invitation`) | Public | Public | Activates `COLLEGE_ADMIN` | Delegated admin only |
| Owner Admin Management (`/api/v1/college/administrators/**`) | Deny (`403`) | **Allow** (only when `APPROVED` & `ACTIVE`) | Deny (`403`) | **BD-03, BD-07** |
| Legacy Super Admin Admin Mutations (`PUT /super-admin/colleges/{id}/admin`, `POST .../resend-invitation`) | **Retired / `403`** | Deny (`403`) | Deny (`403`) | Retired in TO-03 |
| Shared College Dashboard & Institutional Profile (`/college/dashboard`, `GET/PUT /college/profile`) | Read via `/super-admin/colleges/{id}` (`PUT` `403`) | **Allow** (`APPROVED` & `ACTIVE`) | **Allow** (`APPROVED` & `ACTIVE`) | **BD-09** |
| Individual Account Self-Service (`/college/account/profile`, `/auth/change-password`, `/auth/change-email`, `/auth/verify-email-change`) | Own profile/auth | **Allow** | **Allow** | Changing email ≠ ownership transfer (**BD-05, BD-06**) |
| College Suspension / Deactivation Enforcement (`SessionValidationFilter`, `AuthService`) | N/A | **Blocked (`403`) & Sessions Revoked** | **Blocked (`403`) & Sessions Revoked** | **BD-08, ADR-10** |

---

## 11. Concurrent and Stale-Request Protection
- **Canonical Lock Order:** `College (PESSIMISTIC_WRITE)` → `User(s) ascending ID (PESSIMISTIC_WRITE)` → `AuthToken(s)` across all operations (`invite`, `resend`, `cancel`, `revoke`, `accept-invitation`, `college suspension`, `reinstatement`).
- **Tenant Source:** Always `securityContextService.requireCurrentCollegeId()` from the authenticated `COLLEGE_OWNER` principal; never client-supplied `collegeId`.
- **Stale Owner UI Protection:**
  - `POST /invite`, `POST /pending-invitation/resend`, `DELETE /pending-invitation`, and `POST /active/revoke` require `expectedCollegeVersion` (matching `college.version`, incremented synchronously on `invite`, `cancel`, `revoke`, and `acceptInvitation`), plus `expectedTargetUserId` on `resend`, `cancel`, and `revoke`.
  - Mismatches return HTTP `409 Conflict` (`STALE_COLLEGE_VERSION` or `STALE_ADMIN_STATE`), prompting the frontend to refetch `GET /api/v1/college/administrators`.

---

## 12. Corrected Five-Module Breakdown (`TO-01` – `TO-05`)

| Module | Final Scope & Dependencies | Acceptance Criteria & Security Guardrails | Focused Verification & Exclusions |
| :--- | :--- | :--- | :--- |
| **TO-01: Role & DB Migration Foundation** *(Deps: None)* | `Role.COLLEGE_OWNER`; Flyway migration (`chk_users_role`, `college_owner_college_id` + `uk_users_single_college_owner`, updated `active_college_admin_college_id` for `ACTIVE`/`SUSPENDED`, `users.revoked_at`, BD-12 token/pending/outbox cutover); `BeforeEachMigrate` preflight abort check. | Status-independent max-1 owner per college; `SUSPENDED` admin keeps slot; ambiguous replacement history aborts; zero auto-reactivation of inactive accounts. | Preflight unit/integration tests, constraint violation (`409`) tests, BD-12 token revocation check. *Excludes:* New endpoints/UI. |
| **TO-02: Registration, Auth & Access Control Alignment** *(Deps: TO-01)* | `CollegeRegistrationService` creates `COLLEGE_OWNER`; `CollegeOnboardingController/Service` & `CollegeReviewService` & `resendVerification` owner-only; `SessionValidationFilter`, `CollegeAccessGuard`, `AuthService`, `CollegeProfileController`, `CollegeAccountProfileController` support both `COLLEGE_OWNER` & `COLLEGE_ADMIN` appropriately. | Owner-only onboarding; both roles blocked on college suspension (`ADR-10`); `COLLEGE_ADMIN` denied onboarding & `resendVerification`. | Registration, onboarding denial for `COLLEGE_ADMIN`, shared profile/account profile, suspension session revocation tests. *Excludes:* Admin invite APIs/UI. |
| **TO-03: Tenant Admin Management APIs & Super Admin Retirement** *(Deps: TO-01, TO-02)* | `TenantAdminManagementController/Service` (`GET`, `invite`, `resend`, `cancel`, `revoke` with `expectedCollegeVersion`/`expectedTargetUserId`, `revoked_at`, BD-11 reinstatement, immediate `SessionRevocationService`); `AuthService.acceptInvitation` clears `revoked_at` & increments `college.version`; retire `PUT /super-admin/colleges/{id}/admin` & `POST .../resend-invitation` (`403` or removed); read-only `owner` + `activeAdmin` + `hasPendingInvitation` in `SuperAdminCollegeDetailResponse`. | Tenant from principal; `COLLEGE_ADMIN` & `SUPER_ADMIN` denied (`403`); `SUSPENDED` account ineligible for BD-11; canonical lock ordering; `409` on stale version/slot occupied. | Invite/resend/cancel/revoke/reinstate/accept concurrency & security tests; cross-tenant `403`; Super Admin `403` on retired routes. *Excludes:* Frontend UI. |
| **TO-04: Frontend Owner Admin Integration** *(Deps: TO-02, TO-03)* | `UserRole` adds `'COLLEGE_OWNER'`; `RoleGuard` & `CollegeApprovalGuard` & `navigation.ts` aligned; `CollegeAdministratorsPage.tsx` (`/college/administrators`, owner-only) with authoritative `GET` state, Invite/Resend/Cancel/Revoke modals; `AcceptInvitationPage` guidance updated to *"College Owner"*; `SuperAdminCollegeDetailPage` removes `AssignCollegeAdminModal` & resend button, renders read-only Owner + Admin summary. | Authoritative server state survives browser reload; `COLLEGE_ADMIN` blocked from `/college/administrators` & `/onboarding-status`; stale `409` triggers refetch. | Focused Vitest suites (`super-admin-colleges`, `college-administrators`, `auth-token-workflows`, `phase04-route-guards`, `ui-foundation`), `tsc -b`, `vite build`. *Excludes:* Phase 05, visual redesign. |
| **TO-05: Consolidated Verification & Closure** *(Deps: TO-01..TO-04)* | Targeted cross-module backend + frontend regressions; `ADR-20`/`ADR-21` & Master Context updates **(only after separate project-owner authorization)**. | All 15 verification scenarios pass; historical reports preserved. | Focused verification suite only (full suite deferred to Phase 13). |

---

## 13. Coordinated Deployment and Failure-Recovery Strategy
Because MySQL DDL (`ALTER TABLE`) performs an **implicit commit** and Flyway cannot automatically roll back committed DDL on failure, **TO-01 + TO-02 + TO-03** backend cutover must occur in a single coordinated maintenance window:
1. **Preflight (Read-Only):** Run preflight SQL / `BeforeEachMigrate` check against live DB; resolve any `COLLEGE_ADMIN_REPLACED` ambiguities before proceeding.
2. **Maintenance & Backup:** Enable maintenance mode, stop backend & `OutboxEmailWorker` (`@Scheduled`), and take a full `mysqldump` snapshot.
3. **Database Cutover (Flyway Migration):** Apply DDL (`chk_users_role`, `college_owner_college_id`, `uk_users_single_college_owner`, updated `active_college_admin_college_id`, `revoked_at`), deterministic `COLLEGE_OWNER` role promotion, BD-12 legacy `INVITATION` token revocation + `pending_admin_user_id = NULL` + outbox `FAILED_PERMANENT` scrubbing, and delete `SPRING_SESSION` rows for migrated principals so no stale `ROLE_COLLEGE_ADMIN` session survives.
4. **Application Cutover:** Deploy updated backend (with `COLLEGE_OWNER` registration, guards, tenant admin APIs, retired Super Admin mutations) and updated frontend (`TO-04`).
5. **Post-Migration Invariant Verification:** Verify `0` colleges without owner (for non-archived/non-rejected), `0` active legacy `INVITATION` tokens, `0` pending `COLLEGE_ADMIN_INVITATION` outbox rows, and `0` stale migrated sessions.
6. **Failure Recovery:** If Flyway fails mid-migration, **restore from the pre-cutover `mysqldump` backup** (do not rely on automatic DDL rollback); fix preflight/data issue and re-run.
7. **Independent Module Testing:** During development, TO-01..TO-04 are verified against isolated Testcontainers / ephemeral test DBs (`@SpringBootTest` + Vitest mocks) without mutating the shared dev DB until coordinated cutover.

---

## 14. Focused Verification Strategy
Covers all 15 required scenarios via targeted unit/integration/Vitest tests (no full-project suite until Phase 13): migration preflight & abort, `COLLEGE_OWNER` registration & email verification, owner-only onboarding & Super Admin approval, owner invite/resend/cancel/revoke/reinstatement & immediate session revocation, invitation acceptance edge cases, cross-tenant `403`, delegated `COLLEGE_ADMIN` `403` on owner routes, `SUPER_ADMIN` `403` on retired endpoints, college suspension blocking both roles, and existing auth/UI regressions.

---

## 15. Remaining Material Blockers
- **None in Local Development:** Read-only DB preflight confirmed all `8` local dev colleges are unambiguous.
- **Conditional Blocker for Non-Local Environments:** Any target database containing `COLLEGE_ADMIN_REPLACED` audit history requires explicit owner-identification mapping before TO-01 migration runs.

---

## 16. Final Implementation Readiness Verdict
**READY FOR PROJECT OWNER REVIEW & APPROVAL.** All v1.0 open alternatives, BD-11/BD-12 lifecycle rules, `SUSPENDED` slot occupancy, stale-request concurrency protection, and coordinated MySQL/Flyway/Outbox/Session cutover requirements are fully specified and verified against actual repository source and live local database state.

---

`TENANT OWNERSHIP ARCHITECTURE v1.1 — PENDING PROJECT OWNER REVIEW & APPROVAL`
