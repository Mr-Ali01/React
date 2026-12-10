package com.acadlytic.modules.academic;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.ApproveCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CentralSubjectRequestResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.InlineCreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.InlineReplaceCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.RejectCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.repository.CentralSubjectRepository;
import com.acadlytic.modules.academic.repository.CentralSubjectRequestRepository;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import com.acadlytic.modules.academic.service.CentralSubjectContributionService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IndependentSubjectCustomizationIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CourseRepository courseRepository;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private AcademicSemesterService semesterService;
    @Autowired private AcademicSubjectService subjectService;
    @Autowired private AcademicCurriculumConfigService configService;
    @Autowired private CentralSubjectContributionService contributionService;
    @Autowired private CentralSubjectRequestRepository requestRepository;
    @Autowired private CentralSubjectRepository centralSubjectRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void inlineCreationCustomizationTenantIsolationAndGlobalContributionWorkflow() {
        User superAdmin = createUser("sa-" + UUID.randomUUID() + "@test.local", Role.SUPER_ADMIN, null);
        College collegeA = createApprovedCollege("COLA");
        User ownerA = createUser("ownerA-" + UUID.randomUUID() + "@test.local", Role.COLLEGE_OWNER, collegeA.getId());
        College collegeB = createApprovedCollege("COLB");
        User ownerB = createUser("ownerB-" + UUID.randomUUID() + "@test.local", Role.COLLEGE_OWNER, collegeB.getId());

        MockHttpServletRequest req = new MockHttpServletRequest();

        // 1. College A creates Course + Curriculum + Semester, then inline-creates a local Subject
        authenticate(ownerA);
        Course courseA = createActiveCourse(collegeA.getId(), "BCA", "Bachelor of Computer Applications");
        CurriculumDetailResponse currA = curriculumService.createCurriculum(
                courseA.getId(), new CreateCurriculumRequest("2026 Draft"), req);
        var semA = semesterService.createSemester(
                currA.id(), new CreateSemesterRequest(1, "Semester 1", currA.version()), req);

        String uniqueCode = "QNT" + (System.nanoTime() % 10000);
        CurriculumMutationResponse<CurriculumSubjectResponse> inlineRes = configService.createAndAssignSubject(
                semA.data().id(),
                new InlineCreateCurriculumSubjectRequest(
                        uniqueCode,
                        "Quantum Computing Basics",
                        AcademicUnitType.THEORY,
                        "QNT-P1",
                        "Quantum Paper I",
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("40.00"),
                        1,
                        semA.curriculumVersion()),
                req);

        assertThat(inlineRes.data().effectiveName()).isEqualTo("Quantum Paper I");
        assertThat(inlineRes.data().effectiveCode()).isEqualTo("QNT-P1");
        assertThat(inlineRes.data().snapshotSubjectCode()).isEqualTo(uniqueCode);
        assertThat(subjectRepository.existsByCollegeIdAndCode(collegeA.getId(), uniqueCode)).isTrue();

        // Duplicate local code in College A is rejected
        assertThatThrownBy(() -> configService.createAndAssignSubject(
                semA.data().id(),
                new InlineCreateCurriculumSubjectRequest(
                        uniqueCode,
                        "Duplicate Subject",
                        AcademicUnitType.THEORY,
                        null,
                        null,
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        null,
                        null,
                        2,
                        inlineRes.curriculumVersion()),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already exists in your college");

        // 2. College B creates an equivalent Subject via normal catalog -> consolidates into same PENDING request
        authenticate(ownerB);
        createActiveCourse(collegeB.getId(), "BSC", "Bachelor of Science");
        SubjectResponse subjB = subjectService.createSubject(
                new CreateSubjectRequest(uniqueCode, "Quantum Computing Basics", AcademicUnitType.THEORY), req);
        SubjectResponse otherSubjB = subjectService.createSubject(
                new CreateSubjectRequest("OTHB1", "College B Exclusive", AcademicUnitType.LAB), req);

        authenticate(superAdmin);
        var pendingPage = contributionService.listRequests(CentralSubjectRequestStatus.PENDING, null, uniqueCode, 0, 10);
        assertThat(pendingPage.content()).hasSize(1);
        CentralSubjectRequestResponse consolidated = pendingPage.content().get(0);
        assertThat(consolidated.requestCount()).isEqualTo(2);
        assertThat(consolidated.originatingCollegeId()).isEqualTo(collegeA.getId());

        // 3. Tenant isolation: College A cannot replace assignment with College B's subject
        authenticate(ownerA);
        assertThatThrownBy(() -> configService.updateAssignment(
                semA.data().id(),
                inlineRes.data().id(),
                new UpdateCurriculumSubjectRequest(
                        otherSubjB.id(),
                        "QNT-P1",
                        "Quantum Paper I",
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("40.00"),
                        1,
                        inlineRes.curriculumVersion(),
                        inlineRes.data().version()),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Replacement catalog subject not found");

        // 4. College A creates second local subject, replaces assignment while preserving source provenance
        SubjectResponse replacementA = subjectService.createSubject(
                new CreateSubjectRequest("REP101", "Applied Quantum", AcademicUnitType.THEORY), req);

        CurriculumSubject rawCs = curriculumSubjectRepository.findByIdAndCollegeId(inlineRes.data().id(), collegeA.getId())
                .orElseThrow();
        rawCs.setOfficialSubjectCode("OFF-QNT");
        rawCs.setOfficialSubjectName("Official Quantum");
        curriculumSubjectRepository.saveAndFlush(rawCs);
        CurriculumSubject reloadedCs = curriculumSubjectRepository.findById(rawCs.getId()).orElseThrow();

        CurriculumMutationResponse<CurriculumSubjectResponse> updated = configService.updateAssignment(
                semA.data().id(),
                inlineRes.data().id(),
                new UpdateCurriculumSubjectRequest(
                        replacementA.id(),
                        "QNT-CUSTOM",
                        "Custom Applied Quantum",
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("40.00"),
                        1,
                        inlineRes.curriculumVersion(),
                        reloadedCs.getVersion()),
                req);

        assertThat(updated.data().subjectId()).isEqualTo(replacementA.id());
        assertThat(updated.data().effectiveName()).isEqualTo("Custom Applied Quantum");
        assertThat(updated.data().effectiveCode()).isEqualTo("QNT-CUSTOM");
        assertThat(updated.data().officialSubjectCode()).isEqualTo("OFF-QNT");
        assertThat(updated.data().officialSubjectName()).isEqualTo("Official Quantum");

        // 4b. RF-SC-04: Inline create & replace existing assignment's subject in one transaction
        String inlineReplaceCode = "INL" + (System.nanoTime() % 10000);
        CurriculumMutationResponse<CurriculumSubjectResponse> inlineReplaced = configService.replaceAssignmentWithNewSubject(
                semA.data().id(),
                updated.data().id(),
                new InlineReplaceCurriculumSubjectRequest(
                        inlineReplaceCode,
                        "Inline Replaced Quantum",
                        AcademicUnitType.THEORY,
                        "QNT-INL",
                        "Inline Paper Name",
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("40.00"),
                        1,
                        updated.curriculumVersion(),
                        updated.data().version()),
                req);
        assertThat(inlineReplaced.data().snapshotSubjectCode()).isEqualTo(inlineReplaceCode);
        assertThat(inlineReplaced.data().snapshotSubjectName()).isEqualTo("Inline Replaced Quantum");
        assertThat(inlineReplaced.data().effectiveName()).isEqualTo("Inline Paper Name");
        assertThat(inlineReplaced.data().officialSubjectCode()).isEqualTo("OFF-QNT");

        // Publish curriculum -> historical structure becomes immutable
        CurriculumDetailResponse published = curriculumService.publishCurriculum(
                currA.id(), new CurriculumVersionRequest(inlineReplaced.curriculumVersion()), req);
        assertThatThrownBy(() -> configService.updateAssignment(
                semA.data().id(),
                inlineReplaced.data().id(),
                new UpdateCurriculumSubjectRequest(
                        null,
                        "QNT-EDIT",
                        "Attempted Mutation",
                        AcademicUnitType.THEORY,
                        CurriculumRequirementType.CORE,
                        null,
                        new BigDecimal("4.00"),
                        new BigDecimal("100.00"),
                        new BigDecimal("40.00"),
                        1,
                        published.version(),
                        inlineReplaced.data().version()),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Only DRAFT curricula can be modified");

        // 5. Non-SuperAdmin cannot approve global subject request
        assertThatThrownBy(() -> contributionService.approveAndCreateGlobal(
                consolidated.id(),
                new ApproveCentralSubjectRequest(null, null, null, null, null, consolidated.version()),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Only Super Admin");

        // 6. SuperAdmin approves -> creates global CentralSubject, leaves College A/B subjects untouched, rejects duplicate approval
        authenticate(superAdmin);
        CentralSubjectRequestResponse approved = contributionService.approveAndCreateGlobal(
                consolidated.id(),
                new ApproveCentralSubjectRequest(uniqueCode, "Quantum Computing Basics", "COMMON", AcademicUnitType.THEORY, "Approved", consolidated.version()),
                req);
        assertThat(approved.status()).isEqualTo(CentralSubjectRequestStatus.APPROVED);
        assertThat(approved.resolvedCentralSubjectId()).isNotNull();
        assertThat(centralSubjectRepository.findById(approved.resolvedCentralSubjectId())).isPresent();
        assertThat(subjectRepository.findById(subjB.id()).orElseThrow().getCentralSubjectId()).isNull();

        assertThatThrownBy(() -> contributionService.approveAndCreateGlobal(
                approved.id(),
                new ApproveCentralSubjectRequest(null, null, null, null, null, approved.version()),
                req))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already been resolved");

        // 7. Reject workflow with required reason
        var othPending = contributionService.listRequests(CentralSubjectRequestStatus.PENDING, null, "OTHB1", 0, 10);
        assertThat(othPending.content()).hasSize(1);
        CentralSubjectRequestResponse othReq = othPending.content().get(0);
        CentralSubjectRequestResponse rejected = contributionService.rejectRequest(
                othReq.id(),
                new RejectCentralSubjectRequest("Institution-specific lab only.", othReq.version()),
                req);
        assertThat(rejected.status()).isEqualTo(CentralSubjectRequestStatus.REJECTED);
        // 8. RF-SC-02: Same code with different name/unitType in another college is NOT treated as equivalent
        College collegeC = createApprovedCollege("COLC");
        User ownerC = createUser("ownerC-" + UUID.randomUUID() + "@test.local", Role.COLLEGE_OWNER, collegeC.getId());
        authenticate(ownerC);
        createActiveCourse(collegeC.getId(), "BSC", "Bachelor of Science");
        subjectService.createSubject(
                new CreateSubjectRequest(uniqueCode, "Quantum Optics Lab", AcademicUnitType.LAB), req);
        authenticate(superAdmin);
        var distinctPending = contributionService.listRequests(CentralSubjectRequestStatus.PENDING, AcademicUnitType.LAB, uniqueCode, 0, 10);
        assertThat(distinctPending.content()).hasSize(1);
        assertThat(distinctPending.content().get(0).requestedName()).isEqualTo("Quantum Optics Lab");
    }

    private Course createActiveCourse(Long collegeId, String code, String name) {
        Course course = new Course();
        course.setCollegeId(collegeId);
        course.setCode(code);
        course.setName(name);
        course.setDegreeType(CourseDegreeType.UG);
        course.setDurationSemesters(1);
        course.setStatus(AcademicRecordStatus.ACTIVE);
        return courseRepository.saveAndFlush(course);
    }

    private College createApprovedCollege(String prefix) {
        College c = new College();
        c.setCode(prefix + "-" + (System.nanoTime() % 100000));
        c.setName(prefix + " Institute of Technology");
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        c.setPermanentlyRejected(false);
        c.setResubmissionCount(0);
        c.setActionRequiredCount(0);
        return collegeRepository.saveAndFlush(c);
    }

    private User createUser(String email, Role role, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash("hashed-password");
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setCollegeId(collegeId);
        u.setEmailVerifiedAt(java.time.Instant.now());
        return userRepository.saveAndFlush(u);
    }

    private void authenticate(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(),
                user.getEmail(),
                user.getRole(),
                user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
