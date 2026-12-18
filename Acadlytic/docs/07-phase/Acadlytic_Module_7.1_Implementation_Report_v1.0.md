# Acadlytic Module 7.1 Result Domain Foundation Implementation Report v1.0

## 1. Implementation summary

Module 7.1 adds tenant-scoped Results reference data under `com.acadlytic.modules.results`. It configures Academic Authority independently of College affiliation, binds effective regulation to academic scope, records issuer-scoped external identifiers and directional Subject equivalence, and resolves historical placement and allocations for examination contexts. Publication declarations preserve coverage and source evidence independently of the examination. The implementation stops at references and read-only resolution.

The starting HEAD was `f83cf276d3f3c0dfc11767d3bd71352aab743fad`. The repository ended at V17 before this work. Existing untracked documents and sibling-project files were preserved. Phase 07 decisions and Module 7.1 boundaries follow the [Final Functional Specification](Acadlytic_Phase_07_Final_Functional_Specification_v1.0.md) and [Technical Implementation Plan](Acadlytic_Phase_07_Consolidated_Technical_Implementation_Plan_v1.0.md).

## 2. Created and modified files

| File | Change |
|---|---|
| `backend/src/main/resources/db/migration/V18__result_domain_foundation.sql` | Seven Results reference tables and one tenant-qualified index on existing Curriculum assignments |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultReferenceDtos.java` | Validated commands, typed resolution and pagination, strict textual identifier deserialization |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultReferenceRepository.java` | Tenant-qualified JDBC references, bounded lists, versioned interval closure and decimal string serialization |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultReferenceService.java` | Effective scope, controlled supersession, historical resolution, permissions, transactions and audit |
| `backend/src/main/java/com/acadlytic/modules/results/controller/CollegeResultReferenceController.java` | College reference API |
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `RESULT_REFERENCE_CREATED` for committed reference creation and successor records |
| `backend/src/test/java/com/acadlytic/modules/results/ResultReferenceIntegrationTest.java` | Focused MySQL integration and schema verification |
| This report | Implementation and evidence |

## 3. Migration

| Table | Responsibility |
|---|---|
| `result_authority` | College-owned code, classification and source evidence |
| `result_regulation` | Immutable coded revisions under an Authority |
| `result_authority_scope` | Effective regulation by Course, optional pinned Curriculum, Batch and examination Academic Year, with successor links |
| `result_external_identifier` | Issuer, typed namespace, finalized enrollment, optional exam context, exact textual token, historical alias flag and inclusive validity |
| `result_subject_equivalence` | Tenant-qualified directional source and target assignment plus scope, evidence and validity |
| `result_exam_context` | Pinned scope, Batch, historical Curriculum/Semester, examination year, session, date and type |
| `result_publication_release` | Unique release code per examination, optional predecessor within the same exam, declared partial/full coverage and provenance |

V18 adds `(id,college_id)` uniqueness on `curriculum_subjects` to enforce both equivalence FKs. No historical row backfill. V1–V17 and `FLYWAY_TARGET:17` remain unchanged. The new controller is disabled by default with `app.results.references.enabled`. Enable it only against a separately authorized V18 environment. Module 7.1 uses JDBC for new tables, so Hibernate validation covers existing mappings and focused SQL tests cover the Results schema.

## 4. API contracts

Base `/api/v1/college/results`. List responses contain `items`, `page`, `size` and `totalElements`; size is 1–100. Create returns HTTP 201 with the reference, ID and version. Dates are date-only. External tokens must be JSON strings. Historical decimal snapshots are returned as decimal strings.

| Routes relative to base | Operation and permissions |
|---|---|
| GET/POST `/authorities`, `/regulations` | Owner/Admin read. Owner creates evidence-backed authority or regulation revision. |
| GET/POST `/authority-scopes` | Owner/Admin read. Owner creates or supersedes a scope with `supersedesId` and `expectedVersion`; competing effective scopes are rejected. |
| GET/POST `/external-identifiers` | Owner/Admin read. Owner registers issuer/context-specific text or dated alias, or adds an evidence-backed successor with the expected version. Namespaces can represent PRN, Seat Number and Enrollment Number. |
| GET/POST `/subject-equivalences` | Owner/Admin read. Owner declares an evidenced one-way mapping between Course assignments. Similar code or name has no matching effect. |
| GET/POST `/exam-contexts` | Owner/Admin list/create regular, supplementary, backlog or improvement context. Exactly one scope must resolve; Semester comes from the pinned Curriculum. |
| GET/POST `/exam-contexts/{id}/releases` | Owner/Admin list/create dated coverage declarations. A predecessor must be in the same examination context. |
| GET `/enrollment-options` | Owner/Admin list finalized enrollments in an exam Batch; optional exact Student ID or Hall Ticket query and historical placement flag. |
| POST `/scope-resolution` | Owner/Admin resolve a Course/date scope or an examination with optional enrollment or typed identifier and Subject assignment. Returns explicit status, applicable authority/regulation, enrollment, placement and actual historical allocations when available. No writes. |

Domain errors use the existing application exception contract. Invalid relationships return 400, inaccessible tenant references 404, disallowed operations 403, and overlaps, stale versions or duplicates 409. Unresolved or ambiguous lookup states are explicit response dispositions. The feature exposes no tenant Result mutation to Super Admin.

## 5. Security, concurrency and compatibility

Reference mutations acquire the existing eligible College write lock first under READ_COMMITTED, then check tenant-qualified references and current intervals. Unique keys and restrictive composite FKs protect identity and tenant boundaries; the serialized service check handles nullable wildcard scope and date intersections. Scope supersession is blocked if it would invalidate an existing exam or equivalence. Closing a predecessor, inserting the successor and auditing occur in one transaction with a version check. Audit records actor and reference identity via the existing tenant audit helper and excludes raw identifiers. Existing session, CSRF and operation-role patterns apply.

The historical resolver reads placement and allocation snapshots, including previously promoted placements, with the pinned Curriculum. A later supplementary examination can resolve an earlier placement without using the Student’s current Semester. A missing earlier placement, including the Senior Entry fixture, stays unresolved. Directional equivalents map only to an actual allocation. No Student, enrollment, Subject, Curriculum, attempt, processed Result or backlog record is created by these operations.

Source inspection confirmed College-first locking in AcademicTenantSupport and its use in Phase 06 admission, import execution, promotion, lifecycle and Subject allocation. The test exercises database contention on that shared College row with a Results mutation. It does not execute all Phase 06 writer services concurrently.

## 6. Focused verification

**8/8 PASS, 0 failures, 0 errors, 0 skipped.** Final command used `mvn -q -Dtest=ResultReferenceIntegrationTest` with `result.test.isolated-datadir` set to the dedicated test directory. Maven exited 0. The final Surefire report recorded 37.56 seconds. Both isolated schemas reported Flyway V18 successful and 51 base tables. Hibernate schema validation completed for both paths.

| Test evidence | Result |
|---|---|
| Fresh schema and populated V17 upgrade, JPA validation and preserved V17 fixture records | PASS |
| Independent authority, unresolved scope before configuration, dated matching and conflicting scope rejection | PASS |
| Owner-only governance, cross-tenant references, Admin exam/release creation and Super Admin rejection under the tenant fixture | PASS |
| Leading-zero textual identity, numeric JSON token rejection, historical alias, overlap, ambiguity and stale correction guard | PASS |
| Supplementary examination, partial release lineage, historical Subject allocation, directional equivalence and absent Senior Entry placement | PASS |
| Results write waits on the College lock and completes after release | PASS |

The temporary MySQL listener was shut down after verification.

Initial focused attempts caught a test compilation ambiguity and a missing whitespace boundary in the predecessor SQL update. Both were corrected before the final rerun. Docker was unavailable, so verification used isolated MySQL 8.4.0 on loopback port 33371 with a dedicated temporary datadir verified before any test migration. Separate schemas exercised V17 with Student/academic fixtures upgraded to V18 and fresh migration through V18. Flyway warned that its bundled version has not officially tested MySQL 8.4, despite both isolated paths completing. No persistent target was accessed, and no consolidated backend or manual acceptance run was performed.

## 7. Guardrail compliance

| Guardrail | Implementation and verification |
|---|---|
| IG-07-01 | V1–V17 untouched. |
| IG-07-02 | V18 verification isolated. Persistent Flyway default remains V17. |
| IG-07-03 | Hall Ticket and Student ID logic untouched. V17 fixture retained its leading-zero Hall Ticket. |
| IG-07-04 | Authority resolved only from explicit effective configuration. No affiliation lookup drives the resolver. |
| IG-07-05 | Effective overlap, original external evidence, ambiguity and stale supersession guards at service boundary. |
| IG-07-06 | Shared College-first lock inspected and database contention exercised. |
| IG-07-07 | Tenant-qualified lookups and database composite FKs; cross-tenant rejection exercised. |
| IG-07-08 | Schema and API limited to reference data. No authoritative result, attempt, calculation or backlog structures. |
| IG-07-09 | Parser stays out of scope. DV-06-05 remains a future import engineering gate and DV-06-11 a deployment requirement. |
| IG-07-10 | Material authority, identifier and equivalence commands require evidence and Owner authorization. |

## 8. Remaining limitations and Module 7.2 readiness

Release coverage is a declared, evidence-linked scope at context level. Phase 07.1 does not assess completeness or effective academic outcomes. External identifier matching uses textual, case-sensitive comparison after trimming boundary whitespace. Issuer-specific normalization and official institution compatibility need representative evidence. Actual bulk export verification remains 0/6. The SPPU contradiction remains blocked for the later policy module. No frontend, policy library, common staging, import or manual result entry was implemented.

The focused suite exercises service authorization and SQL persistence with tenant and principal fixtures. It does not run full HTTP/session integration or manual acceptance. The API is gated off on the existing V17 runtime. Module 7.2 remains subject to owner review and separate implementation authorization.
