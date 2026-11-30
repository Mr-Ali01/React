package com.acadlytic.modules.colleges;

import com.acadlytic.modules.auth.entity.AuthToken;
import com.acadlytic.modules.auth.entity.AuthTokenType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuthTokenRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.entity.OutboxEmail;
import com.acadlytic.modules.outbox.repository.OutboxEmailRepository;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TenantAdminManagementIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthTokenRepository authTokenRepository;
    @Autowired private OutboxEmailRepository outboxEmailRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Cookie fetchCsrf() throws Exception {
        MvcResult res = mockMvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent()).andReturn();
        return res.getResponse().getCookie("XSRF-TOKEN");
    }

    private Cookie loginAs(String email, String password) throws Exception {
        Cookie xsrf = fetchCsrf();
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return res.getResponse().getCookie("ACADLYTIC_SID");
    }

    @Test
    void ownerCanInviteResendCancelRevokeAndReinstateAndSuperAdminAndAdminAreDenied() throws Exception {
        College college = new College();
        college.setName("Tenant Test College");
        college.setCode("TTC-" + System.nanoTime());
        college.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        college.setStatus(CollegeStatus.ACTIVE);
        college = collegeRepository.save(college);

        User owner = new User();
        owner.setCollegeId(college.getId());
        owner.setEmail("owner-" + college.getId() + "@ttc.edu");
        owner.setFirstName("Owner");
        owner.setLastName("User");
        owner.setRole(Role.COLLEGE_OWNER);
        owner.setStatus(UserStatus.ACTIVE);
        owner.setPasswordHash(passwordEncoder.encode("StrongPassphrase!2026"));
        owner = userRepository.save(owner);

        User superAdmin = new User();
        superAdmin.setEmail("super-" + college.getId() + "@acadlytic.edu");
        superAdmin.setFirstName("Super");
        superAdmin.setLastName("Admin");
        superAdmin.setRole(Role.SUPER_ADMIN);
        superAdmin.setStatus(UserStatus.ACTIVE);
        superAdmin.setPasswordHash(passwordEncoder.encode("StrongPassphrase!2026"));
        userRepository.save(superAdmin);

        Cookie ownerSession = loginAs(owner.getEmail(), "StrongPassphrase!2026");
        Cookie superSession = loginAs(superAdmin.getEmail(), "StrongPassphrase!2026");

        // 1. Legacy Super Admin endpoints fail closed with 403
        Cookie xsrf = fetchCsrf();
        mockMvc.perform(put("/api/v1/super-admin/colleges/" + college.getId() + "/admin")
                        .cookie(superSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/super-admin/colleges/" + college.getId() + "/admin/resend-invitation")
                        .cookie(superSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isForbidden());

        // 2. Super Admin denied owner-only endpoint
        mockMvc.perform(get("/api/v1/college/administrators").cookie(superSession))
                .andExpect(status().isForbidden());

        // 3. Owner GET state
        mockMvc.perform(get("/api/v1/college/administrators").cookie(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.owner.email").value(owner.getEmail()))
                .andExpect(jsonPath("$.data.activeAdmin").doesNotExist())
                .andExpect(jsonPath("$.data.pendingInvitation").doesNotExist());

        // 4. Owner invites delegated admin
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/invite")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Del",
                                "lastName", "Admin",
                                "email", "del-" + college.getId() + "@ttc.edu",
                                "expectedCollegeVersion", college.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingInvitation.email").value("del-" + college.getId() + "@ttc.edu"));

        College refreshed = collegeRepository.findById(college.getId()).orElseThrow();
        Long pendingUserId = refreshed.getPendingAdminUserId();
        assertThat(pendingUserId).isNotNull();

        // 5. Stale version rejected with 409
        xsrf = fetchCsrf();
        mockMvc.perform(delete("/api/v1/college/administrators/pending-invitation")
                        .param("expectedCollegeVersion", String.valueOf(college.getVersion()))
                        .param("expectedTargetUserId", String.valueOf(pendingUserId))
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isConflict());

        // 6. Cancel pending invitation with current version
        xsrf = fetchCsrf();
        mockMvc.perform(delete("/api/v1/college/administrators/pending-invitation")
                        .param("expectedCollegeVersion", String.valueOf(refreshed.getVersion()))
                        .param("expectedTargetUserId", String.valueOf(pendingUserId))
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingInvitation").doesNotExist());

        // Verify INVITATION token was revoked
        AuthToken tok = authTokenRepository.findTopByUserIdAndTokenTypeOrderByCreatedAtDesc(pendingUserId, AuthTokenType.INVITATION).orElseThrow();
        assertThat(tok.getRevokedAt()).isNotNull();

        // 7. Re-invite, resend (supersedes old token + advances version), accept, login, deny owner-only, revoke, reinstate, and block suspended bypass
        refreshed = collegeRepository.findById(college.getId()).orElseThrow();
        String delEmail = "del2-" + college.getId() + "@ttc.edu";
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/invite")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Del2",
                                "lastName", "Admin",
                                "email", delEmail,
                                "expectedCollegeVersion", refreshed.getVersion()
                        ))))
                .andExpect(status().isOk());

        String firstRawToken = extractLatestOutboxToken(delEmail);
        College afterInvite = collegeRepository.findById(college.getId()).orElseThrow();
        Long delUserId = afterInvite.getPendingAdminUserId();

        // Backdate invitation token created_at to bypass 60s resend cooldown
        jdbcTemplate.update("UPDATE auth_tokens SET created_at = DATE_SUB(NOW(), INTERVAL 120 SECOND) WHERE user_id = ? AND token_type = 'INVITATION'", delUserId);

        // Resend invitation -> advances version and supersedes firstRawToken
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/pending-invitation/resend")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "expectedCollegeVersion", afterInvite.getVersion(),
                                "expectedTargetUserId", delUserId
                        ))))
                .andExpect(status().isOk());

        College afterResend = collegeRepository.findById(college.getId()).orElseThrow();
        assertThat(afterResend.getVersion()).isGreaterThan(afterInvite.getVersion());
        String secondRawToken = extractLatestOutboxToken(delEmail);
        assertThat(secondRawToken).isNotEqualTo(firstRawToken);

        // Superseded token rejected
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", firstRawToken, "password", "StrongDelPass!2026"))))
                .andExpect(status().isBadRequest());

        // Suspended college blocks invitation acceptance
        afterResend.setStatus(CollegeStatus.SUSPENDED);
        collegeRepository.saveAndFlush(afterResend);
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", secondRawToken, "password", "StrongDelPass!2026"))))
                .andExpect(status().isConflict());

        // Restore ACTIVE and accept with secondRawToken
        College restored = collegeRepository.findById(college.getId()).orElseThrow();
        restored.setStatus(CollegeStatus.ACTIVE);
        collegeRepository.saveAndFlush(restored);

        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/accept-invitation")
                        .cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("token", secondRawToken, "password", "StrongDelPass!2026"))))
                .andExpect(status().isOk());

        // Delegated admin can log in and is denied owner-only management
        Cookie delSession = loginAs(delEmail, "StrongDelPass!2026");
        mockMvc.perform(get("/api/v1/college/administrators").cookie(delSession))
                .andExpect(status().isForbidden());

        // Owner revokes active admin -> invalidates session, old password, and sets revokedAt
        College beforeRevoke = collegeRepository.findById(college.getId()).orElseThrow();
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/active/revoke")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "expectedCollegeVersion", beforeRevoke.getVersion(),
                                "expectedTargetUserId", delUserId
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeAdmin").doesNotExist());

        mockMvc.perform(get("/api/v1/auth/me").cookie(delSession))
                .andExpect(status().isUnauthorized());

        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", delEmail, "password", "StrongDelPass!2026"))))
                .andExpect(status().isUnauthorized());

        // Reinstatement preserves user ID
        College afterRevoke = collegeRepository.findById(college.getId()).orElseThrow();
        assertThat(afterRevoke.getVersion()).isGreaterThan(beforeRevoke.getVersion());
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/invite")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Del2",
                                "lastName", "Reinstated",
                                "email", delEmail,
                                "expectedCollegeVersion", afterRevoke.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingInvitation.userId").value(delUserId));

        // Security-suspended admin cannot bypass suspension via revoke + re-invite
        College beforeSuspTest = collegeRepository.findById(college.getId()).orElseThrow();
        xsrf = fetchCsrf();
        mockMvc.perform(delete("/api/v1/college/administrators/pending-invitation")
                        .param("expectedCollegeVersion", String.valueOf(beforeSuspTest.getVersion()))
                        .param("expectedTargetUserId", String.valueOf(delUserId))
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isOk());

        User suspAdmin = new User();
        suspAdmin.setCollegeId(college.getId());
        suspAdmin.setEmail("susp-" + college.getId() + "@ttc.edu");
        suspAdmin.setFirstName("Susp");
        suspAdmin.setLastName("Admin");
        suspAdmin.setRole(Role.COLLEGE_ADMIN);
        suspAdmin.setStatus(UserStatus.SUSPENDED);
        suspAdmin.setPasswordHash(passwordEncoder.encode("StrongPassphrase!2026"));
        suspAdmin = userRepository.saveAndFlush(suspAdmin);

        College beforeSuspRevoke = collegeRepository.findById(college.getId()).orElseThrow();
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/active/revoke")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "expectedCollegeVersion", beforeSuspRevoke.getVersion(),
                                "expectedTargetUserId", suspAdmin.getId()
                        ))))
                .andExpect(status().isOk());

        College afterSuspRevoke = collegeRepository.findById(college.getId()).orElseThrow();
        xsrf = fetchCsrf();
        mockMvc.perform(post("/api/v1/college/administrators/invite")
                        .cookie(ownerSession, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Susp",
                                "lastName", "Admin",
                                "email", suspAdmin.getEmail(),
                                "expectedCollegeVersion", afterSuspRevoke.getVersion()
                        ))))
                .andExpect(status().isConflict());
    }

    private String extractLatestOutboxToken(String recipientEmail) throws Exception {
        OutboxEmail latest = outboxEmailRepository.findAll().stream()
                .filter(e -> recipientEmail.equals(e.getRecipientEmail()) && "COLLEGE_ADMIN_INVITATION".equals(e.getEventType()))
                .reduce((first, second) -> second)
                .orElseThrow();
        JsonNode node = objectMapper.readTree(latest.getPayloadJson());
        return node.get("token").asText();
    }
}
