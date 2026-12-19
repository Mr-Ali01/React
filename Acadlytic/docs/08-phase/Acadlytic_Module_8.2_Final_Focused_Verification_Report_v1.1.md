# Acadlytic — Module 8.2 Final Focused Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.2: Academic & Result Policy Validation Engine  
**Baseline:** Module 8.2 Implementation Report v1.0 (`12/12` initial focused tests)  
**Final Verification Status:** VERIFIED & CORRECTED (`13/13` focused tests PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Consolidated Observation Dispositions (`OBS-82-01`–`05`)

| Observation | Disposition | Finding & Resolution Evidence |
|---|---|---|
| **OBS-82-01** — Partial publication coverage & unselected electives | **CORRECTED** | `ResultPolicyValidationEngine.evaluateObservations` previously emitted `VAL_MISSING_REQUIRED_COMPONENT` even when `result_publication_release.coverage_kind = 'PARTIAL'`. Corrected to skip required-component blockers on `PARTIAL` releases so unpublished components do not produce false blockers, while preserving Module 8.3's full completeness responsibility. Verified omitted unselected electives produce zero blockers and reported unselected electives emit `VAL_UNALLOCATED_SUBJECT`. |
| **OBS-82-02** — Authoritative maximum marks & `DECIMAL(24,10)` bounds | **CORRECTED** | `ResultPolicyValidationEngine.validateSingleObservationValues` previously evaluated `obs.normalizedMaxDecimal()` before pinned policy `compDef.maximum()` and `alloc.maxMarks()`. Corrected so authoritative maximum resolves strictly from pinned policy component / historical subject allocation (and `100` for `PERCENTAGE`), imported maximum never overrides authoritative bounds, inconsistent imported maximums emit `VAL_INCONSISTENT_MAX_MARKS` (`BLOCKING`), and `DECIMAL(24,10)` checks enforce both `scale <= 10` and `precision - scale <= 14`. |
| **OBS-82-03** — Distinct 3-mode requirements, metric ranges, grade/point consistency, credit rules & exceptional statuses | **CORRECTED & VERIFIED** | Verified `IMPORT_OFFICIAL` permits official aggregate/grade entries without requiring component breakdown, whereas `CALCULATE_FROM_DATA` and `IMPORT_AND_VERIFY` enforce required components (on non-`PARTIAL` releases). Added `VAL_GRADE_POINT_MISMATCH` (`BLOCKING`) when `GRADE_POINTS` disagrees with resolved `Grade` band points, and `VAL_CREDIT_RULE_VIOLATION` (`BLOCKING`) when `CreditRule.NO_CREDIT` receives positive earned credits. Preserved `ZERO`/`BLANK`/`ABSENT`/`WITHHELD`/`NOT_APPLICABLE`/`UNKNOWN_TOKEN` without silent coercion. Completeness rules remain reserved for Module 8.3 and authoritative calculations remain reserved for Phase 09. |
| **OBS-82-04** — Policy-governed warning acknowledgment vs non-bypassable integrity blockers | **VERIFIED** | Mandatory integrity blockers (`VAL_ENROLLMENT_*`, `VAL_HISTORICAL_PLACEMENT_MISSING`, `VAL_EXAM_CONTEXT_*`, `VAL_PUBLICATION_RELEASE_INVALID`, `VAL_UNALLOCATED_SUBJECT`, `VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE`, `VAL_NEGATIVE_VALUE`, `VAL_INCONSISTENT_MAX_MARKS`, `VAL_MARKS_EXCEED_MAX`, `VAL_UNSUPPORTED_PRECISION`, `VAL_GRADE_POINT_*`, `VAL_UNKNOWN_GRADE`, `VAL_UNKNOWN_COMPONENT`, `VAL_COMPONENT_UNIT_MISMATCH`, `VAL_UNKNOWN_TOKEN`, `VAL_UNSUPPORTED_EXCEPTIONAL_STATUS`, `VAL_CREDIT_*`) are fixed `BLOCKING` and cannot be downgraded or acknowledged. `VAL_NON_CREDIT_EARNED_POSITIVE` (`ACK_REQUIRED`) and `VAL_PRECISION_EXCEEDS_OUTPUT_SCALE` (`ADVISORY`) carry deterministic `warning_fingerprint` values governed by policy rules. |
| **OBS-82-05** — Exact partition/revision, mixed contexts, historical bindings & effective-dated directional equivalence | **CORRECTED** | `ResultValidationRepository.findEquivalentTargetIds` previously ignored `valid_from` / `valid_to` on `result_subject_equivalence`. Corrected to filter by `valid_from <= examDate AND (valid_to IS NULL OR valid_to >= examDate)`. `ResultPolicyValidationEngine` now emits `VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE` when multiple active equivalences match, `VAL_EXAM_CONTEXT_INCOMPATIBLE` when exam `batchId`/`curriculumId`/`semesterId`/`authorityScopeId` disagrees with enrollment/candidate, and `VAL_POLICY_BINDING_INCOMPATIBLE` when pinned policy authority/regulation disagrees with candidate context. |

---

## 2. Exact Files Changed in This Verification Round

| File | Summary of Minimal Necessary Changes |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Updated `findEquivalentTargetIds` to filter `result_subject_equivalence` by `valid_from <= :dt AND (valid_to IS NULL OR valid_to >= :dt)` |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyValidationEngine.java` | Added `ResolvedContext(examDate, coverageKind)`; enforced historical exam/policy binding compatibility, partial-coverage required-component guard, authoritative max-marks precedence & `VAL_INCONSISTENT_MAX_MARKS`, `DECIMAL(24,10)` integer-digit bound, `VAL_GRADE_POINT_MISMATCH`, `VAL_CREDIT_RULE_VIOLATION`, and `VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultPolicyValidationEngineIntegrationTest.java` | Added `obs82_partialCoverageAuthoritativeMaxGradePointMismatchAndEffectiveDatedEquivalence` covering `OBS-82-01`, `OBS-82-02`, `OBS-82-03`, and `OBS-82-05` |

---

## 3. Focused Verification Results

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Result:** `Tests run: 13, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS** (Module 8.1 regression)
  - `ResultValidationOutboxUnitTest`: **4/4 PASS** (Module 8.1 outbox unit regression)

---

## 4. Specific Research & Baseline Traceability (`RC` / `RI` / `RA` / `BD-08` / `IG-08`)

| Controlling IDs | Scope Verified in Module 8.2 | Evidence |
|---|---|---|
| `RC-01`–`RC-06`, `RA-01`–`RA-04` | Independent authority/regulation, exact effective scope, historical enrollment/placement, Senior Entry guard | `validateHistoricalContext`, `VAL_HISTORICAL_PLACEMENT_MISSING`, `VAL_EXAM_CONTEXT_INCOMPATIBLE`, `VAL_POLICY_BINDING_INCOMPATIBLE` |
| `RC-07`–`RC-14`, `RI-01`–`RI-12` | Variable subjects (`THEORY`/`LAB`/`PRACTICAL`/`PROJECT`/`SEMINAR`/`NON_CREDIT`), selected vs unselected electives, effective-dated directional equivalence, component compatibility | `evaluateObservations`, `findEquivalentTargetIds(..., examDate)`, `VAL_UNALLOCATED_SUBJECT`, `VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE`, `VAL_COMPONENT_UNIT_MISMATCH` |
| `RC-15`–`RC-24`, `RI-13`–`RI-20`, `RA-05`–`RA-08` | Authoritative max marks, `DECIMAL(24,10)`, grade bands/aliases/points, credit consistency, 3-mode behavior, exceptional statuses without coercion | `validateSingleObservationValues`, `validateCredits`, `VAL_INCONSISTENT_MAX_MARKS`, `VAL_GRADE_POINT_MISMATCH`, `VAL_CREDIT_RULE_VIOLATION` |
| `BD-08-01`–`08`, `BD-08-11`–`13`, `BD-08-20`, `IG-08-01`–`20` | Confirmed-only validation, partial-coverage guard, fixed blockers vs policy warnings, `V21` immutability, `auto-worker.enabled=false` | `ResultPolicyValidationEngineIntegrationTest` (`5/5 PASS`), `ResultValidationFoundationIntegrationTest` (`4/4 PASS`) |

---

## 5. Remaining Downstream Limitations & Preserved Records

- **Reserved for Module 8.3:** Publication-scope subject completeness validation (missing subjects in `FULL` / `PARTIAL` / `AMENDED` releases) and cross-source duplicate/conflict validation.
- **Reserved for Modules 8.4–8.8:** Correction overlays, automatic revalidation, worker claiming/readiness publication, validation APIs, and frontend UI.
- **Reserved for Phase 09:** Authoritative SGPA/CGPA, percentage, final grade, attempt selection, and historical recalculation.
- **Preserved Limitations:** `DV-08-01`–`04`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export evidence limitation, and SPPU contradiction blocker remain preserved unchanged.
