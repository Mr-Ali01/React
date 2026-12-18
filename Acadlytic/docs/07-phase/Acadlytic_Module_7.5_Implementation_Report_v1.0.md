# Acadlytic Module 7.5 Implementation Report v1.0

**MODULE 7.5 IMPLEMENTATION COMPLETE — PENDING OWNER TECHNICAL REVIEW & APPROVAL**

## 1. Inspected implementation baseline

- **Persistent Flyway target:** `V17` (44 base tables).
- **Modules 7.1–7.4:** Preserved (`V18`–`V21`, 73 base tables on isolated V21, 42/42 cumulative reported Phase 07 tests, including Module 7.4 `OBS-74-01`–`03` corrections).
- **Reused foundations:** `ResultStagingService`, `ResultStagingRepository`, `ResultRetentionService`, `PolicyAssignmentService`, `DocumentStorageService`, `AcademicTenantSupport`, and `poi-ooxml` / `opencsv` dependencies in `backend/pom.xml`.

## 2. Changed files and actual migration structures

| File | Action | Responsibility |
|---|---|---|
| `backend/src/main/resources/db/migration/V22__result_import_foundation.sql` | Created | Additive V22 schema (3 tables: `result_mapping_profile`, `result_mapping_profile_version`, `result_import_job`) |
| `backend/src/main/java/com/acadlytic/modules/auth/entity/AuditEventType.java` | Modified | Added 7 Module 7.5 audit event types |
| `backend/src/main/java/com/acadlytic/modules/results/dto/ResultImportDtos.java` | Created | Import, inspection, mapping, profile, preview, and confirmation DTOs |
| `backend/src/main/java/com/acadlytic/modules/results/importing/ResultParserProperties.java` | Created | Configurable DV-06-05 parser resource bounds |
| `backend/src/main/java/com/acadlytic/modules/results/importing/ResultParserAdmissionControl.java` | Created | Process-local per-College (1) and per-instance (2) parser concurrency admission |
| `backend/src/main/java/com/acadlytic/modules/results/importing/ResultSpreadsheetParser.java` | Created | Streaming XLSX (SAX + ZIP pre-scan) & CSV parser, magic-byte validation, formula/XXE/macro/external-link rejection, and CSV export cell sanitization |
| `backend/src/main/java/com/acadlytic/modules/results/repository/ResultImportRepository.java` | Created | Tenant-qualified JDBC persistence for import jobs, mapping profiles, and read-only enrollment/subject lookups |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultMappingService.java` | Created | Mapping validation, collision checks, header reconciliation, and reusable profile lifecycle |
| `backend/src/main/java/com/acadlytic/modules/results/service/ResultImportService.java` | Created | Upload, inspection, preview normalization through `ResultStagingService`, diagnostic CSV export, and confirmation delegation |
| `backend/src/main/java/com/acadlytic/modules/results/controller/ResultImportController.java` | Created | Feature-gated (`app.results.import.enabled=true`) REST endpoints under `/api/v1/college/results` |
| `backend/src/test/java/com/acadlytic/modules/results/ResultImportIntegrationTest.java` | Created | Isolated MySQL 8.4.0 integration suite covering `AC-75-01`–`12` and DV-06-05 profiling |

`V22__result_import_foundation.sql` brings the isolated schema total from 73 to **76 base tables** (`InnoDB`, `utf8mb4_0900_bin`), with tenant-qualified foreign keys, optimistic concurrency `version`, and no duplication of V21 staging tables.

## 3. Supported spreadsheet formats and layout limitations

- **Supported formats:** Unencrypted `XLSX` (ZIP magic bytes) and UTF-8 `CSV`.
- **Rejected formats:** Legacy `.xls` / encrypted OLE2, macro-enabled `.xlsm` (`vbaProject.bin`), PDF, and files with `TargetMode="External"` relationships.
- **Supported layouts:** `LONG` (one row per observation/subject) and `WIDE` (one student row with dynamically mapped subject/component/aggregate columns), including up to 3-row grouped headers (`headerRowCount` 1–3) and explicit visible worksheet selection (`selectedSheets`, max 4). Hidden/veryHidden worksheets are rejected.

## 4. Secure parser architecture and configured resource limits

`ResultSpreadsheetParser` uses streaming `CSVReader.readNext()` and streaming XLSX `OPCPackage` + `XSSFReader` + `SAXParserFactory` (`FEATURE_SECURE_PROCESSING=true`, `disallow-doctype-decl=true`, `setXIncludeAware(false)`) preceded by a `ZipInputStream` expansion pre-scan.

| Limit (`app.results.import.parser.*`) | Configured default |
|---|---|
| `maxUploadBytes` | `5 MiB` (5,242,880 bytes) |
| `maxExpandedBytes` / `maxEntryBytes` | `64 MiB` / `16 MiB` |
| `maxZipEntries` / `minInflateRatio` | `512` / `0.01` |
| `maxTotalSheets` / `maxSelectedSheets` | `32` / `4` |
| `maxHeaderRowsPerSheet` / `maxMappedColumns` | `3` / `256` |
| `maxDataRows` / `maxVisitedCells` | `2,000` / `100,000` |
| `maxCellTextBytes` / `maxSharedStrings` / `maxSharedStringsBytes` | `8 KiB` / `100,000` / `16 MiB` |
| `maxParseDurationMs` | `15,000 ms` |
| `maxConcurrentPerCollege` / `maxConcurrentPerInstance` | `1` / `2` (process-local) |

## 5. DV-06-05 profiling measurements, adversarial test results and remaining risks

- **Representative 1,000-row x 5-column XLSX (`ac75_10And11_dv0605AdversarialAndResourceProfilingAndSafeDiagnostics`):**
  - Observed: `durationMs=125`, `visitedCells=5005`, `expandedBytes=210115`, `heapDeltaBytes=4124288` (~3.93 MiB).
- **Adversarial checks (PASS):** OLE2 `.xls` magic bytes rejected (`400`), `vbaProject.bin` macro workbook rejected (`400`), `TargetMode="External"` relationship rejected (`400`), `<!DOCTYPE` XXE payload rejected (`400`), per-College concurrency admission (`1` concurrent parse) enforced, and formula-like cells in diagnostic CSV exports escaped with `'`.
- **Remaining risks / limitations:** `ResultParserAdmissionControl` is process-local (multi-instance deployments require distributed coordination before raising production limits); production profiling under full multi-tenant concurrent load remains `NOT_EXECUTED` in this isolated environment.

## 6. Mapping configuration and reusable profile lifecycle

- `ResultMappingService` validates required student identifier targets, value targets, and collision uniqueness, and supports `create`, `load`, `version`, and `archive` on `result_mapping_profile` / `result_mapping_profile_version` with optimistic concurrency.
- Applying a saved profile revalidates actual file headers (`reconcileHeaders`), flagging `headerSignatureMismatch`, `MISSING_COLUMN`, and `UNMAPPED_FIELD` diagnostics. One-time overrides on `POST /imports/{id}/previews` do not mutate saved profile versions.

## 7. Academic context, historical policy and normalized observation contracts

- `ResultImportService` maps rows into `ResultStagingDtos.CandidateStageCommand` and `ObservationInput`, preserving raw tokens, source types (`STRING`, `NUMERIC`, `FORMULA_CACHED`, `FORMULA_MISSING_CACHE`, `BLANK`), and 1-based physical coordinates.
- Distinguishes `ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE`, `UNKNOWN_TOKEN`, and `UNSUPPORTED_DECIMAL_PRECISION` (rejecting >10 fractional digits without silent truncation). Formula cells without cached values produce `FORMULA_MISSING_CACHED_VALUE` (never `0`). Numeric cells on identifiers emit `POTENTIAL_LEADING_ZERO_LOSS` warnings.
- Mixed examination contexts per row/partition use `ObservationInput.examContextId` and `publicationReleaseId`, resolving independent policies per partition via Module 7.4.

## 8. Preview, issue, duplicate and corrected-reimport behavior

- `generatePreview(...)` stages candidates via `ResultStagingService.stageCandidate(...)` and persists `ImportPreviewSummary` distinguishing `sourceRows`, `distinctStudents`, `distinctEnrollments`, `totalObservations`, `totalPartitions`, `eligiblePartitions`, `blockedPartitions`, `warningCount`, `unresolvedIdentifierCount`, `unresolvedMappingCount`, `duplicateCount`, and `conflictCount`.
- Pre-confirmation mapping changes increment `jobRevision` and `candidate.currentRevision`, invalidating stale confirmations. `POST /imports?previousJobId=...` links corrected-file reimports while preserving original sources and confirmed evidence.

## 9. Corrected Module 7.4 integration and confirmation safeguards

- `confirmImport(...)` delegates directly to `ResultStagingService.confirmCandidate(...)`, preserving `OBS-74-01`–`03` partial continuation, confirmed partition immutability, whole-request idempotency, and per-partition policy bindings.

## 10. Actual API routes and authorization

Under `/api/v1/college/results` (gated by `app.results.import.enabled=true`, `COLLEGE_OWNER` / `COLLEGE_ADMIN`, session + CSRF):

- `GET /imports/template`, `GET /imports`, `GET /imports/{id}`, `POST /imports` (multipart), `POST /imports/{id}/previews`, `POST /imports/{id}/confirmations`, `POST /imports/{id}/discard`, `GET /imports/{id}/diagnostics`
- `GET /mapping-profiles`, `GET /mapping-profiles/{id}`, `POST /mapping-profiles`, `POST /mapping-profiles/{id}/versions`, `POST /mapping-profiles/{id}/archive`

## 11. Approved acceptance criteria verification matrix

| ID | Description | Status | Evidence |
|---|---|---|---|
| AC-75-01 | Dynamic standard long XLSX/CSV | PASS | `ac75_01And02And04_longAndWideXlsxAndCsvParityAndSheetSelection` |
| AC-75-02 | Equivalent wide dataset | PASS | `ac75_01And02And04_longAndWideXlsxAndCsvParityAndSheetSelection` |
| AC-75-03 | Grouped headers with repeated INT | PASS | `ac75_03And05And09_groupedHeadersSavedProfileRevalidationAndOneTimeChange` |
| AC-75-04 | Explicit worksheet selection | PASS | `ac75_01And02And04_longAndWideXlsxAndCsvParityAndSheetSelection` |
| AC-75-05 | Saved profile with changed header | PASS | `ac75_03And05And09_groupedHeadersSavedProfileRevalidationAndOneTimeChange` |
| AC-75-06 | Missing Subject, column and cell | PASS | `ac75_06And07And08_blankZeroAbsentWithheldFormulaPrecisionAndReimportLineage` |
| AC-75-07 | Blank, zero, withheld, unknown token | PASS | `ac75_06And07And08_blankZeroAbsentWithheldFormulaPrecisionAndReimportLineage` |
| AC-75-08 | Pre-confirmation mapping change | PASS | `ac75_06And07And08_blankZeroAbsentWithheldFormulaPrecisionAndReimportLineage` |
| AC-75-09 | One-time mapping change | PASS | `ac75_03And05And09_groupedHeadersSavedProfileRevalidationAndOneTimeChange` |
| AC-75-10 | Oversized/malformed/adversarial file | PASS | `ac75_10And11_dv0605AdversarialAndResourceProfilingAndSafeDiagnostics` |
| AC-75-11 | Safe diagnostic report export | PASS | `ac75_10And11_dv0605AdversarialAndResourceProfilingAndSafeDiagnostics` |
| AC-75-12 | Generic synthetic fixtures only (0/6 exports) | PASS | `ResultImportIntegrationTest` (synthetic fixtures only; no university scheme claim) |

## 12. Exact focused test commands and observed results

Executed against a disposable isolated MySQL 8.4.0 daemon (`127.0.0.1:33371`, `--datadir=%TEMP%\acadlytic-71-8je4qyl3\data`, stopped after verification):

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultImportIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```
- **Result:** **6/6 passed** (`Tests run: 6, Failures: 0, Errors: 0, Skipped: 0`, 82.25 s, `BUILD SUCCESS`).

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultStagingIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```
- **Result:** **10/10 passed** (`Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, 64.90 s, `BUILD SUCCESS`).

Full backend/frontend suites and browser automation: `NOT_EXECUTED` (outside Module 7.5 scope).

## 13. Fresh/upgrade migration evidence and existing-data preservation

- Both an empty schema migrated directly through V22 and a populated V17 fixture upgraded through V18–V22 produced **76 base tables**, passed `--spring.jpa.hibernate.ddl-auto=validate`, and preserved legacy `hall_ticket_number = '0007'` and `curricula.status = 'PUBLISHED'`.

## 14. V17 feature-disabled compatibility

- With `--app.results.import.enabled=false` on V17, `resultImportController` and `resultCandidateController` beans were not registered, and `/api/v1/college/academic-years` and `/api/v1/college/students` returned `200 OK`.

## 15. IG-07-01–10 compliance

- University-independent design preserved; no SPPU/OU assumptions, no auto-creation of Students/enrollments/allocations, no authoritative Result writes or calculations, persistent target remains `V17`, Master Context untouched, and no unauthorized git commit/push performed.

## 16. Remaining limitations and Module 7.6 dependency readiness

- Actual university export compatibility remains **0/6**; SPPU conversion contradiction remains blocked; DV-06-11 pre-deployment remediation remains required.
- Module 7.4's `ResultStagingService` and Module 7.5's `V22` schema are ready for Module 7.6 (Individual Manual Result Entry).
