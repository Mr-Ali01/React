package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.AdoptCourseRequest;
import com.acadlytic.modules.academic.dto.AdoptTemplateRequest;
import com.acadlytic.modules.academic.dto.AssociateUniversityCourseRequest;
import com.acadlytic.modules.academic.dto.AuthorizeDeviationRequest;
import com.acadlytic.modules.academic.dto.CentralCatalogDiscoveryResponse;
import com.acadlytic.modules.academic.dto.CentralCourseResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectResponse;
import com.acadlytic.modules.academic.dto.CloneCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CloneCurriculumRequest;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CreateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateUniversityRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.ReconcileCollegeUniversityRequest;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UniversityResponse;
import com.acadlytic.modules.academic.dto.UpdateCurriculumRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CentralTemplateVerificationStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.UniversityCentralCourse;
import com.acadlytic.modules.academic.repository.UniversityCentralCourseRepository;
import com.acadlytic.modules.academic.entity.CustomizationOrigin;
import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.DeviationTargetField;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.entity.UniversityType;
import com.acadlytic.modules.academic.repository.AcademicDeviationAuthorizationRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.auth.repository.AuditEventRepository;
import com.acadlytic.modules.auth.service.AuditEventService;
import org.springframework.boot.test.mock.mockito.SpyBean;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import com.acadlytic.modules.academic.service.AcademicCourseService;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
import com.acadlytic.modules.academic.service.CourseAdoptionService;
import com.acadlytic.modules.academic.service.UniversityMasterService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.dto.RegisterCollegeRequest;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.colleges.service.CollegeRegistrationService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CentralAcademicAndAdoptionIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private UniversityMasterService universityService;
    @Autowired private CentralAcademicCatalogService centralCatalogService;
    @Autowired private CourseAdoptionService adoptionService;
    @Autowired private AcademicDeviationService deviationService;
    @Autowired private AcademicCourseService courseService;
    @Autowired private AcademicSubjectService subjectService;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private AcademicSemesterService semesterService;
    @Autowired private AcademicCurriculumConfigService configService;
    @Autowired private CollegeRegistrationService registrationService;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private UniversityCentralCourseRepository universityCentralCourseRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private ElectiveGroupRepository electiveGroupRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private AcademicDeviationAuthorizationRepository deviationRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @SpyBean private AuditEventService auditEventService;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void universityMasterReconciliationAndRegistrationCompatibility() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        String uCode = "OU_" + shortId();
        UniversityResponse univ1 = universityService.createUniversity(
                new CreateUniversityRequest(uCode, "Osmania University " + uCode, "OU", "Hyderabad", UniversityType.STATE),
                mockReq());
        UniversityResponse univ2 = universityService.createUniversity(
                new CreateUniversityRequest("JNTU_" + shortId(), "JNTU Hyderabad", "JNTUH", "Hyderabad", UniversityType.STATE),
                mockReq());

        assertThat(universityService.listActiveUniversitiesForRegistration())
                .extracting(UniversityResponse::id)
                .contains(univ1.id(), univ2.id());

        // Public registration with universityId + affiliationRequestNote
        SecurityContextHolder.clearContext();
        String cCode = "REG" + shortId();
        var reg1 = registrationService.register(new RegisterCollegeRequest(
                "St Xavier College " + cCode, cCode, "Osmania University",
                "123 Main St", null, "Hyderabad", "Telangana", "India", "500001",
                null, "+919876543210", "John", "Doe", "admin+" + cCode + "@example.com",
                "StrongPass#2026!", univ1.id(), "Official OU affiliate"), "127.0.0.1");
        College registeredCollege = collegeRepository.findById(reg1.collegeId()).orElseThrow();
        assertThat(registeredCollege.getUniversityId()).isEqualTo(univ1.id());
        assertThat(registeredCollege.getAffiliationRequestNote()).isEqualTo("Official OU affiliate");

        // Backward-compatible registration without universityId
        String cCode2 = "LEG" + shortId();
        var reg2 = registrationService.register(new RegisterCollegeRequest(
                "Legacy College " + cCode2, cCode2, "Custom Univ",
                "456 Road", null, "Hyderabad", "Telangana", "India", "500002",
                null, "+919876543211", "Jane", "Doe", "admin+" + cCode2 + "@example.com",
                "StrongPass#2026!"), "127.0.0.2");
        College legacyCollege = collegeRepository.findById(reg2.collegeId()).orElseThrow();
        assertThat(legacyCollege.getUniversityId()).isNull();

        // Super admin reconciles legacyCollege to univ1
        authenticateAs(superAdmin);
        universityService.reconcileCollegeUniversity(
                legacyCollege.getId(),
                new ReconcileCollegeUniversityRequest(univ1.id(), "Verified docs", legacyCollege.getVersion()),
                mockReq());
        College reconciled = collegeRepository.findById(legacyCollege.getId()).orElseThrow();
        assertThat(reconciled.getUniversityId()).isEqualTo(univ1.id());
    }

    @Test
    void centralCatalogDiscoveryAtomicAdoptionSubjectAliasAndTemplateAdoption() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("OU" + shortId(), "Osmania Univ", "OU", "Hyderabad", UniversityType.STATE),
                mockReq());

        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(
                        univ.id(), "BCA", "Bachelor of Computer Applications",
                        CourseDegreeType.UG, "BCA", null,
                        CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());

        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "CS101", "Programming in C", "BCA_SEM1", AcademicUnitType.THEORY),
                mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "CS102", "C Programming Lab", "BCA_SEM1", AcademicUnitType.LAB),
                mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "EL201", "Cloud Basics", "BCA_SEM2", AcademicUnitType.THEORY),
                mockReq());

        // Create Template 1 (CBCS 2024)
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS 2024", cs1.id(), cs2.id(), cs3.id());

        // Create Template 2 (NEP 2025) - unverified/draft initially
        CentralCurriculumDetailResponse t2Draft = centralCatalogService.createCentralCurriculum(
                cc.id(),
                new CreateCentralCurriculumRequest("NEP 2025", "NEP", "2025-26", 2, "OU NEP", null, univ.id(), false),
                mockReq());

        // CF-01: Create an active eligible course with NO ready curriculum, plus an ineligible CAMPUS_ONLY course
        CentralCourseResponse unreadyCourse = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(
                        univ.id(), "BCOM", "B.Com Computer Applications",
                        CourseDegreeType.UG, "BCOM", null,
                        CentralCourseOfferingScope.AFFILIATED_COLLEGE, 6),
                mockReq());
        CentralCourseResponse campusOnlyCourse = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(
                        univ.id(), "PHD", "PhD Computer Science",
                        CourseDegreeType.PG, "PHD", null,
                        CentralCourseOfferingScope.CAMPUS_ONLY, 4),
                mockReq());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);

        // Pre-seed a colliding local Subject with code "CS101" (without centralSubjectId) to verify deterministic alias handling
        Subject collidingLocal = new Subject();
        collidingLocal.setCollegeId(college.getId());
        collidingLocal.setCode("CS101");
        collidingLocal.setName("Legacy Local Subject");
        collidingLocal.setDefaultUnitType(AcademicUnitType.THEORY);
        collidingLocal.setStatus(AcademicRecordStatus.ACTIVE);
        subjectRepository.saveAndFlush(collidingLocal);

        authenticateAs(owner);
        List<CentralCatalogDiscoveryResponse> discovery = adoptionService.listAdoptableCentralCourses(null, null, null);
        assertThat(discovery).extracting(d -> d.course().id()).contains(cc.id(), unreadyCourse.id());
        assertThat(discovery).extracting(d -> d.course().id()).doesNotContain(campusOnlyCourse.id());
        var bcaEntry = discovery.stream().filter(d -> d.course().id().equals(cc.id())).findFirst().orElseThrow();
        assertThat(bcaEntry.course().curriculumReady()).isTrue();
        assertThat(bcaEntry.publishedTemplates()).extracting(t -> t.id()).containsExactly(t1.id());
        var bcomEntry = discovery.stream().filter(d -> d.course().id().equals(unreadyCourse.id())).findFirst().orElseThrow();
        assertThat(bcomEntry.course().curriculumReady()).isFalse();
        assertThat(bcomEntry.publishedTemplates()).isEmpty();

        // CF-01 search filter across eligible directory
        assertThat(adoptionService.listAdoptableCentralCourses("B.Com", CourseDegreeType.UG, null))
                .extracting(d -> d.course().id())
                .containsExactly(unreadyCourse.id());

        // Adopt Course + Template 1
        CourseDetailResponse adopted = adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq());
        assertThat(adopted.code()).isEqualTo("BCA");
        assertThat(adopted.curricula()).hasSize(1);
        Long adoptedCurId = adopted.curricula().get(0).id();

        CurriculumDetailResponse curDetail = curriculumService.getCurriculumDetail(adoptedCurId);
        assertThat(curDetail.semesters()).hasSize(2);
        List<CurriculumSubject> persistedAssignments = curriculumSubjectRepository
                .findByCurriculumIdAndCollegeIdOrderBySemesterIdAscDisplayOrderAscIdAsc(adoptedCurId, college.getId());
        assertThat(persistedAssignments).hasSize(3);
        assertThat(persistedAssignments).allSatisfy(cs -> {
            assertThat(cs.getCustomizationOrigin()).isEqualTo(CustomizationOrigin.OFFICIAL_ADOPTED);
            assertThat(cs.getSourceCentralCsId()).isNotNull();
        });

        // Verify colliding CS101 got a deterministic alias code while preserving officialSubjectCode="CS101"
        Subject aliasedSubject = subjectRepository.findByCollegeIdAndCentralSubjectId(college.getId(), cs1.id()).orElseThrow();
        assertThat(aliasedSubject.getCode()).startsWith("CS101_");
        assertThat(aliasedSubject.getOfficialSubjectCode()).isEqualTo("CS101");

        // Reconciling affiliation after course adoption must fail
        authenticateAs(superAdmin);
        College freshCollege = collegeRepository.findById(college.getId()).orElseThrow();
        assertThatThrownBy(() -> universityService.reconcileCollegeUniversity(
                college.getId(),
                new ReconcileCollegeUniversityRequest(univ.id(), "Late change", freshCollege.getVersion()),
                mockReq()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("adopted");

        // Publish Template 2 and adopt into existing course
        Long t2Sem1 = t2Draft.semesters().get(0).id();
        t2Draft = centralCatalogService.assignCentralSubject(t2Draft.id(), t2Sem1,
                new CreateCentralCurriculumSubjectRequest(cs1.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, true, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, t2Draft.version()),
                mockReq());
        Long t2Sem2 = t2Draft.semesters().get(1).id();
        t2Draft = centralCatalogService.assignCentralSubject(t2Draft.id(), t2Sem2,
                new CreateCentralCurriculumSubjectRequest(cs2.id(), null, AcademicUnitType.LAB, CurriculumRequirementType.CORE,
                        null, false, new BigDecimal("2.00"), new BigDecimal("50.00"), new BigDecimal("20.00"), 1, t2Draft.version()),
                mockReq());
        t2Draft = centralCatalogService.verifyCentralCurriculum(t2Draft.id(), new CurriculumVersionRequest(t2Draft.version()), mockReq());
        CentralCurriculumDetailResponse t2Published = centralCatalogService.publishCentralCurriculum(
                t2Draft.id(), new CurriculumVersionRequest(t2Draft.version()), mockReq());

        authenticateAs(owner);
        var v2Summary = adoptionService.adoptTemplate(adopted.id(), new AdoptTemplateRequest(t2Published.id(), "NEP 2025"), mockReq());
        assertThat(v2Summary.versionNumber()).isEqualTo(2);

        // Duplicate adoptTemplate for same template must fail
        assertThatThrownBy(() -> adoptionService.adoptTemplate(adopted.id(), new AdoptTemplateRequest(t2Published.id(), "Dup"), mockReq()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already been adopted");
    }

    @Test
    void concurrentDuplicateAdoptionAllowsExactlyOneWinner() throws Exception {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("CONC" + shortId(), "Concurrent Univ", "CU", "Hyderabad", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ.id(), "MCA", "MCA", CourseDegreeType.PG, "MCA", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "MC101", "Algorithms", "MCA1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "MC102", "Algo Lab", "MCA1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "MC201", "Cloud", "MCA2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> task = () -> {
                authenticateAs(owner);
                ready.countDown();
                start.await();
                try {
                    adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq());
                    return true;
                } catch (Exception ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> f1 = pool.submit(task);
            Future<Boolean> f2 = pool.submit(task);
            ready.await();
            start.countDown();
            int wins = (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0);
            assertThat(wins).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void courseFirstWorkflowRetiredBlankEndpointsAndControlledDeviations() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("DEV" + shortId(), "Deviation Univ", "DU", "Hyderabad", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ.id(), "BSC", "B.Sc CS", CourseDegreeType.UG, "BSC", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BS101", "Discrete Math", "BSC1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BS102", "Math Lab", "BSC1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BS201", "AI Elective", "BSC2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);
        authenticateAs(owner);

        // 1. Course-first Subject prerequisite (409 COLLEGE_COURSE_ADOPTION_REQUIRED)
        assertThatThrownBy(() -> subjectService.createSubject(
                new CreateSubjectRequest("LOC101", "Local Skill", AcademicUnitType.THEORY), mockReq()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo("COLLEGE_COURSE_ADOPTION_REQUIRED"));

        // 2. Retired blank course creation (403 CENTRAL_COURSE_ADOPTION_REQUIRED)
        assertThatThrownBy(() -> courseService.createCourse(
                new CreateCourseRequest("CUSTOM", "Custom", CourseDegreeType.UG, 6), mockReq()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo("CENTRAL_COURSE_ADOPTION_REQUIRED"));

        // Adopt course
        CourseDetailResponse adopted = adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq());
        Long curId = adopted.curricula().get(0).id();

        // 3. Independent curriculum creation succeeds even for adopted courses (BD-59-02/BD-59-03)
        CurriculumDetailResponse blankV2 = curriculumService.createCurriculum(
                adopted.id(), new CreateCurriculumRequest("Local Independent v2"), mockReq());
        assertThat(blankV2.status()).isEqualTo(CurriculumStatus.DRAFT);

        // 4. Local Subject creation succeeds AFTER course adoption
        SubjectResponse localSub = subjectService.createSubject(
                new CreateSubjectRequest("LOC101", "Local Skill", AcademicUnitType.THEORY), mockReq());
        assertThat(localSub.code()).isEqualTo("LOC101");

        // 5. Flexible college CRUD on adopted curriculum without deviation authorization (BD-59-02)
        CurriculumDetailResponse detail = curriculumService.getCurriculumDetail(curId);
        var sem1 = detail.semesters().get(0);
        var sem2 = detail.semesters().get(1);
        var core1 = sem1.subjects().stream()
                .filter(s -> s.effectiveCode().equals("BS101"))
                .findFirst().orElseThrow();

        var mutated = configService.updateAssignment(
                sem1.id(), core1.id(),
                new UpdateCurriculumSubjectRequest(
                        null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null,
                        new BigDecimal("5.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1,
                        detail.version(), core1.version()),
                mockReq());
        assertThat(mutated.data().credits()).isEqualByComparingTo("5.00");

        // Deleting sem2 assignments & elective group then deleting semester and updating draft duration succeed independently
        var sem2Sub = sem2.subjects().get(0);
        var sem2Eg = sem2.electiveGroups().get(0);
        var afterAssignDel = configService.removeAssignment(
                sem2.id(), sem2Sub.id(), mutated.curriculumVersion(), sem2Sub.version(), mockReq());
        var afterEgDel = configService.deleteElectiveGroup(
                sem2.id(), sem2Eg.id(), afterAssignDel.curriculumVersion(), sem2Eg.version(), mockReq());
        var afterSemDel = semesterService.deleteSemester(
                curId, sem2.id(), afterEgDel.curriculumVersion(), sem2.version(), mockReq());
        var afterDurationEdit = curriculumService.updateDraftMetadata(
                curId, new UpdateCurriculumRequest("Edited", 1, afterSemDel.curriculumVersion()), mockReq());
        assertThat(afterDurationEdit.durationSemesters()).isEqualTo(1);

        // 6. Clone preserves local customized credits (5.00)
        CurriculumDetailResponse cloned = curriculumService.cloneCurriculum(
                curId, new CloneCurriculumRequest("Clone v2", afterDurationEdit.version()), mockReq());
        assertThat(cloned.id()).isNotEqualTo(curId);
        var clonedCore = cloned.semesters().get(0).subjects().stream()
                .filter(s -> s.effectiveCode().equals("BS101"))
                .findFirst().orElseThrow();
        assertThat(clonedCore.credits()).isEqualByComparingTo("5.00");
    }

    @Test
    void genuineLateStageAdoptionRollbackLeavesZeroOrphanRecords() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("RBK" + shortId(), "Rollback Univ", "RU", "Hyderabad", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ.id(), "BBA", "BBA", CourseDegreeType.UG, "BBA", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BB101", "Accounting", "BBA1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BB102", "Accounting Lab", "BBA1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "BB201", "Marketing", "BBA2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);

        // Existing subject in college that must remain untouched
        Subject preExisting = new Subject();
        preExisting.setCollegeId(college.getId());
        preExisting.setCode("PRE101");
        preExisting.setName("Pre-Existing");
        preExisting.setDefaultUnitType(AcademicUnitType.THEORY);
        preExisting.setStatus(AcademicRecordStatus.ACTIVE);
        subjectRepository.saveAndFlush(preExisting);

        // Fail at the very end (during audit recording, AFTER Course, Curriculum, Semesters, ElectiveGroups, Subjects, Assignments are flushed)
        doThrow(new RuntimeException("Simulated late-stage failure"))
                .when(auditEventService)
                .record(eq(AuditEventType.ACADEMIC_COURSE_ADOPTED), any(), any(), any(), eq(college.getId()), any(), any(), any());
        try {
            authenticateAs(owner);
            assertThatThrownBy(() -> adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq()))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Simulated late-stage failure");
        } finally {
            reset(auditEventService);
        }

        assertThat(courseRepository.existsByCollegeIdAndCentralCourseId(college.getId(), cc.id())).isFalse();
        assertThat(curriculumRepository.countByCollegeId(college.getId())).isZero();
        assertThat(subjectRepository.countByCollegeIdAndStatus(college.getId(), AcademicRecordStatus.ACTIVE)).isEqualTo(1L);
        assertThat(subjectRepository.findByCollegeIdAndCentralSubjectId(college.getId(), cs1.id())).isEmpty();
        assertThat(auditEventRepository.findAll().stream()
                .filter(a -> college.getId().equals(a.getCollegeId()) && a.getEventType() == AuditEventType.ACADEMIC_COURSE_ADOPTED)
                .toList()).isEmpty();
    }

    @Test
    void concurrentCentralLifecycleDeactivationVersusAdoptionMaintainsConsistentState() throws Exception {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("LIFE" + shortId(), "Lifecycle Univ", "LU", "Hyderabad", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ.id(), "BCOMC", "B.Com", CourseDegreeType.UG, "BCOM", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "LC101", "Sub 1", "LC1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "LC102", "Sub 2", "LC1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "LC201", "Sub 3", "LC2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> adoptFuture = pool.submit(() -> {
                authenticateAs(owner);
                ready.countDown();
                start.await();
                try {
                    adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq());
                    return true;
                } catch (AppException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            Future<Boolean> deactivateFuture = pool.submit(() -> {
                authenticateAs(superAdmin);
                ready.countDown();
                start.await();
                try {
                    centralCatalogService.updateCentralCourseStatus(
                            cc.id(), new UpdateAcademicStatusRequest(AcademicRecordStatus.INACTIVE, cc.version()), mockReq());
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            ready.await();
            start.countDown();
            boolean adopted = adoptFuture.get();
            assertThat(deactivateFuture.get()).isTrue();
            assertThat(courseRepository.existsByCollegeIdAndCentralCourseId(college.getId(), cc.id())).isEqualTo(adopted);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void concurrentCentralCurriculumArchivalVersusAdoptionMaintainsConsistentState() throws Exception {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ = universityService.createUniversity(
                new CreateUniversityRequest("ARCH" + shortId(), "Archival Univ", "AU", "Hyderabad", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ.id(), "BCA_AR", "BCA", CourseDegreeType.UG, "BCA", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "AR101", "Sub 1", "AR1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "AR102", "Sub 2", "AR1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ.id(), "AR201", "Sub 3", "AR2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College college = createApprovedCollege(univ.id());
        User owner = createUser(college.getId(), Role.COLLEGE_OWNER);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> adoptFuture = pool.submit(() -> {
                authenticateAs(owner);
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start latch timed out");
                }
                try {
                    adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq());
                    return true;
                } catch (AppException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            Future<Boolean> archiveFuture = pool.submit(() -> {
                authenticateAs(superAdmin);
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Start latch timed out");
                }
                try {
                    centralCatalogService.archiveCentralCurriculum(
                            t1.id(), new CurriculumVersionRequest(t1.version()), mockReq());
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            boolean adopted = adoptFuture.get(15, TimeUnit.SECONDS);
            assertThat(archiveFuture.get(15, TimeUnit.SECONDS)).isTrue();
            assertThat(courseRepository.existsByCollegeIdAndCentralCourseId(college.getId(), cc.id())).isEqualTo(adopted);
            assertThat(curriculumRepository.countByCollegeId(college.getId())).isEqualTo(adopted ? 1L : 0L);
            authenticateAs(superAdmin);
            assertThat(centralCatalogService.getCentralCurriculumDetail(t1.id()).status())
                    .isEqualTo(CurriculumStatus.ARCHIVED);
        } finally {
            SecurityContextHolder.clearContext();
            pool.shutdownNow();
            pool.awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void crossUniversityAdoptionRejectedWithZeroPersistence() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ1 = universityService.createUniversity(
                new CreateUniversityRequest("U1_" + shortId(), "University One", "U1", "Hyderabad", UniversityType.STATE),
                mockReq());
        UniversityResponse univ2 = universityService.createUniversity(
                new CreateUniversityRequest("U2_" + shortId(), "University Two", "U2", "Warangal", UniversityType.STATE),
                mockReq());
        CentralCourseResponse cc = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(univ1.id(), "XUNIV", "Cross Univ Course", CourseDegreeType.UG, "XUNIV", null, CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ1.id(), "XU101", "Sub 1", "XU1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ1.id(), "XU102", "Sub 2", "XU1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(univ1.id(), "XU201", "Sub 3", "XU2", AcademicUnitType.THEORY), mockReq());
        CentralCurriculumDetailResponse t1 = createAndPublishCentralTemplate(cc.id(), "CBCS", cs1.id(), cs2.id(), cs3.id());

        College collegeInUniv2 = createApprovedCollege(univ2.id());
        User owner = createUser(collegeInUniv2.getId(), Role.COLLEGE_OWNER);
        authenticateAs(owner);

        assertThatThrownBy(() -> adoptionService.adoptCourse(new AdoptCourseRequest(cc.id(), t1.id()), mockReq()))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> {
                    AppException appEx = (AppException) ex;
                    assertThat(appEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(appEx.getErrorCode()).isEqualTo("CENTRAL_COURSE_UNIVERSITY_MISMATCH");
                });

        assertThat(courseRepository.existsByCollegeIdAndCentralCourseId(collegeInUniv2.getId(), cc.id())).isFalse();
        assertThat(curriculumRepository.countByCollegeId(collegeInUniv2.getId())).isZero();
        assertThat(subjectRepository.countByCollegeIdAndStatus(collegeInUniv2.getId(), AcademicRecordStatus.ACTIVE)).isZero();
    }

    @Test
    void globalCourseReusePlatformDefaultDiscoveryAndReopenWorkflow() {
        User superAdmin = createUser(null, Role.SUPER_ADMIN);
        authenticateAs(superAdmin);

        UniversityResponse univ1 = universityService.createUniversity(
                new CreateUniversityRequest("GLB1" + shortId(), "Global Univ 1", "GU1", "Hyderabad", UniversityType.STATE),
                mockReq());
        UniversityResponse univ2 = universityService.createUniversity(
                new CreateUniversityRequest("GLB2" + shortId(), "Global Univ 2", "GU2", "Warangal", UniversityType.STATE),
                mockReq());

        // Global course without universityId + global subjects
        CentralCourseResponse globalCourse = centralCatalogService.createCentralCourse(
                new CreateCentralCourseRequest(
                        null, "MCA-GLB", "Master of Computer Applications",
                        CourseDegreeType.PG, "MCA", null,
                        CentralCourseOfferingScope.AFFILIATED_COLLEGE, 2),
                mockReq());
        assertThat(globalCourse.universityId()).isNull();

        String suffix = shortId();
        CentralSubjectResponse cs1 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(null, "MC101_" + suffix, "Algorithms", "MCA1", AcademicUnitType.THEORY), mockReq());
        CentralSubjectResponse cs2 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(null, "MC102_" + suffix, "Algorithms Lab", "MCA1", AcademicUnitType.LAB), mockReq());
        CentralSubjectResponse cs3 = centralCatalogService.createCentralSubject(
                new CreateCentralSubjectRequest(null, "MC201_" + suffix, "Distributed Systems", "MCA2", AcademicUnitType.THEORY), mockReq());

        // Create PLATFORM_DEFAULT template (global) and publish it
        CentralCurriculumDetailResponse platformDefault = centralCatalogService.createCentralCurriculum(
                globalCourse.id(),
                new CreateCentralCurriculumRequest("Platform Default 2026", "CBCS", "2026-27", 2, "Acadlytic Default", null, null, true),
                mockReq());
        assertThat(platformDefault.semesters()).hasSize(2);
        Long pSem1 = platformDefault.semesters().get(0).id();
        Long pSem2 = platformDefault.semesters().get(1).id();
        platformDefault = centralCatalogService.assignCentralSubject(platformDefault.id(), pSem1,
                new CreateCentralCurriculumSubjectRequest(cs1.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, false, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, platformDefault.version()),
                mockReq());
        platformDefault = centralCatalogService.assignCentralSubject(platformDefault.id(), pSem2,
                new CreateCentralCurriculumSubjectRequest(cs3.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, false, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, platformDefault.version()),
                mockReq());
        platformDefault = centralCatalogService.publishCentralCurriculum(
                platformDefault.id(), new CurriculumVersionRequest(platformDefault.version()), mockReq());
        assertThat(platformDefault.verificationStatus()).isEqualTo(CentralTemplateVerificationStatus.PLATFORM_DEFAULT);
        assertThat(platformDefault.status()).isEqualTo(CurriculumStatus.PUBLISHED);

        // Clone platform default into univ1-specific template and verify univ2 cannot adopt univ1-specific template
        CentralCurriculumDetailResponse univ1Draft = centralCatalogService.cloneCentralCurriculum(
                platformDefault.id(), new CloneCentralCurriculumRequest("Univ1 CBCS", univ1.id(), false), mockReq());
        assertThat(univ1Draft.clonedFromCentralCurriculumId()).isEqualTo(platformDefault.id());
        univ1Draft = centralCatalogService.verifyCentralCurriculum(
                univ1Draft.id(), new CurriculumVersionRequest(univ1Draft.version()), mockReq());
        CentralCurriculumDetailResponse univ1Published = centralCatalogService.publishCentralCurriculum(
                univ1Draft.id(), new CurriculumVersionRequest(univ1Draft.version()), mockReq());

        // Associate globalCourse with univ1
        centralCatalogService.associateUniversityCourse(
                univ1.id(), new AssociateUniversityCourseRequest(globalCourse.id(), "OU-MCA", univ1Published.id()), mockReq());

        College college2 = createApprovedCollege(univ2.id());
        User owner2 = createUser(college2.getId(), Role.COLLEGE_OWNER);
        authenticateAs(owner2);

        // College2 (univ2) sees globalCourse via PLATFORM_DEFAULT fallback, but NOT univ1Published
        List<CentralCatalogDiscoveryResponse> c2Discovery = adoptionService.listAdoptableCentralCourses("MCA-GLB", null, null);
        assertThat(c2Discovery).hasSize(1);
        assertThat(c2Discovery.get(0).publishedTemplates()).extracting(t -> t.id())
                .containsExactly(platformDefault.id());

        assertThatThrownBy(() -> adoptionService.adoptCourse(
                new AdoptCourseRequest(globalCourse.id(), univ1Published.id()), mockReq()))
                .isInstanceOf(AppException.class);

        // College2 adopts globalCourse with platformDefault, publishes, then reopens to DRAFT
        CourseDetailResponse adopted = adoptionService.adoptCourse(
                new AdoptCourseRequest(globalCourse.id(), platformDefault.id()), mockReq());
        Long curId = adopted.curricula().get(0).id();
        CurriculumDetailResponse draft = curriculumService.getCurriculumDetail(curId);
        CurriculumDetailResponse published = curriculumService.publishCurriculum(
                curId, new CurriculumVersionRequest(draft.version()), mockReq());
        assertThat(published.status()).isEqualTo(CurriculumStatus.PUBLISHED);

        CurriculumDetailResponse reopened = curriculumService.reopenToDraft(
                curId, new CurriculumVersionRequest(published.version()), mockReq());
        assertThat(reopened.status()).isEqualTo(CurriculumStatus.DRAFT);
    }

    private CentralCurriculumDetailResponse createAndPublishCentralTemplate(
            Long centralCourseId, String schemeLabel,
            Long sub1Id, Long sub2Id, Long sub3Id) {
        Long univId = universityCentralCourseRepository.findAllByCentralCourseIdOrderByIdAsc(centralCourseId).stream()
                .findFirst().map(UniversityCentralCourse::getUniversityId).orElse(null);
        boolean isPlatformDefault = (univId == null);
        CentralCurriculumDetailResponse c = centralCatalogService.createCentralCurriculum(
                centralCourseId,
                new CreateCentralCurriculumRequest(schemeLabel + " 2024", schemeLabel, "2024-25", 2, "Official Syllabus", null, univId, isPlatformDefault),
                mockReq());
        Long sem1Id = c.semesters().get(0).id();
        c = centralCatalogService.assignCentralSubject(c.id(), sem1Id,
                new CreateCentralCurriculumSubjectRequest(sub1Id, null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, true, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, c.version()),
                mockReq());
        c = centralCatalogService.assignCentralSubject(c.id(), sem1Id,
                new CreateCentralCurriculumSubjectRequest(sub2Id, null, AcademicUnitType.LAB, CurriculumRequirementType.CORE,
                        null, false, new BigDecimal("2.00"), new BigDecimal("50.00"), new BigDecimal("20.00"), 2, c.version()),
                mockReq());
        Long sem2Id = c.semesters().get(1).id();
        c = centralCatalogService.addCentralElectiveGroup(c.id(), sem2Id,
                new CreateCentralElectiveGroupRequest("EL1", "Elective 1", 1, 1, new BigDecimal("3.00"), c.version()), mockReq());
        Long egId = c.semesters().get(1).electiveGroups().get(0).id();
        c = centralCatalogService.assignCentralSubject(c.id(), sem2Id,
                new CreateCentralCurriculumSubjectRequest(sub3Id, null, AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE,
                        egId, false, new BigDecimal("3.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, c.version()),
                mockReq());
        c = isPlatformDefault
                ? centralCatalogService.markAsPlatformDefault(c.id(), new CurriculumVersionRequest(c.version()), mockReq())
                : centralCatalogService.verifyCentralCurriculum(c.id(), new CurriculumVersionRequest(c.version()), mockReq());
        return centralCatalogService.publishCentralCurriculum(c.id(), new CurriculumVersionRequest(c.version()), mockReq());
    }

    private College createApprovedCollege(Long universityId) {
        College c = new College();
        c.setName("College " + shortId());
        c.setCode("COL" + shortId());
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        c.setPermanentlyRejected(false);
        c.setResubmissionCount(0);
        c.setActionRequiredCount(0);
        c.setUniversityId(universityId);
        return collegeRepository.saveAndFlush(c);
    }

    private User createUser(Long collegeId, Role role) {
        User u = new User();
        u.setCollegeId(collegeId);
        u.setFirstName("Test");
        u.setLastName(role.name());
        u.setEmail("u_" + shortId() + "@example.com");
        u.setPasswordHash("hashed");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.saveAndFlush(u);
    }

    private static void authenticateAs(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static MockHttpServletRequest mockReq() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("127.0.0.1");
        return req;
    }

    private static String shortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }
}
