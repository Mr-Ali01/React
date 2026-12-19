# Acadlytic — Phase 08 Final Functional Specification v1.0

**Phase:** 08 — Result Validation & Correction  
**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Controlling Baseline:** Phase 07 `DEVELOPMENT_CLOSED` (`fc0c5da5a20cf31af920d107b43cedeeff1e3654`, MySQL `8.4.0`, Flyway `V22`, `76` base tables).

---

## 1. Executive Objective & Phase Boundary

Phase 08 validates confirmed Phase 07 staged partitions (`result_confirmation_receipt` outcomes = `CONFIRMED`) against historical academic structure, policy configuration, publication coverage, and cross-source consistency, and provides controlled correction, reimport reconciliation, warning acknowledgment, and revision-bound processing readiness for Phase 09.

### Strict Boundary
- **In Scope:** Detailed validation of confirmed staged partitions, deterministic issue classification, immutable original-observation preservation, individual & limited bulk corrections with mandatory reason/revision history, mapping/reimport reconciliation, policy-defined warning acknowledgment, automatic & manual revalidation, dependency-fingerprint invalidation, and Phase 09 processing-readiness handoff.
- **Out of Scope (Reserved for Phase 09+):** Authoritative examination attempt creation, final SGPA/CGPA/percentage/grade calculation, attempt selection (best-of/latest), historical recalculation execution, student semester promotion, backlog record creation, Academic Passport, and College Analytics.

---

## 2. End-to-End Functional Lifecycle

```
Confirmed Staged Partition (V21 result_candidate + result_confirmation_receipt)
  → Automatic Validation Trigger (post-commit durable outbox/run)
  → Detailed Academic & Policy Validation Engine
      ├── Academic & Policy Context Validation
      ├── Completeness, Grade, Credit & Component Consistency
      └── Cross-Source Duplicate, Conflict & Attempt-Scope Check
  → Issue Classification (BLOCKING / WARNING / INFORMATION)
  → Resolution Path:
      ├── Individual Correction (reason + successor validation/correction revision)
      ├── Limited Bulk Correction Grid / Corrected Reimport / Mapping Revision
      ├── Authorized Academic/Policy Reference Correction (via Phase 07 workflows)
      └── Policy-Defined Warning Acknowledgment (audit reason + actor)
  → Automatic Affected-Partition Revalidation
  → Revision-Bound Processing Readiness (READY_FOR_PROCESSING / PARTIAL_READY)
  → Phase 09 Authoritative Processing Handoff (transactional readiness check)
```

---

## 3. Approved Business Decisions (`BD-08-01`–`26`)

| ID | Rule | Functional Requirement |
|---|---|---|
| `BD-08-01` | Only confirmed staged partitions eligible | Unconfirmed `DRAFT`, `PREVIEWED`, `BLOCKED`, `SKIPPED`, or `DISCARDED` partitions cannot enter detailed Phase 08 validation or readiness. |
| `BD-08-02` | Automatic initial + manual validation/revalidation | Confirmation commit enqueues automatic validation; authorized users may also trigger explicit manual validation/revalidation. |
| `BD-08-03` | Historically applicable academic & policy context | Validate against the partition's pinned historical authority scope, Batch, Curriculum version, Semester placement, examination context, publication release, and sealed policy version—never current Semester or latest Global Default. |
| `BD-08-04` | Unambiguous Student identity & enrollment resolution | Reject missing, cross-tenant, inactive-draft, or ambiguous Student/enrollment/external-identifier bindings. |
| `BD-08-05` | Actual Subject allocation & selected Elective enforcement | Enforce pinned Curriculum assignments and historical Student Subject/elective allocations; reject unallocated Subjects and avoid flagging unselected electives as missing. |
| `BD-08-06` | Configurable marks, grades, credits & metric validation | Validate marks bounds (`0 <= marks <= maxMarks`), decimal precision (`DECIMAL(24,10)`), component-to-subject compatibility, grade codes/aliases, grade points, and credit rules per policy. |
| `BD-08-07` | Distinct validation requirements for all 3 modes | Enforce mode-specific rules for `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, and `IMPORT_AND_VERIFY` (Section 5). |
| `BD-08-08` | Preserve zero, blank, absent, withheld, N/A distinctions | Never coerce blank/missing into `0`, `FAIL`, or `ABSENT`; validate exceptional statuses (`AB`, `WH`, `NA`) against policy configuration. |
| `BD-08-09` | Publication-scope-aware completeness validation | Require observations only for allocated Subjects/components included in the release's declared coverage (`FULL` vs `PARTIAL`). |
| `BD-08-10` | Distinct duplicate, conflict & attempt handling | Distinguish exact replay, same-sitting conflict, publication amendment, and distinct examination sittings (`REGULAR` vs `SUPPLEMENTARY`/`BACKLOG`/`IMPROVEMENT`). |
| `BD-08-11` | Three issue severities | Classify issues strictly as `BLOCKING`, `WARNING`, or `INFORMATION` with stable codes and affected partition/observation scope. |
| `BD-08-12` | No mandatory integrity bypass; policy-defined warning acknowledgment | `BLOCKING` integrity issues cannot be waived/acknowledged; `WARNING` issues may be acknowledged only when permitted by policy, with mandatory reason and actor audit. |
| `BD-08-13` | Original source observations remain immutable | Phase 07 `result_observation` and `result_source` records are never overwritten; corrections produce successor Phase 08 correction revisions/overlays with explicit lineage. |
| `BD-08-14` | Individual corrections require reason & revision history | Every single-observation or partition correction requires a non-blank reason, actor, timestamp, and optimistic version check. |
| `BD-08-15` | Limited correction grid, corrected reimport & mapping correction | Support bounded tabular correction for flagged partitions, corrected-file reimport reconciliation, and mapping profile correction with full provenance. |
| `BD-08-16` | Academic & policy corrections use existing authorized workflows | Missing Subjects, allocations, external IDs, or policy changes must be corrected through Phase 05–07 authorized workflows, not ad-hoc Phase 08 overrides. |
| `BD-08-17` | Automatic affected-partition revalidation | Saving an individual/bulk correction or acknowledging/un-acknowledging warnings triggers automatic revalidation of affected partitions. |
| `BD-08-18` | Relevant dependency changes invalidate stale readiness | Changes to pinned Curriculum/allocations, publication release coverage, policy binding, or corrected source invalidate `READY_FOR_PROCESSING` via dependency fingerprint mismatch. |
| `BD-08-19` | Partial readiness for independently eligible partitions | One candidate/batch with mixed partitions allows independently valid partitions to reach `READY_FOR_PROCESSING` while blocked partitions remain reviewable. |
| `BD-08-20` | Readiness bound to exact revision & validation evidence | Readiness records exact `candidateId`, `candidateRevision`, `validationRunId`, `correctionRevision`, `policyVersionId`, and `dependencyDigest`. |
| `BD-08-21` | Owner and Admin routine pre-processing corrections | Both `COLLEGE_OWNER` and `COLLEGE_ADMIN` may execute routine validation, corrections, warning acknowledgments, and revalidation. |
| `BD-08-22` | Material governance & tenant restrictions preserved | `SUPER_ADMIN` has no routine tenant validation/correction access; material authority/policy/hold operations remain `COLLEGE_OWNER`-only. |
| `BD-08-23` | Concurrency protection, idempotency & complete audit | Enforce optimistic `@Version`, idempotency keys on material state transitions, College-first locking, and immutable audit events without logging raw marks/PII. |
| `BD-08-24` | Shared Testing Dataset Stage 2 extended & verified in isolation | Extend `testing/shared-dataset/` with `DS-V01`–`18` and verify exclusively against disposable MySQL 8.4.0. |
| `BD-08-25` | Authoritative calculations & recalculation reserved for Phase 09 | Phase 08 performs validation consistency checks only; no authoritative Result writes or recalculations. |
| `BD-08-26` | Combined manual acceptance deferred until Phase 09 completion | Owner live browser acceptance executes after Phase 09 implementation (`Acadlytic_Revised_Testing_Strategy_and_Milestones_v1.0.md`). |

---

## 4. Mandatory Implementation Guardrails (`IG-08-01`–`12`)

1. Existing `V1`–`V22` Flyway migrations remain immutable.
2. University-independent validation architecture (no hardcoded OU headers/scales).
3. Never overwrite original confirmed source observations (`result_observation`) or raw files (`result_source`).
4. Never fabricate historical academic records, placements, or Subject allocations.
5. Zero cross-tenant access or mutation; all queries/locks tenant-qualified by authenticated `collegeId`.
6. Mandatory integrity validation rules (`BLOCKING`) cannot be bypassed or downgraded.
7. No silent policy rebinding or historical recalculation.
8. Automatic validation technical failures must preserve confirmed staged data untouched.
9. Concurrency-safe corrections and readiness transitions (optimistic locking + College-first lock order).
10. Zero authoritative Result generation, promotion, or backlog writes.
11. Synthetic fixtures restricted exclusively to isolated disposable environments.
12. Preserve `IG-07-01`–`10` and all documented limitations (`0/6` university export evidence, SPPU blocker, `DV-06-05`, `DV-06-11`).

---

## 5. Processing-Mode Validation Matrix (`BD-08-07`)

| Processing Mode | Required Observations | Consistency & Boundary Checks |
|---|---|---|
| `IMPORT_OFFICIAL` | Official reported subject/aggregate outcomes, grades, credits, or marks as declared by policy & release coverage. | Validate reported values against configured grade scale, credit bounds, and decimal precision; flag internal contradiction if official marks and reported grade contradict configured bands (without computing final authoritative outcome). |
| `CALCULATE_FROM_DATA` | Required component marks (or explicit exceptional status) for all covered allocated Subjects. | Validate component completeness, `0 <= componentMarks <= componentMaxMarks`, exact decimal precision, and absence of unmapped required components. |
| `IMPORT_AND_VERIFY` | Both required raw component marks and official reported aggregates/grades. | Perform all `CALCULATE_FROM_DATA` + `IMPORT_OFFICIAL` checks plus pre-processing discrepancy consistency flags (marking `WARNING` or `BLOCKING` per policy rule) without persisting authoritative calculated results. |

---

## 6. Proposed Frontend Screens & Phase 09 Handoff Contract

- **Navigation Group:** One new collapsible group under Result Management (`/college/results/validation/*`):
  1. Validation & Correction Dashboard (`/college/results/validation`)
  2. Validation Batch / Candidate Detail & Issue Review (`/college/results/validation/candidates/:candidateId`)
  3. Individual Correction & Warning Acknowledgment Workspace
  4. Limited Bulk Correction Grid (flagged partitions only)
  5. Reimport Reconciliation & Mapping Correction View
  6. Correction Revision History & Processing Readiness Queue
- **Phase 09 Handoff Contract:** Phase 09 consumes only partitions whose validation state is `READY_FOR_PROCESSING` and whose `validationDigest`, `candidateRevision`, `correctionRevision`, `policyVersionId`, and `dependencyDigest` pass a transactional recheck inside Phase 09's processing transaction.
