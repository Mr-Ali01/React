# Acadlytic — Module 5.6A Targeted Correction & Final Verification Report v1.1

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-07  
**Module:** 5.6A — Super Admin Academic Management Frontend  
**Baseline:** `Acadlytic_Module_5.6A_Super_Admin_Academic_Management_Implementation_Report_v1.0.md`  
**Backend / Database Changes:** NONE (Backend modifications were `NOT_AUTHORIZED` in this round).

---

## 1. Executive Summary

| Finding | Classification | Outcome | Notes |
| --- | --- | --- | --- |
| **CF-A01** — Affiliation Reconciliation Persistence | **BLOCKED (Backend Read Contract Gap)** | Frontend hardened; refresh readback **BLOCKED** | `SuperAdminCollegeDetailResponse` & `SuperAdminCollegeSummaryResponse` lack `universityId` and `affiliationReconciledAt`. Frontend no longer treats transient state or `affiliatedUniversityName` as persisted structured state. |
| **CF-A02** — Academic Deviation Authorization Context | **BLOCKED (Backend Read Contract Gap)** | Selector-driven workflow **BLOCKED** | `SuperAdminCentralCatalogController` exposes `GET/POST .../deviations` but provides no Super Admin read endpoints for a college's adopted courses, DRAFT curricula, or `curriculumSubjectId` assignments. |
| **CF-A03** — Central Course Detail Lookup | **RESOLVED** | **PASS** | Replaced `size: 500` (silently capped at `100` by `CentralAcademicCatalogService`) with multi-page `useCentralCourseById` lookup and explicit error/not-found/invalid-ID handling. |
| **CF-A04** — Auth & Mutation Recovery | **RESOLVED** | **PASS** | Added `authGeneration` stale-response rejection across `useCentralAcademic.ts`, wired `resetAll()` into `App.tsx` session purge, and added 409 conflict recovery banner with `Reload Latest Version` in `CentralCurriculumBuilderPage.tsx`. |

---

## 2. Finding-by-Finding Details

### 2.1 CF-A01 — Affiliation Reconciliation Persistence (`BLOCKED`)

- **Backend Inspection:**
  - `backend/src/main/java/com/acadlytic/modules/colleges/dto/SuperAdminCollegeDetailResponse.java` exposes `affiliatedUniversityName` (legacy registration text), but omits `universityId`, `affiliationReconciledAt`, `affiliationReconciledBy`, and `hasAdoptedCentralCourses`.
  - `backend/src/main/java/com/acadlytic/modules/colleges/dto/SuperAdminCollegeSummaryResponse.java` also omits `universityId` and `affiliationReconciledAt`.
- **Frontend Correction (`frontend/src/components/central-academic/CollegeUniversityReconciliationCard.tsx`):**
  - Relabeled `affiliatedUniversityName` explicitly as **Legacy Registration Affiliation Text (Non-Authoritative)**.
  - Updated the **Persisted Structured University Link** display so that when no in-session reconciliation result is present (on initial load or after page refresh), it explicitly states that persisted readback is unavailable until `SuperAdminCollegeDetailResponse` exposes `universityId` / `affiliationReconciledAt` (without using `localStorage` or invented APIs).
- **Minimal Required Backend Contract to Unblock:**
  - Extend `SuperAdminCollegeDetailResponse` with `Long universityId`, `String universityCode`, `String universityName`, `Instant affiliationReconciledAt`, `Long affiliationReconciledBy`, and `boolean affiliationLockedByAdoptedCourses` (or `hasAdoptedCentralCourses`).

### 2.2 CF-A02 — Academic Deviation Authorization Context (`BLOCKED`)

- **Backend Inspection:**
  - `SuperAdminCentralCatalogController.java` exposes only:
    - `GET /api/v1/super-admin/central-catalog/courses`
    - `GET /api/v1/super-admin/central-catalog/courses/{centralCourseId}/curricula`
    - `GET /api/v1/super-admin/central-catalog/curricula/{curriculumId}`
    - `GET /api/v1/super-admin/colleges/{collegeId}/curricula/{curriculumId}/deviations`
    - `POST /api/v1/super-admin/colleges/{collegeId}/curricula/{curriculumId}/deviations`
  - No Super Admin endpoint exists to list a college's adopted courses, a college's DRAFT curricula, or a college curriculum's official subject assignments (`curriculumSubjectId`, official values, and local values), and `/api/v1/academic/**` requires `COLLEGE_OWNER` / `COLLEGE_ADMIN`.
- **Outcome:**
  - Selector-driven deviation context discovery (without manual numeric `curriculumId` and `curriculumSubjectId` entry) remains **BLOCKED** pending backend read endpoints.
- **Minimal Required Backend Contract to Unblock:**
  - `GET /api/v1/super-admin/colleges/{collegeId}/curricula?status=DRAFT` (or college adopted-course & draft-curriculum summary list returning `curriculumId`, `courseCode`, `courseName`, `versionLabel`, `status`, `version`).
  - `GET /api/v1/super-admin/colleges/{collegeId}/curricula/{curriculumId}/subjects` (returning `curriculumSubjectId`, `assignmentCode`, `subjectName`, `requirementType`, `unitType`, `officialCredits`, `credits`, `officialMaxMarks`, `maxMarks`, `officialPassingMarks`, `passingMarks`, `isMandatoryOfficial`, `isMandatory`).

### 2.3 CF-A03 — Central Course Detail Lookup (`RESOLVED`)

- **Root Cause Found:**
  - `CentralAcademicCatalogService.listCentralCourses` clamps page size via `Math.min(100, Math.max(1, size))`. Calling `useCentralCourses({ page: 0, size: 500 })` in `CentralCourseDetailPage.tsx` silently returned at most 100 courses, causing courses beyond index 99 to fail lookup.
- **Correction:**
  - Added `useCentralCourseById(courseId, enabled)` in `frontend/src/hooks/useCentralAcademic.ts` which queries `page: 0, size: 100` and, if not found and `totalPages > 1`, paginates sequentially across remaining pages while guarding `authGeneration`.
  - Updated `frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx` to use `useCentralCourseById` and render `ErrorState` with `onRetry` when `courseIsError` occurs (instead of misreporting a fetch error as "Central Course Not Found").

### 2.4 CF-A04 — Auth & Mutation Recovery (`RESOLVED`)

- **Corrections:**
  - `frontend/src/hooks/useCentralAcademic.ts`:
    - Added `isSameSuperAdminAuthContext`, `runGuardedSuperAdminQuery`, and `runGuardedSuperAdminMutation` so in-flight responses from a previous `authGeneration` or non-`SUPER_ADMIN` session throw `AUTH_CONTEXT_CHANGED` and never write into React Query cache or run post-mutation invalidations.
    - Extended `useCentralCurriculumLockStore` with `staleRefreshFailedCurricula`, `markRefreshFailed`, `clearRefreshFailed`, `useCentralCurriculumRefreshFailed`, and unified `resetAll()`.
    - Added `isStaleCentralVersionConflict` helper for `409` `STALE_ACADEMIC_VERSION` / `STALE_CURRICULUM_VERSION`.
  - `frontend/src/App.tsx`:
    - Updated `registerSessionPurgeHandler` to call `useCentralCurriculumLockStore.getState().resetAll()` and `useAcademicMutationLockStore.getState().resetAll()` alongside `queryClient.clear()`.
  - `frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`:
    - Added 409 version-conflict detection (`staleConflictDetected`) and a recovery banner with a **Reload Latest Version** button calling `refetch()`.

---

## 3. Modified Files

- `frontend/src/components/central-academic/CollegeUniversityReconciliationCard.tsx`
- `frontend/src/hooks/useCentralAcademic.ts`
- `frontend/src/App.tsx`
- `frontend/src/pages/admin/academic/CentralCourseDetailPage.tsx`
- `frontend/src/pages/admin/academic/CentralCurriculumBuilderPage.tsx`
- `frontend/src/test/central-academic-group-a.test.tsx`

---

## 4. Verification Results

Executed from `C:\React\Acadlytic`:

```text
cmd /c "cd frontend && npx vitest run src/test/central-academic-group-a.test.tsx && npx tsc -b"
```

- **Vitest (`src/test/central-academic-group-a.test.tsx`):** **9/9 PASS** (duration 7.99s)
  - Original 6 Group A tests (`A1/A2`, `A3/A6`, `A4/A5`, `A7`, `A8`, `Security & Navigation`): **6/6 PASS**
  - New `CF-A01`, `CF-A03`, `CF-A04` targeted regression tests: **3/3 PASS**
- **TypeScript (`npx tsc -b`):** **0 errors** (command exited with code `0`).
