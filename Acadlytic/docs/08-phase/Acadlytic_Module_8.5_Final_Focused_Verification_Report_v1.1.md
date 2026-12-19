# Acadlytic — Module 8.5 Final Focused Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.5: Bulk Correction & Reimport Reconciliation  
**Baseline:** Module 8.5 Implementation Report v1.0 (`23/23` PASS)  
**Final Verification Status:** VERIFIED & CORRECTED (`24/24` focused tests PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Consolidated Observation Dispositions (`OBS-85-01`–`05`)

| Observation | Disposition | Finding & Resolution Evidence |
|---|---|---|
| **OBS-85-01** — Dependency-group formation & transactional atomicity | **CORRECTED** | `ResultBulkCorrectionService` previously grouped strictly by client-supplied `dependencyGroupKey`, which would allow a client to split two items targeting the same `(candidateId, partitionKey)` into independent transactions. Corrected via `groupItemsByConnectedComponent` (Union-Find connected components) shared by both `previewBulkCorrections` and `confirmBulkCorrections`: items sharing `(candidateId, partitionKey)` or client `dependencyGroupKey` always merge into one atomic `PROPAGATION_REQUIRES_NEW` group; client keys can merge groups but never split a partition. |
| **OBS-85-02** — Durable request-level & operation-level idempotency | **CORRECTED** | `ResultBulkCorrectionService.confirmBulkCorrections` now short-circuits already-committed dependency groups when all item `idempotencyKey + ":" + index` entries already exist in `result_correction_revision`, returning `APPLIED` without re-executing `requiresNewTx` or generating duplicate revisions/outbox rows. Conflicting payloads with an existing `idempotencyKey` reject with `409 RESULT_IDEMPOTENCY_CONFLICT`. |
| **OBS-85-03** — Preview-confirmation binding & zero-write preview | **CORRECTED** | Expanded `ResultBulkCorrectionService.computeBulkDigest` to bind `collegeId`, `observationScope`, `metricCode`, `rawToken`, `normalizedMaxDecimal`, `assignedCredits`, `earnedCredits`, `eligibleCredits`, and `itemReason` in addition to candidate/correction revisions, versions, and target keys. Tampering with `earnedCredits` after preview is rejected (`409 RESULT_PREVIEW_STALE`). Preview performs zero DB writes. |
| **OBS-85-04** — Excluded observation protection & `CHANGED` vs `CONFLICT` reconciliation | **CORRECTED** | `ResultReimportReconciliationService.buildReconciliationPreview` previously skipped `ev.excluded() == true` when indexing `currentEffective`, allowing an excluded observation in a corrected file to be misclassified as `ADDED`. Corrected to index all `currentEffective` entries: incoming observations matching an `excluded` entry classify as `CONFLICT` (`proposedOperation = null`, `currentEffectiveValue = "EXCLUDED"`) and are blocked from `confirmReimportReconciliation` (`409 RESULT_REIMPORT_EXCLUDED_CONFLICT`). `OMITTED` entries remain preserved and `DV-08-12` exact conflict-target checks remain enforced. |
| **OBS-85-05** — Corrected XLSX & CSV reimport, reordered rows/columns & parser safeguards | **VERIFIED** | Verified end-to-end with both reordered CSV and live Apache POI `XSSFWorkbook` `.xlsx` bytes uploaded through `ResultImportService.upload` + `generatePreview` (`ResultSpreadsheetParser` / `DV-06-05` limits intact) and reconciled through `ResultReimportReconciliationService`, preserving `V21` `raw_token` and immutable mapping profiles. |

---

## 2. Changed Files & Updated Matrices

### 2.1 Changed Files in This Verification Round

| File | Summary of Minimal Necessary Changes |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultBulkCorrectionService.java` | Added shared `groupItemsByConnectedComponent` (Union-Find merge for same `(candidateId, partitionKey)` and client `dependencyGroupKey`), already-committed group idempotent replay short-circuit, and expanded `computeBulkDigest` binding |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultReimportReconciliationService.java` | Indexed `excluded` effective observations so reimport classifies matches as `CONFLICT` (`proposedOperation = null`) and blocks `confirmReimportReconciliation` with `RESULT_REIMPORT_EXCLUDED_CONFLICT` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultBulkAndReimportReconciliationIntegrationTest.java` | Added `obs85_dependencyGroupMergeIdempotentRetryExcludedGuardAndXlsxReimport` covering `OBS-85-01`–`05` including live Apache POI `.xlsx` reimport |

### 2.2 Updated Dependency-Group & Reimport Reconciliation Matrices

| Bulk Scenario | Connected-Component & Transaction Outcome |
|---|---|
| Two items on same `(candidateId, partitionKey)` with distinct client keys (`SPLIT-1`, `SPLIT-2`) | Merged into one atomic group; failure in item #2 rolls back item #1 (`BLOCKED`, 0 revisions) |
| Two independent partitions (`GRP-A` valid, `GRP-B` invalid) | `GRP-A` commits (`APPLIED`); `GRP-B` rolls back atomically (`BLOCKED`) |
| Same-key retry after partial commit | Already-committed `GRP-A` returns `APPLIED` idempotently without duplicate revisions/outbox rows |
| Tampered `earnedCredits` / `rawToken` after preview | Rejected (`409 RESULT_PREVIEW_STALE`) |

| Reimport Scenario vs Effective (`V21`+`V23`) State | Disposition & Confirmation Guard |
|---|---|
| Matches active `REPLACE`d effective observation | `UNCHANGED` (no mutation) |
| Differs from non-conflicting effective observation | `CHANGED` -> `REPLACE` when selected |
| New valid observation not in effective state | `ADDED` -> `ADD` when selected |
| Present in effective state, absent from corrected file | `OMITTED` -> preserved without deletion |
| Matches explicitly `EXCLUDE`d effective observation | `CONFLICT` (`proposedOperation = null`) -> blocked (`409 RESULT_REIMPORT_EXCLUDED_CONFLICT`) |
| Unresolved target/token or duplicate canonical key | `AMBIGUOUS` -> blocked (`409 RESULT_REIMPORT_AMBIGUOUS`) |

---

## 3. Focused Test Commands & Outcomes

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultBulkAndReimportReconciliationIntegrationTest,ResultCorrectionAndIssueIntegrationTest,ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Observed Result:** `Tests run: 24, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultBulkAndReimportReconciliationIntegrationTest`: **3/3 PASS**
  - `ResultCorrectionAndIssueIntegrationTest`: **4/4 PASS**
  - `ResultCompletenessAndConflictIntegrationTest`: **4/4 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 4. `DV-08-12` & Research Traceability

| ID | Disposition | Evidence |
|---|---|---|
| `DV-08-12` | **VERIFIED** | `ResultCorrectionAndIssueService.matchesConflictTarget`; generic partition conflict cannot authorize unrelated `CONFLICT_RECONCILE` |
| `RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `BD-08-13`–`23`, `IG-08-01`–`20` | **IMPLEMENTED & VERIFIED** | `24/24 PASS` on isolated `V23`; `V21` immutable; `DV-06-05` parser limits intact; `auto-worker.enabled=false` |

---

## 5. Remaining Limitations & Module 8.6 Readiness

- **Deferred to Modules 8.6–8.8:** Automatic validation worker claiming, revalidation execution, dependent-peer invalidation, `READY_FOR_PROCESSING` publication, and Phase 09 verify-and-lock contract (Module 8.6); frontend UI (Modules 8.7–8.8).
- **Deferred to Phase 09:** Authoritative result calculation, attempt selection, promotion, and backlog writes.
- **Preserved Limitations:** `DV-08-02`–`04`, `DV-08-08`–`11`, `DV-08-13`–`15`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.6 Readiness:** Verified and ready for Module 8.6 automatic validation worker and readiness publication.
