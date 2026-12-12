package com.acadlytic.modules.students.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.AcademicYearResponse;
import com.acadlytic.modules.students.dto.AcademicYearSummaryResponse;
import com.acadlytic.modules.students.dto.AcademicYearVersionRequest;
import com.acadlytic.modules.students.dto.CreateAcademicYearRequest;
import com.acadlytic.modules.students.dto.UpdateAcademicYearRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AcademicYearService {

    private final AcademicTenantSupport tenantSupport;
    private final AcademicYearRepository academicYearRepository;
    private final SecurityContextService securityContextService;

    public AcademicYearService(
            AcademicTenantSupport tenantSupport,
            AcademicYearRepository academicYearRepository,
            SecurityContextService securityContextService) {
        this.tenantSupport = tenantSupport;
        this.academicYearRepository = academicYearRepository;
        this.securityContextService = securityContextService;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AcademicYearSummaryResponse getSummary() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        long collegeId = college.getId();
        long total = academicYearRepository.countByCollegeId(collegeId);
        long active = academicYearRepository.countByCollegeIdAndStatus(collegeId, AcademicYearStatus.ACTIVE);
        long closed = academicYearRepository.countByCollegeIdAndStatus(collegeId, AcademicYearStatus.CLOSED);
        AcademicYear current = academicYearRepository.findByCollegeIdAndCurrentTrue(collegeId).orElse(null);

        return new AcademicYearSummaryResponse(
                total,
                active,
                closed,
                current != null ? current.getId() : null,
                current != null ? current.getCode() : null,
                current != null ? current.getName() : null
        );
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<AcademicYearResponse> listAcademicYears(
            String search,
            AcademicYearStatus status,
            int page,
            int size) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("current"), Sort.Order.desc("startDate"), Sort.Order.desc("id"))
        );

        Specification<AcademicYear> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("collegeId"), college.getId()));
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

        Page<AcademicYear> result = academicYearRepository.findAll(spec, pageable);
        List<AcademicYearResponse> content = result.getContent().stream()
                .map(ay -> toResponse(ay, academicYearRepository.hasOperationalReferences(college.getId(), ay.getId())))
                .toList();

        return PageResponse.of(content, result);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AcademicYearResponse getAcademicYear(Long academicYearId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        AcademicYear ay = academicYearRepository.findByIdAndCollegeId(academicYearId, college.getId())
                .orElseThrow(() -> new AppException(
                        "ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.",
                        HttpStatus.NOT_FOUND));
        boolean hasRefs = academicYearRepository.hasOperationalReferences(college.getId(), ay.getId());
        return toResponse(ay, hasRefs);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AcademicYearResponse createAcademicYear(CreateAcademicYearRequest request, HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        validateDates(request.startDate(), request.endDate());
        validateMinimumDuration(request.startDate(), request.endDate());

        if (academicYearRepository.existsByCollegeIdAndCodeIgnoreCase(college.getId(), code)) {
            throw new AppException(
                    "ACADEMIC_YEAR_CODE_EXISTS",
                    "An academic year with code '" + code + "' already exists for this college.",
                    HttpStatus.CONFLICT);
        }

        if (request.setAsCurrent()) {
            clearExistingCurrentYear(college.getId(), null);
        }

        AcademicYear ay = new AcademicYear();
        ay.setCollegeId(college.getId());
        ay.setCode(code);
        ay.setName(name);
        ay.setStartDate(request.startDate());
        ay.setEndDate(request.endDate());
        ay.setCurrent(request.setAsCurrent());
        ay.setStatus(AcademicYearStatus.ACTIVE);

        AcademicYear saved = academicYearRepository.saveAndFlush(ay);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("academicYearId", saved.getId());
        auditMeta.put("code", saved.getCode());
        auditMeta.put("setAsCurrent", saved.isCurrent());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_YEAR_CREATED, college.getId(), httpRequest, auditMeta);

        return toResponse(saved, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AcademicYearResponse updateAcademicYear(
            Long academicYearId,
            UpdateAcademicYearRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        AcademicYear ay = academicYearRepository.findByIdAndCollegeIdWithLock(academicYearId, college.getId())
                .orElseThrow(() -> new AppException(
                        "ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                ay.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Academic year was modified by another request. Please refresh and try again."
        );

        if (ay.getStatus() == AcademicYearStatus.CLOSED) {
            throw new AppException(
                    "ACADEMIC_YEAR_CLOSED",
                    "Closed academic years cannot be edited.",
                    HttpStatus.CONFLICT);
        }

        String code = tenantSupport.normalizeRequiredCode(request.code());
        String name = tenantSupport.normalizeRequiredText(request.name());
        validateDates(request.startDate(), request.endDate());
        if (!ay.getStartDate().equals(request.startDate()) || !ay.getEndDate().equals(request.endDate())) {
            validateMinimumDuration(request.startDate(), request.endDate());
        }

        boolean hasRefs = academicYearRepository.hasOperationalReferences(college.getId(), ay.getId());
        if (hasRefs && !ay.getCode().equalsIgnoreCase(code)) {
            throw new AppException(
                    "ACADEMIC_YEAR_CODE_LOCKED",
                    "Academic year code cannot be changed after batches or enrollments reference it.",
                    HttpStatus.CONFLICT);
        }

        if (academicYearRepository.existsByCollegeIdAndCodeIgnoreCaseAndIdNot(college.getId(), code, ay.getId())) {
            throw new AppException(
                    "ACADEMIC_YEAR_CODE_EXISTS",
                    "An academic year with code '" + code + "' already exists for this college.",
                    HttpStatus.CONFLICT);
        }

        ay.setCode(code);
        ay.setName(name);
        ay.setStartDate(request.startDate());
        ay.setEndDate(request.endDate());

        AcademicYear saved = academicYearRepository.saveAndFlush(ay);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("academicYearId", saved.getId());
        auditMeta.put("code", saved.getCode());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_YEAR_UPDATED, college.getId(), httpRequest, auditMeta);

        return toResponse(saved, hasRefs);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AcademicYearResponse setCurrentAcademicYear(
            Long academicYearId,
            AcademicYearVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        AcademicYear target = academicYearRepository.findByIdAndCollegeIdWithLock(academicYearId, college.getId())
                .orElseThrow(() -> new AppException(
                        "ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                target.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Academic year was modified by another request. Please refresh and try again."
        );

        if (target.getStatus() == AcademicYearStatus.CLOSED) {
            throw new AppException(
                    "ACADEMIC_YEAR_CLOSED",
                    "Closed academic years cannot be set as the current academic year.",
                    HttpStatus.CONFLICT);
        }

        boolean hasRefs = academicYearRepository.hasOperationalReferences(college.getId(), target.getId());
        if (target.isCurrent()) {
            return toResponse(target, hasRefs);
        }

        clearExistingCurrentYear(college.getId(), target.getId());
        target.setCurrent(true);
        AcademicYear saved = academicYearRepository.saveAndFlush(target);

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("academicYearId", saved.getId());
        auditMeta.put("code", saved.getCode());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_YEAR_SET_CURRENT, college.getId(), httpRequest, auditMeta);

        return toResponse(saved, hasRefs);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AcademicYearResponse closeAcademicYear(
            Long academicYearId,
            AcademicYearVersionRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireLockedEligibleCollege();
        AcademicYear ay = academicYearRepository.findByIdAndCollegeIdWithLock(academicYearId, college.getId())
                .orElseThrow(() -> new AppException(
                        "ACADEMIC_YEAR_NOT_FOUND",
                        "Academic year not found.",
                        HttpStatus.NOT_FOUND));

        tenantSupport.verifyExpectedVersion(
                ay.getVersion(),
                request.expectedVersion(),
                "STALE_ACADEMIC_VERSION",
                "Academic year was modified by another request. Please refresh and try again."
        );

        if (ay.getStatus() == AcademicYearStatus.CLOSED) {
            throw new AppException(
                    "ACADEMIC_YEAR_ALREADY_CLOSED",
                    "Academic year is already closed.",
                    HttpStatus.CONFLICT);
        }

        if (ay.isCurrent()) {
            throw new AppException(
                    "CANNOT_CLOSE_CURRENT_ACADEMIC_YEAR",
                    "Cannot close the current academic year. Set another academic year as current first.",
                    HttpStatus.CONFLICT);
        }

        ay.setStatus(AcademicYearStatus.CLOSED);
        ay.setClosedAt(Instant.now());
        ay.setClosedByUserId(securityContextService.requireCurrentPrincipal().getUserId());

        AcademicYear saved = academicYearRepository.saveAndFlush(ay);
        boolean hasRefs = academicYearRepository.hasOperationalReferences(college.getId(), saved.getId());

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("academicYearId", saved.getId());
        auditMeta.put("code", saved.getCode());
        tenantSupport.recordAudit(AuditEventType.ACADEMIC_YEAR_CLOSED, college.getId(), httpRequest, auditMeta);

        return toResponse(saved, hasRefs);
    }

    private void clearExistingCurrentYear(Long collegeId, Long excludeId) {
        academicYearRepository.findByCollegeIdAndCurrentTrue(collegeId).ifPresent(existing -> {
            if (excludeId == null || !existing.getId().equals(excludeId)) {
                existing.setCurrent(false);
                academicYearRepository.saveAndFlush(existing);
            }
        });
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || endDate.isBefore(startDate)) {
            throw new AppException(
                    "INVALID_ACADEMIC_YEAR_DATES",
                    "End date must be on or after the start date.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private void validateMinimumDuration(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate.plusYears(1))) {
            throw new AppException(
                    "INVALID_ACADEMIC_YEAR_DATES",
                    "End Date must be at least one calendar year after Start Date.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private AcademicYearResponse toResponse(AcademicYear ay, boolean hasOperationalReferences) {
        return new AcademicYearResponse(
                ay.getId(),
                ay.getCollegeId(),
                ay.getCode(),
                ay.getName(),
                ay.getStartDate(),
                ay.getEndDate(),
                ay.isCurrent(),
                ay.getStatus(),
                hasOperationalReferences,
                ay.getClosedAt(),
                ay.getVersion(),
                ay.getCreatedAt(),
                ay.getUpdatedAt()
        );
    }
}
