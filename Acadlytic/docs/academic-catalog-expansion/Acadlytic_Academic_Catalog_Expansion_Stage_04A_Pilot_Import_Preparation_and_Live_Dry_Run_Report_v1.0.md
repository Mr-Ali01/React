# Acadlytic — Academic Catalog Expansion: Stage 04A Pilot Import Preparation & Live Dry-Run Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 04A — Controlled Pilot Import Preparation & Live Read-Only Dry-Run (`OU-MSC-CS`)  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Academic Catalog Expansion Stages 01–03 `APPROVED` (`BD-ACE-01`–`04`); `337e5ed`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `52` Global Courses + `52` OU associations preserved.

---

## 1. Canonical Pilot Release Inventory (`Task A`)

Assembled from `datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1` via `prepare_release.py` into:
`datasets/canonical-releases/osmania-university/05-msc-cs-reference-curriculum-v1/`

- **`datasetId`:** `OU-MSC-CS-REFERENCE-CURRICULUM` (`releaseVersion: 1`)
- **`schemaVersion`:** `1.0.0`
- **`releaseType`:** `CURRICULUM_FULL`
- **`status`:** `CANONICAL_READY` (`synthetic: false`)
- **`academicCertificationRef`:** `ACADLYTIC-OU-MVP-REFERENCE-20261212-V1.1` *(internal reference-template acceptance ID; not official OU certification)*
- **`datasetFingerprint` (manifest SHA-256):** `46938b075268c6f30571fa25bce78b0686e2b8fad749d1542f2fe97efad36c6f`

| Included File | SHA-256 |
|---|---|
| `university.json` | `bf2a938ef0d8c422aa96426ab39e777940097444c791c8f87b1d36acd9ffb4bd` |
| `sources.json` | `cb3241b5c6b766d15686f14d8f856f37002375c969b189fd4613408f204ef52b` |
| `subjects.json` | `0ccf12e146439178dbd3b2829b86dcec7b628b8f526438b408b905d36326f4a0` |
| `curricula/OU-MSC-CS/v1.json` | `b88436ae38f882af005f4bd1537afa7a41fbd3552dba2da042d845a94e1e8cd0` |

*(Scope strictly limited to `OU-MSC-CS`: `38` Central Subjects, `1` Central Curriculum, `4` Central Semesters, `3` Central Elective Groups, `38` Central Curriculum Subject assignments; no unrelated Course or Subject records included.)*

---

## 2. Persistent Database Preflight (`Task B`)

Read-only inspection of `127.0.0.1:3306/acadlytic`:
- **Database / Host / Port:** `acadlytic` @ `TAUFIQALI:3306`
- **MySQL Version:** `8.4.0`
- **Server UUID:** `73861d76-f045-11ef-8a7a-00ff9913c941`
- **Table Count:** `44`
- **Flyway History:** `17` total, `17` succeeded, `0` failed
- **Migration Fingerprint (`historySha256`):** `abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`
- **Cutover Authorization:** `app.flyway.v17.cutover-authorized` disabled (`false` by default in `application.yml`).
- **Pre-Dry-Run Counts:** `universities=1`, `central_courses=52`, `university_central_courses=52`, `central_subjects=0`, `central_curricula=0`, `central_semesters=0`, `central_elective_groups=0`, `central_curriculum_subjects=0`, `central_subject_requests=0`, `colleges=10`, `users=12`, `academic_years=2`, `course_batches=0`, `batch_sections=0`, `students=0`, `student_enrollments=0`, `courses=1`, `curricula=1`.

---

## 3. Fresh Backup & Isolated Restore Verification (`Task C`)

- **Backup Path (outside repo):** `C:\Users\91846\Documents\dumps\acadlytic_pre_pilot_msc_cs_20261212.sql`
- **Size:** `233,833` bytes
- **Creation Timestamp:** `2026-12-12T09:55:56`
- **SHA-256:** `5333f956853a8fa6d52ad324bcfd9c4aa35b87e9db0636a949fbc4805df3330e`
- **Isolated Restore (`mysql:8.4.0` container `acadlytic-pilot-restore-check` on `127.0.0.1:3310`):**
  - Restored cleanly (`acadlytic`, MySQL `8.4.0`, `44` tables, `17/17` Flyway migrations, `0` failed).
  - Restored `MIGRATION_FINGERPRINT` matched persistent DB (`abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`).
  - Restored counts matched persistent preflight (`universities=1`, `central_courses=52`, `university_central_courses=52`, `central_subjects=0`, `central_curricula=0`, `colleges=10`, `users=12`, `academic_years=2`, `courses=1`, `curricula=1`).
  - Disposable container removed after verification; `acadlytic_manual_verify` untouched.

---

## 4. Importer Build & Live Read-Only Dry-Run (`Task D`)

- **Build Artifact:** `C:\React\Acadlytic\backend\target\acadlytic-backend-0.0.1-SNAPSHOT.jar` (`83,130,272` bytes, SHA-256 `db8b6eb91efeaad23dbd783c3064e61aeb7e758f37600ee3d98f90c6bb64406d`).
- **Live `DRY_RUN` Outcome:**
  - **Exit Code:** `0` | **`valid`:** `true` | **`conflicts`:** `[]` | **`validationErrors`:** `[]`
  - **`transactionOutcome`:** `DRY_RUN_NO_MUTATION` | **`authorizationOutcome`:** `DRY_RUN`
  - **`targetIdentity`:** `acadlytic` @ `jdbc:mysql://127.0.0.1:3306/acadlytic`, `serverUuid=73861d76-f045-11ef-8a7a-00ff9913c941`, `MySQL=8.4.0`, `migrationFingerprint=abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0` *(Note: `VerifiedDbTarget.description()` still prints static `, Flyway=15,` label while `historySha256` reflects all 17 V1–V17 migrations).*
  - **`planSha256`:** `76014a50688e2906d67d0e1b63c98dce146f7d6b395de8d0cafb75f78e56b94b` (`85` planned operations, `0` actual operations).

| Entity | Expected (`CREATE` / `SKIP_IDENTICAL`) | Actual `DRY_RUN` |
|---|---|---|
| `University` (`OU`) | `SKIP_IDENTICAL = 1` | `SKIP_IDENTICAL = 1`, `CREATE = 0`, `REJECT_CONFLICT = 0` |
| `CentralCourse` (`MSC-CS`) | Unchanged (`0`) | `CREATE = 0`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |
| `CentralSubject` | `CREATE = 38` | `CREATE = 38`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |
| `CentralCurriculum` | `CREATE = 1` | `CREATE = 1`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |
| `CentralSemester` | `CREATE = 4` | `CREATE = 4`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |
| `CentralElectiveGroup` | `CREATE = 3` | `CREATE = 3`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |
| `CentralCurriculumSubject` | `CREATE = 38` | `CREATE = 38`, `SKIP_IDENTICAL = 0`, `REJECT_CONFLICT = 0` |

- **Zero-Write Verification:** Post-dry-run persistent table counts matched preflight 100% (`central_subjects=0`, `central_curricula=0`, `central_semesters=0`, `central_elective_groups=0`, `central_curriculum_subjects=0`, `central_courses=52`, `universities=1`).

---

## 5. Controlled Execution Prerequisites (`Task E`)

Before separately authorized `EXECUTE`:
1. **Signed Grant & Trusted Operator Authorization:** Generate an RSA-2048 signed grant (`<ref>.json` + `<ref>.sig`) under `C:\ProgramData\Acadlytic\import-trust\authority\` (no private signing key used in Stage 04A) bound to:
   - `datasetId`: `OU-MSC-CS-REFERENCE-CURRICULUM`, `releaseVersion`: `1`
   - `datasetFingerprint`: `46938b075268c6f30571fa25bce78b0686e2b8fad749d1542f2fe97efad36c6f`
   - `target`: `schema=acadlytic`, `endpoint=jdbc:mysql://127.0.0.1:3306/acadlytic`, `serverUuid=73861d76-f045-11ef-8a7a-00ff9913c941`, `migrationFingerprint=abfd012f819866a2e9c67181aa3dd89f905d3a11c7f59379dfdf56f58f0788e0`
   - `backupPath`: `C:\Users\91846\Documents\dumps\acadlytic_pre_pilot_msc_cs_20261212.sql`, `backupSha256`: `5333f956853a8fa6d52ad324bcfd9c4aa35b87e9db0636a949fbc4805df3330e`
   - `dryRunPlanSha256`: `76014a50688e2906d67d0e1b63c98dce146f7d6b395de8d0cafb75f78e56b94b`
   - `expiresAt` (`<= 1h` lifetime), `maintenanceConfirmed: true`.
2. **Maintenance Window & Write-Quiescence:** Stop backend application writers on `localhost:3306/acadlytic` during `EXECUTE`.
3. **Post-Import Verification & Rollback:** Verify `38` Central Subjects, `1` `DRAFT`/`UNVERIFIED` Curriculum, `4` Semesters, `3` Elective Groups, `38` assignments, and `52` unchanged Courses; rollback via clean-schema restore from `acadlytic_pre_pilot_msc_cs_20261212.sql` if required.

---

## 6. Readiness Verdict

**READY FOR SEPARATELY AUTHORIZED PERSISTENT PILOT EXECUTION (`OU-MSC-CS`).**  
Canonical release `05-msc-cs-reference-curriculum-v1`, fresh backup + isolated MySQL `8.4.0` restore, importer JAR build, and live read-only `DRY_RUN` (`exit 0`, `valid=true`, `0` conflicts, `0` persistent writes) are all verified.
