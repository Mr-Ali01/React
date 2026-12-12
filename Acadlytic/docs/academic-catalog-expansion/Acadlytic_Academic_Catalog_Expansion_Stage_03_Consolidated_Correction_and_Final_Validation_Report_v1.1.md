# Acadlytic — Academic Catalog Expansion: Stage 03 Consolidated Correction & Final Technical Validation Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 03 — Consolidated Correction (`BD-ACE-01`–`04`) & Final Technical Validation  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; `337e5ed`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `52` Global Courses + `52` OU associations preserved; `DBR-06-01`–`03` & `DV-06-01`–`10` preserved.

---

## 1. BD-ACE-01–04 Implementation Evidence

### 1.1 `BD-ACE-01` — Academic Unit Classification Correction
- Preserved `AcademicUnitType.java` (`[THEORY, PRACTICAL, LAB, PROJECT, SEMINAR]`) with zero enum or schema changes.
- Created versioned package `datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1/` (original `v1` preserved untouched) applying the approved mappings across both `subjects.json` and `curricula/<courseCode>/v1.json`:
  - `OU-BBA-RET`: `REF-S5-03` (`INTERNSHIP` → `PRACTICAL`), `REF-S6-03` (`INTERNSHIP` → `PRACTICAL`)
  - `OU-MCA-REG`: `SIP321` (`INTERNSHIP` → `PRACTICAL`)
  - `OU-MBA-DAY`: `MB406` (`VIVA` → `PRACTICAL`)
- Preserved original `sourceUnitType` values (`INTERNSHIP` / `VIVA`) in `mapping_review.csv` and `academic_rows.*` while recording `mappedUnitType = PRACTICAL` and `BD-ACE-01` notes; regenerated `package_checksums.sha256` (`70/70` files) and updated `summary.json` (`packageVersion: "v1.1"`, `bdAce01Corrections: 4`).
- Updated [academic_dataset_contract.md](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/academic_dataset_contract.md) so `defaultUnitType` and `unitType` list `THEORY | PRACTICAL | LAB | PROJECT | SEMINAR`.

### 1.2 `BD-ACE-02` & `BD-ACE-04` — Reference Codes & Editable Reference Templates
- Accepted `11` local `REF-Sx-yy` codes across `5` courses and `243` technical assignment codes across `12` courses without inventing official codes.
- Preserved mixed-source editable `DRAFT` / `UNVERIFIED` reference-template approach; remaining `38` courses remain deferred post-MVP.

### 1.3 `BD-ACE-03` — Signed Execution Policy Expansion
Updated [SignedDirectoryExecutionPolicy.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/SignedDirectoryExecutionPolicy.java):
- Extended `ALLOWED_RELEASE_TYPES` to `UNIVERSITY_ONLY`, `DIRECTORY_ONLY`, `SUBJECT_CATALOG`, and `CURRICULUM_FULL` (`FULL` remains **denied**).
- Enforced release-specific `permitsPlan` rules:
  - `SUBJECT_CATALOG`: `University` & `CentralCourse` must be `SKIP_IDENTICAL` only; `CentralSubject` permits `CREATE` / `SKIP_IDENTICAL`; `REJECT_CONFLICT` and curriculum entities are **denied**.
  - `CURRICULUM_FULL`: `University` & `CentralCourse` must be `SKIP_IDENTICAL` only (blocks unauthorized directory `CREATE` or modifications); `CentralSubject`, `CentralCurriculum`, `CentralSemester`, `CentralElectiveGroup`, and `CentralCurriculumSubject` permit `CREATE` / `SKIP_IDENTICAL` only; `REJECT_CONFLICT` is **denied**.
- Preserved RSA-2048 SHA256withRSA signature, backup SHA-256, `datasetFingerprint`, target `schema`/`serverUuid`/`migrationFingerprint`, `dryRunPlanSha256`, one-shot attempt receipt, and `GET_LOCK` serialization.

---

## 2. Exact Modified Source & Dataset Files

- **Modified Source:**
  - [GenericAcademicDatasetImporter.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporter.java) (explicit `V15`/`V16`/`V17` allowlist + required schema table verification)
  - [SignedDirectoryExecutionPolicy.java](file:///C:/React/Acadlytic/backend/src/main/java/com/acadlytic/modules/academic/importer/SignedDirectoryExecutionPolicy.java) (`SUBJECT_CATALOG` & `CURRICULUM_FULL` scoped execution policy)
- **Modified Docs & Handoff:**
  - [academic_dataset_contract.md](file:///C:/React/Acadlytic/docs/academic-catalog-expansion/research-handoff/academic_dataset_contract.md)
- **Created Dataset Package:**
  - `datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1/` (`70` checksum-verified files)
- **Test Files (Created / Updated):**
  - [MvpAcademicDefaultsValidationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/MvpAcademicDefaultsValidationTest.java)
  - [V17TargetGuardUnitTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17TargetGuardUnitTest.java)
  - [V17ImporterCompatibilityIT.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17ImporterCompatibilityIT.java)
  - [SignedDirectoryPolicyChecks.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/SignedDirectoryPolicyChecks.java) & [SignedDirectoryExecutionPolicyTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/SignedDirectoryExecutionPolicyTest.java)

---

## 3. Focused Validation & Disposable MySQL 8.4.0 V17 Results

**Command Executed:**
```powershell
mvn -f backend/pom.xml test "-Dtest=GenericAcademicDatasetImporterTest,SignedDirectoryExecutionPolicyTest,V17TargetGuardUnitTest,MvpAcademicDefaultsValidationTest,V17ImporterCompatibilityIT"
```
**Overall Result:** **`Tests run: 9, Failures: 0, Errors: 0, Skipped: 1 — BUILD SUCCESS`**

| Test Suite | Result | Verified Coverage |
|---|---:|---|
| [MvpAcademicDefaultsValidationTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/MvpAcademicDefaultsValidationTest.java) | **1/1 PASS** | **14/14** Curriculum candidates, **`subject_only_candidate`** (`106` subjects), and merged `--all-courses --include-subject-only` release (**`14` curricula, `72` semesters, `634` assignments, `740` subjects**) against `52` existing Courses (`0` errors). |
| [SignedDirectoryExecutionPolicyTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/SignedDirectoryExecutionPolicyTest.java) | **1/1 PASS** (`30/30` checks) | `FULL` denied; `SUBJECT_CATALOG` & `CURRICULUM_FULL` authorized plans permitted; unauthorized `CentralCourse CREATE`, `REJECT_CONFLICT`, wrong signer, tampered backup/bytes, stale plan, and replay denied. |
| [V17TargetGuardUnitTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17TargetGuardUnitTest.java) | **1/1 PASS** | Explicit `V15`/`V16`/`V17` allowlist acceptance; `V14`, `V18`, failed migration, and missing schema table rejection. |
| [V17ImporterCompatibilityIT.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/V17ImporterCompatibilityIT.java) | **1/1 PASS** (`mysql:8.4.0`, Flyway `V17`) | V17 target verification; `OU-MSC-CS` pilot `DRY_RUN`; `SignedDirectoryExecutionPolicy`-gated `EXECUTE` persisting `38` Subjects, `1` `DRAFT`/`UNVERIFIED` Curriculum, `4` Semesters, `3` Elective groups, `38` assignments (`COMMITTED`); idempotent re-run (`SKIP_IDENTICAL`); zero changes to existing `CentralCourse` / `UniversityCentralCourse` directory records. |
| [GenericAcademicDatasetImporterTest.java](file:///C:/React/Acadlytic/backend/src/test/java/com/acadlytic/modules/academic/importer/GenericAcademicDatasetImporterTest.java) | **5 run, 0 fail, 1 skipped** | Strict JSON, SHA-256, path-traversal, credit/mark/elective checks (Windows symlink test skipped per OS privilege). |

---

## 4. `OU-MSC-CS` Pilot Dry-Run & Execution Entity Counts (Verified on `mysql:8.4.0` V17)

| Entity | Dry-Run / Execution Outcome | Count |
|---|---|---:|
| `University` (`OU`) | `SKIP_IDENTICAL` | `1` |
| `CentralCourse` (`MSC-CS` / `OU-MSC-CS`) | Unchanged (`0` modifications) | `1` |
| `CentralSubject` | `CREATE` (then `SKIP_IDENTICAL` on re-run) | `38` |
| `CentralCurriculum` | `CREATE` (`DRAFT` + `UNVERIFIED`) | `1` |
| `CentralSemester` | `CREATE` | `4` |
| `CentralElectiveGroup` | `CREATE` | `3` |
| `CentralCurriculumSubject` | `CREATE` | `38` |

---

## 5. Remaining Limitations & Required Owner Authorizations

1. **No Live Persistent Execution Performed:** Persistent `localhost:3306/acadlytic` remains untouched (`0` central subjects/curricula).
2. **Required Before Live `OU-MSC-CS` Pilot Import:**
   - Owner-approved `academicCertificationRef` to assemble the canonical pilot release directory from `Acadlytic_MVP_Academic_Defaults_v1.1` via `prepare_release.py`.
   - Fresh `mysqldump` backup + SHA-256 of `acadlytic`, maintenance window confirmation, and a live read-only CLI `DRY_RUN` against `localhost:3306/acadlytic` to capture exact `targetIdentity` and `planSha256`.
   - Operator-signed grant under `C:\ProgramData\Acadlytic\import-trust\authority\` before CLI `EXECUTE`.
3. **Post-Import Governance:** Imported Curricula enter as `DRAFT` / `UNVERIFIED` and require Super Admin review/publication.

---

## 6. Readiness Verdict

**READY FOR CONTROLLED PILOT DRY-RUN & AUTHORIZED IMPORT.**  
All `14` Curriculum candidates and `106` Subject-only candidates in `Acadlytic_MVP_Academic_Defaults_v1.1` pass strict Java contract validation, `GenericAcademicDatasetImporter` and `SignedDirectoryExecutionPolicy` are verified on `mysql:8.4.0` at **Flyway V17**, and the `OU-MSC-CS` pilot (`38` subjects, `1` curriculum, `4` semesters, `3` elective groups, `38` assignments) is ready for owner-authorized assembly and execution.
