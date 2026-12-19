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
import com.acadlytic.modules.results.dto.ResultValidationDtos.DiscoveryResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.IndividualCorrectionCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ProcessingHandoffPayload;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateResult;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView;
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
import com.acadlytic.modules.results.service.ResultValidationOutboxService;
import com.acadlytic.security.AcadlyticUserPrincipal;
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
class ResultValidationOrchestrationAndReadinessIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private int seq = 0;
    private MySQLContainer<?> container;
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
    private ResultValidationOutboxService outboxService;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = new MySQLContainer<>("mysql:8.4.0")
                    .withDatabaseName("acadlytic_86_" + suffix)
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
            String schema = "acadlytic_86_" + suffix;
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

        refService = runtime.getBean(ResultReferenceService.class);
        policyService = runtime.getBean(ResultPolicyService.class);
        impactService = runtime.getBean(ResultPolicyImpactService.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        correctionService = runtime.getBean(ResultCorrectionAndIssueService.class);
        readinessService = runtime.getBean(ResultReadinessService.class);
        orchestrator = runtime.getBean(ResultValidationOrchestrator.class);
        outboxService = runtime.getBean(ResultValidationOutboxService.class);
        txTemplate = new TransactionTemplate(runtime.getBean(PlatformTransactionManager.class));
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
        if (container != null) container.stop();
    }

    @Test
    void postConfirmationOutboxHookEffectiveRevalidationReadinessGatesAndPhase09VerifyAndLock() throws Exception {
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA, false);

        // 1. Confirmation automatically enqueues STAGING_CONFIRMED outbox (no duplicate on replay);
        //    omitting non-credit subject triggers COMP_MISSING_NON_CREDIT_SUBJECT (ACK_REQUIRED)
        CandidateDetail staged = stageAndConfirmDetail(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "120", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("120"), null, null)
        ));
        long candId = staged.candidate().id();
        long extObsId = staged.observations().stream()
                .filter(o -> f.theoryCsId() == o.curriculumSubjectId() && "EXT".equals(o.componentCode()))
                .findFirst().orElseThrow().id();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_validation_outbox WHERE college_id = ? AND candidate_id = ? AND trigger_kind = 'STAGING_CONFIRMED'",
                Integer.class, f.collegeId(), candId)).isEqualTo(1);

        // 2. Worker processes outbox -> detects EXT=120 blocking + NON_CREDIT ACK_REQUIRED warning -> NOT_READY
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView r1 = readinessService.getReadinessDetail(candId, "PART-A");
        assertThat(r1.readiness().readinessState()).isEqualTo(ReadinessState.NOT_READY);
        assertThat(r1.unresolvedBlockingIssues()).isNotEmpty();
        assertThat(r1.unacknowledgedWarnings()).hasSize(1);

        // Phase 09 verifyAndLockForProcessing MUST reject non-transactional calls (Propagation.MANDATORY)
        assertThatThrownBy(() -> readinessService.verifyAndLockForProcessing(
                candId, "PART-A", 1, 0, r1.readiness().validationDigest(), r1.readiness().dependencyDigest()))
                .isInstanceOf(IllegalTransactionStateException.class);

        // Phase 09 verifyAndLockForProcessing MUST reject NOT_READY inside transaction
        assertThatThrownBy(() -> txTemplate.execute(s -> readinessService.verifyAndLockForProcessing(
                candId, "PART-A", 1, 0, r1.readiness().validationDigest(), r1.readiness().dependencyDigest())))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not READY_FOR_PROCESSING");

        // 3. Apply REPLACE (120 -> 58) -> immediately marks readiness STALE (DV-08-13) & enqueues CORRECTION_APPLIED
        asUser(f.owner());
        correctionService.applyIndividualCorrection(candId, new IndividualCorrectionCommand(
                "PART-A", 1, 0, staged.candidate().version(), "idem-86-fix", "Fix 120->58",
                CorrectionOperation.REPLACE, extObsId, null, null, ObservationScope.COMPONENT,
                f.theoryCsId(), "TH" + f.seqTag(), "EXT", MetricCode.MARKS,
                "58", dt("58"), dt("70"), null, null, null, null, null), new MockHttpServletRequest());
        assertThat(readinessService.getReadinessDetail(candId, "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);

        // Worker processes CORRECTION_APPLIED -> 0 blocking issues, but ACK_REQUIRED warning still unacknowledged -> NOT_READY
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView r2 = readinessService.getReadinessDetail(candId, "PART-A");
        assertThat(r2.readiness().readinessState()).isEqualTo(ReadinessState.NOT_READY);
        assertThat(r2.unresolvedBlockingIssues()).isEmpty();
        assertThat(r2.unacknowledgedWarnings()).hasSize(1);

        // 4. Acknowledge warning & process revalidation -> READY_FOR_PROCESSING (DV-08-14)
        ValidationIssueView warn = r2.unacknowledgedWarnings().getFirst();
        WarningAckResult ack = correctionService.acknowledgeWarning(candId, new WarningAckCommand(
                "PART-A", warn.warningFingerprint(), r2.latestRun().id(), "idem-86-ack", "Dean approved"),
                new MockHttpServletRequest());
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView r3 = readinessService.getReadinessDetail(candId, "PART-A");
        assertThat(r3.readiness().readinessState()).isEqualTo(ReadinessState.READY_FOR_PROCESSING);
        assertThat(r3.readiness().correctionRevision()).isEqualTo(1);

        // 5. Phase 09 verifyAndLockForProcessing SUCCEEDS inside caller transaction and returns immutable effective observations (58, not 120)
        ProcessingHandoffPayload handoff = txTemplate.execute(s -> readinessService.verifyAndLockForProcessing(
                candId, "PART-A", 1, 1,
                r3.readiness().validationDigest(), r3.readiness().dependencyDigest()));
        assertThat(handoff.effectiveObservations().stream()
                .filter(e -> ("OBS:" + extObsId).equals(e.effectiveObservationKey()))
                .findFirst().orElseThrow().normalizedDecimal().text()).isEqualTo("58");
        // V21 original observation remains untouched ("120")
        assertThat(jdbc.queryForObject(
                "SELECT raw_token FROM result_observation WHERE id = ?", String.class, extObsId)).isEqualTo("120");

        // 6. Revoking acknowledgment immediately marks readiness STALE (fail-closed before worker runs) and verifyAndLockForProcessing rejects
        correctionService.revokeWarningAcknowledgment(candId, ack.acknowledgment().id(),
                new WarningRevokeCommand("PART-A", warn.warningFingerprint(), ack.acknowledgment().version(),
                        "idem-86-rev", "Revoked for audit"),
                new MockHttpServletRequest());
        assertThat(readinessService.getReadinessDetail(candId, "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);
        assertThatThrownBy(() -> txTemplate.execute(s -> readinessService.verifyAndLockForProcessing(
                candId, "PART-A", 1, 1, r3.readiness().validationDigest(), r3.readiness().dependencyDigest())))
                .isInstanceOf(AppException.class);
    }

    @Test
    void dependentPeerInvalidationAggregateOfficialMetricsDiscoveryAndRbac() throws Exception {
        // DV-08-09: IMPORT_OFFICIAL with SGPA officialReported=true missing AGGREGATE:SGPA -> NOT_READY
        Fixture fOff = createFixture(Mode.IMPORT_OFFICIAL, true);
        CandidateDetail offCand = stageAndConfirmDetail(fOff, List.of(
                subjectObs("PART-A", fOff.theoryCsId(), "TH" + fOff.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "80", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("80"), "O", null),
                subjectObs("PART-A", fOff.nonCreditCsId(), "NC" + fOff.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", null)
        ));
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView offReadiness = readinessService.getReadinessDetail(offCand.candidate().id(), "PART-A");
        assertThat(offReadiness.readiness().readinessState()).isEqualTo(ReadinessState.NOT_READY);
        assertThat(offReadiness.unresolvedBlockingIssues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_OFFICIAL_OUTCOME");

        // DV-08-16: Dependent peer invalidation
        Fixture fPeer = createFixture(Mode.CALCULATE_FROM_DATA, false);
        CandidateDetail p1 = stageAndConfirmDetail(fPeer, List.of(
                subjectObs("PART-A", fPeer.theoryCsId(), "TH" + fPeer.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", fPeer.theoryCsId(), "TH" + fPeer.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "55", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("55"), null, null),
                subjectObs("PART-A", fPeer.nonCreditCsId(), "NC" + fPeer.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", null)
        ));
        orchestrator.pollAndProcessBatch();
        assertThat(readinessService.getReadinessDetail(p1.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.READY_FOR_PROCESSING);

        // Confirm second peer candidate and correct it -> invalidates p1 readiness to STALE
        CandidateDetail p2 = stageAndConfirmDetail(fPeer, List.of(
                subjectObs("PART-A", fPeer.theoryCsId(), "TH" + fPeer.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", fPeer.theoryCsId(), "TH" + fPeer.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "55", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("55"), null, null),
                subjectObs("PART-A", fPeer.nonCreditCsId(), "NC" + fPeer.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", null)
        ));
        long p2ExtId = p2.observations().stream()
                .filter(o -> fPeer.theoryCsId() == o.curriculumSubjectId() && "EXT".equals(o.componentCode()))
                .findFirst().orElseThrow().id();
        asUser(fPeer.owner());
        correctionService.applyIndividualCorrection(p2.candidate().id(), new IndividualCorrectionCommand(
                "PART-A", 1, 0, p2.candidate().version(), "idem-peer-corr", "Trigger peer invalidation",
                CorrectionOperation.REPLACE, p2ExtId, null, null, ObservationScope.COMPONENT,
                fPeer.theoryCsId(), "TH" + fPeer.seqTag(), "EXT", MetricCode.MARKS,
                "60", dt("60"), dt("70"), null, null, null, null, null), new MockHttpServletRequest());

        assertThat(readinessService.getReadinessDetail(p1.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);

        // Discovery & RBAC via MockMvc
        asUser(fPeer.owner());
        DiscoveryResult disc = orchestrator.discoverAndEnqueueUnvalidated(20);
        assertThat(disc.enqueuedCount()).isZero(); // all already have validation/outbox coverage

        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(NULL,?,'h','Super','Admin','SUPER_ADMIN','ACTIVE',UTC_TIMESTAMP(6))
                """, "sa86-" + fPeer.seqTag() + "@test.local");
        long saId = jdbc.queryForObject("SELECT MAX(id) FROM users WHERE role = 'SUPER_ADMIN'", Long.class);
        AcadlyticUserPrincipal sa = new AcadlyticUserPrincipal(saId, "sa86-" + fPeer.seqTag() + "@test.local", Role.SUPER_ADMIN, null);
        mvc.perform(get("/api/v1/college/results/candidates/" + p1.candidate().id() + "/partitions/PART-A/readiness")
                        .session(new MockHttpSession())
                        .with(user(sa)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/college/results/candidates/" + p1.candidate().id() + "/partitions/PART-A/revalidate")
                        .session(new MockHttpSession())
                        .with(csrf())
                        .with(user(fPeer.owner()))
                        .contentType("application/json")
                        .content("{\"expectedCandidateRevision\":1,\"expectedCorrectionRevision\":0,\"idempotencyKey\":\"mvc-reval-1\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void workerFencingStaleGenerationRollbackConfirmPeerInvalidationAndCrossTenantIsolation() throws Exception {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA, false);
        CandidateDetail p1 = stageAndConfirmDetail(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "55", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("55"), null, null),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", null)
        ));
        orchestrator.pollAndProcessBatch();
        ReadinessDetailView initial = readinessService.getReadinessDetail(p1.candidate().id(), "PART-A");
        assertThat(initial.readiness().readinessState()).isEqualTo(ReadinessState.READY_FOR_PROCESSING);
        long initialRunCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_validation_run WHERE college_id = ? AND candidate_id = ?",
                Long.class, f.collegeId(), p1.candidate().id());

        // Claim a manual revalidation outbox entry, then enqueue a superseding generation before worker executes
        asUser(f.owner());
        RevalidateResult rev1 = orchestrator.requestManualRevalidation(p1.candidate().id(), "PART-A",
                new RevalidateCommand(1, 0, "stale-gen-1"));
        List<com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView> claimed = outboxService.claimBatch(20);
        com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView staleClaimed = claimed.stream()
                .filter(o -> o.id() == rev1.outbox().id())
                .findFirst().orElseThrow();
        orchestrator.requestManualRevalidation(p1.candidate().id(), "PART-A",
                new RevalidateCommand(1, 0, "stale-gen-2"));

        // Stale worker attempts to process superseded generation -> rolls back without adding a validation run
        orchestrator.processClaimed(staleClaimed);
        long afterStaleRunCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_validation_run WHERE college_id = ? AND candidate_id = ?",
                Long.class, f.collegeId(), p1.candidate().id());
        assertThat(afterStaleRunCount).isEqualTo(initialRunCount);
        // Fail-closed readiness reports STALE while newer generation is pending
        assertThat(readinessService.getReadinessDetail(p1.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);

        // Drain superseding generation -> returns to READY_FOR_PROCESSING
        orchestrator.pollAndProcessBatch();
        assertThat(readinessService.getReadinessDetail(p1.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.READY_FOR_PROCESSING);

        // Confirming a new peer candidate immediately invalidates p1 readiness to STALE
        stageAndConfirmDetail(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "55", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("55"), null, null),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", null)
        ));
        assertThat(readinessService.getReadinessDetail(p1.candidate().id(), "PART-A").readiness().readinessState())
                .isEqualTo(ReadinessState.STALE);

        // Cross-tenant isolation: second college owner cannot read or revalidate first college's candidate
        Fixture otherCollege = createFixture(Mode.CALCULATE_FROM_DATA, false);
        mvc.perform(get("/api/v1/college/results/candidates/" + p1.candidate().id() + "/partitions/PART-A/readiness")
                        .session(new MockHttpSession())
                        .with(user(otherCollege.owner())))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/v1/college/results/validation/outbox/" + rev1.outbox().id() + "/retry")
                        .session(new MockHttpSession())
                        .with(csrf())
                        .with(user(otherCollege.owner())))
                .andExpect(status().isNotFound());

        // FG-87-01 & FG-87-02: Server-side summary, paginated readiness queue, and paginated outbox listing
        mvc.perform(get("/api/v1/college/results/validation/summary")
                        .session(new MockHttpSession())
                        .with(user(f.owner())))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.confirmedPartitionCount").value(2))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.staleCount").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.unvalidatedCount").value(1))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.autoWorkerEnabled").value(false));

        mvc.perform(get("/api/v1/college/results/validation/readiness?page=0&size=20")
                        .session(new MockHttpSession())
                        .with(user(f.owner())))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalElements").value(2));

        mvc.perform(get("/api/v1/college/results/validation/outbox?page=0&size=20")
                        .session(new MockHttpSession())
                        .with(user(f.owner())))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));

        // Cross-tenant isolation on FG-87-01 & FG-87-02
        mvc.perform(get("/api/v1/college/results/validation/readiness")
                        .session(new MockHttpSession())
                        .with(user(otherCollege.owner())))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.totalElements").value(0));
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
                null, null, "REG-1", List.of(f.theoryCsId(), f.nonCreditCsId()), null, null);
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
            long nonCreditCsId,
            long authorityScopeId,
            long examContextId,
            long releaseId,
            long policyVersionId) {}

    private Fixture createFixture(Mode mode, boolean requireOfficialSgpa) {
        int n = nextSeq();
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Col86 " + n, "C86-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','86','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner86-" + n + "@test.local");
        long ownerId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(ownerId, "owner86-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);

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

        long theoryCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "TH" + n, "THEORY", "CORE", "4.00");
        long nonCreditCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "NC" + n, "SEMINAR", "NON_CREDIT", "0.00");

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
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0086" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, ayId);
        long semEnrId = last("student_semester_enrollments", collegeId);

        for (long csId : List.of(theoryCsId, nonCreditCsId)) {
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

        List<Metric> metrics = requireOfficialSgpa
                ? List.of(
                        new Metric(MetricCode.MARKS, true, false),
                        new Metric(MetricCode.GRADE, true, false),
                        new Metric(MetricCode.SGPA, true, false))
                : List.of(
                        new Metric(MetricCode.MARKS, true, mode != Mode.IMPORT_OFFICIAL),
                        new Metric(MetricCode.GRADE, true, false));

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
                metrics,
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
                preview.confirmationDigest(), true, "Init", "init-86-" + n), new MockHttpServletRequest());

        return new Fixture(
                n, collegeId, owner, curriculumId, semesterId, enrollmentId,
                theoryCsId, nonCreditCsId, scopeId, examId, relId, versionId);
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
                """, collegeId, curriculumId, semesterId, subjectId, code, "Subj " + code, unitType, reqType, new java.math.BigDecimal(credits));
        return last("curriculum_subjects", collegeId);
    }
}
