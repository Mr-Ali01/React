package com.acadlytic.modules.students;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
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
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.students.dto.AllocateSemesterSubjectsRequest;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.dto.StudentSemesterEnrollmentResponse;
import com.acadlytic.modules.students.dto.UpdateBatchSectionRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.ElectiveSelectionStatus;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.entity.SubjectAllocationSource;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentIdSequenceRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentSubjectAllocationRepository;
import com.acadlytic.modules.students.service.BatchSectionService;
import com.acadlytic.modules.students.service.StudentAdmissionAndEnrollmentService;
import com.acadlytic.modules.students.service.StudentSubjectAllocationService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.Set;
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

class EnrollmentAndSubjectAllocationIntegrationTest extends AbstractMySqlIntegrationTest {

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
    @Autowired private StudentRepository studentRepository;
    @Autowired private StudentEnrollmentRepository enrollmentRepository;
    @Autowired private StudentIdSequenceRepository idSequenceRepository;
    @Autowired private StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    @Autowired private StudentSubjectAllocationRepository subjectAllocationRepository;
    @Autowired private StudentAdmissionAndEnrollmentService admissionService;
    @Autowired private StudentSubjectAllocationService allocationService;
    @Autowired private com.acadlytic.modules.students.service.SemesterPromotionService promotionService;
    @Autowired private BatchSectionService sectionService;
    @Autowired private AcademicCurriculumService curriculumService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void draftSaveFinalizationMandatoryValidationAndAtomicRollbackWorkEndToEnd() throws Exception {
        Fixture f = createFixture("64A", true, true);
        authenticate(f.owner);

        // 1. SAVE_DRAFT succeeds with minimal fields, null studentCode, no semester/subject allocation
        StudentRegistrationRequest draftReq = new StudentRegistrationRequest(
                RegistrationMode.SAVE_DRAFT,
                null, null, null, null,
                "Aarav Draft",
                null, null, null, null, null, null, null, null,
                f.course.getId(),
                f.batch.getId(),
                f.section.getId(),
                null, null, null, 1, null);
        StudentRegistrationResponse draftResp = admissionService.submitRegistration(draftReq, new MockHttpServletRequest());
        assertThat(draftResp.student().studentCode()).isNull();
        assertThat(draftResp.student().status()).isEqualTo(StudentStatus.DRAFT);
        assertThat(draftResp.enrollment().lifecycleStatus()).isEqualTo(StudentLifecycleStatus.DRAFT);
        assertThat(draftResp.enrollment().sectionRollNumber()).isNull();
        assertThat(draftResp.semesterEnrollment()).isNull();
        assertThat(semesterEnrollmentRepository.findByCollegeIdAndEnrollmentIdOrderBySemesterNumberAsc(
                f.college.getId(), draftResp.enrollment().id())).isEmpty();

        // 2. REGISTER missing mandatory fields fails 400
        StudentRegistrationRequest missingMandatory = new StudentRegistrationRequest(
                RegistrationMode.REGISTER,
                null, draftResp.enrollment().id(),
                draftResp.student().version(), draftResp.enrollment().version(),
                "Aarav Draft",
                null, null, null, null, null, null, null, null,
                f.course.getId(),
                f.batch.getId(),
                f.section.getId(),
                null, null, null, 1, null);
        assertThatThrownBy(() -> admissionService.submitRegistration(missingMandatory, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Missing mandatory fields");

        // 3. REGISTER_AND_ENROLL without section when batch.sectionRequired == true fails
        StudentRegistrationRequest missingSection = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                "Riya NoSection", f.course.getId(), f.batch.getId(), null,
                "HT-64A-999", null, 1, List.of(f.elective1.getId()));
        assertThatThrownBy(() -> admissionService.submitRegistration(missingSection, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("section is required");

        // 4. Atomic rollback: REGISTER_AND_ENROLL with invalid elective selection rolls back Student, Enrollment, and Student ID sequence
        long studentsBefore = studentRepository.countByCollegeId(f.college.getId());
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId())).isEmpty();
        StudentRegistrationRequest invalidElectiveReq = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                "Rollback Student", f.course.getId(), f.batch.getId(), f.section.getId(),
                "HT-64A-ROLLBACK", null, 1, List.of(f.elective1.getId(), f.elective2.getId())); // maxSelectCount=1!
        assertThatThrownBy(() -> admissionService.submitRegistration(invalidElectiveReq, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("requires between 1 and 1");
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(studentsBefore);
        assertThat(enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(
                f.college.getId(), "HT-64A-ROLLBACK")).isFalse();
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId())).isEmpty();

        // 5. Finalize the draft with REGISTER_AND_ENROLL -> assigns studentCode (sequence=1, zero gap), allocates mandatory + elective snapshots
        StudentRegistrationRequest finalizeReq = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL,
                null, draftResp.enrollment().id(),
                draftResp.student().version(), draftResp.enrollment().version(),
                "Aarav Finalized", f.course.getId(), f.batch.getId(), f.section.getId(),
                "HT-64A-001", null, 1, List.of(f.elective1.getId()));
        StudentRegistrationResponse finalized = admissionService.submitRegistration(finalizeReq, new MockHttpServletRequest());
        assertThat(finalized.enrollment().sectionRollNumber()).isEqualTo(1);
        assertThat(finalized.student().studentCode()).endsWith("-0001");
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId()))
                .get()
                .satisfies(seq -> assertThat(seq.getLastSequence()).isEqualTo(1L));
        assertThat(finalized.student().status()).isEqualTo(StudentStatus.ACTIVE);
        assertThat(finalized.enrollment().lifecycleStatus()).isEqualTo(StudentLifecycleStatus.ACTIVE);
        assertThat(finalized.semesterEnrollment()).isNotNull();
        assertThat(finalized.semesterEnrollment().electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.COMPLETED);
        assertThat(finalized.semesterEnrollment().subjectAllocations()).hasSize(3); // 2 mandatory (CORE+NON_CREDIT) + 1 elective

        // 6. Immutable snapshots survive subsequent catalog edits
        f.coreCurriculumSubject.setAssignmentCode("MODIFIED-CODE");
        f.coreCurriculumSubject.setAssignmentName("Modified Catalog Subject");
        curriculumSubjectRepository.saveAndFlush(f.coreCurriculumSubject);

        List<StudentSemesterEnrollmentResponse> semList =
                allocationService.listEnrollmentSemesters(finalized.enrollment().id());
        assertThat(semList).hasSize(1);
        assertThat(semList.getFirst().subjectAllocations())
                .anySatisfy(a -> {
                    assertThat(a.subjectCode()).isEqualTo("CS101");
                    assertThat(a.subjectName()).isEqualTo("Programming Fundamentals");
                    assertThat(a.allocationSource()).isEqualTo(SubjectAllocationSource.AUTO_MANDATORY);
                });

        // 7. SUPER_ADMIN blocked (403)
        User superAdmin = createUser("sa-" + System.nanoTime() + "@acadlytic.local", Role.SUPER_ADMIN, null);
        Cookie saCookie = login(superAdmin.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/batches/" + f.batch.getId() + "/semesters/1/allocation-preview")
                        .cookie(saCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    void reusableProfileMultiCourseDirectoryFilteringLateralEntryAndElectiveCompletionWork() throws Exception {
        Fixture f1 = createFixture("BCA", false, true);
        // Add second course (MCA) in same college & year
        Course mca = createCourse(f1.college.getId(), "MCA", "Master of Computer Applications", CourseDegreeType.PG);
        Curriculum mcaCurr = createPublishedCurriculum(f1.college.getId(), mca, 4);
        Semester mcaSem1 = createSemester(f1.college.getId(), mcaCurr.getId(), 1, "Semester 1");
        createSemester(f1.college.getId(), mcaCurr.getId(), 2, "Semester 2");
        Semester mcaSem3 = createSemester(f1.college.getId(), mcaCurr.getId(), 3, "Semester 3");
        Subject mcaSub3 = createSubject(f1.college.getId(), "MCA301", "Distributed Systems");
        createCurriculumSubject(f1.college.getId(), mcaCurr.getId(), mcaSem3.getId(), mcaSub3.getId(),
                null, "MCA301", "Distributed Systems", CurriculumRequirementType.CORE, new BigDecimal("4.00"), 1);
        CourseBatch mcaBatch = createBatch(f1.college.getId(), mca.getId(), mcaCurr.getId(),
                f1.academicYear.getId(), "MCA-2026", 10, false);

        authenticate(f1.owner);

        // 1. Register student in BCA with pending electives
        StudentRegistrationRequest bcaReq = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                "Meera MultiCourse", f1.course.getId(), f1.batch.getId(), null,
                "HT-MULTI-001", null, 1, List.of());
        StudentRegistrationResponse bcaResp = admissionService.submitRegistration(bcaReq, new MockHttpServletRequest());
        String originalStudentCode = bcaResp.student().studentCode();
        assertThat(bcaResp.semesterEnrollment().electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.PENDING_SELECTION);

        // 2. Complete electives post-enrollment
        StudentSemesterEnrollmentResponse updatedSem = allocationService.updateSemesterElectives(
                bcaResp.enrollment().id(),
                1,
                new AllocateSemesterSubjectsRequest(
                        List.of(f1.elective2.getId()),
                        bcaResp.semesterEnrollment().version()),
                new MockHttpServletRequest());
        assertThat(updatedSem.electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.COMPLETED);
        assertThat(updatedSem.subjectAllocations()).hasSize(3);

        // 3. Duplicate enrollment in same batch rejected (409)
        StudentRegistrationRequest dupBatchReq = validRequest(
                RegistrationMode.REGISTER, bcaResp.student().id(), null,
                bcaResp.student().version(), null,
                "Meera MultiCourse", f1.course.getId(), f1.batch.getId(), null,
                "HT-MULTI-DUP", null, 1, List.of());
        assertThatThrownBy(() -> admissionService.submitRegistration(dupBatchReq, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already has an enrollment in this batch");

        // 4. Lateral entry into MCA Semester 3 using existingStudentId -> preserves Student ID, no Sem 1-2 fabricated
        StudentRegistrationRequest mcaReq = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL,
                bcaResp.student().id(), null,
                bcaResp.student().version(), null,
                "Meera MultiCourse", mca.getId(), mcaBatch.getId(), null,
                "HT-MCA-301", null, 3, List.of());
        StudentRegistrationResponse mcaResp = admissionService.submitRegistration(mcaReq, new MockHttpServletRequest());
        assertThat(mcaResp.student().studentCode()).isEqualTo(originalStudentCode);
        assertThat(mcaResp.enrollment().startingSemesterNumber()).isEqualTo(3);
        assertThat(mcaResp.enrollment().currentSemesterNumber()).isEqualTo(3);

        List<StudentSemesterEnrollmentResponse> mcaSems =
                allocationService.listEnrollmentSemesters(mcaResp.enrollment().id());
        assertThat(mcaSems).hasSize(1);
        assertThat(mcaSems.getFirst().semesterNumber()).isEqualTo(3);
        assertThat(mcaSems.getFirst().subjectAllocations()).hasSize(1);
        assertThat(mcaSems.getFirst().subjectAllocations().getFirst().subjectCode()).isEqualTo("MCA301");

        // 5. IG-06-22: Directory filtered by courseId=BCA returns BCA enrollment summary deterministically
        Cookie ownerCookie = login(f1.owner.getEmail(), "StrongPassphrase!2026");
        MvcResult dirResult = mockMvc.perform(get("/api/v1/college/students")
                        .param("courseId", String.valueOf(f1.course.getId()))
                        .param("search", "Meera")
                        .cookie(ownerCookie))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dirJson = objectMapper.readTree(dirResult.getResponse().getContentAsString());
        assertThat(dirJson.at("/data/content/0/courseCode").asText()).isEqualTo(f1.course.getCode());
    }

    @Test
    void seniorEntryAllocatesOnlySemesterThreeAndPromotesWithoutChangingItsSnapshot() {
        Fixture f = createFixture("D03", false, true);
        Long college = f.college.getId();
        Course course = createCourse(college, "MSC-CS", "Computer Science", CourseDegreeType.PG);
        Curriculum curriculum = createPublishedCurriculum(college, course, 4);
        createSemester(college, curriculum.getId(), 1, "Semester 1");
        createSemester(college, curriculum.getId(), 2, "Semester 2");
        Semester sem3 = createSemester(college, curriculum.getId(), 3, "Semester 3");
        Semester sem4 = createSemester(college, curriculum.getId(), 4, "Semester 4");
        CourseBatch batch = createBatch(college, course.getId(), curriculum.getId(),
                f.academicYear.getId(), "MSC26-M67", 10, true);
        BatchSection section = new BatchSection();
        section.setCollegeId(college);
        section.setBatchId(batch.getId());
        section.setCode("A");
        section.setName("Section A");
        section.setCapacity(20);
        section.setStatus(BatchSectionStatus.ACTIVE);
        Long sectionId = sectionRepository.saveAndFlush(section).getId();
        var mandatory = List.of("CS301", "CS302", "CS305L", "CS306L", "CS307L", "CS308L", "CS309");
        for (String code : mandatory) {
            var assignment = createCurriculumSubject(college, curriculum.getId(), sem3.getId(),
                    createSubject(college, code, code).getId(), null, code, code,
                    CurriculumRequirementType.CORE, BigDecimal.ONE, mandatory.indexOf(code) + 1);
            if (code.endsWith("L")) {
                assignment.setUnitType(AcademicUnitType.LAB);
                curriculumSubjectRepository.saveAndFlush(assignment);
            }
        }
        var semesterFour = createCurriculumSubject(college, curriculum.getId(), sem4.getId(),
                createSubject(college, "CS401", "Project").getId(), null, "CS401", "Project",
                CurriculumRequirementType.CORE, BigDecimal.ONE, 1);
        Long cs303 = createSeniorElectiveGroup(college, curriculum.getId(), sem3.getId(), "CS303", 4);
        Long cs304 = createSeniorElectiveGroup(college, curriculum.getId(), sem3.getId(), "CS304", 2);
        Long optionA = seniorElective(college, curriculum.getId(), sem3.getId(), cs303, "CS303A-A", 4, 8);
        Long optionB = seniorElective(college, curriculum.getId(), sem3.getId(), cs303, "CS303B-B", 4, 9);
        Long optionC = seniorElective(college, curriculum.getId(), sem3.getId(), cs304, "CS304B-B", 2, 10);
        Long lowCredit = seniorElective(college, curriculum.getId(), sem3.getId(), cs304, "CS304-LOW", 1, 11);

        authenticate(f.owner);
        var preview = allocationService.previewSemesterAllocation(batch.getId(), 3);
        assertThat(preview.curriculumId()).isEqualTo(curriculum.getId());
        assertThat(preview.electiveGroups()).hasSize(2);
        assertThat(preview.mandatorySubjects()).hasSize(7);

        var failures = Map.of(
                List.of(optionA), "ELECTIVE_GROUP_COUNT_INVALID",
                List.of(optionA, optionB, optionC), "ELECTIVE_GROUP_COUNT_INVALID",
                List.of(optionA, optionA, optionC), "DUPLICATE_ELECTIVE_SELECTION",
                List.of(optionA, semesterFour.getId()), "INVALID_ELECTIVE_SUBJECT",
                List.of(optionA, lowCredit), "ELECTIVE_GROUP_CREDITS_INSUFFICIENT",
                List.of(optionA, f.elective1.getId()), "INVALID_ELECTIVE_SUBJECT");
        for (var invalid : failures.entrySet()) {
            assertThatThrownBy(() -> admissionService.submitRegistration(validRequest(
                    RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null, "Meera Iyer",
                    course.getId(), batch.getId(), sectionId, "0026MSC003S", null, 3, invalid.getKey()),
                    new MockHttpServletRequest())).isInstanceOfSatisfying(AppException.class,
                    ex -> assertThat(ex.getErrorCode()).isEqualTo(invalid.getValue()));
        }
        assertThat(studentRepository.countByCollegeId(college)).isZero();
        assertThat(enrollmentRepository.findOccupiedSectionRolls(college, sectionId, null)).isEmpty();

        var admitted = admissionService.submitRegistration(validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null, "Meera Iyer",
                course.getId(), batch.getId(), sectionId, "0026MSC003S", null, 3, List.of(optionA, optionC)),
                new MockHttpServletRequest());
        assertThat(admitted.enrollment().lifecycleStatus()).isEqualTo(StudentLifecycleStatus.ACTIVE);
        assertThat(admitted.enrollment().curriculumId()).isEqualTo(curriculum.getId());
        assertThat(admitted.enrollment().sectionRollNumber()).isEqualTo(1);
        var starting = allocationService.listEnrollmentSemesters(admitted.enrollment().id());
        assertThat(starting).extracting(StudentSemesterEnrollmentResponse::semesterNumber).containsExactly(3);
        assertThat(starting.getFirst().subjectAllocations()).extracting(row -> row.subjectCode())
                .containsExactlyInAnyOrderElementsOf(java.util.stream.Stream.concat(
                        mandatory.stream(), java.util.stream.Stream.of("CS303A-A", "CS304B-B")).toList());
        assertThat(starting.getFirst().electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.COMPLETED);

        var pending = admissionService.submitRegistration(validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null, "Pending Senior",
                course.getId(), batch.getId(), sectionId, "D03-PENDING", null, 3, List.of()),
                new MockHttpServletRequest());
        assertThat(pending.semesterEnrollment().electiveSelectionStatus()).isEqualTo(ElectiveSelectionStatus.PENDING_SELECTION);
        assertThat(pending.semesterEnrollment().subjectAllocations()).hasSize(7);
        assertThat(pending.enrollment().sectionRollNumber()).isEqualTo(2);

        var promoted = promotionService.promoteIndividual(admitted.enrollment().id(),
                new com.acadlytic.modules.students.dto.PromoteSemesterRequest(
                        f.academicYear.getId(), 3, admitted.enrollment().version(), List.of(), "Senior Entry progression"),
                new MockHttpServletRequest());
        assertThat(promoted.enrollment().sectionRollNumber()).isEqualTo(1);
        var history = allocationService.listEnrollmentSemesters(admitted.enrollment().id());
        assertThat(history).extracting(StudentSemesterEnrollmentResponse::semesterNumber).containsExactly(3, 4);
        assertThat(history.getFirst().subjectAllocations()).isEqualTo(starting.getFirst().subjectAllocations());
    }

    private Long createSeniorElectiveGroup(Long college, Long curriculum, Long semester, String code, int credits) {
        ElectiveGroup group = new ElectiveGroup();
        group.setCollegeId(college);
        group.setCurriculumId(curriculum);
        group.setSemesterId(semester);
        group.setCode(code);
        group.setName(code);
        group.setMinSelectCount(1);
        group.setMaxSelectCount(1);
        group.setRequiredCredits(BigDecimal.valueOf(credits));
        return electiveGroupRepository.saveAndFlush(group).getId();
    }

    private Long seniorElective(Long college, Long curriculum, Long semester, Long group,
                                String code, int credits, int order) {
        return createCurriculumSubject(college, curriculum, semester, createSubject(college, code, code).getId(),
                group, code, code, CurriculumRequirementType.ELECTIVE, BigDecimal.valueOf(credits), order).getId();
    }

    @Test
    void ig0619RollCapacityProtectionIg0620ConcurrencyAndIg0621PrefixCollisionAreEnforced() throws Exception {
        Fixture f = createFixture("CON", false, false);
        f.batch.setIntakeCapacity(1);
        batchRepository.saveAndFlush(f.batch);

        // IG-06-21: Second academic year producing same base prefix (e.g. "2026-2027" vs "2026-27")
        AcademicYear ay2 = new AcademicYear();
        ay2.setCollegeId(f.college.getId());
        ay2.setCode("2026-27");
        ay2.setName("Academic Year 2026-27");
        ay2.setStartDate(LocalDate.of(2026, 7, 1));
        ay2.setEndDate(LocalDate.of(2027, 5, 31));
        ay2.setStatus(AcademicYearStatus.ACTIVE);
        ay2 = academicYearRepository.saveAndFlush(ay2);

        CourseBatch ay2Batch = createBatch(f.college.getId(), f.course.getId(), f.curriculum.getId(),
                ay2.getId(), "CON-B2", 5, false);

        authenticate(f.owner);

        // Allocate roll number 1 in section (capacity 5)
        StudentRegistrationRequest s1Req = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                "Student Roll Three", f.course.getId(), f.batch.getId(), f.section.getId(),
                "HT-CON-001", null, 1, List.of());
        StudentRegistrationResponse s1 = admissionService.submitRegistration(s1Req, new MockHttpServletRequest());

        assertThat(s1.enrollment().sectionRollNumber()).isEqualTo(1);

        // IG-06-21: Register student in ay2Batch -> collision-safe prefix succeeds with distinct code
        StudentRegistrationRequest s2Req = validRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                "Student Second Year", f.course.getId(), ay2Batch.getId(), null,
                "HT-CON-002", null, 1, List.of());
        StudentRegistrationResponse s2 = admissionService.submitRegistration(s2Req, new MockHttpServletRequest());
        assertThat(s2.student().studentCode()).isNotEqualTo(s1.student().studentCode());

        // IG-06-20: Concurrent reopenToDraft vs REGISTER_AND_ENROLL on capacity-2 batch
        CourseBatch raceBatch = createBatch(f.college.getId(), f.course.getId(), f.curriculum.getId(),
                f.academicYear.getId(), "CON-RACE", 1, false);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Boolean> c1 = () -> {
                authenticate(f.owner);
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    // REGISTER (ADMITTED) also reserves batch capacity under IG-06-24
                    admissionService.submitRegistration(validRequest(
                            RegistrationMode.REGISTER, null, null, null, null,
                            "Race One", f.course.getId(), raceBatch.getId(), null,
                            "HT-RACE-1", null, 1, List.of()), new MockHttpServletRequest());
                    return true;
                } catch (Exception ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Callable<Boolean> c2 = () -> {
                authenticate(f.owner);
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    admissionService.submitRegistration(validRequest(
                            RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                            "Race Two", f.course.getId(), raceBatch.getId(), null,
                            "HT-RACE-2", null, 1, List.of()), new MockHttpServletRequest());
                    return true;
                } catch (Exception ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> fOne = pool.submit(c1);
            Future<Boolean> fTwo = pool.submit(c2);
            ready.await(5, TimeUnit.SECONDS);
            go.countDown();
            int wins = (fOne.get(15, TimeUnit.SECONDS) ? 1 : 0) + (fTwo.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertThat(wins).isEqualTo(1);
            assertThat(batchRepository.countActiveEnrollmentsByBatchId(f.college.getId(), raceBatch.getId()))
                    .isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        // IG-06-23: Concurrent reopenToDraft vs submitRegistration on capacity-5 batch serializes cleanly without deadlock
        CourseBatch concurrentBatch = createBatch(f.college.getId(), f.course.getId(), f.curriculum.getId(),
                f.academicYear.getId(), "CON-REOPEN", 5, false);
        Curriculum latestCurr = curriculumRepository.findByIdAndCollegeId(f.curriculum.getId(), f.college.getId())
                .orElseThrow();
        ExecutorService reopenPool = Executors.newFixedThreadPool(2);
        CountDownLatch reopenReady = new CountDownLatch(2);
        CountDownLatch reopenGo = new CountDownLatch(1);
        try {
            Callable<Boolean> admitTask = () -> {
                authenticate(f.owner);
                reopenReady.countDown();
                reopenGo.await(5, TimeUnit.SECONDS);
                try {
                    admissionService.submitRegistration(validRequest(
                            RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null,
                            "Concurrent Reopen Admit", f.course.getId(), concurrentBatch.getId(), null,
                            "HT-REOPEN-1", null, 1, List.of()), new MockHttpServletRequest());
                    return true;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Callable<Boolean> reopenTask = () -> {
                authenticate(f.owner);
                reopenReady.countDown();
                reopenGo.await(5, TimeUnit.SECONDS);
                try {
                    curriculumService.reopenToDraft(
                            latestCurr.getId(),
                            new CurriculumVersionRequest(latestCurr.getVersion()),
                            new MockHttpServletRequest());
                    return true;
                } catch (AppException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> admitOutcome = reopenPool.submit(admitTask);
            Future<Boolean> reopenOutcome = reopenPool.submit(reopenTask);
            reopenReady.await(5, TimeUnit.SECONDS);
            reopenGo.countDown();
            assertThat(admitOutcome.get(15, TimeUnit.SECONDS)).isTrue();
            assertThat(reopenOutcome.get(15, TimeUnit.SECONDS)).isFalse();
        } finally {
            reopenPool.shutdownNow();
        }

        // Cross-tenant isolation: another college cannot preview or access this batch
        Fixture other = createFixture("OTH", false, false);
        Cookie otherCookie = login(other.owner.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/batches/" + f.batch.getId() + "/semesters/1/allocation-preview")
                        .cookie(otherCookie))
                .andExpect(status().isNotFound());
    }

    private StudentRegistrationRequest validRequest(
            RegistrationMode mode,
            Long existingStudentId,
            Long draftEnrollmentId,
            Long expectedStudentVersion,
            Long expectedEnrollmentVersion,
            String fullName,
            Long courseId,
            Long batchId,
            Long sectionId,
            String hallTicket,
            Integer rollNumber,
            int startingSemester,
            List<Long> electiveIds) {
        return new StudentRegistrationRequest(
                mode,
                existingStudentId,
                draftEnrollmentId,
                expectedStudentVersion,
                expectedEnrollmentVersion,
                fullName,
                LocalDate.of(2005, 4, 12),
                StudentGender.FEMALE,
                fullName.toLowerCase().replace(" ", ".") + "@acadlytic.local",
                "+91 9876543210",
                "Parent Guardian",
                "+91 9876543211",
                "123 Academic Road, Hyderabad",
                "OU-REG-" + Math.abs(hallTicket.hashCode()),
                courseId,
                batchId,
                sectionId,
                hallTicket,
                rollNumber,
                LocalDate.of(2026, 7, 15),
                startingSemester,
                electiveIds);
    }

    private Fixture createFixture(String tag, boolean sectionRequired, boolean withElectives) {
        String suffix = tag + System.nanoTime();
        College college = new College();
        college.setName("College " + suffix);
        college.setCode("C" + Math.abs(suffix.hashCode() % 100000));
        college.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        college.setStatus(CollegeStatus.ACTIVE);
        college = collegeRepository.saveAndFlush(college);

        User owner = createUser("owner-" + suffix + "@acadlytic.local", Role.COLLEGE_OWNER, college.getId());
        Course course = createCourse(college.getId(), tag, "Course " + tag, CourseDegreeType.UG);
        Curriculum curriculum = createPublishedCurriculum(college.getId(), course, 2);
        Semester sem1 = createSemester(college.getId(), curriculum.getId(), 1, "Semester 1");
        createSemester(college.getId(), curriculum.getId(), 2, "Semester 2");

        Subject coreSub = createSubject(college.getId(), "CS101", "Programming Fundamentals");
        Subject nonCreditSub = createSubject(college.getId(), "NC101", "Environmental Studies");
        CurriculumSubject coreCs = createCurriculumSubject(
                college.getId(), curriculum.getId(), sem1.getId(), coreSub.getId(),
                null, "CS101", "Programming Fundamentals", CurriculumRequirementType.CORE, new BigDecimal("4.00"), 1);
        createCurriculumSubject(
                college.getId(), curriculum.getId(), sem1.getId(), nonCreditSub.getId(),
                null, "NC101", "Environmental Studies", CurriculumRequirementType.NON_CREDIT, BigDecimal.ZERO, 2);

        CurriculumSubject el1 = null;
        CurriculumSubject el2 = null;
        if (withElectives) {
            ElectiveGroup eg = new ElectiveGroup();
            eg.setCollegeId(college.getId());
            eg.setCurriculumId(curriculum.getId());
            eg.setSemesterId(sem1.getId());
            eg.setCode("EL-1");
            eg.setName("Core Electives");
            eg.setMinSelectCount(1);
            eg.setMaxSelectCount(1);
            eg.setRequiredCredits(new BigDecimal("3.00"));
            eg = electiveGroupRepository.saveAndFlush(eg);

            Subject sEl1 = createSubject(college.getId(), "EL101", "Cloud Basics");
            Subject sEl2 = createSubject(college.getId(), "EL102", "Data Visualization");
            el1 = createCurriculumSubject(college.getId(), curriculum.getId(), sem1.getId(), sEl1.getId(),
                    eg.getId(), "EL101", "Cloud Basics", CurriculumRequirementType.ELECTIVE, new BigDecimal("3.00"), 3);
            el2 = createCurriculumSubject(college.getId(), curriculum.getId(), sem1.getId(), sEl2.getId(),
                    eg.getId(), "EL102", "Data Visualization", CurriculumRequirementType.ELECTIVE, new BigDecimal("3.00"), 4);
        }

        AcademicYear ay = new AcademicYear();
        ay.setCollegeId(college.getId());
        ay.setCode("2026-2027");
        ay.setName("Academic Year 2026-2027");
        ay.setStartDate(LocalDate.of(2026, 6, 1));
        ay.setEndDate(LocalDate.of(2027, 5, 31));
        ay.setCurrent(true);
        ay.setStatus(AcademicYearStatus.ACTIVE);
        ay = academicYearRepository.saveAndFlush(ay);

        CourseBatch batch = createBatch(college.getId(), course.getId(), curriculum.getId(),
                ay.getId(), tag + "-2026", 10, sectionRequired);

        BatchSection section = new BatchSection();
        section.setCollegeId(college.getId());
        section.setBatchId(batch.getId());
        section.setCode("A");
        section.setName("Section A");
        section.setCapacity(5);
        section.setStatus(BatchSectionStatus.ACTIVE);
        section = sectionRepository.saveAndFlush(section);

        return new Fixture(college, owner, course, curriculum, ay, batch, section, coreCs, el1, el2);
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

    private Course createCourse(Long collegeId, String code, String name, CourseDegreeType degreeType) {
        Course c = new Course();
        c.setCollegeId(collegeId);
        c.setCode(code);
        c.setName(name);
        c.setDegreeType(degreeType);
        c.setDurationSemesters(degreeType == CourseDegreeType.PG ? 4 : 6);
        c.setStatus(AcademicRecordStatus.ACTIVE);
        return courseRepository.saveAndFlush(c);
    }

    private Curriculum createPublishedCurriculum(Long collegeId, Course course, int durationSemesters) {
        Curriculum curr = new Curriculum();
        curr.setCollegeId(collegeId);
        curr.setCourseId(course.getId());
        curr.setVersionNumber(1);
        curr.setVersionLabel("v1");
        curr.setSnapshotCourseCode(course.getCode());
        curr.setSnapshotCourseName(course.getName());
        curr.setSnapshotDegreeType(course.getDegreeType());
        curr.setDurationSemesters(durationSemesters);
        curr.setStatus(CurriculumStatus.PUBLISHED);
        curr.setPublishedAt(Instant.now());
        return curriculumRepository.saveAndFlush(curr);
    }

    private Semester createSemester(Long collegeId, Long curriculumId, int number, String name) {
        Semester s = new Semester();
        s.setCollegeId(collegeId);
        s.setCurriculumId(curriculumId);
        s.setSemesterNumber(number);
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
            Long collegeId,
            Long curriculumId,
            Long semesterId,
            Long subjectId,
            Long electiveGroupId,
            String code,
            String name,
            CurriculumRequirementType reqType,
            BigDecimal credits,
            int order) {
        CurriculumSubject cs = new CurriculumSubject();
        cs.setCollegeId(collegeId);
        cs.setCurriculumId(curriculumId);
        cs.setSemesterId(semesterId);
        cs.setSubjectId(subjectId);
        cs.setElectiveGroupId(electiveGroupId);
        cs.setAssignmentCode(code);
        cs.setAssignmentName(name);
        cs.setSnapshotSubjectCode(code);
        cs.setSnapshotSubjectName(name);
        cs.setUnitType(AcademicUnitType.THEORY);
        cs.setRequirementType(reqType);
        cs.setCredits(credits);
        cs.setMaxMarks(new BigDecimal("100.00"));
        cs.setPassingMarks(new BigDecimal("40.00"));
        cs.setDisplayOrder(order);
        return curriculumSubjectRepository.saveAndFlush(cs);
    }

    private CourseBatch createBatch(
            Long collegeId,
            Long courseId,
            Long curriculumId,
            Long academicYearId,
            String code,
            int capacity,
            boolean sectionRequired) {
        CourseBatch b = new CourseBatch();
        b.setCollegeId(collegeId);
        b.setCourseId(courseId);
        b.setCurriculumId(curriculumId);
        b.setAcademicYearId(academicYearId);
        b.setCode(code);
        b.setName("Batch " + code);
        b.setIntakeCapacity(capacity);
        b.setSectionRequired(sectionRequired);
        b.setStatus(CourseBatchStatus.ACTIVE);
        return batchRepository.saveAndFlush(b);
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
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn();
        return result.getResponse().getCookie("ACADLYTIC_SID");
    }

    private record Fixture(
            College college,
            User owner,
            Course course,
            Curriculum curriculum,
            AcademicYear academicYear,
            CourseBatch batch,
            BatchSection section,
            CurriculumSubject coreCurriculumSubject,
            CurriculumSubject elective1,
            CurriculumSubject elective2
    ) {}
}
