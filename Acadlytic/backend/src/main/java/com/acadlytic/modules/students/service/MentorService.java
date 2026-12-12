package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.AllocateSectionMentorRequest;
import com.acadlytic.modules.students.dto.CourseBatchVersionRequest;
import com.acadlytic.modules.students.dto.CreateMentorRequest;
import com.acadlytic.modules.students.dto.MentorResponse;
import com.acadlytic.modules.students.dto.SectionMentorAllocationResponse;
import com.acadlytic.modules.students.dto.UpdateMentorRequest;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.Mentor;
import com.acadlytic.modules.students.entity.MentorAllocationStatus;
import com.acadlytic.modules.students.entity.MentorStatus;
import com.acadlytic.modules.students.entity.SectionMentorAllocation;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.MentorRepository;
import com.acadlytic.modules.students.repository.SectionMentorAllocationRepository;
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
public class MentorService {

    private final AcademicTenantSupport tenantSupport;
    private final MentorRepository mentorRepository;
    private final BatchSectionRepository sectionRepository;
    private final SectionMentorAllocationRepository allocationRepository;
    private final SecurityContextService securityContextService;

    public MentorService(
            AcademicTenantSupport tenantSupport,
            MentorRepository mentorRepository,
            BatchSectionRepository sectionRepository,
            SectionMentorAllocationRepository allocationRepository,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.mentorRepository = mentorRepository;
        this.sectionRepository = sectionRepository;
        this.allocationRepository = allocationRepository;
        this.securityContextService = securityContextService;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<MentorResponse> listMentors(
            String search,
            MentorStatus status,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.asc("fullName"), Sort.Order.asc("id"))
        );

        Specification<Mentor> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("staffCode")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("department"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Page<Mentor> result = mentorRepository.findAll(spec, pageable);
        List<MentorResponse> content = result.getContent().stream()
                .map(this::toMentorResponse)
                .toList();
        return PageResponse.of(content, result);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MentorResponse createMentor(CreateMentorRequest request, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();
        String staffCode = tenantSupport.normalizeRequiredCode(request.staffCode());
        String fullName = tenantSupport.normalizeRequiredText(request.fullName());

        if (mentorRepository.existsByCollegeIdAndStaffCodeIgnoreCase(collegeId, staffCode)) {
            throw new AppException(
                    "MENTOR_STAFF_CODE_EXISTS",
                    "A mentor with staff code '" + staffCode + "' already exists in this college.",
                    HttpStatus.CONFLICT);
        }

        Mentor mentor = new Mentor();
        mentor.setCollegeId(collegeId);
        mentor.setStaffCode(staffCode);
        mentor.setFullName(fullName);
        mentor.setEmail(tenantSupport.normalizeNullableText(request.email()));
        mentor.setPhone(tenantSupport.normalizeNullableText(request.phone()));
        mentor.setDepartment(tenantSupport.normalizeNullableText(request.department()));
        mentor.setStatus(MentorStatus.ACTIVE);

        Mentor saved = mentorRepository.saveAndFlush(mentor);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("mentorId", saved.getId());
        auditMeta.put("staffCode", saved.getStaffCode());
        tenantSupport.recordAudit(AuditEventType.MENTOR_CREATED, collegeId, httpRequest, auditMeta);

        return toMentorResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MentorResponse updateMentor(
            Long mentorId,
            UpdateMentorRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        Mentor mentor = mentorRepository.findByIdAndCollegeIdWithLock(mentorId, collegeId)
                .orElseThrow(() -> new AppException(
                        "MENTOR_NOT_FOUND",
                        "Mentor not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                mentor.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Mentor record was modified by another request. Please refresh and try again."
        );

        String staffCode = tenantSupport.normalizeRequiredCode(request.staffCode());
        if (mentorRepository.existsByCollegeIdAndStaffCodeIgnoreCaseAndIdNot(collegeId, staffCode, mentor.getId())) {
            throw new AppException(
                    "MENTOR_STAFF_CODE_EXISTS",
                    "A mentor with staff code '" + staffCode + "' already exists in this college.",
                    HttpStatus.CONFLICT);
        }

        mentor.setStaffCode(staffCode);
        mentor.setFullName(tenantSupport.normalizeRequiredText(request.fullName()));
        mentor.setEmail(tenantSupport.normalizeNullableText(request.email()));
        mentor.setPhone(tenantSupport.normalizeNullableText(request.phone()));
        mentor.setDepartment(tenantSupport.normalizeNullableText(request.department()));
        mentor.setStatus(request.status());

        Mentor saved = mentorRepository.saveAndFlush(mentor);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("mentorId", saved.getId());
        auditMeta.put("staffCode", saved.getStaffCode());
        auditMeta.put("status", saved.getStatus().name());
        tenantSupport.recordAudit(AuditEventType.MENTOR_UPDATED, collegeId, httpRequest, auditMeta);

        return toMentorResponse(saved);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SectionMentorAllocationResponse> listSectionAllocations(Long sectionId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        BatchSection section = sectionRepository.findByIdAndCollegeId(sectionId, college.getId())
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));

        return allocationRepository
                .findBySectionIdAndCollegeIdOrderByStatusAscRollStartAscEffectiveFromDesc(section.getId(), college.getId())
                .stream()
                .map(alloc -> toAllocationResponse(alloc, college.getId()))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SectionMentorAllocationResponse allocateMentorToSection(
            Long sectionId,
            AllocateSectionMentorRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        BatchSection section = sectionRepository.findByIdAndCollegeIdWithLock(sectionId, collegeId)
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));
        if (section.getStatus() != BatchSectionStatus.ACTIVE) {
            throw new AppException(
                    "SECTION_INACTIVE",
                    "Cannot allocate mentors to an inactive section.",
                    HttpStatus.CONFLICT);
        }

        Mentor mentor = mentorRepository.findByIdAndCollegeIdWithLock(request.mentorId(), collegeId)
                .orElseThrow(() -> new AppException(
                        "MENTOR_NOT_FOUND",
                        "Mentor not found.",
                        HttpStatus.NOT_FOUND));
        if (mentor.getStatus() != MentorStatus.ACTIVE) {
            throw new AppException(
                    "MENTOR_INACTIVE",
                    "Cannot allocate an inactive mentor to a section.",
                    HttpStatus.CONFLICT);
        }

        if (request.rollStart() < 1 || request.rollEnd() < request.rollStart()) {
            throw new AppException(
                    "INVALID_ROLL_RANGE",
                    "Roll end must be greater than or equal to roll start (minimum 1).",
                    HttpStatus.BAD_REQUEST);
        }
        if (request.rollEnd() > section.getCapacity()) {
            throw new AppException(
                    "ROLL_RANGE_EXCEEDS_CAPACITY",
                    "Roll range end (" + request.rollEnd() + ") exceeds section capacity (" + section.getCapacity() + ").",
                    HttpStatus.CONFLICT);
        }

        List<SectionMentorAllocation> activeAllocations = allocationRepository
                .findBySectionIdAndCollegeIdAndStatusOrderByRollStartAsc(
                        section.getId(), collegeId, MentorAllocationStatus.ACTIVE);
        for (SectionMentorAllocation existing : activeAllocations) {
            boolean overlaps = request.rollStart() <= existing.getRollEnd()
                    && existing.getRollStart() <= request.rollEnd();
            if (overlaps) {
                throw new AppException(
                        "MENTOR_ROLL_RANGE_OVERLAP",
                        "Roll range " + request.rollStart() + "-" + request.rollEnd()
                                + " overlaps with existing active allocation (" + existing.getRollStart() + "-" + existing.getRollEnd() + ").",
                        HttpStatus.CONFLICT);
            }
        }

        SectionMentorAllocation allocation = new SectionMentorAllocation();
        allocation.setCollegeId(collegeId);
        allocation.setSectionId(section.getId());
        allocation.setMentorId(mentor.getId());
        allocation.setRollStart(request.rollStart());
        allocation.setRollEnd(request.rollEnd());
        allocation.setStatus(MentorAllocationStatus.ACTIVE);
        allocation.setEffectiveFrom(Instant.now());
        allocation.setAssignedByUserId(securityContextService.requireCurrentPrincipal().getUserId());

        SectionMentorAllocation saved = allocationRepository.saveAndFlush(allocation);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("allocationId", saved.getId());
        auditMeta.put("sectionId", section.getId());
        auditMeta.put("mentorId", mentor.getId());
        auditMeta.put("rollStart", saved.getRollStart());
        auditMeta.put("rollEnd", saved.getRollEnd());
        tenantSupport.recordAudit(AuditEventType.SECTION_MENTOR_ALLOCATED, collegeId, httpRequest, auditMeta);

        return toAllocationResponse(saved, collegeId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SectionMentorAllocationResponse closeSectionMentorAllocation(
            Long sectionId,
            Long allocationId,
            CourseBatchVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        Long collegeId = college.getId();

        sectionRepository.findByIdAndCollegeIdWithLock(sectionId, collegeId)
                .orElseThrow(() -> new AppException(
                        "SECTION_NOT_FOUND",
                        "Batch section not found.",
                        HttpStatus.NOT_FOUND));

        SectionMentorAllocation allocation = allocationRepository.findByIdAndCollegeIdWithLock(allocationId, collegeId)
                .orElseThrow(() -> new AppException(
                        "MENTOR_ALLOCATION_NOT_FOUND",
                        "Mentor allocation not found.",
                        HttpStatus.NOT_FOUND));
        if (!allocation.getSectionId().equals(sectionId)) {
            throw new AppException(
                    "MENTOR_ALLOCATION_NOT_FOUND",
                    "Mentor allocation does not belong to the specified section.",
                    HttpStatus.NOT_FOUND);
        }

        tenantSupport.verifyExpectedVersion(
                allocation.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Mentor allocation was modified by another request. Please refresh and try again."
        );

        if (allocation.getStatus() == MentorAllocationStatus.INACTIVE) {
            throw new AppException(
                    "MENTOR_ALLOCATION_ALREADY_CLOSED",
                    "Mentor allocation is already inactive.",
                    HttpStatus.CONFLICT);
        }

        allocation.setStatus(MentorAllocationStatus.INACTIVE);
        allocation.setEffectiveTo(Instant.now());
        allocation.setClosedByUserId(securityContextService.requireCurrentPrincipal().getUserId());

        SectionMentorAllocation saved = allocationRepository.saveAndFlush(allocation);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("allocationId", saved.getId());
        auditMeta.put("sectionId", sectionId);
        auditMeta.put("mentorId", saved.getMentorId());
        tenantSupport.recordAudit(AuditEventType.SECTION_MENTOR_ALLOCATION_CLOSED, collegeId, httpRequest, auditMeta);

        return toAllocationResponse(saved, collegeId);
    }

    private MentorResponse toMentorResponse(Mentor mentor) {
        return new MentorResponse(
                mentor.getId(),
                mentor.getCollegeId(),
                mentor.getStaffCode(),
                mentor.getFullName(),
                mentor.getEmail(),
                mentor.getPhone(),
                mentor.getDepartment(),
                mentor.getLinkedUserId(),
                mentor.getStatus(),
                mentor.getVersion(),
                mentor.getCreatedAt(),
                mentor.getUpdatedAt()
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
