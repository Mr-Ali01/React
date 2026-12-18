# Acadlytic Module 7.3 Consolidated Correction Report v1.1

**MODULE 7.3 CONSOLIDATED CORRECTION COMPLETE — READY FOR OWNER REVIEW**

## Interrupted state and reconciliation

The working tree at `f83cf276d3f3c0dfc11767d3bd71352aab743fad` already contained the six correction files. Inspection found the scoped V20 keys and constraints, governance DTOs and repository methods, exact-scope resolution, scoped impact and activation, historical evidence checks and UTC persistence. The existing governance controller exposes these behaviors through its feature-gated endpoints. The final integration report was newer than the corrected sources and included the historical UTC round-trip assertion. No unresolved compilation or implementation issue was found in the verified path. The remaining work was evidence reconciliation and this report. The resume preserved all existing changes.

| Finding | Root cause in v1.0 | Correction preserved |
|---|---|---|
| OBS-73-01 | V20 allowed one open assignment per College and Course. Governance discarded the narrower V18 scope identity. | Exact V18 authority scopes distinguish regulation, pinned Curriculum, Batch and academic period within one Course. A Course-level assignment remains an explicit fallback. Impact, activation receipts and deferred intent carry scope identity. |
| OBS-73-02 | The resolver used the examination-date cutoff against the system activation timeline alone. An earlier exam could have no applicable version even with historical evidence. | An Owner-confirmed historical operation records a separate inclusive academic period and evidence against an exact scope. Actual system assignment, activation and audit times remain on their own timeline. |

RC-04-I/J and RC-05-K are covered by exact applicability and historical resolution. RC-06-A–K and M–U are addressed at the governance boundary through the pinned V18 context, review, ambiguity checks, immutable policy versions and protected historical bindings. RC-06-L/O/V retain their downstream attempt, staging and calculation responsibilities. [Approved functional baseline](Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md) · [Technical plan](Acadlytic_Phase_07_Consolidated_Technical_Implementation_Plan_v1.0.md) · [Shared architecture](Acadlytic_Phase_07_R3_R4_Consolidated_Shared_Architecture_Design_v1.0.md) · [Module 7.3 v1.0 report](Acadlytic_Module_7.3_Implementation_Report_v1.0.md)

## Implementation and isolation

| Preserved correction file | Responsibility |
|---|---|
| `backend/src/main/resources/db/migration/V20__result_policy_governance.sql` | Exact scope foreign keys and scoped uniqueness for open assignments and intent. Separate academic dates and the historical operation. A tenant/Course-qualified key on the V18 scope table. |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultGovernanceDtos.java` | Scoped selections and decisions, historical evidence and dates, and exact affected scopes in receipts. |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultGovernanceRepository.java` | Exact forward and historical lookup, overlap checks, historical exam facts and explicit UTC handling for V20 system timestamps. |
| `backend/src/main/java/com/acadlytic/modules/results/service/PolicyAssignmentService.java` | Examination-context validation, exact policy and fallback resolution, stable historical bindings and compatibility-filtered display. |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyImpactService.java` | Scoped review and activation, historical evidence and revision gates, and exact impact and receipt history. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultGovernanceIntegrationTest.java` | Nine original governance tests and three targeted correction tests. |

Known V20 executions were confined to disposable MySQL. V20 had no commit history, the v1.0 report documented isolated execution, and the configured persistent target was V17. The prior session amended unreleased V20 and used new disposable schemas for verification. It preserved the original disposable schemas and V1–V19 migration files. The corrected schema retains six governance tables and adds no seed data. Claims about migration execution are limited to the documented environments.

## Resolution and protection

- Resolve the exam against its actual V18 authority scope, Course, pinned Curriculum, Batch, academic year and date. Multiple matching authority scopes block resolution. For ordinary forward policy use the compatible exact scope where assigned, then the Course fallback, then compatible Global inheritance. An incompatible explicit assignment blocks silent fallback.
- Selective Global review works at the Course-fallback or exact-scope level. Excluded exact inheritors retain the preceding version and unselected custom assignments stay protected. Changes close only the matching effective interval. Course display preferences remain independent of semantic policy changes.
- A historical preview requires an exact authorized scope, matching authority and regulation on a supported draft, a past academic period within that scope, verified evidence declaration and an existing compatible examination. The Owner must confirm the reviewed impact with a reason. Contradictions, ambiguity, overlap and already applicable historical coverage block first-time assignment. Revisions to established records require separately authorized safeguards.
- Existing bindings are checked against their recorded context, version and knowledge time. The academic period uses date-only applicability. V20 records actual system timestamps as UTC, and the examination-date cutoff alone cannot substitute today's policy for a past exam. College-first locking, tenant qualification, optimistic checks, digest expiry, idempotency and atomic rollback remain in the governance path.

## Focused verification

The interrupted session completed the following command from `backend`. The resume verified its Surefire XML and text reports against the final source timestamps and reused the run.

```cmd
mvn -q -Dmaven.compiler.staleMillis=-1 -Dtest=ResultGovernanceIntegrationTest "-Dresult.test.isolated-datadir=%TEMP%\acadlytic-71-8je4qyl3\data" test
```

**12/12 passed, with 0 failures, 0 errors and 0 skipped (87.48 seconds).** The suite verified MySQL 8.4.0 and the expected temporary datadir over loopback before any write. Flyway logs confirm the populated V17 fixture upgraded through V18/V19 to V20 and an empty schema migrated through V20. Both schemas had 66 base tables and passed Hibernate validation. The populated fixture retained its published Curriculum, exact Hall Ticket, V18 authority and V19 draft. The isolated V17 runtime with Results disabled served the existing Academic Year and Student lists. No listener remained on the disposable port when the resume checked.

| Case | Result | Evidence |
|---|---|---|
| Existing governance and AC-73-01–10 | PASS | All nine baseline tests passed, including expiry, permission and tenant checks, replay, concurrent activation, rollback and audit. |
| Distinct regulation/Curriculum contexts and selective Global update | PASS | Exact scopes within one Course resolve different versions. Excluded narrower inheritance and custom policy survive the update, and the receipt carries exact scope IDs. The Course fallback also resolves alongside a narrower override under a different regulation. |
| Batch-specific scope and overlap | PASS | Two Batches on one Curriculum resolve separate policies. Duplicate open assignment is rejected, and a conflicting authority scope blocks resolution and activation. |
| Historical applicability and actual timestamps | PASS | Missing exam context and contradictory evidence block review. An authorized past exam resolves after Owner confirmation. Historical overlap is rejected, an earlier exam outside the approved period remains unresolved, and the established binding survives an independent Global activation. The UTC database value round-trips to the actual receipt timestamp. |
| Persistent cutover, manual acceptance and downstream integration | NOT_EXECUTED | Separate authorization and later-phase scope apply. |

## Limitations and deferred findings

The evidence declaration records provenance and does not independently certify an institution. Exact policy assignments use V18 scope identity, and date-only examinations use the existing UTC academic-day cutoff. Already-covered historical periods require a revision workflow. Candidate persistence and authoritative processing remain later-phase work.

Actual university export verification remains **0/6** and the SPPU conversion contradiction remains blocked. DV-06-05 parser resource verification, DV-06-11 pre-deployment remediation and previously deferred findings retain their documented dispositions. The persistent runtime target remains V17. This resume added only this report.
