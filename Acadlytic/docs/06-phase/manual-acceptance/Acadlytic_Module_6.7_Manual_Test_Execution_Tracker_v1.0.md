# Acadlytic Module 6.7 — Manual Test Execution Tracker v1.0

Owner: ____________________  
Date and runtime: ____________________  
States: `NOT_RUN`, `PASS`, `FAIL`, `BLOCKED`. Record case evidence and any incomplete subchecks. Link failures to the [bug register](Acadlytic_Module_6.7_Manual_Acceptance_Bug_Register_v1.0.md).

| Test Case ID | Workflow | Expected result | Actual result | Status | Bug reference | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| A01 | Curriculum baseline and publication | The same local v1 becomes PUBLISHED and remains readable with four semesters. Draft actions disappear after publish. |  | NOT_RUN |  |  |
| A02 | Reopen and republish unused v1 | v1 returns to Draft and then Published with the same identity and assignments. |  | NOT_RUN |  |  |
| A03 | Clone and reject incomplete publication | The review copy is a separate draft. The empty draft cannot publish and can be deleted while unused. Original v1 remains Published. |  | NOT_RUN |  |  |
| B01 | Academic Year overview and DBR-06-01 read checks | One current year is shown at baseline. List and detail agree on distinct stored codes, names and dates. |  | NOT_RUN |  |  |
| B02 | Anniversary, overlap and duplicate code | Exact anniversary saves, earlier dates and duplicate codes are rejected, valid overlap is accepted. |  | NOT_RUN |  |  |
| B03 | Restore current and close fixture | 2026-2027 is sole current, 2028 stays closed, M67-OLD stays active, only M67-AY-ANNIV closes. |  | NOT_RUN |  |  |
| B04 | Leap-day fallback | 2028-02-29 requires at least 2029-02-28; February 27 is rejected. |  | NOT_RUN |  |  |
| B05 | Legacy name and date edits | Name-only edit preserves dates. Modified short range is rejected. Restore saved dates re-enables a name-only save. |  | NOT_RUN |  |  |
| C01 | Create and pin batches | Two active batches both pin local v1. No Draft or closed academic year is selectable. Code duplicate creates no third batch. Four-semester duration comes from the course/curriculum and has no batch input. |  | NOT_RUN |  |  |
| C02 | Create, edit and validate Sections | Four sections exist. Main total active section capacity is 61 of 70. Invalid attempts leave B at 30 and no extra sections. |  | NOT_RUN |  |  |
| C03 | Mentor directory and roll-range allocation | Both mentors are reusable college records. Only current intervals cover 1–15 and 16–30 once each. Closed history is retained. |  | NOT_RUN |  |  |
| C04 | Operational curriculum and year safeguards | v1 stays Published and pinned. Referenced year code stays fixed. Adopted course identity remains protected. |  | NOT_RUN |  |  |
| D01 | Standard Register & Enroll | One active profile and ACTIVE enrollment exist with Semester 1, A/1 and v1. All eight Semester 1 assignments are automatically allocated. Hall Ticket remains 0026MSC001. |  | NOT_RUN |  |  |
| D02 | Draft, resume, and register only | Same profile and enrollment are finalized. A Student ID is generated at final registration. Profile status is ACTIVE, enrollment is ADMITTED and initial subject allocation has not run. |  | NOT_RUN |  |  |
| D03 | Senior entry with Semester 3 electives | Exactly one Semester 3 record exists, with mandatory snapshots and the two requested electives. No Semester 1 or 2 enrollment is fabricated. |  | NOT_RUN |  |  |
| D04 | Required fields, duplicate Hall Ticket and corrected admission | Invalid attempts create no D profile or seat. Valid submit creates one ACTIVE enrollment in T and preserves A’s Hall Ticket. |  | NOT_RUN |  |  |
| D05 | Final-semester senior entry | One ACTIVE Semester 4 row exists with the chosen elective and systematic CORE/NON_CREDIT allocations. Earlier semester rows are absent. |  | NOT_RUN |  |  |
| E01 | Download templates and inspect reference data | Both downloads open and contain supported columns. XLSX Hall Ticket input is text formatted and reference data is college scoped. |  | NOT_RUN |  |  |
| E02 | CSV custom mapping and XLSX preview | Preview stages job/row metadata but creates zero profiles, operational enrollments or seat usage. Leading zeros remain on text Hall Tickets. |  | NOT_RUN |  |  |
| E03 | Import only valid rows, export and reopen job | Exactly seven students and seven ACTIVE initial enrollments are created. Eight invalid rows create none. Directory count is 12. Report shows row validation and execution states. |  | NOT_RUN |  |  |
| E04 | Re-upload duplicate and import one corrected row | Seven prior successes are not duplicated. Vikram adds one ADMITTED enrollment, without initial semester allocation. Original XLSX jobs remain historical evidence. |  | NOT_RUN |  |  |
| F01 | Directory search, filtering and pagination | 13 profiles are pageable at ten per page. Search by name/ID/ticket finds A/A/Ishaan respectively; the no-match search yields empty state. Filters are cumulative. |  | NOT_RUN |  |  |
| F02 | Profile tabs, profile edit and Hall Ticket correction | Same profile and enrollment IDs. Corrected ticket remains alphanumeric with leading zeros. Profile fields persist independently and the correction is audited. |  | NOT_RUN |  |  |
| F03 | Student document upload, download and remove | The synthetic file belongs to A, downloads intact, and is absent from the active document list after removal. Profile and placement are intact. |  | NOT_RUN |  |  |
| F04 | Resolve pending elective selection | The existing Semester 3 remains the sole semester row. Only valid elective selections are persisted and the status changes from pending to completed selection. |  | NOT_RUN |  |  |
| G01 | Preview and promote Semester 1 to 2 | Both enrollments now point to Semester 2; Semester 1 rows remain PROMOTED in 2026-2027, Semester 2 rows are ACTIVE in 2028, with v1 and eight automatic assignments. Sections, Hall Tickets and Student IDs stay intact. |  | NOT_RUN |  |  |
| G02 | Lifecycle overview and activation | Rohan becomes ACTIVE, with initial Semester 1 allocation and no section. Profile remains ACTIVE. Vikram remains ADMITTED. Seat strength counts both before and after. |  | NOT_RUN |  |  |
| G03 | Promotion with elective validation and historical placement | A has previous Semester 1 PROMOTED in original year and Semester 2 PROMOTED in 2028, plus Semester 3 ACTIVE in 2028 with the two selected electives. Ishaan remains in Semester 2. Meera has only her senior-entry Semester 3 record. |  | NOT_RUN |  |  |
| G04 | Full section, occupied roll and optional-section transfer | One successful section move, with audit evidence. Batch and curriculum pin stay the same. Section strength moves only on success. |  | NOT_RUN |  |  |
| G05 | Add a second enrollment and hold one independently | Rohan has one profile with two enrollments; original is ACTIVE in B/2. Second uses same local pin but different batch/year/section and ticket. Holding one does not rewrite the other or free its seat. |  | NOT_RUN |  |  |
| G06 | Discontinue, transfer out, complete and release capacity | DISCONTINUED and TRANSFERRED set the active semester to WITHDRAWN; COMPLETED closes it as COMPLETED. Terminal records do not count toward seat capacity. Rohan can take the freed seat without reusing a historical roll. Profiles and earlier allocations remain recorded. |  | NOT_RUN |  |  |
| G07 | Role boundaries and supported UI coverage | Access remains tenant scoped. The owner can open the correct profile and inspect historical records. Foreign tenant sees no profile contents from College 1. |  | NOT_RUN |  |  |
| G08 | Close the second batch after lifecycle verification | Second batch closes and leaves its existing enrollment readable while excluding the batch from new registration. | | NOT_RUN | | |

Record identifiers after the relevant step. A Student ID is distinct from the numeric ID embedded in the profile URL.

| Record | Profile route / ID | Displayed Student ID | Enrollment / job / evidence |
| --- | --- | --- | --- |
| A Anika |  |  |  |
| B Rohan |  |  |  |
| C Meera |  |  |  |
| D Kabir |  |  |  |
| E Tara |  |  |  |
| Bulk CSV preview |  |  |  |
| Bulk XLSX execution |  |  |  |
| Bulk XLSX replay preview |  |  |  |
| Bulk corrected CSV execution |  |  |  |
