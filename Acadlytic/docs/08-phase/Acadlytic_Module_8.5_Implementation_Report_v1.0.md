# Acadlytic — Module 8.5 Bulk Correction & Reimport Reconciliation Implementation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.5: Bulk Correction & Reimport Reconciliation  
**Status:** IMPLEMENTED & FOCUSED-VERIFIED (`23/23` PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Implementation Summary

Module 8.5 implements the limited bulk correction grid (`ResultBulkCorrectionService`), corrected XLSX/CSV reimport reconciliation (`ResultReimportReconciliationService`), and `DV-08-12` exact conflict-target verification (`ResultCorrectionAndIssueService`), reusing Phase 07 import/parser/mapping safeguards (`DV-06-05` intact), `V23` persistence, `ResultEffectiveObservationService`, and `ResultValidationOutboxService` without introducing any new migration or activating automatic workers (`app.results.validation.auto-worker.enabled=false`).

---

## 2. Implemented API Inventory & Changed Files

### 2.1 Implemented Endpoints (`/api/v1/college/results`, `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`)

| Method & Path | Service Method | Responsibility |
|---|---|---|
| `POST /validation/bulk-corrections/previews` | `ResultBulkCorrectionService.previewBulkCorrections` | Zero-write bulk preview (`<= 100` partitions), duplicate-target detection, read-only item/group validation, deterministic `previewDigest` |
| `POST /validation/bulk-corrections/confirmations` | `ResultBulkCorrectionService.confirmBulkCorrections` | Stale-preview & idempotency checks, atomic per-dependency-group execution (`PROPAGATION_REQUIRES_NEW`), partial group isolation |
| `POST /validation/reimports/previews` | `ResultReimportReconciliationService.previewReimportReconciliation` | Canonical comparison of corrected import job against `V21`+`V23` effective observations (row/column-order independent), zero DB writes |
| `POST /validation/reimports/confirmations` | `ResultReimportReconciliationService.confirmReimportReconciliation` | Applies explicitly selected `CHANGED`/`ADDED`/`CONFLICT` items via `CorrectionSourceKind.REIMPORT`; preserves `OMITTED` & `UNCHANGED` |

### 2.2 Changed & Added Files

| File | Responsibility |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `RESULT_BULK_CORRECTION_CONFIRMED`, `RESULT_REIMPORT_RECONCILED` |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultValidationDtos.java` | Added bulk correction & reimport reconciliation command/result DTOs (`ReconcileDisposition`, etc.) |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultCorrectionAndIssueService.java` | Added `DV-08-12` `matchesConflictTarget`, `applyCorrectionWithSourceKind`, and `validateCorrectionReadOnly` |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultBulkCorrectionService.java` | Implemented `<= 100`-partition bulk preview & atomic per-dependency-group confirmation |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultReimportReconciliationService.java` | Implemented canonical reimport comparison against effective observations & explicit confirmation |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultValidationController.java` | Exposed Module 8.5 REST endpoints |
| `backend/src/test/java/com/acadlytic/modules/results/ResultBulkAndReimportReconciliationIntegrationTest.java` | Added isolated MySQL 8.4.0 integration tests for bulk limits, group rollback, RBAC/CSRF, `DV-08-12`, and reordered CSV reimport reconciliation |

---

## 3. Bulk Correction & Dependency-Group Atomicity Matrix

| Scenario | Behavior |
|---|---|
| `> 100` distinct `(candidateId, partitionKey)` partitions | Rejected (`400 RESULT_BULK_LIMIT_EXCEEDED`) |
| Duplicate/contradictory targets in same request | Group marked `BLOCKED` (`RESULT_BULK_DUPLICATE_TARGET`); never silently skipped |
| Group A valid, Group B has 1 valid + 1 invalid item | Group A commits (`APPLIED`); Group B rolls back **all** items atomically (`BLOCKED`) |
| Unselected dependency group | Marked `SKIPPED` without mutation |
| Stale `previewDigest` | Rejected (`409 RESULT_PREVIEW_STALE`) |
| Conflicting `idempotencyKey` | Rejected (`409 RESULT_IDEMPOTENCY_CONFLICT`) |

---

## 4. Reimport Comparison & Mapping Reconciliation Matrix

| Disposition | Condition Against Effective (`V21`+`V23`) State | Confirmation Action |
|---|---|---|
| `UNCHANGED` | Incoming canonical value equals current effective observation | No correction revision / outbox enqueue |
| `CHANGED` | Incoming canonical value differs from non-conflicting effective observation | Eligible for `REPLACE` when explicitly selected |
| `ADDED` | Incoming canonical key absent (or excluded) in effective state | Eligible for `ADD` after historical allocation/equivalence validation |
| `OMITTED` | Effective observation absent from corrected file | **Preserved**; never auto-deleted |
| `CONFLICT` | Differs from effective state with active `CONF_*`/`DUP_*` or prior correction | Eligible only for `CONFLICT_RECONCILE` review |
| `AMBIGUOUS` | Unresolved subject/token or duplicate canonical key in corrected file | Blocks mutation (`409 RESULT_REIMPORT_AMBIGUOUS`) |

Mapping profile versions remain immutable via Phase 07 `ResultImportService`; reimport reconciliation reuses `ResultImportService` (`DV-06-05` parser limits intact) and `ResultCorrectionAndIssueService` (`CorrectionSourceKind.REIMPORT`).

---

## 5. `DV-08-12` Disposition & Traceability

- **`DV-08-12` (`VERIFIED`):** `ResultCorrectionAndIssueService.matchesConflictTarget` verifies that `CONFLICT_RECONCILE` targets the specific affected observation (`observationRef`, `affectedScope`, or overlapping peer observation for `CANDIDATE:<peerId>`). Generic conflicts elsewhere in the partition are rejected (`409 RESULT_CONFLICT_NOT_FOUND`), verified in `correctedCsvReimportReconcilesAgainstEffectiveObservationsPreservesOmittedAndEnforcesDv0812`.
- **Research & Baseline Traceability:** Reconciles `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `BD-08-13`–`19`, `BD-08-21`–`23`, and `IG-08-01`–`20` (`V1`–`V23` unchanged, `V21` immutable, `auto-worker.enabled=false`, zero Phase 09 calculations).

---

## 6. Focused Test Commands & Observed Outcomes

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultBulkAndReimportReconciliationIntegrationTest,ResultCorrectionAndIssueIntegrationTest,ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Result:** `Tests run: 23, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultBulkAndReimportReconciliationIntegrationTest`: **2/2 PASS**
  - `ResultCorrectionAndIssueIntegrationTest`: **4/4 PASS**
  - `ResultCompletenessAndConflictIntegrationTest`: **4/4 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 7. Remaining Observations & Module 8.6 Readiness

- **Deferred to Modules 8.6–8.8:** Automatic validation worker claiming, revalidation execution, dependent-peer invalidation, `READY_FOR_PROCESSING` publication, and Phase 09 verify-and-lock readiness contract (Module 8.6); frontend UI (Modules 8.7–8.8).
- **Deferred to Phase 09:** Authoritative result calculation, attempt selection, promotion, and backlog writes.
- **Preserved Limitations:** `DV-08-02`–`04`, `DV-08-08`–`11`, `DV-08-13`–`15`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.6 Readiness:** Ready for Module 8.6 automatic validation worker and readiness publication.
