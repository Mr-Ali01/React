# Acadlytic — Module 9.2 Implementation Report v1.0

**Module:** 9.2 — Subject & Assessment Component Calculation Engine  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** IMPLEMENTATION COMPLETE — FOCUSED VERIFICATION PASS  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` remains untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Changed Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultSubjectCalculationService.java` | Deterministic, university-independent Subject & assessment-component calculation engine supporting `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, and `IMPORT_AND_VERIFY`, exact `BigDecimal` arithmetic, fail-closed rule checks, and separate official/calculated/effective provenance. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultSubjectCalculationUnitTest.java` | 6 focused unit tests with independently derived expected values covering positive, negative, boundary, fractional precision, component failure, non-credit, exceptional statuses, partial publication, discrepancy dispositions, and contradictory rule blocking. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultSubjectCalculationIntegrationTest.java` | End-to-end persistence integration test on disposable MySQL `8.4.0` (`127.0.0.1:33371`, `V24`, `98` tables) persisting `result_subject_outcome` and `result_component_outcome` via `ResultProcessingFoundationRepository`. |
| `docs/09-phase/Acadlytic_Module_9.2_Implementation_Report_v1.0.md` | This implementation & verification report. |

`V1`–`V24` Flyway migrations, Phase 09 feature gates (`false`), frontend, and Master Context remain untouched.

---

## 2. Implemented Calculation-Rule Matrix

| Rule / Feature | Supported Behavior | Fail-Closed Guard |
|---|---|---|
| `ADDITIVE_COMPONENTS` | Sums component marks (`intermediateRounding` applied if configured); sums component maxima when allocation max is null. | Missing required component or `evidenceStatus != VERIFIED` throws `422`. |
| `WEIGHTED_COMPONENTS` | Sums `componentMarks * componentWeight` (`BigDecimal`); preserves exact scale until `outputRounding`. | Missing weight/component or `evidenceStatus != VERIFIED` throws `422`. |
| `MARKS_PERCENTAGE` | `(marks * 100) / denominator` (`RoundingMode.HALF_UP`, scale 10 before rounding). | Zero or null denominator throws `INVALID_DENOMINATOR`. |
| `LINEAR_OFFSET` | `marks * factor + offset` (`BigDecimal`). | `evidenceStatus != VERIFIED` (`CONTRADICTORY`/`UNVERIFIED`, e.g. `EXT-07-02`) fails closed. |
| `CONDITIONAL_RANGES` | Piecewise inclusive/exclusive interval lookup. | Unmatched value throws `CONDITIONAL_BAND_UNMATCHED`. |
| Mandatory Component Passing | Evaluates each `component.required()` against `passThreshold`; `CreditRule.BOTH` / `REQUIRED_COMPONENTS_PASS` blocks `PASS` even when total exceeds `aggregatePass`. | `COMPONENT_MARKS_BELOW_MIN` / `COMPONENT_MARKS_EXCEED_MAX` fail closed. |
| Grade Bands & Aliases | Inclusive/exclusive band lookup on `MARKS` or `PERCENTAGE`; normalizes `GradeAlias` on official grades. | Unmatched band throws `GRADE_BAND_NOT_MATCHED`. |
| Credits & Non-Credit | Separately tracks `assignedCredits`, `earnedCredits`, `eligibleCredits`; `NON_CREDIT` & `NO_CREDIT` yield `0` earned/eligible credits. | — |
| Exceptional Statuses | Distinct `ZERO` (numeric `0`) vs `ABSENT`/`WITHHELD`/`INCOMPLETE`/`PENDING`/`NOT_APPLICABLE` without silent coercion. | Unconfigured status throws `UNKNOWN_EXCEPTIONAL_STATUS`. |
| `IMPORT_AND_VERIFY` | Preserves `official_*` and `calculated_*` side-by-side; resolves `effective_*` only via verified `result_policy_processing_rule` (`ACCEPTABLE_WITHIN_TOLERANCE`, `REVIEW_REQUIRED`, `BLOCKING`). | Missing/unverified `result_policy_processing_rule` throws `422`. |
| `PARTIAL` Publication | Unpublished Subjects return `covered=false` (`UNPUBLISHED_SKIPPED`) without `FAIL`. | — |

---

## 3. Independent Expected-vs-Observed Verification Results

| Scenario | Independent Expected Outcome | Observed Test Outcome |
|---|---|---|
| Additive fractional precision (`24.335 + 55.665`) | Total `80.00`, Grade `O` (inclusive lower `80`), GP `10.00`, `PASS`, Credits `4/4/4` | **EXACT MATCH** (`additiveComponents_fractionalPrecision_andBoundaryGrade`) |
| Weighted components (`25*0.4 + 55.555*0.6`) | `10.00 + 33.3330 = 43.3330` -> output `43.33`, `PASS`, GP `7.00` | **EXACT MATCH** (`weightedComponents_fractionalPrecision_andIntermediateRounding`) |
| Mandatory component failure (`INT=30`, `EXT=27 < 28`, total `57 >= 40`) | `FAIL`, Assigned `4`, Earned `0`, Eligible `4` | **EXACT MATCH** (`mandatoryComponentFailure_overridesTotalAboveAggregatePass`) |
| `NON_CREDIT`, explicit `0`, and `ABSENT` (`AB`) | `NON_CREDIT`: `PASS` with `0` credits; `0+0`: `0.00` `FAIL`; `AB`: `null` marks, outcome `AB` | **EXACT MATCH** (`nonCreditSubject_andExceptionalStatuses_andZeroMarksDistinction`) |
| `PARTIAL` unpublished & `CONTRADICTORY` rule (`EXT-07-02`) | Unpublished skipped (`covered=false`); `CONTRADICTORY` throws `AppException` | **EXACT MATCH** (`partialPublication_unpublishedSubjectSkipped_andContradictoryRuleFailsClosed`) |
| `IMPORT_AND_VERIFY` (`70.04` vs `70.00`, alias `A+ -> A`) | `tol=0.05`: `ACCEPTABLE`, `effective=70.04`, grade `A`; `tol=0.01`: `REVIEW_REQUIRED`, `effective=null` | **EXACT MATCH** (`importOfficial_andImportAndVerifyDiscrepancyDispositions`) |
| `V24` MySQL `8.4.0` persistence (`25.5 + 56.5 = 82.00`) | `82.00`, `O`, GP `10.00`, Earned `4`, `2` `result_component_outcome` rows | **EXACT MATCH** (`ResultSubjectCalculationIntegrationTest`) |

---

## 4. Research Traceability & Exact Test Commands

- **Traceability:** `BD-09-04`, `05`, `06`, `07`, `08`, `10`, `11`, `15`, `16`, `24`; `IG-09-02`, `04`, `08`, `09`, `10`, `13`; `RC-02`, `12`, `13`, `15`, `17`, `18`, `20`–`26`; `RI-02`, `08`, `13`, `22`, `25`; `RA-08`, `09`.
- **Commands & Outcomes:**
  1. `mvn -B -Dtest=ResultSubjectCalculationUnitTest test`: **6 / 6 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `9.444s`).
  2. `mvn -B -Dtest=ResultSubjectCalculationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`: **1 / 1 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `45.338s`).
  3. Essential Module 9.1 regression (`ResultProcessingFoundationIntegrationTest`): **5 / 5 PASS** (established on unchanged Module 9.1 code).

---

## 5. Preserved Limitations & Downstream Dependencies

- **Preserved Limitations:** `EXT-07-01` (`0/6` university export certification), `EXT-07-02` (SPPU contradictory conversion blocked), `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11` (Module 9.4), `DV-09-01`–`03`.
- **Downstream Dependencies:** Module **9.4** (Effective Attempt Selection & `DV-08-11`) -> Module **9.3** (Semester & Cumulative Aggregates) -> Module **9.5** (Processing Orchestration).
