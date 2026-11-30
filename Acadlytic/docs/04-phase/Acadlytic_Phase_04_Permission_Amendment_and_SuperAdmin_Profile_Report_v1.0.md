# Acadlytic — Phase 04 Permission Amendment & SUPER_ADMIN Self-Profile Implementation Report v1.0

**Date:** 2026-11-29  
**Scope:** Phase 04 Permission Correction (Disable `SUPER_ADMIN` College Profile Mutation) & `SUPER_ADMIN` Self-Profile (`GET/PUT /api/v1/super-admin/profile`)  
**Status:** `IMPLEMENTATION_COMPLETE — PENDING REVIEW & APPROVAL`

---

## 1. Summary of Completed Changes

1. **Disabled `SUPER_ADMIN` College Institutional Profile Mutation:**
   - Removed the **Edit Profile** button and `<CollegeProfileEditModal />` from `SuperAdminCollegeDetailPage.tsx` while preserving read-only college details, College Admin card, Change Status, Assign/Replace Admin, and Resend Invitation.
   - Disabled `PUT /api/v1/super-admin/colleges/{id}` in `SuperAdminCollegeController.java` to throw `AppException("FORBIDDEN", "Super Admin cannot edit college institutional profile fields.", HttpStatus.FORBIDDEN)` (`403 Forbidden`).
2. **Added `SUPER_ADMIN` Self-Profile Workflow:**
   - Added Flyway migration `V9__add_user_contact_phone.sql` (`users.contact_phone VARCHAR(50) NULL`) and `contactPhone` field on `User.java`.
   - Added `GET/PUT /api/v1/super-admin/profile` (`SuperAdminProfileController`, `SuperAdminProfileService`, `SuperAdminProfileResponse`, `UpdateSuperAdminProfileRequest`), deriving the target user exclusively from `securityContextService.requireCurrentUserId()` and allowing edits only to `firstName`, `lastName`, and `contactPhone`.
   - Added `/admin/profile` (`SuperAdminProfilePage.tsx`), `superAdminProfileService.ts`, `useSuperAdminProfile.ts`, and `My Profile` sidebar link for `SUPER_ADMIN`.

---

## 2. Exact Files Created & Modified

### Created
- `backend/src/main/resources/db/migration/V9__add_user_contact_phone.sql`
- `backend/src/main/java/com/acadlytic/modules/auth/dto/SuperAdminProfileResponse.java`
- `backend/src/main/java/com/acadlytic/modules/auth/dto/UpdateSuperAdminProfileRequest.java`
- `backend/src/main/java/com/acadlytic/modules/auth/service/SuperAdminProfileService.java`
- `backend/src/main/java/com/acadlytic/modules/auth/controller/SuperAdminProfileController.java`
- `backend/src/test/java/com/acadlytic/modules/auth/SuperAdminProfileIntegrationTest.java`
- `frontend/src/services/superAdminProfileService.ts`
- `frontend/src/hooks/useSuperAdminProfile.ts`
- `frontend/src/pages/admin/SuperAdminProfilePage.tsx`
- `frontend/src/test/super-admin-profile.test.tsx`

### Modified
- `backend/src/main/java/com/acadlytic/modules/auth/entity/User.java`
- `backend/src/main/java/com/acadlytic/modules/colleges/controller/SuperAdminCollegeController.java`
- `frontend/src/types/index.ts`
- `frontend/src/services/queryKeys.ts`
- `frontend/src/routes/index.tsx`
- `frontend/src/components/navigation/Sidebar.tsx`
- `frontend/src/pages/admin/SuperAdminCollegeDetailPage.tsx`

---

## 3. API Behavior Before and After

- **Before:** `PUT /api/v1/super-admin/colleges/{id}` allowed `SUPER_ADMIN` to mutate college institutional profile fields (`200 OK`). No `SUPER_ADMIN` self-profile endpoint existed.
- **After:**
  - `PUT /api/v1/super-admin/colleges/{id}` returns `403 Forbidden` (`FORBIDDEN`: `"Super Admin cannot edit college institutional profile fields."`).
  - `GET /api/v1/super-admin/profile` returns the authenticated `SUPER_ADMIN`'s own `SuperAdminProfileResponse`.
  - `PUT /api/v1/super-admin/profile` updates only `firstName`, `lastName`, and `contactPhone` for `securityContextService.requireCurrentUserId()`, ignoring any injected `email`, `role`, `status`, `id`, or `collegeId` (`@JsonIgnoreProperties(ignoreUnknown = true)`).

---

## 4. Security Guarantees & Authorization

- `SuperAdminProfileController` is annotated with `@PreAuthorize("hasRole('SUPER_ADMIN')")` and `SuperAdminProfileService` verifies `user.getRole() == Role.SUPER_ADMIN`.
- Target user ID is always resolved server-side from `securityContextService.requireCurrentUserId()`.
- `COLLEGE_ADMIN` cannot access `/api/v1/super-admin/profile` (`403 Forbidden`).

---

## 5. Focused Verification Results

- **Backend (`cmd /c "cd /d c:\React\Acadlytic\backend && mvn -Dtest=SuperAdminProfileIntegrationTest,Phase04CrossTenantSecurityIntegrationTest test"`):**
  - **Exit Code:** `0` (`BUILD SUCCESS`, `02:47 min`)
  - `SuperAdminProfileIntegrationTest`: **3 / 3 PASS**
  - `Phase04CrossTenantSecurityIntegrationTest`: **3 / 3 PASS**
  - **Total:** **6 / 6 PASS**, 0 failures, 0 errors, 0 skipped.
- **Frontend (`cmd /c "cd /d c:\React\Acadlytic\frontend && npx vitest run src/test/super-admin-profile.test.tsx src/test/college-profile.test.tsx && npx tsc -b && npm run build"`):**
  - **Exit Code:** `0`
  - `super-admin-profile.test.tsx`: **3 / 3 PASS**
  - `college-profile.test.tsx`: **5 / 5 PASS**
  - `npx tsc -b`: **0 errors**
  - `npm run build`: **SUCCESS** (`1805` modules transformed, built in `22.07s`, non-blocking Vite chunk-size warning).

---

## 6. Migration & Database Impact

- Added `V9__add_user_contact_phone.sql` (`ALTER TABLE users ADD COLUMN contact_phone VARCHAR(50) NULL AFTER last_name;`), verified on Testcontainers MySQL `8.0.36` via Flyway.

---

## 7. Regression & Limitations

- Status transitions, admin assignment/replacement, invitation resend, and `COLLEGE_ADMIN` self-profile (`GET/PUT /api/v1/college/profile`) remain intact.
- `ACADLYTIC_MASTER_CONTEXT.md` was **not** modified.

---

## 8. Proposed Master Context Update Text (Pending Authorization)

> **Phase 04 Permission Amendment (2026-11-29):** `SUPER_ADMIN` college institutional profile mutation (`PUT /api/v1/super-admin/colleges/{id}` and the `Edit Profile` UI in `SuperAdminCollegeDetailPage.tsx`) is intentionally disabled (`403 Forbidden`). Added dedicated `SUPER_ADMIN` self-profile (`GET/PUT /api/v1/super-admin/profile`, `/admin/profile`, Flyway `V9__add_user_contact_phone.sql`) deriving identity exclusively from the authenticated principal. Verified via `SuperAdminProfileIntegrationTest` (3/3), `Phase04CrossTenantSecurityIntegrationTest` (3/3), `super-admin-profile.test.tsx` (3/3), `college-profile.test.tsx` (5/5), `tsc -b` (0 errors), and `npm run build` (SUCCESS).
