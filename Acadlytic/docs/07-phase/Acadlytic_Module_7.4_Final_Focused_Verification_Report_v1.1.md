# Acadlytic Module 7.4 Final Focused Verification Report v1.1

**MODULE 7.4 FINAL FOCUSED VERIFICATION COMPLETE — READY FOR OWNER APPROVAL**

## 1. Summary of observations

| Observation | Status | Root finding & resolution |
|---|---|---|
| `OBS-74-01` — Partial confirmation continuation | **CORRECTED** | Previously, `result_confirmation_receipt` had `UNIQUE (college_id, candidate_revision_id, partition_key)`, which caused `SKIPPED`/`BLOCKED` receipt rows to consume the uniqueness boundary, and `result_candidate.lifecycle_state` transitioned directly to `CONFIRMED`, blocking successor revisions for remaining unconfirmed partitions. Corrected V21, `ResultStagingDtos`, `ResultStagingRepository`, and `ResultStagingService` so `PARTIALLY_CONFIRMED` candidates remain continuable (both on the same revision for initially skipped eligible partitions and via successor revisions for fixed blocked partitions), while `UNIQUE (college_id, candidate_id, confirmed_partition_key)` (generated only when `outcome = 'CONFIRMED'`) and `verifyConfirmedPartitionsUnchanged(...)` keep previously confirmed partitions immutable and prevent double confirmation. |
| `OBS-74-02` — Whole-request idempotency | **CORRECTED** | Previously, `result_confirmation_receipt` enforced `UNIQUE (college_id, idempotency_key, partition_key)` and `requestDigest` omitted `expectedVersion`. Added `is_primary_receipt` + generated `primary_idempotency_key` with `UNIQUE (college_id, primary_idempotency_key)` so whole-request idempotency is enforced at the database level as well as in `ResultStagingService.confirmCandidate(...)` (with `expectedVersion` included in `requestDigest`). |
| `OBS-74-03` — Independent mixed academic contexts | **CORRECTED** | Previously, `ObservationInput` did not carry per-partition `examContextId`, `publicationReleaseId`, or `establishedBinding`, so a single candidate assumed one head `examContextId` and emitted a `SHARED` blocker when head `examContextId` was null. Added optional per-observation `examContextId`, `publicationReleaseId`, and `establishedBinding` (with backward-compatible constructor), per-partition context & policy resolution (`partitionContexts` persisted in `context_json` and re-verified in `reverifyDependencies`), and partition-scoped blockers so an unresolved partition does not block independent eligible partitions. |

## 2. Minimal corrections applied

1. [V21__result_staging_foundation.sql](file:///C:/React/Acadlytic/backend/src/main/resources/db/migration/V21__result_staging_foundation.sql)
   - Added `'PARTIALLY_CONFIRMED'` to `result_candidate.lifecycle_state` `CHECK`.
   - Added `is_primary_receipt`, generated `primary_idempotency_key` (`UNIQUE (college_id, primary_idempotency_key)`), and generated `confirmed_partition_key` (`UNIQUE (college_id, candidate_id, confirmed_partition_key)`) on `result_confirmation_receipt`.
2. [ResultStagingDtos.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/dto/ResultStagingDtos.java)
   - Added `PARTIALLY_CONFIRMED` to `CandidateState`.
   - Added optional `examContextId`, `publicationReleaseId`, and `establishedBinding` to `ObservationInput` while preserving the existing 19-argument constructor.
3. [ResultStagingRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/repository/ResultStagingRepository.java)
   - Allowed `PARTIALLY_CONFIRMED` in `updateCandidateHead(...)` and `markCandidateConfirmed(...)`.
   - Added `findConfirmedPartitions(long collegeId, long candidateId)`.
   - Updated `insertReceipt(...)` and `findReceiptsByIdempotencyKey(...)` for `is_primary_receipt`.
4. [ResultStagingService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/service/ResultStagingService.java)
   - Added `verifyConfirmedPartitionsUnchanged(...)` for successor revisions on `PARTIALLY_CONFIRMED` candidates.
   - Included `expectedVersion` in `requestDigest` and skipped already-confirmed partitions on continuation.
   - Added `resolvePartitionContext(...)` and per-partition dependency re-verification in `reverifyDependencies(...)` and `computeDependencyDigest(...)`.
5. [ResultStagingIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultStagingIntegrationTest.java)
   - Added `obs74_01_partialConfirmationContinuationAndImmutability`, `obs74_02_wholeRequestIdempotencyAcrossPartitionsAndDbConstraints`, and `obs74_03_independentMixedAcademicContextsAndDistinctPolicies`.

## 3. Focused verification on isolated MySQL 8.4.0

Executed against a disposable isolated MySQL 8.4.0 daemon (`127.0.0.1:33371`, `--datadir=%TEMP%\acadlytic-71-8je4qyl3\data`, stopped after verification):

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultStagingIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```

- **Result:** **10/10 passed** (`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, Time elapsed: 103.8 s, `BUILD SUCCESS`).
  - `bothMigrationPathsPreserveLegacyAndV21Schema` — PASS (73 base tables, Hibernate `validate`, V17 legacy preservation & V17 feature-disabled compatibility)
  - `ac74_01And02_fileAndManualParityAndPreviewHasNoAuthoritativeSideEffects` — PASS
  - `ac74_03And04_unresolvedIdentityBlocksConfirmationWhilePermittedIncompleteStages` — PASS
  - `ac74_05And06_idempotentConfirmationConcurrentRetryAndStaleRevision` — PASS
  - `ac74_07_provisionalDuplicateWithConflictingValuesProducesReviewWarning` — PASS
  - `ac74_08And09_retentionHoldsCleanupAndPrivateSourceAccess` — PASS
  - `ac74_10_mixedContextsPartialConfirmationAndSharedBlocker` — PASS
  - `obs74_01_partialConfirmationContinuationAndImmutability` — PASS
  - `obs74_02_wholeRequestIdempotencyAcrossPartitionsAndDbConstraints` — PASS
  - `obs74_03_independentMixedAcademicContextsAndDistinctPolicies` — PASS

## 4. Guardrail confirmation

- V1–V20 migrations preserved; persistent Flyway target remains `V17`.
- No persistent database cutover, Master Context modification, Git commit/push, frontend work, or Module 7.5 implementation performed.
