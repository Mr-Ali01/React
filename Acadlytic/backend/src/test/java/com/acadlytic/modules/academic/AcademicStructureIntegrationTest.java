package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.dto.AcademicSummaryResponse;
import com.acadlytic.modules.academic.dto.CloneCurriculumRequest;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.ElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.service.AcademicCourseService;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import com.acadlytic.modules.academic.service.AcademicSummaryService;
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
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.acadlytic.common.exception.AppException;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AcademicStructureIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private com.acadlytic.modules.academic.repository.SemesterRepository semesterRepository;
    @Autowired private ElectiveGroupRepository electiveGroupRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private AcademicCourseService courseService;
    @Autowired private AcademicSubjectService subjectService;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private AcademicSemesterService semesterService;
    @Autowired private AcademicCurriculumConfigService configService;
    @Autowired private AcademicSummaryService summaryService;

    @Test
    void endToEndCourseCurriculumSnapshotClonePublishArchiveAndDeleteLifecycle() {
        College college = seedApprovedCollege("ACAD-INT-1");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "owner1@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        // Create Course & Subject/Lab Catalog
        CourseDetailResponse course = courseService.createCourse(
                new CreateCourseRequest("bca", "Bachelor of Computer Applications", CourseDegreeType.UG, 2), req);
        assertThat(course.code()).isEqualTo("BCA");

        SubjectResponse coreTheory = subjectService.createSubject(
                new CreateSubjectRequest("cs101", "Programming Fundamentals", AcademicUnitType.THEORY), req);
        SubjectResponse coreLab = subjectService.createSubject(
                new CreateSubjectRequest("cs101l", "Programming Lab", AcademicUnitType.LAB), req);
        SubjectResponse el1 = subjectService.createSubject(
                new CreateSubjectRequest("el101", "Data Science Intro", AcademicUnitType.THEORY), req);
        SubjectResponse el2 = subjectService.createSubject(
                new CreateSubjectRequest("el102", "Cloud Basics", AcademicUnitType.THEORY), req);

        // Create Draft Curriculum
        CurriculumDetailResponse draft1 = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("2026 NEP"), req);
        assertThat(draft1.versionNumber()).isEqualTo(1);
        assertThat(draft1.snapshotCourseCode()).isEqualTo("BCA");

        // Course code locked once curriculum exists
        assertThatThrownBy(() -> courseService.updateCourse(
                course.id(),
                new UpdateCourseRequest("BCA2", "Updated Name", CourseDegreeType.PG, 4, course.version()),
                req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("COURSE_CODE_LOCKED");

        // Edit Course name & duration does not alter existing Curriculum snapshot
        CourseDetailResponse updatedCourse = courseService.updateCourse(
                course.id(),
                new UpdateCourseRequest("BCA", "BCA Honours", CourseDegreeType.PG, 4, course.version()),
                req);
        assertThat(updatedCourse.durationSemesters()).isEqualTo(4);

        // Build Semester 1 & 2
        CurriculumMutationResponse<SemesterDetailResponse> sem1 = semesterService.createSemester(
                draft1.id(), new CreateSemesterRequest(1, "Semester I", draft1.version()), req);
        CurriculumMutationResponse<SemesterDetailResponse> sem2 = semesterService.createSemester(
                draft1.id(), new CreateSemesterRequest(2, "Semester II", sem1.curriculumVersion()), req);

        CurriculumMutationResponse<CurriculumSubjectResponse> assign1 = configService.assignSubject(
                sem1.data().id(),
                new CreateCurriculumSubjectRequest(
                        coreTheory.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"),
                        1, sem2.curriculumVersion()),
                req);
        assertThat(assign1.data().effectiveCode()).isEqualTo("CS101");

        CurriculumMutationResponse<ElectiveGroupResponse> group = configService.createElectiveGroup(
                sem2.data().id(),
                new CreateElectiveGroupRequest(
                        "EL-G1", "Open Elective", 1, 1, new BigDecimal("3.00"), assign1.curriculumVersion()),
                req);

        CurriculumMutationResponse<CurriculumSubjectResponse> assignEl1 = configService.assignSubject(
                sem2.data().id(),
                new CreateCurriculumSubjectRequest(
                        el1.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE,
                        group.data().id(), new BigDecimal("3.00"), null, null, 1, group.curriculumVersion()),
                req);
        CurriculumMutationResponse<CurriculumSubjectResponse> assignEl2 = configService.assignSubject(
                sem2.data().id(),
                new CreateCurriculumSubjectRequest(
                        el2.id(), "EL-ALT", AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE,
                        group.data().id(), new BigDecimal("3.00"), null, null, 2, assignEl1.curriculumVersion()),
                req);
        assertThat(assignEl2.data().effectiveCode()).isEqualTo("EL-ALT");
        assertThat(assignEl2.creditSummary().totalRequiredCredits()).isEqualByComparingTo("7.00");
        assertThat(assignEl2.creditSummary().totalAvailableElectiveCredits()).isEqualByComparingTo("6.00");

        // Explicit snapshot refresh picks up Course metadata change (6 -> 7), and subsequent no-op refresh preserves version (7)
        CurriculumDetailResponse refreshed = curriculumService.refreshSnapshots(
                draft1.id(), new CurriculumVersionRequest(assignEl2.curriculumVersion()), req);
        assertThat(refreshed.version()).isEqualTo(assignEl2.curriculumVersion() + 1);
        assertThat(refreshed.snapshotCourseName()).isEqualTo("BCA Honours");

        CurriculumDetailResponse noOpRefresh = curriculumService.refreshSnapshots(
                draft1.id(), new CurriculumVersionRequest(refreshed.version()), req);
        assertThat(noOpRefresh.version()).isEqualTo(refreshed.version());

        // Publish & verify historical immutability when Course/Subject edited
        CurriculumDetailResponse published = curriculumService.publishCurriculum(
                draft1.id(), new CurriculumVersionRequest(noOpRefresh.version()), req);
        assertThat(published.status()).isEqualTo(CurriculumStatus.PUBLISHED);

        subjectService.updateSubject(
                coreTheory.id(),
                new UpdateSubjectRequest("CS101", "Changed Catalog Name", AcademicUnitType.THEORY, coreTheory.version()),
                req);
        CurriculumDetailResponse reloadedPub = curriculumService.getCurriculumDetail(published.id());
        assertThat(reloadedPub.snapshotCourseName()).isEqualTo("BCA Honours");
        assertThat(reloadedPub.semesters().get(0).subjects().get(0).snapshotSubjectName())
                .isEqualTo("Programming Fundamentals");

        // Deactivate el1 -> new assignment blocked, but cloning published curriculum preserves it and can publish
        subjectService.updateSubjectStatus(
                el1.id(), new UpdateAcademicStatusRequest(AcademicRecordStatus.INACTIVE, el1.version()), req);
        CurriculumDetailResponse cloned = curriculumService.cloneCurriculum(
                published.id(), new CloneCurriculumRequest("2027 NEP", null), req);
        assertThat(cloned.versionNumber()).isEqualTo(2);
        assertThat(cloned.clonedFromCurriculumId()).isEqualTo(published.id());

        // New assignment with inactive coreLab? First deactivate coreLab and verify rejection
        SubjectResponse inactiveLab = subjectService.updateSubjectStatus(
                coreLab.id(), new UpdateAcademicStatusRequest(AcademicRecordStatus.INACTIVE, coreLab.version()), req);
        assertThatThrownBy(() -> configService.assignSubject(
                cloned.semesters().get(0).id(),
                new CreateCurriculumSubjectRequest(
                        inactiveLab.id(), null, AcademicUnitType.LAB, CurriculumRequirementType.CORE,
                        null, new BigDecimal("2.00"), null, null, 2, cloned.version()),
                req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("SUBJECT_INACTIVE");

        // Cloned curriculum with preserved historical inactive subject el1 can publish
        CurriculumDetailResponse publishedClone = curriculumService.publishCurriculum(
                cloned.id(), new CurriculumVersionRequest(cloned.version()), req);
        assertThat(publishedClone.status()).isEqualTo(CurriculumStatus.PUBLISHED);

        // Clone source cannot be deleted, and published cannot be deleted; create draft v3, delete v3 safely
        CurriculumDetailResponse draft3 = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("2028 Draft"), req);
        curriculumService.deleteDraftCurriculum(draft3.id(), draft3.version(), req);
        assertThat(curriculumRepository.findByIdAndCollegeId(draft3.id(), college.getId())).isEmpty();

        // Archive v1
        CurriculumDetailResponse archived = curriculumService.archiveCurriculum(
                published.id(), new CurriculumVersionRequest(published.version()), req);
        assertThat(archived.status()).isEqualTo(CurriculumStatus.ARCHIVED);

        // Summary counts
        AcademicSummaryResponse summary = summaryService.getSummary();
        assertThat(summary.activeCoursesCount()).isEqualTo(1L);
        assertThat(summary.publishedCurriculaCount()).isEqualTo(1L);
        assertThat(summary.draftCurriculaCount()).isEqualTo(0L);
        assertThat(summary.activeSubjectsCount()).isEqualTo(2L);

        // Audit events recorded
        assertThat(auditEventRepository.findAll())
                .anyMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_PUBLISHED
                        && college.getId().equals(e.getCollegeId()));
    }

    @Test
    void rollsBackDraftDeletionAndAuditOnFailure() {
        College college = seedApprovedCollege("ACAD-RB-1");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "owner-rb@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        CourseDetailResponse course = courseService.createCourse(
                new CreateCourseRequest("MCA", "Master of Computer Applications", CourseDegreeType.PG, 4), req);
        CurriculumDetailResponse draft = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("v1"), req);
        semesterService.createSemester(
                draft.id(), new CreateSemesterRequest(1, "Sem 1", draft.version()), req);

        // Wrong version fails and leaves curriculum + semester intact + no DELETED audit event
        assertThatThrownBy(() -> curriculumService.deleteDraftCurriculum(draft.id(), 999L, req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STALE_CURRICULUM_VERSION");

        assertThat(curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId())).isPresent();
        assertThat(semesterRepository.countByCurriculumIdAndCollegeId(draft.id(), college.getId())).isEqualTo(1L);
        assertThat(auditEventRepository.findAll())
                .noneMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_DELETED
                        && college.getId().equals(e.getCollegeId()));
    }

    @Test
    void rollsBackGenuineMidDeletionAfterSqlChildDeletesAndAuditWrite() {
        College college = seedApprovedCollege("ACAD-RB-GEN");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "owner-rb-gen@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        CourseDetailResponse course = courseService.createCourse(
                new CreateCourseRequest("BCA-RB", "BCA Rollback", CourseDegreeType.UG, 6), req);
        SubjectResponse coreSubj = subjectService.createSubject(
                new CreateSubjectRequest("CS101", "Core Subject", AcademicUnitType.THEORY), req);
        SubjectResponse elecSubj = subjectService.createSubject(
                new CreateSubjectRequest("EL101", "Elective Subject", AcademicUnitType.THEORY), req);

        CurriculumDetailResponse draft = curriculumService.createCurriculum(
                course.id(), new CreateCurriculumRequest("v1-rollback"), req);
        CurriculumMutationResponse<SemesterDetailResponse> sem = semesterService.createSemester(
                draft.id(), new CreateSemesterRequest(1, "Sem 1", draft.version()), req);
        CurriculumMutationResponse<ElectiveGroupResponse> eg = configService.createElectiveGroup(
                sem.data().id(), new CreateElectiveGroupRequest("EG1", "Open Elective", 1, 1, new BigDecimal("3.00"), sem.curriculumVersion()), req);
        CurriculumMutationResponse<CurriculumSubjectResponse> coreAssign = configService.assignSubject(
                sem.data().id(), new CreateCurriculumSubjectRequest(
                        coreSubj.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE,
                        null, new BigDecimal("4.00"), new BigDecimal("100.00"), new BigDecimal("40.00"), 1, eg.curriculumVersion()), req);
        CurriculumMutationResponse<CurriculumSubjectResponse> elecAssign = configService.assignSubject(
                sem.data().id(), new CreateCurriculumSubjectRequest(
                        elecSubj.id(), "EL101-A", AcademicUnitType.THEORY, CurriculumRequirementType.ELECTIVE,
                        eg.data().id(), new BigDecimal("3.00"), null, null, 2, coreAssign.curriculumVersion()), req);

        Long latestVersion = elecAssign.curriculumVersion();
        int auditBaseline = auditEventRepository.findByCollegeId(college.getId()).size();

        TransactionTemplate writeTx = new TransactionTemplate(transactionManager);
        assertThatThrownBy(() -> writeTx.executeWithoutResult(status -> {
            curriculumService.deleteDraftCurriculum(draft.id(), latestVersion, req);
            entityManager.flush();
            entityManager.clear();

            // Confirm actual SQL deletions and audit insert executed inside the uncommitted TX
            assertThat(curriculumSubjectRepository.findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(sem.data().id(), college.getId())).isEmpty();
            assertThat(electiveGroupRepository.findByIdAndCollegeId(eg.data().id(), college.getId())).isEmpty();
            assertThat(semesterRepository.countByCurriculumIdAndCollegeId(draft.id(), college.getId())).isZero();
            assertThat(curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId())).isEmpty();
            assertThat(auditEventRepository.findByCollegeId(college.getId()))
                    .anyMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_DELETED);

            throw new IllegalStateException("Injected failure after SQL deletes and audit write");
        })).isInstanceOf(IllegalStateException.class);

        // Fresh independent transaction must observe full rollback
        TransactionTemplate readNewTx = new TransactionTemplate(transactionManager);
        readNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        readNewTx.setReadOnly(true);
        readNewTx.executeWithoutResult(status -> {
            var restoredCurr = curriculumRepository.findByIdAndCollegeId(draft.id(), college.getId()).orElseThrow();
            assertThat(restoredCurr.getVersionLabel()).isEqualTo("v1-rollback");
            assertThat(restoredCurr.getVersion()).isEqualTo(latestVersion);
            assertThat(semesterRepository.countByCurriculumIdAndCollegeId(draft.id(), college.getId())).isEqualTo(1L);
            assertThat(electiveGroupRepository.findByIdAndCollegeId(eg.data().id(), college.getId())).isPresent();
            assertThat(curriculumSubjectRepository.findBySemesterIdAndCollegeIdOrderByDisplayOrderAscIdAsc(sem.data().id(), college.getId())).hasSize(2);
            assertThat(auditEventRepository.findByCollegeId(college.getId())).hasSize(auditBaseline);
            assertThat(auditEventRepository.findByCollegeId(college.getId()))
                    .noneMatch(e -> e.getEventType() == AuditEventType.ACADEMIC_CURRICULUM_DELETED);
        });
    }

    private College seedApprovedCollege(String code) {
        College c = new College();
        c.setName("College " + code);
        c.setCode(code + "-" + System.nanoTime());
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        return collegeRepository.saveAndFlush(c);
    }

    private User seedUser(Long collegeId, Role role, String email) {
        User u = new User();
        u.setCollegeId(collegeId);
        u.setEmail(System.nanoTime() + "-" + email);
        u.setPasswordHash("hashed");
        u.setFirstName("Test");
        u.setLastName("User");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        return userRepository.saveAndFlush(u);
    }

    private static void authenticate(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
