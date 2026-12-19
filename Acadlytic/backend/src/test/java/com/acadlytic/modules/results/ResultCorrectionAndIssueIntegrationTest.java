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
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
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
import com.acadlytic.modules.results.dto.ResultValidationDtos.AcknowledgmentStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.CorrectionOperation;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.PartitionValidationHistoryView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationTriggerKind;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningAckResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningRevokeCommand;
import com.acadlytic.modules.results.service.ResultCorrectionAndIssueService;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine.ValidationRunResult;
import com.acadlytic.modules.results.service.ResultReferenceService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import javax.sql.DataSource;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultCorrectionAndIssueIntegrationTest {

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
    private ResultPolicyValidationEngine validationEngine;
    private ResultCorrectionAndIssueService correctionService;
    private ResultValidationOutboxService outboxService;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = new MySQLContainer<>("mysql:8.4.0")
                    .withDatabaseName("acadlytic_84_" + suffix)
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
            String schema = "acadlytic_84_" + suffix;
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
        validationEngine = runtime.getBean(ResultPolicyValidationEngine.class);
        correctionService = runtime.getBean(ResultCorrectionAndIssueService.class);
        outboxService = runtime.getBean(ResultValidationOutboxService.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
        if (container != null) container.stop();
    }

    @Test
    void superAdminAndCrossTenantDeniedWhileOwnerAndAdminAccessIssueListingAndHistory() throws Exception {
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();
        Fixture f = createFixture(Mode.IMPORT_OFFICIAL);
        long candId = stageAndConfirm(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "80", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("80"), "O", null)
        ));
        validationEngine.validateConfirmedPartition(f.collegeId(), candId, "PART-A", 1, 0, 1L, null, "1".repeat(64));

        // SUPER_ADMIN denied (403)
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(NULL,?,'h','Super','Admin','SUPER_ADMIN','ACTIVE',UTC_TIMESTAMP(6))
                """, "sa-" + f.seqTag() + "@test.local");
        long saId = jdbc.queryForObject("SELECT MAX(id) FROM users WHERE role = 'SUPER_ADMIN'", Long.class);
        AcadlyticUserPrincipal superAdmin = new AcadlyticUserPrincipal(saId, "sa-" + f.seqTag() + "@test.local", Role.SUPER_ADMIN, null);
        mvc.perform(get("/api/v1/college/results/validation/issues")
                        .session(new MockHttpSession())
                        .with(user(superAdmin)))
                .andExpect(status().isForbidden());

        // COLLEGE_OWNER & COLLEGE_ADMIN permitted (200)
        mvc.perform(get("/api/v1/college/results/validation/issues")
                        .param("candidateId", String.valueOf(candId))
                        .param("currentOnly", "true")
                        .session(new MockHttpSession())
                        .with(user(f.owner())))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/college/results/candidates/" + candId + "/partitions/PART-A/validation-history")
                        .session(new MockHttpSession())
                        .with(user(f.admin())))
                .andExpect(status().isOk());

        // Cross-tenant college owner cannot access candId (404)
        Fixture fOther = createFixture(Mode.IMPORT_OFFICIAL);
        mvc.perform(get("/api/v1/college/results/candidates/" + candId + "/partitions/PART-A/validation-history")
                        .session(new MockHttpSession())
                        .with(user(fOther.owner())))
                .andExpect(status().isNotFound());
    }

    @Test
    void individualCorrectionOperationsLineageIdempotencyStaleAndTargetValidation() throws Exception {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        CandidateDetail staged = stageAndConfirmDetail(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "120", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("120"), null, null),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), "O", dt("1.00"))
        ));
        long candId = staged.candidate().id();
        long candVer = staged.candidate().version();
        long extObsId = staged.observations().stream()
                .filter(o -> "EXT".equals(o.componentCode()) && f.theoryCsId() == o.curriculumSubjectId())
                .findFirst().orElseThrow().id();
        long ncObsId = staged.observations().stream()
                .filter(o -> f.nonCreditCsId() == o.curriculumSubjectId())
                .findFirst().orElseThrow().id();

        ValidationRunResult run1 = validationEngine.validateConfirmedPartition(
                f.collegeId(), candId, "PART-A", 1, 0, 1L, null, "a".repeat(64));

        // Seed readiness row to verify correction marks it STALE
        jdbc.update("""
                INSERT INTO result_partition_readiness (college_id, candidate_id, partition_key, candidate_revision,
                    correction_revision, request_generation, validation_run_id, policy_version_id, validation_digest,
                    dependency_digest, readiness_state, updated_at)
                VALUES (?, ?, 'PART-A', 1, 0, 1, ?, ?, ?, ?, 'READY_FOR_PROCESSING', UTC_TIMESTAMP(6))
                """, f.collegeId(), candId, run1.run().id(), f.policyVersionId(), run1.run().validationDigest(), "a".repeat(64));

        asUser(f.owner());

        // 1. REPLACE on EXT observation (120 -> 58)
        IndividualCorrectionCommand replaceCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 0, candVer, "idem-corr-1", "Fix typo 120->58",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "58", dt("58"), dt("70"), null, null, null, null, null);
        IndividualCorrectionResult r1 = correctionService.applyIndividualCorrection(candId, replaceCmd, new MockHttpServletRequest());
        assertThat(r1.revision().correctionRevision()).isEqualTo(1);
        assertThat(r1.revalidationOutbox().triggerKind()).isEqualTo(ValidationTriggerKind.CORRECTION_APPLIED);
        assertThat(jdbc.queryForObject(
                "SELECT readiness_state FROM result_partition_readiness WHERE college_id = ? AND candidate_id = ?",
                String.class, f.collegeId(), candId)).isEqualTo("STALE");

        // Same-key same-payload replay is idempotent
        IndividualCorrectionResult r1Replay = correctionService.applyIndividualCorrection(candId, replaceCmd, new MockHttpServletRequest());
        assertThat(r1Replay.revision().id()).isEqualTo(r1.revision().id());

        // Same-key different-payload rejected with RESULT_IDEMPOTENCY_CONFLICT
        IndividualCorrectionCommand conflictIdemCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 0, candVer, "idem-corr-1", "Different payload",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "59", dt("59"), dt("70"), null, null, null, null, null);
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, conflictIdemCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");

        // Stale expectedCorrectionRevision (0 instead of 1) rejected
        IndividualCorrectionCommand staleCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 0, candVer, "idem-stale-1", "Stale rev",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "59", dt("59"), dt("70"), null, null, null, null, null);
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, staleCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Correction revision mismatch");

        // 2. Repeated REPLACE on same observation links priorCorrectionEntryId & parentCorrectionRevision
        IndividualCorrectionCommand replaceAgainCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 1, candVer, "idem-corr-2", "Second adjustment 58->60",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "60", dt("60"), dt("70"), null, null, null, null, null);
        IndividualCorrectionResult r2 = correctionService.applyIndividualCorrection(candId, replaceAgainCmd, new MockHttpServletRequest());
        assertThat(r2.revision().correctionRevision()).isEqualTo(2);
        assertThat(r2.revision().parentCorrectionRevision()).isEqualTo(1);
        assertThat(r2.entry().priorCorrectionEntryId()).isEqualTo(r1.entry().id());

        // 3. ADD missing lab INT observation (unauthorized unselected elective rejected first)
        IndividualCorrectionCommand unauthTargetCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 2, candVer, "idem-unauth-1", "Try unselected elective",
                CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                f.unselectedElectiveCsId(), "EL2-" + f.seqTag(), "INT", MetricCode.MARKS,
                "20", dt("20"), dt("30"), null, null, null, null, null);
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, unauthTargetCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("historical allocation");

        // Duplicate ADD for active target rejected (OBS-84-02)
        IndividualCorrectionCommand dupAddCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 2, candVer, "idem-dup-add", "Duplicate add",
                CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                "25", dt("25"), dt("30"), null, null, null, null, null);
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, dupAddCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("already exists");

        // Incompatible component code rejected (OBS-84-02)
        IndividualCorrectionCommand badCompCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 2, candVer, "idem-bad-comp", "Bad component",
                CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "BOGUS", MetricCode.MARKS,
                "22", dt("22"), dt("30"), null, null, null, null, null);
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, badCompCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not defined in pinned policy");

        IndividualCorrectionResult r3 = correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 2, candVer, "idem-corr-3", "Add missing lab INT",
                CorrectionOperation.ADD, null, null, null, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "INT", MetricCode.MARKS,
                "22", dt("22"), dt("30"), null, null, null, null, null), new MockHttpServletRequest());
        assertThat(r3.revision().correctionRevision()).isEqualTo(3);

        // OBS-84-01: Subsequently REPLACE and then EXCLUDE the ADD-created effective observation using effectiveObservationKey (no originalObservationId)
        String addedKey = r3.entry().effectiveObservationKey();
        IndividualCorrectionResult r3Replace = correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 3, candVer, "idem-corr-3b", "Adjust added lab INT 22->25",
                CorrectionOperation.REPLACE, null, null, addedKey, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "INT", MetricCode.MARKS,
                "25", dt("25"), dt("30"), null, null, null, null, null), new MockHttpServletRequest());
        assertThat(r3Replace.entry().priorCorrectionEntryId()).isEqualTo(r3.entry().id());

        // CONFLICT_RECONCILE without conflict/duplicate evidence rejected (OBS-84-02)
        IndividualCorrectionCommand noConflictCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 4, candVer, "idem-noconf", "No conflict",
                CorrectionOperation.CONFLICT_RECONCILE, ncObsId, null, null, ObservationScope.COMPONENT,
                f.nonCreditCsId(), "NC" + f.seqTag(), "EXT", MetricCode.MARKS,
                "20", dt("20"), dt("70"), "O", null, dt("0"), dt("0"), dt("0"));
        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, noConflictCmd, new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("active conflict or duplicate");

        // EXCLUDE both original NC observation and ADD-created lab INT observation
        IndividualCorrectionResult r4 = correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 4, candVer, "idem-corr-4", "Exclude NC entry",
                CorrectionOperation.EXCLUDE, ncObsId, null, null, ObservationScope.COMPONENT,
                f.nonCreditCsId(), "NC" + f.seqTag(), "EXT", MetricCode.MARKS,
                null, null, null, null, null, null, null, null), new MockHttpServletRequest());
        assertThat(r4.revision().correctionRevision()).isEqualTo(5);

        IndividualCorrectionResult r5 = correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 5, candVer, "idem-corr-5", "Exclude previously ADDed lab INT",
                CorrectionOperation.EXCLUDE, null, null, addedKey, ObservationScope.COMPONENT,
                f.labCsId(), "LB" + f.seqTag(), "INT", MetricCode.MARKS,
                null, null, null, null, null, null, null, null), new MockHttpServletRequest());
        assertThat(r5.revision().correctionRevision()).isEqualTo(6);

        EffectiveObservationView excludedView = r5.effectiveObservations().stream()
                .filter(v -> ("OBS:" + ncObsId).equals(v.effectiveObservationKey()))
                .findFirst().orElseThrow();
        assertThat(excludedView.excluded()).isTrue();
        assertThat(excludedView.originalObservationId()).isEqualTo(ncObsId);
        EffectiveObservationView excludedAddedView = r5.effectiveObservations().stream()
                .filter(v -> addedKey.equals(v.effectiveObservationKey()))
                .findFirst().orElseThrow();
        assertThat(excludedAddedView.excluded()).isTrue();
        assertThat(excludedAddedView.originalObservationId()).isNull();

        // Original V21 observation row remains 100% immutable ("120" untouched)
        assertThat(jdbc.queryForObject(
                "SELECT raw_token FROM result_observation WHERE id = ?", String.class, extObsId)).isEqualTo("120");

        // Blank reason fails Bean Validation (400) via MockMvc
        IndividualCorrectionCommand blankReasonCmd = new IndividualCorrectionCommand(
                "PART-A", 1, 6, candVer, "idem-blank", "   ",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "61", dt("61"), dt("70"), null, null, null, null, null);
        mvc.perform(post("/api/v1/college/results/candidates/" + candId + "/corrections")
                        .session(new MockHttpSession())
                        .with(csrf())
                        .with(user(f.owner()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(blankReasonCmd)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void warningAcknowledgmentRevocationReAcknowledgmentAndBlockingBypassRejection() {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        long candId = stageAndConfirm(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), "O", dt("1.00"))
        ));
        ValidationRunResult run = validationEngine.validateConfirmedPartition(
                f.collegeId(), candId, "PART-A", 1, 0, 1L, null, "w".repeat(64));

        ValidationIssueView warnIssue = run.issues().stream()
                .filter(i -> i.severity() == ValidationIssueSeverity.WARNING && i.warningFingerprint() != null)
                .findFirst().orElseThrow();
        ValidationIssueView blockingIssue = run.issues().stream()
                .filter(i -> i.severity() == ValidationIssueSeverity.BLOCKING)
                .findFirst().orElseThrow();

        asUser(f.admin());

        // BLOCKING issue cannot be acknowledged (404/409 — no warningFingerprint or rejected)
        assertThatThrownBy(() -> correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", "0".repeat(64), run.run().id(), "idem-blk", "Try bypass"), new MockHttpServletRequest()))
                .isInstanceOf(AppException.class);

        // Acknowledge warning
        WarningAckResult ack1 = correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", warnIssue.warningFingerprint(), run.run().id(), "idem-ack-1", "Verified non-credit seminar"),
                new MockHttpServletRequest());
        assertThat(ack1.acknowledgment().status()).isEqualTo(AcknowledgmentStatus.ACTIVE);
        assertThat(ack1.revalidationOutbox().triggerKind()).isEqualTo(ValidationTriggerKind.MANUAL_REVALIDATION);

        // Issue listing shows activeAcknowledgment & currentRun=true
        Page<ValidationIssueDetailView> page = correctionService.listValidationIssues(
                candId, "PART-A", ValidationIssueSeverity.WARNING, null, true, 0, 20);
        assertThat(page.items()).isNotEmpty();
        assertThat(page.items().getFirst().currentRun()).isTrue();
        assertThat(page.items().getFirst().activeAcknowledgment()).isNotNull();

        // Revoke acknowledgment
        WarningAckResult rev = correctionService.revokeWarningAcknowledgment(
                candId, ack1.acknowledgment().id(),
                new WarningRevokeCommand("PART-A", warnIssue.warningFingerprint(),
                        ack1.acknowledgment().version(), "idem-rev-1", "Re-checking credits"),
                new MockHttpServletRequest());
        assertThat(rev.acknowledgment().status()).isEqualTo(AcknowledgmentStatus.REVOKED);

        // Re-acknowledge creates new append-only row while preserving full history
        WarningAckResult ack2 = correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", warnIssue.warningFingerprint(), run.run().id(), "idem-ack-2", "Re-approved by Dean"),
                new MockHttpServletRequest());
        assertThat(ack2.acknowledgment().id()).isNotEqualTo(ack1.acknowledgment().id());

        PartitionValidationHistoryView history = correctionService.getPartitionHistory(candId, "PART-A");
        assertThat(history.acknowledgments()).hasSize(2);
    }

    @Test
    void obs84_staleValidationRunRejectionRevokeIdempotencyConflictReconcileAndAtomicRollback() {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        CandidateDetail staged = stageAndConfirmDetail(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), "O", dt("1.00"))
        ));
        long candId = staged.candidate().id();
        long candVer = staged.candidate().version();
        long dupObsId = staged.observations().getFirst().id();

        ValidationRunResult run1 = validationEngine.validateConfirmedPartition(
                f.collegeId(), candId, "PART-A", 1, 0, 1L, null, "x".repeat(64));
        ValidationRunResult run2 = validationEngine.validateConfirmedPartition(
                f.collegeId(), candId, "PART-A", 1, 0, 2L, null, "x".repeat(64));

        ValidationIssueView warnRun1 = run1.issues().stream()
                .filter(i -> i.severity() == ValidationIssueSeverity.WARNING && i.warningFingerprint() != null)
                .findFirst().orElseThrow();

        asUser(f.owner());

        // OBS-84-03: Acknowledging against superseded run1 when run2 exists is rejected (RESULT_VALIDATION_RUN_STALE)
        assertThatThrownBy(() -> correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", warnRun1.warningFingerprint(), run1.run().id(), "idem-stale-run", "Old run"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("superseded");

        // Acknowledge against latest run2, then test revoke same-key replay vs conflicting payload
        WarningAckResult ack = correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", warnRun1.warningFingerprint(), run2.run().id(), "idem-ack-latest", "Latest run ack"),
                new MockHttpServletRequest());
        WarningRevokeCommand revCmd = new WarningRevokeCommand(
                "PART-A", warnRun1.warningFingerprint(), ack.acknowledgment().version(), "idem-rev-idemp", "Revoke once");
        WarningAckResult rev1 = correctionService.revokeWarningAcknowledgment(
                candId, ack.acknowledgment().id(), revCmd, new MockHttpServletRequest());
        WarningAckResult revReplay = correctionService.revokeWarningAcknowledgment(
                candId, ack.acknowledgment().id(), revCmd, new MockHttpServletRequest());
        assertThat(revReplay.acknowledgment().id()).isEqualTo(rev1.acknowledgment().id());

        assertThatThrownBy(() -> correctionService.revokeWarningAcknowledgment(
                candId, ack.acknowledgment().id(),
                new WarningRevokeCommand("PART-A", warnRun1.warningFingerprint(),
                        ack.acknowledgment().version(), "idem-rev-idemp", "Different reason"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");

        // OBS-84-02: CONFLICT_RECONCILE succeeds when DUP_WITHIN_PARTITION_CONFLICT exists
        IndividualCorrectionResult reconciled = correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 0, candVer, "idem-reconcile-ok", "Reconcile within-partition conflict",
                CorrectionOperation.CONFLICT_RECONCILE, dupObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                "24", dt("24"), dt("30"), null, null, null, null, null), new MockHttpServletRequest());
        assertThat(reconciled.revision().correctionRevision()).isEqualTo(1);

        // OBS-84-04: Atomic rollback when outbox enqueue fails (pre-seed conflicting outbox key "corr:idem-rb-1")
        jdbc.update("""
                INSERT INTO result_partition_readiness (college_id, candidate_id, partition_key, candidate_revision,
                    correction_revision, request_generation, validation_run_id, policy_version_id, validation_digest,
                    dependency_digest, readiness_state, updated_at)
                VALUES (?, ?, 'PART-A', 1, 1, 2, ?, ?, ?, ?, 'READY_FOR_PROCESSING', UTC_TIMESTAMP(6))
                """, f.collegeId(), candId, run2.run().id(), f.policyVersionId(), run2.run().validationDigest(), "x".repeat(64));

        outboxService.enqueue(f.collegeId(), new com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationEnqueueCommand(
                candId, 1, 1, "PART-A", ValidationTriggerKind.MANUAL_REVALIDATION, "z".repeat(64),
                "corr:idem-rb-1", f.owner().getUserId()));

        int revCountBefore = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), candId);

        assertThatThrownBy(() -> correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 1, candVer, "idem-rb-1", "Should roll back on outbox conflict",
                CorrectionOperation.REPLACE, dupObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "INT", MetricCode.MARKS,
                "25", dt("25"), dt("30"), null, null, null, null, null), new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");

        // Verify full rollback: no partial revision persisted, readiness NOT marked STALE
        int revCountAfter = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_correction_revision WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), candId);
        assertThat(revCountAfter).isEqualTo(revCountBefore);
        assertThat(jdbc.queryForObject(
                "SELECT readiness_state FROM result_partition_readiness WHERE college_id = ? AND candidate_id = ?",
                String.class, f.collegeId(), candId)).isEqualTo("READY_FOR_PROCESSING");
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
            RawValueType rawType, ValueDisposition disp, DecimalText normDec, String grade, DecimalText earned) {
        ObservationScope scope = componentCode == null ? ObservationScope.SUBJECT : ObservationScope.COMPONENT;
        return new ObservationInput(
                partitionKey, scope, unitType, curriculumSubjectId, subjectCode,
                componentCode, metricCode, "manual:" + nextSeq(), rawToken, rawType, disp,
                normDec, null, grade, earned != null ? dt("0") : null, earned, null,
                null, subjectCode + ":" + (componentCode == null ? "SUBJECT" : componentCode));
    }

    private CandidateDetail stageAndConfirmDetail(Fixture f, List<ObservationInput> observations) {
        asUser(f.owner());
        SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL, "ref-" + nextSeq(), null, null, null,
                "v1", "map-" + nextSeq(), RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                new MockHttpServletRequest());
        AcademicContextInput ctx = new AcademicContextInput(
                f.enrollmentId(), f.examContextId(), f.releaseId(), f.authorityScopeId(),
                null, null, "REG-1",
                List.of(f.theoryCsId(), f.labCsId(), f.nonCreditCsId()),
                null, null);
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

    private long stageAndConfirm(Fixture f, List<ObservationInput> observations) {
        return stageAndConfirmDetail(f, observations).candidate().id();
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
            AcadlyticUserPrincipal admin,
            long curriculumId,
            long semesterId,
            long enrollmentId,
            long theoryCsId,
            long labCsId,
            long nonCreditCsId,
            long unselectedElectiveCsId,
            long authorityScopeId,
            long examContextId,
            long releaseId,
            long policyVersionId) {}

    private Fixture createFixture(Mode mode) {
        int n = nextSeq();
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Col84 " + n, "C84-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','84','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner84-" + n + "@test.local");
        long ownerId = last("users", collegeId);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Admin','84','COLLEGE_ADMIN','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "admin84-" + n + "@test.local");
        long adminId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(ownerId, "owner84-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);
        AcadlyticUserPrincipal admin = new AcadlyticUserPrincipal(adminId, "admin84-" + n + "@test.local", Role.COLLEGE_ADMIN, collegeId);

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
        long nonCreditCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "NC" + n, "SEMINAR", "NON_CREDIT", "0.00", null);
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
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0084" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, ayId);
        long semEnrId = last("student_semester_enrollments", collegeId);

        for (long csId : List.of(theoryCsId, labCsId, nonCreditCsId)) {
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

        List<CalculationRule> rules = (mode == Mode.IMPORT_OFFICIAL)
                ? List.of()
                : List.of(new CalculationRule(
                        MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, EvidenceStatus.VERIFIED, "Test additive",
                        new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of())));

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
                        new Metric(MetricCode.MARKS, true, mode != Mode.IMPORT_OFFICIAL),
                        new Metric(MetricCode.GRADE, true, false)
                ),
                rules,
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
                preview.confirmationDigest(), true, "Init", "init-84-" + n), new MockHttpServletRequest());

        return new Fixture(
                n, collegeId, owner, admin, curriculumId, semesterId, enrollmentId,
                theoryCsId, labCsId, nonCreditCsId, unselectedElectiveCsId,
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
