# Module 6.7 — Consolidated Manual Acceptance Guide v2.0

Use this sequence for the consolidated round after owner review and verification that both applications are running against the approved College database. It supersedes v1.0 for execution. The original artifacts remain historical evidence. Start with A01. Use the active College Owner account for AVCAS-TEST-001. Reserve Super Admin for the explicitly marked H01 observation.

Use the accompanying dataset and tracker. Recheck synthetic codes and Hall Tickets before any write. Read-only cases may proceed independently once the runtime is available. Run staging and write cases only during the authorized acceptance round. Stop a dependent case if its prerequisite fails. Record PASS, FAIL or BLOCKED with the observed job/profile IDs, date, screenshots or redacted response details. Keep all unexecuted cases NOT_RUN. Never execute historical jobs 4 or 5.

Before beginning A01, verify the approved backend and frontend are each bound only to loopback and that live API verification has cleared the readiness blockers. Use trusted local inputs. A health response alone does not identify the running backend or authorize writes.

Student ID contract BD-06-32 applies to D01, D02, D04 and F01. When a prefix collides, the existing generator adds `-C<courseId>Y<academicYearId>` and a numeric tie-break if required. Confirm that Draft finalization assigns the ID and that additional enrollment and Hall Ticket correction retain it. Hall Ticket stays a separate user-supplied value.

If a historical import row reports missing Course or Batch information, recover by uploading the original file and explicitly creating a fresh preview. Keep the historical job as evidence. Jobs 4 and 5 are for inspection only. This guidance can be reviewed without creating an unusable historical row in the persistent database.

## A01 — Affiliation and pinned curriculum

**Preconditions and impact** Read-only · start here.

**Action** Academic → Courses → MSC-CS → Curriculum v1 (`/college/academic/courses/2/curricula/2`). Verify College Profile shows Osmania University. Inspect Semester 3 and the Batch pin in Batches.

**Expected UI and persisted outcome** Published local v1, seven Semester 3 mandatory assignments and two groups. Batch `MSC26-M67` remains pinned to ID 2. Published content cannot be changed through normal editing; avoid publication or adoption replay.

**Result** NOT_RUN · Evidence and observations ____________________

## B01 — Anniversary, leap day and overlap

**Preconditions and impact** Write · A01.

**Action** Academic → Academic Years (`/college/academic/academic-years`) → Create. Use Y1 and Y2. First try each invalid end, then the exact valid end. Leave Current off.

**Expected UI and persisted outcome** Each short interval is rejected with values retained. Each exact anniversary saves after one success acknowledgement, then closes the form. Y1 is allowed to overlap existing years. Reload and verify dates and current designation.

**Result** NOT_RUN · Evidence and observations ____________________

## B02 — Legacy and lifecycle

**Preconditions and impact** Write · B01.

**Action** View `2026-2027`. Try changing only the name to its current name plus ` (CTV review)` and reload. Attempt its existing End Date minus one day, cancel after rejection or when the saved record enforces a date lock, then restore the original name. Inspect Closed `2028`.

**Expected UI and persisted outcome** An otherwise editable legacy year accepts a name-only save without date changes. A modified short date range and edits to a Closed year are rejected. For current-year switching, make Y1 current, then set `2026-2027` current again before C01. Only one Current badge at a time. Close the unused Y2 and verify its Closed badge and exclusion from active-year selectors.

**Result** NOT_RUN · Evidence and observations ____________________

## C01 — Batch and curriculum pin

**Preconditions and impact** Write · B02.

**Action** Academic → Batches → Create (`/college/academic/batches`). Create B2 with the dataset values. Inspect the existing MSC26-M67 before and after. Try the same B2 code again.

**Expected UI and persisted outcome** B2 appears once with the selected Published curriculum and admission year. Duplicate code fails. Baseline Batch 1 retains its pin and capacity.

**Result** NOT_RUN · Evidence and observations ____________________

## C02 — Sections, mentor and capacity

**Preconditions and impact** Write · C01.

**Action** Academic → Sections and Mentors. In B2 create T with capacity 1. Create mentor M1 and assign range 1–1. Try a range ending at 2 and cancel the rejection. View existing A/B allocations.

**Expected UI and persisted outcome** T and M1 appear once. Invalid mentor range writes nothing. A/B retain their assignments. Mentor assignment remains advisory.

**Result** NOT_RUN · Evidence and observations ____________________

## D01 — Unified registration and active enrollment

**Preconditions and impact** Write · C02.

**Action** Students → Register Student (`/college/students/register`). Enter S1, then select Semester 1 and Section A. Press Enter within a text field. Clear Hall Ticket and explicitly try Register & Enroll; restore it, then submit once.

**Expected UI and persisted outcome** One form. Enter does not submit. Missing Hall Ticket writes nothing. Success waits for acknowledgement and opens the new persisted Profile. S1 is ACTIVE with Semester 1 assignments, a generated immutable ID and the lowest free A roll, currently expected 3 if unchanged.

**Result** NOT_RUN · Evidence and observations ____________________

## D02 — Save Draft and Complete Draft

**Preconditions and impact** Write · D01.

**Action** Use S2 with only name, Course, Batch, Section and starting Semester initially. Save Draft, then reopen via the Draft action on its Profile. Enter all S2 values, choose Register Student, and acknowledge.

**Expected UI and persisted outcome** Draft opens its Profile and owns no roll. Completing keeps both record identities, assigns a final Student ID and the next B roll (baseline expectation 1), and leaves ADMITTED with no operational Semester placement.

**Result** NOT_RUN · Evidence and observations ____________________

## D03 — Senior Entry

**Preconditions and impact** Write · D02.

**Action** Use S3. In Semester 3 choose only CS303A-A and try Register & Enroll; also try two CS303 choices plus CS304B-B. Correct to CS303A-A and CS304B-B. Submit and inspect Academic Placement → Semester Subjects.

**Expected UI and persisted outcome** Invalid elective counts commit nothing. Success yields one ACTIVE Semester 3 record, seven mandatory and two elective snapshots. Earlier semesters are absent. The optional unsectioned placement has no roll. A blank elective set would stay pending, as verified in isolation.

**Result** NOT_RUN · Evidence and observations ____________________

## D04 — Additional enrollment and scope

**Preconditions and impact** Write · D03.

**Action** From S1 Academic Placement select Add Course Enrollment. Use S1-B2 dataset in T. Try selecting the original Batch with a fresh ticket as a negative before restoring B2. Verify the breadcrumb changes with the new enrollment mode.

**Expected UI and persisted outcome** Original-Batch duplicate is rejected; S1 keeps its one Student identity and gains a distinct B2 enrollment with roll 1 in T. Original Batch placement and subjects remain intact.

**Result** NOT_RUN · Evidence and observations ____________________

## E01 — Files, templates and mappings

**Preconditions and impact** Staging writes · D04.

**Action** Students → Bulk Import. Download both templates. Browse, drop, remove and reselect the original files. Test two files, empty CSV, unsupported `.txt`, and CSV over 5 MiB. Preview M67-Mixed.csv with mapping cleared, then map Full Name to Candidate Name. Try duplicate normalized source and a nonexistent source. Use a disposable copy for an invalid date.

**Expected UI and persisted outcome** Invalid selections and mappings show actionable errors. Drop never starts a request. A valid mapping stages results, preserves leading zeros, and shows row-specific date feedback for invalid values. Check the counts using the reconciliation in the dataset.

**Result** NOT_RUN · Evidence and observations ____________________

## E02 — Candidate invalidation and history

**Preconditions and impact** Staging writes · E01.

**Action** After a successful preview, edit the mapping and replace or remove the file. Repeat replacement while preview is pending. Inspect Jobs 4 and 5 via Import History. Clear mapping and preview the original XLSX as a new candidate.

**Expected UI and persisted outcome** Old candidate details and Import action disappear immediately. Late results stay out of current candidate view. Jobs 4/5 show historical recorded counts and are evidence only. The fresh job shows its own ID and totals.

**Result** NOT_RUN · Evidence and observations ____________________

## E03 — Confirm, report and replay

**Preconditions and impact** Write · E02.

**Action** Use the fresh XLSX or owner-approved mixed copy described in the dataset. Review exact valid rows and confirm once using Register & Enroll. Export both report formats. Inspect the finalized job, then re-preview the same bytes.

**Expected UI and persisted outcome** Rows reconcile with the report; explicit rolls remain exact and any blank sectioned roll uses the lowest available value. Sectionless roll stays empty. No second execution action on a finalized job. Re-preview flags owned tickets. Resume only an existing isolated interrupted test job; avoid deliberately interrupting this runtime.

**Result** NOT_RUN · Evidence and observations ____________________

## F01 — Directory, Profile and Hall Ticket

**Preconditions and impact** Write · D04.

**Action** Students → Student Directory. Filter by Batch and search S1 by name, Student ID and Hall Ticket. Open Profile → Academic Placement. Try duplicate ticket `0026MSC002` on S1 main enrollment, then correct to unused `CTV6711C` with reason `CTV clerical retest`.

**Expected UI and persisted outcome** Directory resolves the correct Profile, one immutable Student ID and both enrollments. Collision leaves the record untouched. Corrected Hall Ticket is searchable, audited and independent of Student ID and the other enrollment.

**Result** NOT_RUN · Evidence and observations ____________________

## F02 — Documents

**Preconditions and impact** Write · F01.

**Action** S1 Profile → Documents. Upload fixture `M67-registration-note.pdf` as OTHER and a synthetic JPEG/PNG as OTHER. Open View Document, check Download, then remove only those two uploads. Try an unsupported file using a disposable copy.

**Expected UI and persisted outcome** One save notification per upload. Modal opens supported content, displays page controls for PDF, and shows authorized Download fallback if rendering is unavailable. Reopen each preview, close during loading, and verify older content does not replace it. Removed uploads disappear after refresh.

**Result** NOT_RUN · Evidence and observations ____________________

## G01 — Promotion and placement history

**Preconditions and impact** Write · F01.

**Action** Students → Semester Promotion. Preview and promote only S1 main enrollment from Semester 1 to 2 in `M67-OLD` if eligible. Review Academic Placement → Semester Subjects.

**Expected UI and persisted outcome** One new Semester 2 placement, prior Semester 1 snapshot preserved, and the roll remains unchanged. Repeat preview should no longer list S1 as a Semester 1 candidate.

**Result** NOT_RUN · Evidence and observations ____________________

## G02 — Transfer, activation and terminal ownership

**Preconditions and impact** Write · G01.

**Action** Students → Lifecycle Management. Move S1 main enrollment from A to B, leaving roll to the server. Try reselecting B. Activate S2 with reason `CTV enrollment activation`. Discontinue S1-B2 enrollment in T with reason `CTV terminal ownership`, then attempt a new sectioned B2 registration into T using S4.

**Expected UI and persisted outcome** B receives its lowest free roll; earlier placement history stays intact. Same-section request does not renumber. Activation allocates S2's first Semester. T has a free seat after discontinuation, but its only roll is still owned, so S4 fails with roll exhaustion and no partial registration.

For the completion branch, use the separate S3 Senior Entry enrollment. While it is in Semester 3, verify Completion is unavailable or rejected. Promote it to Semester 4 in `M67-OLD` with CS403A-A, then mark it Completed using reason `CTV final-semester completion`. Expect a completed Semester 4 placement, preserved Semester 3 history, no earlier fabricated semesters, capacity release and terminal restrictions on subsequent actions.

**Result** NOT_RUN · Evidence and observations ____________________

## H01 — Navigation, feedback and keyboard

**Preconditions and impact** Read-only review · D02/F02.

**Action** Compare Directory, Profile, Register Student, Complete Draft, Additional Enrollment, Import, Semester Promotion and Lifecycle routes. Check refresh and Back. Compare success and field retention observed in B01/C01/D01/F02. For an authorized Super Admin, inspect a University or Central Course dialog without submitting.

**Expected UI and persisted outcome** Each route has one active child and an accurate breadcrumb. Success acknowledges once before modal close or Profile navigation. Errors retain fields and locks block duplicate actions. Contextual confirmations keep their separate workflows.

**Result** NOT_RUN · Evidence and observations ____________________

## I01 — Section GET 409 evidence

**Preconditions and impact** Read-only · A01.

**Action** In the normal owner browser open Network with Preserve log. Open Register Student, select MSC-CS and MSC26-M67, open Section. Repeat via Academic → Sections. If a GET fails, capture its method, path, query, status, application code, redacted body, time and request ID, then match backend logs.

**Expected UI and persisted outcome** Record a normal 200 or mark unresolved if the original GET 409 cannot be reproduced. The separate known Hall Ticket POST conflict is expected. Never submit a registration for this evidence.

**Result** NOT_RUN · Evidence and observations ____________________

## I02 — Async listener evidence

**Preconditions and impact** Read-only · I01.

**Action** Repeat the same navigation and E02 read-only history inspection in the normal profile and Guest/extensions-disabled profile. Capture exact console text, stack, script origin and correlated Network entries, with sensitive data redacted.

**Expected UI and persisted outcome** Record what each profile shows. Keep DBR-06-16 unresolved until the stack or correlated evidence identifies the source. Keep both captures even if only one profile shows it.

**Result** NOT_RUN · Evidence and observations ____________________
