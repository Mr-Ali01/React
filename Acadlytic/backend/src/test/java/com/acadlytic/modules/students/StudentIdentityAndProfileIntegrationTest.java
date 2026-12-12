package com.acadlytic.modules.students;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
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
import com.acadlytic.modules.students.dto.CorrectHallTicketRequest;
import com.acadlytic.modules.students.dto.CreateAcademicYearRequest;
import com.acadlytic.modules.students.dto.StudentDocumentResponse;
import com.acadlytic.modules.students.dto.StudentProfileResponse;
import com.acadlytic.modules.students.dto.UpdateStudentProfileRequest;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentStatus;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentIdSequenceRepository;
import com.acadlytic.modules.students.repository.StudentLifecycleEventRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.service.AcademicYearService;
import com.acadlytic.modules.students.service.HallTicketService;
import com.acadlytic.modules.students.service.StudentDocumentService;
import com.acadlytic.modules.students.service.StudentIdGeneratorService;
import com.acadlytic.modules.students.service.StudentProfileService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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

class StudentIdentityAndProfileIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private AcademicYearRepository academicYearRepository;
    @Autowired private CourseBatchRepository batchRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private StudentEnrollmentRepository enrollmentRepository;
    @Autowired private StudentIdSequenceRepository sequenceRepository;
    @Autowired private StudentLifecycleEventRepository lifecycleEventRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private AcademicYearService academicYearService;
    @Autowired private StudentIdGeneratorService idGeneratorService;
    @Autowired private HallTicketService hallTicketService;
    @Autowired private StudentProfileService profileService;
    @Autowired private StudentDocumentService documentService;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void concurrentStudentIdGenerationPrefixCollisionImmutablePrefixAndReusableProfile() throws Exception {
        College college = seedApprovedCollege("M63-ID");
        User owner = seedUser(college.getId(), Role.COLLEGE_OWNER, "m63-id@acad.test");
        authenticate(owner);

        var ayDto = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 6, 1), true),
                new MockHttpServletRequest());
        AcademicYear ay = academicYearRepository.findById(ayDto.id()).orElseThrow();
        Course course1 = seedCourse(college.getId(), "BCA", "BCA Regular", CourseDegreeType.UG, 6);
        Course course2 = seedCourse(college.getId(), "BCA/", "BCA Alt", CourseDegreeType.UG, 6);

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        String id1;
        String id2;
        try {
            Callable<String> genTask = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return tx.execute(status -> idGeneratorService.generateNextStudentCode(college.getId(), course1, ay));
            };
            Future<String> f1 = pool.submit(genTask);
            Future<String> f2 = pool.submit(genTask);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            id1 = f1.get(15, TimeUnit.SECONDS);
            id2 = f2.get(15, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }

        assertThat(Set.of(id1, id2)).containsExactlyInAnyOrder("BCA-2026-0001", "BCA-2026-0002");

        // Editing course1 code does NOT alter immutable prefix
        course1.setCode("BCA-HON");
        courseRepository.saveAndFlush(course1);
        String id3 = tx.execute(status -> idGeneratorService.generateNextStudentCode(college.getId(), course1, ay));
        assertThat(id3).isEqualTo("BCA-2026-0003");

        // Colliding sanitized prefix on course2 gets deterministic disambiguated prefix
        String altId = tx.execute(status -> idGeneratorService.generateNextStudentCode(college.getId(), course2, ay));
        assertThat(altId).isEqualTo("BCA-2026-C" + course2.getId() + "Y" + ay.getId() + "-0001");

        // Draft student keeps null studentCode and does not consume sequence
        Student draft = new Student();
        draft.setCollegeId(college.getId());
        draft.setFullName("Draft Student");
        draft.setStatus(StudentStatus.DRAFT);
        draft = studentRepository.saveAndFlush(draft);
        assertThat(draft.getStudentCode()).isNull();

        // Reusable profile: subsequent enrollment preserves existing studentCode
        Student existing = new Student();
        existing.setCollegeId(college.getId());
        existing.setStudentCode("BCA-2026-0001");
        existing.setFullName("Aarav Sharma");
        existing.setStatus(StudentStatus.ACTIVE);
        existing = studentRepository.saveAndFlush(existing);
        Student finalExisting = existing;
        Course mca = seedCourse(college.getId(), "MCA", "Master of Computer Applications", CourseDegreeType.PG, 4);
        String preserved = tx.execute(status -> idGeneratorService.ensureStudentCodeForFinalRegistration(finalExisting, mca, ay));
        assertThat(preserved).isEqualTo("BCA-2026-0001");
        assertThat(sequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(college.getId(), mca.getId(), ay.getId())).isEmpty();
    }

    @Test
    void hallTicketNormalizationUniquenessAuditedCorrectionProfileUpdateAndDocuments() throws Exception {
        College collegeA = seedApprovedCollege("M63-HTA");
        College collegeB = seedApprovedCollege("M63-HTB");
        User ownerA = seedUser(collegeA.getId(), Role.COLLEGE_OWNER, "m63-hta@acad.test");
        authenticate(ownerA);
        MockHttpServletRequest req = new MockHttpServletRequest();

        assertThat(hallTicketService.normalizeHallTicket("  024101  ")).isEqualTo("024101");
        assertThat(hallTicketService.normalizeHallTicket("   ")).isNull();

        var ayDto = academicYearService.createAcademicYear(
                new CreateAcademicYearRequest("AY-2026", "2026-27", LocalDate.of(2026, 6, 1), LocalDate.of(2027, 6, 1), true), req);
        Course course = seedCourse(collegeA.getId(), "BCA", "BCA", CourseDegreeType.UG, 6);
        Curriculum curr = seedPublishedCurriculum(collegeA.getId(), course);
        CourseBatch batch = seedBatch(collegeA.getId(), course.getId(), curr.getId(), ayDto.id(), "BCA-2026");

        Student s1 = seedStudent(collegeA.getId(), "BCA-2026-0001", "Aarav Mehta");
        StudentEnrollment e1 = seedEnrollment(collegeA.getId(), s1.getId(), course.getId(), curr.getId(), ayDto.id(), batch.getId(), "024101");

        Student s2 = seedStudent(collegeA.getId(), "BCA-2026-0002", "Diya Mehta");
        seedEnrollment(collegeA.getId(), s2.getId(), course.getId(), curr.getId(), ayDto.id(), batch.getId(), "HT-OTHER");

        // Case-insensitive College-wide duplicate rejected
        assertThatThrownBy(() -> hallTicketService.validateUniqueForFinalRegistration(collegeA.getId(), "ht-other", e1.getId()))
                .isInstanceOf(AppException.class)
                .extracting(ex -> ((AppException) ex).getErrorCode())
                .isEqualTo("HALL_TICKET_ALREADY_EXISTS");

        // College B can use same hall ticket independently
        assertThat(hallTicketService.validateUniqueForFinalRegistration(collegeB.getId(), "024101", null)).isEqualTo("024101");

        // Audited Hall Ticket correction preserves leading zeros
        var corrected = hallTicketService.correctHallTicket(
                e1.getId(),
                new CorrectHallTicketRequest("  024999  ", "Typo in admission register", e1.getVersion()),
                req);
        assertThat(corrected.hallTicketNumber()).isEqualTo("024999");
        assertThat(lifecycleEventRepository.findByCollegeIdAndStudentIdOrderByCreatedAtDescIdDesc(collegeA.getId(), s1.getId()))
                .anyMatch(ev -> "HALL_TICKET_CORRECTED".equals(ev.getEventType())
                        && "024101".equals(ev.getFromValue())
                        && "024999".equals(ev.getToValue()));

        // Profile update & directory search by hall ticket
        StudentProfileResponse updatedProfile = profileService.updateStudentProfile(
                s1.getId(),
                new UpdateStudentProfileRequest(
                        "Aarav R. Mehta", LocalDate.of(2004, 8, 14), StudentGender.MALE,
                        "aarav@acad.test", "9876543210", "Rajesh Mehta", "9876500000",
                        "Dwarka, New Delhi", "OU-REG-001", s1.getVersion()),
                req);
        assertThat(updatedProfile.fullName()).isEqualTo("Aarav R. Mehta");
        assertThat(profileService.listStudents("024999", null, null, null, null, null, 0, 10).content())
                .extracting(d -> d.id())
                .containsExactly(s1.getId());

        // Document upload, download & soft delete
        byte[] pdfBytes = "%PDF-1.4\n%test\n".getBytes();
        MockMultipartFile pdf = new MockMultipartFile("file", "marksheet.pdf", "application/pdf", pdfBytes);
        StudentDocumentResponse doc = documentService.uploadDocument(s1.getId(), "ID_PROOF", pdf, req);
        assertThat(documentService.listDocuments(s1.getId())).hasSize(1);
        assertThat(documentService.downloadDocument(s1.getId(), doc.id()).resource().exists()).isTrue();
        var ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "m63-htb@acad.test");
        var path = "/api/v1/college/students/{studentId}/documents/{documentId}/download";
        Cookie cookieA = loginAs(ownerA.getEmail(), "StrongPassphrase!2026");
        Cookie cookieB = loginAs(ownerB.getEmail(), "StrongPassphrase!2026");
        var download = mockMvc.perform(get(path, s1.getId(), doc.id()).cookie(cookieA))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(download.getContentType()).isEqualTo("application/pdf");
        assertThat(download.getContentAsByteArray()).isEqualTo(pdfBytes);
        assertThat(download.getHeader("Content-Disposition")).startsWith("attachment;");
        assertThat(download.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        mockMvc.perform(get(path, s1.getId(), doc.id()).cookie(cookieB)).andExpect(status().isNotFound());
        mockMvc.perform(get(path, s2.getId(), doc.id()).cookie(cookieA)).andExpect(status().isNotFound());

        authenticate(ownerA);
        byte[] pngBytes = java.util.Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jOkwAAAAASUVORK5CYII=");
        var image = documentService.uploadDocument(s1.getId(), "ID_PROOF",
                new MockMultipartFile("file", "identity.png", "image/png", pngBytes), req);
        assertThatThrownBy(() -> documentService.uploadDocument(s1.getId(), "ID_PROOF",
                new MockMultipartFile("file", "bad.png", "image/png", "<html>".getBytes()), req))
                .isInstanceOf(AppException.class);
        documentService.deleteDocument(s1.getId(), doc.id(), req);
        var pngDownload = mockMvc.perform(get(path, s1.getId(), image.id()).cookie(cookieA))
                .andExpect(status().isOk()).andReturn().getResponse();
        assertThat(pngDownload.getContentType()).isEqualTo("image/png");
        assertThat(pngDownload.getContentAsByteArray()).isEqualTo(pngBytes);
        mockMvc.perform(get(path, s1.getId(), doc.id()).cookie(cookieA)).andExpect(status().isNotFound());
        authenticate(ownerA);
        documentService.deleteDocument(s1.getId(), image.id(), req);
        assertThat(documentService.listDocuments(s1.getId())).isEmpty();

        assertThat(auditEventRepository.findByCollegeId(collegeA.getId()))
                .extracting(e -> e.getEventType())
                .contains(
                        AuditEventType.STUDENT_HALL_TICKET_CORRECTED,
                        AuditEventType.STUDENT_PROFILE_UPDATED,
                        AuditEventType.STUDENT_DOCUMENT_UPLOADED,
                        AuditEventType.STUDENT_DOCUMENT_REMOVED
                );
    }

    @Test
    void tenantIsolationAndSuperAdminDenied() throws Exception {
        College collegeA = seedApprovedCollege("M63-TA");
        College collegeB = seedApprovedCollege("M63-TB");
        User ownerB = seedUser(collegeB.getId(), Role.COLLEGE_OWNER, "m63-tb@acad.test");
        User superAdmin = seedUser(null, Role.SUPER_ADMIN, "m63-sa@acad.test");

        Student studentA = seedStudent(collegeA.getId(), "BCA-2026-0010", "Tenant A Student");

        authenticate(ownerB);
        assertThatThrownBy(() -> profileService.getStudentProfile(studentA.getId()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STUDENT_NOT_FOUND");
        assertThatThrownBy(() -> documentService.listDocuments(studentA.getId()))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo("STUDENT_NOT_FOUND");

        SecurityContextHolder.clearContext();
        Cookie saCookie = loginAs(superAdmin.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/students").cookie(saCookie)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/college/students/" + studentA.getId()).cookie(saCookie)).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/college/students/" + studentA.getId() + "/documents").cookie(saCookie)).andExpect(status().isForbidden());
    }

    private Cookie loginAs(String email, String password) throws Exception {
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

    private Course seedCourse(Long collegeId, String code, String name, CourseDegreeType degreeType, int duration) {
        Course c = new Course();
        c.setCollegeId(collegeId);
        c.setCode(code);
        c.setName(name);
        c.setDegreeType(degreeType);
        c.setDurationSemesters(duration);
        c.setStatus(AcademicRecordStatus.ACTIVE);
        return courseRepository.saveAndFlush(c);
    }

    private Curriculum seedPublishedCurriculum(Long collegeId, Course course) {
        Curriculum cur = new Curriculum();
        cur.setCollegeId(collegeId);
        cur.setCourseId(course.getId());
        cur.setVersionNumber(1);
        cur.setVersionLabel("v1.0");
        cur.setSnapshotCourseCode(course.getCode());
        cur.setSnapshotCourseName(course.getName());
        cur.setSnapshotDegreeType(course.getDegreeType());
        cur.setDurationSemesters(course.getDurationSemesters());
        cur.setStatus(CurriculumStatus.PUBLISHED);
        cur.setPublishedAt(Instant.now());
        return curriculumRepository.saveAndFlush(cur);
    }

    private CourseBatch seedBatch(Long collegeId, Long courseId, Long curriculumId, Long ayId, String code) {
        CourseBatch b = new CourseBatch();
        b.setCollegeId(collegeId);
        b.setCourseId(courseId);
        b.setCurriculumId(curriculumId);
        b.setAcademicYearId(ayId);
        b.setCode(code);
        b.setName("Batch " + code);
        b.setIntakeCapacity(60);
        b.setStatus(CourseBatchStatus.ACTIVE);
        return batchRepository.saveAndFlush(b);
    }

    private Student seedStudent(Long collegeId, String studentCode, String fullName) {
        Student s = new Student();
        s.setCollegeId(collegeId);
        s.setStudentCode(studentCode);
        s.setFullName(fullName);
        s.setStatus(StudentStatus.ACTIVE);
        return studentRepository.saveAndFlush(s);
    }

    private StudentEnrollment seedEnrollment(
            Long collegeId, Long studentId, Long courseId, Long curriculumId, Long ayId, Long batchId, String hallTicket) {
        StudentEnrollment se = new StudentEnrollment();
        se.setCollegeId(collegeId);
        se.setStudentId(studentId);
        se.setCourseId(courseId);
        se.setCurriculumId(curriculumId);
        se.setAcademicYearId(ayId);
        se.setBatchId(batchId);
        se.setHallTicketNumber(hallTicket);
        se.setLifecycleStatus(StudentLifecycleStatus.ACTIVE);
        return enrollmentRepository.saveAndFlush(se);
    }

    private void authenticate(User user) {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                user.getId(), user.getEmail(), user.getRole(), user.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
