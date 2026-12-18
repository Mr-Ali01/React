# Acadlytic — Module 7.8-B Consolidated Integration Verification Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Baseline:** Modules 7.1–7.7 and Stage 7.8-A approved.

---

## 1. Isolated Environment Identity & Database Safety Evidence
Verified via short-lived SQL client query (`mysql.exe --host=127.0.0.1 --port=33371 -u root -e "SELECT VERSION(), @@port, @@datadir;"`) against the owner-managed disposable MySQL instance:
- **MySQL Version:** `8.4.0`
- **Loopback Address & Port:** `127.0.0.1:33371`
- **Temporary Datadir:** `C:\Users\91846\AppData\Local\Temp\acadlytic-71-78b\data\`
- **Persistent Database Protection:** Persistent Acadlytic database remains untouched at **Flyway V17** (`44` base tables). No persistent cutover, no `V23` migration, no Master Context edit, and no Git commit/push were performed. Disposable MySQL (`127.0.0.1:33371`) was left running for owner-managed shutdown as instructed.

## 2. Fresh Migration & Populated V17-to-V22 Upgrade Outcomes
Verified via Flyway migrations + Hibernate `validate` across fresh and populated V17-upgraded schemas on `127.0.0.1:33371`:
- `acadlytic_76_fresh_1zacujbm0k`: **76 base tables** (`V1`–`V22`) — **PASS**
- `acadlytic_76_upgrade_1zacujbm0k`: **76 base tables** (`V17` seeded fixture upgraded through `V18`–`V22`) — **PASS**
- `acadlytic_75_fresh_1z9twpte60` & `acadlytic_75_upgrade_1z9twpte60`: **76 base tables** — **PASS**
- `acadlytic_74_fresh_1zbf50ikpk` & `acadlytic_74_upgrade_1zbf50ikpk`: **73 base tables** — **PASS**
- Existing Student records, leading-zero Hall Ticket numbers, published Curriculum, and V17 feature-disabled startup (`ResultStagingIntegrationTest` & `ResultImportIntegrationTest`) verified **PASS**.

## 3. Consolidated Integration Verification Matrix

| Area | Verification Method | Scope & Evidence | Outcome |
|---|---|---|---|
| **A. Academic Context & Security** | Spring Boot + MockMvc + MySQL 8.4.0 (`ResultReferenceIntegrationTest`, `ResultGovernanceIntegrationTest`) | Authorities, regulations, effective scopes, issuer external identifiers, directional subject equivalences, examination contexts, publication releases, tenant isolation, Owner/Admin/Super Admin boundaries, session + CSRF, Phase 06 academic/student smoke paths on V17/V22. | **PASS** (Backend HTTP/MockMvc) |
| **B. Result Config & Governance** | Spring Boot + MockMvc + MySQL 8.4.0 (`ResultPolicyIntegrationTest`, `ResultGovernanceIntegrationTest`) + Vitest (`results-setup-governance.test.tsx`) | Draft creation, validation, sealing, Global Default & scoped assignments, protected custom overrides, stale `409` rejection, atomic activation, display-only preferences (`PATCH /display-preferences/{id}`) without policy mutation. | **PASS** |
| **C. Bulk Result Import** | Spring Boot + MockMvc + MySQL 8.4.0 (`ResultImportIntegrationTest`) + Vitest (`results-staging-workflows.test.tsx`) | XLSX/CSV parsing, DV-06-05 parser safeguards, long/wide layouts, leading-zero preservation, mapping profile versioning & reuse, corrected-reimport comparison, partial confirmation, stable idempotency, confirmed-partition immutability. | **PASS** |
| **D. Manual Result Entry** | Spring Boot + MockMvc + MySQL 8.4.0 (`ResultManualEntryIntegrationTest`) + Vitest (`results-staging-workflows.test.tsx`) | Student/enrollment lookup, dynamic `ManualFieldPlan`, exact `DecimalText`, blank/zero/absent/withheld distinctions, draft save/resume/preview/discard, historical policy binding + `dependencyChanged` warnings, cross-source duplicate review, common staging confirmation. | **PASS** |
| **E. Common Staging & Frontend Integration** | Spring Boot + MockMvc + MySQL 8.4.0 (`ResultStagingIntegrationTest`) + Vitest + `tsc` + `vite build` | Candidate revisions, observations, issues, receipts, private source downloads, Owner-only evidence holds, retention expiry non-extension on reads, zero authoritative Result/calculation/promotion/backlog writes. | **PASS** |
| **Live Browser Automation / Owner Acceptance** | Browser / Manual | Automated browser runner not executed; Owner manual browser acceptance explicitly deferred until Phase 09 completion per user instruction. | **NOT_EXECUTED** |

## 4. `DV-07-01`–`05` & Module 7.6 Observation Dispositions

| Observation | Disposition | Evidence |
|---|---|---|
| `DV-07-01` — Display metric options from policy | **VERIFIED (Enum-Bound)** | `PolicyAssignmentsPage.tsx` uses the backend `ResultPolicyDtos.MetricCode` enum options (`SGPA`, `CGPA`, `PERCENTAGE`, `TOTAL_MARKS`, `WAM`) accepted by `PATCH /display-preferences/{id}`. |
| `DV-07-02` — Publication coverage semantic validation | **VERIFIED (Backend-Enforced)** | `ExaminationContextsPage.tsx` validates JSON syntax before dispatch; `ResultReferenceService.createRelease` + `ResultReferenceIntegrationTest` enforce backend release/coverage validation. |
| `DV-07-03` — Academic reference successor/correction workflows | **VERIFIED (Service & Backend)** | `supersedesId` and `expectedVersion` are supported in `resultService.ts` (`createAuthorityScope`, `createExternalIdentifier`) and verified in `ResultReferenceIntegrationTest`. |
| `DV-07-04` — Explicit mapping profile version selection & reuse | **VERIFIED** | `MappingProfilesPage.tsx` (`FG-77-06`) creates immutable profile versions; `BulkResultImportPage.tsx` passes `mappingProfileVersionId` to `POST /imports/{id}/previews`. |
| `DV-07-05` — Display override removal & inherited restoration | **VERIFIED** | `PolicyAssignmentsPage.tsx` (`Restore Inherited Display` sends `preferences: []` to `PATCH /display-preferences/{id}` without policy activation). |
| **M7.6-OBS-01** — Issuer-scoped identifier ambiguity/collisions | **VERIFIED (Backend)** | `ResultReferenceIntegrationTest` + `ResultImportIntegrationTest` verify ambiguous/unscoped identifier rejection and blocking disposition. |
| **M7.6-OBS-02** — Backend rejection of unauthorized Subject/component targets | **VERIFIED (Backend)** | `ResultManualEntryIntegrationTest` verifies rejection of unauthorized or out-of-scope targets. |
| **M7.6-OBS-03** — Historical allocation/publication dependency change warnings | **VERIFIED** | `ResultManualEntryIntegrationTest` + `ManualResultEntryPage.tsx` surface `dependencyChanged` & `resumeWarnings` while preserving historical policy binding. |
| **M7.6-OBS-04** — Browser draft navigation & input preservation | **VERIFIED (Vitest `jsdom`) / NOT_EXECUTED (Live Browser)** | `results-staging-workflows.test.tsx` verifies `409` stale edit preserves entered `'86.25'`; live browser acceptance deferred to Phase 09. |

## 5. Exact Test Commands & Outcomes (No Double-Counting)

### Backend Integration Tests (Disposable MySQL 8.4.0 on `127.0.0.1:33371`)
Command:
`mvn -B test -Dtest=ResultReferenceIntegrationTest,ResultPolicyIntegrationTest,ResultGovernanceIntegrationTest,ResultStagingIntegrationTest,ResultImportIntegrationTest,ResultManualEntryIntegrationTest -Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-78b\data`
- `ResultGovernanceIntegrationTest`: **12/12 PASS** (0 failures, 0 errors, 0 skipped)
- `ResultImportIntegrationTest`: **9/9 PASS** (0 failures, 0 errors, 0 skipped)
- `ResultManualEntryIntegrationTest`: **5/5 PASS** (0 failures, 0 errors, 0 skipped)
- `ResultPolicyIntegrationTest`: **12/12 PASS** (0 failures, 0 errors, 0 skipped)
- `ResultReferenceIntegrationTest`: **8/8 PASS** (0 failures, 0 errors, 0 skipped)
- `ResultStagingIntegrationTest`: **10/10 PASS** (0 failures, 0 errors, 0 skipped)
- **Backend Total:** **56/56 PASS**

### Frontend Tests, TypeScript & Production Build (Mocked `jsdom` Vitest + `tsc` + `vite build`)
1. `npx tsc -b`: **PASS** (exit code `0`)
2. `npx vitest run src/test/results-setup-governance.test.tsx src/test/results-staging-workflows.test.tsx src/test/bulk-student-import.test.tsx` + `npm run build`:
   - `results-setup-governance.test.tsx`: **7/7 PASS**
   - `results-staging-workflows.test.tsx`: **4/4 PASS**
   - `bulk-student-import.test.tsx` (Phase 06 regression): **11/11 PASS**
   - **Vitest Run Total:** **22/22 PASS**
   - `npm run build` (`tsc && vite build`): **PASS** (`✓ 2516 modules transformed`, `✓ built in 18.26s`)
3. Note on `academic-management.test.tsx` (Phase 5.3 suite): **5/6 PASS**, 1 pre-existing stale nav-label assertion from Phase 5.3 expecting `['Courses', 'Subjects & Labs', 'Regulations']` instead of `['Academic Years', 'Courses', 'Subjects & Labs', 'Regulations']` (Phase 06 addition; unrelated to Phase 07).

## 6. Defects & Changed Files
No backend or frontend code changes were required during Module 7.8-B; all Phase 07 integration and frontend checks passed as implemented.

## 7. Remaining Blockers, Limitations & Stage 7.8-C Readiness
- **Preserved Limitations:** `0/6` actual university export verification, SPPU conversion contradiction blocker, `DV-06-05` remaining production multi-instance parser profiling, `DV-06-11` deployment remediation, `IG-07-01`–`10`, and deferred Owner manual browser acceptance (Phase 09).
- **Stage 7.8-C Readiness:** Consolidated integration verification is **COMPLETE** (`56/56` backend integration tests PASS on disposable MySQL 8.4.0 V22; `22/22` focused frontend Result + Phase 06 import Vitest tests PASS; `tsc` and `vite build` PASS). Ready for **Stage 7.8-C** preparation.
