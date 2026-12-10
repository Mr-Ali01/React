package com.acadlytic.modules.academic.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.CollegeAccessGuard;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Shared tenant locking, code normalization, aggregate dirty-flush, and audit helper for Module 5.2.
 */
@Component
public class AcademicTenantSupport {

    private final SecurityContextService securityContextService;
    private final CollegeAccessGuard collegeAccessGuard;
    private final CollegeRepository collegeRepository;
    private final CurriculumRepository curriculumRepository;
    private final AuditEventService auditEventService;
    private final ClientIpResolver clientIpResolver;

    public AcademicTenantSupport(
            SecurityContextService securityContextService,
            CollegeAccessGuard collegeAccessGuard,
            CollegeRepository collegeRepository,
            CurriculumRepository curriculumRepository,
            AuditEventService auditEventService,
            ClientIpResolver clientIpResolver) {
        this.securityContextService = securityContextService;
        this.collegeAccessGuard = collegeAccessGuard;
        this.collegeRepository = collegeRepository;
        this.curriculumRepository = curriculumRepository;
        this.auditEventService = auditEventService;
        this.clientIpResolver = clientIpResolver;
    }

    public College requireEligibleCollegeForRead() {
        requireCollegeOperationalRole();
        return collegeAccessGuard.requireApprovedAndActiveCurrentCollege();
    }

    /**
     * Acquires PESSIMISTIC_WRITE lock on the authenticated tenant's College row first
     * (canonical lock order: College -> Course -> Curriculum -> Subject) and validates
     * live operational eligibility under READ_COMMITTED.
     */
    public College requireLockedEligibleCollege() {
        requireCollegeOperationalRole();
        Long collegeId = securityContextService.requireCurrentCollegeId();
        College college = collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException(
                        "COLLEGE_INACTIVE",
                        "College tenant not found.",
                        HttpStatus.FORBIDDEN));

        if (college.isPermanentlyRejected()) {
            throw new AppException(
                    "REGISTRATION_PERMANENTLY_REJECTED",
                    "This college registration has been permanently rejected.",
                    HttpStatus.FORBIDDEN);
        }
        if (college.getStatus() == CollegeStatus.SUSPENDED) {
            throw new AppException(
                    "COLLEGE_SUSPENDED",
                    "This college account is currently suspended. Please contact Acadlytic support.",
                    HttpStatus.FORBIDDEN);
        }
        if (college.getStatus() == CollegeStatus.INACTIVE || college.getArchivedAt() != null) {
            throw new AppException(
                    "COLLEGE_INACTIVE",
                    "This college account is inactive.",
                    HttpStatus.FORBIDDEN);
        }
        if (college.getApprovalStatus() != CollegeApprovalStatus.APPROVED
                || college.getStatus() != CollegeStatus.ACTIVE) {
            throw new AppException(
                    "COLLEGE_NOT_APPROVED",
                    "College management features are locked until SUPER_ADMIN approves your registration.",
                    HttpStatus.FORBIDDEN);
        }
        return college;
    }

    private void requireCollegeOperationalRole() {
        AcadlyticUserPrincipal principal = securityContextService.requireCurrentPrincipal();
        if (principal.getRole() != Role.COLLEGE_OWNER && principal.getRole() != Role.COLLEGE_ADMIN) {
            throw new AppException(
                    "ACCESS_DENIED",
                    "Only College Owners and College Administrators can access academic structure.",
                    HttpStatus.FORBIDDEN);
        }
    }

    /**
     * Deterministic Hibernate 6.5 parent dirty-update + flush (IG-5.2-01).
     * Guarantees Curriculum.version increments exactly once in MySQL and in memory
     * before response DTO construction.
     */
    public Curriculum touchAndFlushCurriculum(Curriculum curriculum) {
        Instant now = Instant.now();
        Instant currentUpdatedAt = curriculum.getUpdatedAt();
        if (currentUpdatedAt != null && !now.isAfter(currentUpdatedAt)) {
            now = currentUpdatedAt.plusMillis(1);
        }
        curriculum.setUpdatedAt(now);
        return curriculumRepository.saveAndFlush(curriculum);
    }

    public void verifyExpectedVersion(Long actualVersion, Long expectedVersion, String errorCode, String message) {
        if (!Objects.equals(actualVersion, expectedVersion)) {
            throw new AppException(errorCode, message, HttpStatus.CONFLICT);
        }
    }

    public String normalizeRequiredCode(String rawCode) {
        return rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
    }

    public String normalizeNullableCode(String rawCode) {
        if (rawCode == null) {
            return null;
        }
        String trimmed = rawCode.trim();
        return trimmed.isEmpty() ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    public String normalizeRequiredText(String rawText) {
        return rawText == null ? "" : rawText.trim();
    }

    public String normalizeNullableText(String rawText) {
        if (rawText == null) {
            return null;
        }
        String trimmed = rawText.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public void recordAudit(
            AuditEventType eventType,
            Long collegeId,
            HttpServletRequest httpRequest,
            Map<String, Object> metadata) {
        AcadlyticUserPrincipal principal = securityContextService.requireCurrentPrincipal();
        String clientIp = clientIpResolver.resolve(httpRequest);
        auditEventService.record(
                eventType,
                principal.getUserId(),
                principal.getRole(),
                null,
                collegeId,
                AuditOutcome.SUCCESS,
                clientIp,
                metadata);
    }
}
