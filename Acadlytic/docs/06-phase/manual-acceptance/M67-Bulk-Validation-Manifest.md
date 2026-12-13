# M67 bulk import validation manifest

Run E02 after D05 and before the F02 Hall Ticket correction. Count the header as line 1. Use `MSC26-M67` with local v1 Published, Sections A/B/T provisioned, and existing `0026MSC001` registered to Anika Sen. Text Hall Tickets are exact, including leading zeros. The CSV header `Candidate Name` maps to `Full Name *`. Clear custom mapping before the XLSX or corrected CSV. Both mixed files have 15 rows. The XLSX has **7 valid / 8 invalid**. The mixed CSV has **8 valid / 7 invalid** and is preview-only. The corrected CSV has **1 valid / 0 invalid** after the mixed XLSX import.

| Line | Synthetic student | Hall Ticket cell/value | XLSX | CSV | Expected cause or reuse |
| --- | --- | --- | --- | --- | --- |
| 2 | Ishaan Bose | 000260101 | VALID | VALID | Leading-zero text; Ishaan promotes |
| 3 | Nila Varma | 0026M67002 | VALID | VALID | Nila directory filter |
| 4 | Arjun Pal | 0026M67003 | VALID | VALID | Arjun directory pagination |
| 5 | Leena Roy | 0026M67004 | VALID | VALID | Leena senior-entry pending electives |
| 6 | Dev Mehta | 0026M67005 | VALID | VALID | Dev lower mentor-range boundary |
| 7 | Sana Ali | 0026M67006 | VALID | VALID | Sana optional section and transfer out |
| 8 | Riya Shah | 0026M67007 | VALID | VALID | Riya upper mentor-range boundary |
| 9 | Vikram Jain | (blank) | HALL_TICKET_REQUIRED | HALL_TICKET_REQUIRED | Vikram corrected separately |
| 10 | Neha Bhat | 0026msc001 | HALL_TICKET_ALREADY_EXISTS | HALL_TICKET_ALREADY_EXISTS | Case-insensitive match with Anika before F02 |
| 11 | Ojas Kulkarni | 0026m67002 | DUPLICATE_HALL_TICKET_IN_FILE | DUPLICATE_HALL_TICKET_IN_FILE | Later duplicate of Nila |
| 12 | Aditi Naik | 0026M67011 | COURSE_NOT_FOUND | COURSE_NOT_FOUND | Course MSC-NOPE |
| 13 | Kiran Dey | 0026M67012 | MANDATORY_FIELDS_MISSING | MANDATORY_FIELDS_MISSING | Blank guardianName |
| 14 | Ira Sethi | 0026M67013 | INVALID_STARTING_SEMESTER | INVALID_STARTING_SEMESTER | Out of four-semester range |
| 15 | Aman Lal | 0026M67014 | SECTION_NOT_FOUND | SECTION_NOT_FOUND | Section Z belongs to no main batch |
| 16 | Maya Bedi | 260115 | AMBIGUOUS_HALL_TICKET_CELL | VALID | Numeric in XLSX, valid text in CSV-only preview |

- XLSX line 2 Hall Ticket is a **string** `000260101`. XLSX line 16 is a **numeric** cell containing `260115`. CSV line 16 is the literal field `260115`; its valid preview row is never committed.
- XLSX line 5 has blank elective codes in Semester 3. Leena’s mandatory subjects are allocated and her elective status remains pending until F04.
- XLSX lines 6 and 8 sit on either side of the Section A mentor allocation boundary. Sana has neither Section nor Roll Number and is valid under optional sections.
- Re-preview of the unchanged XLSX after import yields **0 valid / 15 invalid** while Anika’s original ticket is still present. Import reports include invalid/skipped and valid execution outcomes.
- `M67-Corrected.csv` has only Vikram Jain from original line 9 with Hall Ticket `0026M67008`. Its row is valid and is admitted using **Register Only (ADMITTED)**.
- Importer reads CSV records or the first XLSX worksheet and maps canonical header labels and custom mappings. The allowed upload sizes are up to 5 MiB and 2,000 data rows. The Phase 06 technical dependency scan and aggregate XLSX resource-limit investigation remain deferred.
- Header contract in order: `Full Name *`, `Gender *`, `Date of Birth *`, `Mobile Number *`, `Email *`, `Hall Ticket Number *`, `Course Code *`, `Batch Code *`, `Section`, `Section Roll No.`, `Admission Date *`, `Starting Semester`, `Guardian Name *`, `Guardian Mobile *`, `Address *`, `University Reg. No.`, `Elective Subject Codes`.


## Task 04 expectations

Fixtures retain their existing bytes, including the CSV custom name header and numeric XLSX Hall Ticket cell. Blank rolls with a Section use the lowest available roll. Valid explicit rows take priority over automatic rows, and preview reserves no rolls. Refresh the preview before new execution. Historical staged counts remain evidence for those jobs and can differ from a new preview against current ownership.

## Task 06 expectations

The original custom CSV requires `Full Name *` to map to `Candidate Name`. The XLSX and corrected CSV use canonical headers. Clear that mapping before previewing them. Date text must use `YYYY-MM-DD`. An unrecognized source, a duplicate normalized source, or multiple columns resolving to one field rejects the preview request before row staging.

The isolated original manifest fixture reproduced XLSX 7 valid / 8 invalid and CSV 8 valid / 7 invalid with capacity 30. At observed Section B capacity 20, CSV line 16 asks for explicit roll 24 and fails with `INVALID_SECTION_ROLL_NUMBER`. The equivalent XLSX row still fails its numeric Hall Ticket check. The actual result of a new preview also depends on current persisted capacity, Hall Tickets, and roll ownership. Jobs 4 and 5 retain their separately recorded results.
