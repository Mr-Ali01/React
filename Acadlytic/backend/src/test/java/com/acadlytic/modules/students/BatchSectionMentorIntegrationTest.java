package com.acadlytic.modules.students;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CloneCurriculumRequest;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.students.dto.AcademicYearResponse;
import com.acadlytic.modules.students.dto.AllocateSectionMentorRequest;
import com.acadlytic.modules.students.dto.BatchSectionResponse;
import com.acadlytic.modules.students.dto.CourseBatchResponse;
import com.acadlytic.modules.students.dto.CourseBatchVersionRequest;
import com.acadlytic.modules.students.dto.CreateAcademicYearRequest;
import com.acadlytic.modules.students.dto.CreateBatchSectionRequest;
import com.acadlytic.modules.students.dto.CreateCourseBatchRequest;
import com.acadlytic.modules.students.dto.CreateMentorRequest;
import com.acadlytic.modules.students.dto.MentorResponse;
import com.acadlytic.modules.students.dto.SectionMentorAllocationResponse;
import com.acadlytic.modules.students.dto.UpdateBatchSectionRequest;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.MentorAllocationStatus;
import com.acadlytic.modules.students.service.AcademicYearService;
import com.acadlytic.modules.students.service.BatchSectionService;
import com.acadlytic.modules.students.service.CourseBatchService;
import com.acadlytic.modules.students.service.MentorService;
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

class BatchSectionMentorIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private AcademicSubjectService subjectService;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private AcademicSemesterService semesterService;
    @Autowired private AcademicCurriculumConfigService configService;
    @Autowired private AcademicYearService academicYearService;
    @Autowired private CourseBatchService batchService;
    @Autowired private BatchSectionService sectionService;
    @Autowired private MentorService mentorService;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void batchCurriculumPinningReopenProtectionSectionCapacityAndMentorRanges() {
        College college = seedApprovedCollege("M62-A");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "m62-owner@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        AcademicYearResponse ay = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), true),
                req);

        Course course = seedCourse(college.getId(), "BCA", "Bachelor of Computer Applications", CourseDegreeType.UG, 1);
        CurriculumDetailResponse draftCurr = curriculumService.createCurriculum(
                course.getId(), new CreateCurriculumRequest("v1.0"), req);

        // Draft curriculum cannot be pinned to a batch
        assertThatThrownBy(() -> batchService.createBatch(
                new CreateCourseBatchRequest(course.getId(), draftCurr.id(), ay.id(), "BCA-2026", "BCA 2026-29", 120, false), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("CURRICULUM_NOT_PUBLISHED");

        // Publish curriculum v1.0
        var sem = semesterService.createSemester(draftCurr.id(), new CreateSemesterRequest(1, "Semester 1", draftCurr.version()), req);
        var subj = subjectService.createSubject(
                new CreateSubjectRequest("BCA101", "Programming Fundamentals", AcademicUnitType.THEORY), req);
        configService.assignSubject(sem.data().id(), new CreateCurriculumSubjectRequest(
                subj.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null, new BigDecimal("4.00"),
                new BigDecimal("100.00"), new BigDecimal("40.00"), 1, sem.curriculumVersion()), req);
        var publishedCurr = curriculumService.publishCurriculum(
                draftCurr.id(), new CurriculumVersionRequest(curriculumService.getCurriculumDetail(draftCurr.id()).version()), req);

        // Create batch pinned to published v1.0
        CourseBatchResponse batch = batchService.createBatch(
                new CreateCourseBatchRequest(course.getId(), publishedCurr.id(), ay.id(), "BCA-2026", "BCA 2026-29", 120, false), req);
        assertThat(batch.curriculumId()).isEqualTo(publishedCurr.id());

        // Clone & publish v2.0 -> existing batch remains pinned to v1.0
        var currV2 = curriculumService.cloneCurriculum(publishedCurr.id(), new CloneCurriculumRequest("v2.0", publishedCurr.version()), req);
        curriculumService.publishCurriculum(currV2.id(), new CurriculumVersionRequest(currV2.version()), req);
        assertThat(batchService.getBatch(batch.id()).curriculumId()).isEqualTo(publishedCurr.id());

        // Operational usage check blocks reopening v1.0
        var latestV1 = curriculumService.getCurriculumDetail(publishedCurr.id());
        assertThatThrownBy(() -> curriculumService.reopenToDraft(publishedCurr.id(), new CurriculumVersionRequest(latestV1.version()), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("CURRICULUM_IN_OPERATIONAL_USE");

        // Section capacity cannot exceed batch intake (120)
        BatchSectionResponse secA = sectionService.createSection(batch.id(), new CreateBatchSectionRequest("A", "Section A", 70), req);
        assertThatThrownBy(() -> sectionService.createSection(batch.id(), new CreateBatchSectionRequest("B", "Section B", 60), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("SECTION_CAPACITY_EXCEEDS_BATCH_INTAKE");
        BatchSectionResponse secB = sectionService.createSection(batch.id(), new CreateBatchSectionRequest("B", "Section B", 50), req);

        // Mentor directory & non-overlapping roll ranges
        MentorResponse m1 = mentorService.createMentor(new CreateMentorRequest("STF-01", "Mentor A", "ma@acad.test", null, "CS"), req);
        MentorResponse m2 = mentorService.createMentor(new CreateMentorRequest("STF-02", "Mentor B", "mb@acad.test", null, "CS"), req);

        SectionMentorAllocationResponse alloc1 = mentorService.allocateMentorToSection(
                secA.id(), new AllocateSectionMentorRequest(m1.id(), 1, 35), req);
        SectionMentorAllocationResponse alloc2 = mentorService.allocateMentorToSection(
                secA.id(), new AllocateSectionMentorRequest(m2.id(), 36, 70), req);

        // Overlap rejected
        assertThatThrownBy(() -> mentorService.allocateMentorToSection(
                secA.id(), new AllocateSectionMentorRequest(m1.id(), 30, 40), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("MENTOR_ROLL_RANGE_OVERLAP");

        // Exceeding section capacity rejected
        assertThatThrownBy(() -> mentorService.allocateMentorToSection(
                secB.id(), new AllocateSectionMentorRequest(m1.id(), 1, 55), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("ROLL_RANGE_EXCEEDS_CAPACITY");

        // Shrinking Section A capacity below max active mentor roll end (70) rejected
        assertThatThrownBy(() -> sectionService.updateSection(
                secA.id(), new UpdateBatchSectionRequest("A", "Section A", 60, BatchSectionStatus.ACTIVE, secA.version()), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("SECTION_CAPACITY_CONFLICT");

        // Section A with mentor history cannot be deleted; unused Section B can be deleted
        assertThatThrownBy(() -> sectionService.deleteSection(secA.id(), req))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("SECTION_IN_OPERATIONAL_USE");
        sectionService.deleteSection(secB.id(), req);

        // Closing allocation preserves history and frees range 36-70
        SectionMentorAllocationResponse closedAlloc2 = mentorService.closeSectionMentorAllocation(
                secA.id(), alloc2.id(), new CourseBatchVersionRequest(alloc2.version()), req);
        assertThat(closedAlloc2.status()).isEqualTo(MentorAllocationStatus.INACTIVE);
        assertThat(closedAlloc2.effectiveTo()).isNotNull();

        mentorService.allocateMentorToSection(secA.id(), new AllocateSectionMentorRequest(m1.id(), 36, 70), req);
        List<SectionMentorAllocationResponse> history = mentorService.listSectionAllocations(secA.id());
        assertThat(history).hasSize(3);
        assertThat(history.stream().filter(a -> a.status() == MentorAllocationStatus.INACTIVE)).hasSize(1);
    }

    @Test
    void concurrentReopenToDraftVsCreateBatchSerializesCleanly() throws Exception {
        College college = seedApprovedCollege("M62-RACE");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "m62-race@acad.test");
        authenticate(owner);
        MockHttpServletRequest req = new MockHttpServletRequest();

        AcademicYearResponse ay = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-R26", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), true), req);
        Course course = seedCourse(college.getId(), "MCA", "Master of Computer Applications", CourseDegreeType.PG, 1);
        CurriculumDetailResponse curr = curriculumService.createCurriculum(
                course.getId(), new CreateCurriculumRequest("v1.0"), req);
        var sem = semesterService.createSemester(curr.id(), new CreateSemesterRequest(1, "Semester 1", curr.version()), req);
        var subj = subjectService.createSubject(
                new CreateSubjectRequest("MCA101", "Algorithms", AcademicUnitType.THEORY), req);
        configService.assignSubject(sem.data().id(), new CreateCurriculumSubjectRequest(
                subj.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null, new BigDecimal("4.00"),
                new BigDecimal("100.00"), new BigDecimal("40.00"), 1, sem.curriculumVersion()), req);
        var published = curriculumService.publishCurriculum(
                curr.id(), new CurriculumVersionRequest(curriculumService.getCurriculumDetail(curr.id()).version()), req);
        long pubVersion = published.version();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        boolean batchCreated = false;
        boolean reopened = false;
        try {
            Callable<Boolean> createTask = () -> {
                authenticate(owner);
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    batchService.createBatch(
                            new CreateCourseBatchRequest(course.getId(), published.id(), ay.id(), "MCA-2026", "MCA 2026", 60, false),
                            new MockHttpServletRequest());
                    return true;
                } catch (AppException ex) {
                    return false;
                }
            };
            Callable<Boolean> reopenTask = () -> {
                authenticate(owner);
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    curriculumService.reopenToDraft(
                            published.id(), new CurriculumVersionRequest(pubVersion), new MockHttpServletRequest());
                    return true;
                } catch (AppException ex) {
                    return false;
                }
            };

            Future<Boolean> fCreate = pool.submit(createTask);
            Future<Boolean> fReopen = pool.submit(reopenTask);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            batchCreated = fCreate.get(15, TimeUnit.SECONDS);
            reopened = fReopen.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        // Mutually exclusive: never both a created batch and a reopened DRAFT curriculum
        assertThat(batchCreated && reopened).isFalse();
        assertThat(batchCreated || reopened).isTrue();
        authenticate(owner);
        var finalCurr = curriculumService.getCurriculumDetail(published.id());
        if (batchCreated) {
            assertThat(finalCurr.status()).isEqualTo(CurriculumStatus.PUBLISHED);
        } else {
            assertThat(finalCurr.status()).isEqualTo(CurriculumStatus.DRAFT);
        }
    }

    @Test
    void tenantIsolationAndSuperAdminDenied() throws Exception {
        College collegeA = seedApprovedCollege("M62-TA");
        College collegeB = seedApprovedCollege("M62-TB");
        User ownerA = seedUser(collegeA.getId(), Role.COLLEGE_OWNER, "m62-ta@acad.test");
        User ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "m62-tb@acad.test");
        User superAdmin = seedUser(null, Role.SUPER_ADMIN, "m62-sa@acad.test");

        authenticate(ownerA);
        MockHttpServletRequest req = new MockHttpServletRequest();
        AcademicYearResponse ayA = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 5, 31), true), req);
        Course courseA = seedCourse(collegeA.getId(), "BSC", "B.Sc", CourseDegreeType.UG, 1);
        CurriculumDetailResponse currA = curriculumService.createCurriculum(
                courseA.getId(), new CreateCurriculumRequest("v1.0"), req);
        var semA = semesterService.createSemester(currA.id(), new CreateSemesterRequest(1, "Sem 1", currA.version()), req);
        var subjA = subjectService.createSubject(
                new CreateSubjectRequest("BSC101", "Physics", AcademicUnitType.THEORY), req);
        configService.assignSubject(semA.data().id(), new CreateCurriculumSubjectRequest(
                subjA.id(), null, AcademicUnitType.THEORY, CurriculumRequirementType.CORE, null, new BigDecimal("4.00"),
                new BigDecimal("100.00"), new BigDecimal("40.00"), 1, semA.curriculumVersion()), req);
        var pubA = curriculumService.publishCurriculum(
                currA.id(), new CurriculumVersionRequest(curriculumService.getCurriculumDetail(currA.id()).version()), req);
        CourseBatchResponse batchA = batchService.createBatch(
                new CreateCourseBatchRequest(courseA.getId(), pubA.id(), ayA.id(), "BSC-2026", "B.Sc 2026", 60, false), req);

        authenticate(ownerB);
        assertThatThrownBy(() -> batchService.getBatch(batchA.id()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("BATCH_NOT_FOUND");

        SecurityContextHolder.clearContext();
        Cookie saCookie = loginAs(superAdmin.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/batches").cookie(saCookie)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/college/sections").cookie(saCookie)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/college/mentors").cookie(saCookie)).andExpect(status().isForbidden());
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

    private Course seedCourse(Long collegeId, String code, String name, CourseDegreeType degreeType, int durationSemesters) {
        Course c = new Course();
        c.setCollegeId(collegeId);
        c.setCode(code);
        c.setName(name);
        c.setDegreeType(degreeType);
        c.setDurationSemesters(durationSemesters);
        c.setStatus(AcademicRecordStatus.ACTIVE);
        return courseRepository.saveAndFlush(c);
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
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
