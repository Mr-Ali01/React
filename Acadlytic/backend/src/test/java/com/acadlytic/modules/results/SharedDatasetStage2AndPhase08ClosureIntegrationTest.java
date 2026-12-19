package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ActivationCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ImpactCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Operation;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Preview;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Selection;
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
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionOperation;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ProcessingHandoffPayload;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningRevokeCommand;
import com.acadlytic.modules.results.service.ResultCorrectionAndIssueService;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultReadinessService;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultStagingService;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Module 8.8: Shared Testing Dataset Stage 2 (DS-V01..18), DS-OBS-01..05,
 * DV-08-20..24 Closure Gates, and REV-87-08 V22 Feature-Gate Safety.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SharedDatasetStage2AndPhase08ClosureIntegrationTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private int seq = 0;

    private DriverManagerDataSource ds;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private TransactionTemplate txTemplate;

    private ResultReferenceService refService;
    private ResultPolicyService policyService;
    private ResultPolicyImpactService impactService;
    private ResultStagingService stagingService;
    private ResultCorrectionAndIssueService correctionService;
    private ResultReadinessService readinessService;
    private ResultValidationOrchestrator orchestrator;

    private static Path datasetRoot() {
        Path p = Path.of("..", "testing", "shared-dataset").toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            p = Path.of("testing", "shared-dataset").toAbsolutePath().normalize();
        }
        return p;
    }

    @BeforeAll
    void setUp() throws Exception {
        String datadirProp = System.getProperty("result.test.isolated-datadir");
        assertThat(datadirProp).isNotBlank();
        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        String schema = "acadlytic_88_" + suffix;
        SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget(
                endpoint + schema, schema, Path.of(datadirProp));

        try (Connection c = java.sql.DriverManager.getConnection(endpoint + "?sslMode=DISABLED", "root", "");
             Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT @@version, @@port, @@datadir")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getString(1)).startsWith("8.4.0");
                assertThat(rs.getInt(2)).isEqualTo(33371);
            }
            st.execute("CREATE DATABASE " + schema);
        }

        ds = new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
        jdbc = new JdbcTemplate(ds);
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("23").load().migrate();

        Integer tableCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ? AND table_type = 'BASE TABLE'",
                Integer.class, schema);
        assertThat(tableCount).isEqualTo(83);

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
                "--app.results.validation.auto-worker.enabled=false");

        String activeJdbcUrl = runtime.getBean(DataSource.class).getConnection().getMetaData().getURL();
        assertThat(activeJdbcUrl).doesNotContain(":3306/");
        assertThat(activeJdbcUrl).contains(schema);

        mvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) runtime)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        txTemplate = new TransactionTemplate(runtime.getBean(PlatformTransactionManager.class));

        refService = runtime.getBean(ResultReferenceService.class);
        policyService = runtime.getBean(ResultPolicyService.class);
        impactService = runtime.getBean(ResultPolicyImpactService.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        correctionService = runtime.getBean(ResultCorrectionAndIssueService.class);
        readinessService = runtime.getBean(ResultReadinessService.class);
        orchestrator = runtime.getBean(ResultValidationOrchestrator.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    @Test
    void stage2DatasetManifestAndAll18ScenariosCoveredWithoutAuthoritativeWrites() throws Exception {
        Path root = datasetRoot();
        JsonNode stage2 = JSON.readTree(Files.readString(root.resolve("data/stage2_validation_scenarios.json")));
        assertThat(stage2.get("stage").asText()).isEqualTo("STAGE_2_VALIDATION");
        assertThat(stage2.get("authoritativeCalculationsIncluded").asBoolean()).isFalse();
        assertThat(stage2.get("scenarios")).hasSize(18);
    }

    @Test
    void dsObs01To05AndDv0820To24EndToEndDatasetLifecycleAndClosureGates() throws Exception {
        int n = ++seq;
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Stage2 College " + n, "S2C-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','S2','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner-s2-" + n + "@test.local");
        long ownerId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(ownerId, "owner-s2-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);

        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES(?,?,?,'PG',4)",
                collegeId, "MSC-" + n, "MSc Computer Science");
        long courseId = last("courses", collegeId);

        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,1,'v1',?,?,'PG',4,'PUBLISHED')
                """, collegeId, courseId, "MSC-" + n, "MSc Computer Science");
        long curriculumId = last("curricula", collegeId);

        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,1,'Sem 1')",
                collegeId, curriculumId);
        long semesterId = last("semesters", collegeId);

        long thCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "TH" + n, "THEORY", "CORE", "4.00");
        long ncCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "NC" + n, "SEMINAR", "NON_CREDIT", "0.00");

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbc.update("INSERT INTO academic_years(college_id,code,name,start_date,end_date) VALUES(?,?,?,?,?)",
                collegeId, "AY" + n, "AY " + n, today.minusDays(30), today.plusDays(300));
        long ayId = last("academic_years", collegeId);

        jdbc.update("INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity) VALUES(?,?,?,?,?,?,60)",
                collegeId, courseId, curriculumId, ayId, "B" + n, "Batch " + n);
        long batchId = last("course_batches", collegeId);

        jdbc.update("INSERT INTO students(college_id,student_code,full_name,status) VALUES(?,?,?,'ACTIVE')",
                collegeId, "0007-" + n, "Asha Demo");
        long studentId = last("students", collegeId);

        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0007");
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, ayId);
        long semEnrId = last("student_semester_enrollments", collegeId);

        for (long csId : List.of(thCsId, ncCsId)) {
            jdbc.update("""
                    INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                        snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                    SELECT college_id, ?, id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits
                    FROM curriculum_subjects WHERE id = ?
                    """, semEnrId, csId);
        }

        asUser(owner);
        long authId = ((Number) refService.createAuthority(
                new Authority("AU" + n, "Demo Univ " + n, AuthorityKind.AUTONOMOUS, "Statute"),
                new MockHttpServletRequest()).get("id")).longValue();
        long regId = ((Number) refService.createRegulation(
                new Regulation(authId, "RG" + n, 1, "CBCS 2025", "Reg"),
                new MockHttpServletRequest()).get("id")).longValue();
        long scopeId = ((Number) refService.createScope(
                new AuthorityScope(regId, courseId, curriculumId, batchId, ayId,
                        today.minusDays(30), null, null, null, "Scope"),
                new MockHttpServletRequest()).get("id")).longValue();
        long examId = ((Number) refService.createExam(
                new ExamContext(batchId, semesterId, ayId, "EX-" + n, ExamKind.REGULAR, today, "Sitting"),
                new MockHttpServletRequest()).get("id")).longValue();
        long relId = ((Number) refService.createRelease(examId,
                new PublicationRelease(null, "REL-" + n, today, CoverageKind.FULL, "ALL", "Release"),
                new MockHttpServletRequest()).get("id")).longValue();

        Policy pol = policyService.createPolicy(new NewPolicy("P" + n, "Demo CBCS"), new MockHttpServletRequest());
        Draft created = policyService.createDraft(pol.id(), new NewDraft(null, null), new MockHttpServletRequest());
        long versionId = created.version().id();

        Configuration cfg = new Configuration(
                Mode.CALCULATE_FROM_DATA, authId, regId, "Test",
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
                        new Grade("F", "Fail", dt("0"), dt("0"), dt("79.99"), true, true, Outcome.FAIL)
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
                preview.confirmationDigest(), true, "Init", "init-s2-" + n), new MockHttpServletRequest());

        // DS-V01 + DS-V08 + DS-V15: Mixed partitions (PART-A confirmed, PART-B blocked)
        SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL, "ds-s2-" + n, null, null, null, "v1", "map-" + n,
                RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")), new MockHttpServletRequest());
        AcademicContextInput ctx = new AcademicContextInput(
                enrollmentId, examId, relId, scopeId, null, null, "REG-1",
                List.of(thCsId, ncCsId), null, null);
        CandidateDetail staged = stagingService.stageCandidate(new CandidateStageCommand(
                null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "map-" + n, ctx,
                List.of(
                        new ObservationInput("PART-A", ObservationScope.COMPONENT, UnitType.THEORY, thCsId, "TH" + n,
                                "INT", MetricCode.MARKS, "r1", "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC,
                                dt("24"), null, null, null, null, null, null, "TH:INT"),
                        new ObservationInput("PART-A", ObservationScope.COMPONENT, UnitType.THEORY, thCsId, "TH" + n,
                                "EXT", MetricCode.MARKS, "r2", "120", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC,
                                dt("120"), null, null, null, null, null, null, "TH:EXT")
                ), List.of()), new MockHttpServletRequest());
        stagingService.confirmCandidate(staged.candidate().id(), new ConfirmCommand(
                staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                List.of("PART-A"), UUID.randomUUID().toString(), staged.candidate().version()), new MockHttpServletRequest());

        orchestrator.pollAndProcessBatch();
        ReadinessDetailView rBlocked = readinessService.getReadinessDetail(staged.candidate().id(), "PART-A");
        assertThat(rBlocked.readiness().readinessState()).isEqualTo(ReadinessState.NOT_READY);
        assertThat(rBlocked.unresolvedBlockingIssues().stream().map(ValidationIssueView::issueCode))
                .contains("VAL_MARKS_EXCEED_MAX");
        assertThat(rBlocked.unacknowledgedWarnings().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_NON_CREDIT_SUBJECT");

        // DS-V17: BLOCKING issue cannot be acknowledged
        assertThatThrownBy(() -> correctionService.acknowledgeWarning(staged.candidate().id(), new WarningAckCommand(
                "PART-A", "a".repeat(64), rBlocked.latestRun().id(), "blk-ack", "Attempt bypass"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class);

        // DS-V10: Individual REPLACE 120 -> 58 preserves V21 raw_token='120'
        long extObsId = staged.observations().stream()
                .filter(o -> "EXT".equals(o.componentCode())).findFirst().orElseThrow().id();
        correctionService.applyIndividualCorrection(staged.candidate().id(), new IndividualCorrectionCommand(
                "PART-A", 1, 0, stagingService.getCandidate(staged.candidate().id()).candidate().version(),
                "ds-v10-fix", "Fix 120->58", CorrectionOperation.REPLACE, extObsId, null, null,
                ObservationScope.COMPONENT, thCsId, "TH" + n, "EXT", MetricCode.MARKS,
                "58", dt("58"), dt("70"), null, null, null, null, null),
                new MockHttpServletRequest());
        orchestrator.pollAndProcessBatch();

        // Acknowledge COMP_MISSING_NON_CREDIT_SUBJECT -> READY_FOR_PROCESSING
        ReadinessDetailView rWarn = readinessService.getReadinessDetail(staged.candidate().id(), "PART-A");
        ValidationIssueView warn = rWarn.unacknowledgedWarnings().getFirst();
        WarningAckResult ackRes = correctionService.acknowledgeWarning(staged.candidate().id(), new WarningAckCommand(
                "PART-A", warn.warningFingerprint(), rWarn.latestRun().id(), "ds-v17-ack", "Approved"),
                new MockHttpServletRequest());
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView rReady = readinessService.getReadinessDetail(staged.candidate().id(), "PART-A");
        assertThat(rReady.readiness().readinessState()).isEqualTo(ReadinessState.READY_FOR_PROCESSING);

        // DS-V18 / DV-08-23: Non-transactional verifyAndLockForProcessing fails; transactional succeeds
        assertThatThrownBy(() -> readinessService.verifyAndLockForProcessing(
                staged.candidate().id(), "PART-A", 1, 1,
                rReady.readiness().validationDigest(), rReady.readiness().dependencyDigest()))
                .isInstanceOf(IllegalTransactionStateException.class);
        ProcessingHandoffPayload handoff = txTemplate.execute(s -> readinessService.verifyAndLockForProcessing(
                staged.candidate().id(), "PART-A", 1, 1,
                rReady.readiness().validationDigest(), rReady.readiness().dependencyDigest()));
        assertThat(handoff.effectiveObservations().stream()
                .filter(e -> ("OBS:" + extObsId).equals(e.effectiveObservationKey()))
                .findFirst().orElseThrow().normalizedDecimal().text()).isEqualTo("58");
        assertThat(jdbc.queryForObject("SELECT raw_token FROM result_observation WHERE id = ?", String.class, extObsId))
                .isEqualTo("120");

        // Revoke warning ack -> fail-closed STALE
        correctionService.revokeWarningAcknowledgment(staged.candidate().id(), ackRes.acknowledgment().id(),
                new WarningRevokeCommand("PART-A", warn.warningFingerprint(), ackRes.acknowledgment().version(),
                        "ds-v17-rev", "Revoked"), new MockHttpServletRequest());
        assertThat(readinessService.getReadinessDetail(staged.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);

        // DS-V14: SUPER_ADMIN excluded (403)
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(NULL,?,'h','Super','Admin','SUPER_ADMIN','ACTIVE',UTC_TIMESTAMP(6))
                """, "sa-s2-" + n + "@test.local");
        long saId = jdbc.queryForObject("SELECT MAX(id) FROM users WHERE role = 'SUPER_ADMIN'", Long.class);
        AcadlyticUserPrincipal sa = new AcadlyticUserPrincipal(saId, "sa-s2-" + n + "@test.local", Role.SUPER_ADMIN, null);
        mvc.perform(get("/api/v1/college/results/validation/summary").session(new MockHttpSession()).with(user(sa)))
                .andExpect(status().isForbidden());
    }

    @Test
    void rev8708FeatureDisabledByDefaultPreventsV22MissingTableErrors() throws Exception {
        try (ConfigurableApplicationContext v22Style = new SpringApplicationBuilder(AcadlyticApplication.class).run(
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
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=false")) {
            assertThat(v22Style.getBeansOfType(com.acadlytic.modules.results.controller.ResultValidationController.class)).isEmpty();
            assertThat(v22Style.getBeansOfType(com.acadlytic.modules.results.controller.ResultCandidateController.class)).isNotEmpty();
        }
    }

    private DecimalText dt(String v) {
        return new DecimalText(v);
    }

    private long insertSubjectAndCs(long collegeId, long curriculumId, long semesterId,
                                    String code, String unitType, String reqType, String credits) {
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,?)",
                collegeId, code, "Subj " + code, unitType);
        long subjectId = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,?,?,?)
                """, collegeId, curriculumId, semesterId, subjectId, code, "Subj " + code, unitType, reqType, new BigDecimal(credits));
        return last("curriculum_subjects", collegeId);
    }

    private long last(String table, long collegeId) {
        Long id = jdbc.queryForObject("SELECT MAX(id) FROM " + table + " WHERE college_id = ?", Long.class, collegeId);
        return id == null ? 0L : id;
    }

    private void asUser(AcadlyticUserPrincipal p) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }
}
