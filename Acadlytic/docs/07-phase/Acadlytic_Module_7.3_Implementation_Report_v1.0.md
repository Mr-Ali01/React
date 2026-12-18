# Acadlytic Module 7.3 Policy Assignment and Governance Implementation Report v1.0

**MODULE 7.3 IMPLEMENTATION COMPLETE — PENDING OWNER TECHNICAL REVIEW & APPROVAL**

## 1. Implementation and scope

Module 7.3 adds reviewed College Global Default activation, Course policy assignment, semantic comparison, impact previews, policy version sealing, historical resolution and independent Course display preferences. A versioned draft has no active effect. The database records a deferred Phase 09 intent for applicable semantic changes affecting an existing binding.

The initial repository HEAD was `f83cf276d3f3c0dfc11767d3bd71352aab743fad`, with approved V18–V19 implementation files and reports in the working tree. V20 was available. Controlling references were the [final functional specification](Acadlytic_Phase_07_Final_Functional_Specification_v1.0.md), [technical plan](Acadlytic_Phase_07_Consolidated_Technical_Implementation_Plan_v1.0.md), [research baseline](Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md), [R1–R2 evidence](Acadlytic_Phase_07_R1_Consolidated_Evidence_and_R2_Final_Reconciliation_v1.0.md), [R3–R4 design](Acadlytic_Phase_07_R3_R4_Consolidated_Shared_Architecture_Design_v1.0.md), [Module 7.1 report](Acadlytic_Module_7.1_Implementation_Report_v1.0.md) and [Module 7.2 report](Acadlytic_Module_7.2_Implementation_Report_v1.0.md).

| File under `backend/` | Change |
|---|---|
| `src/main/resources/db/migration/V20__result_policy_governance.sql` | Additive governance, activation, intent and display schema |
| `src/main/java/com/acadlytic/modules/results/dto/ResultGovernanceDtos.java` | Typed governance requests, impact reviews, receipts, resolution and display DTOs |
| `src/main/java/com/acadlytic/modules/results/repository/ResultGovernanceRepository.java` | Tenant-scoped history, review, pointer, concurrency and persistence operations |
| `src/main/java/com/acadlytic/modules/results/service/PolicyAssignmentService.java` | Applicability, historical binding, Course listing and display |
| `src/main/java/com/acadlytic/modules/results/service/ResultPolicyImpactService.java` | Comparison, canonical preview, atomic activation, audit and deferred intent |
| `src/main/java/com/acadlytic/modules/results/controller/CollegeResultGovernanceController.java` | Feature-gated governance endpoints |
| `src/main/java/com/acadlytic/modules/results/service/ResultPolicyService.java` | Readiness reports the presence of an active Global Default when governance is enabled |
| `src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added impact, activation and Course display audit types without removing prior entries |
| `src/test/java/com/acadlytic/modules/results/ResultGovernanceIntegrationTest.java` | Focused isolated governance, migration and security verification |

## 2. Migration and runtime gate

| V20 table | Integrity responsibility |
|---|---|
| `result_global_default` | Single pointer per College by primary key, exact version/activation references and optimistic version |
| `result_policy_assignment` | Half-open effective periods, immutable policy/activation references, INHERITED/CUSTOM/RETAINED kinds, one open row per tenant/Course, history and version fence |
| `result_policy_impact` | Tenant-specific target, normalized command, exact review, dependency and confirmation digests, expiry index |
| `result_policy_activation` | One receipt per impact, tenant-scoped idempotency key, request digest, actor, reason, change time and reviewed Global inventory |
| `result_recalculation_intent` | At most one deferred intent per activation/Course with exact preceding and next policy versions |
| `result_course_display_preference` | Tenant/Course-scoped independent display values and optimistic version |

No default or academic history is seeded. Unset Global configuration is the absence of a pointer. Phase 05–06 creation paths and V1–V19 migrations remain unchanged. Persistent Flyway target defaults to V17. `app.results.governance.enabled` is false by default. Enable it only against an independently authorized V20-or-later environment. The V18 and V19 gates remain independent.

## 3. Assignment and applicability

- The V18 examination context supplies exact authority, regulation, Course through its Batch, pinned Curriculum and historical Semester. The resolver checks sealed policy applicability against this context and uses a verified established historical binding, an applicable effective explicit assignment or an applicable inherited default in that order. Missing and incompatible scopes are explicit. College affiliation and current Student placement have no policy-selection role.
- Course governance reviews the current and prospectively effective V18 scopes, their published Curriculum applicability and overlapping dimensions. Course-wide selection requires all reviewed scopes to be compatible. Incompatible or ambiguous choices are reported and cannot activate. This module has no narrower assignment override underneath a Course.
- First activation pins selected compatible Courses and records the reviewed inventory. Existing Courses omitted by review do not silently receive the pointer. A newly created compatible Course outside that inventory can inherit it as soon as its applicable structure resolves. No Course-creation integration hook is needed.
- Updated Global versions apply to selected eligible Courses. Excluded prior inheritors receive a retained record pinned to the previous applicable version. Existing custom and retained versions remain protected. Custom replacement requires explicit selection, compatibility and Owner confirmation. Restoring Course inheritance records a forward assignment to the reviewed sealed Global. Restoration of Global semantics can use a new draft copied from a prior sealed policy and the normal review.
- The internal `resolveExam` binding includes context, exact version, assignment or activation identity and resolution instant. Ordinary historical lookup uses the examination-day UTC cutoff when earlier than the current time. A previously established binding is validated against effective history as of its recorded instant. Module 7.3 exposes this internal contract without creating candidate or authoritative Result records.

## 4. Impact, activation, display and audit

| Method and route under `/api/v1/college/results` | Contract |
|---|---|
| GET `/course-policy-assignments` | Current pointer, paged Course assignments, applicability and effective display |
| GET `/policy-comparisons` | Optional before version and required after version; typed differences for mode, scope, metrics, grade/bands/aliases/outcomes, components, rules and rounding |
| GET `/audit-events` | Tenant-governance audit list with stable pagination |
| POST `/policy-impacts` | GLOBAL, CUSTOM or RESTORE_INHERITANCE, relevant draft and edit version where applicable, selected Course IDs and per-Course custom replacement flag; returns persisted review and confirmation digest |
| POST `/policy-activations` | Owner only. Impact ID, expected version where applicable, digest, explicit confirmation, reason and idempotency key; returns a durable activation receipt |
| PATCH `/display-preferences/{id}` | `id` is the Course ID. Owner/Admin supply expected preference version when present and an explicit list of numerical metrics and decimal places |

Comparison excludes Course display overrides and separate policy display defaults. Reports distinguish compatible, selected, retained, preserved custom, explicit replacements and unresolved scopes. Distinct Student/enrollment evidence uses finalized Phase 06 records matched to known academic dimensions. Result, metric and downstream totals are explicitly `NOT_IMPLEMENTED`. A persisted preview lasts 15 minutes. Its digest binds the tenant, exact target, ordered selection/replacement decisions, relevant academic and assignment facts, review totals and expiry.

Activation obtains the existing eligible College lock first under READ_COMMITTED. It checks the current Owner, the expected version, confirmation and expiry, and recomputes scope, policy and review dependencies. One transaction seals the draft where applicable, records the receipt, closes and opens effective assignment intervals, advances the Global pointer where needed, records deferred intent, and writes audit. Same-key replay returns the recorded receipt. Conflicting key reuse and stale review are rejected. Drafts, cancellation and rejected commits do not alter active policy. The immutable reviewed scope is available to audit consumers through the activation's impact reference. Audit metadata contains actor via the existing audit writer, operation, reason, before/after versions, selected Course IDs and retained/deferred counts.

Course display settings remain separate from sealed policy and concurrency fences for semantic governance. Overrides are available only for configured numerical metrics. Compatible overrides remain effective across policy changes. An inapplicable saved override is dormant. Display changes create no academic revision, assignment or deferred intent.

## 5. Focused verification and acceptance

Final focused command from `backend`:

```cmd
mvn -q -Dmaven.compiler.staleMillis=-1 -Dtest=ResultGovernanceIntegrationTest "-Dresult.test.isolated-datadir=%TEMP%\acadlytic-71-8je4qyl3\data" test
```

**9/9 PASS, 0 failures, 0 errors and 0 skipped**, Maven exit 0, Surefire elapsed 135.4 seconds. The populated V17 fixture started with all Results features disabled and served the existing Academic Year and Student list APIs. It was migrated through V18 and V19, populated with synthetic Authority and draft-policy reference records, and upgraded to V20. The fresh schema applied V1–V20 independently. With Hibernate validation enabled, both V20 runtimes started. Each V20 schema contained 66 base tables. Read-only information-schema inspection confirmed V20 primary, foreign, unique and applicable CHECK constraints on the upgraded fixture. The published Curriculum, exact Hall Ticket `0007`, V18 Authority and V19 draft policy remained available. The test rejected both a duplicate College Global pointer and a cross-tenant pointer. MySQL 8.4.0 was verified on its separate loopback port and temporary datadir before isolated writes. The persistent schema was not accessed. The isolated listener was stopped after the final run. Flyway emitted its existing warning that this installed version had not officially tested MySQL 8.4.

| Case | Result | Evidence |
|---|---|---|
| AC-73-01 | PASS | One default, reviewed compatible activation, wrong regulation and unresolved Course rejection, and automatic inheritance for a new compatible Course. |
| AC-73-02 | PASS | Excluded prior inheritor receives a retained assignment to the prior exact version. |
| AC-73-03 | PASS | Custom assignment and Course display override survive Global change; sealed version and deferred intent count stay unchanged on display-only edits. |
| AC-73-04 | PASS | Explicit replacement flag, Owner and reviewed impact required. Restore appends an inheritance assignment without rewriting history. |
| AC-73-05 | PASS | A draft leaves the prior binding effective; sealed versions reject edits. |
| AC-73-06 | PASS | Zero-Course/zero-candidate changes still require a stored impact and explicit Owner confirmation; unimplemented counts remain explicit. |
| AC-73-07 | PASS | Draft change, scope version change, expired review and ambiguous authority are rejected. |
| AC-73-08 | PASS | False confirmation and Admin activation do not set a pointer. |
| AC-73-09 | PASS | The V18 examination context and actual assignment history preserve the originally established binding despite a new pointer. The binding itself is a test value representing a future staged-candidate reference. |
| AC-73-10 | PASS | Actor/action audit, exact version and selected scope, durable deferred intent, and no execution state. |
| Additional integrity | PASS | One receipt under contention, exact same-key replay, conflicting key rejection, cross-tenant/role checks, and injected database failure rolling back version seal, effective assignment, receipt and pointer. The reviewed request succeeded after the injected fault was removed. |
| Manual acceptance, live cutover and future-phase integration | NOT_EXECUTED | Outside this implementation scope. |

The initial focused run passed before the receipt FK and commit-time expiry checks were tightened and the positive enrollment count and incompatible regulation assertions were added. The final command covers the resulting code and SQL together.

## 6. IG-07 compliance and downstream readiness

| Guardrail | Disposition |
|---|---|
| IG-07-01 | V1–V19 migration files preserved. |
| IG-07-02 | V20 execution restricted to independently verified MySQL fixtures; V17 persistent default untouched. |
| IG-07-03 | Student ID generation and mandatory Hall Ticket/uniqueness unchanged. |
| IG-07-04 | Applicable V18 authority and regulation used independently of affiliation. |
| IG-07-05 | Module 7.1 overlap and historical identifier fences preserved. Governance rejects ambiguous effective scopes and assignments. |
| IG-07-06 | Shared College-first locking retained; governance writes serialized with version and digest fences. |
| IG-07-07 | Tenant-qualified references and scope validation. |
| IG-07-08 | No authoritative attempt, Result revision, calculation, recalculation execution or backlog state. |
| IG-07-09 | No parser. DV-06-05 resource verification remains required in the import module. |
| IG-07-10 | V18 and V19 supporting evidence safeguards preserved. Owner governance records reason and reviewed scope. |

An examination outside the effective assignment history remains unconfigured unless it has a valid established binding. This module provides forward governance and exposes historical resolution from recorded history. Exact source-specific rules are still evidence-gated. University export verification remains 0/6, the contradictory SPPU conversion remains blocked, DV-06-11 remains mandatory before production deployment, and previously deferred findings retain their dispositions. No frontend, common staging, import, manual result entry, authoritative Result processing or Phase 08–13 integration was implemented. Manual acceptance remains deferred.

Module 7.4 can use the verified internal policy-binding and applicability contract after owner review and separate authorization. No candidate persistence or downstream reconciliation was executed in this module.
