package com.acadlytic.modules.colleges;

import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeRegistration;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRegistrationRepository;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SuperAdminDashboardIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CollegeRepository collegeRepository;

    @Autowired
    private CollegeRegistrationRepository collegeRegistrationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User superAdmin;

    @BeforeEach
    void setUp() {
        collegeRepository.findAll().forEach(c -> {
            c.setPendingAdminUserId(null);
            c.setCurrentRegistrationId(null);
            collegeRepository.save(c);
        });
        collegeRegistrationRepository.deleteAll();
        userRepository.deleteAll();
        collegeRepository.deleteAll();

        superAdmin = createUser("super@acadlytic.test", Role.SUPER_ADMIN, null, UserStatus.ACTIVE, true);
    }

    private User createUser(String email, Role role, Long collegeId, UserStatus status, boolean verified) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setCollegeId(collegeId);
        u.setStatus(status);
        if (verified) {
            u.setEmailVerifiedAt(Instant.now());
        }
        return userRepository.save(u);
    }

    private College createCollege(String name, String code, CollegeApprovalStatus approvalStatus, CollegeStatus status) {
        College c = new College();
        c.setName(name);
        c.setCode(code);
        c.setApprovalStatus(approvalStatus);
        c.setStatus(status);
        c.setAddressLine1("100 Main St");
        c.setCity("Noida");
        c.setState("UP");
        c.setCountry("India");
        c.setPostalCode("201301");
        return collegeRepository.save(c);
    }

    private CollegeRegistration createRegistration(Long collegeId, int version, CollegeApprovalStatus status, Instant submittedAt) {
        CollegeRegistration cr = new CollegeRegistration();
        cr.setCollegeId(collegeId);
        cr.setVersionNumber(version);
        cr.setStatus(status);
        cr.setLegalName("College " + collegeId);
        cr.setAddressLine1("100 Main St");
        cr.setCity("Noida");
        cr.setState("UP");
        cr.setCountry("India");
        cr.setPostalCode("201301");
        cr.setAffiliatedUniversityName("AKTU");
        cr.setContactPhone("+91 9876543210");
        cr.setSubmittedForReviewAt(submittedAt);
        return collegeRegistrationRepository.save(cr);
    }

    private Cookie loginAs(String email) throws Exception {
        MvcResult result = mockMvc.perform(
                        post("/api/v1/auth/login")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                        "email", email,
                                        "password", "StrongPass123!"
                                )))
                )
                .andExpect(status().isOk())
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("ACADLYTIC_SID");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    @Test
    @DisplayName("Enforces authentication and SUPER_ADMIN-only access on dashboard summary")
    void enforcesAuthorizationOnSummary() throws Exception {
        mockMvc.perform(get("/api/v1/super-admin/dashboard/summary"))
                .andExpect(status().isUnauthorized());

        College active = createCollege("Active College", "ACT-1", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        User collegeAdmin = createUser("ca@act.edu", Role.COLLEGE_ADMIN, active.getId(), UserStatus.ACTIVE, true);
        Cookie caCookie = loginAs(collegeAdmin.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/dashboard/summary").cookie(caCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Returns zeros on empty college dataset")
    void returnsZerosWhenEmpty() throws Exception {
        Cookie saCookie = loginAs(superAdmin.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/dashboard/summary").cookie(saCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalColleges").value(0))
                .andExpect(jsonPath("$.data.activeColleges").value(0))
                .andExpect(jsonPath("$.data.suspendedColleges").value(0))
                .andExpect(jsonPath("$.data.inactiveColleges").value(0))
                .andExpect(jsonPath("$.data.pendingApprovals").value(0))
                .andExpect(jsonPath("$.data.pendingAdminInvitations").value(0))
                .andExpect(jsonPath("$.data.actionRequiredApplications").value(0))
                .andExpect(jsonPath("$.data.totalApplications").value(0))
                .andExpect(jsonPath("$.data.activeAdministrators").value(0));
    }

    @Test
    @DisplayName("Aggregates approved statuses, pending approvals, action required, invitations, and deduplicates revisions")
    void aggregatesMetricsAccurately() throws Exception {
        // 1. Active approved college with 2 registration revisions & active admin + pending invitation
        College active = createCollege("Active College", "ACT-1", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        createRegistration(active.getId(), 1, CollegeApprovalStatus.ACTION_REQUIRED, Instant.now());
        CollegeRegistration activeRev2 = createRegistration(active.getId(), 2, CollegeApprovalStatus.APPROVED, Instant.now());
        active.setCurrentRegistrationId(activeRev2.getId());
        createUser("admin1@act.edu", Role.COLLEGE_ADMIN, active.getId(), UserStatus.ACTIVE, true);
        User pendingInvitee = createUser("invitee@act.edu", Role.COLLEGE_ADMIN, active.getId(), UserStatus.INACTIVE, false);
        active.setPendingAdminUserId(pendingInvitee.getId());
        collegeRepository.save(active);

        // 2. Suspended approved college
        College suspended = createCollege("Suspended College", "SUS-1", CollegeApprovalStatus.APPROVED, CollegeStatus.SUSPENDED);
        CollegeRegistration susReg = createRegistration(suspended.getId(), 1, CollegeApprovalStatus.APPROVED, Instant.now());
        suspended.setCurrentRegistrationId(susReg.getId());
        collegeRepository.save(suspended);

        // 3. Inactive approved college
        College inactive = createCollege("Inactive College", "INA-1", CollegeApprovalStatus.APPROVED, CollegeStatus.INACTIVE);
        CollegeRegistration inaReg = createRegistration(inactive.getId(), 1, CollegeApprovalStatus.APPROVED, Instant.now());
        inactive.setCurrentRegistrationId(inaReg.getId());
        collegeRepository.save(inactive);

        // 4. Submitted pending approval
        College pending = createCollege("Pending College", "PEN-1", CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION);
        CollegeRegistration penReg = createRegistration(pending.getId(), 1, CollegeApprovalStatus.PENDING, Instant.now());
        pending.setCurrentRegistrationId(penReg.getId());
        collegeRepository.save(pending);

        // 5. Unsubmitted draft (must NOT count in pendingApprovals)
        College draft = createCollege("Draft College", "DRF-1", CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION);
        CollegeRegistration drfReg = createRegistration(draft.getId(), 1, CollegeApprovalStatus.PENDING, null);
        draft.setCurrentRegistrationId(drfReg.getId());
        collegeRepository.save(draft);

        // 6. Action required application
        College actionReq = createCollege("Action College", "REQ-1", CollegeApprovalStatus.ACTION_REQUIRED, CollegeStatus.PENDING_VERIFICATION);
        CollegeRegistration reqReg = createRegistration(actionReq.getId(), 1, CollegeApprovalStatus.ACTION_REQUIRED, Instant.now());
        actionReq.setCurrentRegistrationId(reqReg.getId());
        collegeRepository.save(actionReq);

        // 7. Archived permanently rejected (excluded)
        College archived = createCollege("Archived College", "ARC-1", CollegeApprovalStatus.REJECTED, CollegeStatus.INACTIVE);
        archived.setPermanentlyRejected(true);
        archived.setArchivedAt(Instant.now());
        collegeRepository.save(archived);

        Cookie saCookie = loginAs(superAdmin.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/dashboard/summary").cookie(saCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalColleges").value(3))
                .andExpect(jsonPath("$.data.activeColleges").value(1))
                .andExpect(jsonPath("$.data.suspendedColleges").value(1))
                .andExpect(jsonPath("$.data.inactiveColleges").value(1))
                .andExpect(jsonPath("$.data.pendingApprovals").value(1))
                .andExpect(jsonPath("$.data.actionRequiredApplications").value(1))
                .andExpect(jsonPath("$.data.pendingAdminInvitations").value(1))
                .andExpect(jsonPath("$.data.activeAdministrators").value(1))
                .andExpect(jsonPath("$.data.totalApplications").value(6));
    }
}
