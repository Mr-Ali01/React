package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.StudentDirectoryItemResponse;
import com.acadlytic.modules.students.dto.StudentDirectorySummaryResponse;
import com.acadlytic.modules.students.dto.StudentDocumentResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentLifecycleEventResponse;
import com.acadlytic.modules.students.dto.StudentProfileResponse;
import com.acadlytic.modules.students.dto.UpdateStudentProfileRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentDocumentRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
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

@Service
public class StudentProfileService {

    private final AcademicTenantSupport tenantSupport;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentDocumentRepository documentRepository;
    private final StudentLifecycleEventRepository lifecycleEventRepository;
    private final CourseRepository courseRepository;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;
    private final AcademicYearRepository academicYearRepository;
    private final StudentProfileMapper profileMapper;
    private final SecurityContextService securityContextService;

    public StudentProfileService(
            AcademicTenantSupport tenantSupport,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentDocumentRepository documentRepository,
            StudentLifecycleEventRepository lifecycleEventRepository,
            CourseRepository courseRepository,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository,
            AcademicYearRepository academicYearRepository,
            StudentProfileMapper profileMapper,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.documentRepository = documentRepository;
        this.lifecycleEventRepository = lifecycleEventRepository;
        this.courseRepository = courseRepository;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
        this.academicYearRepository = academicYearRepository;
        this.profileMapper = profileMapper;
        this.securityContextService = securityContextService;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StudentDirectorySummaryResponse getSummary() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();
        long total = studentRepository.countByCollegeId(collegeId);
        long active = studentRepository.countByCollegeIdAndStatus(collegeId, StudentStatus.ACTIVE);
        long draft = studentRepository.countByCollegeIdAndStatus(collegeId, StudentStatus.DRAFT);
        long inactive = studentRepository.countByCollegeIdAndStatus(collegeId, StudentStatus.INACTIVE);
        long activeEnrollments = enrollmentRepository.countByCollegeIdAndLifecycleStatusIn(
                collegeId,
                EnumSet.of(StudentLifecycleStatus.ADMITTED, StudentLifecycleStatus.ACTIVE, StudentLifecycleStatus.ON_HOLD));

        return new StudentDirectorySummaryResponse(total, active, draft, inactive, activeEnrollments);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<StudentDirectoryItemResponse> listStudents(
            String search,
            Long courseId,
            Long batchId,
            Long sectionId,
            StudentStatus status,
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
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        Specification<Student> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), collegeId));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (courseId != null || batchId != null || sectionId != null || lifecycleStatus != null) {
                Subquery<Long> sq = query.subquery(Long.class);
                Root<StudentEnrollment> seRoot = sq.from(StudentEnrollment.class);
                List<Predicate> sePreds = new ArrayList<>();
                sePreds.add(cb.equal(seRoot.get("collegeId"), collegeId));
                sePreds.add(cb.equal(seRoot.get("studentId"), root.get("id")));
                if (courseId != null) sePreds.add(cb.equal(seRoot.get("courseId"), courseId));
                if (batchId != null) sePreds.add(cb.equal(seRoot.get("batchId"), batchId));
                if (sectionId != null) sePreds.add(cb.equal(seRoot.get("sectionId"), sectionId));
                if (lifecycleStatus != null) sePreds.add(cb.equal(seRoot.get("lifecycleStatus"), lifecycleStatus));
                sq.select(seRoot.get("studentId")).where(sePreds.toArray(Predicate[]::new));
                predicates.add(root.get("id").in(sq));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Subquery<Long> htSubquery = query.subquery(Long.class);
                Root<StudentEnrollment> seRoot = htSubquery.from(StudentEnrollment.class);
                htSubquery.select(seRoot.get("studentId")).where(
                        cb.equal(seRoot.get("collegeId"), collegeId),
                        cb.like(cb.lower(cb.coalesce(seRoot.get("hallTicketNumber"), "")), pattern)
                );

                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("studentCode"), "")), pattern),
                        root.get("id").in(htSubquery)
                ));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Student> result = studentRepository.findAll(spec, pageable);
        List<StudentDirectoryItemResponse> content = result.getContent().stream()
                .map(s -> toDirectoryItem(s, collegeId, search, courseId, batchId, sectionId, lifecycleStatus))
                .toList();
        return PageResponse.of(content, result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public StudentProfileResponse getStudentProfile(Long studentId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        Student student = studentRepository.findByIdAndCollegeId(studentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "STUDENT_NOT_FOUND",
                        "Student profile not found.",
                        HttpStatus.NOT_FOUND));

        return buildProfileResponse(student);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudentProfileResponse updateStudentProfile(
            Long studentId,
            UpdateStudentProfileRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        Student student = studentRepository.findByIdAndCollegeIdWithLock(studentId, collegeId)
                .orElseThrow(() -> new AppException(
                        "STUDENT_NOT_FOUND",
                        "Student profile not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                student.getVersion(),
                request.expectedVersion(),
                "STALE_STUDENT_VERSION",
                "Student profile was modified by another request. Please refresh and try again."
        );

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

        Student saved = studentRepository.saveAndFlush(student);

        StudentLifecycleEvent evt = new StudentLifecycleEvent();
        evt.setCollegeId(collegeId);
        evt.setStudentId(saved.getId());
        evt.setEventType("PROFILE_UPDATED");
        evt.setReason("Student profile information updated.");
        evt.setActorUserId(securityContextService.requireCurrentPrincipal().getUserId());
        lifecycleEventRepository.saveAndFlush(evt);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("studentId", saved.getId());
        auditMeta.put("studentCode", saved.getStudentCode());
        tenantSupport.recordAudit(AuditEventType.STUDENT_PROFILE_UPDATED, collegeId, httpRequest, auditMeta);

        return buildProfileResponse(saved);
    }

    private StudentDirectoryItemResponse toDirectoryItem(
            Student student,
            Long collegeId,
            String search,
            Long courseId,
            Long batchId,
            Long sectionId,
            StudentLifecycleStatus lifecycleStatus) {
        List<StudentEnrollment> enrollments = enrollmentRepository
                .findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(collegeId, student.getId());
        StudentEnrollment primary = selectDeterministicDirectoryEnrollment(
                enrollments, search, courseId, batchId, sectionId, lifecycleStatus);

        Course course = primary != null
                ? courseRepository.findByIdAndCollegeId(primary.getCourseId(), collegeId).orElse(null)
                : null;
        CourseBatch batch = primary != null
                ? batchRepository.findByIdAndCollegeId(primary.getBatchId(), collegeId).orElse(null)
                : null;
        BatchSection section = primary != null && primary.getSectionId() != null
                ? sectionRepository.findByIdAndCollegeId(primary.getSectionId(), collegeId).orElse(null)
                : null;
        AcademicYear ay = primary != null
                ? academicYearRepository.findByIdAndCollegeId(primary.getAcademicYearId(), collegeId).orElse(null)
                : null;

        return new StudentDirectoryItemResponse(
                student.getId(),
                student.getStudentCode(),
                primary != null ? primary.getHallTicketNumber() : null,
                student.getFullName(),
                student.getEmail(),
                student.getPhone(),
                student.getStatus(),
                primary != null ? primary.getId() : null,
                course != null ? course.getCode() : null,
                course != null ? course.getName() : null,
                batch != null ? batch.getCode() : null,
                section != null ? section.getCode() : null,
                ay != null ? ay.getCode() : null,
                primary != null ? primary.getCurrentSemesterNumber() : null,
                primary != null ? primary.getLifecycleStatus() : null
        );
    }

    private static StudentEnrollment selectDeterministicDirectoryEnrollment(
            List<StudentEnrollment> enrollments,
            String search,
            Long courseId,
            Long batchId,
            Long sectionId,
            StudentLifecycleStatus lifecycleStatus) {
        if (enrollments == null || enrollments.isEmpty()) {
            return null;
        }
        String normalizedSearch = (search != null && !search.isBlank())
                ? search.trim().toLowerCase(Locale.ROOT)
                : null;
        return enrollments.stream()
                .filter(se -> (courseId == null || courseId.equals(se.getCourseId()))
                        && (batchId == null || batchId.equals(se.getBatchId()))
                        && (sectionId == null || sectionId.equals(se.getSectionId()))
                        && (lifecycleStatus == null || lifecycleStatus == se.getLifecycleStatus())
                        && (normalizedSearch == null
                                || (se.getHallTicketNumber() != null
                                        && se.getHallTicketNumber().toLowerCase(Locale.ROOT).contains(normalizedSearch))))
                .findFirst()
                .or(() -> enrollments.stream()
                        .filter(se -> (courseId == null || courseId.equals(se.getCourseId()))
                                && (batchId == null || batchId.equals(se.getBatchId()))
                                && (sectionId == null || sectionId.equals(se.getSectionId()))
                                && (lifecycleStatus == null || lifecycleStatus == se.getLifecycleStatus()))
                        .findFirst())
                .orElseGet(enrollments::getFirst);
    }

    private StudentProfileResponse buildProfileResponse(Student student) {
        Long collegeId = student.getCollegeId();
        List<StudentEnrollmentSummaryResponse> enrollments = enrollmentRepository
                .findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(collegeId, student.getId())
                .stream()
                .map(profileMapper::toEnrollmentSummary)
                .toList();
        List<StudentDocumentResponse> docs = documentRepository
                .findByCollegeIdAndStudentIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(collegeId, student.getId())
                .stream()
                .map(profileMapper::toDocumentResponse)
                .toList();
        List<StudentLifecycleEventResponse> events = lifecycleEventRepository
                .findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(collegeId, student.getId())
                .stream()
                .map(profileMapper::toLifecycleEventResponse)
                .toList();

        return new StudentProfileResponse(
                student.getId(),
                collegeId,
                student.getStudentCode(),
                student.getFullName(),
                student.getDateOfBirth(),
                student.getGender(),
                student.getEmail(),
                student.getPhone(),
                student.getGuardianName(),
                student.getGuardianPhone(),
                student.getAddressLine(),
                student.getUniversityRegistrationNumber(),
                student.getStatus(),
                student.getVersion(),
                student.getCreatedAt(),
                student.getUpdatedAt(),
                enrollments,
                docs,
                events
        );
    }
}
