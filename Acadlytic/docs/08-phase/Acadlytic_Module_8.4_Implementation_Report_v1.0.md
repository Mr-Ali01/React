# Acadlytic — Module 8.4 Issue Management & Individual Correction Implementation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.4: Issue Management & Individual Correction  
**Status:** IMPLEMENTED & FOCUSED-VERIFIED (`20/20` PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Implementation Summary

Module 8.4 implements tenant-scoped validation issue management, immutable effective-observation overlay resolution, individual correction operations (`REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE`, `CONFLICT_RECONCILE`), policy-defined warning acknowledgment/revocation/re-acknowledgment, and transactional revalidation outbox triggering on the `V23` persistence foundation.

All `V21` source files, candidates, confirmed observations, and confirmation receipts remain 100% immutable. Automatic outbox worker execution (`app.results.validation.auto-worker.enabled=false`) remains disabled until Module 8.6.

---

## 2. Implemented API & Operation Inventory

All endpoints are exposed under `/api/v1/college/results`, feature-gated by `app.results.staging.enabled=true`, and guarded by `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` (`SUPER_ADMIN` denied with `403 Forbidden`).

| Method & Path | Service Method | Capability |
|---|---|---|
| `GET /api/v1/college/results/validation/issues` | `listValidationIssues` | Paginated tenant-scoped issue listing with `candidateId`, `partitionKey`, `severity`, `issueCode`, and `currentOnly` filters plus active acknowledgment status |
| `GET /api/v1/college/results/candidates/{id}/partitions/{partitionKey}/validation-history` | `getPartitionHistory` | Confirmed-partition validation runs, correction revisions, warning acknowledgments, and original-vs-effective observations |
| `POST /api/v1/college/results/candidates/{id}/corrections` | `applyIndividualCorrection` | Atomic individual correction overlay (`REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE`, `CONFLICT_RECONCILE`) with optimistic concurrency, idempotency, target allocation validation, readiness `STALE` invalidation, and `CORRECTION_APPLIED` outbox enqueue |
| `POST /api/v1/college/results/candidates/{id}/warning-acknowledgments` | `acknowledgeWarning` | Policy-defined warning acknowledgment (`BLOCKING` rejected with `409 RESULT_BLOCKING_NOT_ACKNOWLEDGEABLE`), readiness `STALE` invalidation, and `MANUAL_REVALIDATION` outbox enqueue |
| `POST /api/v1/college/results/candidates/{id}/warning-acknowledgments/{ackId}/revoke` | `revokeWarningAcknowledgment` | Optimistic-concurrency acknowledgment revocation preserving append-only history, readiness `STALE` invalidation, and `MANUAL_REVALIDATION` outbox enqueue |

---

## 3. Changed & Added Files

| File | Responsibility |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `RESULT_VALIDATION_CORRECTION_APPLIED`, `RESULT_WARNING_ACKNOWLEDGED`, `RESULT_WARNING_ACK_REVOKED` |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultValidationDtos.java` | Added `EffectiveObservationView`, `ValidationIssueDetailView`, `IndividualCorrectionCommand`, `IndividualCorrectionResult`, `WarningAckCommand`, `WarningRevokeCommand`, `WarningAckResult`, `PartitionValidationHistoryView` |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Added correction revision/entry persistence, filtered issue queries, warning acknowledgment/revocation persistence, and `markReadinessStale` |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultEffectiveObservationService.java` | Implemented deterministic immutable overlay resolver (`V21` + `V23` entries) reusable by Modules 8.5–8.6 and Phase 09 |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultCorrectionAndIssueService.java` | Implemented issue management, individual corrections, warning acknowledgment/revocation, College-first locking, idempotency, and outbox triggers |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultValidationController.java` | Implemented Module 8.4 REST endpoints with `@PreAuthorize` and Bean Validation |
| `backend/src/test/java/com/acadlytic/modules/results/ResultCorrectionAndIssueIntegrationTest.java` | Added isolated MySQL 8.4.0 integration tests covering RBAC/tenant isolation, all 5 correction operations, idempotency, stale concurrency, warning ack/revoke/re-ack, and `V21` immutability |

---

## 4. Correction Operation & Eligibility Matrix

| Operation | `originalObservationId` | Target & Lineage Rules | Effect on Effective Overlay |
|---|---|---|---|
| `REPLACE` | Required (in confirmed partition) | Target subject must be in historical allocations or active equivalence; `DECIMAL(24,10)` checked | Overlays new values on `OBS:<id>`; preserves `originalObservationId` and links `priorCorrectionEntryId` |
| `ADD` | Must be `null` | Target subject must be in historical allocations or active equivalence (`RESULT_CORRECTION_TARGET_INVALID` otherwise) | Inserts new effective key (`ADD:...`) without mutating `V21` |
| `MAPPING_CORRECTION` | Required | Corrected `curriculumSubjectId` must be in historical allocations or active equivalence | Updates mapping on `OBS:<id>` with prior-entry lineage |
| `EXCLUDE` | Required | Marks observation excluded from effective input | Sets `excluded=true` while preserving `V21` row & prior values |
| `CONFLICT_RECONCILE` | Required | Records controlled reconciliation values with mandatory reason | Overlays reconciled values with full lineage |

---

## 5. Effective Observation, Warning Acknowledgment & Revalidation Contract

- **Effective Observation Lineage:** `ResultEffectiveObservationService` initializes `LinkedHashMap<String, EffectiveObservationView>` from `V21` `result_observation` rows (`OBS:<id>`) and replays `result_correction_entry` rows in deterministic `id ASC` order, preserving `originalObservationId` and `priorCorrectionEntryId` across repeated corrections.
- **Warning Acknowledgment & Revocation (`DV-08-01`, `DV-08-07`):**
  - `BLOCKING` issues cannot be acknowledged or downgraded (`409 RESULT_BLOCKING_NOT_ACKNOWLEDGEABLE`).
  - `WARNING` issues require a valid `validationRunId`, matching `warningFingerprint`, non-blank reason, and `idempotencyKey`.
  - Revocation updates `status = 'REVOKED'` with `expectedVersion` optimistic concurrency (`409 RESULT_ACKNOWLEDGMENT_STALE` on mismatch); subsequent re-acknowledgment inserts a new append-only `ACTIVE` row without losing prior history.
- **Transactional Revalidation & Atomicity:** Every successful correction, acknowledgment, or revocation marks `result_partition_readiness` as `STALE` and enqueues `ValidationEnqueueCommand` (`CORRECTION_APPLIED` or `MANUAL_REVALIDATION`) within the same `@Transactional` boundary.

---

## 6. Focused Verification Commands & Outcomes

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultCorrectionAndIssueIntegrationTest,ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Result:** `Tests run: 20, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultCorrectionAndIssueIntegrationTest`: **3/3 PASS**
  - `ResultCompletenessAndConflictIntegrationTest`: **4/4 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 7. `DV-08-01` & `DV-08-07` Dispositions & Traceability

| ID | Disposition | Evidence |
|---|---|---|
| `DV-08-01` (effective observation overlay & `V21` immutability) | **VERIFIED** | `ResultEffectiveObservationService`, `ResultCorrectionAndIssueIntegrationTest` (`raw_token` in `result_observation` unchanged) |
| `DV-08-07` (warning acknowledgment, revocation & re-acknowledgment) | **VERIFIED** | `ResultCorrectionAndIssueService.acknowledgeWarning` / `revokeWarningAcknowledgment`, `warningAcknowledgmentRevocationReAcknowledgmentAndBlockingBypassRejection` |
| `BD-08-11`–`14`, `BD-08-16`–`18`, `BD-08-21`–`23`, `IG-08-01`–`20`, `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12` | **IMPLEMENTED & VERIFIED** | `20/20 PASS` on isolated `V23`; `SUPER_ADMIN` `403`, cross-tenant `404`, idempotency conflict `409`, `auto-worker.enabled=false` |

---

## 8. Remaining Observations, Deferred Requirements & Module 8.5 Readiness

- **Deferred to Modules 8.5–8.8:** Bulk correction grid, corrected-file reimport reconciliation, mapping correction workflows (Module 8.5); automatic worker claiming, revalidation execution, and `READY_FOR_PROCESSING` publication (Module 8.6); frontend validation/correction UI (Modules 8.7–8.8).
- **Deferred to Phase 09:** Authoritative result calculation, attempt selection, promotion, and backlog writes.
- **Preserved Limitations:** `DV-08-02`–`04`, `DV-08-08`–`11`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.5 Readiness:** `ResultEffectiveObservationService` and `ResultValidationOutboxService` are ready for Module 8.5 bulk correction & reimport reconciliation.
