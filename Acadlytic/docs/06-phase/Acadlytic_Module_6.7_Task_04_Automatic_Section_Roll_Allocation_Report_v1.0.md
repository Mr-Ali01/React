# Acadlytic Module 6.7 — Task 04 Automatic Section Roll Allocation

12 December 2026 · Approved checkpoint `aafd274`

**TASK 04 IMPLEMENTATION COMPLETE — PENDING TECHNICAL REVIEW; MANUAL ACCEPTANCE DEFERRED**

## Implementation and business decisions

DBR-06-10 concerned the prior manual roll workflow. The Student registration and lifecycle transfer forms now explain automatic allocation. Student Profile continues to display the persisted roll. Bulk templates retain the optional explicit roll column.

| Decision | Implemented behavior |
| --- | --- |
| BD-06-20A | Select the lowest unused positive number up to the destination Section capacity. Occupancy is tenant- and Section-scoped. |
| BD-06-20B | All persisted owners count, including terminal enrollments. Operational strength still excludes terminal enrollments. |
| BD-06-20C | Final registration and additional enrollments allocate automatically. Optional sectionless enrollment and newly saved Drafts have null rolls. |
| BD-06-20D | Bulk preview projects explicit rows first and automatic rows afterward. Execution uses the same priority and revalidates each row; worksheet response order is retained. |
| BD-06-20E | A different Section gets a newly allocated roll. Removing an optional Section clears the roll. A same-Section request returns the existing no-change error. |
| BD-06-20F | Promotion and lifecycle status changes preserve ownership. Section transfer updates the active semester placement only. Earlier snapshots remain historical. |
| BD-06-20G | Mentor allocation is advisory. Capacity reduction still respects mentor range limits and also checks the highest roll owned by any enrollment. |
| BD-06-20H | Available seats with no usable roll return `SECTION_ROLL_NUMBER_EXHAUSTED`. Operationally full Sections retain the capacity error. |

## Transactions, compatibility and failure behavior

- `SectionRollAllocator` shares the bounded calculation and enrollment flush across final registration, trusted bulk execution, and transfers. The existing V17 unique MySQL index `uq_se_section_roll (section_id, section_roll_number)` remains the database backstop. A conflict on that constraint maps to `SECTION_ROLL_NUMBER_TAKEN`.
- The write paths acquire the tenant College lock, then Course, Curriculum, Academic Year, Batch, and Section locks, followed by Student, enrollment and applicable semester locks. Transfer locks source and destination Sections in ascending ID order. An import row takes the College lock before its import-row execution fence and enters the same admission order in its existing per-row transaction. The import job's claim and finalization run separately.
- A legacy Draft owns its stored roll until an authorized save or finalization. Saving that Draft clears the reservation. Finalizing excludes its own old roll from occupancy and allocates the current lowest eligible number. Failed writes roll back placement, Student ID, and semester effects together. Existing records require no migration or backfill.
- The ordinary registration and transfer request field names remain available for legacy clients. Omitted or null values request automatic placement. Non-null input is rejected. Bulk execution uses a dedicated server-only admission path. Response DTOs and download contracts remain compatible; the enrollment response contains its actual roll, and import rows keep the existing link to the created enrollment.
- Preview can persist import staging metadata. It writes no operational records or roll reservations. Invalid preview rows consume no projected roll. Explicit conflicts, out-of-range rolls and explicit rolls without a Section are row errors. An intervening write can change an automatic allocation or invalidate an explicit value. Successful rows remain protected by the existing execution fence and resume rules. Existing staged jobs remain evidence of the original preview; re-upload when a fresh validation is needed.

## Changed files

- Backend services: `SectionRollAllocator.java`, `StudentAdmissionAndEnrollmentService.java`, `StudentLifecycleService.java`, `StudentImportService.java`, `StudentImportRowExecutor.java`, `StudentImportSpreadsheetHelper.java`, `BatchSectionService.java`.
- Backend repositories: `BatchSectionRepository.java`, `StudentEnrollmentRepository.java`.
- Backend tests: `BulkStudentImportIntegrationTest.java`, `EnrollmentAndSubjectAllocationIntegrationTest.java`, `PromotionAndLifecycleIntegrationTest.java`.
- Frontend pages: `StudentRegistrationPage.tsx`, `StudentLifecyclePage.tsx`, `BulkStudentImportPage.tsx`.
- Frontend tests: `student-registration-allocation.test.tsx`, `promotion-lifecycle.test.tsx`, `bulk-student-import.test.tsx`.
- Manual acceptance: guide, dataset and bulk validation manifest. The existing CSV and XLSX fixture bytes are retained.

## Technical verification

| Check | Result |
| --- | --- |
| Focused isolated MySQL 8.0.36 / Flyway V17 Testcontainers run | **26/26 passed**. Academic Year 12, Batch/Section/Mentor 3, Bulk Import 6, Enrollment and Subject Allocation 3, Promotion and Lifecycle 2. |
| Focused frontend Vitest | **52/52 passed**. Student API contracts 31, registration and subjects 11, directory/profile 4, import 3, lifecycle and promotion 3. |
| TypeScript | Passed. |
| Vite production build | Passed with the existing large-chunk advisory. |
| Git whitespace check | Passed. |

The concurrent test uses two authenticated workers, a synchronized start, separate service transactions and bounded waits. Two registrations into the same Section persisted rolls 1 and 2. A registration competing with a confirmed import then persisted rolls 3 and 4 across the two requests. With only roll 5 available, registration and transfer produced one successful placement and one capacity conflict, with the expected Student count and unique rolls 1–5. A separate import staged an explicit roll, then lost it to an intervening registration. Confirmation recorded `SECTION_ROLL_NUMBER_TAKEN` for that row and successfully allocated the following automatic row. The mixed import test also confirmed terminal roll ownership, independent seat release and rejection of a capacity reduction below the owned roll.

## Persistent data and owner acceptance

Read-only snapshots for `AVCAS-TEST-001` matched before and after verification. Batch `MSC26-M67` has capacity 60 and uses Published Curriculum 2 and Academic Year `M67-OLD`. Both Sections have capacity 20. Three Students have three enrollments: A rolls 1 and 2 are ACTIVE with their original Semester 1 rows, and B roll 3 is ADMITTED. There are no Draft enrollments. Jobs 4 and 5 are PREVIEWED, with 0 valid / 15 invalid and 7 valid / 8 invalid respectively, and zero successful rows.

At that observed ownership, A would next allocate 3 and B would next allocate 1. The result depends on the transaction-time placement state. The manual guide overlay covers registration, Drafts, Senior Entry, additional enrollment, import, transfer, promotion, terminal ownership and capacity. Owner acceptance remains deferred to the consolidated round. Existing evidence and tracker statuses are retained.

DBR-06-09 Section GET 409 and DBR-06-16 asynchronous listener remain open. DBR-06-12 still needs its owner workflow retest. ACE-REF-01, DV-06-10 and proposed DV-06-11 retain their existing deferred treatment.

Browser acceptance and load-scale contention remain unverified. The race test uses the existing isolated MySQL version and does not exercise the persistent runtime. The legacy Draft reservation path is implemented, while the focused Draft scenario starts from a newly saved Draft.
