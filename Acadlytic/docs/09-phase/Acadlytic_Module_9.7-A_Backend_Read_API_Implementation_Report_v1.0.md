# Acadlytic — Module 9.7-A Backend Read-Only API Extensions Implementation Report v1.0

**Stage:** 9.7-A — Authorized Backend Read-Only API Extensions (`BE-97-01`–`08`)  
**Phase:** 09 — Result Processing & Calculation  
**Status:** IMPLEMENTED & VERIFIED — READY FOR OWNER REVIEW  
**Date:** 2026-12-19  
**Git Baseline:** `ecaea55` (Phase 08 `DEVELOPMENT_CLOSED`; uncommitted Phase 09 work preserved)  
**Database Baseline:**
- Persistent development database `127.0.0.1:3306/acadlytic` untouched at **Flyway `V23` (`83` base tables)**.
- Isolated verification database: owner-managed MySQL `8.4.0` on `127.0.0.1:33371` (`datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data`), **Flyway `V24` (`98` base tables)**, verified in `@BeforeAll`.

---

## 1. Implementation Summary

Stage 9.7-A implements all **6 new read-only GET endpoints** and **2 existing GET endpoint extensions** (`BE-97-01`–`08`) under `/api/v1/college/results`, strictly read-only, tenant-isolated, feature-gated off by default (`app.results.processing.enabled=false`, `app.results.records.enabled=false`), and without any `V1`–`V24` migration or calculation-engine duplication.

---

## 2. Changed & Added Files

| File | Purpose |
|---|---|
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultValidationRepository.java` | Added `listReadinessQueueFiltered` (`BE-97-01`) supporting academic year, course, batch, semester, exam context, publication release, readiness state, and Hall Ticket/student search. |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultProcessingDtos.java` | Added `DiscrepancyQueueRowView`, `DiscrepancyComponentDetailView`, `DiscrepancySubjectDetailView`, `DiscrepancyDetailView` (`BE-97-02`–`03`). |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultProcessingFoundationRepository.java` | Added `listDiscrepancyQueue`, `countDiscrepancyQueue`, `listComponentDetailsByRevision`, `findDiscrepancyDetail`, `listRecalculationRunRevisions`, and `findSemesterAggregateMapByRevision` (`BE-97-02`, `03`, `08`). |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultProcessingOrchestratorService.java` | Added read-only `listEligiblePartitions` (filtered), `listDiscrepancyQueue`, and `getDiscrepancyDetail` (`BE-97-01`–`03`). |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultProcessingController.java` | Extended `GET /eligible-partitions` with filter params and added `GET /discrepancies/queue` and `GET /discrepancies/{revisionId}` (`BE-97-01`–`03`). |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultRecordsDtos.java` | Added DTOs for `BE-97-04`–`07` (`StudentResultDirectoryRowView`, `StudentResultDetailView`, `SemesterResultDirectoryRowView`, `StudentAttemptHistoryView`). |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultRecordsRepository.java` | Implemented read-only queries against `V24` authoritative tables for `BE-97-04`–`07`, prioritizing `FINAL`/non-blocked attempts and preserving leading-zero Hall Tickets and exact `DecimalText` values. |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultRecordsService.java` | Implemented `@Transactional(readOnly = true)` tenant-scoped service methods for `BE-97-04`–`07`. |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultRecordsController.java` | Exposed `/api/v1/college/results/records/*` gated by `app.results.records.enabled=true` and `COLLEGE_OWNER`/`COLLEGE_ADMIN` (`BE-97-04`–`07`). |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultRecalculationDtos.java` | Added `RecalculationRevisionOutcomeView` and `RecalculationRunDetailView` (`BE-97-08`). |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultRecalculationService.java` | Enriched `getRunDetail(runId)` with `V20` intent and immutable successor revision outcomes (`BE-97-08`). |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultRecalculationController.java` | Updated `GET /recalculation/runs/{runId}` return type to `RecalculationRunDetailView` (`BE-97-08`). |
| `backend/src/test/java/com/acadlytic/modules/results/ResultStage97AReadApiIntegrationTest.java` | Focused integration tests covering `BE-97-01`–`08`, security, tenant isolation, leading-zero Hall Tickets, exact decimals, and `V23` feature-disabled startup compatibility. |

---

## 3. Individual `BE-97-01`–`08` Dispositions & API Inventory

All paths relative to `/api/v1/college/results`:

| ID | Method & Path | Supported Filters / Params | Response DTO & Disposition |
|---|---|---|---|
| `BE-97-01` | `GET /processing/eligible-partitions` | `readinessState`, `academicYearId`, `courseId`, `batchId`, `semesterId`, `examContextId`, `publicationReleaseId`, `search`, `page`, `size` | `Page<ReadinessQueueRowView>` — **VERIFIED** |
| `BE-97-02` | `GET /processing/discrepancies/queue` | `discrepancyState`, `courseId`, `semesterId`, `reviewableOnly`, `search`, `page`, `size` | `Page<DiscrepancyQueueRowView>` (`reviewable` vs `nonReviewableReason`) — **VERIFIED** |
| `BE-97-03` | `GET /processing/discrepancies/{revisionId}` | Path `revisionId` | `DiscrepancyDetailView` (official/calculated/effective subjects & components, rule, reviews) — **VERIFIED** |
| `BE-97-04` | `GET /records/students` | `courseId`, `batchId`, `semesterId`, `search`, `page`, `size` | `Page<StudentResultDirectoryRowView>` (processed enrollments only) — **VERIFIED** |
| `BE-97-05` | `GET /records/students/{enrollmentId}` | Path `enrollmentId`, optional `semesterId` | `StudentResultDetailView` (semester tabs, subjects, configured metrics only, lineage) — **VERIFIED** |
| `BE-97-06` | `GET /records/semesters` | `academicYearId`, `courseId`, `batchId`, `semesterId`, `examContextId`, `search`, `page`, `size` | `Page<SemesterResultDirectoryRowView>` — **VERIFIED** |
| `BE-97-07` | `GET /records/students/{enrollmentId}/attempts` | Path `enrollmentId`, optional `semesterId` | `StudentAttemptHistoryView` (attempts, revisions, source partitions, effective contributions) — **VERIFIED** |
| `BE-97-08` | `GET /recalculation/runs/{runId}` | Path `runId` | `RecalculationRunDetailView` (run, intent, immutable successor revisions & persisted deltas) — **VERIFIED** |

---

## 4. Screen-Wise `UI-97-01`–`15` API Readiness Mapping

- **Ready for Stage 9.7-B1 (`UI-97-01`–`03`):** `GET /processing/dashboard`, `GET /processing/eligible-partitions` (`BE-97-01`), `POST /processing/preview`, `POST /processing/confirm`.
- **Ready for Stage 9.7-B2 (`UI-97-04`–`07`):** `GET /processing/requests`, `GET /processing/requests/{id}`, `POST /processing/requests/{id}/retry-failed`, `GET /processing/discrepancies/queue` (`BE-97-02`), `GET /processing/discrepancies/{revisionId}` (`BE-97-03`), `POST /processing/discrepancies/review`.
- **Ready for Stage 9.7-B3 (`UI-97-08`–`11`):** `GET /records/students` (`BE-97-04`), `GET /records/students/{enrollmentId}` (`BE-97-05`), `GET /records/semesters` (`BE-97-06`), `GET /records/students/{enrollmentId}/attempts` (`BE-97-07`).
- **Ready for Stage 9.7-B4 (`UI-97-12`–`15`):** `GET /recalculation/intents`, `POST /recalculation/preview` (`COLLEGE_OWNER` only), `POST /recalculation/confirm` (`COLLEGE_OWNER` only), `GET /recalculation/runs`, `GET /recalculation/runs/{runId}` (`BE-97-08`).

---

## 5. Authorization, Feature-Gate Matrix & Research Traceability

- `COLLEGE_OWNER` & `COLLEGE_ADMIN`: Authorized for all read endpoints (`BE-97-01`–`08`); `COLLEGE_OWNER` only for recalculation preview/confirm.
- `SUPER_ADMIN`: Denied (`403 Forbidden`) across all `/processing/*`, `/records/*`, and `/recalculation/*` endpoints.
- Feature Gates: `app.results.processing.enabled=false` and `app.results.records.enabled=false` by default (`V23` compatibility verified in `v23FeatureDisabledCompatibility_startsCleanlyWithoutPhase09Controllers`).
- Traceability: Preserves `BD-97-01–13`, `BE-97-01–08`, `IG-97-01–10`, `BD-09-01–27`, `IG-09-01–23`, `RC-01–35`, `RI-01–26`, and `RA-01–12`.

---

## 6. Executed Verification Results (Post-Final-Edit, Isolated MySQL `33371`, `V24`)

### Newly Executed Tests
- Command: `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=ResultStage97AReadApiIntegrationTest,ResultProcessingOrchestrationIntegrationTest,ResultRecalculationIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"`
  - `ResultStage97AReadApiIntegrationTest`: **2 / 2 PASS**
  - `ResultProcessingOrchestrationIntegrationTest`: **2 / 2 PASS**
  - `ResultRecalculationIntegrationTest`: **1 / 1 PASS**
  - **Total Newly Executed:** **5 / 5 PASS** (`BUILD SUCCESS`).

### Reused Valid Baselines (Not Re-Run, Not Double-Counted)
- Module 9.2 Focused Baseline: **8 / 8 PASS**.
- Module 9.3 Focused Baseline: **6 / 6 PASS**.
- Module 9.4 Focused Baseline: **6 / 6 PASS**.
- Module 9.1 / 9.5 / 9.6 Unit & Foundation Baselines (`ResultProcessingFoundationIntegrationTest` **5 / 5**, `ResultProcessingOrchestrationUnitTest` **1 / 1**, `ResultRecalculationUnitTest` **1 / 1**).

---

## 7. Persistent & Isolated Database Verification, Limitations & Readiness

- Persistent `127.0.0.1:3306/acadlytic` remains untouched at **Flyway `V23` (`83` base tables)**.
- Isolated MySQL `8.4.0` on `127.0.0.1:33371` verified at **Flyway `V24` (`98` base tables)** before every integration test.
- Preserved limitations: `DV-06-05`, `DV-06-11`, `DV-08-04`, `DV-08-11`, `DV-09-01`–`11`, `EXT-07-01`–`02`, Module 9.8 closure gates, Shared Testing Dataset Stage 3, and combined Phase 07–09 manual browser acceptance.
- **Module 9.7-B1 Readiness Verdict:** **READY FOR STAGE 9.7-B1** upon Owner review and approval.
