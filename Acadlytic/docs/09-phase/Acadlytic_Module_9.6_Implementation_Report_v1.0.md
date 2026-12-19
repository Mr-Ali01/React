# Acadlytic — Module 9.6 Implementation Report v1.0

**Module:** 9.6 — Owner-Authorized Historical Recalculation & Policy Impact  
**Phase:** 09 — Result Processing & Calculation  
**Status:** IMPLEMENTED & VERIFIED — READY FOR OWNER REVIEW  
**Date:** 2026-12-19  
**Git Baseline:** `ecaea55` (Phase 08 `DEVELOPMENT_CLOSED`; uncommitted Phase 09 Modules 9.1–9.6 work preserved)  
**Database Baseline:**
- Persistent development database `127.0.0.1:3306/acadlytic` untouched at **Flyway `V23` (`83` base tables)**.
- Isolated verification database: owner-managed MySQL `8.4.0` on `127.0.0.1:33371` (`datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`), **Flyway `V24` (`98` base tables)**.

---

## 1. Executive Summary

Module 9.6 implements **Owner-Authorized Historical Recalculation & Policy Impact** on top of the approved Modules 9.1–9.5 architecture and `V20`/`V24` persistence foundations (`result_recalculation_intent`, `result_recalculation_run`, `result_authoritative_revision`, `result_revision_source_partition`, `result_effective_contribution`, and effective aggregate pointer tables).

Key implemented capabilities:
- **Owner-Only Execution & Read-Only Admin Preview:** `COLLEGE_ADMIN` may list deferred `V20` recalculation intents, inspect runs, and run zero-write impact previews, while `POST /confirm` is strictly enforced as `@PreAuthorize("hasRole('COLLEGE_OWNER')")`. `SUPER_ADMIN` is excluded from all tenant recalculation endpoints.
- **V20 Intent Tenant Parity (`DV-09-01`):** `ResultRecalculationService` enforces service-level tenant parity (`findRecalculationIntentCollegeId` + `findRecalculationIntent`), course parity, `prior_policy_version_id` parity, and `next_policy_version_id` parity.
- **Historical Policy Governance (`DV-09-02`):** Explicitly separates `HISTORICAL_POLICY` (recalculation under existing pinned historical policy; silent rebinding denied) from `AUTHORIZED_POLICY_AMENDMENT` (explicitly authorized via `V20` intent or explicit target `SEALED` policy version). Rejects unsealed policies, unverified processing rules, `UNVERIFIED`/`CONTRADICTORY` calculation rules (`EXT-07-02`), and incompatible grade-point scales (`DV-09-08`).
- **Zero-Business-Write Impact Preview:** Computes deterministic `scopeDigest`, `dependencyDigest`, and `impactDigest` with before-vs-after subject marks/grades/grade points/credits/outcomes, semester aggregate deltas, and downstream cumulative semester dependencies (`listDownstreamSemesterIdsWithEffectiveAggregates`) without writing to business tables.
- **Atomic Immutable Successor Revisions (`DV-09-10`, `DV-08-11`):** Executes in non-blocking `REQUIRES_NEW` dependency groups keyed by `(enrollmentId, curriculumId)`. Creates immutable successor `result_authoritative_revision` (`predecessor_revision_id`, `recalculation_run_id`, `reason`), carries forward `result_revision_source_partition` (`CARRIED_FORWARD_SNAPSHOT`), preserves `R1` untouched, refreshes `result_effective_contribution` without duplicates (`DV-08-11`), recomputes semester and downstream cumulative aggregates, and atomically updates `effective_revision_id`.

---

## 2. Changed & Created Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Added `RESULT_RECALCULATION_PREVIEWED` and `RESULT_RECALCULATION_CONFIRMED`. |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultRecalculationDtos.java` | Added Module 9.6 DTOs (`RecalculationMode`, `RecalculationIntentView`, `RecalculationPreviewCommand/Result`, `RecalculationConfirmCommand/RunResult`, subject/aggregate delta views). |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | Added `listRevisionSourcePartitions`, `listSubjectOutcomesByRevision`, `findRecalculationIntent`, `listRecalculationIntents`, `findRecalculationRunByIdempotencyKey`, `listRecalculationRuns`, `countRecalculationRuns`, `updateRecalculationRunStatus`, `listDownstreamSemesterIdsWithEffectiveAggregates`, and `findEffectiveSemesterAggregateMap`. |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultRecalculationService.java` | Implemented zero-write `previewRecalculation`, Owner-only 3-phase `REQUIRES_NEW` `confirmRecalculation`, `listDeferredIntents`, `listRuns`, and `getRunDetail`. |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultRecalculationController.java` | Exposed `/api/v1/college/results/recalculation/*` gated by `app.results.processing.enabled=true` (disabled by default). |
| `backend/src/test/java/com/acadlytic/modules/results/ResultRecalculationUnitTest.java` | Unit test verifying deterministic attempt-selection deduplication and ordering. |
| `backend/src/test/java/com/acadlytic/modules/results/ResultRecalculationIntegrationTest.java` | End-to-end integration test on `127.0.0.1:33371` covering Owner-only confirmation, Admin/`SUPER_ADMIN` `403`, CSRF, `DV-09-01` cross-tenant intent rejection, `DV-09-02` policy governance & `EXT-07-02` blocker, zero-write preview, tampered preview `409`, before/after calculations, immutable `R1 -> R2` lineage, `DV-08-11`, idempotent replay, and Phase 07 immutability. |

---

## 3. API Inventory (`/api/v1/college/results/recalculation`) & Authorization Matrix

All endpoints are gated by `@ConditionalOnProperty(name = "app.results.processing.enabled", havingValue = "true")`.

| Method | Path | Role Access | Description |
|---|---|---|---|
| `GET` | `/intents` | `COLLEGE_OWNER`, `COLLEGE_ADMIN` | Lists deferred `V20` `result_recalculation_intent` records for the College. |
| `GET` | `/runs` | `COLLEGE_OWNER`, `COLLEGE_ADMIN` | Paginated `result_recalculation_run` history for the College. |
| `GET` | `/runs/{runId}` | `COLLEGE_OWNER`, `COLLEGE_ADMIN` | Detail of a specific recalculation run. |
| `POST` | `/preview` | `COLLEGE_OWNER`, `COLLEGE_ADMIN` | Zero-business-write impact preview (`REQUIRES_NEW` audit). |
| `POST` | `/confirm` | **`COLLEGE_OWNER` ONLY** | Confirms and executes historical recalculation (`COLLEGE_ADMIN` & `SUPER_ADMIN` denied `403`). |

---

## 4. Recalculation Lifecycle, Transaction Boundaries & Before/After Calculation

1. **Phase A (`REQUIRES_NEW`):** Acquires `tenant.requireLockedEligibleCollege()`, checks `idempotencyKey` (`409` on payload/digest/reason mismatch; `idempotentReplay=true` if `CONFIRMED`), recomputes `computePreview(...)` server-side and validates `impactDigest`, `dependencyDigest`, zero blocked attempts, and optimistic `expectedAttemptVersion` / `expectedEffectiveRevisionId` / `expectedPolicyVersionId`, then inserts `result_recalculation_run` (`PREVIEWED`).
2. **Phase B1..Bn (`REQUIRES_NEW` per `(enrollmentId, curriculumId)` group):** Re-locks College, re-verifies optimistic version and `V20` intent / target policy, inserts immutable successor `result_authoritative_revision` (`predecessor_revision_id`, `recalculation_run_id`), carries forward `CARRIED_FORWARD_SNAPSHOT` source partitions, computes subject/component outcomes (`9.2`), updates `result_effective_contribution` (`9.4`), refreshes semester and downstream cumulative aggregates (`9.3`), and updates `effective_revision_id`.
3. **Phase C (`REQUIRES_NEW`):** Finalizes `result_recalculation_run` to `CONFIRMED` (or `FAILED`) and records `RESULT_RECALCULATION_CONFIRMED` audit (actor, reason, runId, mode, attempt count — zero raw marks or PII).

### Independent Before/After Calculation Verified (`ResultRecalculationIntegrationTest`)
- **Input:** `78.00 / 100.00` marks, `4.00` credits (`CORE`), `CALCULATE_FROM_DATA`.
- **Before (`pvPrior`, Grade `O` >= `80`, Grade `A` `40–80`):** Grade `A`, Grade Points `9`, Earned/Eligible Credits `4`, `SGPA = 9.00`.
- **After (`pvAmended` via `V20` `intentA`, Grade `O` >= `75`):** Grade `O`, Grade Points `10`, Earned/Eligible Credits `4`, `SGPA = 10.00`.

---

## 5. Verification Gate & Research Traceability Dispositions

| Gate / Requirement | Disposition | Evidence |
|---|---|---|
| `DV-09-01` (V20 intent tenant parity) | **VERIFIED** | `verifyIntentIfPresent` checks `findRecalculationIntentCollegeId(intentId)` and rejects cross-tenant `intentB` (`RECALCULATION_INTENT_TENANT_MISMATCH`). |
| `DV-09-02` (Sealed policy & no silent rebinding) | **VERIFIED** | `HISTORICAL_POLICY` rejects rebinding (`SILENT_POLICY_REBINDING_DENIED`); `CONTRADICTORY` (`EXT-07-02`) and incompatible scale policies blocked. |
| `DV-09-03` (Transaction fencing & recovery) | **VERIFIED** | Non-blocking `REQUIRES_NEW` dependency groups, optimistic version checks, and `CONFIRMED` idempotency/conflict handling. |
| `DV-09-06` / `07` / `08` | **VERIFIED** | Unresolved discrepancies (`REVIEW_REQUIRED`/`BLOCKED`) block recalculation; scale compatibility enforced; discrepancy during recalculation rolls back group. |
| `DV-09-10` (Atomic effective-pointer replacement) | **VERIFIED** | `R1` preserved immutably; `R2` (`predecessor=R1`, `recalculationRunId=run.id`) becomes `effective_revision_id` atomically; `COLLEGE_ADMIN` denied `403`. |
| `DV-08-11` (No duplicate canonical contributions) | **VERIFIED** | `result_effective_contribution` count remains `1` after `R1 -> R2` recalculation. |
| Module 9.8 Closure Gates | **PRESERVED** | `IMPORT_OFFICIAL` end-to-end orchestration coverage and remaining inherited-only verification (`DV-09-04`, `05`, `07`–`09`, `DV-09-11` `IMPORT_OFFICIAL`) remain preserved for Module 9.8. |
| `RC-01–35`, `RI-01–26`, `RA-01–12`, `BD-09-01–27`, `IG-09-01–23` | **PRESERVED** | Phase 07 `result_observation` rows untouched (`1` row); `V1`–`V24` immutable; no automatic recalculation on policy changes. |

---

## 6. Executed Verification Results (Post-Final-Edit, Isolated MySQL `33371`, `V24`)

### Newly Executed Tests
1. **Module 9.6 Focused Unit & Integration Suites:**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultRecalculationUnitTest,ResultRecalculationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **2 / 2 PASS** (`ResultRecalculationIntegrationTest`: **1 / 1 PASS**; `ResultRecalculationUnitTest`: **1 / 1 PASS**; `BUILD SUCCESS`).
2. **Essential Affected Dependency Regression Suites:**
   - Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultProcessingFoundationIntegrationTest,ResultProcessingOrchestrationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
   - Result: **7 / 7 PASS** (`ResultProcessingFoundationIntegrationTest`: **5 / 5 PASS**; `ResultProcessingOrchestrationIntegrationTest`: **2 / 2 PASS**; `BUILD SUCCESS`).

### Reused Valid Unchanged Baselines (Not Re-Run, Not Double-Counted)
- Module 9.2 Focused Baseline: **8 / 8 PASS** (`Acadlytic_Module_9.2_Final_Focused_Verification_Report_v1.1.md`).
- Module 9.3 & 9.4 Focused Baselines: **8 / 8 PASS** each (`v1.1` reports).
- Phase 08 Final Closure Baseline: **61 / 61 PASS**.

---

## 7. Preserved Limitations & Module 9.7 Readiness

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23` (`83` base tables)**.
- `app.results.processing.enabled` and `app.results.records.enabled` remain **disabled by default** in `application*.yml`.
- `EXT-07-01–02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, and Module 9.8 closure gates remain preserved.
- **Ready for Module 9.7** (Result Processing & Records Frontend) upon Owner review and authorization.
