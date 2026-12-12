# Acadlytic — Module 6.5 Final Atomicity Correction Report v1.3

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Phase 06 Plan v1.1; Module 6.4 Contract; Module 6.5 Reports v1.0–v1.2; Flyway V17 active on `localhost:3306/acadlytic`; V1–V17 migrations unmodified.

---

## 1. Deficiency Addressed (**IG-06-29**)

In v1.2, `StudentImportAdmissionInvoker` ran `StudentAdmissionAndEnrollmentService.submitRegistration` in an inner `REQUIRES_NEW` transaction separate from `StudentImportRowExecutor.executeSingleRow`'s outer `SUCCEEDED` persistence. A crash or failure after admission commit but before `SUCCEEDED` commit would have left a committed `Student` / `StudentEnrollment` while `student_import_rows.execution_status` remained `PENDING`.

---

## 2. Exact Corrections Implemented

1. **Removed Split-Transaction Invoker (`StudentImportAdmissionInvoker.java` deleted):**
   - Eliminated the separate inner `REQUIRES_NEW` admission commit boundary.
2. **Single-Transaction Atomic Admission & `SUCCEEDED` Persistence (`StudentImportRowExecutor.java`):**
   - `executeSingleRow` runs inside one `TransactionTemplate` (`PROPAGATION_REQUIRES_NEW`, `ISOLATION_READ_COMMITTED`):
     1. Acquires `PESSIMISTIC_WRITE` (`FOR UPDATE`) on `student_import_rows` and verifies `validationStatus == VALID && executionStatus == PENDING`.
     2. Invokes `StudentAdmissionAndEnrollmentService.submitRegistration` directly in **the same database transaction** (`Propagation.REQUIRED`).
     3. Persists `executionStatus = SUCCEEDED`, `createdStudentId`, `createdEnrollmentId`, and `executedAt` in **the same transaction**.
   - Any exception between admission persistence and `SUCCEEDED` persistence rolls back the **entire** transaction (`Student`, `StudentEnrollment`, `StudentSemesterEnrollment`, `StudentSubjectAllocation`, `student_id_sequences`, and `student_import_rows` remains `PENDING`).
3. **Conditional Failure Recording (`StudentImportRowRepository.java`, `StudentImportRowExecutor.java`, `StudentImportService.java`):**
   - When `executeSingleRow` throws and rolls back, `StudentImportService.executeJob` catches the exception and calls `rowExecutor.markRowFailedIfPending(...)` in a separate `REQUIRES_NEW` transaction.
   - `markRowFailedIfPending` locks `student_import_rows` (`FOR UPDATE`), checks `executionStatus == PENDING`, and executes conditional JPQL `UPDATE StudentImportRow r SET r.executionStatus = 'FAILED', ... WHERE ... AND r.executionStatus = 'PENDING'` — **never overwriting a `SUCCEEDED` row with `FAILED` during concurrent recovery**.
4. **Preserved Safeguards:**
   - Preserved canonical locking order (`IG-06-23`), job-scoped confirmed `RegistrationMode` enforcement (`resolveConfirmedMode`), idempotent `finalizeJob`, aggregate XLSX `ZipSecureFile` bounds, and `purgeExpiredStagingJobs` retention cleanup (`DELETE FROM StudentImportRow` before `jobRepository.deleteAllInBatch`, protecting `EXECUTING` jobs).

---

## 3. Dependency Convergence vs. Vulnerability Evidence

### 3.1 Dependency Convergence Evidence (`mvn dependency:tree`)
- `org.apache.poi:poi-ooxml:5.5.1` (`poi:5.5.1`, `poi-ooxml-lite:5.5.1`, `xmlbeans:5.3.0`, `commons-compress:1.28.0`, `commons-collections4:4.5.0`, `commons-math3:3.6.1`)
- `com.opencsv:opencsv:5.12.0` (`commons-lang3:3.18.0`, `commons-text:1.13.1`)
- `<commons-lang3.version>3.18.0</commons-lang3.version>` resolves `commons-compress:1.28.0`'s `SystemProperties.getUserName(String)` requirement over Spring Boot Parent `3.3.4`'s default `3.14.0`.

### 3.2 Dependency Vulnerability Evidence
- `org.apache.poi:poi-ooxml:5.5.1`: Current release above `< 5.4.0` (patched for OOXML duplicate zip entry flaw **CVE-2025-31672**); no known unpatched high-severity CVEs.
- `org.apache.commons:commons-compress:1.28.0`: Remediates historical `1.21–1.25` archive/Pack200 CVEs (e.g. **CVE-2024-26308**); no known active CVEs on `1.28.0`.
- `org.apache.commons:commons-lang3:3.18.0`: Specifically released to patch **CVE-2025-48924** (uncontrolled recursion / `StackOverflowError` DoS in `ClassUtils.getClass(...)` affecting `3.0` to `< 3.18.0`).
- `com.opencsv:opencsv:5.12.0`: Maintenance release aligned with `commons-lang3:3.18.0`; no tracked active CVEs.

---

## 4. Targeted Verification Evidence

- Command: `mvn -f backend/pom.xml test "-Dtest=BulkStudentImportIntegrationTest"` (MySQL 8.0.36 Testcontainers at Flyway V17)
- Result: **Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**
  - **Injected-failure atomicity test (`IG-06-29`):** Injected `IllegalStateException("Injected crash before SUCCEEDED")` after `submitRegistration` persisted `0028NEXT03` and before `SUCCEEDED` persistence. Confirmed complete rollback (`studentRepository.countByCollegeId == 1`, `0028NEXT03` absent, `student_id_sequences.last_sequence == 1L`, row status `PENDING`). Subsequent `resumeImport` succeeded once (`COMPLETED`, `studentRepository.countByCollegeId == 2`, `last_sequence == 2L`). Calling `markRowFailedIfPending` on the `SUCCEEDED` row returned `false` and left `SUCCEEDED` intact.
  - Preserved all prior `BulkStudentImportIntegrationTest` assertions (failed-then-succeeded row, `IMPORT_RESUME_MODE_MISMATCH`, `IMPORT_JOB_EXPIRED` + PII scrubbing, retention cleanup, `SUPER_ADMIN` `403`, cross-tenant `404`).
