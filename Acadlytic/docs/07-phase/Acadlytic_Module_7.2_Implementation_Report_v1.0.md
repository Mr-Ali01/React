# Acadlytic Module 7.2 Result System and Policy Configuration Implementation Report v1.0

**MODULE 7.2 IMPLEMENTATION COMPLETE — PENDING OWNER TECHNICAL REVIEW & APPROVAL**

## 1. Implementation summary

Module 7.2 adds reusable College Result Policy identities, editable drafts, revision history, evidence-backed configuration and side-effect-free readiness and validation. It supports Import Official, Calculate from Data, and Import & Verify. Even a supported draft returns `stagingAuthorized=false`, because policy assignment and activation belong to Module 7.3.

The starting HEAD was `f83cf276d3f3c0dfc11767d3bd71352aab743fad`. V18 was the highest existing migration. The approved Module 7.1 changes, untracked Phase 07 evidence and sibling-project work were preserved. Sources include the [Final Functional Specification](Acadlytic_Phase_07_Final_Functional_Specification_v1.0.md), [Technical Plan](Acadlytic_Phase_07_Consolidated_Technical_Implementation_Plan_v1.0.md), [Phase 07 Research Baseline](Acadlytic_Phase_07_Consolidated_Research_and_Functional_Baseline_v1.0.md), [R1–R2 Evidence](Acadlytic_Phase_07_R1_Consolidated_Evidence_and_R2_Final_Reconciliation_v1.0.md), [R3–R4 Architecture](Acadlytic_Phase_07_R3_R4_Consolidated_Shared_Architecture_Design_v1.0.md), and [Module 7.1 Implementation Report](Acadlytic_Module_7.1_Implementation_Report_v1.0.md).

## 2. Created and modified files

| File | Responsibility |
|---|---|
| `backend/src/main/resources/db/migration/V19__result_policy_configuration.sql` | Additive policy configuration schema |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultPolicyDtos.java` | Typed request, response, draft and formula records |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultPolicyRepository.java` | Tenant-scoped JDBC persistence, aggregate edits and optimistic version advance |
| `backend/src/main/java/com/acadlytic/modules/results/service/PolicyRuleValidator.java` | Decimal, component, grade, metric and formula validation |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyService.java` | Draft lifecycle, applicability, readiness, audit and College-first transactions |
| `backend/src/main/java/com/acadlytic/modules/results/controller/CollegeResultPolicyController.java` | Feature-gated College API |
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added policy create, draft create and draft update event types |
| `backend/src/test/java/com/acadlytic/modules/results/ResultPolicyIntegrationTest.java` | Focused isolated startup, API, migration and integrity tests |
| This report | Implementation and observed verification |

## 3. V19 schema and migration

| New table | Data and protection |
|---|---|
| `result_policy` | College-owned reusable identity, unique normalized policy code |
| `result_policy_version` | Unique policy revision, optimistic edit version, state fence, authority/regulation, source evidence, version-copy provenance, workflow mode, grade/aggregate/credit settings and separate intermediate/output rounding |
| `result_assessment_component` | Unique component within version, independent unit and requirement classifications, fixed-precision marks, thresholds/weight, required and credit flags |
| `result_grade_band` | Unique normalized code, label, decimal points, explicit boundary inclusion and independent outcome |
| `result_grade_alias` | Unique normalized alias, tenant-qualified link to a grade within the same version |
| `result_metric` | One definition per metric and version, with independent official and derived intent |
| `result_calculation_rule` | One bounded family per derived output, tenant/version-qualified metric reference, evidence status and structured typed parameters |
| `result_exceptional_status` | Distinct configured status code, label and category |
| `result_display_preference` | Numeric metric display precision, separate from policy formulas and rounding |

Each new table is College-scoped. Composite foreign keys protect version ownership, applicable V18 references, source version, grade aliases and rule/display metric targets. SQL checks and unique keys protect key invariants. Scope compatibility and collisions across grade, alias and status namespaces are validated by the service under the College lock. No V1–V18 file was changed. V19 inserts no defaults or data. `FLYWAY_TARGET` still defaults to V17. The new controller requires explicit `app.results.policies.enabled=true` on an authorized V19-or-later environment. The existing Module 7.1 flag is independent.

## 4. Configuration and validation

- Preserve distinct reported and derived metrics including marks/maxima, percentage, GPA/SGPA/CGPA, WAM, points, outcomes, and assigned, earned and eligible credits. Examination and publication identity remain V18 reference concepts. No GPA-family or percentage conversion is implied.
- Numeric input accepts plain decimal JSON strings with up to 14 whole and 10 fractional digits. JDBC persists `BigDecimal` in `DECIMAL(24,10)`, with fixed-shape decimal strings in bounded JSON parameters. Values outside the representation are rejected before writes. Intermediate rounding, output rounding and display precision have independent settings.
- Grade points may be shared. Normalize grade, alias and status identities; reject duplicates or ambiguous overlapping boundary inclusion. Required continuous bands span zero through an explicit maximum, with a configured marks or percentage basis for derived grades. Grade-only policies can omit points. Pass/fail and exceptional status semantics remain independent.
- Components define configurable types and their own bounds, pass threshold, weight and required/credit policy. Non-credit units cannot be credit-eligible. Validate thresholds, exact weights for selected weighted components, and independent aggregate or clearance requirements.
- Bounded rule definitions support marks percentage, additive/weighted components, weighted grade points, WAM, linear/offset, conditional bands and explicit clearance eligibility. Parameter sets are discriminated, range and denominator checks run before saving, and cyclic dependencies are rejected. Unknown families and unknown parameter fields are rejected. Evidence marked unverified or contradictory blocks the affected calculation and preserves independently configured official support. There is no SPPU implementation or resolution of its conflict. No rule executes an academic calculation here.
- Incomplete drafts can persist. Invalid edits return field issues and leave the saved aggregate unchanged. Draft snapshots can be reused at a specific expected revision; copies preserve source version and edit token. Sealed versions reject writes at service and repository boundaries. Display-only edits update only the separate display rows and draft concurrency fence.

## 5. API and authorization

Base path `/api/v1/college/results`. College Owner and College Admin can prepare and review drafts, subject to current College eligibility and existing session/CSRF controls. No Super Admin mutation, governance or activation endpoint. Lists are bounded to 1–100 with deterministic ordering. Responses are typed bodies; invalid configuration returns field paths with stable codes. Tenant-contained references use 404 for inaccessible objects, and stale/sealed conflicts use 409.

| Method and route | Contract |
|---|---|
| GET `/setup-readiness` | Optional `draftId`. Explains missing setup, incomplete/unsupported selected configuration, or the pending assignment gate. Read-only. |
| GET `/policies` | Paged policy identities. |
| POST `/policies` | Create normalized code and name. |
| GET `/policies/{id}/versions` | Paged history by descending revision. |
| POST `/policies/{id}/drafts` | Create blank draft or copy an explicitly identified College version. For a mutable source supply `sourceExpectedVersion`. |
| GET `/policy-drafts/{id}` | Load draft with configuration, display and dispositions. |
| PATCH `/policy-drafts/{id}` | Expected edit version, academic configuration replacement and/or separate display replacement. Omitted sections remain as stored. |
| POST `/policy-drafts/{id}/validate` | Validate the saved draft without mutation. Return structured issues and per-metric support. |

Draft writes acquire the existing College lock under READ_COMMITTED, lock/fence the matching version, persist one aggregate and audit in the same transaction. Audit excludes raw definitions and evidence text. The new module never writes academic, Student, Result, staging or assignment records.

## 6. Isolated verification and acceptance

Final focused command from `backend`:

```cmd
mvn -q -Dmaven.compiler.staleMillis=-1 -Dtest=ResultPolicyIntegrationTest "-Dresult.test.isolated-datadir=%TEMP%\acadlytic-71-8je4qyl3\data" test
```

**12/12 PASS, 0 failures, 0 errors and 0 skipped**, Maven exit 0, Surefire elapsed 50.64 seconds. MySQL 8.4.0 listened only on the temporary loopback port 33371. The test verified its datadir against the known temporary installation before it created separate scratch schemas. The populated V17 fixture upgraded through V18 and V19. The fresh schema migrated through V19 independently. Both V19 schemas contained 60 base tables and started with Hibernate validation enabled. A cross-College policy FK was rejected. Read-only information-schema inspection on the upgraded fixture confirmed primary, unique, FK and applicable CHECK constraints on the nine new tables. The published Curriculum and finalized enrollment Hall Ticket `0007` remained intact. The application also started on the isolated V17 fixture with both Results flags disabled, and Academic Year and Student list endpoints returned HTTP 200. No persistent datasource was queried or written. The temporary MySQL listener was shut down after verification.

| Acceptance case | Result | Evidence |
|---|---|---|
| AC-72-01 | PASS | Existing Academic and Student endpoints work even with missing Results setup. |
| AC-72-02 | PASS | Incomplete draft saves, resumes, copies at the expected source revision and stays unauthorized for staging. Validation does not advance the version. |
| AC-72-03 | PASS | Two grades share points. A normalized alias colliding with a grade is rejected without advancing the draft. |
| AC-72-04 | PASS | Inclusive overlap is rejected. A gap saves as incomplete. Complete non-overlapping bands support grade configuration. |
| AC-72-05 | PASS | Exact ten-place decimal round-trip. JSON number, exponent, excess precision and out-of-scale points rejected. |
| AC-72-06 | PASS | Configurable Viva and Project, independent non-credit handling, valid weighting and rejection of inconsistent weights. |
| AC-72-07 | PASS | Synthetic contradictory conversion is blocked while configured official percentage remains supported. Arbitrary script family and unknown rule parameters are rejected. |
| AC-72-08 | PASS | Display-only update preserves academic metric row ID and writes no rule. |
| AC-72-09 | PASS | Official grades save without points. Absent and withheld stay distinct. |
| Additional integrity | PASS | Cross-tenant 404, Super Admin and missing CSRF 403, Owner/Admin operations, stale and sealed 409, and rollback after an injected storage failure. |
| Manual acceptance, authoritative calculation and production cutover | NOT_EXECUTED | Outside Module 7.2 authorization. |

Early attempts exposed a Java import-name collision and a test harness that used a synthetic CSRF token incompatible with the SPA cookie handler. Compilation was corrected and the MockMvc tests now use the app-issued CSRF cookie and header. The final run also forced recompilation after an incremental class artifact interfered with an earlier attempt. No application security settings were changed. The existing Flyway dependency warned that it has not officially tested MySQL 8.4. The isolated migration and startup evidence above is from actual execution.

## 7. IG-07 guardrails

| Guardrail | Evidence and disposition |
|---|---|
| IG-07-01 | V1–V18 migration files preserved. |
| IG-07-02 | New migrations executed only on verified disposable MySQL; V17 remains persistent default. |
| IG-07-03 | Student ID generation and Hall Ticket rules preserved. |
| IG-07-04 | Explicit V18 authority/regulation references; no affiliation-derived authority. |
| IG-07-05 | Module 7.1 authority and identifier interval guards preserved. Module 7.2 validates tenant applicability and protects versions. |
| IG-07-06 | Reuses the existing College-first lock with version-row fence and draft-aggregate transaction. No Phase 06 lock ordering changed. |
| IG-07-07 | Tenant-qualified query and FK checks. |
| IG-07-08 | No authoritative academic results, attempts, recalculation or backlog writes. |
| IG-07-09 | Parser and resource profiling remain later work under DV-06-05. |
| IG-07-10 | Module 7.1 material evidence guards preserved. Draft source provenance and evidence state constrain each supported operation. |

## 8. Limitations, deferred findings and Module 7.3 dependencies

There is no activation, inheritance, assignment, impact preview, recalculation, staging, result entry/import, frontend or Phase 08–13 implementation. A proposed rule's evidence status and reference are configuration inputs, rather than independent university certification. The SPPU conversion remains blocked where evidence is contradictory, and actual university export verification remains 0/6. DV-06-05 parser profiling, DV-06-11 pre-deployment remediation and the existing deferred findings retain their approved dispositions. Formal manual acceptance remains deferred.

Module 7.3 can consume the policy references, exact versions, configuration dispositions and concurrency fence. It owns approval of material effective policies, impact review, version sealing as part of activation, assignments and protection of historical bindings. Module 7.3 requires separate owner authorization.
