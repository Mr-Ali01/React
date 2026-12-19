# Acadlytic — Module 9.1 Final Focused Verification Report v1.1

**Module:** 9.1 — Authoritative Result Domain & Persistence Foundation  
**Date:** 2026-12-19  
**Repository:** `C:\React\Acadlytic`  
**Verdict:** **VERIFIED & READY FOR MODULE 9.1 OWNER APPROVAL**  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` remains untouched at `V23` (`83` tables); Disposable MySQL `8.4.0` (`127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`) verified at `V24` (`98` tables).

---

## 1. Individual `OBS-91-01`–`05` Disposition Matrix

| Obs ID | Finding & Requirement | Disposition | Code / Constraint & Test Evidence |
|---|---|---|---|
| **`OBS-91-01`** | Corrected `V20` `result_recalculation_intent` FK; reject cross-tenant intent linkage; `V1`–`V23` immutable | **CORRECTED & VERIFIED** | `V20` `result_recalculation_intent` lacks `UNIQUE (id, college_id)`, so `V24` `result_recalculation_run.intent_id` references `result_recalculation_intent(id)` without modifying `V20`. Added `findRecalculationIntentCollegeId` in `ResultProcessingFoundationRepository` and tenant-parity check in `ResultProcessingFoundationService.createRecalculationRun(...)` (`CROSS_TENANT_RECALCULATION_INTENT`, HTTP `403`). Verified by `obs91_recalcIntentTenantCheck_sealedRuleImmutability_andLineageAndCumulativePointers`. |
| **`OBS-91-02`** | Complete composite academic scope consistency across enrollment, Curriculum, Semester, attempt, revision, canonical Subject, and effective aggregate pointers | **VERIFIED** | `V24` enforces composite FKs across `student_enrollments(id, college_id, curriculum_id)`, `semesters(id, college_id, curriculum_id)`, `result_exam_attempt(id, college_id, enrollment_id)`, `result_authoritative_revision(id, college_id, attempt_id)`, `result_subject_outcome(id, college_id, revision_id, canonical_curriculum_subject_id)`, `result_effective_semester_aggregate`, and `result_effective_cumulative_aggregate`. Verified by `tenantAndCompositeRelationshipRejection_andDv0811DuplicateContributionPrevention` & `obs91_recalcIntentTenantCheck...`. |
| **`OBS-91-03`** | Immutable, authorized, versioned processing-rule bindings without silently modifying sealed historical policies | **CORRECTED & VERIFIED** | `result_policy_processing_rule` enforces `state IN ('DRAFT','SEALED')` and `UNIQUE (college_id, policy_version_id)` without altering `V19` `result_policy_version`. Added `updateDraftPolicyProcessingRule(...)` and `sealPolicyProcessingRule(...)` in `ResultProcessingFoundationRepository` + `ResultProcessingFoundationService` rejecting mutations once `SEALED` (`409 Conflict`). Verified in `obs91_recalcIntentTenantCheck...`. |
| **`OBS-91-04`** | Exact confirmed-partition provenance, immutable predecessor lineage, carried-forward evidence, and separate official/calculated/effective values | **VERIFIED** | `result_revision_source_partition` (`NEW_PARTITION` & `CARRIED_FORWARD_SNAPSHOT`), `result_authoritative_revision.predecessor_revision_id` (`R1 -> R2`), `result_subject_outcome` / `result_component_outcome` / `result_semester_aggregate` / `result_cumulative_aggregate` independent `official_*`, `calculated_*`, `effective_*` columns, and `result_discrepancy_review`. Verified in `tenantAndCompositeRelationshipRejection...` (`82.125` decimal round trip) and `obs91_recalcIntentTenantCheck...` (`8.25` vs `8.20`, `R1 -> R2` predecessor). |
| **`OBS-91-05`** | Request idempotency, lease reclaim, generation fencing, and stale executor rejection within Module 9.1 scope | **VERIFIED** | `result_processing_request` (`UNIQUE (college_id, idempotency_key)`, `claim_token`, `claim_generation`, `lease_expires_at`), `tryReclaimExpiredRequest`, and `finalizeProcessingRequestWithFencing` verified in `requestIdempotency_leaseFencing_andExactTimestamps` (stale `gen=1` rejected, active `gen=2` accepted). Orchestration-level fencing across dependency groups remains deferred to Module `9.5`. |

---

## 2. Changed Files in Verification / Correction Round

- `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` (added `updateDraftPolicyProcessingRule`, `sealPolicyProcessingRule`, `findRecalculationIntentCollegeId`)
- `backend/src/main/java/com/acadlytic/modules/results/service/ResultProcessingFoundationService.java` (added `createRecalculationRun`, `updateDraftPolicyProcessingRule`, `sealPolicyProcessingRule`)
- `backend/src/test/java/com/acadlytic/modules/results/ResultProcessingFoundationIntegrationTest.java` (added `College B` `result_recalculation_intent` fixture and `obs91_recalcIntentTenantCheck_sealedRuleImmutability_andLineageAndCumulativePointers`)
- `docs/09-phase/Acadlytic_Module_9.1_Final_Focused_Verification_Report_v1.1.md` (this report)

`V1`–`V24` SQL migrations were **not** modified in this round (`V1`–`V23` remain completely untouched).

---

## 3. Exact Focused Test Outcomes

1. **`mvn -B -Dtest=ResultProcessingFoundationIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data test`**
   - **Result:** **5 / 5 PASS** (`0` failures, `0` errors, `0` skipped; `BUILD SUCCESS` in `2m 04s`).
   - Covers: `schemaVerification_98TablesFreshAndUpgraded_andPreservesPhase0708Data`, `v23FeatureDisabledCompatibility_startsCleanlyWithPhase0708Enabled`, `requestIdempotency_leaseFencing_andExactTimestamps`, `tenantAndCompositeRelationshipRejection_andDv0811DuplicateContributionPrevention`, and `obs91_recalcIntentTenantCheck_sealedRuleImmutability_andLineageAndCumulativePointers`.
2. **`mvn -B -Dtest=ResultValidationOutboxUnitTest test`** (reused valid baseline, no production outbox changes)
   - **Result:** **4 / 4 PASS** (`0` failures, `0` errors, `0` skipped).
3. **Total Module 9.1 Focused Verification:** **9 / 9 PASS**.

---

## 4. Deferred Downstream Responsibilities

- **Module 9.2:** Subject & assessment-component calculation engine.
- **Module 9.4:** Effective attempt-selection business engine & `DV-08-11` cross-attempt resolution orchestration.
- **Module 9.3:** Semester & cumulative aggregate calculation engine (`9.4 -> 9.3`).
- **Module 9.5:** Orchestration-level fencing across independent `REQUIRES_NEW` dependency-group transactions (`OBS-09-01`), processing previews, and discrepancy workflows.
- **Module 9.6:** Owner-only historical recalculation execution & impact preview.
- **Module 9.7–9.8:** Frontend (pending UI reference approval) & Shared Dataset Stage 3 (`DS-P01`–`28`).
