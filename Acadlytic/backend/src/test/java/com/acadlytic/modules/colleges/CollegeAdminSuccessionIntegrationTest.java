package com.acadlytic.modules.colleges;

import com.acadlytic.modules.auth.entity.AuditEvent;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.AuthToken;
import com.acadlytic.modules.auth.entity.AuthTokenType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.auth.repository.AuthTokenRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.auth.service.AuditEventService;
import com.acadlytic.modules.auth.service.AuthTokenService;
import com.acadlytic.modules.auth.service.UserRateLimiter;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.entity.OutboxEmail;
import com.acadlytic.modules.outbox.repository.OutboxEmailRepository;
import com.acadlytic.modules.outbox.service.OutboxEmailService;
import com.acadlytic.security.SessionRevocationService;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-End Testcontainers MySQL 8.0.36 Integration Tests for Phase 04, Module 4.4:
 * College Admin Assignment & Succession (Backend + Security).
 */
class CollegeAdminSuccessionIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private CollegeRepository collegeRepository;
    @Autowired
    private CollegeRegistrationRepository registrationRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AuthTokenRepository authTokenRepository;
    @Autowired
    private AuthTokenService authTokenService;
    @Autowired
    private OutboxEmailRepository outboxEmailRepository;
    @Autowired
    private AuditEventRepository auditEventRepository;
    @Autowired
    private SessionRevocationService sessionRevocationService;
    @Autowired
    private UserRateLimiter userRateLimiter;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @SpyBean
    private OutboxEmailService outboxEmailService;
    @SpyBean
    private AuditEventService auditEventService;

    private User superAdmin;
    private College collegeA;
    private User adminA;
    private College collegeB;
    private User adminB;

    private AuthCookies superAdminCookies;
    private AuthCookies adminACookies;

    @BeforeEach
    void setUp() throws Exception {
        Mockito.reset(outboxEmailService, auditEventService);
        userRateLimiter.clear();
        jdbcTemplate.update("UPDATE colleges SET pending_admin_user_id = NULL");
        jdbcTemplate.update("UPDATE colleges SET current_registration_id = NULL");
        jdbcTemplate.update("DELETE FROM SPRING_SESSION_ATTRIBUTES");
        jdbcTemplate.update("DELETE FROM SPRING_SESSION");
        authTokenRepository.deleteAll();
        outboxEmailRepository.deleteAll();
        auditEventRepository.deleteAll();
        registrationRepository.deleteAll();
        userRepository.deleteAll();
        collegeRepository.deleteAll();

        superAdmin = createUser("superadmin@acadlytic.com", Role.SUPER_ADMIN, null, UserStatus.ACTIVE, Instant.now());

        collegeA = createCollege("Apex Institute", "APEX-101", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        adminA = createUser("admin.a@apex.edu", Role.COLLEGE_ADMIN, collegeA.getId(), UserStatus.ACTIVE, Instant.now());

        collegeB = createCollege("Beacon College", "BEACON-202", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        adminB = createUser("admin.b@beacon.edu", Role.COLLEGE_ADMIN, collegeB.getId(), UserStatus.ACTIVE, Instant.now());

        superAdminCookies = loginAndGetCookies("superadmin@acadlytic.com", "SuperSecure!123");
        adminACookies = loginAndGetCookies("admin.a@apex.edu", "SuperSecure!123");
    }

    @AfterEach
    void tearDownPendingPointer() {
        jdbcTemplate.update("UPDATE colleges SET pending_admin_user_id = NULL");
    }

    private College createCollege(String name, String code, CollegeApprovalStatus approvalStatus, CollegeStatus status) {
        College c = new College();
        c.setName(name);
        c.setCode(code);
        c.setApprovalStatus(approvalStatus);
        c.setStatus(status);
        return collegeRepository.saveAndFlush(c);
    }

    private User createUser(String email, Role role, Long collegeId, UserStatus status, Instant verifiedAt) {
        User u = new User();
        u.setEmail(email);
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setCollegeId(collegeId);
        u.setStatus(status);
        u.setEmailVerifiedAt(verifiedAt);
        u.setPasswordHash(passwordEncoder.encode("SuperSecure!123"));
        return userRepository.saveAndFlush(u);
    }

    private record AuthCookies(Cookie sessionCookie, Cookie xsrfCookie) {}

    private AuthCookies loginAndGetCookies(String email, String password) throws Exception {
        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie xsrf = csrfResult.getResponse().getCookie("XSRF-TOKEN");

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();

        Cookie session = loginResult.getResponse().getCookie("ACADLYTIC_SID");
        Cookie updatedXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
        return new AuthCookies(session, updatedXsrf != null ? updatedXsrf : xsrf);
    }

    private Cookie fetchCsrfCookie() throws Exception {
        return mockMvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
    }

    private Map<String, Object> assignPayload(String email, String firstName, String lastName, String reason, Long expectedVersion) {
        return Map.of(
                "email", email,
                "firstName", firstName,
                "lastName", lastName,
                "reason", reason,
                "expectedVersion", expectedVersion
        );
    }

    private String extractLatestInvitationTokenFor(String recipientEmail) throws Exception {
        List<OutboxEmail> emails = outboxEmailRepository.findAll();
        OutboxEmail latest = emails.stream()
                .filter(e -> "COLLEGE_ADMIN_INVITATION".equals(e.getTemplateKey())
                        && recipientEmail.equalsIgnoreCase(e.getRecipientEmail()))
                .reduce((first, second) -> second)
                .orElseThrow(() -> new IllegalStateException("No invitation outbox email found for " + recipientEmail));
        Map<String, Object> payload = objectMapper.readValue(latest.getPayloadJson(), new TypeReference<>() {});
        return String.valueOf(payload.get("token"));
    }

    @Test
    @DisplayName("01: Authorization & CSRF enforcement on PUT /admin and POST /resend-invitation")
    void testAuthorizationAndCsrf() throws Exception {
        Map<String, Object> payload = assignPayload("new@apex.edu", "New", "Admin", "Change admin", collegeA.getVersion());

        // COLLEGE_ADMIN forbidden
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(adminACookies.sessionCookie(), adminACookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", adminACookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode", is("ACCESS_DENIED")));

        // Unauthenticated
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode", is("AUTH_UNAUTHENTICATED")));

        // Missing CSRF
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode", is("CSRF_TOKEN_INVALID")));
    }

    @Test
    @DisplayName("02: Non-existent, unapproved, archived, and permanently rejected colleges rejected")
    void testIneligibleCollegesRejected() throws Exception {
        mockMvc.perform(put("/api/v1/super-admin/colleges/999999/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("a@b.com", "A", "B", "Valid reason", 0L))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_NOT_FOUND")));

        College unapproved = createCollege("Pending", "PEND-1", CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION);
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + unapproved.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("a@b.com", "A", "B", "Valid reason", unapproved.getVersion()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_NOT_APPROVED")));

        College archived = createCollege("Archived", "ARCH-1", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        archived.setArchivedAt(Instant.now());
        archived = collegeRepository.saveAndFlush(archived);
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + archived.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("a@b.com", "A", "B", "Valid reason", archived.getVersion()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_ARCHIVED")));

        College rejected = createCollege("Rejected", "REJ-1", CollegeApprovalStatus.REJECTED, CollegeStatus.INACTIVE);
        rejected.setPermanentlyRejected(true);
        rejected = collegeRepository.saveAndFlush(rejected);
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + rejected.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("a@b.com", "A", "B", "Valid reason", rejected.getVersion()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("REGISTRATION_PERMANENTLY_REJECTED")));
    }

    @Test
    @DisplayName("03: INACTIVE college admin replacement is prohibited (409 COLLEGE_INACTIVE)")
    void testInactiveCollegeRejected() throws Exception {
        collegeA.setStatus(CollegeStatus.INACTIVE);
        collegeA = collegeRepository.saveAndFlush(collegeA);

        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("new@apex.edu", "New", "Admin", "Inactive test", collegeA.getVersion()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_INACTIVE")));
    }

    @Test
    @DisplayName("04: SUSPENDED college admin replacement allowed while preserving SUSPENDED status; login stays blocked")
    void testSuspendedCollegeAllowedPreservesSuspendedStatus() throws Exception {
        collegeA.setStatus(CollegeStatus.SUSPENDED);
        collegeA = collegeRepository.saveAndFlush(collegeA);

        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("sub@apex.edu", "Sub", "Admin", "Replace compromised admin", collegeA.getVersion()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collegeStatus", is("SUSPENDED")));

        College reloaded = collegeRepository.findById(collegeA.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(CollegeStatus.SUSPENDED);

        // New invitee can accept invitation while college is SUSPENDED
        String rawToken = extractLatestInvitationTokenFor("sub@apex.edu");
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "NewStrongPass!99"))))
                .andExpect(status().isOk());

        // Login remains blocked with 403 COLLEGE_SUSPENDED (Module 4.2 rule preserved)
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "sub@apex.edu", "password", "NewStrongPass!99"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_SUSPENDED")));
    }

    @Test
    @DisplayName("05: College @Version increments on every assignment (including same pending invitee); stale version rejected")
    void testCollegeVersionIncrementAndStaleVersion() throws Exception {
        Long initialVersion = collegeA.getVersion();

        // First replacement
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("next1@apex.edu", "Next", "One", "First switch", initialVersion))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collegeVersion", is(initialVersion.intValue() + 1)));

        // Re-using initialVersion must fail with 409 STALE_COLLEGE_VERSION
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("next2@apex.edu", "Next", "Two", "Stale attempt", initialVersion))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("STALE_COLLEGE_VERSION")));

        // Reassigning the SAME pending invitee with current version must still increment version
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("next1@apex.edu", "Updated", "Name", "Update name", initialVersion + 1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collegeVersion", is(initialVersion.intValue() + 2)));
    }

    @Test
    @DisplayName("06: Happy path replacement: outgoing deactivated, sessions revoked (ADR-05), outbox & audit persisted, raw token hidden")
    void testHappyPathReplacementAndSessionRevocation() throws Exception {
        assertThat(sessionRevocationService.countActiveSessionsForUser(adminA.getId())).isGreaterThan(0);

        MvcResult result = mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("priya@apex.edu", "Priya", "Sharma", "Resignation of previous admin", collegeA.getVersion()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outgoingAdmin.userId", is(adminA.getId().intValue())))
                .andExpect(jsonPath("$.data.outgoingAdmin.status", is("INACTIVE")))
                .andExpect(jsonPath("$.data.pendingAdmin.email", is("priya@apex.edu")))
                .andExpect(jsonPath("$.data.pendingAdmin.status", is("INACTIVE")))
                .andExpect(jsonPath("$.data.pendingAdmin.emailVerified", is(false)))
                .andExpect(jsonPath("$.data.sessionsRevokedCount", is(1)))
                .andReturn();

        String rawToken = extractLatestInvitationTokenFor("priya@apex.edu");
        assertThat(result.getResponse().getContentAsString()).doesNotContain(rawToken);

        // Outgoing admin sessions are revoked immediately
        assertThat(sessionRevocationService.countActiveSessionsForUser(adminA.getId())).isZero();

        // Outgoing admin's existing session fails subsequent authenticated API call
        mockMvc.perform(get("/api/v1/college/profile")
                        .cookie(adminACookies.sessionCookie()))
                .andExpect(status().isUnauthorized());

        // Incoming invitee cannot log in before accepting invitation
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "priya@apex.edu", "password", "SuperSecure!123"))))
                .andExpect(status().isUnauthorized());

        // Audit events recorded without rawToken
        List<AuditEvent> events = auditEventRepository.findByCollegeId(collegeA.getId());
        assertThat(events).anyMatch(e -> e.getEventType() == AuditEventType.COLLEGE_ADMIN_REPLACED);
        assertThat(events).anyMatch(e -> e.getEventType() == AuditEventType.COLLEGE_ADMIN_INVITATION_SENT);
        events.forEach(e -> assertThat(e.getMetadataJson()).doesNotContain(rawToken));
    }

    @Test
    @DisplayName("07: Former INACTIVE verified COLLEGE_ADMIN of same college can be re-invited and requires fresh acceptance")
    void testReinviteFormerInactiveAdmin() throws Exception {
        User former = createUser("former@apex.edu", Role.COLLEGE_ADMIN, collegeA.getId(), UserStatus.INACTIVE, Instant.now().minusSeconds(3600));

        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("former@apex.edu", "Former", "Admin", "Re-appointing former admin", collegeA.getVersion()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingAdmin.userId", is(former.getId().intValue())))
                .andExpect(jsonPath("$.data.pendingAdmin.status", is("INACTIVE")));

        // Former admin stays INACTIVE and cannot log in with old password
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "former@apex.edu", "password", "SuperSecure!123"))))
                .andExpect(status().isUnauthorized());

        // Accept invitation with new password
        String rawToken = extractLatestInvitationTokenFor("former@apex.edu");
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "BrandNewPass!2026"))))
                .andExpect(status().isOk());

        // Now login succeeds with new password
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "former@apex.edu", "password", "BrandNewPass!2026"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email", is("former@apex.edu")));
    }

    @Test
    @DisplayName("08 & 09: Reject SUSPENDED user, cross-tenant user, SUPER_ADMIN, ACADEMIC_STAFF, and self-replacement")
    void testAccountMatrixRejections() throws Exception {
        createUser("suspended@apex.edu", Role.COLLEGE_ADMIN, collegeA.getId(), UserStatus.SUSPENDED, Instant.now());
        createUser("staff@apex.edu", Role.ACADEMIC_STAFF, collegeA.getId(), UserStatus.ACTIVE, Instant.now());

        // Suspended user
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("suspended@apex.edu", "S", "U", "Reason", collegeA.getVersion()))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode", is("AUTH_ACCOUNT_SUSPENDED")));

        // Cross-tenant user (adminB)
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload(adminB.getEmail(), "B", "Admin", "Reason", collegeA.getVersion()))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("USER_ALREADY_ASSOCIATED_WITH_TENANT")));

        // SUPER_ADMIN
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload(superAdmin.getEmail(), "SA", "Admin", "Reason", collegeA.getVersion()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("ROLE_INCOMPATIBLE")));

        // ACADEMIC_STAFF (Post-MVP role rejected)
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("staff@apex.edu", "Staff", "User", "Reason", collegeA.getVersion()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("ROLE_INCOMPATIBLE")));

        // Current active admin's own email
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload(adminA.getEmail(), "Admin", "A", "Reason", collegeA.getVersion()))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("ADMIN_ALREADY_ASSIGNED")));
    }

    @Test
    @DisplayName("10: Superseded unaccepted pending invitee releases email verbatim and old token replay fails; verified email NOT released")
    void testSupersededInviteeEmailReleaseAndTokenRevocation() throws Exception {
        // Assign invitee 1
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("invitee1@apex.edu", "Inv", "One", "Assign 1", collegeA.getVersion()))))
                .andExpect(status().isOk());
        String token1 = extractLatestInvitationTokenFor("invitee1@apex.edu");
        User invitee1 = userRepository.findByEmailAndEmailReleasedFalse("invitee1@apex.edu").orElseThrow();

        // Supersede with invitee 2
        collegeA = collegeRepository.findById(collegeA.getId()).orElseThrow();
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("invitee2@apex.edu", "Inv", "Two", "Supersede 1", collegeA.getVersion()))))
                .andExpect(status().isOk());

        // Invitee 1's email is released verbatim (no suffix mutation)
        User reloadedInv1 = userRepository.findById(invitee1.getId()).orElseThrow();
        assertThat(reloadedInv1.isEmailReleased()).isTrue();
        assertThat(reloadedInv1.getEmail()).isEqualTo("invitee1@apex.edu");

        // Token 1 replay rejected
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", token1, "password", "StrongPassword!123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_OR_EXPIRED_TOKEN")));

        // Released email invitee1@apex.edu can now be reused on College B!
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeB.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("invitee1@apex.edu", "Inv", "One", "Reuse released email", collegeB.getVersion()))))
                .andExpect(status().isOk());

        // Also verify outgoing verified adminA's email was NOT released
        User reloadedAdminA = userRepository.findById(adminA.getId()).orElseThrow();
        assertThat(reloadedAdminA.isEmailReleased()).isFalse();
    }

    @Test
    @DisplayName("11 & 12: Resend invitation cooldown, token rotation, version preservation, and eligibility errors")
    void testResendInvitationLifecycle() throws Exception {
        // No pending invitee initially
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("NO_PENDING_ADMIN_INVITATION")));

        // Assign pending invitee
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("pending@apex.edu", "Pen", "Ding", "Initial assign", collegeA.getVersion()))))
                .andExpect(status().isOk());
        String firstToken = extractLatestInvitationTokenFor("pending@apex.edu");
        College afterAssign = collegeRepository.findById(collegeA.getId()).orElseThrow();
        Long versionBeforeResend = afterAssign.getVersion();

        // Immediate resend blocked by 60s cooldown
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.errorCode", is("INVITATION_RESEND_COOLDOWN")));

        // Backdate token created_at past 60s cooldown
        jdbcTemplate.update("UPDATE auth_tokens SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), afterAssign.getPendingAdminUserId());

        // Resend succeeds without incrementing college.version
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email", is("pending@apex.edu")));

        College afterResend = collegeRepository.findById(collegeA.getId()).orElseThrow();
        assertThat(afterResend.getVersion()).isEqualTo(versionBeforeResend);

        // Old token revoked; new token works
        Cookie xsrf = fetchCsrfCookie();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", firstToken, "password", "StrongPassword!123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_OR_EXPIRED_TOKEN")));

        String rotatedToken = extractLatestInvitationTokenFor("pending@apex.edu");
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rotatedToken, "password", "StrongPassword!123"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("13, 14 & 15: Invitation acceptance validation, weak password non-consumption, expiry, and INACTIVE college")
    void testInvitationAcceptanceEdgeCases() throws Exception {
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("accept@apex.edu", "Acc", "Ept", "Invite", collegeA.getVersion()))))
                .andExpect(status().isOk());

        String rawToken = extractLatestInvitationTokenFor("accept@apex.edu");
        Cookie xsrf = fetchCsrfCookie();

        // Weak password does NOT consume token
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("PASSWORD_POLICY_VIOLATION")));

        // Wrong token type (PASSWORD_RESET) rejected
        User pendingUser = userRepository.findByEmailAndEmailReleasedFalse("accept@apex.edu").orElseThrow();
        String resetToken = authTokenService.issueToken(pendingUser.getId(), AuthTokenType.PASSWORD_RESET, pendingUser.getEmail(), Duration.ofMinutes(15));
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", resetToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_OR_EXPIRED_TOKEN")));

        // College becomes INACTIVE -> acceptance rejected without consuming token
        jdbcTemplate.update("UPDATE colleges SET status = 'INACTIVE' WHERE id = ?", collegeA.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_INACTIVE")));

        // Reactivate college -> same token still unconsumed and succeeds!
        jdbcTemplate.update("UPDATE colleges SET status = 'ACTIVE' WHERE id = ?", collegeA.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isOk());

        // Replay of consumed token fails
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_OR_EXPIRED_TOKEN")));

        // Verify state in DB
        User activated = userRepository.findById(pendingUser.getId()).orElseThrow();
        assertThat(activated.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(activated.getEmailVerifiedAt()).isNotNull();
        College updatedCollege = collegeRepository.findById(collegeA.getId()).orElseThrow();
        assertThat(updatedCollege.getPendingAdminUserId()).isNull();
    }

    @Test
    @DisplayName("16a: Concurrent PUT /admin requests serialize cleanly (1x200, 1x409) with zero dual active admins")
    void testConcurrentReplacements() throws Exception {
        Long version = collegeA.getVersion();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger okCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        CompletableFuture<Void> f1 = CompletableFuture.runAsync(() -> {
            try {
                latch.await();
                int status = mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                                .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                                .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(assignPayload("race1@apex.edu", "R1", "Admin", "Race 1", version))))
                        .andReturn().getResponse().getStatus();
                if (status == 200) okCount.incrementAndGet();
                if (status == 409) conflictCount.incrementAndGet();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        CompletableFuture<Void> f2 = CompletableFuture.runAsync(() -> {
            try {
                latch.await();
                int status = mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                                .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                                .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(assignPayload("race2@apex.edu", "R2", "Admin", "Race 2", version))))
                        .andReturn().getResponse().getStatus();
                if (status == 200) okCount.incrementAndGet();
                if (status == 409) conflictCount.incrementAndGet();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        latch.countDown();
        CompletableFuture.allOf(f1, f2).get();

        assertThat(okCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("16b: Concurrent POST /accept-invitation requests enforce single-use (1x200, 1x400)")
    void testConcurrentInvitationAcceptance() throws Exception {
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("concur@apex.edu", "Con", "Cur", "Invite", collegeA.getVersion()))))
                .andExpect(status().isOk());

        String rawToken = extractLatestInvitationTokenFor("concur@apex.edu");
        Cookie xsrf = fetchCsrfCookie();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger okCount = new AtomicInteger(0);
        AtomicInteger badRequestCount = new AtomicInteger(0);

        Runnable task = () -> {
            try {
                latch.await();
                int status = mockMvc.perform(post("/api/v1/auth/accept-invitation")
                                .cookie(xsrf)
                                .header("X-XSRF-TOKEN", xsrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "StrongPassword!123"))))
                        .andReturn().getResponse().getStatus();
                if (status == 200) okCount.incrementAndGet();
                if (status == 400) badRequestCount.incrementAndGet();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        };

        CompletableFuture<Void> f1 = CompletableFuture.runAsync(task);
        CompletableFuture<Void> f2 = CompletableFuture.runAsync(task);
        latch.countDown();
        CompletableFuture.allOf(f1, f2).get();

        assertThat(okCount.get()).isEqualTo(1);
        assertThat(badRequestCount.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("16c: Concurrent accept-invitation racing against PUT /admin completes without deadlock")
    void testAcceptanceRacingReplacementNoDeadlock() throws Exception {
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("first@apex.edu", "First", "Inv", "Invite 1", collegeA.getVersion()))))
                .andExpect(status().isOk());

        String rawToken = extractLatestInvitationTokenFor("first@apex.edu");
        College refreshed = collegeRepository.findById(collegeA.getId()).orElseThrow();
        Cookie xsrf = fetchCsrfCookie();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger acceptStatus = new AtomicInteger(0);
        AtomicInteger replaceStatus = new AtomicInteger(0);

        CompletableFuture<Void> acceptFuture = CompletableFuture.runAsync(() -> {
            try {
                latch.await();
                int s = mockMvc.perform(post("/api/v1/auth/accept-invitation")
                                .cookie(xsrf)
                                .header("X-XSRF-TOKEN", xsrf.getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "StrongPassword!123"))))
                        .andReturn().getResponse().getStatus();
                acceptStatus.set(s);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        CompletableFuture<Void> replaceFuture = CompletableFuture.runAsync(() -> {
            try {
                latch.await();
                int s = mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                                .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                                .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(assignPayload("second@apex.edu", "Second", "Inv", "Replace 2", refreshed.getVersion()))))
                        .andReturn().getResponse().getStatus();
                replaceStatus.set(s);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });

        latch.countDown();
        CompletableFuture.allOf(acceptFuture, replaceFuture).get();

        // Both must resolve cleanly with no 500 deadlock error, and at most 1 active admin exists
        assertThat(acceptStatus.get()).isIn(200, 400, 409);
        assertThat(replaceStatus.get()).isIn(200, 409);
        Integer activeAdmins = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE college_id = ? AND role = 'COLLEGE_ADMIN' AND status = 'ACTIVE'",
                Integer.class, collegeA.getId());
        assertThat(activeAdmins).isLessThanOrEqualTo(1);
    }

    @Test
    @DisplayName("17: Transactional rollback on outbox failure restores outgoing admin, SPRING_SESSION rows, and college state")
    void testTransactionalRollbackRestoresAll() throws Exception {
        Long initialVersion = collegeA.getVersion();
        int initialSessionCount = sessionRevocationService.countActiveSessionsForUser(adminA.getId());
        assertThat(initialSessionCount).isGreaterThan(0);

        doThrow(new RuntimeException("Simulated outbox persistence failure"))
                .when(outboxEmailService)
                .enqueue(eq("COLLEGE_ADMIN_INVITATION"), eq("rollback@apex.edu"), Mockito.anyString(), eq("COLLEGE_ADMIN_INVITATION"), anyMap());

        try {
            mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                            .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                            .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(assignPayload("rollback@apex.edu", "Roll", "Back", "Rollback test", initialVersion))))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.errorCode", is("INTERNAL_ERROR")));

            // Outgoing admin remains ACTIVE and sessions are restored
            User reloadedAdminA = userRepository.findById(adminA.getId()).orElseThrow();
            assertThat(reloadedAdminA.getStatus()).isEqualTo(UserStatus.ACTIVE);
            assertThat(sessionRevocationService.countActiveSessionsForUser(adminA.getId())).isEqualTo(initialSessionCount);

            // Incoming user not persisted, college version & pendingAdminUserId unchanged
            assertThat(userRepository.findByEmailAndEmailReleasedFalse("rollback@apex.edu")).isEmpty();
            College reloadedCollege = collegeRepository.findById(collegeA.getId()).orElseThrow();
            assertThat(reloadedCollege.getVersion()).isEqualTo(initialVersion);
            assertThat(reloadedCollege.getPendingAdminUserId()).isNull();
        } finally {
            Mockito.reset(outboxEmailService);
        }
    }

    @Test
    @DisplayName("18: Resend rate limit (3/15m per college) persists even when pending invitee changes")
    void testResendRateLimitPerCollegePersistsAcrossInviteeChange() throws Exception {
        // Assign invitee 1
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("rl1@apex.edu", "RL", "One", "Assign 1", collegeA.getVersion()))))
                .andExpect(status().isOk());

        College c = collegeRepository.findById(collegeA.getId()).orElseThrow();
        jdbcTemplate.update("UPDATE auth_tokens SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), c.getPendingAdminUserId());

        // Resend #1
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isOk());

        jdbcTemplate.update("UPDATE auth_tokens SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), c.getPendingAdminUserId());

        // Resend #2
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isOk());

        // Change pending invitee to rl2@apex.edu (new userId!)
        c = collegeRepository.findById(collegeA.getId()).orElseThrow();
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("rl2@apex.edu", "RL", "Two", "Change invitee", c.getVersion()))))
                .andExpect(status().isOk());

        c = collegeRepository.findById(collegeA.getId()).orElseThrow();
        jdbcTemplate.update("UPDATE auth_tokens SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), c.getPendingAdminUserId());

        // Resend #3 (allowed)
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isOk());

        jdbcTemplate.update("UPDATE auth_tokens SET created_at = ? WHERE user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), c.getPendingAdminUserId());

        // Resend #4 must be blocked by college-level 3/15m limit even though invitee changed
        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.errorCode", is("RATE_LIMIT_EXCEEDED")));
    }

    @Test
    @DisplayName("19: Audit failure rolls back assignment, preserves SPRING_SESSION rows, and leaves zero partial audit/outbox")
    void testAuditFailureRollbackPreservesSessionsAndAllState() throws Exception {
        Long initialVersion = collegeA.getVersion();
        int initialSessionCount = sessionRevocationService.countActiveSessionsForUser(adminA.getId());
        int initialAuditCount = auditEventRepository.findByCollegeId(collegeA.getId()).size();
        long initialOutboxCount = outboxEmailRepository.count();
        assertThat(initialSessionCount).isGreaterThan(0);

        doThrow(new RuntimeException("Simulated audit persistence failure"))
                .when(auditEventService)
                .record(eq(AuditEventType.COLLEGE_ADMIN_REPLACED), Mockito.any(), Mockito.any(), Mockito.any(),
                        eq(collegeA.getId()), Mockito.any(), Mockito.any(), anyMap());

        try {
            mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                            .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                            .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(assignPayload("auditfail@apex.edu", "Audit", "Fail", "Audit rollback test", initialVersion))))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.errorCode", is("INTERNAL_ERROR")));

            // Outgoing admin status restored
            User reloadedAdminA = userRepository.findById(adminA.getId()).orElseThrow();
            assertThat(reloadedAdminA.getStatus()).isEqualTo(UserStatus.ACTIVE);

            // Original SPRING_SESSION rows restored / preserved
            assertThat(sessionRevocationService.countActiveSessionsForUser(adminA.getId())).isEqualTo(initialSessionCount);

            // College version and pendingAdminUserId unchanged
            College reloadedCollege = collegeRepository.findById(collegeA.getId()).orElseThrow();
            assertThat(reloadedCollege.getVersion()).isEqualTo(initialVersion);
            assertThat(reloadedCollege.getPendingAdminUserId()).isNull();

            // Zero partial audit/outbox records remain
            assertThat(auditEventRepository.findByCollegeId(collegeA.getId())).hasSize(initialAuditCount);
            assertThat(outboxEmailRepository.count()).isEqualTo(initialOutboxCount);
        } finally {
            Mockito.reset(auditEventService);
        }
    }

    @Test
    @DisplayName("20: Expired token, ARCHIVED college, PERMANENTLY_REJECTED college, and resend after acceptance")
    void testInvitationAcceptanceExpiredArchivedRejectedAndResendAfterAccept() throws Exception {
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignPayload("edge@apex.edu", "Edge", "Case", "Edge testing", collegeA.getVersion()))))
                .andExpect(status().isOk());

        String rawToken = extractLatestInvitationTokenFor("edge@apex.edu");
        User pendingUser = userRepository.findByEmailAndEmailReleasedFalse("edge@apex.edu").orElseThrow();
        Cookie xsrf = fetchCsrfCookie();

        // 1. Expired invitation token rejected without consuming token
        jdbcTemplate.update("UPDATE auth_tokens SET expires_at = ? WHERE user_id = ? AND token_type = 'INVITATION'",
                Timestamp.from(Instant.now().minusSeconds(60)), pendingUser.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode", is("INVALID_OR_EXPIRED_TOKEN")));

        AuthToken tokenAfterExpiry = authTokenRepository.findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(
                pendingUser.getId(), AuthTokenType.INVITATION).orElseThrow();
        assertThat(tokenAfterExpiry.getUsedAt()).isNull();

        // Restore valid expiry for remaining checks
        jdbcTemplate.update("UPDATE auth_tokens SET expires_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().plusSeconds(3600)), tokenAfterExpiry.getId());

        // 2. Acceptance after college becomes ARCHIVED rejected without consuming token
        jdbcTemplate.update("UPDATE colleges SET archived_at = ? WHERE id = ?",
                Timestamp.from(Instant.now()), collegeA.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("COLLEGE_ARCHIVED")));
        assertThat(authTokenRepository.findById(tokenAfterExpiry.getId()).orElseThrow().getUsedAt()).isNull();

        // 3. Acceptance after college becomes permanently rejected -> 409 REGISTRATION_PERMANENTLY_REJECTED without consuming token
        jdbcTemplate.update("UPDATE colleges SET archived_at = NULL, permanently_rejected = TRUE WHERE id = ?", collegeA.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("REGISTRATION_PERMANENTLY_REJECTED")));
        assertThat(authTokenRepository.findById(tokenAfterExpiry.getId()).orElseThrow().getUsedAt()).isNull();

        // 4. Restore college -> accept succeeds -> resend after acceptance returns 409 NO_PENDING_ADMIN_INVITATION
        jdbcTemplate.update("UPDATE colleges SET permanently_rejected = FALSE WHERE id = ?", collegeA.getId());
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", rawToken, "password", "ValidStrongPass!123"))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/super-admin/colleges/" + collegeA.getId() + "/admin/resend-invitation")
                        .cookie(superAdminCookies.sessionCookie(), superAdminCookies.xsrfCookie())
                        .header("X-XSRF-TOKEN", superAdminCookies.xsrfCookie().getValue()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode", is("NO_PENDING_ADMIN_INVITATION")));
    }
}
