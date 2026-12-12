# Acadlytic — Academic Catalog Expansion: Stage 05B Combined Persistent Execution & Verification Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-12  
**Stage:** Stage 05B — Authorized Persistent Combined Execution (`OU-MVP-COMBINED-REFERENCE-CURRICULA`)  
**Baseline:** Phase 01–05 `APPROVED & CLOSED`; Phase 06 Modules 6.1–6.6 technically `APPROVED`; Academic Catalog Expansion Stages 01–05A `APPROVED`; MySQL `8.4.0`, Flyway `V17` (`44` tables); `DBR-06-01`–`03`, `DV-06-01`–`10`, `ACE-REF-01` preserved.

---

## 1. Final Maintenance & Backup Evidence (`Task A`)

- **Maintenance Shutdown:** Stopped running backend (`task-7945`), verified port `8080` free (`PORT_8080_FREE: True`), and confirmed zero application writers.
- **Artifact & Release Verification:**
  - Canonical release `datasets/canonical-releases/osmania-university/06-mvp-combined-reference-curricula-v1/` (`OU-MVP-COMBINED-REFERENCE-CURRICULA`, `v1`, `CURRICULUM_FULL`, `CANONICAL_READY`, `ACADLYTIC-OU-MVP-REFERENCE-20261212-V1.1`, `datasetFingerprint = 46ea5f144c3da209cc46e237478f0f9daa7cec70837a7ed66c79bc9e49a10287`, `17/17` payload checksums verified).
  - Importer JAR `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` (`83,130,272` bytes, SHA-256 `db8b6eb91efeaad23dbd783c3064e61aeb7e758f37600ee3d98f90c6bb64406d`).
- **Backup Freshness:** Verified `C:\Users\91846\Documents\dumps\acadlytic_post_pilot_pre_combined_20261212.sql` (`247,592` bytes, SHA-256 `53a1a183edba23574f7fc17c0dccddce359d1b8fc72e7974f49338ae6cee678a`) and confirmed **byte-level equivalence** (`BACKUP_BYTE_EQUIVALENT: OK`) against a fresh in-memory `mysqldump`.
- **Maintenance `DRY_RUN`:** `exitCode = 0`, `valid = true`, `1,555` planned ops (`1,470` `CREATE`, `85` `SKIP_IDENTICAL`), `0` conflicts, `planSha256 = 5397ef0cf6997ed506125e055d4d81ffcae9356ca67534e751bc2cecceaf1322`.

## 2. Credential Readiness & Signed Authorization (`Tasks B & C`)

- Verified `ACADLYTIC_IMPORT_JDBC_URL`, `ACADLYTIC_IMPORT_DB_USER`, `ACADLYTIC_IMPORT_DB_PASSWORD`, `ACADLYTIC_IMPORT_WRITE_DB_USER`, and `ACADLYTIC_IMPORT_WRITE_DB_PASSWORD` in the execution process (`acadlytic_user@127.0.0.1`, `ALL PRIVILEGES ON acadlytic.*`, `GET_LOCK` = `OK`).
- Operator verified `operator-private.pem` against `C:\ProgramData\Acadlytic\import-trust\authority\operator-public.pem` (`KEYPAIR_MATCH: OK`) and signed `OU-COMBINED-MVP-20261212-01` (`Verified OK`, `45m` UTC expiry, `BACKUP_CHECKSUM: OK`).

## 3. Authorized Persistent Combined Execution (`Task D`)

Executed `backend/target/acadlytic-backend-0.0.1-SNAPSHOT.jar` in `EXECUTE` mode (`--acadlytic.importer.authorization-ref=OU-COMBINED-MVP-20261212-01`):
- **Exit Code:** `0` | **`valid`:** `true` | **`conflicts`:** `[]` | **`validationErrors`:** `[]`
- **`transactionOutcome`:** `COMMITTED` | **`authorizationOutcome`:** `AUTHORIZED_SIGNED_DIRECTORY`

| Entity | `CREATE` (New) | `SKIP_IDENTICAL` (Existing Pilot/OU) | `REJECT_CONFLICT` |
|---|---:|---:|---:|
| `University` (`OU`) | `0` | `1` | `0` |
| `CentralCourse` | `0` | `0` | `0` |
| `CentralSubject` | `702` | `38` | `0` |
| `CentralCurriculum` | `13` | `1` | `0` |
| `CentralSemester` | `68` | `4` | `0` |
| `CentralElectiveGroup` | `91` | `3` | `0` |
| `CentralCurriculumSubject` | `596` | `38` | `0` |
| **Total** | **`1,470`** | **`85`** | **`0`** |

## 4. Post-Import Database Integrity & Row-Level Preservation (`Task E`)

- **Schema & Migrations (`127.0.0.1:3306/acadlytic`):** `44` tables, `17/17` Flyway migrations succeeded (`0` failed).
- **Final Academic Catalog Counts:**
  - `universities`: `1` | `central_courses`: `52` | `university_central_courses`: `52`
  - `central_subjects`: `740` (including `106` additional Subject-only candidates)
  - `central_curricula`: `14` (all `14/14` `status = DRAFT`, `verification_status = UNVERIFIED`)
  - `central_semesters`: `72` (`INCOMPLETE_CURRICULA = 0`)
  - `central_elective_groups`: `94` (`INVALID_ELECTIVE_FKS = 0`)
  - `central_curriculum_subjects`: `634` (`ORPHAN_SUBJECT_FKS = 0`, `DUPLICATE_SUBJECT_IDENTITIES = 0`)
  - `central_subject_requests`: `0`
- **Deterministic Row-Level Preservation (`SHA-256` vs Pre-Execution Baseline):**
  - **Full-Table Row Hash Match (`true`):** `universities` (`1`), `central_courses` (`52`), `university_central_courses` (`52`), `colleges` (`10`), `users` (`12`), `academic_years` (`2`), `courses` (`1`), `curricula` (`1`), `students` (`0`), `student_enrollments` (`0`), `course_batches` (`0`), `batch_sections` (`0`).
  - **Original 84 Pilot Records Row Hash Match (`WHERE id IN (<baseline_pks>)` = `true`):** `central_subjects` (`38`), `central_curricula` (`1`), `central_semesters` (`4`), `central_elective_groups` (`3`), `central_curriculum_subjects` (`38`).

## 5. Idempotency Verification & Receipt Preservation (`Task F`)

- **Post-Import `DRY_RUN`:** `exitCode = 0`, `valid = true`, `conflicts = []`, `CREATE = 0` across all entities, `SKIP_IDENTICAL = 1,555` (`University=1`, `CentralSubject=740`, `CentralCurriculum=14`, `CentralSemester=72`, `CentralElectiveGroup=94`, `CentralCurriculumSubject=634`), `actualOperations = 0`.
- **Preserved Authorization Receipts (`C:\ProgramData\Acadlytic\import-trust\receipts\`):**
  - `OU-MSC-CS-PILOT-20261212-01.attempt.json`
  - `OU-MSC-CS-PILOT-20261212-02.attempt.json` & `.outcome.json`
  - `OU-COMBINED-MVP-20261212-01.attempt.json` & `.outcome.json`

## 6. Normal Runtime Restoration (`Task G`)

- **Backend:** Started via `mvn -f backend/pom.xml spring-boot:run` (`task-8017`, `Started AcadlyticApplication in 19.705 seconds`, `FLYWAY_TARGET: 17`, `app.flyway.v17.cutover-authorized: false`).
- **Health & Endpoints:** `GET /api/v1/health` → `200 OK` (`database: CONNECTED`, `status: UP`); `http://localhost:5173/` → `200 OK`; OpenAPI exposes `/api/v1/super-admin/central-catalog/courses` and `/subjects`; all `14/14` Central Curricula remain `DRAFT` and `UNVERIFIED`.

## 7. Remaining Limitations & Readiness Verdict

- **Remaining Limitations:** All `14` Curricula are `DRAFT` / `UNVERIFIED` pending Super Admin review/publication in Stage 06; `38` post-MVP Courses remain deferred; `ACE-REF-01`, `DBR-06-01`–`03`, and `DV-06-01`–`10` remain preserved.
- **Readiness Verdict:** **STAGE 05B COMPLETE & VERIFIED — READY FOR STAGE 06 ACADEMIC CATALOG ACCEPTANCE.**
