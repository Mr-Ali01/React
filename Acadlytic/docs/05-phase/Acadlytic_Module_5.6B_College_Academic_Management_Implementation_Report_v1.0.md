# Acadlytic — Module 5.6B College Academic Management Implementation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-07  
**Module:** 5.6B — Group B College Owner/Admin Academic Management UI Refinement  
**Status:** `PARTIAL — CORE ADOPTION & PREREQUISITE WORKFLOWS COMPLETE; PRE-ADOPTION TREE PREVIEW & OFFICIAL-VALUE READBACK BLOCKED BY MISSING COLLEGE READ CONTRACTS`

---

## 1. Executive Summary

Group B refines the existing College Owner/Admin academic portal to integrate Module 5.5 central catalog discovery, course adoption, additional template adoption, and Course-first prerequisite enforcement while preserving the existing College application shell, themes, route guards, and legacy course compatibility.

All supported College-authorized endpoints (`GET /api/v1/academic/central-catalog/courses`, `POST /api/v1/academic/courses/adopt`, `POST /api/v1/academic/courses/{courseId}/adopt-template`) and `authGeneration` / `AcademicRefreshError` recovery safeguards are integrated and verified (26/26 cumulative Vitest tests PASS, `tsc -b` 0 errors). Honest `PARTIAL` statuses are recorded for B1, B3, B4, B5, and B6 where existing College read DTOs do not yet expose central-origin/official-value fields or a College-authorized pre-adoption curriculum tree preview endpoint (backend changes were `NOT_AUTHORIZED` in this task).

---

## 2. B1–B7 Completion Matrix

| Workflow | Implemented Page / Component | Supporting API | Status | Material Deviations / Backend Contract Gaps |
| --- | --- | --- | --- | --- |
| **B1** — Revised Courses Management | `CoursesManagementPage.tsx` | `GET /api/v1/academic/courses`, `GET /api/v1/academic/summary` | **PARTIAL** | Retired `POST /api/v1/academic/courses` removed from UI (`AdoptCourseModal` used instead). `CourseSummaryResponse` lacks `centralCourseId` / `universityName`, so Adopted vs. Legacy distinction cannot be shown per row without guessing. |
| **B2** — Searchable Add Course Selector | `AdoptCourseModal.tsx` | `GET /api/v1/academic/central-catalog/courses` | **COMPLETE** | Supports search, `degreeType`, `courseFamily`, read-only affiliated university context, and `Ready to Adopt` / `Curriculum Pending` / `Already Added` states. |
| **B3** — Curriculum Preview & Adoption | `AdoptCourseModal.tsx` | `POST /api/v1/academic/courses/adopt` | **PARTIAL** | Explicit template selection, adoption summary, confirmation, duplicate-submit prevention, and `AcademicRefreshError` recovery implemented. Pre-adoption semester/subject tree preview is **BLOCKED** (no College-authorized `GET /api/v1/academic/central-catalog/curricula/{id}` endpoint). |
| **B4** — Adopted Course Details & Template Versions | `CourseDetailPage.tsx`, `AdoptTemplateModal.tsx` | `GET /api/v1/academic/courses/{courseId}`, `POST /api/v1/academic/courses/{courseId}/adopt-template` | **PARTIAL** | Additional template adoption (`Adopt New Template`) and blank-curriculum suppression for matched adopted courses implemented; `CourseDetailResponse` / `CurriculumSummaryResponse` lack `centralCourseId` / `sourceCentralCurriculumId` for authoritative classification when unreconciled. |
| **B5** — Curriculum Builder Refinement | `CurriculumBuilderPage.tsx` | `GET/PUT/POST /api/v1/academic/curricula/**` | **PARTIAL** | Official-value & deviation governance banner and server error mappings (`OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `UNSUPPORTED_OFFICIAL_DEVIATION`) added. Per-row official badges, official-vs-local comparison, and active deviation display are **BLOCKED** (`CurriculumDetailResponse` / `CurriculumSubjectResponse` omit `sourceCentralCsId`, `official*`, `isMandatoryOfficial`, and active deviation state). |
| **B6** — Subjects & Labs Catalog | `SubjectsCatalogPage.tsx` | `GET/POST/PUT/PATCH/DELETE /api/v1/academic/subjects` | **PARTIAL** | Course-first gating and credit/alias governance notice added; `SubjectResponse` omits `centralSubjectId` and `officialCode`. |
| **B7** — Empty States & Restrictions | `AdoptCourseModal.tsx`, `SubjectsCatalogPage.tsx` | `GET /api/v1/academic/central-catalog/courses` | **COMPLETE** | Handles `COLLEGE_UNIVERSITY_NOT_RECONCILED` / `AFFILIATION_RECONCILIATION_REQUIRED` (no fake reconciliation button), empty central catalog, and Course-first Subject/Lab creation gating while preserving historical records. |

---

## 3. Existing College UI Preservation Summary

- Preserved the existing College portal shell, Acadlytic logo/header/sidebar, Light/Dark/System themes, College Profile, My Profile, Admin Management, route guards (`RoleGuard`, `CollegeApprovalGuard`), and all reusable UI components (`Card`, `Modal`, `Select`, `Input`, `Button`, `Alert`, `StatusBadge`, `EmptyState`, `ErrorState`, `KpiCard`).
- Refined existing pages in place without creating duplicate portal pages.

---

## 4. Existing Components Reused, Extended, or Replaced

- **Reused:** `PageContainer`, `Card`, `Modal`, `Select`, `Input`, `Button`, `Alert`, `StatusBadge`, `EmptyState`, `ErrorState`, `KpiCard`, `CurriculumReadinessPanel`, `AcademicConfirmModal`, `CloneCurriculumModal`, `CourseFormModal` (legacy edit only), `CurriculumFormModal`, `SemesterFormModal`, `ElectiveGroupFormModal`, `CurriculumSubjectAssignmentModal`, `PublishCurriculumReviewModal`, `SubjectCatalogFormModal`.
- **Extended:** `CoursesManagementPage.tsx`, `CourseDetailPage.tsx`, `CurriculumBuilderPage.tsx`, `SubjectsCatalogPage.tsx`, `academic.ts`, `queryKeys.ts`, `academicService.ts`, `useAcademic.ts`.
- **Replaced (for new Course creation):** Free-text `CourseFormModal` creation on `CoursesManagementPage.tsx` replaced by `AdoptCourseModal.tsx` (`POST /api/v1/academic/courses/adopt`).
- **Created:** `AdoptCourseModal.tsx`, `AdoptTemplateModal.tsx`, `central-academic-group-b.test.tsx`.

---

## 5. Exact Created and Modified Files

### Created
- `frontend/src/components/academic/AdoptCourseModal.tsx`
- `frontend/src/components/academic/AdoptTemplateModal.tsx`
- `frontend/src/test/central-academic-group-b.test.tsx`
- `docs/05-phase/Acadlytic_Module_5.6B_College_Academic_Management_Implementation_Report_v1.0.md`

### Modified
- `frontend/src/types/academic.ts`
- `frontend/src/services/queryKeys.ts`
- `frontend/src/services/academicService.ts`
- `frontend/src/hooks/useAcademic.ts`
- `frontend/src/pages/academic/CoursesManagementPage.tsx`
- `frontend/src/pages/academic/CourseDetailPage.tsx`
- `frontend/src/pages/academic/CurriculumBuilderPage.tsx`
- `frontend/src/pages/academic/SubjectsCatalogPage.tsx`
- `frontend/src/test/academic-management.test.tsx` *(aligned 2 `authGeneration` tests from retired `createCourse` modal to `AdoptCourseModal`)*

---

## 6. API and Route Integration Mapping

- `GET /api/v1/academic/central-catalog/courses?search=&degreeType=&courseFamily=` → `academicService.listCentralCatalogCourses` → `useCentralCatalogCourses` → `AdoptCourseModal`, `CourseDetailPage`, `AdoptTemplateModal`, `SubjectsCatalogPage`.
- `POST /api/v1/academic/courses/adopt` → `academicService.adoptCourse` → `useAdoptionMutations().adoptCourse` → `AdoptCourseModal`.
- `POST /api/v1/academic/courses/{courseId}/adopt-template` → `academicService.adoptTemplate` → `useAdoptionMutations().adoptTemplate` → `AdoptTemplateModal`.
- Existing routes preserved: `/college/academic/courses`, `/college/academic/courses/:courseId`, `/college/academic/courses/:courseId/curricula/:curriculumId`, `/college/academic/subjects`.

---

## 7. Course Discovery, Preview & Adoption Behavior

- Searchable selector filters by `search`, `degreeType`, and `courseFamily`.
- Displays `Ready to Adopt`, `Curriculum Pending`, and `Already Added` states without hiding pending entries or allowing unverified/incomplete templates to be adopted.
- `Already Added` courses prevent duplicate adoption and provide a `Manage` navigation shortcut where matched in the local course list.
- Adoption requires explicit template selection and confirmation, prevents duplicate submissions while `adoptCourse.isPending`, refreshes courses, summary, subjects, and central catalog queries, and navigates to `/college/academic/courses/${adopted.id}`.

---

## 8. Adopted & Legacy Course Compatibility

- Matched centrally adopted courses show `Adopted from Central Catalog`, expose `Adopt New Template`, and suppress blank `Create Curriculum Version` creation while preserving `Clone`, `Edit`, and historical curricula.
- Legacy courses retain `Create Curriculum Version`, `Edit Course`, `Delete Course`, and `Clone`.

---

## 9. Official Academic Value & Deviation Protections

- `getAcademicErrorMessage` maps backend error codes `COLLEGE_UNIVERSITY_NOT_RECONCILED`, `AFFILIATION_RECONCILIATION_REQUIRED`, `CENTRAL_COURSE_ADOPTION_REQUIRED`, `COLLEGE_COURSE_ADOPTION_REQUIRED`, `CENTRAL_TEMPLATE_ADOPTION_REQUIRED`, `COURSE_ALREADY_ADOPTED`, `CENTRAL_COURSE_IDENTITY_LOCKED`, `OFFICIAL_CURRICULUM_DURATION_LOCKED`, `OFFICIAL_VALUE_LOCKED`, `MANDATORY_OFFICIAL_REQUIREMENT`, `UNSUPPORTED_OFFICIAL_DEVIATION`, and `LOCK_CONFLICT`.
- `CurriculumBuilderPage.tsx` surfaces the server-authoritative official-value and deviation governance notice without allowing College users to grant or simulate deviations.

---

## 10. Subjects & Labs Prerequisite Behavior

- `SubjectsCatalogPage.tsx` inspects `useCentralCatalogCourses` and disables `Add Subject` / `Add Lab` when unreconciled or when no central course has been adopted, showing an actionable `Go to Courses` card while preserving historical subject visibility.

---

## 11. Authentication-Context Isolation & Mutation Recovery

- `useCentralCatalogCourses` uses `runGuardedQuery(collegeId, authGeneration, ...)`.
- `useAdoptionMutations` checks `isSameAuthContext(collegeId, capturedGen)` before cache writes/invalidations and throws `AcademicRefreshError` if authoritative refresh fails after a committed adoption, allowing safe recovery without re-submitting `POST /adopt` or `POST /adopt-template`.

---

## 12. Unsupported Mockup Features Deliberately Excluded

- "Import Courses" button, "View Full Curriculum (PDF)", admissions eligibility rules/percentage thresholds, "Request Reconciliation" button, global "Save Draft" button, College-initiated deviation requests/approvals, and Super Admin role labels/sidebar items in mockups were deliberately excluded.

---

## 13. Group A + B Cumulative Focused Test Results

Executed from `C:\React\Acadlytic`:

```text
cmd /c "cd frontend && npx vitest run src/test/central-academic-group-a.test.tsx src/test/central-academic-group-b.test.tsx src/test/academic-management.test.tsx src/test/curriculum-builder.test.tsx && npx tsc -b"
```

- **Test Files:** **4 passed (4)**
- **Total Tests:** **26 passed (26)**, **0 failed**, **0 errors**, **0 skipped**
  - `src/test/central-academic-group-a.test.tsx` (Group A regression): **9/9 PASS**
  - `src/test/central-academic-group-b.test.tsx` (Group B focused): **4/4 PASS**
  - `src/test/academic-management.test.tsx` (Module 5.3 regression): **6/6 PASS**
  - `src/test/curriculum-builder.test.tsx` (Module 5.3 regression): **7/7 PASS**

---

## 14. TypeScript Verification

- `npx tsc -b`: **0 errors** (exit code `0`).

---

## 15. Genuine Backend Integration Blockers

1. **Pre-Adoption Curriculum Tree Preview (B3):** No College-authorized endpoint (`GET /api/v1/academic/central-catalog/curricula/{curriculumId}`) exists to fetch `CentralCurriculumDetailResponse` (semesters, subjects, credits, marks, elective groups) prior to adoption.
2. **Course & Curriculum Central Origin Readback (B1, B4):** `CourseSummaryResponse`, `CourseDetailResponse`, and `CurriculumSummaryResponse` omit `centralCourseId`, `universityName`, and `sourceCentralCurriculumId`.
3. **Official Values & Active Deviations Readback (B5):** `CurriculumDetailResponse` and `CurriculumSubjectResponse` omit `sourceCentralCurriculumId`, `sourceCentralCsId`, `officialSubjectCode`, `officialSubjectName`, `officialCredits`, `officialMaxMarks`, `officialPassingMarks`, `isMandatoryOfficial`, `customizationOrigin`, and active College-side deviation authorizations.
4. **Subject Central Origin Readback (B6):** `SubjectResponse` omits `centralSubjectId` and `officialCode`.

---

## 16. Remaining Manual Acceptance Requirements

- Live functional & visual acceptance against real V14 MySQL data (Stage B) after Module 5.7 dataset seeding and production build after Group C.

---

## 17. Authorization Boundary Compliance

- **Group A:** PRESERVED (9/9 PASS).
- **Group C:** NOT_STARTED.
- **Backend / Shared database:** V14, UNMODIFIED by this task.
- **Dataset seeding:** NOT_PERFORMED.
- **Master Context / Roadmap / ADR / Tasks:** NOT_MODIFIED.
- **Stage B:** ON_HOLD.
- **Module 5.7:** NOT_STARTED.
