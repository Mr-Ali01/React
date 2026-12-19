# Acadlytic — Module 9.4 Implementation Report v1.0

**Module:** 9.4 — Effective Examination Attempt Selection  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** IMPLEMENTATION COMPLETE — FOCUSED VERIFICATION PASS  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` remains untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Changed Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | Added `updateEffectiveContribution(...)` (optimistic version check) and `listAttemptCandidatesForSubject(...)` (`AttemptCandidateRow` joining `result_exam_attempt`, `result_exam_context`, `result_authoritative_revision`, `result_subject_outcome`). |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultEffectiveAttemptSelectionService.java` | Deterministic, university-independent effective attempt selection (`LATEST_ELIGIBLE`, `BEST_ELIGIBLE`, `ORIGINAL_ELIGIBLE`, `EXPLICIT_BLOCKED` fail-closed), `DV-09-02` sealed rule enforcement, `DV-09-06` unresolved discrepancy exclusion, and `DV-08-11` canonical contribution persistence with audit evidence JSON. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultEffectiveAttemptSelectionUnitTest.java` | 4 focused unit tests with independently defined expected outcomes. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultEffectiveAttemptSelectionIntegrationTest.java` | End-to-end MySQL `8.4.0` (`33371`, `V24`, `98` tables) integration test covering multi-attempt selection, directional equivalence, `DV-08-11` uniqueness, `DV-09-06` discrepancy exclusion, enrollment isolation, and cross-tenant rejection. |
| `docs/09-phase/Acadlytic_Module_9.4_Implementation_Report_v1.0.md` | This implementation & verification report. |

`V1`–`V24` Flyway migrations, Phase 09 feature gates (`false`), frontend, and Master Context remain untouched.

---

## 2. Supported Selection-Rule Matrix & Observation Gate Dispositions

| Rule / Gate | Supported Behavior | Fail-Closed Guard / Evidence |
|---|---|---|
| `LATEST_ELIGIBLE` | Selects eligible attempt with max `(examDate, attemptNumber, attemptId)` and its latest eligible revision. | Excludes `CANCELLED`/`SUPERSEDED` and `REVIEW_REQUIRED`/`BLOCKING`. |
| `BEST_ELIGIBLE` | Selects eligible attempt with `PASS` over non-`PASS`, then max `effectiveMarks`, max `effectiveGradePoints`, then latest `(examDate, attemptNumber, attemptId)`. | Lower-scoring improvement attempt does not overwrite higher passing attempt under `BEST_ELIGIBLE`. |
| `ORIGINAL_ELIGIBLE` | Selects earliest eligible attempt (`min (examDate, attemptNumber, attemptId)`). | — |
| `EXPLICIT_BLOCKED` / Missing / Unsealed / Unverified | Explicitly blocks selection without falling back to any default rule. | Throws `422` (`POLICY_PROCESSING_RULE_MISSING`, `POLICY_PROCESSING_RULE_NOT_SEALED`, `POLICY_PROCESSING_RULE_UNVERIFIED`, `ATTEMPT_SELECTION_RULE_UNSUPPORTED_OR_BLOCKED`). |
| **`DV-08-11`** (Duplicate Contribution Prevention) | Enforces 1 canonical `result_effective_contribution` per `(college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)` across Regular, Supplementary, Improvement, directional equivalence, and replays (`UNCHANGED_REPLAY`). | Verified in `ResultEffectiveAttemptSelectionIntegrationTest` (`3` preserved attempts -> `1` effective contribution row; independent enrollment `enrA2` isolated). |
| **`DV-09-02`** (Sealed Rule & Historical Immutability) | Requires `ProcessingRuleState.SEALED` & `EvidenceStatus.VERIFIED`; preserves all `result_exam_attempt` and `result_authoritative_revision` rows immutably. | Verified in `ResultEffectiveAttemptSelectionUnitTest.dv0902_...`. |
| **`DV-09-06`** (Discrepancy Exclusion) | Excludes any revision/outcome with `REVIEW_REQUIRED` or `BLOCKING` / `BLOCKED` from becoming an effective contribution. | Verified in unit (`95` marks `REVIEW_REQUIRED` excluded in favor of `74` `FINAL`) and integration (`95` `REVIEW_REQUIRED` excluded; Supp `66` retained). |

---

## 3. Independent Expected-vs-Observed Outcomes & Research Traceability

- **Unit Tests (`ResultEffectiveAttemptSelectionUnitTest`, 4 / 4 PASS):**
  - Regular `FAIL` (`32`) -> Supp `PASS` (`66`): `LATEST_ELIGIBLE` -> Supp (`20L`), `BEST_ELIGIBLE` -> Supp (`20L`), `ORIGINAL_ELIGIBLE` -> Regular (`10L`).
  - Improvement (`68` lower than `75`; tie `75` vs `75`): `BEST_ELIGIBLE` retains `75` (`10L`); `LATEST_ELIGIBLE` takes `68` (`20L`); tie breaks deterministically to `20L`.
  - Amended revision (`R1=70 -> R2=74`) + `REVIEW_REQUIRED` (`95`): selects `10L/R2` (`102L`), excludes `20L`, fails closed when only `BLOCKED` exists.
  - Missing / `DRAFT` / `CONTRADICTORY` / `EXPLICIT_BLOCKED` rules fail closed.
- **Integration Test (`ResultEffectiveAttemptSelectionIntegrationTest`, 1 / 1 PASS on `33371`):**
  - Verified Regular `FAIL` (`32`) -> Replay (`UNCHANGED_REPLAY`) -> Supp `PASS` (`66`) via directional `result_subject_equivalence` (`equivSubjA -> canonSubjA`) -> Improvement `REVIEW_REQUIRED` (`95`) excluded -> `3` attempts preserved, `1` `result_effective_contribution` row -> independent Enrollment 2 isolated -> College B cross-tenant rejected.
- **Traceability:** `BD-09-04`, `12`, `13`, `14`, `15`, `16`, `17`, `24`; `IG-09-04`, `06`, `07`, `09`, `11`, `19`; `RC-12`, `13`, `16`, `18`, `23`; `RI-05`, `14`, `16`, `21`–`23`, `25`; `RA-04`–`08`, `11`, `12`.

---

## 4. Exact Test Commands & Outcomes (Newly Executed vs Reused)

- **Newly Executed:**
  1. `mvn -B -Dtest=ResultEffectiveAttemptSelectionUnitTest test`: **4 / 4 PASS** (`BUILD SUCCESS` in `37.824s`).
  2. `mvn -B -Dtest=ResultEffectiveAttemptSelectionIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`: **1 / 1 PASS** (`BUILD SUCCESS` in `46.860s`).
  3. `mvn -B -Dtest=ResultProcessingFoundationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test` (Module 9.1 regression after repository update): **5 / 5 PASS** (`BUILD SUCCESS` in `1m 52s`).
- **Reused Valid Baseline (Unchanged Module 9.2 Code):**
  4. `ResultSubjectCalculationUnitTest` (`7 / 7 PASS`) + `ResultSubjectCalculationIntegrationTest` (`1 / 1 PASS`).

---

## 5. Preserved Limitations & Module 9.3 Readiness

- **Preserved Limitations:** `EXT-07-01` (`0/6` university exports), `EXT-07-02` (SPPU blocker), `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-09-01`, `DV-09-03`–`05`, disabled Phase 09 feature gates on persistent `V23`.
- **Module 9.3 Readiness:** **READY** (`result_effective_contribution` is now populated and enforced before Semester/Cumulative aggregate finalization).
