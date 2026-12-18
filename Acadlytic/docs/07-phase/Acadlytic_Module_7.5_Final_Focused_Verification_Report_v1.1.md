# Acadlytic Module 7.5 Final Focused Verification Report v1.1

**MODULE 7.5 FINAL FOCUSED VERIFICATION COMPLETE — READY FOR OWNER APPROVAL**

## 1. Summary of observations

| Observation | Status | Root finding & resolution |
|---|---|---|
| `OBS-75-01` — DV-06-05 resource enforcement | **CORRECTED** | Added pre-allocation `file.getSize()` upload check in `ResultImportService.upload(...)`, CSV record-byte (`maxCsvRecordBytes = 64 KiB`) and multiline quoted-field (`maxCsvMultilineLines = 10`) bounds, per-entry compression-ratio enforcement in `preScanZip(...)`, cooperative interruption (`Thread.currentThread().isInterrupted()`), and formula-error (`t="e"`) handling in `SheetHandler` so formula errors are never misclassified as `FORMULA_CACHED`. |
| `OBS-75-02` — Corrected-file reimport comparison | **CORRECTED** | Previously, `previousJobId` was linked on upload without performing observation comparison on preview. Added `ReimportComparison` / `ReimportDiffItem` in `ResultImportDtos` and `buildReimportComparison(...)` in `ResultImportService.generatePreview(...)`, comparing observations by provisional academic identity (`provisionalKey + academicScopeKey`) regardless of row order and distinguishing `UNCHANGED`, `CHANGED`, `ADDED`, `OMITTED`, and `CONFLICT_WITH_CONFIRMED` without deleting or overwriting previously confirmed or omitted evidence. |
| `OBS-75-03` — Historical mapping and common staging integration | **CORRECTED** | Added scoped directional `result_subject_equivalence` resolution (`findEquivalentSubjectBySourceCode(...)`) and per-column wide `examContextId` / `publicationReleaseId` overrides (`ColumnMapping`), and verified issuer-scoped external identifiers, unselected electives, mixed examination contexts/policies, partial confirmation, and `OBS-74-01`–`03` safeguards through Module 7.4 `ResultStagingService`. |

## 2. Modified files

1. [ResultParserProperties.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/importing/ResultParserProperties.java) — Added `maxCsvRecordBytes` (`65536`) and `maxCsvMultilineLines` (`10`).
2. [ResultSpreadsheetParser.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/importing/ResultSpreadsheetParser.java) — Added CSV record/multiline limits, pre-scan compression-ratio check, full `.rels` external-link check, interruption check, and formula `t="e"` error classification.
3. [ResultImportDtos.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/dto/ResultImportDtos.java) — Added `ReimportComparison`, `ReimportDiffItem`, `ImportPreviewSummary.reimportComparison`, and optional `ColumnMapping.examContextId` / `publicationReleaseId`.
4. [ResultImportRepository.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/repository/ResultImportRepository.java) — Added `findEquivalentSubjectBySourceCode(...)`.
5. [ResultImportService.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/results/service/ResultImportService.java) — Added pre-allocation upload size guard, `buildReimportComparison(...)`, `resolveSubjectWithEquivalence(...)`, and per-column wide context override.
6. [ResultImportIntegrationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/ResultImportIntegrationTest.java) — Added `obs75_01_dv0605EnforcementCsvRecordMultilineFormulaAndPeakMemory`, `obs75_02_correctedReimportComparisonByProvisionalIdentity`, and `obs75_03_historicalEquivalenceExternalIdMixedContextsAndPartialContinuation`.

## 3. Resource-limit enforcement and measured profiling results

- **Single-file 1,000-row x 5-column XLSX (`5,005` visited cells):**
  - `durationMs=63`, `expandedBytes=210115`, `heapDeltaBytes=3791136` (~3.62 MiB).
- **Concurrent admitted parsing (`2` simultaneous 500-row XLSX parses across 2 Colleges under `maxConcurrentPerInstance=2`, `maxConcurrentPerCollege=1`):**
  - `d1=34ms`, `d2=33ms`, JVM `MemoryPoolMXBeans` cumulative peak heap usage `peakHeapPoolBytes=316073224` (~301.4 MiB across the full Spring Boot + Hibernate + Test JVM).
- **DV-06-05 disposition:** Enforced and profiled for single-instance/process-local limits (`ResultParserAdmissionControl` is process-local). Multi-instance distributed rate/concurrency coordination and production-scale load profiling remain a pre-production deployment gate (`DV-06-11`).

## 4. Corrected-reimport & historical mapping verification

- `obs75_02_correctedReimportComparisonByProvisionalIdentity` verified row-order-independent matching by provisional academic identity (`UNCHANGED=1`, `ADDED=1`, `CONFLICT_WITH_CONFIRMED=1`, `OMITTED=1`) with original confirmed and omitted observations preserved intact.
- `obs75_03_historicalEquivalenceExternalIdMixedContextsAndPartialContinuation` verified `result_external_identifier` (`OU_HT:EXT-0099`), directional `result_subject_equivalence` (`OLD-CS101 -> CS101` emitting `SUBJECT_RESOLVED_VIA_EQUIVALENCE`), independent mixed contexts, and partial confirmation (`confirmedPartitions=1`, `skippedPartitions=1`, `jobStatus=PARTIALLY_CONFIRMED`).

## 5. Exact focused test commands and outcomes

Executed against a disposable isolated MySQL 8.4.0 daemon (`127.0.0.1:33371`, `--datadir=%TEMP%\acadlytic-71-8je4qyl3\data`, stopped after verification):

```cmd
mvn -f backend/pom.xml "-Dmaven.compiler.staleMillis=-1" "-Dtest=ResultImportIntegrationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-8je4qyl3\data" test
```

- **Result:** **9/9 passed** (`Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, Time elapsed: 55.29 s, `BUILD SUCCESS`).

## 6. Migration & guardrail preservation

- V1–V22 preserved (`76` base tables at V22, Hibernate `validate` passed, legacy `'0007'` Hall Ticket and `PUBLISHED` Curriculum preserved, V17 feature-disabled compatibility verified).
- Persistent Flyway target remains `V17`; actual university export compatibility remains **0/6**; SPPU conversion blocker, `DV-06-11`, and Master Context remain unchanged; no unauthorized Git commit/push performed.
