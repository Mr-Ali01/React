# Acadlytic — Module 6.5 Final Transaction Safety Verification Report v1.2

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Phase 06 Plan v1.1; Module 6.5 Correction Report v1.1; Flyway V17 active on `localhost:3306/acadlytic`; V1–V17 migrations unmodified.

---

## 1. Inspection Findings (**IG-06-28**)

1. **JDBC Savepoint vs. Spring `JpaTransactionManager` `rollback-only` Conflict (Confirmed & Replaced):**
   - `StudentAdmissionAndEnrollmentService.submitRegistration` is `@Transactional(isolation = Isolation.READ_COMMITTED)` (`Propagation.REQUIRED`).
   - When `submitRegistration` threw `AppException` (`RuntimeException`), Spring's `TransactionInterceptor` marked the participating `JpaTransactionManager` transaction as `rollback-only`. Rolling back a JDBC `Savepoint` inside the same Spring transaction could not clear Spring's `rollback-only` flag, which would cause `UnexpectedRollbackException` on commit when persisting `FAILED` on `student_import_rows`.
2. **Bulk Staging Cleanup FK Ordering Bug (Confirmed & Fixed):**
   - In `StudentImportRowRepository`, `deleteByJobIdIn` was a derived Spring Data delete query that was not executed in SQL before `jobRepository.deleteAllInBatch(purgeable)`, causing `SQLIntegrityConstraintViolationException` on `fk_sir_job_college` (`ON DELETE RESTRICT`) when deleting expired staging jobs.
3. **Job-Scoped Confirmed Mode Lookup:**
   - Verified `StudentImportRowExecutor.resolveConfirmedMode(Long collegeId, Long jobId)` queries `AuditEventRepository.findByCollegeIdAndEventTypeOrderByCreatedAtDescIdDesc(collegeId, AuditEventType.STUDENT_IMPORT_CONFIRMED)` and matches `metadata.jobId == jobId` scoped to `collegeId`.
4. **Aggregate XLSX Decompression & Dependency Evidence:**
   - Verified `poi-ooxml:5.5.1` (`poi:5.5.1`, `poi-ooxml-lite:5.5.1`, `xmlbeans:5.3.0`, `commons-compress:1.28.0`, `commons-collections4:4.5.0`, `commons-math3:3.6.1`) and `opencsv:5.12.0` (`commons-lang3:3.18.0`, `commons-text:1.13.1`) via `mvn dependency:tree`.
   - Tightened `ZipSecureFile.setMaxFileCount(100)` alongside `setMinInflateRatio(0.01d)`, `setMaxEntrySize(5 MB)`, and `setMaxTextSize(5 MB)`.

---

## 2. Exact Corrections Implemented

1. **`StudentImportAdmissionInvoker.java` (New Bean):**
   - Wraps `StudentAdmissionAndEnrollmentService.submitRegistration` in `@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)` so any `AppException` / `RuntimeException` marks and rolls back **only** the inner admission transaction without tainting the outer row-fencing transaction.
2. **`StudentImportRowExecutor.java`:**
   - Removed the JDBC `Savepoint` / `DataSourceUtils` / `EntityManager` workaround.
   - Outer `TransactionTemplate` (`PROPAGATION_REQUIRES_NEW`, `ISOLATION_READ_COMMITTED`) acquires `PESSIMISTIC_WRITE` (`FOR UPDATE`) on `student_import_rows` (`if (validationStatus != VALID || executionStatus != PENDING) return false`), invokes `admissionInvoker.executeAdmission(...)` (disjoint lock set), and while still holding the `FOR UPDATE` row lock commits `SUCCEEDED` (`createdStudentId`, `createdEnrollmentId`) on success or `FAILED` (`errorCode`, `errorMessage`) on failure — **zero race window** and **zero `UnexpectedRollbackException`**.
3. **`StudentImportRowRepository.java`:**
   - Replaced derived `deleteByJobIdIn` with `@Modifying @Query("DELETE FROM StudentImportRow r WHERE r.jobId IN :jobIds")` so child `student_import_rows` are deleted in SQL immediately before `jobRepository.deleteAllInBatch(purgeable)`.

---

## 3. Independently Committed Database Assertions & Focused Verification

- Command: `mvn -f backend/pom.xml test "-Dtest=BulkStudentImportIntegrationTest"` (MySQL 8.0.36 Testcontainers at Flyway V17)
- Result: **Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**
  - `failedAdmissionFollowedBySuccessfulRowAndEffectiveCleanupWork`:
    - Row 1 passed preview and failed deep inside `submitRegistration` (`ELECTIVE_GROUP_COUNT_INVALID` after `Student`, `StudentEnrollment`, and `student_id_sequences` were touched); Row 2 in the same import succeeded.
    - Fresh transaction reads confirmed: job finalized as `COMPLETED_WITH_ERRORS` (`succeededRows = 1`, `failedRows = 1`); Row 1 committed as `FAILED` (`ELECTIVE_GROUP_COUNT_INVALID`, `createdStudentId = null`) with zero `Student` / `StudentEnrollment` persisted for `0028FAIL01`; Row 2 committed as `SUCCEEDED`; `student_id_sequences.last_sequence == 1L` (zero sequence gap); and expired `COMPLETED_WITH_ERRORS` staging job (`expiresAt < now - 8 days`) was deleted cleanly on subsequent `previewImport`.
  - Frontend files were not modified; prior Module 6.5 frontend verification (`3/3` Vitest, `npx tsc -b`, `npm run build`) remains valid.
