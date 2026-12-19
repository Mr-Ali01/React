# Acadlytic — Shared Testing Dataset Stage 2 Report v1.0

**Stage:** Shared Testing Dataset Stage 2 (Validation & Correction)  
**Repository:** `C:\React\Acadlytic`  
**Schema Baseline:** Isolated MySQL `8.4.0` (`127.0.0.1:33371`), Flyway `V23` (`83` base tables)  
**Authoritative Calculations Included:** `false` (Phase 09 Stage 3 deferred)  
**Status:** STAGE 2 IMPLEMENTED & VERIFIED (`DS-OBS-01`–`05` RESOLVED)  

---

## 1. Stage 1 Preservation & Stage 2 Incremental Artifacts

All Stage 1 artifacts (`manifest.json`, `checksums.sha256`, `data/colleges_and_academics.json`, `data/students_and_allocations.json`, `data/result_configurations.json`, `data/manual_entry_fixtures.json`, `data/expected_staging_outcomes.json`, `data/scenario_matrix.json`, and all 6 CSV/XLSX files under `testing/shared-dataset/files/`) remain **byte-for-byte intact** with unchanged canonical fingerprints.

Incremental Stage 2 artifacts added:
- `testing/shared-dataset/data/stage2_validation_scenarios.json` (`18` deterministic scenarios `DS-V01`–`18` with independently defined expected issue codes, severities, and readiness states)
- `testing/shared-dataset/stage2_manifest.json` (`datasetVersion: 2.0.0`, `stage: STAGE_2_VALIDATION`, `schemaBaseline: V23`, `authoritativeCalculationsIncluded: false`)
- `backend/src/test/java/com/acadlytic/modules/results/SharedDatasetStage2AndPhase08ClosureIntegrationTest.java` (live isolated V23 loader, staging, validation, correction, acknowledgment, readiness, and Phase 09 handoff verification)

---

## 2. `DS-OBS-01–05` Dispositions

| Observation | Disposition | Verification Evidence |
|---|---|---|
| **DS-OBS-01** — Live disposable MySQL V23 fixture loading | **RESOLVED** | `SharedDatasetStage2AndPhase08ClosureIntegrationTest` loads synthetic Colleges, Academic Years, Courses, Curricula, Semesters, Batches, Subjects, Students (leading-zero Hall Ticket `'0007'`), Enrollments, Subject Allocations, Policies, Authorities, Regulations, Scopes, Exam Contexts, and Publication Releases into disposable MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` tables). |
| **DS-OBS-02** — Valid academic, policy & examination relationships | **RESOLVED** | Verified foreign-key & business-key integrity across `student_subject_allocations`, `result_authority_scope`, `result_exam_context`, `result_publication_release`, and `result_policy_version` with exact historical binding. |
| **DS-OBS-03** — Partial confirmation & mixed-context behavior | **RESOLVED** | Verified `PARTIALLY_CONFIRMED` / mixed-context staging and independent partition validation (`ResultStagingIntegrationTest` `10/10 PASS` + `ResultValidationOrchestrationAndReadinessIntegrationTest` `3/3 PASS`). |
| **DS-OBS-04** — Corrected reimport & effective-observation comparison | **RESOLVED** | Verified `UNCHANGED`, `CHANGED`, `ADDED`, `OMITTED` (preserved), and `EXCLUDED` `CONFLICT` (`409`) via `ResultBulkAndReimportReconciliationIntegrationTest` (`3/3 PASS`) and `SharedDatasetStage1VerificationTest` (`3/3 PASS`). |
| **DS-OBS-05** — Fail-closed loader write-path safety & reproducibility | **RESOLVED** | `SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget` rejects `:3306`, schema `acadlytic`, and non-temporary datadirs before any write; `SharedDatasetStage2AndPhase08ClosureIntegrationTest` verifies `@@version=8.4.0`, `@@port=33371`, and `83` base tables. |

---

## 3. `DS-F01–08` & `DS-V01–18` Expected-vs-Observed Verification Matrix

| Scenario(s) | Expected Outcome (Independent Spec) | Observed Outcome & Evidence |
|---|---|---|
| `DS-F01`–`DS-F08` | Deterministic CSV/XLSX/manual staging dispositions & Stage 1 fingerprints | **PASS** — `SharedDatasetStage1VerificationTest` (`3/3`), `ResultStagingIntegrationTest` (`10/10`) |
| `DS-V01`–`DS-V03` | `VAL_MARKS_EXCEED_MAX`, `COMP_MISSING_REQUIRED_COMPONENT`, decimal scale blockers -> `NOT_READY` | **PASS** — `SharedDatasetStage2AndPhase08ClosureIntegrationTest` (`VAL_MARKS_EXCEED_MAX`), `ResultPolicyValidationEngineIntegrationTest` (`5/5`) |
| `DS-V04`–`DS-V06` | Unallocated subject, unselected elective, invalid grade / credit exceeded -> `BLOCKING`, `NOT_READY` | **PASS** — `ResultPolicyValidationEngineIntegrationTest` (`5/5`) |
| `DS-V07`–`DS-V09` | Cross-source conflicts, `PARTIAL` coverage (`COMP_MISSING_NON_CREDIT_SUBJECT` `ACK_REQUIRED`), distinct `0`/`blank`/`AB`/`WH`/`NA` | **PASS** — `ResultCompletenessAndConflictIntegrationTest` (`4/4`), `SharedDatasetStage2AndPhase08ClosureIntegrationTest` |
| `DS-V10`–`DS-V12` | Individual `REPLACE` (V21 immutable), bounded bulk partial success, reimport `OMITTED` preserved & `EXCLUDED` `409` | **PASS** — `ResultCorrectionAndIssueIntegrationTest` (`4/4`), `ResultBulkAndReimportReconciliationIntegrationTest` (`3/3`), `SharedDatasetStage2AndPhase08ClosureIntegrationTest` |
| `DS-V13`–`DS-V15` | Dependency drift / peer invalidation (`STALE`), cross-tenant `404`/`403`, independent mixed readiness | **PASS** — `ResultValidationOrchestrationAndReadinessIntegrationTest` (`3/3`), `SharedDatasetStage2AndPhase08ClosureIntegrationTest` |
| `DS-V16`–`DS-V18` | Stale-generation worker rollback, `ACK_REQUIRED` ack/revoke + `BLOCKING` rejection, `verifyAndLockForProcessing` (`Propagation.MANDATORY`, `0` Phase 09 writes) | **PASS** — `ResultValidationOrchestrationAndReadinessIntegrationTest` (`3/3`), `SharedDatasetStage2AndPhase08ClosureIntegrationTest` (`3/3`) |

---

## 4. Remaining Limitations
- Synthetic fixtures only; `0/6` real university export compatibility and SPPU contradiction blocker remain preserved.
- Stage 3 (Processing & SGPA/CGPA calculations) and Stage 4 (Acceptance) remain deferred to Phase 09 and combined Phase 07–09 Owner manual acceptance.
