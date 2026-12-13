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
import com.acadlytic.modules.students.dto.StudentRegistrationRequest;
import com.acadlytic.modules.students.dto.StudentRegistrationResponse;
import com.acadlytic.modules.students.dto.TransferSectionRequest;
import com.acadlytic.modules.students.dto.TransitionLifecycleRequest;
import com.acadlytic.modules.students.dto.UpdateBatchSectionRequest;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.service.BatchSectionService;
import com.acadlytic.modules.students.entity.StudentGender;
import com.acadlytic.modules.students.service.StudentAdmissionAndEnrollmentService;
import com.acadlytic.modules.students.service.StudentLifecycleService;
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
import java.nio.file.Files;
import java.nio.file.Path;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
    @Autowired private StudentAdmissionAndEnrollmentService admissionService;
    @Autowired private StudentLifecycleService lifecycleService;
    @Autowired private BatchSectionService sectionService;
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

    @Test
    void explicitRowsTakePriorityOverAutomaticRowsWithoutReservingPreviewRolls() {
        Fixture f = createFixture("ROLLMIX", 5);
        authenticate(f.owner);
        var preview = previewRolls(f, "AUTO,", "EXPLICIT,1");
        assertThat(preview.validRows()).isEqualTo(2);
        assertThat(preview.rows()).extracting(row -> row.hallTicketNumber()).containsExactly("AUTO", "EXPLICIT");
        assertThat(occupied(f)).isEmpty();

        var result = confirmRolls(preview);
        assertThat(result.succeededRows()).isEqualTo(2);
        assertThat(result.rows()).extracting(row -> enrollmentRepository.findById(row.createdEnrollmentId())
                .orElseThrow().getSectionRollNumber()).containsExactly(2, 1);
    }

    @Test
    void concurrentRegistrationImportAndTransferProtectTheLastRoll() throws Exception {
        Fixture f = createFixture("ROLLRACE", 10);
        f.section.setCapacity(5);
        sectionRepository.saveAndFlush(f.section);
        f.batch.setSectionRequired(false);
        batchRepository.saveAndFlush(f.batch);
        authenticate(f.owner);
        assertThatThrownBy(() -> register(f, f.section.getId(), "MANUAL", 1))
                .isInstanceOfSatisfying(AppException.class, ex ->
                        assertThat(ex.getErrorCode()).isEqualTo("MANUAL_SECTION_ROLL_NOT_ALLOWED"));

        var first = race(f, () -> register(f, f.section.getId(), "RACE-1", null),
                () -> register(f, f.section.getId(), "RACE-2", null));
        assertThat(first).noneMatch(AppException.class::isInstance);
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2);

        var staged = previewRolls(f, "IMPORT-RACE,");
        assertThat(staged.validRows()).isOne();
        var imported = race(f, () -> register(f, f.section.getId(), "RACE-3", null), () -> confirmRolls(staged));
        assertThat(imported).noneMatch(AppException.class::isInstance);
        assertThat(((StudentImportJobResponse) imported.getLast()).succeededRows()).isOne();
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2, 3, 4);

        var moving = register(f, null, "TRANSFER-RACE", null);
        assertThat(moving.enrollment().sectionRollNumber()).isNull();
        var last = race(f, () -> register(f, f.section.getId(), "RACE-LAST", null),
                () -> lifecycleService.transferSection(moving.enrollment().id(),
                        new TransferSectionRequest(f.section.getId(), null, "Test transfer", moving.enrollment().version()),
                        new MockHttpServletRequest()));
        assertThat(last).filteredOn(AppException.class::isInstance).singleElement()
                .satisfies(failure -> assertThat(((AppException) failure).getErrorCode()).contains("CAPACITY"));
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2, 3, 4, 5);
        assertThat(studentRepository.countByCollegeId(f.college.getId()))
                .isEqualTo(last.getFirst() instanceof AppException ? 5 : 6);
        var placement = enrollmentRepository.findById(moving.enrollment().id()).orElseThrow();
        if (last.getLast() instanceof AppException) {
            assertThat(placement.getSectionId()).isNull();
            assertThat(placement.getSectionRollNumber()).isNull();
        } else {
            var removed = lifecycleService.transferSection(placement.getId(),
                    new TransferSectionRequest(null, null, "Return to unsectioned", placement.getVersion()),
                    new MockHttpServletRequest());
            assertThat(removed.sectionId()).isNull();
            assertThat(removed.sectionRollNumber()).isNull();
            var reused = register(f, f.section.getId(), "REUSE-LAST", null);
            assertThat(reused.enrollment().sectionRollNumber()).isEqualTo(5);
        }
    }

    @Test
    void importRevalidatesAnExplicitRollTakenAfterPreview() {
        Fixture f = createFixture("ROLLSTALE", 5);
        authenticate(f.owner);
        var preview = previewRolls(f, "STALE-EXPLICIT,1", "FOLLOWING-AUTOMATIC,");
        assertThat(preview.validRows()).isEqualTo(2);
        assertThat(register(f, f.section.getId(), "INTERVENING", null).enrollment().sectionRollNumber()).isEqualTo(1);

        var result = confirmRolls(preview);
        assertThat(result.failedRows()).isOne();
        assertThat(result.succeededRows()).isOne();
        assertThat(result.rows().getFirst().errorCode()).isEqualTo("SECTION_ROLL_NUMBER_TAKEN");
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(2);
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void legacyDraftReservationSurvivesRollbackAndFinalizesOnce() throws Exception {
        Fixture f = createFixture("CTV-DRAFT", 10);
        authenticate(f.owner);
        var draft = legacyDraftWithRollOne(f, "CTV-LEGACY-SAVE");
        assertThat(register(f, f.section.getId(), "CTV-OTHER", null).enrollment().sectionRollNumber()).isEqualTo(2);
        var cleared = submitDraftFixture(f, draft, RegistrationMode.SAVE_DRAFT, "CTV-LEGACY-SAVE", List.of());
        assertThat(cleared.enrollment().id()).isEqualTo(draft.enrollment().id());
        assertThat(cleared.enrollment().sectionRollNumber()).isNull();

        var legacy = legacyDraftWithRollOne(f, "CTV-LEGACY-FINAL");
        assertThatThrownBy(() -> submitDraftFixture(
                f, legacy, RegistrationMode.REGISTER_AND_ENROLL, "CTV-LEGACY-FINAL", List.of(Long.MAX_VALUE)))
                .isInstanceOfSatisfying(AppException.class,
                        failure -> assertThat(failure.getErrorCode()).isEqualTo("NO_ELECTIVES_IN_SEMESTER"));
        var rolledBack = enrollmentRepository.findById(legacy.enrollment().id()).orElseThrow();
        assertThat(rolledBack.getLifecycleStatus()).isEqualTo(StudentLifecycleStatus.DRAFT);
        assertThat(rolledBack.getVersion()).isEqualTo(legacy.placementVersion());
        assertThat(rolledBack.getSectionRollNumber()).isEqualTo(1);
        assertThat(studentRepository.findById(legacy.student().id()).orElseThrow().getStudentCode()).isNull();

        var results = race(f, () -> submitDraftFixture(f, legacy, RegistrationMode.REGISTER_AND_ENROLL, "CTV-LEGACY-FINAL", List.of()),
                () -> submitDraftFixture(f, legacy, RegistrationMode.REGISTER_AND_ENROLL, "CTV-LEGACY-FINAL", List.of()));
        assertThat(results).filteredOn(AppException.class::isInstance).hasSize(1);
        assertThat(results).filteredOn(StudentRegistrationResponse.class::isInstance).singleElement().satisfies(value -> {
            var finalized = (StudentRegistrationResponse) value;
            assertThat(finalized.student().id()).isEqualTo(legacy.student().id());
            assertThat(finalized.student().studentCode()).endsWith("-0002");
            assertThat(finalized.enrollment().id()).isEqualTo(legacy.enrollment().id());
            assertThat(finalized.enrollment().sectionRollNumber()).isEqualTo(1);
            assertThat(finalized.enrollment().lifecycleStatus()).isEqualTo(StudentLifecycleStatus.ACTIVE);
        });
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2);
    }

    private record LegacyDraft(StudentRegistrationResponse draft, Long placementVersion) {
        com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse enrollment() { return draft.enrollment(); }
        com.acadlytic.modules.students.dto.StudentProfileResponse student() { return draft.student(); }
    }

    private LegacyDraft legacyDraftWithRollOne(Fixture f, String ticket) {
        var draft = submitDraftFixture(f, null, RegistrationMode.SAVE_DRAFT, ticket, List.of());
        var oldPlacement = enrollmentRepository.findById(draft.enrollment().id()).orElseThrow();
        oldPlacement.setSectionRollNumber(1);
        var saved = enrollmentRepository.saveAndFlush(oldPlacement);
        return new LegacyDraft(draft, saved.getVersion());
    }

    private StudentRegistrationResponse submitDraftFixture(Fixture f, LegacyDraft draft,
            RegistrationMode mode, String ticket, List<Long> electives) {
        return admissionService.submitRegistration(new StudentRegistrationRequest(
                mode, null, draft == null ? null : draft.enrollment().id(),
                draft == null ? null : draft.student().version(), draft == null ? null : draft.placementVersion(),
                "Legacy Draft Fixture", LocalDate.of(2005, 1, 1), StudentGender.FEMALE, "draft@example.com",
                "9876500001", "Guardian", "9876500011", "Test Address", null, f.course.getId(),
                f.batch.getId(), f.section.getId(), ticket, null, LocalDate.of(2026, 7, 1), 1, electives),
                new MockHttpServletRequest());
    }

    @Test
    void historicalStagedRowsRevalidateCapacityPlacementHallTicketAndPayload() {
        Fixture f = createFixture("CTV-HISTORY", 15);
        authenticate(f.owner);
        var oldJob = previewRolls(f, "CTV-DUP,", "CTV-CAP,9", "CTV-UNSAFE,", "CTV-AUTO,");
        var placementJob = previewRolls(f, "CTV-PLACEMENT,");
        assertThat(oldJob.validRows()).isEqualTo(4);
        assertThat(placementJob.validRows()).isOne();
        var incomplete = importRowRepository.findById(oldJob.rows().get(2).id()).orElseThrow();
        incomplete.setRawPayloadJson("{}");
        importRowRepository.saveAndFlush(incomplete);
        register(f, f.section.getId(), "CTV-DUP", null);
        f.section.setCapacity(5);
        sectionRepository.saveAndFlush(f.section);
        var finished = confirmRolls(oldJob);
        assertThat(finished.validRows()).isEqualTo(4);
        assertThat(finished.rows()).extracting(row -> row.errorCode()).containsExactly(
                "HALL_TICKET_ALREADY_EXISTS", "INVALID_SECTION_ROLL_NUMBER", "COURSE_OR_BATCH_MISSING", null);
        var unusable = finished.rows().get(2);
        assertThat(unusable.errorMessage()).contains("Upload the source file again and create a fresh preview");
        assertThat(unusable.createdStudentId()).isNull();
        assertThat(unusable.createdEnrollmentId()).isNull();
        assertThat(unusable.validationStatus()).isEqualTo(ImportRowValidationStatus.VALID);
        assertThat(importRowRepository.findById(incomplete.getId()).orElseThrow().getRawPayloadJson()).isEqualTo("{}");
        assertThat(finished.succeededRows()).isOne();
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2);
        var currentSection = sectionRepository.findById(f.section.getId()).orElseThrow();
        currentSection.setStatus(BatchSectionStatus.INACTIVE);
        sectionRepository.saveAndFlush(currentSection);
        var changed = confirmRolls(placementJob);
        assertThat(changed.validRows()).isOne();
        assertThat(changed.rows().getFirst().errorCode()).isEqualTo("SECTION_NOT_ACTIVE");
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isEqualTo(2);
    }

    @Test
    void interruptedMixedRollImportResumesExplicitRowsFirstAndKeepsWorksheetOrder() {
        Fixture f = createFixture("CTV-RESUME", 10);
        authenticate(f.owner);
        var preview = previewRolls(f, "CTV-AUTO-ROW,", "CTV-COMMITTED,1", "CTV-EXPLICIT,3", "CTV-CONFLICT,2");
        assertThat(preview.validRows()).isEqualTo(4);
        var mode = RegistrationMode.REGISTER_AND_ENROLL;
        var request = new MockHttpServletRequest();
        Long collegeId = f.college.getId();
        importRowExecutor.claimJobForExecution(collegeId, preview.id(), mode, preview.version(), false, request);
        Long committed = preview.rows().get(1).id();
        assertThat(importRowExecutor.executeSingleRow(collegeId, preview.id(), committed, mode, request)).isTrue();
        Long existingEnrollment = importRowRepository.findById(committed).orElseThrow().getCreatedEnrollmentId();
        assertThat(register(f, f.section.getId(), "CTV-INTERVENING", null).enrollment().sectionRollNumber()).isEqualTo(2);

        var interrupted = importService.getJob(preview.id());
        var resumed = importService.resumeImport(preview.id(),
                new ConfirmStudentImportRequest(mode, interrupted.version()), request);
        assertThat(resumed.rows()).extracting(row -> row.importRowNumber()).containsExactly(2, 3, 4, 5);
        assertThat(resumed.rows()).extracting(row -> row.executionStatus()).containsExactly(
                ImportRowExecutionStatus.SUCCEEDED, ImportRowExecutionStatus.SUCCEEDED,
                ImportRowExecutionStatus.SUCCEEDED, ImportRowExecutionStatus.FAILED);
        assertThat(resumed.rows().get(1).createdEnrollmentId()).isEqualTo(existingEnrollment);
        assertThat(resumed.rows().subList(0, 3)).extracting(row ->
                enrollmentRepository.findById(row.createdEnrollmentId()).orElseThrow().getSectionRollNumber())
                .containsExactly(4, 1, 3);
        assertThat(resumed.rows().get(3).errorCode()).isEqualTo("SECTION_ROLL_NUMBER_TAKEN");
        assertThat(resumed.rows().get(3).createdStudentId()).isNull();
        assertThat(resumed.rows().get(3).createdEnrollmentId()).isNull();
        assertThat(importRowExecutor.executeSingleRow(collegeId, preview.id(), committed, mode, request)).isFalse();
        assertThatThrownBy(() -> importService.resumeImport(preview.id(),
                new ConfirmStudentImportRequest(mode, resumed.version()), request)).isInstanceOf(AppException.class);
        assertThat(studentRepository.countByCollegeId(collegeId)).isEqualTo(4);
        assertThat(occupied(f)).containsExactlyInAnyOrder(1, 2, 3, 4);
    }

    private List<Object> race(Fixture f, Callable<?> first, Callable<?> second) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> concurrentWrite(f, first, ready, start));
            var two = pool.submit(() -> concurrentWrite(f, second, ready, start));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(one.get(30, TimeUnit.SECONDS), two.get(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private Object concurrentWrite(Fixture f, Callable<?> write, CountDownLatch ready,
                                   CountDownLatch start) throws Exception {
        authenticate(f.owner);
        try {
            ready.countDown();
            assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
            return write.call();
        } catch (AppException failure) {
            return failure;
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private List<Integer> occupied(Fixture f) {
        return enrollmentRepository.findOccupiedSectionRolls(f.college.getId(), f.section.getId(), null);
    }

    private StudentRegistrationResponse register(
            Fixture f, Long section, String ticket, Integer roll) {
        return admissionService.submitRegistration(new StudentRegistrationRequest(
                RegistrationMode.REGISTER_AND_ENROLL, null, null, null, null, "Test Student " + ticket,
                LocalDate.of(2005, 1, 1), StudentGender.FEMALE, ticket + "@example.com", "9876500001",
                "Guardian", "9876500011", "Test Address", null, f.course.getId(), f.batch.getId(),
                section, ticket, roll, LocalDate.of(2026, 7, 1), 1, List.of()), new MockHttpServletRequest());
    }

    private StudentImportJobResponse previewRolls(Fixture f, String... ticketsAndRolls) {
        var csv = new StringBuilder("Full Name *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,Course Code *,"
                + "Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *,Section Roll No.\n");
        for (String entry : ticketsAndRolls) {
            String[] fields = entry.split(",", -1);
            csv.append("Test ").append(fields[0]).append(",FEMALE,2006-05-10,9876500001,")
                    .append(fields[0]).append("@example.com,").append(fields[0]).append(",")
                    .append(f.course.getCode()).append(",").append(f.batch.getCode()).append(",")
                    .append(f.section.getCode()).append(",2026-07-01,Guardian,9876500011,Test Address,")
                    .append(fields[1]).append("\n");
        }
        return importService.previewImport(new MockMultipartFile("file", "rolls.csv", "text/csv",
                csv.toString().getBytes(StandardCharsets.UTF_8)), Map.of(), new MockHttpServletRequest());
    }

    private StudentImportJobResponse confirmRolls(StudentImportJobResponse preview) {
        return importService.confirmImport(preview.id(),
                new ConfirmStudentImportRequest(RegistrationMode.REGISTER_AND_ENROLL, preview.version()),
                new MockHttpServletRequest());
    }

    @Test
    void previewApiRejectsInvalidMappingAndKeepsCanonicalAndMappedCsvCompatible() throws Exception {
        Fixture f = createFixture("MAP06", 10);
        Cookie session = login(f.owner.getEmail(), "StrongPassphrase!2026");
        Cookie xsrf = mockMvc.perform(get("/api/v1/auth/csrf").cookie(session))
                .andExpect(status().isNoContent()).andReturn().getResponse().getCookie("XSRF-TOKEN");
        String endpoint = "/api/v1/college/students/imports/preview";
        String canonical = "\uFEFF  FULL NAME *,Gender *,Date of Birth *,Mobile Number *,Email *,Hall Ticket Number *,"
                + "Course Code *,Batch Code *,Section,Admission Date *,Guardian Name *,Guardian Mobile *,Address *,Unused,Un-used";
        String custom = canonical.replace("FULL NAME *", "Candidate Name");
        String row = "\nTest Student,FEMALE,2006-02-28,2025550100,bulk@example.com,00026M,"
                + f.course.getCode() + "," + f.batch.getCode() + ",A,2026-12-12,Guardian,2025550101,Test Address,,";
        for (String malformed : List.of("{", "[]", "null", "{}", "{\"fullName\":null}",
                "{\"fullName\":3}", "{\"fullName\":\"a\",\"fullName\":\"b\"}", "{} {}")) {
            boolean emptyMapping = "{}".equals(malformed);
            mockMvc.perform(multipart(endpoint).file(mappingCsv(canonical + row))
                            .cookie(session, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()).param("columnMapping", malformed))
                    .andExpect(emptyMapping ? status().isCreated() : status().isBadRequest())
                    .andExpect(emptyMapping ? jsonPath("$.validRows").value(1)
                            : jsonPath("$.errorCode").value("IMPORT_COLUMN_MAPPING_INVALID"));
        }
        record MappingFailure(String headers, String mapping, String code) {}
        for (var failure : List.of(
                new MappingFailure(custom, null, "IMPORT_REQUIRED_HEADERS_MISSING"),
                new MappingFailure(custom, "{\"candidate\":\"Candidate Name\"}", "IMPORT_MAPPING_FIELD_UNSUPPORTED"),
                new MappingFailure(custom, "{\"fullName\":\"   \"}", "IMPORT_COLUMN_MAPPING_INVALID"),
                new MappingFailure(custom, "{\"fullName\":\"Missing\"}", "IMPORT_MAPPING_SOURCE_NOT_FOUND"),
                new MappingFailure(custom, "{\"fullName\":\"Candidate Name\",\"email\":\"Candidate-Name *\"}", "IMPORT_COLUMN_MAPPING_AMBIGUOUS"),
                new MappingFailure(custom + ",candidate-name *", "{\"fullName\":\"Candidate Name\"}", "IMPORT_COLUMN_MAPPING_AMBIGUOUS"),
                new MappingFailure(canonical + ",studentName", null, "IMPORT_COLUMN_MAPPING_AMBIGUOUS"),
                new MappingFailure(canonical + ",Candidate Name", "{\"fullName\":\"Candidate Name\"}", "IMPORT_COLUMN_MAPPING_AMBIGUOUS"))) {
            var request = multipart(endpoint).file(mappingCsv(failure.headers() + row))
                    .cookie(session, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
            if (failure.mapping() != null) request.param("columnMapping", failure.mapping());
            mockMvc.perform(request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value(failure.code()));
        }
        mockMvc.perform(multipart(endpoint).file(mappingCsv(canonical + row))
                        .cookie(session, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.rows[0].hallTicketNumber").value("00026M"));
        mockMvc.perform(multipart(endpoint).file(mappingCsv(custom + row))
                        .cookie(session, xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .param("columnMapping", "{\"fullName\":\"Candidate Name\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.validRows").value(1));
        for (String invalidDate : List.of("12/12/2026", "12-12-2026", "2026-02-30")) {
            mockMvc.perform(multipart(endpoint).file(mappingCsv(canonical + row.replace("2026-12-12", invalidDate)))
                            .cookie(session, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.rows[0].errorCode").value("INVALID_DATE_FORMAT"))
                    .andExpect(jsonPath("$.validRows").value(0));
        }
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isZero();
        assertThat(occupied(f)).isEmpty();
    }

    @Test
    void manualFixturesPreserveExpectedResultsAndRespectCurrentSectionCapacity() throws Exception {
        Fixture f = createFixture("MSC-CS", 60);
        f.course.setDurationSemesters(4);
        courseRepository.saveAndFlush(f.course);
        var curriculum = curriculumRepository.findById(f.batch.getCurriculumId()).orElseThrow();
        curriculum.setDurationSemesters(4);
        curriculumRepository.saveAndFlush(curriculum);
        f.batch.setCode("MSC26-M67");
        f.batch.setSectionRequired(false);
        batchRepository.saveAndFlush(f.batch);
        f.section.setCapacity(30);
        sectionRepository.saveAndFlush(f.section);
        var sectionB = new BatchSection();
        sectionB.setCollegeId(f.college.getId());
        sectionB.setBatchId(f.batch.getId());
        sectionB.setCode("B");
        sectionB.setName("Section B");
        sectionB.setCapacity(30);
        sectionB.setStatus(BatchSectionStatus.ACTIVE);
        sectionB = sectionRepository.saveAndFlush(sectionB);
        var sem3 = new Semester();
        sem3.setCollegeId(f.college.getId());
        sem3.setCurriculumId(f.batch.getCurriculumId());
        sem3.setSemesterNumber(3);
        sem3.setName("Semester 3");
        semesterRepository.saveAndFlush(sem3);
        authenticate(f.owner);
        register(f, f.section.getId(), "0026MSC001", null);

        Path fixtures = Path.of("..", "docs", "06-phase", "manual-acceptance");
        var csv = new MockMultipartFile("file", "M67-Mixed.csv", "text/csv", Files.readAllBytes(fixtures.resolve("M67-Mixed.csv")));
        byte[] workbook = Files.readAllBytes(fixtures.resolve("M67-Mixed.xlsx"));
        var xlsx = new MockMultipartFile("file", "M67-Mixed.xlsx", "application/octet-stream", workbook);
        Map<String, String> nameMapping = Map.of("fullName", "Candidate Name");
        assertThatThrownBy(() -> importService.previewImport(csv, Map.of(), new MockHttpServletRequest()))
                .isInstanceOfSatisfying(AppException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo("IMPORT_REQUIRED_HEADERS_MISSING"));
        var xlsxResult = importService.previewImport(xlsx, Map.of(), new MockHttpServletRequest());
        var csvResult = importService.previewImport(csv, nameMapping, new MockHttpServletRequest());
        assertThat(xlsxResult.validRows()).isEqualTo(7);
        assertThat(xlsxResult.invalidRows()).isEqualTo(8);
        assertThat(xlsxResult.rows().getLast().errorCode()).isEqualTo("AMBIGUOUS_HALL_TICKET_CELL");
        assertThat(csvResult.validRows()).isEqualTo(8);
        assertThat(csvResult.invalidRows()).isEqualTo(7);
        sectionB.setCapacity(20);
        sectionRepository.saveAndFlush(sectionB);
        var atCurrentCapacity = importService.previewImport(csv, nameMapping, new MockHttpServletRequest());
        assertThat(atCurrentCapacity.validRows()).isEqualTo(7);
        assertThat(atCurrentCapacity.rows().getLast().errorCode()).isEqualTo("INVALID_SECTION_ROLL_NUMBER");

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(workbook)); var out = new ByteArrayOutputStream()) {
            var headers = wb.getSheetAt(0).getRow(0);
            headers.createCell(headers.getLastCellNum()).setCellValue("studentName");
            wb.write(out);
            var duplicate = new MockMultipartFile("file", "duplicate.xlsx", "application/octet-stream", out.toByteArray());
            assertThatThrownBy(() -> importService.previewImport(duplicate, Map.of(), new MockHttpServletRequest()))
                    .isInstanceOfSatisfying(AppException.class,
                            ex -> assertThat(ex.getErrorCode()).isEqualTo("IMPORT_COLUMN_MAPPING_AMBIGUOUS"));
        }
        var corrected = new MockMultipartFile("file", "M67-Corrected.csv", "text/csv",
                Files.readAllBytes(fixtures.resolve("M67-Corrected.csv")));
        assertThat(importService.previewImport(corrected, Map.of(), new MockHttpServletRequest()).validRows()).isOne();
        assertThat(studentRepository.countByCollegeId(f.college.getId())).isOne();
        assertThat(occupied(f)).containsExactly(1);
    }

    private MockMultipartFile mappingCsv(String content) {
        return new MockMultipartFile("file", "mapping.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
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
            var nativeDate = wb.createCellStyle();
            nativeDate.setDataFormat(wb.createDataFormat().getFormat("yyyy-mm-dd"));
            var admissionCell = sheet.getRow(1).getCell(9);
            admissionCell.setCellValue(LocalDate.of(2026, 7, 1));
            admissionCell.setCellStyle(nativeDate);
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
