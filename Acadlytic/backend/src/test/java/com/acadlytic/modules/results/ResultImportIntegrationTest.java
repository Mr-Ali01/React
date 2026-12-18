package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultImportDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Authority;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityScope;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.CoverageKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamContext;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.PublicationRelease;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Regulation;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateDetail;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.importing.ResultParserAdmissionControl;
import com.acadlytic.modules.results.importing.ResultSpreadsheetParser;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultStagingService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultImportIntegrationTest {
    private static final String ROOT = "/api/v1/college/results";

    @TempDir
    static Path documentDirectory;

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private MySQLContainer<?> container;
    private MySQLContainer<?> freshContainer;
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private ObjectMapper json;
    private ResultStagingService stagingService;
    private ResultSpreadsheetParser parser;
    private ResultParserAdmissionControl admissionControl;
    private int tenantSequence = 30;

    private record Fixture(
            long collegeId,
            AcadlyticUserPrincipal owner,
            AcadlyticUserPrincipal admin,
            long courseId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            long batchId,
            long studentId,
            long enrollmentId,
            long curriculumSubject1Id,
            String sub1Code,
            long curriculumSubject2Id,
            String sub2Code,
            long authorityId,
            long regulationId,
            long authorityScopeId,
            long examContextId,
            long releaseId,
            long policyVersionId) {}

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = container("upgrade");
            freshContainer = container("fresh");
            upgraded = dataSource(container);
            fresh = dataSource(freshContainer);
        } else {
            upgraded = local("upgrade", directory);
            fresh = local("fresh", directory);
        }
        jdbc = new JdbcTemplate(upgraded);
        migrate(upgraded, "17");
        seedLegacy();
        try (ConfigurableApplicationContext legacy = start(upgraded, false)) {
            assertThat(legacy.containsBean("resultImportController")).isFalse();
            assertThat(legacy.containsBean("resultCandidateController")).isFalse();
            MockMvc old = web(legacy);
            AcadlyticUserPrincipal owner = principal(1, Role.COLLEGE_OWNER, 1L);
            old.perform(auth(get("/api/v1/college/academic-years"), owner)).andExpect(status().isOk());
            old.perform(auth(get("/api/v1/college/students"), owner)).andExpect(status().isOk());
        }
        migrate(upgraded, "22");
        migrate(fresh, "22");
        try (ConfigurableApplicationContext clean = start(fresh, true)) {
            assertThat(clean.containsBean("resultImportController")).isTrue();
        }
        runtime = start(upgraded, true);
        mvc = web(runtime);
        json = runtime.getBean(ObjectMapper.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        parser = runtime.getBean(ResultSpreadsheetParser.class);
        admissionControl = runtime.getBean(ResultParserAdmissionControl.class);
    }

    @AfterAll
    void close() {
        if (runtime != null) runtime.close();
        if (freshContainer != null) freshContainer.close();
        if (container != null) container.close();
    }

    @Test
    void bothMigrationPathsPreserveLegacyAndV22Schema() {
        for (JdbcTemplate database : List.of(jdbc, new JdbcTemplate(fresh))) {
            assertThat(database.queryForObject(
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE version='22' AND success", Long.class))
                    .isEqualTo(1);
            assertThat(database.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables
                    WHERE table_schema=DATABASE() AND table_type='BASE TABLE'
                    """, Long.class)).isEqualTo(76);
        }
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0007");
        assertThat(jdbc.queryForObject("SELECT status FROM curricula WHERE id=1", String.class))
                .isEqualTo("PUBLISHED");
    }

    @Test
    void ac75_01And02And04_longAndWideXlsxAndCsvParityAndSheetSelection() throws Exception {
        Fixture f = createFixture();
        String ht = "00" + f.collegeId() + "HT1";
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht, f.collegeId(), f.enrollmentId());

        // Template download
        getJson(ROOT + "/imports/template", f.owner())
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // 1. Long CSV
        String csv = "Hall Ticket,Subject,Marks,Max Marks\n" + ht + "," + f.sub1Code() + ",84.50,100\n";
        JsonNode csvJob = uploadFile(f.owner(), "long.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), null);
        long csvJobId = csvJob.path("job").path("id").asLong();
        MappingConfig longMapping = new MappingConfig(LayoutKind.LONG, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "REG-1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("Subject", 1, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("Marks", 2, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null),
                        new ColumnMapping("Max Marks", 3, MappingTarget.MAX_MARKS, null, null, null, MetricCode.MAX_MARKS, null)));

        JsonNode csvPreview = read(mutate(post(ROOT + "/imports/" + csvJobId + "/previews"), f.owner(),
                new PreviewCommand(csvJob.path("job").path("version").asLong(), null, longMapping)), 200);
        assertThat(csvPreview.path("sourceRows").asInt()).isEqualTo(1);
        assertThat(csvPreview.path("distinctStudents").asInt()).isEqualTo(1);
        assertThat(csvPreview.path("eligiblePartitions").asInt()).isEqualTo(1);

        // 2. Wide XLSX with VisibleSheet + HiddenSheet (AC-75-04: hidden sheet rejected)
        byte[] wideXlsx = buildWorkbookBytes(wb -> {
            Sheet visible = wb.createSheet("VisibleSheet");
            Row h = visible.createRow(0);
            h.createCell(0, CellType.STRING).setCellValue("Hall Ticket");
            h.createCell(1, CellType.STRING).setCellValue(f.sub1Code() + " Marks");
            Row d = visible.createRow(1);
            d.createCell(0, CellType.STRING).setCellValue(ht);
            d.createCell(1, CellType.NUMERIC).setCellValue(84.5);

            Sheet hidden = wb.createSheet("HiddenSheet");
            hidden.createRow(0).createCell(0, CellType.STRING).setCellValue("Hall Ticket");
            wb.setSheetHidden(1, true);
        });

        JsonNode xlsxJob = uploadFile(f.owner(), "wide.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", wideXlsx, null);
        long xlsxJobId = xlsxJob.path("job").path("id").asLong();
        long xlsxVersion = xlsxJob.path("job").path("version").asLong();

        MappingConfig hiddenMapping = new MappingConfig(LayoutKind.WIDE, List.of("HiddenSheet"), 1, 1,
                f.examContextId(), f.releaseId(), "REG-1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping(f.sub1Code() + " Marks", 1, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, null, MetricCode.MARKS, null)));
        mutate(post(ROOT + "/imports/" + xlsxJobId + "/previews"), f.owner(),
                new PreviewCommand(xlsxVersion, null, hiddenMapping))
                .andExpect(status().isBadRequest());

        MappingConfig wideMapping = new MappingConfig(LayoutKind.WIDE, List.of("VisibleSheet"), 1, 1,
                f.examContextId(), f.releaseId(), "REG-1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping(f.sub1Code() + " Marks", 1, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, null, MetricCode.MARKS, null)));
        JsonNode xlsxPreview = read(mutate(post(ROOT + "/imports/" + xlsxJobId + "/previews"), f.owner(),
                new PreviewCommand(xlsxVersion, null, wideMapping)), 200);
        assertThat(xlsxPreview.path("eligiblePartitions").asInt()).isEqualTo(1);

        // Confirm Wide XLSX through Module 7.4 common staging
        long updatedJobVer = read(getJson(ROOT + "/imports/" + xlsxJobId, f.owner()), 200).path("job").path("version").asLong();
        mutate(post(ROOT + "/imports/" + xlsxJobId + "/confirmations"), f.owner(),
                new ImportConfirmCommand(updatedJobVer, "idem-75-wide-1", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobStatus").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedPartitions").value(1));
    }

    @Test
    void ac75_03And05And09_groupedHeadersSavedProfileRevalidationAndOneTimeChange() throws Exception {
        Fixture f = createFixture();
        String ht = "HT" + f.collegeId();
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht, f.collegeId(), f.enrollmentId());

        // 2-row grouped headers: [Hall Ticket, CS101, CS101] / ["", INT, EXT]
        byte[] groupedXlsx = buildWorkbookBytes(wb -> {
            Sheet s = wb.createSheet("Marks");
            Row h0 = s.createRow(0);
            h0.createCell(0, CellType.STRING).setCellValue("Hall Ticket");
            h0.createCell(1, CellType.STRING).setCellValue(f.sub1Code());
            // h0 col 2 blank -> forward-filled from col 1!
            Row h1 = s.createRow(1);
            h1.createCell(1, CellType.STRING).setCellValue("INT");
            h1.createCell(2, CellType.STRING).setCellValue("EXT");

            Row r = s.createRow(2);
            r.createCell(0, CellType.STRING).setCellValue(ht);
            r.createCell(1, CellType.NUMERIC).setCellValue(25);
            r.createCell(2, CellType.NUMERIC).setCellValue(65);
        });

        MappingConfig groupedConfig = new MappingConfig(LayoutKind.WIDE, List.of("Marks"), 2, 1,
                f.examContextId(), f.releaseId(), "S1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping(f.sub1Code() + " > INT", 1, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, "INT", MetricCode.MARKS, null),
                        new ColumnMapping(f.sub1Code() + " > EXT", 2, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, "EXT", MetricCode.MARKS, null)));

        // Save reusable mapping profile
        JsonNode profile = read(mutate(post(ROOT + "/mapping-profiles"), f.owner(),
                new ProfileCreateCommand("PROF-" + f.collegeId(), "Grouped Profile", LayoutKind.WIDE,
                        ImportFileFormat.XLSX, f.courseId(), f.authorityScopeId(),
                        List.of("Hall Ticket", f.sub1Code() + " > INT", f.sub1Code() + " > EXT"),
                        groupedConfig)), 201);
        long profileId = profile.path("profile").path("id").asLong();
        long profileVerId = profile.path("latestVersion").path("id").asLong();

        // Apply saved profile to matching grouped-header XLSX
        JsonNode job1 = uploadFile(f.owner(), "grouped.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", groupedXlsx, null);
        JsonNode p1 = read(mutate(post(ROOT + "/imports/" + job1.path("job").path("id").asLong() + "/previews"),
                f.owner(), new PreviewCommand(job1.path("job").path("version").asLong(), profileVerId, null)), 200);
        assertThat(p1.path("totalObservations").asInt()).isEqualTo(2);
        assertThat(p1.path("unresolvedMappingCount").asInt()).isZero();

        // AC-75-05: Apply saved profile to a file with changed header -> missing/unmapped diagnostics
        byte[] changedXlsx = buildWorkbookBytes(wb -> {
            Sheet s = wb.createSheet("Marks");
            Row h0 = s.createRow(0);
            h0.createCell(0, CellType.STRING).setCellValue("Hall Ticket");
            h0.createCell(1, CellType.STRING).setCellValue(f.sub1Code());
            Row h1 = s.createRow(1);
            h1.createCell(1, CellType.STRING).setCellValue("INT");
            h1.createCell(2, CellType.STRING).setCellValue("FINAL_CHANGED");
            Row r = s.createRow(2);
            r.createCell(0, CellType.STRING).setCellValue(ht);
            r.createCell(1, CellType.NUMERIC).setCellValue(25);
            r.createCell(2, CellType.NUMERIC).setCellValue(65);
        });
        JsonNode job2 = uploadFile(f.owner(), "changed.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", changedXlsx, null);
        JsonNode p2 = read(mutate(post(ROOT + "/imports/" + job2.path("job").path("id").asLong() + "/previews"),
                f.owner(), new PreviewCommand(job2.path("job").path("version").asLong(), profileVerId, null)), 200);
        assertThat(p2.path("unresolvedMappingCount").asInt()).isEqualTo(1);
        assertThat(p2.path("diagnostics").toString()).contains("FINAL_CHANGED");

        // AC-75-09: One-time mapping override does NOT change saved profile version
        long job2LatestVer = read(getJson(ROOT + "/imports/" + job2.path("job").path("id").asLong(), f.owner()), 200)
                .path("job").path("version").asLong();
        MappingConfig oneTime = new MappingConfig(LayoutKind.WIDE, List.of("Marks"), 2, 1,
                f.examContextId(), f.releaseId(), "S1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping(f.sub1Code() + " > INT", 1, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, "INT", MetricCode.MARKS, null),
                        new ColumnMapping(f.sub1Code() + " > FINAL_CHANGED", 2, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, "EXT", MetricCode.MARKS, null)));
        mutate(post(ROOT + "/imports/" + job2.path("job").path("id").asLong() + "/previews"),
                f.owner(), new PreviewCommand(job2LatestVer, profileVerId, oneTime))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unresolvedMappingCount").value(0));

        getJson(ROOT + "/mapping-profiles/" + profileId, f.owner())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.currentVersion").value(1));
    }

    @Test
    void ac75_06And07And08_blankZeroAbsentWithheldFormulaPrecisionAndReimportLineage() throws Exception {
        Fixture f = createFixture();
        String ht = "HT" + f.collegeId();
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht, f.collegeId(), f.enrollmentId());

        // Long CSV with 0, blank, AB, WH, UNKNOWN, and unsupported precision
        String csv = "Hall Ticket,Subject,Marks\n"
                + ht + "," + f.sub1Code() + ",0\n"
                + ht + "," + f.sub1Code() + ",\n"
                + ht + "," + f.sub1Code() + ",AB\n"
                + ht + "," + f.sub1Code() + ",WH\n"
                + ht + "," + f.sub1Code() + ",BAD_TOKEN\n"
                + ht + "," + f.sub1Code() + ",12.12345678901\n";

        JsonNode job1 = uploadFile(f.owner(), "dispositions.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), null);
        long job1Id = job1.path("job").path("id").asLong();
        MappingConfig mapping = new MappingConfig(LayoutKind.LONG, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "S1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("Subject", 1, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("Marks", 2, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null)));

        JsonNode p1 = read(mutate(post(ROOT + "/imports/" + job1Id + "/previews"), f.owner(),
                new PreviewCommand(job1.path("job").path("version").asLong(), null, mapping)), 200);
        long candId = p1.path("candidateIds").get(0).asLong();

        asUser(f.owner());
        CandidateDetail detail;
        try {
            detail = stagingService.getCandidate(candId);
        } finally {
            SecurityContextHolder.clearContext();
        }
        assertThat(detail.observations()).hasSize(6);
        assertThat(detail.observations().get(0).valueDisposition()).isEqualTo(ValueDisposition.ZERO);
        assertThat(detail.observations().get(0).normalizedDecimal().text()).isEqualTo("0");
        assertThat(detail.observations().get(1).valueDisposition()).isEqualTo(ValueDisposition.BLANK);
        assertThat(detail.observations().get(1).normalizedDecimal()).isNull();
        assertThat(detail.observations().get(2).valueDisposition()).isEqualTo(ValueDisposition.ABSENT);
        assertThat(detail.observations().get(3).valueDisposition()).isEqualTo(ValueDisposition.WITHHELD);
        assertThat(detail.observations().get(4).valueDisposition()).isEqualTo(ValueDisposition.UNKNOWN_TOKEN);
        assertThat(detail.observations().get(5).valueDisposition()).isEqualTo(ValueDisposition.UNKNOWN_TOKEN);
        assertThat(detail.issues()).anyMatch(i -> "UNSUPPORTED_DECIMAL_PRECISION".equals(i.issueCode()));

        // AC-75-08: Pre-confirmation mapping change creates successor revision; stale confirmation rejected
        String oldDigest = detail.candidate().currentPreviewDigest();
        int oldRev = detail.candidate().currentRevision();
        long oldCandVer = detail.candidate().version();

        long job1Ver = read(getJson(ROOT + "/imports/" + job1Id, f.owner()), 200).path("job").path("version").asLong();
        MappingConfig updatedMapping = new MappingConfig(LayoutKind.LONG, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "S2", null, mapping.columns());
        mutate(post(ROOT + "/imports/" + job1Id + "/previews"), f.owner(),
                new PreviewCommand(job1Ver, null, updatedMapping))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobRevision").value(3));

        mutate(post(ROOT + "/candidates/" + candId + "/confirmations"), f.owner(),
                new com.acadlytic.modules.results.dto.ResultStagingDtos.ConfirmCommand(
                        oldRev, oldDigest, List.of("EXAM:" + f.examContextId()), "idem-stale-75", oldCandVer))
                .andExpect(status().isConflict());

        // Corrected-file reimport preserves previousJobId lineage
        String correctedCsv = "Hall Ticket,Subject,Marks\n" + ht + "," + f.sub1Code() + ",88\n";
        JsonNode job2 = uploadFile(f.owner(), "corrected.csv", "text/csv",
                correctedCsv.getBytes(StandardCharsets.UTF_8), job1Id);
        assertThat(job2.path("job").path("previousJobId").asLong()).isEqualTo(job1Id);
    }

    @Test
    void ac75_10And11_dv0605AdversarialAndResourceProfilingAndSafeDiagnostics() throws Exception {
        Fixture f = createFixture();
        String ht = "HT" + f.collegeId();
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht, f.collegeId(), f.enrollmentId());

        // 1. Adversarial: legacy OLE2 / XLS magic bytes
        byte[] ole2 = new byte[]{(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0, 0};
        mvc.perform(auth(multipart(ROOT + "/imports").file(new MockMultipartFile("file", "legacy.xls", "application/vnd.ms-excel", ole2)), f.owner())
                .with(csrfPostProcessor()))
                .andExpect(status().isBadRequest());

        // 2. Adversarial: macro-enabled ZIP containing vbaProject.bin
        ByteArrayOutputStream macroZip = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(macroZip)) {
            zos.putNextEntry(new ZipEntry("xl/vbaProject.bin"));
            zos.write("macro-payload".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertThatThrownBy(() -> parser.inspect(macroZip.toByteArray(), "evil.xlsx"))
                .hasMessageContaining("Macro-enabled");

        // 3. Adversarial: external relationship TargetMode="External"
        ByteArrayOutputStream extZip = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(extZip)) {
            zos.putNextEntry(new ZipEntry("xl/_rels/workbook.xml.rels"));
            zos.write("<Relationships><Relationship Target=\"http://evil.example\" TargetMode=\"External\"/></Relationships>"
                    .getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertThatThrownBy(() -> parser.inspect(extZip.toByteArray(), "ext.xlsx"))
                .hasMessageContaining("External workbook relationships");

        // 4. Adversarial: XXE DOCTYPE in XML
        ByteArrayOutputStream xxeZip = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(xxeZip)) {
            zos.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zos.write("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("xl/workbook.xml"));
            zos.write("<!DOCTYPE foo [<!ENTITY xxe SYSTEM \"file:///etc/passwd\">]><workbook/>".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        assertThatThrownBy(() -> parser.inspect(xxeZip.toByteArray(), "xxe.xlsx"))
                .hasMessageContaining("Unable to parse XLSX workbook safely");

        // 5. Representative 1,000-row x 5-column (5,000-cell) XLSX resource profiling
        byte[] perfWorkbook = buildWorkbookBytes(wb -> {
            Sheet s = wb.createSheet("Bulk");
            Row h = s.createRow(0);
            h.createCell(0, CellType.STRING).setCellValue("Hall Ticket");
            h.createCell(1, CellType.STRING).setCellValue("Subject");
            h.createCell(2, CellType.STRING).setCellValue("Marks");
            h.createCell(3, CellType.STRING).setCellValue("Max");
            h.createCell(4, CellType.STRING).setCellValue("Grade");
            for (int i = 1; i <= 1000; i++) {
                Row r = s.createRow(i);
                r.createCell(0, CellType.STRING).setCellValue(ht);
                r.createCell(1, CellType.STRING).setCellValue(f.sub1Code());
                r.createCell(2, CellType.NUMERIC).setCellValue(70 + (i % 30));
                r.createCell(3, CellType.NUMERIC).setCellValue(100);
                r.createCell(4, CellType.STRING).setCellValue("A");
            }
        });
        long heapBefore = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        var parsedPerf = parser.parseForMapping(perfWorkbook, "perf-1000.xlsx", List.of("Bulk"), 1, 1);
        long heapAfter = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        System.out.printf("DV-06-05 PROFILE 1000x5 XLSX: durationMs=%d, visitedCells=%d, expandedBytes=%d, heapDeltaBytes=%d%n",
                parsedPerf.parseDurationMs(), parsedPerf.visitedCells(), parsedPerf.expandedBytes(), (heapAfter - heapBefore));
        assertThat(parsedPerf.parsedSheets().getFirst().rows()).hasSize(1000);
        assertThat(parsedPerf.parseDurationMs()).isLessThan(15_000L);
        assertThat(parsedPerf.visitedCells()).isGreaterThanOrEqualTo(5000L);

        // 6. Concurrency admission control: 1 concurrent parse per college
        try (var permit = admissionControl.acquire(f.collegeId())) {
            assertThatThrownBy(() -> admissionControl.acquire(f.collegeId()))
                    .hasMessageContaining("already in progress");
        }

        // 7. AC-75-11: Diagnostic export escapes formula-like cells
        String formulaCsv = "Hall Ticket,Subject,Marks\n" + ht + "," + f.sub1Code() + ",=1+1\n";
        JsonNode fJob = uploadFile(f.owner(), "formula-diag.csv", "text/csv",
                formulaCsv.getBytes(StandardCharsets.UTF_8), null);
        long fJobId = fJob.path("job").path("id").asLong();
        MappingConfig mapping = new MappingConfig(LayoutKind.LONG, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "S1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("Subject", 1, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("Marks", 2, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null)));
        mutate(post(ROOT + "/imports/" + fJobId + "/previews"), f.owner(),
                new PreviewCommand(fJob.path("job").path("version").asLong(), null, mapping))
                .andExpect(status().isOk());

        String diagCsv = getJson(ROOT + "/imports/" + fJobId + "/diagnostics", f.owner())
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(diagCsv).contains("UNKNOWN_NUMERIC_TOKEN");
        assertThat(ResultSpreadsheetParser.sanitizeSpreadsheetCell("=CMD|'calc'!A0")).startsWith("'=");
    }

    @Test
    void ac75_12_tenantIsolationAndCsrf() throws Exception {
        Fixture f = createFixture();
        Fixture other = createFixture();
        JsonNode job = uploadFile(f.owner(), "t.csv", "text/csv", "H,S,M\n1,2,3\n".getBytes(StandardCharsets.UTF_8), null);
        long jobId = job.path("job").path("id").asLong();

        getJson(ROOT + "/imports/" + jobId, other.owner()).andExpect(status().isNotFound());
        getJson(ROOT + "/imports/" + jobId + "/diagnostics", other.owner()).andExpect(status().isNotFound());
        mvc.perform(auth(post(ROOT + "/imports/" + jobId + "/discard?expectedVersion=0"), f.owner()))
                .andExpect(status().isForbidden());
    }

    @Test
    void obs75_01_dv0605EnforcementCsvRecordMultilineFormulaAndPeakMemory() throws Exception {
        // 1. CSV record > 64 KiB rejected
        String hugeRecord = "H,S,M\n1,2," + "9".repeat(70_000) + "\n";
        assertThatThrownBy(() -> parser.inspect(hugeRecord.getBytes(StandardCharsets.UTF_8), "huge-rec.csv"))
                .hasMessageContaining("maximum allowed size");

        // 2. CSV multiline quoted field > 10 lines rejected
        StringBuilder multiline = new StringBuilder("H,S,M\n1,2,\"");
        for (int i = 0; i < 15; i++) multiline.append("line").append(i).append("\n");
        multiline.append("\"\n");
        assertThatThrownBy(() -> parser.inspect(multiline.toString().getBytes(StandardCharsets.UTF_8), "multi.csv"))
                .hasMessageContaining("Malformed CSV content");

        // 3. Formula error (#DIV/0!) vs Formula missing cache vs Formula cached
        ByteArrayOutputStream formulaZip = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(formulaZip)) {
            zos.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zos.write("""
                    <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                      <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                      <Default Extension="xml" ContentType="application/xml"/>
                      <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                      <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                    </Types>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("_rels/.rels"));
            zos.write("""
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                    </Relationships>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("xl/_rels/workbook.xml.rels"));
            zos.write("""
                    <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                      <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                    </Relationships>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("xl/workbook.xml"));
            zos.write("""
                    <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                      <sheets><sheet name="F" sheetId="1" r:id="rId1"/></sheets>
                    </workbook>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            zos.write("""
                    <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                      <sheetData>
                        <row r="1"><c r="A1" t="inlineStr"><is><t>H</t></is></c><c r="B1" t="inlineStr"><is><t>M1</t></is></c><c r="C1" t="inlineStr"><is><t>M2</t></is></c></row>
                        <row r="2"><c r="A2" t="inlineStr"><is><t>HT1</t></is></c><c r="B2"><f>1/0</f></c><c r="C2" t="e"><f>1/0</f><v>#DIV/0!</v></c></row>
                      </sheetData>
                    </worksheet>
                    """.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        var parsedFormula = parser.parseForMapping(formulaZip.toByteArray(), "formula.xlsx", List.of("F"), 1, 1);
        assertThat(parsedFormula.parsedSheets().getFirst().rows().getFirst().cells().get(1).cellType())
                .isEqualTo("FORMULA_MISSING_CACHE");
        assertThat(parsedFormula.parsedSheets().getFirst().rows().getFirst().cells().get(2).cellType())
                .isEqualTo("ERROR");

        // 4. Cooperative cancellation / interruption
        Thread.currentThread().interrupt();
        try {
            assertThatThrownBy(() -> parser.inspect("H,S,M\n1,2,3\n".getBytes(StandardCharsets.UTF_8), "int.csv"))
                    .hasMessageContaining("cancelled");
        } finally {
            Thread.interrupted();
        }

        // 5. Concurrent admitted parsing across 2 Colleges + peak memory measurement
        Fixture f1 = createFixture();
        Fixture f2 = createFixture();
        byte[] w500 = buildWorkbookBytes(wb -> {
            Sheet s = wb.createSheet("Bulk");
            s.createRow(0).createCell(0, CellType.STRING).setCellValue("H");
            for (int i = 1; i <= 500; i++) {
                Row r = s.createRow(i);
                r.createCell(0, CellType.STRING).setCellValue("HT" + i);
                r.createCell(1, CellType.NUMERIC).setCellValue(75);
            }
        });
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        var latch = new java.util.concurrent.CountDownLatch(2);
        var c1 = pool.submit(() -> {
            try (var p = admissionControl.acquire(f1.collegeId())) {
                latch.countDown();
                latch.await();
                return parser.parseForMapping(w500, "c1.xlsx", List.of("Bulk"), 1, 1);
            }
        });
        var c2 = pool.submit(() -> {
            try (var p = admissionControl.acquire(f2.collegeId())) {
                latch.countDown();
                latch.await();
                return parser.parseForMapping(w500, "c2.xlsx", List.of("Bulk"), 1, 1);
            }
        });
        var r1 = c1.get(15, java.util.concurrent.TimeUnit.SECONDS);
        var r2 = c2.get(15, java.util.concurrent.TimeUnit.SECONDS);
        pool.shutdown();
        long peakHeapBytes = java.lang.management.ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(b -> b.getType() == java.lang.management.MemoryType.HEAP)
                .mapToLong(b -> b.getPeakUsage().getUsed())
                .sum();
        System.out.printf("OBS-75-01 CONCURRENT PROFILE (2x500 XLSX): d1=%dms, d2=%dms, peakHeapPoolBytes=%d%n",
                r1.parseDurationMs(), r2.parseDurationMs(), peakHeapBytes);
        assertThat(r1.parsedSheets().getFirst().rows()).hasSize(500);
        assertThat(r2.parsedSheets().getFirst().rows()).hasSize(500);
    }

    @Test
    void obs75_02_correctedReimportComparisonByProvisionalIdentity() throws Exception {
        Fixture f = createFixture();
        String ht1 = "HT1-" + f.collegeId();
        String ht2 = "HT2-" + f.collegeId();
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht1, f.collegeId(), f.enrollmentId());

        // Add second student & enrollment
        jdbc.update("INSERT INTO students(college_id,student_code,full_name,status) VALUES(?,?,?,'ACTIVE')",
                f.collegeId(), "ST2-" + f.collegeId(), "Student 2");
        long s2Id = last("students", f.collegeId());
        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, f.collegeId(), s2Id, f.courseId(), f.curriculumId(), f.academicYearId(), f.batchId(), ht2);
        long e2Id = last("student_enrollments", f.collegeId());
        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, f.collegeId(), e2Id, f.curriculumId(), f.semesterId(), f.academicYearId());
        long sse2Id = last("student_semester_enrollments", f.collegeId());
        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'THEORY','CORE',4.00)
                """, f.collegeId(), sse2Id, f.curriculumSubject1Id(), f.sub1Code(), "Subject 1");

        // Initial LONG import: ht1 CS101=80, ht1 CS102=70, ht2 CS101=65
        String csv1 = "Hall Ticket,Subject,Marks\n"
                + ht1 + "," + f.sub1Code() + ",80\n"
                + ht1 + "," + f.sub2Code() + ",70\n"
                + ht2 + "," + f.sub1Code() + ",65\n";
        JsonNode job1 = uploadFile(f.owner(), "init.csv", "text/csv", csv1.getBytes(StandardCharsets.UTF_8), null);
        long job1Id = job1.path("job").path("id").asLong();
        MappingConfig longMap = new MappingConfig(LayoutKind.LONG, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "S1", null,
                List.of(
                        new ColumnMapping("Hall Ticket", 0, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("Subject", 1, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("Marks", 2, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null)));
        JsonNode p1 = read(mutate(post(ROOT + "/imports/" + job1Id + "/previews"), f.owner(),
                new PreviewCommand(job1.path("job").path("version").asLong(), null, longMap)), 200);
        long cand1Id = p1.path("candidateIds").get(0).asLong();

        // Confirm ht1's candidate
        asUser(f.owner());
        CandidateDetail c1Detail;
        try {
            c1Detail = stagingService.getCandidate(cand1Id);
        } finally {
            SecurityContextHolder.clearContext();
        }
        mutate(post(ROOT + "/candidates/" + cand1Id + "/confirmations"), f.owner(),
                new com.acadlytic.modules.results.dto.ResultStagingDtos.ConfirmCommand(
                        c1Detail.candidate().currentRevision(), c1Detail.candidate().currentPreviewDigest(),
                        List.of("EXAM:" + f.examContextId()),
                        "idem-reimp-c1", c1Detail.candidate().version()))
                .andExpect(status().isOk());

        // Corrected reimport with reordered rows: ht2 first (CS101=65 UNCHANGED, CS102=90 ADDED), ht1 second (CS101=85 CONFLICT_WITH_CONFIRMED, CS102 OMITTED)
        String csv2 = "Hall Ticket,Subject,Marks\n"
                + ht2 + "," + f.sub1Code() + ",65\n"
                + ht2 + "," + f.sub2Code() + ",90\n"
                + ht1 + "," + f.sub1Code() + ",85\n";
        JsonNode job2 = uploadFile(f.owner(), "corrected.csv", "text/csv", csv2.getBytes(StandardCharsets.UTF_8), job1Id);
        long job2Id = job2.path("job").path("id").asLong();
        JsonNode p2 = read(mutate(post(ROOT + "/imports/" + job2Id + "/previews"), f.owner(),
                new PreviewCommand(job2.path("job").path("version").asLong(), null, longMap)), 200);

        JsonNode cmp = p2.path("reimportComparison");
        assertThat(cmp.path("previousJobId").asLong()).isEqualTo(job1Id);
        assertThat(cmp.path("unchangedCount").asInt()).isEqualTo(1); // ht2 CS101=65
        assertThat(cmp.path("addedCount").asInt()).isEqualTo(1); // ht2 CS102=90
        assertThat(cmp.path("conflictingWithConfirmedCount").asInt()).isEqualTo(1); // ht1 CS101=85 vs confirmed 80
        assertThat(cmp.path("omittedCount").asInt()).isEqualTo(1); // ht1 CS102=70 omitted
        // Previous confirmed evidence (ht1 CS101=80) and omitted evidence (ht1 CS102=70) are preserved!
        asUser(f.owner());
        try {
            CandidateDetail preserved = stagingService.getCandidate(cand1Id);
            assertThat(preserved.observations().get(0).normalizedDecimal().text()).isEqualTo("80");
            assertThat(preserved.observations().get(1).normalizedDecimal().text()).isEqualTo("70");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void obs75_03_historicalEquivalenceExternalIdMixedContextsAndPartialContinuation() throws Exception {
        Fixture f = createFixture();
        ResultReferenceService refService = runtime.getBean(ResultReferenceService.class);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        // Create an older curriculum subject OLD-CS101 for directional equivalence -> sub1
        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,2,'v0-old','CR','Course','UG',4,'ARCHIVED')
                """, f.collegeId(), f.courseId());
        long oldCurrId = last("curricula", f.collegeId());
        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,1,'Old Sem 1')",
                f.collegeId(), oldCurrId);
        long oldSemId = last("semesters", f.collegeId());
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'THEORY')",
                f.collegeId(), "OLD-CS101", "Legacy Subject");
        long oldSubId = last("subjects", f.collegeId());
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, f.collegeId(), oldCurrId, oldSemId, oldSubId, "OLD-CS101", "Legacy Subject");
        long oldCsId = last("curriculum_subjects", f.collegeId());

        asUser(f.owner());
        try {
            // Issuer-scoped external identifier
            refService.createIdentifier(new com.acadlytic.modules.results.dto.ResultReferenceDtos.ExternalIdentifier(
                    f.authorityId(), f.enrollmentId(), f.examContextId(), "OU_HT", "EXT-0099", false,
                    today.minusDays(10), null, null, null, "Synthetic"), new MockHttpServletRequest());

            // Directional Subject equivalence: OLD-CS101 -> sub1 (allocated)
            refService.createEquivalence(new com.acadlytic.modules.results.dto.ResultReferenceDtos.SubjectEquivalence(
                    f.authorityScopeId(), oldCsId, f.curriculumSubject1Id(),
                    today.minusDays(10), null, "Synthetic"), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Wide CSV using external identifier + equivalent subject OLD-CS101 (resolves to sub1) + unresolved exam context partition
        String csv = "Ext ID,Old Subj,Unresolved Subj\nEXT-0099,91,55\n";
        JsonNode job = uploadFile(f.owner(), "equiv.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8), null);
        long jobId = job.path("job").path("id").asLong();
        MappingConfig cfg = new MappingConfig(LayoutKind.WIDE, List.of(), 1, 1,
                f.examContextId(), f.releaseId(), "S1", "OU_HT",
                List.of(
                        new ColumnMapping("Ext ID", 0, MappingTarget.EXTERNAL_IDENTIFIER, null, null, null, null, "OU_HT"),
                        new ColumnMapping("Old Subj", 1, MappingTarget.MARKS, "OLD-CS101", UnitType.THEORY, null, MetricCode.MARKS, null, f.examContextId(), f.releaseId()),
                        new ColumnMapping("Unresolved Subj", 2, MappingTarget.MARKS, f.sub1Code(), UnitType.THEORY, null, MetricCode.MARKS, null, 999999L, 999999L)));

        JsonNode preview = read(mutate(post(ROOT + "/imports/" + jobId + "/previews"), f.owner(),
                new PreviewCommand(job.path("job").path("version").asLong(), null, cfg)), 200);
        assertThat(preview.path("distinctEnrollments").asInt()).isEqualTo(1);
        assertThat(preview.path("eligiblePartitions").asInt()).isEqualTo(1);
        assertThat(preview.path("blockedPartitions").asInt()).isEqualTo(1);

        long candId = preview.path("candidateIds").get(0).asLong();
        asUser(f.owner());
        try {
            CandidateDetail detail = stagingService.getCandidate(candId);
            assertThat(detail.issues()).anyMatch(i -> "SUBJECT_RESOLVED_VIA_EQUIVALENCE".equals(i.issueCode()));
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Confirm eligible partition through import confirmation; blocked partition stays reviewable
        long jobVer = read(getJson(ROOT + "/imports/" + jobId, f.owner()), 200).path("job").path("version").asLong();
        mutate(post(ROOT + "/imports/" + jobId + "/confirmations"), f.owner(),
                new ImportConfirmCommand(jobVer, "idem-obs75-03", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedPartitions").value(1))
                .andExpect(jsonPath("$.skippedPartitions").value(1))
                .andExpect(jsonPath("$.jobStatus").value("PARTIALLY_CONFIRMED"));
    }

    private JsonNode uploadFile(AcadlyticUserPrincipal user, String filename, String mime, byte[] bytes, Long prevJobId)
            throws Exception {
        Cookie token = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        String url = ROOT + "/imports" + (prevJobId != null ? "?previousJobId=" + prevJobId : "");
        return read(mvc.perform(auth(multipart(url)
                .file(new MockMultipartFile("file", filename, mime, bytes)), user)
                .cookie(token).header("X-XSRF-TOKEN", token.getValue())), 201);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor csrfPostProcessor() throws Exception {
        Cookie token = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        return request -> {
            request.setCookies(token);
            request.addHeader("X-XSRF-TOKEN", token.getValue());
            return request;
        };
    }

    private static byte[] buildWorkbookBytes(java.util.function.Consumer<Workbook> populator) throws Exception {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            populator.accept(wb);
            wb.write(out);
            return out.toByteArray();
        }
    }

    private Fixture createFixture() {
        int n = ++tenantSequence;
        String code = "C" + n + suffix;
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES (?,?, 'APPROVED', 'ACTIVE')",
                "College " + n, code);
        long collegeId = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, code);
        AcadlyticUserPrincipal owner = principal(2000L + n * 10L, Role.COLLEGE_OWNER, collegeId);
        AcadlyticUserPrincipal admin = principal(2000L + n * 10L + 1, Role.COLLEGE_ADMIN, collegeId);
        saveUser(owner);
        saveUser(admin);

        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES(?,?,?,?,4)",
                collegeId, "CR" + n, "Course " + n, "UG");
        long courseId = last("courses", collegeId);

        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,1,'v1',?,?, 'UG', 4, 'PUBLISHED')
                """, collegeId, courseId, "CR" + n, "Course " + n);
        long curriculumId = last("curricula", collegeId);

        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,1,'Sem 1')",
                collegeId, curriculumId);
        long semesterId = last("semesters", collegeId);

        String sub1Code = "CS101";
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'THEORY')",
                collegeId, sub1Code, "Subject 1");
        long sub1Id = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, curriculumId, semesterId, sub1Id, sub1Code, "Subject 1");
        long cs1Id = last("curriculum_subjects", collegeId);

        String sub2Code = "CS102";
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'THEORY')",
                collegeId, sub2Code, "Subject 2");
        long sub2Id = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, curriculumId, semesterId, sub2Id, sub2Code, "Subject 2");
        long cs2Id = last("curriculum_subjects", collegeId);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbc.update("INSERT INTO academic_years(college_id,code,name,start_date,end_date) VALUES(?,?,?,?,?)",
                collegeId, "AY" + n, "AY " + n, today.minusDays(30), today.plusDays(300));
        long academicYearId = last("academic_years", collegeId);

        jdbc.update("""
                INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES(?,?,?,?,?,?,60)
                """, collegeId, courseId, curriculumId, academicYearId, "B" + n, "Batch " + n);
        long batchId = last("course_batches", collegeId);

        jdbc.update("INSERT INTO students(college_id,student_code,full_name,status) VALUES(?,?,?,'ACTIVE')",
                collegeId, "ST" + n, "Student " + n);
        long studentId = last("students", collegeId);

        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, collegeId, studentId, courseId, curriculumId, academicYearId, batchId, "HT" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, academicYearId);
        long sseId = last("student_semester_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, sseId, cs1Id, sub1Code, "Subject 1");

        ResultReferenceService refService = runtime.getBean(ResultReferenceService.class);
        ResultPolicyService policyService = runtime.getBean(ResultPolicyService.class);
        ResultPolicyImpactService impactService = runtime.getBean(ResultPolicyImpactService.class);

        asUser(owner);
        try {
            long authorityId = ((Number) refService.createAuthority(
                    new Authority("AUTH" + n, "Auth " + n, AuthorityKind.INDEPENDENT, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long regulationId = ((Number) refService.createRegulation(
                    new Regulation(authorityId, "REG" + n, 1, "Reg " + n, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long authorityScopeId = ((Number) refService.createScope(
                    new AuthorityScope(regulationId, courseId, curriculumId, batchId, academicYearId,
                            today.minusDays(30), null, null, null, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long examContextId = ((Number) refService.createExam(
                    new ExamContext(batchId, semesterId, academicYearId, "DEC-" + n, ExamKind.REGULAR,
                            today, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long releaseId = ((Number) refService.createRelease(examContextId,
                    new PublicationRelease(null, "REL-" + n, today,
                            CoverageKind.FULL, "All subjects", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();

            Policy pol = policyService.createPolicy(new NewPolicy("POL" + n, "Policy " + n), new MockHttpServletRequest());
            Draft created = policyService.createDraft(pol.id(), new NewDraft(null, null), new MockHttpServletRequest());
            long versionId = created.version().id();
            Configuration cfg = new Configuration(
                    Mode.IMPORT_OFFICIAL, authorityId, regulationId, "Synthetic",
                    null, null, null, null, false, null, CreditRule.NO_CREDIT,
                    null, null, List.of(), List.of(), List.of(),
                    List.of(new Metric(MetricCode.MARKS, true, false)), List.of(), List.of());
            Draft updated = policyService.updateDraft(versionId, new DraftPatch(created.version().version(), cfg, List.of()),
                    new MockHttpServletRequest());
            Preview preview = impactService.preview(
                    new ImpactCommand(Operation.GLOBAL, versionId, updated.version().version(),
                            List.of(new Selection(courseId, false, null)), null),
                    new MockHttpServletRequest());
            impactService.activate(new ActivationCommand(preview.id(), updated.version().version(),
                    preview.confirmationDigest(), true, "Init", "init-pol-" + n), new MockHttpServletRequest());

            return new Fixture(collegeId, owner, admin, courseId, curriculumId, semesterId, academicYearId,
                    batchId, studentId, enrollmentId, cs1Id, sub1Code, cs2Id, sub2Code,
                    authorityId, regulationId, authorityScopeId, examContextId, releaseId, versionId);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private long last(String table, long college) {
        return jdbc.queryForObject("SELECT MAX(id) FROM " + table + " WHERE college_id=?", Long.class, college);
    }

    private void saveUser(AcadlyticUserPrincipal user) {
        jdbc.update("""
                INSERT INTO users(id,college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES (?,?,?,'unused','Import','Fixture',?,'ACTIVE',CURRENT_TIMESTAMP)
                """, user.getUserId(), user.getCollegeId(), user.getUsername(), user.getRole().name());
    }

    private void seedLegacy() {
        jdbc.update("INSERT INTO colleges(id,name,code,approval_status,status) VALUES (1,'Fixture','LEGACY','APPROVED','ACTIVE')");
        saveUser(principal(1, Role.COLLEGE_OWNER, 1L));
        jdbc.update("INSERT INTO courses(id,college_id,code,name,degree_type,duration_semesters) VALUES(1,1,'PG','Course','PG',4)");
        jdbc.update("""
                INSERT INTO curricula(id,college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(1,1,1,1,'v1','PG','Course','PG',4,'PUBLISHED')
                """);
        jdbc.update("""
                INSERT INTO academic_years(id,college_id,code,name,start_date,end_date)
                VALUES(1,1,'AY','Legacy','2025-07-01','2026-07-01')
                """);
        jdbc.update("""
                INSERT INTO course_batches(id,college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES(1,1,1,1,1,'B','Legacy',20)
                """);
        jdbc.update("INSERT INTO students(id,college_id,student_code,full_name,status) VALUES(1,1,'S1','Fixture','ACTIVE')");
        jdbc.update("""
                INSERT INTO student_enrollments(id,college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status) VALUES(1,1,1,1,1,1,1,'0007','ACTIVE')
                """);
    }

    private static void asUser(AcadlyticUserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static AcadlyticUserPrincipal principal(long id, Role role, Long college) {
        return new AcadlyticUserPrincipal(id, "r75-" + id + "@example.com", role, college);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, AcadlyticUserPrincipal user) {
        return request.session(new MockHttpSession()).with(user(user));
    }

    private ResultActions getJson(String route, AcadlyticUserPrincipal user) throws Exception {
        return mvc.perform(auth(get(route), user));
    }

    private ResultActions mutate(MockHttpServletRequestBuilder request, AcadlyticUserPrincipal user, Object payload)
            throws Exception {
        Cookie token = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return mvc.perform(auth(request, user).cookie(token).header("X-XSRF-TOKEN", token.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(payload)));
    }

    private JsonNode read(ResultActions response, int status) throws Exception {
        var actual = response.andReturn().getResponse();
        assertThat(actual.getStatus()).as("HTTP response: %s", actual.getContentAsString()).isEqualTo(status);
        return json.readTree(actual.getContentAsString());
    }

    private static MockMvc web(ConfigurableApplicationContext app) {
        return webAppContextSetup((WebApplicationContext) app).apply(springSecurity()).build();
    }

    private static ConfigurableApplicationContext start(DriverManagerDataSource database, boolean enabled) {
        return new SpringApplicationBuilder(AcadlyticApplication.class).run("--server.port=0",
                "--server.address=127.0.0.1", "--spring.profiles.active=dev", "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never", "--app.scheduling.enabled=false", "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + database.getUrl(), "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(), "--app.results.references.enabled=" + enabled,
                "--app.results.policies.enabled=" + enabled, "--app.results.governance.enabled=" + enabled,
                "--app.results.staging.enabled=" + enabled, "--app.results.import.enabled=" + enabled,
                "--spring.jpa.hibernate.ddl-auto=validate", "--acadlytic.documents.storage-dir=" + documentDirectory);
    }

    private DriverManagerDataSource local(String profile, String dir) {
        Path directory = Path.of(dir).toAbsolutePath().normalize();
        assertThat(directory.getParent().getFileName().toString()).startsWith("acadlytic-71-");
        assertThat(directory.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();
        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize())
                .isEqualTo(directory);
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        String schema = "acadlytic_75_" + profile + "_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        return new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
    }

    private static MySQLContainer<?> container(String profile) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_75_" + profile)
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1");
        mysql.start();
        return mysql;
    }

    private static DriverManagerDataSource dataSource(MySQLContainer<?> mysql) {
        return new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
    }

    private static void migrate(DriverManagerDataSource database, String target) {
        Flyway.configure().dataSource(database).locations("classpath:db/migration").target(target).load().migrate();
    }
}
