# Acadlytic — Dashboard UI Foundation & Navigation Architecture Blueprint v1.1

**Milestone:** Dashboard UI Foundation & Navigation Architecture (`UI-01` through `UI-04`)  
**Baseline:** `docs/ui-foundation/Acadlytic_Dashboard_UI_Foundation_and_Navigation_Blueprint_v1.0.md` (preserved)  
**Status:** `PLANNING_COMPLETE — PENDING FINAL PROJECT OWNER REVIEW & APPROVAL`  
**Task Type:** Final Consolidated Planning Revision (PLANNING ONLY — no code, migrations, or Master Context changes)

---

## Revision Log (v1.0 → v1.1)

1. **Locked Business Decision 1:** Specified `GET /api/v1/super-admin/dashboard/summary` with exact server-side counting predicates, DTO contract, and N+1-free query strategy.
2. **Locked Business Decision 2:** Specified functional College Admin personal profile (`GET/PUT /api/v1/college/account/profile`), reusing `User.contactPhone` (Flyway `V9`), strict separation from institutional `GET/PUT /api/v1/college/profile`, and restricted-account boundary.
3. **Complete 26-Widget Matrix:** Replaced grouped widget summary with an individual 13 + 13 widget dependency matrix distinguishing `0` from unimplemented/unavailable/error/empty states.
4. **Authorization & Route Reconciliation:** Added explicit 7-state authorization matrix and resolved `/admin/system-health` vs `/health` (`/api/v1/health`).
5. **Theme Architecture & WCAG AA Audit:** Defined `acadlytic-theme` `localStorage` format, flicker-prevention script, and WCAG AA contrast derivations preserving locked hex values.
6. **Phase 04 Permission Amendment Prerequisite & Master Context Reconciliation Proposal:** Recorded exact verification status and proposed reconciliation entries without editing `ACADLYTIC_MASTER_CONTEXT.md`.

---

## 1. Executive Summary & Inspected Architecture

- **Frontend Stack (`frontend/package.json`):** React `18.3.1`, TypeScript `5.6.3`, Vite `5.4.8`, Tailwind CSS `3.4.13`, `lucide-react` `0.453.0`, `recharts` `2.13.0`, `@tanstack/react-query` `5.59.0`, `react-router-dom` `6.26.2`, `zustand` `5.0.0`, `react-hook-form` `7.53.0`, `zod` `3.23.8`. No new dependencies required.
- **Current Layout (`Header.tsx`, `Sidebar.tsx`, `AppLayout.tsx`):** `Header.tsx` (`64px`) contains an `MVP v1.0` badge and duplicate nav links; `Sidebar.tsx` is fixed `w-64` (`256px`), not collapsible on desktop, and contains `Home Overview`, `Super Admin Portal`, `MVP Boundaries`, and `Acadlytic Foundation v1.0`.
- **Health Endpoint (`HealthCheckPage.tsx`):** Probes `/api/v1/health` (public health endpoint).

---

## 2. Locked Business Decision 1 — Super Admin Dashboard Summary API

- **Endpoint:** `GET /api/v1/super-admin/dashboard/summary`
- **Authorization:** `@PreAuthorize("hasRole('SUPER_ADMIN')")`
- **Query Strategy:** Efficient JPQL/native `COUNT` aggregate queries (no full entity loading, no N+1 queries, no migrations required).
- **Counting Predicates (using `College`, `CollegeRegistration`, `User`):**
  - `totalColleges`: `College` where `approvalStatus == APPROVED` and `archivedAt IS NULL` and `permanentlyRejected == false` (includes `ACTIVE`, `SUSPENDED`, `INACTIVE`).
  - `activeColleges`: `approvalStatus == APPROVED` AND `status == ACTIVE` AND `archivedAt IS NULL`.
  - `suspendedColleges`: `approvalStatus == APPROVED` AND `status == SUSPENDED` AND `archivedAt IS NULL`.
  - `inactiveColleges`: `approvalStatus == APPROVED` AND `status == INACTIVE` AND `archivedAt IS NULL`.
  - `pendingApprovals`: Matches existing Approval Queue eligibility (`CollegeApprovalStatus.SUBMITTED` / pending review, excluding unsubmitted drafts and double-counted revisions).
  - `pendingAdminInvitations`: Authoritative pending invitee state (`College.pendingAdminUserId IS NOT NULL` / `User.status == PENDING_ACTIVATION`), not inferred from email delivery.
  - `actionRequiredApplications`: Current authoritative registration revision with `ACTION_REQUIRED` status.
- **Response DTO (`SuperAdminDashboardSummaryResponse`):**
  ```ts
  {
    totalColleges: number;
    activeColleges: number;
    suspendedColleges: number;
    inactiveColleges: number;
    pendingApprovals: number;
    pendingAdminInvitations: number;
    actionRequiredApplications: number;
    statusDistribution: { active: number; suspended: number; inactive: number };
  }
  ```
- **Recent Applications:** Reuses existing `GET /api/v1/super-admin/colleges/reviews?page=0&size=5` (no separate endpoint needed).
- **Platform Usage Trend & Audit-Log Activity:** Remain `Unavailable` until login-event/audit-log aggregation endpoints are approved.

---

## 3. Locked Business Decision 2 — College Admin Functional My Profile

- **Canonical Endpoints:** `GET /api/v1/college/account/profile` and `PUT /api/v1/college/account/profile` (cleanly separated from institutional `GET/PUT /api/v1/college/profile` and `/api/v1/auth/change-password`).
- **Authorization & Boundary:** `@PreAuthorize("hasRole('COLLEGE_ADMIN')")`. Available to `COLLEGE_ADMIN` accounts (including restricted pre-approval admins, since updating one's own `firstName`/`lastName`/`contactPhone` does not grant institutional management access and preserves Phase 03 restricted-dashboard boundaries).
- **Target Identity:** Exclusively `securityContextService.requireCurrentUserId()` (never client-supplied `userId` or `collegeId`).
- **Editable Fields:** `firstName` (`@NotBlank`, max 100), `lastName` (`@NotBlank`, max 100), `contactPhone` (optional, max 50, blank normalized to `null`).
- **Read-Only Fields:** `email`, `role`, `status`, `collegeId` / college name, `emailVerified`. `@JsonIgnoreProperties(ignoreUnknown = true)` prevents mass assignment.
- **Schema:** Reuses existing `User.contactPhone` (`users.contact_phone` added in Flyway `V9__add_user_contact_phone.sql`) — **no new migration needed**.
- **Frontend:** `collegeAccountProfileService.ts`, `useCollegeAccountProfile.ts`, `CollegeAccountProfilePage.tsx` at `/college/settings/profile`, updating `useAuthStore` / `queryKeys.auth.currentUser()` on success so Header & Account Dropdown reflect name changes immediately without reauthentication.

---

## 4. Complete 26-Widget Dependency Matrix

### 4.1 Super Admin Dashboard (13 Widgets)
| # | Widget | Authoritative Source / Endpoint | Module / Phase | UI-02 Status | States Handled |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | Total Colleges | `GET /api/v1/super-admin/dashboard/summary` | `UI-02` | **Live** | Loading, `0` (genuine), Error |
| 2 | Active Colleges | `GET /api/v1/super-admin/dashboard/summary` | `UI-02` | **Live** | Loading, `0`, Error |
| 3 | Pending Approvals | `GET /api/v1/super-admin/dashboard/summary` | `UI-02` | **Live** | Loading, `0`, Error |
| 4 | Suspended Colleges | `GET /api/v1/super-admin/dashboard/summary` | `UI-02` | **Live** | Loading, `0`, Error |
| 5 | College Registration Trend | None (requires time-series aggregation) | Future | **Unavailable** | Explicit Unavailable state |
| 6 | College Status Distribution | `GET /api/v1/super-admin/dashboard/summary` (`active/suspended/inactive`) | `UI-02` | **Live** | Loading, Empty (`total === 0`), Error |
| 7 | Recent College Applications | Existing Review Queue API (`size=5`) | `UI-02` | **Live** | Loading, Empty list, Error, View link |
| 8 | Platform Usage Trend | None (no login-event aggregation API) | Future | **Unavailable** | Explicit Unavailable state |
| 9 | Platform Summary | `GET /api/v1/super-admin/dashboard/summary` | `UI-02` | **Live** | Loading, `0`, Error |
| 10 | Pending Actions | `GET /api/v1/super-admin/dashboard/summary` (`pendingApprovals`, `pendingAdminInvitations`, `actionRequiredApplications`) | `UI-02` | **Live** | Loading, `0`, Error, Nav links |
| 11 | Recent Activity | None (no global audit-log list API) | Future | **Unavailable** | Explicit Unavailable state |
| 12 | System Health | Existing `GET /api/v1/health` | `UI-02` | **Live** | Loading, Healthy/Degraded, Error |
| 13 | Quick Actions | Static authorized links (`/admin/colleges/reviews`, `/admin/colleges`, `/health`) | `UI-02` | **Live** | Audit Logs hidden/disabled until live |

### 4.2 College Admin Dashboard (13 Widgets)
| # | Widget | Authoritative Source / Endpoint | Module / Phase | UI-03 Status | States Handled |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | College Identity Banner | Existing `GET /api/v1/college/profile` | `UI-03` (Phase 04) | **Live** | Loading, Fallback icon (`hasLogo`), Error |
| 2 | Total Students | Phase 06 Student API | Phase 06 | **Unavailable** | Explicit Unavailable (never `0`) |
| 3 | Active Programs | Phase 05 Academic Structure API | Phase 05 | **Unavailable** | Explicit Unavailable (never `0`) |
| 4 | Overall Pass Rate | Phase 12 Analytics / Phase 09 Results | Phase 12 | **Unavailable** | Explicit Unavailable (never `0%`) |
| 5 | Open Backlogs | Phase 10 Backlog API | Phase 10 | **Unavailable** | Explicit Unavailable (never `0`) |
| 6 | Semester Performance Trend | Phase 12 Analytics API | Phase 12 | **Unavailable** | Explicit Unavailable |
| 7 | Backlog Distribution | Phase 10 Backlog API | Phase 10 | **Unavailable** | Explicit Unavailable |
| 8 | Student Enrollment Trend | Phase 06 Enrollment API | Phase 06 | **Unavailable** | Explicit Unavailable |
| 9 | Recent Result Imports | Phase 07 Result Import API | Phase 07 | **Unavailable** | Explicit Unavailable |
| 10 | Institution Summary | Phases 05–10 APIs | Phases 05–10 | **Unavailable** | Explicit Unavailable |
| 11 | Academic Tasks | Phases 07–08 Workflow APIs | Phases 07–08 | **Unavailable** | Explicit Unavailable |
| 12 | Recent Activity | Tenant-scoped academic audit API | Phases 05–12 | **Unavailable** | Explicit Unavailable |
| 13 | Quick Actions | Links to live Phase 04 College Profile / unavailable future actions | `UI-03` | **Partial** | Only live authorized actions enabled |

---

## 5. Role, Tenant & College-State Authorization Matrix

| Capability | Unauth | `SUPER_ADMIN` | Restricted `COLLEGE_ADMIN` | Approved & Active `COLLEGE_ADMIN` | `SUSPENDED` / `INACTIVE` / Perm. Rejected |
| :--- | :---: | :---: | :---: | :---: | :---: |
| Dashboard (`/admin/dashboard` / `/college/dashboard`) | Redirect `/auth/login` | `/admin/dashboard` | Redirect `/onboarding-status` | `/college/dashboard` | Redirect `/onboarding-status` (or `401`/`403` backend) |
| Onboarding (`/onboarding-status`) | Redirect `/auth/login` | `403` / `/unauthorized` | Allowed | Allowed (read-only) | Allowed / Blocked per Phase 03 |
| College Directory & Queue (`/admin/colleges*`) | Redirect `/auth/login` | Allowed (`403` on College `PUT`) | `/unauthorized` (`403`) | `/unauthorized` (`403`) | `/unauthorized` (`403`) |
| Institutional College Profile (`/college/profile`) | Redirect `/auth/login` | `/unauthorized` (`403`) | Blocked (`CollegeApprovalGuard` / `403`) | Allowed (`GET`/`PUT`) | Blocked (`401`/`403`) |
| Personal My Profile | Redirect `/auth/login` | `/admin/profile` (`GET/PUT /super-admin/profile`) | `/college/settings/profile` (`GET/PUT /college/account/profile`) | `/college/settings/profile` | Blocked (`401`/`403` if session revoked) |
| Account Security (`/settings/change-password`) | Redirect `/auth/login` | Allowed | Allowed | Allowed | Blocked if session revoked |
| System Health (`/health`, `/admin/system-health`) | Public `/health` | Allowed | Allowed | Allowed | Public `/health` |
| Dashboard Summary (`GET /super-admin/dashboard/summary`) | `401` | `200 OK` | `403` | `403` | `403` |
| Future Academic Routes | Redirect `/auth/login` | `403` / Unavailable | Redirect `/onboarding-status` | Controlled Unavailable page | Blocked |

---

## 6. Canonical Route & Navigation Reconciliation

- **System Health:** Keep `/health` (`HealthCheckPage` probing `/api/v1/health`) and mount `/admin/system-health` rendering `HealthCheckPage` (or redirecting to `/health`) so both Super Admin sidebar (`System Health`) and existing `/health` links work cleanly.
- **Unavailable Future Routes:** Render a shared `UnavailableFeaturePage` (with `Coming Soon — Scheduled for Phase XX`) for non-implemented sidebar entries during development; before pilot release, hide unavailable entries via a centralized `moduleAvailability.ts` config flag.
- **Active Highlighting:** Use `NavLink` prefix/exact matching (`end` on Dashboard) so nested routes like `/admin/colleges/10` highlight `College Directory` and `/admin/colleges/reviews/10` highlight `Approval Queue`.

---

## 7. Locked Theme Architecture & WCAG AA Accessibility

- **`localStorage` Contract:** Key `acadlytic-theme` storing `'light' | 'dark' | 'system'` (plain string or JSON; fallback to `'system'` if missing, malformed, or `localStorage` throws).
- **Pre-Render Script (`index.html`):** Reads `acadlytic-theme` synchronously before React mounts and toggles `document.documentElement.classList.toggle('dark', isDark)`.
- **System Listener:** `useThemeStore` attaches `matchMedia('(prefers-color-scheme: dark)').addEventListener('change', ...)` when mode is `'system'` and cleans up on unmount/mode change.
- **WCAG AA Contrast Notes (Preserving Locked Hex Values):**
  - Primary `#0866ED` (Light) with `#FFFFFF` text has `~4.89:1` contrast (passes AA normal text).
  - Primary `#3B82F6` (Dark) with `#FFFFFF` text has `~3.68:1` — for AA normal-text buttons in Dark Mode, use `#0F172A` dark text or `#2563EB` derived button fill while preserving `#3B82F6` as the locked accent/focus token (flag for owner confirmation).
  - Active Nav `#E0EDFF` (Light) uses `#0755C9` or `#0F172A` text (`>7:1`); Active Nav `#172D50` (Dark) uses `#F1F5F9` or `#60A5FA` text (`>6:1`).

---

## 8. Updated Implementation Module Breakdown (`UI-01` to `UI-04`)

- **`UI-01` (Shared Foundation):** `index.html` flicker script, `src/index.css` CSS vars, `tailwind.config.js` (`darkMode: 'class'`), `useThemeStore.ts`, `ThemeSwitcher.tsx`, collapsible `Sidebar.tsx` (`248px`/`72px`), `Header.tsx` (`64px`) with Account Dropdown, `KpiCard`, `ChartContainer`, `UnavailableState`, and theme migration of existing pages.
- **`UI-02` (Super Admin Dashboard):** Backend `SuperAdminDashboardController` + `SuperAdminDashboardService` + `SuperAdminDashboardSummaryResponse` (`GET /api/v1/super-admin/dashboard/summary`); frontend `SuperAdminDashboardPage.tsx` (13 widgets), 9-tab sidebar, Light/Dark compatibility, focused backend & frontend tests.
- **`UI-03` (College Admin Dashboard):** Backend `CollegeAccountProfileController` + `CollegeAccountProfileService` (`GET/PUT /api/v1/college/account/profile`); frontend `CollegeAccountProfilePage.tsx` (`/college/settings/profile`), `CollegeAdminDashboardPage.tsx` (13 widgets + `CollegeIdentityBanner`), 12-tab sidebar, Light/Dark compatibility, focused backend & frontend tests.
- **`UI-04` (Integration & Consolidated Verification):** Cross-route theme persistence, responsive drawer/sidebar tests, role/lifecycle guard regression tests, WCAG contrast check, focused Vitest + `tsc -b` + `npm run build`, and manual browser acceptance checklist.

---

## 9. Phase 04 Permission Amendment Prerequisite

- **Status:** Implemented and verified (`SuperAdminProfileIntegrationTest` 3/3 PASS, `Phase04CrossTenantSecurityIntegrationTest` 3/3 PASS, `super-admin-colleges.test.tsx` 8/8, `super-admin-profile.test.tsx` 3/3, `college-profile.test.tsx` 5/5, `tsc -b` 0 errors, `npm run build` SUCCESS).
- **Pending Prerequisite:** `SuperAdminCollegeIntegrationTest` had `46` `setUp()` `xsrf` null errors in the combined Maven run, and manual browser verification of `/admin/profile` after restarting port `8080` + formal Project Owner approval of the Phase 04 Permission Amendment remain pending before `UI-01` implementation starts.

---

## 10. Master Context Reconciliation Proposal (Not Applied)

When authorized, update `ACADLYTIC_MASTER_CONTEXT.md` to:
1. Record the **Phase 04 Permission Amendment** (`PUT /api/v1/super-admin/colleges/{id}` disabled `403`, `SUPER_ADMIN` self-profile `GET/PUT /api/v1/super-admin/profile`, Flyway `V9`).
2. Add the **Dashboard UI Foundation & Navigation Architecture (`UI-01`–`UI-04`)** milestone between Phase 04 and Phase 05, documenting the locked Light/Dark/System palette, `GET /api/v1/super-admin/dashboard/summary`, and `GET/PUT /api/v1/college/account/profile`.

**Final Status:** `PLANNING_COMPLETE — PENDING FINAL PROJECT OWNER REVIEW & APPROVAL`
