# Acadlytic — Module 8.4 Final Focused Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.4: Issue Management & Individual Correction  
**Baseline:** Module 8.4 Implementation Report v1.0 (`20/20` PASS)  
**Final Verification Status:** VERIFIED & CORRECTED (`21/21` focused tests PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Consolidated Observation Dispositions (`OBS-84-01`–`05`)

| Observation | Disposition | Finding & Resolution Evidence |
|---|---|---|
| **OBS-84-01** — Subsequent `REPLACE`/`MAPPING_CORRECTION`/`EXCLUDE` on `ADD`-created observations | **CORRECTED** | `ResultCorrectionAndIssueService.validateOperationAndTarget` previously required `originalObservationId != null` for all non-`ADD` operations, blocking follow-up corrections on `ADD`-created entries. Corrected to accept `effectiveObservationKey` (verified against `ResultEffectiveObservationService.resolveEffectiveObservations`) when `originalObservationId == null`, and to validate `priorCorrectionEntryId` against the latest entry for `effectiveKey` (`RESULT_CORRECTION_STALE` on mismatch). Verified `ADD -> REPLACE -> EXCLUDE` lineage without `originalObservationId`. |
| **OBS-84-02** — Operation-specific integrity (`ADD` duplicates, component/metric targets, `CONFLICT_RECONCILE`) | **CORRECTED** | `validateOperationAndTarget` now: (1) rejects duplicate `ADD` against an active non-excluded effective observation (`409 RESULT_CORRECTION_DUPLICATE_TARGET`); (2) validates `COMPONENT` targets against pinned `policy.components()` and `unitType` (`409 RESULT_CORRECTION_TARGET_INVALID`); and (3) requires active `CONF_*` / `DUP_*` evidence in the latest validation run before permitting `CONFLICT_RECONCILE` (`409 RESULT_CONFLICT_NOT_FOUND`). |
| **OBS-84-03 / DV-08-01 / DV-08-07** — Current validation-run eligibility, policy-governed acknowledgment & revoke idempotency | **CORRECTED & VERIFIED** | `acknowledgeWarning` now enforces that `validationRunId` is the **latest completed** run for `(candidateId, partitionKey)` (`409 RESULT_VALIDATION_RUN_STALE`) and matches `candidate.policyVersionId` (`409 RESULT_POLICY_BINDING_STALE`). `revokeWarningAcknowledgment` now enforces request-level idempotency via `"rev:" + idempotencyKey` in `result_validation_outbox` (`409 VALIDATION_IDEMPOTENCY_CONFLICT` on conflicting payload). Mandatory `BLOCKING` bypass rejection and append-only ack/revoke/re-ack history verified. |
| **OBS-84-04** — Transactional rollback & same-key retry | **VERIFIED** | Verified via `obs84_staleValidationRunRejectionRevokeIdempotencyAndAtomicRollback`: failing outbox enqueue rolls back `result_correction_revision`, `result_correction_entry`, and `result_partition_readiness` (`READY_FOR_PROCESSING` preserved, not marked `STALE`). Same-key retry returns existing revision/outbox without duplicate rows. |
| **OBS-84-05** — `currentOnly` filtering, pagination, RBAC & CSRF | **VERIFIED** | Verified `listValidationIssues` (`ORDER BY i.id DESC`, `currentOnly = true` latest `COMPLETED` run filter), immutable historical runs, `SUPER_ADMIN` `403`, cross-tenant `404`, `COLLEGE_OWNER`/`COLLEGE_ADMIN` `200`, and Spring Security CSRF enforcement. |

---

## 2. Changed Files & Corrected Operation Matrix

### 2.1 Changed Files

| File | Summary of Minimal Necessary Changes |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultCorrectionAndIssueService.java` | Added `ResultPolicyRepository` injection; enabled `effectiveObservationKey` follow-up corrections on `ADD`-created entries; added `priorCorrectionEntryId` staleness check, duplicate-`ADD` guard, component/`unitType` validation, `CONFLICT_RECONCILE` evidence guard, latest-completed-run & policy-version guards in `acknowledgeWarning`, and `"rev:" + idempotencyKey` idempotency in `revokeWarningAcknowledgment` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultCorrectionAndIssueIntegrationTest.java` | Expanded `individualCorrectionOperationsLineageIdempotencyStaleAndTargetValidation` and added `obs84_staleValidationRunRejectionRevokeIdempotencyConflictReconcileAndAtomicRollback` |

### 2.2 Corrected Operation Matrix

| Operation | Accepted Targets | Guardrails Enforced |
|---|---|---|
| `REPLACE` | `originalObservationId` (`V21`) **or** `effectiveObservationKey` (`ADD`-created) | Historical allocation/equivalence, `policy.components()`/`unitType`, `DECIMAL(24,10)`, `priorCorrectionEntryId` |
| `ADD` | `originalObservationId == null` | Rejects active duplicate target (`RESULT_CORRECTION_DUPLICATE_TARGET`), validates allocation/equivalence & component/`unitType` |
| `MAPPING_CORRECTION` | `originalObservationId` or `effectiveObservationKey` | Target subject must be in historical allocation or active equivalence; `unitType` verified |
| `EXCLUDE` | `originalObservationId` or `effectiveObservationKey` | Preserves `V21` row & prior values; sets `excluded = true` in overlay |
| `CONFLICT_RECONCILE` | `originalObservationId` or `effectiveObservationKey` | Requires active `CONF_*` / `DUP_*` issue in latest completed validation run (`RESULT_CONFLICT_NOT_FOUND`) |

---

## 3. Focused Test Commands & Results

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultCorrectionAndIssueIntegrationTest,ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Result:** `Tests run: 21, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultCorrectionAndIssueIntegrationTest`: **4/4 PASS**
  - `ResultCompletenessAndConflictIntegrationTest`: **4/4 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 4. `DV-08-01`, `DV-08-07` & Research Traceability

| ID | Disposition | Evidence |
|---|---|---|
| `DV-08-01` (`OBS-84-01`, `OBS-84-04`) | **VERIFIED & CORRECTED** | `ResultEffectiveObservationService`, `ResultCorrectionAndIssueService`, `V21` untouched, atomic rollback verified |
| `DV-08-07` (`OBS-84-03`) | **VERIFIED & CORRECTED** | Latest-run & policy-version checks, `BLOCKING` rejection, append-only ack/revoke/re-ack + revoke idempotency |
| `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `BD-08-11`–`23`, `IG-08-01`–`20` | **IMPLEMENTED & VERIFIED** | `21/21 PASS` on isolated `V23`; `auto-worker.enabled=false`; zero Phase 09 calculations |

---

## 5. Remaining Downstream Dependencies & Module 8.5 Readiness

- **Deferred to Modules 8.5–8.8:** Bulk correction grid, corrected-file reimport reconciliation, mapping correction workflows (Module 8.5); automatic worker claiming, revalidation execution, dependent-peer invalidation, and `READY_FOR_PROCESSING` publication (Module 8.6); frontend validation/correction UI (Modules 8.7–8.8).
- **Deferred to Phase 09:** Authoritative result calculation, attempt selection, promotion, and backlog writes.
- **Preserved Limitations:** `DV-08-02`–`04`, `DV-08-08`–`11`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.5 Readiness:** Verified and ready for Module 8.5 bulk correction & reimport reconciliation.
