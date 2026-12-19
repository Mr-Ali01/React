# Acadlytic — Module 9.5 Final Focused Verification Report v1.1

**Module:** 9.5 — Result Processing Orchestration & Governance  
**Phase:** 09 — Result Processing & Calculation  
**Verification Scope:** Consolidated Final Focused Verification & Minimal Corrections (`OBS-95-01`–`07`)  
**Status:** VERIFIED — READY FOR OWNER APPROVAL  
**Date:** 2026-12-19  
**Git Baseline:** `ecaea55` (Phase 08 `DEVELOPMENT_CLOSED`; uncommitted Phase 09 work preserved)  
**Database Verification Environment:**
- Owner-managed disposable MySQL `8.4.0` on `127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`, Flyway `V24` (`98` base tables, verified in `@BeforeAll` of every integration test).
- Persistent development database `127.0.0.1:3306/acadlytic` untouched at Flyway `V23` (`83` base tables).

---

## 1. Executive Summary & Corrections Applied

Source inspection against the approved Phase 09 Functional Specification v1.0, Consolidated Technical Implementation Plan v1.1, and `OBS-95-01`–`07` uncovered **five concrete defects** in the initial Module 9.5 implementation and one null-safety edge case in `ResultAggregateCalculationService`. All were fixed minimally and verified post-edit:

1. **Server-derived preview digest verification (`OBS-95-01`):** `confirmProcessing` previously accepted client-supplied `previewDigest` and `dependencyDigest` without recomputing `computePreview` on the server. Extracted `computePreview(collegeId, items)` and enforced server-side `previewDigest`/`dependencyDigest` verification for all new confirmation requests (`RESULT_PROCESSING_PREVIEW_MISMATCH`, `409 Conflict`).
2. **Atomic `FOR UPDATE` claim-generation fencing (`OBS-95-02`, `DV-09-03`):** `processDependencyGroupInTx` previously used a non-locking `SELECT COUNT(*)` (`isRequestClaimActive`) at entry. Added `lockAndVerifyActiveClaim` (`SELECT ... FOR UPDATE` on `result_processing_request` acquired after `verifyAndLockForProcessing` locks `colleges`) so no concurrent reclaim can steal the active claim before commit.
3. **Cross-semester cumulative dependency grouping (`OBS-95-03`):** Changed dependency group key in `computePreview` and `confirmProcessing` from `enrollmentId:curriculumId:semesterId` to `enrollmentId:curriculumId` so multiple semesters of the same enrollment/curriculum execute in one atomic `REQUIRES_NEW` group rather than racing on cumulative aggregates.
4. **Discrepancy governance & atomic aggregate refresh (`OBS-95-04`, `DV-09-06`):** `reviewDiscrepancy` now rejects `NONE`/`RESOLVED` revisions (`DISCREPANCY_NOT_REVIEWABLE`), rejects `APPROVED_OFFICIAL`/`APPROVED_CALCULATED` when that side's evidence is missing (`DISCREPANCY_EVIDENCE_MISSING`), requires a `SEALED` & `VERIFIED` `PolicyProcessingRule`, and atomically calls `aggCalcService.calculateAndPersistSemesterAggregates(...)` after refreshing the effective contribution. Also guarded `Set.of("WITHHELD", "PENDING", "INCOMPLETE").contains(r.effectiveOutcome())` against `null` `effectiveOutcome` in `ResultAggregateCalculationService.revalidateContributions`.
5. **Exact-scope retry reopening (`OBS-95-06`):** `retryFailedRequest` previously called `tryReclaimExpiredRequest` (which requires `status='IN_PROGRESS' AND lease_expires_at < now`) on `PARTIAL`/`FAILED` requests, leaving `claim_token`/`claim_generation` unchanged. Added `reopenFailedOrPartialRequest` (`status IN ('PARTIAL', 'FAILED')`) to atomically bump `claim_generation`, set `status='IN_PROGRESS'`, and assign a fresh `claim_token` and lease.

---

## 2. Individual Observation Dispositions (`OBS-95-01`–`07`)

| Observation | Disposition | Code & Test Evidence |
|---|---|---|
| **OBS-95-01 — Preview and Confirmation** | **PASS (Corrected & Verified)** | `ResultProcessingOrchestratorService.previewProcessing` runs `@Transactional(readOnly = true)` with zero business writes and records `RESULT_PROCESSING_PREVIEWED` in a separate `REQUIRES_NEW` transaction. `confirmProcessing` recomputes `computePreview` for new requests and rejects tampered/stale `previewDigest` or `dependencyDigest` with `409 Conflict` (`RESULT_PROCESSING_PREVIEW_MISMATCH`). Verified in `ResultProcessingOrchestrationIntegrationTest.fullLifecycle_previewConfirmReplay_tamperedPreviewAndStale_andHttpSecurity`. |
| **OBS-95-02 — Transaction Fencing and Recovery** | **PASS (Corrected & Verified)** | `processDependencyGroupInTx` acquires `lockAndVerifyActiveClaim` (`FOR UPDATE`) after `verifyAndLockForProcessing`, and Phase C executes `finalizeProcessingRequestWithFencing`. Verified expired-lease reclaim (`claim_generation` 1 -> 2) and rejection of stale `gen=1` by both `lockAndVerifyActiveClaim` and `finalizeProcessingRequestWithFencing` in `ResultProcessingOrchestrationIntegrationTest.fencingReclaim_retryPartial_andDiscrepancyGovernance_withAggregateRefresh`. |
| **OBS-95-03 — Dependency Group Atomicity** | **PASS (Corrected & Verified)** | Dependency group key updated to `enrollmentId:curriculumId` in `computePreview` and `confirmProcessing`. Each group runs in `requiresNewTx` (`PROPAGATION_REQUIRES_NEW`); group failures roll back cleanly and mark group outcomes in `recordGroupFailureInRecoveryTx` without affecting independent groups. Verified in `ResultProcessingOrchestrationUnitTest` and `ResultProcessingOrchestrationIntegrationTest`. |
| **OBS-95-04 — Discrepancy Governance** | **PASS (Corrected & Verified)** | `reviewDiscrepancy` enforces `REVIEW_REQUIRED`/`BLOCKED` state, mandatory `reason`, `expectedAttemptVersion` optimistic locking, `SEALED`+`VERIFIED` processing rule, missing-evidence rejection, effective contribution update, and atomic `calculateAndPersistSemesterAggregates` refresh while preserving `official_*` and `calculated_*` columns untouched. Verified end-to-end in `ResultProcessingOrchestrationIntegrationTest`. |
| **OBS-95-05 — Processing Modes and Completeness** | **PASS (Verified within Scope)** | End-to-end `CALCULATE_FROM_DATA` (`cand1`, `COMPLETED`/`PROCESSED`) and `IMPORT_AND_VERIFY` (`cand2`, `DISCREPANCY_REVIEW_REQUIRED` -> `reviewDiscrepancy` -> `RESOLVED` + effective aggregate) verified in `ResultProcessingOrchestrationIntegrationTest`. Inherited `IMPORT_OFFICIAL`, credit rules, exact `BigDecimal` arithmetic, exceptional statuses, electives, senior-entry gaps, and `FULL`/`PARTIAL`/`AMENDED` completeness verified in Module `9.2`, `9.3`, and `9.4` regression suites (`10 / 10 PASS` post-edit). |
| **OBS-95-06 — Retry, Idempotency and Historical Governance** | **PASS (Corrected & Verified)** | `reopenFailedOrPartialRequest` reopens `PARTIAL`/`FAILED` requests with incremented `claim_generation`; `executeGroupsAndFinalize` skips already-`PROCESSED` partitions using persisted `request_scope_json`. Idempotent replay (`idempotentReplay=true`) and `409` payload-conflict rejection verified. Ordinary processing/discrepancy review never deletes revisions or bypasses Owner recalculation (`DV-09-01`–`02` preserved for Module 9.6). |
| **OBS-95-07 — API, Audit and Regression** | **PASS (Verified)** | `MockMvc` verified `COLLEGE_ADMIN` `200` on `/dashboard` and `/requests?page=0&size=10`, `403` on missing CSRF token (`POST /preview`), `400` on invalid request body (`POST /confirm`), `403` for `SUPER_ADMIN` (`MockMvc` + direct call), cross-tenant `404` for College B, and Phase 07 `result_observation` immutability (`5` rows preserved). |

---

## 3. `DV-09-01`–`11` & `DV-08-11` Dispositions (End-to-End vs Inherited)

| Gate | Disposition | Scope Distinction |
|---|---|---|
| `DV-09-01`, `DV-09-02` | **PRESERVED FOR MODULE 9.6** | Owner-authorized historical recalculation and policy-amendment impact remain unimplemented in Module 9.5 by design. |
| `DV-09-03` | **VERIFIED END-TO-END (Module 9.5)** | `FOR UPDATE` claim-generation fencing, expired lease reclaim, stale-digest `STALE` isolation, and `REQUIRES_NEW` atomic groups verified in `ResultProcessingOrchestrationIntegrationTest`. |
| `DV-09-04`, `DV-09-05` | **INHERITED + REGRESSION VERIFIED** | Exact `BigDecimal`/rounding, credit rules, exceptional statuses, electives, and `FULL`/`PARTIAL`/`AMENDED` enforced by Modules 9.2/9.3/9.4 and verified via post-edit regression (`10 / 10 PASS`). |
| `DV-09-06` | **VERIFIED END-TO-END (Module 9.5)** | `IMPORT_AND_VERIFY` discrepancy blocked from silent publication (`DISCREPANCY_REVIEW_REQUIRED`), resolved via `reviewDiscrepancy` with atomic effective aggregate refresh, and protected against re-review / missing evidence. |
| `DV-09-07`, `DV-09-08`, `DV-09-09` | **INHERITED + REGRESSION VERIFIED** | Live contribution eligibility, policy/scale compatibility, and publication completeness enforced by `verifyAndLockForProcessing` + Modules 9.3/9.4 (`10 / 10 PASS`). |
| `DV-09-10` | **VERIFIED END-TO-END (Module 9.5)** | Effective pointers (`effective_revision_id`, `result_effective_contribution`, `result_effective_semester_aggregate`) replaced atomically without deleting prior revisions. |
| `DV-09-11` | **VERIFIED (9.5 + Inherited)** | `CALCULATE_FROM_DATA` and `IMPORT_AND_VERIFY` verified end-to-end through `ResultProcessingOrchestratorService`; `IMPORT_OFFICIAL` verified in inherited Module 9.2/9.3/9.4 engines (`10 / 10 PASS`). |
| `DV-08-11` | **INHERITED + REGRESSION VERIFIED** | Single canonical `result_effective_contribution` per `(enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)` enforced by Module 9.4 + `ResultProcessingFoundationRepository`. |

---

## 4. Executed Verification Results (Post-Final-Edit, No Double-Counting)

All newly executed tests below ran **after the final code edits** against isolated MySQL `8.4.0` (`127.0.0.1:33371`, Flyway `V24`, `98` base tables):

1. **Module 9.5 Focused Unit & Integration Suites:**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultProcessingOrchestrationUnitTest,ResultProcessingOrchestrationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **3 / 3 PASS** (`ResultProcessingOrchestrationIntegrationTest`: **2 / 2 PASS**; `ResultProcessingOrchestrationUnitTest`: **1 / 1 PASS**; `BUILD SUCCESS`).
2. **Affected Dependency Regression Suites (Phase 08 & Modules 9.1–9.4):**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultProcessingFoundationIntegrationTest,ResultAggregateCalculationIntegrationTest,ResultEffectiveAttemptSelectionIntegrationTest,ResultValidationOrchestrationAndReadinessIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **10 / 10 PASS** (`BUILD SUCCESS`; includes `ResultValidationOrchestrationAndReadinessIntegrationTest`: `3 / 3 PASS` plus Modules `9.1`, `9.3`, `9.4` integration suites totaling `10 / 10 PASS`).

### Reused Unchanged Baselines (Not Re-Run, Not Double-Counted)
- Module 9.2 (`ResultSubjectCalculationIntegrationTest` / unit tests): `10 / 10 PASS` (Module 9.2 Final Focused Verification Report v1.1).
- Phase 08 Final Closure Baseline: `61 / 61 PASS` (including `ResultValidationOrchestrationAndReadinessIntegrationTest`, which was re-executed above).

---

## 5. Preserved Guardrails

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23` (`83` base tables)**.
- `V1`–`V24` Flyway migrations remain unmodified.
- `app.results.processing.enabled` and all Phase 09 feature gates remain **disabled by default**.
- `EXT-07-01–02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-09-01–02`, and all existing limitations remain preserved.
- No Module `9.6`–`9.8` implementation, frontend changes, Master Context edits, or Git commits/pushes were performed.
