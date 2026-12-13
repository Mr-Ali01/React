# Acadlytic Module 6.7 — Task 06 Bulk Import UI and Mapping Improvements

13 December 2026 · Approved baseline `aafd274` · resumed from `c7fa8ad`

**TASK 06 IMPLEMENTATION COMPLETE — PENDING TECHNICAL REVIEW; MANUAL ACCEPTANCE DEFERRED**

## Implementation

| Decision | Result |
| --- | --- |
| BD-06-28 / DBR-06-14 | One native file-selection surface supports Browse Files, drag and drop, Replace File and Remove File. It shows name, format and size, and rejects multiple files, empty files, unsupported extensions and files above 5 MiB. File selection requires a separate preview action. The backend continues to enforce the 2,000-row limit and workbook safeguards. |
| BD-06-29 / DBR-06-15 | Template metadata identifies application keys and canonical headers. The API rejects malformed JSON, duplicate keys, non-object input and non-text values with HTTP 400. The shared CSV/XLSX mapping resolver rejects unknown target keys, empty or missing sources, duplicate requested sources and multiple columns resolving to one field. |
| BD-06-30 | Date of Birth and Admission Date text use strict `YYYY-MM-DD` with calendar validation and field-specific errors. Native date-formatted XLSX cells still resolve to ISO dates. |
| BD-06-31 | Each current preview is bound to a candidate revision. Replacing or removing the file or changing an effective mapping clears its result and requires a new preview. Historical jobs remain available through an explicit Inspect action. |

Browse and drop use the same extension and size checks. CSV selection accepts empty or variable browser MIME metadata. The browser sends the same multipart request with an optional `columnMapping` JSON object. Canonical keys, labels and previously supported aliases retain the importer’s existing normalization for case, punctuation, asterisks, whitespace and BOM. `fullName` → `Candidate Name` works when the alternate header exists and resolves unambiguously. Explicit mappings retain precedence for their source column. Unused columns remain permissible.

The page uses a revision check for both successful and failed async responses. A superseded request can finish staging a historical job without changing the selected candidate. Presentation controls and execution-only Admission Mode do not invalidate a preview. Confirm and Resume use the visible job ID and expected version. A synchronous lock prevents duplicate requests and candidate changes during execution. Execution errors direct the owner to re-inspect the recorded job before another attempt. Expired or zero-valid previews have no confirmation action. The backend still decides whether a historical job can execute or resume.

Preview stages import metadata and rows without writing Students, enrollments, semester placements, subjects or reserved rolls. Execution retains the Task 04 explicit-first ordering, automatic lowest-free roll allocation, tenant capacity checks, Hall Ticket uniqueness, and transaction-time revalidation. The per-row transaction, execution fence, idempotency and resume behavior are preserved. There are no dependency or migration changes.

## Fixture compatibility and persistent evidence

The isolated acceptance fixture used the unchanged CSV and XLSX files. With the original manifest's capacity and owned Hall Ticket, XLSX produced 7 valid / 8 invalid and mapped CSV produced 8 valid / 7 invalid. With Section B reduced to 20 and other fixture state held constant, CSV produced 7 valid rows because line 16 requests roll 24. XLSX line 16 still fails numeric Hall Ticket validation. The corrected CSV staged one valid row. Fixture file bytes were preserved.

The read-only verification College snapshot shows three Student profiles, two ACTIVE enrollments and one ADMITTED enrollment, zero Drafts, two active Semester 1 placements, A rolls 1 and 2 and B roll 3, Published local Curriculum 2, and existing sections, years and document metadata. Historical CSV job 4 is PREVIEWED with 0 valid / 15 invalid, and XLSX job 5 is PREVIEWED with 7 valid / 8 invalid. Neither has successful import rows. Job 4 has a different SHA-256 from the original CSV and retains its non-ISO-date validation evidence. Job 5 matches the checked-in XLSX. All preview and execution tests used isolated data.

## Modified files

- Frontend: `frontend/src/pages/students/BulkStudentImportPage.tsx`, `frontend/src/test/bulk-student-import.test.tsx`.
- Backend: `CollegeStudentImportController.java`, `StudentImportSpreadsheetHelper.java`, `StudentImportService.java`, `StudentImportRowExecutor.java`, and `BulkStudentImportIntegrationTest.java` in the Student module.
- Manual acceptance: E02 in the Module 6.7 guide and the Bulk Validation Manifest. Historical tracker results and fixtures were preserved. The overlay covers native selection, mapping and date errors, preview invalidation, history, confirmation, roll assignment, report export and replay/resume.

## Verification and remaining limits

On resume, the working tree held the implementation in `c7fa8ad`. The interrupted backend run had one failing assertion because the test expected 200 for a staged preview. The existing endpoint returns 201 Created. The test was corrected to assert that contract.

The focused MySQL Testcontainers integration run passed **8/8** tests. It verified the authenticated mapping errors and successful staging contract, original fixture compatibility, native XLSX dates, text Hall Tickets, zero operational preview writes, explicit and automatic rolls, contention, execution-time revalidation, row atomicity, and the existing resume and idempotency protections.

The focused Vitest run passed **43/43** tests across Bulk Import UI (11) and Student API contracts (32). It verified file selection and rejection, a late preview after replacement, effective mapping changes, historical inspection, zero-valid confirmation gating, and duplicate execution prevention. TypeScript, the Vite production build and the Git whitespace check passed. Read-only College snapshots matched across the resumed verification, including both staged job hashes. SHA-256 checks also matched all three original fixture files.

Consolidated browser acceptance remains deferred. DBR-06-09, DBR-06-16, Task 04 legacy Draft reserved rolls, historical staged-job revalidation, mixed explicit/automatic resume, Student ID collision-suffix contract, ACE-REF-01, DV-06-10 and proposed DV-06-11 remain tracked. The focused resume test verifies the existing execution fence and competing resume attempts. It does not independently close the mixed-roll resume observation.
