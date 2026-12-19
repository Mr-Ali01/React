# Acadlytic — Module 9.4 Final Focused Verification Report v1.1

**Module:** 9.4 — Effective Examination Attempt Selection  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Verdict:** **VERIFIED & READY FOR MODULE 9.4 OWNER APPROVAL**  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Individual `OBS-94-01`–`06` Disposition Matrix

| Obs ID | Finding & Requirement | Disposition | Code & Independent Expected-vs-Observed Evidence |
|---|---|---|---|
| **`OBS-94-01`** | Verify `LATEST_ELIGIBLE`, `BEST_ELIGIBLE`, `ORIGINAL_ELIGIBLE`, `PASS` preference, marks vs grade-point ranking, comparable grading scales & deterministic tie-breaking | **CORRECTED & VERIFIED** | Added `maxMarks` to `AttemptCandidateRow` and `verifyComparableScales(...)` in `ResultEffectiveAttemptSelectionService` so comparing attempts with differing `maxMarks` (e.g., `80/100` vs `45/50`) or mixed marks-present/marks-absent under `BEST_ELIGIBLE` fails closed (`INCOMPARABLE_ATTEMPT_SCALES_FOR_BEST_SELECTION`). Verified in `obs94_01_02_incomparableScales_andNoFallbackToSupersededRevision` & `improvementAttempt_higherAndLowerScores_respectPolicyRule`. |
| **`OBS-94-02`** | Separate sittings vs amended publication revisions; preserve predecessor/carried-forward lineage; prevent unauthorized fallback to superseded revisions | **VERIFIED** | `evaluateSelectionPlan` inspects strictly the highest `revisionNumber` per `attemptId`; if `R2` is `CANCELLED`/`SUPERSEDED`/`REVIEW_REQUIRED`, `R1` never becomes effective via fallback. Verified in `obs94_01_02_incomparableScales_andNoFallbackToSupersededRevision` (`R1 FINAL` + `R2 CANCELLED` -> excluded, throws `422`). |
| **`OBS-94-03`** | Exact historically applicable sealed processing-rule & policy-version binding; prevent selection under unrelated/newer/silently rebound policy (`DV-09-02`) | **CORRECTED & VERIFIED** | Added `policyVersionId` to `AttemptCandidateRow` and fail-closed `POLICY_VERSION_MISMATCH` check in `selectAndPersistEffectiveContribution` when `winner.policyVersionId() != rule.policyVersionId()`. Verified in `ResultEffectiveAttemptSelectionIntegrationTest` (`wrongPvRule` -> `422`). |
| **`OBS-94-04`** | Lifecycle when outcome becomes blocked/cancelled/superseded/corrected; reconcile effective fields against unresolved discrepancies (`DV-09-06`) | **CORRECTED & VERIFIED** | Strengthened `checkEligibilityExclusion` to also exclude `WITHHELD`, `PENDING`, and `INCOMPLETE` outcomes (`NON_FINAL_OUTCOME_*`) alongside `CANCELLED`, `SUPERSEDED`, `BLOCKING`, and `REVIEW_REQUIRED`. Orchestration-level `DV-09-06` handling across batches remains preserved for Module `9.5`. |
| **`OBS-94-05`** | Directional equivalence, independent enrollments, canonical uniqueness, concurrent pointer updates, optimistic locking, replay safety & rollback (`DV-08-11`) | **VERIFIED** | Verified directional equivalence (`equivSubjA -> canonSubjA`), `UNCHANGED_REPLAY`, `1` `result_effective_contribution` row across `3` preserved attempts, independent enrollment isolation (`enrA2`), optimistic locking (`updateEffectiveContribution` with stale version returns `0`), and cross-tenant rejection in `ResultEffectiveAttemptSelectionIntegrationTest`. |
| **`OBS-94-06`** | Collect completed Module 9.1 regression & reconcile research + `DV-08-11`, `DV-09-02`, `DV-09-06` dispositions | **VERIFIED** | Module 9.1 regression (`ResultProcessingFoundationIntegrationTest`, `task-2680`) completed **5 / 5 PASS** (`BUILD SUCCESS` in `1m 52s`). All `DV-08-11`, `DV-09-02`, `DV-09-06` dispositions reconciled below. |

---

## 2. Observation Gate & Research Traceability Summary

- **`DV-08-11` (Duplicate Contribution Prevention):** Enforced by `result_effective_contribution` `UNIQUE` + composite FKs and `ResultEffectiveAttemptSelectionService` canonical upsert (`CREATED` / `UNCHANGED_REPLAY` / `UPDATED`). **CLOSED FOR MODULE 9.4** (orchestration integration in `9.5`).
- **`DV-09-02` (Sealed Rule & Policy-Version Binding):** Enforced via `SEALED` + `VERIFIED` + `policyVersionId` parity check. **VERIFIED FOR MODULE 9.4** (historical recalculation governance in `9.6`).
- **`DV-09-06` (Discrepancy Exclusion):** Unresolved `BLOCKING` / `REVIEW_REQUIRED` / `WITHHELD` / `PENDING` / `INCOMPLETE` candidates cannot become effective contributions. **VERIFIED FOR MODULE 9.4** (end-to-end discrepancy workflow preserved for `9.5`).
- **Preserved Downstream Gates:** `DV-09-01`, `DV-09-03`–`05`, `DV-08-04`, `EXT-07-01`, `EXT-07-02`.
- **Research Baseline:** `BD-09-04`, `12`–`17`, `24`; `IG-09-04`, `06`, `07`, `09`, `11`, `19`; `RC-12`, `13`, `16`, `18`, `23`; `RI-05`, `14`, `16`, `21`–`23`, `25`; `RA-04`–`08`, `11`, `12`.

---

## 3. Changed Files & Exact Test Outcomes

- **Changed Files:** `ResultProcessingFoundationRepository.java`, `ResultEffectiveAttemptSelectionService.java`, `ResultEffectiveAttemptSelectionUnitTest.java`, `ResultEffectiveAttemptSelectionIntegrationTest.java`, and this report (`V1`–`V24` migrations unchanged).
- **Newly Executed Post-Correction:**
  1. `mvn -B -Dtest=ResultEffectiveAttemptSelectionUnitTest test`: **5 / 5 PASS** (`BUILD SUCCESS` in `9.602s`).
  2. `mvn -B -Dtest=ResultEffectiveAttemptSelectionIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`: **1 / 1 PASS** (`BUILD SUCCESS` in `52.226s`).
- **Reused Valid Baselines:**
  3. `ResultProcessingFoundationIntegrationTest` (`task-2680`): **5 / 5 PASS**.
  4. `ResultSubjectCalculationUnitTest` (**7 / 7 PASS**) + `ResultSubjectCalculationIntegrationTest` (**1 / 1 PASS**) (Module 9.2 code unchanged).

---

## 4. Module 9.3 Readiness

**READY** for Module **9.3 — Semester & Cumulative Calculation Engine** (`9.1 -> 9.2 -> 9.4 -> 9.3` dependency satisfied).
