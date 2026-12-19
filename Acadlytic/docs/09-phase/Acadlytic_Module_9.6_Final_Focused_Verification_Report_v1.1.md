# Acadlytic — Module 9.6 Final Focused Verification Report v1.1

**Module:** 9.6 — Owner-Authorized Historical Recalculation & Policy Impact  
**Phase:** 09 — Result Processing & Calculation  
**Verification Scope:** Consolidated Final Focused Verification & Minimal Corrections (`OBS-96-01`–`07`)  
**Status:** VERIFIED — READY FOR OWNER APPROVAL  
**Date:** 2026-12-19  
**Git Baseline:** `ecaea55` (Phase 08 `DEVELOPMENT_CLOSED`; uncommitted Phase 09 work preserved)  
**Database Verification Environment:**
- Owner-managed disposable MySQL `8.4.0` on `127.0.0.1:33371`, `datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`, **Flyway `V24` (`98` base tables)**, verified in `@BeforeAll`.
- Persistent development database `127.0.0.1:3306/acadlytic` untouched at **Flyway `V23` (`83` base tables)**.

---

## 1. Individual `OBS-96-01`–`07` Dispositions & Corrections Applied

| Observation | Disposition | Code & Independent Test Evidence |
|---|---|---|
| **OBS-96-01 — Authorization** | **CORRECTED & VERIFIED** | Changed `ResultRecalculationController.preview` (`POST /preview`) and `ResultRecalculationService.previewRecalculation` & `confirmRecalculation` to `@PreAuthorize("hasRole('COLLEGE_OWNER')")` (enforcing Owner-only impact preview and confirmation at both API and service layers per BD-09-20). Preserved `GET /intents`, `GET /runs`, `GET /runs/{runId}` for `COLLEGE_OWNER` and `COLLEGE_ADMIN` (`200 OK`). Verified `COLLEGE_ADMIN` `403` on `/preview` and `/confirm`, `SUPER_ADMIN` `403`, CSRF `403`, and cross-tenant isolation in `ResultRecalculationIntegrationTest`. |
| **OBS-96-02 — Policy Amendment Governance (`DV-09-01`, `DV-09-02`)** | **CORRECTED & VERIFIED** | Updated `ResultRecalculationService.resolveAndValidateTargetPolicy` so `AUTHORIZED_POLICY_AMENDMENT` strictly requires an authorized `V20` `result_recalculation_intent` (`RECALCULATION_INTENT_REQUIRED`, `422`), `state='DEFERRED'`, matching `collegeId`, `courseId`, `authorityScopeId`, `priorPolicyVersionId`, `nextPolicyVersionId`, and matching historical `authorityId`/`regulationId` (`INCOMPATIBLE_HISTORICAL_AUTHORITY_OR_REGULATION`). A `SEALED` target policy alone can no longer authorize historical rebinding. Verified in `ResultRecalculationIntegrationTest`. |
| **OBS-96-03 — Impact Preview** | **VERIFIED** | `previewRecalculation` runs `@Transactional(readOnly = true)` with zero business writes (`countRecalculationRuns == 0`), computes independent before/after subject, semester, and downstream cumulative impacts, and binds `confirmRecalculation` to server-derived `impactDigest` & `dependencyDigest` (`RECALCULATION_PREVIEW_MISMATCH` on tampering). `executeDependencyGroupInTx` re-verifies live candidate confirmed revisions (`SOURCE_CANDIDATE_OR_REVISION_MISMATCH`), optimistic versions, and policy rules inside the execution transaction. |
| **OBS-96-04 — Concurrency and Recovery (`DV-09-03`)** | **VERIFIED** | Verified idempotent replay (`idempotentReplay=true`), `409` conflict on reused `idempotencyKey` with differing scope/reason/digest, and an actual **2-thread `CountDownLatch` concurrent overlapping `confirmRecalculation` race** on `R3` (distinct idempotency keys -> **1 succeeds, 1 fails with `RECALCULATION_OPTIMISTIC_CONFLICT`**). |
| **OBS-96-05 — Partial Execution Atomicity** | **CORRECTED & VERIFIED** | Since `V24` `result_recalculation_run` has `CHECK (status IN ('PREVIEWED', 'CONFIRMED', 'FAILED'))` without a `PARTIAL` state or per-attempt receipt table, refactored Phase B in `ResultRecalculationService.confirmRecalculation` to execute the entire approved recalculation scope in **one atomic `REQUIRES_NEW` transaction** (`executeDependencyGroupInTx`), guaranteeing complete approved-scope rollback on any failure with zero partial/concealed historical changes. |
| **OBS-96-06 — Source and Aggregate Integrity** | **CORRECTED & VERIFIED** | Updated observation resolution to use pinned `sp.candidateRevision()` (preserving original Phase 07 evidence and Phase 08 correction overlays rather than rounded outcomes). Verified immutable `R1 -> R2 -> R3 -> R4` revision lineage, `result_effective_contribution` uniqueness (`1` row, `DV-08-11`), atomic effective-pointer replacement (`DV-09-10`), and downstream cumulative aggregate refresh. |
| **OBS-96-07 — Focused Verification & Baselines** | **VERIFIED** | Verified independent `HISTORICAL_POLICY` (`R2 -> R3`) and `AUTHORIZED_POLICY_AMENDMENT` (`R1 -> R2`, `78` marks: `A`/`9`/`SGPA 9.00` -> `O`/`10`/`SGPA 10.00`) scenarios, stale/tampered confirmation rejection, concurrent race, and audit evidence. Reused baseline counts reconciled below. |

---

## 2. Executed & Reused Verification Results (No Double-Counting)

### Newly Executed Post-Correction (Module 9.6 Only — Isolated MySQL `127.0.0.1:33371`, `V24`)
- `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultRecalculationUnitTest,ResultRecalculationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
  - `ResultRecalculationIntegrationTest`: **1 / 1 PASS**
  - `ResultRecalculationUnitTest`: **1 / 1 PASS**
  - **Total Module 9.6 Newly Executed:** **2 / 2 PASS** (`BUILD SUCCESS`).

### Reused Valid Baselines (Distinguished from Module 9.6 Tests)
- **Essential Dependency Regression (from Module 9.6 Implementation Report v1.0; `ResultProcessingFoundationRepository` and processing engines unchanged in this verification round):**
  - `ResultProcessingFoundationIntegrationTest`: **5 / 5 PASS**
  - `ResultProcessingOrchestrationIntegrationTest`: **2 / 2 PASS**
- **Approved Earlier Module Focused Baselines (Corrected Counts):**
  - Module 9.2 Focused Baseline: **8 / 8 PASS** (`Acadlytic_Module_9.2_Final_Focused_Verification_Report_v1.1.md`).
  - Module 9.3 Focused Baseline: **6 / 6 PASS** (`Acadlytic_Module_9.3_Final_Focused_Verification_Report_v1.1.md`).
  - Module 9.4 Focused Baseline: **6 / 6 PASS** (`Acadlytic_Module_9.4_Final_Focused_Verification_Report_v1.1.md`).

---

## 3. Preserved Guardrails & Module 9.8 Closure Gates

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23` (`83` base tables)**.
- `V1`–`V24` Flyway migrations remain unmodified.
- Phase 09 runtime feature gates (`app.results.processing.enabled`, `app.results.records.enabled`) remain **disabled by default**.
- Preserved Module 9.8 closure gates: `IMPORT_OFFICIAL` end-to-end processing, integrated concurrency/recovery verification, and remaining inherited-only verification (`DV-09-04`, `DV-09-05`, `DV-09-07`–`09`, `DV-09-11` `IMPORT_OFFICIAL`).
- Preserved limitations: `EXT-07-01–02`, `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01–11`.
- **Ready for Module 9.7** upon Owner approval.
