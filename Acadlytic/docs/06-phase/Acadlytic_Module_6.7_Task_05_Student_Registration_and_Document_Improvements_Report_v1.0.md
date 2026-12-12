# Acadlytic Module 6.7 — Task 05 Student Registration and Document Improvements

12 December 2026 · Approved checkpoint `aafd274`

**TASK 05 IMPLEMENTATION COMPLETE — PENDING TECHNICAL REVIEW; MANUAL ACCEPTANCE DEFERRED**

## Implementation

| Decision | Delivered |
| --- | --- |
| BD-06-24 / DBR-06-13 | A single HTML form groups personal, contact and guardian, academic and admission, allocation preview, and submission fields. Existing registration fields remain controlled in one submission context. The form supports keyboard activation of each action and suppresses implicit Enter submission from inputs. |
| BD-06-25 | Registration sends the existing JSON payload. Documents are uploaded through a persisted Student Profile, including after saving a Draft. Upload uses the common feedback and duplicate-submission protection, and refreshes the Student document list. |
| BD-06-26 / DBR-06-11 | View Document opens authenticated PDF, JPEG, or PNG content in a shared application modal. Existing Download and Remove actions remain available. |
| BD-06-27 / DBR-06-12 | Senior Entry displays the selected starting Semester, pinned placement, mandatory assignments, elective options, and group count and credit limits. The existing backend rules and lifecycle remain authoritative. |

Save Draft still permits incomplete personal and contact information. Final actions require the existing fields, including a user-supplied Hall Ticket and a Section when the Batch requires one. Register produces ADMITTED status without allocating subjects. Register & Enroll produces ACTIVE status and allocates the starting Semester. Complete Draft retains the persisted profile and enrollment IDs. Additional enrollment keeps the existing Student identity. Validation and genuine API failures keep entered values. The Task 01 reconciliation guard and Task 02 SweetAlert2 submission lock remain active through acknowledgement and profile navigation. Task 04 remains the authority for Section rolls; the form shows the assignment explanation and sends no manual roll.

## Document preview architecture

- The authenticated Axios client retrieves a binary Blob from the existing Student/document download route. The existing College authorization, scoped Student/document lookup, active-record condition, server file signature validation, attachment disposition and `nosniff` response header remain in effect. The preview checks the allowlisted metadata MIME against the response Blob type and leading signature, and enforces the existing 10 MB maximum before rendering.
- A lazy-loaded Mozilla PDF.js display module and locally bundled worker render one page at a time into a bounded canvas. The implementation does not instantiate the interactive viewer, attach PDF actions, render an HTML annotation layer, or enable XFA. It uses no remote preview service or new backend endpoint. Existing browser policies continue to apply. The worker build is kept as a separate asset loaded on demand.
- JPEG and PNG use a validated Blob object URL released on close, switch, or unmount. Cleanup aborts the request, guards late results, cancels page drawing and destroys any PDF loading task. Failed retrieval, authorization, missing or removed file, invalid type and render failures have distinct feedback, with the existing authorized Download link available.
- PDFs that the local renderer cannot handle, including password-protected files, use the Download fallback. Canvas preview provides visual reading and page controls. Browser rendering, device compatibility and visual accessibility remain for consolidated owner acceptance. No server security header changes were needed. [Mozilla PDF.js display-layer setup](https://mozilla.github.io/pdf.js/getting_started/)

## Senior Entry evidence and D03 owner walkthrough

Read-only inspection of live MSC-CS Curriculum 2 v1 found Semester 3 record ID 4 with seven mandatory assignments. CS303 requires exactly one selection and at least 4 credits. CS304 requires exactly one selection and at least 2 credits. The synthetic Hall Ticket `0026MSC003S` was free at inspection. No test registered it against the persistent database.

In consolidated acceptance, open **Students → Register Student** as College Owner. Use Meera Iyer, `2003-11-09`, Female, `OU-M67-C`, `m67.meera.iyer@example.com`, `2025550103`, Iyer Test Guardian, `2025550123`, and `13 Test Lane, Example Nagar, Hyderabad`. Select MSC-CS, `MSC26-M67`, Section A, `2026-12-12`, and Semester 3. Recheck ticket availability. Verify that one CS303 option alone is rejected, and that both CS303A-A and CS303B-B together are rejected even with a valid CS304 choice. Then choose CS303A-A and CS304B-B and use **Register & Enroll** once. Acknowledge success and check Academic Placement and Semester Subjects for one ACTIVE enrollment and one ACTIVE Semester 3 record with seven mandatory and two elective snapshots. Semester 1 and 2 must be absent. Section A's next roll was 3 when rolls 1 and 2 were observed; the transaction determines the actual value.

The isolated D03 fixture passed valid, blank/pending, partial, excessive, duplicate, foreign Semester and Curriculum, and insufficient-credit scenarios. Failed allocation left no Student or occupied roll. Promotion to Semester 4 preserved the roll and the Semester 3 assignment snapshots. The acceptance guide updates D03 and F03 and preserves earlier data and tracker statuses.

## Changed files

- Registration and documents: `StudentRegistrationPage.tsx`, `StudentProfilePage.tsx`, `StudentDocumentPreviewModal.tsx`, `studentService.ts`.
- Frontend dependency: `package.json`, `package-lock.json` with `pdfjs-dist` 6.5.438.
- Frontend tests: `student-registration-allocation.test.tsx`, `students-directory-profile.test.tsx`, `student-document-preview.test.tsx`, `student-service-contract.test.ts`.
- Backend tests: `EnrollmentAndSubjectAllocationIntegrationTest.java` and `StudentIdentityAndProfileIntegrationTest.java`. Backend production code and migrations were untouched.
- Manual acceptance: `Acadlytic_Module_6.7_Realistic_End_to_End_Manual_Test_Guide_v1.0.md`.

## Verification and preservation

| Check | Result |
| --- | --- |
| Focused backend | **7/7 passed** across the two isolated suites. |
| Consolidated Vitest | **59/59 passed** across Student API contracts (32), registration/allocation (12), directory/profile (5), and document preview (10). |
| TypeScript | Passed. |
| Production build | Passed, including emission of the same-origin PDF worker asset. |
| Git whitespace check | Passed. |

The isolated MySQL 8.0.36 / Flyway V17 Senior Entry and enrollment suite passed **4/4**. The Student identity and document suite passed **3/3** on its focused rerun. Same-College retrieval returned exact PDF and PNG bytes and preserved attachment and MIME headers. Wrong Student, cross-tenant and removed records returned 404. A signature-mismatched file was rejected. Browser PDF behavior was mocked in Vitest.

Read-only before/after inspection on MySQL 8.4.0 preserved three Student profiles, two ACTIVE and one ADMITTED enrollment, zero Drafts, original Semester 1 records and Section rolls, the Published Curriculum, Batch, Sections and Academic Years. Job 4 remained PREVIEWED at 0 valid / 15 invalid and job 5 at 7 valid / 8 invalid. The existing active PNG metadata remained unchanged. Manual acceptance was not executed.

DBR-06-09 and DBR-06-16 remain unresolved. The Task 04 legacy Draft reservation and import-resume observations, ACE-REF-01, DV-06-10, and proposed DV-06-11 remain deferred. Owner review of D03, actual document rendering and form behavior remains part of consolidated acceptance.
