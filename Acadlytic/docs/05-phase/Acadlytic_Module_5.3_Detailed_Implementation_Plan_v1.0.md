# Acadlytic — Module 5.3 Detailed Implementation Plan v1.0

**Document ID:** `Acadlytic_Module_5.3_Detailed_Implementation_Plan_v1.0.md`  
**Date:** `2026-12-05`  
**Phase / Module:** Phase 05 — Module 5.3: Academic Structure Frontend Management UI  
**Implementation Status:** `NOT_STARTED`  
**Primary UI Design Status:** `APPROVED` (P01–P04)  
**Shared Database V13 Cutover:** `NOT_AUTHORIZED` (`127.0.0.1:3306/acadlytic` remains at `V12`)  
**Classification:** Consolidated frontend implementation planning only (no source code, tests, or migrations modified/executed)  

---

## 1. Executive Summary

This plan defines the implementation-ready frontend architecture for **Module 5.3 — Academic Structure Frontend Management UI**, delivering the four approved pages (**P01** Courses Management, **P02** Course Details & Curriculum Versions, **P03** Curriculum Builder, **P04** Subjects & Labs Catalog), supporting dialogs, TypeScript/TanStack Query integration, sidebar navigation updates, and real `Active Courses` dashboard integration on top of the approved Module 5.2 REST APIs (`/api/v1/academic/**`).

---

## 2. Approved Baseline & Visual Reference Compliance

- **Baselines:** [ACADLYTIC_MASTER_CONTEXT.md](file:///C:/React/Acadlytic/docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), [Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Phase_05_Final_Module_Breakdown_and_Dependency_Plan_v1.1.md) (`BD-05-01`–`BD-05-08`, `IG-05-01`–`IG-05-08`), [Acadlytic_Module_5.2_Implementation_Report_v1.0.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.2_Implementation_Report_v1.0.md), and [Acadlytic_Module_5.2_Final_Verification_Report_v1.1.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.2_Final_Verification_Report_v1.1.md).
- **Visual Compliance:** Preserves P01–P04 layout hierarchy, density, typography, spacing, and Acadlytic semantic design tokens inside the existing `AppLayout` shell (`PageContainer`, `Card`, `Table`, `Modal`, `Alert`, `Button`, `Input`, `Select`, `StatusBadge`, `EmptyState`, `ErrorState`, `LoadingSpinner`). Unsupported visual elements from illustrative mockups are explicitly omitted (`§17`).

---

## 3. Four-Page Route Architecture

All four routes sit under `ProtectedRoute` -> `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` -> `CollegeApprovalGuard` -> `AppLayout` in `frontend/src/routes/index.tsx`:

| Page | Route | Primary Purpose |
|---|---|---|
| **P01** | `/college/academic/courses` | Courses Management (summary, search/filter, paginated table) |
| **P02** | `/college/academic/courses/:courseId` | Course Details, Lifecycle Actions & Curriculum Versions |
| **P03** | `/college/academic/courses/:courseId/curricula/:curriculumId` | 3-Panel Curriculum Builder (Semesters, Assignments, Electives, Publish) |
| **P04** | `/college/academic/subjects` | Shared Subjects & Labs Catalog |

---

## 4. Page-by-Page Component & Interaction Inventory

### 4.1 P01 — Courses Management (`/college/academic/courses`)
- **Header:** Breadcrumbs (`Academic Management > Courses`), title, subtitle, `+ Add Course` primary button.
- **Summary Strip:** Real counts from `/api/v1/academic/summary`: `Active Courses` (`activeCoursesCount`), `Published Curricula` (`publishedCurriculaCount`), `Draft Curricula` (`draftCurriculaCount`).
- **Filters:** Search input (code/name), `Degree Level` (`UG`, `PG`, `DIPLOMA`, `CERTIFICATE`), `Status` (`ACTIVE`, `INACTIVE`), `Clear Filters`. *(Omits unsupported `Sort By`.)*
- **Approved Table Columns:** `Course` (name + code), `Degree Level`, `Duration` (`N Semesters` + derived years only when `N % 2 === 0`), `Status`, `Actions` (`Manage` button -> `/college/academic/courses/:courseId`). *(No `Curriculum Versions`, `Last Updated`, or 3-dot overflow.)*

### 4.2 P02 — Course Details & Curriculum Versions (`/college/academic/courses/:courseId`)
- **Header & Course Card:** `Back to Courses`, Course name/code/degree/status badges, `Duration` (`N Semesters` + optional years), `Affiliated University` (from `useOwnCollegeProfile()`), `Edit Course`, `Activate`/`Deactivate`, `Delete Course` (enabled only when `curricula.length === 0`), `+ Create Curriculum Version` (disabled when `Course.status === 'INACTIVE'`).
- **Curriculum Versions Table:** `Version` (`versionLabel` + `vN`), `Lifecycle Status` (`DRAFT`/`PUBLISHED`/`ARCHIVED`), `Published / Updated` timestamps, `Semesters` (`durationSemesters`), `Actions`:
  - `DRAFT`: `Open Builder`, `Edit Metadata`, `Clone` (when Course `ACTIVE`), `Delete` (when no clone dependents).
  - `PUBLISHED`: `Open Read-Only`, `Clone` (when Course `ACTIVE`), `Archive`.
  - `ARCHIVED`: `Open Read-Only`, `Clone` (when Course `ACTIVE`).
- **Side Summary & Guidance:** `Course Summary` derived from `curricula[]` (`Total`, `Published`, `Draft`, `Archived`) and `Lifecycle Guidance` card.

### 4.3 P03 — Curriculum Builder (`/college/academic/courses/:courseId/curricula/:curriculumId`)
- **Route Integrity Check:** Verifies `curriculum.courseId === Number(courseId)`; renders `ErrorState` on mismatch.
- **Header:** Breadcrumbs, `versionLabel` (`vN`), historical `snapshotCourseCode` / `snapshotCourseName` / `snapshotDegreeType`, `status`, `durationSemesters`, `Edit Draft` (metadata/duration), `Refresh Snapshots`, `Clone Curriculum` (when Course `ACTIVE`), `Publish Curriculum` (when `DRAFT` & Course `ACTIVE`), `Archive` (when `PUBLISHED`), `Delete Draft` (when `DRAFT`). *(No misleading `Save Draft` button.)*
- **Left Panel (Semesters):** Lists `1..durationSemesters` showing configured vs. missing semesters, `Add Semester`, `Edit`, `Delete` (when empty), preserving selected semester across mutations.
- **Center Panel (Semester Workspace):**
  - Per-semester credit cards: `Required Credits` (`totalRequiredCredits`), `Available Elective Credits`, `Required Elective Credits` (`requiredElectiveCredits`), `Core Credits`.
  - `+ Add Subject`, `+ Add Lab`, `+ Add Elective Group` (disabled in `PUBLISHED`/`ARCHIVED`).
  - Core / Non-Credit Assignments table + expandable Elective Group sections showing `Subject` (`snapshotSubjectName`), `Paper Code` (`effectiveCode`), `Type` (`unitType`), `Requirement` (`CORE`/`ELECTIVE`/`NON_CREDIT`), `Credits`, `Marks` (`passingMarks / maxMarks` or `—`), `Elective Group`, and `Edit`/`Remove` actions. *(No student selection radios/checkboxes; no fabricated `Snapshot Status` column.)*
- **Right Panel:** Client-side `Publication Checklist` (contiguous semesters `1..N`, `>= 1` assignment/semester, elective group bounds & credit achievability—never blocking on missing marks or unapproved credit caps) + `Curriculum Summary` + actionable server publication errors + `Lifecycle Rules`.

### 4.4 P04 — Subjects & Labs Catalog (`/college/academic/subjects`)
- **Header & Summary:** `+ Add Subject` (initializes `defaultUnitType = 'THEORY'`) and `+ Add Lab` (initializes `defaultUnitType = 'LAB'`); summary showing `Active Catalog Items` (`activeSubjectsCount`).
- **Filters:** Search (code/name), `Academic Unit Type`, `Status`, `Reset`. *(No `Requirement` filter or unsupported `Sort By`.)*
- **Approved Table Columns:** `Subject / Lab` (name), `Code`, `Academic Unit Type`, `Status`, `Actions` (`Edit`, `Activate`/`Deactivate`, `Delete`). *(Omits `Usage in Curricula`, `Default Requirement`, `Last Updated`.)*

---

## 5. Supporting Forms & Dialogs

Using `Modal` + React Hook Form + Zod (`zodResolver`), preventing double-submission (`isPending`), preserving dirty-form values on `409` conflict, and clearing/resetting on cancel:
1. `CourseFormModal` (Add/Edit Course; locks `code` input when `curricula.length > 0`).
2. `CurriculumFormModal` (Create `DRAFT` / Edit `DRAFT` `versionLabel` & `durationSemesters`).
3. `CloneCurriculumModal` (`versionLabel` input).
4. `SemesterFormModal` (Add/Edit Semester within `1..durationSemesters`).
5. `SubjectCatalogFormModal` (shared Add/Edit Subject or Lab; locks `code` if backend returns `SUBJECT_IN_USE`).
6. `CurriculumSubjectAssignmentModal` (shared **Add Subject** / **Add Lab** / **Edit Assignment**; filters active catalog subjects on create, locks `subjectId` on edit, pre-populates editable credit defaults: UG Theory `4`, UG Lab `2`, PG Theory `4`, PG Lab `4` or `1.5`, enforces `NON_CREDIT => 0` & `passingMarks <= maxMarks`, requires `electiveGroupId` iff `ELECTIVE`).
7. `ElectiveGroupFormModal` (code, name, `minSelectCount`, `maxSelectCount`, `requiredCredits`).
8. `AcademicConfirmModal` (reusable confirmation for Course/Subject status & delete, Draft delete, Refresh Snapshots, Publish with error list, Archive, and `409` Stale Version prompt).

---

## 6. Actual Backend API & DTO Mapping

Uses existing Axios `api` (`frontend/src/services/api.ts`) with automatic CSRF/session cookies:
- `GET /api/v1/academic/summary` -> `AcademicSummaryResponse`
- `GET/POST /api/v1/academic/courses`, `GET/PUT/DELETE /api/v1/academic/courses/{id}`, `PATCH /api/v1/academic/courses/{id}/status`
- `POST /api/v1/academic/courses/{id}/curricula`, `GET/PUT/DELETE /api/v1/academic/curricula/{id}`
- `POST /api/v1/academic/curricula/{id}/clone`, `/refresh-snapshots`, `/publish`, `/archive`
- `POST/PUT/DELETE /api/v1/academic/curricula/{id}/semesters[/{semId}]`
- `POST/PUT/DELETE /api/v1/academic/semesters/{semId}/elective-groups[/{groupId}]`
- `POST/PUT/DELETE /api/v1/academic/semesters/{semId}/subjects[/{assignmentId}]`
- `GET/POST /api/v1/academic/subjects`, `GET/PUT/PATCH/DELETE /api/v1/academic/subjects/{id}[/status]`

*(Note: `DELETE` requests pass `expectedVersion` / `expectedCurriculumVersion` via `params`.)*

---

## 7. TypeScript Data Contracts

Create `frontend/src/types/academic.ts` mirroring every Java `record` and enum in `com.acadlytic.modules.academic.dto` / `entity` (`CourseDegreeType`, `AcademicRecordStatus`, `CurriculumStatus`, `AcademicUnitType`, `CurriculumRequirementType`, `BigDecimal` fields typed as `number`, nullable `string | null` for `assignmentCode` and `number | null` for `electiveGroupId`/`maxMarks`/`passingMarks`, `CurriculumMutationResponse<T>`, `CurriculumDetailResponse`, `PageResponse<T>`).

---

## 8. Query & Mutation Architecture

Tenant-scoped `queryKeys.academic(collegeId)` in `frontend/src/services/queryKeys.ts`:
- `summary(collegeId)`, `courses(collegeId, params)`, `courseDetail(collegeId, courseId)`, `curriculumDetail(collegeId, curriculumId)`, `subjects(collegeId, params)`.
- **Cache Synchronization:** Before applying authoritative mutation results via `queryClient.setQueryData`, call `await queryClient.cancelQueries({ queryKey: ... })` so in-flight background refetches cannot overwrite newer versions, then invalidate summary/list queries.

---

## 9. Aggregate Version & Conflict Handling

- Never speculatively increment `version` or `curriculumVersion`.
- Send exact `expectedVersion` / `expectedCurriculumVersion` from the latest loaded query/mutation state; disable concurrent structural mutations while a curriculum mutation is `isPending`.
- On `ApiError` with `status === 409`: show actionable `Alert`, trigger refetch of the authoritative Course/Curriculum/Subject state, keep modal inputs open where safe, and require explicit user retry.

---

## 10. Role & Route Security

- `COLLEGE_OWNER` and `COLLEGE_ADMIN` share `/college/academic/**` behind `ProtectedRoute`, `RoleGuard`, and `CollegeApprovalGuard`.
- `SUPER_ADMIN` and unapproved/suspended/inactive colleges are excluded (`CollegeApprovalGuard` + backend `403`).

---

## 11. Dashboard & Sidebar Integration

- **`frontend/src/config/navigation.ts`:** Enable `ca-academic-structure` (`available: true`), rename `ca-programs` -> `ca-courses` (`label: 'Courses'`, `to: '/college/academic/courses'`, `available: true`), keep `ca-regulations` (`available: false`, `Soon`), remove standalone `ca-semesters` entry (managed inside Curriculum Builder), and update `ca-subjects` (`label: 'Subjects & Labs'`, `to: '/college/academic/subjects'`, `available: true`).
- **`frontend/src/pages/dashboard/CollegeAdminDashboardPage.tsx`:** Replace `Active Programs` KPI with `Active Courses` bound to `useAcademicSummary()` (`activeCoursesCount`, showing loading/error/real count), and replace `Manage Programs` quick action with `Manage Courses` linking to `/college/academic/courses`.

---

## 12. Responsive & Theme Strategy

Uses semantic tokens (`bg-surface`, `bg-subtle`, `text-content-primary`, `text-content-secondary`, `border-line`, `StatusBadge`) supporting Light/Dark/System themes, responsive table horizontal scroll wrappers, and stacked-to-3-column Curriculum Builder layout (`grid-cols-1 xl:grid-cols-12`).

---

## 13. Exact Proposed File Inventory

- **Types & Schemas:** `frontend/src/types/academic.ts`, `frontend/src/schemas/academicSchemas.ts`
- **Services & Hooks:** `frontend/src/services/academicService.ts`, `frontend/src/hooks/useAcademic.ts`, updates to `frontend/src/services/queryKeys.ts`
- **Components (`frontend/src/components/academic/`):** `CourseFormModal.tsx`, `CurriculumFormModal.tsx`, `CloneCurriculumModal.tsx`, `SemesterFormModal.tsx`, `SubjectCatalogFormModal.tsx`, `CurriculumSubjectAssignmentModal.tsx`, `ElectiveGroupFormModal.tsx`, `AcademicConfirmModal.tsx`, `CurriculumReadinessPanel.tsx`
- **Pages (`frontend/src/pages/academic/`):** `CoursesManagementPage.tsx` (P01), `CourseDetailPage.tsx` (P02), `CurriculumBuilderPage.tsx` (P03), `SubjectsCatalogPage.tsx` (P04)
- **Routing, Nav & Dashboard:** `frontend/src/routes/index.tsx`, `frontend/src/config/navigation.ts`, `frontend/src/pages/dashboard/CollegeAdminDashboardPage.tsx`
- **Focused Tests (`frontend/src/test/`):** `academic-management.test.tsx`, `curriculum-builder.test.tsx`

---

## 14. Dependency-Ordered Implementation Sequence

1. Add `types/academic.ts`, `schemas/academicSchemas.ts`, `services/academicService.ts`, `queryKeys.ts` updates, and `hooks/useAcademic.ts`.
2. Build shared modals and `CurriculumReadinessPanel`.
3. Build P04 (`SubjectsCatalogPage`), P01 (`CoursesManagementPage`), P02 (`CourseDetailPage`), and P03 (`CurriculumBuilderPage`).
4. Wire `routes/index.tsx`, `navigation.ts`, and `CollegeAdminDashboardPage.tsx`.
5. Write and run focused Vitest tests + `tsc -b` + `npm run build`.

---

## 15. Minimal Focused Verification Plan

**Focused Commands (for future Module 5.3 execution; not run now):**
- `npm --prefix frontend run test -- src/test/academic-management.test.tsx src/test/curriculum-builder.test.tsx`
- `npm --prefix frontend exec tsc -- -b`
- `npm --prefix frontend run build`

Covers route guards (`COLLEGE_OWNER`/`COLLEGE_ADMIN` vs `SUPER_ADMIN`/unapproved), P01/P04 filters & CRUD, P02 lifecycle actions, P03 semester/assignment/lab defaults/elective/publish/`409` conflict/read-only flows, and dashboard/sidebar integration. Comprehensive regression and 59 legacy frontend tests remain deferred to Phase 13; Module 5.4 retains deferred backend integration observations (`CollegeManagementService` suspension race, mid-deletion rollback, global lock regression).

---

## 16. Visual & Functional Acceptance Criteria

P01–P04 match approved layouts using real API data, support Light/Dark/System themes & responsive viewports, enforce `409` conflict recovery and `PUBLISHED`/`ARCHIVED` read-only locks, pass all focused Vitest tests, and build cleanly (`tsc -b` & `npm run build`).

---

## 17. Unsupported Reference-Image Elements & API Limitations

- **P01:** Omitted `Sort By` dropdown (API sorts by `code ASC, id ASC`); replaced `Total Courses` KPI with `Draft Curricula` (`GET /summary` provides `activeCoursesCount`, `draftCurriculaCount`, `publishedCurriculaCount`, `activeSubjectsCount`).
- **P02:** Omitted `Required Credits` column in Curriculum Versions table and `Recent Activity` card (not provided by `CourseDetailResponse`).
- **P03:** Replaced `Save Draft` with immediate persistence + `Edit Draft`; omitted student elective selection radios/checkboxes and `Snapshot Status` column.
- **P04:** Omitted `Usage in Curricula` column and unsupported catalog KPI breakdowns (`Active Labs`, `Used in Curricula`).

---

## 18. Genuine Blockers or Deviations

- **Planning / Implementation Blockers:** **None.**
- **Future Live Browser Verification Dependency:** Live E2E browser testing in Module 5.4 will require an authorized `V13` database environment (since the shared local database remains at `V12` until owner-authorized cutover).

MODULE 5.3 DETAILED IMPLEMENTATION PLAN v1.0 — READY FOR IMPLEMENTATION APPROVAL
