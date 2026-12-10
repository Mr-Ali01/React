# Acadlytic — Original V16 Controlled Cutover Execution Report v1.0

**Project:** `C:\React\Acadlytic`  
**Date:** 2026-12-10  
**Target Database:** `jdbc:mysql://localhost:3306/acadlytic` (MySQL `8.4.0`, Flyway `V16`)  
**Isolated Manual Verification Database:** `acadlytic_manual_verify` (Flyway `V16`, preserved; `acadlytic_manual_user@localhost` re-locked)  
**Default Runtime Flyway Target:** `16` (`application.yml` updated; V16 cutover authorization disabled by default)  

---

## 1. Final Preflight Results

- **Target Confirmed:** `localhost:3306/acadlytic`, MySQL `8.4.0`, Flyway `15` (`success=1`), `29` base tables.
- **Active Writers:** `0` active connections on `acadlytic` and `acadlytic_manual_verify` prior to cutover.
- **Backup Reverified:**
  - Path: `C:\Users\91846\Documents\dumps\acadlytic_pre_v16.sql`
  - Size: `190670` bytes
  - SHA-256: `23AD3C7F9299B91097C8D36B94BCD3E4A4005A75D36145E5DC418CD91349BFFB`

---

## 2. RC-01 & RC-02 Rollback Safeguard Evidence

### RC-01 — Clean-Schema Database Restoration Procedure
1. Stop all backend/writer processes connected to `localhost:3306/acadlytic`.
2. Drop and recreate a clean schema before restoring so V16-only objects (`central_subject_requests`, `curriculum_subjects.assignment_name`, `curriculum_subjects.effective_name`, V16 `flyway_schema_history` row) are completely removed:
   ```sql
   DROP DATABASE IF EXISTS acadlytic;
   CREATE DATABASE acadlytic CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
3. Restore the verified pre-V16 dump (`SHA-256: 23AD3C7F9299B91097C8D36B94BCD3E4A4005A75D36145E5DC418CD91349BFFB`):
   ```cmd
   mysql -u root -p < "C:\Users\91846\Documents\dumps\acadlytic_pre_v16.sql"
   ```
4. Preserve `C:\Users\91846\Documents\dumps\acadlytic_pre_v16.sql` untouched.

### RC-02 — Source Preservation
- **Git HEAD:** `2266441109458f512f3c950369429d41b99e9a4c` (`building phase 05 manual testing`, pre-V15 baseline).
- **Working-Tree Reality:** Both the approved V15 implementation and the approved V16 implementation reside in the working tree (`git status --short` inspected; uncommitted + untracked files).
- **Full Approved V15+V16 Source Snapshot Preserved Outside Repository:**
  - Archive: `C:\Users\91846\Documents\dumps\acadlytic_v16_source_snapshot_20261210.zip` (`backend/src`, `backend/pom.xml`, `frontend/src`, `frontend/package.json`).
- **V15 Rollback Source Guidance:** `2266441` alone is pre-V15 and **must not** be used directly for V15 rollback; a V15 rollback source must be derived from the preserved snapshot excluding V16-only files (`V16__*.sql`, `V16SubjectCustomizationPreflightCallback.java`, `CentralSubjectRequest*`, `InlineReplaceCurriculumSubjectRequest.java`, `CentralSubjectContributionService.java`, `CentralSubjectRequestsPage.tsx`) with `FLYWAY_TARGET=15`.

---

## 3. Migration Execution Results

- **Authorization:** Process-scoped `ACADLYTIC_V16_CUTOVER_AUTHORIZED=true` bound to `jdbc:mysql://localhost:3306/acadlytic` and schema `acadlytic`, `SPRING_MAIN_WEB_APPLICATION_TYPE=none`, `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`.
- **Execution Output:**
  - `V16SubjectCustomizationPreflightCallback : V16 Subject Customization preflight validation passed for schema 'acadlytic'.`
  - `Migrating schema acadlytic to version "16 - independent subject customization and global requests"`
  - `Successfully applied 1 migration to schema acadlytic, now at version v16 (execution time 00:00.571s)`
- **Hibernate Schema Validation:** `PASS` (`Started AcadlyticApplication in 20.234 seconds`).
- **Cleanup:** Temporary migration task terminated and process-scoped `ACADLYTIC_V16_CUTOVER_AUTHORIZED=true` removed.

---

## 4. Schema & Data Preservation Verification

| Check | Verified Value |
|---|---|
| Flyway Version / Successful Migrations | `16` / `16` |
| Base Tables / Triggers | `30` / `2` |
| Universities | `1` |
| Central Courses (Global, `university_id IS NULL`) | `52` (`52`) |
| `university_central_courses` | `52` |
| Central Subjects / Central Curricula | `0` / `0` |
| Colleges / Users / College Registrations | `10` / `12` / `16` |
| College Courses / Curricula / Subjects / Assignments | `1` / `1` / `0` / `0` |
| `curriculum_subjects` V16 columns (`assignment_name`, `effective_name`) | `2` / `2` present |
| `central_subject_requests` table | Present (`0` rows; no synthetic data imported) |
| `central_subject_requests` constraints | `PRIMARY`, `uq_csr_pending_dedup`, `6` FKs (`fk_csr_*`), `3` checks (`chk_csr_*`) |
| `central_subject_requests` indexes | `PRIMARY`, `uq_csr_pending_dedup`, `idx_csr_status_created`, `idx_csr_college_status`, FK indexes |
| FK Orphan Checks (`orphan_ucc`, `orphan_courses`, `orphan_curricula`) | `0` / `0` / `0` |
| `acadlytic_manual_verify` Flyway Version | `16` (preserved) |

---

## 5. Default Flyway Target Update

- Updated `backend/src/main/resources/application.yml`:
  - `spring.flyway.target: ${FLYWAY_TARGET:16}`
  - `app.flyway.v16.cutover-authorized: ${ACADLYTIC_V16_CUTOVER_AUTHORIZED:false}` (remains fail-closed by default).

---

## 6. Normal Runtime Restoration

- **Isolated Account Re-Locked:** Confirmed `0` active sessions for `acadlytic_manual_user`, then executed `ALTER USER 'acadlytic_manual_user'@'localhost' ACCOUNT LOCK;` (`account_locked = Y`).
- **Normal Backend (`localhost:8080`):** Started against `jdbc:mysql://localhost:3306/acadlytic` using `acadlytic_user`, default `./storage/documents`, and Mailpit `localhost:1025`.
  - Health probe (`GET http://localhost:8080/actuator/health`): `{"status":"UP"}`.
- **Frontend (`localhost:5173`):** Started via `npm run dev` in `frontend/`.
  - HTTP probe (`HEAD http://localhost:5173/`): `HTTP/1.1 200 OK`.
- **Mailpit (`localhost:1025` / `http://localhost:8025`):**
  - HTTP probe (`HEAD http://localhost:8025/`): `HTTP/1.1 200 OK`.
- **MySQL Connection Verification (`information_schema.PROCESSLIST`):**
  - Active pool connections (`id=337`, `id=338`, `id=339`) belong to `acadlytic_user@localhost` on `db=acadlytic`.

---

## 7. Remaining Blockers & Final Execution Verdict

- **Remaining Blockers:** None.
- **Final Execution Verdict:** **CONTROLLED V16 CUTOVER APPROVED & COMPLETED** — `localhost:3306/acadlytic` is migrated to V16, verified, and running normally.
