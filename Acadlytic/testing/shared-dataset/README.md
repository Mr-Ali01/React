# Acadlytic Shared Testing Dataset (`testing/shared-dataset/`)

**Version:** `1.0.0` (Stage 1: Foundation)  
**Target Schema Baseline:** Flyway `V22` (MySQL `8.4.0`, `76` base tables)  
**Authoritative Calculations:** None (Stage 1 covers ingestion & staging foundations only)

## Directory Layout
- `manifest.json` — Dataset metadata, entity counts, canonical business-key fingerprints (`DOC-02`), and artifact SHA-256 digests.
- `checksums.sha256` — Deterministic SHA-256 checksums for all generated XLSX/CSV artifacts.
- `data/colleges_and_academics.json` — 3 synthetic Colleges (`AFFILIATED`, `AUTONOMOUS`, `INDEPENDENT`), 6 UG/PG Courses, 3 Academic Years, Batches, Published Curricula, and 10 Subject definitions (`THEORY`, `LAB`, `PRACTICAL`, `PROJECT`, `SEMINAR`; `CORE`, `ELECTIVE`, `NON_CREDIT`).
- `data/students_and_allocations.json` — 60 synthetic Students (leading-zero & alphanumeric Hall Tickets, Senior-entry with/without historical placement, external identifiers, directional Subject equivalences).
- `data/result_configurations.json` — Policies (`IMPORT_OFFICIAL`, `CALCULATE_FROM_DATA`, `IMPORT_AND_VERIFY`), metrics (`SGPA`, `CGPA`, `PERCENTAGE`, `GRADE`, `WAM`), authorities, regulations, exam contexts, publication releases, and mapping profiles.
- `data/manual_entry_fixtures.json` — Manual entry reference observations (`PRESENT`, `ZERO`, `BLANK`, `ABSENT`, `WITHHELD`, `NOT_APPLICABLE`, blocked Senior-entry).
- `data/expected_staging_outcomes.json` & `data/scenario_matrix.json` — Expected Phase 07 staging dispositions and acceptance-criteria traceability.
- `files/` — Deterministic CSV/XLSX artifacts (`long_results.csv`, `long_results.xlsx`, `wide_results.xlsx`, `grouped_headers_results.xlsx`, `mixed_context_partial_release.xlsx`, `corrected_reimport_v2.xlsx`).
- `scripts/generate_dataset.py` — Deterministic generator (stdlib Python 3.11+, fixed ZIP timestamps).

## Regenerate & Verify
```powershell
python testing/shared-dataset/scripts/generate_dataset.py
cd backend
mvn -B test -Dtest=SharedDatasetStage1VerificationTest
```

## Isolation & Safety Rules
- **NEVER** load fixtures into `127.0.0.1:3306/acadlytic`.
- `SharedDatasetStage1VerificationTest` enforces a fail-closed isolation guard rejecting port `3306`, schema `acadlytic`, or non-temporary datadirs before any database write.
- To reset an isolated disposable MySQL database, drop and recreate only the disposable schema on the non-3306 loopback port.
