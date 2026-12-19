# Acadlytic — Phase 09 Consolidated Technical Implementation Plan v1.1

**Phase:** 09 — Result Processing & Calculation  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** CORRECTED TECHNICAL PLAN (`v1.1`) — OWNER REVIEW & AUTHORIZATION REQUIRED  
**Supersedes:** `Acadlytic_Phase_09_Consolidated_Technical_Implementation_Plan_v1.0.md`  
**Controlling Functional Baseline:** `docs/09-phase/Acadlytic_Phase_09_Final_Functional_Specification_v1.0.md` (preserved unchanged)  
**Current Schema Baseline:** MySQL `8.4.0`, Flyway `V23`, `83` base tables (`ecaea55`)

---

## 1. Consolidated Disposition Matrix (`OBS-09-01`–`07`)

| Obs ID | Finding Summary | Technical Correction in `v1.1` | Affected Modules / Tables |
|---|---|---|---|
| **`OBS-09-01`** | Outer transaction College-first lock vs inner `REQUIRES_NEW` deadlock/contention | **No outer `@Transactional` holding `colleges` lock.** Request orchestration uses 3 distinct short/group transaction phases: (1) Short TX A creates `result_processing_request` (`IN_PROGRESS`) & `PENDING` partition outcomes and commits; (2) Independent `REQUIRES_NEW` TX B1..Bn per server-derived dependency group calls `verifyAndLockForProcessing(...)`, acquires deterministic locks, writes authoritative results, and commits/rolls back atomically; (3) Short TX C finalizes `result_processing_request` status. Supports interrupted-request recovery & idempotent retries. | `9.1`, `9.5`; `result_processing_request`, `result_processing_partition_outcome` |
| **`OBS-09-02`** | Exact partition provenance & multiple partitions/releases contributing to one attempt | Added `result_revision_source_partition` linking each immutable `result_authoritative_revision` to every contributing `(candidate_id, candidate_revision, correction_revision, partition_key, confirmation_receipt_id, validation_run_id, publication_release_id, policy_version_id, validation_digest, dependency_digest)` with `contribution_kind` (`NEW_PARTITION`, `CARRIED_FORWARD_SNAPSHOT`). Later `PARTIAL`/`AMENDED` releases create `R_next` carrying forward all unaffected prior outcomes immutably. | `9.1`, `9.5`, `9.6`; `result_authoritative_revision`, `result_revision_source_partition` |
| **`OBS-09-03`** | Canonical academic contribution identity & composite FK integrity (`DV-08-11`) | Canonical requirement uses historical `(enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)` resolved via `student_subject_allocations` and effective-dated directional `result_subject_equivalence`. `result_effective_contribution` enforces `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)` **and** composite FKs to `result_exam_attempt`, `result_authoritative_revision`, and `result_subject_outcome`. | `9.1`, `9.4`; `result_exam_attempt`, `result_subject_outcome`, `result_effective_contribution` |
| **`OBS-09-04`** | Complete official/calculated/effective provenance & Phase 09 discrepancy review | Subject, component, semester, and cumulative tables independently store `official_*`, `calculated_*`, and `effective_*` values (marks, grade, grade points, assigned/earned/eligible credits, outcomes) + per-metric provenance JSON. Added `result_discrepancy_review` for Phase 09 `IMPORT_AND_VERIFY` reviews; Phase 08 `result_warning_acknowledgment` is never reused for unrelated Phase 09 discrepancies. | `9.1`–`9.5`; `result_subject_outcome`, `result_component_outcome`, `result_discrepancy_review` |
| **`OBS-09-05`** | Aggregate identity, current uniqueness & cross-Semester dependencies | Replaced fragile `is_current` boolean with dedicated pointer tables `result_effective_semester_aggregate` and `result_effective_cumulative_aggregate` enforcing DB `UNIQUE` per canonical scope + composite FKs + `input_contribution_digest`. Cumulative aggregates require resolved `result_effective_contribution` (`9.4` before `9.3`) across Semesters `1..N` and recompute affected downstream cumulative snapshots on historical revisions. | `9.1`, `9.3`, `9.4`, `9.6`; `result_semester_aggregate`, `result_effective_semester_aggregate`, `result_cumulative_aggregate`, `result_effective_cumulative_aggregate` |
| **`OBS-09-06`** | Revision immutability & historical recalculation governance | Explicitly separates (1) routine new-attempt, (2) same-attempt partial/amended revision, (3) routine correction replacement, and (4) **Owner-only** material historical recalculation/rebinding (`result_recalculation_run` + `impact_digest`, College Admin read-only preview). Pointer updates never overwrite historical values; `V20` `result_recalculation_intent` (`CHECK (state='DEFERRED')`) remains untouched. | `9.6`, `9.7`; `result_authoritative_revision`, `result_recalculation_run` |
| **`OBS-09-07`** | Feature-gate & `V19` policy compatibility | Keep `app.results.processing.enabled=false` and `app.results.records.enabled=false` on `V23` until separately authorized `V24` cutover; verify `V23` feature-disabled compatibility with Phase 07–08 enabled. Reconciled against `ResultPolicyDtos` (`Mode`, `MetricCode`, `CreditRule`, `Family`, `EvidenceStatus`). Added `result_policy_processing_rule` (additive in `V24`) for explicit attempt-selection & discrepancy-disposition rules; unsupported/unverified/missing rules fail closed without silent defaults. | `9.1`–`9.5`; `result_policy_processing_rule`, `application*.yml` |

---

## 2. Repository Compatibility & `V19` Policy Reconciliation (`OBS-09-07`)

### 2.1 Verified Existing Contracts
- **Tenant Lock (`AcademicTenantSupport.requireLockedEligibleCollege()`):** Acquires `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) on `colleges` (`AcademicTenantSupport.java:65-68`), followed by `ResultReadinessService.verifyAndLockForProcessing(...)` (`ResultReadinessService.java:292`, `Propagation.MANDATORY`) which locks `result_partition_readiness FOR UPDATE` and returns `ProcessingHandoffPayload` (`ResultValidationDtos.java:498`).
- **Historical Allocations (`V17`):** `student_semester_enrollments` (`UNIQUE (enrollment_id, semester_number)`) and `student_subject_allocations` (`UNIQUE (semester_enrollment_id, curriculum_subject_id)`, `snapshot_subject_code`, `snapshot_credits`, `snapshot_requirement_type`, `status IN ('ALLOCATED','DROPPED')`).
- **Directional Subject Equivalence (`V18`):** `result_subject_equivalence` (`authority_scope_id`, `source_assignment_id`, `target_assignment_id`, `valid_from`, `valid_to`).
- **`V19` Policy DTOs (`ResultPolicyDtos.java:23-120`):**
  - `Mode`: `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, `IMPORT_AND_VERIFY`
  - `MetricCode`: `MARKS`, `MAX_MARKS`, `PERCENTAGE`, `GRADE`, `GRADE_POINTS`, `GPA`, `SGPA`, `CGPA`, `CREDITS`, `ASSIGNED_CREDITS`, `EARNED_CREDITS`, `ELIGIBLE_CREDITS`, `WAM`, `ACADEMIC_OUTCOME`, `EXCEPTIONAL_STATUS`
  - `CreditRule`: `NO_CREDIT`, `OVERALL_PASS`, `REQUIRED_COMPONENTS_PASS`, `BOTH`
  - `Family`: `MARKS_PERCENTAGE`, `ADDITIVE_COMPONENTS`, `WEIGHTED_COMPONENTS`, `WEIGHTED_GRADE_POINTS`, `WEIGHTED_MARKS`, `LINEAR_OFFSET`, `CONDITIONAL_RANGES`, `CLEARANCE_ELIGIBILITY`
  - `EvidenceStatus`: `VERIFIED`, `UNVERIFIED`, `CONTRADICTORY` — only `VERIFIED` calculation rules execute; `UNVERIFIED` or `CONTRADICTORY` (including `EXT-07-02` SPPU) fail closed.
- **Identified `V19` Gap (`OBS-09-07`):** `result_policy_version` (`V19`) does **not** store `attempt_selection_rule` or `discrepancy_disposition_rule`. Rather than mutating `V19` or inventing silent defaults, `V24` adds **`result_policy_processing_rule`** linked to `result_policy_version(id, college_id)`. Any sealed policy without a verified `result_policy_processing_rule` (where required by mode/multi-attempt context) fails closed with `POLICY_PROCESSING_RULE_MISSING_OR_UNSUPPORTED`.
- **Feature-Gate Isolation (`OBS-09-07`):** On persistent `V23`, `app.results.processing.enabled` and `app.results.records.enabled` remain `false` even with Phase 07–08 enabled. When disabled, Phase 09 controllers/services must not query `V24` tables and must return clean disabled status (`503`/`404` consistent with Phase 07–08).

---

## 3. Revised Additive Schema Design (`V24__result_processing_foundation.sql` — Proposed Only)

All `V1`–`V23` migrations remain immutable (`IG-09-01`). All `V24` tables use `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin`, `DECIMAL(24,10)` for exact numbers, and tenant-qualified composite `(id, college_id)` FKs:

1. **`result_policy_processing_rule`** (`OBS-09-07`):
   - `id`, `college_id`, `policy_version_id`, `attempt_selection_rule VARCHAR(40)` (`LATEST_ELIGIBLE`, `BEST_ELIGIBLE`, `ORIGINAL_ELIGIBLE`, `EXPLICIT_BLOCKED`), `discrepancy_disposition_rule VARCHAR(40)` (`ACCEPTABLE_WITHIN_TOLERANCE`, `REVIEW_REQUIRED`, `BLOCKING`), `tolerance_decimal DECIMAL(24,10) NULL`, `preferred_source VARCHAR(20) NULL` (`OFFICIAL`, `CALCULATED`, `NONE`), `evidence_status VARCHAR(20)` (`VERIFIED`, `UNVERIFIED`), `source_evidence VARCHAR(500) NULL`.
   - `UNIQUE (college_id, policy_version_id)`, FK `(policy_version_id, college_id) REFERENCES result_policy_version(id, college_id)`.
2. **`result_processing_request`** (`OBS-09-01`):
   - `id`, `college_id`, `idempotency_key VARCHAR(128)`, `request_payload_digest CHAR(64)`, `preview_digest CHAR(64)`, `dependency_digest CHAR(64)`, `status VARCHAR(24)` (`IN_PROGRESS`, `COMPLETED`, `PARTIAL`, `FAILED`), `requested_by_user_id`, `started_at DATETIME(6)`, `lease_expires_at DATETIME(6)`, `completed_at DATETIME(6) NULL`, `version BIGINT`.
   - `UNIQUE (college_id, idempotency_key)`.
3. **`result_processing_partition_outcome`** (`OBS-09-01`):
   - `id`, `college_id`, `request_id`, `candidate_id`, `candidate_revision INT`, `correction_revision INT`, `partition_key VARCHAR(128)`, `dependency_group_key VARCHAR(128)`, `outcome VARCHAR(32)` (`PENDING`, `PROCESSED`, `IDEMPOTENT_REPLAY`, `BLOCKED`, `STALE`, `SKIPPED`, `FAILED`, `DISCREPANCY_REVIEW_REQUIRED`), `attempt_id BIGINT NULL`, `result_revision_id BIGINT NULL`, `error_code VARCHAR(64) NULL`, `message VARCHAR(500) NULL`, `updated_at DATETIME(6)`.
   - `UNIQUE (college_id, request_id, candidate_id, partition_key)`.
4. **`result_exam_attempt`** (`OBS-09-03`):
   - `id`, `college_id`, `enrollment_id`, `student_id`, `course_id`, `batch_id`, `curriculum_id`, `semester_id`, `academic_year_id`, `exam_context_id`, `exam_kind VARCHAR(20)`, `attempt_number INT`, `effective_revision_id BIGINT NULL`, `created_at`, `version BIGINT`.
   - `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, exam_context_id)` and `UNIQUE (id, college_id, enrollment_id)`.
5. **`result_authoritative_revision`** (`OBS-09-02`, `OBS-09-06`):
   - `id`, `college_id`, `attempt_id`, `revision_number INT`, `predecessor_revision_id BIGINT NULL`, `policy_version_id`, `processing_mode VARCHAR(24)`, `source_request_id`, `recalculation_run_id BIGINT NULL`, `coverage_kind VARCHAR(10)` (`PARTIAL`, `FULL`), `finality_state VARCHAR(20)` (`PROVISIONAL`, `FINAL`, `SUPERSEDED`, `CANCELLED`), `discrepancy_state VARCHAR(32)`, `reason VARCHAR(500) NULL`, `created_by_user_id`, `created_at`.
   - `UNIQUE (college_id, attempt_id, revision_number)` and `UNIQUE (id, college_id, attempt_id)`.
6. **`result_revision_source_partition`** (`OBS-09-02` — Exact Multi-Partition Provenance):
   - `id`, `college_id`, `revision_id`, `candidate_id`, `candidate_revision INT`, `correction_revision INT`, `partition_key VARCHAR(128)`, `confirmation_receipt_id BIGINT`, `validation_run_id BIGINT`, `publication_release_id BIGINT`, `policy_version_id BIGINT`, `validation_digest CHAR(64)`, `dependency_digest CHAR(64)`, `contribution_kind VARCHAR(32)` (`NEW_PARTITION`, `CARRIED_FORWARD_SNAPSHOT`), `created_at`.
   - `UNIQUE (college_id, revision_id, candidate_id, partition_key)`.
7. **`result_subject_outcome`** (`OBS-09-03`, `OBS-09-04`):
   - `id`, `college_id`, `revision_id`, `canonical_curriculum_subject_id BIGINT`, `delivered_curriculum_subject_id BIGINT`, `equivalence_id BIGINT NULL`, `source_partition_id BIGINT`, `subject_code VARCHAR(64)`, `unit_type VARCHAR(20)`, `requirement_type VARCHAR(20)`, `official_marks DECIMAL(24,10) NULL`, `calculated_marks DECIMAL(24,10) NULL`, `effective_marks DECIMAL(24,10) NULL`, `max_marks DECIMAL(24,10) NULL`, `official_grade VARCHAR(64) NULL`, `calculated_grade VARCHAR(64) NULL`, `effective_grade VARCHAR(64) NULL`, `official_grade_points DECIMAL(24,10) NULL`, `calculated_grade_points DECIMAL(24,10) NULL`, `effective_grade_points DECIMAL(24,10) NULL`, `official_assigned_credits DECIMAL(24,10) NULL`, `calculated_assigned_credits DECIMAL(24,10) NULL`, `effective_assigned_credits DECIMAL(24,10) NULL`, `official_earned_credits DECIMAL(24,10) NULL`, `calculated_earned_credits DECIMAL(24,10) NULL`, `effective_earned_credits DECIMAL(24,10) NULL`, `official_eligible_credits DECIMAL(24,10) NULL`, `calculated_eligible_credits DECIMAL(24,10) NULL`, `effective_eligible_credits DECIMAL(24,10) NULL`, `official_outcome VARCHAR(24) NULL`, `calculated_outcome VARCHAR(24) NULL`, `effective_outcome VARCHAR(24) NULL`, `exceptional_status_code VARCHAR(64) NULL`, `discrepancy_disposition VARCHAR(32) NULL`, `provenance_json JSON NOT NULL`.
   - `UNIQUE (college_id, revision_id, canonical_curriculum_subject_id)` and `UNIQUE (id, college_id, revision_id, canonical_curriculum_subject_id)`.
8. **`result_component_outcome`** (`OBS-09-04`):
   - `id`, `college_id`, `subject_outcome_id`, `component_code VARCHAR(64)`, `official_marks DECIMAL(24,10) NULL`, `calculated_marks DECIMAL(24,10) NULL`, `effective_marks DECIMAL(24,10) NULL`, `max_marks DECIMAL(24,10) NULL`, `pass_marks DECIMAL(24,10) NULL`, `official_outcome VARCHAR(24) NULL`, `calculated_outcome VARCHAR(24) NULL`, `effective_outcome VARCHAR(24) NULL`, `exceptional_status_code VARCHAR(64) NULL`, `provenance_json JSON NOT NULL`.
   - `UNIQUE (college_id, subject_outcome_id, component_code)`.
9. **`result_effective_contribution`** (`OBS-09-03` — Mandatory `DV-08-11` Duplicate-Contribution Prevention):
   - `id`, `college_id`, `enrollment_id`, `curriculum_id`, `semester_id`, `canonical_curriculum_subject_id`, `active_attempt_id`, `active_revision_id`, `active_subject_outcome_id`, `selection_rule VARCHAR(40)`, `selection_evidence_json JSON NOT NULL`, `updated_at`, `version BIGINT`.
   - `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)`.
   - Composite FKs: `(active_attempt_id, college_id, enrollment_id) -> result_exam_attempt`, `(active_revision_id, college_id, active_attempt_id) -> result_authoritative_revision`, `(active_subject_outcome_id, college_id, active_revision_id, canonical_curriculum_subject_id) -> result_subject_outcome`.
10. **`result_semester_aggregate`** & **`result_effective_semester_aggregate`** (`OBS-09-05`):
    - `result_semester_aggregate`: immutable per `(college_id, revision_id, metric_code)` storing `official_value`, `calculated_value`, `effective_value`, `coverage_completeness` (`COMPLETE`, `PARTIAL`), `finality_state`, `discrepancy_disposition`, `input_contribution_digest CHAR(64)`, `calculation_evidence_json`.
    - `result_effective_semester_aggregate`: `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, metric_code)` with composite FK `(semester_aggregate_id, college_id, revision_id) -> result_semester_aggregate`.
11. **`result_cumulative_aggregate`** & **`result_effective_cumulative_aggregate`** (`OBS-09-05`):
    - `result_cumulative_aggregate`: immutable per `(college_id, enrollment_id, curriculum_id, up_to_semester_id, snapshot_seq, metric_code)` storing `official_value`, `calculated_value`, `effective_value`, `coverage_completeness`, `finality_state`, `input_contribution_digest CHAR(64)`, `calculation_evidence_json`.
    - `result_effective_cumulative_aggregate`: `UNIQUE (college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code)` with composite FK to `result_cumulative_aggregate`.
12. **`result_discrepancy_review`** (`OBS-09-04`):
    - `id`, `college_id`, `revision_id`, `scope_kind VARCHAR(20)` (`SUBJECT`, `SEMESTER_METRIC`, `CUMULATIVE_METRIC`), `subject_outcome_id BIGINT NULL`, `metric_code VARCHAR(40) NULL`, `official_value_text VARCHAR(128)`, `calculated_value_text VARCHAR(128)`, `delta_text VARCHAR(128)`, `disposition VARCHAR(32)`, `decision VARCHAR(24)` (`APPROVED_OFFICIAL`, `APPROVED_CALCULATED`, `REJECTED`), `reason VARCHAR(500)`, `reviewed_by_user_id`, `reviewed_at`.
13. **`result_recalculation_run`** (`OBS-09-06`):
    - `id`, `college_id`, `intent_id BIGINT NULL` (nullable FK to `V20` `result_recalculation_intent(id, college_id)` without mutating `V20`), `actor_user_id`, `idempotency_key VARCHAR(128)`, `impact_digest CHAR(64)`, `impact_json JSON NOT NULL`, `status VARCHAR(20)` (`PREVIEWED`, `CONFIRMED`, `FAILED`), `reason VARCHAR(500) NOT NULL`, `created_at`, `confirmed_at DATETIME(6) NULL`, `version BIGINT`.
    - `UNIQUE (college_id, idempotency_key)`.

---

## 4. Transaction Boundaries, Lock Order & Partial-Release Execution (`OBS-09-01`, `OBS-09-02`)

### 4.1 Non-Blocking Orchestration Pattern (`OBS-09-01`)
`ResultProcessingOrchestrator.confirmProcessing(...)` is **NOT** annotated `@Transactional`:
1. **TX A (`REQUIRES_NEW`):** `tenant.requireLockedEligibleCollege()`, check `result_processing_request` by `(college_id, idempotency_key)` (return cached receipt if identical completed replay; reject `409` if payload/digest differs; reject/resume if `IN_PROGRESS` with expired lease). Insert `result_processing_request` (`IN_PROGRESS`) and initial `PENDING` rows in `result_processing_partition_outcome`. **Commit** (releases `colleges` lock).
2. **TX B1..Bn (Per Server-Derived Dependency Group, `REQUIRES_NEW`):** Each dependency group (grouped server-side by `(enrollment_id, curriculum_id, semester_id)` or shared cohort constraint) runs in its own transaction:
   - Calls `ResultReadinessService.verifyAndLockForProcessing(...)` (which acquires `colleges` lock, then `result_partition_readiness FOR UPDATE`).
   - Locks `result_exam_attempt` and `result_effective_contribution` rows `FOR UPDATE` in deterministic `(enrollment_id, canonical_curriculum_subject_id)` order.
   - Executes `9.2` -> `9.4` -> `9.3` -> persists `result_authoritative_revision` + `result_revision_source_partition` + outcomes + updates `result_processing_partition_outcome` (`PROCESSED` / `BLOCKED` / `STALE` / `DISCREPANCY_REVIEW_REQUIRED`).
   - On unexpected failure, rolls back TX B cleanly and records `FAILED` in `result_processing_partition_outcome` via a short recovery TX.
3. **TX C (`REQUIRES_NEW`):** Re-acquires `colleges` lock, summarizes committed `result_processing_partition_outcome` rows, updates `result_processing_request.status` (`COMPLETED`, `PARTIAL`, `FAILED`) and `completed_at`.
4. **Interrupted Request Recovery:** `retry-failed` or idempotent replay on an interrupted `IN_PROGRESS` request (past `lease_expires_at`) skips already-`PROCESSED` partition outcomes and re-processes only `PENDING`/`FAILED` groups after fresh `verifyAndLockForProcessing`.

### 4.2 Partial & Amended Publication Snapshots (`OBS-09-02`)
When an examination attempt already has `R1` (e.g. `PARTIAL` Theory release) and a later `PARTIAL` Lab release or `AMENDED` release is processed:
- Create immutable `R2` (`predecessor_revision_id = R1.id`).
- Copy unaffected previously valid Subject/component outcomes from `R1` into `R2` with `result_revision_source_partition.contribution_kind = 'CARRIED_FORWARD_SNAPSHOT'` referencing their original confirmed partition provenance.
- Write newly evaluated/amended Subject/component outcomes with `contribution_kind = 'NEW_PARTITION'` referencing the new partition's `confirmation_receipt_id`, `validation_run_id`, and `publication_release_id`.
- Re-evaluate `result_effective_contribution` (`9.4`) and `result_semester_aggregate` / `result_cumulative_aggregate` (`9.3`) using `R2`'s complete effective snapshot. `R1` remains untouched.

---

## 5. Module Sequence & Targeted `OBS-09-01`–`07` Acceptance Criteria

Execution sequence strictly follows: **`9.1 -> 9.2 -> 9.4 -> 9.3 -> 9.5 -> 9.6 -> 9.7 -> 9.8`** (`9.4` precedes `9.3` cumulative finalization per `OBS-09-05`).

| Target Obs | Targeted Verification & Acceptance Criteria |
|---|---|
| **`OBS-09-01`** | Verify zero outer-vs-inner lock contention/deadlock under concurrent `confirmProcessing`; verify interrupted-request recovery skips `PROCESSED` groups and retries `PENDING`/`FAILED` groups idempotently; verify atomic rollback on group failure. |
| **`OBS-09-02`** | Verify multi-partition `PARTIAL` (Theory then Lab) + `AMENDED` release expansion creates `R1 -> R2 -> R3` preserving unaffected outcomes (`CARRIED_FORWARD_SNAPSHOT`) and exact per-partition receipt/validation/policy digests. |
| **`OBS-09-03`** | Verify `result_effective_contribution` `UNIQUE` constraint + composite FKs block duplicate credit/grade-point contribution across retries, supp/improvement attempts, and directional `result_subject_equivalence` replacement Subjects (`DV-08-11`) without merging distinct enrollments/requirements. |
| **`OBS-09-04`** | Verify independent `official_*`, `calculated_*`, and `effective_*` grade points, credits, components, and metrics; verify `result_discrepancy_review` is independent of Phase 08 `result_warning_acknowledgment`. |
| **`OBS-09-05`** | Verify `result_effective_semester_aggregate` & `result_effective_cumulative_aggregate` uniqueness, `9.4 -> 9.3` ordering, `PARTIAL` coverage finality (`PROVISIONAL` vs `FINAL`), and cross-Semester downstream cumulative recomputation on historical Semester revision. |
| **`OBS-09-06`** | Verify routine new-attempt vs same-attempt revision vs **Owner-only** historical recalculation (`COLLEGE_ADMIN` `403` on `/recalculation/confirm`), immutable `R1` preservation, and untouched `V20` `result_recalculation_intent`. |
| **`OBS-09-07`** | Verify `V23` startup & API compatibility with `app.results.processing.enabled=false` & `app.results.records.enabled=false` while Phase 07–08 gates are enabled; verify fail-closed behavior on `UNVERIFIED`/`CONTRADICTORY` rules (`EXT-07-02`) and missing `result_policy_processing_rule`. |

All `AC-09-01`–`25`, `BD-09-01`–`27`, `IG-09-01`–`16`, `DS-P01`–`28` (Stage 3 independent truth dataset), and combined Phase 07–09 manual acceptance (post-Phase 09) remain preserved.

---

## 6. Strict Authorization Boundaries

Planning and documentation only. No production code, `V24` migration, persistent `V23` database change, runtime config edit, Master Context edit, or Git commit/push is authorized under this plan.
