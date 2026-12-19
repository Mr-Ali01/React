# Acadlytic — Module 9.1 Implementation Report v1.0

**Module:** 9.1 — Authoritative Result Domain & Persistence Foundation  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Status:** IMPLEMENTATION COMPLETE — PERSISTENCE FOUNDATION VERIFIED  
**Schema Baseline:** Persistent `V23` (`83` base tables) unchanged; Isolated `V24` (`98` base tables) verified on disposable MySQL `8.4.0` (`127.0.0.1:33371`)

---

## 1. Summary of Delivered Artifacts

| Artifact | Purpose |
|---|---|
| `backend/src/main/resources/db/migration/V24__result_processing_foundation.sql` | 15 additive InnoDB tables (`utf8mb4_0900_bin`), tenant-qualified composite FKs, `DECIMAL(24,10)` precision, `DATETIME(6)` UTC timestamps, circular `result_exam_attempt.effective_revision_id` FK added via `ALTER TABLE` without disabling FK checks. `V1`–`V23` untouched. |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultProcessingDtos.java` | Typed enums & immutable records using `ResultPolicyDtos.DecimalText` / `BigDecimal` and `java.time.Instant`. |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | `NamedParameterJdbcTemplate` persistence primitives for all 15 `V24` tables, including atomic lease reclaim (`tryReclaimExpiredRequest`) and claim-generation fencing (`finalizeProcessingRequestWithFencing`). |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultProcessingFoundationService.java` | Persistence-foundation service (`createOrReplayProcessingRequest`, `reclaimExpiredProcessingRequest`, `recordEffectiveSubjectContribution`) without premature Modules `9.2`–`9.6` business engines. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultProcessingFoundationIntegrationTest.java` | Focused integration test suite on disposable MySQL `8.4.0` (`127.0.0.1:33371`). |

---

## 2. Implemented 15-Table `V24` Architecture & Constraints

1. `result_policy_processing_rule` (`UNIQUE (college_id, policy_version_id)`, `state IN ('DRAFT','SEALED')`)
2. `result_processing_request` (`UNIQUE (college_id, idempotency_key)`, `claim_token`, `claim_generation`, `lease_expires_at`, `request_scope_json`, digests)
3. `result_exam_attempt` (`UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, exam_context_id)`, `UNIQUE (id, college_id, enrollment_id)`, deferred `fk_rea_effective_revision`)
4. `result_recalculation_run` (`UNIQUE (college_id, idempotency_key)`, nullable FK to `V20` `result_recalculation_intent(id)` preserving `CHECK (state='DEFERRED')`)
5. `result_authoritative_revision` (`UNIQUE (college_id, attempt_id, revision_number)`, `UNIQUE (id, college_id, attempt_id)`, self-FK `predecessor_revision_id`)
6. `result_processing_partition_outcome` (`UNIQUE (college_id, request_id, candidate_id, partition_key)`)
7. `result_revision_source_partition` (`UNIQUE (college_id, revision_id, candidate_id, partition_key)`, `NEW_PARTITION` vs `CARRIED_FORWARD_SNAPSHOT`)
8. `result_subject_outcome` (`UNIQUE (college_id, revision_id, canonical_curriculum_subject_id)`, independent `official_*`, `calculated_*`, `effective_*` marks, grades, grade points, assigned/earned/eligible credits, outcomes)
9. `result_component_outcome` (`UNIQUE (college_id, subject_outcome_id, component_code)`)
10. `result_effective_contribution` (**`DV-08-11`**: `UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id)` + composite FKs to `result_exam_attempt`, `result_authoritative_revision`, `result_subject_outcome`, `student_enrollments`, `semesters`)
11. `result_semester_aggregate` (`UNIQUE (college_id, revision_id, metric_code)`)
12. `result_effective_semester_aggregate` (`UNIQUE (college_id, enrollment_id, curriculum_id, semester_id, metric_code)` + composite FK)
13. `result_cumulative_aggregate` (`UNIQUE (college_id, enrollment_id, curriculum_id, up_to_semester_id, snapshot_seq, metric_code)`)
14. `result_effective_cumulative_aggregate` (`UNIQUE (college_id, enrollment_id, curriculum_id, up_to_semester_id, metric_code)` + composite FK)
15. `result_discrepancy_review` (separate from Phase 08 `result_warning_acknowledgment`)

---

## 3. `OBS-09-01`–`07`, `IG-09-17`–`23`, `DV-08-11` & Research Traceability

- **`OBS-09-01` & `IG-09-18`/`IG-09-23`:** `result_processing_request` + `result_processing_partition_outcome` persist request scope, digests, `claim_token`, `claim_generation`, and `lease_expires_at`, verified by atomic reclaim and stale-generation fencing rejection.
- **`OBS-09-02`:** `result_revision_source_partition` supports multiple confirmed partitions per attempt (`NEW_PARTITION` & `CARRIED_FORWARD_SNAPSHOT`).
- **`OBS-09-03`, `DV-08-11` & `IG-09-19`:** `result_effective_contribution` enforces canonical academic requirement uniqueness and composite FKs across College, enrollment, Curriculum, Semester, attempt, revision, and Subject outcome (verified by `DataIntegrityViolationException` tests).
- **`OBS-09-04` & `IG-09-22`:** Separate `official_*`, `calculated_*`, and `effective_*` columns across Subject/component/aggregate tables plus `result_discrepancy_review`.
- **`OBS-09-05` & `IG-09-20`:** Pointer tables `result_effective_semester_aggregate` and `result_effective_cumulative_aggregate` enforce DB-level metric/scope uniqueness.
- **`OBS-09-06` & `IG-09-21`:** `result_recalculation_run` preserves `V20` `result_recalculation_intent` untouched (`CHECK (state='DEFERRED')`) and enforces `reason` + `impact_digest`. Note: `result_recalculation_intent` in `V20` lacks `UNIQUE (id, college_id)`, so `result_recalculation_run.intent_id` references `result_recalculation_intent(id)` with tenant parity enforced in service logic.
- **`OBS-09-07` & `IG-09-17`:** `result_policy_processing_rule` adds versioned `DRAFT`/`SEALED` processing rules without modifying `V19`; Phase 09 feature gates remain disabled (`false`) and `V23` startup compatibility with Phase 07–08 enabled is verified.
- **Preserved Research Baseline:** `BD-09-01`, `04`, `07`, `08`, `12`, `14`, `15`, `17`, `22`, `23`; `IG-09-01`–`23`; `RC-12`, `13`, `15`, `16`, `21`, `23`; `RI-05`, `14`, `16`, `21`–`23`, `25`; `RA-04`–`07`, `09`, `11`, `12`.

---

## 4. Verification Evidence (Persistence-Level Only)

- **Datasource:** Disposable MySQL `8.4.0` on `127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`. Persistent `127.0.0.1:3306/acadlytic` (`V23`, `83` tables) untouched.
- **Command:** `mvn -B -Dtest=ResultProcessingFoundationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`
  - **Result:** **4 / 4 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `1m 10s`):
    1. `schemaVerification_98TablesFreshAndUpgraded_andPreservesPhase0708Data` — Fresh `V1`–`V24` (`98` tables) & Populated `V23 -> V24` (`98` tables), Hibernate `ddl-auto=validate` PASS, leading-zero Hall Ticket `'001234'` & Phase 07 receipt preserved.
    2. `v23FeatureDisabledCompatibility_startsCleanlyWithPhase0708Enabled` — Spring Boot context starts cleanly on `V23` with Phase 07–08 enabled and Phase 09 disabled.
    3. `requestIdempotency_leaseFencing_andExactTimestamps` — Identical replay, payload-digest mismatch `409`, `claim_generation` reclaim (`1 -> 2`), and stale generation fencing.
    4. `tenantAndCompositeRelationshipRejection_andDv0811DuplicateContributionPrevention` — Cross-college FK rejection, `DV-08-11` duplicate canonical contribution rejection, cross-attempt/revision composite FK rejection, atomic rollback of `result_subject_outcome`, exact `82.125` decimal round trip, and `result_effective_semester_aggregate` uniqueness.
- **Essential Regression Command:** `mvn -B -Dtest=ResultValidationOutboxUnitTest test`
  - **Result:** **4 / 4 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `10.057s`).

---

## 5. Deferred Scope & Module 9.2 Readiness

- **Persistence-Level Only:** Business execution engines (Module `9.2` Subject/Component Calculation, `9.4` Effective Attempt Selection, `9.3` Semester/Cumulative Calculation, `9.5` Orchestration, `9.6` Revision & Recalculation, `9.7` Frontend, `9.8` Stage 3 Dataset) remain intentionally unimplemented.
- **Module 9.2 Readiness:** **READY** for separate Module `9.2` authorization.
