# Acadlytic — Module 4.6 Inspection & Initial Planning Report v1.0
## College Admin College Profile UI (Frontend)

**Module:** Phase 04 — Module 4.6: College Admin College Profile UI (Frontend)  
**Status:** `PLANNING_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`  
**Planning Baseline:** Approved Phase 04 v1.2  
**Dependencies:** Module 4.1 (`APPROVED`) and Module 4.3 (`APPROVED`)  
**Task Type:** Repository Inspection + Initial Planning ONLY (no source files modified)

---

## 1. Inspected Files & Existing Architecture

### 1.1 Frontend Architecture (Verified)
- **Routing (`frontend/src/routes/index.tsx`):**
  - Uses `createBrowserRouter` with `RootLayout` and `AppLayout`.
  - College Admin portal routes are mounted under `/college` wrapped in `ProtectedRoute` → `RoleGuard(allowedRoles=['COLLEGE_ADMIN'])` → `CollegeApprovalGuard` → `AppLayout`.
  - `CollegeApprovalGuard` (`frontend/src/routes/guards/CollegeApprovalGuard.tsx`) enforces fail-closed access: requires `collegeApprovalStatus === 'APPROVED'`, `collegeStatus === 'ACTIVE'`, and `managementUnlocked === true`, otherwise redirects to `/onboarding-status`.
  - Currently `/college/dashboard` (`CollegeAdminDashboardPage`) is the only child route under `/college`.
- **Navigation (`frontend/src/components/navigation/Sidebar.tsx`):**
  - Renders `isCollegeAdmin` links: `College Dashboard` (`/college/dashboard`) and conditional `Approval Status` (`/onboarding-status` when `collegeApprovalStatus !== 'APPROVED'`).
- **API & Query Layer:**
  - `frontend/src/services/api.ts`: Centralized Axios `apiClient` with `ApiError` (`errorCode`, `status`, `errors`, `data`, `retryAfter`), `isApiError()`, CSRF token handling, and `registerSessionPurgeHandler`.
  - `frontend/src/App.tsx`: `QueryClient` with `staleTime: 2m`, `refetchOnWindowFocus: false`, and no-retry on `401`/`403`/`404`.
  - `frontend/src/services/queryKeys.ts`: Centralized `queryKeys` factory (`auth`, `system`, `colleges`, `onboarding`, `reviews`).
  - `frontend/src/services/collegeManagementService.ts` & `frontend/src/hooks/useCollegeManagement.ts`: Module 4.5 patterns for typed service methods and TanStack Query hooks.
- **Testing (`frontend/src/test/super-admin-colleges.test.tsx`):**
  - Vitest + React Testing Library + `MemoryRouter` + `QueryClientProvider` with mocked service layer.

### 1.2 Backend Module 4.3 Contracts (Verified)
Inspected `CollegeProfileController.java`, `CollegeAdminProfileResponse.java`, `UpdateOwnCollegeProfileRequest.java`, and `Acadlytic_Module_4.3_Implementation_Report_v1.0.md`:
- **`GET /api/v1/college/profile`**
  - Authorization: `@PreAuthorize("hasRole('COLLEGE_ADMIN')")` + `CollegeAccessGuard.requireApprovedAndActiveCollege(collegeId)`.
  - Tenant resolution: Strictly server-side via `SecurityContextService.getCurrentPrincipal().getCollegeId()`.
  - Returns `ApiResponse<CollegeAdminProfileResponse>` with:
    - Identity/Governance (read-only): `id`, `name`, `code`, `approvalStatus`, `status`, `affiliatedUniversityName`, `accreditationDetails`, `hasLogo`, `version`, `createdAt`, `updatedAt`.
    - Operational Profile (editable): `addressLine1`, `addressLine2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `contactEmail`, `websiteUrl`, `establishedYear`.
- **`PUT /api/v1/college/profile`**
  - Authorization & CSRF: `hasRole('COLLEGE_ADMIN')` + `CookieCsrfTokenRepository` (`X-XSRF-TOKEN`).
  - **Immutable fields (`FieldPresence<String>`):** `name`, `code`, `affiliatedUniversityName`, `accreditationDetails` (verified in `CollegeProfileService.validateReadOnlyField`):
    - **Omitted field:** Allowed; preserves existing DB value.
    - **Explicit `null`:** Allowed only if persisted value is already `null`; if persisted value is non-null, returns `400 FIELD_IMMUTABLE`.
    - **Unchanged existing value (trimmed):** Allowed.
    - **Changed value:** Returns `400 FIELD_IMMUTABLE`.
  - **Mandatory fields:** `addressLine1` (max 255), `city` (max 100), `state` (max 100), `country` (max 100), `postalCode` (`@Size(max = 30)` confirmed in `UpdateOwnCollegeProfileRequest.java`), `version` (`@NotNull Long`).
  - **Optional fields (full-replacement, explicitly send `null` when cleared):** `addressLine2` (max 255), `contactPhone` (max 50), `contactEmail` (valid email, max 255), `websiteUrl` (`http`/`https` URI, valid host/port, max 255), `establishedYear` (`1800` to `2100` in DTO / current calendar year).
  - **Optimistic Locking:** Stale `version` returns `409 STALE_COLLEGE_VERSION`.
  - **Logo:** No logo-upload API exists in Module 4.3; only `hasLogo: boolean` is returned.

---

## 2. Proposed Pages, Components & User Workflows

1. **Route & Navigation:**
   - Add `/college/profile` under `/college` (`ProtectedRoute` → `RoleGuard(['COLLEGE_ADMIN'])` → `CollegeApprovalGuard` → `AppLayout`).
   - Add `College Profile` link in `Sidebar.tsx` for `isCollegeAdmin` (when `collegeApprovalStatus === 'APPROVED'`).
2. **College Profile Page (`CollegeProfilePage.tsx`):**
   - **Overview & Governance Card (Read-Only):** Displays `name`, `code`, `approvalStatus`, `status`, `affiliatedUniversityName`, `accreditationDetails`, `hasLogo` indicator (e.g., "Logo on file" / "No logo uploaded", no upload control), `version`, `createdAt`, and `updatedAt`.
   - **Operational Profile Form (View/Edit or Inline Form with Cancel/Reset):**
     - Editable fields: `addressLine1`, `addressLine2`, `city`, `state`, `country`, `postalCode`, `contactPhone`, `contactEmail`, `websiteUrl`, `establishedYear`.
     - **Save / Cancel & Unsaved Changes:** Tracks dirty state; Cancel resets form to latest server values; warns/confirms on navigation or reload when dirty if appropriate.
     - **Optimistic Lock Conflict (`409 STALE_COLLEGE_VERSION`):** Displays a clear conflict banner/alert with a **"Reload Latest Profile"** button that refetches `GET /api/v1/college/profile` and resets the form; no silent retry.
     - **States:** Loading skeleton/spinner, error state with retry, field-level validation errors, and success toast/banner after `PUT`.

---

## 3. Exact File Creation & Modification Plan

| Action | File Path | Purpose |
| :--- | :--- | :--- |
| **Modify** | `frontend/src/types/index.ts` | Add `CollegeAdminProfileResponse` and `UpdateOwnCollegeProfileRequest` TypeScript interfaces. |
| **Modify** | `frontend/src/services/queryKeys.ts` | Add `colleges.ownProfile: () => [...queryKeys.colleges.all, 'ownProfile'] as const`. |
| **Create** | `frontend/src/services/collegeProfileService.ts` | `getOwnProfile()` (`GET /college/profile`) and `updateOwnProfile(payload)` (`PUT /college/profile`). |
| **Create** | `frontend/src/hooks/useCollegeProfile.ts` | `useOwnCollegeProfile()` and `useUpdateOwnCollegeProfile()` with `queryKeys.colleges.ownProfile()` invalidation. |
| **Create** | `frontend/src/pages/college/CollegeProfilePage.tsx` | Self-service College Admin profile overview + operational edit form + `409` conflict handling. |
| **Modify** | `frontend/src/routes/index.tsx` | Mount `/college/profile` inside `/college` (`CollegeApprovalGuard`). |
| **Modify** | `frontend/src/components/navigation/Sidebar.tsx` | Add `College Profile` nav link for `COLLEGE_ADMIN`. |
| **Create** | `frontend/src/test/college-profile.test.tsx` | Focused Vitest + RTL tests for Module 4.6. |

---

## 4. Form Validation & Query Invalidation Strategy

- **Validation (React Hook Form + Zod):**
  - Mandatory: `addressLine1`, `city`, `state`, `country`, `postalCode` (trimmed non-empty).
  - Optional: `addressLine2`, `contactPhone`, `contactEmail` (valid email when non-empty), `websiteUrl` (`http://` or `https://` URL when non-empty), `establishedYear` (integer between `1800` and current year when non-empty).
  - Blank optional strings are normalized to `null` before sending `PUT /api/v1/college/profile` so optional fields clear cleanly.
  - Read-only fields (`name`, `code`, `affiliatedUniversityName`, `accreditationDetails`) are **omitted** from the `PUT` payload.
- **Query Invalidation:**
  - On `useUpdateOwnCollegeProfile` success, update/invalidate `queryKeys.colleges.ownProfile()` so the UI reflects the new `version` and `updatedAt`.

---

## 5. Security & Optimistic-Lock Handling

- **Tenant Isolation:** Never send `collegeId` from the client; backend resolves tenant from the authenticated session.
- **Immutability:** Read-only fields are rendered as non-editable display fields and omitted from `PUT` payloads.
- **Optimistic Locking:** Always submit `version` from the latest `CollegeAdminProfileResponse`. On `409 STALE_COLLEGE_VERSION`, halt submission, surface a conflict alert, and require explicit user action to reload the latest profile.

---

## 6. Focused Test Plan (`frontend/src/test/college-profile.test.tsx`)

1. Renders loading state, then populated read-only identity/governance fields and editable operational fields.
2. Validates required fields and invalid email/URL/establishedYear inputs client-side before submission.
3. Submits `PUT /api/v1/college/profile` with latest `version`, omits read-only fields, and normalizes cleared optional fields to `null`.
4. Refreshes/invalidates profile query and shows success feedback on update.
5. Handles `409 STALE_COLLEGE_VERSION` by showing conflict banner and reloading latest profile on user action (no silent retry).
6. Handles `GET` error state with retry.

---

## 7. Dependencies, Risks & Blockers

- **Dependencies:** Modules 4.1 and 4.3 (`APPROVED`). No blockers.
- **Risks:** Minor discrepancy between `UpdateOwnCollegeProfileRequest.java` (`postalCode` max 30) and Module 4.3 report (max 20); frontend should enforce max 20 or match backend `@Size(max = 30)`—we will match `@Size(max = 30)` in the DTO.

---

## 8. Recommended Implementation Sequence

1. Add types (`types/index.ts`) and query key (`queryKeys.ts`).
2. Create `collegeProfileService.ts` and `useCollegeProfile.ts`.
3. Build `CollegeProfilePage.tsx` and wire `/college/profile` in `routes/index.tsx` and `Sidebar.tsx`.
4. Add focused tests in `college-profile.test.tsx` and run `vitest`, `tsc -b`, and `npm run build`.

---

## 9. Confirmation & Consolidated Correction Note

- **No source files were modified** during this inspection and planning task.
- **Consolidated Correction Note (2026-11-29):**
  - Verified `CollegeProfileService.validateReadOnlyField` (`omitted` allowed, `explicit null` allowed only when persisted value is `null` and rejected with `400 FIELD_IMMUTABLE` when persisted value is non-null, `unchanged` allowed, `changed` rejected with `400 FIELD_IMMUTABLE`).
  - Confirmed `PUT /api/v1/college/profile` will explicitly send `null` for cleared optional fields.
  - Confirmed `postalCode` frontend max length is `30` per `UpdateOwnCollegeProfileRequest.java` (`@Size(max = 30)`).
  - The final implementation plan remains unchanged except for these clarifications.
