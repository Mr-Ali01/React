# Acadlytic — Isolated V16 Migration & Manual Acceptance Environment Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Target Database (Isolated):** `jdbc:mysql://localhost:3306/acadlytic_manual_verify` (MySQL `8.4.0`, Flyway `V16`)  
**Original Shared Database (Preserved):** `jdbc:mysql://localhost:3306/acadlytic` (MySQL `8.4.0`, Flyway `V15`, untouched)  
**Test Database (Preserved):** `acadlytic_test` (untouched)  

---

## 1. Pre-V16 Backup & Preflight

- **Existing Processes Stopped:** Stopped previous backend (`task-5760`) and frontend (`task-5761`); verified ports `8080` and `5173` released prior to backup and migration.
- **Pre-Migration Baseline Verification:**
  - `acadlytic`: Flyway `15`, `29` base tables.
  - `acadlytic_manual_verify`: Flyway `15`, `29` base tables, `central_subject_requests` absent (`0`), V16 `curriculum_subjects` columns absent (`0`).
- **Pre-V16 Backup Evidence (Outside Repository):**
  - **Backup Path:** `C:\Users\91846\Documents\dumps\acadlytic_manual_verify_pre_v16.sql`
  - **File Size:** `138106` bytes
  - **SHA-256:** `7E0410DC5203E8A85542A59D1FB43B8EFEEC11DCAF0AD1910B892BC201AD0F15`
- **Rollback Readiness:** Pre-V16 SQL dump verified on disk; `application.yml` remains at `spring.flyway.target: ${FLYWAY_TARGET:15}`.

---

## 2. Isolated V16 Migration Execution

- **Guardrail Execution:** Authorized V16 via `V16SubjectCustomizationPreflightCallback` bound strictly to `jdbc:mysql://localhost:3306/acadlytic_manual_verify` and schema `acadlytic_manual_verify`, with `SPRING_MAIN_WEB_APPLICATION_TYPE=none` and `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`.
- **Migration Outcome:**
  - `V16SubjectCustomizationPreflightCallback : V16 Subject Customization preflight validation passed for schema 'acadlytic_manual_verify'.`
  - `Successfully applied 1 migration to schema acadlytic_manual_verify, now at version v16 (execution time 00:00.424s)`
  - Hibernate `ddl-auto: validate` passed (`Started AcadlyticApplication in 16.564 seconds`).
- **Temporary Authorization Cleanup:** Temporary migration task terminated and `ACADLYTIC_V16_CUTOVER_AUTHORIZED=false` restored before starting the runtime server.

### Post-V16 Schema & Data Preservation

| Verification Check | Result |
|---|---|
| `flyway_schema_history` (`success=1`) | `16` migrations, current version `16` |
| `acadlytic_manual_verify` base tables | `30` |
| `curriculum_subjects` V16 columns (`assignment_name`, `effective_name`) | `2` / `2` present |
| `curriculum_subjects` rows preserved | `42` rows, `0` `effective_name` mismatches |
| `central_subject_requests` constraints | `PRIMARY`, `uq_csr_pending_dedup`, `6` FKs (`fk_csr_*`), `3` checks (`chk_csr_*`) |
| `central_subject_requests` indexes | `PRIMARY`, `uq_csr_pending_dedup`, `idx_csr_status_created`, `idx_csr_college_status`, FK indexes |
| Original `acadlytic` | Flyway `15`, `29` base tables, `1` university, `52` `central_courses`, `52` `university_central_courses`, `0` `central_subjects`, `0` `central_curricula` (untouched) |

---

## 3. Isolated Runtime & Endpoint Verification

- **Backend (`http://localhost:8080`):** Started against `jdbc:mysql://localhost:3306/acadlytic_manual_verify` using `acadlytic_manual_user@localhost`, `FLYWAY_TARGET=16`, `ACADLYTIC_V16_CUTOVER_AUTHORIZED=false`, and isolated document storage `C:\Users\91846\AppData\Local\Temp\acadlytic-manual-docs`.
  - Health probe (`GET http://localhost:8080/actuator/health`): `{"status":"UP"}`.
- **Frontend (`http://localhost:5173`):** Started via `npm run dev` in `frontend/`.
  - HTTP probe (`HEAD http://localhost:5173/`): `HTTP/1.1 200 OK`.
- **Mailpit (`localhost:1025` / `http://localhost:8025`):**
  - HTTP probe (`HEAD http://localhost:8025/`): `HTTP/1.1 200 OK`.
- **MySQL Connection Isolation (`information_schema.PROCESSLIST`):**
  - Active application connections (`id=306`, `id=307`, `id=308`) belong to `acadlytic_manual_user@localhost` on `db=acadlytic_manual_verify`. Zero connections to `acadlytic`.

---

## 4. Available Verification Accounts (Passwords Preserved, Redacted)

| ID | Email | Role | Status | College ID |
|---:|---|---|---|---:|
| `1` | `superadmin@verification.example.com` | `SUPER_ADMIN` | `ACTIVE` | `null` |
| `2` | `abcd@gmail.com` | `COLLEGE_OWNER` | `ACTIVE` | `1` |
| `3` | `sim@gmail.com` | `COLLEGE_OWNER` | `ACTIVE` | `2` |
| `4` | `aim@gmail.com` | `COLLEGE_OWNER` | `ACTIVE` | `3` |

---

## 5. Remaining Blockers

- **None for isolated manual acceptance.**
- Shared `acadlytic` cutover to **V16** remains pending separate explicit owner authorization after manual acceptance completes.
