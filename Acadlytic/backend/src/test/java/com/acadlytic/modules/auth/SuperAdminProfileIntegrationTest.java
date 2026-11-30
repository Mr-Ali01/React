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

class SuperAdminProfileIntegrationTest extends AbstractMySqlIntegrationTest {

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

    private User superAdmin;
    private User collegeAdmin;
    private College college;

    @BeforeEach
    void setUp() {
        collegeRepository.findAll().forEach(c -> {
            c.setPendingAdminUserId(null);
            collegeRepository.save(c);
        });
        userRepository.deleteAll();
        collegeRepository.deleteAll();

        college = new College();
        college.setName("Test College");
        college.setCode("TEST-01");
        college.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        college.setStatus(CollegeStatus.ACTIVE);
        college.setAddressLine1("100 Main St");
        college.setCity("Noida");
        college.setState("UP");
        college.setCountry("India");
        college.setPostalCode("201301");
        college = collegeRepository.save(college);

        superAdmin = createUser("super@acadlytic.test", Role.SUPER_ADMIN, null);
        collegeAdmin = createUser("admin@test.edu", Role.COLLEGE_ADMIN, college.getId());
    }

    private User createUser(String email, Role role, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass123!"));
        u.setFirstName("Initial");
        u.setLastName("Name");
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
    @DisplayName("SUPER_ADMIN can view and update own name and contactPhone; forbidden fields are ignored")
    void superAdminCanViewAndUpdateOwnProfile() throws Exception {
        Cookie superCookie = loginAs(superAdmin.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/profile").cookie(superCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("super@acadlytic.test"))
                .andExpect(jsonPath("$.data.role").value("SUPER_ADMIN"));

        mockMvc.perform(put("/api/v1/super-admin/profile")
                        .cookie(superCookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "firstName", "Updated",
                                "lastName", "Super",
                                "contactPhone", "+91 9999988888",
                                "email", "hijack@acadlytic.test",
                                "role", "COLLEGE_ADMIN",
                                "status", "SUSPENDED",
                                "id", collegeAdmin.getId(),
                                "collegeId", college.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.firstName").value("Updated"))
                .andExpect(jsonPath("$.data.lastName").value("Super"))
                .andExpect(jsonPath("$.data.contactPhone").value("+91 9999988888"))
                .andExpect(jsonPath("$.data.email").value("super@acadlytic.test"))
                .andExpect(jsonPath("$.data.role").value("SUPER_ADMIN"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Non-SUPER_ADMIN cannot access /api/v1/super-admin/profile")
    void nonSuperAdminCannotAccessSuperAdminProfile() throws Exception {
        Cookie adminCookie = loginAs(collegeAdmin.getEmail());

        mockMvc.perform(get("/api/v1/super-admin/profile").cookie(adminCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("PUT /api/v1/super-admin/colleges/{id} is disabled and returns 403 Forbidden")
    void superAdminCannotMutateCollegeProfileViaPut() throws Exception {
        Cookie superCookie = loginAs(superAdmin.getEmail());

        mockMvc.perform(put("/api/v1/super-admin/colleges/{id}", college.getId())
                        .cookie(superCookie)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
