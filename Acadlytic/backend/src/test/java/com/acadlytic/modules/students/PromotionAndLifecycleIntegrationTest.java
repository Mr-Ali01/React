package com.acadlytic.modules.students;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteRequest;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteResponse;
import com.acadlytic.modules.students.dto.BulkPromotionPreviewResponse;
import com.acadlytic.modules.students.dto.PromoteSemesterRequest;
import com.acadlytic.modules.students.dto.PromoteSemesterResponse;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.dto.TransferSectionRequest;
import com.acadlytic.modules.students.dto.TransitionLifecycleRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.ElectiveSelectionStatus;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import com.acadlytic.modules.students.service.BulkPromotionService;
import com.acadlytic.modules.students.service.SemesterPromotionService;
import com.acadlytic.modules.students.service.StudentAdmissionAndEnrollmentService;
import com.acadlytic.modules.students.service.StudentLifecycleService;
import com.acadlytic.modules.students.service.StudentSubjectAllocationService;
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

import java.math.BigDecimal;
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

class PromotionAndLifecycleIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private ElectiveGroupRepository electiveGroupRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private AcademicYearRepository academicYearRepository;
    @Autowired private CourseBatchRepository batchRepository;
    @Autowired private BatchSectionRepository sectionRepository;
    @Autowired private StudentEnrollmentRepository enrollmentRepository;
    @Autowired private StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    @Autowired private StudentLifecycleEventRepository lifecycleEventRepository;
    @Autowired private StudentAdmissionAndEnrollmentService admissionService;
    @Autowired private StudentSubjectAllocationService allocationService;
    @Autowired private SemesterPromotionService promotionService;
    @Autowired private BulkPromotionService bulkPromotionService;
    @Autowired private StudentLifecycleService lifecycleService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void individualAndBulkPromotionSnapshotsRollbackAndConcurrencyWorkEndToEnd() throws Exception {
        Fixture f = createFixture("PRO");
        authenticate(f.owner);

        // Register & enroll two ACTIVE students and one ON_HOLD student in Sem 1
        StudentRegistrationResponse s1 = admitStudent(f, RegistrationMode.REGISTER_AND_ENROLL, "Aarav One", "HT-PRO-001", f.secA.getId());
        StudentRegistrationResponse s2 = admitStudent(f, RegistrationMode.REGISTER_AND_ENROLL, "Diya Two", "HT-PRO-002", f.secA.getId());
        StudentRegistrationResponse s3 = admitStudent(f, RegistrationMode.REGISTER_AND_ENROLL, "Karan Hold", "HT-PRO-003", f.secA.getId());

        lifecycleService.transitionLifecycle(
                s3.enrollment().id(),
                new TransitionLifecycleRequest(StudentLifecycleStatus.ON_HOLD, "Medical leave", LocalDate.now(), null, s3.enrollment().version()),
                new MockHttpServletRequest());

        // 1. Rollback on allocation failure: invalid elective ID in Sem 2 rolls back promotion completely
        assertThatThrownBy(() -> promotionService.promoteIndividual(
                s1.enrollment().id(),
                new PromoteSemesterRequest(f.ayNext.getId(), 1, s1.enrollment().version(), List.of(999999L), "Bad elective"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("does not belong");
        assertThat(enrollmentRepository.findByIdAndCollegeId(s1.enrollment().id(), f.college.getId()).orElseThrow()
                .getCurrentSemesterNumber()).isEqualTo(1);
        assertThat(semesterEnrollmentRepository.findByCollegeIdAndEnrollmentIdAndSemesterNumber(
                f.college.getId(), s1.enrollment().id(), 1).orElseThrow().getStatus())
                .isEqualTo(SemesterEnrollmentStatus.ACTIVE);

        // 2. Concurrent duplicate promotion race on s1: only 1 succeeds
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Boolean> task = () -> {
                authenticate(f.owner);
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    promotionService.promoteIndividual(
                            s1.enrollment().id(),
                            new PromoteSemesterRequest(f.ayNext.getId(), 1, s1.enrollment().version(), List.of(), "Promoted to Sem 2"),
                            new MockHttpServletRequest());
                    return true;
                } catch (AppException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> f1 = pool.submit(task);
            Future<Boolean> f2 = pool.submit(task);
            ready.await(5, TimeUnit.SECONDS);
            go.countDown();
            int wins = (f1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (f2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertThat(wins).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        // Verify Sem 1 PROMOTED & Sem 2 ACTIVE with PENDING_SELECTION electives + immutable Sem 1 snapshot
        authenticate(f.owner);
        List<StudentSemesterEnrollmentResponse> s1Sems = allocationService.listEnrollmentSemesters(s1.enrollment().id());
        assertThat(s1Sems).hasSize(2);
        assertThat(s1Sems.get(0).status()).isEqualTo(SemesterEnrollmentStatus.PROMOTED);
        assertThat(s1Sems.get(1).semesterNumber()).isEqualTo(2);
        assertThat(s1Sems.get(1).status()).isEqualTo(SemesterEnrollmentStatus.ACTIVE);
        assertThat(s1Sems.get(1).electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.PENDING_SELECTION);
        assertThat(s1Sems.get(1).academicYearId()).isEqualTo(f.ayNext.getId());
        assertThat(s1Sems).extracting(StudentSemesterEnrollmentResponse::sectionRollNumber).containsExactly(1, 1);

        // 3. Cannot promote beyond final curriculum semester (Sem 2 -> 3)
        var s1UpdatedEnr = enrollmentRepository.findByIdAndCollegeId(s1.enrollment().id(), f.college.getId()).orElseThrow();
        assertThatThrownBy(() -> promotionService.promoteIndividual(
                s1.enrollment().id(),
                new PromoteSemesterRequest(f.ayNext.getId(), 2, s1UpdatedEnr.getVersion(), List.of(), "Over max"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("final semester");

        // 4. Bulk promotion preview (zero writes) identifies s2 eligible and s3 ON_HOLD ineligible
        BulkPromotionPreviewResponse preview = bulkPromotionService.previewBulkPromotion(
                f.course.getId(), f.batch.getId(), 1, null, f.ayNext.getId());
        assertThat(preview.totalEvaluated()).isEqualTo(2); // s2 & s3 still in Sem 1
        assertThat(preview.eligibleCount()).isEqualTo(1);
        assertThat(preview.ineligibleCount()).isEqualTo(1);

        // 5. Bulk promotion execution: s2 succeeds, s3 fails (ON_HOLD), duplicate s2 skipped
        BulkPromotionExecuteResponse bulkResp = bulkPromotionService.executeBulkPromotion(
                new BulkPromotionExecuteRequest(
                        f.course.getId(), f.batch.getId(), 1, f.ayNext.getId(),
                        List.of(
                                new BulkPromotionExecuteRequest.Item(s2.enrollment().id(), s2.enrollment().version()),
                                new BulkPromotionExecuteRequest.Item(s2.enrollment().id(), s2.enrollment().version()),
                                new BulkPromotionExecuteRequest.Item(s3.enrollment().id(), s3.enrollment().version())),
                        List.of(f.sem2Elective1.getId()),
                        "Batch bulk promotion"),
                new MockHttpServletRequest());
        assertThat(bulkResp.succeededCount()).isEqualTo(1);
        assertThat(bulkResp.skippedCount()).isEqualTo(1);
        assertThat(bulkResp.failedCount()).isEqualTo(1);

        var moved = lifecycleService.transferSection(s1.enrollment().id(),
                new TransferSectionRequest(f.secB.getId(), null, "Move after promotion", s1UpdatedEnr.getVersion()),
                new MockHttpServletRequest());
        assertThat(allocationService.listEnrollmentSemesters(s1.enrollment().id()))
                .extracting(StudentSemesterEnrollmentResponse::sectionCodeSnapshot).containsExactly("A", "B");
        assertThatThrownBy(() -> lifecycleService.transferSection(moved.id(),
                new TransferSectionRequest(f.secB.getId(), null, "Same section", moved.version()),
                new MockHttpServletRequest())).isInstanceOfSatisfying(AppException.class,
                ex -> assertThat(ex.getErrorCode()).isEqualTo("SECTION_UNCHANGED"));
    }

    @Test
    void lifecycleTransitionsAdmittedActivationSectionTransferAndSecurityWork() throws Exception {
        Fixture f = createFixture("LIF");
        f.batch.setIntakeCapacity(2);
        batchRepository.saveAndFlush(f.batch);
        authenticate(f.owner);

        // 1. Register as ADMITTED (REGISTER) -> reserves capacity, no semester allocation yet
        StudentRegistrationResponse adm = admitStudent(f, RegistrationMode.REGISTER, "Admitted Student", "HT-LIF-001", f.secA.getId());
        assertThat(adm.enrollment().lifecycleStatus()).isEqualTo(StudentLifecycleStatus.ADMITTED);
        assertThat(allocationService.listEnrollmentSemesters(adm.enrollment().id())).isEmpty();

        // 2. Activate ADMITTED -> ACTIVE allocates initial Semester 1 subjects
        StudentEnrollmentSummaryResponse activated = lifecycleService.transitionLifecycle(
                adm.enrollment().id(),
                new TransitionLifecycleRequest(StudentLifecycleStatus.ACTIVE, "Orientation complete", LocalDate.now(), null, adm.enrollment().version()),
                new MockHttpServletRequest());
        assertThat(activated.lifecycleStatus()).isEqualTo(StudentLifecycleStatus.ACTIVE);
        assertThat(allocationService.listEnrollmentSemesters(adm.enrollment().id())).hasSize(1);

        // 3. Cannot mark COMPLETED before final semester (currently Sem 1 of 2)
        assertThatThrownBy(() -> lifecycleService.transitionLifecycle(
                adm.enrollment().id(),
                new TransitionLifecycleRequest(StudentLifecycleStatus.COMPLETED, "Premature", LocalDate.now(), null, activated.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not permitted");

        // 4. Section transfer Sec A (roll 1) -> Sec B (roll 1) updates enrollment & active semester snapshot
        StudentEnrollmentSummaryResponse transferred = lifecycleService.transferSection(
                adm.enrollment().id(),
                new TransferSectionRequest(f.secB.getId(), null, "Section balancing", activated.version()),
                new MockHttpServletRequest());
        assertThat(transferred.sectionId()).isEqualTo(f.secB.getId());
        assertThat(transferred.sectionRollNumber()).isEqualTo(1);
        assertThat(allocationService.listEnrollmentSemesters(adm.enrollment().id()).getFirst().sectionCodeSnapshot())
                .isEqualTo("B");
        assertThat(lifecycleEventRepository.findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(
                f.college.getId(), adm.student().id()))
                .anySatisfy(ev -> assertThat(ev.getEventType()).isEqualTo("SECTION_TRANSFERRED"));

        // 5. Promote to Sem 2 then mark COMPLETED -> releases batch/section capacity, terminal state blocks further transitions
        PromoteSemesterResponse sem2 = promotionService.promoteIndividual(
                adm.enrollment().id(),
                new PromoteSemesterRequest(f.ayNext.getId(), 1, transferred.version(), List.of(f.sem2Elective1.getId()), "Sem 2"),
                new MockHttpServletRequest());
        StudentEnrollmentSummaryResponse completed = lifecycleService.transitionLifecycle(
                adm.enrollment().id(),
                new TransitionLifecycleRequest(StudentLifecycleStatus.COMPLETED, "Completed all semesters", LocalDate.now(), null, sem2.enrollment().version()),
                new MockHttpServletRequest());
        assertThat(completed.lifecycleStatus()).isEqualTo(StudentLifecycleStatus.COMPLETED);
        assertThat(batchRepository.countActiveEnrollmentsByBatchId(f.college.getId(), f.batch.getId())).isZero();

        assertThatThrownBy(() -> lifecycleService.transitionLifecycle(
                adm.enrollment().id(),
                new TransitionLifecycleRequest(StudentLifecycleStatus.ACTIVE, "Reopen", LocalDate.now(), null, completed.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not permitted");

        // 6. SUPER_ADMIN denied (403) & cross-tenant denied (404)
        User sa = createUser("sa-" + System.nanoTime() + "@acadlytic.local", Role.SUPER_ADMIN, null);
        Cookie saCookie = login(sa.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/lifecycle/records").cookie(saCookie))
                .andExpect(status().isForbidden());

        Fixture other = createFixture("LIFOTH");
        Cookie otherCookie = login(other.owner.getEmail(), "StrongPassphrase!2026");
        Cookie otherXsrf = mockMvc.perform(get("/api/v1/auth/csrf").cookie(otherCookie))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        mockMvc.perform(post("/api/v1/college/enrollments/" + adm.enrollment().id() + "/promote")
                        .cookie(otherCookie, otherXsrf)
                        .header("X-XSRF-TOKEN", otherXsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PromoteSemesterRequest(
                                other.ayNext.getId(), 1, 0L, List.of(), null))))
                .andExpect(status().isNotFound());
    }

    private StudentRegistrationResponse admitStudent(
            Fixture f,
            RegistrationMode mode,
            String name,
            String ht,
            Long sectionId) {
        return admissionService.submitRegistration(new StudentRegistrationRequest(
                mode, null, null, null, null,
                name, LocalDate.of(2005, 5, 10), StudentGender.FEMALE,
                name.toLowerCase().replace(" ", ".") + "@acad.local",
                "+91 9876543210", "Guardian", "+91 9876543211",
                "Hyderabad", null,
                f.course.getId(), f.batch.getId(), sectionId,
                ht, null, LocalDate.of(2026, 7, 1), 1, List.of()), new MockHttpServletRequest());
    }

    private Fixture createFixture(String tag) {
        String suffix = tag + System.nanoTime();
        College college = new College();
        college.setName("College " + suffix);
        college.setCode("C" + Math.abs(suffix.hashCode() % 100000));
        college.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        college.setStatus(CollegeStatus.ACTIVE);
        college = collegeRepository.saveAndFlush(college);

        User owner = createUser("owner-" + suffix + "@acadlytic.local", Role.COLLEGE_OWNER, college.getId());

        Course course = new Course();
        course.setCollegeId(college.getId());
        course.setCode(tag);
        course.setName("Course " + tag);
        course.setDegreeType(CourseDegreeType.UG);
        course.setDurationSemesters(2);
        course.setStatus(AcademicRecordStatus.ACTIVE);
        course = courseRepository.saveAndFlush(course);

        Curriculum curr = new Curriculum();
        curr.setCollegeId(college.getId());
        curr.setCourseId(course.getId());
        curr.setVersionNumber(1);
        curr.setVersionLabel("v1");
        curr.setSnapshotCourseCode(course.getCode());
        curr.setSnapshotCourseName(course.getName());
        curr.setSnapshotDegreeType(course.getDegreeType());
        curr.setDurationSemesters(2);
        curr.setStatus(CurriculumStatus.PUBLISHED);
        curr.setPublishedAt(Instant.now());
        curr = curriculumRepository.saveAndFlush(curr);

        Semester sem1 = createSemester(college.getId(), curr.getId(), 1, "Semester 1");
        Semester sem2 = createSemester(college.getId(), curr.getId(), 2, "Semester 2");

        Subject sub1 = createSubject(college.getId(), "S101", "Sem 1 Core");
        Subject sub2 = createSubject(college.getId(), "S201", "Sem 2 Core");
        createCurriculumSubject(college.getId(), curr.getId(), sem1.getId(), sub1.getId(), null,
                "S101", "Sem 1 Core", CurriculumRequirementType.CORE, new BigDecimal("4.00"), 1);
        createCurriculumSubject(college.getId(), curr.getId(), sem2.getId(), sub2.getId(), null,
                "S201", "Sem 2 Core", CurriculumRequirementType.CORE, new BigDecimal("4.00"), 1);

        ElectiveGroup eg2 = new ElectiveGroup();
        eg2.setCollegeId(college.getId());
        eg2.setCurriculumId(curr.getId());
        eg2.setSemesterId(sem2.getId());
        eg2.setCode("EL-S2");
        eg2.setName("Sem 2 Electives");
        eg2.setMinSelectCount(1);
        eg2.setMaxSelectCount(1);
        eg2.setRequiredCredits(new BigDecimal("3.00"));
        eg2 = electiveGroupRepository.saveAndFlush(eg2);

        Subject subEl2 = createSubject(college.getId(), "E201", "Sem 2 Elective");
        CurriculumSubject sem2Elective1 = createCurriculumSubject(college.getId(), curr.getId(), sem2.getId(), subEl2.getId(),
                eg2.getId(), "E201", "Sem 2 Elective", CurriculumRequirementType.ELECTIVE, new BigDecimal("3.00"), 2);

        AcademicYear ay1 = createAy(college.getId(), "2026-2027", 2026, true);
        AcademicYear ay2 = createAy(college.getId(), "2027-2028", 2027, false);

        CourseBatch batch = new CourseBatch();
        batch.setCollegeId(college.getId());
        batch.setCourseId(course.getId());
        batch.setCurriculumId(curr.getId());
        batch.setAcademicYearId(ay1.getId());
        batch.setCode(tag + "-2026");
        batch.setName("Batch " + tag);
        batch.setIntakeCapacity(10);
        batch.setSectionRequired(true);
        batch.setStatus(CourseBatchStatus.ACTIVE);
        batch = batchRepository.saveAndFlush(batch);

        BatchSection secA = createSection(college.getId(), batch.getId(), "A", 5);
        BatchSection secB = createSection(college.getId(), batch.getId(), "B", 5);

        return new Fixture(college, owner, course, ay2, batch, secA, secB, sem2Elective1);
    }

    private Semester createSemester(Long collegeId, Long currId, int num, String name) {
        Semester s = new Semester();
        s.setCollegeId(collegeId);
        s.setCurriculumId(currId);
        s.setSemesterNumber(num);
        s.setName(name);
        return semesterRepository.saveAndFlush(s);
    }

    private Subject createSubject(Long collegeId, String code, String name) {
        Subject s = new Subject();
        s.setCollegeId(collegeId);
        s.setCode(code + "-" + System.nanoTime() % 10000);
        s.setName(name);
        s.setDefaultUnitType(AcademicUnitType.THEORY);
        s.setStatus(AcademicRecordStatus.ACTIVE);
        return subjectRepository.saveAndFlush(s);
    }

    private CurriculumSubject createCurriculumSubject(
            Long collegeId, Long currId, Long semId, Long subId, Long egId,
            String code, String name, CurriculumRequirementType req, BigDecimal credits, int order) {
        CurriculumSubject cs = new CurriculumSubject();
        cs.setCollegeId(collegeId);
        cs.setCurriculumId(currId);
        cs.setSemesterId(semId);
        cs.setSubjectId(subId);
        cs.setElectiveGroupId(egId);
        cs.setAssignmentCode(code);
        cs.setAssignmentName(name);
        cs.setSnapshotSubjectCode(code);
        cs.setSnapshotSubjectName(name);
        cs.setUnitType(AcademicUnitType.THEORY);
        cs.setRequirementType(req);
        cs.setCredits(credits);
        cs.setMaxMarks(new BigDecimal("100.00"));
        cs.setPassingMarks(new BigDecimal("40.00"));
        cs.setDisplayOrder(order);
        return curriculumSubjectRepository.saveAndFlush(cs);
    }

    private AcademicYear createAy(Long collegeId, String code, int year, boolean current) {
        AcademicYear ay = new AcademicYear();
        ay.setCollegeId(collegeId);
        ay.setCode(code);
        ay.setName("Academic Year " + code);
        ay.setStartDate(LocalDate.of(year, 6, 1));
        ay.setEndDate(LocalDate.of(year + 1, 5, 31));
        ay.setCurrent(current);
        ay.setStatus(AcademicYearStatus.ACTIVE);
        return academicYearRepository.saveAndFlush(ay);
    }

    private BatchSection createSection(Long collegeId, Long batchId, String code, int cap) {
        BatchSection s = new BatchSection();
        s.setCollegeId(collegeId);
        s.setBatchId(batchId);
        s.setCode(code);
        s.setName("Section " + code);
        s.setCapacity(cap);
        s.setStatus(BatchSectionStatus.ACTIVE);
        return sectionRepository.saveAndFlush(s);
    }

    private User createUser(String email, Role role, Long collegeId) {
        User u = new User();
        u.setEmail(email);
        u.setFirstName("Test");
        u.setLastName(role.name());
        u.setPasswordHash(passwordEncoder.encode("StrongPassphrase!2026"));
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerifiedAt(Instant.now());
        u.setCollegeId(collegeId);
        return userRepository.saveAndFlush(u);
    }

    private void authenticate(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private Cookie login(String email, String password) throws Exception {
        SecurityContextHolder.clearContext();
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

    private record Fixture(
            College college,
            User owner,
            Course course,
            AcademicYear ayNext,
            CourseBatch batch,
            BatchSection secA,
            BatchSection secB,
            CurriculumSubject sem2Elective1
    ) {}
}
