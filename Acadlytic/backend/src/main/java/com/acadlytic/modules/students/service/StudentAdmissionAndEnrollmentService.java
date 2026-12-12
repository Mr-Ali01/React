package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentProfileResponse;
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StudentAdmissionAndEnrollmentService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CourseBatchRepository batchRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentLifecycleEventRepository lifecycleEventRepository;
    private final StudentIdGeneratorService studentIdGeneratorService;
    private final HallTicketService hallTicketService;
    private final StudentSubjectAllocationService subjectAllocationService;
    private final StudentProfileMapper profileMapper;
    private final StudentProfileService studentProfileService;
    private final SecurityContextService securityContextService;

    public StudentAdmissionAndEnrollmentService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CourseBatchRepository batchRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            BatchSectionRepository sectionRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentLifecycleEventRepository lifecycleEventRepository,
            StudentIdGeneratorService studentIdGeneratorService,
            HallTicketService hallTicketService,
            StudentSubjectAllocationService subjectAllocationService,
            StudentProfileMapper profileMapper,
            StudentProfileService studentProfileService,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.curriculumRepository = curriculumRepository;
        this.academicYearRepository = academicYearRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.studentIdGeneratorService = studentIdGeneratorService;
        this.hallTicketService = hallTicketService;
        this.subjectAllocationService = subjectAllocationService;
        this.profileMapper = profileMapper;
        this.studentProfileService = studentProfileService;
        this.securityContextService = securityContextService;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentRegistrationResponse submitRegistration(
            StudentRegistrationRequest request,
            HttpServletRequest httpRequest) {
        // Canonical top-down lock order (IG-06-14 / IG-06-23):
        // College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection -> Student -> StudentEnrollment
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        // Unlocked pre-reads only to resolve parent IDs prior to strict-order locking
        CourseBatch batchHint = batchRepository.findByIdAndCollegeId(request.batchId(), collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));
        Long draftStudentHintId = null;
        if (request.draftEnrollmentId() != null) {
            StudentEnrollment draftHint = enrollmentRepository
                    .findByIdAndCollegeId(request.draftEnrollmentId(), collegeId)
                    .orElseThrow(() -> new AppException("DRAFT_ENROLLMENT_NOT_FOUND",
                            "Draft enrollment not found.", HttpStatus.NOT_FOUND));
            draftStudentHintId = draftHint.getStudentId();
        }

        Course course = courseRepository.findByIdAndCollegeIdWithLock(request.courseId(), collegeId)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(batchHint.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum for batch not found.", HttpStatus.NOT_FOUND));

        AcademicYear academicYear = academicYearRepository
                .findByIdAndCollegeIdWithLock(batchHint.getAcademicYearId(), collegeId)
                .orElseThrow(() -> new AppException("ACADEMIC_YEAR_NOT_FOUND",
                        "Admission academic year for batch not found.", HttpStatus.NOT_FOUND));

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(request.batchId(), collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));

        // Revalidate placement relationships under locks
        if (!batch.getCourseId().equals(course.getId())) {
            throw new AppException("BATCH_COURSE_MISMATCH",
                    "Selected batch does not belong to the selected course.", HttpStatus.BAD_REQUEST);
        }
        if (!batch.getCurriculumId().equals(curriculum.getId())
                || !batch.getAcademicYearId().equals(academicYear.getId())) {
            throw new AppException("BATCH_PLACEMENT_CHANGED",
                    "Batch curriculum or academic year changed concurrently. Refresh and retry.",
                    HttpStatus.CONFLICT);
        }

        BatchSection section = null;
        if (request.sectionId() != null) {
            section = sectionRepository.findByIdAndCollegeIdWithLock(request.sectionId(), collegeId)
                    .orElseThrow(() -> new AppException("SECTION_NOT_FOUND", "Section not found.", HttpStatus.NOT_FOUND));
            if (!section.getBatchId().equals(batch.getId())) {
                throw new AppException("SECTION_BATCH_MISMATCH",
                        "Selected section does not belong to the selected batch.", HttpStatus.BAD_REQUEST);
            }
        }

        boolean isFinal = request.mode() != RegistrationMode.SAVE_DRAFT;
        if (isFinal) {
            validateFinalPlacementEligibility(course, batch, curriculum, academicYear, section);
            validateMandatoryFields(request);
        }

        int startingSemesterNumber = request.startingSemesterNumber() != null ? request.startingSemesterNumber() : 1;
        if (startingSemesterNumber < 1 || startingSemesterNumber > curriculum.getDurationSemesters()) {
            throw new AppException("INVALID_STARTING_SEMESTER",
                    "Starting semester must be between 1 and " + curriculum.getDurationSemesters() + ".",
                    HttpStatus.BAD_REQUEST);
        }
        Semester startingSemester = subjectAllocationService.findSemesterByNumber(
                curriculum.getId(), collegeId, startingSemesterNumber);

        // Lock Student before StudentEnrollment (canonical Student -> StudentEnrollment order)
        Long targetStudentId = draftStudentHintId != null ? draftStudentHintId : request.existingStudentId();
        Student student = resolveAndLockStudent(collegeId, targetStudentId, request);

        StudentEnrollment existingDraft = null;
        if (request.draftEnrollmentId() != null) {
            existingDraft = enrollmentRepository
                    .findByIdAndCollegeIdWithLock(request.draftEnrollmentId(), collegeId)
                    .orElseThrow(() -> new AppException("DRAFT_ENROLLMENT_NOT_FOUND",
                            "Draft enrollment not found.", HttpStatus.NOT_FOUND));
            if (student == null || !existingDraft.getStudentId().equals(student.getId())) {
                throw new AppException("DRAFT_STUDENT_MISMATCH",
                        "Draft enrollment does not belong to the specified student.", HttpStatus.BAD_REQUEST);
            }
            if (existingDraft.getLifecycleStatus() != StudentLifecycleStatus.DRAFT) {
                throw new AppException("ENROLLMENT_NOT_DRAFT",
                        "Only DRAFT enrollments can be updated or finalized through this flow.",
                        HttpStatus.CONFLICT);
            }
            if (request.expectedEnrollmentVersion() != null) {
                tenantSupport.verifyExpectedVersion(
                        existingDraft.getVersion(),
                        request.expectedEnrollmentVersion(),
                        "STALE_ENROLLMENT_VERSION",
                        "Draft enrollment was modified concurrently. Refresh and retry.");
            }
        }
        if (student != null) {
            if (request.existingStudentId() != null && existingDraft == null) {
                boolean duplicateBatch = enrollmentRepository
                        .existsByCollegeIdAndStudentIdAndBatchIdAndLifecycleStatusNot(
                                collegeId, student.getId(), batch.getId(), StudentLifecycleStatus.DISCONTINUED);
                if (duplicateBatch) {
                    throw new AppException("DUPLICATE_BATCH_ENROLLMENT",
                            "Student already has an enrollment in this batch.", HttpStatus.CONFLICT);
                }
            }
        } else {
            student = new Student();
            student.setCollegeId(collegeId);
            student.setStatus(StudentStatus.DRAFT);
        }

        applyStudentFields(student, request);

        String normalizedHallTicket;
        if (isFinal) {
            normalizedHallTicket = hallTicketService.validateUniqueForFinalRegistration(
                    collegeId, request.hallTicketNumber(), existingDraft != null ? existingDraft.getId() : null);
            validateCapacityAndRoll(collegeId, batch, section, request.sectionRollNumber(),
                    existingDraft != null ? existingDraft.getId() : null);
            studentIdGeneratorService.ensureStudentCodeForFinalRegistration(student, course, academicYear);
            student.setStatus(StudentStatus.ACTIVE);
        } else {
            normalizedHallTicket = hallTicketService.normalizeHallTicket(request.hallTicketNumber());
            if (normalizedHallTicket != null) {
                hallTicketService.validateUniqueForFinalRegistration(
                        collegeId, normalizedHallTicket, existingDraft != null ? existingDraft.getId() : null);
            }
            if (request.sectionRollNumber() != null) {
                if (section == null) {
                    throw new AppException("SECTION_REQUIRED_FOR_ROLL_NUMBER",
                            "Section must be selected when specifying a section roll number.",
                            HttpStatus.BAD_REQUEST);
                }
                validateRollUniqueness(section, request.sectionRollNumber(),
                        existingDraft != null ? existingDraft.getId() : null);
            }
        }

        Student savedStudent = studentRepository.saveAndFlush(student);

        StudentEnrollment enrollment = existingDraft != null ? existingDraft : new StudentEnrollment();
        enrollment.setCollegeId(collegeId);
        enrollment.setStudentId(savedStudent.getId());
        enrollment.setCourseId(course.getId());
        enrollment.setCurriculumId(curriculum.getId());
        enrollment.setAcademicYearId(academicYear.getId());
        enrollment.setBatchId(batch.getId());
        enrollment.setSectionId(section != null ? section.getId() : null);
        enrollment.setHallTicketNumber(normalizedHallTicket);
        enrollment.setSectionRollNumber(request.sectionRollNumber());
        enrollment.setAdmissionDate(request.admissionDate());
        enrollment.setStartingSemesterNumber(startingSemesterNumber);
        enrollment.setCurrentSemesterNumber(startingSemesterNumber);

        StudentLifecycleStatus targetLifecycle = switch (request.mode()) {
            case SAVE_DRAFT -> StudentLifecycleStatus.DRAFT;
            case REGISTER -> StudentLifecycleStatus.ADMITTED;
            case REGISTER_AND_ENROLL -> StudentLifecycleStatus.ACTIVE;
        };
        enrollment.setLifecycleStatus(targetLifecycle);
        StudentEnrollment savedEnrollment = enrollmentRepository.saveAndFlush(enrollment);

        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();
        recordRegistrationLifecycleEvents(
                collegeId, savedStudent, savedEnrollment, section, request.mode(), actorUserId);

        StudentSemesterEnrollmentResponse semesterResponse = null;
        if (request.mode() == RegistrationMode.REGISTER_AND_ENROLL) {
            semesterResponse = subjectAllocationService.allocateInitialSemesterSubjects(
                    collegeId,
                    savedEnrollment,
                    curriculum,
                    startingSemester,
                    academicYear,
                    section,
                    request.selectedElectiveCurriculumSubjectIds());
        }

        recordAudit(collegeId, savedStudent, savedEnrollment, request.mode(), httpRequest);

        StudentProfileResponse profile = studentProfileService.getStudentProfile(savedStudent.getId());
        StudentEnrollmentSummaryResponse enrollmentSummary = profileMapper.toEnrollmentSummary(savedEnrollment);
        return new StudentRegistrationResponse(profile, enrollmentSummary, semesterResponse);
    }

    private Student resolveAndLockStudent(
            Long collegeId,
            Long targetStudentId,
            StudentRegistrationRequest request) {
        if (targetStudentId == null) {
            return null;
        }
        if (request.draftEnrollmentId() != null && request.existingStudentId() != null
                && !targetStudentId.equals(request.existingStudentId())) {
            throw new AppException("DRAFT_STUDENT_MISMATCH",
                    "Draft enrollment does not belong to the specified student.", HttpStatus.BAD_REQUEST);
        }
        Student student = studentRepository.findByIdAndCollegeIdWithLock(targetStudentId, collegeId)
                .orElseThrow(() -> new AppException("STUDENT_NOT_FOUND",
                        "Student profile not found.", HttpStatus.NOT_FOUND));
        if (request.expectedStudentVersion() != null) {
            tenantSupport.verifyExpectedVersion(
                    student.getVersion(),
                    request.expectedStudentVersion(),
                    "STALE_STUDENT_VERSION",
                    "Student profile was modified concurrently. Refresh and retry.");
        }
        return student;
    }

    private void applyStudentFields(Student student, StudentRegistrationRequest request) {
        student.setFullName(tenantSupport.normalizeRequiredText(request.fullName()));
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        student.setEmail(tenantSupport.normalizeNullableText(request.email()));
        student.setPhone(tenantSupport.normalizeNullableText(request.phone()));
        student.setGuardianName(tenantSupport.normalizeNullableText(request.guardianName()));
        student.setGuardianPhone(tenantSupport.normalizeNullableText(request.guardianPhone()));
        student.setAddressLine(tenantSupport.normalizeNullableText(request.addressLine()));
        student.setUniversityRegistrationNumber(
                tenantSupport.normalizeNullableText(request.universityRegistrationNumber()));
    }

    private void validateFinalPlacementEligibility(
            Course course,
            CourseBatch batch,
            Curriculum curriculum,
            AcademicYear academicYear,
            BatchSection section) {
        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("COURSE_NOT_ACTIVE",
                    "Cannot complete registration for an inactive course.", HttpStatus.CONFLICT);
        }
        if (batch.getStatus() != CourseBatchStatus.ACTIVE) {
            throw new AppException("BATCH_NOT_ACTIVE",
                    "Cannot complete registration in a closed batch.", HttpStatus.CONFLICT);
        }
        if (curriculum.getStatus() != CurriculumStatus.PUBLISHED) {
            throw new AppException("CURRICULUM_NOT_PUBLISHED",
                    "Batch pinned curriculum must be PUBLISHED for student registration.", HttpStatus.CONFLICT);
        }
        if (academicYear.getStatus() != AcademicYearStatus.ACTIVE) {
            throw new AppException("ACADEMIC_YEAR_CLOSED",
                    "Cannot complete registration in a closed academic year.", HttpStatus.CONFLICT);
        }
        if (batch.isSectionRequired() && section == null) {
            throw new AppException("SECTION_REQUIRED",
                    "A section is required for this batch.", HttpStatus.BAD_REQUEST);
        }
        if (section != null && section.getStatus() != BatchSectionStatus.ACTIVE) {
            throw new AppException("SECTION_NOT_ACTIVE",
                    "Selected section is not active.", HttpStatus.CONFLICT);
        }
    }

    private void validateMandatoryFields(StudentRegistrationRequest request) {
        List<String> missing = new ArrayList<>();
        if (request.dateOfBirth() == null) missing.add("dateOfBirth");
        if (request.gender() == null) missing.add("gender");
        if (isBlank(request.email())) missing.add("email");
        if (isBlank(request.phone())) missing.add("phone");
        if (isBlank(request.guardianName())) missing.add("guardianName");
        if (isBlank(request.guardianPhone())) missing.add("guardianPhone");
        if (isBlank(request.addressLine())) missing.add("addressLine");
        if (request.admissionDate() == null) missing.add("admissionDate");
        if (isBlank(request.hallTicketNumber())) missing.add("hallTicketNumber");
        if (!missing.isEmpty()) {
            throw new AppException("REGISTRATION_MANDATORY_FIELDS_MISSING",
                    "Missing mandatory fields for final registration: " + String.join(", ", missing) + ".",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void validateCapacityAndRoll(
            Long collegeId,
            CourseBatch batch,
            BatchSection section,
            Integer sectionRollNumber,
            Long excludeEnrollmentId) {
        long activeBatchCount = batchRepository.countActiveEnrollmentsByBatchId(collegeId, batch.getId());
        if (activeBatchCount >= batch.getIntakeCapacity()) {
            throw new AppException("BATCH_CAPACITY_EXCEEDED",
                    "Batch intake capacity (" + batch.getIntakeCapacity() + ") has been reached.",
                    HttpStatus.CONFLICT);
        }
        if (section != null) {
            long activeSectionCount = sectionRepository.countActiveEnrollmentsBySectionId(collegeId, section.getId());
            if (activeSectionCount >= section.getCapacity()) {
                throw new AppException("SECTION_CAPACITY_EXCEEDED",
                        "Section capacity (" + section.getCapacity() + ") has been reached.",
                        HttpStatus.CONFLICT);
            }
        }
        if (sectionRollNumber != null) {
            if (section == null) {
                throw new AppException("SECTION_REQUIRED_FOR_ROLL_NUMBER",
                        "Section must be selected when specifying a section roll number.",
                        HttpStatus.BAD_REQUEST);
            }
            validateRollUniqueness(section, sectionRollNumber, excludeEnrollmentId);
        }
    }

    private void validateRollUniqueness(
            BatchSection section,
            Integer sectionRollNumber,
            Long excludeEnrollmentId) {
        if (sectionRollNumber < 1 || sectionRollNumber > section.getCapacity()) {
            throw new AppException("INVALID_SECTION_ROLL_NUMBER",
                    "Section roll number must be between 1 and section capacity (" + section.getCapacity() + ").",
                    HttpStatus.BAD_REQUEST);
        }
        boolean exists = excludeEnrollmentId == null
                ? enrollmentRepository.existsBySectionIdAndSectionRollNumber(section.getId(), sectionRollNumber)
                : enrollmentRepository.existsBySectionIdAndSectionRollNumberAndIdNot(
                        section.getId(), sectionRollNumber, excludeEnrollmentId);
        if (exists) {
            throw new AppException("SECTION_ROLL_NUMBER_TAKEN",
                    "Roll number " + sectionRollNumber + " is already assigned in section " + section.getCode() + ".",
                    HttpStatus.CONFLICT);
        }
    }

    private void recordRegistrationLifecycleEvents(
            Long collegeId,
            Student student,
            StudentEnrollment enrollment,
            BatchSection section,
            RegistrationMode mode,
            Long actorUserId) {
        StudentLifecycleEvent primary = new StudentLifecycleEvent();
        primary.setCollegeId(collegeId);
        primary.setStudentId(student.getId());
        primary.setEnrollmentId(enrollment.getId());
        primary.setActorUserId(actorUserId);
        if (mode == RegistrationMode.SAVE_DRAFT) {
            primary.setEventType("DRAFT_SAVED");
            primary.setToValue(StudentLifecycleStatus.DRAFT.name());
            lifecycleEventRepository.save(primary);
            return;
        }
        primary.setEventType("ADMISSION_REGISTERED");
        primary.setToValue(student.getStudentCode());
        lifecycleEventRepository.save(primary);

        if (mode == RegistrationMode.REGISTER_AND_ENROLL) {
            StudentLifecycleEvent enrolled = new StudentLifecycleEvent();
            enrolled.setCollegeId(collegeId);
            enrolled.setStudentId(student.getId());
            enrolled.setEnrollmentId(enrollment.getId());
            enrolled.setEventType("ENROLLED");
            enrolled.setToValue("SEMESTER_" + enrollment.getStartingSemesterNumber());
            if (section != null) {
                enrolled.setToSectionId(section.getId());
                enrolled.setToRollNumber(enrollment.getSectionRollNumber());
            }
            enrolled.setActorUserId(actorUserId);
            lifecycleEventRepository.save(enrolled);
        }
    }

    private void recordAudit(
            Long collegeId,
            Student student,
            StudentEnrollment enrollment,
            RegistrationMode mode,
            HttpServletRequest httpRequest) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("studentId", student.getId());
        metadata.put("studentCode", student.getStudentCode());
        metadata.put("enrollmentId", enrollment.getId());
        metadata.put("batchId", enrollment.getBatchId());
        metadata.put("mode", mode.name());
        AuditEventType eventType = switch (mode) {
            case SAVE_DRAFT -> AuditEventType.STUDENT_DRAFT_SAVED;
            case REGISTER -> AuditEventType.STUDENT_REGISTERED;
            case REGISTER_AND_ENROLL -> AuditEventType.STUDENT_ENROLLED;
        };
        tenantSupport.recordAudit(eventType, collegeId, httpRequest, metadata);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
