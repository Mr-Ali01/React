# Acadlytic — Module 4.4 Implementation Report v1.0
## College Admin Assignment & Succession (Backend + Security)

**Module:** Phase 04 — Module 4.4: College Admin Assignment & Succession (Backend + Security)  
**Approved Planning Baseline:** Module 4.4 Planning Report v1.1  
**Implementation Status:** `IMPLEMENTATION_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`  
**Master Context Status:** NOT MODIFIED for Module 4.4 (prior Module 4.3 approval commit state preserved)  
**Frontend / ADRs / Unrelated Modules:** ZERO MODIFICATIONS  

---

## 1. Executive Summary

Module 4.4 implements the backend and security infrastructure for **Super Admin College Administrator Assignment, Succession, Invitation Resend, and Invitation Acceptance** across `com.acadlytic.modules.colleges` and `com.acadlytic.modules.auth`.

Key delivered capabilities:
- **Database Migration (`V8__college_admin_invitation.sql`):** Extends `auth_tokens.token_type` CHECK constraint to permit `'INVITATION'` and adds `colleges.pending_admin_user_id` (foreign key + unique constraint) for unambiguous pending-invitee tracking.
- **Super Admin Assignment & Succession (`PUT /api/v1/super-admin/colleges/{id}/admin`):** Deactivates the outgoing active `COLLEGE_ADMIN`, revokes their active Spring Sessions (ADR-05), releases emails of superseded unverified pending invitees verbatim (`email_released = TRUE`), creates or re-invites the incoming `COLLEGE_ADMIN` as `INACTIVE`, issues a 72-hour single-use hashed `INVITATION` token, increments `colleges.version` synchronously, enqueues the invitation email via transactional outbox, and records audit events without exposing raw tokens.
- **Invitation Resend (`POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`):** Rotates the 72-hour `INVITATION` token for the current pending invitee under a 60-second DB-backed cooldown (`429 INVITATION_RESEND_COOLDOWN`) and sliding-window rate limits without incrementing `colleges.version`.
- **Public Invitation Acceptance (`POST /api/v1/auth/accept-invitation`):** Enforces canonical lock ordering (`College` $\rightarrow$ `User` $\rightarrow$ `AuthToken`), re-validates all 12 eligibility rules under lock, enforces `PasswordPolicyValidator`, sets `emailVerifiedAt = now`, activates the user (`UserStatus.ACTIVE`, claiming the ADR-06 unique active-admin slot), clears `colleges.pending_admin_user_id`, and records `COLLEGE_ADMIN_INVITATION_ACCEPTED`.

---

## 2. File-Level Change Inventory (Verified via `git status`)

### 2.1 Files Created (8 files: 6 production/migration + 2 test)
| # | File Path | Purpose |
| :-: | :--- | :--- |
| 1 | `backend/src/main/resources/db/migration/V8__college_admin_invitation.sql` | Flyway V8 migration extending `chk_auth_tokens_type` and adding `colleges.pending_admin_user_id`. |
| 2 | `backend/src/main/java/com/acadlytic/modules/colleges/service/CollegeAdminService.java` | Core succession, assignment, lock-ordered replacement, email release, session revocation, and resend logic. |
| 3 | `backend/src/main/java/com/acadlytic/modules/colleges/dto/AssignCollegeAdminRequest.java` | Validated request DTO (`email`, `firstName`, `lastName`, `reason`, `expectedVersion`). |
| 4 | `backend/src/main/java/com/acadlytic/modules/colleges/dto/AssignCollegeAdminResponse.java` | Response DTO returning college metadata, outgoing summary, pending admin summary, and `sessionsRevokedCount`. |
| 5 | `backend/src/main/java/com/acadlytic/modules/colleges/dto/ResendInvitationResponse.java` | Response DTO returning `collegeId`, `pendingAdminUserId`, `email`, and `invitationExpiresAt`. |
| 6 | `backend/src/main/java/com/acadlytic/modules/auth/dto/AcceptInvitationRequest.java` | Request DTO (`token`, `password`) for invitation acceptance. |
| 7 | `backend/src/test/java/com/acadlytic/modules/colleges/service/CollegeAdminServiceUnitTest.java` | 11 Mockito unit tests covering assignment, succession, account matrix, version increments, and resend cooldown. |
| 8 | `backend/src/test/java/com/acadlytic/modules/colleges/CollegeAdminSuccessionIntegrationTest.java` | 15 Testcontainers MySQL 8.0.36 end-to-end integration tests covering security, concurrency, rollback, and lifecycle. |

### 2.2 Files Modified (13 files: 12 production + 1 test)
| # | File Path | Change Summary |
| :-: | :--- | :--- |
| 1 | `backend/src/main/java/com/acadlytic/common/exception/RateLimitExceededException.java` | Added 3-argument constructor supporting custom error codes (`INVITATION_RESEND_COOLDOWN`). |
| 2 | `backend/src/main/java/com/acadlytic/config/SecurityConfig.java` | Permitted `POST /api/v1/auth/accept-invitation` as a public CSRF-protected endpoint. |
| 3 | `backend/src/main/java/com/acadlytic/config/SecurityProperties.java` | Added `invitationExpiryHours = 72` and `invitationResendCooldownSeconds = 60` under `Tokens`. |
| 4 | `backend/src/main/java/com/acadlytic/modules/auth/controller/AuthController.java` | Added `POST /api/v1/auth/accept-invitation`. |
| 5 | `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `COLLEGE_ADMIN_ASSIGNED`, `COLLEGE_ADMIN_REPLACED`, `COLLEGE_ADMIN_INVITATION_SENT`, `COLLEGE_ADMIN_INVITATION_RESENT`, `COLLEGE_ADMIN_INVITATION_ACCEPTED`. |
| 6 | `backend/src/main/java/com/acadlytic/modules/auth/entity/AuthTokenType.java` | Added `INVITATION`. |
| 7 | `backend/src/main/java/com/acadlytic/modules/auth/repository/AuthTokenRepository.java` | Added `findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(...)` for DB-backed resend cooldown. |
| 8 | `backend/src/main/java/com/acadlytic/modules/auth/repository/UserRepository.java` | Added `findByIdWithLock(...)` and `findAllByIdInWithLock(...)` (`PESSIMISTIC_WRITE`, `ORDER BY u.id ASC`, 3000ms timeout). |
| 9 | `backend/src/main/java/com/acadlytic/modules/auth/service/AuthService.java` | Added `acceptInvitation(...)` with canonical lock order and 12-point post-lock validation. |
| 10 | `backend/src/main/java/com/acadlytic/modules/colleges/controller/SuperAdminCollegeController.java` | Added `PUT /api/v1/super-admin/colleges/{id}/admin` and `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`. |
| 11 | `backend/src/main/java/com/acadlytic/modules/colleges/entity/College.java` | Mapped `pendingAdminUserId` (`pending_admin_user_id`). |
| 12 | `backend/src/main/java/com/acadlytic/modules/outbox/service/EmailTemplateRenderer.java` | Added `COLLEGE_ADMIN_INVITATION` template rendering `${frontendBaseUrl}/auth/accept-invitation?token=...`. |
| 13 | `backend/src/test/java/com/acadlytic/modules/auth/service/AuthServiceUnitTest.java` | Injected `@Mock AuthTokenRepository` into `AuthService` constructor in `setUp()`. |

### 2.3 Untouched Scope Confirmation
- **Frontend:** Zero files created or modified (Modules 4.5 / 4.6 not started).
- **ADRs:** Zero ADR files modified.
- **Master Context:** Not modified for Module 4.4 (existing `M` status in `git status` is solely from the prior approved Module 4.3 Master Context update).
- **Unrelated Modules:** Zero modifications to Modules 4.1, 4.2, 4.3, or Phase 03 registration/review services.

---

## 3. V8 Migration Details (`V8__college_admin_invitation.sql`)

```sql
ALTER TABLE auth_tokens
    DROP CHECK chk_auth_tokens_type,
    ADD CONSTRAINT chk_auth_tokens_type CHECK (
        token_type IN ('PASSWORD_RESET', 'EMAIL_CHANGE', 'EMAIL_VERIFICATION', 'INVITATION')
    );

ALTER TABLE colleges
    ADD COLUMN pending_admin_user_id BIGINT NULL,
    ADD CONSTRAINT fk_colleges_pending_admin_user
        FOREIGN KEY (pending_admin_user_id) REFERENCES users (id),
    ADD CONSTRAINT uq_colleges_pending_admin_user
        UNIQUE (pending_admin_user_id);
```
- `pending_admin_user_id` is nullable (default `NULL`) so all existing V1–V7 rows and Phase 01–03 / Modules 4.1–4.3 workflows remain unaffected.
- `uq_colleges_pending_admin_user` enforces at the database level that a single user cannot be the pending invitee for two colleges simultaneously.

---

## 4. Implemented API Contracts

1. **`PUT /api/v1/super-admin/colleges/{id}/admin`**
   - **Auth & CSRF:** `@PreAuthorize("hasRole('SUPER_ADMIN')")` + `X-XSRF-TOKEN`.
   - **Request:** `AssignCollegeAdminRequest` (`email`, `firstName`, `lastName`, `reason` [5–500 chars], `expectedVersion`).
   - **Response (`200 OK`):** `ApiResponse<AssignCollegeAdminResponse>` containing `collegeId`, `collegeCode`, `collegeStatus`, incremented `collegeVersion`, nullable `outgoingAdmin`, `pendingAdmin` (`status: INACTIVE`), and `sessionsRevokedCount`. Raw token is never returned.

2. **`POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`**
   - **Auth & CSRF:** `@PreAuthorize("hasRole('SUPER_ADMIN')")` + `X-XSRF-TOKEN`.
   - **Response (`200 OK`):** `ApiResponse<ResendInvitationResponse>` (`collegeId`, `pendingAdminUserId`, `email`, `invitationExpiresAt`). Does **not** increment `colleges.version`.

3. **`POST /api/v1/auth/accept-invitation`**
   - **Auth & CSRF:** Publicly permitted in `SecurityConfig`, CSRF-protected.
   - **Request:** `AcceptInvitationRequest` (`token`, `password`).
   - **Response (`200 OK`):** Activates user, sets `emailVerifiedAt = now`, sets BCrypt(12) password hash, clears `colleges.pending_admin_user_id`, consumes token. Does **not** create an authenticated session automatically.

---

## 5. Business Rules & Lifecycle Behavior

- **Four Binding Business Decisions Implemented:**
  1. **Suspended College Replacement:** Allowed for `ACTIVE` and `SUSPENDED` colleges while preserving `SUSPENDED` status; rejected for `INACTIVE` colleges (`409 COLLEGE_INACTIVE`).
  2. **Re-invite Former Inactive Admin:** Same-college `INACTIVE` verified `COLLEGE_ADMIN` can be re-invited; receives unusable random password hash, stays `INACTIVE` until `accept-invitation`, and requires fresh password setup.
  3. **Superseded Pending Invitee Email Release:** On replacement, if `priorPendingUser` is unverified (`emailVerifiedAt == null && status == INACTIVE`), sets `email_released = TRUE` while preserving `email` verbatim (no suffix mutation) and revokes active `INVITATION` tokens. Verified users' emails are never released.
  4. **Resend Invitation Endpoint:** Enforces 60-second DB cooldown (`429 INVITATION_RESEND_COOLDOWN` + `Retry-After`) and `UserRateLimiter` (3/15m per user, 5/60m per IP), rotates token, preserves `college.version`.
- **Account-State Matrix:** Rejects `SUPER_ADMIN` (`400 ROLE_INCOMPATIBLE`), `ACADEMIC_STAFF`/`STUDENT` (`400 ROLE_INCOMPATIBLE`), cross-tenant users (`409 USER_ALREADY_ASSOCIATED_WITH_TENANT`), `SUSPENDED` users (`403 AUTH_ACCOUNT_SUSPENDED`), and self-replacement of active admin (`400 ADMIN_ALREADY_ASSIGNED`).

---

## 6. Security, Tenant Isolation, Locking & Transaction Guarantees

- **Canonical Lock Order:** Every mutation path acquires locks strictly in `1. College (findByIdWithLock)` $\rightarrow$ `2. User(s) sorted ascending by id (findAllByIdInWithLock / findByIdWithLock)` $\rightarrow$ `3. AuthToken (findByTokenHashAndTokenTypeForUpdate / revokeActiveTokensForUser)` order, preventing deadlocks.
- **Post-Lock Revalidation (`AuthService.acceptInvitation`):** Re-checks token ownership, `INVITATION` type, `isRedeemable(now)`, college/user match, `COLLEGE_ADMIN` role, `INACTIVE` & `!emailReleased` state, `user.id == college.pendingAdminUserId`, college approval/archive/rejection/status, absence of active `COLLEGE_ADMIN`, and `PasswordPolicyValidator` against user email. Failed checks do not consume the token.
- **ADR-06 Enforcement:** Outgoing admin is saved and flushed as `INACTIVE` before any activation; MySQL `uk_users_single_active_college_admin` enforces at most one active `COLLEGE_ADMIN` per college.
- **Token Protection:** 32-byte `SecureRandom` Base64URL raw tokens are SHA-256 hashed at rest (`auth_tokens.token_hash`) and excluded from API responses, audit metadata, and logs.

---

## 7. Audit, Outbox & Session Revocation

- **Audit Events:** `COLLEGE_ADMIN_ASSIGNED`, `COLLEGE_ADMIN_REPLACED`, `COLLEGE_ADMIN_INVITATION_SENT`, `COLLEGE_ADMIN_INVITATION_RESENT`, `COLLEGE_ADMIN_INVITATION_ACCEPTED`. Metadata records `collegeId`, `collegeCode`, `actorUserId`, `reason`, outgoing/incoming IDs and emails, `supersededPendingAdminId`, and `sessionsRevokedCount`.
- **Outbox:** `OutboxEmailService.enqueue("COLLEGE_ADMIN_INVITATION", ...)` executes inside the transaction; `OutboxEmailWorker` delivers strictly post-commit.
- **Session Revocation (ADR-05):** `SessionRevocationService.revokeAllSessionsForUser(...)` deletes matching `SPRING_SESSION` rows and returns the exact deleted count. Outgoing admin's existing session immediately fails subsequent requests (`401`).

---

## 8. Module-Specific Test Coverage

### 8.1 Unit Tests
- **`CollegeAdminServiceUnitTest`:** **11 / 11 passed** (active admin replacement, initial assignment, suspended college preservation, inactive college rejection, stale version rejection, cross-tenant rejection, `SUPER_ADMIN` & suspended user rejection, superseded unverified email release, superseded verified email non-release, same-pending-invitee forced version bump, resend cooldown & success).
- **`AuthServiceUnitTest`:** **15 / 15 passed** (existing unit suite updated for constructor wiring).

### 8.2 Integration Tests (`CollegeAdminSuccessionIntegrationTest`, Testcontainers MySQL 8.0.36)
**15 test methods** executed and passed:
1. `testAuthorizationAndCsrf`: `COLLEGE_ADMIN` (403), unauthenticated (401), missing CSRF (403).
2. `testIneligibleCollegesRejected`: 404 `COLLEGE_NOT_FOUND`, 409 `COLLEGE_NOT_APPROVED`, `COLLEGE_ARCHIVED`, `REGISTRATION_PERMANENTLY_REJECTED`.
3. `testInactiveCollegeRejected`: 409 `COLLEGE_INACTIVE`.
4. `testSuspendedCollegeAllowedPreservesSuspendedStatus`: `SUSPENDED` preserved, acceptance succeeds, login blocked with 403 `COLLEGE_SUSPENDED`.
5. `testCollegeVersionIncrementAndStaleVersion`: Version increments on replacement and on reassigning same pending invitee; stale version returns 409 `STALE_COLLEGE_VERSION`.
6. `testHappyPathReplacementAndSessionRevocation`: Outgoing `INACTIVE`, `SPRING_SESSION` deleted, old session returns 401, invitee cannot login before acceptance, outbox & audit persisted without raw token.
7. `testReinviteFormerInactiveAdmin`: Re-invited former `INACTIVE` verified admin stays `INACTIVE` until `accept-invitation`, requires fresh password, then logs in.
8. `testAccountMatrixRejections`: Rejects `SUSPENDED` user (403), cross-tenant user (409), `SUPER_ADMIN` (400), `ACADEMIC_STAFF` (400), and self-replacement (400).
9. `testSupersededInviteeEmailReleaseAndTokenRevocation`: Verbatim email release (`email_released = TRUE`), old token replay rejected (400), released email reused on another college, verified admin's email not released.
10. `testResendInvitationLifecycle`: `409 NO_PENDING_ADMIN_INVITATION`, `429 INVITATION_RESEND_COOLDOWN` with `Retry-After`, post-cooldown `200 OK` without `college.version` increment, old token revoked, new token accepted.
11. `testInvitationAcceptanceEdgeCases`: Weak password (`400 PASSWORD_POLICY_VIOLATION`, token unconsumed), wrong token type (`400 INVALID_OR_EXPIRED_TOKEN`), `INACTIVE` college (`409 COLLEGE_INACTIVE`, token unconsumed), reactivation & acceptance (`200 OK`), replay (`400 INVALID_OR_EXPIRED_TOKEN`), DB state verified.
12. `testConcurrentReplacements`: 2 concurrent `PUT /admin` threads $\rightarrow$ 1×`200`, 1×`409`, zero dual active admins.
13. `testConcurrentInvitationAcceptance`: 2 concurrent `POST /accept-invitation` threads $\rightarrow$ 1×`200`, 1×`400`, single-use enforced.
14. `testAcceptanceRacingReplacementNoDeadlock`: `accept-invitation` racing `PUT /admin` $\rightarrow$ zero deadlocks, `<= 1` active admin in MySQL.
15. `testTransactionalRollbackRestoresAll`: `@SpyBean OutboxEmailService` failure $\rightarrow$ `500 INTERNAL_ERROR`, outgoing admin stays `ACTIVE`, `SPRING_SESSION` rows restored, `college.version` & `pendingAdminUserId` unchanged.

---

## 9. Full Backend Test & Clean Build Evidence

- **User-Provided Terminal Results (Reported in Verification Request):**
  - Full backend test suite: **486 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS; 7m 56s**.
  - Clean package (`mvn clean package -DskipTests`): **BUILD SUCCESS; 15.788s** (**150** production source files and **43** test source files compiled).
- **Independently Verified Session Results (Testcontainers MySQL 8.0.36):**
  - `mvn -f backend/pom.xml test`: **486 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS** (19m 13s).
  - `mvn -f backend/pom.xml clean package -DskipTests`: **BUILD SUCCESS** (35.223s, compiling **150** main and **43** test source files into `target/acadlytic-backend-0.0.1-SNAPSHOT.jar`).

---

## 10. Deviations, Limitations & Unresolved Coverage Gaps

1. **Plan Deviation — Synchronous Version Increment Mechanism:** Plan v1.1 proposed `LockModeType.OPTIMISTIC_FORCE_INCREMENT` when `pendingAdminUserId` did not change. Because Hibernate defers `OPTIMISTIC_FORCE_INCREMENT` until transaction commit, `CollegeAdminService` instead advances `college.updatedAt` before `saveAndFlush(college)`, guaranteeing synchronous `@Version` increment in both the DB and returned response DTO.
2. **Plan Deviation / Limitation — Session Revocation Ordering:** `sessionRevocationService.revokeAllSessionsForUser(...)` runs *after* `outboxEmailService.enqueue(...)` so outbox failures abort before session deletion. If `auditEventService.record(...)` fails *after* `revokeAllSessionsForUser(...)` executes, `SPRING_SESSION` deletions may not roll back if `JdbcIndexedSessionRepository` commits independently (though `User.status = INACTIVE` rolls back cleanly).
3. **Identified Integration Test Coverage Gaps (Implemented in Code, Not Explicitly Asserted in `CollegeAdminSuccessionIntegrationTest`):**
   - Expired invitation token (`expiresAt < now`) in `accept-invitation` (covered via `AuthToken.isRedeemable` logic, not a backdated-expiry test in `CollegeAdminSuccessionIntegrationTest`).
   - `accept-invitation` rejected when college is `ARCHIVED` or `PERMANENTLY_REJECTED` (only `COLLEGE_INACTIVE` is tested on `accept-invitation`; `ARCHIVED` and `PERMANENTLY_REJECTED` are tested on `PUT /admin`).
   - `400 INVITATION_ALREADY_ACCEPTED` and `UserRateLimiter` 3/15m sliding-window cap on `POST /resend-invitation`.
   - Dedicated unit tests for `AuthService.acceptInvitation` in `AuthServiceUnitTest` (covered via 6 integration scenarios in `CollegeAdminSuccessionIntegrationTest` instead).
4. **Test Cleanup Note:** `CollegeAdminSuccessionIntegrationTest` includes `@AfterEach` (`UPDATE colleges SET pending_admin_user_id = NULL`) so subsequent test suites that `DELETE FROM users` before `DELETE FROM colleges` do not trip `fk_colleges_pending_admin_user`.

---

## 11. Final Implementation Status Recommendation

Module 4.4 is recommended as **`IMPLEMENTATION_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`**.
