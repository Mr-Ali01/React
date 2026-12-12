package com.acadlytic.modules.academic;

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

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "app.scheduling.enabled=false",
        "app.bootstrap.super-admin.enabled=false",
        "spring.session.jdbc.initialize-schema=never"
})
@ActiveProfiles("test")
@Testcontainers
class Dbr0604AdoptionDiscoveryRegressionTest {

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
        r.add("spring.datasource.url", Dbr0604AdoptionDiscoveryRegressionTest::jdbcUrl);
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
    @Autowired CourseAdoptionService adoptionService;
    @Autowired UniversityRepository universityRepo;
    @Autowired CollegeRepository collegeRepo;
    @Autowired UserRepository userRepo;
    @MockBean EmailSender emailSender;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    private void actAs(User u) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(u.getId(), u.getEmail(), u.getRole(), u.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void reconciledCollegeDiscoversPublishedPlatformDefaultWhileUnreconciledAndCrossUnivDoNot() {
        User superAdmin = new User();
        superAdmin.setEmail("sa-dbr0604@acadlytic.test");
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

        University jntu = new University();
        jntu.setCode("JNTU");
        jntu.setName("JNTU");
        jntu.setUniversityType(UniversityType.STATE);
        jntu.setStatus(AcademicRecordStatus.ACTIVE);
        jntu = universityRepo.save(jntu);

        // Global Course (universityId = null) + OU association + OU-scoped PUBLISHED PLATFORM_DEFAULT Curriculum
        actAs(superAdmin);
        MockHttpServletRequest req = new MockHttpServletRequest();
        CentralCourseResponse mscCs = catalogService.createCentralCourse(new CreateCentralCourseRequest(
                null, "MSC-CS", "Master of Science (Computer Science)", CourseDegreeType.PG, "M.SC.",
                "Computer Science", CentralCourseOfferingScope.AFFILIATED_COLLEGE, 1), req);
        catalogService.associateUniversityCourse(ou.getId(), new AssociateUniversityCourseRequest(mscCs.id(), "OU-MSC-CS", null), req);
        CentralSubjectResponse subj = catalogService.createCentralSubject(new CreateCentralSubjectRequest(
                null, "CS101", "Algorithms", "MSC-CS", AcademicUnitType.THEORY), req);
        CentralCurriculumDetailResponse cur = catalogService.createCentralCurriculum(mscCs.id(),
                new CreateCentralCurriculumRequest("MVP-REFERENCE-1", "CBCS", "2025-26", 1, "OU Ref", "https://osmania.ac.in", ou.getId(), false), req);
        cur = catalogService.assignCentralSubject(cur.id(), cur.semesters().get(0).id(),
                new CreateCentralCurriculumSubjectRequest(subj.id(), "CS101", AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE, null, true, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, cur.version()), req);
        cur = catalogService.markAsPlatformDefault(cur.id(), new CurriculumVersionRequest(cur.version()), req);
        CentralCurriculumDetailResponse published = catalogService.publishCentralCurriculum(cur.id(), new CurriculumVersionRequest(cur.version()), req);

        // 1. Unreconciled College (university_id = null, legacy text = "Osmania University")
        College unreconciled = new College();
        unreconciled.setName("Unreconciled College");
        unreconciled.setCode("UNREC-01");
        unreconciled.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        unreconciled.setStatus(CollegeStatus.ACTIVE);
        unreconciled.setUniversityId(null);
        unreconciled.setAffiliatedUniversityName("Osmania University");
        unreconciled = collegeRepo.save(unreconciled);

        User unrecOwner = new User();
        unrecOwner.setEmail("unrec@acadlytic.test");
        unrecOwner.setPasswordHash("x");
        unrecOwner.setFirstName("Unrec");
        unrecOwner.setLastName("Owner");
        unrecOwner.setRole(Role.COLLEGE_OWNER);
        unrecOwner.setCollegeId(unreconciled.getId());
        unrecOwner.setStatus(UserStatus.ACTIVE);
        unrecOwner = userRepo.save(unrecOwner);

        actAs(unrecOwner);
        List<CentralCatalogDiscoveryResponse> unrecList = adoptionService.listAdoptableCentralCourses("MSC-CS", null, null);
        assertEquals(1, unrecList.size());
        assertFalse(unrecList.get(0).course().universityMapped());
        assertFalse(unrecList.get(0).course().curriculumReady());
        assertEquals(0, unrecList.get(0).publishedTemplates().size());

        // 2. Reconciled OU College (university_id = ou.id)
        College ouCollege = new College();
        ouCollege.setName("OU Reconciled College");
        ouCollege.setCode("OU-COL-01");
        ouCollege.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        ouCollege.setStatus(CollegeStatus.ACTIVE);
        ouCollege.setUniversityId(ou.getId());
        ouCollege.setAffiliatedUniversityName("Osmania University");
        ouCollege = collegeRepo.save(ouCollege);

        User ouOwner = new User();
        ouOwner.setEmail("ou-owner@acadlytic.test");
        ouOwner.setPasswordHash("x");
        ouOwner.setFirstName("OU");
        ouOwner.setLastName("Owner");
        ouOwner.setRole(Role.COLLEGE_OWNER);
        ouOwner.setCollegeId(ouCollege.getId());
        ouOwner.setStatus(UserStatus.ACTIVE);
        ouOwner = userRepo.save(ouOwner);

        actAs(ouOwner);
        List<CentralCatalogDiscoveryResponse> ouList = adoptionService.listAdoptableCentralCourses("MSC-CS", null, null);
        assertEquals(1, ouList.size());
        assertNull(ouList.get(0).course().universityId());
        assertTrue(ouList.get(0).course().universityMapped());
        assertEquals("Osmania University", ouList.get(0).course().mappedUniversityName());
        assertTrue(ouList.get(0).course().curriculumReady());
        assertEquals(1, ouList.get(0).publishedTemplates().size());
        assertEquals(published.id(), ouList.get(0).publishedTemplates().get(0).id());
        assertEquals(CentralTemplateVerificationStatus.PLATFORM_DEFAULT, ouList.get(0).publishedTemplates().get(0).verificationStatus());
        assertNotNull(adoptionService.previewCentralCurriculum(published.id()));

        // 3. Cross-university College (university_id = jntu.id)
        College jntuCollege = new College();
        jntuCollege.setName("JNTU College");
        jntuCollege.setCode("JNTU-COL-01");
        jntuCollege.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        jntuCollege.setStatus(CollegeStatus.ACTIVE);
        jntuCollege.setUniversityId(jntu.getId());
        jntuCollege = collegeRepo.save(jntuCollege);

        User jntuOwner = new User();
        jntuOwner.setEmail("jntu-owner@acadlytic.test");
        jntuOwner.setPasswordHash("x");
        jntuOwner.setFirstName("JNTU");
        jntuOwner.setLastName("Owner");
        jntuOwner.setRole(Role.COLLEGE_OWNER);
        jntuOwner.setCollegeId(jntuCollege.getId());
        jntuOwner.setStatus(UserStatus.ACTIVE);
        jntuOwner = userRepo.save(jntuOwner);

        actAs(jntuOwner);
        List<CentralCatalogDiscoveryResponse> jntuList = adoptionService.listAdoptableCentralCourses("MSC-CS", null, null);
        assertEquals(1, jntuList.size());
        assertFalse(jntuList.get(0).course().universityMapped());
        assertFalse(jntuList.get(0).course().curriculumReady());
        assertEquals(0, jntuList.get(0).publishedTemplates().size());
    }
}
