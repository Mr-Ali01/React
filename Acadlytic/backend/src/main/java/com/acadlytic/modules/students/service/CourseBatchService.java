package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.CourseBatchResponse;
import com.acadlytic.modules.students.dto.CourseBatchSummaryResponse;
import com.acadlytic.modules.students.dto.CourseBatchVersionRequest;
import com.acadlytic.modules.students.dto.CreateCourseBatchRequest;
import com.acadlytic.modules.students.dto.UpdateCourseBatchRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.security.SecurityContextService;
import jakarta.persistence.criteria.Predicate;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class CourseBatchService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final SecurityContextService securityContextService;

    public CourseBatchService(
            AcademicTenantSupport tenantSupport,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.academicYearRepository = academicYearRepository;
        this.securityContextService = securityContextService;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CourseBatchSummaryResponse getSummary() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        long collegeId = college.getId();
        return new CourseBatchSummaryResponse(
                batchRepository.countByCollegeId(collegeId),
                batchRepository.countByCollegeIdAndStatus(collegeId, CourseBatchStatus.ACTIVE),
                batchRepository.countDistinctCoursesByCollegeId(collegeId),
                batchRepository.countActiveEnrollmentsByCollegeId(collegeId)
        );
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<CourseBatchResponse> listBatches(
            String search,
            Long courseId,
            Long academicYearId,
            CourseBatchStatus status,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
        );

        Specification<CourseBatch> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
            if (courseId != null) {
                predicates.add(cb.equal(root.get("courseId"), courseId));
            }
            if (academicYearId != null) {
                predicates.add(cb.equal(root.get("academicYearId"), academicYearId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("code")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<CourseBatch> result = batchRepository.findAll(spec, pageable);
        List<CourseBatchResponse> content = result.getContent().stream()
                .map(this::toResponse)
                .toList();

        return PageResponse.of(content, result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CourseBatchResponse getBatch(Long batchId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        CourseBatch batch = batchRepository.findByIdAndCollegeId(batchId, college.getId())
                .orElseThrow(() -> new AppException(
                        "BATCH_NOT_FOUND",
                        "Course batch not found.",
                        HttpStatus.NOT_FOUND));
        return toResponse(batch);
    }

    /**
     * Strict locking order (IG-06-14):
     * College -> Course -> Curriculum -> AcademicYear.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseBatchResponse createBatch(CreateCourseBatchRequest request, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        Course course = courseRepository.findByIdAndCollegeIdWithLock(request.courseId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "COURSE_NOT_FOUND",
                        "Course not found for this college.",
                        HttpStatus.NOT_FOUND));
        if (course.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException(
                    "COURSE_INACTIVE",
                    "Cannot create a batch for an inactive course.",
                    HttpStatus.CONFLICT);
        }

        Curriculum curriculum = curriculumRepository.findByIdAndCollegeIdWithLock(request.curriculumId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "CURRICULUM_NOT_FOUND",
                        "Curriculum not found for this college.",
                        HttpStatus.NOT_FOUND));
        if (!curriculum.getCourseId().equals(course.getId())) {
            throw new AppException(
                    "CURRICULUM_COURSE_MISMATCH",
                    "Selected curriculum does not belong to the selected course.",
                    HttpStatus.BAD_REQUEST);
        }
        if (curriculum.getStatus() != CurriculumStatus.PUBLISHED) {
            throw new AppException(
                    "CURRICULUM_NOT_PUBLISHED",
                    "Only PUBLISHED curricula can be pinned to a course batch.",
                    HttpStatus.CONFLICT);
        }

        AcademicYear academicYear = academicYearRepository.findByIdAndCollegeIdWithLock(request.academicYearId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found for this college.",
                        HttpStatus.NOT_FOUND));
        if (academicYear.getStatus() != AcademicYearStatus.ACTIVE) {
            throw new AppException(
                    "ACADEMIC_YEAR_CLOSED",
                    "Cannot create a batch under a closed academic year.",
                    HttpStatus.CONFLICT);
        }

        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        if (batchRepository.existsByCollegeIdAndCodeIgnoreCase(collegeId, code)) {
            throw new AppException(
                    "BATCH_CODE_EXISTS",
                    "A batch with code '" + code + "' already exists for this college.",
                    HttpStatus.CONFLICT);
        }

        CourseBatch batch = new CourseBatch();
        batch.setCollegeId(collegeId);
        batch.setCourseId(course.getId());
        batch.setCurriculumId(curriculum.getId());
        batch.setAcademicYearId(academicYear.getId());
        batch.setCode(code);
        batch.setName(name);
        batch.setIntakeCapacity(request.intakeCapacity());
        batch.setSectionRequired(request.sectionRequired());
        batch.setStatus(CourseBatchStatus.ACTIVE);

        CourseBatch saved = batchRepository.saveAndFlush(batch);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("batchId", saved.getId());
        auditMeta.put("code", saved.getCode());
        auditMeta.put("courseId", course.getId());
        auditMeta.put("curriculumId", curriculum.getId());
        auditMeta.put("academicYearId", academicYear.getId());
        tenantSupport.recordAudit(AuditEventType.COURSE_BATCH_CREATED, collegeId, httpRequest, auditMeta);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseBatchResponse updateBatch(
            Long batchId,
            UpdateCourseBatchRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(batchId, collegeId)
                .orElseThrow(() -> new AppException(
                        "BATCH_NOT_FOUND",
                        "Course batch not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                batch.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Course batch was modified by another request. Please refresh and try again."
        );

        if (batch.getStatus() == CourseBatchStatus.CLOSED) {
            throw new AppException(
                    "BATCH_CLOSED",
                    "Closed batches cannot be edited.",
                    HttpStatus.CONFLICT);
        }

        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        boolean hasRefs = batchRepository.hasBatchOperationalReferences(collegeId, batch.getId());
        if (hasRefs && !batch.getCode().equalsIgnoreCase(code)) {
            throw new AppException(
                    "BATCH_CODE_LOCKED",
                    "Batch code cannot be changed after sections or student enrollments reference it.",
                    HttpStatus.CONFLICT);
        }
        if (batchRepository.existsByCollegeIdAndCodeIgnoreCaseAndIdNot(collegeId, code, batch.getId())) {
            throw new AppException(
                    "BATCH_CODE_EXISTS",
                    "A batch with code '" + code + "' already exists for this college.",
                    HttpStatus.CONFLICT);
        }

        long activeEnrollments = batchRepository.countActiveEnrollmentsByBatchId(collegeId, batch.getId());
        int activeSectionCap = sectionRepository.sumActiveCapacityByBatchId(collegeId, batch.getId());
        int minRequiredIntake = (int) Math.max(activeEnrollments, activeSectionCap);
        if (request.intakeCapacity() < minRequiredIntake) {
            throw new AppException(
                    "BATCH_CAPACITY_CONFLICT",
                    "Intake capacity (" + request.intakeCapacity() + ") cannot be less than active enrollments/section capacity (" + minRequiredIntake + ").",
                    HttpStatus.CONFLICT);
        }

        batch.setCode(code);
        batch.setName(name);
        batch.setIntakeCapacity(request.intakeCapacity());
        batch.setSectionRequired(request.sectionRequired());

        CourseBatch saved = batchRepository.saveAndFlush(batch);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("batchId", saved.getId());
        auditMeta.put("code", saved.getCode());
        auditMeta.put("intakeCapacity", saved.getIntakeCapacity());
        tenantSupport.recordAudit(AuditEventType.COURSE_BATCH_UPDATED, collegeId, httpRequest, auditMeta);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CourseBatchResponse closeBatch(
            Long batchId,
            CourseBatchVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(batchId, collegeId)
                .orElseThrow(() -> new AppException(
                        "BATCH_NOT_FOUND",
                        "Course batch not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                batch.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Course batch was modified by another request. Please refresh and try again."
        );

        if (batch.getStatus() == CourseBatchStatus.CLOSED) {
            throw new AppException(
                    "BATCH_ALREADY_CLOSED",
                    "Course batch is already closed.",
                    HttpStatus.CONFLICT);
        }

        batch.setStatus(CourseBatchStatus.CLOSED);
        batch.setClosedAt(Instant.now());
        batch.setClosedByUserId(securityContextService.requireCurrentPrincipal().getUserId());

        CourseBatch saved = batchRepository.saveAndFlush(batch);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("batchId", saved.getId());
        auditMeta.put("code", saved.getCode());
        tenantSupport.recordAudit(AuditEventType.COURSE_BATCH_CLOSED, collegeId, httpRequest, auditMeta);

        return toResponse(saved);
    }

    private CourseBatchResponse toResponse(CourseBatch batch) {
        Long collegeId = batch.getCollegeId();
        Course course = courseRepository.findByIdAndCollegeId(batch.getCourseId(), collegeId).orElse(null);
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(batch.getCurriculumId(), collegeId).orElse(null);
        AcademicYear ay = academicYearRepository.findByIdAndCollegeId(batch.getAcademicYearId(), collegeId).orElse(null);

        long activeSectionCount = sectionRepository.countByBatchIdAndCollegeIdAndStatus(
                batch.getId(), collegeId, BatchSectionStatus.ACTIVE);
        int totalSectionCap = sectionRepository.sumActiveCapacityByBatchId(collegeId, batch.getId());
        long currentStrength = batchRepository.countActiveEnrollmentsByBatchId(collegeId, batch.getId());
        boolean hasRefs = batchRepository.hasBatchOperationalReferences(collegeId, batch.getId());

        return new CourseBatchResponse(
                batch.getId(),
                collegeId,
                batch.getCourseId(),
                course != null ? course.getCode() : "UNKNOWN",
                course != null ? course.getName() : "Unknown Course",
                course != null ? course.getDurationSemesters() : 0,
                batch.getCurriculumId(),
                curriculum != null ? curriculum.getVersionNumber() : 0,
                curriculum != null ? curriculum.getVersionLabel() : "Unknown",
                batch.getAcademicYearId(),
                ay != null ? ay.getCode() : "UNKNOWN",
                ay != null ? ay.getName() : "Unknown Academic Year",
                batch.getCode(),
                batch.getName(),
                batch.getIntakeCapacity(),
                batch.isSectionRequired(),
                activeSectionCount,
                totalSectionCap,
                currentStrength,
                hasRefs,
                batch.getStatus(),
                batch.getClosedAt(),
                batch.getVersion(),
                batch.getCreatedAt(),
                batch.getUpdatedAt()
        );
    }
}
