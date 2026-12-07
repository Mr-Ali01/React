package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CreateUniversityRequest;
import com.acadlytic.modules.academic.dto.ReconcileCollegeUniversityRequest;
import com.acadlytic.modules.academic.dto.UniversityResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateUniversityRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.University;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.UniversityRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.SecurityContextService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class UniversityMasterService {

    private final UniversityRepository universityRepository;
    private final CollegeRepository collegeRepository;
    private final CourseRepository courseRepository;
    private final AuditEventService auditEventService;
    private final SecurityContextService securityContextService;
    private final ClientIpResolver clientIpResolver;

    public UniversityMasterService(
            UniversityRepository universityRepository,
            CollegeRepository collegeRepository,
            CourseRepository courseRepository,
            AuditEventService auditEventService,
            SecurityContextService securityContextService,
            ClientIpResolver clientIpResolver) {
        this.universityRepository = universityRepository;
        this.collegeRepository = collegeRepository;
        this.courseRepository = courseRepository;
        this.auditEventService = auditEventService;
        this.securityContextService = securityContextService;
        this.clientIpResolver = clientIpResolver;
    }

    @Transactional(readOnly = true)
    public PageResponse<UniversityResponse> listUniversities(
            String search, AcademicRecordStatus status, int page, int size) {
        String cleanSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<University> result = universityRepository.search(
                cleanSearch, status, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by("name").ascending()));
        return PageResponse.from(result.map(UniversityMasterService::toResponse));
    }

    @Transactional(readOnly = true)
    public List<UniversityResponse> listActiveUniversitiesForRegistration() {
        return universityRepository.findAllByStatusOrderByNameAsc(AcademicRecordStatus.ACTIVE)
                .stream()
                .map(UniversityMasterService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UniversityResponse getUniversity(Long id) {
        University u = universityRepository.findById(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        return toResponse(u);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public UniversityResponse createUniversity(CreateUniversityRequest req, HttpServletRequest httpRequest) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (universityRepository.existsByCode(code)) {
            throw new AppException("UNIVERSITY_CODE_ALREADY_EXISTS", "A university with this code already exists.", HttpStatus.CONFLICT);
        }
        University u = new University();
        u.setCode(code);
        u.setName(req.name().trim());
        u.setShortName(req.shortName() != null && !req.shortName().isBlank() ? req.shortName().trim() : null);
        u.setLocation(req.location() != null && !req.location().isBlank() ? req.location().trim() : null);
        u.setUniversityType(req.universityType());
        u.setStatus(AcademicRecordStatus.ACTIVE);
        University saved = universityRepository.saveAndFlush(u);

        recordSuperAdminAudit(AuditEventType.CENTRAL_UNIVERSITY_CREATED, null, httpRequest,
                Map.of("universityId", saved.getId(), "code", saved.getCode(), "name", saved.getName()));
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public UniversityResponse updateUniversity(Long id, UpdateUniversityRequest req, HttpServletRequest httpRequest) {
        University u = universityRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        if (!u.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_UNIVERSITY_VERSION", "University has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        u.setName(req.name().trim());
        u.setShortName(req.shortName() != null && !req.shortName().isBlank() ? req.shortName().trim() : null);
        u.setLocation(req.location() != null && !req.location().isBlank() ? req.location().trim() : null);
        u.setUniversityType(req.universityType());
        University saved = universityRepository.saveAndFlush(u);

        recordSuperAdminAudit(AuditEventType.CENTRAL_UNIVERSITY_UPDATED, null, httpRequest,
                Map.of("universityId", saved.getId(), "code", saved.getCode(), "version", saved.getVersion()));
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public UniversityResponse updateUniversityStatus(Long id, UpdateAcademicStatusRequest req, HttpServletRequest httpRequest) {
        University u = universityRepository.findByIdWithLock(id)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "University not found.", HttpStatus.NOT_FOUND));
        if (!u.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_UNIVERSITY_VERSION", "University has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        AcademicRecordStatus prev = u.getStatus();
        u.setStatus(req.status());
        University saved = universityRepository.saveAndFlush(u);

        recordSuperAdminAudit(AuditEventType.CENTRAL_UNIVERSITY_STATUS_CHANGED, null, httpRequest,
                Map.of("universityId", saved.getId(), "previousStatus", prev.name(), "newStatus", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Map<String, Object> reconcileCollegeUniversity(
            Long collegeId, ReconcileCollegeUniversityRequest req, HttpServletRequest httpRequest) {
        College college = collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "College not found.", HttpStatus.NOT_FOUND));
        if (college.isPermanentlyRejected() || college.getArchivedAt() != null) {
            throw new AppException("COLLEGE_LIFECYCLE_INVALID", "Cannot reconcile university for archived or permanently rejected college.", HttpStatus.CONFLICT);
        }
        if (!college.getVersion().equals(req.expectedVersion())) {
            throw new AppException("STALE_COLLEGE_VERSION", "College record has been modified. Refresh and retry.", HttpStatus.CONFLICT);
        }
        if (courseRepository.existsByCollegeIdAndCentralCourseIdIsNotNull(collegeId)) {
            throw new AppException(
                    "AFFILIATION_LOCKED_BY_ADOPTED_COURSES",
                    "University affiliation cannot be reassigned after central courses have been adopted.",
                    HttpStatus.CONFLICT);
        }

        University university = universityRepository.findByIdWithLock(req.universityId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Target university not found.", HttpStatus.NOT_FOUND));
        if (university.getStatus() != AcademicRecordStatus.ACTIVE) {
            throw new AppException("UNIVERSITY_INACTIVE", "Cannot affiliate college to an inactive university.", HttpStatus.CONFLICT);
        }

        Long actorId = securityContextService.requireCurrentUserId();
        Long previousUnivId = college.getUniversityId();
        String previousName = college.getAffiliatedUniversityName();

        college.setUniversityId(university.getId());
        college.setAffiliatedUniversityName(university.getName());
        college.setAffiliationReconciledAt(Instant.now());
        college.setAffiliationReconciledBy(actorId);
        collegeRepository.saveAndFlush(college);

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("collegeId", collegeId);
        meta.put("previousUniversityId", previousUnivId);
        meta.put("previousAffiliatedName", previousName);
        meta.put("newUniversityId", university.getId());
        meta.put("newUniversityCode", university.getCode());
        meta.put("reason", req.reason().trim());
        recordSuperAdminAudit(AuditEventType.COLLEGE_UNIVERSITY_RECONCILED, collegeId, httpRequest, meta);

        return Map.of(
                "collegeId", college.getId(),
                "universityId", university.getId(),
                "universityCode", university.getCode(),
                "universityName", university.getName(),
                "version", college.getVersion()
        );
    }

    private void recordSuperAdminAudit(
            AuditEventType type, Long collegeId, HttpServletRequest httpRequest, Map<String, Object> meta) {
        Long actorId = securityContextService.requireCurrentUserId();
        String ip = httpRequest != null ? clientIpResolver.resolve(httpRequest) : "system";
        auditEventService.record(type, actorId, Role.SUPER_ADMIN, null, collegeId, AuditOutcome.SUCCESS, ip, meta);
    }

    public static UniversityResponse toResponse(University u) {
        return new UniversityResponse(
                u.getId(), u.getCode(), u.getName(), u.getShortName(),
                u.getLocation(), u.getUniversityType(), u.getStatus(),
                u.getVersion(), u.getCreatedAt(), u.getUpdatedAt());
    }
}
