# Acadlytic — Dashboard UI Foundation & Navigation Architecture Blueprint v1.0

**Milestone:** Dashboard UI Foundation & Navigation Architecture (`UI-01` through `UI-04`)  
**Status:** `PLANNING_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`  
**Task Type:** Repository Inspection, Architecture Planning & UI Specification (NO implementation, NO Master Context changes)

---

## 1. Executive Summary

This blueprint establishes a unified, enterprise SaaS dashboard foundation for `SUPER_ADMIN` and `COLLEGE_ADMIN` prior to Phase 05, incorporating the locked Light/Dark semantic color palette, collapsible desktop sidebar (`248px` / `72px`), shared `64px` header with theme switcher and account dropdown, role-specific navigation, and progressive module availability without altering Phase 03/04 business logic or inventing unapproved backend endpoints.

---

## 2. Existing Frontend Architecture Inspection (Verified)

- **Stack (`frontend/package.json`):** React `18.3.1`, TypeScript `5.6.3`, Vite `5.4.8`, Tailwind CSS `3.4.13`, `lucide-react` `0.453.0`, `recharts` `2.13.0`, `@tanstack/react-query` `5.59.0`, `react-router-dom` `6.26.2`, `zustand` `5.0.0`, `react-hook-form` `7.53.0`, `zod` `3.23.8`. **All required libraries (including `recharts` and `lucide-react`) are already installed.**
- **Tailwind & CSS (`tailwind.config.js`, `src/index.css`):** Currently uses hardcoded `sky-*` / `slate-*` classes and `brand` (`#0ea5e9` / `#0284c7`) without `darkMode: 'class'` or CSS custom properties.
- **Layout & Navigation (`AppLayout.tsx`, `Header.tsx`, `Sidebar.tsx`):**
  - `Header.tsx` (`h-16` / `64px`) currently shows an `MVP v1.0` badge and duplicate center `<nav>` links.
  - `Sidebar.tsx` is fixed `w-64` (`256px`) on desktop (not collapsible), renders `Home Overview`, `Super Admin Portal`, `MVP Boundaries` notice, and `Acadlytic Foundation v1.0` footer.
- **Guards (`routes/index.tsx`):** `ProtectedRoute`, `RoleGuard`, and `CollegeApprovalGuard` (fail-closed: `APPROVED` + `ACTIVE` + `managementUnlocked === true`).

---

## 3. Reference Image Audit & Conflict Resolution

- Reference images provide the visual baseline (minimal enterprise SaaS, `248px`/`72px` sidebar, `64px` header, `12px` card radius, KPI + chart + table grid).
- **Superseded Elements:** Any AI Insights, Billing/Subscriptions, Student/Faculty portals, Branch/Attendance/Fee/Timetable controls, or active global search/notifications/help buttons in reference imagery are **excluded** or **hidden** until backed by approved APIs.

---

## 4. Approved Design System & Light/Dark Theme Architecture

### 4.1 Locked Semantic Color Palette
| Semantic Token | Light Theme | Dark Theme | CSS Variable |
| :--- | :--- | :--- | :--- |
| Primary | `#0866ED` | `#3B82F6` | `--color-primary` |
| Primary Hover | `#0755C9` | `#60A5FA` | `--color-primary-hover` |
| Application Background | `#F8FAFC` | `#0B1120` | `--color-bg-app` |
| Surface / Card | `#FFFFFF` | `#111827` | `--color-bg-surface` |
| Primary Text | `#0F172A` | `#F1F5F9` | `--color-text-primary` |
| Secondary Text | `#64748B` | `#94A3B8` | `--color-text-secondary` |
| Border | `#E2E8F0` | `#263244` | `--color-border` |
| Active Navigation | `#E0EDFF` | `#172D50` | `--color-nav-active` |
| Success | `#059669` | `#34D399` | `--color-success` |
| Warning | `#D97706` | `#FBBF24` | `--color-warning` |
| Error | `#DC2626` | `#F87171` | `--color-error` |
| Information | `#0284C7` | `#38BDF8` | `--color-info` |

### 4.2 Token, Tailwind & Theme Mode Architecture
- **Tailwind Integration:** Enable `darkMode: 'class'` in `tailwind.config.js` and map semantic colors to `var(--color-*)` in `theme.extend.colors`. Define `:root` (Light) and `.dark` (Dark) CSS custom properties in `src/index.css`.
- **Theme Modes (`light` | `dark` | `system`):** Managed via `useThemeStore` (Zustand) persisted in `localStorage` (`acadlytic-theme`). `system` listens to `window.matchMedia('(prefers-color-scheme: dark)')`.
- **Flicker Prevention:** Inline `<script>` in `index.html` `<head>` reads `acadlytic-theme` before first paint and applies `.dark` to `<html>` immediately.
- **Theme Switcher:** Compact segmented/dropdown control in `Header.tsx` (and Appearance section in Settings).
- **Recharts:** Use CSS variable-backed colors for axes, gridlines (`--color-border`), and custom theme-aware tooltips (`--color-bg-surface`, `--color-text-primary`).

---

## 5. Final Super Admin Navigation & Route Mapping (9 Primary Tabs)

| Group | Tab | Route | Availability |
| :--- | :--- | :--- | :--- |
| Overview | 1. Dashboard | `/admin/dashboard` | Live (`UI-02`) |
| College Mgmt | 2. Approval Queue | `/admin/colleges/reviews` | Live (Phase 03) |
| College Mgmt | 3. College Directory | `/admin/colleges` | Live (Phase 04) |
| Academic Mgmt | 4. Universities | `/admin/universities` | Unavailable / Coming Soon (Phase 05+) |
| Academic Mgmt | 5. Academic Catalog (Programs, Regulations, Subjects & Credits, Grading Systems) | `/admin/academic-catalog/*` | Unavailable / Coming Soon (Phase 05+) |
| Platform Mgmt | 6. Platform Analytics | `/admin/analytics` | Unavailable / Coming Soon |
| Platform Mgmt | 7. System Health | `/admin/system-health` (or `/health`) | Live (`/health` / `HealthCheckPage`) |
| Platform Mgmt | 8. Audit Logs | `/admin/audit-logs` | Unavailable / Coming Soon |
| Preferences | 9. Settings (`My Profile`, `Account Security`) | `/admin/profile`, `/settings/change-password` | Live (Phase 04 / Phase 02) |

---

## 6. Final College Admin Navigation & Route Mapping (12 Primary Tabs)

| Group | Tab | Route | Availability |
| :--- | :--- | :--- | :--- |
| Overview | 1. Dashboard | `/college/dashboard` | Live (`UI-03`) |
| Academic Mgmt | 2. Academic Structure (Programs, Regulations, Semesters, Subjects & Credits) | `/college/academic/*` | Unavailable (Phase 05) |
| Academic Mgmt | 3. Students (Student Directory, Enrollments) | `/college/students/*` | Unavailable (Phase 06) |
| Exam Mgmt | 4. Result Import | `/college/results/import` | Unavailable (Phase 07) |
| Exam Mgmt | 5. Result Validation | `/college/results/validation` | Unavailable (Phase 08) |
| Exam Mgmt | 6. Result Processing | `/college/results/processing` | Unavailable (Phase 09) |
| Exam Mgmt | 7. Academic Records | `/college/academic-records` | Unavailable (Phase 09+) |
| Exam Mgmt | 8. Backlog Management | `/college/backlogs` | Unavailable (Phase 10) |
| Intelligence | 9. Academic Passport | `/college/academic-passport` | Unavailable (Phase 11) |
| Intelligence | 10. Analytics | `/college/analytics` | Unavailable (Phase 12) |
| Administration | 11. College Profile | `/college/profile` | Live (Phase 04) |
| Administration | 12. Settings (`My Profile`, `Account Security`) | `/college/settings/profile` (Pending scope), `/settings/change-password` | `Account Security` Live; `My Profile` Pending Scope |

---

## 7. Dashboard Widget & Data Dependency Matrix

- **Super Admin (13 Widgets):**
  - *Live / Derivable from existing Phase 03/04 APIs (or minimal summary endpoint):* Total Colleges, Active Colleges, Pending Approvals, Suspended Colleges, College Status Distribution, Recent College Applications, Pending Actions, System Health (`/actuator/health`), Quick Actions.
  - *Unavailable until future APIs:* Platform Usage Trend, Registration Trend (if not aggregated), Recent Activity (if audit-log endpoint not exposed).
- **College Admin (13 Widgets):**
  - *Live (Phase 04 `GET /api/v1/college/profile`):* College Identity Banner (`name`, `code`, `hasLogo` fallback icon, `affiliatedUniversityName`, `status`).
  - *Unavailable until Phases 05–12:* Total Students, Active Programs, Overall Pass Rate, Open Backlogs, Semester Performance Trend, Backlog Distribution, Student Enrollment Trend, Recent Result Imports, Institution Summary, Academic Tasks, Recent Activity, and unimplemented Quick Actions. Missing data is **never** shown as `0`.

---

## 8. Existing Page & Component Reuse + Obsolete UI Migration

- **Preserve:** `CollegeReviewDetailPage`, `SuperAdminReviewQueuePage`, `CollegeDirectoryPage`, `SuperAdminCollegeDetailPage`, `SuperAdminProfilePage`, `CollegeProfilePage`, `OnboardingStatusPage`, `ChangePasswordPage`, `HealthCheckPage`, `ApprovedDossierModal`.
- **Remove/Replace:** `Home Overview` link, duplicate `Super Admin Portal` link, `MVP v1.0` badge, `MVP Boundaries` card, `Acadlytic Foundation v1.0` footer, duplicate header nav, `MySQL 8` footer badge, and oversized post-approval hero banner on `CollegeAdminDashboardPage` (relocate onboarding milestone/dossier access to a compact card/link).

---

## 9. Implementation Modules (`UI-01` to `UI-04`)

1. **`UI-01` — Shared SaaS Dashboard Foundation:** CSS custom properties, `tailwind.config.js` (`darkMode: 'class'`), `index.html` flicker-prevention script, `useThemeStore`, theme switcher, collapsible `Sidebar` (`248px`/`72px`), `Header` (`64px`) with account dropdown, reusable `KpiCard`, `ChartContainer`, `UnavailableState`.
2. **`UI-02` — Super Admin Dashboard:** 9-tab sidebar, `SuperAdminDashboardPage` 13-widget grid with live Phase 03/04 data + unavailable states, Light/Dark compatibility.
3. **`UI-03` — College Admin Dashboard:** 12-tab sidebar, `CollegeAdminDashboardPage` with `CollegeIdentityBanner` (`GET /api/v1/college/profile`) + progressive unavailable states, restricted `/onboarding-status` preserved.
4. **`UI-04` — Integration & Consolidated Verification:** Route guards, theme persistence/system-mode tests, responsive/accessibility checks, focused Vitest + `tsc -b` + `npm run build`.

---

## 10. Decisions Requiring Project Owner Approval & Master Context Notes

1. **Super Admin Dashboard Aggregation:** Confirm whether `UI-02` should derive KPIs from existing paginated endpoints or add a lightweight `GET /api/v1/super-admin/dashboard/summary` endpoint.
2. **College Admin `My Profile`:** No `COLLEGE_ADMIN` personal profile API exists (only `GET/PUT /api/v1/college/profile` for college operational profile); confirm whether `My Profile` under College Admin Settings remains `Coming Soon` in this milestone.
3. **Master Context Reconciliation:** `ACADLYTIC_MASTER_CONTEXT.md` was **not** modified. Once approved, record `UI-01`–`UI-04` as a UI Foundation milestone between Phase 04 and Phase 05.

**Final Status:** `PLANNING_COMPLETE — PENDING PROJECT OWNER REVIEW & APPROVAL`
