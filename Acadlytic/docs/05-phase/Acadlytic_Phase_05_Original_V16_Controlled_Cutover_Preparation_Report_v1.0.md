# Acadlytic — Original V16 Controlled Cutover Preparation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Source Revision:** `2266441109458f512f3c950369429d41b99e9a4c`  
**Original Shared Database:** `jdbc:mysql://localhost:3306/acadlytic` (MySQL `8.4.0`, Flyway `V15`, preserved unchanged)  
**Isolated Manual Verification Database:** `acadlytic_manual_verify` (Flyway `V16`, preserved unchanged)  
**Default Runtime Flyway Target:** `15` (`application.yml` unchanged)  

---

## 1. Original Database Baseline & Preflight

- **Runtime Stopped:** Stopped isolated backend (`task-6124`) and frontend (`task-6125`); verified ports `8080` and `5173` released.
- **Database Versions:**
  - `acadlytic`: Flyway `15` (`15` successful migrations), `29` base tables, `2` triggers (`trg_cdr_prevent_delete`, `trg_cdr_prevent_update`), `0` routines.
  - `acadlytic_manual_verify`: Flyway `16`.
- **V16 Preflight Readiness on `acadlytic`:**
  - `central_subject_requests` absent (`0`).
  - `curriculum_subjects.assignment_name` and `effective_name` absent (`0`).
  - All V15 prerequisite tables present.
- **Captured Original Record Counts:**
  - `universities`: `1`
  - `central_courses`: `52`
  - `university_central_courses`: `52`
  - `central_subjects`: `0`
  - `central_curricula`: `0`
  - `colleges`: `10`
  - `courses`: `1`
  - `curricula`: `1`
  - `subjects`: `0`
  - `curriculum_subjects`: `0`
  - `users`: `12`
  - `college_registrations`: `16`

---

## 2. Pre-V16 Backup Evidence (Outside Repository)

Created using `mysqldump.exe --single-transaction --routines --triggers --databases acadlytic`:

- **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_pre_v16.sql`
- **File Size:** `190670` bytes
- **SHA-256:** `23AD3C7F9299B91097C8D36B94BCD3E4A4005A75D36145E5DC418CD91349BFFB`

---

## 3. Disposable MySQL 8.4.0 Rehearsal Results

Restored `acadlytic_pre_v16.sql` into a disposable `mysql:8.4.0` Docker container (`acadlytic-v16-rehearsal`, `127.0.0.1:3309`) and executed V16 migration with `V16SubjectCustomizationPreflightCallback` bound to `jdbc:mysql://localhost:3309/acadlytic` and schema `acadlytic`, followed by Hibernate `ddl-auto: validate`.

- **Flyway Execution:**
  - `V16SubjectCustomizationPreflightCallback : V16 Subject Customization preflight validation passed for schema 'acadlytic'.`
  - `Successfully applied 1 migration to schema acadlytic, now at version v16 (execution time 00:00.644s)`
- **Hibernate Schema Validation:** `PASS` (`Started AcadlyticApplication in 19.692 seconds`).
- **Post-Rehearsal Verification:**
  - `flyway_version = 16`, `flyway_success_count = 16`, `table_count = 30`, `trigger_count = 2`
  - `curriculum_subjects` V16 columns (`assignment_name`, `effective_name`): `2` / `2`
  - `central_subject_requests` table present (`1`)
  - Preserved counts: `universities = 1`, `central_courses = 52` (`52` global with `university_id IS NULL`), `university_central_courses = 52`, `colleges = 10`, `users = 12`, `college_registrations = 16`
  - FK orphan checks: `orphan_ucc = 0`, `orphan_courses = 0`, `orphan_curricula = 0`
- **Disposable Cleanup:** Removed `acadlytic-v16-rehearsal` container (`docker rm -f acadlytic-v16-rehearsal`).
- **Original Database Re-Verification:** Confirmed `acadlytic` remains unchanged at Flyway `15` (`29` base tables, `0` V16 objects).

---

## 4. Rollback Instructions

If rollback from V16 to V15 on `acadlytic` is ever required:
1. Stop any running backend/writer processes connected to `localhost:3306/acadlytic`.
2. Restore the verified pre-V16 dump (`SHA-256: 23AD3C7F9299B91097C8D36B94BCD3E4A4005A75D36145E5DC418CD91349BFFB`):
   ```cmd
   mysql -u root -p < "C:\Users\91846\Documents\dumps\acadlytic_pre_v16.sql"
   ```
3. Run the pre-V16 backend revision with `FLYWAY_TARGET=15` and `ACADLYTIC_V16_CUTOVER_AUTHORIZED=false`.

---

## 5. Execution Readiness

- **Status:** **READY FOR CONTROLLED V16 CUTOVER** upon explicit project owner authorization.
- Original `acadlytic` was **not** migrated or modified.
