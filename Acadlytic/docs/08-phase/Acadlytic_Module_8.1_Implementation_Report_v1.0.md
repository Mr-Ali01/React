# Acadlytic — Module 8.1: Validation Domain & Persistence Foundation Implementation Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.1 (Validation Domain & Persistence Foundation)  
**Status:** **MODULE 8.1 IMPLEMENTATION COMPLETE — UNIT & COMPILE VERIFIED; ISOLATED MYSQL V23 INTEGRATION PENDING OWNER DISPOSABLE DB STARTUP**

---

## 1. Implementation Summary & Created Files

Implemented the additive `V23` Phase 08 persistence foundation and durable validation outbox primitives without activating automatic validation workers or modifying `V1`–`V22`:
- `backend/src/main/resources/db/migration/V23__result_validation_foundation.sql`
- `backend/src/main/java/com/acadlytic/modules/results/dto/ResultValidationDtos.java`
- `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java`
- `backend/src/main/java/com/acadlytic/modules/results/service/ResultValidationOutboxService.java`
- `backend/src/test/java/com/acadlytic/modules/results/ResultValidationOutboxUnitTest.java`
- `backend/src/test/java/com/acadlytic/modules/results/ResultValidationFoundationIntegrationTest.java`

---

## 2. `V23` Schema, Constraints & Indexes (7 Additive Tables → 83 Expected Base Tables)

| Table | Responsibility | Key Constraints & Indexes |
|---|---|---|
| `result_validation_outbox` | Durable enqueue, claim, lease, retry, and superseding lifecycle | Unique `(college_id, candidate_id, partition_key, request_generation)`, `(college_id, dedup_key)`, `(college_id, idempotency_key)`; index `(status, next_attempt_at, lease_expires_at, id)` |
| `result_validation_run` | Immutable validation run bound to `(candidate_revision, correction_revision, request_generation, dependency_digest)` | Unique `(id, college_id, candidate_id, partition_key)`; FKs to `result_candidate`, `result_validation_outbox`, `result_policy_version` |
| `result_validation_issue` | Detailed issues (`BLOCKING`, `WARNING`, `INFORMATION`), `ADVISORY` vs `ACK_REQUIRED`, `warning_fingerprint` | Composite FK `(validation_run_id, college_id, candidate_id, partition_key)`; CHECK enforcing `warning_kind` & non-null `warning_fingerprint` on `WARNING` |
| `result_correction_revision` | Immutable correction header (`INDIVIDUAL`, `BULK_GRID`, `REIMPORT`, `MAPPING`) | Unique `(college_id, candidate_id, partition_key, correction_revision)` and `(college_id, idempotency_key)` |
| `result_correction_entry` | Effective observation overlay (`REPLACE`, `ADD`, `MAPPING_CORRECTION`, `EXCLUDE`, `CONFLICT_RECONCILE`) with `DECIMAL(24,10)` | Nullable `original_observation_id` (`ADD` requires `NULL`), `effective_observation_key`, `prior_correction_entry_id` (`IG-08-16`) |
| `result_warning_acknowledgment` | Append-only `ACTIVE`/`REVOKED` history | Generated `active_key` unique per `(college_id, active_key)` enforcing at most one `ACTIVE` ack per `(candidate_id, partition_key, warning_fingerprint)` (`IG-08-17`) |
| `result_partition_readiness` | Readiness head (`NOT_READY`, `READY_FOR_PROCESSING`, `STALE`) | Unique `(college_id, candidate_id, partition_key)`; composite FK to `result_validation_run` |

---

## 3. Outbox Request, Claim, Retry & Fencing Semantics
- **Transaction-Compatible Enqueue:** `ResultValidationOutboxService.enqueue` participates in the caller transaction (`REQUIRED`).
- **Repeated Requests & Deduplication (`IG-08-13`):** Automatic triggers deduplicate via `(college_id, dedup_key)`; `MANUAL_REVALIDATION` and `MANUAL_RETRY` append monotonic `request_generation` and supersede older `PENDING`/`PROCESSING` generations. Conflicting `idempotencyKey` payloads throw `409 VALIDATION_IDEMPOTENCY_CONFLICT`.
- **Atomic Claiming & Lease:** `claimBatch` caps claims at `MAX_CLAIM_BATCH = 20` using `FOR UPDATE SKIP LOCKED`, assigns a fresh `claim_token`, and sets `lease_expires_at = now + 120s` (reclaiming expired leases).
- **Fencing & Bounded Retries:** `completeClaimed` enforces `latestGeneration` (`VALIDATION_STALE_GENERATION`) and `claim_token` + active lease (`VALIDATION_CLAIM_FENCED`). `recordFailure` applies exponential backoff (`10s * 2^attempt`, capped at `300s`) and marks terminal `FAILED` at `MAX_ATTEMPTS = 5`.
- **Auto-Worker Disabled:** `app.results.validation.auto-worker.enabled` defaults to `false`; no `@Scheduled` worker is registered in Module 8.1.
- **Discovery (`IG-08-20`):** `findConfirmedPartitionsWithoutValidation` discovers existing confirmed `V21` partitions lacking Phase 08 validation entries.

---

## 4. Verification Results & Owner-Managed Disposable DB Requirements

| Check | Command | Outcome |
|---|---|---|
| Full backend main & test compile (`483` main, `92` test files) | `mvn -B test -Dtest=ResultValidationOutboxUnitTest` | **PASS** |
| `ResultValidationOutboxUnitTest` (`4` tests: auto-worker off, idempotency conflict, manual repeated revalidation, batch cap `20`, claim fencing, stale generation, bounded `FAILED` retry) | `mvn -B test -Dtest=ResultValidationOutboxUnitTest` | **PASS (4/4)** |
| `ResultValidationFoundationIntegrationTest` (V23 `83` tables, Hibernate `validate`, cross-tenant FK, live `SKIP LOCKED` & lease recovery) | `mvn -B test -Dtest=ResultValidationFoundationIntegrationTest -Dresult.test.isolated-datadir=...` | **NOT_EXECUTED** (no disposable MySQL 8.4.0 server running; starting/stopping MySQL prohibited) |

### Owner-Managed Disposable MySQL Startup Requirements (to execute `ResultValidationFoundationIntegrationTest`)
1. Start disposable MySQL `8.4.0` on `127.0.0.1:33371` with `--datadir=%TEMP%\acadlytic-71-81\data --lower-case-table-names=1 --log-bin-trust-function-creators=1`.
2. Run: `mvn -B test -Dtest=ResultValidationFoundationIntegrationTest -Dresult.test.isolated-datadir=%TEMP%\acadlytic-71-81\data`.

---

## 5. Persistent Database & Scope Confirmation
- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway V22** (`76` base tables).
- No Module `8.2` validation engine, correction APIs, frontend changes, Shared Dataset Stage 2 edits, Master Context edits, or Git operations were performed.
- Preserved all existing defect register items (`CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, SPPU blocker).
- **Readiness:** Ready for Owner review and isolated `ResultValidationFoundationIntegrationTest` execution / Module `8.2` authorization.
