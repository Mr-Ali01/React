# Acadlytic — Module 8.2 Academic & Result Policy Validation Engine Implementation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.2: Academic & Result Policy Validation Engine  
**Status:** IMPLEMENTED & FOCUSED-VERIFIED  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at Flyway `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables).

---

## 1. Implementation Summary

Module 8.2 implements `ResultPolicyValidationEngine` on top of the approved Module 8.1 `V23` validation foundation (`result_validation_run`, `result_validation_issue`), reusing existing Phase 05–07 repositories (`ResultStagingRepository`, `ResultPolicyRepository`, `ResultValidationRepository`).

Key implemented capabilities:
- **Eligibility & Tenant Isolation:** Rejects unconfirmed partitions and non-frozen revisions with HTTP `409 RESULT_VALIDATION_INELIGIBLE`, missing historical policy bindings with `409 RESULT_POLICY_NOT_APPLICABLE`, and cross-tenant candidate lookups with `404 RESULT_CANDIDATE_NOT_FOUND`.
- **Historical Context Preservation:** Validates against the staged candidate's `enrollmentId`, `studentId`, `semesterId` historical placement (`student_semester_enrollments`), `examContextId`, `publicationReleaseId`, and pinned `policyVersionId` without falling back to the student's current semester or the college's latest Global Default policy.
- **Variable Subjects, Electives & Directional Equivalence:** Validates observations against `student_subject_allocations` (supporting `THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR`, `CORE`, `ELECTIVE`, and `NON_CREDIT` subjects without fixed subject counts) and forward-only `result_subject_equivalence` mappings scoped to `authority_scope_id`.
- **Exact-Decimal, Grade, Credit & Exceptional Status Rules:** Enforces `BigDecimal` / `DECIMAL(24,10)` scale limits, non-negative bounds, component/subject maximums, `pointMin`–`pointMax` range for `GRADE_POINTS`, configured grade bands and `GradeAlias` resolution, assigned/earned/eligible credit consistency, and non-coercive handling of `ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE`, and `UNKNOWN_TOKEN`.
- **Deterministic Digest & Issue Classification:** Produces deterministic `validation_digest` and `warning_fingerprint` SHA-256 digests, distinguishing `BLOCKING` issues, `ACK_REQUIRED` warnings, and `ADVISORY` warnings without mutating `V21` source observations or executing authoritative Phase 09 calculations.
- **Auto-Worker Safety:** `app.results.validation.auto-worker.enabled` remains `false`.

---

## 2. Changed & Added Files

| File | Role |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Added `insertValidationRun`, `insertValidationIssue`, `findValidationRun`, `listIssuesForRun`, and `findEquivalentTargetIds` |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyValidationEngine.java` | Implemented deterministic academic & policy validation engine (`validateConfirmedPartition`) |
| `backend/src/test/java/com/acadlytic/modules/results/ResultPolicyValidationEngineIntegrationTest.java` | Added isolated MySQL 8.4.0 integration tests covering positive, negative, historical, directional-equivalence, and 3-mode scenarios |

---

## 3. Validation Rule Inventory & 3-Mode Matrix

### 3.1 Implemented Issue Codes

| Issue Code | Severity / WarningKind | Trigger Condition |
|---|---|---|
| `VAL_ENROLLMENT_UNRESOLVED` | `BLOCKING` | Missing `enrollmentId` or `studentId` on staged candidate |
| `VAL_ENROLLMENT_MISMATCH` | `BLOCKING` | Enrollment missing in tenant or does not belong to `studentId` |
| `VAL_ENROLLMENT_INACTIVE` | `BLOCKING` | Enrollment status is `DRAFT` or `CANCELLED` |
| `VAL_HISTORICAL_PLACEMENT_MISSING` | `BLOCKING` | Missing `semesterId` or `student_semester_enrollments` record (e.g., unverified Senior Entry) |
| `VAL_EXAM_CONTEXT_MISSING` / `VAL_EXAM_CONTEXT_INVALID` | `BLOCKING` | Missing or invalid tenant `result_exam_context` |
| `VAL_PUBLICATION_RELEASE_INVALID` | `BLOCKING` | Missing or mismatched `result_publication_release` |
| `VAL_UNALLOCATED_SUBJECT` | `BLOCKING` | Subject not in `student_subject_allocations` and no forward `result_subject_equivalence` match |
| `VAL_MISSING_REQUIRED_COMPONENT` | `BLOCKING` | Required policy component missing for non-`NON_CREDIT` allocated subject (`CALCULATE_FROM_DATA` / `IMPORT_AND_VERIFY`) |
| `VAL_UNKNOWN_COMPONENT` | `BLOCKING` | Component code not defined in pinned policy |
| `VAL_COMPONENT_UNIT_MISMATCH` | `BLOCKING` | Policy component `unitType` mismatches allocated subject `unitType` |
| `VAL_UNKNOWN_TOKEN` | `BLOCKING` | `ValueDisposition.UNKNOWN_TOKEN` |
| `VAL_UNSUPPORTED_EXCEPTIONAL_STATUS` | `BLOCKING` | `ABSENT`, `WITHHELD`, or `NOT_APPLICABLE` token not configured in policy `exceptionalStatuses` |
| `VAL_UNSUPPORTED_PRECISION` | `BLOCKING` | Decimal scale exceeds `10` (`DECIMAL(24,10)`) |
| `VAL_NEGATIVE_VALUE` | `BLOCKING` | Negative numeric observation value |
| `VAL_MARKS_EXCEED_MAX` | `BLOCKING` | Numeric value exceeds `normalizedMaxDecimal`, component `maximum`, or subject `maxMarks` |
| `VAL_GRADE_POINT_OUT_OF_RANGE` | `BLOCKING` | `GRADE_POINTS` observation outside `[pointMin, pointMax]` |
| `VAL_UNKNOWN_GRADE` | `BLOCKING` | Grade code / alias not present in pinned policy `gradeBands` or `gradeAliases` |
| `VAL_CREDIT_NEGATIVE` | `BLOCKING` | Negative `assignedCredits`, `earnedCredits`, or `eligibleCredits` |
| `VAL_CREDIT_EARNED_EXCEEDS_ASSIGNED` | `BLOCKING` | `earnedCredits > assignedCredits` |
| `VAL_CREDIT_ELIGIBLE_EXCEEDS_ASSIGNED` | `BLOCKING` | `eligibleCredits > assignedCredits` |
| `VAL_NON_CREDIT_EARNED_POSITIVE` | `WARNING` (`ACK_REQUIRED`) | `NON_CREDIT` subject has `earnedCredits > 0` |
| `VAL_PRECISION_EXCEEDS_OUTPUT_SCALE` | `WARNING` (`ADVISORY`) | Input decimal scale exceeds configured `outputRounding.scale` |

### 3.2 Processing-Mode Behavior

| Check Category | `IMPORT_OFFICIAL` | `CALCULATE_FROM_DATA` | `IMPORT_AND_VERIFY` |
|---|---|---|---|
| Historical enrollment, placement, exam context, release & pinned policy | Enforced | Enforced | Enforced |
| Allocated subjects, selected electives & directional equivalence | Enforced | Enforced | Enforced |
| Numeric precision, bounds, grade codes/aliases, credits & exceptional statuses | Enforced | Enforced | Enforced |
| Required assessment component completeness (`VAL_MISSING_REQUIRED_COMPONENT`) | Skipped (official aggregates permitted without component breakdown) | Enforced | Enforced |

---

## 4. Research & Baseline Traceability Matrix

| Requirement / Guardrail | Disposition | Module 8.2 Evidence |
|---|---|---|
| `BD-08-01`, `BD-08-03`, `BD-08-04`, `BD-08-05` | Implemented | `validateConfirmedPartition`, `validateHistoricalContext`, `evaluateObservations` |
| `BD-08-06`, `BD-08-07`, `BD-08-08` | Implemented | `validateSingleObservationValues`, `validateCredits`, 3-mode component check |
| `BD-08-11`, `BD-08-12`, `BD-08-13`, `BD-08-20` | Implemented | `BLOCKING`/`ACK_REQUIRED`/`ADVISORY` classification; `V21` immutability; deterministic `validation_digest` |
| `IG-08-01`–`IG-08-20` (applicable M8.2 scope) | Preserved | `V1`–`V23` unchanged; `auto-worker.enabled=false`; no Phase 09 calculations; tenant-qualified queries |
| `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `R1`–`R5` (applicable M8.2 rules) | Preserved | Reuses historical placement, exact-scope policy binding, directional equivalence, and configurable policy bands/aliases/statuses |

---

## 5. Focused Verification Commands & Observed Outcomes

- **Isolated MySQL Identity Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command Executed:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Result:** `Tests run: 12, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultPolicyValidationEngineIntegrationTest`: **4/4 PASS** (unconfirmed/cross-tenant rejection + `autoWorkerEnabled=false`; historical context & policy preservation + variable subjects + directional equivalence + deterministic `validation_digest` + `V21` immutability; invalid marks/grades/credits/components/exceptional states/unselected electives; Senior Entry missing placement + `IMPORT_OFFICIAL` required-component skip)
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS** (Module 8.1 regression)
  - `ResultValidationOutboxUnitTest`: **4/4 PASS** (Module 8.1 outbox unit regression)

---

## 6. Deferred Downstream Items & Preserved Limitations

- **Deferred to Modules 8.3–8.8:** Completeness & publication-scope coverage validation, cross-source duplicate/conflict validation (Module 8.3); correction overlays & revalidation (Module 8.4–8.5); automatic validation worker & readiness publication (Module 8.6); validation APIs & frontend UI (Module 8.7–8.8).
- **Deferred to Phase 09:** Authoritative SGPA/CGPA, percentage, final grade, attempt-selection, and historical recalculation.
- **Preserved Limitations & Findings:** `DV-08-01`–`04`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export verification limitation, and SPPU contradiction blocker remain preserved and unchanged.

---

## 7. Module 8.3 Readiness

Module 8.2 is implemented and focused-verified (`12/12 PASS` across Module 8.2 and Module 8.1 regression). Ready for owner review and Module 8.3 authorization.
