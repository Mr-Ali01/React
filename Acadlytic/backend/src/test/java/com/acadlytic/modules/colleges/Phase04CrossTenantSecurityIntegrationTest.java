package com.acadlytic.modules.colleges;

import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuthTokenRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Phase 04 Module 4.7: Cross-Tenant Security & Operational Hardening (Consolidated Verification).
 * Focuses on cross-module interactions across Modules 4.1-4.4.
 */
class Phase04CrossTenantSecurityIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CollegeRepository collegeRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private College collegeA;
    private College collegeB;
    private User superAdmin;
    private User adminA;

    @BeforeEach
    void setUp() {
        authTokenRepository.deleteAll();
        collegeRepository.findAll().forEach(c -> {
            c.setPendingAdminUserId(null);
            collegeRepository.save(c);
        });
        userRepository.deleteAll();
        collegeRepository.deleteAll();

        collegeA = createCollege("Alpha College", "ALPHA-01", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        collegeB = createCollege("Beta College", "BETA-02", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);

        superAdmin = createUser("superadmin@acadlytic.test", Role.SUPER_ADMIN, null);
        adminA = createUser("admin.a@alpha.edu", Role.COLLEGE_ADMIN, collegeA.getId());
    }

    private College createCollege(String name, String code, CollegeApprovalStatus approvalStatus, CollegeStatus status) {
        College college = new College();
        college.setName(name);
        college.setCode(code);
        college.setApprovalStatus(approvalStatus);
        college.setStatus(status);
        college.setAddressLine1("100 Academic Way");
        college.setCity("Noida");
        college.setState("UP");
        college.setCountry("India");
        college.setPostalCode("201301");
        return collegeRepository.save(college);
    }

    private User createUser(String email, Role role, Long collegeId) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        user.setFirstName("Test");
        user.setLastName("User");
        user.setRole(role);
        user.setCollegeId(collegeId);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerifiedAt(Instant.now());
        return userRepository.save(user);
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
        Cookie sessionCookie = result.getResponse().getCookie("ACADLYTIC_SID");
        assertThat(sessionCookie).isNotNull();
        return sessionCookie;
    }

    @Test
    @DisplayName("Cross-module: College Admin cannot access Super Admin APIs and cannot override tenant via collegeId")
    void collegeAdminCannotEscalateOrOverrideTenant() throws Exception {
        Cookie adminACookie = loginAs(adminA.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/colleges").cookie(adminACookie))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/college/profile")
                        .param("collegeId", String.valueOf(collegeB.getId()))
                        .cookie(adminACookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("ALPHA-01"));

        mockMvc.perform(put("/api/v1/college/profile")
                        .cookie(adminACookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "collegeId", collegeB.getId(),
                                "addressLine1", "999 Hijack Street",
                                "city", "Delhi",
                                "state", "DL",
                                "country", "India",
                                "postalCode", "110001",
                                "version", collegeA.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("ALPHA-01"));

        College persistedB = collegeRepository.findById(collegeB.getId()).orElseThrow();
        assertThat(persistedB.getAddressLine1()).isEqualTo("100 Academic Way");
        assertThat(persistedB.getCity()).isEqualTo("Noida");
    }

    @Test
    @DisplayName("Cross-module: Super Admin suspending college immediately blocks College Admin profile access")
    void suspendingCollegeBlocksCollegeAdminProfileAccess() throws Exception {
        Cookie superCookie = loginAs(superAdmin.getEmail());
        Cookie adminACookie = loginAs(adminA.getEmail());

        mockMvc.perform(get("/api/v1/college/profile").cookie(adminACookie))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/v1/super-admin/colleges/{id}/status", collegeA.getId())
                        .cookie(superCookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStatus", "SUSPENDED",
                                "reason", "Compliance hold",
                                "expectedVersion", collegeA.getVersion()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/v1/college/profile").cookie(adminACookie))
                .andExpect(status().is(org.hamcrest.Matchers.anyOf(
                        org.hamcrest.Matchers.is(401),
                        org.hamcrest.Matchers.is(403))));
    }

    @Test
    @DisplayName("Cross-module: Super Admin replacing College Admin revokes outgoing admin session on profile endpoint")
    void replacingCollegeAdminRevokesOutgoingAdminSession() throws Exception {
        Cookie superCookie = loginAs(superAdmin.getEmail());
        Cookie adminACookie = loginAs(adminA.getEmail());

        mockMvc.perform(get("/api/v1/college/profile").cookie(adminACookie))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/super-admin/colleges/{id}/admin", collegeA.getId())
                        .cookie(superCookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "new.admin@alpha.edu",
                                "firstName", "New",
                                "lastName", "Admin",
                                "reason", "Annual admin rotation",
                                "expectedVersion", collegeA.getVersion()
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/college/profile").cookie(adminACookie))
                .andExpect(status().isUnauthorized());
    }
}
