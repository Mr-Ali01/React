# Acadlytic — Module 4.5 Planning Report v1.0
## Super Admin College Management UI (Frontend)

**Module:** Phase 04 — Module 4.5: Super Admin College Management UI (Frontend)  
**Status:** `PLANNING_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`  
**Parent Phase:** Phase 04 — `IN_PROGRESS` (Modules 4.1–4.4 `APPROVED`)  
**Planning Baseline:** Approved Phase 04 v1.2  
**Dependencies:** Modules 4.1, 4.2, and 4.4 (`APPROVED`)  

---

## 1. Inspected Files & Existing Frontend Architecture

### 1.1 Inspected Frontend Files
- `frontend/src/routes/index.tsx`: React Router v6 (`createBrowserRouter`) with `ProtectedRoute`, `RoleGuard allowedRoles={['SUPER_ADMIN']}`, and `AppLayout`. `/admin/colleges` currently points to `<SuperAdminDashboardPage />` as a placeholder; `/admin/colleges/reviews` and `/admin/colleges/reviews/:collegeId` are already mounted for Phase 03.
- `frontend/src/components/navigation/Sidebar.tsx`: Super Admin navigation already includes `<NavLink to="/admin/colleges">College Directory</NavLink>` alongside `Approval Queue`.
- `frontend/src/services/queryKeys.ts`: Centralized TanStack Query v5 key factory (`queryKeys.colleges.all`, `detail(id)`, `registration()`).
- `frontend/src/services/api.ts`: Axios client with `withCredentials: true`, automatic `XSRF-TOKEN` $\rightarrow$ `X-XSRF-TOKEN` header injection, single-retry on `403 CSRF_TOKEN_INVALID`, `ApiError`, `isApiError`, and strict `parseRetryAfter`.
- `frontend/src/services/reviewService.ts` & `frontend/src/components/review/`: Reference patterns for Super Admin paginated queues (`PageResponse<T>`), filter bars, modals (`Modal`, `Button`, `Input`, `Select`, `Textarea`, `Alert`, `Table`, `LoadingSpinner`, `ErrorState` in `src/components/ui/`), React Hook Form + Zod validation, and Vitest + Testing Library integration tests (`src/test/super-admin-review.test.tsx`).

### 1.2 Inspected Backend Files (Verified Contracts)
- `SuperAdminCollegeController.java` (`@RequestMapping("/api/v1/super-admin/colleges")`, `@PreAuthorize("hasRole('SUPER_ADMIN')")`)
- `CollegeManagementService.java` (Module 4.2) & `CollegeAdminService.java` (Module 4.4)
- DTOs: `SuperAdminCollegeSummaryResponse.java`, `SuperAdminCollegeDetailResponse.java`, `ActiveAdminSummary.java`, `UpdateCollegeStatusRequest.java`, `UpdateCollegeProfileRequest.java`, `AssignCollegeAdminRequest.java`, `AssignCollegeAdminResponse.java`, `ResendInvitationResponse.java`.

---

## 2. Actual Backend API Contracts & Constraints

| Operation | Method & Path | Request / Query Params | Response & Key Constraints |
| :--- | :--- | :--- | :--- |
| **List Colleges** | `GET /api/v1/super-admin/colleges` | `search`, `status`, `approvalStatus`, `affiliatedUniversity`, `city`, `state`, `page` ($\ge 0$, default 0), `size` (1–100, default 20), `sortBy`, `sortDirection` (`ASC`/`DESC`) | `ApiResponse<PageResponse<SuperAdminCollegeSummaryResponse>>`. **Sort whitelist:** `name`, `code`, `status`, `approvalStatus`, `city`, `state`, `affiliatedUniversityName`, `createdAt`, `updatedAt` (`id` is **not** in client whitelist $\rightarrow$ `400 INVALID_SORT_PROPERTY`). |
| **College Detail** | `GET /api/v1/super-admin/colleges/{id}` | Path `id` | `ApiResponse<SuperAdminCollegeDetailResponse>` (12 profile fields, `hasLogo` boolean, `version`, `permanentlyRejected`, `archivedAt`, `activeAdmin`, registration context). `404 COLLEGE_NOT_FOUND`. |
| **Update Status** | `PATCH /api/v1/super-admin/colleges/{id}/status` | `UpdateCollegeStatusRequest`: `targetStatus`, `reason` (non-blank, $\le 500$), `expectedVersion` | Allowed: `ACTIVE` $\leftrightarrow$ `SUSPENDED`, `ACTIVE`/`SUSPENDED` $\to$ `INACTIVE`, `INACTIVE` $\to$ `ACTIVE`. **Prohibited:** `INACTIVE` $\to$ `SUSPENDED` (`400 INVALID_STATUS_TRANSITION`), same-status (`400 SAME_STATUS_NOOP`), stale version (`409 STALE_COLLEGE_VERSION`). |
| **Update Profile** | `PUT /api/v1/super-admin/colleges/{id}` | `UpdateCollegeProfileRequest`: `name`*, `code` (immutable), `addressLine1`*, `addressLine2`, `city`*, `state`*, `country`*, `postalCode`*, `contactPhone`, `contactEmail`, `websiteUrl`, `affiliatedUniversityName`, `establishedYear` (1800–2100), `accreditationDetails`, `version`* | Full-replacement update. `code` modification $\to$ `400 FIELD_IMMUTABLE`. Stale version $\to$ `409 STALE_COLLEGE_VERSION`. |
| **Assign / Replace Admin** | `PUT /api/v1/super-admin/colleges/{id}/admin` | `AssignCollegeAdminRequest`: `email`*, `firstName`*, `lastName`*, `reason`* (5–500), `expectedVersion`* | `ApiResponse<AssignCollegeAdminResponse>` (increments `collegeVersion`, returns `outgoingAdmin`, `pendingAdmin`, `sessionsRevokedCount`). Never exposes raw token. |
| **Resend Invitation** | `POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation` | Path `id` | `ApiResponse<ResendInvitationResponse>`. Enforces 60s cooldown (`429 INVITATION_RESEND_COOLDOWN` + `Retry-After`) and 3/15m per-college / 5/60m per-IP (`429 RATE_LIMIT_EXCEEDED`). |

### Verified Contract Observation (No Backend Changes Proposed)
- `SuperAdminCollegeDetailResponse` exposes `activeAdmin` (`ActiveAdminSummary`), but does **not** include a `pendingAdmin` field. The UI will display `pendingAdmin` immediately from `AssignCollegeAdminResponse` / `ResendInvitationResponse` mutation results when available, and provide a "Resend Invitation" action on the detail view that surfaces `409 NO_PENDING_ADMIN_INVITATION` cleanly if no pending invitee exists.

---

## 3. Proposed UI Pages, Components & User Workflows

1. **College Directory Page (`/admin/colleges` — `CollegeDirectoryPage.tsx`):**
   - Search bar (college name, code, contact email, university), filter bar (`status`, `approvalStatus`, `affiliatedUniversity`, `city`, `state`), sort selector (strictly limited to backend's 9 whitelisted `sortBy` fields + `ASC`/`DESC`), and paginated `Table` (`page`, `size`, total count).
   - Row actions: "View Details" navigating to `/admin/colleges/:collegeId`.
   - Loading, empty-state, and error-state handling.
2. **College Detail & Management Page (`/admin/colleges/:collegeId` — `SuperAdminCollegeDetailPage.tsx`):**
   - **Header & Status Banner:** Displays college `name`, immutable `code`, `approvalStatus`, `status`, `version`, `hasLogo` indicator (never raw `logoStorageKey`), and `permanentlyRejected`/`archivedAt` badges.
   - **Operational Profile Card + Edit Modal (`CollegeProfileEditModal.tsx`):** Displays all 12 operational fields; opens React Hook Form + Zod modal pre-populated with current values and `version` (`code` rendered read-only). Handles `409 STALE_COLLEGE_VERSION` with a reload-prompt banner.
   - **Lifecycle Status Card + Transition Dialog (`CollegeStatusTransitionModal.tsx`):** Dynamically enables only valid transitions (`ACTIVE` $\to$ `SUSPENDED`/`INACTIVE`; `SUSPENDED` $\to$ `ACTIVE`/`INACTIVE`; `INACTIVE` $\to$ `ACTIVE` — never `INACTIVE` $\to$ `SUSPENDED`). Requires `reason` and displays ADR-10 session-revocation warning when transitioning to `SUSPENDED` or `INACTIVE`.
   - **College Admin & Succession Card + Modals (`AssignCollegeAdminModal.tsx`):** Displays `activeAdmin` summary (`fullName`, `email`, `status`, `emailVerified`). Provides "Assign / Replace Admin" modal (`email`, `firstName`, `lastName`, `reason`, `expectedVersion`) and "Resend Invitation" button with `Retry-After` countdown banner on `429 INVITATION_RESEND_COOLDOWN` / `RATE_LIMIT_EXCEEDED`.

---

## 4. Frontend File Creation & Modification Plan

### Files to Create
- `frontend/src/schemas/collegeManagementSchema.ts` (Zod schemas for filter params, profile edit, status transition, and admin assignment)
- `frontend/src/services/collegeManagementService.ts` (Axios API calls for all 6 Super Admin endpoints)
- `frontend/src/hooks/useCollegeManagement.ts` (TanStack Query `useColleges`, `useCollegeDetail`, `useUpdateCollegeProfile`, `useUpdateCollegeStatus`, `useAssignCollegeAdmin`, `useResendAdminInvitation`)
- `frontend/src/components/colleges/CollegeDirectoryFilterBar.tsx`
- `frontend/src/components/colleges/CollegeDirectoryTable.tsx`
- `frontend/src/components/colleges/CollegeProfileEditModal.tsx`
- `frontend/src/components/colleges/CollegeStatusTransitionModal.tsx`
- `frontend/src/components/colleges/AssignCollegeAdminModal.tsx`
- `frontend/src/components/colleges/index.ts`
- `frontend/src/pages/admin/CollegeDirectoryPage.tsx`
- `frontend/src/pages/admin/SuperAdminCollegeDetailPage.tsx`
- `frontend/src/test/super-admin-colleges.test.tsx`

### Files to Modify
- `frontend/src/types/index.ts` (add Module 4.2 & 4.4 TypeScript interfaces)
- `frontend/src/services/queryKeys.ts` (add `colleges.list(params)` under `queryKeys.colleges`)
- `frontend/src/routes/index.tsx` (bind `/admin/colleges` to `CollegeDirectoryPage` and `/admin/colleges/:collegeId` to `SuperAdminCollegeDetailPage` under `RoleGuard allowedRoles={['SUPER_ADMIN']}`)

---

## 5. API Integration & Query Invalidation Strategy

- **`queryKeys.colleges`:**
  - `listRoot: () => [...queryKeys.colleges.all, 'list'] as const`
  - `list: (params: CollegeListParams) => [...queryKeys.colleges.listRoot(), params] as const`
  - `detail: (id: number) => [...queryKeys.colleges.all, 'detail', id] as const`
- **Invalidation on Mutation Success:**
  - `useUpdateCollegeProfile`, `useUpdateCollegeStatus`, `useAssignCollegeAdmin`: invalidate `queryKeys.colleges.listRoot()` and `queryKeys.colleges.detail(collegeId)`.
  - `useResendAdminInvitation`: no `college.version` change; updates local `pendingAdmin` expiry feedback without requiring full list invalidation.

---

## 6. Validation, Error Handling & Security Considerations

- **Role & Route Protection:** Strictly nested under `ProtectedRoute` and `RoleGuard allowedRoles={['SUPER_ADMIN']}`.
- **CSRF & Session:** Uses `apiClient` (`withCredentials: true`, automatic `X-XSRF-TOKEN`).
- **Sensitive Data:** Never renders `logoStorageKey` (uses `hasLogo`) and never expects or logs raw invitation tokens.
- **Error Mapping (`isApiError`):**
  - `409 STALE_COLLEGE_VERSION`: Halts modal submission, displays conflict banner, prompts user to refresh detail.
  - `429 INVITATION_RESEND_COOLDOWN` / `RATE_LIMIT_EXCEEDED`: Uses `parseRetryAfter` to render live countdown or manual retry alert.
  - `400 FIELD_IMMUTABLE` / `INVALID_STATUS_TRANSITION` / `ROLE_INCOMPATIBLE` / `ADMIN_ALREADY_ASSIGNED`, `403 AUTH_ACCOUNT_SUSPENDED`, `409 USER_ALREADY_ASSOCIATED_WITH_TENANT` / `COLLEGE_INACTIVE` / `NO_PENDING_ADMIN_INVITATION`: Rendered via `Alert` inside the active modal/page.

---

## 7. Focused Test Plan (`src/test/super-admin-colleges.test.tsx`)

- Directory rendering, search, filter dispatch, pagination reset, and whitelisted sort options.
- Detail page rendering (`activeAdmin`, `hasLogo`, `version`, `permanentlyRejected` / `archivedAt` states).
- Profile edit modal validation, `409 STALE_COLLEGE_VERSION` conflict handling, and query invalidation.
- Status transition modal: verifies `INACTIVE` $\to$ `SUSPENDED` is disabled/not offered, requires `reason`, and shows ADR-10 warning.
- Admin assignment modal: form validation, `expectedVersion` submission, `pendingAdmin` confirmation without token exposure, and error mapping (`409 USER_ALREADY_ASSOCIATED_WITH_TENANT`, `400 ROLE_INCOMPATIBLE`).
- Resend invitation button: `200 OK` confirmation and `429 INVITATION_RESEND_COOLDOWN` `Retry-After` countdown.
- Regression checks: `npx vitest run`, `tsc -b`, and `npm run build`.

---

## 8. Dependencies, Risks & Recommended Sequence

- **Dependencies:** Modules 4.1, 4.2, and 4.4 (`APPROVED`). No backend blockers.
- **Risks:** `SuperAdminCollegeDetailResponse` lacks `pendingAdmin` (mitigated by surfaced mutation state + deterministic resend error handling).
- **Recommended Implementation Sequence:**
  1. Types, query keys, Zod schemas, and `collegeManagementService.ts`.
  2. TanStack Query hooks (`useCollegeManagement.ts`).
  3. Directory page (`CollegeDirectoryPage`, filter bar, table) + route wiring.
  4. Detail page + 3 modals (`CollegeProfileEditModal`, `CollegeStatusTransitionModal`, `AssignCollegeAdminModal`).
  5. Focused Vitest suite (`super-admin-colleges.test.tsx`), `tsc -b`, and `npm run build`.

---

## 9. Confirmation

Zero source files, tests, migrations, ADRs, or Master Context files were modified during this inspection and planning task.

**Final Status:** `PLANNING_COMPLETE — PENDING DEVELOPER REVIEW & APPROVAL`
