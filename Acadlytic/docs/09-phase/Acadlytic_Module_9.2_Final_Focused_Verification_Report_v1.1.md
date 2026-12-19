# Acadlytic — Module 9.2 Final Focused Verification Report v1.1

**Module:** 9.2 — Subject & Assessment Component Calculation Engine  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Verdict:** **VERIFIED & READY FOR MODULE 9.2 OWNER APPROVAL**  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Individual `OBS-92-01`–`06` Disposition Matrix

| Obs ID | Finding & Requirement | Disposition | Code & Independent Expected-vs-Observed Evidence |
|---|---|---|---|
| **`OBS-92-01`** | Policy-defined intermediate & output rounding; remove hardcoded `HALF_UP`/scale-10 percentage rounding; non-terminating division & `DECIMAL(24,10)` overflow protection | **CORRECTED & VERIFIED** | Removed hardcoded `divide(..., 10, RoundingMode.HALF_UP)` in `ResultSubjectCalculationService`; added `divideWithPolicyRounding` (uses `intermediateRounding`, exact terminating division, or `MathContext.DECIMAL128` when `outputRounding` is configured; fails closed with `NON_TERMINATING_DIVISION_WITHOUT_ROUNDING_POLICY` if neither is configured) and `checkDecimalBounds` (`DECIMAL(24,10)` max `99999999999999.9999999999`). Verified by `obs92_01_02_03_nonTerminatingDivision_creditRules_invalidInput_andAmbiguousGradeBand` (`20/30` with `FLOOR(2)` = `66.66%` -> `A`, no-rounding -> `AppException`). |
| **`OBS-92-02`** | Distinguish valid academic failure below component threshold from invalid numeric input; verify all `CreditRule` variants & explicit `creditRule` | **CORRECTED & VERIFIED** | Negative/below-minimum input (`-1 < min=0`) throws `COMPONENT_MARKS_BELOW_MIN`; valid marks below `passThreshold` (`10 < 12` or `27 < 28`) yield `FAIL` with `earnedCredits=0`; `creditRule == null` now fails closed (`CREDIT_RULE_MISSING`); `OVERALL_PASS`, `BOTH`, `NON_CREDIT` verified in `obs92_01_02_03...`, `mandatoryComponentFailure_overridesTotalAboveAggregatePass`, and `nonCreditSubject...`. |
| **`OBS-92-03`** | Reconcile subject-level calculation families, component weights, authoritative maxima, grade-band ambiguity/boundaries, evidence-status guards & unsupported-rule rejection | **CORRECTED & VERIFIED** | Updated `matchGradeBand` to collect all matching bands and fail closed (`AMBIGUOUS_GRADE_BAND_MATCH`) on overlaps; verified `ADDITIVE_COMPONENTS`, `WEIGHTED_COMPONENTS`, `MARKS_PERCENTAGE`, inclusive/exclusive band boundaries (`80.00 -> O`), `CONTRADICTORY` rule fail-closed (`EXT-07-02`), and `UNSUPPORTED_SUBJECT_RULE_FAMILY` guard for aggregate-level families. |
| **`OBS-92-04`** | Distinct `BLANK`, `ZERO`, `ABSENT`, `WITHHELD`, `INCOMPLETE`, `PENDING`, `NOT_APPLICABLE`, and unpublished states without silent coercion | **CORRECTED & VERIFIED** | Restricted Subject-level exceptional propagation to `required` components (so optional `NOT_APPLICABLE` never coerces the Subject); verified explicit `0 + 0 -> 0.00 FAIL` (`exceptionalStatus=null`), `AB -> marks=null, outcome=AB`, and `PARTIAL` unpublished -> `covered=false` (`UNPUBLISHED_SKIPPED`). |
| **`OBS-92-05`** | Sealed processing-rule authorization (`state == SEALED`, `evidenceStatus == VERIFIED`), exact discrepancy tolerance/disposition, `REVIEW_REQUIRED`/`BLOCKING` never publish effective outcomes | **CORRECTED & VERIFIED** | Added `state != ProcessingRuleState.SEALED` fail-closed check (`POLICY_PROCESSING_RULE_UNVERIFIED_OR_UNSEALED`) and ensured `discrepancyBlocking == true` clears `effectiveMarks` & `effectiveOutcome` on **both** Subject and Component commands (`importOfficial_andImportAndVerifyDiscrepancyDispositions`). |
| **`OBS-92-06`** | Historical allocation, electives, pinned policy, correction overlays, `FULL`/`PARTIAL`/`AMENDED` coverage & immutable provenance | **VERIFIED** | Verified `EffectiveObservationView` (`!excluded`), `SubjectAllocationContext` historical allocation/credits, `ResultSubjectCalculationIntegrationTest` reading `V19`/`V23`/`V24` fixtures on `33371` and persisting `result_subject_outcome` + `result_component_outcome`. Downstream orchestration remains deferred to Module `9.5`. |

---

## 2. Changed Files in Verification / Correction Round

- `backend/src/main/java/com/acadlytic/modules/results/service/ResultSubjectCalculationService.java`
- `backend/src/test/java/com/acadlytic/modules/results/ResultSubjectCalculationUnitTest.java`
- `docs/09-phase/Acadlytic_Module_9.2_Final_Focused_Verification_Report_v1.1.md` (this report)

`V1`–`V24` SQL migrations, Module 9.1 Java files, Phase 09 feature gates (`false`), frontend, and Master Context remain untouched.

---

## 3. Exact Test Outcomes (Newly Executed vs Reused Baselines)

- **Newly Executed Post-Correction:**
  1. `mvn -B -Dtest=ResultSubjectCalculationUnitTest test`: **7 / 7 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `8.797s`).
  2. `mvn -B -Dtest=ResultSubjectCalculationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`: **1 / 1 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `48.845s`).
- **Reused Valid Baseline (Unchanged Module 9.1 Code):**
  3. `ResultProcessingFoundationIntegrationTest`: **5 / 5 PASS** (`0` failures, `0` errors, `0` skipped).
- **Combined Module 9.1–9.2 Verification:** **13 / 13 PASS** (`8/8` newly executed + `5/5` reused baseline).

---

## 4. Preserved Limitations & Readiness

- Preserved: `EXT-07-01` (`0/6` university exports), `EXT-07-02` (SPPU blocker), `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11` (Module `9.4`), `DV-09-01`–`03`, and disabled Phase 09 feature gates on persistent `V23`.
- **Module 9.4 Readiness:** Ready for Module `9.4` authorization (`9.1 -> 9.2 -> 9.4 -> 9.3 -> 9.5 -> 9.6 -> 9.7 -> 9.8`).
