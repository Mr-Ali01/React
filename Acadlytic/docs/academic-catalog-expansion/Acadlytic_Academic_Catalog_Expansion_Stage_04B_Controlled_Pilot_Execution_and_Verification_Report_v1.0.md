# Acadlytic — Academic Catalog Expansion: Stage 04B Controlled Pilot Execution & Verification Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 04B — Authorized Persistent Pilot Execution (`OU-MSC-CS`)  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Academic Catalog Expansion Stages 01–04A `APPROVED`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `DBR-06-01`–`03` & `DV-06-01`–`10` preserved.

---

## 1. Maintenance & Preflight Evidence (`Task A`)

- **Write-Quiescence:** Confirmed port `8080` was not listening, no `AcadlyticApplication` JVM was running, and `SHOW PROCESSLIST` showed zero application writers.
- **Artifact & Release Integrity:**
  - Canonical release: `datasets/canonical-releases/osmania-university/05-msc-cs-reference-curriculum-v1/` (`OU-MSC-CS-REFERENCE-CURRICULUM`, `v1`, `CURRICULUM_FULL`, `CANONICAL_READY`, `ACADLYTIC-OU-MVP-REFERENCE-20261212-V1.1`, `datasetFingerprint = 46938b075268c6f30571fa25bce78b0686e2b8fad749d1542f2fe97efad36c6f`, `4/4` payload hashes verified).
  - Importer JAR: `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` (`83,130,272` bytes, SHA-256 `db8b6eb91efeaad23dbd783c3064e61aeb7e758f37600ee3d98f90c6bb64406d`).
- **Backup Freshness & Checksum:**
  - Verified `C:\Users\91846\Documents\dumps\acadlytic_pre_pilot_msc_cs_20261212.sql` (`233,833` bytes, SHA-256 `5333f956853a8fa6d52ad324bcfd9c4aa35b87e9db0636a949fbc4805df3330e`).
  - Reconfirmed byte-level equivalence (`BACKUP_BYTE_EQUIVALENT: OK`) against a fresh in-memory `mysqldump` prior to signing.
- **Dry-Run Reconfirmation:** Live `DRY_RUN` reconfirmed `valid = true`, `planSha256 = 76014a50688e2906d67d0e1b63c98dce146f7d6b395de8d0cafb75f78e56b94b`, `0` conflicts.

---

## 2. Trusted Signed Execution Authorization (`Task B`)

- **Preserved First Attempt (`-01`):** `OU-MSC-CS-PILOT-20261212-01` failed cleanly at `stage: "ISOLATED_EXECUTION"` (`UnsatisfiedDependencyException`) before any DB write because `ACADLYTIC_IMPORT_WRITE_DB_USER` / `ACADLYTIC_IMPORT_WRITE_DB_PASSWORD` were not set; its `.json`, `.sig`, and `receipts/OU-MSC-CS-PILOT-20261212-01.attempt.json` are preserved untouched.
- **Authorized Execution Grant (`-02`):** Operator verified `C:\Users\91846\Acadlytic-Private-Keys\operator-private.pem` against `C:\ProgramData\Acadlytic\import-trust\authority\operator-public.pem` (`KEYPAIR_MATCH: OK`) and signed `OU-MSC-CS-PILOT-20261212-02` (`Verified OK`, `<= 1h` expiry, exact dataset/target/backup/plan bindings).
- **Database Credential Verification:** Verified `acadlytic_user@127.0.0.1` (`ALL PRIVILEGES ON acadlytic.*`) and `GET_LOCK('acadlytic_dataset_import', ...)` (`1`) without exposing credentials.

---

## 3. Pilot Execution Results (`Task C`)

Executed `java -jar backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` in `EXECUTE` mode with `--acadlytic.importer.authorization-ref=OU-MSC-CS-PILOT-20261212-02` and all four `ACADLYTIC_IMPORT_DB_*` / `ACADLYTIC_IMPORT_WRITE_DB_*` variables:

- **Exit Code:** `0`
- **`valid`:** `true` | **`conflicts`:** `[]` | **`validationErrors`:** `[]`
- **`transactionOutcome`:** `COMMITTED`
- **`authorizationOutcome`:** `AUTHORIZED_SIGNED_DIRECTORY`
- **Receipts Recorded:** `OU-MSC-CS-PILOT-20261212-02.attempt.json` and `OU-MSC-CS-PILOT-20261212-02.outcome.json` exist under `C:\ProgramData\Acadlytic\import-trust\receipts\`.

| Entity | Committed Outcome | Count |
|---|---|---:|
| `University` (`OU`) | `SKIP_IDENTICAL` | `1` |
| `CentralCourse` | Unchanged (`0` mutations) | `0` |
| `CentralSubject` | `CREATE` | `38` |
| `CentralCurriculum` | `CREATE` (`DRAFT`, `UNVERIFIED`) | `1` |
| `CentralSemester` | `CREATE` | `4` |
| `CentralElectiveGroup` | `CREATE` | `3` |
| `CentralCurriculumSubject` | `CREATE` | `38` |
| **Total Newly Created Academic Records** | — | **`84`** |

---

## 4. Post-Import Integrity & Idempotency Verification (`Task D`)

- **Database Baseline (`127.0.0.1:3306/acadlytic`):** `44` tables, `17/17` Flyway migrations succeeded (`0` failed).
- **Committed Catalog Counts:**
  - `universities`: `1` | `central_courses`: `52` | `university_central_courses`: `52`
  - `central_subjects`: `38` | `central_curricula`: `1` | `central_semesters`: `4` | `central_elective_groups`: `3` | `central_curriculum_subjects`: `38`
- **Curriculum & Relationship Integrity:**
  - `central_curricula.id = 1`: `course_code = "MSC-CS"`, `version_number = 1`, `version_label = "MVP-REFERENCE-1"`, `scheme_label = "CBCS 2025-26 reference"`, `academic_year_ref = "2025-26"`, `duration_semesters = 4`, `status = "DRAFT"`, `verification_status = "UNVERIFIED"`, `syllabus_source_title = "M.Sc-Computer Science-Syllabus-wiith effect from the academic year 2025-26 (1).pdf"`, `syllabus_source_url = "https://www.osmania.ac.in/syllabus-Pg.php"`.
  - Semesters `1..4` linked; Elective groups `CS303` (`1..1`, `4.00` cr), `CS304` (`1..1`, `2.00` cr), `CS403` (`1..1`, `4.00` cr) linked; `38/38` assignments resolve to valid `central_subjects` (`30` `CORE`, `8` `ELECTIVE` with `8/8` valid `central_elective_group_id`).
- **Preserved Existing Directory & Operational Data:** `colleges=10`, `users=12`, `academic_years=2`, `courses=1`, `curricula=1`, `students=0`, `student_enrollments=0`, `central_subject_requests=0`.
- **Post-Import Idempotency `DRY_RUN`:** `exitCode = 0`, `valid = true`, `conflicts = []`, `transactionOutcome = DRY_RUN_NO_MUTATION`, `CREATE = 0` across all entities, `SKIP_IDENTICAL` (`University=1`, `CentralSubject=38`, `CentralCurriculum=1`, `CentralSemester=4`, `CentralElectiveGroup=3`, `CentralCurriculumSubject=38`), `actualOperations = 0`.

---

## 5. Normal Runtime Restoration (`Task E`)

- **Backend:** Started via `mvn -f backend/pom.xml spring-boot:run` (`task-7945`, `Started AcadlyticApplication in 20.014 seconds`) with `FLYWAY_TARGET: 17` and `app.flyway.v17.cutover-authorized: false`.
- **Frontend:** Started Vite dev server (`task-7953`, `http://localhost:5173/` → `200 OK`).
- **Health & Endpoints:** `GET /api/v1/health` → `200 OK` (`database: CONNECTED`, `status: UP`); OpenAPI exposes `/api/v1/super-admin/central-catalog/courses` and `/subjects`; `central_curricula.id = 1` remains `DRAFT` / `UNVERIFIED`.

---

## 6. Remaining Limitations & Readiness Verdict

- **Remaining Limitations:** Only the `OU-MSC-CS` pilot (`1/14` Curricula, `38` Subjects) is imported as `DRAFT` / `UNVERIFIED` pending Super Admin review/publication. Remaining `13` Curricula and `106` Subject-only candidates await Stage 05; `ACE-REF-01`, `DBR-06-01`–`03`, and `DV-06-01`–`10` remain preserved.
- **Readiness Verdict:** **STAGE 04B COMPLETE & VERIFIED — READY FOR OWNER REVIEW BEFORE STAGE 05.**
