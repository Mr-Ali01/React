# Acadlytic — Module 9.3 Implementation Report v1.0

**Module:** 9.3 — Semester & Cumulative Calculation Engine  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** IMPLEMENTATION COMPLETE — FOCUSED VERIFICATION PASS  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` remains untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Changed Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | Added `nextCumulativeSnapshotSeq`, `findEffectiveSemesterAggregatePointer`, `updateEffectiveSemesterAggregate`, `findEffectiveCumulativeAggregatePointer`, `updateEffectiveCumulativeAggregate`, and `listEffectiveContributionsUpToSemester` (`EffectiveContributionDetailRow`). |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultAggregateCalculationService.java` | Deterministic, university-independent Semester & Cumulative calculation engine supporting `WEIGHTED_GRADE_POINTS`, `WEIGHTED_MARKS`, `MARKS_PERCENTAGE`, `LINEAR_OFFSET`, `CONDITIONAL_RANGES`, credit totals, `IMPORT_OFFICIAL`/`CALCULATE_FROM_DATA`/`IMPORT_AND_VERIFY`, and transactional `V24` persistence. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultAggregateCalculationUnitTest.java` | 4 focused unit tests with independently derived expected outcomes. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultAggregateCalculationIntegrationTest.java` | End-to-end MySQL `8.4.0` (`33371`, `V24`, `98` tables) integration test persisting Semester + Cumulative aggregates, effective pointers, and cross-tenant isolation. |
| `docs/09-phase/Acadlytic_Module_9.3_Implementation_Report_v1.0.md` | This implementation & verification report. |

`V1`–`V24` Flyway migrations, Phase 09 feature gates (`false`), frontend, and Master Context remain untouched.

---

## 2. Supported Aggregate Calculation-Rule Matrix & Formulas

| Metric / Family | Actual Formula & Policy Source | Fail-Closed Guard |
|---|---|---|
| `SGPA` / `GPA` / `CGPA` (`WEIGHTED_GRADE_POINTS`) | $\frac{\sum (\text{effectiveGradePoints}_i \times \text{effectiveEligibleCredits}_i)}{\sum \text{effectiveEligibleCredits}_i}$ across resolved `result_effective_contribution` rows (`NON_CREDIT` excluded; failed credit-eligible subjects included in denominator with `GP=0`). `CGPA` never averages Semester SGPAs. | Zero/non-positive denominator throws `ZERO_OR_INVALID_AGGREGATE_DENOMINATOR`. |
| `WAM` (`WEIGHTED_MARKS`) | $\frac{\sum (\text{effectiveMarks}_i \times \text{effectiveEligibleCredits}_i)}{\sum \text{effectiveEligibleCredits}_i}$. | Missing marks or zero denominator fails closed. |
| `PERCENTAGE` (`MARKS_PERCENTAGE`) | $\frac{\sum \text{effectiveMarks}_i \times 100}{\text{denominator}}$ (`params.denominator()` or $\sum \text{maxMarks}_i$). | Zero/missing denominator fails closed. |
| `LINEAR_OFFSET` / `CONDITIONAL_RANGES` | Multi-pass dependency evaluation (`input * factor + offset` or piecewise band) strictly when `evidenceStatus == VERIFIED`. | `UNVERIFIED` / `CONTRADICTORY` (`EXT-07-02` SPPU) fails closed. |
| Credit Totals | Separate sums of `effectiveAssignedCredits`, `effectiveEarnedCredits`, `effectiveEligibleCredits`. | — |

---

## 3. Observation Gate Dispositions (`DV-09-04`, `DV-09-06`, `DV-09-07`, `DV-09-08`, `DV-08-11`)

- **`DV-09-04` (Exact Arithmetic & Rounding):** Intermediate sums preserve exact `BigDecimal`; division uses `intermediateRounding`, exact terminating division, or `MathContext.DECIMAL128` when `outputRounding` is configured (failing closed with `NON_TERMINATING_DIVISION_WITHOUT_ROUNDING_POLICY` when neither is configured); `outputRounding` applied once at output stage; `checkDecimalBounds` enforces `DECIMAL(24,10)`.
- **`DV-09-07` (Live Contribution Revalidation):** `revalidateContributions` re-checks `finalityState`, `revisionDiscrepancyState`, `subjectDiscrepancyDisposition`, and `effectiveOutcome` (`WITHHELD`/`PENDING`/`INCOMPLETE`) before every aggregation.
- **`DV-09-08` (Historical Policy Compatibility):** Cross-semester cumulative aggregation verifies compatible `policyVersionId` sets and fails closed (`INCOMPATIBLE_HISTORICAL_POLICY_SCALES`) on incompatible combinations.
- **`DV-08-11` (Single Canonical Contribution):** Rejects duplicate `(semesterId, canonicalCurriculumSubjectId)` contributions (`DUPLICATE_CANONICAL_CONTRIBUTION_IN_AGGREGATE`, `409`).
- **`DV-09-06` (Discrepancy Blocking):** Under `IMPORT_AND_VERIFY`, `REVIEW_REQUIRED` / `BLOCKING` sets `effectiveValue = null`, `finalityState = PROVISIONAL`, and suppresses effective aggregate pointer updates.

---

## 4. Independent Expected-vs-Observed Outcomes & Test Evidence

- **Independent Truth Checks (`ResultAggregateCalculationUnitTest`, 4 / 4 PASS):**
  - Sem 1 (`4*9 + 3*8 = 60 / 7 = 8.5714... -> 8.57`, `NON_CREDIT` `0` cr excluded), Sem 2 (`6*7 + 2*0 = 42 / 8 = 5.25`), Cumulative `CGPA = (60 + 42) / (7 + 8) = 102 / 15 = 6.80` (vs naive average `6.91`), `WAM = 984 / 15 = 65.60`, `EARNED_CREDITS = 13.00`, `ELIGIBLE_CREDITS = 15.00`: **EXACT MATCH**.
  - Non-terminating division without rounding (`60/7`), zero denominator (`NON_CREDIT` only), cancelled contribution (`DV-09-07`), duplicate subject (`DV-08-11`), incompatible policy (`DV-09-08`), `PARTIAL` + `REVIEW_REQUIRED` (`DV-09-06`), and `CONTRADICTORY` rule (`EXT-07-02`): **ALL VERIFIED**.
- **Integration Test (`ResultAggregateCalculationIntegrationTest`, 1 / 1 PASS on `33371`):**
  - Verified Sem 1 `SGPA = 9.00`, Cumulative `CGPA = 7.80`, `result_effective_semester_aggregate` + `result_effective_cumulative_aggregate` pointers, and cross-tenant rejection (`College B` -> `AppException`).
- **Commands & Results:**
  - **Newly Executed:** `mvn -B -Dtest=ResultAggregateCalculationUnitTest test` (**4 / 4 PASS**, `BUILD SUCCESS` in `36.223s`); `mvn -B -Dtest=ResultAggregateCalculationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test` (**1 / 1 PASS**, `BUILD SUCCESS` in `41.234s`).
  - **Reused Valid Baselines (Unchanged 9.1/9.2/9.4 Services):** `ResultProcessingFoundationIntegrationTest` (**5 / 5 PASS**), `ResultSubjectCalculationUnitTest` (**7 / 7 PASS**), `ResultSubjectCalculationIntegrationTest` (**1 / 1 PASS**), `ResultEffectiveAttemptSelectionUnitTest` (**5 / 5 PASS**), `ResultEffectiveAttemptSelectionIntegrationTest` (**1 / 1 PASS**).
- **Traceability:** `BD-09-04`, `05`, `07`–`11`, `14`–`16`, `24`; `IG-09-02`, `04`, `06`–`10`, `13`, `20`; `RC-02`, `12`–`18`, `21`, `23`; `RI-05`, `13`, `14`, `22`, `25`; `RA-05`, `07`, `09`, `11`, `12`.

---

## 5. Preserved Limitations & Module 9.5 Readiness

- **Preserved Limitations:** `EXT-07-01` (`0/6`), `EXT-07-02` (SPPU blocker), `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-09-01`–`03`, `DV-09-05`, disabled Phase 09 feature gates on persistent `V23`.
- **Module 9.5 Readiness:** **READY** (`9.1 -> 9.2 -> 9.4 -> 9.3` calculation & selection core complete).
