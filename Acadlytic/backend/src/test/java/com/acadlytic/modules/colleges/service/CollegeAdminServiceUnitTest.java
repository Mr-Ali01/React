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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CollegeAdminServiceUnitTest {

    @Mock
    private CollegeRepository collegeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private AuthTokenRepository authTokenRepository;
    @Mock
    private AuthTokenService authTokenService;
    @Mock
    private OutboxEmailService outboxEmailService;
    @Mock
    private AuditEventService auditEventService;
    @Mock
    private SessionRevocationService sessionRevocationService;
    @Mock
    private CollegeAccessGuard collegeAccessGuard;
    @Mock
    private SecurityContextService securityContextService;
    @Mock
    private ClientIpResolver clientIpResolver;
    @Mock
    private UserRateLimiter userRateLimiter;
    @Mock
    private EntityManager entityManager;
    @Mock
    private HttpServletRequest httpRequest;

    private PasswordEncoder passwordEncoder;
    private SecurityProperties securityProperties;
    private CollegeAdminService service;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        securityProperties = new SecurityProperties();
        service = new CollegeAdminService(
                collegeRepository,
                userRepository,
                authTokenRepository,
                authTokenService,
                outboxEmailService,
                auditEventService,
                sessionRevocationService,
                collegeAccessGuard,
                securityContextService,
                clientIpResolver,
                new EmailNormalizer(),
                passwordEncoder,
                securityProperties,
                userRateLimiter,
                entityManager);

        lenient().when(securityContextService.requireCurrentUserId()).thenReturn(999L);
        lenient().when(clientIpResolver.resolve(any())).thenReturn("127.0.0.1");
    }

    private College activeCollege(Long id, Long version) {
        College c = new College();
        c.setId(id);
        c.setName("Apex Institute");
        c.setCode("APEX-01");
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        c.setVersion(version);
        return c;
    }

    private User adminUser(Long id, Long collegeId, String email, UserStatus status, Instant verifiedAt) {
        User u = new User();
        u.setId(id);
        u.setCollegeId(collegeId);
        u.setEmail(email);
        u.setFirstName("Old");
        u.setLastName("Admin");
        u.setRole(Role.COLLEGE_ADMIN);
        u.setStatus(status);
        u.setEmailVerifiedAt(verifiedAt);
        u.setPasswordHash("existing-hash");
        return u;
    }

    @Test
    @DisplayName("Assign new email replaces active admin, revokes sessions, enqueues outbox, audits without raw token")
    void assignCollegeAdmin_ReplacesActiveAdmin() {
        College college = activeCollege(10L, 1L);
        User outgoing = adminUser(20L, 10L, "old@apex.edu", UserStatus.ACTIVE, Instant.now());

        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.of(outgoing));
        when(userRepository.findByEmailAndEmailReleasedFalse("new@apex.edu")).thenReturn(Optional.empty());
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(outgoing));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(30L);
            return u;
        });
        when(sessionRevocationService.revokeAllSessionsForUser(20L)).thenReturn(2);
        when(authTokenService.issueToken(eq(30L), eq(AuthTokenType.INVITATION), eq("new@apex.edu"), any()))
                .thenReturn("RAW_SECRET_TOKEN_123");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        AssignCollegeAdminResponse resp = service.assignCollegeAdmin(
                10L,
                new AssignCollegeAdminRequest("NEW@apex.edu", "Priya", "Sharma", "Outgoing resigned", 1L),
                httpRequest);

        assertThat(outgoing.getStatus()).isEqualTo(UserStatus.INACTIVE);
        assertThat(college.getPendingAdminUserId()).isEqualTo(30L);
        assertThat(resp.sessionsRevokedCount()).isEqualTo(2);
        assertThat(resp.outgoingAdmin().userId()).isEqualTo(20L);
        assertThat(resp.pendingAdmin().userId()).isEqualTo(30L);
        assertThat(resp.pendingAdmin().status()).isEqualTo(UserStatus.INACTIVE);

        verify(sessionRevocationService).revokeAllSessionsForUser(20L);
        verify(outboxEmailService).enqueue(eq("COLLEGE_ADMIN_INVITATION"), eq("new@apex.edu"), any(), eq("COLLEGE_ADMIN_INVITATION"), anyMap());

        ArgumentCaptor<Map<String, Object>> metaCaptor = ArgumentCaptor.forClass(Map.class);
        verify(auditEventService).record(eq(AuditEventType.COLLEGE_ADMIN_REPLACED), eq(999L), eq(Role.SUPER_ADMIN),
                eq(30L), eq(10L), eq(AuditOutcome.SUCCESS), eq("127.0.0.1"), metaCaptor.capture());
        assertThat(metaCaptor.getValue().toString()).doesNotContain("RAW_SECRET_TOKEN_123");
    }

    @Test
    @DisplayName("Assign initial admin when no active admin exists records COLLEGE_ADMIN_ASSIGNED")
    void assignCollegeAdmin_InitialAssignment() {
        College college = activeCollege(10L, 0L);
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("first@apex.edu")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(31L);
            return u;
        });
        when(authTokenService.issueToken(eq(31L), eq(AuthTokenType.INVITATION), eq("first@apex.edu"), any()))
                .thenReturn("RAW_TOKEN");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        AssignCollegeAdminResponse resp = service.assignCollegeAdmin(
                10L,
                new AssignCollegeAdminRequest("first@apex.edu", "First", "Admin", "Initial setup", 0L),
                httpRequest);

        assertThat(resp.outgoingAdmin()).isNull();
        verify(auditEventService).record(eq(AuditEventType.COLLEGE_ADMIN_ASSIGNED), anyLong(), any(), anyLong(), anyLong(), any(), any(), anyMap());
    }

    @Test
    @DisplayName("Assign on SUSPENDED college succeeds while preserving SUSPENDED status")
    void assignCollegeAdmin_SuspendedCollegeAllowedAndPreserved() {
        College college = activeCollege(10L, 1L);
        college.setStatus(CollegeStatus.SUSPENDED);
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("sub@apex.edu")).thenReturn(Optional.empty());
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(32L);
            return u;
        });
        when(authTokenService.issueToken(any(), any(), any(), any())).thenReturn("RAW");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        AssignCollegeAdminResponse resp = service.assignCollegeAdmin(
                10L,
                new AssignCollegeAdminRequest("sub@apex.edu", "Sub", "Admin", "Suspended replacement", 1L),
                httpRequest);

        assertThat(college.getStatus()).isEqualTo(CollegeStatus.SUSPENDED);
        assertThat(resp.collegeStatus()).isEqualTo(CollegeStatus.SUSPENDED);
    }

    @Test
    @DisplayName("Assign on INACTIVE college is rejected with 409 COLLEGE_INACTIVE")
    void assignCollegeAdmin_InactiveCollegeRejected() {
        College college = activeCollege(10L, 1L);
        college.setStatus(CollegeStatus.INACTIVE);
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));

        assertThatThrownBy(() -> service.assignCollegeAdmin(
                10L, new AssignCollegeAdminRequest("a@b.com", "A", "B", "Reason here", 1L), httpRequest))
                .isInstanceOf(AppException.class)
                .satisfies(e -> {
                    AppException ex = (AppException) e;
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("COLLEGE_INACTIVE");
                });
    }

    @Test
    @DisplayName("Stale expectedVersion rejected with 409 STALE_COLLEGE_VERSION")
    void assignCollegeAdmin_StaleVersionRejected() {
        College college = activeCollege(10L, 3L);
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));

        assertThatThrownBy(() -> service.assignCollegeAdmin(
                10L, new AssignCollegeAdminRequest("a@b.com", "A", "B", "Reason here", 2L), httpRequest))
                .isInstanceOf(AppException.class)
                .satisfies(e -> {
                    AppException ex = (AppException) e;
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ex.getErrorCode()).isEqualTo("STALE_COLLEGE_VERSION");
                });
    }

    @Test
    @DisplayName("Cross-tenant user rejected with 409 USER_ALREADY_ASSOCIATED_WITH_TENANT")
    void assignCollegeAdmin_CrossTenantRejected() {
        College college = activeCollege(10L, 1L);
        User otherCollegeUser = adminUser(40L, 99L, "other@other.edu", UserStatus.ACTIVE, Instant.now());
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("other@other.edu")).thenReturn(Optional.of(otherCollegeUser));
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(otherCollegeUser));

        assertThatThrownBy(() -> service.assignCollegeAdmin(
                10L, new AssignCollegeAdminRequest("other@other.edu", "A", "B", "Reason here", 1L), httpRequest))
                .isInstanceOf(AppException.class)
                .satisfies(e -> assertThat(((AppException) e).getErrorCode()).isEqualTo("USER_ALREADY_ASSOCIATED_WITH_TENANT"));
    }

    @Test
    @DisplayName("SUPER_ADMIN and suspended incoming user rejected")
    void assignCollegeAdmin_IncompatibleRoleAndSuspendedUserRejected() {
        College college = activeCollege(10L, 1L);
        User superAdmin = adminUser(41L, null, "sa@acadlytic.com", UserStatus.ACTIVE, Instant.now());
        superAdmin.setRole(Role.SUPER_ADMIN);
        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("sa@acadlytic.com")).thenReturn(Optional.of(superAdmin));
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(superAdmin));

        assertThatThrownBy(() -> service.assignCollegeAdmin(
                10L, new AssignCollegeAdminRequest("sa@acadlytic.com", "A", "B", "Reason here", 1L), httpRequest))
                .isInstanceOf(AppException.class)
                .satisfies(e -> assertThat(((AppException) e).getErrorCode()).isEqualTo("ROLE_INCOMPATIBLE"));

        User suspendedUser = adminUser(42L, 10L, "susp@apex.edu", UserStatus.SUSPENDED, Instant.now());
        when(userRepository.findByEmailAndEmailReleasedFalse("susp@apex.edu")).thenReturn(Optional.of(suspendedUser));
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(suspendedUser));

        assertThatThrownBy(() -> service.assignCollegeAdmin(
                10L, new AssignCollegeAdminRequest("susp@apex.edu", "A", "B", "Reason here", 1L), httpRequest))
                .isInstanceOf(AppException.class)
                .satisfies(e -> assertThat(((AppException) e).getErrorCode()).isEqualTo("AUTH_ACCOUNT_SUSPENDED"));
    }

    @Test
    @DisplayName("Superseding unverified pending invitee releases email without mutating email string")
    void assignCollegeAdmin_SupersedesUnverifiedPendingInviteeReleasesEmail() {
        College college = activeCollege(10L, 1L);
        college.setPendingAdminUserId(50L);
        User priorPending = adminUser(50L, 10L, "pending1@apex.edu", UserStatus.INACTIVE, null);

        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("pending2@apex.edu")).thenReturn(Optional.empty());
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(priorPending));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(51L);
            return u;
        });
        when(authTokenService.issueToken(any(), any(), any(), any())).thenReturn("RAW");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        service.assignCollegeAdmin(10L, new AssignCollegeAdminRequest("pending2@apex.edu", "New", "Inv", "Supersede", 1L), httpRequest);

        assertThat(priorPending.isEmailReleased()).isTrue();
        assertThat(priorPending.getEmail()).isEqualTo("pending1@apex.edu");
        verify(authTokenService).revokeActiveTokensForUser(eq(50L), eq(AuthTokenType.INVITATION), any());
    }

    @Test
    @DisplayName("Superseding verified former admin does NOT release email")
    void assignCollegeAdmin_SupersedesVerifiedFormerAdminDoesNotReleaseEmail() {
        College college = activeCollege(10L, 1L);
        college.setPendingAdminUserId(50L);
        User priorVerified = adminUser(50L, 10L, "former@apex.edu", UserStatus.INACTIVE, Instant.now());

        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("pending2@apex.edu")).thenReturn(Optional.empty());
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(priorVerified));
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) u.setId(51L);
            return u;
        });
        when(authTokenService.issueToken(any(), any(), any(), any())).thenReturn("RAW");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        service.assignCollegeAdmin(10L, new AssignCollegeAdminRequest("pending2@apex.edu", "New", "Inv", "Supersede", 1L), httpRequest);

        assertThat(priorVerified.isEmailReleased()).isFalse();
        verify(authTokenService).revokeActiveTokensForUser(eq(50L), eq(AuthTokenType.INVITATION), any());
    }

    @Test
    @DisplayName("Reassigning same pending invitee forces College OPTIMISTIC_FORCE_INCREMENT")
    void assignCollegeAdmin_SamePendingInviteeForcesVersionIncrement() {
        College college = activeCollege(10L, 1L);
        college.setPendingAdminUserId(50L);
        User samePending = adminUser(50L, 10L, "pending1@apex.edu", UserStatus.INACTIVE, null);

        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByCollegeIdAndRoleAndStatus(10L, Role.COLLEGE_ADMIN, UserStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(userRepository.findByEmailAndEmailReleasedFalse("pending1@apex.edu")).thenReturn(Optional.of(samePending));
        when(userRepository.findAllByIdInWithLock(anyCollection())).thenReturn(List.of(samePending));
        when(userRepository.saveAndFlush(any(User.class))).thenReturn(samePending);
        when(authTokenService.issueToken(any(), any(), any(), any())).thenReturn("RAW");
        when(collegeRepository.saveAndFlush(college)).thenReturn(college);

        Instant previousUpdatedAt = Instant.now().minusSeconds(60);
        college.setUpdatedAt(previousUpdatedAt);

        service.assignCollegeAdmin(10L, new AssignCollegeAdminRequest("pending1@apex.edu", "Updated", "Name", "Refresh invite", 1L), httpRequest);

        assertThat(college.getUpdatedAt()).isAfter(previousUpdatedAt);
        assertThat(samePending.isEmailReleased()).isFalse();
    }

    @Test
    @DisplayName("Resend invitation enforces cooldown and succeeds after cooldown without saving college")
    void resendInvitation_CooldownAndSuccess() {
        College college = activeCollege(10L, 2L);
        college.setPendingAdminUserId(60L);
        User pending = adminUser(60L, 10L, "p@apex.edu", UserStatus.INACTIVE, null);

        AuthToken recentToken = new AuthToken();
        recentToken.setCreatedAt(Instant.now().minusSeconds(10));

        when(collegeRepository.findByIdWithLock(10L)).thenReturn(Optional.of(college));
        when(userRepository.findByIdWithLock(60L)).thenReturn(Optional.of(pending));
        when(authTokenRepository.findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(60L, AuthTokenType.INVITATION))
                .thenReturn(Optional.of(recentToken));

        assertThatThrownBy(() -> service.resendInvitation(10L, httpRequest))
                .isInstanceOf(RateLimitExceededException.class)
                .satisfies(e -> assertThat(((RateLimitExceededException) e).getErrorCode()).isEqualTo("INVITATION_RESEND_COOLDOWN"));

        // Now simulate token older than 60s
        recentToken.setCreatedAt(Instant.now().minusSeconds(120));
        when(authTokenService.issueToken(eq(60L), eq(AuthTokenType.INVITATION), eq("p@apex.edu"), any()))
                .thenReturn("NEW_RAW_TOKEN");

        ResendInvitationResponse resp = service.resendInvitation(10L, httpRequest);
        assertThat(resp.pendingAdminUserId()).isEqualTo(60L);
        verify(collegeRepository, never()).saveAndFlush(any());
        verify(outboxEmailService).enqueue(eq("COLLEGE_ADMIN_INVITATION"), eq("p@apex.edu"), any(), eq("COLLEGE_ADMIN_INVITATION"), anyMap());
        verify(auditEventService).record(eq(AuditEventType.COLLEGE_ADMIN_INVITATION_RESENT), anyLong(), any(), eq(60L), eq(10L), any(), any(), anyMap());
    }
}
