# Acadlytic — Phase 09 Consolidated Technical Implementation Plan v1.0

**Phase:** 09 — Result Processing & Calculation  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** TECHNICAL PLAN — OWNER REVIEW & AUTHORIZATION REQUIRED  
**Controlling Functional Baseline:** `docs/09-phase/Acadlytic_Phase_09_Final_Functional_Specification_v1.0.md`  
**Current Schema Baseline:** MySQL `8.4.0`, Flyway `V23`, `83` base tables (`ecaea55`)

---

## 1. Repository Compatibility Inspection & Reconciled Baselines

### 1.1 Existing Artifact Compatibility Classification

| Existing Component / Migration | Classification | Inspection Evidence & Phase 09 Usage |
|---|---|---|
| `V18__result_domain_foundation.sql` (`result_authority`, `result_regulation`, `result_authority_scope`, `result_exam_context`, `result_external_identifier`, `result_subject_equivalence`, `result_publication_release`) | **`REUSABLE`** | Provides historical authority/regulation scope, `exam_context.kind IN ('REGULAR','SUPPLEMENTARY','BACKLOG','IMPROVEMENT')`, `previous_release_id` amendment lineage, and `coverage_kind IN ('PARTIAL','FULL')`. |
| `V19__result_policy_configuration.sql` (`result_policy_version`, `result_assessment_component`, `result_grade_band`, `result_grade_alias`, `result_metric`, `result_calculation_rule`, `result_exceptional_status`, `result_display_preference`) | **`REUSABLE`** | Provides `SEALED` policy configuration (`mode`, `intermediate_scale/rounding`, `output_scale/rounding`, `grade_basis`, `credit_rule`, `evidence_status IN ('VERIFIED','UNVERIFIED','CONTRADICTORY')`). |
| `V20__result_policy_governance.sql` (`result_policy_assignment`, `result_policy_activation`, `result_recalculation_intent`, `result_course_display_preference`) | **`REUSABLE` + `CONSTRAINT NOTE`** | `result_recalculation_intent` has `CHECK (state = 'DEFERRED')` (immutable in `V20`). Phase 09 must **not** mutate `V20` or alter `result_recalculation_intent.state`; instead, `V24` links `result_recalculation_run.intent_id` to `result_recalculation_intent(id, college_id)`. |
| `V21__result_staging_foundation.sql` (`result_source`, `result_candidate`, `result_candidate_revision`, `result_observation`, `result_confirmation_receipt`, `result_evidence_hold`) | **`REUSABLE`** | Read-only immutable staging & confirmation provenance. Phase 09 never mutates `V21` observations. |
| `V23__result_validation_foundation.sql` + `ResultReadinessService.verifyAndLockForProcessing(...)` | **`REUSABLE`** | `ResultReadinessService.java:292` (`Propagation.MANDATORY`) acquires College-first lock, locks `result_partition_readiness FOR UPDATE`, re-verifies candidate/correction revisions, `validationDigest`, `dependencyDigest`, blocking issues, and acknowledgments, and returns `ProcessingHandoffPayload` (`ResultValidationDtos.java:498`). |
| `application.yml` / `application-dev.yml` feature gates | **`EXTENSION_REQUIRED`** | Add `app.results.processing.enabled` and `app.results.records.enabled` (default `false` in `application.yml`, enabled only when authorized during Module 9.1/9.5 implementation). |
| `frontend/src/config/navigation.ts` & `routes/index.tsx` | **`EXTENSION_REQUIRED`** | Reuse `AppLayout`, `RoleGuard`, `SweetAlert2`, TanStack Query (`queryKeys.ts`), and `DecimalText` patterns; add `/college/results/processing/*` and `/college/results/records/*` in Module 9.7 after UI reference approval. |

### 1.2 Reconciled Defect & Research Baselines
- **`DV-08-11` (Mandatory Phase 09 Requirement):** Original controlling definition from `Module 8.6 v1.1` / `8.7 v1.1` / `8.8` is **downstream prevention of authoritative duplicate academic contribution**. Enforced in Module 9.1 (`V24` unique constraints) and Module 9.4 (effective contribution selection & transactional checks).
- **`DV-08-04` (Preserved Deployment Gate):** Original controlling definition is **multi-instance / production-scale outbox worker profiling** (deferred to Phase 13 / release gate). Combined Phase 07–09 manual browser acceptance is tracked separately under `BD-09-27`.
- **Unresolved External Evidence Limitations:** `0/6` actual university exports certified (`EXT-07-01`), SPPU contradictory conversion evidence blocked (`EXT-07-02`, enforced via `evidence_status = 'CONTRADICTORY'` fail-closed check), `DV-06-05` multi-instance parser profiling, and `DV-06-11` deployment remediation remain preserved.

---

## 2. Proposed Additive Persistence Architecture (`V24__result_processing_foundation.sql`)

All `V1`–`V23` migrations remain immutable (`IG-09-01`). `V24` adds **10 tenant-qualified tables** (`83 -> 93` base tables) using `ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin` and composite `(id, college_id)` foreign keys:

1. **`result_processing_request`**:
   - Columns: `id`, `college_id`, `idempotency_key VARCHAR(128)`, `request_payload_digest CHAR(64)`, `preview_digest CHAR(64)`, `dependency_digest CHAR(64)`, `status VARCHAR(24)` (`PENDING`,`COMPLETED`,`PARTIAL`,`FAILED`), `requested_by_user_id`, `created_at`, `completed_at`, `version BIGINT`.
   - Constraints: `UNIQUE (college_id, idempotency_key)` — guarantees request-level idempotency; mismatched payload digest with same key rejects with `409 Conflict`.
2. **`result_processing_partition_outcome`**:
   - Columns: `id`, `college_id`, `request_id`, `candidate_id`, `candidate_revision INT`, `correction_revision INT`, `partition_key VARCHAR(128)`, `dependency_group_key VARCHAR(128)`, `outcome VARCHAR(32)` (`PROCESSED`,`IDEMPOTENT_REPLAY`,`BLOCKED`,`STALE`,`SKIPPED`,`FAILED`,`DISCREPANCY_REVIEW_REQUIRED`), `attempt_id BIGINT NULL`, `result_revision_id BIGINT NULL`, `error_code VARCHAR(64) NULL`, `message VARCHAR(500) NULL`.
   - Constraints: `UNIQUE (college_id, request_id, candidate_id, partition_key)`.
3. **`result_exam_attempt`** (Immutable Examination Sitting Ledger):
   - Columns: `id`, `college_id`, `enrollment_id`, `student_id`, `course_id`, `batch_id`, `curriculum_id`, `semester_id`, `academic_year_id`, `exam_context_id`, `exam_kind VARCHAR(20)`, `attempt_number INT`, `effective_revision_id BIGINT NULL`, `created_at`, `version BIGINT`.
   - Constraints: `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, exam_context_id)` — enforces canonical academic sitting identity independent of row order, source file, or policy version.
4. **`result_authoritative_revision`** (Immutable Append-Only Result Revision):
   - Columns: `id`, `college_id`, `attempt_id`, `revision_number INT`, `predecessor_revision_id BIGINT NULL`, `candidate_id`, `candidate_revision INT`, `correction_revision INT`, `validation_run_id`, `publication_release_id`, `policy_version_id`, `processing_mode VARCHAR(24)`, `source_request_id`, `coverage_kind VARCHAR(10)`, `finality_state VARCHAR(20)` (`PROVISIONAL`,`FINAL`,`SUPERSEDED`,`CANCELLED`), `discrepancy_state VARCHAR(32)`, `reason VARCHAR(500) NULL`, `created_by_user_id`, `created_at`.
   - Constraints: `UNIQUE (college_id, attempt_id, revision_number)`, FK to `result_policy_version(id, college_id)`, `result_validation_run(id, college_id)`, `result_publication_release(id, college_id)`.
5. **`result_subject_outcome`**:
   - Columns: `id`, `college_id`, `revision_id`, `curriculum_subject_id`, `subject_code VARCHAR(64)`, `unit_type VARCHAR(20)`, `requirement_type VARCHAR(20)`, `official_marks DECIMAL(24,10) NULL`, `calculated_marks DECIMAL(24,10) NULL`, `effective_marks DECIMAL(24,10) NULL`, `max_marks DECIMAL(24,10) NULL`, `official_grade VARCHAR(64) NULL`, `calculated_grade VARCHAR(64) NULL`, `effective_grade VARCHAR(64) NULL`, `grade_points DECIMAL(24,10) NULL`, `assigned_credits DECIMAL(24,10)`, `earned_credits DECIMAL(24,10)`, `eligible_credits DECIMAL(24,10)`, `official_outcome VARCHAR(24) NULL`, `calculated_outcome VARCHAR(24) NULL`, `effective_outcome VARCHAR(24) NULL`, `exceptional_status_code VARCHAR(64) NULL`, `discrepancy_disposition VARCHAR(32) NULL`, `provenance_json JSON NOT NULL`.
   - Constraints: `UNIQUE (college_id, revision_id, curriculum_subject_id)`.
6. **`result_component_outcome`**:
   - Columns: `id`, `college_id`, `subject_outcome_id`, `component_code VARCHAR(64)`, `official_marks DECIMAL(24,10) NULL`, `calculated_marks DECIMAL(24,10) NULL`, `effective_marks DECIMAL(24,10) NULL`, `max_marks DECIMAL(24,10) NULL`, `pass_marks DECIMAL(24,10) NULL`, `component_outcome VARCHAR(24) NULL`, `exceptional_status_code VARCHAR(64) NULL`.
   - Constraints: `UNIQUE (college_id, subject_outcome_id, component_code)`.
7. **`result_effective_contribution`** (Mandatory `DV-08-11` Duplicate-Contribution Prevention):
   - Columns: `id`, `college_id`, `enrollment_id`, `curriculum_id`, `semester_id`, `curriculum_subject_id`, `active_attempt_id`, `active_revision_id`, `active_subject_outcome_id`, `selection_rule VARCHAR(40)`, `selection_evidence_json JSON NOT NULL`, `updated_at`, `version BIGINT`.
   - Constraints: **`UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, curriculum_subject_id)`** — database-enforced guarantee that at most **one** effective academic contribution exists per Student enrollment and academic Subject requirement, preventing duplicate credit/grade-point contribution across retries, supplementary/improvement attempts, and revisions.
8. **`result_semester_aggregate`**:
   - Columns: `id`, `college_id`, `revision_id`, `enrollment_id`, `semester_id`, `metric_code VARCHAR(40)`, `official_value DECIMAL(24,10) NULL`, `calculated_value DECIMAL(24,10) NULL`, `effective_value DECIMAL(24,10) NULL`, `coverage_completeness VARCHAR(16)` (`COMPLETE`,`PARTIAL`), `finality_state VARCHAR(20)`, `discrepancy_disposition VARCHAR(32) NULL`, `calculation_evidence_json JSON NOT NULL`.
   - Constraints: `UNIQUE (college_id, revision_id, metric_code)`.
9. **`result_cumulative_aggregate`**:
   - Columns: `id`, `college_id`, `enrollment_id`, `up_to_semester_id`, `policy_version_id`, `source_revision_id`, `metric_code VARCHAR(40)`, `official_value DECIMAL(24,10) NULL`, `calculated_value DECIMAL(24,10) NULL`, `effective_value DECIMAL(24,10) NULL`, `coverage_completeness VARCHAR(16)`, `finality_state VARCHAR(20)`, `is_current BOOLEAN`, `calculation_evidence_json JSON NOT NULL`, `created_at`.
   - Constraints: `UNIQUE (college_id, source_revision_id, metric_code)` plus partial/active tracking via `is_current` managed under College-first + enrollment lock.
10. **`result_recalculation_run`** (Owner-Only Historical Recalculation Ledger):
    - Columns: `id`, `college_id`, `intent_id BIGINT NULL`, `actor_user_id`, `idempotency_key VARCHAR(128)`, `impact_digest CHAR(64)`, `impact_json JSON NOT NULL`, `status VARCHAR(20)` (`PREVIEWED`,`CONFIRMED`,`FAILED`), `reason VARCHAR(500) NOT NULL`, `created_at`, `confirmed_at DATETIME(6) NULL`, `version BIGINT`.
    - Constraints: `UNIQUE (college_id, idempotency_key)`, optional FK `(intent_id, college_id) REFERENCES result_recalculation_intent(id, college_id)`.

---

## 3. Core Technical Design

### 3.1 Calculation & Processing Mode Contracts
- **Exact Arithmetic (`IG-09-08`):** All intermediate arithmetic uses `BigDecimal` (`DECIMAL(24,10)`). Intermediate rounding applies **only** if `result_policy_version.intermediate_scale` & `intermediate_rounding` are configured; final output rounding uses `output_scale` & `output_rounding`. Display precision (`result_display_preference` / `result_course_display_preference`) is applied at read/presentation time only and never alters stored values.
- **Fail-Closed Rule Evaluation (`IG-09-09`):** If a required `result_calculation_rule` has `evidence_status != 'VERIFIED'` (e.g., `UNVERIFIED` or `CONTRADICTORY`, preserving `EXT-07-02`), or if a policy lacks required grade bands, component thresholds, or attempt-selection semantics, the calculation fails closed with an actionable block code (`POLICY_RULE_UNVERIFIED_OR_UNSUPPORTED`).
- **Mandatory Component Passing:** Component-level `pass_marks` rules are evaluated independently before Subject-level `aggregate_pass`; failing a mandatory component produces `FAIL` even if total marks exceed aggregate threshold.
- **Three Modes:**
  - `IMPORT_OFFICIAL`: Maps validated official observations to `official_*` and `effective_*` columns without fabricating missing metrics.
  - `CALCULATE_FROM_DATA`: Executes Subject (`9.2`), Effective Selection (`9.4`), and Semester/Cumulative (`9.3`) engines, populating `calculated_*` and `effective_*` columns.
  - `IMPORT_AND_VERIFY`: Executes both, stores `official_*` and `calculated_*` side-by-side, computes exact decimal delta, and applies policy-defined discrepancy disposition (`ACCEPTABLE` -> finalize `effective_*`; `REVIEW_OR_ACK_REQUIRED` -> hold/require explicit review; `BLOCKING` -> block finalization). Undefined discrepancy policy fails closed.

### 3.2 Concurrency, Lock Order & Atomic Execution
Inside `@Transactional` processing confirmation:
1. Acquire College-first tenant lock (`tenant.requireLockedEligibleCollege()`).
2. Check `result_processing_request` by `(college_id, idempotency_key)` — return stored receipt on identical replay, reject `409` on payload/digest mismatch.
3. For each dependency group (grouped server-side by `(enrollment_id, curriculum_id, semester_id)` or shared cohort constraint — never trusting client-split group IDs):
   - Execute in its own `REQUIRES_NEW` or savepoint-isolated transaction boundary per independent dependency group so partial success across independent groups commits cleanly while any failure inside a dependency group rolls back atomically.
   - Call `ResultReadinessService.verifyAndLockForProcessing(...)` (`FOR UPDATE` on `result_partition_readiness`).
   - Acquire `result_exam_attempt` and `result_effective_contribution` rows `FOR UPDATE` in deterministic `(enrollment_id, curriculum_subject_id)` order.
   - Persist `result_exam_attempt` (if new sitting), `result_authoritative_revision`, `result_subject_outcome`, `result_component_outcome`, `result_effective_contribution` (`9.4`), `result_semester_aggregate`, and `result_cumulative_aggregate` (`9.3`), and record `result_processing_partition_outcome`.

### 3.3 Proposed Backend API Contracts
- **Result Processing (`/api/v1/college/results/processing/*`)** — `COLLEGE_OWNER` & `COLLEGE_ADMIN` (`SUPER_ADMIN` denied `403`):
  - `GET /dashboard` — authoritative server-side summary counts & recent runs.
  - `GET /eligible-partitions` — paginated filterable `READY_FOR_PROCESSING` partitions.
  - `POST /preview` — read-only server preview returning `previewDigest`, `dependencyDigest`, dependency groups, expected outcomes, and discrepancy findings.
  - `POST /confirm` — idempotent execution bound to `previewDigest`, `dependencyDigest`, revisions, and `Idempotency-Key`.
  - `GET /requests` & `GET /requests/{requestId}` — processing history & per-partition receipts.
  - `POST /requests/{requestId}/retry-failed` — safe retry of `FAILED` groups using new request identity after readiness recheck.
- **Result Records & Revisions (`/api/v1/college/results/records/*`)**:
  - `GET /students`, `GET /enrollments/{enrollmentId}/semesters/{semesterId}`, `GET /attempts/{attemptId}/revisions`, `GET /contributions/{enrollmentId}` — `COLLEGE_OWNER` & `COLLEGE_ADMIN` read-only authoritative records.
  - `POST /recalculation/preview` — `COLLEGE_OWNER` & `COLLEGE_ADMIN` read-only impact preview (`impactDigest`, affected Students/Subjects/metrics).
  - `POST /recalculation/confirm` — **`COLLEGE_OWNER` ONLY** (`403` for `COLLEGE_ADMIN`), bound to `impactDigest`, `reason`, and `Idempotency-Key`.

---

## 4. Module Sequencing & Acceptance Plan (`9.1`–`9.8`)

**Critical Sequencing Rule:** Module `9.4` (Examination Attempts & Effective Result Selection) **must** be implemented and verified before Module `9.3` finalizes cumulative aggregates, because cumulative calculations depend on resolved `result_effective_contribution` rows.

| Module | Scope & Dependencies | Focused Verification |
|---|---|---|
| **9.1 — Authoritative Result Domain & Persistence Foundation** | `V24` migration (10 tables), entities, repositories, `DV-08-11` unique constraints, idempotency foundation. *Deps:* `V18`–`V23`. | `ResultProcessingFoundationIntegrationTest` (fresh `V1`–`V24` & `V23->V24` on disposable MySQL `8.4.0`, constraint & rollback checks). |
| **9.2 — Subject & Assessment Calculation Engine** | Component aggregation, Subject totals, component/overall passing, grade bands/aliases, assigned/earned/eligible credits, exceptional statuses, exact `BigDecimal`. *Deps:* `9.1`, `V19`. | `ResultSubjectCalculationUnitTest` & `ResultSubjectCalculationIntegrationTest`. |
| **9.4 — Examination Attempts & Effective Result Selection** | Immutable sitting ledger (`REGULAR`/`SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT`), policy-defined effective attempt selection, fail-closed unsupported rules, `DV-08-11` duplicate-contribution prevention. *Deps:* `9.1`, `9.2`. | `ResultAttemptAndContributionIntegrationTest` (explicit `DV-08-11` concurrency & multi-attempt tests). |
| **9.3 — Semester & Cumulative Calculation Engine** | SGPA, CGPA, GPA, %, WAM, policy-defined rounding, `FULL`/`PARTIAL`/`AMENDED` coverage finality, cumulative aggregation over `result_effective_contribution`. *Deps:* `9.1`, `9.2`, `9.4`. | `ResultAggregateCalculationIntegrationTest` (including `EXT-07-02` fail-closed test). |
| **9.5 — Result Processing Orchestration & Governance** | Dashboard summary, eligible partition query, read-only preview, explicit confirm (`verifyAndLockForProcessing`), `IMPORT_OFFICIAL`/`CALCULATE_FROM_DATA`/`IMPORT_AND_VERIFY`, discrepancy disposition, partial processing, dependency-group atomicity, receipts & retry. *Deps:* `9.1`–`9.4`, `ResultReadinessService`. | `ResultProcessingOrchestrationIntegrationTest` + Phase 08 readiness regression. |
| **9.6 — Result Revision & Controlled Historical Recalculation** | Phase 08 correction lineage integration, successor revisions (`R1->R2`), effective revision pointer, Owner-only recalculation impact preview & confirmation (`result_recalculation_run`), `result_recalculation_intent` linkage. *Deps:* `9.1`–`9.5`. | `ResultRevisionAndRecalculationIntegrationTest` (Owner vs Admin RBAC, immutable `R1`). |
| **9.7 — Result Processing & Result Records Frontend** | Separate UI Reference Package approval first; then Result Processing (8 workflows) & Result Records (10 workflows) under `/college/results/processing` & `/college/results/records`. *Deps:* `9.5`, `9.6`, Owner UI approval. | Vitest workflow tests + `npx tsc -b` + `npm run build`. |
| **9.8 — Consolidated Verification & Shared Dataset Stage 3** | `DS-P01`–`DS-P28` truth-table dataset & integration verification, Phase 07–08 dependency regression, `AC-09-01`–`25` traceability, combined Phase 07–09 manual acceptance preparation. *Deps:* `9.1`–`9.7`. | Consolidated Phase 09 backend + frontend + Stage 3 suites on disposable MySQL `8.4.0`. |

---

## 5. Shared Testing Dataset Stage 3 & Verification Strategy

- **Dataset Plan (`testing/shared-dataset/`):** Preserve Stage 1 (`DS-F01`–`08`) and Stage 2 (`DS-V01`–`18`). Add `stage3_manifest.json` and `data/stage3_processing_scenarios.json` defining `DS-P01`–`DS-P28` mapped 1:1 to the 28 required functional scenarios in Functional Spec §9.
- **Independent Truth Derivation:** Expected values (marks, grades, credits, SGPA, CGPA, percentages, effective attempts) are computed independently from mathematical specifications and stored in `stage3_expected_outcomes.json` — never generated from Acadlytic's production code.
- **Verification Discipline:** Focused module tests + essential Phase 07–08 regressions on disposable MySQL `8.4.0` (`127.0.0.1:33371`) only. Combined Phase 07–09 live manual browser acceptance executes after Module `9.8`; full MVP regression and production-scale profiling (`DV-06-05`, `DV-08-04`, `DV-06-11`) remain deferred to Phase 13 / release gate.

---

## 6. Material Blockers, Unresolved Decisions & Authorization Boundaries

1. **Preserved `DV-08-04` / `DV-08-11` Conflict:** Reported in Functional Spec §2 for Owner awareness; `DV-08-11` is enforced as mandatory Phase 09 duplicate-contribution prevention.
2. **Unsupported / Contradictory Calculation Policies:** `EXT-07-02` (SPPU contradictory conversion) and any `UNVERIFIED` / `CONTRADICTORY` `result_calculation_rule` or unsupported attempt-selection rule must fail closed (`IG-09-09`).
3. **Module 9.7 Gate:** UI Reference Package must be separately prepared and Owner-approved before Module `9.7` frontend implementation.
4. **Planning-Only Boundary:** Persistent `V23` (`83` tables), production code, runtime config, Master Context, and Git state remain untouched.
