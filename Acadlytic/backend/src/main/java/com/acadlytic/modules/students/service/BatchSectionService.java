package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.BatchSectionResponse;
import com.acadlytic.modules.students.dto.CreateBatchSectionRequest;
import com.acadlytic.modules.students.dto.SectionMentorAllocationResponse;
import com.acadlytic.modules.students.dto.UpdateBatchSectionRequest;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.Mentor;
import com.acadlytic.modules.students.entity.MentorAllocationStatus;
import com.acadlytic.modules.students.entity.SectionMentorAllocation;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.MentorRepository;
import com.acadlytic.modules.students.repository.SectionMentorAllocationRepository;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class BatchSectionService {

    private final AcademicTenantSupport tenantSupport;
    private final BatchSectionRepository sectionRepository;
    private final CourseBatchRepository batchRepository;
    private final CourseRepository courseRepository;
    private final SectionMentorAllocationRepository allocationRepository;
    private final MentorRepository mentorRepository;

    public BatchSectionService(
            AcademicTenantSupport tenantSupport,
            BatchSectionRepository sectionRepository,
            CourseBatchRepository batchRepository,
            CourseRepository courseRepository,
            SectionMentorAllocationRepository allocationRepository,
            MentorRepository mentorRepository) {
        this.tenantSupport = tenantSupport;
        this.sectionRepository = sectionRepository;
        this.batchRepository = batchRepository;
        this.courseRepository = courseRepository;
        this.allocationRepository = allocationRepository;
        this.mentorRepository = mentorRepository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<BatchSectionResponse> listSections(
            Long batchId,
            String search,
            BatchSectionStatus status,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.asc("code"), Sort.Order.asc("id"))
        );

        Specification<BatchSection> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
            if (batchId != null) {
                predicates.add(cb.equal(root.get("batchId"), batchId));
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

        Page<BatchSection> result = sectionRepository.findAll(spec, pageable);
        List<BatchSectionResponse> content = result.getContent().stream()
                .map(this::toResponse)
                .toList();
        return PageResponse.of(content, result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public BatchSectionResponse getSection(Long sectionId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        BatchSection section = sectionRepository.findByIdAndCollegeId(sectionId, college.getId())
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));
        return toResponse(section);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BatchSectionResponse createSection(
            Long batchId,
            CreateBatchSectionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(batchId, collegeId)
                .orElseThrow(() -> new AppException(
                        "BATCH_NOT_FOUND",
                        "Course batch not found.",
                        HttpStatus.NOT_FOUND));
        if (batch.getStatus() == CourseBatchStatus.CLOSED) {
            throw new AppException(
                    "BATCH_CLOSED",
                    "Cannot add sections to a closed batch.",
                    HttpStatus.CONFLICT);
        }

        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        if (sectionRepository.existsByBatchIdAndCodeIgnoreCase(batch.getId(), code)) {
            throw new AppException(
                    "SECTION_CODE_EXISTS",
                    "A section with code '" + code + "' already exists in this batch.",
                    HttpStatus.CONFLICT);
        }

        int currentActiveCapacity = sectionRepository.sumActiveCapacityByBatchId(collegeId, batch.getId());
        if (currentActiveCapacity + request.capacity() > batch.getIntakeCapacity()) {
            throw new AppException(
                    "SECTION_CAPACITY_EXCEEDS_BATCH_INTAKE",
                    "Total active section capacity (" + (currentActiveCapacity + request.capacity())
                            + ") exceeds batch intake capacity (" + batch.getIntakeCapacity() + ").",
                    HttpStatus.CONFLICT);
        }

        BatchSection section = new BatchSection();
        section.setCollegeId(collegeId);
        section.setBatchId(batch.getId());
        section.setCode(code);
        section.setName(name);
        section.setCapacity(request.capacity());
        section.setStatus(BatchSectionStatus.ACTIVE);

        BatchSection saved = sectionRepository.saveAndFlush(section);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("sectionId", saved.getId());
        auditMeta.put("batchId", batch.getId());
        auditMeta.put("code", saved.getCode());
        auditMeta.put("capacity", saved.getCapacity());
        tenantSupport.recordAudit(AuditEventType.BATCH_SECTION_CREATED, collegeId, httpRequest, auditMeta);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BatchSectionResponse updateSection(
            Long sectionId,
            UpdateBatchSectionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        BatchSection existing = sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));

        CourseBatch batch = batchRepository.findByIdAndCollegeIdWithLock(existing.getBatchId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "BATCH_NOT_FOUND",
                        "Parent batch not found.",
                        HttpStatus.NOT_FOUND));
        BatchSection section = sectionRepository.findByIdAndCollegeIdWithLock(sectionId, collegeId)
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                section.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Section was modified by another request. Please refresh and try again."
        );

        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        if (sectionRepository.existsByBatchIdAndCodeIgnoreCaseAndIdNot(batch.getId(), code, section.getId())) {
            throw new AppException(
                    "SECTION_CODE_EXISTS",
                    "A section with code '" + code + "' already exists in this batch.",
                    HttpStatus.CONFLICT);
        }

        long activeEnrollments = sectionRepository.countActiveEnrollmentsBySectionId(collegeId, section.getId());
        int maxMentorRollEnd = allocationRepository.findMaxActiveRollEnd(collegeId, section.getId());
        int maxStudentRoll = sectionRepository.findMaxOwnedRollNumberBySectionId(collegeId, section.getId());
        int minAllowedCapacity = (int) Math.max(activeEnrollments, Math.max(maxMentorRollEnd, maxStudentRoll));
        if (request.capacity() < minAllowedCapacity) {
            throw new AppException(
                    "SECTION_CAPACITY_CONFLICT",
                    "Section capacity (" + request.capacity() + ") cannot be below active enrollments, owned roll numbers, or mentor roll range (" + minAllowedCapacity + ").",
                    HttpStatus.CONFLICT);
        }

        if (request.status() == BatchSectionStatus.INACTIVE && activeEnrollments > 0) {
            throw new AppException(
                    "SECTION_HAS_ACTIVE_STUDENTS",
                    "Cannot deactivate a section that currently has active enrolled students.",
                    HttpStatus.CONFLICT);
        }

        if (request.status() == BatchSectionStatus.ACTIVE) {
            int otherActiveCap = sectionRepository.sumActiveCapacityByBatchIdExcluding(collegeId, batch.getId(), section.getId());
            if (otherActiveCap + request.capacity() > batch.getIntakeCapacity()) {
                throw new AppException(
                        "SECTION_CAPACITY_EXCEEDS_BATCH_INTAKE",
                        "Total active section capacity (" + (otherActiveCap + request.capacity())
                                + ") exceeds batch intake capacity (" + batch.getIntakeCapacity() + ").",
                        HttpStatus.CONFLICT);
            }
        }

        section.setCode(code);
        section.setName(name);
        section.setCapacity(request.capacity());
        section.setStatus(request.status());

        BatchSection saved = sectionRepository.saveAndFlush(section);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("sectionId", saved.getId());
        auditMeta.put("batchId", batch.getId());
        auditMeta.put("capacity", saved.getCapacity());
        auditMeta.put("status", saved.getStatus().name());
        tenantSupport.recordAudit(AuditEventType.BATCH_SECTION_UPDATED, collegeId, httpRequest, auditMeta);

        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteSection(Long sectionId, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        BatchSection section = sectionRepository.findByIdAndCollegeIdWithLock(sectionId, collegeId)
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));

        if (sectionRepository.hasOperationalReferences(collegeId, section.getId())) {
            throw new AppException(
                    "SECTION_IN_OPERATIONAL_USE",
                    "Section has student or mentor allocation history and cannot be deleted. Deactivate it instead.",
                    HttpStatus.CONFLICT);
        }

        sectionRepository.delete(section);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("sectionId", sectionId);
        auditMeta.put("batchId", section.getBatchId());
        auditMeta.put("code", section.getCode());
        tenantSupport.recordAudit(AuditEventType.BATCH_SECTION_DELETED, collegeId, httpRequest, auditMeta);
    }

    private BatchSectionResponse toResponse(BatchSection section) {
        Long collegeId = section.getCollegeId();
        CourseBatch batch = batchRepository.findByIdAndCollegeId(section.getBatchId(), collegeId).orElse(null);
        Course course = batch != null
                ? courseRepository.findByIdAndCollegeId(batch.getCourseId(), collegeId).orElse(null)
                : null;
        long currentStrength = sectionRepository.countActiveEnrollmentsBySectionId(collegeId, section.getId());
        boolean hasRefs = sectionRepository.hasOperationalReferences(collegeId, section.getId());

        List<SectionMentorAllocationResponse> activeMentors = allocationRepository
                .findBySectionIdAndCollegeIdAndStatusOrderByRollStartAsc(
                        section.getId(), collegeId, MentorAllocationStatus.ACTIVE)
                .stream()
                .map(alloc -> toAllocationResponse(alloc, collegeId))
                .toList();

        return new BatchSectionResponse(
                section.getId(),
                collegeId,
                section.getBatchId(),
                batch != null ? batch.getCode() : "UNKNOWN",
                batch != null ? batch.getName() : "Unknown Batch",
                course != null ? course.getId() : null,
                course != null ? course.getCode() : "UNKNOWN",
                course != null ? course.getName() : "Unknown Course",
                section.getCode(),
                section.getName(),
                section.getCapacity(),
                currentStrength,
                hasRefs,
                section.getStatus(),
                activeMentors,
                section.getVersion(),
                section.getCreatedAt(),
                section.getUpdatedAt()
        );
    }

    private SectionMentorAllocationResponse toAllocationResponse(SectionMentorAllocation alloc, Long collegeId) {
        Mentor mentor = mentorRepository.findByIdAndCollegeId(alloc.getMentorId(), collegeId).orElse(null);
        return new SectionMentorAllocationResponse(
                alloc.getId(),
                collegeId,
                alloc.getSectionId(),
                alloc.getMentorId(),
                mentor != null ? mentor.getStaffCode() : "UNKNOWN",
                mentor != null ? mentor.getFullName() : "Unknown Mentor",
                mentor != null ? mentor.getDepartment() : null,
                alloc.getRollStart(),
                alloc.getRollEnd(),
                alloc.getStatus(),
                alloc.getEffectiveFrom(),
                alloc.getEffectiveTo(),
                alloc.getVersion()
        );
    }
}
