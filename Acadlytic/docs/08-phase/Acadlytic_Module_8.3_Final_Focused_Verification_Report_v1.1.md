# Acadlytic — Module 8.3 Final Focused Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Phase / Module:** Phase 08 — Module 8.3: Completeness, Duplicate & Conflict Validation  
**Baseline:** Module 8.3 Implementation Report v1.0 (`16/16` PASS)  
**Final Verification Status:** VERIFIED & CORRECTED (`17/17` focused tests PASS)  
**Database Baseline:** Persistent `127.0.0.1:3306/acadlytic` untouched at `V22` (`76` base tables); isolated verification executed on owner-managed MySQL `8.4.0` (`127.0.0.1:33371`, `V23`, `83` base tables, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`).

---

## 1. Consolidated Observation Dispositions (`OBS-83-01`–`05`)

| Observation | Disposition | Finding & Resolution Evidence |
|---|---|---|
| **OBS-83-01 / DV-08-05** — Publication-aware subject & component completeness | **CORRECTED** | `ResultPolicyValidationEngine` previously blanket-skipped `VAL_MISSING_REQUIRED_COMPONENT` on `PARTIAL` / `AMENDED` releases, and `ResultCompletenessAndConflictValidator` used substring matching for `declared_coverage`. Corrected to tokenize `declared_coverage` on exact identifier boundaries, enforce `VAL_MISSING_REQUIRED_COMPONENT` on `PARTIAL` / `AMENDED` releases unless component-level restriction excludes a component, and emit `COMP_AMBIGUOUS_PUBLICATION_COVERAGE` (`BLOCKING`) when a `PARTIAL` release's `declared_coverage` cannot be resolved to any subject or component. |
| **OBS-83-02 / DV-08-06** — Policy-derived 3-mode input completeness | **CORRECTED** | `ResultCompletenessAndConflictValidator` previously treated any single mark/grade/outcome as sufficient for `IMPORT_OFFICIAL` and checked only `GRADE` for `IMPORT_AND_VERIFY`. Corrected to derive required official metrics (`MARKS`, `GRADE`, `GRADE_POINTS`, `PERCENTAGE`, `EARNED_CREDITS`) directly from `policy.metrics()` (`officialReported = true`), and enforce calculation inputs (`MARKS` + assigned credits when `creditRule != NO_CREDIT`) for `CALCULATE_FROM_DATA` and `IMPORT_AND_VERIFY` without executing Phase 09 calculations. |
| **OBS-83-03** — Amended publication lineage & declared amendment coverage | **CORRECTED** | `ResultCompletenessAndConflictValidator` previously suppressed conflict checks against any different `publicationReleaseId` when `previous_release_id != null`. Corrected via `ResultValidationRepository.isAncestorRelease` to verify that the peer's `publicationReleaseId` is an actual ancestor in the `previous_release_id` chain; unrelated releases and same-release conflicts still trigger `CONF_CROSS_SOURCE_CONFLICT`. Added `COMP_OUTSIDE_DECLARED_COVERAGE` (`BLOCKING`) when an amended release reports subjects outside its declared coverage. |
| **OBS-83-04** — Enrollment-, partition- & context-scoped canonical duplicate/conflict matching | **CORRECTED** | `ResultValidationRepository.findPeerConfirmedOrActiveCandidates` and `ResultCompletenessAndConflictValidator` previously matched peers by `student_id` + `semester_id` without checking `enrollment_id` or confirmed partitions. Corrected to require matching `enrollment_id` and filter peer observations via `findConfirmedPartitions`, ensuring independent enrollments and unconfirmed partitions never produce false conflicts. |
| **OBS-83-05** — Deterministic duplicate evidence & downstream prevention | **VERIFIED** | All `V21` `result_observation` and `result_candidate` rows remain immutable. Deterministic `DUP_IDENTICAL_SOURCE_EVIDENCE` (`ACK_REQUIRED`), `DUP_CROSS_SOURCE_IDENTICAL` (`ACK_REQUIRED`), and `CONF_CROSS_SOURCE_CONFLICT` (`BLOCKING`) findings preserve all original evidence and provide the `CANDIDATE:<peerId>` contract required by Module 8.4–8.6 correction/readiness workflows and Phase 09 attempt selection. |

---

## 2. Changed Files in This Verification Round

| File | Summary of Minimal Necessary Changes |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Added `isAncestorRelease`, `findConfirmedPartitions`, and `enrollmentId` in `PeerCandidateEvidence` / `findPeerConfirmedOrActiveCandidates` |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultPolicyValidationEngine.java` | Replaced blanket `PARTIAL`/`AMENDED` skip with component-coverage-aware required-component enforcement |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultCompletenessAndConflictValidator.java` | Added exact token boundary coverage parsing, `COMP_AMBIGUOUS_PUBLICATION_COVERAGE`, `COMP_OUTSIDE_DECLARED_COVERAGE`, policy-derived `officialReported` & calculation input checks, lineage-verified `isAncestorRelease` amendment handling, and `enrollmentId` + confirmed-partition filtering |
| `backend/src/test/java/com/acadlytic/modules/results/ResultCompletenessAndConflictIntegrationTest.java` | Added `obs83_publicationComponentCompletenessPolicyMetricsAmendmentLineageAndEnrollmentIsolation` and aligned `amendedRelId` ancestor fixture |
| `backend/src/test/java/com/acadlytic/modules/results/ResultPolicyValidationEngineIntegrationTest.java` | Aligned `policy.metrics()` fixture with observed `MARKS` + `GRADE` metrics |

---

## 3. Updated Completeness & Duplicate/Conflict Matrices

### 3.1 Updated `FULL` / `PARTIAL` / `AMENDED` Completeness Matrix

| Release Type | Subject Completeness | Component Completeness | Ambiguous / Out-of-Scope Coverage |
|---|---|---|---|
| `FULL` (non-amended) | All allocated subjects (`CORE` & selected `ELECTIVE` `BLOCKING`; `NON_CREDIT` `ACK_REQUIRED`) | All `required` policy components (`VAL_MISSING_REQUIRED_COMPONENT`) | N/A |
| `PARTIAL` | Declared subjects checked (`COMP_MISSING_COVERED_SUBJECT`); undeclared omitted subjects skipped | Enforced for covered subjects unless component tokens restrict declared scope | Unresolvable `declared_coverage` -> `COMP_AMBIGUOUS_PUBLICATION_COVERAGE` (`BLOCKING`) |
| `AMENDED` (`previous_release_id != null`) | Declared amended subjects checked; omitted subjects skipped | Enforced for covered subjects unless component tokens restrict declared scope | Observations outside declared amendment subjects -> `COMP_OUTSIDE_DECLARED_COVERAGE` (`BLOCKING`) |

### 3.2 Updated Duplicate & Conflict Matrix

| Scenario | Identity & Lineage Scope | Disposition |
|---|---|---|
| Separate `enrollmentId` for same `studentId` | `peer.enrollmentId != candidate.enrollmentId` | Ignored (no false conflict) |
| Separate sitting (`examContextId`) | Same `enrollmentId`, `semesterId`; different `examContextId` | `INFO_DISTINCT_EXAM_SITTING` (`INFORMATION`) |
| Valid amended release (`isAncestorRelease == true`) | Same `enrollmentId`, `semesterId`, `examContextId`; peer release is ancestor | `INFO_AMENDED_PUBLICATION_EVIDENCE` (`INFORMATION`) |
| Same release or non-ancestor release conflict | Same `enrollmentId`, `semesterId`, `examContextId`; differing values | `CONF_CROSS_SOURCE_CONFLICT` (`BLOCKING`) |
| Identical source digest or cross-source duplicate | Same `enrollmentId`, `semesterId`, `examContextId`; identical values | `DUP_IDENTICAL_SOURCE_EVIDENCE` / `DUP_CROSS_SOURCE_IDENTICAL` (`ACK_REQUIRED`) |

---

## 4. Focused Test Commands & Outcomes

- **Isolated Server Verified:** `127.0.0.1:33371`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`.
- **Command:**
  ```cmd
  cd /d C:\React\Acadlytic\backend && mvn -B test -Dtest=ResultCompletenessAndConflictIntegrationTest,ResultPolicyValidationEngineIntegrationTest,ResultValidationFoundationIntegrationTest,ResultValidationOutboxUnitTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data
  ```
- **Result:** `Tests run: 17, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`, exit code `0`):
  - `ResultCompletenessAndConflictIntegrationTest`: **4/4 PASS**
  - `ResultPolicyValidationEngineIntegrationTest`: **5/5 PASS**
  - `ResultValidationFoundationIntegrationTest`: **4/4 PASS**
  - `ResultValidationOutboxUnitTest`: **4/4 PASS**

---

## 5. Individual Research & Baseline Traceability

| Requirement / Observation | Disposition | Evidence |
|---|---|---|
| `DV-08-05` (`OBS-83-01`) | **VERIFIED & CORRECTED** | `ResultCompletenessAndConflictValidator`, `ResultPolicyValidationEngine`, `ResultCompletenessAndConflictIntegrationTest` (`4/4 PASS`) |
| `DV-08-06` (`OBS-83-02`) | **VERIFIED & CORRECTED** | Policy-derived `officialReported` & calculation input checks in `ResultCompletenessAndConflictValidator` |
| `DV-08-07` | **PRESERVED (DEFERRED TO M8.4–M8.6)** | Warning acknowledgment / revocation services & readiness gating remain deferred |
| `RC-15`–`28`, `RI-13`–`24`, `RA-05`–`10`, `BD-08-07`–`10`, `IG-08-01`–`20` | **IMPLEMENTED & VERIFIED** | `17/17 PASS` on isolated `V23`; `V21` immutable; `auto-worker.enabled=false` |

---

## 6. Deferred Requirements & Module 8.4 Readiness

- **Deferred to Modules 8.4–8.8:** Individual & bulk correction overlays, warning acknowledgment/revocation services (`DV-08-07`), automatic revalidation, worker claiming/readiness publication, validation APIs, and frontend UI.
- **Deferred to Phase 09:** Authoritative amendment application, attempt selection, SGPA/CGPA/percentage/grade calculations, and historical recalculation.
- **Preserved Limitations:** `DV-08-01`–`04`, `DV-08-07`–`08`, `DS-OBS-01`–`05`, `CUT-OBS-01`–`04`, `DV-07-01`–`06`, `M7.6-OBS-01`–`04`, `DV-06-05`, `DV-06-11`, `0/6` university export limitation, and SPPU blocker remain preserved unchanged.
- **Module 8.4 Readiness:** Module 8.3 is verified and ready for Module 8.4 implementation.
