# Acadlytic — Phase 08 Consolidated Technical Implementation Plan v1.0

**Phase:** 08 — Result Validation & Correction  
**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Status:** **PHASE 08 CONSOLIDATED TECHNICAL PLAN READY FOR OWNER REVIEW**

---

## 1. Repository Inspection Baseline

Inspected actual repository state at Git checkpoint `fc0c5da5a20cf31af920d107b43cedeeff1e3654`:
- **Persistent DB:** MySQL `8.4.0`, Flyway `V22`, `76` base tables (`V18`–`V22` additive Result tables verified).
- **Existing Phase 07 Backend (`com.acadlytic.modules.results`):** `ResultStagingService` (`confirmCandidate` commits `result_confirmation_receipt` and freezes `result_candidate_revision`), `ResultStagingRepository`, `ResultImportService`, `ResultMappingService`, `ResultManualEntryService`, `ResultReferenceService`, `PolicyAssignmentService`, `ResultPolicyService`.
- **Existing Phase 07 Frontend (`frontend/src/pages/college/results/`):** 11 pages wired under `/college/results/*`, `resultService.ts`, `useResults.ts`, `queryKeys.ts`, `ResultStatusBadge.tsx`, `PreliminaryIssueList.tsx`, `DecimalTextInput.tsx`.
- **Shared Testing Dataset Stage 1 (`testing/shared-dataset/`):** Uncommitted Stage 1 artifacts (`DS-F01`–`DS-F08`, `generate_dataset.py`, `SharedDatasetStage1VerificationTest` 3/3 PASS) — preserved untouched during planning.

---

## 2. Module Breakdown & Dependency Sequence

```
8.1 Validation Domain & Persistence Foundation (V23 + Durable Outbox)
  ├── 8.2 Academic & Result Policy Validation Engine
  ├── 8.3 Completeness, Duplicate & Conflict Validation
  │     └── 8.4 Issue Management & Individual Correction
  │     └── 8.5 Bulk Correction & Reimport Reconciliation
  │           └── 8.6 Revalidation, Readiness & Phase 09 Handoff + Enable Auto-Validation Hook
  │                 └── 8.7 Validation & Correction Frontend
  │                       └── 8.8 Consolidated Verification, Dataset Stage 2 & Closure
```

*Critical Sequencing Rule (`BD-08-02` / `IG-08-08`):* `8.1` creates the durable outbox/queue table and validation lifecycle entities, but automatic post-confirmation execution is **not** enabled until `8.2`, `8.3`, and `8.6` orchestration workers are implemented.

---

## 3. Persistence & Additive Migration Design (`V23`)

Reuses `V21` (`result_source`, `result_candidate`, `result_candidate_revision`, `result_observation`, `result_issue`, `result_confirmation_receipt`) as immutable staging evidence. Adds **Phase 08 validation & correction tables** in `V23__result_validation_foundation.sql` (strictly additive; `V1`–`V22` untouched):

| Table | Responsibility | Key Constraints & Indexes |
|---|---|---|
| `result_validation_outbox` | Durable post-confirmation validation trigger (`PENDING`, `PROCESSING`, `COMPLETED`, `FAILED`) | Unique `(college_id, candidate_id, revision_number, partition_key)`; retry count + `next_attempt_at` index |
| `result_validation_run` | Immutable validation execution record bound to `(candidate_id, candidate_revision, correction_revision, dependency_digest)` | Tenant-qualified FK `(college_id, candidate_id)`; optimistic `version`; status + timestamp index |
| `result_validation_issue` | Detailed Phase 08 issues (`BLOCKING`, `WARNING`, `INFORMATION`), stable code, target scope, resolution/acknowledgment state | FK to `result_validation_run`; index `(college_id, candidate_id, severity, resolved)` |
| `result_correction_revision` | Immutable successor correction header (`correction_revision`, `reason`, `actor_id`, `source_kind`, `idempotency_key`) | Unique `(college_id, candidate_id, correction_revision)`; unique `(college_id, idempotency_key)` |
| `result_correction_entry` | Corrected/overlay observation values (`DECIMAL(24,10)` + `raw_token`) linked to original `result_observation.id` | Never mutates `V21` `result_observation`; FK to `result_correction_revision` |
| `result_warning_acknowledgment` | Audit-logged acknowledgment for policy-permitted `WARNING` issues (`reason`, `actor_id`, `validation_run_id`) | Unique active ack per `(college_id, validation_issue_id)` |
| `result_partition_readiness` | Current readiness head per `(candidate_id, partition_key)` (`NOT_READY`, `READY_FOR_PROCESSING`, `STALE`) | Unique `(college_id, candidate_id, partition_key)`; stores `validation_run_id`, `policy_version_id`, `dependency_digest`, optimistic `version` |

---

## 4. Detailed Module Scope (`8.1`–`8.8`)

### Module 8.1 — Validation Domain & Persistence Foundation
- **Scope:** `V23__result_validation_foundation.sql`, `ResultValidationDtos.java`, `ResultValidationRepository.java`, `ResultValidationOutboxService.java`, and post-commit enqueue hook in `ResultStagingService.confirmCandidate` (using `TransactionSynchronization` / transactional outbox write in the same confirmation TX so confirmed staging never rolls back if validation fails later).
- **Tests:** Fresh `V1`–`V23` + `V17`/`V22`→`V23` migration test, outbox deduplication & failure preservation test.

### Module 8.2 — Academic & Result Policy Validation Engine
- **Scope:** `ResultPolicyValidationEngine.java` evaluating `BD-08-03`–`BD-08-08`: historical authority/regulation scope, unambiguous enrollment & leading-zero Hall Ticket / external ID checks, pinned Curriculum & elective allocations, `DECIMAL(24,10)` precision, marks bounds, grade/alias/credit validation, and distinct `IMPORT_OFFICIAL` / `CALCULATE_FROM_DATA` / `IMPORT_AND_VERIFY` checks.
- **Exclusions:** No authoritative SGPA/CGPA/percentage calculation.

### Module 8.3 — Completeness, Duplicate & Conflict Validation
- **Scope:** `ResultCompletenessAndConflictValidator.java` evaluating `BD-08-09`–`BD-08-10`: `FULL` vs `PARTIAL` publication coverage completeness, `ZERO` vs `BLANK` vs `ABSENT` vs `WITHHELD` vs `NOT_APPLICABLE`, exact replay vs same-sitting conflict vs amended release vs distinct sitting (`REGULAR`/`SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT`).

### Module 8.4 — Issue Management & Individual Correction
- **Scope:** `ResultCorrectionService.java` + `ResultValidationController.java` (`/api/v1/college/results/validation/*`): list/filter validation issues, apply individual observation corrections (`POST /validation/candidates/{id}/corrections` with mandatory `reason`, `expectedVersion`, `idempotencyKey`), acknowledge/revoke policy-permitted `WARNING` issues (`POST /validation/issues/{id}/acknowledgments`), preserve immutable `V21` observations.

### Module 8.5 — Bulk Correction & Reimport Reconciliation
- **Scope:** Limited bulk correction grid endpoint (`POST /validation/bulk-corrections`, bounded batch size `<= 100` partitions, atomic per dependency group) + corrected-reimport reconciliation (`ResultImportService` comparison bridged to Phase 08 `result_correction_revision` so omitted rows never delete confirmed evidence).

### Module 8.6 — Revalidation, Processing Readiness & Phase 09 Handoff
- **Scope:** `ResultValidationOrchestrator.java` + `ResultReadinessService.java`: automatic post-correction & post-confirm revalidation, dependency-fingerprint (`Curriculum`, `Allocation`, `PublicationRelease`, `PolicyVersion`) stale invalidation (`BD-08-18`), partial partition readiness (`BD-08-19`), and transactional `verifyAndLockForProcessing(...)` contract for Phase 09.

### Module 8.7 — Validation & Correction Frontend
- **Scope:** Extend `navigation.ts` / `Sidebar.tsx` / `routes/index.tsx` with one `Validation & Correction` group (`/college/results/validation/*`) covering Dashboard, Candidate Issue Review, Individual Correction + Warning Acknowledgment, Limited Bulk Grid, Reimport Reconciliation, Correction History, and Readiness Queue. Reuse `resultService.ts` patterns, `DecimalTextInput`, `useFormFeedback`/SweetAlert2, and `409` unsaved-input preservation.
- **UI Reference Requirement:** Generate/approve Module 8.7 UI reference screenshots before frontend implementation begins (not generated in this planning task).

### Module 8.8 — Consolidated Verification, Dataset Stage 2 & Development Closure
- **Scope:** Extend `testing/shared-dataset/` with `DS-V01`–`DS-V18` (preserving `DS-F01`–`DS-F08`) and address `DS-OBS-01`–`05` (isolated fixture-loader execution, live academic/policy relationship checks, complete partial-confirmation expectations, corrected-reimport execution, and loader write-path safety proof) against disposable MySQL 8.4.0 (`V23`). Execute focused Phase 08 backend + frontend suites, `npx tsc -b`, `npm run build`, and Phase 07 dependency regression.

---

## 5. Security, Concurrency & Readiness Decisions
- **Lock Ordering:** Preserve existing College-first lock order (`College` → `ResultCandidate` → `ResultValidationRun`/`ResultPartitionReadiness`) to prevent deadlocks.
- **Idempotency & Optimistic Concurrency:** All correction, acknowledgment, and manual revalidation endpoints require `expectedVersion` and `idempotencyKey`.
- **RBAC:** `COLLEGE_OWNER` and `COLLEGE_ADMIN` may perform routine validation, corrections, and warning acknowledgments (`BD-08-21`); `SUPER_ADMIN` blocked; material authority/policy/hold mutations remain `COLLEGE_OWNER`-only (`BD-08-22`).

---

## 6. Shared Testing Dataset Stage 2 Plan (`DS-V01`–`18` & `DS-OBS-01`–`05`)

| Scenario Range | Coverage |
|---|---|
| `DS-V01`–`DS-V03` | Invalid marks (`> maxMarks`, `< 0`), missing required components, unsupported decimal precision (`> 10` fractional digits). |
| `DS-V04`–`DS-V06` | Unknown/unallocated Subjects, unselected Elective mismatch, invalid grades/points/credits. |
| `DS-V07`–`DS-V09` | Identical duplicates vs conflicting values, partial publication coverage vs historical placement gaps, exceptional statuses (`AB`, `WH`, `NA`). |
| `DS-V10`–`DS-V12` | Individual correction + auto-revalidation, limited bulk correction grid, corrected reimport reconciliation (`UNCHANGED`/`CHANGED`/`ADDED`/`OMITTED`). |
| `DS-V13`–`DS-V15` | Stale dependency invalidation (`Curriculum`/`Release` change), cross-tenant isolation, partial partition readiness. |
| `DS-V16`–`DS-V18` | Concurrent correction race & stale `409` rejection, warning acknowledgment audit (and `BLOCKING` bypass rejection), Phase 09 readiness handoff check. |

---

## 7. Preserved Limitations & Verification Strategy
- Focused module tests + essential Phase 07 regression only on disposable MySQL 8.4.0; no full-project regression until Phase 13; combined Phase 07–09 manual browser acceptance deferred until Phase 09 completion.
- Preserved open items: `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `DS-OBS-01`–`05`, `0/6` university export limitation, and SPPU conversion blocker.
