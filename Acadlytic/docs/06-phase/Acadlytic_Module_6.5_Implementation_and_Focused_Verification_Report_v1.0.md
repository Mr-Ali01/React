# Acadlytic — Module 6.5 Implementation and Focused Verification Report v1.0

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Module:** Phase 06, Module 6.5 — Bulk Student Import & Validation  
**Baseline:** Phase 01–05 APPROVED (`638e895`); Module 6.1 APPROVED (`337e5ed`); Modules 6.2–6.4 technically APPROVED; Flyway V17 active on `localhost:3306/acadlytic`.

---

## 1. Documentation & Source Dependencies Inspected

- Inspected `V17__student_records_and_enrollment_schema.sql` (`student_import_jobs` and `student_import_rows`, including `import_row_number`, `uq_sir_job_row`, `chk_sij_status`, `chk_sir_validation`, `chk_sir_execution`).
- Inspected `backend/pom.xml`, `AuditEventType.java`, `StudentAdmissionAndEnrollmentService.java`, `StudentRegistrationRequest.java`, `StudentIdGeneratorService.java`, `HallTicketService.java`, `StudentSubjectAllocationService.java`, `CourseRepository.java`, `CourseBatchRepository.java`, `BatchSectionRepository.java`, and `StudentEnrollmentRepository.java`.
- Inspected frontend `StudentDirectoryPage.tsx`, `StudentRegistrationPage.tsx`, `StudentProfilePage.tsx`, `studentService.ts`, `queryKeys.ts`, `useStudents.ts`, `navigation.ts`, and `routes/index.tsx`.

---

## 2. Spreadsheet Dependency Compatibility & Convergence

- Added `org.apache.poi:poi-ooxml:5.5.1` and `com.opencsv:opencsv:5.12.0` to `backend/pom.xml`.
- **Convergence finding & fix:** `poi-ooxml:5.5.1` pulls `commons-compress:1.28.0`, which requires `org.apache.commons.lang3.SystemProperties.getUserName(String)` (`commons-lang3:3.18.0`), whereas Spring Boot Parent `3.3.4` pinned `commons-lang3` to `3.14.0`. Set `<commons-lang3.version>3.18.0</commons-lang3.version>` in `backend/pom.xml`, resolving Java 21 compilation, dependency convergence, and Testcontainers runtime cleanly.
- **Parser & export hardening:** Enforced `MAX_FILE_BYTES = 5 MB`, `MAX_IMPORT_ROWS = 2000`, `ZipSecureFile.setMinInflateRatio(0.01d)`, `ZipSecureFile.setMaxEntrySize(5 MB)`, and CSV formula-injection sanitization (`sanitizeCsvCell` prefixes leading `=`, `+`, `-`, `@`, `\t`, `\r` with `'`).

---

## 3. Backend Implementation & V17 Schema Alignment

### 3.1 Entities, Enums & Repositories
- **Enums:** `ImportFileFormat`, `ImportJobStatus`, `ImportRowValidationStatus`, `ImportRowExecutionStatus`.
- **Entities:** `StudentImportJob` (`student_import_jobs`) and `StudentImportRow` (`student_import_rows`, using `import_row_number` and JSON `raw_payload_json`).
- **Repositories:** `StudentImportJobRepository` (`findByIdAndCollegeIdWithLock`), `StudentImportRowRepository` (`findByIdAndJobIdAndCollegeIdWithLock`, `countByJobIdAndCollegeIdAndExecutionStatus`), plus case-insensitive code lookups on `CourseRepository` and `CourseBatchRepository`.
- **Audit Events:** Added `STUDENT_IMPORT_PREVIEWED`, `STUDENT_IMPORT_CONFIRMED`, `STUDENT_IMPORT_COMPLETED`, `STUDENT_IMPORT_RESUMED` to `AuditEventType` (no raw student PII in audit metadata).

### 3.2 Templates, Zero-Write Preview & Shared Admission Engine Integration
- **`StudentImportSpreadsheetHelper`:** Generates XLSX (text-formatted `@` Hall Ticket column + College-specific `Reference Data` sheet) and CSV templates; rejects numeric/formula XLSX Hall Ticket cells (`AMBIGUOUS_HALL_TICKET_CELL`); preserves leading zeros and original casing; supports custom column header mapping.
- **`StudentImportService.previewImport`:** Persists only `student_import_jobs` (`PREVIEWED`, 24-hour expiry) and `student_import_rows` (`VALID`/`INVALID`) with **zero operational writes** to `students`, `student_enrollments`, `student_semester_enrollments`, `student_subject_allocations`, or `student_id_sequences`.
- **`StudentImportRowExecutor`:** Separate Spring bean using `@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)` (no self-invocation) with `PESSIMISTIC_WRITE` row-level fencing (`findByIdAndJobIdAndCollegeIdWithLock`) and JVM ownership tracking (`activeInJvmJobs`).
  - Reuses `StudentAdmissionAndEnrollmentService.submitRegistration` directly inside each row's transaction so successful admission and `SUCCEEDED` row persistence commit atomically, while failed rows roll back cleanly and are marked `FAILED` without rolling back other rows.
  - Supports `confirmImport` (from `PREVIEWED` only; rejects repeated confirmation with `409`) and `resumeImport` (from interrupted `EXECUTING` jobs, processing only remaining `VALID` + `PENDING` rows).
- **`CollegeStudentImportController`:** `@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")` under `/api/v1/college/students/imports` (`SUPER_ADMIN` receives `403`; cross-tenant job access returns `404`).

---

## 4. Frontend Deliverables

- Extended `frontend/src/types/students.ts`, `frontend/src/services/studentService.ts`, `frontend/src/services/queryKeys.ts`, and `frontend/src/hooks/useStudents.ts`.
- Created `frontend/src/pages/students/BulkStudentImportPage.tsx` (`/college/students/import`) with XLSX/CSV template downloads, file upload + custom column mapping, validation summary & preview table, `REGISTER_AND_ENROLL` / `REGISTER` mode selector, `Import N Valid Students` confirmation, `Resume Interrupted Import`, Import History drawer, and CSV/XLSX error report downloads.
- Updated `StudentDirectoryPage.tsx` (`Bulk Import` button in header actions; row actions remain `View Profile` only), `navigation.ts`, and `routes/index.tsx`.

---

## 5. Focused Verification Evidence

| Check | Scope | Result |
|---|---|---|
| `mvn -f backend/pom.xml test "-Dtest=BulkStudentImportIntegrationTest"` | XLSX/CSV templates, text Hall Ticket leading-zero preservation, numeric/formula cell rejection, custom CSV mapping, zero-write preview, shared admission engine execution, independent row transactions, interrupted resume & concurrent resume fencing, formula-injection sanitization, `SUPER_ADMIN` `403`, cross-tenant `404` | **2/2 PASS** (`BUILD SUCCESS`) |
| `npx vitest run src/test/bulk-student-import.test.tsx` | Navigation visibility, directory `Bulk Import` button, upload preview, confirmation, and interrupted job resume | **3/3 PASS** |
| `npx tsc -b` | Frontend TypeScript compilation | **PASS (0 errors)** |
| `npm run build` | Vite production bundle (`tsc && vite build`) | **PASS (`11.93s`)** |

---

## 6. Deferred Items & Manual Acceptance Scenarios

- **Deferred to Module 6.7:** Consolidated manual UI acceptance across Modules 6.1–6.6 (template download, XLSX/CSV upload, custom column mapping, duplicate detection, partial error report download, and Student Directory refresh verification) and DBR-06-01.
- **Out of Scope (Preserved):** Module 6.6 (Semester Promotion & Student Lifecycle) not started; persistent V1–V17 database and `ACADLYTIC_MASTER_CONTEXT.md` untouched.
