package com.acadlytic.modules.academic.service;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.ApproveCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CentralSubjectRequestResponse;
import com.acadlytic.modules.academic.dto.MatchCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.RejectCentralSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubject;
import com.acadlytic.modules.academic.entity.CentralSubjectRequest;
import com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.repository.CentralSubjectRepository;
import com.acadlytic.modules.academic.repository.CentralSubjectRequestRepository;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.SecurityContextService;
import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class CentralSubjectContributionService {

    private static final String DEFAULT_CONTEXT_KEY = "COMMON";

    private final CentralSubjectRequestRepository requestRepository;
    private final CentralSubjectRepository centralSubjectRepository;
    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final SecurityContextService securityContextService;
    private final AuditEventService auditEventService;
    private final ClientIpResolver clientIpResolver;
    private final EntityManager entityManager;

    public CentralSubjectContributionService(
            CentralSubjectRequestRepository requestRepository,
            CentralSubjectRepository centralSubjectRepository,
            CollegeRepository collegeRepository,
            UserRepository userRepository,
            SecurityContextService securityContextService,
            AuditEventService auditEventService,
            ClientIpResolver clientIpResolver,
            EntityManager entityManager) {
        this.requestRepository = requestRepository;
        this.centralSubjectRepository = centralSubjectRepository;
        this.collegeRepository = collegeRepository;
        this.userRepository = userRepository;
        this.securityContextService = securityContextService;
        this.auditEventService = auditEventService;
        this.clientIpResolver = clientIpResolver;
        this.entityManager = entityManager;
    }

    /**
     * Automatically creates or consolidates a persistent global catalog contribution request
     * when a College creates a local Subject/Lab without an equivalent global catalog entry.
     * Uses MySQL atomic INSERT ... ON DUPLICATE KEY UPDATE so simultaneous creations consolidate
     * safely without throwing DataIntegrityViolationException or poisoning the outer transaction.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void suggestGlobalSubjectIfAbsent(Subject localSubject, HttpServletRequest httpRequest) {
        if (localSubject == null) {
            return;
        }
        String normalizedCode = normalizeCode(localSubject.getCode());
        String normalizedName = normalizeName(localSubject.getName());
        AcademicUnitType unitType = localSubject.getDefaultUnitType() != null
                ? localSubject.getDefaultUnitType()
                : AcademicUnitType.THEORY;

        if (centralSubjectRepository.existsEquivalentGlobalSubject(normalizedCode, normalizedName, unitType)) {
            return;
        }

        AcadlyticUserPrincipal principal = securityContextService.requireCurrentPrincipal();
        String requestedCode = localSubject.getCode().trim().toUpperCase(Locale.ROOT);
        String requestedName = localSubject.getName().trim();
        Timestamp nowTs = Timestamp.from(Instant.now());

        int affectedRows = entityManager.createNativeQuery("""
                INSERT INTO central_subject_requests (
                    originating_college_id,
                    originating_subject_id,
                    requested_by_user_id,
                    normalized_code,
                    requested_code,
                    normalized_name,
                    requested_name,
                    context_key,
                    unit_type,
                    status,
                    request_count,
                    last_requested_by_college_id,
                    last_requested_at,
                    version,
                    created_at,
                    updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 1, ?, ?, 0, ?, ?)
                ON DUPLICATE KEY UPDATE
                    request_count = request_count + 1,
                    last_requested_by_college_id = VALUES(last_requested_by_college_id),
                    last_requested_at = VALUES(last_requested_at),
                    updated_at = VALUES(updated_at)
                """)
                .setParameter(1, localSubject.getCollegeId())
                .setParameter(2, localSubject.getId())
                .setParameter(3, principal.getUserId())
                .setParameter(4, normalizedCode)
                .setParameter(5, requestedCode)
                .setParameter(6, normalizedName)
                .setParameter(7, requestedName)
                .setParameter(8, DEFAULT_CONTEXT_KEY)
                .setParameter(9, unitType.name())
                .setParameter(10, localSubject.getCollegeId())
                .setParameter(11, nowTs)
                .setParameter(12, nowTs)
                .setParameter(13, nowTs)
                .executeUpdate();

        // MySQL returns 1 for a fresh INSERT and 2 for ON DUPLICATE KEY UPDATE
        if (affectedRows == 1) {
            requestRepository.findPendingForConsolidationWithLock(normalizedCode, normalizedName, DEFAULT_CONTEXT_KEY, unitType)
                    .ifPresent(saved -> {
                        Map<String, Object> meta = new LinkedHashMap<>();
                        meta.put("requestId", saved.getId());
                        meta.put("originatingSubjectId", localSubject.getId());
                        meta.put("requestedCode", saved.getRequestedCode());
                        meta.put("unitType", saved.getUnitType().name());
                        auditEventService.record(
                                AuditEventType.CENTRAL_SUBJECT_REQUEST_CREATED,
                                principal.getUserId(),
                                principal.getRole(),
                                null,
                                localSubject.getCollegeId(),
                                AuditOutcome.SUCCESS,
                                clientIpResolver.resolve(httpRequest),
                                meta);
                    });
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<CentralSubjectRequestResponse> listRequests(
            CentralSubjectRequestStatus status,
            AcademicUnitType unitType,
            String search,
            int page,
            int size) {
        requireSuperAdmin();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<CentralSubjectRequest> result = requestRepository.search(status, unitType, normalizedSearch, pageable);

        Set<Long> collegeIds = new HashSet<>();
        Set<Long> centralSubjectIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (CentralSubjectRequest r : result.getContent()) {
            collegeIds.add(r.getOriginatingCollegeId());
            if (r.getResolvedCentralSubjectId() != null) {
                centralSubjectIds.add(r.getResolvedCentralSubjectId());
            }
            if (r.getReviewedByUserId() != null) {
                userIds.add(r.getReviewedByUserId());
            }
        }

        Map<Long, College> collegesById = new HashMap<>();
        if (!collegeIds.isEmpty()) {
            collegeRepository.findAllById(collegeIds).forEach(c -> collegesById.put(c.getId(), c));
        }
        Map<Long, CentralSubject> centralById = new HashMap<>();
        if (!centralSubjectIds.isEmpty()) {
            centralSubjectRepository.findAllById(centralSubjectIds).forEach(cs -> centralById.put(cs.getId(), cs));
        }
        Map<Long, User> usersById = new HashMap<>();
        if (!userIds.isEmpty()) {
            userRepository.findAllById(userIds).forEach(u -> usersById.put(u.getId(), u));
        }

        return PageResponse.from(result.map(r -> toResponse(r, collegesById, centralById, usersById)));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public long getPendingCount() {
        requireSuperAdmin();
        return requestRepository.countByStatus(CentralSubjectRequestStatus.PENDING);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectRequestResponse approveAndCreateGlobal(
            Long requestId,
            ApproveCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        AcadlyticUserPrincipal admin = requireSuperAdmin();
        CentralSubjectRequest pending = requestRepository.findByIdWithLock(requestId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject request not found.", HttpStatus.NOT_FOUND));

        verifyPendingAndVersion(pending, request.expectedVersion());

        String code = (request.officialCode() != null && !request.officialCode().isBlank())
                ? request.officialCode().trim().toUpperCase(Locale.ROOT)
                : pending.getRequestedCode();
        String name = (request.officialName() != null && !request.officialName().isBlank())
                ? request.officialName().trim()
                : pending.getRequestedName();
        String contextKey = (request.contextKey() != null && !request.contextKey().isBlank())
                ? request.contextKey().trim().toUpperCase(Locale.ROOT)
                : pending.getContextKey();
        AcademicUnitType unitType = request.defaultUnitType() != null
                ? request.defaultUnitType()
                : pending.getUnitType();

        if (centralSubjectRepository.existsByOfficialCodeAndContextKey(code, contextKey)) {
            throw new AppException(
                    "CENTRAL_SUBJECT_ALREADY_EXISTS",
                    "A global central subject with code '" + code + "' and context '" + contextKey + "' already exists. Use Match Existing instead.",
                    HttpStatus.CONFLICT);
        }

        CentralSubject globalSubject = new CentralSubject();
        globalSubject.setUniversityId(null);
        globalSubject.setOfficialCode(code);
        globalSubject.setOfficialName(name);
        globalSubject.setContextKey(contextKey);
        globalSubject.setDefaultUnitType(unitType);
        globalSubject.setStatus(AcademicRecordStatus.ACTIVE);
        CentralSubject savedGlobal = centralSubjectRepository.saveAndFlush(globalSubject);

        pending.setStatus(CentralSubjectRequestStatus.APPROVED);
        pending.setResolvedCentralSubjectId(savedGlobal.getId());
        pending.setReviewedByUserId(admin.getUserId());
        pending.setReviewedAt(Instant.now());
        pending.setDecisionNote(trimToNull(request.decisionNote()));
        CentralSubjectRequest savedRequest = requestRepository.saveAndFlush(pending);

        recordSuperAdminAudit(AuditEventType.CENTRAL_SUBJECT_CREATED, admin, null, httpRequest, Map.of(
                "centralSubjectId", savedGlobal.getId(),
                "officialCode", savedGlobal.getOfficialCode(),
                "fromRequestId", savedRequest.getId()));
        recordSuperAdminAudit(AuditEventType.CENTRAL_SUBJECT_REQUEST_APPROVED, admin, savedRequest.getOriginatingCollegeId(), httpRequest, Map.of(
                "requestId", savedRequest.getId(),
                "resolvedCentralSubjectId", savedGlobal.getId(),
                "officialCode", savedGlobal.getOfficialCode()));

        return toSingleResponse(savedRequest);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectRequestResponse matchExistingGlobal(
            Long requestId,
            MatchCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        AcadlyticUserPrincipal admin = requireSuperAdmin();
        CentralSubjectRequest pending = requestRepository.findByIdWithLock(requestId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject request not found.", HttpStatus.NOT_FOUND));

        verifyPendingAndVersion(pending, request.expectedVersion());

        CentralSubject target = centralSubjectRepository.findById(request.centralSubjectId())
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Target central subject not found.", HttpStatus.NOT_FOUND));

        pending.setStatus(CentralSubjectRequestStatus.MATCHED);
        pending.setResolvedCentralSubjectId(target.getId());
        pending.setReviewedByUserId(admin.getUserId());
        pending.setReviewedAt(Instant.now());
        pending.setDecisionNote(trimToNull(request.decisionNote()));
        CentralSubjectRequest savedRequest = requestRepository.saveAndFlush(pending);

        recordSuperAdminAudit(AuditEventType.CENTRAL_SUBJECT_REQUEST_MATCHED, admin, savedRequest.getOriginatingCollegeId(), httpRequest, Map.of(
                "requestId", savedRequest.getId(),
                "resolvedCentralSubjectId", target.getId(),
                "officialCode", target.getOfficialCode()));

        return toSingleResponse(savedRequest);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public CentralSubjectRequestResponse rejectRequest(
            Long requestId,
            RejectCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        AcadlyticUserPrincipal admin = requireSuperAdmin();
        CentralSubjectRequest pending = requestRepository.findByIdWithLock(requestId)
                .orElseThrow(() -> new AppException("RESOURCE_NOT_FOUND", "Subject request not found.", HttpStatus.NOT_FOUND));

        verifyPendingAndVersion(pending, request.expectedVersion());

        String reason = trimToNull(request.rejectionReason());
        if (reason == null) {
            throw new AppException("VALIDATION_ERROR", "Rejection reason is required.", HttpStatus.BAD_REQUEST);
        }

        pending.setStatus(CentralSubjectRequestStatus.REJECTED);
        pending.setRejectionReason(reason);
        pending.setReviewedByUserId(admin.getUserId());
        pending.setReviewedAt(Instant.now());
        CentralSubjectRequest savedRequest = requestRepository.saveAndFlush(pending);

        recordSuperAdminAudit(AuditEventType.CENTRAL_SUBJECT_REQUEST_REJECTED, admin, savedRequest.getOriginatingCollegeId(), httpRequest, Map.of(
                "requestId", savedRequest.getId(),
                "rejectionReason", reason));

        return toSingleResponse(savedRequest);
    }

    private AcadlyticUserPrincipal requireSuperAdmin() {
        AcadlyticUserPrincipal principal = securityContextService.requireCurrentPrincipal();
        if (principal.getRole() != Role.SUPER_ADMIN) {
            throw new AppException("ACCESS_DENIED", "Only Super Admin can manage global subject requests.", HttpStatus.FORBIDDEN);
        }
        return principal;
    }

    private static void verifyPendingAndVersion(CentralSubjectRequest entity, Long expectedVersion) {
        if (!entity.getVersion().equals(expectedVersion)) {
            throw new AppException(
                    "STALE_ACADEMIC_VERSION",
                    "Subject request has been modified by another administrator. Please refresh and retry.",
                    HttpStatus.CONFLICT);
        }
        if (entity.getStatus() != CentralSubjectRequestStatus.PENDING) {
            throw new AppException(
                    "SUBJECT_REQUEST_ALREADY_RESOLVED",
                    "Subject request has already been resolved with status " + entity.getStatus() + ".",
                    HttpStatus.CONFLICT);
        }
    }

    private CentralSubjectRequestResponse toSingleResponse(CentralSubjectRequest r) {
        Map<Long, College> collegesById = new HashMap<>();
        collegeRepository.findById(r.getOriginatingCollegeId()).ifPresent(c -> collegesById.put(c.getId(), c));
        Map<Long, CentralSubject> centralById = new HashMap<>();
        if (r.getResolvedCentralSubjectId() != null) {
            centralSubjectRepository.findById(r.getResolvedCentralSubjectId()).ifPresent(cs -> centralById.put(cs.getId(), cs));
        }
        Map<Long, User> usersById = new HashMap<>();
        if (r.getReviewedByUserId() != null) {
            userRepository.findById(r.getReviewedByUserId()).ifPresent(u -> usersById.put(u.getId(), u));
        }
        return toResponse(r, collegesById, centralById, usersById);
    }

    private CentralSubjectRequestResponse toResponse(
            CentralSubjectRequest r,
            Map<Long, College> collegesById,
            Map<Long, CentralSubject> centralById,
            Map<Long, User> usersById) {
        College college = collegesById.get(r.getOriginatingCollegeId());
        CentralSubject resolved = r.getResolvedCentralSubjectId() != null ? centralById.get(r.getResolvedCentralSubjectId()) : null;
        User reviewer = r.getReviewedByUserId() != null ? usersById.get(r.getReviewedByUserId()) : null;
        return new CentralSubjectRequestResponse(
                r.getId(),
                r.getOriginatingCollegeId(),
                college != null ? college.getCode() : null,
                college != null ? college.getName() : null,
                r.getOriginatingSubjectId(),
                r.getRequestedByUserId(),
                r.getRequestedCode(),
                r.getRequestedName(),
                r.getContextKey(),
                r.getUnitType(),
                r.getStatus(),
                r.getRequestCount() != null ? r.getRequestCount() : 1,
                r.getLastRequestedByCollegeId(),
                r.getLastRequestedAt(),
                r.getResolvedCentralSubjectId(),
                resolved != null ? resolved.getOfficialCode() : null,
                resolved != null ? resolved.getOfficialName() : null,
                r.getReviewedByUserId(),
                reviewer != null ? reviewer.getEmail() : null,
                r.getReviewedAt(),
                r.getDecisionNote(),
                r.getRejectionReason(),
                r.getVersion(),
                r.getCreatedAt(),
                r.getUpdatedAt());
    }

    private void recordSuperAdminAudit(
            AuditEventType eventType,
            AcadlyticUserPrincipal admin,
            Long collegeId,
            HttpServletRequest httpRequest,
            Map<String, Object> metadata) {
        auditEventService.record(
                eventType,
                admin.getUserId(),
                admin.getRole(),
                null,
                collegeId,
                AuditOutcome.SUCCESS,
                clientIpResolver.resolve(httpRequest),
                metadata);
    }

    private static String normalizeCode(String raw) {
        return raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String raw) {
        if (raw == null) return null;
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
