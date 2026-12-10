# Acadlytic — Phase 05 Isolated V15 Manual Acceptance Environment Preparation Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Target Database (Isolated):** `jdbc:mysql://localhost:3306/acadlytic_manual_verify` (MySQL `8.4.0`, Flyway `V15`)  
**Original Shared Database (Preserved):** `jdbc:mysql://localhost:3306/acadlytic` (MySQL `8.4.0`, Flyway `V15`, untouched)  
**Test Database (Preserved):** `acadlytic_test` (untouched)  

---

## 1. Executive Summary

The isolated manual verification environment (`acadlytic_manual_verify`) has been backed up, preflight-checked, migrated to Flyway **V15**, and started with the latest corrected backend (`F-01`–`F-04`) and frontend for essential V15 manual functional acceptance.

- **Pre-V15 Backup Created & Verified:** `C:\Users\91846\Documents\dumps\acadlytic_manual_verify_pre_v15.sql` (`122000` bytes, SHA-256 verified).
- **Isolated V15 Migration:** `SUCCESS` (`00:01.186s`) via `V15GlobalAcademicCatalogPreflightCallback` bound strictly to `acadlytic_manual_verify`.
- **Synthetic Data Preservation:** All synthetic Universities, Central Courses, Central Subjects, Central Curricula, Colleges, College Courses/Curricula/Subjects, and verification Users were preserved with `0` foreign-key orphans.
- **Runtime Isolation Confirmed:** Active backend Hikari connections target `acadlytic_manual_verify` via `acadlytic_manual_user@localhost` (`GRANT ALL PRIVILEGES ON acadlytic_manual_verify.*` only).
- **Endpoints Ready:**
  - Backend: `http://localhost:8080/actuator/health` -> `HTTP 200` (`{"status":"UP"}`)
  - Frontend: `http://localhost:5173/` -> `HTTP 200 OK`
  - Mailpit (existing local): `localhost:1025` (SMTP) / `http://localhost:8025` (UI)

---

## 2. Environment & Baseline Verification

### 2.1 Original Shared Database (`acadlytic`) — Untouched

Verified read-only before and after preparation:

| Metric | Value |
|---|---|
| Flyway Version | `15` (`global academic catalog and flexible college crud`, `success=1`) |
| Base Tables | `29` |
| `universities` | `1` |
| `central_courses` | `52` |
| `university_central_courses` | `52` |
| `central_subjects` | `0` |
| `central_curricula` | `0` |
| Active Connections | `0` |

### 2.2 Pre-V15 Baseline of `acadlytic_manual_verify`

| Metric | Pre-V15 Value |
|---|---|
| Flyway Version | `14` (`central academic catalog and adoption schema`, `success=1`) |
| Base Tables | `28` |
| Triggers | `2` |
| `universities` | `2` |
| `central_courses` | `2` |
| `central_subjects` | `3` |
| `central_curricula` | `3` |
| `central_curriculum_subjects` | `48` |
| `colleges` | `2` |
| `courses` (College) | `1` |
| `curricula` (College) | `2` |
| `subjects` (College) | `3` |
| `users` | `3` |
| `college_registrations` | `2` |

---

## 3. Pre-V15 Backup & Integrity Verification

Created outside the project repository using `mysqldump.exe --single-transaction --routines --triggers`:

- **Backup File:** `C:\Users\91846\Documents\dumps\acadlytic_manual_verify_pre_v15.sql`
- **File Size:** `122000` bytes
- **SHA-256:** `B4081CE42A502FB2A8B93EC2449D98E3B3F34B2C97969D07CD5F12079CDDC733`

---

## 4. V15 Preflight & Isolated Migration Results

### 4.1 V15 Compatibility Preflight

| Preflight Check | Result |
|---|---|
| `central_courses` canonical code uniqueness | `total_courses=2`, `distinct_canonical_courses=2` (PASS) |
| `central_subjects` `(official_code, context_key)` uniqueness | `total_subjects=3`, `distinct_global_subjects=3` (PASS) |
| `central_curricula` -> `central_courses` ownership/FK | `mismatch_cc=0` (PASS) |
| `courses.central_course_id` orphans | `0` (PASS) |
| `curricula.source_central_curriculum_id` orphans | `0` (PASS) |
| `subjects.central_subject_id` orphans | `0` (PASS) |
| `curriculum_subjects.source_central_cs_id` orphans | `0` (PASS) |

### 4.2 Dedicated Account & Migration Execution

- Unlocked `acadlytic_manual_user@localhost` (`GRANT ALL PRIVILEGES ON acadlytic_manual_verify.*` only; no access to `acadlytic` or `acadlytic_test`).
- Executed Flyway V15 migration with `SPRING_MAIN_WEB_APPLICATION_TYPE=none`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`, and `V15GlobalAcademicCatalogPreflightCallback` bound to `jdbc:mysql://localhost:3306/acadlytic_manual_verify` and schema `acadlytic_manual_verify`.
- Result:
  - `V15GlobalAcademicCatalogPreflightCallback : V15 Global Academic Catalog preflight validation passed for schema 'acadlytic_manual_verify'.`
  - `Successfully applied 1 migration to schema acadlytic_manual_verify, now at version v15 (execution time 00:01.186s)`
- Temporary `ACADLYTIC_V15_CUTOVER_AUTHORIZED=true` flag was used **only** for the migration step and removed (`ACADLYTIC_V15_CUTOVER_AUTHORIZED=false`) before starting the runtime server.

### 4.3 Post-V15 Verification on `acadlytic_manual_verify`

- Flyway version: `15`, Base tables: `29`, Triggers: `2`
- `central_courses.university_id`: `NULL` for both courses (`AVU-BVA`, `AVU`)
- `university_central_courses`: `2` active associations (`university_id=1` -> `central_course_id=1, 2`)
- FK orphan checks: `orphan_ucc=0`, `orphan_ccs=0`, `orphan_cur_s=0`

---

## 5. Preserved Synthetic Verification Data & Accounts

### 5.1 Verification Accounts (Passwords Preserved, Redacted)

| ID | Email | Role | Status | College ID |
|---:|---|---|---|---:|
| `1` | `superadmin@verification.example.com` | `SUPER_ADMIN` | `ACTIVE` | `null` |
| `2` | `abcd@gmail.com` | `COLLEGE_OWNER` | `ACTIVE` | `1` |
| `3` | `sim@gmail.com` | `COLLEGE_OWNER` | `ACTIVE` | `2` |

### 5.2 Synthetic Academic & College Records

- **Universities (`2`):**
  - `id=1`: `AVU` — `Acadlytic Verification University` (`ACTIVE`)
  - `id=2`: `JNTU` — `Business Lab` (`ACTIVE`)
- **Global Central Courses (`2`):**
  - `id=1`: `AVU-BVA` — `Bachelor of Verification Applications` (`university_id=null`, `ACTIVE`, associated with `AVU` via `university_central_courses`)
  - `id=2`: `AVU` — `bcom` (`university_id=null`, `ACTIVE`, associated with `AVU` via `university_central_courses`)
- **Global Central Subjects (`3`):**
  - `id=1`: `AVU101` — `Programming Fundamentals` (`COMMON`, `THEORY`, `ACTIVE`)
  - `id=2`: `AVU102` — `Computer Fundamentals` (`COMMON`, `THEORY`, `ACTIVE`)
  - `id=3`: `AVU103` — `Programming Laboratory` (`COMMON`, `LAB`, `ACTIVE`)
- **Central Curricula (`3`):**
  - `id=1`: `v1` (`AVU Verification 2026`, `ARCHIVED`)
  - `id=2`: `v2` (`2026`, `DRAFT`)
  - `id=3`: `v3` (`2027`, `PUBLISHED`)
- **Colleges (`2`):**
  - `id=1`: `DEF01-TEST-007` (`university_id=null`, legacy `Osmania University`, `ACTIVE`)
  - `id=2`: `DEF01-TEST-008` (`university_id=1`, `Acadlytic Verification University`, `ACTIVE`)
- **College Academic Records (for `college_id=2`):**
  - College Course `id=1`: `AVU-BVA` (`central_course_id=1`, `source_university_id=1`, `ACTIVE`)
  - College Curricula (`2`): `id=1` (`v1`, `DRAFT`, `source_central_curriculum_id=3`), `id=2` (`v2`, `DRAFT`, cloned from `1`)
  - College Subjects (`3`): `AVU101`, `AVU102`, `AVU103`

---

## 6. Runtime Verification

- **Previously running backend/frontend processes:** Stopped (`PID 4188` and `PID 22256`) prior to launching the isolated acceptance runtime.
- **Backend (`localhost:8080`):** Started with `SPRING_PROFILES_ACTIVE=dev`, `FLYWAY_TARGET=15`, `ACADLYTIC_V15_CUTOVER_AUTHORIZED=false`, `ACADLYTIC_DOCUMENT_STORAGE_DIR=C:\Users\91846\AppData\Local\Temp\acadlytic-manual-docs`, `SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/acadlytic_manual_verify?...`, `SPRING_DATASOURCE_USERNAME=acadlytic_manual_user`, `SPRING_DATASOURCE_PASSWORD=<REDACTED>`.
  - Health probe `GET http://localhost:8080/actuator/health` -> `HTTP/1.1 200`, `{"status":"UP"}`.
- **Frontend (`localhost:5173`):** Started via `npm run dev` in `frontend/`.
  - HTTP probe `HEAD http://localhost:5173/` -> `HTTP/1.1 200 OK`.
- **MySQL Processlist Verification:** Active application pool connections (`id=262`, `id=263`) belong to `acadlytic_manual_user@localhost` on `db=acadlytic_manual_verify`. Zero connections to `acadlytic`.
- **Repository Configuration:** No persistent configuration files were modified in the repository.

---

## 7. Instructions to Restore Original Runtime Environment After Manual Acceptance

1. **Stop the isolated manual acceptance backend and frontend** processes running on ports `8080` and `5173`.
2. **(Optional) Re-lock the isolated verification database user:**
   ```sql
   ALTER USER 'acadlytic_manual_user'@'localhost' ACCOUNT LOCK;
   ```
3. **Restart the normal runtime against `acadlytic`** using `.env` defaults (`jdbc:mysql://localhost:3306/acadlytic`, `acadlytic_user`, `FLYWAY_TARGET=15`, `ACADLYTIC_V15_CUTOVER_AUTHORIZED=false`):
   - Backend: `mvn -f backend/pom.xml spring-boot:run`
   - Frontend: `cd frontend && npm run dev`
