# Acadlytic Module 6.7 — Manual Test Data v1.0

## Task 04 roll-allocation baseline

Use the current MSC26-M67 placements for consolidated acceptance. Section A owns rolls 1 and 2, and B owns roll 3. The next numbers would be A = 3 and B = 1 if ownership stays the same before submission. Keep the roll entries below as historical fixture evidence. For individual registration, Draft and transfer, provide only the Section selection. The bulk fixture's explicit roll cells remain inputs.

## Read-only baseline, 12 December 2026 (original acceptance preparation)

- MySQL 8.4.0, Flyway V17, 44 base tables, database `acadlytic`.
- 52 global Courses, 52 university–course associations, 740 Central Subjects, 14 Published Platform Default templates, 72 Central Semesters, 94 Central Elective Groups and 634 Central assignments.
- College ID 1, `AVCAS-TEST-001`, linked to Osmania University (`OU`, ID 1). Use the existing College Owner `qa.acadlytic@example.com`.
- Local Course ID 2 `MSC-CS`, Master of Science (Computer Science), active, 4 semesters. Local Curriculum ID 2, v1 `CBCS 2025-26 reference`, Draft, derived from Central Curriculum ID 1. Use the local builder under `/college/academic/courses/2/curricula/2`.
- Zero batches, sections, mentors, students and course enrollments for this college. Three historical import jobs were already Previewed. Observe existing jobs and add your job IDs to the tracker.

| Semester | Configured assignments | Raw sum of configured credits | Raw sum of configured max marks |
| --- | --- | --- | --- |
| 1 | 8 | 24.00 | 600.00 |
| 2 | 8 | 24.00 | 600.00 |
| 3 | 12 | 32.00 | 800.00 |
| 4 | 10 | 31.00 | 800.00 |
| Total | 38 | 111.00 | 2800.00 |

Raw sums include all alternatives. Compare like-for-like totals, since a selected student pathway counts only selected electives and a UI summary may show core/non-credit apart from options. Passing marks on the current local assignment rows are NULL. Record the application’s display without inventing a threshold.

| Semester | Group | Choose | Credits | Options |
| --- | --- | --- | --- | --- |
| 3 | CS303 | Exactly 1 | 4 | CS303A-A Cryptography and Network Security; CS303B-B Quantum Computing |
| 3 | CS304 | Exactly 1 | 2 | CS304A-A Swayam Course; CS304B-B Blockchain and Smart Contracts; CS304C-C Cloud Computing |
| 4 | CS403 | Exactly 1 | 4 | CS403A-A Natural Language Processing (NLP); CS403B-B Ethical Hacking; CS403C-C Data Engineering Using ML Ops |

## Academic structure fixtures

| Record | Stored code | Initial or new name | Dates or capacity | Use |
| --- | --- | --- | --- | --- |
| Existing Academic Year ID 1 | 2026-2027 | abcd → AY 2026–2027 | 2026-12-11 to 2027-10-24 | Active, current, main admission year |
| Existing Academic Year ID 2 | 2028 | sydfjyu → abcd temporarily → AY 2027–2028 | 2027-01-21 to 2028-06-25 | Active, promotion target and second admission year. Keep code 2028. |
| New Academic Year | M67-OLD | Archive Check 2025–2026 → Archive Check 2025–2026 Revised | 2025-07-01 to 2026-06-30 → 2026-07-01 | Close and exclude from selectors |
| Main Batch | MSC26-M67 | MSC-CS 2026–2028 M67 → MSC-CS 2026–2028 (M67) | 70 | 2026-2027, local v1, sections optional |
| Second Batch | MSC27-M67 | MSC-CS 2027 Intake M67 | 6 | 2028, local v1, section required |
| Main Section A | A | Section A | 30 | Core student cohort and mentor boundaries |
| Main Section B | B | Section B → Section B Seminar | 30 | Core cohort and Rohan transfer |
| Main Section T | T | Capacity Check | 1 | Kabir seat, release and Rohan reassignment |
| Second Section | S | Second Intake | 6 | Rohan’s second placement |

| Staff Code | Full Name | Email | Phone | Department | Section A interval |
| --- | --- | --- | --- | --- | --- |
| M67-M01 | Nandita Vale | m67.mentor01@example.com | 2025550141 | Computer Science | 1–15 |
| M67-M02 | Arvind Reed | m67.mentor02@example.com | 2025550142 | Computer Science → Computing | 16–30 |

The Academic Year values above deliberately preserve existing date overlaps. Do not derive date intervals from display codes. The term pinned to an admission is selected through the batch.

### Task 03 Academic Year inputs for consolidated acceptance

The original inputs above document the prior plan. Use B01–B05 with the current verification snapshot. Year ID 1 `2026-2027` is current and Active (2026-12-11 to 2027-10-24). ID 2 `2028` is Closed (2027-01-21 to 2028-06-25). ID 3 `M67-OLD` is Active (2026-12-12 to 2028-01-11) and referenced by the existing `MSC26-M67` Batch. Preserve these records and dates.

| Case | Fixture | Start Date | End Date outcome |
| --- | --- | --- | --- |
| B02 | M67-AY-ANNIV, non-current | 2026-10-15 | 2027-10-14 rejected, 2027-10-15 accepted |
| B03 | M67-AY-ANNIV only | As saved in B02 | Switch and restore current; close only this new fixture |
| B04 | M67-AY-LEAP, non-current | 2028-02-29 | 2029-02-27 rejected, 2029-02-28 accepted |
| B05 | Existing 2026-2027 | 2026-12-11 | Retain 2027-10-24 for name-only edit; changed 2027-12-10 rejected |

Manual acceptance remains deferred. New Academic Year fixtures are for the authorized consolidated round.

## Individual registration and follow-up

| Field | A | B | C | D | E |
| --- | --- | --- | --- | --- | --- |
| Full Name * | Anika Sen | Rohan Das | Meera Iyer | Kabir Rao | Tara Menon |
| Date of Birth * | 2004-03-14 | 2003-08-22 | 2003-11-09 | 2004-02-17 | 2003-06-25 |
| Gender * | Female | Male | Female | Male | Female |
| University Registration No. | OU-M67-A | OU-M67-B | OU-M67-C | OU-M67-D | OU-M67-E |
| Email * | m67.anika.sen@example.com | m67.rohan.das@example.com | m67.meera.iyer@example.com | m67.kabir.rao@example.com | m67.tara.menon@example.com |
| Mobile Number * | 2025550101 | 2025550102 | 2025550103 | 2025550104 | 2025550105 |
| Guardian Name * | Sen Test Guardian | Das Test Guardian | Iyer Test Guardian | Rao Test Guardian | Menon Test Guardian |
| Guardian Mobile * | 2025550121 | 2025550122 | 2025550123 | 2025550124 | 2025550125 |
| Residential Address * | 11 Test Lane, Example Nagar, Hyderabad | 12 Test Lane, Example Nagar, Hyderabad | 13 Test Lane, Example Nagar, Hyderabad | 14 Test Lane, Example Nagar, Hyderabad | 15 Test Lane, Example Nagar, Hyderabad |
| Course * | MSC-CS | MSC-CS | MSC-CS | MSC-CS | MSC-CS |
| Batch * | MSC26-M67 | MSC26-M67 | MSC26-M67 | MSC26-M67 | MSC26-M67 |
| Derived Academic Year / pin | 2026-2027 / local v1 | 2026-2027 / local v1 | 2026-2027 / local v1 | 2026-2027 / local v1 | 2026-2027 / local v1 |
| Section | A | No Section Assigned | A | T | B |
| Hall Ticket Number * | 0026MSC001 | 0026MSC002 | 0026MSC003 | 0026MSC004 | 0026MSC005 |
| Section Roll Number | 1 | blank | 3 | 1 | 5 |
| Admission Date * | 2026-12-12 | 2026-12-12 | 2026-12-12 | 2026-12-12 | 2026-12-12 |
| Starting Semester * | 1 | 1 | 3 | 1 | 4 |
| Electives | None in Semester 1 | None in Semester 1 | CS303A-A + CS304B-B | None in Semester 1 | CS403A-A |
| Purpose | Standard admission and promotion | Draft, activation and second enrollment | Senior entry with electives | Validation, capacity and discontinuation | Senior entry and completion |

The names are fictional, emails use reserved `example.com`, and the phones are synthetic 202-555-01xx numbers. Leave every unlisted optional field empty. Enter dates in the date control using its locale format while preserving the ISO dates above. The application assigns Student IDs. Record them in the tracker on final registration.

- A’s confirmed correction is `0026MSC001R`. Execute it after mixed-file preview and import so the file’s existing-ticket validation uses `0026MSC001`.
- B’s second enrollment uses existing profile, second batch, Hall Ticket `0027MSC002`, section S / roll 2, admission `2027-02-01`, Semester 1.
- C and E start in Semesters 3 and 4. Their profile histories start at their actual entry semesters.
- D and E are terminal-test fixtures. Rohan and Anika continue through multiple workflows.
- [M67-registration-note.pdf](M67-registration-note.pdf) is synthetic content for the Documents tab. Document Type is `OTHER`.
- The [row manifest](M67-Bulk-Validation-Manifest.md) is the source of expected outcomes for all file rows. Import the XLSX valid rows and corrected one-row CSV only. Keep the mixed CSV as preview coverage.
