# Acadlytic — Module 9.7-C Consolidated Verification Report v1.0

**Date:** 2026-12-19  
**Phase:** 09 — Result Processing & Calculation  
**Module:** 9.7-C — Consolidated Verification & Closure Preparation  
**Repository:** `C:\React\Acadlytic`  
**Status:** **CONSOLIDATED VERIFICATION PASS — RECOMMENDED FOR MODULE 9.7 CLOSURE & READY FOR MODULE 9.8**

---

## 1. Complete `UI-97-01`–`15` Disposition Matrix

| Screen ID | Workflow | Route / Subview | Stage | Disposition |
| :--- | :--- | :--- | :---: | :--- |
| `UI-97-01` | Processing Dashboard | `/college/results/processing` | 9.7-B1 | **VERIFIED & PASS** |
| `UI-97-02` | Processing Queue | `/college/results/processing/queue` | 9.7-B1 | **VERIFIED & PASS** |
| `UI-97-03` | Processing Preview & Confirmation | Subview of `/college/results/processing/queue` | 9.7-B1 | **VERIFIED & PASS** |
| `UI-97-04` | Processing History | `/college/results/processing/history` | 9.7-B2 | **VERIFIED & PASS** |
| `UI-97-05` | Processing Receipt Detail & Retry | `/college/results/processing/history/:requestId` | 9.7-B2 | **VERIFIED & PASS** (active `IN_PROGRESS` lease retry guard tightened) |
| `UI-97-06` | Discrepancy Management | `/college/results/processing/discrepancies` | 9.7-B2 | **VERIFIED & PASS** |
| `UI-97-07` | Discrepancy Detail & Review | `/college/results/processing/discrepancies/:revisionId` | 9.7-B2 | **VERIFIED & PASS** |
| `UI-97-08` | Student Results Directory | `/college/results/records/students` | 9.7-B3 | **VERIFIED & PASS** |
| `UI-97-09` | Student Result Detail | `/college/results/records/students/:enrollmentId` | 9.7-B3 | **VERIFIED & PASS** |
| `UI-97-10` | Semester Results Directory | `/college/results/records/semesters` | 9.7-B3 | **VERIFIED & PASS** |
| `UI-97-11` | Examination Attempt History | `/college/results/records/students/:enrollmentId/attempts` | 9.7-B3 | **VERIFIED & PASS** |
| `UI-97-12` | Recalculation Intents | `/college/results/recalculation/intents` | 9.7-B4 | **VERIFIED & PASS** |
| `UI-97-13` | Owner-Only Impact Preview & Confirm | `/college/results/recalculation/preview` | 9.7-B4 | **VERIFIED & PASS** |
| `UI-97-14` | Recalculation History | `/college/results/recalculation/history` | 9.7-B4 | **VERIFIED & PASS** |
| `UI-97-15` | Recalculation Detail | `/college/results/recalculation/history/:runId` | 9.7-B4 | **VERIFIED & PASS** |

---

## 2. Complete `BE-97-01`–`08` Disposition Matrix

| Endpoint ID | Endpoint | Key Capabilities Verified | Disposition |
| :--- | :--- | :--- | :--- |
| `BE-97-01` | `GET /api/v1/college/results/processing/eligible-partitions` | All 10 filter/pagination params, live dependency-digest filtering, multi-page slicing without false empty pages. | **VERIFIED & PASS** |
| `BE-97-02` | `GET /api/v1/college/results/processing/discrepancies/queue` | `discrepancyState`, `courseId`, `semesterId`, `reviewableOnly`, `search`, `page`, `size`, subject-level `REVIEW_REQUIRED`/`!BLOCKING` parity. | **VERIFIED & PASS** |
| `BE-97-03` | `GET /api/v1/college/results/processing/discrepancies/{revisionId}` | Independent official/calculated/effective subject & component values, `attemptVersion`, `reviewable` & `nonReviewableReason`. | **VERIFIED & PASS** |
| `BE-97-04` | `GET /api/v1/college/results/records/students` | Independent enrollment rows, leading-zero Hall Tickets, `SUPERSEDED`/`CANCELLED` exclusion, policy-configured metrics only. | **VERIFIED & PASS** |
| `BE-97-05` | `GET /api/v1/college/results/records/students/{enrollmentId}` | `result_effective_contribution` & `result_effective_semester_aggregate` integrity, negative fallback protection, unconfigured metric non-fabrication. | **VERIFIED & PASS** |
| `BE-97-06` | `GET /api/v1/college/results/records/semesters` | `publicationReleaseId` and all 8 filters, `SUPERSEDED`/`CANCELLED` exclusion, deterministic pagination. | **VERIFIED & PASS** |
| `BE-97-07` | `GET /api/v1/college/results/records/students/{enrollmentId}/attempts` | Regular/supplementary/backlog/improvement attempts, immutable revisions, persisted `effectiveContributions`. | **VERIFIED & PASS** |
| `BE-97-08` | `GET /api/v1/college/results/recalculation/runs/{runId}` | Run metadata, intent, subject deltas, semester aggregate deltas, `cumulativeAggregateDeltas`, immutable prior-run history, empty `revisions` for `FAILED` runs. | **VERIFIED & PASS** |

---

## 3. Individual Observation Dispositions (`OBS-97A`, `OBS-97B1`–`B4`)

| Observation | Disposition & Evidence | Status |
| :--- | :--- | :--- |
| **OBS-97A-01** | `BE-97-06` `publicationReleaseId` filter verified in `ResultStage97AReadApiIntegrationTest` and `ResultRecordsStage97B3.test.tsx`. | **CLOSED** |
| **OBS-97A-02** | `ResultRecordsRepository` hardened so missing `result_effective_contribution` never silently promotes finalized outcomes from `lineage.revisionId()` and stale/blocked/superseded pointers never produce finalized metrics. Verified in `ResultStage97AReadApiIntegrationTest`. | **CLOSED** |
| **OBS-97A-03** | Multi-page live dependency-digest filtering in `ResultProcessingOrchestratorService.listEligiblePartitions` verified in `ResultStage97AReadApiIntegrationTest` (no false empty pages). | **CLOSED** |
| **OBS-97A-04** | Read/mutation discrepancy governance parity verified between `ResultProcessingOrchestratorService.reviewDiscrepancy` and `ResultProcessingFoundationRepository`. | **CLOSED** |
| **OBS-97A-05** | `obs97A_05_cumulativeDeltasAndSubsequentRunImmutability` verified exact subject (`78->78`, `A->O`, `9->10`), semester (`SGPA 9->10`), and cumulative (`CGPA 8.50->9.25`) deltas, immutable earlier-run evidence after subsequent `R2->R3` recalculation, and `FAILED` run empty `revisions`. | **CLOSED** |
| **OBS-97A-06** | Verification evidence reconciled below (Section 10): newly executed, reused, unique, repeated, and deferred counts separated without double-counting. | **CLOSED** |
| **OBS-97B1-01** | Bounded-batch (`batchSize=200`) live readiness scanning verified functionally; production-scale performance profiling explicitly preserved as a Module 9.8 / deployment gate (Section 13). | **PRESERVED (GATE)** |
| **OBS-97B1-02** | Cross-page selection, explicit select-all scope, filter-change reset, digest-drift pruning, and non-selectability of `NOT_READY`/`STALE` rows verified in `ResultProcessingStage97B1.test.tsx`. | **CLOSED** |
| **OBS-97B1-03** | `isResultFeatureDisabledError` (`404`/`FEATURE_DISABLED`) verified distinct from `403` `Access Denied`, `404` resource-not-found, `409` conflicts, and `5xx` errors across `B1`–`B4`. | **CLOSED** |
| **OBS-97B1-04** | `ProcessingPreviewView` preserves `idempotencyKey` across ambiguous network/5xx retries and requires `Refresh Preview` + explicit reconfirmation on `409`/stale/scope changes. | **CLOSED** |
| **OBS-97B2-01** | `ProcessingReceiptDetailPage` tightened so active-lease `IN_PROGRESS` requests cannot trigger retry; `RETRYABLE_OUTCOMES` gated behind `PARTIAL`/`FAILED`/expired-lease `IN_PROGRESS` with zero partition checkboxes (`ResultProcessingStage97B2.test.tsx`). | **CLOSED** |
| **OBS-97B2-02** | Multi-subject revision test (`CS301=REVIEW_REQUIRED`, `CS302=BLOCKING`) confirms only the eligible `REVIEW_REQUIRED` subject can be reviewed (`ResultProcessingStage97B2.test.tsx`). | **CLOSED** |
| **OBS-97B2-03** | `DiscrepancyDetailPage` `409`/`422` conflict preserves entered `reason`, refreshes authoritative evidence, and requires explicit reconfirmation (`ResultProcessingStage97B2.test.tsx`). | **CLOSED** |
| **OBS-97B3-01** | `ResultEffectiveAttemptSelectionIntegrationTest` (`1/1`) + `ResultStage97AReadApiIntegrationTest` (`4/4`) + `ResultRecordsStage97B3.test.tsx` (`5/5`) verify `BEST_ELIGIBLE`, `LATEST_ELIGIBLE`, and `ORIGINAL_ELIGIBLE` persisted outcomes. | **CLOSED** |
| **OBS-97B3-02** | Missing/stale/blocked/superseded pointers never expose finalized results (`ResultRecordsRepository` + `ResultStage97AReadApiIntegrationTest`). | **CLOSED** |
| **OBS-97B3-03** | `PARTIAL` publication, `PROVISIONAL` finality, subject-wise mixed attempts, independent enrollments, canonical uniqueness, and non-zero missing representation verified. | **CLOSED** |
| **OBS-97B3-04** | Live TanStack Query cache-refresh verified in `ResultRecalculationStage97B4.test.tsx` (`StudentResultsDirectoryPage` DOM updates from `SGPA: 9.00` to `SGPA: 10.00` after `confirmRecalculation` succeeds). | **CLOSED** |
| **OBS-97B4-01** | Both `AUTHORIZED_POLICY_AMENDMENT` and `HISTORICAL_POLICY` modes verified end-to-end in `ResultRecalculationStage97B4.test.tsx`. | **CLOSED** |
| **OBS-97B4-02** | `504` gateway timeout retry preserves exact `idempotencyKey` across retries; scope changes invalidate preview and require reconfirmation (`ResultRecalculationStage97B4.test.tsx`). | **CLOSED** |

---

## 4. Confirmed Defects and Minimal Corrections (Stage 9.7-C)

1. **`OBS-97B2-01` Active-Lease `IN_PROGRESS` Retry Guard:** `ProcessingReceiptDetailPage.tsx` previously enabled `Retry Failed Partitions` for any `request.status !== 'COMPLETED'` with retryable outcomes, which included active-lease `IN_PROGRESS` requests. Updated `canRetryStatus` to allow retry only for `PARTIAL`, `FAILED`, or expired-lease `IN_PROGRESS`.

---

## 5. Changed Files (Stage 9.7-C Round)

1. [ProcessingReceiptDetailPage.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/processing/ProcessingReceiptDetailPage.tsx) — Tightened `canRetryStatus` against active `IN_PROGRESS` leases (`OBS-97B2-01`).
2. [ResultProcessingStage97B2.test.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/processing/__tests__/ResultProcessingStage97B2.test.tsx) — Added `OBS-97B2-01` active-lease test and `OBS-97B2-02` multi-subject mixed `REVIEW_REQUIRED`/`BLOCKING` test.
3. [ResultRecalculationStage97B4.test.tsx](file:///C:/React/Acadlytic/frontend/src/pages/college/results/recalculation/__tests__/ResultRecalculationStage97B4.test.tsx) — Added `OBS-97B4-01` `HISTORICAL_POLICY`, `OBS-97B4-02` `504` idempotency-key preservation, and `OBS-97B3-04` live `StudentResultsDirectoryPage` DOM refresh test.
4. [ResultStage97AReadApiIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultStage97AReadApiIntegrationTest.java) — Added `@TestMethodOrder(MethodOrderer.OrderAnnotation.class)` and `obs97A_05_cumulativeDeltasAndSubsequentRunImmutability` (`CGPA 8.50->9.25`, subsequent `R2->R3` recalculation immutability).

---

## 6. Independent Expected-vs-Observed Academic Evidence

| Scenario | Independent Expected Value | Observed Backend / UI Value |
| :--- | :--- | :--- |
| Policy amendment subject delta (`CS101`) | Marks preserved `78`; Grade `A -> O`; GP `9 -> 10` | **PASS** — `beforeMarks=78`, `afterMarks=78`, `beforeGrade=A`, `afterGrade=O`, `beforeGP=9`, `afterGP=10` |
| Semester & Cumulative deltas | `SGPA 9 -> 10`; `CGPA 8.50 -> 9.25`; earlier run immutable after `R2 -> R3` | **PASS** — Verified on `recalcRunId` before and after `run2` (`R2 -> R3`) |
| Missing `result_effective_contribution` | `studentDetail.selectedSemester().subjects()` empty (no silent promotion) | **PASS** — Empty subjects list |
| Drifted `READY_FOR_PROCESSING` pagination | `P1` drifted + `P2` valid -> `page=0, size=1` returns `[P2]`, `totalElements=1` | **PASS** — `[P2]` returned, `totalElements=1` |
| Live cache refresh after recalculation | `StudentResultsDirectoryPage` updates `SGPA: 9.00 -> SGPA: 10.00` via refetch | **PASS** — Verified in `ResultRecalculationStage97B4.test.tsx` |

---

## 7. Authorization and Route Verification

- `COLLEGE_OWNER`: Authorized for all `UI-97-01`–`15` workflows including Owner-only `/college/results/recalculation/preview` and `/recalculation/confirm`.
- `COLLEGE_ADMIN`: Authorized for `UI-97-01`–`11`, read-only `UI-97-12`, `UI-97-14`, `UI-97-15`; denied `/college/results/recalculation/preview` at route (`RoleGuard`), component, and backend (`403`) levels.
- `SUPER_ADMIN`: Denied all tenant result processing, result records, and recalculation routes and APIs (`403`).

---

## 8. Research, Business-Decision and Implementation Traceability

Complete traceability preserved across `BD-97-01`–`13`, `UI-97-01`–`15`, `BE-97-01`–`08`, `IG-97-01`–`10`, `BD-09-01`–`27`, `IG-09-01`–`23`, `AC-09`, `RC-01`–`35`, `RI-01`–`26`, and `RA-01`–`12`.

---

## 9. Exact Commands and Observed Test Outcomes (Stage 9.7-C)

### 9.1 Backend Integration Verification (Disposable MySQL `127.0.0.1:33371`, Flyway `V24`)
```powershell
mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultStage97AReadApiIntegrationTest,ResultProcessingOrchestrationIntegrationTest,ResultRecalculationIntegrationTest,ResultEffectiveAttemptSelectionIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"
```
- `ResultEffectiveAttemptSelectionIntegrationTest`: **1/1 PASS** (`29.60 s`)
- `ResultProcessingOrchestrationIntegrationTest`: **2/2 PASS** (`14.78 s`)
- `ResultRecalculationIntegrationTest`: **1/1 PASS** (`15.93 s`)
- `ResultStage97AReadApiIntegrationTest`: **4/4 PASS** (`24.33 s`)
- **Stage 9.7-C Backend Total:** **8/8 PASS** (`0` failures, `0` errors, `0` skipped)

### 9.2 Frontend Vitest Verification (`B1`–`B4`)
```powershell
node C:\React\Acadlytic\frontend\node_modules\vitest\vitest.mjs run --root C:\React\Acadlytic\frontend src/pages/college/results/processing/__tests__/ResultProcessingStage97B1.test.tsx src/pages/college/results/processing/__tests__/ResultProcessingStage97B2.test.tsx src/pages/college/results/records/__tests__/ResultRecordsStage97B3.test.tsx src/pages/college/results/recalculation/__tests__/ResultRecalculationStage97B4.test.tsx
```
- `ResultProcessingStage97B1.test.tsx`: **4/4 PASS**
- `ResultProcessingStage97B2.test.tsx`: **6/6 PASS**
- `ResultRecordsStage97B3.test.tsx`: **5/5 PASS**
- `ResultRecalculationStage97B4.test.tsx`: **6/6 PASS**
- **Stage 9.7-C Frontend Total:** **21/21 PASS** (`0` failures)

---

## 10. Reconciled Unique vs Reused Verification Evidence (`OBS-97A-06`)

| Category | Scope | Unique / Counted Result |
| :--- | :--- | :--- |
| **Newly Executed (Stage 9.7-C Backend)** | `ResultStage97AReadApiIntegrationTest` (`4`), `ResultProcessingOrchestrationIntegrationTest` (`2`), `ResultRecalculationIntegrationTest` (`1`), `ResultEffectiveAttemptSelectionIntegrationTest` (`1`) | **8/8 PASS** |
| **Newly Executed (Stage 9.7-C Frontend)** | `ResultProcessingStage97B1` (`4`), `B2` (`6`), `B3` (`5`), `B4` (`6`) | **21/21 PASS** |
| **Reused Phase 09 Backend Baselines (Not Re-Executed in 9.7-C)** | Module `9.1` (`8`), `9.2` (`8`), `9.3` (`12`) | **28/28 PASS** (reused; `9.4`/`9.5`/`9.6` core classes re-executed above) |
| **Reused Phase 08 & 07 Baselines** | Phase 08 (`61/61` unique tests), Phase 07 (`56/56` backend + frontend) | Preserved separately; zero double-counting |
| **Deferred / Unexecuted** | Module 9.8 consolidated integration, Shared Testing Dataset Stage 3, `IMPORT_OFFICIAL` end-to-end processing, production-scale queue profiling, combined Phase 07–09 manual browser acceptance | Explicitly deferred to Module 9.8 / Phase 09 closure |

---

## 11. TypeScript and Production Build Results

- **TypeScript (`tsc -b`):** `node C:\React\Acadlytic\frontend\node_modules\typescript\bin\tsc -b C:\React\Acadlytic\frontend\tsconfig.json` -> **PASS** (exit code `0`).
- **Production Build (`vite build`):** `node C:\React\Acadlytic\frontend\node_modules\vite\bin\vite.js build C:\React\Acadlytic\frontend` -> **PASS** (`2545` modules transformed, `built in 28.73s`, exit code `0`).

---

## 12. Persistent and Isolated Database Identity

- **Persistent Database:** Untouched at **MySQL `8.4.0`, `127.0.0.1:3306/acadlytic`, Flyway `V23`, `83` base tables**, with `app.results.processing.enabled=false` and `app.results.records.enabled=false`.
- **Isolated Verification Instance:** Owner-managed disposable **MySQL `8.4.0`, `127.0.0.1:33371`**, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`, **Flyway `V24`, `98` base tables**. `V1`–`V24` migrations remain unchanged.

---

## 13. Remaining Defects, Limitations and Deferred Gates

- `OBS-97B1-01`: Production-scale queue & readiness profiling remains open as a deployment/Module 9.8 gate.
- `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`.
- `EXT-07-01` (`0/6` actual university export verification) and `EXT-07-02` (SPPU conversion contradiction blocker).
- Module 9.8 mandatory closure gates: `IMPORT_OFFICIAL` end-to-end processing, integrated concurrency/recovery/fencing verification, remaining inherited-only Phase 09 verification, Shared Testing Dataset Stage 3, combined Phase 07–09 manual browser acceptance, and separately authorized `V24` persistent cutover.

---

## 14. Module 9.7 Closure Recommendation

**RECOMMENDED FOR MODULE 9.7 CLOSURE.** All 15 UI workflows (`UI-97-01`–`15`), all 8 backend read extensions (`BE-97-01`–`08`), and all `OBS-97A`/`OBS-97B1`–`B4` obligations are implemented, verified, and reconciled within approved scope.

---

## 15. Module 9.8 Readiness Verdict

**READY FOR MODULE 9.8** upon Owner approval of Module 9.7 closure.
