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
import com.acadlytic.modules.colleges.dto.ActiveAdminSummary;
import com.acadlytic.modules.colleges.dto.InviteCollegeAdminRequest;
import com.acadlytic.modules.colleges.dto.PendingAdminSummary;
import com.acadlytic.modules.colleges.dto.TargetAdminActionRequest;
import com.acadlytic.modules.colleges.dto.TenantAdminStateResponse;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.service.OutboxEmailService;
import com.acadlytic.security.ClientIpResolver;
import com.acadlytic.security.CollegeAccessGuard;
import com.acadlytic.security.SecurityContextService;
import com.acadlytic.security.SessionRevocationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class TenantAdminManagementService {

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

    public TenantAdminManagementService(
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
            UserRateLimiter userRateLimiter) {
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
    }

    @Transactional(readOnly = true)
    public TenantAdminStateResponse getAdministratorState() {
        College college = collegeAccessGuard.requireApprovedAndActiveOwnerCollege();
        return buildStateResponse(college);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public TenantAdminStateResponse inviteAdministrator(
            InviteCollegeAdminRequest request,
            HttpServletRequest httpRequest) {
        College current = collegeAccessGuard.requireApprovedAndActiveOwnerCollege();
        College college = lockCollege(current.getId());
        verifyCollegeVersion(college, request.expectedCollegeVersion());

        if (college.getPendingAdminUserId() != null) {
            throw new AppException(
                    "PENDING_INVITATION_ALREADY_EXISTS",
                    "A pending administrator invitation already exists. Cancel or resend it first.",
                    HttpStatus.CONFLICT);
        }

        Optional<User> occupiedSlot = findAssignedDelegatedAdmin(college.getId());
        if (occupiedSlot.isPresent()) {
            throw new AppException(
                    "ACTIVE_COLLEGE_ADMIN_ALREADY_EXISTS",
                    "An active or suspended delegated administrator is already assigned. Revoke access first.",
                    HttpStatus.CONFLICT);
        }

        String normalizedEmail = emailNormalizer.normalize(request.email());
        Optional<User> existingOpt = userRepository.findByEmailAndEmailReleasedFalse(normalizedEmail);
        User targetUser = existingOpt.flatMap(u -> userRepository.findByIdWithLock(u.getId())).orElse(null);

        boolean isReinstatement = false;
        if (targetUser != null) {
            if (targetUser.getRole() != Role.COLLEGE_ADMIN) {
                throw new AppException("ROLE_INCOMPATIBLE", "This account cannot be invited as College Administrator.", HttpStatus.BAD_REQUEST);
            }
            if (!college.getId().equals(targetUser.getCollegeId())) {
                throw new AppException("USER_ALREADY_ASSOCIATED_WITH_TENANT", "This email is already associated with another institution.", HttpStatus.CONFLICT);
            }
            if (targetUser.getStatus() == UserStatus.SUSPENDED) {
                throw new AppException("AUTH_ACCOUNT_SUSPENDED", "A security-suspended account cannot be reinstated.", HttpStatus.FORBIDDEN);
            }
            if (targetUser.getStatus() == UserStatus.ACTIVE) {
                throw new AppException("ADMIN_ALREADY_ASSIGNED", "This user is already active.", HttpStatus.CONFLICT);
            }
            if (targetUser.getRevokedAt() == null) {
                throw new AppException("USER_NOT_ELIGIBLE_FOR_REINSTATEMENT", "This account is not eligible for administrator reinstatement.", HttpStatus.CONFLICT);
            }
            isReinstatement = true;
        }

        String unusablePasswordHash = passwordEncoder.encode(UUID.randomUUID() + ":" + UUID.randomUUID());
        if (targetUser == null) {
            targetUser = new User();
            targetUser.setCollegeId(college.getId());
            targetUser.setEmail(normalizedEmail);
            targetUser.setFirstName(request.firstName().trim());
            targetUser.setLastName(request.lastName().trim());
            targetUser.setRole(Role.COLLEGE_ADMIN);
            targetUser.setStatus(UserStatus.INACTIVE);
            targetUser.setEmailVerifiedAt(null);
            targetUser.setEmailReleased(false);
            targetUser.setPasswordHash(unusablePasswordHash);
            targetUser = userRepository.saveAndFlush(targetUser);
        } else {
            targetUser.setFirstName(request.firstName().trim());
            targetUser.setLastName(request.lastName().trim());
            targetUser.setStatus(UserStatus.INACTIVE);
            targetUser.setPasswordHash(unusablePasswordHash);
            targetUser.setFailedLoginAttempts(0);
            targetUser.setLockedUntil(null);
            targetUser = userRepository.saveAndFlush(targetUser);
        }

        Duration ttl = Duration.ofHours(securityProperties.getTokens().getInvitationExpiryHours());
        String rawToken = authTokenService.issueToken(targetUser.getId(), AuthTokenType.INVITATION, targetUser.getEmail(), ttl);

        college.setPendingAdminUserId(targetUser.getId());
        College savedCollege = collegeRepository.saveAndFlush(college);

        outboxEmailService.enqueue(
                "COLLEGE_ADMIN_INVITATION",
                targetUser.getEmail(),
                "You are invited as College Administrator - Acadlytic",
                "COLLEGE_ADMIN_INVITATION",
                Map.of(
                        "firstName", targetUser.getFirstName(),
                        "legalName", savedCollege.getName(),
                        "collegeCode", savedCollege.getCode(),
                        "token", rawToken
                ));

        Long actorUserId = securityContextService.requireCurrentUserId();
        String clientIp = clientIpResolver.resolve(httpRequest);
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("collegeId", savedCollege.getId());
        meta.put("targetUserId", targetUser.getId());
        meta.put("targetEmail", targetUser.getEmail());
        meta.put("reinstatement", isReinstatement);

        auditEventService.record(
                isReinstatement ? AuditEventType.COLLEGE_ADMIN_REINSTATED : AuditEventType.COLLEGE_ADMIN_INVITATION_SENT,
                actorUserId, Role.COLLEGE_OWNER, targetUser.getId(), savedCollege.getId(),
                AuditOutcome.SUCCESS, clientIp, meta);

        return buildStateResponse(savedCollege);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public TenantAdminStateResponse resendPendingInvitation(
            TargetAdminActionRequest request,
            HttpServletRequest httpRequest) {
        College current = collegeAccessGuard.requireApprovedAndActiveOwnerCollege();
        College college = lockCollege(current.getId());
        verifyCollegeVersion(college, request.expectedCollegeVersion());

        Long pendingUserId = college.getPendingAdminUserId();
        if (pendingUserId == null || !pendingUserId.equals(request.expectedTargetUserId())) {
            throw new AppException("STALE_ADMIN_STATE", "The pending invitation has changed. Please refresh.", HttpStatus.CONFLICT);
        }

        User pendingUser = userRepository.findByIdWithLock(pendingUserId)
                .orElseThrow(() -> new AppException("NO_PENDING_ADMIN_INVITATION", "Pending administrator not found.", HttpStatus.CONFLICT));

        if (pendingUser.getStatus() == UserStatus.SUSPENDED) {
            throw new AppException("AUTH_ACCOUNT_SUSPENDED", "Pending user is suspended.", HttpStatus.FORBIDDEN);
        }
        if (pendingUser.getStatus() != UserStatus.INACTIVE || pendingUser.getRole() != Role.COLLEGE_ADMIN) {
            throw new AppException("NO_PENDING_ADMIN_INVITATION", "Pending invitation is no longer eligible.", HttpStatus.CONFLICT);
        }

        Instant now = Instant.now();
        long cooldownSeconds = securityProperties.getTokens().getInvitationResendCooldownSeconds();
        if (cooldownSeconds > 0) {
            Optional<AuthToken> latest = authTokenRepository.findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(
                    pendingUser.getId(), AuthTokenType.INVITATION);
            if (latest.isPresent()) {
                Instant allowedAt = latest.get().getCreatedAt().plusSeconds(cooldownSeconds);
                if (now.isBefore(allowedAt)) {
                    long retryAfter = Math.max(1L, Duration.between(now, allowedAt).toSeconds() + 1L);
                    throw new RateLimitExceededException("INVITATION_RESEND_COOLDOWN", "Please wait before resending the invitation.", retryAfter);
                }
            }
        }
        userRateLimiter.checkCollegeInvitationResendRateLimit(college.getId(), httpRequest);

        Duration ttl = Duration.ofHours(securityProperties.getTokens().getInvitationExpiryHours());
        String rawToken = authTokenService.issueToken(pendingUser.getId(), AuthTokenType.INVITATION, pendingUser.getEmail(), ttl);

        bumpCollegeVersion(college, now);
        College savedCollege = collegeRepository.saveAndFlush(college);

        outboxEmailService.enqueue(
                "COLLEGE_ADMIN_INVITATION",
                pendingUser.getEmail(),
                "Reminder: You are invited as College Administrator - Acadlytic",
                "COLLEGE_ADMIN_INVITATION",
                Map.of(
                        "firstName", pendingUser.getFirstName(),
                        "legalName", savedCollege.getName(),
                        "collegeCode", savedCollege.getCode(),
                        "token", rawToken
                ));

        auditEventService.record(
                AuditEventType.COLLEGE_ADMIN_INVITATION_RESENT,
                securityContextService.requireCurrentUserId(), Role.COLLEGE_OWNER,
                pendingUser.getId(), savedCollege.getId(), AuditOutcome.SUCCESS,
                clientIpResolver.resolve(httpRequest),
                Map.of("collegeId", savedCollege.getId(), "targetUserId", pendingUser.getId()));

        return buildStateResponse(savedCollege);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public TenantAdminStateResponse cancelPendingInvitation(
            Long expectedCollegeVersion,
            Long expectedTargetUserId,
            HttpServletRequest httpRequest) {
        College current = collegeAccessGuard.requireApprovedAndActiveOwnerCollege();
        College college = lockCollege(current.getId());
        verifyCollegeVersion(college, expectedCollegeVersion);

        Long pendingUserId = college.getPendingAdminUserId();
        if (pendingUserId == null || !pendingUserId.equals(expectedTargetUserId)) {
            throw new AppException("STALE_ADMIN_STATE", "The pending invitation has changed. Please refresh.", HttpStatus.CONFLICT);
        }

        User pendingUser = userRepository.findByIdWithLock(pendingUserId)
                .orElseThrow(() -> new AppException("NO_PENDING_ADMIN_INVITATION", "Pending administrator not found.", HttpStatus.CONFLICT));

        Instant now = Instant.now();
        authTokenService.revokeActiveTokensForUser(pendingUser.getId(), AuthTokenType.INVITATION, now);

        if (pendingUser.getStatus() == UserStatus.INACTIVE
                && pendingUser.getEmailVerifiedAt() == null
                && pendingUser.getRevokedAt() == null
                && !pendingUser.isEmailReleased()) {
            pendingUser.setEmailReleased(true);
            userRepository.saveAndFlush(pendingUser);
        }

        college.setPendingAdminUserId(null);
        College savedCollege = collegeRepository.saveAndFlush(college);

        auditEventService.record(
                AuditEventType.COLLEGE_ADMIN_INVITATION_CANCELLED,
                securityContextService.requireCurrentUserId(), Role.COLLEGE_OWNER,
                pendingUser.getId(), savedCollege.getId(), AuditOutcome.SUCCESS,
                clientIpResolver.resolve(httpRequest),
                Map.of("collegeId", savedCollege.getId(), "targetUserId", pendingUser.getId()));

        return buildStateResponse(savedCollege);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public TenantAdminStateResponse revokeActiveAdministrator(
            TargetAdminActionRequest request,
            HttpServletRequest httpRequest) {
        College current = collegeAccessGuard.requireApprovedAndActiveOwnerCollege();
        College college = lockCollege(current.getId());
        verifyCollegeVersion(college, request.expectedCollegeVersion());

        User targetUser = userRepository.findByIdWithLock(request.expectedTargetUserId())
                .orElseThrow(() -> new AppException("STALE_ADMIN_STATE", "Administrator account not found.", HttpStatus.CONFLICT));

        if (!college.getId().equals(targetUser.getCollegeId()) || targetUser.getRole() != Role.COLLEGE_ADMIN) {
            throw new AppException("ACCESS_DENIED", "Target user is not a delegated administrator of this college.", HttpStatus.FORBIDDEN);
        }
        if (targetUser.getStatus() != UserStatus.ACTIVE && targetUser.getStatus() != UserStatus.SUSPENDED) {
            throw new AppException("STALE_ADMIN_STATE", "Administrator is already inactive.", HttpStatus.CONFLICT);
        }

        Instant now = Instant.now();
        boolean wasSecuritySuspended = targetUser.getStatus() == UserStatus.SUSPENDED;
        targetUser.setStatus(UserStatus.INACTIVE);
        if (!wasSecuritySuspended) {
            targetUser.setRevokedAt(now);
        }
        targetUser.setPasswordHash(passwordEncoder.encode(UUID.randomUUID() + ":" + UUID.randomUUID()));
        targetUser.setPendingEmail(null);
        userRepository.saveAndFlush(targetUser);

        for (AuthTokenType type : AuthTokenType.values()) {
            authTokenService.revokeActiveTokensForUser(targetUser.getId(), type, now);
        }

        bumpCollegeVersion(college, now);
        College savedCollege = collegeRepository.saveAndFlush(college);

        auditEventService.record(
                AuditEventType.COLLEGE_ADMIN_REVOKED,
                securityContextService.requireCurrentUserId(), Role.COLLEGE_OWNER,
                targetUser.getId(), savedCollege.getId(), AuditOutcome.SUCCESS,
                clientIpResolver.resolve(httpRequest),
                Map.of("collegeId", savedCollege.getId(), "targetUserId", targetUser.getId(), "wasSuspended", wasSecuritySuspended));

        sessionRevocationService.revokeAllSessionsForUser(targetUser.getId());

        return buildStateResponse(savedCollege);
    }

    private College lockCollege(Long collegeId) {
        return collegeRepository.findByIdWithLock(collegeId)
                .orElseThrow(() -> new AppException("COLLEGE_NOT_FOUND", "College tenant not found.", HttpStatus.NOT_FOUND));
    }

    private void verifyCollegeVersion(College college, Long expectedVersion) {
        if (expectedVersion == null || !expectedVersion.equals(college.getVersion())) {
            throw new AppException(
                    "STALE_COLLEGE_VERSION",
                    "The college administrator state has changed. Please refresh and try again.",
                    HttpStatus.CONFLICT);
        }
    }

    private void bumpCollegeVersion(College college, Instant now) {
        Instant currentUpdatedAt = college.getUpdatedAt();
        college.setUpdatedAt(currentUpdatedAt != null && !now.isAfter(currentUpdatedAt)
                ? currentUpdatedAt.plusMillis(1)
                : now);
    }

    private Optional<User> findAssignedDelegatedAdmin(Long collegeId) {
        return userRepository.findByCollegeId(collegeId).stream()
                .filter(u -> u.getRole() == Role.COLLEGE_ADMIN
                        && (u.getStatus() == UserStatus.ACTIVE || u.getStatus() == UserStatus.SUSPENDED))
                .findFirst();
    }

    private TenantAdminStateResponse buildStateResponse(College college) {
        ActiveAdminSummary ownerSummary = userRepository.findByCollegeIdAndRoleAndStatus(
                        college.getId(), Role.COLLEGE_OWNER, UserStatus.ACTIVE)
                .map(this::toSummary)
                .orElse(null);

        ActiveAdminSummary activeAdmin = findAssignedDelegatedAdmin(college.getId())
                .map(this::toSummary)
                .orElse(null);

        PendingAdminSummary pending = null;
        if (college.getPendingAdminUserId() != null) {
            pending = userRepository.findById(college.getPendingAdminUserId())
                    .filter(u -> u.getStatus() == UserStatus.INACTIVE)
                    .map(u -> {
                        Instant expiresAt = authTokenRepository
                                .findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(u.getId(), AuthTokenType.INVITATION)
                                .map(AuthToken::getExpiresAt)
                                .orElse(null);
                        return new PendingAdminSummary(
                                u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(),
                                u.getStatus(), u.getEmailVerifiedAt() != null, expiresAt);
                    })
                    .orElse(null);
        }

        return new TenantAdminStateResponse(ownerSummary, activeAdmin, pending, college.getVersion(), true);
    }

    private ActiveAdminSummary toSummary(User u) {
        return new ActiveAdminSummary(
                u.getId(), u.getId(), u.getFirstName(), u.getLastName(),
                u.getFullName(), u.getEmail(), u.getStatus(), u.getEmailVerifiedAt() != null);
    }
}
