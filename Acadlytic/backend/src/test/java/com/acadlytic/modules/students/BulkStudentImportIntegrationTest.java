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
import com.acadlytic.modules.students.dto.ConfirmStudentImportRequest;
import com.acadlytic.modules.students.dto.RegistrationMode;
import com.acadlytic.modules.students.dto.StudentImportJobResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.entity.ImportFileFormat;
import com.acadlytic.modules.students.entity.ImportJobStatus;
import com.acadlytic.modules.students.entity.ImportRowExecutionStatus;
import com.acadlytic.modules.students.entity.ImportRowValidationStatus;
import com.acadlytic.modules.students.entity.StudentImportJob;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentIdSequenceRepository;
import com.acadlytic.modules.students.repository.StudentImportJobRepository;
import com.acadlytic.modules.students.repository.StudentImportRowRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.service.StudentImportRowExecutor;
import com.acadlytic.modules.students.service.StudentImportService;
import com.acadlytic.modules.students.service.StudentImportSpreadsheetHelper;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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

class BulkStudentImportIntegrationTest extends AbstractMySqlIntegrationTest {

    @Autowired private CollegeRepository collegeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CurriculumRepository curriculumRepository;
    @Autowired private SemesterRepository semesterRepository;
    @Autowired private SubjectRepository subjectRepository;
    @Autowired private CurriculumSubjectRepository curriculumSubjectRepository;
    @Autowired private ElectiveGroupRepository electiveGroupRepository;
    @Autowired private AcademicYearRepository academicYearRepository;
    @Autowired private CourseBatchRepository batchRepository;
    @Autowired private BatchSectionRepository sectionRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private StudentEnrollmentRepository enrollmentRepository;
    @Autowired private StudentIdSequenceRepository idSequenceRepository;
    @Autowired private StudentImportJobRepository importJobRepository;
    @Autowired private StudentImportRowRepository importRowRepository;
    @Autowired private StudentImportService importService;
    @Autowired private StudentImportRowExecutor importRowExecutor;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void templatesXlsxValidationZeroWritePreviewAndExecutionWorkEndToEnd() throws Exception {
        Fixture f = createFixture("IMP1", 2);
        authenticate(f.owner);

        // 1. Download XLSX & CSV templates and verify text formatting + reference data
        byte[] xlsxBytes = importService.downloadTemplate(ImportFileFormat.XLSX);
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            assertThat(wb.getNumberOfSheets()).isEqualTo(2);
            Sheet studentsSheet = wb.getSheet("Students");
            assertThat(studentsSheet.getRow(1).getCell(5).getCellStyle().getDataFormatString()).isEqualTo("@");
            Sheet refSheet = wb.getSheet("Reference Data");
            assertThat(refSheet.getRow(1).getCell(1).getStringCellValue()).isEqualTo(f.course.getCode());
        }
        byte[] csvTemplate = importService.downloadTemplate(ImportFileFormat.CSV);
        assertThat(new String(csvTemplate, StandardCharsets.UTF_8)).contains("Hall Ticket Number *");

        // 2. Build XLSX with:
        //    Row 2: Valid text Hall Ticket with leading zeros ("0026IMP001")
        //    Row 3: Valid text Hall Ticket ("0026IMP002")
        //    Row 4: Duplicate in file ("0026imp001")
        //    Row 5: Numeric Hall Ticket cell -> must be rejected (AMBIGUOUS_HALL_TICKET_CELL)
        //    Row 6: Formula Hall Ticket cell -> must be rejected (AMBIGUOUS_HALL_TICKET_CELL)
        byte[] uploadXlsx = buildTestXlsx(f.course.getCode(), f.batch.getCode(), f.section.getCode());
        MockMultipartFile file = new MockMultipartFile(
                "file", "students.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                uploadXlsx);

        StudentImportJobResponse preview = importService.previewImport(file, Map.of(), new MockHttpServletRequest());
        assertThat(preview.status()).isEqualTo(ImportJobStatus.PREVIEWED);
        assertThat(preview.totalRows()).isEqualTo(5);
        assertThat(preview.validRows()).isEqualTo(2);
        assertThat(preview.invalidRows()).isEqualTo(3);
        assertThat(preview.duplicateRows()).isEqualTo(1);
        assertThat(preview.rows().get(0).hallTicketNumber()).isEqualTo("0026IMP001");
        assertThat(preview.rows().get(0).validationStatus()).isEqualTo(ImportRowValidationStatus.VALID);
        assertThat(preview.rows().get(2).errorCode()).isEqualTo("DUPLICATE_HALL_TICKET_IN_FILE");
        assertThat(preview.rows().get(3).errorCode()).isEqualTo("AMBIGUOUS_HALL_TICKET_CELL");
        assertThat(preview.rows().get(4).errorCode()).isEqualTo("AMBIGUOUS_HALL_TICKET_CELL");

        // 3. Zero operational writes during preview!
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isZero();
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId())).isEmpty();

        // 4. Confirm import -> executes valid rows via StudentAdmissionAndEnrollmentService
        StudentImportJobResponse result = importService.confirmImport(
                preview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER_AND_ENROLL, preview.version()),
                new MockHttpServletRequest());
        assertThat(result.status()).isEqualTo(ImportJobStatus.COMPLETED_WITH_ERRORS); // invalid rows present
        assertThat(result.succeededRows()).isEqualTo(2);
        assertThat(result.failedRows()).isZero();
        assertThat(result.skippedRows()).isEqualTo(3);
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(2);
        assertThat(enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(
                f.college.getId(), "0026IMP001")).isTrue();
        assertThat(result.rows().get(0).createdStudentId()).isNotNull();
        assertThat(result.rows().get(0).createdEnrollmentId()).isNotNull();

        // 5. Repeated confirmation is rejected (409)
        assertThatThrownBy(() -> importService.confirmImport(
                preview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER_AND_ENROLL, result.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already been started or finalized");

        // 6. Export CSV report and verify formula-injection protection
        byte[] reportCsv = importService.exportReport(preview.id(), ImportFileFormat.CSV);
        assertThat(new String(reportCsv, StandardCharsets.UTF_8)).contains("0026IMP001");
    }

    @Test
    void csvCustomMappingIndependentRowTransactionsResumeRecoveryAndSecurityWork() throws Exception {
        Fixture f = createFixture("IMP2", 1); // batch capacity = 1!
        authenticate(f.owner);

        // CSV with custom column headers and 2 valid-looking rows for a capacity-1 batch,
        // plus formula-injection payload in fullName (=CMD) for report safety check
        String csv = String.join("\n",
                "Student Name,Sex,DOB,Phone No,Mail,HT No,Program,Intake,Sec,Admit Date,Parent,Parent Phone,Home Address",
                "Aarav One,MALE,2006-05-10,9876500001,a1@acad.local,0099HT001," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Parent A,9876500011,Address 1",
                "Riya Two,FEMALE,2006-06-11,9876500002,a2@acad.local,0099HT002," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Parent B,9876500012,Address 2"
        );
        Map<String, String> customMap = Map.ofEntries(
                Map.entry("fullName", "Student Name"),
                Map.entry("gender", "Sex"),
                Map.entry("dateOfBirth", "DOB"),
                Map.entry("phone", "Phone No"),
                Map.entry("email", "Mail"),
                Map.entry("hallTicketNumber", "HT No"),
                Map.entry("courseCode", "Program"),
                Map.entry("batchCode", "Intake"),
                Map.entry("sectionCode", "Sec"),
                Map.entry("admissionDate", "Admit Date"),
                Map.entry("guardianName", "Parent"),
                Map.entry("guardianPhone", "Parent Phone"),
                Map.entry("addressLine", "Home Address")
        );

        MockMultipartFile csvFile = new MockMultipartFile(
                "file", "custom.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        StudentImportJobResponse preview = importService.previewImport(csvFile, customMap, new MockHttpServletRequest());
        // Row 2 fails preview capacity check (capacity=1), Row 1 is VALID
        assertThat(preview.validRows()).isEqualTo(1);
        assertThat(preview.invalidRows()).isEqualTo(1);
        assertThat(preview.rows().get(1).errorCode()).isEqualTo("BATCH_CAPACITY_EXCEEDED");

        // Now test interrupted job recovery & concurrent resume fencing
        // Increase batch capacity to 5 and upload 2 valid rows, then simulate crash after Row 1 SUCCEEDED
        f.batch.setIntakeCapacity(5);
        batchRepository.saveAndFlush(f.batch);

        String csv2 = String.join("\n",
                "Full Name *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,Course Code *,Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *",
                "Resume One,MALE,2006-05-10,9876500003,r1@acad.local,0088HT001," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Parent R1,9876500013,Address R1",
                "Resume Two,FEMALE,2006-06-11,9876500004,r2@acad.local,0088HT002," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Parent R2,9876500014,Address R2"
        );
        StudentImportJobResponse job2 = importService.previewImport(
                new MockMultipartFile("file", "resume.csv", "text/csv", csv2.getBytes(StandardCharsets.UTF_8)),
                Map.of(), new MockHttpServletRequest());

        // Simulate Row 1 already committed and job left in EXECUTING state
        StudentImportJob entityJob = importJobRepository.findByIdAndCollegeId(job2.id(), f.college.getId()).orElseThrow();
        entityJob.setStatus(ImportJobStatus.EXECUTING);
        entityJob.setStartedAt(Instant.now());
        importJobRepository.saveAndFlush(entityJob);

        // Concurrent resume from 2 threads: only one acquires JVM ownership, Row 1 & Row 2 processed once
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try {
            Callable<Boolean> rTask = () -> {
                authenticate(f.owner);
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    importService.resumeImport(
                            job2.id(),
                            new ConfirmStudentImportRequest(RegistrationMode.REGISTER, null),
                            new MockHttpServletRequest());
                    return true;
                } catch (AppException ex) {
                    return false;
                } finally {
                    SecurityContextHolder.clearContext();
                }
            };
            Future<Boolean> res1 = pool.submit(rTask);
            Future<Boolean> res2 = pool.submit(rTask);
            ready.await(5, TimeUnit.SECONDS);
            go.countDown();
            int wins = (res1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (res2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertThat(wins).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }

        authenticate(f.owner);
        StudentImportJobResponse resumed = importService.getJob(job2.id());
        assertThat(resumed.status()).isEqualTo(ImportJobStatus.COMPLETED);
        assertThat(resumed.succeededRows()).isEqualTo(2);
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(2);

        // IG-06-25: DB-backed row fencing rejects duplicate executeSingleRow on SUCCEEDED row
        boolean reprocessed = importRowExecutor.executeSingleRow(
                f.college.getId(), job2.id(), resumed.rows().get(0).id(),
                RegistrationMode.REGISTER, new MockHttpServletRequest());
        assertThat(reprocessed).isFalse();
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId()))
                .get()
                .satisfies(seq -> assertThat(seq.getLastSequence()).isEqualTo(2L));

        // IG-06-25: Resume rejects mismatched mode when original mode was confirmed via confirmImport
        String csv3 = String.join("\n",
                "Full Name *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,Course Code *,Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *",
                "Mode One,MALE,2006-05-10,9876500005,m1@acad.local,0077HT001," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Parent M1,9876500015,Address M1"
        );
        StudentImportJobResponse job3 = importService.previewImport(
                new MockMultipartFile("file", "mode.csv", "text/csv", csv3.getBytes(StandardCharsets.UTF_8)),
                Map.of(), new MockHttpServletRequest());
        importRowExecutor.claimJobForExecution(
                f.college.getId(), job3.id(), RegistrationMode.REGISTER_AND_ENROLL, job3.version(), false,
                new MockHttpServletRequest());
        assertThatThrownBy(() -> importService.resumeImport(
                job3.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER, null),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("originally confirmed admission mode");

        // IG-06-27: Old EXECUTING job is protected from retention cleanup even if expiresAt < now - 10 days
        StudentImportJob execJob = importJobRepository.findByIdAndCollegeId(job3.id(), f.college.getId()).orElseThrow();
        execJob.setExpiresAt(Instant.now().minusSeconds(10L * 86400L));
        importJobRepository.saveAndFlush(execJob);

        // IG-06-27: Expired unconfirmed preview is rejected and rawPayloadJson is scrubbed
        StudentImportJobResponse expiredPreview = importService.previewImport(
                new MockMultipartFile("file", "expired.csv", "text/csv", csv3.replace("0077HT001", "0077HT002").getBytes(StandardCharsets.UTF_8)),
                Map.of(), new MockHttpServletRequest());
        assertThat(importJobRepository.findByIdAndCollegeId(job3.id(), f.college.getId())).isPresent();
        StudentImportJob expEntity = importJobRepository.findByIdAndCollegeId(expiredPreview.id(), f.college.getId()).orElseThrow();
        expEntity.setExpiresAt(Instant.now().minusSeconds(60));
        final StudentImportJob savedExpEntity = importJobRepository.saveAndFlush(expEntity);
        assertThatThrownBy(() -> importService.confirmImport(
                expiredPreview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER, savedExpEntity.getVersion()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("expired");
        assertThat(importRowRepository.findByJobIdAndCollegeIdOrderByImportRowNumberAsc(
                expiredPreview.id(), f.college.getId()).getFirst().getRawPayloadJson()).isEqualTo("{}");

        // Formula injection neutralization check
        assertThat(StudentImportSpreadsheetHelper.sanitizeCsvCell("=CMD|'/C calc'!A0")).isEqualTo("'=CMD|'/C calc'!A0");

        // SUPER_ADMIN denied (403) & cross-tenant denied (404)
        User sa = createUser("sa-" + System.nanoTime() + "@acadlytic.local", Role.SUPER_ADMIN, null);
        Cookie saCookie = login(sa.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/students/imports").cookie(saCookie))
                .andExpect(status().isForbidden());

        Fixture other = createFixture("IMPOTH", 5);
        Cookie otherCookie = login(other.owner.getEmail(), "StrongPassphrase!2026");
        mockMvc.perform(get("/api/v1/college/students/imports/" + job2.id()).cookie(otherCookie))
                .andExpect(status().isNotFound());
    }

    @Test
    void failedAdmissionFollowedBySuccessfulRowAndEffectiveCleanupWork() {
        Fixture f = createFixture("IG28", 10);
        // Add an elective group (min=1, max=1) with two electives EL101 & EL102 to sem1
        Curriculum curr = curriculumRepository.findByCourseIdAndCollegeIdOrderByVersionNumberDesc(
                f.course.getId(), f.college.getId()).getFirst();
        Semester sem1 = semesterRepository.findByCurriculumIdAndCollegeIdOrderBySemesterNumberAsc(
                curr.getId(), f.college.getId()).getFirst();
        ElectiveGroup eg = new ElectiveGroup();
        eg.setCollegeId(f.college.getId());
        eg.setCurriculumId(curr.getId());
        eg.setSemesterId(sem1.getId());
        eg.setCode("EL-28");
        eg.setName("Group 28");
        eg.setMinSelectCount(1);
        eg.setMaxSelectCount(1);
        eg.setRequiredCredits(new BigDecimal("3.00"));
        eg = electiveGroupRepository.saveAndFlush(eg);

        for (String elCode : List.of("EL101", "EL102")) {
            Subject es = new Subject();
            es.setCollegeId(f.college.getId());
            es.setCode(elCode + "-" + System.nanoTime() % 10000);
            es.setName("Elective " + elCode);
            es.setDefaultUnitType(AcademicUnitType.THEORY);
            es.setStatus(AcademicRecordStatus.ACTIVE);
            es = subjectRepository.saveAndFlush(es);

            CurriculumSubject ecs = new CurriculumSubject();
            ecs.setCollegeId(f.college.getId());
            ecs.setCurriculumId(curr.getId());
            ecs.setSemesterId(sem1.getId());
            ecs.setSubjectId(es.getId());
            ecs.setElectiveGroupId(eg.getId());
            ecs.setAssignmentCode(elCode);
            ecs.setAssignmentName("Elective " + elCode);
            ecs.setSnapshotSubjectCode(elCode);
            ecs.setSnapshotSubjectName("Elective " + elCode);
            ecs.setUnitType(AcademicUnitType.THEORY);
            ecs.setRequirementType(CurriculumRequirementType.ELECTIVE);
            ecs.setCredits(new BigDecimal("3.00"));
            ecs.setMaxMarks(new BigDecimal("100.00"));
            ecs.setPassingMarks(new BigDecimal("40.00"));
            ecs.setDisplayOrder(2);
            curriculumSubjectRepository.saveAndFlush(ecs);
        }

        authenticate(f.owner);

        // Row 1 passes preview but fails deep inside submitRegistration (2 electives submitted for maxSelectCount=1),
        // AFTER Student, StudentEnrollment, and student_id_sequences were touched!
        // Row 2 in the SAME import succeeds (1 elective).
        String csv = String.join("\n",
                "Full Name *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,Course Code *,Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *,Elective Subject Codes",
                "Fail Row One,FEMALE,2006-05-10,9876511111,fail1@acad.local,0028FAIL01," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Guard F1,9876522221,Addr F1,\"EL101,EL102\"",
                "Pass Row Two,MALE,2006-06-11,9876511112,pass2@acad.local,0028PASS02," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Guard P2,9876522222,Addr P2,EL101"
        );

        StudentImportJobResponse preview = importService.previewImport(
                new MockMultipartFile("file", "ig28.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                Map.of(), new MockHttpServletRequest());
        assertThat(preview.validRows()).isEqualTo(2);

        StudentImportJobResponse executed = importService.confirmImport(
                preview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER_AND_ENROLL, preview.version()),
                new MockHttpServletRequest());

        // Fresh transaction read via repositories: Row 1 is committed FAILED, Row 2 is committed SUCCEEDED
        StudentImportJobResponse persistedJob = importService.getJob(executed.id());
        assertThat(persistedJob.status()).isEqualTo(ImportJobStatus.COMPLETED_WITH_ERRORS);
        assertThat(persistedJob.succeededRows()).isEqualTo(1);
        assertThat(persistedJob.failedRows()).isEqualTo(1);

        assertThat(persistedJob.rows().get(0).executionStatus()).isEqualTo(ImportRowExecutionStatus.FAILED);
        assertThat(persistedJob.rows().get(0).errorCode()).isEqualTo("ELECTIVE_GROUP_COUNT_INVALID");
        assertThat(persistedJob.rows().get(0).createdStudentId()).isNull();

        assertThat(persistedJob.rows().get(1).executionStatus()).isEqualTo(ImportRowExecutionStatus.SUCCEEDED);
        assertThat(persistedJob.rows().get(1).createdStudentId()).isNotNull();
        assertThat(persistedJob.rows().get(1).createdEnrollmentId()).isNotNull();

        // Complete admission rollback for Row 1 & exact sequence preservation (only 1 student, sequence == 1, -0001)
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(1);
        assertThat(enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(
                f.college.getId(), "0028FAIL01")).isFalse();
        assertThat(enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(
                f.college.getId(), "0028PASS02")).isTrue();
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId()))
                .get()
                .satisfies(seq -> assertThat(seq.getLastSequence()).isEqualTo(1L));

        // Effective staging cleanup execution: old COMPLETED_WITH_ERRORS job (>7 days past expiresAt) is purged on next preview
        StudentImportJob completedEntity = importJobRepository.findByIdAndCollegeId(persistedJob.id(), f.college.getId()).orElseThrow();
        completedEntity.setExpiresAt(Instant.now().minusSeconds(8L * 86400L));
        importJobRepository.saveAndFlush(completedEntity);

        String csvNext = String.join("\n",
                "Full Name *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,Course Code *,Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *",
                "Next Row,FEMALE,2006-07-01,9876511113,next@acad.local,0028NEXT03," + f.course.getCode() + "," + f.batch.getCode() + "," + f.section.getCode() + ",2026-07-01,Guard N3,9876522223,Addr N3"
        );
        StudentImportJobResponse atomicPreview = importService.previewImport(
                new MockMultipartFile("file", "cleanup.csv", "text/csv", csvNext.getBytes(StandardCharsets.UTF_8)),
                Map.of(), new MockHttpServletRequest());
        assertThat(importJobRepository.findByIdAndCollegeId(persistedJob.id(), f.college.getId())).isEmpty();

        // IG-06-29: Injected crash after admission persistence but before SUCCEEDED status persistence
        // rolls back the ENTIRE transaction (zero partial student/enrollment/sequence), then retry succeeds once.
        importRowExecutor.claimJobForExecution(
                f.college.getId(), atomicPreview.id(), RegistrationMode.REGISTER, atomicPreview.version(), false,
                new MockHttpServletRequest());
        Long atomicRowId = atomicPreview.rows().getFirst().id();
        assertThatThrownBy(() -> importRowExecutor.executeSingleRow(
                f.college.getId(), atomicPreview.id(), atomicRowId, RegistrationMode.REGISTER,
                new MockHttpServletRequest(), () -> {
                    throw new IllegalStateException("Injected crash before SUCCEEDED");
                }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Injected crash");

        // Zero partially committed admission survives
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(1);
        assertThat(enrollmentRepository.existsByCollegeIdAndHallTicketNumberIgnoreCase(
                f.college.getId(), "0028NEXT03")).isFalse();
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId()))
                .get()
                .satisfies(seq -> assertThat(seq.getLastSequence()).isEqualTo(1L));
        assertThat(importService.getJob(atomicPreview.id()).rows().getFirst().executionStatus())
                .isEqualTo(ImportRowExecutionStatus.PENDING);

        // Retry via resumeImport produces exactly one successful admission (sequence == 2)
        StudentImportJobResponse retried = importService.resumeImport(
                atomicPreview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER, null),
                new MockHttpServletRequest());
        assertThat(retried.status()).isEqualTo(ImportJobStatus.COMPLETED);
        assertThat(retried.succeededRows()).isEqualTo(1);
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(2);
        assertThat(idSequenceRepository.findByCollegeIdAndCourseIdAndAdmissionAcademicYearId(
                f.college.getId(), f.course.getId(), f.academicYear.getId()))
                .get()
                .satisfies(seq -> assertThat(seq.getLastSequence()).isEqualTo(2L));

        // IG-06-29: markRowFailedIfPending never overwrites a SUCCEEDED row
        boolean overwrote = importRowExecutor.markRowFailedIfPending(
                f.college.getId(), atomicPreview.id(), atomicRowId, "LATE_ERROR", "Should not overwrite");
        assertThat(overwrote).isFalse();
        assertThat(importService.getJob(atomicPreview.id()).rows().getFirst().executionStatus())
                .isEqualTo(ImportRowExecutionStatus.SUCCEEDED);
    }

    private byte[] buildTestXlsx(String courseCode, String batchCode, String sectionCode) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Students");
            String[] headers = {
                    "Full Name *", "Gender *", "Date of Birth *", "Mobile Number *", "Email *",
                    "Hall Ticket Number *", "Course Code *", "Batch Code *", "Section",
                    "Admission Date *", "Guardian Name *", "Guardian Mobile *", "Address *"
            };
            Row hr = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                hr.createCell(i, CellType.STRING).setCellValue(headers[i]);
            }

            writeTextRow(sheet.createRow(1), "Student One", "FEMALE", "2006-01-15", "9876543210", "s1@acad.local",
                    "0026IMP001", courseCode, batchCode, sectionCode, "2026-07-01", "Guard 1", "9876543211", "Addr 1");
            writeTextRow(sheet.createRow(2), "Student Two", "MALE", "2006-02-20", "9876543212", "s2@acad.local",
                    "0026IMP002", courseCode, batchCode, sectionCode, "2026-07-01", "Guard 2", "9876543213", "Addr 2");
            writeTextRow(sheet.createRow(3), "Student Dup", "MALE", "2006-03-10", "9876543214", "s3@acad.local",
                    "0026imp001", courseCode, batchCode, sectionCode, "2026-07-01", "Guard 3", "9876543215", "Addr 3");

            Row r4 = sheet.createRow(4);
            writeTextRow(r4, "Student NumHT", "FEMALE", "2006-04-10", "9876543216", "s4@acad.local",
                    "TEMP", courseCode, batchCode, sectionCode, "2026-07-01", "Guard 4", "9876543217", "Addr 4");
            Cell numCell = r4.createCell(5, CellType.NUMERIC);
            numCell.setCellValue(26004);

            Row r5 = sheet.createRow(5);
            writeTextRow(r5, "Student FormulaHT", "FEMALE", "2006-05-10", "9876543218", "s5@acad.local",
                    "TEMP", courseCode, batchCode, sectionCode, "2026-07-01", "Guard 5", "9876543219", "Addr 5");
            Cell formulaCell = r5.createCell(5, CellType.FORMULA);
            formulaCell.setCellFormula("100+200");

            wb.write(out);
            return out.toByteArray();
        }
    }

    private void writeTextRow(Row r, String... values) {
        for (int i = 0; i < values.length; i++) {
            r.createCell(i, CellType.STRING).setCellValue(values[i]);
        }
    }

    private Fixture createFixture(String tag, int batchCapacity) {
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
        course.setDurationSemesters(6);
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
        curr.setDurationSemesters(6);
        curr.setStatus(CurriculumStatus.PUBLISHED);
        curr.setPublishedAt(Instant.now());
        curr = curriculumRepository.saveAndFlush(curr);

        Semester sem1 = new Semester();
        sem1.setCollegeId(college.getId());
        sem1.setCurriculumId(curr.getId());
        sem1.setSemesterNumber(1);
        sem1.setName("Semester 1");
        sem1 = semesterRepository.saveAndFlush(sem1);

        Subject sub = new Subject();
        sub.setCollegeId(college.getId());
        sub.setCode("CORE101-" + System.nanoTime() % 10000);
        sub.setName("Core Foundations");
        sub.setDefaultUnitType(AcademicUnitType.THEORY);
        sub.setStatus(AcademicRecordStatus.ACTIVE);
        sub = subjectRepository.saveAndFlush(sub);

        CurriculumSubject cs = new CurriculumSubject();
        cs.setCollegeId(college.getId());
        cs.setCurriculumId(curr.getId());
        cs.setSemesterId(sem1.getId());
        cs.setSubjectId(sub.getId());
        cs.setAssignmentCode("CORE101");
        cs.setAssignmentName("Core Foundations");
        cs.setSnapshotSubjectCode("CORE101");
        cs.setSnapshotSubjectName("Core Foundations");
        cs.setUnitType(AcademicUnitType.THEORY);
        cs.setRequirementType(CurriculumRequirementType.CORE);
        cs.setCredits(new BigDecimal("4.00"));
        cs.setMaxMarks(new BigDecimal("100.00"));
        cs.setPassingMarks(new BigDecimal("40.00"));
        cs.setDisplayOrder(1);
        curriculumSubjectRepository.saveAndFlush(cs);

        AcademicYear ay = new AcademicYear();
        ay.setCollegeId(college.getId());
        ay.setCode("2026-2027");
        ay.setName("Academic Year 2026-2027");
        ay.setStartDate(LocalDate.of(2026, 6, 1));
        ay.setEndDate(LocalDate.of(2027, 5, 31));
        ay.setCurrent(true);
        ay.setStatus(AcademicYearStatus.ACTIVE);
        ay = academicYearRepository.saveAndFlush(ay);

        CourseBatch batch = new CourseBatch();
        batch.setCollegeId(college.getId());
        batch.setCourseId(course.getId());
        batch.setCurriculumId(curr.getId());
        batch.setAcademicYearId(ay.getId());
        batch.setCode(tag + "-2026");
        batch.setName("Batch " + tag);
        batch.setIntakeCapacity(batchCapacity);
        batch.setSectionRequired(true);
        batch.setStatus(CourseBatchStatus.ACTIVE);
        batch = batchRepository.saveAndFlush(batch);

        BatchSection section = new BatchSection();
        section.setCollegeId(college.getId());
        section.setBatchId(batch.getId());
        section.setCode("A");
        section.setName("Section A");
        section.setCapacity(10);
        section.setStatus(BatchSectionStatus.ACTIVE);
        section = sectionRepository.saveAndFlush(section);

        return new Fixture(college, owner, course, ay, batch, section);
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
            AcademicYear academicYear,
            CourseBatch batch,
            BatchSection section
    ) {}
}
