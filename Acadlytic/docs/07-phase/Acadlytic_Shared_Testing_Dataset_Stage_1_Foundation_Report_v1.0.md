# Acadlytic — Shared Testing Dataset Stage 1: Foundation Report v1.0

**Date:** 2026-12-18  
**Repository:** `C:\React\Acadlytic`  
**Git Baseline:** `fc0c5da5a20cf31af920d107b43cedeeff1e3654` (`V22`, `76` base tables)  
**Dataset Version:** `1.0.0` (`STAGE_1_FOUNDATION`)  
**Status:** **STAGE 1 FOUNDATION COMPLETE — ARTIFACTS & PARSER VERIFIED — READY FOR PHASE 08 EXTENSION**

---

## 1. Dataset Directory & Generated Files (`testing/shared-dataset/`)

- `testing/shared-dataset/manifest.json` — Dataset manifest, entity counts, canonical business-key fingerprints (`DOC-02`), and artifact SHA-256 digests.
- `testing/shared-dataset/checksums.sha256` — Deterministic SHA-256 checksums for all generated XLSX/CSV files.
- `testing/shared-dataset/README.md` — Exact generation, verification, isolation, and reset instructions.
- `testing/shared-dataset/scripts/generate_dataset.py` — Deterministic Python 3.11 stdlib generator (fixed ZIP timestamp `1980-01-01 00:00:00`).
- `testing/shared-dataset/data/`:
  - `colleges_and_academics.json`
  - `students_and_allocations.json`
  - `result_configurations.json`
  - `manual_entry_fixtures.json`
  - `expected_staging_outcomes.json`
  - `scenario_matrix.json`
- `testing/shared-dataset/files/`:
  - `long_results.csv`
  - `long_results.xlsx`
  - `wide_results.xlsx`
  - `grouped_headers_results.xlsx`
  - `mixed_context_partial_release.xlsx`
  - `corrected_reimport_v2.xlsx`
- Verification test class:
  - `backend/src/test/java/com/acadlytic/modules/results/SharedDatasetStage1VerificationTest.java`

---

## 2. Fixture Inventory & Record Counts

- **Colleges:** `3` synthetic institutions (`COL-AFF-01` Affiliated, `COL-AUT-01` Autonomous, `COL-IND-01` Independent).
- **Academic Years:** `3` (`2023-2024`, `2024-2025`, `2025-2026`).
- **Courses / Batches / Published Curricula:** `6` UG/PG Courses (`BCA`, `BCOM`, `BTECH-CS`, `MSC-DS`, `BBA`, `PGDM`), `6` Batches (each with Section `A`), `6` `PUBLISHED` Curricula.
- **Subjects:** `10` Subject definitions covering `THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR` and `CORE`, `ELECTIVE`, `NON_CREDIT` requirements.
- **Students:** `60` synthetic Students (`STU-001`–`STU-060`) with leading-zero (`0026BCA001`, etc.) and alphanumeric (`24BCOMA002`, etc.) Hall Tickets, elective selections (`CS104E` / `CS105E`), `4` Senior-entry Students (`STU-057`–`058` with historical placement; `STU-059`–`060` without historical placement), `2` issuer-scoped external identifiers, and `1` directional Subject equivalence.
- **Result Configurations:** `3` Academic Authorities, `3` Regulations, `3` Policies (`IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, `IMPORT_AND_VERIFY`; metrics `SGPA`, `CGPA`, `PERCENTAGE`, `GRADE`, `WAM`; `GLOBAL_DEFAULT`, `CUSTOM_COURSE`, `HISTORICAL` bindings), `4` Exam Contexts (`REGULAR`, `SUPPLEMENTARY`, `BACKLOG`, `IMPROVEMENT`), `3` Publication Releases (`FULL`, `PARTIAL`, amended), and `3` Mapping Profile versions (`MP-LONG-STD` v1/v2, `MP-WIDE-GROUPED` v1).

---

## 3. Scenario Coverage & Expected Staging Outcomes

| Scenario ID | Artifact | Expected Staging Disposition | Trace |
|---|---|---|---|
| `DS-F01` | `files/long_results.csv` | `CONFIRMED` (`3` eligible, `0` blocked); preserves `85.50`, `0`, blank+`AB`, `WH`, `44.25` | `AC-75-01`, `AC-74-01` |
| `DS-F02` | `files/long_results.xlsx` | `CONFIRMED` (`3` eligible, `0` blocked); file-format parity with CSV | `AC-75-01`, `AC-74-01` |
| `DS-F03` | `files/wide_results.xlsx` | `CONFIRMED` (`2` eligible, `0` blocked); dynamic Subject columns + `SGPA` | `AC-75-02`, `AC-75-03` |
| `DS-F04` | `files/grouped_headers_results.xlsx` | `PREVIEWED` (`2` eligible, `0` blocked); 2-row merged headers (`B1:C1`, `D1:E1`) | `AC-75-02`, `DV-06-05` |
| `DS-F05` | `files/mixed_context_partial_release.xlsx` | `PARTIALLY_CONFIRMED` (`2` eligible); mixed Regular/Supplementary + Partial release | `OBS-74-03`, `OBS-75-03` |
| `DS-F06` | `files/corrected_reimport_v2.xlsx` | `PREVIEWED`; `UNCHANGED`, `CHANGED`, `ADDED`, `OMITTED` dispositions | `OBS-75-02` |
| `DS-F07` | `data/manual_entry_fixtures.json` | `PREVIEWED`; `PRESENT`, `ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE` | `AC-76-02`, `AC-74-04` |
| `DS-F08` | `data/manual_entry_fixtures.json` | `PREVIEWED` (`0` eligible, `1` blocked: `MISSING_HISTORICAL_PLACEMENT`) | `AC-76-04`, `AC-74-03` |

---

## 4. Reproducibility & Checksum Evidence
Running `python testing/shared-dataset/scripts/generate_dataset.py` twice consecutively produced **byte-for-byte identical** `checksums.sha256` (`b68fbfc5dd77a1cee1ab03aaf8fd577b031c92cdd25cf19d0137a47ce7c39a1b`):
- `files/corrected_reimport_v2.xlsx`: `f6d8e4855b0f8da2516ef31275df5f9ac3e6467e99937f8c06c33661f7e31d34`
- `files/grouped_headers_results.xlsx`: `9fca9a11c9b882c3eea302b4baae9ea7b9cca228c8ec7d98c2a7eca91b90df76`
- `files/long_results.csv`: `f12651315ae750aef836bd98a27998f837af3947f40381491f46e9e10b321ef5`
- `files/long_results.xlsx`: `12cd9e3e94fe7cf2b9f54b525cffa377417c7af632e61c26d82ae1c1025daa29`
- `files/mixed_context_partial_release.xlsx`: `f1aceca0b46202f016b4cb49bd1c7e2177b92a2bcc0f59520e2bfa9ad0bef473`
- `files/wide_results.xlsx`: `73adfeed34290edc447ccfcb35bb10f4d36a76edff639a2299b58acbb62e757c`

---

## 5. Loader Safety Controls & Verification Outcomes

| Check | Command / Mechanism | Outcome |
|---|---|---|
| Deterministic generation | `python testing/shared-dataset/scripts/generate_dataset.py` (2x) + `certutil -hashfile` | **PASS** |
| Manifest referential integrity & checksums | `SharedDatasetStage1VerificationTest#manifestReferentialIntegrityAndArtifactChecksumsMatch` | **PASS** |
| `ResultSpreadsheetParser` compatibility (all 6 CSV/XLSX files) | `SharedDatasetStage1VerificationTest#allGeneratedCsvAndXlsxArtifactsParseWithResultSpreadsheetParser` (`mvn -B test -Dtest=SharedDatasetStage1VerificationTest`: `3/3 PASS`) | **PASS** |
| Fail-closed persistent DB rejection (`3306`, `acadlytic`, non-temp datadir) | `SharedDatasetStage1VerificationTest#failClosedIsolationGuardRejectsPersistentDatabaseTarget` | **PASS** |
| Live disposable MySQL V22 fixture loading & staging execution | Deferred (no disposable MySQL started in this task; persistent DB untouched) | **NOT_EXECUTED** |

---

## 6. Remaining Limitations & Phase 08 Readiness
- **Preserved Limitations:** Actual university export verification remains `0/6` (synthetic fixtures do not certify real university formats); SPPU blocker, `DV-06-05`, `DV-06-11`, `DV-07-01`–`06`, `CUT-OBS-01`–`04`, and `IG-07-01`–`10` remain preserved.
- **Phase 08 Readiness:** Stage 1 Foundation (`DS-F01`–`DS-F08`) is deterministic, parser-verified, and structured for incremental Stage 2 (Validation) extension in Phase 08 without altering stable scenario IDs.
