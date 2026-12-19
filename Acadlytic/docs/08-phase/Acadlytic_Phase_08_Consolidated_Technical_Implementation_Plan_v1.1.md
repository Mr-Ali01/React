# Acadlytic — Phase 08 Consolidated Technical Implementation Plan v1.1

**Phase:** 08 — Result Validation & Correction  
**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Baseline:** Approved `BD-08-01`–`26`, `IG-08-01`–`12`, Modules `8.1`–`8.8`, and Phase 07 `V22` (`fc0c5da5a20cf31af920d107b43cedeeff1e3654`).  
**Verdict:** **PHASE 08 CONSOLIDATED TECHNICAL PLAN v1.1 — READY FOR FINAL OWNER APPROVAL**

---

## 1. `OBS-08-01`–`07` Resolution Matrix

| Observation | Resolution Summary |
|---|---|
| `OBS-08-01` — Durable validation orchestration | Transactional outbox rows written inside the confirmation/correction TX (never relying solely on `afterCommit` callbacks); sequence-numbered `request_generation` + `dedup_key` supports repeated validation requests for the same `(candidate_id, candidate_revision, partition_key)`; atomic worker claim with `lease_expires_at`, crash recovery, bounded retries (`max_attempts = 5`), dead-letter `FAILED` state, manual retry, and monotonic `(candidate_revision, correction_revision, request_generation)` publication guard so stale runs never publish readiness. Auto-execution flag (`app.results.validation.auto-worker.enabled=false`) stays disabled until Module `8.6`. |
| `OBS-08-02` — Correction overlay & revision semantics | Immutable effective-observation overlay (`result_correction_revision` + `result_correction_entry`) supporting `REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE` (audited where permitted), and `CONFLICT_RECONCILE`. `original_observation_id` is nullable (`ADD` needs no `V21` row). Deterministic overlay order (`V21` confirmed observations merged with ordered `result_correction_revision` entries up to target `correction_revision`). Omitted reimport rows never delete confirmed evidence. |
| `OBS-08-03` — Warning acknowledgment lifecycle | Stable `warning_fingerprint = SHA256(collegeId, candidateId, partitionKey, issueCode, targetScopeKey, normalizedFactsDigest, policyVersionId)` independent of transient run/issue IDs. Acknowledgment (`result_warning_acknowledgment`) persists across revalidation when `warning_fingerprint` and policy acknowledgment rules match, and auto-revokes (append-only `REVOKED` history row) when relevant facts/correction/policy change. Distinguishes `INFORMATION` (advisory), `WARNING` (acknowledgment-required only if policy permits), and `BLOCKING` (non-bypassable). Acknowledgment updates readiness directly without re-enqueuing an infinite validation loop. |
| `OBS-08-04` — Dependency fingerprints & readiness concurrency | Canonical `dependency_digest` covers all 8 required domains (Section 4). Verified source lock order: `AcademicTenantSupport` (`College` `PESSIMISTIC_WRITE` first → `Course` → `Curriculum` → `Subject`), `ResultPolicyRepository` (`FOR UPDATE`), and `ResultStagingService` (tenant write lock). Readiness (`result_partition_readiness`) binds `(candidate_id, candidate_revision, correction_revision, validation_run_id, validation_digest, dependency_digest)` and uses both immediate invalidation hooks and read-time/Phase-09 transactional `verifyAndLockForProcessing` rechecks. |
| `OBS-08-05` — Bulk correction & mapping reconciliation | Zero-write preview + explicit idempotent confirmation APIs for limited bulk correction (`POST /bulk-corrections/previews`, `POST /bulk-corrections/confirmations`) and reimport/mapping reconciliation. Partition bound lowered/aligned to `<= 50` partitions and `<= 500` entries per request (matching existing bounded controller `@Max(100)` pagination and `ManualDraftCreateCommand` `@Size(max = 200)` payload discipline) with atomic rollback per independent dependency group. |
| `OBS-08-06` — Shared Dataset Stage 2 traceability | Preserves `DS-F01`–`08` and restores exact `DS-V01`–`18` mapping (Section 6) with warning-acknowledgment, crash-recovery, and readiness-handoff subcases, plus `DS-OBS-01`–`05` resolution. |
| `OBS-08-07` — Implementation-ready contracts & `V23` review | Retains the 7 `V23` tables with refined columns/constraints (Section 3), explicit module source references, DTOs, error codes, focused tests, and `IMPORT_AND_VERIFY` boundary (completeness + internal consistency only; authoritative comparison stays in Phase 09). |

---

## 2. `OBS-08-01` — Durable Validation Orchestration (Aligned with `OutboxBatchClaimService`)

Reuses Acadlytic's proven outbox pattern (`OutboxProperties`, `OutboxBatchClaimService`, `OutboxEmailWorker`):
- **Enqueue inside TX:** `ResultStagingService.confirmCandidate` (Module `8.6` hook) and `ResultCorrectionService` write a `result_validation_outbox` row inside the **same database transaction** as the confirmation or correction commit. Confirmed staging never rolls back if validation later fails.
- **Request Identity & Repeated Requests:** Each outbox row carries `request_generation` (monotonically incremented per `(college_id, candidate_id, partition_key)`) and `dedup_key` (`SHA256` of `candidateId + candidateRevision + correctionRevision + partitionKey + triggerKind + dependencyDigest`). Uniqueness is on `(college_id, dedup_key)` rather than `(candidate_id, revision, partition_key)`, allowing legitimate repeated validation/revalidation requests after corrections or dependency changes while deduplicating duplicate clicks.
- **Worker Claim, Lease & Recovery:** Worker atomically claims `PENDING` (or expired `PROCESSING` where `lease_expires_at < UTC_NOW`) rows using `SELECT ... FOR UPDATE SKIP LOCKED` (batch `<= 20`), sets `status = PROCESSING`, `claim_token`, `lease_expires_at = NOW + 120s`, and increments `attempt_count`. On technical failure (`attempt_count < 5`), exponential backoff schedules `next_attempt_at`; at `attempt_count = 5`, row transitions to `FAILED` for manual retry (`POST /validation/outbox/{id}/retry`).
- **Stale Publication Guard:** Before publishing `result_partition_readiness`, `ResultValidationOrchestrator` re-locks `(college_id, candidate_id, partition_key)` and verifies no newer `(candidate_revision, correction_revision, request_generation)` exists; stale runs record `SUPERSEDED` without overwriting newer readiness.

---

## 3. `V23` Schema Design (`V23__result_validation_foundation.sql`)

Retains the **7** additive tables (`V1`–`V22` immutable; zero mutation of `V21` `result_observation`/`result_source`):

1. **`result_validation_outbox`**: `id`, `college_id`, `candidate_id`, `candidate_revision`, `correction_revision`, `partition_key`, `trigger_kind`, `request_generation`, `dedup_key`, `dependency_digest`, `status` (`PENDING|PROCESSING|COMPLETED|SUPERSEDED|FAILED`), `attempt_count`, `claim_token`, `lease_expires_at`, `next_attempt_at`, `last_error_code`, `created_at`, `updated_at`. Unique `(college_id, dedup_key)`; index `(status, next_attempt_at, lease_expires_at)`.
2. **`result_validation_run`**: `id`, `college_id`, `candidate_id`, `candidate_revision`, `correction_revision`, `outbox_id`, `policy_version_id`, `dependency_digest`, `validation_digest`, `status` (`COMPLETED|SUPERSEDED|TECHNICAL_ERROR`), `blocking_count`, `warning_count`, `info_count`, `executed_at`, `version`. Tenant-qualified FK `(college_id, candidate_id)` → `result_candidate`.
3. **`result_validation_issue`**: `id`, `college_id`, `validation_run_id`, `candidate_id`, `partition_key`, `observation_ref`, `issue_code`, `severity` (`BLOCKING|WARNING|INFORMATION`), `acknowledgment_eligible` (boolean), `warning_fingerprint` (`CHAR(64)`), `affected_scope`, `message`, `created_at`. Index `(college_id, candidate_id, severity, warning_fingerprint)`.
4. **`result_correction_revision`**: `id`, `college_id`, `candidate_id`, `partition_key`, `correction_revision` (monotonic per candidate), `source_kind` (`INDIVIDUAL|BULK_GRID|REIMPORT|MAPPING`), `reason`, `actor_user_id`, `idempotency_key`, `preview_digest`, `dependency_digest`, `created_at`. Unique `(college_id, candidate_id, correction_revision)` and `(college_id, idempotency_key)`.
5. **`result_correction_entry`**: `id`, `college_id`, `correction_revision_id`, `operation` (`REPLACE|ADD|MAPPING_CORRECTION|EXCLUDE|CONFLICT_RECONCILE`), `original_observation_id` (nullable FK → `result_observation`), `scope_kind`, `subject_assignment_id`, `component_code`, `metric_code`, `raw_token`, `normalized_decimal` (`DECIMAL(24,10)`), `grade_code`, `exceptional_status`, `created_at`.
6. **`result_warning_acknowledgment`**: `id`, `college_id`, `candidate_id`, `partition_key`, `warning_fingerprint` (`CHAR(64)`), `policy_version_id`, `status` (`ACTIVE|REVOKED`), `reason`, `actor_user_id`, `revoked_reason`, `revoked_by`, `idempotency_key`, `created_at`, `revoked_at`, `version`. Append-only state transitions; partial/filtered enforcement in service under tenant lock so at most one `ACTIVE` ack exists per `(college_id, candidate_id, partition_key, warning_fingerprint)`.
7. **`result_partition_readiness`**: `id`, `college_id`, `candidate_id`, `partition_key`, `candidate_revision`, `correction_revision`, `validation_run_id`, `policy_version_id`, `validation_digest`, `dependency_digest`, `readiness_state` (`NOT_READY|READY_FOR_PROCESSING|STALE`), `updated_at`, `version`. Unique `(college_id, candidate_id, partition_key)`.

---

## 4. `OBS-08-04` — Canonical Dependency Fingerprint & Phase 09 Contract

`dependency_digest = SHA256(canonical_json)` covering all 8 mandatory domains:
1. Student identity, finalized enrollment, and historical Semester placement.
2. Pinned Curriculum version and actual Student Subject/elective allocations.
3. Authority, regulation, effective scope, issuer external identifiers, and directional Subject equivalences.
4. Examination context (`REGULAR`/`SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT`) and publication release + declared coverage.
5. Sealed historical policy binding (`policy_version_id`, never silently rebound).
6. Effective overlay observation digest (`candidate_revision` + `correction_revision`).
7. Cross-source duplicate/conflict dependency state (linked provisional academic keys).
8. Active `warning_fingerprint` acknowledgments required by policy.

**Lock Order (Verified from `AcademicTenantSupport.java:61-62`, `ResultPolicyRepository.java:190`, `ResultStagingService.java:374`):**  
`College (PESSIMISTIC_WRITE)` → `ResultCandidate` → `ResultCorrectionRevision` / `ResultValidationRun` → `ResultPartitionReadiness`.  
**Phase 09 Handoff (`ResultReadinessService.verifyAndLockForProcessing`):** Inside Phase 09's transaction under the College-first lock, re-computes `dependency_digest`, verifies `readiness_state == READY_FOR_PROCESSING`, `blocking_count == 0`, all `acknowledgment_eligible` `WARNING`s have `ACTIVE` acknowledgments matching `warning_fingerprint`, and matches `(candidate_revision, correction_revision, validation_run_id, validation_digest, dependency_digest)`; on mismatch, marks `STALE` and rejects Phase 09 processing with `409 RESULT_READINESS_STALE`.

---

## 5. `OBS-08-05` & `OBS-08-07` — Module Contracts, Bounds & Acceptance Criteria

| Module | Source References & New Files | API / Service Contracts & Bounds | Focused Tests & Acceptance Criteria |
|---|---|---|---|
| **8.1** | Refs: `OutboxBatchClaimService`, `V21__result_staging_foundation.sql`. New: `V23__result_validation_foundation.sql`, `ResultValidationDtos.java`, `ResultValidationRepository.java`, `ResultValidationOutboxService.java`. | Outbox enqueue + `SKIP LOCKED` claim (`batch <= 20`, `lease = 120s`, `max_attempts = 5`). | Fresh `V1`–`V23` & `V22`→`V23` migration; repeated validation requests; crash lease expiry & `FAILED` isolation without rolling back `V21`. |
| **8.2** | Refs: `ResultPolicyService`, `ResultReferenceService`, `StudentSubjectAllocationService`. New: `ResultPolicyValidationEngine.java`. | Evaluates `BD-08-03`–`08` (`IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, `IMPORT_AND_VERIFY` completeness/consistency only; no Phase 09 calculation). | Invalid marks/precision, unallocated Subject, elective mismatch, grade/credit bounds, mode-specific completeness. |
| **8.3** | Refs: `ResultStagingService`, `ResultImportService`. New: `ResultCompletenessAndConflictValidator.java`. | Evaluates `BD-08-09`–`10` (`FULL`/`PARTIAL` coverage, `ZERO`/`BLANK`/`AB`/`WH`/`NA`, replay vs sitting vs amendment vs conflict). | Partial release non-blocking for excluded Subjects; duplicate vs conflict distinction; distinct sitting acceptance. |
| **8.4** | Refs: `ResultCandidateController`, `AuditEventType`. New: `ResultCorrectionService.java`, `ResultValidationController.java`. | `GET /validation/candidates/{id}`, `POST /validation/candidates/{id}/corrections` (`reason`, `expectedVersion`, `idempotencyKey`), `POST /validation/issues/{id}/acknowledgments`, `POST /validation/issues/{id}/revocations`. | Original `V21` observations immutable; `ADD`/`REPLACE`/`EXCLUDE` overlay; `BLOCKING` bypass returns `400`; ack persists across unchanged revalidation & revokes on fact change; `409` on stale version. |
| **8.5** | Refs: `ResultImportService`, `ResultMappingService`. New: `ResultBulkCorrectionService.java`. | `POST /validation/bulk-corrections/previews`, `POST /validation/bulk-corrections/confirmations` (`<= 50` partitions, `<= 500` entries, `previewDigest`, `idempotencyKey`, atomic per dependency group); reimport reconciliation preserves omitted rows. | Zero-write preview; partial group commit vs blocked group isolation; corrected reimport & mapping profile v2 reconciliation without deleting omitted confirmed rows. |
| **8.6** | Refs: `ResultStagingService.confirmCandidate`, `AcademicTenantSupport`. New: `ResultValidationOrchestrator.java`, `ResultReadinessService.java`. | Enables `app.results.validation.auto-worker.enabled`; `POST /validation/candidates/{id}/revalidate`, `POST /validation/outbox/{id}/retry`, `verifyAndLockForProcessing(...)`. | Auto-validation post-confirm; stale run suppression; dependency-change `STALE` invalidation; partial readiness; Phase 09 handoff lock check. |
| **8.7** | Refs: `navigation.ts`, `Sidebar.tsx`, `routes/index.tsx`, `resultService.ts`, `useResults.ts`, `DecimalTextInput.tsx`. New: `/college/results/validation/*` pages & Vitest suites. | Single `Validation & Correction` nav group; `409` preserves unsaved edits; SweetAlert2 after 200 only; Owner/Admin RBAC (`SUPER_ADMIN` excluded). UI reference screens required before implementation. | Navigation, issue filtering, correction + ack flows, bulk grid preview/confirm, `409` input preservation, `tsc -b` & `vite build`. |
| **8.8** | Refs: `testing/shared-dataset/`, `SharedDatasetStage1VerificationTest.java`. New: Stage 2 `DS-V01`–`18`, `DS-OBS-01`–`05` loader tests. | Isolated disposable MySQL `8.4.0` (`V23`) fixture load + verification; fails closed on `3306`/`acadlytic`. | All `DS-V01`–`18` & `DS-OBS-01`–`05` PASS; Phase 07 regression PASS; no `V24`/authoritative Result writes. |

---

## 6. `OBS-08-06` — Shared Testing Dataset Stage 2 Scenario Trace (`DS-V01`–`18`)

Preserves `DS-F01`–`08` and maps `DS-V01`–`18` cleanly:
- `DS-V01` Negative/excessive marks (`8.2`)
- `DS-V02` Missing mandatory components (`8.2`)
- `DS-V03` Invalid decimal precision (`>10` fractional digits) (`8.2`)
- `DS-V04` Unknown/unallocated Subjects (`8.2`)
- `DS-V05` Elective mismatch (`8.2`)
- `DS-V06` Invalid grade/grade point (`8.2`)
- `DS-V07` Credit inconsistencies (`8.2`)
- `DS-V08` Identical duplicates (`8.3`)
- `DS-V09` Conflicting results (`8.3`)
- `DS-V10` Partial publication completeness (`8.3`)
- `DS-V11` Missing historical placement (`8.2`)
- `DS-V12` Exceptional statuses (`AB`, `WH`, `NA`) (`8.3`)
- `DS-V13` Individual correction & revalidation (incl. subcases `DS-V13a` warning acknowledgment persistence/revocation) (`8.4`, `8.6`)
- `DS-V14` Bulk correction & corrected reimport (`8.5`)
- `DS-V15` Stale dependencies (Curriculum/Release change revoking readiness) (`8.6`)
- `DS-V16` Cross-tenant access rejection (`8.4`, `8.5`, `8.6`)
- `DS-V17` Partial processing readiness (incl. subcase `DS-V17a` Phase 09 `verifyAndLockForProcessing` handoff check) (`8.6`)
- `DS-V18` Concurrent correction & stale revision (incl. subcase `DS-V18a` outbox worker crash/lease recovery) (`8.1`, `8.4`, `8.6`)

Also resolves `DS-OBS-01`–`05` via actual isolated disposable MySQL `8.4.0` fixture loading, live academic/policy relationship checks, complete partial-confirmation expectations, corrected-reimport execution, and demonstrated loader write-path safety.

---

## 7. Remaining Blockers & Preserved Limitations
- **Blockers:** None for Module `8.1` initiation upon Owner approval of this `v1.1` plan.
- **Preserved Limitations:** `0/6` actual university export verification (`EXT-07-01`), SPPU conversion contradiction blocker (`EXT-07-02`), `DV-06-05` production multi-instance profiling, `DV-06-11` deployment remediation, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, and combined Phase 07–09 manual browser acceptance deferred until Phase 09 completion.
