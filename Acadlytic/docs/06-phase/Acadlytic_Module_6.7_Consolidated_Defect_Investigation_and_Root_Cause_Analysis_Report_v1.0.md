# Acadlytic Module 6.7 — Consolidated Defect Investigation and Root Cause Analysis v1.0

**Date** 12 December 2026  
**Verdict** INVESTIGATION PARTIAL — ADDITIONAL EVIDENCE REQUIRED  
**Authorization** Investigation only. Proposed changes await owner approval.

## 1. Executive summary

Investigated all 16 references. The primary classification counts are six confirmed application defects (02, 03, 05, 06, 07, 08), one expected business validation (15), three functional enhancements (11, 13, 14), two business-rule amendments (01, 10), one implemented workflow with no independent defect demonstrated (12), one resolved configuration item (04), one mixed/unresolved finding (09), and one unresolved origin (16). DBR-06-01 also has a confirmed date-picker gap. DBR-06-09 contains confirmed expected Hall Ticket validation alongside an unresolved Section GET conflict.

**Fix the Student API adapter first.** Three student controllers send bare DTOs, lists, or pages. Axios passes the response through, while the Student service reads the nonexistent inner `data` property. The live frontend module has that mapping and the running backend OpenAPI independently describes the bare schemas. A write can commit before the UI reads a missing property and reports failure. A staging preview can commit and appear to fail for the same reason. Section, Batch and Academic Year controllers use the normal envelope and need independent analysis.

Read-only records confirm two active first-semester enrollments and a third enrollment finalized from Draft to Admitted. `0026MSC002` belongs to the second active enrollment. The same retry request cannot assign that ticket again. Two import previews were staged after the baseline. Neither was executed. The uploaded CSV differs from the repository fixture and contains non-ISO dates. The uploaded XLSX matches the repository fixture and staged 7 valid of 15 rows.

Evidence labels in this report distinguish **source** inspection, **live** runtime observations, **DB** query results and **owner** observations. Owner console and HTTP excerpts are reported evidence. No browser reproduction, new state-changing request, credential use in browser, runtime restart, build or test run occurred.

## 2. Repository, runtime and database baseline

| Item | Verified state |
| --- | --- |
| Workspace / Git root | `C:/React/Acadlytic` / `C:/React` |
| Branch / baseline | `main`, two ahead of `origin/main`, HEAD `aafd274` |
| Index | No staged changes |
| Existing tracked edits | `GenericAcademicDatasetImporter.java`, `V6DocumentLevelReviewMigrationTest.java`, `AdoptCourseModal.tsx` |
| Existing untracked | DBR-06-04 regression draft, manual-acceptance folder and ZIP, catalog handoff ZIP, and two files in sibling resultPoint |
| Live frontend | Node PID 9908 on 5173, start observed at 14:09:55 IST. GET root and Vite-served Student service returned HTTP 200. The served module contains the extra `.data` access. Vite source proxies `/api` to configured target, default localhost:8080. |
| Live backend | Java PID 25772 on 8080, start observed at 14:10:11 IST. `/api/v1/health` and configured `/api-docs` returned 200. The runtime OpenAPI exposes the affected routes with expected raw or wrapped schemas as documented below. |
| Database | Authorized localhost:3306 inspection using existing configuration in a read-only transaction. MySQL 8.4.0, schema `acadlytic`, Flyway V17, 44 base tables. MySQL PID 6964. |
| Evidence limits | No matching current backend request log, browser HAR, complete browser stack or session capture was available in the inspected workspace. The logs found at the root concern catalog import. Full runtime build identity, browser cache at the original failure and actual launch overrides were not established. Live contracts match the implicated source and explain the failures without requiring a stale build hypothesis. |

### Persisted verification state

| Area | DB evidence |
| --- | --- |
| College and Course | Active, approved College ID 1 `AVCAS-TEST-001`, structured OU ID 1. Local MSC-CS ID 2 active. Local Curriculum ID 2, v1 `CBCS 2025-26 reference`, Published. |
| Academic Years | ID 1 `2026-2027` (current, Active), 2026-12-11 to 2027-10-24, 317 elapsed days. ID 2 `2028` (Closed), 2027-01-21 to 2028-06-25, 521 days. ID 3 `M67-OLD` (Active), 2026-12-12 to 2028-01-11, 395 days. |
| Batch | ID 1 `MSC26-M67`, label `MSC-CS 2027 Intake M67`, Active, intake 60, section optional, pinned to Course 2, Curriculum 2 and **year 3**. No second batch. |
| Sections and mentors | A and B, IDs 1 and 2, Active, 20 seats each. Two active mentors, one active range of 1–20 on each section. No T or S. |
| Student / enrollment IDs 1 and 2 | Both profiles Active and both enrollments ACTIVE, Batch 1, Curriculum 2, year 3, Section A, rolls 1 and 2. Each has exactly one ACTIVE Semester 1 and eight AUTO_MANDATORY allocations. Enrollment 2 holds `0026MSC002`. |
| Student / enrollment ID 3 | Same IDs through `DRAFT_SAVED` and `ADMISSION_REGISTERED`. Section B, roll 3, final enrollment ADMITTED, profile Active, no semester row. This is the expected Register-only result. There are zero current Draft records and no elective allocations. |
| Import jobs | Three historical jobs plus CSV job 4 (0 valid, 15 invalid) and XLSX job 5 (7 valid, 8 invalid), both PREVIEWED. Job 5 hash matches local XLSX. Job 4 hash differs from local CSV. No confirmed bulk execution or new bulk enrollments. |
| Audit | Three curriculum publications, two reopen actions, one clone and one deletion across recorded history. Current v1 is the only surviving local curriculum. Events also show Academic Year create/update/close, one Batch create and eleven successful Batch update events, two Section creates and three successful updates, two Mentor creates and two allocations, two Student enrollments, one Draft save, one register-only finalization, one Student document upload and five import previews. Audit event counts may include repeated requests or no-op updates. |

The ticket’s owning enrollment and its Semester 1 allocations committed at the first successful write recorded for that ticket. The database cannot correlate this commit to a particular browser console entry without request timestamps or IDs. Do not submit the same registration or re-create the existing draft. The previous acceptance guide is an input plan, and its row counts, year assumptions, batch capacity, sections and Draft state no longer describe the working data. The artifacts remain unchanged. The approved promotion target `2028` from the old guide is now closed, and the old `M67-OLD` negative control is Active and operationally referenced. Select future retest records deliberately and leave existing records intact.

### Reference basis

Reviewed the relevant [Master Context](../00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), [data ownership](../05-architecture/data-ownership.md) and [API architecture](../05-architecture/api-architecture.md) sections, the [approved Phase 06 plan v1.1](Acadlytic_Phase_06_Consolidated_Implementation_Plan_v1.1.md) and Module 6.1–6.6 implementation/verification reports, [Stage A preparation](Acadlytic_Module_6.7_Stage_A_Manual_Verification_Preparation_Report_v1.0.md) and [catalog acceptance](../academic-catalog-expansion/Acadlytic_Academic_Catalog_Expansion_Stage_06_Final_Publication_and_Acceptance_Report_v1.0.md). The approved plan and module reports carry the BD-06-01–18 baseline. A separately tracked original decision register was not located. Read the manual guide, dataset, tracker, bug register, manifest and the three bulk fixtures under [manual-acceptance](manual-acceptance/). The tracker still carries the original NOT_RUN entries. Owner observations and current DB records are the evidence of subsequent manual activity.

## 3. Finding-wise investigation

| ID | Final classification | Priority / severity | Blocker and confidence | Dependencies |
| --- | --- | --- | --- | --- |
| 01 | REQUESTED BUSINESS-RULE AMENDMENT; confirmed picker gap | Medium / moderate | No for existing dates; high source/DB | Owner calendar and legacy-date decisions |
| 02 | CONFIRMED APPLICATION DEFECT | High / major | Yes, bulk UI; high source/live/DB | Shared Student adapter |
| 03 | CONFIRMED APPLICATION DEFECT | High / major | Yes, lifecycle UI; high source/live | Shared Student adapter |
| 04 | ALREADY RESOLVED | Closed / none | No; high DB and prior owner retest | Preserve OU relationship |
| 05 | CONFIRMED APPLICATION DEFECT in inconsistent update feedback; close policy is an enhancement | Medium / moderate | No; high source, partial runtime | Decide detail-panel policy; 08 independently |
| 06 | CONFIRMED APPLICATION DEFECT | Medium / moderate | No; high source | Shared Sidebar nested matching |
| 07 | CONFIRMED APPLICATION DEFECT | High / major | Yes, preview/elective workflow; high source/live | Shared Student adapter |
| 08 | CONFIRMED APPLICATION DEFECT | Critical / major | Yes, false failure after writes; high source/live/DB | Shared Student adapter, reconcile before retest |
| 09 | EXPECTED BUSINESS VALIDATION for POST; ROOT CAUSE NOT YET CONFIRMED for GET | High / major | GET potentially blocking; POST protective; high POST, low GET | 08; redacted GET response |
| 10 | REQUESTED BUSINESS-RULE AMENDMENT | Medium / high integrity impact | No; high source | Allocation policy and concurrency approval |
| 11 | REQUESTED FUNCTIONAL ENHANCEMENT | Medium / moderate | No; high source | Private document policy |
| 12 | EXPECTED BUSINESS VALIDATION within supported senior entry; no independent defect confirmed | High / major if preview blocked | Blocked by 07/08 until corrected; high source/DB, no D03 runtime write | 07/08, actual local curriculum |
| 13 | REQUESTED FUNCTIONAL ENHANCEMENT | Medium / moderate | No; high source | Fix 08 first |
| 14 | REQUESTED FUNCTIONAL ENHANCEMENT | Low / minor | No; high source | Fix 02 and preserve import states |
| 15 | EXPECTED BUSINESS VALIDATION for initial request; mapping diagnostics hardening opportunity | Medium / moderate | No with valid mapping; high source/DB | 02 and original upload bytes if disputed |
| 16 | ROOT CAUSE NOT YET CONFIRMED | Low / undetermined | No demonstrated blocker; low | Source stack and clean-profile comparison |

### DBR-06-01 — Academic Year dates and creation feedback

**Owner:** Earlier End Dates should be disabled, duration should be at least one calendar year, and successful create should close and show SweetAlert. No exact runtime exception supplied. **Source:** `AcademicYearsPage.tsx:115–162, 441–453, 542–556` uses native date controls without a dynamic End Date lower bound. Create and edit validate nonblank fields and reject `end < start` on submit. `CollegeAcademicYearController` uses wrapped `ApiResponse`; create/update DTOs require dates; `AcademicYearService.java:130, 193–203, 321–328` enforces chronological order, case-insensitive college code uniqueness and referenced code protection. V17 line 37 enforces `end_date >= start_date`, allowing equal dates. Duplicate names and overlaps are allowed. Closed years cannot be edited or made current. **DB:** ID 1 proves a sub-year span is currently valid. Source closes create on resolved mutation at line 134, resets the form and uses a page banner. Create closure failure in the owner session is not reproduced. Edit is a persistent details panel. Add dynamic date bounds plus inline submit safeguards first. Treat minimum duration as an approved-rule change with legacy handling, and use the notification decision in Section 5. No migration needed for UI bounds.

### DBR-06-02 — Bulk import response handling

**Owner:** `Query data cannot be undefined` for `["students","tenant",1,"importJobs"]` and `["students","tenant",1,"importMetadata"]`; `Cannot read properties of undefined (reading 'validRows')`. **Source/live:** `CollegeStudentImportController.java:47–105` returns bare metadata, job object/list and preview response body. `studentService.ts:150–210` unwraps a second time. `useStudents.ts:171–246` returns that value to queries/mutations. `BulkStudentImportPage.tsx:53–126` reads `result.validRows` after setting active job and the query rejects undefined. The recent-jobs endpoint returns a bounded list, not a page. The UI adds the freshly staged job only if it can consume the DTO or refetch jobs. **DB:** Jobs 4 and 5 prove staging writes; no operation imports students until confirmation. Correct raw response handling across metadata, jobs, preview, confirm, resume and job details together. Leave binary exports, staging validation, per-row atomicity and restart-safe confirmation intact. Empty array fallbacks would hide this contract error.

### DBR-06-03 — Lifecycle records

**Owner:** `Unable to load lifecycle records` and undefined data for the logged tenant/lifecycleRecords key with empty batch, course, section, status and search, page 0, size 10. **Source/live:** `CollegePromotionAndLifecycleController.java:73–89` returns bare `LifecycleSummaryResponse` and `PageResponse<LifecycleRecordItemResponse>`. `studentService.ts:258–281` omits blank HTTP filter parameters and wrongly unwraps both; key values describe client filter state. `StudentLifecycleService.java:123–179` bounds pagination, scopes repository specification to authenticated tenant, excludes Draft enrollments, adds nonblank filters and builds the page. `useStudents.ts:312–325` and `StudentLifecyclePage.tsx:100–108, 328–349` need real page data and show the error. Blank filters and a correctly empty page remain valid. Resolve via shared adapter without changing lifecycle eligibility, enrollment-specific states, history or authorization.

### DBR-06-04 — Structured affiliation

Resolved. Legacy Osmania University text lacked structured `university_id`; OU-specific template eligibility correctly excluded the college. Current college has OU ID 1 and active adopted Course 2 with published local Curriculum 2. Prior owner acceptance is 9/9. Preserve configuration and earlier evidence. No retest or code change proposed.

### DBR-06-05 — Create/edit modal feedback

**Owner:** Academic Year create feedback/closure, Batch update and similar Section behavior. **Source:** Academic Year, Batch and Section create explicitly close on success. Batch and Section update set page banners and deliberately keep detail panels selected. Academic Year edit also keeps details open. Underlying page feedback can be obscured by the modal. The integration lacks a shared close/feedback convention, and no SweetAlert dependency or existing shared toast framework was found in the inspected frontend. **DB:** Successful audit and rows confirm writes, including repeated Batch update events. No source evidence that create paths are designed to stay open. Capture a create request showing HTTP status and modal after success if it persists. Inventory and proposed behavior in Section 5. Preserve edit-panel ancillary actions and invalidate queries through existing hooks.

### DBR-06-06 — Sidebar and breadcrumbs

**Owner:** Both `/college/students` and `/college/students/register` highlighted. **Source:** `Sidebar.tsx:66–89` child `NavLink` uses prefix matching and omits child `end`/custom active matching. Top-level links at 136–145 already allow both. No independent tab strip controls module routing. Student Profile tabs are local view state. Recommend a single nested matcher, with exact reserved Student routes plus an explicit Directory profile match for numeric IDs. Use pathname, so queries for Complete Draft or additional enrollment stay in Register. Test direct links and back/forward, including other nested Super Admin and College menus and `aria-current`. Existing breadcrumb labels come from each page. No API or DB changes.

| Route under `/college` | Current highlight | Proposed highlight | Current breadcrumb |
| --- | --- | --- | --- |
| `/students` | Directory | Directory | Students / Student Directory |
| `/students/register` | Directory + Register Student | Register Student | Students / Register Student |
| `/students/register?studentId={id}&draftEnrollmentId={id}` | Directory + Register Student | Register Student | Students / Complete Draft after hydration |
| `/students/register?studentId={id}` | Directory + Register Student | Register Student | Students / Register Student; New Course Enrollment page title |
| `/students/{id}` | Directory | Directory | Students / Student ID or name; Profile fallback |
| `/students/import` | Directory + Bulk Import | Bulk Import | Students / Bulk Import |
| `/students/promotion` | Directory + Semester Promotion | Semester Promotion | Students / Semester Promotion |
| `/students/lifecycle` | Directory + Lifecycle Management | Lifecycle Management | Students / Lifecycle Management |

`config/navigation.ts:308–317` declares Enrollments unavailable. There is no active route to add for that placeholder. Route source `routes/index.tsx:344–365`. Breadcrumb labels are explicit page props.

### DBR-06-07 — Subject and lab allocation preview

**Owner:** Undefined query for `["students","tenant",1,"allocationPreview",1,1]`, also Semester 2 and 3. **Source/live:** `CollegeStudentRegistrationController.java:48–53` returns bare `SemesterAllocationPreviewResponse`. `studentService.ts:119–126` unwraps it as an envelope. Hook `useStudents.ts:124–127` runs with tenant, batch and positive semester. Registration and promotion render pending/errors or expect mandatory subjects and elective groups. Backend `StudentSubjectAllocationService` resolves Batch 1, pinned Curriculum 2, and the requested semester under tenant scope. Course choice changes available batches; batch and semester determine the result. Section and Hall Ticket have no role in curriculum preview. Missing batch or out-of-range semester is a separate validation path. Fix the adapter. Clear chosen electives whenever their batch/semester changes and test that stale choices cannot submit for a different pin. Backend membership and group checks remain authoritative.

### DBR-06-08 — Registration, Draft and Complete Draft

**Owner:** `Cannot read properties of undefined (reading 'student')` after save, followed by populated form. **Source/live:** `CollegeStudentRegistrationController.java:39–45` sends raw `StudentRegistrationResponse(student, enrollment, semesterEnrollment)`; returns 201 for a new enrollment and 200 for completing an existing draft. `StudentAdmissionAndEnrollmentService` owns the transactional write. `studentService.ts:109–116` returns undefined, `useStudents.ts:141–148` can still run onSuccess because the promise resolved, and `StudentRegistrationPage.tsx:153–179` throws at `result.student.id` before navigation. Pending disables all three buttons only while waiting. There is no independent successful submission alert in this path. Actual Student and Batch/Section tenant-prefix invalidations already run on resolution, so Directory and strength may reflect success while the form displays failure. Academic allocation and enrollment-semester queries share the Student prefix. Correct success parsing, present one success outcome and route to the persisted profile. Preserve optional sections, explicit existing-student and draft IDs, optimistic versions and unique identity. No action-specific retry or silent recovery that repeats a write. The same structural defect reaches additional enrollment even though no such write was observed.

| Mode | Intended write | Verified state |
| --- | --- | --- |
| SAVE_DRAFT | Draft profile/enrollment may lack ticket, no final Student ID or semester allocation | Draft save event on ID 3, now finalized |
| REGISTER | Final Student ID and ADMITTED enrollment, no operational semester | ID 3 finalized in place with no semester row |
| REGISTER_AND_ENROLL | ACTIVE enrollment and initial semester/allocation snapshots | IDs 1 and 2 committed with Semester 1 allocations |
| Complete Draft | Existing profile/enrollment IDs and versions, complete using selected final mode | IDs 3/3 unchanged between events |
| Additional enrollment | Existing Student ID, separate enrollment and ticket, duplicate-batch guard | Source supported, no second enrollment observed |

### DBR-06-09 — Separate HTTP 409 causes

**POST /api/v1/college/students/registrations**. Owner reported `Hall Ticket Number '0026MSC002' is already assigned within this college.` The precise match is `AppException` with `HALL_TICKET_ALREADY_EXISTS` (409), `HallTicketService.java:65–78`. It trims text, retains leading zeros and case for display, and checks case-insensitively by college. V17 `uq_se_college_hall_ticket` protects persistence. Enrollment 2 already owns the value and has a committed initial semester. Frontend false failure explains why a second submit could happen, but no original request timeline proves it did. Duplicate enrollment is separately `DUPLICATE_BATCH_ENROLLMENT` for the same existing student and batch with a non-discontinued enrollment, and roll conflicts are distinct. Student ID is generated on final registration, Hall Ticket is supplied and college-unique, section roll is optional and section-unique. Normal React Query mutation defaults do not retry this conflict; the only explicit client write retry inspected concerns a rejected CSRF token. Do not auto-generate or change tickets.

**GET /api/v1/college/batches/1/sections**. Owner reported 409 with no body. `CollegeSectionController.java:52–62` and runtime OpenAPI agree it returns wrapped `ApiResponse<PageResponse<BatchSectionResponse>>`; `BatchSectionService.java:69–107` performs a read-only tenant-scoped search, and normal empty results are valid. College read guard reports forbidden for non-operational tenant and does not declare a Section 409. Section write-only errors include `BATCH_CLOSED`, `SECTION_CODE_EXISTS`, `SECTION_CAPACITY_EXCEEDS_BATCH_INTAKE`, and version or operational conflicts. Batch 1 is active, belongs to College 1, and has two sections. No source trigger identifies the reported GET conflict. Check request method, status, errorCode, initiator and backend log correlation. Do not attribute it to Hall Ticket enforcement, the successful-response adapter or a write error without evidence.

### DBR-06-10 — Automatic section roll

**Owner:** Allocate rolls sequentially instead of manually. No runtime error supplied. **Source:** `StudentRegistrationPage.tsx:169–171, 363–375` sends optional roll, including during Draft and additional enrollment. V17 line 240 enforces unique `(section_id, section_roll_number)` across enrollment statuses. Nulls are allowed. Section IDs are already scoped to a batch/tenant. There is no academic-year reset. `StudentAdmissionAndEnrollmentService.validateCapacityAndRoll` validates range 1–Section capacity, roll uniqueness, and rejects final roll without section. Bulk helper and import service accept and validate explicit optional rolls. Terminal records retain their enrollment roll while seat capacity excludes terminal states. Transfer can clear or replace the roll on enrollment and current active semester, preserving earlier snapshots and recording provenance. Promotion carries existing placement into the next semester. Recommend one shared final-placement allocator with owner-approved policy. See Section 6 for approaches, concurrency and schema implications.

### DBR-06-11 — Private student document preview

**Owner:** View PDFs and images directly. Current Profile Documents offers Download and Remove. **Source:** `CollegeStudentController.java:118–159` requires College authorization and path Student ID; `StudentDocumentService.java:91–161` validates document ownership, active metadata and storage resource, and uses the common document validator for allowlisted format/size/signature. Download returns stored MIME, attachment disposition and `nosniff`. `DocumentPreviewReviewModal.tsx:213–302` demonstrates authenticated blob retrieval and object URL revocation. Use the existing private endpoint via authenticated Axios blob retrieval and render supported validated PNG/JPEG/PDF in an isolated viewer with an accessible download fallback. Keep path authorization and headers. Allowlist MIME, reject HTML/SVG and unexpected payloads, revoke stale URLs on close/switch/unmount, and avoid exposing raw storage paths or public URLs. A new API is only needed for a separately approved streaming/range or inline-header policy. Verify role and tenant denial, deleted document behavior, storage failure, CSP/viewer compatibility and unsupported types. No persistence or schema change needed.

### DBR-06-12 — Senior entry and elective validation

**Owner:** Clarify D03 for Meera Iyer in MSC-CS Semester 3 with CS303A-A and CS304B-B. **Source/DB:** Batch 1 pins Published v1 and contains those exact effective codes. No matching Meera profile exists and no senior-entry write was investigated live. `StudentAdmissionAndEnrollmentService` validates starting semester against duration and materializes only that semester via `StudentSubjectAllocationService`. The selection is checked against this semester's options, group counts, required credits and duplicates. A completely blank elective selection can remain pending; a nonempty incomplete selection must fail. Registration preview and completion are blocked by shared presentation errors, not by a demonstrated independent senior-entry defect. Follow Section 7 once the shared fix is approved and verified. Preserve history, immutable snapshots and normal progression.

### DBR-06-13 — Unified registration form

**Owner:** Organize registration as one form. **Source:** `StudentRegistrationPage.tsx:35–175, 238–568` has shared React state and one mode-aware submit handler, multiple visual Cards and action buttons of type button. It has no independent HTML forms and no Zod form schema for this page. Required checks span the handler, request DTO and backend service. The Allocation Preview is a contextual section and document upload is a separate Profile operation requiring a persisted Student ID. Keep one logical form, group personal/contact, guardian/address, placement and contextual subjects, make labels and errors accessible, and use one mode-aware submit convention. Decide keyboard submit behavior explicitly. Keep Documents as a subsequent profile step. No API or DB change. Test Draft permissiveness, Register without allocation, Register & Enroll, Complete Draft, additional enrollment and post-success navigation.

### DBR-06-14 — Drag-and-drop bulk upload

**Owner:** Add drag-and-drop. **Source:** `BulkStudentImportPage.tsx:40–75, 288–374` uses one file input for XLSX/CSV and one preview action. Browser accept guidance does not replace backend size, parser and format controls. Existing `DocumentUploadModal.tsx` is a file-picker example; no reusable dropzone was found. The importer enforces 5 MiB and 2,000 data rows, with XLSX protections in `StudentImportSpreadsheetHelper`. Reuse the file input and its accessible keyboard path behind an optional drop area. Show one file, replace/remove, same validation and useful feedback. Reset/rebind a preview when the candidate file or mapping changes so the visible job ID cannot be confused with the newly selected file; preserve historical jobs. Drop must never confirm, silently select another job, or bypass custom header mapping. No API or schema change. DV-06-05 scan and aggregate resource limits remain separate technical verification.

### DBR-06-15 — CSV mapping and normalization

**Owner:** `POST /api/v1/college/students/imports/preview` returns 400 `Missing required columns: Full Name *.` **Source:** Local `M67-Mixed.csv` deliberately uses `Candidate Name`. `StudentImportSpreadsheetHelper.java:68–75, 328–343, 430–471, 535–537` normalizes canonical key/label and supplied headers with trim, lowercasing and stripping all non-ASCII alphanumerics. `Full Name`, `Full Name *` and `fullName` all normalize alike. The asterisk signals required metadata. CSV explicitly strips a first-header UTF-8 BOM, and the shared normalizer strips BOM/punctuation in both XLSX and CSV. No general semantic alias dictionary exists. `BulkStudentImportPage` sets mapping in the UI, `studentService.ts:160–173` posts multipart `columnMapping` JSON, and `CollegeStudentImportController.java:69–76, 123–130` parses it. `{"fullName":"Candidate Name"}` is correct. Metadata failure in 02 can hide mapping controls. Both formats share the column resolver. Custom mapping takes precedence for the normalized header. Multiple keys can target the same normalized header with overwrite; two columns can resolve to one canonical field and later assignment can replace earlier values. Malformed mapping JSON silently falls back to empty. These are static diagnostics/ambiguity gaps, not the cause demonstrated by the initial unmapped error.

**DB:** CSV job 4 passed required-header resolution, but its file hash differs from the supplied mixed CSV. All staged rows use `12/12/2026` as Admission Date and have non-ISO Date of Birth. Eleven fail date parsing and four fail earlier ticket/mandatory-field checks. The local fixtures use ISO date strings. XLSX job 5 exactly matches the fixture and has seven valid rows; its invalid codes match the manifest, including `AMBIGUOUS_HALL_TICKET_CELL`. Treat the initial 400 as expected and keep canonical validation strict. Use exact local bytes to compare after the transport fix. To diagnose a disputed mapped 400, obtain actual header bytes and redacted multipart mapping. Consider fail-fast malformed/ambiguous mapping diagnostics with explicit compatibility acceptance, separately from file normalization.

### DBR-06-16 — Asynchronous message listener

**Owner:** `Uncaught (in promise) Error: A listener indicated an asynchronous response by returning true, but the message channel closed before a response was received.` **Source:** No matching browser messaging listener was found in inspected application code. Browser stack, source URL and extension state were unavailable. Classify as unresolved. Reproduce only read-only navigation in a fresh browser profile with extensions disabled, capture Console with Preserve Log, source URL, full stack and initiator, then compare the same navigation in the original profile. If a stack identifies application code or reproducibly precedes the network symptom in clean profile, investigate that boundary. An extension URL would support an external classification. Do not suppress global errors or infer an extension without evidence.

## 4. Shared API contract analysis

Paths below are relative to `/api/v1/college`. Source and the live OpenAPI schema agree on bare versus wrapped success bodies. The controller source supplies explicit 201/200 behavior where generated OpenAPI lists only a response schema at 200. `api.ts:110–118, 185–242` returns AxiosResponse unchanged on success. Hence `res.data` is the body and only envelope endpoints may read `res.data.data`. No global response-body advice supplying a Student envelope was found. The controller methods below are evidence from the three linked files.

| Endpoint and controller method | Success body and shape | Student adapter / query hook | Component outcome |
| --- | --- | --- | --- |
| POST `/students/registrations`, Registration.submitRegistration | 201 new, 200 draft completion, bare `StudentRegistrationResponse` | `submitRegistration:109–116`, `useSubmitStudentRegistration:141–148` | Undefined mutation result partially satisfies onSuccess, then Registration reads `student.id` and errors. |
| GET `/batches/{batchId}/semesters/{semesterNumber}/allocation-preview`, Registration.previewSemesterAllocation | Bare `SemesterAllocationPreviewResponse` | `previewSemesterAllocation:119–126`, `useSemesterAllocationPreview:122–128` | Undefined rejection in registration, promotion, or profile elective picker. |
| GET `/enrollments/{id}/semesters`, Registration.listEnrollmentSemesters | Bare list of `StudentSemesterEnrollmentResponse` | `listEnrollmentSemesters:129–135`, `useEnrollmentSemesters:131–137` | Undisplayed Semester Subjects / history predicted. |
| POST `/enrollments/{id}/semesters/{n}/subjects`, Registration.allocateSemesterElectives | Bare `StudentSemesterEnrollmentResponse` | `allocateSemesterElectives:138–147`, mutation at `useStudents.ts:152–167` | Adapter returns undefined even after successful write; inspect modal state and invalidation during regression. |
| GET `/students/imports/template-metadata`, Import.getTemplateMetadata | Bare `StudentImportTemplateMetadataResponse` | `getImportTemplateMetadata:150–154`, query :173–177 | Undefined query, reference data/mapping unavailable. |
| GET `/students/imports`, Import.listJobs | Bare list of `StudentImportJobResponse` | `listImportJobs:199–203`, query :181–185 | Undefined query, recent jobs unavailable. |
| GET `/students/imports/{jobId}`, Import.getJob | Bare `StudentImportJobResponse` | `getImportJob:206–210`, query :190–195; page also loads on click | Job details unavailable. |
| POST `/students/imports/preview`, Import.previewImport | 201 bare `StudentImportJobResponse` | `previewBulkImport:160–174`, mutation :199–212 | Job staged, page reads undefined `validRows`. Job list invalidated even when result is unusable. |
| POST `/students/imports/{jobId}/confirm` or `/resume`, Import.confirmImport/resumeImport | Bare `StudentImportJobResponse` | `confirmBulkImport:177–185`, `resumeBulkImport:188–196`, mutations :216–246 | Predicted false failure after execution. Jobs and student/batch prefixes refresh as implemented, but UI cannot consume summary. No current job execution observed. |
| GET `/lifecycle/summary` and `/lifecycle/records`, PromotionAndLifecycle.getLifecycleSummary/listLifecycleRecords | Bare `LifecycleSummaryResponse` / bare `PageResponse<LifecycleRecordItemResponse>` | `getLifecycleSummary:258–262`, `listLifecycleRecords:265–281`, queries :312–325 | Undefined summary and records; page requires counters and `content`/pagination. |
| POST `/enrollments/{id}/lifecycle` or `/section-transfer`, PromotionAndLifecycle.transitionLifecycle/transferSection | Bare `StudentEnrollmentSummaryResponse` | Adapter :284–303, mutations :329–359 | Same malformed result on successful transport; page paths that ignore payload may appear successful. Check invalidations and authoritative reload. |
| POST `/enrollments/{id}/promote`, PromotionAndLifecycle.promoteIndividual | Bare `PromoteSemesterResponse` | Adapter :216–224, mutation in `useStudents.ts:282–296` | Same contract mismatch, no dedicated browser action verified. |
| GET `/promotions/preview` and POST `/promotions/execute`, PromotionAndLifecycle previewBulkPromotion/executeBulkPromotion | Bare `BulkPromotionPreviewResponse` / bare `BulkPromotionExecuteResponse` | Adapter :227–255, query/mutation :267–306 | Preview query rejects undefined; execution counts can be unavailable after a successful write. |
| Wrapped comparator `/students`, `/students/{id}`, `/students/summary`, profile update/ticket and document metadata | `ApiResponse<T>` from CollegeStudentController | Student adapter :34–99 | Correct extraction. Preserve it. Document download and import template/report are binary contracts. |
| Wrapped comparator GET `/batches/{id}/sections` | `ApiResponse<PageResponse<BatchSectionResponse>>` | `batchSectionMentorService.ts` / batch section query | The reported HTTP 409 is an independent error path. |

Controller sources: [Registration](../../backend/src/main/java/com/acadlytic/modules/students/controller/CollegeStudentRegistrationController.java), [Import](../../backend/src/main/java/com/acadlytic/modules/students/controller/CollegeStudentImportController.java), [Promotion and Lifecycle](../../backend/src/main/java/com/acadlytic/modules/students/controller/CollegePromotionAndLifecycleController.java), [wrapped Student](../../backend/src/main/java/com/acadlytic/modules/students/controller/CollegeStudentController.java). Client sources: [Axios](../../frontend/src/services/api.ts#L185), [Student service](../../frontend/src/services/studentService.ts#L109), [hooks](../../frontend/src/hooks/useStudents.ts#L122).

**Recommendation:** Repair explicit raw DTO typing and extraction only for these frontend calls. Validate required contract shape where practical and surface a descriptive contract error for malformed 2xx. Retain legitimate empty arrays/pages and distinguish them from missing data. Standardizing backend envelopes would be a larger API contract migration requiring consumer coordination. Rewriting the shared interceptor would affect authentication, Super Admin, College and binary consumers. Neither is needed for the minimal correction. Preserve tenant-prefixed keys, session and CSRF semantics, actual 4xx/409 messages and binary behavior. Preserve existing invalidations, and verify each mutation refreshes the affected student, enrollment, import-job and strength views without representing a failed refresh as a failed persistence write.

## 5. Popup form behavior inventory

Scope covers applicable academic/college/platform forms and shared patterns. In the table, **inline/retain** means the form catches and displays validation/server errors and retains values during failure. Pending guards refer to the submit control and shared `Button` loading/disabled behavior. They do not make server writes idempotent, and base `Modal.tsx` does not automatically enforce busy-state closure. Inspect escape/backdrop/cancel semantics when standardizing. File names are relative to `frontend/src`.

| File and component | Mutation or callback | Success / closure | Failure and duplicates |
| --- | --- | --- | --- |
| `pages/academic/AcademicYearsPage.tsx` Create | `useCreateAcademicYear` / `handleCreateSubmit` | Page banner, reset, closes | Inline/retain; pending submit; suffix confirmation flows are separate. |
| Same, Academic Year Details | `useUpdateAcademicYear`, `useSetCurrentAcademicYear`, `useCloseAcademicYear` | Save/current/close show page banners; details intentionally stay for workflow | Inline/retain; pending guards and expected version; current close unavailable. |
| `pages/academic/BatchManagementPage.tsx` Create | `useCreateCourseBatch` | Page banner, closes | Inline/retain; pending submit. |
| Same, Batch Details | `useUpdateCourseBatch`, `useCloseCourseBatch` | Page banner, remains open; details expose pin, strength and Manage Sections | Inline/retain; pending submit/close, expected version. |
| `pages/academic/SectionManagementPage.tsx` Create | `useCreateBatchSection` | Page banner, closes | Inline/retain; pending submit. |
| Same, Section Details | `useUpdateBatchSection`, `useDeleteBatchSection` | Save stays open; deletion closes on success | Inline/retain; pending/version; mentor allocations share panel. |
| Same, mentor allocations | `useAllocateSectionMentor`, `useCloseSectionMentorAllocation` | Refresh range list, stays in Section details | Inline error; pending guards; server validates overlap/range. |
| `pages/academic/MentorsDirectoryPage.tsx` | `useCreateMentor`, `useUpdateMentor` | Page banner and close for both | Inline/retain; pending submit. |
| `components/academic/CourseFormModal.tsx` | `onSubmitCreate` / `onSubmitUpdate`, College academic hooks | Closes after successful awaited callback | Form validation/server errors and stale handling; busy submit; adopted identity restrictions. |
| `components/academic/CurriculumFormModal.tsx` | Draft metadata `onSubmitCreate` / `onSubmitUpdate` | Closes after success, parent refresh or navigation | Inline/retain and expected versions; pending/stale guard. |
| `components/academic/SubjectCatalogFormModal.tsx` | Local Subject create/update callbacks | Closes on success | Inline/retain with pending/version handling. |
| `components/academic/SemesterFormModal.tsx`, `ElectiveGroupFormModal.tsx` | `onSubmitCreate` / `onSubmitUpdate` with builder versions | Closes after resolution | Inline error normally; explicit stale-conflict close/refresh branches. Pending/stale guard. |
| `components/academic/CurriculumSubjectAssignmentModal.tsx` | Assignment callback from Curriculum Builder | Successful assignment updates builder and closes appropriate dialog | Field/server errors and builder version handling; preserve stale-refresh semantics. |
| `components/central-academic/UniversityFormModal.tsx` | `onSubmit` create/update university | Awaits then closes | Local validation/server error; populated form retained, pending submit. |
| `components/central-academic/CentralCourseFormModal.tsx` | `onSubmit` create/update course | Awaits then closes | Inline/retain, pending submit; scope/ownership guards. |
| `components/central-academic/CentralCurriculumFormModal.tsx` | `onSubmit` create/update curriculum | Awaits then closes | Inline/retain; pending, lifecycle guard. |
| `components/central-academic/CentralSubjectFormModal.tsx` | `onSubmit` create/update subject | Awaits then closes | Inline/retain and pending. |
| `components/central-academic/CollegeUniversityReconciliationCard.tsx` | `useReconcileCollegeUniversity` | Consent confirmation plus refreshed affiliation | Form/confirmation errors and pending guard; preserve audit reason. |
| `components/colleges/CollegeProfileEditModal.tsx` | Profile mutation, `mutateAsync` | Callback and close on success | Server error; values retained, pending submit. |
| `components/colleges/AssignCollegeAdminModal.tsx` | Assign mutation, `mutateAsync` | Callback and close | Server error; values retained, pending. Identity/permissions are sensitive. |
| `components/onboarding/EditProfileModal.tsx`, `DocumentUploadModal.tsx` | Form callbacks and upload mutation | Successful save/upload drives parent onboarding feedback and modal behavior | Keep per-file errors and retry behavior; inspect existing pending controls when touching these flows. |
| `pages/students/StudentProfilePage.tsx` | `useUpdateStudentProfile`, `useCorrectHallTicket` | Closes successful edit/correction and updates profile feedback | Inline/retain, pending; correction requires reason and version. Document upload and Semester Subjects are contextual actions. |
| `pages/students/StudentLifecyclePage.tsx` | Transition and Section transfer mutations | Close on success and keep filters for refresh | Inline/retain, pending; allowed transitions and reason remain authoritative. |
| `AcademicConfirmModal`, `CentralConfirmModal`, adoption/clone/publication review, approval and lifecycle confirmations | Intent-specific confirmed actions | Preserve deliberate modal steps and version capture | Pending/confirmation controls are workflow-specific; no global blanket close-on-write. |

Use existing Alert/page feedback and mutation infrastructure. For simple forms, await actual success, show one visible confirmation, close and return focus; retain input on server failure and prevent double submits. For detail containers with other actions, move success feedback where it is visible while open, or use an explicit save-and-close policy if approved. If a branded popup is still required, decide its UX and dependency explicitly. Preserve notification/audit ownership for Super Admin and College forms, and avoid retrofitting every modal through a shared side effect.

## 6. Academic Year and automatic roll business decisions

### Academic Year

- Current validation allows same-day and sub-year periods, overlapping years, and repeated display names. V17 constrains chronological order and unique current state. Code is unique within college and locks after dependency use. ID 1 has 317 elapsed days and is current. Existing records and dates must remain readable.
- Agree whether the UI represents inclusive dates. For an anniversary-based minimum with an inclusive end, a start of 2026-07-01 could end 2027-06-30, while an anniversary-as-end rule would require 2027-07-01. Neither means a hard-coded 365 days. Decide February 29 behavior explicitly, including whether the normalized anniversary is February 28 or March 1 and how an inclusive end derives from it.
- Apply new minimum rules prospectively to create and deliberate date edits. Consider allowing name-only changes on grandfathered short periods without forcing a date rewrite. Confirm whether referenced years can have dates altered at all and whether overlap policy stays unchanged. Keep legacy current/year and historic placements valid. A database-wide check would need compatibility assessment and migration approval. The picker-only fix needs none.
- Rebase acceptance data after owner approval. `2028` is now Closed. `M67-OLD` is used by Batch 1. An existing year code is not inferred from display name or start date.

### Automatic Section Roll Number

| Approach | Behavior | Trade-off |
| --- | --- | --- |
| Lowest unowned positive roll within Section capacity | Select smallest available value under existing tenant/placement transaction. Keep explicit values per approved policy and skip any roll still owned by a persisted enrollment. | Handles gaps and bounds, works with current unique key, and needs no migration if scope and history rules stay as-is. A seat may be free while every in-range roll remains reserved. |
| Maximum assigned plus one | Assign the next value above persisted maximum. | Simple order, creates holes and can exceed capacity before the section fills; terminal ownership blocks reuse. |
| Dedicated per-section counter or academic-year ledger | Store and lock explicit sequence state, optionally keyed by academic year. | Gives monotonic issuance but requires migrations and introduces reset, transfer, historic identity and uniqueness complications. Existing DB key does not permit same roll on one section across years. |

Prefer the lowest unowned positive roll, after approval, allocated at **final placement** only. A sectionless enrollment retains null. Keep Draft values provisional, retain current terminal roll ownership, and preserve valid explicit bulk rolls if approved. Use the existing canonical College-first write lock and relevant Batch/Section locks in shared allocation/admission, shared with transfer and bulk execution. Verify all competing write paths use the same protocol. Keep the unique key as last-line protection, and fail cleanly when no usable roll remains. For preview use projected occupancy and simulated assignments only. Execution must revalidate under lock with existing per-row job idempotency.

Owner decisions before work:

1. Lowest-hole reuse versus monotonic numbers, whether terminal roll ownership ever releases, and what to do if free seat and free roll availability differ. A default retaining terminal rolls best preserves current semantics.
2. Automatic assignment on both final registration actions and draft completion, treatment of existing null rolls, and whether an optional section should remain unassigned by default.
3. Explicit bulk values accepted, ignored or rejected. Define blank bulk roll behavior and preview versus execution under contention.
4. Whether mentor coverage is advisory or mandatory. Existing range assignment does not automatically allocate student rolls or guarantee coverage. Capacity is the upper bound. Mandatory coverage would need a separate policy and handling for uncovered intervals.
5. Section transfer defaults, whether to offer an override, and keeping historical term snapshots. No year reset or promotion renumbering under the current key. An approved reset or terminal reuse policy needs a different uniqueness/history design and might require a migration.

## 7. Senior Entry with Electives — D03

Senior entry begins a new college course enrollment at a later semester in the batch's published curriculum. It does not enroll the student in earlier semesters. Verified local Course MSC-CS ID 2, Batch `MSC26-M67` ID 1, active admission year `M67-OLD` ID 3 and Published local Curriculum v1 ID 2. Section A has 20 seats and two occupied rolls, 1 and 2. The current DB has no Meera Iyer profile. Check before any approved retest in case the working state changes.

After the shared fix and owner approval, use College Owner > Student Directory > Register Student at `/college/students/register`. Fill the existing D03 synthetic identity with the following current-state placement. This is a future manual reproduction, not an instruction to execute during investigation.

| Field | Input |
| --- | --- |
| Full Name | Meera Iyer |
| DOB / Gender | 2003-11-09 / Female |
| University Registration No. | OU-M67-C |
| Email / Mobile | m67.meera.iyer@example.com / 2025550103 |
| Guardian Name / Mobile | Iyer Test Guardian / 2025550123 |
| Residential Address | 13 Test Lane, Example Nagar, Hyderabad |
| Course / Batch / pinned year | MSC-CS / MSC26-M67 / M67-OLD as derived from Batch |
| Section / Section Roll Number | A / 3, currently free |
| Hall Ticket / Admission Date | 0026MSC003S / 2026-12-12 |
| Starting Semester | 3 |
| CS303 elective | CS303A-A Cryptography and Network Security, 4 credits |
| CS304 elective | CS304B-B Blockchain and Smart Contracts, 2 credits |

1. Select Semester 3 and check the preview shows seven mandatory allocations plus both elective groups. CS303 and CS304 each require exactly one option and their stated credits.
2. In an approved retest, optionally select both CS303A-A and CS303B-B along with CS304B-B and attempt Register & Enroll only if the UI permits. Expect `ELECTIVE_GROUP_COUNT_INVALID` or equivalent prevention with no partial Student or enrollment. Keep just one CS303 and one CS304 option before submitting the valid attempt once.
3. Register & Enroll. Check navigation to the new profile, generated permanent Student ID, one ACTIVE enrollment and one ACTIVE Semester 3 record pinned to local v1 with seven mandatory plus two elective snapshots. Allocation rows for Semesters 1 and 2 must be absent.
4. In Academic Placement > Semester Subjects, verify both elective codes and the actual year. A later promotion, if authorized, starts from the actual current Semester 3 and advances to 4 against the same pin and an eligible active target year, preserving the Semester 3 record. Do not select closed `2028` or fabricate preceding academic history.

The original fixture ticket `0026MSC003` is already assigned within the college. A read-only lookup verified that the replacement `0026MSC003S` and Section A roll 3 were unassigned at inspection. Recheck both before the approved retest and preserve the existing ticket owner.

## 8. Proposed implementation groups and verification

| Order and findings | Scope and proposal | Owner decisions / dependency | Acceptance and essential focused regression | Risk and data/API impact |
| --- | --- | --- | --- | --- |
| 1. 02, 03, 07, 08; unlock 12 and remove false-failure contributor to 09 | Student frontend service, hooks and affected components. Explicitly consume existing bare DTOs and preserve envelopes/binary on other calls. Handle navigation/success once. Clear stale elective choices when batch/semester scope changes. | Implementation approval, then reconcile existing records. No rule change. | Contract-level tests for all listed raw/wrapped/binary endpoints, genuine 4xx and missing 2xx body; one focused integration path for each of Draft/finalization/enroll, preview-confirm, lifecycle page and promotion including empty pages, filters and stale cache. Confirm no duplicate write, ticket reuse, cross-tenant data or skill-driven infrastructure changes. | Highest immediate risk due to write misreporting. Frontend only for core adapter. No API/schema migration. Preserve session/CSRF, batch pin/capacity, enrollment history and DV-06-04–09. |
| 2. 01 picker, 05 and 06 | Add native date bounds with server chronology preserved. Make feedback visible for create/update. Implement explicit nested route selection and breadcrumbs. | Agree Update panel behavior and whether a separate notification presentation is required. Reproduce any reported create closure mismatch. | Create success closes, one banner/alert, inline rejection retains values, rapid double submission blocked. Batch/Section details work and route matching yields one Student child in direct/history navigation. Exercise shared Super Admin and College navigation and modal patterns. | Frontend only. Shared Sidebar has medium regression exposure. Min-duration rule excluded from this group. |
| 3. 11, 13, 14 and optional 15 diagnostics | Private document preview, accessible registration layout and accessible file select/drop. Optionally reject malformed/ambiguous mapping with clear message. | Approve UX, browser PDF fallback and explicit mapping compatibility. Group 1 first. | Verify allowed/blocked documents, tenant, cleanup; all registration modes and keyboard behavior; XLSX, CSV, replace/remove, custom header, ISO dates, numeric tickets and explicit confirm. Never expose public files or create records at preview. | UI-first. Existing authenticated binary endpoint reusable; mapping diagnostics are a separately scoped backend validation change. No schema or import atomicity changes. |
| 4. 01 minimum duration and 10 roll policy | Independent rule amendments after decisions. Service validation and UI limits, shared lock-protected roll allocation when applicable. | Approve anniversary/leap/inclusive rules and legacy edit policy; approve all roll decisions in Section 6. | Chronology, leap date, legacy fixture and current/close lifecycle. Concurrent single/bulk admission and transfer, section capacity, optional section, terminal ownership, roll uniqueness, stable promotion/history and mentor boundaries. | High compatibility and data-integrity exposure. No migration for the proposed compatible defaults. Reassess if DB constraint, reset or ledger is approved. |
| Evidence-gated 09 GET and 16 | Diagnose with redacted request/stack evidence. | Depends on matching reproduction. | Acceptance defined after cause identified. Preserve existing read guard, 409 semantics and browser error visibility. | Unknown until evidence. No speculative changes. |

Regression scope must protect approved Modules 6.1–6.6 and tenant data ownership. Keep the academic catalog and OU adoption outside corrections unless new evidence shows a dependency. Reuse existing authority and confirmation mechanisms. DV-06-01–04 and 06–09 stay mapped to manual acceptance, DV-06-05 remains dependency/resource-limit work, DV-06-10 stays separate IDE formatting evidence, and ACE-REF-01 stays a deferred catalog importer display issue. DBR-06-04 remains closed.

## 9. Unresolved findings and evidence requirements

- **DBR-06-09 Section GET** — From the existing owner session, navigate to Register Student and select MSC-CS and the existing batch. If the failure recurs, collect only the GET method, path/query, status, redacted response JSON `errorCode` and message, timestamp, request/correlation ID and DevTools initiator. Correlate the same time with backend request/exception logs. Omit cookies, tokens, credentials, student payloads and personal details. Do not submit the form.
- **DBR-06-16 listener** — Compare clean browser profile and original profile using the read-only procedure above. Record first console stack frame, script URL/initiator, navigation step and whether any request actually fails.
- **DBR-06-01/05 create modal discrepancy** — If the passive evidence from the first successful create is available, provide the action, timestamp, status, response shape without record fields and before/after UI. Use existing evidence first. Do not create more records for investigation.
- **DBR-06-08/09 ordering** — A sanitized Network timeline showing the first successful request, failed UI read and later 409 would tie commit and retry to the exact browser events. Persisted state and matching exception already support the response-mismatch and expected duplicate conclusions.
- **DBR-06-15 mapping** — For a claimed 400 after mapping, capture the exact header and multipart mapping, file hash, data date format and 400 error body. The different staged CSV hash and non-ISO dates already explain the existing 0/15 job, but do not establish which spreadsheet program altered the file.
- **Previously approved documentation** — Individual original BD decision entries and the original DBR-06-02/03 defect artifacts were not independently located. The approved consolidated plan, implementation reports and owner excerpts are the reference evidence. Resolve any conflicting rule interpretations with the owner before implementation.

## 10. Final investigation verdict

**INVESTIGATION PARTIAL — ADDITIONAL EVIDENCE REQUIRED.** All 16 references are assessed. The Student response mismatch is confirmed by the inspected source, Vite-served module and live OpenAPI. Persisted records prove successful registration, Draft creation/completion, Batch and Section operations, and staging previews. The unexplained Section GET 409 and asynchronous message listener still require owner evidence. The Academic Year minimum and automatic roll behavior require owner business decisions. Client response handling is ready to implement as the first group **after explicit approval**. No proposed correction was applied.
