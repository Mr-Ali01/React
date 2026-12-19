# Acadlytic — Phase 09 Final Functional Specification v1.0

**Phase:** 09 — Result Processing & Calculation  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** CONSOLIDATED SPECIFICATION — OWNER TECHNICAL REVIEW REQUIRED  
**Controlling Functional Baseline:** Phase 09 Final Functional Working Flow v1.0 (`OWNER APPROVED`)  
**Previous Phase:** Phase 08 — `DEVELOPMENT_CLOSED` (`ecaea55`, Flyway `V23`, `83` base tables, `61/61` automated tests PASS)  
**Overall MVP Development Progress:** `8 / 13` phases (`61.5%`) — Production Readiness: **NOT APPROVED**

---

## 1. Executive Objective & Controlling Baseline

Phase 09 converts confirmed, validated, corrected, and processing-ready result partitions from Phases 07–08 into authoritative, immutable, historically traceable academic result records.

This specification preserves without omission, simplification, or silent alteration:
- All **6 Owner Business Decisions** from Phase 09 Final Functional Working Flow v1.0.
- All **27 approved Business Decisions (`BD-09-01`–`27`)**.
- All **16 Implementation Guardrails (`IG-09-01`–`16`)**, alongside applicable `IG-07-01`–`10` and `IG-08-01`–`20`.
- All controlling **Phase 07–09 research requirements (`RC-01`–`35`, `RI-01`–`26`, `RA-01`–`12`, `R1`–`R5`, and `R3`–`R4` Shared Architecture Design)**.
- All **8 proposed Phase 09 modules (`9.1`–`9.8`)**, **Shared Testing Dataset Stage 3**, **Phase 10–12 handoff contracts**, and **preserved external evidence limitations & deployment gates**.

Acadlytic remains strictly university-independent. Osmania University and the other researched universities (`0/6` actual bulk exports certified) are reference evidence only and must never be hardcoded into processing formulas, subject counts, or grading schemes.

---

## 2. Explicit Defect Reconciliation & Owner Conflict Disclosure (`DV-08-04` & `DV-08-11`)

Per repository inspection of controlling Phase 08 verification documents (`Acadlytic_Module_8.6_Final_Focused_Verification_Report_v1.1.md`, `Acadlytic_Module_8.7_Final_Focused_Verification_Report_v1.1.md`, `Acadlytic_Module_8.8_Consolidated_Verification_Report_v1.0.md`, and `Acadlytic_V23_Cutover_Execution_Report_v1.0.md`):

| Defect ID | Original Controlling Definition (Modules 8.6–8.8) | Conflict / Drift Observed in Phase 08 Closure Docs (`v1.2`) | Phase 09 Disposition (Controlling) |
|---|---|---|---|
| **`DV-08-04`** | **Multi-instance / production-scale outbox worker profiling** (process-local `FOR UPDATE SKIP LOCKED` verified; multi-instance production profiling remains a deferred deployment gate). | In `Acadlytic_Phase_08_Development_Closure_and_Git_Checkpoint_Report_v1.0.md` and `Acadlytic_Central_Defect_Register_v1.0.md` (`v1.2`), `DV-08-04` was inadvertently labeled as *"Combined Phase 07–09 live frontend-to-backend browser acceptance"*. | **Preserved as Deployment Gate** (multi-instance outbox worker profiling deferred to Phase 13 / release gate). Combined Phase 07–09 live manual browser acceptance is tracked separately as the **deferred combined manual acceptance gate (`BD-09-27`)**. |
| **`DV-08-11`** | **Downstream prevention of authoritative duplicate academic contribution** (Phase 08 exposes deterministic duplicate/conflict issues and `ProcessingHandoffPayload`; authoritative attempt/credit contribution enforcement belongs to Phase 09). | In `Acadlytic_Phase_08_Development_Closure_and_Git_Checkpoint_Report_v1.0.md` and `Acadlytic_Central_Defect_Register_v1.0.md` (`v1.2`), `DV-08-11` was inadvertently labeled as *"Production-scale bulk correction & reimport profiling"*. | **MANDATORY PHASE 09 REQUIREMENT (`BD-09-14`, `IG-09-07`, Module 9.4):** Phase 09 must enforce database-supported and transactionally verified duplicate-contribution prevention before Phase 09 closure. |

**Owner Disclosure:** Because Phase 08 closure artifacts are frozen under planning-only boundaries, this conflict is explicitly reported here for Owner review and will be reconciled in the Defect Register upon Phase 09 implementation/closure authorization.

---

## 3. Approved Owner Business Decisions

| # | Decision Area | Approved Behavior |
|---|---|---|
| 1 | **Result processing execution** | Manual selection, server-generated read-only preview, and explicit confirmation. No automatic post-validation authoritative processing. |
| 2 | **Partial processing** | Allow independently eligible partitions to proceed; academically dependent operations remain atomic. |
| 3 | **Effective examination attempt selection** | Configurable, approved policy-defined rules (only rules supported by verified research/policy semantics are executable; unsupported rules fail closed). |
| 4 | **Standard result processing authority** | Both **College Owner** and **College Admin** are authorized for standard result processing. |
| 5 | **Historical recalculation authorization** | **College Owner-only** impact preview and explicit confirmation (College Admin may inspect impact in read-only mode but cannot confirm). |
| 6 | **Official versus calculated mismatch** | Preserve both official and calculated values with provenance, and apply policy-defined discrepancy disposition without silent replacement. |

---

## 4. Complete Approved Functional Lifecycle

```text
Phase 07 Result Configuration & Staging (V18–V22)
    -> Confirmed Staged Partitions
    -> Phase 08 Validation & Correction (V23)
    -> Effective Observations + Processing Readiness (READY_FOR_PROCESSING)
    -> Phase 09 Result Processing Dashboard (Authoritative Backend Counts)
    -> User Selects Eligible Partitions (Filter / Multi-Select / Batch Scope)
    -> Read-Only Server Processing Preview (Digests, Bindings, Discrepancies, Dependency Groups)
    -> Explicit Owner/Admin Confirmation (Bound to Scope, Revisions, Digests, Idempotency Key)
    -> Transactional Readiness & Dependency Recheck (verifyAndLockForProcessing)
    -> Historical Academic & Sealed Policy Context Resolution
    -> Applicable Processing Mode Execution (IMPORT_OFFICIAL | CALCULATE_FROM_DATA | IMPORT_AND_VERIFY)
    -> Subject & Assessment Outcomes (Exact Decimal, Components, Grades, Credits, Exceptional Statuses)
    -> Examination Attempt Ledger & Immutable Authoritative Result Revision
    -> Effective Academic Contribution Selection & Duplicate-Contribution Prevention (DV-08-11)
    -> Semester & Cumulative Metrics (Coverage-Aware Finality)
    -> Authoritative Result Finalization
    -> Processing Receipts & Audit History
    -> Result Review & Owner-Controlled Historical Recalculation / Revision Workflows
    -> Phase 10–12 Downstream Consumption (Read-Only Authoritative Contracts)
```

If readiness, candidate revision, correction revision, validation digest, dependency digest, or applicable policy binding changes before processing, the affected operation **must fail closed as stale** (`409 Conflict`) and route the user back to Phase 08 Validation & Correction.

---

## 5. Detailed Functional Workflows

### 5.1 Result Processing Dashboard & Selection
- Navigation entry: **Result Management → Result Processing**.
- Dashboard displays authoritative server-side counts: total relevant confirmed partitions, ready-for-processing, blocked, stale readiness, already processed results, processing failures, recent processing requests/runs, feature availability, and policy/exam-context indicators.
- Filters: Academic Year, Course, Batch, Semester, Student, Hall Ticket Number (preserving leading zeros), Examination Context, Publication Release, Examination Type (`REGULAR`, `SUPPLEMENTARY`, `BACKLOG`, `IMPROVEMENT`), and Readiness Status.
- Supported selection modes: (1) individual eligible partition, (2) multiple explicitly selected partitions, (3) eligible partitions within Course/Batch/Semester scope, (4) multiple independent eligible partitions across compatible contexts.
- Partial processing: e.g., if 100 partitions are selected (`90` eligible, `6` blocked, `4` stale), the `90` eligible partitions may proceed while the `10` remain unprocessed and reviewable. Dependent operations cannot be split by client grouping.

### 5.2 Read-Only Preview, Explicit Confirmation & Receipts
- **Read-Only Preview:** Computes eligible vs blocked/stale vs already-processed partitions, historical policy bindings, processing modes, exam/publication contexts, expected Subject/aggregate outcomes (where safely derivable), completeness/coverage indicators, discrepancy findings, existing authoritative result impact, dependency groups, candidate/correction/validation revisions, and `previewDigest` + `dependencyDigest`. Creates **zero** authoritative attempts, revisions, metrics, or contribution records.
- **Explicit Confirmation:** Bound to exact selected scope, reviewed revisions, `previewDigest`, `dependencyDigest`, stable idempotency key, authenticated College, and actor.
- **Processing Receipt:** Explicitly distinguishes `PROCESSED`, `IDEMPOTENT_REPLAY`, `BLOCKED`, `STALE`, `SKIPPED`, `FAILED`, and `DISCREPANCY_REVIEW_REQUIRED`. Partial success must never be presented as complete success.

### 5.3 Three Approved Processing Modes
1. **`IMPORT_OFFICIAL`:** Persists validated officially reported Subject/aggregate marks, grades, grade points, earned credits, outcomes, SGPA/CGPA/percentage/WAM with original provenance. Does not fabricate missing official metrics or silently replace them with calculated values.
2. **`CALCULATE_FROM_DATA`:** Computes component aggregation, Subject totals, component/Subject passing rules, grade/grade-point mapping, assigned/earned/eligible credits, Subject outcomes, Semester metrics, and cumulative metrics from validated effective observations and sealed historical policy. Unsupported or incomplete rules fail closed.
3. **`IMPORT_AND_VERIFY`:** Preserves both official and independently calculated values, computes discrepancy/difference, records comparison rule and policy-defined discrepancy disposition (`ACCEPTABLE`, `REVIEW_OR_ACK_REQUIRED`, `BLOCKING`), and records effective/authoritative value only if finalization is permitted. Undefined discrepancy rules fail closed.

### 5.4 Subject, Assessment, Decimal, Grade & Credit Rules
- Variable Subject classifications (`THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR`, `CORE`, `ELECTIVE`, `NON_CREDIT`) resolved against exact historical enrollment, pinned Curriculum version, historical Subject allocation, selected electives, directional Subject equivalence, exam context, publication release, and sealed policy version.
- Mandatory component passing rules cannot be bypassed by total marks alone.
- Exact `BigDecimal` / `DECIMAL(24,10)` arithmetic; no silent floating-point loss, no intermediate rounding unless policy-configured, final rounding per policy, display precision independent of stored calculation precision (display preference changes never trigger recalculation).
- Assigned, earned, and eligible credits tracked separately; zero-credit/non-credit rules honored; unselected electives excluded.
- Exceptional statuses (`ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE`, `INCOMPLETE`, `PENDING`, `OTHER`) preserved distinctly without silent coercion to `0` or `FAIL`.

### 5.5 Semester & Cumulative Calculation & Publication Completeness
- Supports SGPA, CGPA, GPA, percentage, WAM, total marks, assigned/earned/eligible credits, and policy-defined standing/outcomes.
- CGPA must not be blindly averaged across Semester SGPAs unless explicitly configured by approved policy.
- Percentage supports direct marks-based, official import, or approved conversion rules; unsupported conversions and the preserved **SPPU contradictory conversion blocker (`EXT-07-02`)** remain blocked.
- Publication coverage (`FULL`, `PARTIAL`, `AMENDED`, declared Subject/component coverage) governs aggregate finality: partial coverage permits eligible Subject processing without marking unpublished Subjects as `FAIL` and without publishing misleading final Semester/cumulative aggregates.
- Effective attempt selection **must** be resolved before finalizing affected cumulative contributions.

### 5.6 Examination Attempts, Effective Selection & Duplicate-Contribution Prevention (`DV-08-11`)
- Distinct examination sittings (`REGULAR`, `SUPPLEMENTARY`, `BACKLOG`, `IMPROVEMENT`) create independent immutable entries in the examination attempt ledger. Later passing or improvement attempts never delete or overwrite earlier attempts.
- Examination attempts are distinct from amended publication releases and corrected result revisions.
- Policy-defined effective attempt selection (only verified supported rules executable; unsupported rules fail closed) records which attempt and revision was selected, which rule was applied, and which alternative attempts were considered.
- **Duplicate-Contribution Prevention (`DV-08-11`):** Enforces canonical academic contribution identity at both database constraint and transactional service levels so repeated imports, confirmation retries, supplementary/improvement attempts, and corrected revisions cannot double-count credits or grade points for the same academic Subject requirement, while preserving genuinely distinct enrollments and requirements.

### 5.7 Authoritative Result Revisions & Controlled Historical Recalculation
- **Result Revision:** Successor representation of an existing examination attempt (`R1 -> R2`), preserving `R1` immutably with predecessor lineage, explicit effective-revision pointer, and downstream impact identification.
- **Controlled Historical Recalculation:** Material historical recalculation requires **College Owner-only** impact preview (affected Students, Subjects, attempts, revisions, policy bindings, prior vs proposed values, Semester/cumulative metrics, effective contributions, reason) and explicit confirmation. College Admin has review-only access to the impact preview. Global Default policy changes never silently rebind or recalculate historical results.

---

## 6. Role Authorization Matrix

| Operation | College Owner | College Admin | Super Admin |
|---|---|---|---|
| View Processing Dashboard & Authoritative Result Records | Allowed | Allowed | Denied (no routine tenant access) |
| Generate Processing Preview & Confirm Standard / Partial Processing | Allowed | Allowed | Denied |
| Review Failures, History & Routine Correction/Revision Workflows | Allowed | Allowed | Denied |
| Inspect Historical Recalculation Impact | Allowed | Review only | Denied |
| Confirm Material Historical Recalculation | Allowed | **Denied** | Denied |
| Direct Destructive Result Mutation | **Denied** | **Denied** | **Denied** |

---

## 7. Complete Traceability Matrices

### 7.1 Business Decisions (`BD-09-01`–`27`)

| ID | Approved Requirement | Functional Section | Controlling Research (`RC`/`RI`/`RA`) | Target Module(s) |
|---|---|---|---|---|
| `BD-09-01` | Only confirmed and `READY_FOR_PROCESSING` partitions enter processing | §4, §5.1 | `RI-26`, `RA-07`, `RA-11` | `9.1`, `9.5` |
| `BD-09-02` | Manual selection, read-only preview, explicit confirmation | §3, §5.1–5.2 | `RC-08`, `RC-09`, `RI-24` | `9.5`, `9.7` |
| `BD-09-03` | Independent partial processing; atomic dependency groups | §3, §5.1, §5.6 | `RA-07`, `RA-12` | `9.5` |
| `BD-09-04` | Exact historical academic context & sealed effective policy binding | §5.4 | `RC-12`, `RC-30`, `RA-01–03`, `RA-08` | `9.1`–`9.6` |
| `BD-09-05` | Support `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, `IMPORT_AND_VERIFY` | §5.3 | `RC-02`, `RC-13`, `RC-18`, `RA-09` | `9.2`, `9.3`, `9.5` |
| `BD-09-06` | Configurable Subject & assessment-component calculation rules | §5.4 | `RC-20–26`, `RI-02`, `RA-09` | `9.2` |
| `BD-09-07` | Exact decimal arithmetic; separate rounding and display precision | §5.4 | `RC-15`, `RC-21`, `RA-09` | `9.1`–`9.3`, `9.7` |
| `BD-09-08` | Maintain assigned, earned, and eligible credits separately | §5.4 | `RC-02`, `RC-23`, `RA-09` | `9.1`–`9.3` |
| `BD-09-09` | Calculate or import Semester and cumulative metrics per approved policy | §5.5 | `RC-02`, `RC-14`, `RC-18`, `RA-09` | `9.3` |
| `BD-09-10` | Preserve zero, blank, absent, withheld, N/A, exceptional statuses | §5.4 | `RC-17`, `RI-13`, `RA-09` | `9.2`, `9.3` |
| `BD-09-11` | Publication-aware completeness and aggregate finality | §5.5 | `RI-05`, `RI-25`, `RA-04`, `RA-05` | `9.3`, `9.5` |
| `BD-09-12` | Independent immutable examination attempt history | §5.6 | `RC-13`, `RI-05`, `RA-04`, `RA-05` | `9.1`, `9.4` |
| `BD-09-13` | Configurable, approved policy-defined effective attempt selection | §3, §5.6 | `RC-12`, `RC-13`, `RA-05`, `RA-09` | `9.4` |
| `BD-09-14` | Mandatory non-bypassable duplicate academic contribution prevention | §5.6 | `RI-14`, `RI-16`, `RI-21–23`, `RA-07`, `DV-08-11` | `9.1`, `9.4` |
| `BD-09-15` | Preserve official and independently calculated values separately | §3, §5.3 | `RC-13`, `RC-15`, `RA-09` | `9.1`, `9.5` |
| `BD-09-16` | Policy-defined discrepancy disposition without silent replacement | §3, §5.3 | `RC-13`, `RI-22`, `RA-09` | `9.5` |
| `BD-09-17` | Immutable authoritative result revisions with explicit effective selection | §5.7 | `RC-13`, `RC-16`, `RA-06` | `9.1`, `9.6` |
| `BD-09-18` | Reuse Phase 08 correction lineage and revalidation for corrected results | §5.7 | `RI-20–26`, `RA-06` | `9.6` |
| `BD-09-19` | No silent historical policy rebinding or historical recalculation | §5.7 | `RC-10`, `RC-11`, `RC-12`, `RA-02` | `9.6` |
| `BD-09-20` | Material historical recalculation requires Owner-only preview & confirmation | §3, §5.7, §6 | `RC-09`, `RC-10`, `RA-11` | `9.6`, `9.7` |
| `BD-09-21` | College Owner and College Admin both authorized for standard processing | §3, §6 | `RA-11`, `BD-R07-06` | `9.5`, `9.7` |
| `BD-09-22` | Transactional readiness recheck, optimistic concurrency, atomicity, idempotency | §4, §5.2 | `RA-07`, `RA-11`, `RA-12` | `9.1`, `9.5`, `9.6` |
| `BD-09-23` | Processing receipts, per-partition outcomes, immutable audit evidence | §5.2 | `RC-16`, `RA-07`, `RA-11` | `9.1`, `9.5`, `9.7` |
| `BD-09-24` | University-independent architecture without institution hardcoding | §1 | `RC-18`, `RA-02`, `RA-03` | `9.1`–`9.8` |
| `BD-09-25` | Shared Testing Dataset Stage 3 with independently derived expected outputs | §9 | `RA-12` | `9.8` |
| `BD-09-26` | No premature backlog lifecycle, promotion, Passport, Analytics, or prod deploy | §10–11 | `RC-19`, `RA-12` | `9.1`–`9.8` |
| `BD-09-27` | Combined Phase 07–09 manual acceptance after Phase 09 implementation | §11 | Revised Testing Strategy | `9.8` (post-09) |

### 7.2 Implementation Guardrails (`IG-09-01`–`16`)

| ID | Guardrail | Enforcement Mechanism |
|---|---|---|
| `IG-09-01` | Migration immutability (`V1`–`V23` immutable) | Additive `V24` migration only |
| `IG-09-02` | University independence | Policy-driven rules; zero institution hardcoding |
| `IG-09-03` | Evidence preservation | Read-only consumption of `V21` staging & `V23` corrections |
| `IG-09-04` | Historical integrity | Snapshot & FK-pin historical Curriculum, allocation, release, sealed policy |
| `IG-09-05` | Transactional readiness | Mandatory `ResultReadinessService.verifyAndLockForProcessing(...)` |
| `IG-09-06` | Tenant security & locking | `CollegeAccessGuard`, tenant-qualified FKs, College-first lock order |
| `IG-09-07` | Uniqueness safeguards | DB unique keys for attempt, effective contribution, and idempotent request |
| `IG-09-08` | Exact calculations | `BigDecimal` + `DECIMAL(24,10)`; explicit rounding & scale |
| `IG-09-09` | Fail-closed policy execution | Block unsupported, unverified, contradictory, or ambiguous rules |
| `IG-09-10` | Official/calculated provenance | Separate official, calculated, and effective columns/provenance |
| `IG-09-11` | Immutable authoritative history | Append-only attempts, revisions, receipts, and recalculation runs |
| `IG-09-12` | Historical recalculation protection | Owner-only confirmation + impact preview; no silent rebinding |
| `IG-09-13` | Aggregate completeness | Coverage-aware finality; partial releases never marked complete |
| `IG-09-14` | Atomic processing groups | Dependency-group transactions; accurate partial receipts |
| `IG-09-15` | Dataset isolation | Synthetic Stage 3 tests strictly on disposable MySQL 8.4.0 |
| `IG-09-16` | Governance preservation | Preserve `IG-07-01`–`10`, `IG-08-01`–`20`, `RC`/`RI`/`RA`, Defect Register, `EXT-07-01`/`02` |

### 7.3 Original Research Baseline Mapping (`RC`, `RI`, `RA`)
- **`RC-01`–`35`:** Phase 09 directly executes `RC-02` (multiple metrics), `RC-08`/`09` (confirmation & impact preview), `RC-10`–`13` (eligible recalculation, override protection, historical policy & original result preservation), `RC-14`–`18` (configurable conversion formulas, calculation/display separation, versioning/audit, missing data handling, university independence), `RC-19` (downstream compatibility), `RC-20`–`26` (grade-point mapping, decimal grade points, grade scale/codes, separate outcomes, marks-to-grade, aliases, component rules), and `RC-27`–`35` (consumed via sealed historical V18–V20 bindings).
- **`RI-01`–`26`:** Consumed via Phase 07–08 (`RI-01`–`26`) and enforced at Phase 09 commit boundary via `RI-05` (historical/supplementary attempts), `RI-13` (exceptional statuses), `RI-14`/`16`/`21`–`23` (canonical identity, duplicates, idempotency), `RI-24` (authorization), `RI-25` (amendments/partial releases), and `RI-26` (no unresolved blockers before processing).
- **`RA-01`–`12`:** All 12 cross-cutting contracts are preserved (`RA-04`–`07` and `RA-09` are the primary Phase 09 execution core; `RA-12` preserves Phase 05–06 compatibility).
- **Unresolved Research Limitations:** `0/6` actual university bulk exports certified (`EXT-07-01`), SPPU contradictory conversion evidence blocked (`EXT-07-02`), `DV-06-05` multi-instance parser profiling, and `DV-06-11` deployment remediation remain open.

---

## 8. Proposed Frontend Structure (Module 9.7 — UI Reference Approval Required)

Preserve all Phase 07 and Phase 08 Result Management navigation groups and add two primary Phase 09 navigation entries under Result Management:
1. **Result Processing (`/college/results/processing`):** Processing Dashboard, Eligible Partition Selection, Read-Only Processing Preview, Explicit Confirmation, Processing Receipts, Processing History, Technical Failure Review & Safe Retry, Official vs Calculated Discrepancy Review.
2. **Result Records (`/college/results/records`):** Student Result Directory, Student Semester Result Detail, Subject & Assessment Outcome Detail, Semester & Cumulative Metric Summary, Official vs Calculated Comparison, Examination Attempt History, Effective Attempt & Contribution Explanation, Authoritative Result Revision History, Historical Recalculation Impact Preview, Owner-Authorized Recalculation Confirmation.

Module 9.7 requires separate Owner approval of a UI Reference Package before frontend implementation. No Student-facing public result portal is included.

---

## 9. Shared Testing Dataset Stage 3 & Phase 10–12 Handoff

- **Stage 3 (`testing/shared-dataset/`):** Incremental extension preserving Stage 1 (`DS-F01`–`08`) and Stage 2 (`DS-V01`–`18`). Adds deterministic scenarios `DS-P01`–`DS-P28` covering all 28 required functional cases (component/Subject totals, passing rules, grade bands/points, assigned/earned/eligible credits, non-credit, electives, SGPA/CGPA/WAM/percentage, exact decimals/rounding, regular/supplementary/backlog/improvement attempts, effective attempt selection, duplicate-contribution prevention, all 3 modes, discrepancies, `FULL`/`PARTIAL`/`AMENDED` releases, exceptional statuses, historical policy preservation, revisions, Owner recalculation, stale readiness, concurrency/idempotency, tenant isolation, partial processing & atomic recovery). Expected outputs must be derived independently from specification truth tables, never generated by the production engine.
- **Phase 10 (Backlog Tracking):** Consumes Subject pass/fail/exceptional outcomes, historical attempts, effective academic contributions, earned-credit & unresolved-obligation evidence, and supplementary/improvement history.
- **Phase 11 (Academic Passport):** Consumes immutable enrollment context, Subject/Semester/cumulative metrics, attempt history, revision provenance, and historical policy bindings.
- **Phase 12 (Academic Analytics):** Consumes comparable metric definitions, scale/unit, coverage, eligible denominators, effective results, and revision freshness.

---

## 10. Functional Acceptance Criteria (`AC-09-01`–`25`)

| ID | Acceptance Criterion | Mapped `BD-09` |
|---|---|---|
| `AC-09-01` | Eligible confirmed `READY_FOR_PROCESSING` partition selection & filtering | `BD-09-01`, `BD-09-02` |
| `AC-09-02` | Read-only processing preview with zero authoritative writes | `BD-09-02` |
| `AC-09-03` | Explicit confirmation bound to scope, revisions, digests, and idempotency key | `BD-09-02`, `BD-09-22` |
| `AC-09-04` | Stale preview, readiness, or dependency rejection (`409` fail-closed) | `BD-09-01`, `BD-09-22` |
| `AC-09-05` | Independent partial processing with atomic dependency groups | `BD-09-03` |
| `AC-09-06` | `IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, and `IMPORT_AND_VERIFY` parity & provenance | `BD-09-05`, `BD-09-15` |
| `AC-09-07` | Historical policy preservation without silent rebinding | `BD-09-04`, `BD-09-19` |
| `AC-09-08` | Subject & component aggregation and mandatory component passing rules | `BD-09-06` |
| `AC-09-09` | Exact `BigDecimal`/`DECIMAL(24,10)` arithmetic & independent display precision | `BD-09-07` |
| `AC-09-10` | Grade bands, aliases, grade points, and assigned/earned/eligible credits | `BD-09-06`, `BD-09-08` |
| `AC-09-11` | Semester & cumulative metric correctness (SGPA, CGPA, GPA, %, WAM) | `BD-09-09` |
| `AC-09-12` | Publication completeness (`FULL`/`PARTIAL`/`AMENDED`), non-credit & elective rules | `BD-09-11` |
| `AC-09-13` | Exceptional status preservation (`ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `N/A`) | `BD-09-10` |
| `AC-09-14` | Immutable examination attempt ledger across Regular/Supp/Backlog/Improvement | `BD-09-12` |
| `AC-09-15` | Policy-defined effective attempt selection & unsupported rule blocking | `BD-09-13` |
| `AC-09-16` | Non-bypassable duplicate-contribution prevention (`DV-08-11`) | `BD-09-14` |
| `AC-09-17` | Official vs calculated discrepancy preservation & policy disposition | `BD-09-15`, `BD-09-16` |
| `AC-09-18` | Request/operation idempotency and concurrent execution safety | `BD-09-22` |
| `AC-09-19` | Immutable authoritative result revisions (`R1 -> R2`) & effective pointer | `BD-09-17`, `BD-09-18` |
| `AC-09-20` | Owner-only material historical recalculation impact preview & confirmation | `BD-09-20` |
| `AC-09-21` | Role authorization (Owner/Admin standard; Owner-only recalc; Super Admin denied) & tenant isolation | `BD-09-21`, `IG-09-06` |
| `AC-09-22` | Accurate processing receipts, per-partition outcomes, and failure recovery | `BD-09-23` |
| `AC-09-23` | Frontend workflows, input preservation on `409`, and exact decimal display | `BD-09-02`, `BD-09-07` |
| `AC-09-24` | Independent Shared Dataset Stage 3 calculation verification (`DS-P01`–`28`) | `BD-09-25` |
| `AC-09-25` | Reliable read-only handoff contracts for Phases 10–12 without premature implementation | `BD-09-26` |

---

## 11. Scope & Authorization Boundaries

- **Out of Scope:** Backlog record lifecycle (Phase 10), automatic Student promotion, Academic Passport (Phase 11), Academic Analytics (Phase 12), Student-facing public result portal, PDF/OCR import, official university result publication, unsupported conversions (`EXT-07-02`), and production deployment.
- **Authorization Boundary:** This document is planning-only. No production code, Flyway migrations, persistent DB mutations, runtime config changes, UI reference generation, Master Context edits, or Git commits are authorized under this task.
