# Acadlytic — Academic Catalog Expansion: Stage 05A Combined Import Preparation & Verification Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 05A — Combined MVP Dataset Import Preparation, Isolated Rehearsal & Live Dry-Run  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Academic Catalog Expansion Stages 01–04B `APPROVED`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `OU-MSC-CS` pilot committed (`OU-MSC-CS-PILOT-20261212-02`); `-01` and `-02` authorization artifacts/receipts preserved; `DBR-06-01`–`03`, `DV-06-01`–`10`, `ACE-REF-01` preserved.

---

## 1. Combined Canonical Release Inventory & Integrity (`Task A`)

Assembled from `datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1` via `prepare_release.py --all-courses --include-subject-only` into:
`datasets/canonical-releases/osmania-university/06-mvp-combined-reference-curricula-v1/`

- **`datasetId`:** `OU-MVP-COMBINED-REFERENCE-CURRICULA` (`releaseVersion: 1`)
- **`schemaVersion`:** `1.0.0` | **`releaseType`:** `CURRICULUM_FULL` | **`status`:** `CANONICAL_READY` | **`synthetic`:** `false`
- **`academicCertificationRef`:** `ACADLYTIC-OU-MVP-REFERENCE-20261212-V1.1`
- **`datasetFingerprint` (manifest SHA-256):** `46ea5f144c3da209cc46e237478f0f9daa7cec70837a7ed66c79bc9e49a10287`
- **Included Files:** `17` (`university.json`, `sources.json`, `subjects.json`, and `14` `curricula/<courseCode>/v1.json`); `17/17` SHA-256 payload checksums verified.

## 2. Exact Academic Entity Totals & New-Record Counts

| Entity | Combined Total | Existing Pilot (`SKIP_IDENTICAL`) | New (`CREATE`) |
|---|---:|---:|---:|
| `University` (`OU`) | `1` | `1` | `0` |
| `CentralCourse` (`52` global) | `52` (unchanged) | `0` in release | `0` |
| `CentralSubject` | `740` (`634` + `106` subject-only) | `38` | `702` |
| `CentralCurriculum` | `14` | `1` | `13` |
| `CentralSemester` | `72` | `4` | `68` |
| `CentralElectiveGroup` | `94` | `3` | `91` |
| `CentralCurriculumSubject` | `634` | `38` | `596` |
| **Total Planned Operations** | **`1,555`** | **`85`** | **`1,470`** |

## 3. Existing Pilot `SKIP_IDENTICAL` Verification

- Verified `06-mvp-combined-reference-curricula-v1/curricula/OU-MSC-CS/v1.json` is **byte-identical** to `05-msc-cs-reference-curriculum-v1/curricula/OU-MSC-CS/v1.json`.
- Both isolated rehearsal and live `DRY_RUN` resolved all `85` `OU-MSC-CS` pilot operations (`1` University, `38` Subjects, `1` Curriculum, `4` Semesters, `3` Elective Groups, `38` assignments) as `SKIP_IDENTICAL`.

## 4. Persistent Database Baseline (`Task B`)

Read-only inspection of `127.0.0.1:3306/acadlytic` (`TAUFIQALI:3306`, MySQL `8.4.0`, `serverUuid = 73861d76-f045-11ef-8a7a-00ff9913c941`, `44` tables, `17/17` Flyway migrations, `migrationFingerprint = abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`):

| Table | Count | Pre-Dry-Run Row SHA-256 | Post-Dry-Run Row SHA-256 |
|---|---:|---|---|
| `universities` | `1` | `775e0dbe...176c3` | `775e0dbe...176c3` (match) |
| `central_courses` | `52` | `8a045196...2eda4` | `8a045196...2eda4` (match) |
| `university_central_courses` | `52` | `695495d7...effce` | `695495d7...effce` (match) |
| `central_subjects` | `38` | `b17baefe...e9cfa` | `b17baefe...e9cfa` (match) |
| `central_curricula` | `1` | `8a166789...00ae9` | `8a166789...00ae9` (match) |
| `central_semesters` | `4` | `c288e18f...55c9` | `c288e18f...55c9` (match) |
| `central_elective_groups` | `3` | `c4b05e9b...3578a` | `c4b05e9b...3578a` (match) |
| `central_curriculum_subjects` | `38` | `1b6ffea3...5a17b` | `1b6ffea3...5a17b` (match) |
| `colleges` | `10` | `2ea5253b...23ea1` | `2ea5253b...23ea1` (match) |
| `users` | `12` | `be5919b5...baa7c` | `be5919b5...baa7c` (match) |
| `academic_years` | `2` | `7003b01d...ed5a1` | `7003b01d...ed5a1` (match) |
| `courses` / `curricula` | `1` / `1` | `e9a0b78c...` / `b6abfef0...` | Exact match |
| `students` / `student_enrollments` | `0` / `0` | `4f53cda1...2b945` | `4f53cda1...2b945` (match) |

## 5. Fresh Post-Pilot Backup & Isolated Restore (`Task B`)

- **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_post_pilot_pre_combined_20261212.sql`
- **Size / Timestamp:** `247,592` bytes (`2026-12-12T10:56:33`)
- **SHA-256:** `53a1a183edba23574f7fc17c0dccddce359d1b8fc72e7974f49338ae6cee678a`
- **Isolated Restore (`mysql:8.4.0` container `acadlytic-stage05a-rehearsal` on `127.0.0.1:3310`):** Restored `44` tables, `17/17` Flyway migrations, identical `migrationFingerprint`, and pre-existing pilot/operational records. Pre-pilot backup and `acadlytic_manual_verify` preserved.

## 6. Isolated Combined Execution Rehearsal (`Task C`)

Executed `GenericAcademicDatasetImporter` with an isolated disposable `SignedDirectoryExecutionPolicy` (`STAGE05A-REHEARSAL-01` in `%TEMP%`, never touching `C:\ProgramData\Acadlytic\import-trust`):
- **Execution Outcome:** `valid = true`, `transactionOutcome = COMMITTED`, `authorizationOutcome = AUTHORIZED_SIGNED_DIRECTORY`.
- **Committed Counts:** `740` Central Subjects (`702` created, `38` skipped), `14` Central Curricula (`13` created, `1` skipped), `72` Central Semesters (`68` created, `4` skipped), `94` Central Elective Groups (`91` created, `3` skipped), `634` Central Curriculum Subjects (`596` created, `38` skipped), `0` directory mutations (`52` Courses, `52` associations unchanged).

## 7. Post-Execution Relationship & Idempotency Verification

- All `14/14` Central Curricula in the isolated DB were `DRAFT` + `UNVERIFIED`; `0` orphan Subject FKs across `634` assignments.
- Post-execution `DRY_RUN` in the isolated DB returned `valid = true`, `conflicts = []`, `CREATE = 0` across all entities, and `SKIP_IDENTICAL` (`University=1`, `CentralSubject=740`, `CentralCurriculum=14`, `CentralSemester=72`, `CentralElectiveGroup=94`, `CentralCurriculumSubject=634`).

## 8. Directory & Operational Row-Level Preservation

- Existing `52` Global Courses, `52` University-Course associations, `10` Colleges, `12` Users, `2` Academic Years, `1` College Course, `1` College Curriculum, and `0` Student records remained preserved (`0` directory `CREATE`/`UPDATE` operations).

## 9. Live Read-Only Combined `DRY_RUN` Results (`Task D`)

Executed `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` (`83,130,272` bytes, SHA-256 `db8b6eb91efeaad23dbd783c3064e61aeb7e758f37600ee3d98f90c6bb64406d`) against `127.0.0.1:3306/acadlytic`:
- **Exit Code:** `0` | **`valid`:** `true` | **`conflicts`:** `[]` | **`validationErrors`:** `[]`
- **`transactionOutcome`:** `DRY_RUN_NO_MUTATION` | **`authorizationOutcome`:** `DRY_RUN`
- **`plannedOperationsCount`:** `1,555` (`1,470` `CREATE`, `85` `SKIP_IDENTICAL`, `0` `actualOperations`)
- **Post-Dry-Run Row Hashes:** 100% identical to pre-dry-run persistent row hashes (`0` persistent writes).

## 10. Exact Fingerprints

- **Dataset Fingerprint:** `46ea5f144c3da209cc46e237478f0f9daa7cec70837a7ed66c79bc9e49a10287`
- **Importer JAR SHA-256:** `db8b6eb91efeaad23dbd783c3064e61aeb7e758f37600ee3d98f90c6bb64406d`
- **Target Identity:** `acadlytic` @ `jdbc:mysql://127.0.0.1:3306/acadlytic`, `serverUuid = 73861d76-f045-11ef-8a7a-00ff9913c941`, `MySQL = 8.4.0`
- **Migration Fingerprint:** `abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`
- **Backup SHA-256:** `53a1a183edba23574f7fc17c0dccddce359d1b8fc72e7974f49338ae6cee678a`
- **Dry-Run Plan SHA-256:** `5397ef0cf6997ed506125e055d4d81ffcae9356ca67534e751bc2cecceaf1322`

## 11. `EXECUTE` Credential Readiness (`Task E`)

- Verified `acadlytic_user@127.0.0.1` (`ALL PRIVILEGES ON acadlytic.*`) and `GET_LOCK('acadlytic_dataset_import', ...)` (`1`); all four variables (`ACADLYTIC_IMPORT_DB_USER`, `ACADLYTIC_IMPORT_DB_PASSWORD`, `ACADLYTIC_IMPORT_WRITE_DB_USER`, `ACADLYTIC_IMPORT_WRITE_DB_PASSWORD`) + plain `ACADLYTIC_IMPORT_JDBC_URL` are verified ready for Stage 05B `EXECUTE`.
- Verified `C:\ProgramData\Acadlytic\import-trust\authority\operator-public.pem` is installed; operator private key remains external and untouched.

## 12. Proposed Signed Authorization Bindings for Stage 05B

- **Recommended `authorizationRef`:** `OU-COMBINED-MVP-20261212-01`
- **`datasetId`:** `OU-MVP-COMBINED-REFERENCE-CURRICULA` (`releaseVersion: 1`)
- **`datasetFingerprint`:** `46ea5f144c3da209cc46e237478f0f9daa7cec70837a7ed66c79bc9e49a10287`
- **`target`:** `schema=acadlytic`, `hostname=TAUFIQALI`, `port=3306`, `version=8.4.0`, `serverUuid=73861d76-f045-11ef-8a7a-00ff9913c941`, `endpoint=jdbc:mysql://127.0.0.1:3306/acadlytic`, `migrationFingerprint=abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`
- **`backupPath`:** `C:\Users\91846\Documents\dumps\acadlytic_post_pilot_pre_combined_20261212.sql` (`backupSha256: 53a1a183edba23574f7fc17c0dccddce359d1b8fc72e7974f49338ae6cee678a`)
- **`dryRunPlanSha256`:** `5397ef0cf6997ed506125e055d4d81ffcae9356ca67534e751bc2cecceaf1322`
- **`maintenanceConfirmed`:** `true`, **`expiresAt`:** `<= 1h` UTC

## 13. Remaining Limitations & Blockers

1. **Maintenance Window & Operator Signing:** Stage 05B requires stopping the running backend (`task-7945`), reconfirming backup freshness, and interactive operator signing of `OU-COMBINED-MVP-20261212-01`.
2. **Post-Import Governance:** All `14` Curricula enter as `DRAFT` / `UNVERIFIED` and require Super Admin review/publication; `ACE-REF-01`, `DBR-06-01`–`03`, and `DV-06-01`–`10` remain preserved.

## 14. Readiness Verdict

**READY FOR SEPARATELY AUTHORIZED STAGE 05B EXECUTION.**  
Combined release `06-mvp-combined-reference-curricula-v1`, fresh post-pilot backup, isolated MySQL `8.4.0` full execution rehearsal (`1,470` new records committed + idempotent post-run), live read-only `DRY_RUN` (`exitCode = 0`, `valid = true`, `0` persistent writes), and `EXECUTE` credential readiness are all verified.
