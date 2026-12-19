# Acadlytic — Module 8.3 Completeness, Duplicate & Conflict Validation Implementation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.3: Completeness, Duplicate & Conflict Validation  
**Status:** IMPLEMENTED & FOCUSED-VERIFIED (`16/16` PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Implementation Summary

Module 8.3 implements `ResultCompletenessAndConflictValidator` and integrates it into `ResultPolicyValidationEngine` on the approved `V23` validation foundation (`result_validation_run`, `result_validation_issue`), without modifying `V1`–`V23` migrations, mutating `V21` source evidence, or executing Phase 09 calculations.

Key capabilities implemented:
- **Academic & Publication Completeness (`BD-08-09`, `DV-08-05`):** Evaluates allocated subjects (`student_subject_allocations`) across variable semester structures (`THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR`, `CORE`, `ELECTIVE`, `NON_CREDIT`) without flagging unselected electives. Respects `FULL`, `PARTIAL` (with `declared_coverage`), and `AMENDED` (`previous_release_id IS NOT NULL`) publication releases without generating false blockers for unpublished subjects.
- **Missing vs Valid Exceptional Disposition (`BD-08-08`):** Flags `BLANK`, `MISSING_COLUMN`, `UNMAPPED_FIELD`, and `MISSING_SUBJECT` via `COMP_MISSING_OBSERVATION_VALUE` (`BLOCKING`) while preserving `ZERO`, `ABSENT`, `WITHHELD`, and `NOT_APPLICABLE` as valid explicit dispositions.
- **3-Mode Input Completeness (`BD-08-07`, `DV-08-06`):** Enforces distinct input prerequisites for `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, and `IMPORT_AND_VERIFY` without executing authoritative calculations.
- **Canonical Duplicate & Conflict Classification (`BD-08-10`):** Uses canonical academic identity `(resolvedTargetSubjectId, componentCode, metricCode)` (including effective-dated directional subject equivalence) rather than file row numbers or display labels. Distinguishes within-partition duplicates/conflicts, repeated identical source digests, cross-source (`FILE` vs `MANUAL`) identical duplicates, cross-source conflicts, distinct examination sittings (`REGULAR`, `SUPPLEMENTARY`, `BACKLOG`, `IMPROVEMENT`), and amended publication releases.

---

## 2. Changed & Added Files

| File | Role |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultCompletenessAndConflictValidator.java` | Implemented completeness, 3-mode input completeness, and canonical duplicate/conflict validation (`@Component`) |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyValidationEngine.java` | Integrated `ResultCompletenessAndConflictValidator`, passed resolved directional equivalence targets (`resolvedTargetSubjectByObsId`), and updated `presentComps` to use resolved target subject IDs |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Added `findSupersedesReleaseId` (`previous_release_id`) and `findPeerConfirmedOrActiveCandidates` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultCompletenessAndConflictIntegrationTest.java` | Added focused Module 8.3 integration tests covering `FULL`/`PARTIAL`/`AMENDED`, 3-mode completeness, `BLANK` vs `ZERO`/`ABSENT`/`NOT_APPLICABLE`, within/cross-source duplicates & conflicts, and independent sittings |
| `backend/src/test/java/com/acadlytic/modules/results/ResultPolicyValidationEngineIntegrationTest.java` | Updated directional-equivalence test fixture to map `unallocatedLegacyCsId` to a distinct allocated target (`equivTargetCsId`) so it does not collide with `theoryCsId` within the same partition |

---

## 3. Implemented Rule Inventory

| Issue Code | Severity / WarningKind | Scope & Condition |
|---|---|---|
| `COMP_MISSING_ALLOCATED_SUBJECT` | `BLOCKING` | Non-`NON_CREDIT` allocated subject missing in `FULL` release |
| `COMP_MISSING_NON_CREDIT_SUBJECT` | `WARNING` (`ACK_REQUIRED`) | `NON_CREDIT` allocated subject has no observation in `FULL` release |
| `COMP_MISSING_COVERED_SUBJECT` | `BLOCKING` | Subject explicitly listed in `PARTIAL` `declared_coverage` is missing |
| `COMP_MISSING_OBSERVATION_VALUE` | `BLOCKING` | `BLANK`, `MISSING_COLUMN`, `UNMAPPED_FIELD`, or `MISSING_SUBJECT` disposition |
| `COMP_MISSING_OFFICIAL_OUTCOME` | `BLOCKING` | `IMPORT_OFFICIAL` lacks any mark/grade/outcome; or `IMPORT_AND_VERIFY` lacks official `GRADE` when `GRADE` is `officialReported` |
| `COMP_MISSING_CALCULATION_INPUT` | `BLOCKING` | `CALCULATE_FROM_DATA` or `IMPORT_AND_VERIFY` lacks numeric marks/values on non-exempt subject |
| `DUP_WITHIN_PARTITION_IDENTICAL` | `WARNING` (`ADVISORY`) | Repeated identical observation for same canonical key within partition |
| `DUP_WITHIN_PARTITION_CONFLICT` | `BLOCKING` | Conflicting values for same canonical key within partition |
| `DUP_IDENTICAL_SOURCE_EVIDENCE` | `WARNING` (`ACK_REQUIRED`) | Repeated identical `file_digest` matching peer confirmed candidate in same exam context |
| `DUP_CROSS_SOURCE_IDENTICAL` | `WARNING` (`ACK_REQUIRED`) | Identical canonical observations across separate imports or `FILE` vs `MANUAL` in same exam context |
| `CONF_CROSS_SOURCE_CONFLICT` | `BLOCKING` | Conflicting canonical observation values against peer candidate in same exam context |
| `INFO_DISTINCT_EXAM_SITTING` | `INFORMATION` | Peer candidate in same semester belongs to a separate `exam_context_id` |
| `INFO_AMENDED_PUBLICATION_EVIDENCE` | `INFORMATION` | Amended release (`previous_release_id != null`) supplements prior release without conflict blocker |

---

## 4. `FULL` / `PARTIAL` / `AMENDED` Completeness Matrix

| Release Type | Covered Subjects | Omitted Allocated Subjects | Unpublished Components | Original Evidence |
|---|---|---|---|---|
| `FULL` | All allocated subjects (`CORE` & selected `ELECTIVE` `BLOCKING`; `NON_CREDIT` `ACK_REQUIRED`) | Flagged as missing (`COMP_MISSING_ALLOCATED_SUBJECT`) | Checked against policy required components | Preserved (`V21` immutable) |
| `PARTIAL` | Subjects matched in `declared_coverage` (`COMP_MISSING_COVERED_SUBJECT` if missing) | Treated as unpublished (no false blocker) | Required-component blocker skipped (`OBS-82-01`) | Preserved |
| `AMENDED` (`previous_release_id != null`) | Observations present in amendment | Not flagged as missing | Required-component blocker skipped | Prior release evidence preserved (`INFO_AMENDED_PUBLICATION_EVIDENCE`) |

---

## 5. Three-Mode Input Completeness Matrix

| Requirement | `IMPORT_OFFICIAL` | `CALCULATE_FROM_DATA` | `IMPORT_AND_VERIFY` |
|---|---|---|---|
| Official mark, grade, or explicit outcome | Required (`COMP_MISSING_OFFICIAL_OUTCOME`) | Not required | Required when `GRADE` `officialReported=true` |
| Numeric calculation marks/values (non-exempt) | Not required | Required (`COMP_MISSING_CALCULATION_INPUT`) | Required (`COMP_MISSING_CALCULATION_INPUT`) |
| Policy required assessment components (`FULL`) | Not required | Required (`VAL_MISSING_REQUIRED_COMPONENT`) | Required (`VAL_MISSING_REQUIRED_COMPONENT`) |
| Authoritative SGPA/CGPA/attempt calculation | Deferred to Phase 09 | Deferred to Phase 09 | Deferred to Phase 09 |

---

## 6. Duplicate & Conflict Classification Matrix

| Scenario | Canonical Match Scope | Disposition |
|---|---|---|
| Repeated identical observation in same partition | `(targetSubjectId, componentCode, metricCode)` | `DUP_WITHIN_PARTITION_IDENTICAL` (`WARNING`/`ADVISORY`) |
| Conflicting observations in same partition | `(targetSubjectId, componentCode, metricCode)` | `DUP_WITHIN_PARTITION_CONFLICT` (`BLOCKING`) |
| Repeated identical source file digest | Same `studentId`, `semesterId`, `examContextId`, `fileDigest` | `DUP_IDENTICAL_SOURCE_EVIDENCE` (`WARNING`/`ACK_REQUIRED`) |
| Identical observations across separate imports / `MANUAL` vs `FILE` | Same `studentId`, `semesterId`, `examContextId`, overlapping canonical keys | `DUP_CROSS_SOURCE_IDENTICAL` (`WARNING`/`ACK_REQUIRED`) |
| Conflicting observations across separate imports / `MANUAL` vs `FILE` | Same `studentId`, `semesterId`, `examContextId`, differing values | `CONF_CROSS_SOURCE_CONFLICT` (`BLOCKING`) |
| Separate sitting (`REGULAR` vs `SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT`) | Same `studentId`, `semesterId`, different `examContextId` | `INFO_DISTINCT_EXAM_SITTING` (`INFORMATION`, non-blocking) |
| Amended release (`previous_release_id != null`) | Same `studentId`, `semesterId`, `examContextId`, different `publicationReleaseId` | `INFO_AMENDED_PUBLICATION_EVIDENCE` (`INFORMATION`, non-blocking) |

---

## 7. Focused Test Commands & Observed Results

- **Isolated MySQL Identity Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Outcome:** `Tests run: 16, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultCompletenessAndConflictIntegrationTest`: **3/3 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 8. `RC`/`RI`/`RA` Traceability & `DV-08-05`–`06` Dispositions

| Requirement / Observation | Disposition | Code & Test Evidence |
|---|---|---|
| `DV-08-05` (academic & publication completeness) | **VERIFIED** | `ResultCompletenessAndConflictValidator.validateCompleteness`; `fullPartialAndAmendedCoverageRespectAllocatedSubjectsElectivesAndUnpublishedUnits` |
| `DV-08-06` (3-mode input completeness without calculation) | **VERIFIED** | `ResultCompletenessAndConflictValidator.validateCompleteness`; `threeModeCompletenessAndMissingBlankVsExplicitZeroAbsentWithheldNotApplicable` |
| `RC-15`–`28`, `RI-13`–`24`, `RA-05`–`10`, `BD-08-07`–`10` | **IMPLEMENTED & VERIFIED** | Canonical identity, `FULL`/`PARTIAL`/`AMENDED`, 3-mode rules, duplicate/conflict/sitting distinction; `16/16` PASS |

---

## 9. Remaining Observations, Deferred Requirements & Module 8.4 Readiness

- **Deferred to Modules 8.4–8.8:** Individual & bulk correction overlays, revalidation triggers, automatic outbox worker activation (`auto-worker.enabled=false` preserved), readiness publication, validation APIs, and frontend UI.
- **Deferred to Phase 09:** Authoritative SGPA/CGPA, percentage, final grade, attempt selection, and historical recalculation.
- **Preserved Limitations:** `DV-08-01`–`04`, `DV-08-07`–`08`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.4 Readiness:** Ready for Module 8.4 correction overlay and revalidation implementation.
