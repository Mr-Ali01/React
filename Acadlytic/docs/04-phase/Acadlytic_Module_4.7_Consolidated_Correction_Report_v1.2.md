# Acadlytic — Module 4.7 Consolidated Correction Report v1.2

**Module:** Phase 04 — Module 4.7: Cross-Tenant Security & Operational Hardening (Consolidated Verification)  
**Baseline:** `docs/04-phase/Acadlytic_Module_4.7_Consolidated_Correction_Report_v1.1.md`  
**Status:** `CORRECTION_COMPLETE — TESTS_PASS`

---

## 1. Root Cause & Session-Handling Fix

- **Root Cause:** Spring Session JDBC stores sessions via the `ACADLYTIC_SID` cookie rather than `HttpServletRequest.getSession(false)` (`MockHttpSession`), so `result.getRequest().getSession(false)` returned `null` and caused `IllegalArgumentException: 'session' must not be null`.
- **Fix:** Updated `Phase04CrossTenantSecurityIntegrationTest.java` to extract `Cookie sessionCookie = result.getResponse().getCookie("ACADLYTIC_SID")` from `/api/v1/auth/login` and pass `.cookie(sessionCookie)` on subsequent requests (matching `CollegeProfileIntegrationTest.java`).
- **Pre-Action Session Proofs & Fixes:**
  - `suspendingCollegeBlocksCollegeAdminProfileAccess` verifies `adminACookie` succeeds (`200 OK`) before suspension and is rejected (`401` or `403`) after suspension.
  - `replacingCollegeAdminRevokesOutgoingAdminSession` includes required `reason` (`@NotBlank`, min 5 chars) in `AssignCollegeAdminRequest` and verifies `adminACookie` succeeds (`200 OK`) before replacement and is rejected (`401 Unauthorized`) after replacement.
  - `setUp()` now deletes `authTokenRepository.deleteAll()`, clears `pendingAdminUserId` on `College`, and then deletes `userRepository.deleteAll()` and `collegeRepository.deleteAll()` to satisfy `fk_auth_tokens_user_id`, `fk_colleges_pending_admin_user`, and `fk_users_college_id`.
- **Production Code Changed:** None.

---

## 2. Files Changed

- **Modified:** `backend/src/test/java/com/acadlytic/modules/colleges/Phase04CrossTenantSecurityIntegrationTest.java`
- **Modified:** `frontend/src/test/phase04-route-guards.test.tsx`
  - Replaced non-existent `User` import with `CurrentUser` from `@/types` and added required `managementUnlocked: true` on `baseSuperAdmin`.
  - No production code changed.

---

## 3. Verification Results

### Backend
- **Command Executed:** `cmd /c "cd /d c:\React\Acadlytic\backend && mvn -Dtest=Phase04CrossTenantSecurityIntegrationTest test"`
- **Exit Code:** `0` (`BUILD SUCCESS`)
- **Surefire Summary:** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`Time elapsed: 58.41 s`, Testcontainers MySQL `8.0.36`, Flyway `v8`).

### Frontend
- **Command Executed:** `cmd /c "cd /d c:\React\Acadlytic\frontend && npx vitest run src/test/phase04-route-guards.test.tsx && npx tsc -b && npm run build"`
- **Exit Code:** `0`
- **Vitest (`src/test/phase04-route-guards.test.tsx`):** `5 passed (5)` (`69ms`, non-blocking React Router Future Flag warnings).
- **TypeScript (`npx tsc -b`):** `0` errors.
- **Production Build (`npm run build`):** `SUCCESS` (`1802` modules transformed, built in `7.70s`, non-blocking Vite chunk-size warning).

**Final Status:** `FRONTEND_VERIFICATION_COMPLETE`
