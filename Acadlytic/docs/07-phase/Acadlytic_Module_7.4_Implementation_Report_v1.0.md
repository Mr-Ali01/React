# Acadlytic Module 7.4 Implementation Report v1.0

**MODULE 7.4 IMPLEMENTATION COMPLETE — PENDING OWNER TECHNICAL REVIEW & APPROVAL**

## 1. Existing project handover and inspected implementation baseline

Acadlytic is an existing multi-tenant academic intelligence SaaS platform (Java 21, Spring Boot, Spring Security, MySQL 8.4.0, Flyway, JPA/Hibernate, and JDBC repositories). Before implementing Module 7.4, the repository baseline was inspected:

- **Persistent Flyway target:** `V17` (`application.yml`, 44 base tables).
- **Modules 7.1–7.3:** Preserved in `backend/src/main/java/com/acadlytic/modules/results/` and `V18__result_domain_foundation.sql`, `V19__result_policy_configuration.sql`, and `V20__result_policy_governance.sql` (66 base tables at V20).
- **Corrected Module 7.3 contract:** `PolicyAssignmentService.resolveExam(...)` and `ResultPolicyImpactService` were preserved without modification and reused directly for exact-scope and historical policy binding.
- **Private storage & tenant locking:** Existing `DocumentStorageService` (`LocalFileSystemDocumentStorageService`) and `AcademicTenantSupport` (`requireLockedEligibleCollege()`, `requireEligibleCollegeForRead()`, `recordAudit(...)`) were reused.

## 2. Implementation summary and changed files

Module 7.4 implements the shared Result Staging Foundation consumed by future Modules 7.5 (Bulk Result Import) and 7.6 (Individual Manual Result Entry), without creating authoritative attempts, processed Result revisions, calculations, Student promotions, or backlog records.

| File | Action | Responsibility |
|---|---|---|
| `backend/src/main/resources/db/migration/V21__result_staging_foundation.sql` | Created | Additive V21 schema (7 staging tables, tenant-qualified FKs, constraints, indexes) |
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Modified | Added 7 Module 7.4 audit event types |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultStagingDtos.java` | Created | Common source, candidate, revision, observation, issue, confirmation, retention, and hold DTOs |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultStagingRepository.java` | Created | Tenant-qualified JDBC persistence, UTC `DATETIME(6)` handling, optimistic concurrency, and lookup queries |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultRetentionService.java` | Created | Retention expiry calculation, private source download, Owner-controlled evidence holds, and gated cleanup |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultStagingService.java` | Created | Shared staging pipeline, context/policy resolution, decimal/issue/duplicate checks, and idempotent confirmation |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultCandidateController.java` | Created | Feature-gated REST endpoints under `/api/v1/college/results` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultStagingIntegrationTest.java` | Created | Isolated MySQL 8.4.0 integration suite covering migrations, security, and AC-74-01–10 |

## 3. Actual V21 migration structures, constraints and schema totals

`V21__result_staging_foundation.sql` adds **7 tables**, bringing the isolated V21 schema total from 66 to **73 base tables** (InnoDB, `utf8mb4_0900_bin`), with no `ON DELETE CASCADE` from academic tables and no seed data:

| Table | Purpose | Key constraints & indexes |
|---|---|---|
| `result_source` | Source identity, provenance, private `storage_key`, `file_digest`, retention metadata | `UNIQUE (id, college_id)`, `idx_rs_digest`, `idx_rs_retention`, `idx_rs_history`, `CHECK` on `source_kind`, `source_status`, `retention_class` |
| `result_candidate` | Common candidate lifecycle head, academic references, `provisional_key`, optimistic `version` | `UNIQUE (id, college_id)`, `idx_rc_tenant_state`, `idx_rc_provisional`, `idx_rc_source`, `idx_rc_expiry`, tenant-qualified FKs to enrollments/students/courses/batches/curricula/semesters/years/authorities/regulations/scopes/exams/releases/policies |
| `result_candidate_revision` | Immutable revision snapshots (`context_json`, `policy_binding_json`, `raw_payload_json`, `normalized_payload_json`, `frozen`) | `UNIQUE (id, college_id)`, `UNIQUE (college_id, candidate_id, revision_number)`, `UNIQUE (id, college_id, candidate_id)` |
| `result_observation` | Typed Subject/component/aggregate observations with `DECIMAL(24,10)` normalized values and raw tokens | `UNIQUE (id, college_id)`, `idx_ro_revision`, `idx_ro_scope`, `CHECK` on `observation_scope`, `unit_type`, `raw_value_type`, `value_disposition` |
| `result_issue` | Preliminary issues with `severity`, `blocking_stage`, `affected_scope`, and `source_coordinate` | `UNIQUE (id, college_id)`, `idx_ri_candidate`, `idx_ri_partition` |
| `result_confirmation_receipt` | Idempotent confirmation and partition outcome receipts | `UNIQUE (college_id, candidate_revision_id, partition_key)`, `UNIQUE (college_id, idempotency_key, partition_key)`, `idx_rcr_candidate` |
| `result_evidence_hold` | Owner-controlled retention holds with optimistic `version` | `UNIQUE (id, college_id)`, `idx_reh_source`, `CHECK (hold_status IN ('ACTIVE', 'RELEASED'))` |

## 4. Common source, candidate, revision and observation contracts

- `SourceRegistrationCommand` supports both `FILE` (private `DocumentStorageService` storage + SHA-256 `fileDigest`) and `MANUAL` origins, capturing `mappingVersion`, `mappingDigest`, `retentionClass`, `failedParse`, and metadata.
- `CandidateStageCommand` provides one versioned input contract for future import and manual adapters. Pre-confirmation edits increment `current_revision` and require `expectedVersion`; `CONFIRMED` candidates cannot be overwritten (`RESULT_CANDIDATE_CONFIRMED_IMMUTABLE`).
- `ObservationInput` / `ObservationView` preserve `rawToken`, `rawValueType`, `valueDisposition`, and `sourceCoordinate` separately from `normalizedDecimal`, `normalizedMaxDecimal`, `normalizedText`, credit fields (`assignedCredits`, `earnedCredits`, `eligibleCredits`), and `derivedIntent`.
- All decimal values use `ResultPolicyDtos.DecimalText` (plain decimal JSON strings, exact `BigDecimal`, `DECIMAL(24,10)`). Missing/blank/absent/withheld/unmapped/unknown dispositions are never coerced to `0`.

## 5. Academic context and exact historical policy binding

- `ResultStagingService.resolveAcademicContext(...)` validates `student_enrollments` (excluding `DRAFT`), `result_exam_context`, `result_publication_release`, matching `batch_id`/`curriculum_id`, and `student_semester_enrollments` historical placement without fabricating Students, enrollments, allocations, or Senior Entry placements.
- Policy resolution delegates directly to `PolicyAssignmentService.resolveExam(examContextId, establishedBinding)`, preserving Module 7.3's exact-scope, forward-vs-historical applicability, and binding validation.

## 6. Preliminary issues, duplicate review and confirmation gates

- Issues distinguish `blockingStage`: `CONFIRMATION` (blocks affected partition or all partitions if `SHARED`/`GLOBAL`), `PHASE_08_VALIDATION` (allows safe staging confirmation with explicit unresolved issue for Phase 08), and `NONE` (informational/warning).
- `provisional_key` indexes candidates for reviewable comparison (`PROVISIONAL_ACADEMIC_DUPLICATE` and `CONFLICTING_PROVISIONAL_OBSERVATIONS`) without overwriting existing candidates or enforcing Phase 09 authoritative attempt uniqueness.

## 7. Partial staging, idempotency, concurrency and rollback behavior

- `ResultStagingService.confirmCandidate(...)` runs under `AcademicTenantSupport.requireLockedEligibleCollege()` (`READ_COMMITTED` + College-first pessimistic lock), verifies `expectedVersion`, `expectedRevision`, and `previewDigest`, and re-verifies `PolicyAssignmentService.resolveExam(...)` and `dependencyDigest` under the write lock.
- Mixed contexts confirm eligible partitions and mark unselected partitions `SKIPPED`; any `SHARED` blocker blocks all partitions; if zero partitions are eligible, `RESULT_CONFIRMATION_BLOCKED` (`409 Conflict`) is thrown and the transaction rolls back.
- Idempotency is enforced via `requestDigest` + `UNIQUE (college_id, idempotency_key, partition_key)` and concurrent duplicate confirmation is prevented via `UNIQUE (college_id, candidate_revision_id, partition_key)`.

## 8. Private storage, retention and hold safeguards

- Retention classes: `TEMP_PREVIEW` (7 days inactivity), `FAILED_PARSE` (7 days from failure), `MANUAL_DRAFT` (30 days inactivity), `CONFIRMED_SOURCE` (minimum 365 days).
- Read endpoints (`GET /candidates`, `GET /candidates/{id}`, `GET /candidates/{id}/issues`, `GET /candidates/{id}/receipts`, `GET /sources/{id}/download`) never extend retention.
- `GET /sources/{id}/download` streams private bytes through `DocumentStorageService.loadAsResource(...)` with `Content-Disposition: attachment` and `X-Content-Type-Options: nosniff`.
- `POST /sources/{id}/holds` is restricted to `COLLEGE_OWNER`.
- `ResultRetentionService.runRetentionCleanup(...)` is gated by `app.results.staging.retention-cleanup.enabled` (`false` by default) and skips held sources and confirmed candidates while preserving durable metadata after purging expired temporary bytes.

## 9. AC-74-01–10 verification matrix

| ID | Description | Status | Observed verification |
|---|---|---|---|
| AC-74-01 | File/manual parity with distinct provenance | PASS | `ac74_01And02_fileAndManualParityAndPreviewHasNoAuthoritativeSideEffects` |
| AC-74-02 | Preview has no authoritative writes; reads do not extend retention | PASS | `ac74_01And02_fileAndManualParityAndPreviewHasNoAuthoritativeSideEffects` |
| AC-74-03 | Unresolved mandatory identity/policy blocks confirmation, retains review | PASS | `ac74_03And04_unresolvedIdentityBlocksConfirmationWhilePermittedIncompleteStages` |
| AC-74-04 | Permitted incomplete numerical field stages with Phase 08 issue; exact `BigDecimal` | PASS | `ac74_03And04_unresolvedIdentityBlocksConfirmationWhilePermittedIncompleteStages` |
| AC-74-05 | Concurrent/repeated confirmation idempotency | PASS | `ac74_05And06_idempotentConfirmationConcurrentRetryAndStaleRevision` |
| AC-74-06 | Stale revision/digest/dependency invalidates confirmation; confirmed revision immutable | PASS | `ac74_05And06_idempotentConfirmationConcurrentRetryAndStaleRevision` |
| AC-74-07 | Same provisional academic identity with differing values creates conflict review without overwrite | PASS | `ac74_07_provisionalDuplicateWithConflictingValuesProducesReviewWarning` |
| AC-74-08 | Retention expiry and holds protect durable evidence | PASS | `ac74_08And09_retentionHoldsCleanupAndPrivateSourceAccess` |
| AC-74-09 | Unauthorized/cross-tenant source access & non-owner hold denied server-side | PASS | `ac74_08And09_retentionHoldsCleanupAndPrivateSourceAccess` |
| AC-74-10 | Mixed contexts confirm eligible partitions only; shared/partition blockers respected | PASS | `ac74_10_mixedContextsPartialConfirmationAndSharedBlocker` |

## 10. Exact isolated test commands and observed results

Executed against an isolated temporary MySQL 8.4.0 daemon (`127.0.0.1:33371`, `--datadir=%TEMP%\acadlytic-71-8je4qyl3\data`), stopped after verification:

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultStagingIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```

- **Result:** `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0` (Time elapsed: 60.10 s, BUILD SUCCESS).

Regression verification of Module 7.3 on the same isolated MySQL 8.4.0 instance:

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultGovernanceIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```

- **Result:** `Tests run: 12, Failures: 0, Errors: 0, Skipped: 0` (BUILD SUCCESS).

Unexecuted scope:
- Full backend/frontend test suites, browser automation, persistent database cutover, and Modules 7.5–7.7: `NOT_EXECUTED` (outside Module 7.4 scope).

## 11. Fresh/upgrade migration evidence and existing-data preservation

- Both an empty schema migrated directly through V21 and a populated V17 fixture upgraded through V18–V21 produced **73 base tables** and passed `--spring.jpa.hibernate.ddl-auto=validate`.
- Legacy `student_enrollments` (`hall_ticket_number = '0007'`) and `curricula` (`status = 'PUBLISHED'`) were preserved intact.

## 12. V17 feature-disabled compatibility

- With `--app.results.staging.enabled=false` (and references/policies/governance disabled) on V17, `resultCandidateController` and `collegeResultGovernanceController` beans were not registered, and `/api/v1/college/academic-years` and `/api/v1/college/students` returned `200 OK`.

## 13. IG-07-01–10 compliance

- University-independent design preserved; no SPPU/OU hardcoded assumptions.
- Tenant isolation, session/CSRF, College-first write locking, server-side role authorization, and non-PII operational audit logging enforced.
- Exact `BigDecimal` / `DecimalText` contract enforced; no silent `0` coercion.
- No authoritative attempt, calculation, promotion, or backlog writes introduced.
- Persistent Flyway target remains `V17`; Master Context untouched; no unauthorized git commit/push performed.

## 14. Remaining limitations and Module 7.5 dependency readiness

- Actual university export compatibility remains **0/6**, SPPU conversion contradiction remains blocked, and DV-06-05 parser resource verification and DV-06-11 pre-deployment remediation remain required in their respective scopes.
- Module 7.4's shared staging service (`ResultStagingService`), retention service (`ResultRetentionService`), and V21 tables are ready for Module 7.5 (Excel/CSV parser and mapping adapter) and Module 7.6 (individual manual entry adapter) without introducing duplicate staging schemas.
