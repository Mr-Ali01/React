package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ActivationCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ImpactCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Operation;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Preview;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Selection;
import com.acadlytic.modules.results.dto.ResultImportDtos.ColumnMapping;
import com.acadlytic.modules.results.dto.ResultImportDtos.ImportJobDetail;
import com.acadlytic.modules.results.dto.ResultImportDtos.LayoutKind;
import com.acadlytic.modules.results.dto.ResultImportDtos.MappingConfig;
import com.acadlytic.modules.results.dto.ResultImportDtos.MappingTarget;
import com.acadlytic.modules.results.dto.ResultImportDtos.PreviewCommand;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.CalculationRule;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Component;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.CreditRule;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Draft;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DraftPatch;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.ExceptionalStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Family;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Grade;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Metric;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.NewDraft;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.NewPolicy;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Outcome;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Policy;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Rounding;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RuleParameters;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.StatusCategory;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Authority;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityScope;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.CoverageKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamContext;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.PublicationRelease;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Regulation;
import com.acadlytic.modules.results.dto.ResultStagingDtos.AcademicContextInput;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateDetail;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateStageCommand;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateState;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ConfirmCommand;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationInput;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultStagingDtos.RawValueType;
import com.acadlytic.modules.results.dto.ResultStagingDtos.RetentionClass;
import com.acadlytic.modules.results.dto.ResultStagingDtos.SourceKind;
import com.acadlytic.modules.results.dto.ResultStagingDtos.SourceRegistrationCommand;
import com.acadlytic.modules.results.dto.ResultStagingDtos.SourceSummary;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ValueDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionItem;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.BulkCorrectionPreviewResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionOperation;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReconcileDisposition;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileConfirmResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcileItem;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReimportReconcilePreviewResult;
import com.acadlytic.modules.results.service.ResultBulkCorrectionService;
import com.acadlytic.modules.results.service.ResultCorrectionAndIssueService;
import com.acadlytic.modules.results.service.ResultImportService;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultReimportReconciliationService;
import com.acadlytic.modules.results.service.ResultStagingService;
import com.acadlytic.modules.results.service.ResultValidationOutboxService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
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
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import javax.sql.DataSource;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultBulkAndReimportReconciliationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private int seq = 0;
    private MySQLContainer<?> container;
    private DriverManagerDataSource ds;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private ObjectMapper json;

    private ResultReferenceService refService;
    private ResultPolicyService policyService;
    private ResultPolicyImpactService impactService;
    private ResultStagingService stagingService;
    private ResultImportService importService;
    private ResultPolicyValidationEngine validationEngine;
    private ResultCorrectionAndIssueService correctionService;
    private ResultBulkCorrectionService bulkService;
    private ResultReimportReconciliationService reimportService;
    private ResultValidationOutboxService outboxService;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = new MySQLContainer<>("mysql:8.4.0")
                    .withDatabaseName("acadlytic_85_" + suffix)
                    .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1");
            container.start();
            ds = new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword());
        } else {
            Path dir = Path.of(directory).toAbsolutePath().normalize();
            assertThat(dir.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();
            String endpoint = "jdbc:mysql://127.0.0.1:33371/";
            JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
            assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
            assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);
            String schema = "acadlytic_85_" + suffix;
            server.execute("CREATE DATABASE " + schema);
            ds = new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
        }

        jdbc = new JdbcTemplate(ds);
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("23").load().migrate();

        runtime = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--server.address=127.0.0.1",
                "--spring.profiles.active=dev",
                "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never",
                "--app.scheduling.enabled=false",
                "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + ds.getUrl(),
                "--spring.datasource.username=" + ds.getUsername(),
                "--spring.datasource.password=" + ds.getPassword(),
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.results.enabled=true",
                "--app.results.references.enabled=true",
                "--app.results.policy.enabled=true",
                "--app.results.governance.enabled=true",
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=true",
                "--app.results.imports.enabled=true",
                "--app.results.validation.auto-worker.enabled=false");

        String activeJdbcUrl = runtime.getBean(DataSource.class).getConnection().getMetaData().getURL();
        assertThat(activeJdbcUrl).doesNotContain(":3306/");

        mvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) runtime)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        json = runtime.getBean(ObjectMapper.class);

        refService = runtime.getBean(ResultReferenceService.class);
        policyService = runtime.getBean(ResultPolicyService.class);
        impactService = runtime.getBean(ResultPolicyImpactService.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        importService = runtime.getBean(ResultImportService.class);
        validationEngine = runtime.getBean(ResultPolicyValidationEngine.class);
        correctionService = runtime.getBean(ResultCorrectionAndIssueService.class);
        bulkService = runtime.getBean(ResultBulkCorrectionService.class);
        reimportService = runtime.getBean(ResultReimportReconciliationService.class);
        outboxService = runtime.getBean(ResultValidationOutboxService.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
        if (container != null) container.stop();
    }

    @Test
    void bulkCorrectionBatchLimitsPartialGroupIsolationRollbackAndRbac() throws Exception {
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);

        CandidateDetail c1 = stageAndConfirmDetail(f, f.enrollmentId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "120", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("120"), null)
        ));
        CandidateDetail c2 = stageAndConfirmDetail(f, f.enrollmentId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "22", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("22"), null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "115", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("115"), null)
        ));
        long c1ExtId = c1.observations().stream().filter(o -> "EXT".equals(o.componentCode())).findFirst().orElseThrow().id();
        long c2ExtId = c2.observations().stream().filter(o -> "EXT".equals(o.componentCode())).findFirst().orElseThrow().id();

        asUser(f.owner());

        // 1. >100 partitions rejected
        List<BulkCorrectionItem> overLimit = new ArrayList<>();
        for (int i = 1; i <= 101; i++) {
            overLimit.add(new BulkCorrectionItem(
                    c1.candidate().id(), "P-" + i, 1, 0, c1.candidate().version(), null,
                    CorrectionOperation.REPLACE, c1ExtId, null, null, ObservationScope.COMPONENT,
                    f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                    "55", dt("55"), dt("70"), null, null, null, null, null, null));
        }
        assertThatThrownBy(() -> bulkService.previewBulkCorrections(new BulkCorrectionPreviewCommand("Over limit", overLimit)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("maximum of 100");

        // 2. Preview: Group A (c1 valid), Group B (c2 valid item + invalid unselected elective item -> whole Group B BLOCKED)
        List<BulkCorrectionItem> mixedItems = List.of(
                new BulkCorrectionItem(
                        c1.candidate().id(), "PART-A", 1, 0, c1.candidate().version(), "GRP-A",
                        CorrectionOperation.REPLACE, c1ExtId, null, null, ObservationScope.COMPONENT,
                        f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                        "55", dt("55"), dt("70"), null, null, null, null, null, null),
                new BulkCorrectionItem(
                        c2.candidate().id(), "PART-A", 1, 0, c2.candidate().version(), "GRP-B",
                        CorrectionOperation.REPLACE, c2ExtId, null, null, ObservationScope.COMPONENT,
                        f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                        "52", dt("52"), dt("70"), null, null, null, null, null, null),
                new BulkCorrectionItem(
                        c2.candidate().id(), "PART-A", 1, 0, c2.candidate().version(), "GRP-B",
                        CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                        f.unselectedElectiveCsId(), "EL2-" + f.seqTag(), "INT", MetricCode.MARKS,
                        "20", dt("20"), dt("30"), null, null, null, null, null, null)
        );
        BulkCorrectionPreviewResult preview = bulkService.previewBulkCorrections(
                new BulkCorrectionPreviewCommand("Bulk fix marks", mixedItems));
        assertThat(preview.eligibleGroupCount()).isEqualTo(1);
        assertThat(preview.blockedGroupCount()).isEqualTo(1);
        // Preview must create ZERO correction revisions
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ?",
                Integer.class, f.collegeId())).isZero();

        // Stale previewDigest rejected
        assertThatThrownBy(() -> bulkService.confirmBulkCorrections(new BulkCorrectionConfirmCommand(
                "0".repeat(64), "idem-stale-bulk", "Bulk fix marks", null, mixedItems),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("preview digest");

        // Confirm: GRP-A commits atomically; GRP-B rolls back item #1 when item #2 fails (partial group isolation)
        BulkCorrectionConfirmResult confirm = bulkService.confirmBulkCorrections(new BulkCorrectionConfirmCommand(
                preview.previewDigest(), "idem-bulk-1", "Bulk fix marks", null, mixedItems),
                new MockHttpServletRequest());
        assertThat(confirm.appliedGroups()).isEqualTo(1);
        assertThat(confirm.blockedGroups()).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), c1.candidate().id())).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), c2.candidate().id())).isZero();

        // SUPER_ADMIN denied (403) via MockMvc with CSRF
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(NULL,?,'h','Super','Admin','SUPER_ADMIN','ACTIVE',UTC_TIMESTAMP(6))
                """, "sa85-" + f.seqTag() + "@test.local");
        long saId = jdbc.queryForObject("SELECT MAX(id) FROM users WHERE role = 'SUPER_ADMIN'", Long.class);
        AcadlyticUserPrincipal sa = new AcadlyticUserPrincipal(saId, "sa85-" + f.seqTag() + "@test.local", Role.SUPER_ADMIN, null);
        mvc.perform(post("/api/v1/college/results/validation/bulk-corrections/previews")
                        .session(new MockHttpSession())
                        .with(csrf())
                        .with(user(sa))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new BulkCorrectionPreviewCommand("SA test", mixedItems))))
                .andExpect(status().isForbidden());
    }

    @Test
    void correctedCsvReimportReconcilesAgainstEffectiveObservationsPreservesOmittedAndEnforcesDv0812() {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        CandidateDetail staged = stageAndConfirmDetail(f, f.enrollmentId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("50"), null),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, "EXT", MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), null)
        ));
        long candId = staged.candidate().id();
        long thIntId = staged.observations().stream()
                .filter(o -> f.theoryCsId() == o.curriculumSubjectId() && "INT".equals(o.componentCode()))
                .findFirst().orElseThrow().id();
        long lbExtId = staged.observations().stream()
                .filter(o -> f.labCsId() == o.curriculumSubjectId())
                .findFirst().orElseThrow().id();

        validationEngine.validateConfirmedPartition(f.collegeId(), candId, "PART-A", 1, 0, 1L, null, "1".repeat(64));

        // DV-08-12: Generic conflict elsewhere does NOT authorize CONFLICT_RECONCILE on unrelated LB observation
        asUser(f.owner());
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 0, staged.candidate().version(), "idem-dv0812-bad", "Unrelated reconcile",
                CorrectionOperation.CONFLICT_RECONCILE, lbExtId, null, null, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "EXT", MetricCode.MARKS,
                "45", dt("45"), dt("70"), null, null, null, null, null), new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("targeting this observation");

        // Apply individual REPLACE on TH INT (20 -> 24) so reimport compares against EFFECTIVE 24 (not raw 20!)
        correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 0, staged.candidate().version(), "idem-ind-85-1", "Update TH INT 20->24",
                CorrectionOperation.REPLACE, thIntId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                "24", dt("24"), dt("30"), null, null, null, null, null), new MockHttpServletRequest());

        // Corrected CSV with REORDERED columns & rows:
        // - LB INT = 22 (ADDED)
        // - TH EXT = 60 (CHANGED from 50)
        // - TH INT = 24 (UNCHANGED vs effective 24, even though raw V21 was 20!)
        // - LB EXT is OMITTED from corrected CSV -> must remain preserved!
        String csv = "marks,component,subject,hall_ticket\n"
                + "22,INT,LB" + f.seqTag() + ",0085" + f.seqTag() + "\n"
                + "60,EXT,TH" + f.seqTag() + ",0085" + f.seqTag() + "\n"
                + "24,INT,TH" + f.seqTag() + ",0085" + f.seqTag() + "\n";

        MockMultipartFile file = new MockMultipartFile("file", "corrected.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
        ImportJobDetail uploaded = importService.upload(file, null, new MockHttpServletRequest());
        MappingConfig mapping = new MappingConfig(
                LayoutKind.LONG, List.of("CSV"), 1, 1, f.examContextId(), f.releaseId(), "REG-1", null,
                List.of(
                        new ColumnMapping("hall_ticket", 3, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("subject", 2, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("component", 1, MappingTarget.COMPONENT_CODE, null, null, null, null, null),
                        new ColumnMapping("marks", 0, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null)
                ));
        importService.generatePreview(uploaded.job().id(),
                new PreviewCommand(uploaded.job().version(), null, mapping), new MockHttpServletRequest());

        ReimportReconcilePreviewResult preview = reimportService.previewReimportReconciliation(
                new ReimportReconcilePreviewCommand(uploaded.job().id(), candId, "PART-A"));
        assertThat(preview.unchangedCount()).isEqualTo(1);
        assertThat(preview.changedCount()).isEqualTo(1);
        assertThat(preview.addedCount()).isEqualTo(1);
        assertThat(preview.omittedCount()).isEqualTo(1);
        assertThat(preview.ambiguousCount()).isZero();

        List<String> keysToApply = preview.items().stream()
                .filter(i -> i.disposition() == ReconcileDisposition.CHANGED || i.disposition() == ReconcileDisposition.ADDED)
                .map(ReimportReconcileItem::canonicalKey)
                .toList();

        ReimportReconcileConfirmResult confirmed = reimportService.confirmReimportReconciliation(
                new ReimportReconcileConfirmCommand(
                        uploaded.job().id(), candId, "PART-A",
                        1, 1, staged.candidate().version(),
                        preview.previewDigest(), "idem-reimp-1", "Reconcile corrected CSV",
                        keysToApply),
                new MockHttpServletRequest());
        assertThat(confirmed.appliedCount()).isEqualTo(2);
        assertThat(confirmed.newCorrectionRevision()).isEqualTo(3);

        // OMITTED LB EXT remains preserved in effective observations!
        assertThat(confirmed.effectiveObservations().stream()
                .anyMatch(v -> ("OBS:" + lbExtId).equals(v.effectiveObservationKey()) && !v.excluded()))
                .isTrue();
        // Original V21 TH INT ("20") remains immutable!
        assertThat(jdbc.queryForObject(
                "SELECT raw_token FROM result_observation WHERE id = ?", String.class, thIntId)).isEqualTo("20");
    }

    @Test
    void obs85_dependencyGroupMergeIdempotentRetryExcludedGuardAndXlsxReimport() throws Exception {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        CandidateDetail staged = stageAndConfirmDetail(f, f.enrollmentId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("50"), null),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, "EXT", MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), null)
        ));
        long candId = staged.candidate().id();
        long candVer = staged.candidate().version();
        long thIntId = staged.observations().stream()
                .filter(o -> f.theoryCsId() == o.curriculumSubjectId() && "INT".equals(o.componentCode()))
                .findFirst().orElseThrow().id();
        long thExtId = staged.observations().stream()
                .filter(o -> f.theoryCsId() == o.curriculumSubjectId() && "EXT".equals(o.componentCode()))
                .findFirst().orElseThrow().id();
        long lbExtId = staged.observations().stream()
                .filter(o -> f.labCsId() == o.curriculumSubjectId())
                .findFirst().orElseThrow().id();

        asUser(f.owner());

        // OBS-85-01: Two items on same (candId, PART-A) with DIFFERENT client dependencyGroupKeys ("SPLIT-1", "SPLIT-2")
        // must be merged into ONE atomic group — when item #2 fails, item #1 rolls back atomically!
        List<BulkCorrectionItem> splitAttempt = List.of(
                new BulkCorrectionItem(
                        candId, "PART-A", 1, 0, candVer, "SPLIT-1",
                        CorrectionOperation.REPLACE, thIntId, null, null, ObservationScope.COMPONENT,
                        f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                        "25", dt("25"), dt("30"), null, null, null, null, null, null),
                new BulkCorrectionItem(
                        candId, "PART-A", 1, 0, candVer, "SPLIT-2",
                        CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                        f.unselectedElectiveCsId(), "EL2-" + f.seqTag(), "INT", MetricCode.MARKS,
                        "20", dt("20"), dt("30"), null, null, null, null, null, null)
        );
        BulkCorrectionPreviewResult splitPrev = bulkService.previewBulkCorrections(
                new BulkCorrectionPreviewCommand("Split test", splitAttempt));
        assertThat(splitPrev.eligibleGroupCount()).isZero();
        assertThat(splitPrev.blockedGroupCount()).isEqualTo(1);

        BulkCorrectionConfirmResult splitConfirm = bulkService.confirmBulkCorrections(
                new BulkCorrectionConfirmCommand(splitPrev.previewDigest(), "idem-split-1", "Split test", null, splitAttempt),
                new MockHttpServletRequest());
        assertThat(splitConfirm.appliedGroups()).isZero();
        assertThat(splitConfirm.blockedGroups()).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), candId)).isZero();

        // OBS-85-02 & OBS-85-03: Valid bulk item + tampered earnedCredits rejected + idempotent replay creates no duplicates
        List<BulkCorrectionItem> validBulk = List.of(
                new BulkCorrectionItem(
                        candId, "PART-A", 1, 0, candVer, "VALID-GRP",
                        CorrectionOperation.REPLACE, thIntId, null, null, ObservationScope.COMPONENT,
                        f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                        "24", dt("24"), dt("30"), null, null, null, null, null, null)
        );
        BulkCorrectionPreviewResult validPrev = bulkService.previewBulkCorrections(
                new BulkCorrectionPreviewCommand("Valid bulk", validBulk));
        List<BulkCorrectionItem> tamperedBulk = List.of(
                new BulkCorrectionItem(
                        candId, "PART-A", 1, 0, candVer, "VALID-GRP",
                        CorrectionOperation.REPLACE, thIntId, null, null, ObservationScope.COMPONENT,
                        f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                        "24", dt("24"), dt("30"), null, null, null, dt("4.00"), null, null)
        );
        assertThatThrownBy(() -> bulkService.confirmBulkCorrections(
                new BulkCorrectionConfirmCommand(validPrev.previewDigest(), "idem-tamp", "Valid bulk", null, tamperedBulk),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("preview digest");

        BulkCorrectionConfirmResult bulkOk = bulkService.confirmBulkCorrections(
                new BulkCorrectionConfirmCommand(validPrev.previewDigest(), "idem-bulk-ok", "Valid bulk", null, validBulk),
                new MockHttpServletRequest());
        assertThat(bulkOk.appliedGroups()).isEqualTo(1);
        BulkCorrectionConfirmResult bulkReplay = bulkService.confirmBulkCorrections(
                new BulkCorrectionConfirmCommand(validPrev.previewDigest(), "idem-bulk-ok", "Valid bulk", null, validBulk),
                new MockHttpServletRequest());
        assertThat(bulkReplay.appliedGroups()).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), candId)).isEqualTo(1);

        // OBS-85-04: Exclude LB EXT, then upload actual corrected XLSX containing LB EXT -> must be CONFLICT (not ADDED) & blocked!
        correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 1, candVer, "idem-excl-lb", "Exclude LB EXT",
                CorrectionOperation.EXCLUDE, lbExtId, null, null, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "EXT", MetricCode.MARKS,
                null, null, null, null, null, null, null, null), new MockHttpServletRequest());

        // OBS-85-05: Build real XLSX bytes via Apache POI XSSFWorkbook with reordered columns/rows
        byte[] xlsxBytes;
        try (org.apache.poi.xssf.usermodel.XSSFWorkbook wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
            var sheet = wb.createSheet("Corrected");
            var h = sheet.createRow(0);
            h.createCell(0).setCellValue("marks");
            h.createCell(1).setCellValue("component");
            h.createCell(2).setCellValue("subject");
            h.createCell(3).setCellValue("hall_ticket");
            var r1 = sheet.createRow(1);
            r1.createCell(0).setCellValue("48");
            r1.createCell(1).setCellValue("EXT");
            r1.createCell(2).setCellValue("LB" + f.seqTag());
            r1.createCell(3).setCellValue("0085" + f.seqTag());
            var r2 = sheet.createRow(2);
            r2.createCell(0).setCellValue("61");
            r2.createCell(1).setCellValue("EXT");
            r2.createCell(2).setCellValue("TH" + f.seqTag());
            r2.createCell(3).setCellValue("0085" + f.seqTag());
            wb.write(bos);
            xlsxBytes = bos.toByteArray();
        }

        MockMultipartFile xlsxFile = new MockMultipartFile(
                "file", "corrected.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", xlsxBytes);
        ImportJobDetail xlsxJob = importService.upload(xlsxFile, null, new MockHttpServletRequest());
        MappingConfig xlsxMapping = new MappingConfig(
                LayoutKind.LONG, List.of("Corrected"), 1, 1, f.examContextId(), f.releaseId(), "REG-1", null,
                List.of(
                        new ColumnMapping("hall_ticket", 3, MappingTarget.HALL_TICKET, null, null, null, null, null),
                        new ColumnMapping("subject", 2, MappingTarget.SUBJECT_CODE, null, null, null, null, null),
                        new ColumnMapping("component", 1, MappingTarget.COMPONENT_CODE, null, null, null, null, null),
                        new ColumnMapping("marks", 0, MappingTarget.MARKS, null, null, null, MetricCode.MARKS, null)
                ));
        importService.generatePreview(xlsxJob.job().id(),
                new PreviewCommand(xlsxJob.job().version(), null, xlsxMapping), new MockHttpServletRequest());

        ReimportReconcilePreviewResult xlsxPreview = reimportService.previewReimportReconciliation(
                new ReimportReconcilePreviewCommand(xlsxJob.job().id(), candId, "PART-A"));
        assertThat(xlsxPreview.addedCount()).isZero();
        assertThat(xlsxPreview.conflictCount()).isEqualTo(1);
        assertThat(xlsxPreview.changedCount()).isEqualTo(1);

        ReimportReconcileItem exclConflict = xlsxPreview.items().stream()
                .filter(i -> i.disposition() == ReconcileDisposition.CONFLICT)
                .findFirst().orElseThrow();
        assertThatThrownBy(() -> reimportService.confirmReimportReconciliation(
                new ReimportReconcileConfirmCommand(
                        xlsxJob.job().id(), candId, "PART-A", 1, 2, candVer,
                        xlsxPreview.previewDigest(), "idem-xlsx-excl", "Try restore excluded",
                        List.of(exclConflict.canonicalKey())),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("excluded");

        // Confirm only CHANGED TH EXT (50 -> 61) from XLSX
        String thExtKey = xlsxPreview.items().stream()
                .filter(i -> i.disposition() == ReconcileDisposition.CHANGED)
                .findFirst().orElseThrow().canonicalKey();
        ReimportReconcileConfirmResult xlsxConfirmed = reimportService.confirmReimportReconciliation(
                new ReimportReconcileConfirmCommand(
                        xlsxJob.job().id(), candId, "PART-A", 1, 2, candVer,
                        xlsxPreview.previewDigest(), "idem-xlsx-ok", "Apply XLSX TH EXT",
                        List.of(thExtKey)),
                new MockHttpServletRequest());
        assertThat(xlsxConfirmed.appliedCount()).isEqualTo(1);
        assertThat(xlsxConfirmed.newCorrectionRevision()).isEqualTo(3);
        assertThat(jdbc.queryForObject(
                "SELECT raw_token FROM result_observation WHERE id = ?", String.class, thExtId)).isEqualTo("50");
    }

    // --- Helpers ---

    private int nextSeq() {
        return ++seq;
    }

    private DecimalText dt(String v) {
        return new DecimalText(v);
    }

    private ObservationInput subjectObs(
            String partitionKey, long curriculumSubjectId, String subjectCode, UnitType unitType,
            String componentCode, MetricCode metricCode, String rawToken,
            RawValueType rawType, ValueDisposition disp, DecimalText normDec, String grade) {
        return new ObservationInput(
                partitionKey, ObservationScope.COMPONENT, unitType, curriculumSubjectId, subjectCode,
                componentCode, metricCode, "manual:" + nextSeq(), rawToken, rawType, disp,
                normDec, null, grade, null, null, null,
                null, subjectCode + ":" + componentCode);
    }

    private CandidateDetail stageAndConfirmDetail(Fixture f, long enrollmentId, List<ObservationInput> observations) {
        asUser(f.owner());
        SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL, "ref-" + nextSeq(), null, null, null,
                "v1", "map-" + nextSeq(), RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                new MockHttpServletRequest());
        AcademicContextInput ctx = new AcademicContextInput(
                enrollmentId, f.examContextId(), f.releaseId(), f.authorityScopeId(),
                null, null, "REG-1", List.of(f.theoryCsId(), f.labCsId()), null, null);
        CandidateDetail staged = stagingService.stageCandidate(new CandidateStageCommand(
                null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "map-" + nextSeq(),
                ctx, observations, List.of()),
                new MockHttpServletRequest());
        stagingService.confirmCandidate(staged.candidate().id(), new ConfirmCommand(
                staged.candidate().currentRevision(),
                staged.candidate().currentPreviewDigest(),
                List.of("PART-A"),
                UUID.randomUUID().toString(),
                staged.candidate().version()),
                new MockHttpServletRequest());
        return stagingService.getCandidate(staged.candidate().id());
    }

    private long last(String table, long collegeId) {
        Long id = jdbc.queryForObject("SELECT MAX(id) FROM " + table + " WHERE college_id = ?", Long.class, collegeId);
        return id == null ? 0L : id;
    }

    private void asUser(AcadlyticUserPrincipal p) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    private record Fixture(
            int seqTag,
            long collegeId,
            AcadlyticUserPrincipal owner,
            long curriculumId,
            long semesterId,
            long enrollmentId,
            long theoryCsId,
            long labCsId,
            long unselectedElectiveCsId,
            long authorityScopeId,
            long examContextId,
            long releaseId,
            long policyVersionId) {}

    private Fixture createFixture(Mode mode) {
        int n = nextSeq();
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Col85 " + n, "C85-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','85','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner85-" + n + "@test.local");
        long ownerId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(ownerId, "owner85-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);

        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES(?,?,?,'UG',4)",
                collegeId, "CRS" + n, "Course " + n);
        long courseId = last("courses", collegeId);

        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,1,'v1',?,?,'UG',4,'PUBLISHED')
                """, collegeId, courseId, "CRS" + n, "Course " + n);
        long curriculumId = last("curricula", collegeId);

        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,1,'Sem 1')",
                collegeId, curriculumId);
        long semesterId = last("semesters", collegeId);

        jdbc.update("""
                INSERT INTO elective_groups(college_id,curriculum_id,semester_id,code,name,min_select_count,max_select_count,required_credits)
                VALUES(?,?,?,?,?,1,2,3.00)
                """, collegeId, curriculumId, semesterId, "EG" + n, "Elective Group " + n);
        long egId = last("elective_groups", collegeId);

        long theoryCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "TH" + n, "THEORY", "CORE", "4.00", null);
        long labCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "LB" + n, "LAB", "CORE", "2.00", null);
        long unselectedElectiveCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "EL2-" + n, "THEORY", "ELECTIVE", "3.00", egId);

        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);
        jdbc.update("INSERT INTO academic_years(college_id,code,name,start_date,end_date) VALUES(?,?,?,?,?)",
                collegeId, "AY" + n, "AY " + n, today.minusDays(30), today.plusDays(300));
        long ayId = last("academic_years", collegeId);

        jdbc.update("INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity) VALUES(?,?,?,?,?,?,60)",
                collegeId, courseId, curriculumId, ayId, "B" + n, "Batch " + n);
        long batchId = last("course_batches", collegeId);

        jdbc.update("INSERT INTO students(college_id,student_code,full_name,status) VALUES(?,?,?,'ACTIVE')",
                collegeId, "ST" + n, "Student " + n);
        long studentId = last("students", collegeId);

        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0085" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, ayId);
        long semEnrId = last("student_semester_enrollments", collegeId);

        for (long csId : List.of(theoryCsId, labCsId)) {
            jdbc.update("""
                    INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                        snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                    SELECT college_id, ?, id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits
                    FROM curriculum_subjects WHERE id = ?
                    """, semEnrId, csId);
        }

        asUser(owner);
        long authId = ((Number) refService.createAuthority(
                new Authority("AU" + n, "Auth " + n, AuthorityKind.AUTONOMOUS, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long regId = ((Number) refService.createRegulation(
                new Regulation(authId, "RG" + n, 1, "Reg " + n, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long scopeId = ((Number) refService.createScope(
                new AuthorityScope(regId, courseId, curriculumId, batchId, ayId,
                        today.minusDays(30), null, null, null, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long examId = ((Number) refService.createExam(
                new ExamContext(batchId, semesterId, ayId, "REG-" + n, ExamKind.REGULAR, today, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long relId = ((Number) refService.createRelease(examId,
                new PublicationRelease(null, "FULL-" + n, today, CoverageKind.FULL, "ALL", "Test"),
                new MockHttpServletRequest()).get("id")).longValue();

        Policy pol = policyService.createPolicy(new NewPolicy("P" + n, "Policy " + n), new MockHttpServletRequest());
        Draft created = policyService.createDraft(pol.id(), new NewDraft(null, null), new MockHttpServletRequest());
        long versionId = created.version().id();

        Configuration cfg = new Configuration(
                mode, authId, regId, "Test",
                dt("0"), dt("10"), dt("100"),
                MetricCode.PERCENTAGE, false, null, CreditRule.BOTH,
                new Rounding(4, RoundingMode.HALF_UP),
                new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new Component("INT", "Internal", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("30"), dt("1"), dt("12"), true, true),
                        new Component("EXT", "External", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("70"), dt("1"), dt("28"), true, true)
                ),
                List.of(
                        new Grade("O", "Outstanding", dt("10"), dt("80"), dt("100"), true, true, Outcome.PASS),
                        new Grade("A", "Very Good", dt("9"), dt("60"), dt("79.99"), true, true, Outcome.PASS),
                        new Grade("F", "Fail", dt("0"), dt("0"), dt("59.99"), true, true, Outcome.FAIL)
                ),
                List.of(),
                List.of(
                        new Metric(MetricCode.MARKS, true, true),
                        new Metric(MetricCode.GRADE, true, false)
                ),
                List.of(new CalculationRule(
                        MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, EvidenceStatus.VERIFIED, "Test additive",
                        new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of()))),
                List.of(
                        new ExceptionalStatus("AB", "Absent", StatusCategory.ABSENT),
                        new ExceptionalStatus("NA", "Not Applicable", StatusCategory.OTHER)
                ));
        Draft updated = policyService.updateDraft(versionId, new DraftPatch(created.version().version(), cfg, List.of()), new MockHttpServletRequest());
        Preview preview = impactService.preview(
                new ImpactCommand(Operation.GLOBAL, versionId, updated.version().version(),
                        List.of(new Selection(courseId, false, null)), null),
                new MockHttpServletRequest());
        impactService.activate(new ActivationCommand(preview.id(), updated.version().version(),
                preview.confirmationDigest(), true, "Init", "init-85-" + n), new MockHttpServletRequest());

        return new Fixture(
                n, collegeId, owner, curriculumId, semesterId, enrollmentId,
                theoryCsId, labCsId, unselectedElectiveCsId,
                scopeId, examId, relId, versionId);
    }

    private long insertSubjectAndCs(long collegeId, long curriculumId, long semesterId,
                                    String code, String unitType, String reqType, String credits, Long electiveGroupId) {
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,?)",
                collegeId, code, "Subj " + code, unitType);
        long subjectId = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,elective_group_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,?,?,?,?)
                """, collegeId, curriculumId, semesterId, subjectId, electiveGroupId, code, "Subj " + code, unitType, reqType, new java.math.BigDecimal(credits));
        return last("curriculum_subjects", collegeId);
    }
}
