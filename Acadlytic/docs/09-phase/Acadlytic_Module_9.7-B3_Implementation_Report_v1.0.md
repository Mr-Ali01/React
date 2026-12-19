# Acadlytic — Module 9.7-B3 Implementation Report v1.0

**Date:** 2026-12-19  
**Phase:** 09 — Result Processing & Calculation  
**Module:** 9.7-B3 — Result Records & Examination Attempt History (`UI-97-08`–`11`)  
**Repository:** `C:\React\Acadlytic`  
**Status:** **IMPLEMENTATION COMPLETE — READY FOR OWNER REVIEW / STAGE 9.7-B4**

---

## 1. Changed and Added Files

### Backend (Minimal `OBS-97A-02` Read-Side Integrity Hardening)
1. [ResultRecordsRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/repository/ResultRecordsRepository.java) — Hardened `listLatestEnrollmentMetrics`, `buildSemesterDetail` (`lineage` exclusion of `SUPERSEDED`/`CANCELLED`, restricted fallback so missing `result_effective_contribution` never promotes finalized outcomes from `lineage.revisionId()`, and `semMetrics`/`cumMetrics` exclusion of `SUPERSEDED`/`CANCELLED`/`REVIEW_REQUIRED`/`BLOCKED` revisions).
2. [ResultStage97AReadApiIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultStage97AReadApiIntegrationTest.java) — Added `OBS-97A-02` negative fallback test verifying that deleting `result_effective_contribution` returns empty subjects instead of silently promoting `lineage.revisionId()`.

### Frontend (Stage 9.7-B3)
1. [resultRecords.ts](file:///C:/React/Acadlytic/frontend/src/types/resultRecords.ts) — Added TypeScript contracts matching `ResultRecordsDtos.java`.
2. [resultRecordsService.ts](file:///C:/React/Acadlytic/frontend/src/services/resultRecordsService.ts) — Added `listStudents`, `getStudentDetail`, `listSemesters`, and `getAttemptHistory`.
3. [queryKeys.ts](file:///C:/React/Acadlytic/frontend/src/services/queryKeys.ts) — Added `recordsStudents`, `recordsStudentDetail`, `recordsSemesters`, and `recordsAttemptHistory` query keys.
4. [useResultRecords.ts](file:///C:/React/Acadlytic/frontend/src/hooks/useResultRecords.ts) — Added `useStudentResultDirectory`, `useStudentResultDetail`, `useSemesterResultDirectory`, and `useStudentAttemptHistory`.
5. [navigation.ts](file:///C:/React/Acadlytic/frontend/src/config/navigation.ts) — Activated `Result Records` (`Student Results` at `/college/results/records/students` and `Semester Results` at `/college/results/records/semesters`).
6. [index.tsx](file:///C:/React/Acadlytic/frontend/src/routes/index.tsx) — Added routes for `/college/results/records/students`, `/college/results/records/students/:enrollmentId`, `/college/results/records/students/:enrollmentId/attempts`, and `/college/results/records/semesters` under `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` + `CollegeApprovalGuard`.
7. [StudentResultsDirectoryPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/records/StudentResultsDirectoryPage.tsx) — Implemented `UI-97-08`.
8. [StudentResultDetailPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/records/StudentResultDetailPage.tsx) — Implemented `UI-97-09`.
9. [SemesterResultsDirectoryPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/records/SemesterResultsDirectoryPage.tsx) — Implemented `UI-97-10`.
10. [AttemptHistoryPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/records/AttemptHistoryPage.tsx) — Implemented `UI-97-11`.
11. [ResultRecordsStage97B3.test.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/records/__tests__/ResultRecordsStage97B3.test.tsx) — Added focused Vitest + React Testing Library test suite.

---

## 2. Individual `UI-97-08`–`11` Dispositions

| Screen ID | Workflow | Implemented Behavior | Status |
| :--- | :--- | :--- | :--- |
| **UI-97-08** | Student Results Directory (`/college/results/records/students`) | Uses `GET /api/v1/college/results/records/students` (`courseId`, `batchId`, `semesterId`, `search`, `page`, `size`). Preserves independent enrollment rows, leading-zero `hallTicketNumber`/`studentCode`, policy-configured metrics (`—` when empty), finality badges, and read-only `View Results` navigation. | **IMPLEMENTED** |
| **UI-97-09** | Student Result Detail (`/college/results/records/students/:enrollmentId`) | Uses `GET /students/{enrollmentId}` with optional `semesterId`. Provides semester tabs, `Effective Results`, `Official / Calculated` comparison, `Revision Lineage`, and `Attempt History` link; displays only policy-configured semester/cumulative metrics, assigned/earned/eligible credits, and unresolved states without client-side calculations or edit controls. | **IMPLEMENTED** |
| **UI-97-10** | Semester Results Directory (`/college/results/records/semesters`) | Uses `GET /semesters` supporting all 8 `BE-97-06` params (`academicYearId`, `courseId`, `batchId`, `semesterId`, `examContextId`, `publicationReleaseId`, `search`, `page`, `size`). Links `View Results` to `/college/results/records/students/{enrollmentId}?semesterId={semesterId}` with zero analytics/ranking features. | **IMPLEMENTED** |
| **UI-97-11** | Examination Attempt History (`/college/results/records/students/:enrollmentId/attempts`) | Uses `GET /students/{enrollmentId}/attempts` (`semesterId` filter). Displays `Effective Subject Contributions` (`BEST_ELIGIBLE`/`LATEST_ELIGIBLE`/`ORIGINAL_ELIGIBLE`, `DV-08-11`) and preserved `REGULAR`/`SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT` attempts with immutable revisions (`Effective` vs `Historical` vs `SUPERSEDED`/`CANCELLED`), with zero arbitrary selection-override controls. | **IMPLEMENTED** |

---

## 3. Actual API and DTO Mapping

| UI Workflow | Backend Endpoint | Frontend Service / Hook | Request / Response DTOs |
| :--- | :--- | :--- | :--- |
| `UI-97-08` | `GET /api/v1/college/results/records/students` | `resultRecordsService.listStudents` / `useStudentResultDirectory` | `courseId, batchId, semesterId, search, page, size` -> `StudentResultDirectoryPage` |
| `UI-97-09` | `GET /api/v1/college/results/records/students/{enrollmentId}` | `resultRecordsService.getStudentDetail` / `useStudentResultDetail` | `enrollmentId, semesterId?` -> `StudentResultDetailView` |
| `UI-97-10` | `GET /api/v1/college/results/records/semesters` | `resultRecordsService.listSemesters` / `useSemesterResultDirectory` | `academicYearId..publicationReleaseId, search, page, size` -> `SemesterResultDirectoryPage` |
| `UI-97-11` | `GET /api/v1/college/results/records/students/{enrollmentId}/attempts` | `resultRecordsService.getAttemptHistory` / `useStudentAttemptHistory` | `enrollmentId, semesterId?` -> `StudentAttemptHistoryView` |

---

## 4. `OBS-97A-02` Authoritative Effective-Record Integrity Disposition

- **Inspection Finding:** In `ResultRecordsRepository.buildSemesterDetail`, when `effectiveSubjects` (`result_effective_contribution`) was empty, the fallback `procRepo.listSubjectOutcomesByRevision(collegeId, lineage.revisionId())` could expose finalized outcomes from `lineage.revisionId()` even if `result_effective_contribution` was missing; additionally, `lineage`, `semMetrics`, `cumMetrics`, and `listLatestEnrollmentMetrics` needed explicit exclusion of `SUPERSEDED`/`CANCELLED`/`REVIEW_REQUIRED`/`BLOCKED` revision pointers.
- **Minimal Read-Side Correction Applied:**
  1. `buildSemesterDetail`: `lineage` excludes `r.finality_state NOT IN ('SUPERSEDED', 'CANCELLED')`, and when `effectiveSubjects` is empty, only unresolved discrepancy outcomes (`effectiveOutcome == null` with `REVIEW_REQUIRED`/`BLOCKING`) are returned—never finalized outcomes from an unselected revision.
  2. `semMetrics`, `cumMetrics`, and `listLatestEnrollmentMetrics`: join `result_authoritative_revision` and exclude `SUPERSEDED`, `CANCELLED`, `REVIEW_REQUIRED`, and `BLOCKED` revisions.

---

## 5. Independent Expected-vs-Observed Verification (`OBS-97A-02`)

| Verification Case | Expected Outcome | Observed Outcome |
| :--- | :--- | :--- |
| Negative fallback (`result_effective_contribution` deleted) | `studentDetail(enrProcessed, semA).selectedSemester().subjects()` returns empty rather than promoting `lineage.revisionId()` finalized outcomes. | **PASS** — `noEcDetail.selectedSemester().subjects()` empty in `ResultStage97AReadApiIntegrationTest`. |
| `effectiveContributions` & `BLOCKED`/`SUPERSEDED` exclusion | `attemptHistory` exposes `result_effective_contribution` (`R2` after recalculation); `studentDetail` excludes `revBlockedId` and `R1` (`SUPERSEDED`). | **PASS** — `effectiveContributions` non-empty; `revisionId != revBlockedId`; `recalculationRunId == recalcRunId`. |
| Unconfigured cumulative metric non-fabrication | Unconfigured `CGPA` is omitted (`cumulativeMetrics` empty) rather than fabricated. | **PASS** — Verified in both `ResultStage97AReadApiIntegrationTest` and `ResultRecordsStage97B3.test.tsx`. |

---

## 6. Historical Enrollment, Policy, Examination and Revision Integrity

- Independent enrollments belonging to the same student remain separate rows in `StudentResultsDirectoryPage` and `StudentResultDetailPage`.
- Historical policy versions (`policyName`, `policyVersionId`), processing modes, publication release coverage (`FULL`/`PARTIAL`), and revision lineage (`revisionNumber`, `predecessorRevisionId`, `recalculationRunId`) are preserved read-only.

---

## 7. Authorization, Navigation and Feature-Gate Verification

- `Result Records` sidebar group exposes `Student Results` and `Semester Results` only; `Historical Recalculation` remains reserved for Stage 9.7-B4.
- Routes are guarded by `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` + `CollegeApprovalGuard`, denying `SUPER_ADMIN`.
- `app.results.records.enabled=false` remains the default; `FeatureUnavailableState` renders cleanly on feature-disabled responses without masking `403` or `404` resource-not-found errors.

---

## 8. Approved Functional and Research Traceability

- Preserves `BD-97-01`, `BD-97-04`–`07`, `BD-97-11`–`12`, `IG-97-01`–`10`, `BD-09-01`–`27`, `IG-09-01`–`23`, and applicable `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12` requirements.

---

## 9. Exact Test Commands and Observed Outcomes

### 9.1 Newly Executed Backend Verification (`OBS-97A-02` on Disposable MySQL `127.0.0.1:33371`, Flyway `V24`)
```powershell
mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultStage97AReadApiIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"
```
- **Observed:** `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, `1m 16s`).

### 9.2 Newly Executed Frontend Vitest Suites (Stage 9.7-B1 + B2 + B3)
```powershell
node C:\React\Acadlytic\frontend\node_modules\vitest\vitest.mjs run --root C:\React\Acadlytic\frontend src/pages/college/results/processing/__tests__/ResultProcessingStage97B1.test.tsx src/pages/college/results/processing/__tests__/ResultProcessingStage97B2.test.tsx src/pages/college/results/records/__tests__/ResultRecordsStage97B3.test.tsx
```
- **Observed:**
  - `ResultProcessingStage97B1.test.tsx`: **4/4 PASS**
  - `ResultProcessingStage97B2.test.tsx`: **5/5 PASS**
  - `ResultRecordsStage97B3.test.tsx`: **5/5 PASS**
  - **Newly Executed Total:** **14/14 PASS** (`0` failures, `37.21s`).

### 9.3 Reused Baselines (Not Re-Executed Here)
- Module 9.5/9.6 (`ResultProcessingOrchestrationIntegrationTest` `2/2`, `ResultRecalculationIntegrationTest` `1/1`) and Modules 9.1–9.6 focused baselines (`8/8`, `8/8`, `9/9`, `12/12`, `13/13`, `8/8`).

---

## 10. TypeScript and Production Build Results

- **TypeScript (`tsc -b`):** `node C:\React\Acadlytic\frontend\node_modules\typescript\bin\tsc -b C:\React\Acadlytic\frontend\tsconfig.json` -> **PASS** (exit code `0`).
- **Production Build (`vite build`):** `node C:\React\Acadlytic\frontend\node_modules\vite\bin\vite.js build C:\React\Acadlytic\frontend` -> **PASS** (`2539` modules transformed, `built in 59.88s`, exit code `0`).

---

## 11. Preserved Limitations and Database Baselines

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23`, `83` base tables**.
- `V1`–`V24` migrations remain unchanged; Phase 09 feature gates (`app.results.processing.enabled=false`, `app.results.records.enabled=false`) remain disabled by default.
- Preserved downstream obligations: `OBS-97A-05` (B4), `OBS-97A-06` (9.7-C), `OBS-97B1-01`–`04`, `OBS-97B2-01`–`03`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`, `EXT-07-01`–`02`, Module 9.8 closure gates, Shared Testing Dataset Stage 3, and deferred Phase 07–09 manual browser acceptance.

---

## 12. Stage 9.7-B4 Readiness Verdict

Module 9.7-B3 (`UI-97-08`–`11`) is complete, verified with `14/14` Stage 9.7-B1/B2/B3 Vitest tests, `3/3` `OBS-97A-02` backend integration tests, `tsc -b`, and `vite build`, and is **READY FOR STAGE 9.7-B4** upon Owner approval.
