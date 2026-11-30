package com.acadlytic.modules.auth;

import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CollegeAccountProfileIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CollegeRepository collegeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private College activeCollege;
    private College pendingCollege;
    private College suspendedCollege;
    private User superAdmin;
    private User activeAdmin;
    private User pendingAdmin;
    private User suspendedAdmin;

    @BeforeEach
    void setUp() {
        collegeRepository.findAll().forEach(c -> {
            c.setPendingAdminUserId(null);
            collegeRepository.save(c);
        });
        userRepository.deleteAll();
        collegeRepository.deleteAll();

        activeCollege = createCollege("Active College", "ACT-10", CollegeApprovalStatus.APPROVED, CollegeStatus.ACTIVE);
        pendingCollege = createCollege("Pending College", "PEN-20", CollegeApprovalStatus.PENDING, CollegeStatus.PENDING_VERIFICATION);
        suspendedCollege = createCollege("Suspended College", "SUS-30", CollegeApprovalStatus.APPROVED, CollegeStatus.SUSPENDED);

        superAdmin = createUser("super@acadlytic.test", Role.SUPER_ADMIN, null);
        activeAdmin = createUser("active.admin@act.edu", Role.COLLEGE_ADMIN, activeCollege.getId());
        pendingAdmin = createUser("pending.admin@pen.edu", Role.COLLEGE_ADMIN, pendingCollege.getId());
        suspendedAdmin = createUser("suspended.admin@sus.edu", Role.COLLEGE_ADMIN, suspendedCollege.getId());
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
        c.setContactPhone("+91 1111111111");
        return collegeRepository.save(c);
    }

    private User createUser(String email, Role role, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setFirstName("Initial");
        u.setLastName("Admin");
        u.setRole(role);
        u.setCollegeId(collegeId);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.save(u);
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
    @DisplayName("Enforces authentication and COLLEGE_ADMIN-only authorization")
    void enforcesAuthorization() throws Exception {
        mockMvc.perform(get("/api/v1/college/account/profile"))
                .andExpect(status().isUnauthorized());

        Cookie superCookie = loginAs(superAdmin.getEmail());
        mockMvc.perform(get("/api/v1/college/account/profile").cookie(superCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Active COLLEGE_ADMIN can view/update own personal profile; mass assignment and institutional mutation blocked")
    void activeCollegeAdminCanUpdateOwnProfileOnly() throws Exception {
        Cookie cookie = loginAs(activeAdmin.getEmail());

        mockMvc.perform(get("/api/v1/college/account/profile").cookie(cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("active.admin@act.edu"))
                .andExpect(jsonPath("$.data.collegeCode").value("ACT-10"));

        mockMvc.perform(put("/api/v1/college/account/profile")
                        .cookie(cookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Samir",
                                "lastName", "Ali",
                                "contactPhone", "+91 9876543210",
                                "email", "hijack@evil.edu",
                                "role", "SUPER_ADMIN",
                                "status", "SUSPENDED",
                                "id", superAdmin.getId(),
                                "collegeId", pendingCollege.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Samir"))
                .andExpect(jsonPath("$.data.lastName").value("Ali"))
                .andExpect(jsonPath("$.data.contactPhone").value("+91 9876543210"))
                .andExpect(jsonPath("$.data.email").value("active.admin@act.edu"))
                .andExpect(jsonPath("$.data.role").value("COLLEGE_ADMIN"))
                .andExpect(jsonPath("$.data.collegeCode").value("ACT-10"));

        College unchangedCollege = collegeRepository.findById(activeCollege.getId()).orElseThrow();
        assertThat(unchangedCollege.getContactPhone()).isEqualTo("+91 1111111111");
        assertThat(unchangedCollege.getName()).isEqualTo("Active College");
    }

    @Test
    @DisplayName("Eligible restricted COLLEGE_ADMIN can update personal profile while institutional profile remains 403")
    void restrictedCollegeAdminCanUpdatePersonalProfileButNotInstitutionalProfile() throws Exception {
        Cookie restrictedCookie = loginAs(pendingAdmin.getEmail());

        mockMvc.perform(put("/api/v1/college/account/profile")
                        .cookie(restrictedCookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Pending",
                                "lastName", "Updated",
                                "contactPhone", "+91 9000011111"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Pending"));

        mockMvc.perform(get("/api/v1/college/profile").cookie(restrictedCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Suspended college admin cannot log in or access personal profile")
    void suspendedCollegeAdminBlocked() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", suspendedAdmin.getEmail(),
                                "password", "StrongPass123!"
                        ))))
                .andExpect(status().isForbidden());
    }
}
