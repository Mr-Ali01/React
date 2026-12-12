package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.controller.SuperAdminCentralCatalogController;
import com.acadlytic.modules.academic.dto.*;
import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.repository.*;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
import com.acadlytic.modules.academic.service.CourseAdoptionService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.service.EmailSender;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.scheduling.enabled=false",
        "app.bootstrap.super-admin.enabled=false",
        "spring.session.jdbc.initialize-schema=never"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class BdAce05PlatformDefaultIntegrationTest {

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
        r.add("spring.datasource.url", BdAce05PlatformDefaultIntegrationTest::jdbcUrl);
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

    @Autowired MockMvc mockMvc;
    @Autowired SuperAdminCentralCatalogController superAdminController;
    @Autowired CentralAcademicCatalogService catalogService;
    @Autowired CourseAdoptionService adoptionService;
    @Autowired UniversityRepository universityRepo;
    @Autowired CentralCourseRepository centralCourseRepo;
    @Autowired UniversityCentralCourseRepository uccRepo;
    @Autowired CentralSubjectRepository centralSubjectRepo;
    @Autowired CollegeRepository collegeRepo;
    @Autowired UserRepository userRepo;
    @MockBean EmailSender emailSender;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private AcadlyticUserPrincipal principal(User u) {
        return new AcadlyticUserPrincipal(u.getId(), u.getEmail(), u.getRole(), u.getCollegeId());
    }

    private void actAs(User u) {
        AcadlyticUserPrincipal p = principal(u);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void universityAssociatedPlatformDefaultWorkflowPublicationAdoptionAndGuards() throws Exception {
        User superAdmin = new User();
        superAdmin.setEmail("sa-bdace05@acadlytic.test");
        superAdmin.setPasswordHash("x");
        superAdmin.setFirstName("Super");
        superAdmin.setLastName("Admin");
        superAdmin.setRole(Role.SUPER_ADMIN);
        superAdmin.setStatus(UserStatus.ACTIVE);
        superAdmin = userRepo.save(superAdmin);

        University ou = new University();
        ou.setCode("OU");
        ou.setName("Osmania University");
        ou.setUniversityType(UniversityType.STATE);
        ou.setStatus(AcademicRecordStatus.ACTIVE);
        ou = universityRepo.save(ou);

        University otherUniv = new University();
        otherUniv.setCode("JNTU");
        otherUniv.setName("JNTU");
        otherUniv.setUniversityType(UniversityType.STATE);
        otherUniv.setStatus(AcademicRecordStatus.ACTIVE);
        otherUniv = universityRepo.save(otherUniv);

        College c1 = new College();
        c1.setName("College One");
        c1.setCode("COL1");
        c1.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c1.setStatus(CollegeStatus.ACTIVE);
        c1.setUniversityId(ou.getId());
        c1 = collegeRepo.save(c1);

        College c2 = new College();
        c2.setName("College Two");
        c2.setCode("COL2");
        c2.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c2.setStatus(CollegeStatus.ACTIVE);
        c2.setUniversityId(otherUniv.getId());
        c2 = collegeRepo.save(c2);

        User owner1 = new User();
        owner1.setEmail("owner1-bdace05@acadlytic.test");
        owner1.setPasswordHash("x");
        owner1.setFirstName("Owner");
        owner1.setLastName("One");
        owner1.setRole(Role.COLLEGE_OWNER);
        owner1.setCollegeId(c1.getId());
        owner1.setStatus(UserStatus.ACTIVE);
        owner1 = userRepo.save(owner1);

        User owner2 = new User();
        owner2.setEmail("owner2-bdace05@acadlytic.test");
        owner2.setPasswordHash("x");
        owner2.setFirstName("Owner");
        owner2.setLastName("Two");
        owner2.setRole(Role.COLLEGE_OWNER);
        owner2.setCollegeId(c2.getId());
        owner2.setStatus(UserStatus.ACTIVE);
        owner2 = userRepo.save(owner2);

        actAs(superAdmin);
        MockHttpServletRequest req = new MockHttpServletRequest();

        CentralCourseResponse course = catalogService.createCentralCourse(new CreateCentralCourseRequest(
                null, "MSC-CS", "M.Sc. Computer Science", CourseDegreeType.PG, "M.SC.",
                "Computer Science", CentralCourseOfferingScope.AFFILIATED_COLLEGE, 1), req);
        catalogService.associateUniversityCourse(ou.getId(), new AssociateUniversityCourseRequest(course.id(), "OU-MSC-CS", null), req);
        CentralSubjectResponse subj = catalogService.createCentralSubject(new CreateCentralSubjectRequest(
                null, "CS101", "Algorithms", "MSC-CS", AcademicUnitType.THEORY), req);

        // 1. University-associated DRAFT -> PLATFORM_DEFAULT + publish
        CentralCurriculumDetailResponse univDraft = catalogService.createCentralCurriculum(course.id(),
                new CreateCentralCurriculumRequest("Ref v1", "CBCS", "2025-26", 1, "OU Ref", "https://osmania.ac.in", ou.getId(), false), req);
        univDraft = catalogService.assignCentralSubject(univDraft.id(), univDraft.semesters().get(0).id(),
                new CreateCentralCurriculumSubjectRequest(subj.id(), "CS101", AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null, true, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, univDraft.version()), req);

        // Unauthorized role rejected (403 AccessDeniedException)
        actAs(owner1);
        final long draftIdForAuth = univDraft.id();
        final long draftVerForAuth = univDraft.version();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> superAdminController.markAsPlatformDefault(draftIdForAuth, new CurriculumVersionRequest(draftVerForAuth), req));
        actAs(superAdmin);

        // Stale optimistic version rejected (409)
        final long curId = univDraft.id();
        assertThrows(AppException.class, () -> catalogService.markAsPlatformDefault(curId, new CurriculumVersionRequest(999L), req));

        // Mark university-associated draft as PLATFORM_DEFAULT
        CentralCurriculumDetailResponse markedDefault = catalogService.markAsPlatformDefault(
                univDraft.id(), new CurriculumVersionRequest(univDraft.version()), req);
        assertEquals(CentralTemplateVerificationStatus.PLATFORM_DEFAULT, markedDefault.verificationStatus());
        assertEquals(ou.getId(), markedDefault.universityId());

        // Global draft -> PLATFORM_DEFAULT remains valid; VERIFIED_OFFICIAL on global rejected
        CentralCurriculumDetailResponse globalDraft = catalogService.createCentralCurriculum(course.id(),
                new CreateCentralCurriculumRequest("Global v2", "CBCS", "2025-26", 1, "Global", "https://example.org", null, false), req);
        assertThrows(AppException.class, () -> catalogService.verifyCentralCurriculum(globalDraft.id(), new CurriculumVersionRequest(globalDraft.version()), req));
        CentralCurriculumDetailResponse globalMarked = catalogService.markAsPlatformDefault(globalDraft.id(), new CurriculumVersionRequest(globalDraft.version()), req);
        assertEquals(CentralTemplateVerificationStatus.PLATFORM_DEFAULT, globalMarked.verificationStatus());

        // Unverified draft cannot be published or adopted
        CentralCurriculumDetailResponse unverifiedDraft = catalogService.createCentralCurriculum(course.id(),
                new CreateCentralCurriculumRequest("Unverified v3", "CBCS", "2025-26", 1, "OU", "https://osmania.ac.in", ou.getId(), false), req);
        unverifiedDraft = catalogService.assignCentralSubject(unverifiedDraft.id(), unverifiedDraft.semesters().get(0).id(),
                new CreateCentralCurriculumSubjectRequest(subj.id(), "CS101", AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null, true, new BigDecimal("4.00"), null, null, 1, unverifiedDraft.version()), req);
        final long unvId = unverifiedDraft.id();
        final long unvVer = unverifiedDraft.version();
        assertThrows(AppException.class, () -> catalogService.publishCentralCurriculum(unvId, new CurriculumVersionRequest(unvVer), req));

        // Publish university-associated PLATFORM_DEFAULT; immutable afterwards
        CentralCurriculumDetailResponse published = catalogService.publishCentralCurriculum(
                markedDefault.id(), new CurriculumVersionRequest(markedDefault.version()), req);
        assertEquals(CurriculumStatus.PUBLISHED, published.status());
        assertEquals(CentralTemplateVerificationStatus.PLATFORM_DEFAULT, published.verificationStatus());
        assertThrows(AppException.class, () -> catalogService.verifyCentralCurriculum(published.id(), new CurriculumVersionRequest(published.version()), req));

        // College 1 (OU) sees and adopts published university-associated PLATFORM_DEFAULT; UNVERIFIED excluded
        actAs(owner1);
        List<CentralCatalogDiscoveryResponse> discovery1 = adoptionService.listAdoptableCentralCourses(null, null, null);
        assertEquals(1, discovery1.size());
        assertEquals(1, discovery1.get(0).publishedTemplates().size());
        assertEquals(CentralTemplateVerificationStatus.PLATFORM_DEFAULT, discovery1.get(0).publishedTemplates().get(0).verificationStatus());

        assertThrows(AppException.class, () -> adoptionService.adoptCourse(new AdoptCourseRequest(course.id(), unvId), req));
        CourseDetailResponse adopted = adoptionService.adoptCourse(new AdoptCourseRequest(course.id(), published.id()), req);
        assertEquals("MSC-CS", adopted.code());

        // Tenant / university isolation: College 2 (JNTU) cannot adopt OU's PLATFORM_DEFAULT template
        actAs(owner2);
        assertThrows(AppException.class, () -> adoptionService.adoptCourse(new AdoptCourseRequest(course.id(), published.id()), req));
    }
}
