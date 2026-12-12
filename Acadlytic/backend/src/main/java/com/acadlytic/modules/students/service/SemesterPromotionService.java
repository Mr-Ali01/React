package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.PromoteSemesterRequest;
import com.acadlytic.modules.students.dto.PromoteSemesterResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentSemesterEnrollment;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentSubjectAllocationRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class SemesterPromotionService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    private final StudentSubjectAllocationRepository subjectAllocationRepository;
    private final StudentLifecycleEventRepository lifecycleEventRepository;
    private final StudentSubjectAllocationService subjectAllocationService;
    private final StudentProfileMapper profileMapper;
    private final SecurityContextService securityContextService;

    public SemesterPromotionService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentSemesterEnrollmentRepository semesterEnrollmentRepository,
            StudentSubjectAllocationRepository subjectAllocationRepository,
            StudentLifecycleEventRepository lifecycleEventRepository,
            StudentSubjectAllocationService subjectAllocationService,
            StudentProfileMapper profileMapper,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.academicYearRepository = academicYearRepository;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.semesterEnrollmentRepository = semesterEnrollmentRepository;
        this.subjectAllocationRepository = subjectAllocationRepository;
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.subjectAllocationService = subjectAllocationService;
        this.profileMapper = profileMapper;
        this.securityContextService = securityContextService;
    }

    /**
     * Promotes a single enrollment to the next semester in its pinned curriculum.
     * Uses REQUIRES_NEW so both individual calls and bulk promotion loops execute
     * each student in an independent, atomic database transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED)
    public PromoteSemesterResponse promoteIndividual(
            Long enrollmentId,
            PromoteSemesterRequest request,
            HttpServletRequest httpRequest) {
        // Canonical top-down lock order:
        // College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection -> Student -> StudentEnrollment
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentEnrollment hint = enrollmentRepository.findByIdAndCollegeId(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        courseRepository.findByIdAndCollegeIdWithLock(hint.getCourseId(), collegeId)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(hint.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum not found.", HttpStatus.NOT_FOUND));

        AcademicYear targetAcademicYear = academicYearRepository
                .findByIdAndCollegeIdWithLock(request.targetAcademicYearId(), collegeId)
                .orElseThrow(() -> new AppException("ACADEMIC_YEAR_NOT_FOUND",
                        "Target academic year not found.", HttpStatus.NOT_FOUND));

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(hint.getBatchId(), collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));

        BatchSection section = null;
        if (hint.getSectionId() != null) {
            section = sectionRepository.findByIdAndCollegeIdWithLock(hint.getSectionId(), collegeId)
                    .orElseThrow(() -> new AppException("SECTION_NOT_FOUND", "Section not found.", HttpStatus.NOT_FOUND));
        }

        Student student = studentRepository.findByIdAndCollegeIdWithLock(hint.getStudentId(), collegeId)
                .orElseThrow(() -> new AppException("STUDENT_NOT_FOUND", "Student not found.", HttpStatus.NOT_FOUND));

        StudentEnrollment enrollment = enrollmentRepository.findByIdAndCollegeIdWithLock(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        // Revalidate placement and eligibility under locks
        if (!enrollment.getCourseId().equals(hint.getCourseId())
                || !enrollment.getCurriculumId().equals(curriculum.getId())
                || !enrollment.getBatchId().equals(batch.getId())) {
            throw new AppException("ENROLLMENT_PLACEMENT_CHANGED",
                    "Enrollment placement changed concurrently. Refresh and retry.", HttpStatus.CONFLICT);
        }
        if (section != null && !section.getId().equals(enrollment.getSectionId())) {
            throw new AppException("ENROLLMENT_SECTION_CHANGED",
                    "Enrollment section changed concurrently. Refresh and retry.", HttpStatus.CONFLICT);
        }

        tenantSupport.verifyExpectedVersion(
                enrollment.getVersion(),
                request.expectedEnrollmentVersion(),
                "STALE_ENROLLMENT_VERSION",
                "Enrollment was modified concurrently. Refresh and retry.");

        if (enrollment.getLifecycleStatus() != StudentLifecycleStatus.ACTIVE) {
            throw new AppException("ENROLLMENT_NOT_ELIGIBLE_FOR_PROMOTION",
                    "Only ACTIVE enrollments can be promoted (current status: "
                            + enrollment.getLifecycleStatus() + ").",
                    HttpStatus.CONFLICT);
        }

        int currentSem = enrollment.getCurrentSemesterNumber();
        if (currentSem != request.expectedCurrentSemester()) {
            throw new AppException("SEMESTER_MISMATCH",
                    "Expected current semester " + request.expectedCurrentSemester()
                            + ", but enrollment is currently in semester " + currentSem + ".",
                    HttpStatus.CONFLICT);
        }

        if (targetAcademicYear.getStatus() != AcademicYearStatus.ACTIVE) {
            throw new AppException("ACADEMIC_YEAR_CLOSED",
                    "Target academic year '" + targetAcademicYear.getCode() + "' is closed.",
                    HttpStatus.CONFLICT);
        }

        int nextSem = currentSem + 1;
        if (nextSem > curriculum.getDurationSemesters()) {
            throw new AppException("FINAL_SEMESTER_REACHED",
                    "Student is already in the final semester (" + currentSem + ") of the pinned curriculum.",
                    HttpStatus.CONFLICT);
        }

        StudentSemesterEnrollment currentSse = semesterEnrollmentRepository
                .findByCollegeIdAndEnrollmentIdAndSemesterNumberWithLock(collegeId, enrollmentId, currentSem)
                .orElseThrow(() -> new AppException("CURRENT_SEMESTER_ENROLLMENT_NOT_FOUND",
                        "Active semester enrollment record for semester " + currentSem + " not found.",
                        HttpStatus.CONFLICT));

        if (currentSse.getStatus() != SemesterEnrollmentStatus.ACTIVE) {
            throw new AppException("CURRENT_SEMESTER_NOT_ACTIVE",
                    "Current semester enrollment is not ACTIVE (status: " + currentSse.getStatus() + ").",
                    HttpStatus.CONFLICT);
        }

        AcademicYear currentSemYear = academicYearRepository
                .findByIdAndCollegeId(currentSse.getAcademicYearId(), collegeId)
                .orElse(null);
        if (currentSemYear != null && targetAcademicYear.getEndDate().isBefore(currentSemYear.getStartDate())) {
            throw new AppException("INVALID_TARGET_ACADEMIC_YEAR",
                    "Target academic year cannot precede the current semester's academic year.",
                    HttpStatus.BAD_REQUEST);
        }

        if (semesterEnrollmentRepository
                .findByCollegeIdAndEnrollmentIdAndSemesterNumber(collegeId, enrollmentId, nextSem)
                .isPresent()) {
            throw new AppException("DUPLICATE_SEMESTER_PROMOTION",
                    "Semester " + nextSem + " enrollment already exists for this student.",
                    HttpStatus.CONFLICT);
        }

        Semester targetCurriculumSemester = subjectAllocationService.findSemesterByNumber(
                curriculum.getId(), collegeId, nextSem);

        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();
        currentSse.setStatus(SemesterEnrollmentStatus.PROMOTED);
        currentSse.setPromotedAt(Instant.now());
        currentSse.setPromotedByUserId(actorUserId);
        StudentSemesterEnrollment savedPrevious = semesterEnrollmentRepository.saveAndFlush(currentSse);

        enrollment.setCurrentSemesterNumber(nextSem);
        StudentEnrollment savedEnrollment = enrollmentRepository.saveAndFlush(enrollment);

        StudentSemesterEnrollmentResponse newSemesterResponse = subjectAllocationService
                .allocateInitialSemesterSubjects(
                        collegeId,
                        savedEnrollment,
                        curriculum,
                        targetCurriculumSemester,
                        targetAcademicYear,
                        section,
                        request.selectedElectiveCurriculumSubjectIds());

        StudentLifecycleEvent event = new StudentLifecycleEvent();
        event.setCollegeId(collegeId);
        event.setStudentId(student.getId());
        event.setEnrollmentId(savedEnrollment.getId());
        event.setEventType("SEMESTER_PROMOTED");
        event.setFromValue("SEMESTER_" + currentSem);
        event.setToValue("SEMESTER_" + nextSem + " (" + targetAcademicYear.getCode() + ")");
        event.setReason(tenantSupport.normalizeNullableText(request.remarks()));
        event.setActorUserId(actorUserId);
        lifecycleEventRepository.save(event);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", student.getId());
        auditMeta.put("enrollmentId", savedEnrollment.getId());
        auditMeta.put("fromSemester", currentSem);
        auditMeta.put("toSemester", nextSem);
        auditMeta.put("targetAcademicYearId", targetAcademicYear.getId());
        tenantSupport.recordAudit(AuditEventType.STUDENT_SEMESTER_PROMOTED, collegeId, httpRequest, auditMeta);

        StudentEnrollmentSummaryResponse summary = profileMapper.toEnrollmentSummary(savedEnrollment);
        StudentSemesterEnrollmentResponse prevResponse = subjectAllocationService.toSemesterResponse(
                savedPrevious,
                subjectAllocationRepository.findByCollegeIdAndSemesterEnrollmentIdOrderByIdAsc(
                        collegeId, savedPrevious.getId()));
        return new PromoteSemesterResponse(summary, prevResponse, newSemesterResponse);
    }
}
