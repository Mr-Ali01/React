# Acadlytic — Module 4.4 Consolidated Correction Report v1.1
## College Admin Assignment & Succession (Backend + Security)

**Module:** Phase 04 — Module 4.4: College Admin Assignment & Succession (Backend + Security)  
**Approved Baseline:** Module 4.4 Planning Report v1.1  
**Prior Report:** `docs/04-phase/Acadlytic_Module_4.4_Implementation_Report_v1.0.md`  
**Correction Status:** `CORRECTIONS_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`  
**Master Context / ADRs / Unrelated Modules:** ZERO MODIFICATIONS  

---

## 1. Consolidated Findings & Resolutions

### Finding 1 — Resend Rate Limiting (`RESOLVED`)
- **Gap Identified:** `CollegeAdminService.resendInvitation` previously called `userRateLimiter.checkResendRateLimit(pendingUser.getId(), httpRequest)`, which keyed the 3-per-15-minute limit by `pendingUser.getId()` rather than `collegeId`, allowing a pending-invitee change (`PUT /admin`) to reset the limit for that college.
- **Correction Applied:**
  - Extended `UserRateLimiter` (`backend/src/main/java/com/acadlytic/modules/auth/service/UserRateLimiter.java`) with independent college-keyed and IP-keyed sliding-window buckets (`collegeInvitationAttempts` and `collegeInvitationIpAttempts`) via `checkCollegeInvitationResendRateLimit(Long collegeId, HttpServletRequest request)` (max **3 resends / 15 minutes per `collegeId`** and max **5 requests / 60 minutes per IP**).
  - Updated `evictStaleEntries()` and `clear()` in `UserRateLimiter` to manage both buckets cleanly.
  - Updated `CollegeAdminService.resendInvitation` to invoke `userRateLimiter.checkCollegeInvitationResendRateLimit(college.getId(), httpRequest)`.
  - Preserved the existing 60-second DB-backed cooldown (`429 INVITATION_RESEND_COOLDOWN` + `Retry-After`) prior to the sliding-window check.
- **Verification:** `CollegeAdminSuccessionIntegrationTest` Scenario 18 (`testResendRateLimitPerCollegePersistsAcrossInviteeChange`) verifies 2 resends on invitee 1, changing the pending invitee via `PUT /admin`, 1 resend on invitee 2 (`200 OK`), and a 4th resend within 15 minutes rejected with `429 RATE_LIMIT_EXCEEDED` and `Retry-After`.

### Finding 2 — Session Revocation Atomicity (`RESOLVED`)
- **Inspection Findings:** Spring Session JDBC's `JdbcIndexedSessionRepository` (`@EnableJdbcHttpSession` in `SessionConfig.java`) executes `deleteById(...)` inside its own `PROPAGATION_REQUIRES_NEW` transaction template by default. Consequently, any `sessionRevocationService.revokeAllSessionsForUser(...)` call executed *before* a failing `auditEventService.record(...)` commits its `SPRING_SESSION` deletions immediately and cannot be rolled back by the outer `@Transactional` method.
- **Smallest Safe Correction Applied:**
  - Reordered `CollegeAdminService.assignCollegeAdmin` so `sessionRevocationService.revokeAllSessionsForUser(...)` executes **strictly after** all DB mutations, `outboxEmailService.enqueue(...)`, and `auditEventService.record(...)` succeed.
  - If any DB, outbox, or audit operation throws, `revokeAllSessionsForUser(...)` is never invoked, guaranteeing full atomicity: outgoing admin remains `ACTIVE`, original `SPRING_SESSION` rows remain untouched, `college.version` and `pendingAdminUserId` remain unchanged, and zero partial audit/outbox records commit.
  - Note: `sessionsRevokedCount` was removed from `assignmentMetadata` in `auditEventService.record(...)` (because revocation runs immediately after audit persistence), while `AssignCollegeAdminResponse.sessionsRevokedCount` continues to return the exact deleted session count from `SessionRevocationService`.
- **Verification:** `CollegeAdminSuccessionIntegrationTest` Scenario 19 (`testAuditFailureRollbackPreservesSessionsAndAllState`) forces `auditEventService.record(COLLEGE_ADMIN_REPLACED, ...)` to throw via `@SpyBean`, asserting `500 INTERNAL_ERROR`, outgoing admin `ACTIVE`, original `SPRING_SESSION` rows preserved, `college.version` & `pendingAdminUserId` unchanged, and zero partial audit/outbox rows.

### Finding 3 — Invitation Acceptance Edge Cases (`RESOLVED`)
- **Verification Added:** Added `CollegeAdminSuccessionIntegrationTest` Scenario 20 (`testInvitationAcceptanceExpiredArchivedRejectedAndResendAfterAccept`) verifying:
  1. **Expired invitation token** (`expires_at` backdated): returns `400 INVALID_OR_EXPIRED_TOKEN`; `auth_tokens.used_at` remains `NULL`.
  2. **Acceptance after college becomes `ARCHIVED`**: returns `409 COLLEGE_ARCHIVED`; token `used_at` remains `NULL`.
  3. **Acceptance after college becomes permanently rejected**: returns `409 REGISTRATION_PERMANENTLY_REJECTED`; token `used_at` remains `NULL`.
  4. **Resend after invitation acceptance**: returns `409 NO_PENDING_ADMIN_INVITATION` deterministically after acceptance clears `colleges.pending_admin_user_id`.

---

## 2. Exact Files Modified in This Correction Round

1. `backend/src/main/java/com/acadlytic/modules/auth/service/UserRateLimiter.java` — Added `checkCollegeInvitationResendRateLimit(Long collegeId, ...)` with independent `collegeInvitationAttempts` (3/15m) and `collegeInvitationIpAttempts` (5/60m) sliding-window maps, eviction, and `clear()`.
2. `backend/src/main/java/com/acadlytic/modules/colleges/service/CollegeAdminService.java` — Switched `resendInvitation` to `checkCollegeInvitationResendRateLimit(college.getId(), httpRequest)` and moved `sessionRevocationService.revokeAllSessionsForUser(...)` to run strictly after `outboxEmailService.enqueue(...)` and `auditEventService.record(...)`.
3. `backend/src/test/java/com/acadlytic/modules/colleges/CollegeAdminSuccessionIntegrationTest.java` — Added `UserRateLimiter.clear()`, `@SpyBean AuditEventService`, and Scenarios 18, 19, and 20.
4. `docs/04-phase/Acadlytic_Module_4.4_Consolidated_Correction_Report_v1.1.md` — This report.

*(Zero changes to migrations, frontend, ADRs, Master Context, or unrelated modules).*

---

## 3. Focused Test Results

Executed command:
`mvn -f backend/pom.xml test -Dtest=CollegeAdminServiceUnitTest,AuthServiceUnitTest,CollegeAdminSuccessionIntegrationTest,EmailVerificationIntegrationTest`

| Test Class | Scope | Tests | Result |
| :--- | :--- | :---: | :---: |
| `CollegeAdminServiceUnitTest` | Module 4.4 Unit | 11 | **11 / 11 PASS** |
| `AuthServiceUnitTest` | Auth Unit | 15 | **15 / 15 PASS** |
| `CollegeAdminSuccessionIntegrationTest` | Module 4.4 Integration (Testcontainers MySQL 8.0.36) | 18 | **18 / 18 PASS** |
| `EmailVerificationIntegrationTest` | `UserRateLimiter` Regression (Testcontainers MySQL 8.0.36) | 11 | **11 / 11 PASS** |
| **Total Focused Run** | **4 classes** | **55** | **55 / 55 PASS (01:42 min)** |

---

## 4. Remaining Limitations

1. **In-Memory Rate Limiter Scope:** Consistent with `UserRateLimiter` and `IpRateLimiter` (ADR-19), the 3/15m college and 5/60m IP sliding-window counters are node-local in-memory structures (`ConcurrentHashMap`), whereas the 60-second resend cooldown is DB-backed (`auth_tokens.created_at`).
2. **Post-Audit Session Revocation Window:** Because `JdbcIndexedSessionRepository.deleteById` commits in `PROPAGATION_REQUIRES_NEW`, `revokeAllSessionsForUser` runs as the final step after `auditEventService.record(...)` so audit/outbox failures never delete sessions. In the unlikely event that `SPRING_SESSION` deletion itself fails *after* `auditEventService.record(...)`, `User.status = INACTIVE` rolls back cleanly while `SessionValidationFilter` still enforces live DB status checks on every request.
