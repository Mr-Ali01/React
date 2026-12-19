# Acadlytic — Module 8.1 Final Focused Verification Report v1.1

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.1 (Validation Domain & Persistence Foundation)  
**Verdict:** **MODULE 8.1 FINAL FOCUSED VERIFICATION COMPLETE — READY FOR OWNER APPROVAL & MODULE 8.2**

---

## 1. Disposable MySQL 8.4.0 Identity & Safety Evidence
Verified via short-lived SQL client query (`mysql.exe --host=127.0.0.1 --port=33371 -u root -e "SELECT VERSION() AS ver, @@port AS port, @@datadir AS datadir;"`) and fail-closed `activeJdbcUrl` assertion inside `ResultValidationFoundationIntegrationTest`:
- **MySQL Version:** `8.4.0`
- **Loopback Address & Port:** `127.0.0.1:33371`
- **Temporary Datadir:** `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`
- **Persistent Database (`127.0.0.1:3306/acadlytic`):** Untouched at **Flyway V22** (`76` base tables).

---

## 2. Observation Dispositions (`OBS-81-01`–`03`) & Verification Matrix

| Check / Observation | Disposition | Evidence |
|---|---|---|
| **Fresh `V1`–`V23` & Populated `V22`→`V23` Migration + Hibernate `validate`** | **VERIFIED (PASS)** | Both `acadlytic_81_fresh_*` and `acadlytic_81_upgrade_*` schemas reached **83 base tables**; Hibernate `ddl-auto=validate` passed; pre-existing seeded `V21`/`V22` `result_observation` (`85.50`) and `result_candidate` (`CONFIRMED`) rows preserved untouched. |
| **`OBS-81-01` — Warning acknowledgment, revocation, re-acknowledgment & immutable history** | **VERIFIED (PASS)** | `obs81_01_warningAcknowledgmentRevocationReAcknowledgmentAndImmutableHistory`: `ACTIVE` ack placed, duplicate `ACTIVE` rejected by generated `active_key` (`DataIntegrityViolationException`), revoked (`REVOKED`), re-acknowledged as a new row, and `2` immutable history rows preserved. |
| **`OBS-81-02` — Tenant/candidate/confirmed-revision/partition consistency & readiness integrity** | **VERIFIED (PASS)** | `obs81_02_tenantCandidatePartitionConsistencyAndReadinessIntegrity`: valid `PART-A` readiness accepted; cross-partition (`PART-B` referencing `PART-A` run) and cross-tenant (`college 902` referencing `candidate 901`) rejected by composite FKs (`DataIntegrityViolationException`). |
| **`OBS-81-03` — Concurrent claiming, expired lease recovery, bounded retries & stale generation fencing** | **VERIFIED (PASS)** | `obs81_03_concurrentClaimingLeaseRecoveryBoundedRetriesAndStaleGenerationFencing`: 2 concurrent `SKIP LOCKED` workers claimed exact `1` row without double-claim; expired lease reclaimed with new `claim_token`; old token fenced (`VALIDATION_CLAIM_FENCED`); `attempt_count=5` failure transitioned to terminal `FAILED`; `MANUAL_REVALIDATION` created higher `request_generation`. |
| **Phase 07 Evidence Immutability & Auto-Worker Disabled** | **VERIFIED (PASS)** | `outboxService.isAutoWorkerEnabled() == false`; `V21` `result_observation`, `result_source`, and `result_confirmation_receipt` preserved untouched. |

---

## 3. Defects Fixed During Verification (Minimal Scope)
1. **`ResultValidationRepository.findConfirmedPartitionsWithoutValidation`:** Fixed SQL to join `result_candidate_revision` (`candidate_revision_id`) to read `revision_number` (since `result_confirmation_receipt` references `candidate_revision_id`).
2. **`ResultValidationOutboxService`:** Added `@Autowired` on the primary Spring constructor so Spring Boot instantiates the bean unambiguously alongside the package-private `Clock` test constructor.
3. **`ResultValidationFoundationIntegrationTest`:** Passed datasource/port properties via `.run(...)` command-line arguments so `application-dev.yml` is overridden and added fail-closed `activeJdbcUrl` assertion (`!contains(":3306/")`).

---

## 4. Exact Test Commands & Outcomes
Command executed in `C:\React\Acadlytic\backend`:
`set SERVER_PORT=0&& mvn -B test -Dtest=ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`
- `ResultValidationFoundationIntegrationTest`: **4/4 PASS** (0 failures, 0 errors, 0 skipped; 32.32s)
- `ResultValidationOutboxUnitTest`: **4/4 PASS** (0 failures, 0 errors, 0 skipped; 0.558s)
- **Total:** **8/8 PASS** (`BUILD SUCCESS`)

---

## 5. Research Traceability & Remaining Limitations
- **Research Traceability Preserved:** `RA-05`–`12`, `RC-09`–`34`, `RI-14`–`26`, `BD-08-01`–`26`, and `IG-08-01`–`20` baselines preserved intact.
- **Remaining Limitations:** Validation rules (`8.2`–`8.3`), correction/acknowledgment APIs (`8.4`–`8.5`), automatic post-confirm worker activation (`8.6`), frontend (`8.7`), and Shared Dataset Stage 2 (`8.8`) remain scoped to their respective upcoming modules. Persistent DB remains untouched at `V22`; disposable MySQL (`127.0.0.1:33371`) left running for owner-managed shutdown.
