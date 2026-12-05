# Acadlytic — Module 5.4 Stage A Technical Verification Report v1.0

**Date:** 2026-12-05  
**Phase:** Phase 05 — Academic Structure  
**Module:** 5.4 — Focused Integrated Verification (Stage A: Technical Verification & Confirmed Defect Remediation)  
**Final Status:** `MODULE 5.4 STAGE A TECHNICAL VERIFICATION COMPLETED — PENDING OWNER REVIEW`  
**Stage B Live Acceptance:** `NOT_STARTED` / `NOT_AUTHORIZED`  

---

## 1. Executive Summary

All seven deferred technical verification scenarios (**BV-01** through **BV-04** and **FV-01** through **FV-03**) and essential affected regressions have been executed and passed against isolated environments. Three confirmed frontend defects (`FV-01` same-college/same-user auth-context isolation, `FV-02` failed authoritative refetch UI/state handling after a committed mutation, and `FV-03` `CloneCurriculumModal` stale-closure reconciliation) were remediated within authorized scope, and all focused Vitest (`13/13`), auth/guard regression (`12/12`), `tsc -b`, `vite build`, and isolated MySQL backend tests passed after final edits.

---

## 2. Approved Baseline

- **Modules 5.1–5.3:** Approved (`5/5` backend schema, `8/8` backend service/API, `10/10` initial frontend).
- **V13 Controlled Cutover & Runtime Baseline:** Shared DB `127.0.0.1:3306/acadlytic` (`MySQL 8.4.0`) at `V13` (`checksum = -724201971`), `spring.flyway.target: ${FLYWAY_TARGET:13}`, `cutover-authorized: false`.

---

## 3. Isolated Test-Environment Identities & Safety Evidence

- **Backend `BV-01`–`BV-03`:** Disposable Testcontainers `mysql:8.0.36` instances on dynamically mapped ports (`jdbc:mysql://localhost:62416/acadlytic_test`, `jdbc:mysql://localhost:56140/acadlytic_test`) guarded by `AbstractMySqlIntegrationTest.assertTestDatabaseSafety` (rejects `acadlytic`).
- **Backend `BV-04`:** Standalone disposable Testcontainers `mysql:8.4.0` instance (`acadlytic_v13_84_test`) initialized with `--lower-case-table-names=1` and `--log-bin-trust-function-creators=1`, migrated via real Flyway `V1`–`V13` + `V13AcademicStructurePreflightCallback`.
- **Frontend `FV-01`–`FV-03` & Regression:** Vitest `v2.1.9` + React Testing Library with mocked `academicService`.
- **Shared DB (`127.0.0.1:3306/acadlytic`):** Untouched; zero shared test-data writes.

---

## 4. Backend Verification Results (`BV-01`–`BV-04`)

### BV-01 — Actual `CollegeManagementService` Suspension Race (`PASS`)
- **Test:** `AcademicSecurityAndConcurrencyIntegrationTest#verifiesRealCollegeManagementServiceSuspensionRaceInBothOrderings`
- **Initial Finding & Coverage:** Prior tests simulated suspension via `collegeRepository.findByIdWithLock`.
- **Verification Evidence:** Executed real `CollegeManagementService.updateCollegeStatus(..., SUSPENDED)` vs. `AcademicCourseService.createCourse` in both orderings (`CountDownLatch` + `TransactionTemplate` + `PROPAGATION_REQUIRES_NEW` read verification):
  - *Scenario A (Suspension wins):* `createCourse` blocks on `College` lock, rechecks fresh `College` status after commit, rejects with `AppException("COLLEGE_SUSPENDED")`; `0` courses created, `0` `ACADEMIC_COURSE_CREATED` audits, `COLLEGE_SUSPENDED` recorded.
  - *Scenario B (Academic mutation wins):* `createCourse` commits `BV01B`; `updateCollegeStatus` then suspends College; subsequent `createCourse` rejects with `COLLEGE_SUSPENDED`.

### BV-02 — Genuine Mid-Deletion Transactional & Audit Rollback (`PASS`)
- **Test:** `AcademicStructureIntegrationTest#rollsBackGenuineMidDeletionAfterSqlChildDeletesAndAuditWrite`
- **Initial Finding & Coverage:** Prior test rejected stale version prior to SQL mutations.
- **Verification Evidence:** Created representative fixture (`Curriculum`, `Semester`, `ElectiveGroup`, `CORE` + `ELECTIVE` `CurriculumSubject`s), executed `deleteDraftCurriculum` + `entityManager.flush()` inside `TransactionTemplate`, verified SQL deletes (`0` rows) and `ACADEMIC_CURRICULUM_DELETED` audit insert (`1` row) inside the uncommitted TX, threw `IllegalStateException`, and verified in a fresh `REQUIRES_NEW` TX that all rows, versions, and audit baseline were 100% preserved.

### BV-03 — Non-Academic Pessimistic Lock Exception Regression (`PASS`)
- **Test:** `SuperAdminCollegeIntegrationTest#testUpdateCollegeStatus_PessimisticLockConflict_Returns409AndRollsBack`
- **Initial Finding & Coverage:** `GlobalExceptionHandler.handlePessimisticLockFailure` existed (`409 LOCK_CONFLICT`), but lacked an end-to-end non-academic rollback integration test.
- **Verification Evidence:** Held `collegeRepository.findByIdWithLock` in a background TX with `innodb_lock_wait_timeout = 1` (plus Hikari `softEvictConnections()`), executed `PATCH /api/v1/super-admin/colleges/{id}/status`, and confirmed `PessimisticLockingFailureException` -> HTTP `409` (`errorCode: "LOCK_CONFLICT"`, `"The resource is currently being modified by another request. Please retry."`), College still `ACTIVE` with unchanged version, and `0` suspension audits. *(Also updated `SuperAdminCollegeIntegrationTest.setUp()` to clean V13 tables before `DELETE FROM colleges`.)*

### BV-04 — MySQL 8.4.0 V13 Constraint Enforcement (`PASS`)
- **Test:** `V13MySql84ConstraintEnforcementTest#enforcesAllV13ConstraintsAndGeneratedColumnsOnMySql840`
- **Initial Finding & Coverage:** Prior `V13AcademicStructureMigrationTest` ran on `mysql:8.0.36`.
- **Verification Evidence:** Booted `mysql:8.4.0` (`--lower-case-table-names=1`), ran real Flyway `V1`–`V13` (`migrationsExecuted = 13`), verified `VERSION()` `8.4.*` & `@@lower_case_table_names = 1`, and asserted exact MySQL vendor error codes across all 11 probes:
  - Composite tenant FK & cross-curriculum/cross-semester FKs rejected (`1452`).
  - Elective group ownership `CHECK` (`3819`).
  - Generated `effective_code` fallback (`CS101`) & override (`CS102-LAB`), plus same-semester uniqueness (`1062`).
  - `NON_CREDIT` 0-credit `CHECK` (`3819`), valid `0.00` & `1.50` credits.
  - NULL-safe marks `CHECK` (`3819` for `NULL` max with passing, and `passing > max`) + valid nullable and non-null marks.

---

## 5. Frontend Verification & Remediation (`FV-01`–`FV-03`)

### FV-01 — Authentication-Context Isolation (`PASS` after remediation)
- **Initial Finding / Confirmed Defect:** `useAcademic.ts` guarded async cache syncs only by `collegeId`, which failed to isolate `COLLEGE_OWNER` <-> `COLLEGE_ADMIN` switches within the same College or same-user logout/re-login.
- **Remediation:** Added `authGeneration` counter to `authStore.ts` (incremented on `clearAuth()`, `reset()`, and identity/role/college changes in `setUser()`), reset `useAcademicMutationLockStore` in `useAuth.ts` on login/logout/auth-error, and added `runGuardedQuery`, `isSameAuthContext(collegeId, capturedGen)`, and generation-scoped lock release in `useAcademic.ts`.
- **Test:** `academic-management.test.tsx` — *"isolates same-college role switch and same-user logout/re-login from delayed query and mutation responses (FV-01)"*.

### FV-02 — Successful Mutation Followed by Failed Authoritative Refetch (`PASS` after remediation)
- **Initial Finding / Confirmed Defect:** When `syncPartialMutation` failed during `refetchQueries`, `invalidateQueries({ refetchType: 'active' })` double-fetched, modals stayed open showing the refetch error as a mutation failure (allowing duplicate retry), and `CurriculumBuilderPage` line 115 (`if (isError || !curriculum)`) hid the workspace behind a generic `ErrorState`.
- **Remediation:** Switched `syncPartialMutation` to `invalidateQueries({ refetchType: 'none' })` + `refetchQueries(..., { throwOnError: true })`, added `CurriculumRefreshError` and `staleRefreshFailedCurricula` in `useAcademic.ts`, closed modals immediately on `isCurriculumRefreshError(err)`, preserved the workspace when `curriculum` is cached (`if (!curriculum)`), paused editing/cloning/publishing (`mutating = ops.isMutating || isRefreshStale`), and added a **"Refresh Authoritative Curriculum"** recovery banner in `CurriculumBuilderPage.tsx`.
- **Test:** `curriculum-builder.test.tsx` — *"pauses editing when authoritative refetch fails after a committed mutation and resumes after explicit refresh (FV-02)"*.

### FV-03 — DRAFT Clone Source-Version Conflict (`PASS` after remediation)
- **Initial Finding / Confirmed Defect:** `CloneCurriculumModal.tsx` `handleRefreshRevision` read `source.version` from a stale closure synchronously without `pendingReconcile` + `useEffect`, and lacked a source revision summary for deliberate review.
- **Remediation:** Added `pendingReconcile` + `useEffect` reconciliation in `CloneCurriculumModal.tsx` and displayed a `Source:` summary (`versionLabel`, `v{versionNumber}`, `status`, `captured rev {capturedSourceVersion}`).
- **Test:** `curriculum-builder.test.tsx` — *"preserves captured DRAFT clone source revision, handles 409 without auto-retry, and reconciles latest source before retry (FV-03)"*.

---

## 6. Files Created & Modified

### Created (1)
- `backend/src/test/java/com/acadlytic/modules/academic/V13MySql84ConstraintEnforcementTest.java`

### Modified (12)
- Backend Tests (3): `AcademicSecurityAndConcurrencyIntegrationTest.java`, `AcademicStructureIntegrationTest.java`, `SuperAdminCollegeIntegrationTest.java`
- Frontend Production (7): `authStore.ts`, `useAuth.ts`, `useAcademic.ts`, `CurriculumBuilderPage.tsx`, `CloneCurriculumModal.tsx`, `SemesterFormModal.tsx`, `CurriculumSubjectAssignmentModal.tsx`, `ElectiveGroupFormModal.tsx`, `AcademicConfirmModal.tsx` *(9 production files? Wait: 9 files listed — `authStore.ts`, `useAuth.ts`, `useAcademic.ts`, `CurriculumBuilderPage.tsx`, `CloneCurriculumModal.tsx`, `SemesterFormModal.tsx`, `CurriculumSubjectAssignmentModal.tsx`, `ElectiveGroupFormModal.tsx`, `AcademicConfirmModal.tsx` = 9 production files + 2 frontend test files `academic-management.test.tsx`, `curriculum-builder.test.tsx`)*

---

## 7. Executed Verification Commands & Results (No Double-Counting)

1. **Backend `BV-01`, `BV-02`, `BV-04` (`task-2469`):**
   - `AcademicSecurityAndConcurrencyIntegrationTest#verifiesRealCollegeManagementServiceSuspensionRaceInBothOrderings`: **1/1 PASS**
   - `AcademicStructureIntegrationTest#rollsBackGenuineMidDeletionAfterSqlChildDeletesAndAuditWrite`: **1/1 PASS**
   - `V13MySql84ConstraintEnforcementTest`: **1/1 PASS**
2. **Backend `BV-03` (`task-2561`, after final edit to `SuperAdminCollegeIntegrationTest.java`):**
   - `mvn -f backend/pom.xml test -o "-Dtest=SuperAdminCollegeIntegrationTest#testUpdateCollegeStatus_PessimisticLockConflict_Returns409AndRollsBack"`
   - Result: **`Tests run: 1, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`**
3. **Frontend Focused Academic & FV Suite (`task-2550`, after final edit):**
   - `node frontend/node_modules/vitest/vitest.mjs run --root frontend src/test/academic-management.test.tsx src/test/curriculum-builder.test.tsx`
   - Result: **`Test Files 2 passed (2)`, `Tests 13 passed (13)`** (`academic-management.test.tsx`: `6/6`, `curriculum-builder.test.tsx`: `7/7`)
4. **Frontend Essential Auth & Guard Regression (`task-2569`, after final edit):**
   - `node frontend/node_modules/vitest/vitest.mjs run --root frontend src/test/auth-me-unauthenticated.test.tsx src/test/login-success.test.tsx src/test/role-guard.test.tsx src/test/college-approval-guard.test.tsx src/test/phase04-route-guards.test.tsx`
   - Result: **`Test Files 5 passed (5)`, `Tests 12 passed (12)`**
5. **Frontend TypeScript & Production Build (after final edit):**
   - `node frontend/node_modules/typescript/bin/tsc -b frontend` (`task-2551`): **Exit code `0`**
   - `node frontend/node_modules/vite/bin/vite.js build frontend` (`task-2552`): **Exit code `0`** (`dist/index.html`, `dist/assets/index-DwRksgyJ.css`, `dist/assets/index-cvk1wYXp.js`)

---

## 8. Guardrail & Boundary Compliance (`IG-5.4-01`–`IG-5.4-06`)

| Check | Status |
| :--- | :---: |
| `BV-01`–`BV-04` (Backend Concurrency, Rollback, Lock Regression, MySQL 8.4.0 Constraints) | **PASS** (4/4) |
| `FV-01`–`FV-03` (Auth Isolation, Failed Refetch Recovery, Clone Source Conflict) | **PASS** (3/3) |
| Essential Auth & Guard Frontend Regression (`12/12`) + `tsc -b` + `vite build` | **PASS** |
| Stage B Live Acceptance & 7-Design Visual Acceptance | **NOT_EXECUTED** |
| Shared DB (`127.0.0.1:3306/acadlytic`) Test-Data Changes | **NONE** |
| Master Context / `V1`–`V13` SQL / `application.yml` | **NOT_MODIFIED** |

---

## 9. Stage B Handoff Requirements

- Start local V13 `dev` backend (`FLYWAY_TARGET` defaults to `13`, `ACADLYTIC_V13_CUTOVER_AUTHORIZED=false`) and Vite frontend (`npm run dev`).
- Use a dedicated disposable verification College (`VERIF-*`) with owner-approved cleanup/retention.
- Execute `E2E-01`–`E2E-07` live workflows and compare Light/Dark rendered screenshots against the 7 approved visual reference designs (`P01`–`P04`, `D01`–`D03`).
