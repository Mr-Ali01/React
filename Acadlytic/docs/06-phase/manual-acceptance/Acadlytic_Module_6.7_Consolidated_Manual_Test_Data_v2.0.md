# Module 6.7 — Consolidated Manual Test Data v2.0

## Existing read-only baseline

BD-06-32 records the existing College-scoped Student ID format. A colliding prefix may end in `-C<courseId>Y<academicYearId>`, followed by a numeric tie-break where needed, before its sequence. Existing Student IDs are immutable. Hall Tickets are separate inputs.

Use College `AVCAS-TEST-001`, active and approved with reconciled OU affiliation, as the existing College Owner `qa.acadlytic@example.com`. Course MSC-CS (ID 2) has Published local Curriculum v1 (ID 2). Active Batch `MSC26-M67` (ID 1) pins Curriculum 2 and admission year `M67-OLD`. Its intake is 60 and Section is optional. Sections A and B are active with capacity 20 each. A mentor `STAFF1` owns advisory range 1–20; B mentor `STAF2` owns advisory range 1–20.

| Academic Year | Dates | State |
| --- | --- | --- |
| 2026-2027 | 2026-12-11 to 2027-10-24 | Active, Current, legacy shorter year |
| 2028 | 2027-01-21 to 2028-06-25 | Closed |
| M67-OLD | 2026-12-12 to 2028-01-11 | Active and used by MSC26-M67 |

| Profile | Student ID | Hall Ticket | Existing placement |
| --- | --- | --- | --- |
| 1 | MSC-CS-2026-0001 | 0026MSC001 | ACTIVE, Semester 1, A/1 |
| 2 | MSC-CS-2026-0002 | 0026MSC002 | ACTIVE, Semester 1, A/2 |
| 3 | MSC-CS-2026-0003 | 0026MSC003 | ADMITTED, B/3, no semester placement |

There are zero Draft enrollments. Existing PNG document ID 1 belongs to Profile 3 and is evidence only. Historical jobs 1–3 are PREVIEWED at 0 valid / 1 invalid each. CSV job 4 is 0 valid / 15 invalid and XLSX job 5 is 7 valid / 8 invalid. Both remain PREVIEWED with zero successful rows. Use these jobs only to inspect history.

## New records for the owner-authorized round

| Key | Exact inputs |
| --- | --- |
| Y1 | Code CTV-AY-ANN, name CTV Anniversary Year, start 2026-10-15, invalid end 2027-10-14, valid end 2027-10-15. Create non-current. |
| Y2 | Code CTV-AY-LEAP, name CTV Leap Year, start 2028-02-29, invalid end 2029-02-27, valid end 2029-02-28. Create non-current. |
| B2 | Code CTV-MSC-B2, name CTV MSC Second Intake, Course MSC-CS, Published local v1, Y1 admission year, capacity 4, Section required. |
| T | Code T, name CTV One-seat Section, Batch B2, capacity 1. |
| M1 | Staff code CTV-M01, name Asha Test Mentor, email ctv.mentor@example.com, phone 2025550141, department Computer Science, no linked user. Assign to T, start 1, end 1. |

All Student rows use MSC-CS and admission date 2026-12-13. Use the exact mandatory values below and leave unlisted optional fields empty. Use automatic placement for all sectioned individual admissions and transfers. Verify Hall Tickets are free. Each successful write changes the live baseline.

| Field | S1 | S2 | S3 | S4 (rejection only) |
| --- | --- | --- | --- | --- |
| Full Name | Mira Sen | Nikhil Das | Meera Iyer | Tara Rao |
| DOB | 2004-03-14 | 2003-08-22 | 2003-11-09 | 2004-02-17 |
| Gender | Female | Male | Female | Female |
| University Registration No. | CTV-OU-11 | CTV-OU-12 | OU-M67-C | CTV-OU-14 |
| Email | ctv.mira@example.com | ctv.nikhil@example.com | m67.meera.iyer@example.com | ctv.tara@example.com |
| Mobile | 2025550101 | 2025550102 | 2025550103 | 2025550104 |
| Guardian | Sen Test Guardian | Das Test Guardian | Iyer Test Guardian | Rao Test Guardian |
| Guardian mobile | 2025550121 | 2025550122 | 2025550123 | 2025550124 |
| Address | 11 Test Lane, Example Nagar, Hyderabad | 12 Test Lane, Example Nagar, Hyderabad | 13 Test Lane, Example Nagar, Hyderabad | 14 Test Lane, Example Nagar, Hyderabad |
| Hall Ticket | CTV6711 | CTV6712 | 0026MSC003S | CTV6714 |
| Batch | MSC26-M67 | MSC26-M67 | MSC26-M67 | CTV-MSC-B2 |
| Section | A | B | No Section Assigned | T |
| Starting Semester | 1 | 1 | 3 | 1 |
| Electives | None | None | CS303A-A and CS304B-B | None |

S1-B2 uses S1's existing profile, B2, T, Semester 1, admission 2026-12-13, Hall Ticket `CTV6711B`, and Register & Enroll. S2 Draft saves incomplete data first, then uses the full row and Register Student. Existing tickets `0026MSC001`, `0026MSC002` and `0026MSC003` are occupied. Use `0026MSC002` only as a duplicate negative test. For Post-Admission activation, transfer and discontinuation use the reasons in the guide and the current date if the UI requests an effective date.

## Bulk fixture reconciliation

- Keep `M67-Mixed.xlsx`, `M67-Mixed.csv` and `M67-Corrected.csv` unchanged. The mixed CSV requires Full Name → Candidate Name. Clear custom mapping for XLSX and corrected CSV. Keep Hall Tickets as text, except the intentionally numeric XLSX Hall Ticket on line 16.
- Under the original isolated manifest, expected totals were XLSX 7 valid / 8 invalid, mapped CSV 8 valid / 7 invalid, corrected CSV 1 valid / 0 invalid. Now B has capacity 20, so mapped CSV line 16 with requested B roll 24 is rejected and the isolated comparison was 7 valid / 8 invalid. The XLSX row is invalid due to its numeric ticket.
- At the inspected baseline the occupied main-Batch rolls are A 1/2 and B 3. D01 may take A 3, D02 may take B 1, D03 is sectionless and D04 uses separate T. These writes do not collide with the expected valid explicit fixture rolls A 11/12/15/16 and B 13/14, or the corrected row's A 17. Check current tickets, capacities, and reservations again at preview. Previously imported rows become duplicate rejects on replay.
- For a deliberate mixed-execution acceptance test, use a separately named copy of the mixed XLSX. Clear only Nila Varma's Section Roll No. (line 3) and preserve the other valid explicit values. Expect a valid automatic allocation to the lowest free A roll at confirmation. With just the stated earlier actions the illustrative result is A/4. Keep the original files and historic validation records intact.
