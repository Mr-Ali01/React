# Acadlytic — Module 6.5 Consolidated Correction and Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Module 6.5 Implementation Report v1.0; Flyway V17 active on `localhost:3306/acadlytic`; V1–V17 migrations preserved unmodified.

---

## 1. Exact Inspection Findings

1. **IG-06-25 — Rollback-to-`FAILED` Race Window & Mode Preservation:**
   - In v1.0, `StudentImportRowExecutor.executeSingleRow` threw `AppException` on failed admission, rolling back its `REQUIRES_NEW` transaction and releasing the `FOR UPDATE` lock on `student_import_rows` before `markRowFailed` acquired a second `REQUIRES_NEW` lock. That left a narrow race window where another instance or concurrent `resume` could observe `PENDING`.
   - `resumeImport` did not enforce the originally confirmed `RegistrationMode` recorded during `confirmImport`.
2. **IG-06-26 — Dependency Convergence & Aggregate XLSX Decompression:**
   - `poi-ooxml:5.5.1` + `opencsv:5.12.0` transitive tree verified clean with `<commons-lang3.version>3.18.0</commons-lang3.version>`: `poi:5.5.1`, `poi-ooxml-lite:5.5.1`, `xmlbeans:5.3.0`, `commons-compress:1.28.0`, `commons-collections4:4.5.0`, `commons-math3:3.6.1`, `commons-lang3:3.18.0`, `commons-text:1.13.1`.
   - `StudentImportSpreadsheetHelper.parseXlsx` set `minInflateRatio` and `maxEntrySize`, but needed explicit `maxTextSize` and `maxFileCount` bounds for aggregate XLSX protection.
3. **IG-06-27 — Staging Data Retention & Expired Preview Scrubbing:**
   - `purgeExpiredStagingJobs` previously selected `findByCollegeIdAndExpiresAtBefore(collegeId, cutoff)` without excluding `ImportJobStatus.EXECUTING`, risking premature deletion of interrupted `EXECUTING` jobs awaiting recovery.
   - `claimJobForExecution` threw `IMPORT_JOB_EXPIRED` inside its `REQUIRES_NEW` transaction, rolling back the `EXPIRED` status transition and PII scrubbing.

---

## 2. Exact Corrections Implemented

### 2.1 `StudentImportRowExecutor.java` & `StudentImportService.java` (IG-06-25 & IG-06-27)
- **Single-Transaction JDBC `Savepoint` Row Fencing:** `executeSingleRow` now runs inside a `TransactionTemplate` (`PROPAGATION_REQUIRES_NEW`, `ISOLATION_READ_COMMITTED`), locks `student_import_rows` (`FOR UPDATE`), creates a JDBC `Savepoint` (`DataSourceUtils.getConnection(dataSource).setSavepoint("before_admission")`), and invokes `StudentAdmissionAndEnrollmentService.submitRegistration`:
  - On success: `Student`, `StudentEnrollment`, `StudentSemesterEnrollment`, `StudentSubjectAllocation`, `student_id_sequences`, and `StudentImportRow.executionStatus = SUCCEEDED` commit atomically in the same transaction.
  - On failure: `conn.rollback(savepoint)` + `entityManager.clear()` rolls back all admission and `student_id_sequences` writes while **retaining the `FOR UPDATE` lock on `student_import_rows`**, and marks the row `FAILED` in the same transaction with **zero race window**.
- **Original Confirmed Mode Preservation:** `claimJobForExecution` stores `"mode"` in `STUDENT_IMPORT_CONFIRMED` audit metadata (`AuditEventRepository.findByCollegeIdAndEventTypeOrderByCreatedAtDescIdDesc`) and rejects mismatched `resume` modes with `409 Conflict` (`IMPORT_RESUME_MODE_MISMATCH`).
- **Idempotent Job Finalization:** `finalizeJob` transitions `EXECUTING -> COMPLETED / COMPLETED_WITH_ERRORS / FAILED` and emits `STUDENT_IMPORT_COMPLETED` only when `pendingValid == 0` and `job.getStatus() == EXECUTING`.
- **Expired Preview Commit & Retention Protection:** When a `PREVIEWED` job is past `expiresAt`, `claimJobForExecution` commits `EXPIRED` and scrubs `rawPayloadJson` (`"{}"`), returning `null` so `StudentImportService.executeJob` throws `IMPORT_JOB_EXPIRED` without rolling back the scrubbing. `purgeExpiredStagingJobs` scrubs newly expired `PREVIEWED` jobs and deletes only non-`EXECUTING` jobs past `expiresAt + 7 days`.

### 2.2 `StudentImportSpreadsheetHelper.java` (IG-06-26)
- Added `ZipSecureFile.setMaxTextSize(MAX_FILE_BYTES)` (5 MB) and `ZipSecureFile.setMaxFileCount(1000)` alongside `ZipSecureFile.setMinInflateRatio(0.01d)` and `ZipSecureFile.setMaxEntrySize(MAX_FILE_BYTES)`.

---

## 3. Focused Verification Evidence

- Command: `mvn -f backend/pom.xml test "-Dtest=BulkStudentImportIntegrationTest"` (MySQL 8.0.36 Testcontainers at Flyway V17)
- Result: **Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**
  - Verified Savepoint rollback, DB-backed `executeSingleRow` fencing on `SUCCEEDED` rows (`false`, `student_id_sequences.last_sequence == 2`), `IMPORT_RESUME_MODE_MISMATCH` enforcement, protection of old `EXECUTING` jobs from retention cleanup, and `IMPORT_JOB_EXPIRED` + `rawPayloadJson == "{}"` scrubbing.
- Frontend files were not modified; prior Module 6.5 frontend verification (`3/3` Vitest, `npx tsc -b`, `npm run build`) remains valid.
