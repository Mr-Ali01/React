# Acadlytic — Module 6.4 Consolidated Correction and Verification Report v1.1

**Repository:** `C:\React\Acadlytic`  
**Date:** 2026-12-11  
**Baseline:** Module 6.4 Implementation Report v1.0; Flyway V17 active on `localhost:3306/acadlytic`; Modules 6.1–6.3 preserved.

---

## 1. Inspection Findings

1. **IG-06-23 — Lock Acquisition Order Deviation in `StudentAdmissionAndEnrollmentService.submitRegistration`:**
   - `CourseBatchService.createBatch` acquires locks in the canonical order `College -> Course -> Curriculum -> AcademicYear`.
   - `AcademicCurriculumService.reopenToDraft` acquires `College -> Curriculum`.
   - `HallTicketService.correctHallTicket` acquires `College -> Student -> StudentEnrollment`.
   - In v1.0, `StudentAdmissionAndEnrollmentService.submitRegistration` acquired `College -> Course -> CourseBatch -> Curriculum -> AcademicYear -> BatchSection -> StudentEnrollment -> Student`, inverting `CourseBatch` ahead of `Curriculum`/`AcademicYear` and `StudentEnrollment` ahead of `Student`.
2. **IG-06-24 — Shared Admission Engine Contract Verification:**
   - `SAVE_DRAFT`, `REGISTER`, and `REGISTER_AND_ENROLL` semantics, capacity reservation for both `ADMITTED` and `ACTIVE` enrollments (`CourseBatchRepository.countActiveEnrollmentsByBatchId` and `BatchSectionRepository.countActiveEnrollmentsBySectionId` count `('ADMITTED', 'ACTIVE', 'ON_HOLD')`), mandatory Hall Ticket uniqueness validation, pinned `Curriculum` preservation, and immutable `StudentSubjectAllocation` snapshots were verified intact.
   - `StudentIdGeneratorService.generateNextStudentCode` uses `@Transactional(propagation = Propagation.MANDATORY)` inside `submitRegistration`'s transaction, so InnoDB `student_id_sequences` initialization and increments roll back cleanly on admission failure.

---

## 2. Exact Corrections Applied

### 2.1 `StudentAdmissionAndEnrollmentService.java` (IG-06-23)
- Aligned `submitRegistration` to the canonical top-down locking order:
  **`College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection -> Student -> StudentEnrollment`**
- Added unlocked pre-reads (`batchRepository.findByIdAndCollegeId` and `enrollmentRepository.findByIdAndCollegeId`) solely to resolve `curriculumId`, `academicYearId`, and `draftStudentHintId` prior to strict-order pessimistic locking.
- Added post-lock relationship revalidation under locks (`batch.getCourseId().equals(course.getId())`, `batch.getCurriculumId().equals(curriculum.getId())`, `batch.getAcademicYearId().equals(academicYear.getId())`, `section.getBatchId().equals(batch.getId())`, and `existingDraft.getStudentId().equals(student.getId())`).
- Updated `resolveAndLockStudent(Long collegeId, Long targetStudentId, StudentRegistrationRequest request)` so `Student` is locked before `StudentEnrollment`.

### 2.2 `EnrollmentAndSubjectAllocationIntegrationTest.java` (IG-06-23 & IG-06-24)
- Added explicit `StudentIdSequenceRepository` assertions verifying `student_id_sequences` is completely rolled back (empty before and after failed `REGISTER_AND_ENROLL`) and increments cleanly to `1` (`-0001`, zero sequence gap) on subsequent successful finalization.
- Updated capacity-1 concurrency race to test `RegistrationMode.REGISTER` (`ADMITTED`) vs `RegistrationMode.REGISTER_AND_ENROLL` (`ACTIVE`), verifying both modes reserve batch capacity atomically (exactly 1 win, `countActiveEnrollmentsByBatchId == 1`).
- Added concurrent `AcademicCurriculumService.reopenToDraft` vs `StudentAdmissionAndEnrollmentService.submitRegistration` test on a shared `Curriculum` / `CourseBatch`, confirming clean serialization without deadlock (`submitRegistration` succeeds, `reopenToDraft` is rejected with `CURRICULUM_IN_OPERATIONAL_USE`).

---

## 3. Canonical Common Locking Order

Across Phase 06 academic and student services, pessimistic write locks follow:

`College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection -> Student -> StudentEnrollment`

---

## 4. Shared Admission Engine Contract (for Module 6.5 Bulk Import Reuse)

- **Entry point:** `StudentAdmissionAndEnrollmentService.submitRegistration(StudentRegistrationRequest request, HttpServletRequest httpRequest)` (`@Transactional(isolation = Isolation.READ_COMMITTED)`).
- **Modes:**
  - `SAVE_DRAFT`: Creates/updates `Student` (`DRAFT` if new; preserves `ACTIVE` and `studentCode` if existing) and `StudentEnrollment` (`DRAFT`), with `studentCode = null` if new and no `StudentSemesterEnrollment` rows.
  - `REGISTER`: Validates all mandatory fields, Hall Ticket uniqueness, `sectionRequired`, batch/section capacity, and roll number; generates/preserves `studentCode`; sets `Student.status = ACTIVE` and `StudentEnrollment.lifecycleStatus = ADMITTED` (reserving batch/section capacity); no `StudentSemesterEnrollment` rows created.
  - `REGISTER_AND_ENROLL`: Same admission guarantees as `REGISTER`, sets `StudentEnrollment.lifecycleStatus = ACTIVE`, and atomically allocates `StudentSemesterEnrollment` + immutable `StudentSubjectAllocation` snapshots (`AUTO_MANDATORY` and validated `ELECTIVE_SELECTION` or `PENDING_SELECTION`).
- **Rollback Guarantee:** Any validation or allocation failure throws `AppException` and rolls back the entire transaction, including `student_id_sequences`.

---

## 5. Focused Verification Evidence

- Command: `mvn -f backend/pom.xml test "-Dtest=EnrollmentAndSubjectAllocationIntegrationTest"` (MySQL 8.0.36 Testcontainers at Flyway V17)
- Result: **Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS**
- Frontend files were not modified; prior Module 6.4 frontend verification (`4/4` Vitest, `npx tsc -b`, `npm run build`) remains valid.
