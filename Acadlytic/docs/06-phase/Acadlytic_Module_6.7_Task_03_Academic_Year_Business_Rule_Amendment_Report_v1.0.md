# Acadlytic Module 6.7 — Task 03 Academic Year Business Rule Amendment v1.0

**TASK 03 IMPLEMENTATION COMPLETE — PENDING TECHNICAL REVIEW; MANUAL ACCEPTANCE DEFERRED**

Approved checkpoint `aafd274`. Owner authorization dated 12 December 2026. References: [approved RCA](Acadlytic_Module_6.7_Consolidated_Defect_Investigation_and_Root_Cause_Analysis_Report_v1.0.md), [Task 01](Acadlytic_Module_6.7_Task_01_Student_API_Response_Contract_Correction_Report_v1.0.md), and [Task 02](Acadlytic_Module_6.7_Task_02_Common_Form_Feedback_and_Navigation_Correction_Report_v1.0.md).

## Rule and compatibility

| Decision | Implementation |
| --- | --- |
| BD-06-19A | Create and changed date ranges require End Date on or after the Start Date's calendar anniversary. A start of 2026-10-15 accepts 2027-10-15 and rejects 2027-10-14. |
| BD-06-19B | Update checks both incoming dates against the tenant's persisted, write-locked record after the expected-version and Closed guards. An unchanged short range remains eligible for an otherwise permitted name-only save. Changing either date activates the full duration check. |
| BD-06-19C | Backend `LocalDate.plusYears(1)` and frontend date-only year increment with February 29 fallback accept 2029-02-28 for 2028-02-29. February 27 is invalid. No timezone conversion or fixed 365-day duration is used. |
| BD-06-19D | Existing overlap and duplicate-display-name allowance, case-insensitive code uniqueness, current-year uniqueness and lifecycle rules continue. |

The service retains required-field and chronology validation. An otherwise chronological range shorter than one year returns HTTP 400 with the existing `INVALID_ACADEMIC_YEAR_DATES` code and the calendar-year explanation. The existing V17 chronology constraint, tenant authorization, optimistic version checks, write locks, referenced-year code lock, and audit updates remain in place. No schema migration is needed.

Create keeps End Date disabled until Start Date is available. Both forms show the applicable minimum and flag an entered or retained invalid end date inline; the submit handlers also enforce the range. Changing the start retains the selected end, signals an error if it no longer qualifies, and clears the error when it qualifies again. For an unchanged legacy range the picker accepts the saved end, and a **Restore saved dates** control returns an edited legacy range to its original values. The existing SweetAlert2 acknowledgement, modal close and query refresh paths apply after successful saves. Genuine rejections keep the form open and preserve inputs. The submission lock remains active through acknowledgement.

## Files

| Path | Change |
| --- | --- |
| `backend/src/main/java/com/acadlytic/modules/students/service/AcademicYearService.java` | Validate anniversary on create and only after a real date change on edit. |
| `backend/src/test/java/com/acadlytic/modules/students/AcademicYearIntegrationTest.java` | Seven parameterized boundary cases, an authenticated controller rejection, legacy edit/restoration semantics, and overlap and duplicate-code coverage. Existing version, tenant, Closed and current-year cases still run. |
| `backend/src/test/java/com/acadlytic/modules/students/BatchSectionMentorIntegrationTest.java`, `StudentIdentityAndProfileIntegrationTest.java` | Move service-created year fixtures from the day before the anniversary to the anniversary. The Student Identity test assertion now expects the generator's existing course-and-year collision suffix. Production Student ID behavior was untouched. |
| `frontend/src/pages/academic/AcademicYearsPage.tsx` | Calendar arithmetic, date bounds, inline validation and legacy restore. |
| `frontend/src/test/academic-years.test.tsx` | Picker and typed-value validation, exact anniversary and leap fallback, start-date change, legacy update, error retention and acknowledge-before-close tests. |
| `docs/06-phase/manual-acceptance/` | Update Academic Year sections in the guide, dataset, tracker and DBR-06-01 bug-register mapping. Preserve the historical B02/B03 inputs in a collapsed superseded block. |

## Verification

| Check | Final result |
| --- | --- |
| Maven, isolated MySQL 8.0.36 Testcontainers | **18/18 passed.** Academic Year 12, Batch/Section/Mentor 3, Student Identity/Profile 3. |
| Vitest, Academic Years and form-feedback/navigation only | **22/22 passed.** Academic Years 8, shared form feedback/navigation 14. |
| `npm.cmd run typecheck` | **PASS** after using the repository's supported string API. |
| Vite production build | **PASS**, 2,493 modules transformed. Vite reported a chunk-size warning. |

The backend command selected `AcademicYearIntegrationTest,BatchSectionMentorIntegrationTest,StudentIdentityAndProfileIntegrationTest`. Its first execution passed the 12 Academic Year and three Batch/Section/Mentor tests and exposed a stale Student Identity suffix assertion. The final run passed all three selected suites. Frontend tests were limited to `academic-years.test.tsx` and `form-feedback-navigation.test.tsx`. The final run distinguished legacy guidance text from a validation error and passed. Browser interaction was not executed.

## Persistent verification state

Read-only inspection of `AVCAS-TEST-001` confirmed MySQL 8.4.0, Flyway V17 and 44 base tables. The following records matched the prior accepted snapshot.

| ID / code | Start / End | Status |
| --- | --- | --- |
| 1 / `2026-2027` | 2026-12-11 / 2027-10-24 | Active and current, legacy short range |
| 2 / `2028` | 2027-01-21 / 2028-06-25 | Closed |
| 3 / `M67-OLD` | 2026-12-12 / 2028-01-11 | Active |

Batch `MSC26-M67` still references year ID 3 and Published curriculum ID 2. Two ACTIVE and one ADMITTED enrollments, plus two ACTIVE Semester 1 placements, still reference year ID 3. The test writes used only the disposable Testcontainers database. The persistent database was accessed only by SELECT inside a read-only transaction. No runtime was restarted.

## Deferred consolidated acceptance and open findings

B01–B05 now cover the existing list state, exact anniversary, shorter ranges, overlap, duplicate codes, current restoration, February 28 fallback, and legacy name-only and invalid-change behavior. The new test fixtures require consolidated owner authorization. `2028` stays Closed and `M67-OLD` remains Active and linked to the existing Batch. The existing records must not be recreated. Manual cases remain **NOT_RUN** and are deferred until all six tasks are complete.

Task 01 and Task 02 remain intact. DBR-06-04 stays resolved. The unexplained Section GET 409 and asynchronous listener findings remain open, and Senior Entry requires consolidated owner retest. Proposed **DV-06-11** dependency-audit attribution remains deferred for consolidated technical review. No dependency changes or audit remediation occurred in Task 03.
