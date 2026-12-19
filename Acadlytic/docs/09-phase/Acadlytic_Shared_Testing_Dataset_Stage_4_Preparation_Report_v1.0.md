# Acadlytic — Shared Testing Dataset Stage 4 Preparation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Phase:** 09 — Result Processing & Calculation (Combined Phase 07–09 Owner Manual Acceptance Preparation)  
**Owner Manual Acceptance Status:** **PENDING (`NOT_EXECUTED`)**  
**Persistent Database Baseline:** `127.0.0.1:3306/acadlytic`, MySQL `8.4.0`, Flyway `V24`, `98` base tables (**UNTOUCHED**)  
**Isolated Stage 4 UAT Database:** `127.0.0.1:33371/acadlytic_stage4_uat`, MySQL `8.4.0`, datadir `C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`, Flyway `V24`, `98` base tables

---

## 1. Stage 1–3 Preservation & Stage 4 Artifact Checksums

All Stage 1–3 artifacts remain unmodified byte-for-byte. Incremental Stage 4 artifacts:

| Artifact | Size (bytes) | SHA-256 | Purpose |
| :--- | :---: | :--- | :--- |
| [stage4_manifest.json](file:///C:/React/Acadlytic/testing/shared-dataset/stage4_manifest.json) | `798` | `34ab1413117c731d3d79aed62fe42a9431d412ed1034a9adf84084957b3cda9c` | Stage 4 manifest (`datasetVersion: 4.0.0`, `schemaBaseline: V24`, `21` scenarios) |
| [stage4_uat_scenarios.json](file:///C:/React/Acadlytic/testing/shared-dataset/data/stage4_uat_scenarios.json) | `3944` | `4eda9f2f7430079ccdc21c602e4411df44785d1206b67b3fdfab1f20030cdaf9` | Stage 4 UAT scenario registry & `9.67` cumulative calculation spec |
| [stage4_invalid_conflicting.csv](file:///C:/React/Acadlytic/testing/shared-dataset/files/stage4_invalid_conflicting.csv) | `270` | `113001f479aa857d2242e6d55c242a82ab8a667e21a147bae858eff1ac7768a1` | Invalid/conflicting import fixture (`150/100`, duplicate row, `-5`, unknown Hall Ticket) |
| [stage4_uat_loader.mjs](file:///C:/React/Acadlytic/testing/shared-dataset/stage4_uat_loader.mjs) | `2766` | `3465bb39c95b96af871cfb1b7a4acc5ba50d2eb703390d858a60da397b0076fe` | Fail-closed isolated UAT target guard & status verifier |
| [SharedDatasetStage4PreparationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/results/SharedDatasetStage4PreparationTest.java) | — | — | Negative persistent-target guard test + `V24` migration & UAT seeding |

Reused Stage 1–3 fixtures: `long_results.csv`, `long_results.xlsx`, `wide_results.xlsx`, `grouped_headers_results.xlsx`, `mixed_context_partial_release.xlsx`, `corrected_reimport_v2.xlsx`, `colleges_and_academics.json`, `students_and_allocations.json`, `result_configurations.json`, `manual_entry_fixtures.json`.

---

## 2. Isolated UAT Environment & Target Safety

- **Disposable Target Verified:**
  - `mysql = 8.4.0`, `host = 127.0.0.1`, `port = 33371`, `datadir = C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data\`, `schema = acadlytic_stage4_uat`, `base_tables = 98`, `flyway = 24 (V24)`.
- **Fail-Closed Persistent Target Rejection Verified:**
  - `SharedDatasetStage4PreparationTest` verified `SecurityException` when targeting `jdbc:mysql://127.0.0.1:3306/acadlytic` or `jdbc:mysql://127.0.0.1:33371/acadlytic`.
  - `stage4_uat_loader.mjs` explicitly rejects port `3306`, schema `acadlytic`, and any datadir without `acadlytic-71-81`.
- **Seeded Synthetic UAT Entities (`acadlytic_stage4_uat`):**
  - Colleges: `SYN-AFF-01` (`Deccan Affiliated Arts & Science College`) and `SYN-AUT-01` (`Vindhya Autonomous Institute of Technology`).
  - Synthetic Users (passwords injected at seed time via `STAGE4_UAT_PASSWORD` / `-Dstage4.uat.password`, never committed in plaintext): `uat_owner@syn-aff-01.test` (`COLLEGE_OWNER`), `uat_admin@syn-aff-01.test` (`COLLEGE_ADMIN`), `uat_owner@syn-aut-01.test` (`COLLEGE_OWNER`), `uat_superadmin@acadlytic.test` (`SUPER_ADMIN`).
  - Academic Structure: `2025-26`, `BCA`, Curriculum `v1` (`PUBLISHED`), Semesters `1` & `2`, Batch `B2025`, Subjects (`CS101` Theory 4cr, `CS102L` Lab 2cr, `CS104E` Elective 2cr in `ELG1`, `ENV100` Non-Credit 0cr, `CS201` Theory 2cr).
  - Synthetic Students: `STU-UAT-001`..`004` with leading-zero Hall Tickets `0026BCA001`..`0026BCA004`.
  - Result Setup: Authority `OU-SYN`, Regulation `R26-SYN`, Scope `BCA`, Exam Contexts (`NOV-2025-REG`, `APR-2026-REG`, `JUN-2026-SUP`), Publication Releases (`REL-NOV25-FULL`, `REL-APR26-FULL`, `REL-JUN26-SUP`), 4 sealed policies (`UAT_OFFICIAL`, `UAT_CALC`, `UAT_VERIFY`, `UAT_CALC_V2`), and 1 `DEFERRED` recalculation intent.

---

## 3. Focused Preparation Verification Results

- `mvn -f C:\React\Acadlytic\backend\pom.xml -B test "-Dtest=SharedDatasetStage4PreparationTest" "-Dresult.test.isolated-datadir=C:\Users\91846\AppData\Local\Temp\acadlytic-71-81\data"` (`task-4266`): **1/1 PASS** (`BUILD SUCCESS`).
- `node C:\React\Acadlytic\testing\shared-dataset\stage4_uat_loader.mjs`: **PASS** (`VERIFIED_ISOLATED_TARGET`, `base_tables=98`, `flyway=24`, `synthetic_colleges=2`, `synthetic_students=4`).

---

## 4. Preserved Limitations & Governance Boundaries

- Owner manual browser acceptance status: **PENDING (`NOT_EXECUTED`)**.
- Persistent `127.0.0.1:3306/acadlytic` was not modified by Stage 4 preparation.
- Preserved open gates: `EXT-07-01` (`0/6` actual university export verification), `EXT-07-02` (SPPU contradiction blocker), `DV-06-05`, `DV-06-11`, `DV-08-04`, `OBS-97B1-01` production-scale profiling, and Phase 09 formal closure.
