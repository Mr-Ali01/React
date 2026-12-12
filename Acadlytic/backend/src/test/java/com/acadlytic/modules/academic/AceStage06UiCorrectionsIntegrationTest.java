package com.acadlytic.modules.academic;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.modules.academic.dto.*;
import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.repository.*;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.outbox.service.EmailSender;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "app.scheduling.enabled=false",
        "app.bootstrap.super-admin.enabled=false",
        "spring.session.jdbc.initialize-schema=never"
})
@ActiveProfiles("test")
@Testcontainers
class AceStage06UiCorrectionsIntegrationTest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("acadlytic_test")
            .withUsername("acadlytic_test")
            .withPassword("acadlytic_test_pass")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci",
                    "--default-time-zone=+00:00", "--log-bin-trust-function-creators=1");

    private static String jdbcUrl() {
        String url = MYSQL.getJdbcUrl();
        return url + (url.contains("?") ? "&" : "?") + "useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", AceStage06UiCorrectionsIntegrationTest::jdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        r.add("spring.flyway.target", () -> "17");
        for (String v : List.of("v13", "v14", "v15", "v16", "v17")) {
            r.add("app.flyway." + v + ".cutover-authorized", () -> "true");
            r.add("app.flyway." + v + ".authorized-jdbc-url", MYSQL::getJdbcUrl);
            r.add("app.flyway." + v + ".authorized-schema", MYSQL::getDatabaseName);
        }
    }

    @Autowired CentralAcademicCatalogService catalogService;
    @Autowired UniversityRepository universityRepo;
    @Autowired UserRepository userRepo;
    @MockBean EmailSender emailSender;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void centralSubjectUnitTypeFilteringBeforePaginationAndGlobalCourseUniversityMapping() {
        User superAdmin = new User();
        superAdmin.setEmail("sa-aceui@acadlytic.test");
        superAdmin.setPasswordHash("x");
        superAdmin.setFirstName("Super");
        superAdmin.setLastName("Admin");
        superAdmin.setRole(Role.SUPER_ADMIN);
        superAdmin.setStatus(UserStatus.ACTIVE);
        superAdmin = userRepo.save(superAdmin);

        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(
                superAdmin.getId(), superAdmin.getEmail(), superAdmin.getRole(), null);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));

        MockHttpServletRequest req = new MockHttpServletRequest();

        University ou = new University();
        ou.setCode("OU");
        ou.setName("Osmania University");
        ou.setUniversityType(UniversityType.STATE);
        ou.setStatus(AcademicRecordStatus.ACTIVE);
        ou = universityRepo.save(ou);

        // Create subjects across all 5 unit types (global, universityId = null)
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "TH101", "Discrete Math", "COMMON", AcademicUnitType.THEORY), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "TH102", "Operating Systems", "COMMON", AcademicUnitType.THEORY), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "TH103", "Compiler Design", "COMMON", AcademicUnitType.THEORY), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "LB101", "OS Lab", "COMMON", AcademicUnitType.LAB), req);
        CentralSubjectResponse inactiveLab = catalogService.createCentralSubject(
                new CreateCentralSubjectRequest(null, "LB102", "Legacy Lab", "COMMON", AcademicUnitType.LAB), req);
        catalogService.updateCentralSubjectStatus(inactiveLab.id(), new UpdateAcademicStatusRequest(AcademicRecordStatus.INACTIVE, inactiveLab.version()), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "PR101", "Field Practical", "COMMON", AcademicUnitType.PRACTICAL), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "PJ101", "Capstone Project", "COMMON", AcademicUnitType.PROJECT), req);
        catalogService.createCentralSubject(new CreateCentralSubjectRequest(null, "SM101", "Research Seminar", "COMMON", AcademicUnitType.SEMINAR), req);

        // ACE-UI-01: Unit-type filtering happens BEFORE pagination
        PageResponse<CentralSubjectResponse> allPage = catalogService.listCentralSubjects(null, null, null, null, 0, 2);
        assertEquals(8L, allPage.totalElements());
        assertEquals(4, allPage.totalPages());

        PageResponse<CentralSubjectResponse> theoryPage = catalogService.listCentralSubjects(null, null, AcademicUnitType.THEORY, null, 0, 2);
        assertEquals(3L, theoryPage.totalElements());
        assertEquals(2, theoryPage.totalPages());
        assertTrue(theoryPage.content().stream().allMatch(s -> s.defaultUnitType() == AcademicUnitType.THEORY));

        PageResponse<CentralSubjectResponse> labPage = catalogService.listCentralSubjects(null, null, AcademicUnitType.LAB, null, 0, 10);
        assertEquals(2L, labPage.totalElements());
        assertEquals(1, labPage.totalPages());

        // Combined status + unitType + search filter
        PageResponse<CentralSubjectResponse> activeLabPage = catalogService.listCentralSubjects(null, AcademicRecordStatus.ACTIVE, AcademicUnitType.LAB, "OS Lab", 0, 10);
        assertEquals(1L, activeLabPage.totalElements());
        assertEquals("LB101", activeLabPage.content().get(0).officialCode());

        assertEquals(1L, catalogService.listCentralSubjects(null, null, AcademicUnitType.PRACTICAL, null, 0, 10).totalElements());
        assertEquals(1L, catalogService.listCentralSubjects(null, null, AcademicUnitType.PROJECT, null, 0, 10).totalElements());
        assertEquals(1L, catalogService.listCentralSubjects(null, null, AcademicUnitType.SEMINAR, null, 0, 10).totalElements());

        // ACE-UI-02: Global Course retains universityId = null while exposing associated university name
        CentralCourseResponse mappedCourse = catalogService.createCentralCourse(new CreateCentralCourseRequest(
                null, "BA-EPP", "B.A. (Economics, Political Science, Public Administration)",
                CourseDegreeType.UG, "B.A.", "EPP", CentralCourseOfferingScope.AFFILIATED_COLLEGE, 6), req);
        catalogService.associateUniversityCourse(ou.getId(), new AssociateUniversityCourseRequest(mappedCourse.id(), "OU-BA-EPP", null), req);

        CentralCourseResponse unmappedCourse = catalogService.createCentralCourse(new CreateCentralCourseRequest(
                null, "GLOBAL-CERT", "Global Certificate",
                CourseDegreeType.CERTIFICATE, "CERT", null, CentralCourseOfferingScope.ALL, 1), req);

        CentralCourseResponse fetchedMapped = catalogService.getCentralCourse(mappedCourse.id());
        assertNull(fetchedMapped.universityId());
        assertTrue(fetchedMapped.universityMapped());
        assertEquals("Osmania University", fetchedMapped.mappedUniversityName());
        assertFalse(fetchedMapped.curriculumReady());

        CentralCourseResponse fetchedUnmapped = catalogService.getCentralCourse(unmappedCourse.id());
        assertNull(fetchedUnmapped.universityId());
        assertFalse(fetchedUnmapped.universityMapped());
        assertNull(fetchedUnmapped.mappedUniversityName());
    }
}
