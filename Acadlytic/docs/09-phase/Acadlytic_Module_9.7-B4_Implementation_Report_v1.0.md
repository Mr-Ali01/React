# Acadlytic — Module 9.7-B4 Implementation Report v1.0

**Date:** 2026-12-19  
**Phase:** 09 — Result Processing & Calculation  
**Module:** 9.7-B4 — Historical Recalculation Frontend (`UI-97-12`–`15`)  
**Repository:** `C:\React\Acadlytic`  
**Status:** **IMPLEMENTATION COMPLETE — READY FOR STAGE 9.7-C (CONSOLIDATED VERIFICATION)**

---

## 1. Changed and Added Files

### Added Files
1. [resultRecalculation.ts](file:///C:/React/Acadlytic/frontend/src/types/resultRecalculation.ts) — TypeScript contracts matching `ResultRecalculationDtos.java` and `RecalculationRunView`.
2. [resultRecalculationService.ts](file:///C:/React/Acadlytic/frontend/src/services/resultRecalculationService.ts) — API client methods (`listIntents`, `listRuns`, `getRunDetail`, `previewRecalculation`, `confirmRecalculation`).
3. [useResultRecalculation.ts](file:///C:/React/Acadlytic/frontend/src/hooks/useResultRecalculation.ts) — TanStack Query hooks + tenant-wide invalidation on confirmation (`OBS-97B3-04`).
4. [RecalculationIntentsPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/RecalculationIntentsPage.tsx) — `UI-97-12` Recalculation Intents.
5. [RecalculationImpactPreviewPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/RecalculationImpactPreviewPage.tsx) — `UI-97-13` Owner-Only Impact Preview & Confirmation.
6. [RecalculationHistoryPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/RecalculationHistoryPage.tsx) — `UI-97-14` Recalculation History.
7. [RecalculationDetailPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/RecalculationDetailPage.tsx) — `UI-97-15` Recalculation Run Detail.
8. [ResultRecalculationStage97B4.test.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/__tests__/ResultRecalculationStage97B4.test.tsx) — Focused Vitest + React Testing Library tests for Stage 9.7-B4.

### Modified Files
1. [queryKeys.ts](file:///C:/React/Acadlytic/frontend/src/services/queryKeys.ts) — Added `recalculationIntents`, `recalculationRuns`, and `recalculationRunDetail` query keys.
2. [ResultStatusBadge.tsx](file:///C:/React/Acadlytic/frontend/src/components/results/ResultStatusBadge.tsx) — Added `DEFERRED` badge tone.
3. [navigation.ts](file:///C:/React/Acadlytic/frontend/src/config/navigation.ts) — Activated `Historical Recalculation` (`Recalculation Intents` and `Recalculation History` only).
4. [index.tsx](file:///C:/React/Acadlytic/frontend/src/routes/index.tsx) — Added `/college/results/recalculation/intents`, `/college/results/recalculation/history`, `/college/results/recalculation/history/:runId` under `RoleGuard(['COLLEGE_OWNER', 'COLLEGE_ADMIN'])` and `/college/results/recalculation/preview` strictly under `RoleGuard(['COLLEGE_OWNER'])`.
5. [ResultStage97AReadApiIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultStage97AReadApiIntegrationTest.java) — Added independent `OBS-97A-05` numerical delta assertions and `COLLEGE_ADMIN` read-access verification.

---

## 2. Individual `UI-97-12`–`15` Dispositions

| Screen ID | Workflow | Implemented Behavior | Status |
| :--- | :--- | :--- | :--- |
| **UI-97-12** | Recalculation Intents (`/college/results/recalculation/intents`) | Displays `INT-{id}`, course, authority scope, prior/target policy versions, activation reference, and actual backend `state`. Offers `Preview Impact` for `DEFERRED` intents exclusively to `COLLEGE_OWNER`; `COLLEGE_ADMIN` receives read-only view. | **IMPLEMENTED** |
| **UI-97-13** | Owner-Only Impact Preview (`/college/results/recalculation/preview`) | Restricted to `COLLEGE_OWNER` at route, component, and backend levels. Supports `AUTHORIZED_POLICY_AMENDMENT` and `HISTORICAL_POLICY`, displays server-derived subject/semester/cumulative impact and blockers, requires mandatory reason, initially-unselected confirmation, `SweetAlert2` confirmation, digest binding, and atomic execution. | **IMPLEMENTED** |
| **UI-97-14** | Recalculation History (`/college/results/recalculation/history`) | Uses `GET /runs` (`page`, `size`). Displays `RUN-{id}`, intent/scope, `actorUserId`, `reason`, `status` (`PREVIEWED`, `CONFIRMED`, `FAILED` — never `PARTIAL`), timestamps, and `View Details` link. Read-only for Owner and Admin. | **IMPLEMENTED** |
| **UI-97-15** | Recalculation Detail (`/college/results/recalculation/history/:runId`) | Uses enriched `BE-97-08` `GET /runs/{runId}`. Displays `Run Summary`, `Before & After Comparison` (subject marks/grade/GP/credits + semester/cumulative aggregate deltas), `Immutable Lineage` (`predecessorRevisionId` -> `newRevisionId`), `Audit Evidence`, and explicit `FAILED` run handling without fabricated revisions. | **IMPLEMENTED** |

---

## 3. Actual API and DTO Mapping

| UI Workflow | Backend Endpoint | Frontend Service / Hook | Request / Response DTOs |
| :--- | :--- | :--- | :--- |
| `UI-97-12` | `GET /api/v1/college/results/recalculation/intents` | `resultRecalculationService.listIntents` / `useRecalculationIntents` | `RecalculationIntentView[]` |
| `UI-97-13` (Preview) | `POST /api/v1/college/results/recalculation/preview` | `resultRecalculationService.previewRecalculation` / `usePreviewRecalculation` | `RecalculationPreviewCommand` -> `RecalculationPreviewResult` |
| `UI-97-13` (Confirm) | `POST /api/v1/college/results/recalculation/confirm` | `resultRecalculationService.confirmRecalculation` / `useConfirmRecalculation` | `RecalculationConfirmCommand` -> `RecalculationRunResult` |
| `UI-97-14` | `GET /api/v1/college/results/recalculation/runs` | `resultRecalculationService.listRuns` / `useRecalculationRuns` | `page, size` -> `RecalculationRunsPage` |
| `UI-97-15` | `GET /api/v1/college/results/recalculation/runs/{runId}` | `resultRecalculationService.getRunDetail` / `useRecalculationRunDetail` | `RecalculationRunDetailView` |

---

## 4. Owner-Only Authorization Verification

- **Route Level (`routes/index.tsx`):** `/college/results/recalculation/preview` is placed inside `RoleGuard allowedRoles={['COLLEGE_OWNER']}`.
- **Component Level (`RecalculationImpactPreviewPage` / `RecalculationIntentsPage`):** `COLLEGE_ADMIN` cannot see `Preview Impact` buttons on Intents/History and receives an explicit `Owner Authorization Required` alert if navigating directly to `/preview`. `SUPER_ADMIN` is excluded from all tenant result routes.
- **Backend Level (`ResultRecalculationController`):** `@PreAuthorize("hasRole('COLLEGE_OWNER')")` on `/preview` and `/confirm`; `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` on `/intents`, `/runs`, `/runs/{runId}`.

---

## 5. Impact Preview, Confirmation and Atomicity Safeguards

- Preview executes zero business writes (`@Transactional(readOnly = true)`).
- Any edit to `mode`, `intentId`, `targetPolicyVersionId`, or `attemptIds` invalidates `previewResult` and resets `confirmedChecked = false`.
- `Confirm Recalculation` is disabled when `blockedCount > 0`, enforcing Module 9.6 complete approved-scope atomicity (no partial historical recalculation).
- Stale/conflict (`409`/`422`) responses preserve the entered `reason`, reset confirmation, and require a fresh preview + explicit reconfirmation. Ambiguous errors preserve `idempotencyKey`.

---

## 6. `OBS-97A-05` Independent Numerical Verification

Verified in `ResultStage97AReadApiIntegrationTest.obs97A_focusedVerificationAssertions` against disposable MySQL `127.0.0.1:33371` (`V24`):
- **Subject delta (`CS101`):** `beforeMarks = 78`, `afterMarks = 78` (source marks preserved), `beforeGrade = A`, `afterGrade = O`, `beforeGradePoints = 9`, `afterGradePoints = 10`.
- **Semester aggregate delta:** `SGPA` `changed = true`, `beforeValue = 9`, `afterValue = 10`.
- **`cumulativeAggregateDeltas`:** Non-null list populated from `result_cumulative_aggregate`.
- **`FAILED` run:** `status = FAILED`, `revisions = []` (zero fabricated successor revisions).

---

## 7. Immutable Historical Recalculation Evidence

- `RecalculationDetailPage` renders `predecessorRevisionId -> newRevisionId`, `priorPolicyVersionId -> targetPolicyVersionId`, `attemptId`, `idempotencyKey`, `impactDigest`, `confirmedAt`, and `reason` read-only. Unavailable before/after fields render as `Unavailable` rather than `0`.

---

## 8. `OBS-97B3-04` Cache Refresh Disposition

- `useConfirmRecalculation` invalidates `queryKeys.results.tenant(collegeId)` on success, refreshing all tenant-scoped Student Results, Student Detail, Semester Results, Attempt History, Recalculation Intents, Recalculation History, and Run Detail queries from the backend without fabricating client-side records. Verified via `invalidateQueries` spy in `ResultRecalculationStage97B4.test.tsx`.

---

## 9. Approved Functional and Research Traceability

- Preserves `BD-97-01`, `BD-97-09`–`12`, `BE-97-08`, `IG-97-01`–`10`, `BD-09-01`–`27`, `IG-09-01`–`23`, and applicable `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12` requirements.

---

## 10. Exact Test Commands and Observed Outcomes

### 10.1 Newly Executed Backend Verification (`OBS-97A-05` + Module 9.6 on Disposable MySQL `127.0.0.1:33371`, Flyway `V24`)
```powershell
mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultStage97AReadApiIntegrationTest,ResultRecalculationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"
```
- **Observed:** `ResultRecalculationIntegrationTest`: **1/1 PASS**; `ResultStage97AReadApiIntegrationTest`: **3/3 PASS** -> **4/4 PASS** (`BUILD SUCCESS`, `1m 11s`).

### 10.2 Newly Executed Frontend Vitest Suites (Stage 9.7-B1 to B4)
```powershell
node C:\React\Acadlytic\frontend\node_modules\vitest\vitest.mjs run --root C:\React\Acadlytic\frontend src/pages/college/results/processing/__tests__/ResultProcessingStage97B1.test.tsx src/pages/college/results/processing/__tests__/ResultProcessingStage97B2.test.tsx src/pages/college/results/records/__tests__/ResultRecordsStage97B3.test.tsx src/pages/college/results/recalculation/__tests__/ResultRecalculationStage97B4.test.tsx
```
- **Observed:**
  - `ResultProcessingStage97B1.test.tsx`: **4/4 PASS**
  - `ResultProcessingStage97B2.test.tsx`: **5/5 PASS**
  - `ResultRecordsStage97B3.test.tsx`: **5/5 PASS**
  - `ResultRecalculationStage97B4.test.tsx`: **5/5 PASS**
  - **Newly Executed Total:** **19/19 PASS** (`0` failures, `17.50s`).

### 10.3 Reused Baselines (Not Re-Executed Here)
- `ResultProcessingOrchestrationIntegrationTest`: `2/2 PASS`, and Modules 9.1–9.6 focused baselines (`8/8`, `8/8`, `9/9`, `12/12`, `13/13`, `8/8`).

---

## 11. TypeScript and Production Build Results

- **TypeScript (`tsc -b`):** `node C:\React\Acadlytic\frontend\node_modules\typescript\bin\tsc -b C:\React\Acadlytic\frontend\tsconfig.json` -> **PASS** (exit code `0`).
- **Production Build (`vite build`):** `node C:\React\Acadlytic\frontend\node_modules\vite\bin\vite.js build C:\React\Acadlytic\frontend` -> **PASS** (`2545` modules transformed, `built in 33.30s`, exit code `0`).

---

## 12. Database Baselines and Preserved Limitations

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23`, `83` base tables**; `V1`–`V24` migrations unchanged; Phase 09 feature gates (`app.results.processing.enabled=false`, `app.results.records.enabled=false`) remain disabled by default.
- Preserved obligations: `OBS-97A-06` (9.7-C), `OBS-97B1-01`–`04`, `OBS-97B2-01`–`03`, `OBS-97B3-01`–`04`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`, `EXT-07-01`–`02`, Module 9.8 closure gates, `IMPORT_OFFICIAL` end-to-end processing verification, Shared Testing Dataset Stage 3, and combined Phase 07–09 manual browser acceptance.

---

## 13. Complete `UI-97-01`–`15` Implementation Inventory

| Screen ID | Workflow | Route / Subview | Stage | Status |
| :--- | :--- | :--- | :---: | :--- |
| `UI-97-01` | Processing Dashboard | `/college/results/processing` | 9.7-B1 | **IMPLEMENTED** |
| `UI-97-02` | Processing Queue | `/college/results/processing/queue` | 9.7-B1 | **IMPLEMENTED** |
| `UI-97-03` | Processing Preview & Confirm | Subview of `/college/results/processing/queue` | 9.7-B1 | **IMPLEMENTED** |
| `UI-97-04` | Processing History | `/college/results/processing/history` | 9.7-B2 | **IMPLEMENTED** |
| `UI-97-05` | Processing Receipt Detail | `/college/results/processing/history/:requestId` | 9.7-B2 | **IMPLEMENTED** |
| `UI-97-06` | Discrepancy Management | `/college/results/processing/discrepancies` | 9.7-B2 | **IMPLEMENTED** |
| `UI-97-07` | Discrepancy Detail & Review | `/college/results/processing/discrepancies/:revisionId` | 9.7-B2 | **IMPLEMENTED** |
| `UI-97-08` | Student Results Directory | `/college/results/records/students` | 9.7-B3 | **IMPLEMENTED** |
| `UI-97-09` | Student Result Detail | `/college/results/records/students/:enrollmentId` | 9.7-B3 | **IMPLEMENTED** |
| `UI-97-10` | Semester Results Directory | `/college/results/records/semesters` | 9.7-B3 | **IMPLEMENTED** |
| `UI-97-11` | Examination Attempt History | `/college/results/records/students/:enrollmentId/attempts` | 9.7-B3 | **IMPLEMENTED** |
| `UI-97-12` | Recalculation Intents | `/college/results/recalculation/intents` | 9.7-B4 | **IMPLEMENTED** |
| `UI-97-13` | Owner-Only Impact Preview | `/college/results/recalculation/preview` | 9.7-B4 | **IMPLEMENTED** |
| `UI-97-14` | Recalculation History | `/college/results/recalculation/history` | 9.7-B4 | **IMPLEMENTED** |
| `UI-97-15` | Recalculation Detail | `/college/results/recalculation/history/:runId` | 9.7-B4 | **IMPLEMENTED** |

---

## 14. Stage 9.7-C Readiness Verdict

All 15 approved Phase 09 workflows (`UI-97-01`–`15`) across Modules 9.7-B1–B4 are complete, verified with `19/19` Vitest tests, `4/4` `OBS-97A-05` + Module 9.6 backend integration tests, `tsc -b`, and `vite build`, and are **READY FOR STAGE 9.7-C** upon Owner approval.
