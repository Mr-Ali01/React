package com.acadlytic.modules.students;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.students.dto.AcademicYearResponse;
import com.acadlytic.modules.students.dto.AcademicYearSummaryResponse;
import com.acadlytic.modules.students.dto.AcademicYearVersionRequest;
import com.acadlytic.modules.students.dto.CreateAcademicYearRequest;
import com.acadlytic.modules.students.dto.UpdateAcademicYearRequest;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.service.AcademicYearService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AcademicYearIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private AcademicYearService academicYearService;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void academicYearLifecycleSingleCurrentClosureAndAudit() {
        College college = seedApprovedCollege("AY-INT-1");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "ay-owner1@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        // Invalid date range rejected
        assertThatThrownBy(() -> academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY26", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 5, 1), true),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("End date must be on or after");

        AcademicYearResponse ay1 = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("ay-2025-26", "Academic Year 2025-26", LocalDate.of(2025, 6, 1), LocalDate.of(2026, 5, 31), true),
                req);
        assertThat(ay1.code()).isEqualTo("AY-2025-26");
        assertThat(ay1.current()).isTrue();
        assertThat(ay1.status()).isEqualTo(AcademicYearStatus.ACTIVE);

        // Creating a second current year clears the first
        AcademicYearResponse ay2 = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026-27", "Academic Year 2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), true),
                req);
        assertThat(ay2.current()).isTrue();
        assertThat(academicYearService.getAcademicYear(ay1.id()).current()).isFalse();

        // Update AY1 with stale version fails
        assertThatThrownBy(() -> academicYearService.updateAcademicYear(
                ay1.id(),
                new UpdateAcademicYearRequest("AY-2025-26", "Updated", LocalDate.of(2025, 6, 1), LocalDate.of(2026, 5, 31), 999L),
                req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STALE_ACADEMIC_VERSION");

        // Update AY1 with current version succeeds
        AcademicYearResponse latestAy1 = academicYearService.getAcademicYear(ay1.id());
        AcademicYearResponse updatedAy1 = academicYearService.updateAcademicYear(
                ay1.id(),
                new UpdateAcademicYearRequest("AY-2025-26", "Academic Year 2025-26 Revised", LocalDate.of(2025, 6, 1), LocalDate.of(2026, 5, 31), latestAy1.version()),
                req);
        assertThat(updatedAy1.name()).isEqualTo("Academic Year 2025-26 Revised");

        // Cannot close the current academic year (AY2)
        assertThatThrownBy(() -> academicYearService.closeAcademicYear(ay2.id(), new AcademicYearVersionRequest(ay2.version()), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("CANNOT_CLOSE_CURRENT_ACADEMIC_YEAR");

        // Close non-current AY1 succeeds
        AcademicYearResponse closedAy1 = academicYearService.closeAcademicYear(
                updatedAy1.id(), new AcademicYearVersionRequest(updatedAy1.version()), req);
        assertThat(closedAy1.status()).isEqualTo(AcademicYearStatus.CLOSED);
        assertThat(closedAy1.closedAt()).isNotNull();

        // Closed academic year cannot be edited or set current
        assertThatThrownBy(() -> academicYearService.updateAcademicYear(
                closedAy1.id(),
                new UpdateAcademicYearRequest("AY-2025-26", "Edit Closed", LocalDate.of(2025, 6, 1), LocalDate.of(2026, 5, 31), closedAy1.version()),
                req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("ACADEMIC_YEAR_CLOSED");

        assertThatThrownBy(() -> academicYearService.setCurrentAcademicYear(
                closedAy1.id(), new AcademicYearVersionRequest(closedAy1.version()), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("ACADEMIC_YEAR_CLOSED");

        // Summary & filtered list
        AcademicYearSummaryResponse summary = academicYearService.getSummary();
        assertThat(summary.totalCount()).isEqualTo(2);
        assertThat(summary.activeCount()).isEqualTo(1);
        assertThat(summary.closedCount()).isEqualTo(1);
        assertThat(summary.currentAcademicYearId()).isEqualTo(ay2.id());

        PageResponse<AcademicYearResponse> activeList = academicYearService.listAcademicYears(null, AcademicYearStatus.ACTIVE, 0, 10);
        assertThat(activeList.content()).hasSize(1);
        assertThat(activeList.content().getFirst().id()).isEqualTo(ay2.id());

        assertThat(auditEventRepository.findByCollegeId(college.getId()))
                .extracting(e -> e.getEventType())
                .contains(
                        AuditEventType.ACADEMIC_YEAR_CREATED,
                        AuditEventType.ACADEMIC_YEAR_UPDATED,
                        AuditEventType.ACADEMIC_YEAR_CLOSED
                );
    }

    @Test
    void tenantIsolationAndSuperAdminDenied() throws Exception {
        College collegeA = seedApprovedCollege("AY-TENA");
        College collegeB = seedApprovedCollege("AY-TENB");
        User ownerA = seedUser(collegeA.getId(), Role.COLLEGE_OWNER, "ay-ownera@acad.test");
        User ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "ay-ownerb@acad.test");
        User superAdmin = seedUser(null, Role.SUPER_ADMIN, "ay-sa@acad.test");

        authenticate(ownerA);
        AcademicYearResponse ayA = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), true),
                new MockHttpServletRequest());

        // College B cannot read or mutate College A's academic year
        authenticate(ownerB);
        assertThatThrownBy(() -> academicYearService.getAcademicYear(ayA.id()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("ACADEMIC_YEAR_NOT_FOUND");

        // SUPER_ADMIN blocked with 403 on College academic-years endpoint
        SecurityContextHolder.clearContext();
        Cookie saCookie = loginAs(superAdmin.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/academic-years").cookie(saCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    void concurrentSetCurrentSerializationPreservesSingleCurrentYear() throws Exception {
        College college = seedApprovedCollege("AY-CONC");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "ay-conc@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        AcademicYearResponse ay1 = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-C1", "Year 1", LocalDate.of(2025, 6, 1), LocalDate.of(2026, 5, 31), false), req);
        AcademicYearResponse ay2 = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-C2", "Year 2", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), false), req);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Void> task1 = () -> {
                authenticate(owner);
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                academicYearService.setCurrentAcademicYear(ay1.id(), new AcademicYearVersionRequest(ay1.version()), new MockHttpServletRequest());
                return null;
            };
            Callable<Void> task2 = () -> {
                authenticate(owner);
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                academicYearService.setCurrentAcademicYear(ay2.id(), new AcademicYearVersionRequest(ay2.version()), new MockHttpServletRequest());
                return null;
            };

            Future<Void> f1 = pool.submit(task1);
            Future<Void> f2 = pool.submit(task2);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            f1.get(15, TimeUnit.SECONDS);
            f2.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        authenticate(owner);
        List<AcademicYearResponse> all = academicYearService.listAcademicYears(null, null, 0, 10).content();
        long currentCount = all.stream().filter(AcademicYearResponse::current).count();
        assertThat(currentCount).isEqualTo(1);
    }

    private College seedApprovedCollege(String code) {
        College c = new College();
        c.setName("College " + code);
        c.setCode(code + "-" + System.nanoTime());
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        return collegeRepository.saveAndFlush(c);
    }

    private Cookie loginAs(String email, String password) throws Exception {
        Cookie xsrf = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn()
                .getResponse()
                .getCookie("XSRF-TOKEN");
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return res.getResponse().getCookie("ACADLYTIC_SID");
    }

    private User seedUser(Long collegeId, Role role, String email) {
        User u = new User();
        u.setCollegeId(collegeId);
        u.setRole(role);
        u.setEmail(System.nanoTime() + "-" + email);
        u.setPasswordHash(passwordEncoder.encode("StrongPassphrase!2026"));
        u.setFirstName("Test");
        u.setLastName("User");
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.saveAndFlush(u);
    }

    private void authenticate(User user) {
        AcadlyticUserPrincipal principal = toPrincipal(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private AcadlyticUserPrincipal toPrincipal(User user) {
        return new AcadlyticUserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.getCollegeId()
        );
    }
}
