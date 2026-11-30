# Acadlytic — Phase 04, Module 4.7 Planning Report v1.0
## Cross-Tenant Security & Operational Hardening (Consolidated Verification)

**Module:** Phase 04 — Module 4.7: Cross-Tenant Security & Operational Hardening (Consolidated Verification)  
**Status:** `PLAN_READY_FOR_APPROVAL`  
**Planning Baseline:** Approved Phase 04 v1.2 & `ACADLYTIC_MASTER_CONTEXT.md`  
**Dependencies:** Modules 4.1–4.6 (`APPROVED`)  
**Task Type:** Inspection & Planning ONLY (no source files modified)

---

## 1. Executive Summary & Existing Coverage

Modules 4.1–4.6 are all `APPROVED` with strong module-level test coverage:
- **Backend:** Module 4.1 (`64/64`), Module 4.2 (`52/52`), Module 4.3 (`68/68` unit + Testcontainers MySQL), Module 4.4 (`55/55` focused post-correction).
- **Frontend:** Module 4.5 (`9/9` Vitest, `tsc -b` PASS, `npm run build` SUCCESS), Module 4.6 (`5/5` Vitest, `tsc -b` 0 errors, `npm run build` SUCCESS).

Module 4.7 is a **consolidated cross-module verification & hardening** pass across Modules 4.1–4.6. It does **not** introduce new features, schema migrations, or business rules; instead, it verifies that cross-tenant boundaries, role/lifecycle guards, optimistic locking, session revocation, and frontend route guards hold end-to-end when all Phase 04 modules interact.

---

## 2. Verification & Hardening Scope

1. **Cross-Tenant Isolation (Backend):**
   - Verify `COLLEGE_ADMIN` of College A cannot read or mutate College B via `/api/v1/college/profile` even if `collegeId` is injected into JSON bodies or query parameters.
   - Verify `COLLEGE_ADMIN` cannot access any `/api/v1/super-admin/colleges/**` endpoint (`403 Forbidden`).
2. **Role-Based Authorization & Lifecycle Enforcement:**
   - Verify unauthenticated requests to Phase 04 endpoints return `401`.
   - Verify `CollegeAccessGuard.requireApprovedAndActiveCurrentCollege()` blocks `COLLEGE_ADMIN` access to `/api/v1/college/profile` when college is `SUSPENDED`, `INACTIVE`, `ARCHIVED`, or not `APPROVED`.
3. **Admin Assignment, Succession & Session Revocation:**
   - Verify outgoing `COLLEGE_ADMIN` sessions are invalidated (`SessionValidationFilter` / Spring Session) immediately upon replacement, blocking subsequent `GET/PUT /api/v1/college/profile` calls.
   - Verify `SUSPENDED` college admin replacement preserves `SUSPENDED` status and does not reactivate the college.
4. **Optimistic Locking & Data Integrity:**
   - Verify `409 STALE_COLLEGE_VERSION` across concurrent Super Admin (`PUT /api/v1/super-admin/colleges/{id}`, `PATCH .../status`, `PUT .../admin`) and College Admin (`PUT /api/v1/college/profile`) updates.
   - Verify immutable fields (`name`, `code`, `affiliatedUniversityName`, `accreditationDetails`) cannot be altered via `PUT /api/v1/college/profile` (`400 FIELD_IMMUTABLE`).
5. **Frontend Route Protection & Unauthorized Behavior:**
   - Verify `ProtectedRoute`, `RoleGuard`, and `CollegeApprovalGuard` redirect unauthenticated users to `/auth/login`, wrong-role users to `/unauthorized`, and non-approved/non-active `COLLEGE_ADMIN` users to `/onboarding-status` for `/admin/colleges*` and `/college/profile`.

---

## 3. Targeted Test & Verification Plan

### 3.1 Backend Cross-Module Security Integration Test
- **Proposed File (if gap confirmed):** `backend/src/test/java/com/acadlytic/modules/colleges/Phase04CrossTenantSecurityIntegrationTest.java` (Testcontainers MySQL).
- **Focus:** Only cross-module scenarios not already duplicated in `CollegeProfileIntegrationTest` or `SuperAdminCollegeIntegrationTest` (e.g., Super Admin replaces College Admin → outgoing admin's next `GET/PUT /api/v1/college/profile` is rejected; Super Admin suspends college → College Admin's `GET/PUT /api/v1/college/profile` is blocked; cross-tenant `collegeId` injection ignored).

### 3.2 Frontend Route Guard Verification Test
- **Proposed File (if gap confirmed):** `frontend/src/test/phase04-route-guards.test.tsx` (Vitest + RTL + `MemoryRouter`).
- **Focus:** Verify `/admin/colleges`, `/admin/colleges/:collegeId`, and `/college/profile` enforce `ProtectedRoute`, `RoleGuard`, and `CollegeApprovalGuard` redirects.

### 3.3 Manual Verification (Separated from Automated Tests)
- Live browser smoke check (optional/post-Phase 04):
  - Super Admin logs in → navigates `/admin/colleges` → inspects detail.
  - College Admin logs in → navigates `/college/profile` → updates operational field → confirms reload persistence.

---

## 4. Exact Files Likely to Require Changes

- **New Test Files (verification only, no production code changes expected unless a concrete gap is found):**
  - `backend/src/test/java/com/acadlytic/modules/colleges/Phase04CrossTenantSecurityIntegrationTest.java`
  - `frontend/src/test/phase04-route-guards.test.tsx`
- **No migrations, ADRs, or Master Context changes** during Module 4.7 planning.

---

## 5. Risks, Dependencies & Acceptance Criteria

- **Dependencies:** Modules 4.1–4.6 (`APPROVED`). No blockers.
- **Risks:** Windows sandbox `run_command` exited with `-1073740791` in recent sessions; if that persists during Module 4.7 execution, local/CI test execution may be required for final evidence.
- **Acceptance Criteria:**
  1. All cross-tenant, role-guard, lifecycle-guard, session-revocation, and optimistic-lock checks pass.
  2. Frontend route-guard tests pass (`vitest`, `tsc -b`, `npm run build`).
  3. Zero unresolved high/critical security gaps across Phase 04 Modules 4.1–4.6.

---

## 6. Recommendation

**`PLAN_READY_FOR_APPROVAL`** — No material blockers identified.
