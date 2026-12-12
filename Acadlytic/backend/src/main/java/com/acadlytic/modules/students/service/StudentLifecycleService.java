package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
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
import com.acadlytic.modules.students.dto.LifecycleRecordItemResponse;
import com.acadlytic.modules.students.dto.LifecycleSummaryResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.TransferSectionRequest;
import com.acadlytic.modules.students.dto.TransitionLifecycleRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentSemesterEnrollment;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Service
public class StudentLifecycleService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    private final StudentLifecycleEventRepository lifecycleEventRepository;
    private final StudentSubjectAllocationService subjectAllocationService;
    private final StudentProfileMapper profileMapper;
    private final SecurityContextService securityContextService;

    public StudentLifecycleService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentSemesterEnrollmentRepository semesterEnrollmentRepository,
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
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.subjectAllocationService = subjectAllocationService;
        this.profileMapper = profileMapper;
        this.securityContextService = securityContextService;
    }

    @Transactional(readOnly = true)
    public LifecycleSummaryResponse getSummary() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();
        return new LifecycleSummaryResponse(
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.ADMITTED)),
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.ACTIVE)),
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.ON_HOLD)),
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.DISCONTINUED)),
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.TRANSFERRED)),
                enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(collegeId, EnumSet.of(StudentLifecycleStatus.COMPLETED))
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<LifecycleRecordItemResponse> listLifecycleRecords(
            String search,
            Long courseId,
            Long batchId,
            Long sectionId,
            StudentLifecycleStatus lifecycleStatus,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));

        Specification<StudentEnrollment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), collegeId));
            predicates.add(cb.notEqual(root.get("lifecycleStatus"), StudentLifecycleStatus.DRAFT));
            if (courseId != null) predicates.add(cb.equal(root.get("courseId"), courseId));
            if (batchId != null) predicates.add(cb.equal(root.get("batchId"), batchId));
            if (sectionId != null) predicates.add(cb.equal(root.get("sectionId"), sectionId));
            if (lifecycleStatus != null) predicates.add(cb.equal(root.get("lifecycleStatus"), lifecycleStatus));

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Subquery<Long> stuSub = query.subquery(Long.class);
                Root<Student> stuRoot = stuSub.from(Student.class);
                stuSub.select(stuRoot.get("id")).where(
                        cb.equal(stuRoot.get("collegeId"), collegeId),
                        cb.or(
                                cb.like(cb.lower(stuRoot.get("fullName")), pattern),
                                cb.like(cb.lower(cb.coalesce(stuRoot.get("studentCode"), "")), pattern)
                        ));
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("hallTicketNumber"), "")), pattern),
                        root.get("studentId").in(stuSub)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<StudentEnrollment> result = enrollmentRepository.findAll(spec, pageable);
        List<LifecycleRecordItemResponse> items = result.getContent().stream()
                .map(se -> toLifecycleItem(se, collegeId))
                .toList();
        return PageResponse.of(items, result);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentEnrollmentSummaryResponse transitionLifecycle(
            Long enrollmentId,
            TransitionLifecycleRequest request,
            HttpServletRequest httpRequest) {
        // Canonical top-down lock order:
        // College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection -> Student -> StudentEnrollment
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentEnrollment hint = enrollmentRepository.findByIdAndCollegeId(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        Course course = courseRepository.findByIdAndCollegeIdWithLock(hint.getCourseId(), collegeId)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(hint.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum not found.", HttpStatus.NOT_FOUND));

        AcademicYear academicYear = academicYearRepository
                .findByIdAndCollegeIdWithLock(hint.getAcademicYearId(), collegeId)
                .orElseThrow(() -> new AppException("ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.", HttpStatus.NOT_FOUND));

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

        tenantSupport.verifyExpectedVersion(
                enrollment.getVersion(),
                request.expectedEnrollmentVersion(),
                "STALE_ENROLLMENT_VERSION",
                "Enrollment was modified concurrently. Refresh and retry.");

        StudentLifecycleStatus from = enrollment.getLifecycleStatus();
        StudentLifecycleStatus to = request.targetStatus();
        List<StudentLifecycleStatus> allowed = computeAllowedTransitions(from, enrollment.getCurrentSemesterNumber(), curriculum.getDurationSemesters());

        if (!allowed.contains(to)) {
            throw new AppException("INVALID_LIFECYCLE_TRANSITION",
                    "Transition from " + from + " to " + to + " is not permitted.",
                    HttpStatus.CONFLICT);
        }

        String reason = tenantSupport.normalizeNullableText(request.reason());
        if (from != StudentLifecycleStatus.ADMITTED && (reason == null || reason.isBlank())) {
            throw new AppException("LIFECYCLE_REASON_REQUIRED",
                    "A transition reason is required when changing status from " + from + " to " + to + ".",
                    HttpStatus.BAD_REQUEST);
        }

        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();

        if (from == StudentLifecycleStatus.ADMITTED && to == StudentLifecycleStatus.ACTIVE) {
            if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
                throw new AppException("COURSE_NOT_ACTIVE", "Course is not active.", HttpStatus.CONFLICT);
            }
            if (batch.getStatus() != CourseBatchStatus.ACTIVE) {
                throw new AppException("BATCH_NOT_ACTIVE", "Batch is closed.", HttpStatus.CONFLICT);
            }
            if (curriculum.getStatus() != CurriculumStatus.PUBLISHED) {
                throw new AppException("CURRICULUM_NOT_PUBLISHED", "Pinned curriculum is not published.", HttpStatus.CONFLICT);
            }
            if (academicYear.getStatus() != AcademicYearStatus.ACTIVE) {
                throw new AppException("ACADEMIC_YEAR_CLOSED", "Academic year is closed.", HttpStatus.CONFLICT);
            }

            int startSem = enrollment.getStartingSemesterNumber();
            Semester semEntity = subjectAllocationService.findSemesterByNumber(
                    curriculum.getId(), collegeId, startSem);
            if (semesterEnrollmentRepository
                    .findByCollegeIdAndEnrollmentIdAndSemesterNumber(collegeId, enrollment.getId(), startSem)
                    .isEmpty()) {
                subjectAllocationService.allocateInitialSemesterSubjects(
                        collegeId,
                        enrollment,
                        curriculum,
                        semEntity,
                        academicYear,
                        section,
                        request.selectedElectiveCurriculumSubjectIds());
            }
            student.setStatus(StudentStatus.ACTIVE);
            studentRepository.saveAndFlush(student);
        }

        if (to == StudentLifecycleStatus.DISCONTINUED || to == StudentLifecycleStatus.TRANSFERRED || to == StudentLifecycleStatus.COMPLETED) {
            if (to == StudentLifecycleStatus.COMPLETED
                    && enrollment.getCurrentSemesterNumber() < curriculum.getDurationSemesters()) {
                throw new AppException("FINAL_SEMESTER_NOT_REACHED",
                        "Enrollment can only be marked COMPLETED after reaching final curriculum semester ("
                                + curriculum.getDurationSemesters() + ").",
                        HttpStatus.CONFLICT);
            }
            semesterEnrollmentRepository
                    .findByCollegeIdAndEnrollmentIdAndSemesterNumberWithLock(
                            collegeId, enrollment.getId(), enrollment.getCurrentSemesterNumber())
                    .ifPresent(sse -> {
                        if (sse.getStatus() == SemesterEnrollmentStatus.ACTIVE) {
                            sse.setStatus(to == StudentLifecycleStatus.COMPLETED
                                    ? SemesterEnrollmentStatus.COMPLETED
                                    : SemesterEnrollmentStatus.WITHDRAWN);
                            semesterEnrollmentRepository.saveAndFlush(sse);
                        }
                    });
        }

        enrollment.setLifecycleStatus(to);
        StudentEnrollment saved = enrollmentRepository.saveAndFlush(enrollment);

        StudentLifecycleEvent event = new StudentLifecycleEvent();
        event.setCollegeId(collegeId);
        event.setStudentId(student.getId());
        event.setEnrollmentId(saved.getId());
        event.setEventType(from == StudentLifecycleStatus.ADMITTED && to == StudentLifecycleStatus.ACTIVE
                ? "ENROLLED"
                : "LIFECYCLE_STATUS_CHANGED");
        event.setFromValue(from.name());
        event.setToValue(to.name());
        event.setReason(formatReasonWithDate(reason, request.effectiveDate()));
        event.setActorUserId(actorUserId);
        lifecycleEventRepository.save(event);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", student.getId());
        auditMeta.put("enrollmentId", saved.getId());
        auditMeta.put("fromStatus", from.name());
        auditMeta.put("toStatus", to.name());
        tenantSupport.recordAudit(AuditEventType.STUDENT_LIFECYCLE_CHANGED, collegeId, httpRequest, auditMeta);

        return profileMapper.toEnrollmentSummary(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentEnrollmentSummaryResponse transferSection(
            Long enrollmentId,
            TransferSectionRequest request,
            HttpServletRequest httpRequest) {
        // Canonical top-down lock order:
        // College -> Course -> Curriculum -> AcademicYear -> CourseBatch -> BatchSection(s ascending ID) -> Student -> StudentEnrollment
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        StudentEnrollment hint = enrollmentRepository.findByIdAndCollegeId(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        courseRepository.findByIdAndCollegeIdWithLock(hint.getCourseId(), collegeId)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));

        curriculumRepository.findByIdAndCollegeIdWithLock(hint.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum not found.", HttpStatus.NOT_FOUND));

        academicYearRepository.findByIdAndCollegeIdWithLock(hint.getAcademicYearId(), collegeId)
                .orElseThrow(() -> new AppException("ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.", HttpStatus.NOT_FOUND));

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(hint.getBatchId(), collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));

        // Deterministic ascending ID locking when locking both source and target sections
        Long fromSecId = hint.getSectionId();
        Long toSecId = request.targetSectionId();
        BatchSection targetSection = null;

        List<Long> secIdsToLock = new ArrayList<>();
        if (fromSecId != null) secIdsToLock.add(fromSecId);
        if (toSecId != null && !toSecId.equals(fromSecId)) secIdsToLock.add(toSecId);
        secIdsToLock.sort(Long::compareTo);

        for (Long secId : secIdsToLock) {
            BatchSection locked = sectionRepository.findByIdAndCollegeIdWithLock(secId, collegeId)
                    .orElseThrow(() -> new AppException("SECTION_NOT_FOUND", "Section not found.", HttpStatus.NOT_FOUND));
            if (toSecId != null && secId.equals(toSecId)) {
                targetSection = locked;
            }
        }

        Student student = studentRepository.findByIdAndCollegeIdWithLock(hint.getStudentId(), collegeId)
                .orElseThrow(() -> new AppException("STUDENT_NOT_FOUND", "Student not found.", HttpStatus.NOT_FOUND));

        StudentEnrollment enrollment = enrollmentRepository.findByIdAndCollegeIdWithLock(enrollmentId, collegeId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                enrollment.getVersion(),
                request.expectedEnrollmentVersion(),
                "STALE_ENROLLMENT_VERSION",
                "Enrollment was modified concurrently. Refresh and retry.");

        StudentLifecycleStatus status = enrollment.getLifecycleStatus();
        if (status != StudentLifecycleStatus.ADMITTED
                && status != StudentLifecycleStatus.ACTIVE
                && status != StudentLifecycleStatus.ON_HOLD) {
            throw new AppException("SECTION_TRANSFER_NOT_ELIGIBLE",
                    "Section transfer is only permitted for ADMITTED, ACTIVE, or ON_HOLD enrollments.",
                    HttpStatus.CONFLICT);
        }

        if (targetSection == null) {
            if (batch.isSectionRequired()) {
                throw new AppException("SECTION_REQUIRED",
                        "A target section is required because this batch requires sections.",
                        HttpStatus.BAD_REQUEST);
            }
            if (request.newSectionRollNumber() != null) {
                throw new AppException("SECTION_REQUIRED_FOR_ROLL_NUMBER",
                        "Section roll number cannot be set without an assigned section.",
                        HttpStatus.BAD_REQUEST);
            }
        } else {
            if (!targetSection.getBatchId().equals(batch.getId())) {
                throw new AppException("SECTION_BATCH_MISMATCH",
                        "Target section does not belong to the enrollment's batch.",
                        HttpStatus.BAD_REQUEST);
            }
            if (targetSection.getStatus() != BatchSectionStatus.ACTIVE) {
                throw new AppException("SECTION_NOT_ACTIVE",
                        "Target section is not active.", HttpStatus.CONFLICT);
            }
            boolean movingToDifferentSection = !Objects.equals(enrollment.getSectionId(), targetSection.getId());
            if (movingToDifferentSection) {
                long activeSecCount = sectionRepository.countActiveEnrollmentsBySectionId(collegeId, targetSection.getId());
                if (activeSecCount >= targetSection.getCapacity()) {
                    throw new AppException("SECTION_CAPACITY_EXCEEDED",
                            "Target section capacity (" + targetSection.getCapacity() + ") has been reached.",
                            HttpStatus.CONFLICT);
                }
            }
            if (request.newSectionRollNumber() != null) {
                int roll = request.newSectionRollNumber();
                if (roll < 1 || roll > targetSection.getCapacity()) {
                    throw new AppException("INVALID_SECTION_ROLL_NUMBER",
                            "Section roll number must be between 1 and section capacity (" + targetSection.getCapacity() + ").",
                            HttpStatus.BAD_REQUEST);
                }
                if (enrollmentRepository.existsBySectionIdAndSectionRollNumberAndIdNot(
                        targetSection.getId(), roll, enrollment.getId())) {
                    throw new AppException("SECTION_ROLL_NUMBER_TAKEN",
                            "Roll number " + roll + " is already assigned in section " + targetSection.getCode() + ".",
                            HttpStatus.CONFLICT);
                }
            }
        }

        if (Objects.equals(enrollment.getSectionId(), toSecId)
                && Objects.equals(enrollment.getSectionRollNumber(), request.newSectionRollNumber())) {
            throw new AppException("SECTION_UNCHANGED",
                    "Target section and roll number match the current assignment.",
                    HttpStatus.BAD_REQUEST);
        }

        Long previousSectionId = enrollment.getSectionId();
        Integer previousRoll = enrollment.getSectionRollNumber();
        String reason = tenantSupport.normalizeRequiredText(request.reason());

        enrollment.setSectionId(targetSection != null ? targetSection.getId() : null);
        enrollment.setSectionRollNumber(request.newSectionRollNumber());
        StudentEnrollment saved = enrollmentRepository.saveAndFlush(enrollment);

        final BatchSection finalTargetSection = targetSection;
        semesterEnrollmentRepository
                .findByCollegeIdAndEnrollmentIdAndSemesterNumberWithLock(
                        collegeId, saved.getId(), saved.getCurrentSemesterNumber())
                .ifPresent(sse -> {
                    if (sse.getStatus() == SemesterEnrollmentStatus.ACTIVE) {
                        sse.setSectionId(finalTargetSection != null ? finalTargetSection.getId() : null);
                        sse.setSectionCodeSnapshot(finalTargetSection != null ? finalTargetSection.getCode() : null);
                        sse.setSectionNameSnapshot(finalTargetSection != null ? finalTargetSection.getName() : null);
                        sse.setSectionRollNumber(request.newSectionRollNumber());
                        semesterEnrollmentRepository.saveAndFlush(sse);
                    }
                });

        Long actorUserId = securityContextService.requireCurrentPrincipal().getUserId();
        StudentLifecycleEvent event = new StudentLifecycleEvent();
        event.setCollegeId(collegeId);
        event.setStudentId(student.getId());
        event.setEnrollmentId(saved.getId());
        event.setEventType("SECTION_TRANSFERRED");
        event.setFromSectionId(previousSectionId);
        event.setToSectionId(targetSection != null ? targetSection.getId() : null);
        event.setFromRollNumber(previousRoll);
        event.setToRollNumber(request.newSectionRollNumber());
        event.setFromValue(previousSectionId != null ? "SECTION_" + previousSectionId : "UNASSIGNED");
        event.setToValue(targetSection != null ? targetSection.getCode() : "UNASSIGNED");
        event.setReason(reason);
        event.setActorUserId(actorUserId);
        lifecycleEventRepository.save(event);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", student.getId());
        auditMeta.put("enrollmentId", saved.getId());
        auditMeta.put("fromSectionId", previousSectionId);
        auditMeta.put("toSectionId", targetSection != null ? targetSection.getId() : null);
        auditMeta.put("toRollNumber", request.newSectionRollNumber());
        tenantSupport.recordAudit(AuditEventType.STUDENT_SECTION_TRANSFERRED, collegeId, httpRequest, auditMeta);

        return profileMapper.toEnrollmentSummary(saved);
    }

    private LifecycleRecordItemResponse toLifecycleItem(StudentEnrollment se, Long collegeId) {
        Student student = studentRepository.findByIdAndCollegeId(se.getStudentId(), collegeId).orElse(null);
        Course course = courseRepository.findByIdAndCollegeId(se.getCourseId(), collegeId).orElse(null);
        Curriculum curr = curriculumRepository.findByIdAndCollegeId(se.getCurriculumId(), collegeId).orElse(null);
        CourseBatch batch = batchRepository.findByIdAndCollegeId(se.getBatchId(), collegeId).orElse(null);
        BatchSection sec = se.getSectionId() != null
                ? sectionRepository.findByIdAndCollegeId(se.getSectionId(), collegeId).orElse(null)
                : null;
        int duration = curr != null ? curr.getDurationSemesters() : se.getCurrentSemesterNumber();
        return new LifecycleRecordItemResponse(
                se.getId(),
                se.getStudentId(),
                student != null ? student.getStudentCode() : null,
                se.getHallTicketNumber(),
                student != null ? student.getFullName() : "Unknown",
                se.getCourseId(),
                course != null ? course.getCode() : "",
                course != null ? course.getName() : "",
                se.getBatchId(),
                batch != null ? batch.getCode() : "",
                se.getSectionId(),
                sec != null ? sec.getCode() : null,
                se.getSectionRollNumber(),
                se.getCurrentSemesterNumber(),
                duration,
                se.getLifecycleStatus(),
                se.getVersion(),
                se.getUpdatedAt(),
                computeAllowedTransitions(se.getLifecycleStatus(), se.getCurrentSemesterNumber(), duration));
    }

    public static List<StudentLifecycleStatus> computeAllowedTransitions(
            StudentLifecycleStatus current,
            int currentSemesterNumber,
            int durationSemesters) {
        return switch (current) {
            case ADMITTED -> List.of(StudentLifecycleStatus.ACTIVE);
            case ACTIVE -> {
                List<StudentLifecycleStatus> list = new ArrayList<>();
                list.add(StudentLifecycleStatus.ON_HOLD);
                list.add(StudentLifecycleStatus.DISCONTINUED);
                list.add(StudentLifecycleStatus.TRANSFERRED);
                if (currentSemesterNumber >= durationSemesters) {
                    list.add(StudentLifecycleStatus.COMPLETED);
                }
                yield list;
            }
            case ON_HOLD -> List.of(
                    StudentLifecycleStatus.ACTIVE,
                    StudentLifecycleStatus.DISCONTINUED,
                    StudentLifecycleStatus.TRANSFERRED);
            default -> List.of();
        };
    }

    private static String formatReasonWithDate(String reason, java.time.LocalDate effectiveDate) {
        if (reason == null && effectiveDate == null) return null;
        if (effectiveDate == null) return reason;
        if (reason == null) return "Effective: " + effectiveDate;
        return reason + " (Effective: " + effectiveDate + ")";
    }
}
