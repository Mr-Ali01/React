# Acadlytic — Academic Catalog Expansion: Stage 03 V17 Compatibility & MVP Dataset Validation Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 03 — V17 Importer Compatibility & MVP Dataset Validation  
**Dataset Inspected:** `datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1/`  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Flyway `V17` (`44` tables); `52` Global Courses + `52` OU associations preserved.

---

## 1. Task A — V17 Importer Compatibility

### 1.1 Changes Implemented
Updated [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java):
- Replaced the hardcoded `if (next != 16) throw new TargetGuardException("Exactly V1-V15 required")` check with an explicit supported-version allowlist:
  `SUPPORTED_FLYWAY_VERSIONS = Set.of(15, 16, 17)` (fail-closed; no unrestricted `>=` acceptance).
- Preserved contiguous `1..appliedVersion` Flyway history, `success == true`, non-null checksums, and SHA-256 `migrationFingerprint` validation.
- Added explicit `information_schema.TABLES` verification for `REQUIRED_CENTRAL_TABLES` (`universities`, `central_courses`, `university_central_courses`, `central_subjects`, `central_curricula`, `central_semesters`, `central_elective_groups`, `central_curriculum_subjects`), plus `central_subject_requests` (V16+) and `academic_years` (V17).
- Preserved all fail-closed target identity, `GET_LOCK('acadlytic_dataset_import', 5)`, transaction, signature, and `ImportExecutionPolicy` safeguards. V1–V17 migrations were not modified.

### 1.2 Verification Results
- [V17TargetGuardUnitTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17TargetGuardUnitTest.java) (**`1/1 PASS`**, Mockito-mocked JDBC): Verified `V15`, `V16`, and `V17` acceptance and fail-closed rejection for `V14`, `V18`, failed migrations, and missing required tables.
- [GenericAcademicDatasetImporterTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporterTest.java) (**`5` run, `0` failures, `0` errors, `1` skipped**): Existing contract reader/validator unit checks pass (Windows symlink test skipped due to OS privilege).
- [V17ImporterCompatibilityIT.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17ImporterCompatibilityIT.java) (**`1` error — NOT EXECUTED against live Docker MySQL**): Testcontainers `mysql:8.0.36` could not start because Docker Desktop is not running on the host (`//./pipe/dockerDesktopLinuxEngine` unavailable).

---

## 2. Task B — MVP Dataset Validation (`Acadlytic_MVP_Academic_Defaults_v1`)

### 2.1 Integrity & Course Directory Alignment
- **Package Checksums (`package_checksums.sha256`):** `70/70` files verified (`0` mismatches).
- **52 Courses Alignment (`coverage_52_courses.csv` vs [existing_52_courses.json](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/existing_52_courses.json)):** `52/52` exact `source_course_code` match (`0` missing, `0` extra).
- **Supplied Package Counts (`summary.json`):** `14` Curriculum candidates (`72` Semesters, `634` assignments), `106` Subject-only candidates, `740` merged candidate Subject identities.

### 2.2 Java Contract & Validator Results ([MvpAcademicDefaultsValidationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/MvpAcademicDefaultsValidationTest.java) — `1/1 PASS`)
Assembled each candidate via `prepare_release.py` into `@TempDir` and executed `DatasetContractReader.readAndVerify` + `DatasetContractValidator.validate(..., true, existing52Courses, Set.of())`:

- **11 of 14 Curriculum Candidates + `subject_only_candidate` (`106` subjects) PASSED with `0` errors:**
  `OU-BBA-BA`, `OU-BBA-REG`, `OU-BCA-REG`, `OU-BCOM-BA`, `OU-BCOM-CA`, `OU-BCOM-GEN`, `OU-BCOM-HONS`, `OU-MA-ENG`, `OU-MA-HIS`, `OU-MSC-CS`, `OU-MSC-DS`, and `SUBJECT_CATALOG`.
- **3 of 14 Curriculum Candidates FAILED strict `AcademicUnitType` enum deserialization:**
  `AcademicUnitType.java` accepts only `[PROJECT, THEORY, SEMINAR, PRACTICAL, LAB]` (it does **not** include `INTERNSHIP` or `VIVA`):
  - `OU-BBA-RET`: `REF-S5-03`, `REF-S6-03` use `"INTERNSHIP"`
  - `OU-MBA-DAY`: `MB406` uses `"VIVA"`
  - `OU-MCA-REG`: `SIP321` uses `"INTERNSHIP"`
  *(Note: Stage 01 `academic_dataset_contract.md` listed `INTERNSHIP` and `VIVA` in prose; `AcademicUnitType.java` is authoritative.)*

### 2.3 Identifier & Provenance Review (`mapping_review.csv`)
- **Proposed Local `REF-Sx-yy` Codes (`11` rows across `5` courses):** `OU-BBA-BA` (`REF-S6-16`), `OU-BBA-REG` (`REF-S6-22`), `OU-BBA-RET` (`REF-S5-03`, `REF-S6-03`), `OU-MA-ENG` (`REF-S1-06`, `REF-S2-06`, `REF-S3-12`, `REF-S4-09`), `OU-MA-HIS` (`REF-S2-06`, `REF-S3-08`, `REF-S4-06`).
- **Technical Assignment Codes (`243` rows across `12` courses):** Option/slot disambiguation suffixes (`-A`, `-B`, etc.) preserved as technical keys; `OU-MBA-DAY` and `OU-MCA-REG` have `0`.
- **Mixed-Source Defaults:** Preserved as editable `DRAFT`/`UNVERIFIED` reference templates with `source_inventory.json` provenance; no false single-regulation certification claimed.

---

## 3. Task C — Pilot Preparation (`OU-MSC-CS`) & `prepare_release.py` Compatibility

- **`prepare_release.py` Compatibility:** Verified compatible with `DatasetContractReader` and `DatasetContractValidator` (`manifest.json`, `university.json`, `sources.json`, `subjects.json`, `curricula/<courseCode>/v1.json`, and SHA-256 checksums) across all 15 assemblies.
- **`OU-MSC-CS` Pilot Readiness:** Cleanest initial pilot (`0` local `REF-` codes, `4` semesters, `3` elective groups, `38` subjects, `38` assignments, `8` technical option codes, `0` Java validation errors). No release directory or synthetic certification reference was generated.

---

## 4. Remaining Material Blockers & Required Owner Approvals

1. **CLI Execution Policy Restriction ([SignedDirectoryExecutionPolicy.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/SignedDirectoryExecutionPolicy.java#L87-L113)):** `matchesBundle` and `permitsPlan` currently restrict shared-DB CLI `EXECUTE` to `UNIVERSITY_ONLY` and `DIRECTORY_ONLY` (`University` and `CentralCourse` entities only) and reject `CURRICULUM_FULL` / `SUBJECT_CATALOG`. An owner-authorized update to `SignedDirectoryExecutionPolicy` is required before CLI `EXECUTE` of any curriculum/subject release.
2. **Invalid `AcademicUnitType` in 3 Candidates:** Owner decision required to remap `"INTERNSHIP"` (`OU-BBA-RET`, `OU-MCA-REG`) and `"VIVA"` (`OU-MBA-DAY`) to supported values (`PRACTICAL` / `PROJECT` / `SEMINAR`).
3. **Docker / Disposable V17 MySQL Execution Pending:** Start Docker Desktop to run [V17ImporterCompatibilityIT.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17ImporterCompatibilityIT.java) (`OU-MSC-CS` `DRY_RUN` against actual V17 MySQL) before generating an owner-approved release (`academicCertificationRef`, backup/restore evidence, and signed trust-directory grant).
4. **Local `REF-` Code Sign-Off:** Owner review required for the `11` `REF-Sx-yy` identifiers in the 5 affected courses before assembling those batches.
