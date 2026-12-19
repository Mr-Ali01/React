# Acadlytic — Module 9.5 Implementation Report v1.0

**Module:** 9.5 — Result Processing Orchestration & Governance  
**Phase:** 09 — Result Processing & Calculation  
**Status:** IMPLEMENTED — READY FOR OWNER VERIFICATION  
**Date:** 2026-12-19  
**Git Baseline:** `ecaea55` (Phase 08 `DEVELOPMENT_CLOSED`; uncommitted Phase 09 Modules 9.1–9.5 work preserved)  
**Database Baseline:**
- Persistent development database: MySQL `8.4.0` on `127.0.0.1:3306/acadlytic`, Flyway `V23`, `83` base tables (untouched).
- Isolated verification database: MySQL `8.4.0` on `127.0.0.1:33371` (`datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`), Flyway `V24` (`98` base tables).

---

## 1. Executive Summary

Module 9.5 implements the **Result Processing Orchestration & Governance** layer on top of the approved Module 9.1 (`V24`) foundation, Module 9.2 subject/component engine, Module 9.4 effective attempt selection service, and Module 9.3 semester/cumulative aggregation engine.

Key implemented capabilities:
- **Zero-write processing preview** (`previewProcessing`) bound to exact confirmed partitions, candidate revisions, correction revisions, validation digests, and dependency digests, with `REQUIRES_NEW` audit recording (`RESULT_PROCESSING_PREVIEWED`) so the preview calculation transaction remains strictly `@Transactional(readOnly = true)`.
- **Non-blocking 3-phase `REQUIRES_NEW` confirmation orchestration** (`confirmProcessing`, `OBS-09-01`, `DV-09-03`):
  - **Phase A (Short TX):** Locks eligible College, checks idempotency key / canonical payload digest (`409` conflict on mismatch), returns cached receipt on idempotent replay, or claims/reclaims (`claim_token`, `claim_generation`, lease expiry) the `result_processing_request`.
  - **Phase B1..Bn (Independent Dependency-Group TXs):** Each independent `(enrollmentId, curriculumId, semesterId)` dependency group executes in its own `REQUIRES_NEW` transaction (`processDependencyGroup`), verifying active claim generation (`isRequestClaimActive`), calling `ResultReadinessService.verifyAndLockForProcessing(...)` (`Propagation.MANDATORY`), invoking `ResultSubjectCalculationService`, `ResultEffectiveAttemptSelectionService`, and `ResultAggregateCalculationService`, atomically writing authoritative revisions, subject/component outcomes, effective contributions, and effective aggregates, and recording per-partition outcomes (`PROCESSED`, `STALE`, `FAILED`).
  - **Phase C (Short TX):** Finalizes request status (`COMPLETED`, `PARTIAL`, `FAILED`) only if the active `claim_token` and `claim_generation` still match, preventing stale executors from overwriting reclaimed requests.
- **Failed request retry** (`retryFailedRequest`) for `FAILED` or `PARTIAL` requests.
- **Discrepancy governance** (`reviewDiscrepancy`, `listDiscrepancyReviews`) for `IMPORT_AND_VERIFY` `REVIEW_REQUIRED` / `BLOCKING` revisions, allowing authorized `COLLEGE_OWNER` / `COLLEGE_ADMIN` reviewers to approve `APPROVED_OFFICIAL` or `APPROVED_CALCULATED` values with mandatory reason, optimistic version check, effective contribution & aggregate refresh, and audit logging.
- **Feature-gated & tenant-scoped REST API** (`/api/v1/college/results/processing/*`) gated by `app.results.processing.enabled=true` (disabled by default) and `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`, explicitly excluding `SUPER_ADMIN` and cross-tenant access.

---

## 2. Modified & Created Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `RESULT_PROCESSING_PREVIEWED`, `RESULT_PROCESSING_CONFIRMED`, `RESULT_PROCESSING_RETRIED`, `RESULT_DISCREPANCY_REVIEWED`. |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultProcessingDtos.java` | Added Module 9.5 request/response DTOs (`ProcessingPartitionSelectionItem`, `ProcessingPreviewCommand/PartitionView/Result`, `ProcessingConfirmCommand/Result`, `ProcessingDashboardSummaryView`, `DiscrepancyReviewCommand/Result`). |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | Added partition outcome updates, claim-generation fencing check (`isRequestClaimActive`), request listing/counting, processed/failed counts, attempt/revision sequencing, exam/coverage/semester lookups, allocated subjects lookup, and discrepancy review updates/queries. |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultProcessingOrchestratorService.java` | Implemented `getDashboardSummary`, `listEligiblePartitions`, `listProcessingRequests`, `getProcessingRequestDetail`, `listDiscrepancyReviews`, `previewProcessing`, `confirmProcessing`, `retryFailedRequest`, and `reviewDiscrepancy`. |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultProcessingController.java` | Exposed `/api/v1/college/results/processing/*` endpoints under `app.results.processing.enabled=true` and `COLLEGE_OWNER`/`COLLEGE_ADMIN` authorization. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultProcessingOrchestrationUnitTest.java` | Unit test verifying deterministic partition selection deduplication regardless of input order. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultProcessingOrchestrationIntegrationTest.java` | End-to-end integration tests covering preview, confirm, idempotent replay, `409` conflict, stale digest rejection, `SUPER_ADMIN` `403`, cross-tenant rejection, Phase 07 immutability, and discrepancy review workflow. |

---

## 3. API Inventory (`/api/v1/college/results/processing`)

All endpoints require `app.results.processing.enabled=true` and `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")`.

| Method | Path | Handler | Description |
|---|---|---|---|
| `GET` | `/dashboard` | `dashboard()` | Returns ready/not-ready/stale counts, processed partition count, failed request count, and recent requests. |
| `GET` | `/eligible-partitions` | `eligiblePartitions(page, size)` | Paginated `READY_FOR_PROCESSING` partitions from Phase 08 readiness queue. |
| `POST` | `/preview` | `preview(command, http)` | Zero-business-write preview computing deterministic `previewDigest` and `dependencyDigest`. |
| `POST` | `/confirm` | `confirm(command, http)` | Idempotent 3-phase `REQUIRES_NEW` processing confirmation. |
| `GET` | `/requests` | `requests(page, size)` | Paginated processing requests for the current College. |
| `GET` | `/requests/{requestId}` | `requestDetail(requestId)` | Request header and per-partition outcomes. |
| `POST` | `/requests/{requestId}/retry` | `retry(requestId, http)` | Retries a `FAILED` or `PARTIAL` processing request. |
| `GET` | `/revisions/{revisionId}/discrepancies` | `discrepancyReviews(revisionId)` | Lists discrepancy review audit records for a revision. |
| `POST` | `/discrepancies/review` | `reviewDiscrepancy(command, http)` | Resolves a `REVIEW_REQUIRED` / `BLOCKING` discrepancy with `APPROVED_OFFICIAL` or `APPROVED_CALCULATED` and refreshes effective pointers. |

---

## 4. Processing-Mode & Discrepancy Matrix

| Mode | Calculation Behavior | Discrepancy Handling | Effective Publication |
|---|---|---|---|
| `IMPORT_OFFICIAL` | Uses imported official subject/component marks, grades, grade points, credits, and outcomes. | No official-vs-calculated discrepancy check. | Publishes effective subject outcomes, contributions, and aggregates when valid. |
| `CALCULATE_FROM_DATA` | Computes subject totals, grades, grade points, credits, and SGPA/CGPA from component/subject inputs using sealed rules. | No official-vs-calculated discrepancy check. | Publishes calculated effective outcomes and aggregates. |
| `IMPORT_AND_VERIFY` | Preserves imported official values and independently computes calculated values for comparison against policy tolerance. | Within tolerance -> `MATCHED`/`NONE`; exceeds tolerance -> `REVIEW_REQUIRED` or `BLOCKING` (`DiscrepancyDispositionRule`). | Unresolved `REVIEW_REQUIRED`/`BLOCKING` outcomes do not silently publish effective results until `reviewDiscrepancy` resolves them (`APPROVED_OFFICIAL` / `APPROVED_CALCULATED`). |

---

## 5. Transaction Boundaries, Concurrency, Idempotency & Fencing (`OBS-09-01`, `DV-09-03`)

- **No Outer College Lock Across Inner Writes (`OBS-09-01`):** `confirmProcessing` is non-transactional at the outer method level and uses `TransactionTemplate` with `PROPAGATION_REQUIRES_NEW` for Phase A (request registration/claim), each Phase B dependency group `(enrollmentId, curriculumId, semesterId)`, and Phase C (finalization).
- **Idempotency & Payload Binding:** `(college_id, idempotency_key)` uniquely identifies a processing request. Replaying the exact canonical `payload_digest` returns the existing receipt (`idempotentReplay=true`); reusing the key with a modified `previewDigest`, `dependencyDigest`, or partition selection throws `409 Conflict`.
- **Claim-Generation Fencing (`DV-09-03`):** Every Phase B dependency-group transaction and Phase C finalization checks `isRequestClaimActive(collegeId, requestId, claimToken, claimGeneration)`. Expired leases can be reclaimed with an incremented `claim_generation`, fencing out any stalled executor.
- **Phase 08 Readiness Lock:** Every Phase B group invokes `ResultReadinessService.verifyAndLockForProcessing(...)` (`Propagation.MANDATORY`) against the exact `confirmedRevision`, `correctionRevision`, `validationDigest`, and `dependencyDigest`. Stale partitions fail their group cleanly as `STALE` without corrupting independent groups.

---

## 6. Downstream Verification Gates & Research Traceability

| Gate / Requirement | Module 9.5 Disposition |
|---|---|
| `DV-09-03` (Claim-generation fencing, stale rejection, atomic groups) | **Satisfied & verified** via 3-phase `REQUIRES_NEW` orchestration, `isRequestClaimActive`, and stale-digest `STALE` outcome test. |
| `DV-09-04` / `DV-09-08` (Exact arithmetic, policy compatibility) | **Preserved & invoked** through Module 9.2 and Module 9.3 engines during Phase B. |
| `DV-09-05` (Credit rules, exceptional statuses, electives, `FULL`/`PARTIAL`/`AMENDED`) | **Preserved & invoked** through Module 9.2, 9.4, and 9.3 engines. |
| `DV-09-06` (Discrepancy management & `REVIEW_REQUIRED`/`BLOCKING` protection) | **Satisfied & verified** via `reviewDiscrepancy`, `listDiscrepancyReviews`, and `ResultProcessingOrchestrationIntegrationTest`. |
| `DV-09-07` / `DV-09-09` (Live contribution eligibility & completeness) | **Satisfied & verified** via `verifyAndLockForProcessing` + Module 9.4/9.3 live checks. |
| `DV-09-10` (Atomic effective pointer replacement without deleting revisions) | **Satisfied**; Module 9.5 orchestration creates new revisions/outcomes and updates effective pointers atomically without deleting prior revisions. Owner-authorized historical recalculation remains scoped to Module 9.6. |
| `DV-09-11` (All 3 processing modes) | **Satisfied** in orchestrator and verified for `CALCULATE_FROM_DATA` and `IMPORT_AND_VERIFY` (`ResultProcessingOrchestrationIntegrationTest`). |
| `DV-08-11` (Duplicate contribution prevention) | **Preserved & enforced** via Module 9.4 canonical `effective_contribution` replacement. |
| `DV-09-01`, `DV-09-02` | **Preserved for Module 9.6** (Owner-authorized recalculation & policy amendment impact). |
| `RC-01–35`, `RI-01–26`, `RA-01–12`, `BD-09-01–27`, `IG-09-01–23` | **Preserved**; Phase 07 staged/confirmed observations remain immutable, tenant isolation and `SUPER_ADMIN` exclusion are enforced. |

---

## 7. Executed Verification Results

### Newly Executed Tests (Module 9.5 & Affected Regression)

1. **Module 9.5 Unit Test:**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B -Dtest=ResultProcessingOrchestrationUnitTest test`
   - Result: **1 / 1 PASS** (`BUILD SUCCESS`).
2. **Module 9.5 Integration Tests (Isolated MySQL `8.4.0` on `127.0.0.1:33371`, Flyway `V24`):**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultProcessingOrchestrationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **2 / 2 PASS** (`BUILD SUCCESS`, `66.82 s`).
3. **Affected Phase 08 & Module 9.1–9.4 Regression Suites (Isolated MySQL `8.4.0` on `127.0.0.1:33371`, Flyway `V24`):**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultProcessingFoundationIntegrationTest,ResultAggregateCalculationIntegrationTest,ResultEffectiveAttemptSelectionIntegrationTest,ResultValidationOrchestrationAndReadinessIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **10 / 10 PASS** (`BUILD SUCCESS`, `03:27 min`).

### Reused Baselines (Unchanged Scope)
- Module 9.1 Final Focused Verification Report v1.1 (`8 / 8 PASS`).
- Module 9.2 Final Focused Verification Report v1.1 (`10 / 10 PASS`).
- Module 9.4 Final Focused Verification Report v1.1 (`8 / 8 PASS`).
- Module 9.3 Final Focused Verification Report v1.1 (`8 / 8 PASS`).
- Phase 08 Final Closure Baseline (`61 / 61 PASS`).

---

## 8. Preserved Limitations & Next Module Readiness

- `app.results.processing.enabled` remains **disabled by default** in `application*.yml` until Phase 09 completion and cutover.
- Persistent development database `127.0.0.1:3306/acadlytic` remains at **Flyway `V23` (`83` base tables)**; `V24` was tested only on the isolated `127.0.0.1:33371` instance.
- `EXT-07-01`/`02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, and `DV-09-01`–`02` remain preserved for their respective downstream scopes.
- **Ready for Module 9.6** (Owner-Authorized Recalculation & Policy Impact) upon Owner review and authorization.
