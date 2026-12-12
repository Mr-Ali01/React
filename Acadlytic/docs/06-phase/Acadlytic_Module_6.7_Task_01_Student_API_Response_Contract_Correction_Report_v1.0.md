# Acadlytic Module 6.7 — Task 01 Student API Response Contract Correction v1.0

**TASK 01 IMPLEMENTATION COMPLETE — PENDING OWNER REVIEW & MANUAL RETEST**

Approved checkpoint `aafd274`. Implementation authorization dated 12 December 2026. Basis: [approved investigation report](Acadlytic_Module_6.7_Consolidated_Defect_Investigation_and_Root_Cause_Analysis_Report_v1.0.md#4-shared-api-contract-analysis).

## Root cause and correction

Three Student controllers return bare DTOs, arrays or pages. The Axios interceptor passes the response through. The affected Student service methods previously read the envelope property `response.data.data`, returning undefined even after successful persistence. The 17 methods now use explicit bare Axios body types and read `response.data`. The adapter checks identifying fields, consumed arrays and counters, and pagination shape, while returning the original DTO. A malformed 2xx raises a typed contract error with the operation and failing field. Genuine 400 and 409 failures propagate through the existing API error handler. Empty arrays and empty pages remain valid. These checks verify the fields required by the affected consumers and do not replace server-side DTO or business validation.

| Path relative to `/api/v1/college` | Adapter method | Bare DTO |
| --- | --- | --- |
| POST `/students/registrations` | `submitRegistration` | `StudentRegistrationResponse` (201 new, 200 completion) |
| GET `/batches/{id}/semesters/{n}/allocation-preview` | `previewSemesterAllocation` | `SemesterAllocationPreviewResponse` |
| GET `/enrollments/{id}/semesters` | `listEnrollmentSemesters` | `StudentSemesterEnrollmentResponse[]` |
| POST `/enrollments/{id}/semesters/{n}/subjects` | `allocateSemesterElectives` | `StudentSemesterEnrollmentResponse` |
| GET `/students/imports/template-metadata` | `getImportTemplateMetadata` | `StudentImportTemplateMetadataResponse` |
| GET `/students/imports` | `listImportJobs` | `StudentImportJobResponse[]` |
| GET `/students/imports/{id}` | `getImportJob` | `StudentImportJobResponse` |
| POST `/students/imports/preview` | `previewBulkImport` | `StudentImportJobResponse` (201) |
| POST `/students/imports/{id}/confirm` | `confirmBulkImport` | `StudentImportJobResponse` |
| POST `/students/imports/{id}/resume` | `resumeBulkImport` | `StudentImportJobResponse` |
| POST `/enrollments/{id}/promote` | `promoteIndividual` | `PromoteSemesterResponse` |
| GET `/promotions/preview` | `previewBulkPromotion` | `BulkPromotionPreviewResponse` |
| POST `/promotions/execute` | `executeBulkPromotion` | `BulkPromotionExecuteResponse` |
| GET `/lifecycle/summary` | `getLifecycleSummary` | `LifecycleSummaryResponse` |
| GET `/lifecycle/records` | `listLifecycleRecords` | `PageResponse<LifecycleRecordItemResponse>` |
| POST `/enrollments/{id}/lifecycle` | `transitionLifecycle` | `StudentEnrollmentSummaryResponse` |
| POST `/enrollments/{id}/section-transfer` | `transferSection` | `StudentEnrollmentSummaryResponse` |

Directory, profile, summary, profile update, Hall Ticket correction and document-upload metadata continue to extract `ApiResponse<T>.data`. Direct download URLs for the student document, template and import report remain intact. Focused Axios adapter tests verify wrapped extraction, endpoint URLs and untouched blob handling. The shared interceptor, backend controllers and database schema were outside the patch.

## Consumer and finding status

| Finding | Task 01 result |
| --- | --- |
| DBR-06-02 | Metadata and recent-jobs queries distinguish loading, empty and errors. Validated job DTOs feed preview, detail, confirm and resume. Confirm and resume were tested with mocks only. |
| DBR-06-03 | Summary and paginated enrollment records consume bare bodies with existing tenant keys, filters and pagination. Summary failures display an error. Lifecycle transition and section transfer use corrected contracts. |
| DBR-06-07 | Registration requests allocation preview only for a selected batch and integer semester in the course duration. It distinguishes request failure from no matching result. Batch and semester changes clear elective choices. The form checks selected IDs against the current batch, curriculum and semester preview before submitting them. Promotion also clears electives on course, batch or source-semester changes. |
| DBR-06-08 | Draft, Register, Register & Enroll, Complete Draft and additional enrollment share the corrected adapter. It verifies Student ID and enrollment linkage. Registration replaces the submitted history entry with the returned Student Profile route and shows one mode-appropriate confirmation in its existing banner. |
| DBR-06-09 | Hall Ticket duplicate enforcement remains expected. The unexplained Section GET 409 remains open. |
| DBR-06-12 | Corrected preview and registration remove the known transport blocker. Owner Senior Entry retest remains pending and requires a new persistent enrollment. |
| DBR-06-04 / DBR-06-16 | Affiliation remains resolved. Browser asynchronous listener origin remains open. |
| Other findings | Modal conventions, Academic Year and roll rules, navigation, document preview, layout, drag-and-drop and CSV mapping policy remain in their existing scope. An unmapped `Candidate Name` 400 stays expected. |

A registration submit lock covers repeated clicks until the outcome is known. Genuine errors retain entered values and release the lock. Registration has no automatic mutation retry. When a 2xx cannot be interpreted, or the form fails while handling its returned DTO, the form keeps its buttons locked and directs the owner to verify the persisted profile and enrollment. A malformed registration 2xx also refreshes Student and Batch/Section caches so that reconciliation uses current data. Existing tenant-scoped query keys and mutation invalidation coverage are preserved. Semester history failures and elective option failures are visible independently of empty results.

## Modified files

| File under `frontend/src` | Change |
| --- | --- |
| `services/studentService.ts` | Seventeen bare response adapters, typed contract validation and errors. |
| `types/students.ts` | Registration response permits the omitted semester enrollment field for modes without a semester. |
| `hooks/useStudents.ts` | Allocation query eligibility and registration invalidation after confirmed or malformed 2xx. |
| `pages/students/StudentRegistrationPage.tsx` | Confirmation routing, submission protection and allocation scope. |
| `pages/students/StudentProfilePage.tsx` | Registration confirmation banner, Semester Subjects and elective request errors. |
| `pages/students/BulkStudentImportPage.tsx` | Metadata and recent-jobs loading/error/empty behavior. |
| `pages/students/StudentLifecyclePage.tsx` | Lifecycle summary request failure feedback. |
| `pages/students/SemesterPromotionPage.tsx` | Clear electives when switching course or batch. |
| `test/student-service-contract.test.ts` | New mocked Axios contract suite. |
| `test/student-registration-allocation.test.tsx` | Registration modes, pending and error behavior, preview scope regression. |
| `test/promotion-lifecycle.test.tsx` | Lifecycle pagination assertion. |
| `test/students-directory-profile.test.tsx` | Corrected stale test expectation to distinguish the existing page-level Register action from the View Profile row action. |

The report and these frontend files are the Task 01 changes. Existing Antigravity changes and manual acceptance artifacts were preserved.

## Verification

| Command from `frontend` | Result |
| --- | --- |
| `npm.cmd test -- src/test/student-service-contract.test.ts src/test/student-registration-allocation.test.tsx src/test/bulk-student-import.test.tsx src/test/promotion-lifecycle.test.tsx src/test/students-directory-profile.test.tsx` | **50/50 passed across 5 files**. Contract 31, registration/allocation 10, bulk import 3, lifecycle/promotion 3, directory/profile 3. |
| `npm.cmd run typecheck` | **PASS**, TypeScript `--noEmit`. |
| `node.exe node_modules/vite/bin/vite.js build` | **PASS**, 2,488 modules transformed. Vite reported the bundle-size warning for a chunk above 500 kB. |

The sandbox initially blocked esbuild startup. The permitted focused run exposed two missing CSRF fixture setups and an outdated Directory test assertion, which were corrected in the tests. The consolidated rerun passed with React Router future-flag notices. The build and TypeScript verification were run separately, matching the two stages of the project build. No browser automation, authenticated browser testing, backend test suite or runtime restart was performed. Owner cases remain unexecuted.

## Verified record preservation

Read-only pre/post snapshots of `AVCAS-TEST-001` both showed local curriculum ID 2 Published, `MSC26-M67` active and pinned to curriculum ID 2 and admission year `M67-OLD`, sections A/B active at 20 seats, and three profiles with two ACTIVE enrollments, one ADMITTED enrollment and zero Drafts. Both existing Semester 1 rows remain present. `2026-2027` is current and active, `2028` closed, `M67-OLD` active. Import jobs 4 and 5 remain Previewed at 0/15 and 7/8 valid/invalid respectively, with zero successful rows. `0026MSC002` still belongs to ACTIVE enrollment ID 2. The later-entry synthetic ticket below and Section A roll 3 were unassigned at the final check. No persistent write was used for verification.

## Owner retest

Use the existing College Owner `qa.acadlytic@example.com` in `AVCAS-TEST-001`. Reload the frontend before starting. Perform steps 1–7 as read-only navigation and report each result. Leave confirmation and lifecycle action buttons untouched.

1. **Student Directory** (`/college/students`). Check the three existing profiles. Search `0026MSC002`, choose **View Profile**, and confirm the Hall Ticket and ACTIVE enrollment under **Academic Placement**.
2. **Semester Subjects**. Open it on that ACTIVE enrollment and on the other existing ACTIVE enrollment from Directory. Each should show the existing Semester 1 record and eight allocations. The ADMITTED profile is not an active Semester Subjects fixture.
3. **Register Student** (`/college/students/register`). Select **MSC-CS** and `MSC26-M67`, then enter Starting Semester **1**, **2** and **3** separately. Verify eight mandatory assignments in Semesters 1 and 2, then seven mandatory assignments and the CS303 and CS304 groups in Semester 3. Pick an elective in Semester 3, change to Semester 2, then return to Semester 3 and verify no old selection remains. Exit without submitting.
4. **Bulk Import** (`/college/students/import`). Check template metadata, reference data, column mapping inputs and **Import History**. Inspect the existing XLSX job **#5** and confirm **7 valid / 8 invalid** with row details, including the numeric Hall Ticket rejection. Do not upload another preview or click Import/Resume. XLSX Template and its job report downloads are read-only if you choose to check them.
5. **Lifecycle Management** (`/college/students/lifecycle`). Check that the overview and records load, filter Course MSC-CS, Batch `MSC26-M67` and status ACTIVE, and compare the two matching enrollments. Switch status to ADMITTED and confirm one. Clear filters. Pagination behavior was covered by mocks because the live data fits one page.
6. **Semester Promotion** (`/college/students/promotion`). Select MSC-CS, `MSC26-M67`, optional Section A, From Semester 1 and active target Academic Year `M67-OLD`. Verify it shows Semester 2 eligibility and identifies the two ACTIVE Section A enrollments. Leave candidates unselected and do not execute.
7. **Reconcile visible records**. Return to Directory and Bulk Import history and verify the same profiles and job counts. If the Section GET 409 occurs, record the redacted request details and response error code. For the asynchronous listener, provide its stack and script URL. Both are outside this correction.

**Separate owner authorization required for a persistent test.** Once the read-only cases pass and a new record is approved, use the synthetic [D03 RCA data](Acadlytic_Module_6.7_Consolidated_Defect_Investigation_and_Root_Cause_Analysis_Report_v1.0.md#7-senior-entry-with-electives--d03). Use Hall Ticket `0026MSC003S`, Section A roll 3, Semester 3, electives CS303A-A and CS304B-B, and **Register & Enroll** once. Confirm the success banner on the returned profile and a single Semester 3 enrollment with both electives. Recheck ticket and roll availability before submission. Do not recreate an existing student or repeat the previously finalized Draft.
