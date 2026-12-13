# Acadlytic Module 6.7 — Realistic End-to-End Manual Test Guide v1.0

Use COLLEGE_OWNER (`qa.acadlytic@example.com`) in Aster Valley College (`AVCAS-TEST-001`). Start from the verification environment at `http://localhost:5173`. Routes below are relative to that host. Expand **Academic Management > Academic Structure** for Courses, Academic Years, Batches, Sections and Mentors. Expand **Academic Management > Students** for registration, import, directory, promotion and lifecycle. Academic Year, Batch and Section details open as panels on their listing routes. Replace brace placeholders with IDs captured by opening the corresponding record. The profile URL uses the numeric record ID. Record the displayed Student ID separately.

Use the [master dataset](Acadlytic_Module_6.7_Manual_Test_Data_v1.0.md), [bulk row manifest](M67-Bulk-Validation-Manifest.md), [execution tracker](Acadlytic_Module_6.7_Manual_Test_Execution_Tracker_v1.0.md) and [bug register](Acadlytic_Module_6.7_Manual_Acceptance_Bug_Register_v1.0.md). Start at **A01**. The owner performs application writes only through the named controls. This package was prepared through source review and a read-only database snapshot on 12 December 2026. All new cases are `NOT_RUN`. Owner-reported DBR-06-04/adoption evidence is already complete.

After each submit, reload or reopen the record to compare the persisted behavior through the UI. Capture route, record or job ID, action, exact validation text and a screenshot when useful. Mark **BLOCKED** when a prerequisite or required account is unavailable. Continue independent cases after a display-only issue. Stop cases relying on any missing record, unexpected write, incorrect pin or inaccurate capacity. Do not repeat successful create or confirm actions on populated data. Manage any rerun by comparing existing records against the tracker first.

## Coverage and execution order

| Group | Cases | Pages and sections |
| --- | --- | --- |
| A | A01–A03 | Course Details and Curriculum Versions; Builder and readiness; review, reopen, clone, create and delete draft |
| B | B01–B05 | Academic Years overview, anniversary and leap boundaries, legacy editing, overlap, current and closure |
| C | C01–C04 | Batch list/details/intake and pin; Section management/roll allocation; Mentor directory; operational protections |
| D | D01–D05 | New admission, Draft completion, placement, summary/readiness, subject preview and three submit modes |
| E | E01–E04 | Bulk templates, reference data, upload/mapping, preview, jobs, reports, explicit execution and replay |
| F | F01–F04 | Directory and filters; all Profile tabs, Edit Profile, Correct Hall Ticket, Semester Subjects, Documents |
| G | G01–G08 | Promotion scope/preview/results, lifecycle summaries and filters, Manage Status, Section transfer, multiple enrollment, terminal and tenant controls, batch closure |

## Group A — Local Curriculum Publication

### A01 — Curriculum baseline and publication

- **Page and navigation** Courses > MSC-CS > Open Builder.
- **Route** `/college/academic/courses/2/curricula/2`
- **Objective** Curriculum baseline and publication.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** Adopted local v1 exists in Draft.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Curriculum | CBCS 2025-26 reference (v1) |
| Semester | 1, then 2–4 |

1. Open Courses, open MSC-CS, and find Curriculum Versions. Open Builder on v1.
2. Inspect each semester, the assignment list, electives and readiness. Compare with the dataset totals.
3. Select Publish Curriculum. Review Curriculum Overview, Configuration Summary and Advisory Publication Readiness. Cancel once and verify Draft. Reopen the dialog and select Publish Curriculum.
4. Reload and return via Back to Course > View. Check that assignment and semester editing actions are unavailable.

- **Expected UI and persisted state** The same local v1 becomes PUBLISHED and remains readable with four semesters. Draft actions disappear after publish.
- **Negative or boundary** Cancel the first review. The status must remain Draft until confirmation.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** A02, then C01.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### A02 — Reopen and republish unused v1

- **Page and navigation** Courses > MSC-CS > View v1.
- **Route** `/college/academic/courses/2/curricula/2`
- **Objective** Reopen and republish unused v1.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** A01. No batches reference v1.

| Field or control | Input |
| --- | --- |
| Curriculum | v1 |
| Action | Reopen as Draft |

1. Confirm Reopen as Draft and reload.
2. Inspect that Draft editing is available. Make no structural edits.
3. Publish Curriculum again and verify View opens the same version.

- **Expected UI and persisted state** v1 returns to Draft and then Published with the same identity and assignments.
- **Negative or boundary** Any refusal before operational usage or creation of a new version is a failure.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** A03, C01.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### A03 — Clone and reject incomplete publication

- **Page and navigation** Courses > MSC-CS > Curriculum Versions.
- **Route** `/college/academic/courses/2`
- **Objective** Clone and reject incomplete publication.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** A02. Original v1 Published.

| Field or control | Input |
| --- | --- |
| New Draft Version Label | M67 Review Copy |
| Version Label | M67 Empty Draft |
| Inherited Duration | 4 (display only on create) |

1. Open v1, select Clone Curriculum, and select Clone to New Draft using M67 Review Copy. Verify the clone is Draft with copied structure and v1 is Published.
2. Back on Course Details, select Create Curriculum Version and create M67 Empty Draft. Open its builder. Inspect readiness and attempt Publish Curriculum if the control is enabled.
3. After rejection or disabled confirmation, use Delete Draft on M67 Empty Draft and confirm only that label. Preserve M67 Review Copy for C01’s picker exclusion.

- **Expected UI and persisted state** The review copy is a separate draft. The empty draft cannot publish and can be deleted while unused. Original v1 remains Published.
- **Negative or boundary** Empty draft has no configured assignments. Publication success is a blocking defect.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** C01, C04.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group A.** v1 is Published. Keep the M67 Review Copy in Draft for the picker check. Stop before C01 if v1 cannot be published.

## Group B — Academic Years

### B01 — Academic Year overview and DBR-06-01 read checks

- **Page and navigation** Academic Years > View.
- **Route** `/college/academic/academic-years`
- **Objective** Academic Year overview and DBR-06-01 read checks.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** Signed in to the verification college.

| Field or control | Input |
| --- | --- |
| Search | 2026-2027, then abcd, then M67-no-match |
| Status | Active, then Closed |

1. Open Academic Years and compare summary, code, name, duration and Current marker with the dataset.
2. Search for code and then name. Open View, compare details, and close it. Exercise status filters, empty result and Reset.

- **Expected UI and persisted state** One current year is shown at baseline. List and detail agree on distinct stored codes, names and dates.
- **Negative or boundary** The Closed filter includes `2028`. A name that looks like placeholder text is still the stored name. `M67-OLD` remains Active and is referenced by `MSC26-M67`.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** B02.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### B02 — Anniversary boundary, overlapping years and duplicate codes

- **Page and navigation** Academic Years > Create Academic Year / View.
- **Route** `/college/academic/academic-years`
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B01 complete, consolidated write testing authorized. Compare live records first.

- **Objective** Verify the calendar-year boundary and allowed overlap.

| Field or control | Input |
| --- | --- |
| Academic Year Code | M67-AY-ANNIV |
| Academic Year Name | abcd |
| Start Date | 2026-10-15 |
| Rejected End Dates | 2026-10-14; 2026-10-15; 2027-10-14 |
| Accepted End Date | 2027-10-15 |
| Set as current | unchecked |
| Duplicate code attempt | m67-ay-anniv, with the valid date range |

1. Open Create Academic Year. Check that End Date is disabled until Start Date is set and that the picker minimum then shows 2027-10-15.
2. Try each rejected End Date. If the picker disables a date, verify the inline rule with a typed value if the browser supports it. Verify no create occurs. Change Start Date to 2026-10-16 while End Date is 2027-10-15. Check the retained end is flagged, then restore Start Date to 2026-10-15.
3. Save the exact anniversary. Acknowledge once, reopen View and verify dates. The new fixture overlaps the existing `2026-2027` range and may share the display name `abcd`.
4. Try the valid date range again using the duplicate code. Verify it is rejected. Close the unsaved form.

- **Expected UI and persisted state** Only one new non-current fixture exists. Full-calendar-year overlaps and repeated names are allowed, and duplicate codes are rejected case-insensitively.
- **Negative or boundary** One day before the anniversary is invalid. An invalidated End Date stays visible with inline feedback and cannot submit.
- **PASS** Exact anniversary saves once, and earlier dates and duplicate code fail without new rows.
- **FAIL** Earlier dates save, an allowed overlap is rejected, more than one row appears, or the modal closes on failed validation.
- **Downstream dependency** B03 uses this new fixture only.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### B03 — Switch current and close only the new anniversary fixture

- **Page and navigation** Academic Years > Create Academic Year / View.
- **Route** `/college/academic/academic-years`
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B01 complete, consolidated write testing authorized. Compare live records first.

- **Objective** Preserve current-year uniqueness and closure controls.
- **Additional prerequisite** B02 created `M67-AY-ANNIV`. Scope the actions to the fixture and the original current record.

| Field or control | Input |
| --- | --- |
| Temporary current | M67-AY-ANNIV |
| Restore current | 2026-2027 |
| Close after restoring current | M67-AY-ANNIV |
| Read-only Closed control | 2028 |

1. Set the fixture as Current, verify one marker and that the current record cannot close.
2. Restore `2026-2027` as Current. Close only `M67-AY-ANNIV`. Filter by Closed and verify that both this fixture and `2028` are read-only.
3. Verify `M67-OLD` remains Active for `MSC26-M67`. Preserve both years and all existing placements.

- **Expected UI and persisted state** One current year remains. The new fixture closes. The existing closed year stays closed and the referenced year stays active.
- **Negative or boundary** A current record cannot be closed; closed dates and name cannot be edited.
- **PASS** Current is restored to `2026-2027` and only the new fixture closes.
- **FAIL** Current designation is lost, a closed year can be edited, or an existing linked year changes.
- **Downstream dependency** Restore current before any downstream authorized acceptance runs. The historical Batch fixture setup is not a replay instruction.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### B04 — Leap-day anniversary fallback

- **Page and navigation** Academic Years > Create Academic Year / View.
- **Route** `/college/academic/academic-years`
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B01 complete, consolidated write testing authorized. Compare live records first.

- **Objective** Verify the February 28 fallback for a leap-day start.

| Field or control | Input |
| --- | --- |
| Academic Year Code | M67-AY-LEAP |
| Academic Year Name | M67 Leap Boundary |
| Start Date | 2028-02-29 |
| Rejected / accepted End Date | 2029-02-27 / 2029-02-28 |
| Set as current | unchecked |

1. Open Create Academic Year and enter the leap-day Start Date. Confirm the minimum is 2029-02-28.
2. Try 2029-02-27 and verify it cannot save. Enter 2029-02-28, submit once, acknowledge the success popup, and reopen the saved fixture.

- **Expected UI and persisted state** One active, non-current fixture saves with the two exact dates.
- **Negative or boundary** February 27 is rejected, and February 28 saves.
- **PASS** The picker and save agree on February 28 with no date shift.
- **FAIL** February 27 saves, February 28 is rejected, or the displayed date shifts.
- **Downstream dependency** None.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### B05 — Legacy name-only edit and date-change protection

- **Page and navigation** Academic Years > Create Academic Year / View.
- **Route** `/college/academic/academic-years`
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B01 complete, consolidated write testing authorized. Compare live records first.

- **Objective** Verify the legacy exception and prevent an invalid date change on the existing short Academic Year.

| Field or control | Input |
| --- | --- |
| Record | 2026-2027 |
| Saved Start Date / End Date | 2026-12-11 / 2027-10-24 |
| Invalid changed End Date | 2027-12-10 |
| Name-only edit / restore name | M67 Legacy Name Check / abcd |

1. Open View and check saved dates. If the dates differ from the snapshot, mark this fixture BLOCKED and capture the authoritative dates before running any boundary steps.
2. Type the invalid changed End Date. Verify the minimum becomes 2027-12-11, the new value is flagged and cannot save. Select **Restore saved dates**. Confirm the original range is displayed with no validation error.
3. Change only the name. Save once, acknowledge, reopen and verify that both dates and Current status are intact. If the initial name was `abcd`, restore it in a second name-only save. Leave both dates unchanged throughout successful submissions.

- **Expected UI and persisted state** A name-only save succeeds using the saved dates. Any actual change to Start Date or End Date activates the anniversary constraint.
- **Negative or boundary** The restored short range can save with a name edit; a different short range cannot.
- **PASS** Name changes with dates and Current status preserved. Invalid date attempts never persist.
- **FAIL** Native picker validation blocks the name-only save, dates change unexpectedly, or the modified short range is accepted.
- **Downstream dependency** None. Retain the original dates and current designation.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group B.** Keep `2026-2027` current, `2028` closed, and `M67-OLD` active and pinned to the existing batch.

<details>
<summary>Historical B02/B03 plan and original inputs — superseded, do not execute</summary>

**B02 — Create, edit and validate Academic Years**

- **Page and navigation** Academic Years > Create Academic Year / View.
- **Route** `/college/academic/academic-years`
- **Objective** Create, edit and validate Academic Years.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B01.

| Field or control | Input |
| --- | --- |
| Academic Year Code | M67-OLD |
| Academic Year Name | Archive Check 2025–2026 |
| Start Date | 2025-07-01 |
| End Date | 2026-06-30 |
| Edited Name | Archive Check 2025–2026 Revised |
| Edited End Date | 2026-07-01 |
| Invalid End Date | 2025-06-30 |
| Duplicate Code | m67-old |
| Set as current academic year | unchecked |

1. Create M67-OLD using the valid dates. Open View, change the name and end date and Save Changes.
2. Try the reversed end date on edit and reload to verify the valid value persisted. Try create with duplicate code using the same valid name and dates.
3. For independent duplicate-name and overlap behavior, edit the existing 2028 name temporarily to abcd while retaining its overlapping dates, save, inspect, then set its name to AY 2027–2028. Set the current year name to AY 2026–2027 without altering its dates.

- **Expected UI and persisted state** Distinct year codes may share a name or overlap. Code matching is case-insensitive. Reversed dates and duplicate code are rejected. Both original codes and dates remain intact.
- **Negative or boundary** If the duplicate-code input is normalized to uppercase that is fine. Rejecting an overlap solely for overlap or swapping code and name is a finding.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** B03, C01.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**B03 — Switch current, restore and close an unused year**

- **Page and navigation** Academic Years > View.
- **Route** `/college/academic/academic-years`
- **Objective** Switch current, restore and close an unused year.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** B02. Two baseline years are still Active.

| Field or control | Input |
| --- | --- |
| Temporary Current | 2028 |
| Restored Current | 2026-2027 |
| Close | M67-OLD |
| Status filter | Closed |

1. Open 2028 > Set as Current. Verify exactly one current marker. Test whether Close Academic Year is unavailable on the current record, or confirm only if the UI offers it and expects rejection.
2. Restore 2026-2027 as Current, then close M67-OLD with Confirm Close. Reload and use Closed filter. Inspect read-only details and absence of Set as Current.
3. Inspect that no Academic Year delete or reopen action is provided.

- **Expected UI and persisted state** 2026-2027 is sole current. 2028 remains active. M67-OLD is closed and cannot be edited or assigned as current.
- **Negative or boundary** A successful close of the current year or two current flags is a blocking failure.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** C01; M67-OLD is the closed-year exclusion control.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group B.** 2026-2027 is current, 2028 is Active, and M67-OLD is Closed. Continue past display findings if identities, dates, and statuses are reliable.

</details>

## Group C — Batches, Sections and Mentors

### C01 — Create and pin batches

- **Page and navigation** Batches > Create Batch / View.
- **Route** `/college/academic/batches`
- **Objective** Create and pin batches.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** A02–A03 and B03.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Published Curriculum (Pinned) | v1 CBCS 2025-26 reference |
| Main Admission Academic Year | 2026-2027 |
| Main Batch Code | MSC26-M67 |
| Main Batch Name | MSC-CS 2026–2028 M67 |
| Main Intake Capacity | 70 |
| Main Require section | unchecked |
| Second Admission Academic Year | 2028 |
| Second Batch Code | MSC27-M67 |
| Second Batch Name | MSC-CS 2027 Intake M67 |
| Second Intake Capacity | 6 |
| Second Require section | checked |

1. Filter the list by Course, Academic Year and status, then reset. Open Create Batch and choose MSC-CS. Inspect curriculum and year choices before saving both batches with the data above.
2. Attempt another create using msc26-m67 and otherwise valid main-batch inputs. Open View on the main batch. Check Academic Year, pin, zero strength and Manage Sections.
3. Edit Batch Name to MSC-CS 2026–2028 (M67) and save. Confirm Course/year/pin have no edit control. Keep both batches active.

- **Expected UI and persisted state** Two active batches both pin local v1. No Draft or closed academic year is selectable. Code duplicate creates no third batch. Four-semester duration comes from the course/curriculum and has no batch input.
- **Negative or boundary** If a Draft appears selectable, record it and leave it unselected to protect the test data.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** C02–G; second batch used in G05.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### C02 — Create, edit and validate Sections

- **Page and navigation** Sections > Create Section / View.
- **Route** `/college/academic/sections`
- **Objective** Create, edit and validate Sections.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** C01.

| Field or control | Input |
| --- | --- |
| Main A | Section A / 30 |
| Main B | Section B / 30 |
| Main T | Capacity Check / 1 |
| Second S | Second Intake / 6 |
| Invalid capacity | 71 |
| Duplicate code | a in MSC26-M67 |
| Edited B name | Section B Seminar |

1. Go through Manage Sections on the main Batch, then create A, B, T. Switch Batch to MSC27-M67 and create S.
2. Try duplicate a, capacity 0, and update B to capacity 71. Restore B to 30 and save its edited name.
3. Search for B under main batch and check the totals, Active status and zero students. Inspect Delete Unused Section on T before use without confirming.

4. In B's View panel, save Status as Inactive and then Active. Verify active section capacity on the Batch Details panel moves from 61 to 31 and back to 61.

- **Expected UI and persisted state** Four sections exist. Main total active section capacity ends at 61 of 70. Invalid attempts leave B at 30 and no extra sections.
- **Negative or boundary** 70 is total intake, not per-section discretionary capacity. Use the selected batch before entering a code.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** C03, D01–G.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### C03 — Mentor directory and roll-range allocation

- **Page and navigation** Mentors > Add Mentor; Sections > View > Mentor Assignment.
- **Route** `/college/academic/mentors` / `/college/academic/sections`
- **Objective** Mentor directory and roll-range allocation.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** C02.

| Field or control | Input |
| --- | --- |
| Mentor 1 | M67-M01 / Nandita Vale / Computer Science / m67.mentor01@example.com / 2025550141 |
| Mentor 2 | M67-M02 / Arvind Reed / Computer Science / m67.mentor02@example.com / 2025550142 |
| A allocation 1 | M67-M01 / 1–15 |
| A allocation 2 | M67-M02 / 16–30 |
| Overlap | M67-M02 / 15–16 |
| Out-of-range | M67-M01 / 30–31 |

1. Add both mentors. Search by staff code and use the status filter. Open mentor detail and edit department for M67-M02 to Computing. Before assigning ranges, save this mentor as Inactive and verify the Inactive filter, then save Active and verify the mentor appears in the allocation picker.
2. From main A View, add both roll allocations. Try the overlapping and out-of-range intervals. Confirm only the two valid active intervals exist.
3. Close the 16–30 allocation, verify history, then add the same range again to M67-M02. Inspect A after refresh.

- **Expected UI and persisted state** Both mentors are reusable college records. Only current intervals cover 1–15 and 16–30 once each. Closed history is retained.
- **Negative or boundary** Touching at roll 15 is an overlap. Neither invalid attempt may change existing allocations.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** D01, D03, E03, G06.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### C04 — Operational curriculum and year safeguards

- **Page and navigation** Courses > MSC-CS > View; Academic Years > View.
- **Route** `/college/academic/courses/2/curricula/2` / `/college/academic/academic-years`
- **Objective** Operational curriculum and year safeguards.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** C01. Existing batches reference v1.

| Field or control | Input |
| --- | --- |
| Curriculum | v1 |
| Action | Reopen as Draft |
| Year | 2026-2027 |

1. On v1 select Reopen as Draft and confirm. Expect a dependency refusal and reload. If it unexpectedly succeeds, stop and restore v1 via publication before continuing.
2. Open the current year detail and verify its code is locked due to operational references. Open MSC-CS detail and inspect protected Course fields without saving changes.

- **Expected UI and persisted state** v1 stays Published and pinned. Referenced year code stays fixed. Adopted course identity remains protected.
- **Negative or boundary** If Archive is exercised on v1, use only where the interface explicitly blocks before submitting. Preserve the only operational curriculum.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** D01–G.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group C.** Both batches pin v1. Keep A, B, T and S, and both active mentor ranges. Block registration if the main batch, sections, or pin are unusable.

## Task 04 overlay for consolidated acceptance

Use this overlay for C02, D01–D05, E01–E04, F02 and G01–G06. Historical fixture values below remain useful as evidence. Verify current state before creating any new record. Existing registrations, finalized Draft and import preview jobs are evidence for comparison.

| Cases | Task 04 expectation |
| --- | --- |
| C02, C03 | Capacity must be at least the highest owned roll, including a terminal enrollment's roll. Mentor ranges remain advisory. |
| D01–D05 | Choose the Section only. For either final registration mode or Senior Entry, confirm the lowest unused positive roll in that Section on the reloaded profile. Optional sectionless enrollment keeps a blank roll. Save Draft reserves no roll, and Complete Draft allocates at finalization. |
| E01–E04 | The optional Section Roll No. column accepts explicit values. With a selected Section, a blank cell requests automatic allocation. Review explicit conflicts and out-of-range values in preview. Preview assigns no persisted rolls. Explicit valid rows run first during confirmation, and execution rechecks availability. |
| F02, G01–G03 | Verify the actual roll in Academic Placement. Status changes and promotion preserve the current roll and historical placement. |
| G04, G05 | Transfer and additional enrollment use the same lowest-free calculation. Reselecting the current Section does not renumber the Student. Clearing an optional Section clears the current roll and leaves earlier snapshots intact. |
| G06 | Terminal transitions free an operational seat but retain the assigned roll. A one-seat Section whose only roll is owned by the terminal enrollment rejects a new placement as roll-exhausted. |

At the read-only baseline, MSC26-M67 Section A owns 1 and 2 and Section B owns 3. The next allocation would be 3 in A and 1 in B if no competing write changes ownership. Verify a successful transfer against the reloaded placement and earlier semester snapshots. For the one-seat exhaustion case, verify the rejected transfer leaves its original placement and capacity counts unchanged. Manual results remain pending.

## Group D — Individual Student Registration

### D01 — Standard Register & Enroll

- **Page and navigation** Students > Register Student.
- **Route** `/college/students/register`
- **Objective** Standard Register & Enroll.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** C04. Main batch active.

| Field or control | Input |
| --- | --- |
| Student | A — use all fields in dataset |
| Action | Register & Enroll |

1. Fill the three form cards. Compare Admission Summary and Enrollment Readiness, and inspect the Automatic Subject & Lab Allocation Preview.
2. Select Register & Enroll. In the resulting profile, capture the generated Student ID and use Academic Placement > Semester Subjects.

- **Expected UI and persisted state** One active profile and ACTIVE enrollment exist with Semester 1, A/1 and v1. All eight Semester 1 assignments are automatically allocated. Hall Ticket remains 0026MSC001.
- **Negative or boundary** Names, dates and codes are exact fixture values. No editable Student ID is offered.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** D04, E, F, G01.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### D02 — Draft, resume, and register only

- **Page and navigation** Students > Register Student > Profile > Academic Placement > Complete Draft.
- **Route** `/college/students/register` / `/college/students/register?studentId={id}&draftEnrollmentId={id}`
- **Objective** Draft, resume, and register only.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** D01. Optional sections are enabled on main batch.

| Field or control | Input |
| --- | --- |
| Student | B — use dataset |
| Draft Hall Ticket | blank |
| Final Hall Ticket | 0026MSC002 |
| Section | No Section Assigned |
| Section Roll Number | blank |

1. Select Save Draft with blank Hall Ticket. Capture the profile route and check Pending Final Registration and Draft enrollment.
2. Open Complete Draft, keep section and roll blank, enter Hall Ticket, and select Register Student.
3. Reopen the same profile and inspect Academic Placement and Semester Subjects if available.

- **Expected UI and persisted state** Same profile and enrollment are finalized. A Student ID is generated at final registration. Profile status is ACTIVE, enrollment is ADMITTED and initial subject allocation has not run.
- **Negative or boundary** A Draft can omit Hall Ticket. An ADMITTED enrollment with no assigned section is valid for this batch.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** F01, G02, G05.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### D03 — Senior entry with Semester 3 electives

**Task 05 consolidated owner retest.** Use this current-state walkthrough for D03. The original fixture and expectations below preserve earlier acceptance evidence.

1. As College Owner, open **Students → Register Student**. Confirm Personal Information, Contact & Guardian Information, Academic & Admission Details, allocation preview and registration actions are on one form. Press Enter in Hall Ticket Number and verify no registration starts.
2. Use Meera Iyer, DOB `2003-11-09`, Female, university registration `OU-M67-C`, `m67.meera.iyer@example.com`, mobile `2025550103`, guardian Iyer Test Guardian, guardian mobile `2025550123`, and `13 Test Lane, Example Nagar, Hyderabad`.
3. Choose MSC-CS, `MSC26-M67`, Section A, admission date `2026-12-12`, and Semester 3. Use synthetic ticket `0026MSC003S` only after checking that it remains available. The Batch derives `M67-OLD` and pins Published local v1, Curriculum ID 2. The form explains that the Section assigns the roll and that Senior Entry begins in Semester 3.
4. Verify seven mandatory assignments (CS301, CS302, CS305L, CS306L, CS307L, CS308L and CS309). CS303 requires exactly one option and at least 4 credits. CS304 requires exactly one option and at least 2 credits. With only CS303A-A, or with both CS303A-A and CS303B-B plus CS304B-B, try **Register & Enroll** once in the consolidated negative test. Expect a selection-count rejection with no saved profile, enrollment or roll. If all selections are blank, the expected outcome would be Pending Selection, so leave this alternate successful path to isolated verification.
5. Keep **CS303A-A and CS304B-B**, choose **Register & Enroll**, acknowledge the success popup and verify the persisted Student Profile. Under Academic Placement and Semester Subjects, expect one ACTIVE enrollment and one ACTIVE Semester 3 snapshot with seven mandatory and two elective assignments. No Semester 1 or 2 records should appear. Section A gets the lowest available roll at execution. At inspection, rolls 1 and 2 were owned and 3 was the illustrative next value.
6. Record the active Semester 3 placement and the automatic roll for the later progression case. Do not repeat an accepted final submission or reuse an owned Hall Ticket. Preserve the outcome in the existing tracker.

- **Page and navigation** Students > Register Student.
- **Route** `/college/students/register`
- **Objective** Senior entry with Semester 3 electives.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** D02. Existing v1 elective groups available.

| Field or control | Input |
| --- | --- |
| Student | C — use dataset |
| Starting Semester | 3 |
| First attempt CS303 | CS303A-A and CS303B-B |
| CS304 | CS304B-B |
| Corrected CS303 | CS303A-A |

1. Select Semester 3 and inspect the two elective groups. Try selecting two CS303 options along with CS304B-B and Register & Enroll if enabled.
2. Keep only CS303A-A and CS304B-B and submit once.
3. Open Semester Subjects and Activity Timeline.

- **Expected UI and persisted state** Exactly one Semester 3 record exists, with mandatory snapshots and the two requested electives. No Semester 1 or 2 enrollment is fabricated.
- **Negative or boundary** Two CS303 choices violate max 1. A visible validation error or enforced selection limit passes. Any partial profile/enrollment is a failure.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** F02, G03.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### D04 — Required fields, duplicate Hall Ticket and corrected admission

- **Page and navigation** Students > Register Student.
- **Route** `/college/students/register`
- **Objective** Required fields, duplicate Hall Ticket and corrected admission.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** D01 and D03.

| Field or control | Input |
| --- | --- |
| Student | D — use dataset |
| Missing-field attempt | blank Guardian Mobile and Hall Ticket Number |
| Duplicate Hall Ticket | 0026msc001 |
| Invalid Starting Semester | 5 |
| Corrected Hall Ticket | 0026MSC004 |
| Corrected Starting Semester | 1 |

1. Submit Register & Enroll with the two mandatory fields blank. Restore Guardian Mobile and try the case-varied duplicate Hall Ticket.
2. Replace it with 0026MSC004 and try Semester 5. Restore Semester 1 before proceeding. Also clear Batch and check the form prevents submit; reselect MSC26-M67 and T/1.
3. Register & Enroll and reload. Verify T strength is 1/1 and the record is unique.

- **Expected UI and persisted state** Invalid attempts create no D profile or seat. Valid submit creates one ACTIVE enrollment in T and preserves A’s Hall Ticket.
- **Negative or boundary** In this college only MSC-CS is available. Do not invent a second course to force a mismatched dropdown. Invalid reference coverage continues at E02.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G04 and G06.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### D05 — Final-semester senior entry

- **Page and navigation** Students > Register Student.
- **Route** `/college/students/register`
- **Objective** Final-semester senior entry.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** D04.

| Field or control | Input |
| --- | --- |
| Student | E — use dataset |
| Starting Semester | 4 |
| CS403 | CS403A-A |

1. Enter E data, inspect the Semester 4 allocation preview, select CS403A-A and Register & Enroll.
2. Open Academic Placement and Semester Subjects. Verify the pinned curriculum and the senior-entry history.

- **Expected UI and persisted state** One ACTIVE Semester 4 row exists with the chosen elective and systematic CORE/NON_CREDIT allocations. Earlier semester rows are absent.
- **Negative or boundary** Check the preview is refreshed after changing Starting Semester from its default of 1.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G06 completion; keep E active until then.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group D.** Five profiles and five course enrollments exist. B is Admitted, the other four Active. Preserve D and E for terminal cases. Do not use the mixed files if A’s duplicate-ticket control is missing.

## Group E — Bulk Student Registration

### E01 — Download templates and inspect reference data

- **Page and navigation** Students > Bulk Import.
- **Route** `/college/students/import`
- **Objective** Download templates and inspect reference data.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** Groups C and D complete.

| Field or control | Input |
| --- | --- |
| Template formats | XLSX and CSV |
| Reference course | MSC-CS |
| Reference batch | MSC26-M67 |
| Expected Section Codes | A/B/T for main batch |

1. Click XLSX Template and CSV Template. Open both local downloads and compare header positions with the manifest. Inspect the workbook instruction and reference tabs and the page’s Import Rules & College Reference Data.
2. Open Recent Bulk Import Jobs and record existing entries. Identify fixtures by filename and the job ID recorded during your run.

- **Expected UI and persisted state** Both downloads open and contain supported columns. XLSX Hall Ticket input is text formatted and reference data is college scoped.
- **Negative or boundary** The first worksheet is the import data sheet. Historical jobs are not evidence of this run.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** E02.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### E02 — CSV custom mapping and XLSX preview

**Task 06 consolidated acceptance overlay.** Keep the original fixture instructions below as historical evidence. Use these checks against the current College state during the consolidated round.

1. Browse for `M67-Mixed.csv` and check its name, type and size. Remove it and browse for the same file again. Replace it by dropping `M67-Mixed.xlsx`. Each selection is local until **Validate & Preview** is selected. Drop two files, an empty CSV, an unsupported file, and a CSV larger than 5 MiB separately. Expect an actionable rejection and no eligible candidate to confirm.
2. Preview the original CSV with mapping blank and expect **Missing required columns: Full Name \***. Set the Full Name mapping to `Candidate Name` and preview again. Mapping two fields to `Candidate Name` and `candidate-name *` must reject the duplicate source. An absent source header or duplicate canonical column must also be rejected, with the file and entries retained. The authenticated API regression covers malformed JSON, duplicate JSON keys and non-string mapping values.
3. For a synthetic copy only, replace one ISO date with `12/12/2026` or `2026-02-30`. Review the row's date error. Restore `2026-12-12` and validate again. Native XLSX date cells remain supported. Keep Hall Tickets as text, including leading zeros.
4. After a successful preview, replace or remove the file, or change an effective mapping. The current preview and its Import action must disappear. Repeat by replacing the file while validation is pending. An older result may appear later in Import History as a staged job. It must stay separate from the current candidate.
5. Open **Import History → Inspect** and verify the historical job label and ID. Job 4 records 0 valid and 15 invalid. Job 5 records 7 valid and 8 invalid. Use those jobs as evidence only. For a fresh candidate, confirm only after reviewing its own job ID and the current row results. Export the result/error report and check success, failure and skipped outcomes. Reinspect interrupted jobs before Resume. Verify finalized jobs offer no repeat confirmation, then use a fresh preview of the same file to check duplicate protection.
6. Check the existing explicit Section Roll No. values against live capacity. In a controlled copy, leave a valid sectioned row's roll blank and keep another valid explicit roll. Preview reserves neither value. During approved execution, explicit rows run first and automatic rolls use the lowest free number. An optional sectionless row keeps a blank roll. The original CSV expectation of 8 valid / 7 invalid assumes Section B can accept roll 24. With the observed capacity of 20 and the rest of the isolated baseline held constant, the original CSV preview is 7 valid / 8 invalid. Preserve the historical counts for jobs 4 and 5.

- **Page and navigation** Students > Bulk Import > Upload Spreadsheet & Validate.
- **Route** `/college/students/import`
- **Objective** CSV custom mapping and XLSX preview.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** Five individual profiles exist. No acceptance bulk rows have been imported.

| Field or control | Input |
| --- | --- |
| CSV | M67-Mixed.csv |
| CSV Custom Column Mapping under Full Name * | Candidate Name |
| XLSX | M67-Mixed.xlsx |
| Admission Mode | Register & Enroll (ACTIVE + Subjects), for E03 only |

1. Select CSV and Validate & Preview without mapping. Verify the missing full-name header error. Open Custom Column Mapping and enter Candidate Name beside Full Name *. Preview again and record the job ID.
2. Compare CSV rows to the manifest (8 valid, 7 invalid). Check the directory still has five profiles. Leave CSV unconfirmed.
3. Clear the mapping before selecting XLSX. Preview the XLSX and compare 7 valid and 8 invalid, including the numeric Hall Ticket check. Record the XLSX job ID and show the directory is still at five.

- **Expected UI and persisted state** Preview stages job/row metadata but creates zero profiles, operational enrollments or seat usage. Leading zeros remain on text Hall Tickets.
- **Negative or boundary** DBR-06-02. Numeric Excel cell and stored text must yield differing dispositions. Validate before execution.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** E03.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### E03 — Import only valid rows, export and reopen job

- **Page and navigation** Students > Bulk Import > Validation & Execution Preview.
- **Route** `/college/students/import`
- **Objective** Import only valid rows, export and reopen job.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** E02. Open the XLSX job by ID; CSV stays unconfirmed.

| Field or control | Input |
| --- | --- |
| Job | M67-Mixed.xlsx |
| Mode | Register & Enroll (ACTIVE + Subjects) |
| Confirmation | Import 7 Valid Students |

1. Review each row, select mode and click Import 7 Valid Students once. Record imported and skipped totals and terminal job status.
2. Export CSV Report and Export XLSX Report. Reopen the job in Recent Bulk Import Jobs and verify results persist and no confirm action remains.
3. Click View Student Directory and search 000260101. Check the retained leading zeros and open the student’s Semester Subjects.

- **Expected UI and persisted state** Exactly seven students and seven ACTIVE initial enrollments are created. Eight invalid rows create none. Directory count is 12. Report shows row validation and execution states.
- **Negative or boundary** If confirmation times out, reopen the same job first. Resume Interrupted Import is supported only for EXECUTING jobs. Do not intentionally kill the runtime or reconfirm a terminal job.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** E04, F01, G01/G06.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### E04 — Re-upload duplicate and import one corrected row

- **Page and navigation** Students > Bulk Import.
- **Route** `/college/students/import`
- **Objective** Re-upload duplicate and import one corrected row.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** E03 complete.

| Field or control | Input |
| --- | --- |
| Duplicate file | M67-Mixed.xlsx |
| Corrected file | M67-Corrected.csv |
| Correction | Vikram Jain / 0026M67008 |
| Mode | Register Only (ADMITTED) |

1. Re-preview unchanged XLSX. Expect zero valid, 15 invalid and no import action. Check an originally valid row now shows Hall Ticket was already used.
2. Preview M67-Corrected.csv with default mapping, check one valid and no invalid, and select Register Only (ADMITTED). Click the singular-count import action.
3. Reopen job and verify Student Directory contains just one Vikram Jain match and 13 total profiles.

- **Expected UI and persisted state** Seven prior successes are not duplicated. Vikram adds one ADMITTED enrollment, without initial semester allocation. Original XLSX jobs remain historical evidence.
- **Negative or boundary** Same-job replay is covered by terminal controls in E03. A separate upload checks duplicate protection across jobs. Runtime interruption recovery and dependency/resource analysis remain tracked outside browser acceptance.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** F01, G02.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group E.** Eight new profiles bring the total to 13. Vikram is Admitted, seven bulk enrollments are Active. Retain job IDs and reports. Skip downstream cases relying on any missing bulk records.

## Group F — Student Directory and Profile

### F01 — Directory search, filtering and pagination

- **Page and navigation** Students > Student Directory.
- **Route** `/college/students`
- **Objective** Directory search, filtering and pagination.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** E04. 13 profiles under unchanged dataset.

| Field or control | Input |
| --- | --- |
| Search | Anika Sen; captured A Student ID; 000260101; M67-no-match |
| Course | MSC-CS |
| Batch | MSC26-M67 |
| Section | A |
| Lifecycle Status | ACTIVE |

1. Inspect overview and confirm Next and Previous move between pages without repeating rows. Search each exact value separately and reset between trials.
2. Combine MSC-CS + MSC26-M67 + A + ACTIVE. Expect Anika Sen, Meera Iyer, Ishaan Bose, Nila Varma, Dev Mehta and Riya Shah. Reset and verify unsectioned B is visible again.
3. Open A with View Profile. Record that Semester is displayed in placement where available and that the Directory has no Semester filter.

- **Expected UI and persisted state** 13 profiles are pageable at ten per page. Search by name/ID/ticket finds A/A/Ishaan respectively; the no-match search yields empty state. Filters are cumulative.
- **Negative or boundary** Missing standalone Semester filter is a coverage gap if required. Do not substitute a fabricated query parameter.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** F02, G01.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### F02 — Profile tabs, profile edit and Hall Ticket correction

- **Page and navigation** Students > Student Directory > View Profile.
- **Route** `/college/students/{A-profile-id}`
- **Objective** Profile tabs, profile edit and Hall Ticket correction.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** F01; capture A’s original Student ID and placement.

| Field or control | Input |
| --- | --- |
| Profile | Anika Sen |
| Email | m67.anika.updated@example.com |
| Guardian Phone | 2025550181 |
| Duplicate ticket | 0026MSC003 |
| New ticket | 0026MSC001R |
| Reason | Correct synthetic admission register transcription |

1. Inspect Personal & Guardians, Academic Placement, Documents and Activity Timeline. Capture the current enrollment, pinned version, semester and roll before editing.
2. Edit Profile, change only Email and Guardian Phone, and Save Changes. Reopen and compare those fields and captured enrollment details. Verify generated Student ID is read-only.
3. Academic Placement > Correct Hall Ticket. Try the duplicate; then try the new ticket with reason blank. Enter valid new ticket and reason and Confirm Correction.
4. Search 0026MSC001R and inspect timeline. Verify exact full ticket on the profile and no enrollment changes other than the correction.

- **Expected UI and persisted state** Same profile and enrollment IDs. Corrected ticket remains alphanumeric with leading zeros. Profile fields persist independently and the correction is audited.
- **Negative or boundary** Directory search can match substrings. Searching the old prefix alone is insufficient evidence of an old enrollment.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G01, G07.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### F03 — Student document upload, preview, download and remove

- **Page and navigation** Students > Student Directory > View Profile > Documents.
- **Route** `/college/students/{A-profile-id}`
- **Objective** Student document upload, download and remove.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** F02. Use synthetic content only.

| Field or control | Input |
| --- | --- |
| Document type | OTHER |
| File | M67-registration-note.pdf |
| File content | Fictional M67 test record for Anika Sen. No personal documents. |

1. Open Documents from a successfully saved Student Profile or Draft. Use the included synthetic PDF, enter OTHER in Document Type, and select Upload Document. Acknowledge one success popup and verify the file appears under Uploaded Documents.
2. Select View Document. Check the in-app PDF display and Download fallback. Repeat with a synthetic JPEG or PNG, verify it fits in the modal without distortion, and close after opening a preview to check that it does not reappear.
3. Use Download and compare content. Remove only the synthetic test files, then verify the active list and Activity Timeline. Keep any pre-existing document intact.

- **Expected UI and persisted state** The synthetic file belongs to A, downloads intact, and is absent from the active document list after removal. Profile and placement are intact.
- **Negative or boundary** An unsupported extension on a copy must fail or be blocked by the picker. Never use a real identity document.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G07 permission check may reuse A profile URL.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### F04 — Resolve pending elective selection

- **Page and navigation** Students > Student Directory > View Profile > Academic Placement > Semester Subjects.
- **Route** `/college/students/{Leena-profile-id}`
- **Objective** Resolve pending elective selection.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** E03. Leena Roy entered Semester 3 without electives.

| Field or control | Input |
| --- | --- |
| Search | 0026M67004 |
| Invalid selection | CS303A-A only |
| Valid selection | CS303A-A plus CS304B-B |
| Action | Save Elective Selection |

1. Find Leena and open Semester Subjects. Confirm Semester 3 is Pending Selection with mandatory allocations.
2. Try saving only CS303A-A. If the form permits submission expect rejection because CS304 still needs one option.
3. Add CS304B-B, save and reload. Check Semester 3 electives are complete and mandatory subject snapshots persist.

- **Expected UI and persisted state** The existing Semester 3 remains the sole semester row. Only valid elective selections are persisted and the status changes from pending to completed selection.
- **Negative or boundary** Note any transient progress or stale label. Saving a partial selection as complete is a failure.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G03 uses the same course rules.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group F.** A’s ticket ends in 001R, one synthetic document was uploaded and removed, and Leena’s electives are complete. Do not edit operational placement through Edit Profile.

## Group G — Student Lifecycle and Progression

### G01 — Preview and promote Semester 1 to 2

- **Page and navigation** Students > Semester Promotion.
- **Route** `/college/students/promotion`
- **Objective** Preview and promote Semester 1 to 2.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** F02. A and bulk row 2 active in A.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Batch | MSC26-M67 |
| Section (Optional) | A |
| From Semester | 1 |
| Target Academic Year | 2028 |
| Selected | Anika Sen and Ishaan Bose only |
| Promotion Remarks | M67 Semester 2 acceptance |

1. Open promotion and fill the scope. Wait for the automatic preview. Inspect evaluated/eligible/exception totals and verify preview leaves A in Semester 1.
2. Select exactly the two named candidates and use Promote 2 Selected Student(s). Check execution results.
3. Recheck source scope. A and Ishaan no longer qualify in Semester 1. Open A Profile > Academic Placement > Semester Subjects and compare history.

- **Expected UI and persisted state** Both enrollments now point to Semester 2; Semester 1 rows remain PROMOTED in 2026-2027, Semester 2 rows are ACTIVE in 2028, with v1 and eight automatic assignments. Sections, Hall Tickets and Student IDs stay intact.
- **Negative or boundary** M67-OLD should be excluded from active target choices. Repeating the original scope cannot create duplicate Semester 2 rows.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G03, G07.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G02 — Lifecycle overview and activation

- **Page and navigation** Students > Lifecycle Management.
- **Route** `/college/students/lifecycle`
- **Objective** Lifecycle overview and activation.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** D02 and E04.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Batch | MSC26-M67 |
| Lifecycle Status | ADMITTED |
| Search | Rohan Das |
| Target Lifecycle Status | ACTIVE |
| Effective Date | 2026-12-12 |
| Remarks | M67 orientation complete |

1. Inspect summary and filter to ADMITTED. Rohan and Vikram should be findable, using search for Rohan. Open Manage Status and Confirm Transition to ACTIVE.
2. Check Rohan’s profile, then clear the name and compare ADMITTED filter. Leave Vikram admitted as a control.

- **Expected UI and persisted state** Rohan becomes ACTIVE, with initial Semester 1 allocation and no section. Profile remains ACTIVE. Vikram remains ADMITTED. Seat strength counts both before and after.
- **Negative or boundary** Do not infer that profile ACTIVE proves the enrollment was previously ACTIVE. Repeating the ADMITTED action should be unavailable.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G04, G05.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G03 — Promotion with elective validation and historical placement

- **Page and navigation** Students > Semester Promotion; Student Profile > Academic Placement.
- **Route** `/college/students/promotion` / `/college/students/{A-profile-id}`
- **Objective** Promotion with elective validation and historical placement.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** G01. Select only A.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Batch | MSC26-M67 |
| Section | A |
| From Semester | 2 |
| Target Academic Year | 2028 |
| Selection | Anika Sen only |
| Invalid electives | CS303A-A and CS303B-B plus CS304B-B |
| Valid electives | CS303A-A plus CS304B-B |
| Remarks | M67 elective progression |

1. Check the Semester 3 elective preview. Try both CS303 options if selectable, with CS304B-B. Confirm for only A and verify no change if rejected.
2. Refresh the scope and select A again. Keep one option per group and submit. Review results and Academic Placement > Semester Subjects.
3. Compare all three records to the source years and verify the original section and earlier subject allocations survive. Read Meera’s profile as a senior-entry control.

- **Expected UI and persisted state** A has previous Semester 1 PROMOTED in original year and Semester 2 PROMOTED in 2028, plus Semester 3 ACTIVE in 2028 with the two selected electives. Ishaan remains in Semester 2. Meera has only her senior-entry Semester 3 record.
- **Negative or boundary** If an invalid selection fails after an apparent success, record the execution row and check for partial Semester 2/3 writes. A display using current year for historical rows is a DV-06-07 finding.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G07.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G04 — Full section, occupied roll and optional-section transfer

- **Page and navigation** Students > Lifecycle Management > Section.
- **Route** `/college/students/lifecycle`
- **Objective** Full section, occupied roll and optional-section transfer.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** G02. T occupied by Kabir. Rohan is unsectioned.

| Field or control | Input |
| --- | --- |
| Search | Rohan Das |
| Full target | T / 1 |
| Occupied target | A / 1 |
| Valid target | B / 2 |
| Reason for Transfer | M67 tutorial placement |

1. Open Section for Rohan in MSC26-M67. Try full Section T and verify Rohan stays unsectioned.
2. Select B with the given reason and click Confirm Transfer. Reload the lifecycle record and profile and verify the lowest unused roll in B.
3. Select B again and verify the no-change path is rejected without renumbering. Check the current semester section snapshot on Rohan’s enrollment.

- **Expected UI and persisted state** One successful section move, with audit evidence. Batch and curriculum pin stay the same. Section strength moves only on success.
- **Negative or boundary** T is full at one seat. Anika retains A/1 after promotion. History or strength drift is a failure.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G05, G06.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G05 — Add a second enrollment and hold one independently

- **Page and navigation** Students > Student Profile > Academic Placement > Add Course Enrollment; Lifecycle Management.
- **Route** `/college/students/register?studentId={B-profile-id}` / `/college/students/lifecycle`
- **Objective** Add a second enrollment and hold one independently.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** G04. Use Rohan’s existing profile.

| Field or control | Input |
| --- | --- |
| Course | MSC-CS |
| Batch | MSC27-M67 |
| Hall Ticket | 0027MSC002 |
| Admission Date | 2027-02-01 |
| Starting Semester | 1 |
| Section | S |
| Section Roll Number | 2 |
| Hold reason | M67 second-cohort timetable review |
| Reactivate reason | M67 timetable approved |
| Duplicate-batch test ticket | 0026MSC002X |
| Effective Date | 2026-12-12 (hold and reactivate) |

1. Open Add Course Enrollment. First use MSC26-M67 with a fresh Hall Ticket and valid optional placement to check duplicate batch rejection. Restore the stated second-batch data. With Section left blank, check that the second batch requires one. Then choose S and Register & Enroll.
2. Verify one Student ID and two separate Academic Placement cards. In Lifecycle Management filter specifically to MSC27-M67 and set that row ON_HOLD, then ACTIVE. Check both states and refresh the original batch separately.
3. Compare both Hall Tickets, years, section/roll and per-enrollment history. Keep both enrollments active after the case.

- **Expected UI and persisted state** Rohan has one profile with two enrollments; original is ACTIVE in B with its allocated roll. Second uses same local pin but different batch/year/section and ticket. Holding one does not rewrite the other or free its seat.
- **Negative or boundary** Repeated same-batch enrollment is rejected even using a new ticket. If combined directory filters show one enrollment’s ticket next to another’s placement, capture the exact filters for DV-06-08.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G07.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G06 — Discontinue, transfer out, complete and release capacity

- **Page and navigation** Students > Lifecycle Management; Sections > View.
- **Route** `/college/students/lifecycle` / `/college/academic/sections`
- **Objective** Discontinue, transfer out, complete and release capacity.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** G04–G05. Kabir occupies T, Tara starts in Semester 4, and bulk student Sana Ali is available.

| Field or control | Input |
| --- | --- |
| Kabir target | DISCONTINUED / M67 admission withdrawn |
| Sana target | TRANSFERRED / M67 transfer to fictional institution |
| Tara target | COMPLETED / M67 final semester administrative completion |
| Rohan reassignment | T, roll blank / M67 released capacity check |
| Effective Date | 2026-12-12 (all three transitions) |

1. Before terminal actions open Kabir Manage Status and verify COMPLETED is unavailable before Semester 4. Try a terminal transition with blank reason and verify validation. Then discontinue Kabir.
2. Transfer Sana out using her enrollment status action. Complete Tara from Semester 4. For each, inspect profile and timeline, verify no Manage Status or Section action, and check the current semester’s resulting status.
3. Recheck Batch/Section strength. Attempt to transfer Rohan’s main enrollment to T. Verify T goes from 1/1 to 0/1 and stays there because Kabir still owns roll 1. Inspect that T cannot be deleted while used.

- **Expected UI and persisted state** DISCONTINUED and TRANSFERRED set the active semester to WITHDRAWN; COMPLETED closes it as COMPLETED. Terminal records do not count toward seat capacity. The transfer is rejected as roll-exhausted and Rohan retains his previous placement. Profiles and earlier allocations remain recorded.
- **Negative or boundary** Do not use A, C or Ishaan for terminal transitions. No result-entry or grading workflow is required. Student profile status and enrollment lifecycle status may differ.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** G07.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G07 — Role boundaries and supported UI coverage

- **Page and navigation** Students > Student Directory; Lifecycle Management; Semester Promotion.
- **Route** `/college/students` / `/college/students/lifecycle` / `/college/students/promotion`
- **Objective** Role boundaries and supported UI coverage.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`) and an existing authorized second-college account if available.
- **Preconditions** G06. Capture A’s route. Use an existing authorized account for an optional cross-tenant check.

| Field or control | Input |
| --- | --- |
| Owner | qa.acadlytic@example.com |
| Foreign account | existing authorized College 2 owner/admin if available |
| Target | A profile URL from F01 |

1. As owner, inspect timeline and placement for A, B and terminal fixtures. Verify Directory is view-only for row actions, promotion handles individual selection on the bulk page, and terminal rows offer no invalid transition actions.
2. If the owner can sign in as an authorized different college account, open A’s captured URL and check inaccessible/not found. Verify its own student list does not show 0026MSC001R. If credentials are unavailable mark this subcheck BLOCKED.
3. Record uncovered UI actions separately. Do not use guessed API routes, tamper with requests, or create roles.

- **Expected UI and persisted state** Access remains tenant scoped. The owner can open the correct profile and inspect historical records. Foreign tenant sees no profile contents from College 1.
- **Negative or boundary** DBR-06-03 retest covers promotion and lifecycle scope here and G01–G06. Original reproduction details are unavailable in the tracked reports. Unused student-draft deletion has no visible browser control in the inspected pages. Keep that evidence as a coverage gap.
- **PASS** The visible outcomes and reloaded records match the expected state, with the stated validation and no unintended changes.
- **FAIL** An expected action is missing, valid input is rejected, a forbidden operation succeeds, the display disagrees with reloaded data, or an unrelated record changes. Record the precise deviation.
- **Downstream dependency** Final evidence and bug register.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

### G08 — Close the second batch after lifecycle verification

- **Page and navigation** Batches > View > Batch Details, then Students > Register Student.
- **Route** `/college/academic/batches` and `/college/students/register`.
- **Objective** Check closure and historical access after all tests requiring an open second batch.
- **Role** COLLEGE_OWNER (`qa.acadlytic@example.com`).
- **Preconditions** G05 through G07 complete. Rohan's second enrollment and section S are recorded.

| Field or control | Input |
| --- | --- |
| Batch | MSC27-M67 |
| Course in registration | MSC-CS |
| Filter after closure | Closed |

1. Open View on MSC27-M67. Check that Batch Code is locked after operational use. Click Close Batch, then Cancel once. Verify it remains Active.
2. Reopen Close Batch and click Confirm Close Batch. Reload and use the Closed filter. Inspect the pinned curriculum and historical placement without modifying either.
3. Open Register Student and select MSC-CS. Check that MSC27-M67 is absent from the active batch picker and MSC26-M67 remains selectable. Exit without saving.
4. Open Rohan's Academic Placement. Verify both enrollments and their Hall Tickets are still readable.

- **Expected UI and persisted state** MSC27-M67 is Closed, with read-only details. Its Course, year and pin remain assigned. Rohan’s existing enrollment lifecycle remains ACTIVE and retains its semester history. MSC26-M67 remains Active.
- **Negative or boundary** Cancelling must keep the batch Active. Reopening closure is unavailable on an already closed batch. Do not close the main batch.
- **PASS** Closure persists, excludes the batch from new admissions and preserves both existing Rohan enrollments.
- **FAIL** The batch stays selectable for registration, the main batch closes, or enrollment history disappears or is changed.
- **Downstream dependency** Final evidence only.

| Actual Result | PASS/FAIL | Observations |
| --- | --- | --- |
| | | |

**End of Group G.** Thirteen profiles and fourteen enrollments remain after the second Rohan enrollment. Main batch has ten seat-consuming enrollments and the closed second batch retains one enrollment. Kabir is Discontinued, Sana Transferred and Tara Completed. Preserve enrollments and semester history for review.

## Deferred findings and UI scope

See the [finding-to-case matrix](Acadlytic_Module_6.7_Manual_Acceptance_Bug_Register_v1.0.md). Route and control coverage was checked against source. The UI has no separate Semester directory filter, no Academic Year delete/reopen control, no unused Student Draft delete control, and no available separate Enrollments sidebar page. The promotion page supports a one-candidate selection and multi-candidate execution. A dedicated individual-promote action is not exposed there. Check these coverage gaps against approved scope before classifying them as defects. DBR-06-02 and DBR-06-03 are mapped to the requested workflows pending their original reproduction details.

### Reference basis

- [Master Context](../../00-project-overview/ACADLYTIC_MASTER_CONTEXT.md), Phase 06 and catalog closure sections.
- [Approved Phase 06 implementation plan v1.1](../Acadlytic_Phase_06_Consolidated_Implementation_Plan_v1.1.md), BD-06-01–18 baseline, and Module 6.1–6.6 implementation and focused verification reports in the parent directory.
- [Module 6.7 Stage A preparation](../Acadlytic_Module_6.7_Stage_A_Manual_Verification_Preparation_Report_v1.0.md) and [catalog expansion final acceptance](../../academic-catalog-expansion/Acadlytic_Academic_Catalog_Expansion_Stage_06_Final_Publication_and_Acceptance_Report_v1.0.md).
- Frontend route registry and academic/student pages, plus backend academic and student services, request DTOs and spreadsheet parser. The independent original BD decision document was not found in tracked docs. This guide uses the approved plan and module reports for the business rules it exercises.
