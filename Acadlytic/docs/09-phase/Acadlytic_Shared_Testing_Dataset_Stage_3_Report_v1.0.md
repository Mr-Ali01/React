# Acadlytic — Shared Testing Dataset Stage 3 Report v1.0

**Phase:** 09 — Result Processing & Calculation  
**Module:** 9.8 (Shared Testing Dataset Stage 3)  
**Baseline:** Schema `V24` (`98` base tables, isolated MySQL `8.4.0` on `127.0.0.1:33371`); Persistent DB untouched (`V23`, `83` base tables)  
**Git Baseline Preserved:** `ecaea55`

---

## 1. Stage 1 & Stage 2 Preservation

- Existing Stage 1 (`testing/shared-dataset/manifest.json`, `datasetVersion: 1.0.0`) and Stage 2 (`testing/shared-dataset/stage2_manifest.json`, `datasetVersion: 2.0.0`) artifacts remain **unmodified byte-for-byte**.
- `SharedDatasetStage1VerificationTest` (`3/3 PASS`) and `SharedDatasetStage2AndPhase08ClosureIntegrationTest` (`3/3 PASS`) continued to pass against `V24` without modification.

---

## 2. Stage 3 Dataset Artifacts Created

- [stage3_manifest.json](file:///C:/React/Acadlytic/testing/shared-dataset/stage3_manifest.json): `datasetVersion: 3.0.0`, `schemaBaseline: V24`, `stage3ScenarioCount: 28`, preserving `stage1` and `stage2` references.
- [stage3_processing_scenarios.json](file:///C:/React/Acadlytic/testing/shared-dataset/data/stage3_processing_scenarios.json): `28` deterministic processing and historical recalculation scenarios (`DS-P01` through `DS-P28`) covering:
  - `IMPORT_OFFICIAL` (`DS-P01`–`DS-P04`): official marks/grade/GP/credits/SGPA preservation without fabricated calculated values, missing required official metrics, exceptional statuses.
  - `CALCULATE_FROM_DATA` (`DS-P05`–`DS-P09`): component weights, `DECIMAL(24,10)` precision and policy rounding boundaries, `PASS_ONLY` vs `BOTH` credit rules, non-credit requirements, elective exclusions.
  - `IMPORT_AND_VERIFY` (`DS-P10`–`DS-P13`): within-tolerance auto-approval, `REVIEW_REQUIRED` unresolved effective outcome, `BLOCKING` non-waivable discrepancy, authorized discrepancy review (`APPROVE_OFFICIAL` / `APPROVE_CALCULATED`).
  - `ATTEMPT_SELECTION` (`DS-P14`–`DS-P17`): `LATEST_ELIGIBLE`, `BEST_ELIGIBLE` across Regular/Supplementary/Improvement, `ORIGINAL_ELIGIBLE`, `PARTIAL`/`AMENDED` release precedence and `DV-08-11` one-effective-contribution uniqueness.
  - `AGGREGATION` (`DS-P18`–`DS-P21`): credit-weighted `SGPA`, weighted `CGPA` across semesters (`(4*10 + 2*9) / 6 = 9.67`), senior-entry placement gaps, incompatible scale guards.
  - `GOVERNANCE_CONCURRENCY` (`DS-P22`–`DS-P24`): stale preview digest rejection, idempotent confirmation replay, `FOR UPDATE` claim-generation fencing and lease reclaim.
  - `HISTORICAL_RECALCULATION` (`DS-P25`–`DS-P28`): Owner-only `AUTHORIZED_POLICY_AMENDMENT` impact preview & confirmation, immutable `R1 -> R2` lineage, `COLLEGE_ADMIN`/`SUPER_ADMIN` exclusion, and `REV-97C-04` read-only GET immutability.

---

## 3. Direct vs. Equivalent Verification Coverage

| Scenario Group | Verification Method | Concrete Evidence |
| :--- | :--- | :--- |
| Manifest & `DS-P01`–`DS-P28` Schema | **Direct** | `SharedDatasetStage3AndPhase09ConsolidatedTest.stage3ManifestAndPreservationVerified` (`3/3 PASS` class) |
| `DS-P01`, `DS-P02` (`IMPORT_OFFICIAL` + `REV-97C-04` GET immutability) | **Direct** | `SharedDatasetStage3AndPhase09ConsolidatedTest.dsP01_P02_importOfficialEndToEnd_andRev97C04_readOnlyImmutability` (verified `0026BCA001`, `officialMarks=84`, `calculatedMarks=null`, `SGPA=8.75`, `effective_revision_id` unchanged after list/history GETs) |
| `DS-P15`, `DS-P19` (`BEST_ELIGIBLE` + weighted `CGPA=9.67` + `DV-08-11`) | **Direct (with explicit aggregate call)** | `SharedDatasetStage3AndPhase09ConsolidatedTest.dsP15_P19_bestEligibleAndWeightedCumulativeCgpa_andDv0811Uniqueness` (processing orchestrator produced `BEST_ELIGIBLE` Sem 2 `SGPA=9.00`; `ResultAggregateCalculationService.calculateAndPersistCumulativeAggregates` produced `CGPA=9.67` and `result_effective_contribution` count `= 1`) |
| `DS-P03`–`DS-P14`, `DS-P16`–`DS-P18`, `DS-P20`–`DS-P28` | **Equivalent Integration / Unit Coverage** | Covered by the 16 pre-existing Phase 07–09 test suites (`53/53 PASS` in isolated `V24` run), including `ResultSubjectCalculation*`, `ResultEffectiveAttemptSelection*`, `ResultAggregateCalculation*`, `ResultProcessingOrchestration*`, `ResultRecalculation*`, `ResultStage97AReadApiIntegrationTest`, `ResultValidationOrchestrationAndReadinessIntegrationTest`, and `ResultStagingIntegrationTest` |

---

## 4. Known Boundaries

- Persistent database (`127.0.0.1:3306/acadlytic`) remains untouched at `V23` (`83` base tables) with Phase 09 feature gates disabled (`app.results.processing.enabled=false`, `app.results.records.enabled=false`).
- `ResultProcessingOrchestratorService.confirm` currently invokes `calculateAndPersistSemesterAggregates`; cumulative `CGPA` persistence (`calculateAndPersistCumulativeAggregates`) is invoked via `ResultAggregateCalculationService` (and during historical recalculation).
- Combined Phase 07–09 Owner manual browser acceptance and `OBS-97B1-01` profiling gate remain deferred to Phase 09 Owner UAT / cutover authorization.
