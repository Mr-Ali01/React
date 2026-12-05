# Acadlytic — Module 5.2 Final Verification Report v1.1

**Document ID:** `Acadlytic_Module_5.2_Final_Verification_Report_v1.1.md`  
**Date:** `2026-12-05`  
**Baseline:** [Acadlytic_Module_5.2_Implementation_Report_v1.0.md](file:///C:/React/Acadlytic/docs/05-phase/Acadlytic_Module_5.2_Implementation_Report_v1.0.md)  
**Verification Status:** `TARGETED_VERIFICATION_PASSED (5/5 Integration + 3/3 Unit)`  
**Shared Database Cutover:** `NOT_AUTHORIZED / NOT_PERFORMED` (`127.0.0.1:3306/acadlytic` remains at `V12`)  

---

## 1. Scenario-by-Scenario Verification Evidence

| # | Required Verification Scenario | Exact Test Class & Method Name | Verified Assertions & Evidence |
|---|---|---|---|
| **1** | **Returned aggregate version equals committed DB version in a genuinely fresh TX (including child-only mutations & Subject-only snapshot refresh)** | `AcademicSecurityAndConcurrencyIntegrationTest#verifiesAggregateVersionConsistencyStalePublishAndConcurrentVersionAllocation` | Uses `TransactionTemplate` with `PROPAGATION_REQUIRES_NEW` (`readOnly = true`) after `createSemester`, rapid `updateAssignment`, and Subject-only `refreshSnapshots`, asserting `sem.curriculumVersion() == dbAfterSem`, `rapidUpdate.curriculumVersion() == dbAfterRapid`, and `refreshed.version() == dbAfterRefresh`. |
| **2** | **College suspension vs. academic mutation serialization** | `AcademicSecurityAndConcurrencyIntegrationTest#serializesCollegeSuspensionCourseDeactivationAndPublicationVersusStructuralMutation` | 2-thread `ExecutorService` + `CountDownLatch`: Thread 1 acquires `collegeRepository.findByIdWithLock` and commits `CollegeStatus.SUSPENDED`; Thread 2 concurrently calls `courseService.createCourse(...)`, blocks on `College` lock, and rejects with `AppException("COLLEGE_SUSPENDED")`. |
| **3** | **Course deactivation vs. curriculum publication serialization** | `AcademicSecurityAndConcurrencyIntegrationTest#serializesCollegeSuspensionCourseDeactivationAndPublicationVersusStructuralMutation` | 2-thread `CountDownLatch`: Thread 1 locks `Course` via `courseService.updateCourseStatus(..., INACTIVE)` and holds lock; Thread 2 concurrently calls `publishCurriculum(...)`, blocks on `Course` lock, and rejects with `AppException("COURSE_INACTIVE")`. |
| **4** | **Actual concurrent publication vs. structural mutation** | `AcademicSecurityAndConcurrencyIntegrationTest#serializesCollegeSuspensionCourseDeactivationAndPublicationVersusStructuralMutation` | 2-thread `CountDownLatch` in canonical lock order (`College -> Course -> Curriculum`): Thread 1 holds `College` lock and calls `configService.updateAssignment(...)`; Thread 2 concurrently calls `publishCurriculum(..., staleVersion)`, blocks until Thread 1 commits, then rejects with `AppException("STALE_CURRICULUM_VERSION")` leaving `Curriculum` in `DRAFT`. |
| **5** | **Immutable assignment `subjectId` & inactive Subject replacement protection** | `AcademicStructureIntegrationTest#endToEndCourseCurriculumSnapshotClonePublishArchiveAndDeleteLifecycle` & `AcademicSecurityAndConcurrencyIntegrationTest#verifiesAggregateVersionConsistencyStalePublishAndConcurrentVersionAllocation` | `UpdateCurriculumSubjectRequest` omits `subjectId` completely; `updateAssignment` asserts `curriculumSubjectRepository.findByIdAndCollegeId(...).getSubjectId()` remains `subj.id()`; `assignSubject` with `INACTIVE` catalog `Subject` rejects with `AppException("SUBJECT_INACTIVE")`. |
| **6** | **Transactional draft deletion & audit rollback** | `AcademicStructureIntegrationTest#rollsBackDraftDeletionAndAuditOnFailure` | Stale `expectedCurriculumVersion` on `deleteDraftCurriculum` throws `STALE_CURRICULUM_VERSION`, rolling back all deletes (`curriculumRepository.findByIdAndCollegeId` present, `semesterRepository.countByCurriculumIdAndCollegeId == 1L`) and recording zero `ACADEMIC_CURRICULUM_DELETED` audit events. |
| **7** | **Aggregate version advancement exactly once (including rapid consecutive mutations & timestamp precision)** | `AcademicSecurityAndConcurrencyIntegrationTest#verifiesAggregateVersionConsistencyStalePublishAndConcurrentVersionAllocation` | Sequential rapid mutations (`createSemester` -> `assignSubject` -> `updateAssignment` -> `refreshSnapshots`) assert exact `+1` increments per mutation (`draft.version() + 1`, `sem + 1`, `assigned + 1`, `rapidUpdate + 1`) matching fresh-TX MySQL state; `AcademicTenantSupport.touchAndFlushCurriculum` guarantees `updatedAt` advances in memory even within the same millisecond/second. |
| **8** | **Scoped lock exception handling without unintended changes to unrelated modules** | Code inspection of `GlobalExceptionHandler.java` | `handlePessimisticLockFailure` maps `PessimisticLockingFailureException` to `409 LOCK_CONFLICT`; `handleDataIntegrityViolation` translates only `V13` constraint names (`uq_courses_college_code`, `uq_subjects_college_code`, `uq_curricula_course_version`, `uq_semesters_curriculum_number`, `uq_eg_semester_code`, `uq_cs_semester_subject`, `uq_cs_semester_effective_code`), leaving all existing Phase 02–04 constraint mappings and `DATA_CONFLICT` untouched. |

---

## 2. Files Modified During Targeted Verification

- `backend/src/test/java/com/acadlytic/modules/academic/AcademicSecurityAndConcurrencyIntegrationTest.java` — Added `PROPAGATION_REQUIRES_NEW` fresh-TX version assertions, rapid consecutive `+1` checks, `subjectId` immutability assertion, and 2-thread `CountDownLatch` concurrency tests for `publish` vs `updateAssignment`, `Course` deactivation vs `publish`, and `College` suspension vs `createCourse`.
- `backend/src/test/java/com/acadlytic/modules/academic/AcademicStructureIntegrationTest.java` — Added `semesterRepository.countByCurriculumIdAndCollegeId(...) == 1L` rollback assertion.

No production source files, `V1`–`V13` migrations, or `ElectiveFeasibilityValidatorUnitTest.java` were modified.

---

## 3. Actual Execution Results

- **Command Executed (Testcontainers MySQL `8.0.36`, `jdbc:mysql://localhost:62544/acadlytic_test`):**
  `mvn -f backend/pom.xml test "-Dtest=AcademicStructureIntegrationTest,AcademicSecurityAndConcurrencyIntegrationTest"`
- **Result:** **`Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS`**
  - `AcademicSecurityAndConcurrencyIntegrationTest`: **`3/3 PASS`**
  - `AcademicStructureIntegrationTest`: **`2/2 PASS`**
- *(Previously verified unchanged in Module 5.2: `ElectiveFeasibilityValidatorUnitTest`: `3/3 PASS`.)*

---

## 4. Remaining Blockers & Shared Database Protection

- **Remaining Blockers:** **None.**
- **Shared Database Protection:** `V1`–`V13` migration files remain untouched; `FLYWAY_TARGET:12` and fail-closed `V13AcademicStructurePreflightCallback` remain active; `127.0.0.1:3306/acadlytic` was not targeted or modified; Master Context was not modified; Module 5.3 was not started.
