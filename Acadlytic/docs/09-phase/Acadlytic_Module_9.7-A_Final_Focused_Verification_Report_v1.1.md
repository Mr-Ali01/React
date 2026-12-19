# Acadlytic — Module 9.7-A Final Focused Verification Report v1.1

**Date:** 2026-12-19  
**Phase:** 09 — Result Processing & Calculation  
**Module:** 9.7-A — Backend Read-Only API Extensions (`BE-97-01`–`08`)  
**Repository:** `C:\React\Acadlytic`  
**Verification Verdict:** **PASS — READY FOR STAGE 9.7-B1 (PENDING OWNER APPROVAL)**

---

## 1. Executive Summary

This report documents the consolidated, strictly limited final focused verification and minimal correction round for **Module 9.7-A — Backend Read-Only API Extensions** (`OBS-97A-01`–`06`) prior to Stage 9.7-B1.

All six observations (`OBS-97A-01`–`06`) were inspected against the approved Module 9.7 Functional Working Flow v1.0, Module 9.7 Consolidated Frontend Specification v1.0, Phase 09 Technical Implementation Plan v1.1, and approved Modules 9.1–9.6 verification baselines. Targeted minimal corrections were applied and verified against an isolated Flyway `V24` schema (`98` base tables) on the owner-managed disposable MySQL `8.4.0` instance (`127.0.0.1:33371`).

- **Newly Executed Focused Tests:** `6/6 PASS` (`ResultStage97AReadApiIntegrationTest`: `3/3`, `ResultProcessingOrchestrationIntegrationTest`: `2/2`, `ResultRecalculationIntegrationTest`: `1/1`).
- **Persistent Database:** Untouched at `127.0.0.1:3306/acadlytic` (`Flyway V23`, `83` base tables).
- **Feature Gates:** `app.results.processing.enabled=false` and `app.results.records.enabled=false` remain disabled in default runtime configuration (`v23FeatureDisabledCompatibility_startsCleanlyWithoutPhase09Controllers` PASS).

---

## 2. Observation Dispositions (`OBS-97A-01`–`06`)

| Observation | Scope | Finding & Disposition | Status |
| :--- | :--- | :--- | :--- |
| **OBS-97A-01** | `BE-97-06` Semester Results Publication Filter (`UI-97-10`) | `ResultRecordsController.listSemesters` lacked `publicationReleaseId`. Added `@RequestParam(required = false) @Positive Long publicationReleaseId` to `ResultRecordsController.listSemesters`, `ResultRecordsService.listSemesterResults`, and `ResultRecordsRepository.listSemesterResults` / `countSemesterResults`, preserving tenant isolation (`college_id`), historical publication release joins, and accurate pagination counts. | **CORRECTED & VERIFIED** |
| **OBS-97A-02** | Authoritative Effective Record Integrity (`BE-97-04`–`07`) | Updated `ResultRecordsRepository` (`listStudentResults`, `listSemesterResults`, `listProcessedSemesterTabs`, `listEffectiveSemesterMetricsForRevision`, `buildSemesterDetail`) to exclude `SUPERSEDED`/`CANCELLED` revisions, join `result_effective_semester_aggregate`, exclude unresolved discrepancies from effective semester metrics, and prefer persisted `result_effective_contribution` rows (`BEST_ELIGIBLE`/`LATEST_ELIGIBLE` & `DV-08-11`) before falling back to `lineage.revisionId()`. | **CORRECTED & VERIFIED** |
| **OBS-97A-03** | Processing Queue Live Readiness (`BE-97-01`) | Updated `ResultProcessingOrchestratorService.listEligiblePartitions` so `READY_FOR_PROCESSING` rows are checked read-only against `readinessService.computeLiveDependencyDigest(collegeId, row.candidateId(), row.partitionKey())`. Drifted rows are excluded from `READY_FOR_PROCESSING` results and `totalElements` is adjusted accordingly. | **CORRECTED & VERIFIED** |
| **OBS-97A-04** | Discrepancy Read Eligibility Parity (`BE-97-02`–`03`) | Updated `ResultProcessingFoundationRepository` (`listDiscrepancyQueue`, `countDiscrepancyQueue`, `findDiscrepancyDetail`, `computeNonReviewableReason`) to enforce subject-level `REVIEW_REQUIRED` presence and `!BLOCKING` absence alongside revision-level `discrepancy_state`, `finality_state`, effective-revision check, and `SEALED`/`VERIFIED` processing-rule checks. | **CORRECTED & VERIFIED** |
| **OBS-97A-05** | Enriched Recalculation Run Detail (`BE-97-08`) | Added `List<RecalculationAggregateDeltaView> cumulativeAggregateDeltas` to `RecalculationRevisionOutcomeView` in `ResultRecalculationDtos.java` and populated `beforeCumAggs` / `afterCumAggs` via `findCumulativeAggregateMapByRevision` (`result_cumulative_aggregate` by `college_id` and `source_revision_id`). Verified earlier run immutability and empty `revisions` for `FAILED` runs. | **CORRECTED & VERIFIED** |
| **OBS-97A-06** | Read-Only Integrity, Security & Compatibility | Verified zero business-table mutations (`result_authoritative_revision`, `result_effective_contribution`, `result_processing_request`, `result_recalculation_run`) across all `BE-97-01`–`08` read calls, `SUPER_ADMIN` `403` enforcement, cross-tenant `404` isolation, leading-zero Hall Ticket preservation (`"009701"`, `"009702"`), and `V23` feature-disabled startup compatibility. | **VERIFIED** |

---

## 3. Minimal Corrections & Changed Files

1. [ResultRecordsController.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/controller/ResultRecordsController.java) — Added optional `@Positive Long publicationReleaseId` request parameter to `GET /api/v1/college/results/records/semesters`.
2. [ResultRecordsService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/service/ResultRecordsService.java) — Forwarded `publicationReleaseId` to `ResultRecordsRepository.listSemesterResults` / `countSemesterResults`.
3. [ResultRecordsRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/repository/ResultRecordsRepository.java) — Added `publicationReleaseId` filtering, excluded `SUPERSEDED`/`CANCELLED` revisions, enforced `result_effective_semester_aggregate` / non-unresolved-discrepancy filtering, and prioritized `result_effective_contribution` in `buildSemesterDetail`.
4. [ResultProcessingOrchestratorService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/service/ResultProcessingOrchestratorService.java) — Added read-only `computeLiveDependencyDigest` drift filtering for `READY_FOR_PROCESSING` queue queries.
5. [ResultRecalculationDtos.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/dto/ResultRecalculationDtos.java) — Added `cumulativeAggregateDeltas` to `RecalculationRevisionOutcomeView`.
6. [ResultProcessingFoundationRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java) — Enforced subject-level `REVIEW_REQUIRED` / `!BLOCKING` parity in discrepancy queue/detail and populated `cumulativeAggregateDeltas` in `listRecalculationRunRevisions`.
7. [ResultStage97AReadApiIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultStage97AReadApiIntegrationTest.java) — Updated `listSemesters` call signatures and added `obs97A_focusedVerificationAssertions` covering `OBS-97A-01`–`06`.

---

## 4. Updated `BE-97-01`–`08` API Contracts

| Endpoint ID | HTTP Method & Path | Key Request / Filter Params | Authoritative Behavior Verified |
| :--- | :--- | :--- | :--- |
| **BE-97-01** | `GET /api/v1/college/results/processing/eligible-partitions` | `readinessState`, `academicYearId`, `courseId`, `batchId`, `semesterId`, `examContextId`, `publicationReleaseId`, `search`, `page`, `size` | Live dependency-digest check excludes drifted `READY_FOR_PROCESSING` rows and adjusts `totalElements`. |
| **BE-97-02** | `GET /api/v1/college/results/processing/discrepancies/queue` | `discrepancyState`, `courseId`, `semesterId`, `reviewableOnly`, `search`, `page`, `size` | `reviewableOnly` and `reviewable` flag enforce revision + subject-level `REVIEW_REQUIRED` & `!BLOCKING` + `SEALED`/`VERIFIED` rule parity. |
| **BE-97-03** | `GET /api/v1/college/results/processing/discrepancies/{revisionId}` | Path `revisionId` | Returns `DiscrepancyDetailView` with subject/component official vs calculated deltas and accurate `reviewable` / `nonReviewableReason`. |
| **BE-97-04** | `GET /api/v1/college/results/records/students` | `courseId`, `batchId`, `semesterId`, `search`, `page`, `size` | Excludes unprocessed staged candidates and `SUPERSEDED`/`CANCELLED` revisions; preserves leading-zero Hall Tickets. |
| **BE-97-05** | `GET /api/v1/college/results/records/students/{enrollmentId}` | Path `enrollmentId`, `semesterId` | Uses persisted `result_effective_contribution` and `result_effective_semester_aggregate`; does not fabricate unconfigured cumulative metrics. |
| **BE-97-06** | `GET /api/v1/college/results/records/semesters` | `academicYearId`, `courseId`, `batchId`, `semesterId`, `examContextId`, **`publicationReleaseId`**, `search`, `page`, `size` | Filters by historical `publicationReleaseId`, excludes `SUPERSEDED`/`CANCELLED` revisions, and returns accurate paginated counts. |
| **BE-97-07** | `GET /api/v1/college/results/records/students/{enrollmentId}/attempts` | Path `enrollmentId`, `semesterId` | Returns attempt revisions (`R1->R2`) and persisted `result_effective_contribution` pointers. |
| **BE-97-08** | `GET /api/v1/college/results/recalculation/runs/{runId}` | Path `runId` | Returns `RecalculationRunDetailView` with intent, subject deltas, semester aggregate deltas, and `cumulativeAggregateDeltas`; `FAILED` runs return empty `revisions`. |

---

## 5. Independent Expected-vs-Observed Verification Evidence

| Test Case / Assertion | Expected Outcome | Observed Outcome |
| :--- | :--- | :--- |
| `BE-97-06` `publicationReleaseId` filter (`OBS-97A-01`) | Matching `relId` returns non-empty matching semester attempt rows; non-matching `relId + 99999` returns `0` rows. | **PASS** — `byRel.items()` non-empty; `noRel.items()` empty. |
| Effective contribution & exclusion (`OBS-97A-02`) | `attemptHistory` exposes `result_effective_contribution` rows; `studentDetail` excludes `revBlockedId` / `SUPERSEDED` revisions. | **PASS** — `effectiveContributions` non-empty; selected `revisionId != revBlockedId`. |
| Live dependency drift (`OBS-97A-03`) | Mutating `result_observation.normalized_decimal` without updating `result_partition_readiness` excludes `009702` from `READY_FOR_PROCESSING` with `totalElements == 0`. | **PASS** — `drifted.items()` empty and `totalElements() == 0`. |
| Subject-level `BLOCKING` disposition (`OBS-97A-04`) | Setting subject `discrepancy_disposition = 'BLOCKING'` on `revReviewableId` sets `reviewable=false`, includes `"BLOCKING"` in `nonReviewableReason`, and excludes it from `reviewableOnly=true` queue. | **PASS** — `blkSubjDetail.reviewable() == false`, reason contains `"BLOCKING"`, excluded from `revOnly`. |
| Recalculation cumulative deltas & `FAILED` run (`OBS-97A-05`) | `RecalculationRevisionOutcomeView.cumulativeAggregateDeltas()` is non-null; `FAILED` run returns `status == FAILED` and empty `revisions`. | **PASS** — `cumulativeAggregateDeltas()` non-null; `failedDetail.run().status() == FAILED` and `revisions()` empty. |
| Zero business writes & security (`OBS-97A-06`) | Row counts in `result_authoritative_revision`, `result_effective_contribution`, `result_processing_request`, `result_recalculation_run` remain unchanged across all 8 GET calls; `SUPER_ADMIN` gets `403`; cross-tenant gets `404`; `V23` feature-disabled startup loads zero Phase 09 controllers. | **PASS** — All counts identical; `403`/`404` enforced; `disabledCtx` starts cleanly with 0 Phase 09 controllers. |

---

## 6. Test Execution Summary

### 6.1 Newly Executed Focused Tests (Post-Correction)

Command executed against owner-managed disposable MySQL `8.4.0` (`127.0.0.1:33371`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`):

```powershell
mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultStage97AReadApiIntegrationTest,ResultProcessingOrchestrationIntegrationTest,ResultRecalculationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"
```

| Test Class | Tests Run | Failures | Errors | Skipped | Elapsed | Result |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| `ResultProcessingOrchestrationIntegrationTest` | 2 | 0 | 0 | 0 | 90.07 s | **PASS** |
| `ResultRecalculationIntegrationTest` | 1 | 0 | 0 | 0 | 42.41 s | **PASS** |
| `ResultStage97AReadApiIntegrationTest` | 3 | 0 | 0 | 0 | 59.92 s | **PASS** |
| **Newly Executed Total** | **6** | **0** | **0** | **0** | **3m 30s** | **6/6 PASS** |

### 6.2 Reused Phase 09 Baselines (Not Re-Executed Here)

Reported separately without double-counting:
- Module 9.1–9.6 approved focused verification baselines remain preserved (`Module 9.1`: `8/8`, `Module 9.2`: `8/8`, `Module 9.4`: `9/9`, `Module 9.3`: `12/12`, `Module 9.5` Addendum v1.2: `13/13`, `Module 9.6`: `8/8`).

---

## 7. Preserved Limitations, Baselines & Stage 9.7-B1 Readiness

- **Database Baselines:** Persistent local database `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23`, `83` base tables**. Isolated verification databases run on **Flyway `V24`, `98` base tables** with `V1`–`V24` unchanged.
- **Disabled Feature Gates:** `app.results.processing.enabled=false` and `app.results.records.enabled=false` remain disabled in default configuration.
- **Preserved Governance & Closure Gates:** `EXT-07-01`–`02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`, and Module 9.8 consolidated verification / Shared Testing Dataset Stage 3 closure gates remain preserved.
- **Frontend Scope:** No frontend production files were modified in Module 9.7-A.

**Verdict:** Module 9.7-A (`BE-97-01`–`08`) passes all final focused verification checks (`OBS-97A-01`–`06`) and is **READY FOR STAGE 9.7-B1** upon Owner approval.
