package com.acadlytic.modules.colleges.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.common.exception.RateLimitExceededException;
import com.acadlytic.config.SecurityProperties;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuditOutcome;
import com.acadlytic.modules.auth.entity.AuthToken;
import com.acadlytic.modules.auth.entity.AuthTokenType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuthTokenRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.auth.service.AuthTokenService;
import com.acadlytic.modules.auth.service.EmailNormalizer;
import com.acadlytic.modules.auth.service.UserRateLimiter;
import com.acadlytic.modules.colleges.dto.AssignCollegeAdminRequest;
import com.acadlytic.modules.colleges.dto.AssignCollegeAdminResponse;
import com.acadlytic.modules.colleges.dto.ResendInvitationResponse;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.service.OutboxEmailService;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.CollegeAccessGuard;
import com.acadlytic.security.SecurityContextService;
import com.acadlytic.security.SessionRevocationService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service managing College Admin assignment, succession, and invitation resend
 * (Phase 04, Module 4.4).
 *
 * Enforces canonical database lock order: College -> User(s) ascending ID -> AuthToken(s).
 */
@Service
public class CollegeAdminService {

    private static final Logger log = LoggerFactory.getLogger(CollegeAdminService.class);

    private final CollegeRepository collegeRepository;
    private final UserRepository userRepository;
    private final AuthTokenRepository authTokenRepository;
    private final AuthTokenService authTokenService;
    private final OutboxEmailService outboxEmailService;
    private final AuditEventService auditEventService;
    private final SessionRevocationService sessionRevocationService;
    private final CollegeAccessGuard collegeAccessGuard;
    private final SecurityContextService securityContextService;
    private final ClientIpResolver clientIpResolver;
    private final EmailNormalizer emailNormalizer;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties securityProperties;
    private final UserRateLimiter userRateLimiter;
    private final EntityManager entityManager;

    public CollegeAdminService(
            CollegeRepository collegeRepository,
            UserRepository userRepository,
            AuthTokenRepository authTokenRepository,
            AuthTokenService authTokenService,
            OutboxEmailService outboxEmailService,
            AuditEventService auditEventService,
            SessionRevocationService sessionRevocationService,
            CollegeAccessGuard collegeAccessGuard,
            SecurityContextService securityContextService,
            ClientIpResolver clientIpResolver,
            EmailNormalizer emailNormalizer,
            PasswordEncoder passwordEncoder,
            SecurityProperties securityProperties,
            UserRateLimiter userRateLimiter,
            EntityManager entityManager) {
        this.collegeRepository = collegeRepository;
        this.userRepository = userRepository;
        this.authTokenRepository = authTokenRepository;
        this.authTokenService = authTokenService;
        this.outboxEmailService = outboxEmailService;
        this.auditEventService = auditEventService;
        this.sessionRevocationService = sessionRevocationService;
        this.collegeAccessGuard = collegeAccessGuard;
        this.securityContextService = securityContextService;
        this.clientIpResolver = clientIpResolver;
        this.emailNormalizer = emailNormalizer;
        this.passwordEncoder = passwordEncoder;
        this.securityProperties = securityProperties;
        this.userRateLimiter = userRateLimiter;
        this.entityManager = entityManager;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public AssignCollegeAdminResponse assignCollegeAdmin(
            Long collegeId,
            AssignCollegeAdminRequest request,
            HttpServletRequest httpRequest) {
        collegeAccessGuard.requireSuperAdmin();

        // Lock 1: College row (PESSIMISTIC_WRITE)
        College college = collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException(
                        "COLLEGE_NOT_FOUND",
                        "College tenant not found.",
                        HttpStatus.NOT_FOUND));

        validateCollegeEligibleForAdminManagement(college);

        if (request.expectedVersion() == null || !request.expectedVersion().equals(college.getVersion())) {
            throw new AppException(
                    "STALE_COLLEGE_VERSION",
                    "The college record has been modified by another administrator. Please reload and retry.",
                    HttpStatus.CONFLICT);
        }

        String normalizedEmail = emailNormalizer.normalize(request.email());
        String trimmedFirstName = request.firstName().trim();
        String trimmedLastName = request.lastName().trim();
        String trimmedReason = request.reason().trim();

        // Non-locking discovery of involved user IDs so we can lock all User rows in ascending ID order
        Optional<User> outgoingActiveOpt = userRepository.findByCollegeIdAndRoleAndStatus(
                college.getId(), Role.COLLEGE_ADMIN, UserStatus.ACTIVE);
        Long priorPendingUserId = college.getPendingAdminUserId();
        Optional<User> incomingExistingOpt = userRepository.findByEmailAndEmailReleasedFalse(normalizedEmail);

        Set<Long> userIdsToLock = new TreeSet<>();
        outgoingActiveOpt.ifPresent(u -> userIdsToLock.add(u.getId()));
        if (priorPendingUserId != null) {
            userIdsToLock.add(priorPendingUserId);
        }
        incomingExistingOpt.ifPresent(u -> userIdsToLock.add(u.getId()));

        // Lock 2: User rows in deterministic ascending ID order
        Map<Long, User> lockedUsers = userIdsToLock.isEmpty()
                ? Map.of()
                : userRepository.findAllByIdInWithLock(userIdsToLock).stream()
                        .collect(Collectors.toMap(User::getId, u -> u));

        User outgoingAdmin = outgoingActiveOpt.map(u -> lockedUsers.get(u.getId())).orElse(null);
        User priorPendingUser = priorPendingUserId != null ? lockedUsers.get(priorPendingUserId) : null;
        User incomingUser = incomingExistingOpt.map(u -> lockedUsers.get(u.getId())).orElse(null);

        validateIncomingUserEligibility(incomingUser, outgoingAdmin, college.getId());

        Instant now = Instant.now();

        // 1. Deactivate outgoing active COLLEGE_ADMIN first (vacates ADR-06 slot)
        AssignCollegeAdminResponse.OutgoingAdminSummary outgoingSummary = null;
        if (outgoingAdmin != null) {
            outgoingAdmin.setStatus(UserStatus.INACTIVE);
            userRepository.saveAndFlush(outgoingAdmin);
            authTokenService.revokeActiveTokensForUser(outgoingAdmin.getId(), AuthTokenType.INVITATION, now);
            outgoingSummary = new AssignCollegeAdminResponse.OutgoingAdminSummary(
                    outgoingAdmin.getId(),
                    outgoingAdmin.getEmail(),
                    UserStatus.INACTIVE);
        }

        // 2. Supersede prior pending invitee if different from incoming user
        Long supersededPendingAdminId = null;
        if (priorPendingUser != null && (incomingUser == null || !priorPendingUser.getId().equals(incomingUser.getId()))) {
            supersededPendingAdminId = priorPendingUser.getId();
            authTokenService.revokeActiveTokensForUser(priorPendingUser.getId(), AuthTokenType.INVITATION, now);
            // Release email ONLY for unaccepted/unverified pending invitees (Decision 3)
            if (priorPendingUser.getEmailVerifiedAt() == null
                    && priorPendingUser.getStatus() == UserStatus.INACTIVE
                    && !priorPendingUser.isEmailReleased()) {
                priorPendingUser.setEmailReleased(true);
                userRepository.saveAndFlush(priorPendingUser);
            }
        }

        // 3. Create or update incoming pending invitee (remains INACTIVE until invitation acceptance)
        boolean isExistingUser = incomingUser != null;
        String unusablePasswordHash = passwordEncoder.encode(UUID.randomUUID() + ":" + UUID.randomUUID());
        if (incomingUser == null) {
            incomingUser = new User();
            incomingUser.setCollegeId(college.getId());
            incomingUser.setEmail(normalizedEmail);
            incomingUser.setFirstName(trimmedFirstName);
            incomingUser.setLastName(trimmedLastName);
            incomingUser.setRole(Role.COLLEGE_ADMIN);
            incomingUser.setStatus(UserStatus.INACTIVE);
            incomingUser.setEmailVerifiedAt(null);
            incomingUser.setEmailReleased(false);
            incomingUser.setPasswordHash(unusablePasswordHash);
            incomingUser = userRepository.saveAndFlush(incomingUser);
        } else {
            incomingUser.setFirstName(trimmedFirstName);
            incomingUser.setLastName(trimmedLastName);
            incomingUser.setRole(Role.COLLEGE_ADMIN);
            incomingUser.setStatus(UserStatus.INACTIVE);
            incomingUser.setPasswordHash(unusablePasswordHash);
            incomingUser.setFailedLoginAttempts(0);
            incomingUser.setLockedUntil(null);
            incomingUser = userRepository.saveAndFlush(incomingUser);
        }

        // Lock 3: AuthTokens — revoke prior active invitation tokens and issue fresh 72h INVITATION token
        Duration invitationTtl = Duration.ofHours(securityProperties.getTokens().getInvitationExpiryHours());
        Instant expiresAt = now.plus(invitationTtl);
        String rawToken = authTokenService.issueToken(
                incomingUser.getId(),
                AuthTokenType.INVITATION,
                incomingUser.getEmail(),
                invitationTtl);

        // Update College pending pointer and guarantee College @Version increment synchronously on flush
        boolean pendingPointerChanged = !Objects.equals(priorPendingUserId, incomingUser.getId());
        college.setPendingAdminUserId(incomingUser.getId());
        if (!pendingPointerChanged) {
            Instant currentUpdatedAt = college.getUpdatedAt();
            Instant nextUpdatedAt = (currentUpdatedAt != null && !now.isAfter(currentUpdatedAt))
                    ? currentUpdatedAt.plusMillis(1)
                    : now;
            college.setUpdatedAt(nextUpdatedAt);
        }
        College savedCollege = collegeRepository.saveAndFlush(college);

        // Enqueue invitation email via transactional outbox (never delivered before commit)
        outboxEmailService.enqueue(
                "COLLEGE_ADMIN_INVITATION",
                incomingUser.getEmail(),
                "You are invited as College Administrator - Acadlytic",
                "COLLEGE_ADMIN_INVITATION",
                Map.of(
                        "firstName", incomingUser.getFirstName(),
                        "legalName", savedCollege.getName(),
                        "collegeCode", savedCollege.getCode(),
                        "token", rawToken
                ));

        // Record audit events (never log rawToken or passwordHash)
        Long actorUserId = securityContextService.requireCurrentUserId();
        String clientIp = clientIpResolver.resolve(httpRequest);

        Map<String, Object> assignmentMetadata = new LinkedHashMap<>();
        assignmentMetadata.put("collegeId", savedCollege.getId());
        assignmentMetadata.put("collegeCode", savedCollege.getCode());
        assignmentMetadata.put("reason", trimmedReason);
        assignmentMetadata.put("incomingAdminId", incomingUser.getId());
        assignmentMetadata.put("incomingAdminEmail", incomingUser.getEmail());
        assignmentMetadata.put("incomingAdminNewStatus", UserStatus.INACTIVE.name());
        assignmentMetadata.put("existingUserReinvited", isExistingUser);
        if (outgoingAdmin != null) {
            assignmentMetadata.put("outgoingAdminId", outgoingAdmin.getId());
            assignmentMetadata.put("outgoingAdminEmail", outgoingAdmin.getEmail());
            assignmentMetadata.put("outgoingPreviousStatus", UserStatus.ACTIVE.name());
            assignmentMetadata.put("outgoingNewStatus", UserStatus.INACTIVE.name());
        }
        if (supersededPendingAdminId != null) {
            assignmentMetadata.put("supersededPendingAdminId", supersededPendingAdminId);
        }

        AuditEventType primaryEvent = outgoingAdmin != null
                ? AuditEventType.COLLEGE_ADMIN_REPLACED
                : AuditEventType.COLLEGE_ADMIN_ASSIGNED;

        auditEventService.record(
                primaryEvent,
                actorUserId,
                Role.SUPER_ADMIN,
                incomingUser.getId(),
                savedCollege.getId(),
                AuditOutcome.SUCCESS,
                clientIp,
                assignmentMetadata);

        Map<String, Object> invitationMetadata = new LinkedHashMap<>();
        invitationMetadata.put("collegeId", savedCollege.getId());
        invitationMetadata.put("collegeCode", savedCollege.getCode());
        invitationMetadata.put("incomingAdminId", incomingUser.getId());
        invitationMetadata.put("incomingAdminEmail", incomingUser.getEmail());
        invitationMetadata.put("expiresAt", expiresAt.toString());

        auditEventService.record(
                AuditEventType.COLLEGE_ADMIN_INVITATION_SENT,
                actorUserId,
                Role.SUPER_ADMIN,
                incomingUser.getId(),
                savedCollege.getId(),
                AuditOutcome.SUCCESS,
                clientIp,
                invitationMetadata);

        // Revoke sessions (ADR-05) ONLY after all DB, outbox, and audit writes succeed.
        // Because Spring Session JDBC's JdbcIndexedSessionRepository deletes in REQUIRES_NEW,
        // running revocation last prevents irreversible session deletion on DB/outbox/audit rollback.
        int sessionsRevokedCount = 0;
        if (outgoingAdmin != null) {
            sessionsRevokedCount += sessionRevocationService.revokeAllSessionsForUser(outgoingAdmin.getId());
        }
        if (isExistingUser) {
            sessionsRevokedCount += sessionRevocationService.revokeAllSessionsForUser(incomingUser.getId());
        }

        log.info("Assigned pending COLLEGE_ADMIN userId={} for college id={} (sessionsRevoked={})",
                incomingUser.getId(), savedCollege.getId(), sessionsRevokedCount);

        return new AssignCollegeAdminResponse(
                savedCollege.getId(),
                savedCollege.getCode(),
                savedCollege.getStatus(),
                savedCollege.getVersion(),
                outgoingSummary,
                new AssignCollegeAdminResponse.PendingAdminSummary(
                        incomingUser.getId(),
                        incomingUser.getEmail(),
                        incomingUser.getFirstName(),
                        incomingUser.getLastName(),
                        incomingUser.getStatus(),
                        incomingUser.getEmailVerifiedAt() != null,
                        expiresAt),
                sessionsRevokedCount);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public ResendInvitationResponse resendInvitation(Long collegeId, HttpServletRequest httpRequest) {
        collegeAccessGuard.requireSuperAdmin();

        // Lock 1: College row
        College college = collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException(
                        "COLLEGE_NOT_FOUND",
                        "College tenant not found.",
                        HttpStatus.NOT_FOUND));

        validateCollegeEligibleForAdminManagement(college);

        Long pendingUserId = college.getPendingAdminUserId();
        if (pendingUserId == null) {
            throw new AppException(
                    "NO_PENDING_ADMIN_INVITATION",
                    "This college does not have a pending College Admin invitation.",
                    HttpStatus.CONFLICT);
        }

        // Lock 2: User row
        User pendingUser = userRepository.findByIdWithLock(pendingUserId)
                .orElseThrow(() -> new AppException(
                        "NO_PENDING_ADMIN_INVITATION",
                        "Pending College Admin account was not found.",
                        HttpStatus.CONFLICT));

        if (pendingUser.getStatus() == UserStatus.ACTIVE) {
            throw new AppException(
                    "INVITATION_ALREADY_ACCEPTED",
                    "The pending College Admin invitation has already been accepted.",
                    HttpStatus.BAD_REQUEST);
        }
        if (pendingUser.getStatus() == UserStatus.SUSPENDED) {
            throw new AppException(
                    "AUTH_ACCOUNT_SUSPENDED",
                    "The pending user account is suspended and cannot receive invitations.",
                    HttpStatus.FORBIDDEN);
        }
        if (pendingUser.getStatus() != UserStatus.INACTIVE
                || pendingUser.isEmailReleased()
                || pendingUser.getRole() != Role.COLLEGE_ADMIN
                || !college.getId().equals(pendingUser.getCollegeId())) {
            throw new AppException(
                    "NO_PENDING_ADMIN_INVITATION",
                    "The pending College Admin assignment is no longer eligible.",
                    HttpStatus.CONFLICT);
        }

        // Cooldown check (DB-backed) + sliding-window rate limiting
        Instant now = Instant.now();
        long cooldownSeconds = securityProperties.getTokens().getInvitationResendCooldownSeconds();
        if (cooldownSeconds > 0) {
            Optional<AuthToken> latestTokenOpt = authTokenRepository
                    .findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(pendingUser.getId(), AuthTokenType.INVITATION);
            if (latestTokenOpt.isPresent()) {
                Instant allowedAt = latestTokenOpt.get().getCreatedAt().plusSeconds(cooldownSeconds);
                if (now.isBefore(allowedAt)) {
                    long retryAfter = Math.max(1L, Duration.between(now, allowedAt).toSeconds() + 1L);
                    throw new RateLimitExceededException(
                            "INVITATION_RESEND_COOLDOWN",
                            "Please wait before resending the invitation email.",
                            retryAfter);
                }
            }
        }
        userRateLimiter.checkCollegeInvitationResendRateLimit(college.getId(), httpRequest);

        // Lock 3: AuthTokens — revoke previous active INVITATION tokens and issue fresh 72h token
        Duration invitationTtl = Duration.ofHours(securityProperties.getTokens().getInvitationExpiryHours());
        Instant expiresAt = now.plus(invitationTtl);
        String rawToken = authTokenService.issueToken(
                pendingUser.getId(),
                AuthTokenType.INVITATION,
                pendingUser.getEmail(),
                invitationTtl);

        outboxEmailService.enqueue(
                "COLLEGE_ADMIN_INVITATION",
                pendingUser.getEmail(),
                "Reminder: You are invited as College Administrator - Acadlytic",
                "COLLEGE_ADMIN_INVITATION",
                Map.of(
                        "firstName", pendingUser.getFirstName(),
                        "legalName", college.getName(),
                        "collegeCode", college.getCode(),
                        "token", rawToken
                ));

        Long actorUserId = securityContextService.requireCurrentUserId();
        String clientIp = clientIpResolver.resolve(httpRequest);
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("collegeId", college.getId());
        metadata.put("collegeCode", college.getCode());
        metadata.put("pendingAdminId", pendingUser.getId());
        metadata.put("pendingAdminEmail", pendingUser.getEmail());
        metadata.put("expiresAt", expiresAt.toString());

        auditEventService.record(
                AuditEventType.COLLEGE_ADMIN_INVITATION_RESENT,
                actorUserId,
                Role.SUPER_ADMIN,
                pendingUser.getId(),
                college.getId(),
                AuditOutcome.SUCCESS,
                clientIp,
                metadata);

        log.info("Resent COLLEGE_ADMIN invitation for userId={} college id={}", pendingUser.getId(), college.getId());

        return new ResendInvitationResponse(
                college.getId(),
                pendingUser.getId(),
                pendingUser.getEmail(),
                expiresAt);
    }

    private void validateCollegeEligibleForAdminManagement(College college) {
        if (college.isPermanentlyRejected()) {
            throw new AppException(
                    "REGISTRATION_PERMANENTLY_REJECTED",
                    "Cannot manage administrator for a permanently rejected college.",
                    HttpStatus.CONFLICT);
        }
        if (college.getArchivedAt() != null) {
            throw new AppException(
                    "COLLEGE_ARCHIVED",
                    "Cannot manage administrator for an archived college.",
                    HttpStatus.CONFLICT);
        }
        if (college.getApprovalStatus() != CollegeApprovalStatus.APPROVED
                || college.getStatus() == CollegeStatus.PENDING_VERIFICATION) {
            throw new AppException(
                    "COLLEGE_NOT_APPROVED",
                    "College administrator assignment is only permitted for approved colleges.",
                    HttpStatus.CONFLICT);
        }
        if (college.getStatus() == CollegeStatus.INACTIVE) {
            throw new AppException(
                    "COLLEGE_INACTIVE",
                    "Cannot assign or invite administrator for an INACTIVE college. Reactivate the college first.",
                    HttpStatus.CONFLICT);
        }
    }

    private void validateIncomingUserEligibility(User incomingUser, User outgoingAdmin, Long targetCollegeId) {
        if (incomingUser == null) {
            return;
        }
        if (incomingUser.getRole() == Role.SUPER_ADMIN || !incomingUser.getRole().isActiveInMvp()) {
            throw new AppException(
                    "ROLE_INCOMPATIBLE",
                    "This user role cannot be assigned as College Administrator.",
                    HttpStatus.BAD_REQUEST);
        }
        if (incomingUser.getCollegeId() == null || !incomingUser.getCollegeId().equals(targetCollegeId)) {
            throw new AppException(
                    "USER_ALREADY_ASSOCIATED_WITH_TENANT",
                    "This email address is already associated with another college tenant.",
                    HttpStatus.CONFLICT);
        }
        if (incomingUser.getStatus() == UserStatus.SUSPENDED) {
            throw new AppException(
                    "AUTH_ACCOUNT_SUSPENDED",
                    "A suspended user account cannot be assigned or reactivated via admin succession.",
                    HttpStatus.FORBIDDEN);
        }
        if ((outgoingAdmin != null && incomingUser.getId().equals(outgoingAdmin.getId()))
                || incomingUser.getStatus() == UserStatus.ACTIVE) {
            throw new AppException(
                    "ADMIN_ALREADY_ASSIGNED",
                    "This user is already the active College Administrator for this college.",
                    HttpStatus.BAD_REQUEST);
        }
    }
}
