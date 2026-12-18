package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityScope;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamContext;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.PublicationRelease;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.CoverageKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Regulation;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultRetentionService;
import com.acadlytic.modules.results.service.ResultStagingService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultStagingIntegrationTest {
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
    private ResultRetentionService retentionService;
    private int tenantSequence = 20;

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
            long semesterEnrollmentId,
            long subjectId,
            long curriculumSubjectId,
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
        try (ConfigurableApplicationContext legacy = start(upgraded, false, false)) {
            assertThat(legacy.containsBean("resultCandidateController")).isFalse();
            assertThat(legacy.containsBean("collegeResultGovernanceController")).isFalse();
            MockMvc old = web(legacy);
            AcadlyticUserPrincipal owner = principal(1, Role.COLLEGE_OWNER, 1L);
            old.perform(auth(get("/api/v1/college/academic-years"), owner)).andExpect(status().isOk());
            old.perform(auth(get("/api/v1/college/students"), owner)).andExpect(status().isOk());
        }
        migrate(upgraded, "21");
        migrate(fresh, "21");
        try (ConfigurableApplicationContext clean = start(fresh, true, false)) {
            assertThat(clean.containsBean("resultCandidateController")).isTrue();
        }
        runtime = start(upgraded, true, false);
        mvc = web(runtime);
        json = runtime.getBean(ObjectMapper.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        retentionService = runtime.getBean(ResultRetentionService.class);
    }

    @AfterAll
    void close() {
        if (runtime != null) runtime.close();
        if (freshContainer != null) freshContainer.close();
        if (container != null) container.close();
    }

    @Test
    void bothMigrationPathsPreserveLegacyAndV21Schema() {
        for (JdbcTemplate database : List.of(jdbc, new JdbcTemplate(fresh))) {
            assertThat(database.queryForObject(
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE version='21' AND success", Long.class))
                    .isEqualTo(1);
            assertThat(database.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables
                    WHERE table_schema=DATABASE() AND table_type='BASE TABLE'
                    """, Long.class)).isEqualTo(73);
        }
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0007");
        assertThat(jdbc.queryForObject("SELECT status FROM curricula WHERE id=1", String.class))
                .isEqualTo("PUBLISHED");

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_source (college_id, source_kind, source_status, retention_class,
                    last_activity_at, expires_at, created_by_user_id, created_at)
                VALUES (999999, 'FILE', 'ACTIVE', 'TEMP_PREVIEW', NOW(6), DATE_ADD(NOW(6), INTERVAL 7 DAY), 1, NOW(6))
                """)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void ac74_01And02_fileAndManualParityAndPreviewHasNoAuthoritativeSideEffects() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        try {
            byte[] csvBytes = "hall_ticket,subject,marks\nHT-1,CS101,88.50\n".getBytes(StandardCharsets.UTF_8);
            SourceSummary fileSource = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "upload-batch-1", "results.csv", "text/csv", csvBytes,
                    "v1", "map-digest-1", RetentionClass.TEMP_PREVIEW, false, Map.of("sheet", "Sheet1")),
                    new MockHttpServletRequest());

            SourceSummary manualSource = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "manual-entry-1", null, null, null,
                    "v1", "map-digest-1", RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                    new MockHttpServletRequest());

            AcademicContextInput context = new AcademicContextInput(
                    f.enrollmentId(), f.examContextId(), f.releaseId(), f.authorityScopeId(),
                    null, null, "REG-1", List.of(f.curriculumSubjectId()), null, null);

            ObservationInput fileObs = new ObservationInput(
                    "SUBJ-" + f.curriculumSubjectId(), ObservationScope.SUBJECT, UnitType.THEORY,
                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS,
                    "sheet=Sheet1,row=2,col=C", "88.50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC,
                    new DecimalText("88.50"), new DecimalText("100"), null,
                    new DecimalText("4"), null, null, null, null);

            ObservationInput manualObs = new ObservationInput(
                    "SUBJ-" + f.curriculumSubjectId(), ObservationScope.SUBJECT, UnitType.THEORY,
                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS,
                    "manual:subjects[0].marks", "88.50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC,
                    new DecimalText("88.50"), new DecimalText("100"), null,
                    new DecimalText("4"), null, null, null, null);

            CandidateDetail fileCandidate = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, fileSource.id(), CandidateState.PREVIEW, "FULL", "v1", "map-digest-1",
                    context, List.of(fileObs), List.of()), new MockHttpServletRequest());

            CandidateDetail manualCandidate = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, manualSource.id(), CandidateState.PREVIEW, "FULL", "v1", "map-digest-1",
                    context, List.of(manualObs), List.of()), new MockHttpServletRequest());

            assertThat(fileCandidate.source().sourceKind()).isEqualTo(SourceKind.FILE);
            assertThat(manualCandidate.source().sourceKind()).isEqualTo(SourceKind.MANUAL);
            assertThat(fileCandidate.candidate().policyVersionId()).isEqualTo(f.policyVersionId());
            assertThat(manualCandidate.candidate().policyVersionId()).isEqualTo(f.policyVersionId());
            assertThat(fileCandidate.observations().getFirst().normalizedDecimal().text()).isEqualTo("88.5");
            assertThat(manualCandidate.observations().getFirst().normalizedDecimal().text()).isEqualTo("88.5");
            assertThat(fileCandidate.observations().getFirst().sourceCoordinate()).isEqualTo("sheet=Sheet1,row=2,col=C");
            assertThat(manualCandidate.observations().getFirst().sourceCoordinate()).isEqualTo("manual:subjects[0].marks");

            // AC-74-02: Read operations do not extend retention expiry
            Instant beforeExpiry = fileCandidate.candidate().expiresAt();
            getJson(ROOT + "/candidates/" + fileCandidate.candidate().id(), f.owner()).andExpect(status().isOk());
            asUser(f.owner());
            Instant afterExpiry = stagingService.getCandidate(fileCandidate.candidate().id()).candidate().expiresAt();
            assertThat(afterExpiry).isEqualTo(beforeExpiry);

            // Duplicate review detected between file & manual candidates with identical values
            assertThat(manualCandidate.duplicateReviews()).hasSize(1);
            assertThat(manualCandidate.duplicateReviews().getFirst().conflictingValues()).isFalse();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void ac74_03And04_unresolvedIdentityBlocksConfirmationWhilePermittedIncompleteStages() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        try {
            SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "m-1", null, null, null, "v1", "d1",
                    RetentionClass.MANUAL_DRAFT, false, Map.of()), new MockHttpServletRequest());

            // AC-74-03: Unresolved enrollment & exam context retains review evidence but blocks confirmation
            CandidateDetail blocked = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "d1",
                    new AcademicContextInput(null, null, null, null, "OU", "HT-999", "S1", null, null, null),
                    List.of(new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY, null, "CS101",
                            null, MetricCode.MARKS, "manual:0", "75", RawValueType.NUMERIC_TEXT,
                            ValueDisposition.NUMERIC, new DecimalText("75"), new DecimalText("100"), null,
                            null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());

            assertThat(blocked.candidate().confirmationBlockerCount()).isGreaterThan(0);
            mutate(post(ROOT + "/candidates/" + blocked.candidate().id() + "/confirmations"), f.owner(),
                    new ConfirmCommand(blocked.candidate().currentRevision(), blocked.candidate().currentPreviewDigest(),
                            List.of("P1"), "idem-blocked-1", blocked.candidate().version()))
                    .andExpect(status().isConflict());

            asUser(f.owner());
            // AC-74-04: Permitted incomplete field (BLANK / ABSENT) + exact BigDecimal stages with Phase 08 issue
            CandidateDetail incomplete = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "d1",
                    new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                            f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null),
                    List.of(
                            new ObservationInput("P_OK", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS,
                                    "manual:1", "99.1234567890", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC,
                                    new DecimalText("99.1234567890"), new DecimalText("100"), null,
                                    null, null, null, null, null),
                            new ObservationInput("P_BLANK", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS,
                                    "manual:2", "", RawValueType.BLANK, ValueDisposition.BLANK,
                                    null, new DecimalText("50"), null,
                                    null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());

            assertThat(incomplete.candidate().confirmationBlockerCount()).isZero();
            assertThat(incomplete.candidate().phase08BlockerCount()).isEqualTo(1);
            // Blank must NEVER be converted to 0
            assertThat(incomplete.observations().get(1).normalizedDecimal()).isNull();
            assertThat(incomplete.observations().get(0).normalizedDecimal().text()).isEqualTo("99.123456789");

            mutate(post(ROOT + "/candidates/" + incomplete.candidate().id() + "/confirmations"), f.owner(),
                    new ConfirmCommand(incomplete.candidate().currentRevision(), incomplete.candidate().currentPreviewDigest(),
                            List.of("P_OK", "P_BLANK"), "idem-incomplete-1", incomplete.candidate().version()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.confirmedCount").value(2));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void ac74_05And06_idempotentConfirmationConcurrentRetryAndStaleRevision() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        CandidateDetail staged;
        try {
            SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "f-conc", "conc.csv", "text/csv", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());
            staged = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "d1",
                    new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                            f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null),
                    List.of(new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY,
                            f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "r2c3", "80",
                            RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("80"),
                            new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // AC-74-06: Stale digest rejected
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), "wrong-digest",
                        List.of("P1"), "idem-stale-1", staged.candidate().version()))
                .andExpect(status().isConflict());

        // AC-74-05: Concurrent confirmation with different idempotency keys -> only 1 succeeds
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        var f1 = pool.submit(() -> {
            ready.countDown();
            go.await();
            return mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                    new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                            List.of("P1"), "idem-conc-A", staged.candidate().version()))
                    .andReturn().getResponse().getStatus();
        });
        var f2 = pool.submit(() -> {
            ready.countDown();
            go.await();
            return mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                    new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                            List.of("P1"), "idem-conc-B", staged.candidate().version()))
                    .andReturn().getResponse().getStatus();
        });
        ready.await(5, TimeUnit.SECONDS);
        go.countDown();
        int s1 = f1.get(10, TimeUnit.SECONDS);
        int s2 = f2.get(10, TimeUnit.SECONDS);
        pool.shutdown();
        assertThat(List.of(s1, s2)).containsExactlyInAnyOrder(200, 409);

        // Idempotent replay with winning key returns 200
        String winningKey = s1 == 200 ? "idem-conc-A" : "idem-conc-B";
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                        List.of("P1"), winningKey, staged.candidate().version()))
                .andExpect(status().isOk());

        // Same idempotency key with different canonical request is rejected
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), "other-digest",
                        List.of("P1"), winningKey, staged.candidate().version()))
                .andExpect(status().isConflict());

        // Confirmed candidate revision is immutable
        asUser(f.owner());
        try {
            assertThatThrownBy(() -> stagingService.stageCandidate(new CandidateStageCommand(
                    staged.candidate().id(), staged.candidate().version() + 1, staged.source().id(),
                    CandidateState.PREVIEW, "FULL", "v1", "d1",
                    new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                            f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null),
                    List.of(), List.of()), new MockHttpServletRequest()))
                    .hasMessageContaining("Confirmed candidate revisions cannot be overwritten");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void ac74_07_provisionalDuplicateWithConflictingValuesProducesReviewWarning() {
        Fixture f = createFixture(true);
        asUser(f.owner());
        try {
            SourceSummary src1 = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "m-dup-1", null, null, null, "v1", "d1",
                    RetentionClass.MANUAL_DRAFT, false, Map.of()), new MockHttpServletRequest());
            SourceSummary src2 = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "m-dup-2", null, null, null, "v1", "d1",
                    RetentionClass.MANUAL_DRAFT, false, Map.of()), new MockHttpServletRequest());

            AcademicContextInput ctx = new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                    f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null);

            CandidateDetail c1 = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src1.id(), CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY,
                            f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:0", "70",
                            RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("70"),
                            new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());

            CandidateDetail c2 = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src2.id(), CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY,
                            f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:0", "85",
                            RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("85"),
                            new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());

            assertThat(c2.duplicateReviews()).hasSize(1);
            assertThat(c2.duplicateReviews().getFirst().conflictingValues()).isTrue();
            assertThat(c2.issues()).anyMatch(i -> "CONFLICTING_PROVISIONAL_OBSERVATIONS".equals(i.issueCode()));
            assertThat(stagingService.getCandidate(c1.candidate().id()).observations().getFirst().normalizedDecimal().text())
                    .isEqualTo("70");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void ac74_08And09_retentionHoldsCleanupAndPrivateSourceAccess() throws Exception {
        Fixture f = createFixture(true);
        Fixture other = createFixture(true);

        asUser(f.owner());
        SourceSummary heldSrc;
        SourceSummary unheldSrc;
        try {
            heldSrc = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "f-hold", "held.csv", "text/csv", "held-bytes".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());
            unheldSrc = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "f-purge", "purge.csv", "text/csv", "purge-bytes".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // AC-74-09: Cross-tenant download rejected; owner download succeeds
        getJson(ROOT + "/sources/" + heldSrc.id() + "/download", other.owner()).andExpect(status().isNotFound());
        getJson(ROOT + "/sources/" + heldSrc.id() + "/download", f.owner())
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Admin cannot place evidence hold; Owner can
        mutate(post(ROOT + "/sources/" + heldSrc.id() + "/holds"), f.admin(),
                new HoldCommand(HoldAction.PLACE, "Audit hold", null, null, null))
                .andExpect(status().isForbidden());
        mutate(post(ROOT + "/sources/" + heldSrc.id() + "/holds"), f.owner(),
                new HoldCommand(HoldAction.PLACE, "Audit hold", null, null, null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holdStatus").value("ACTIVE"));

        // Default runtime has retention cleanup disabled
        asUser(f.owner());
        try {
            assertThat(retentionService.runRetentionCleanup(Instant.now().plus(10, ChronoUnit.DAYS),
                    new MockHttpServletRequest()).cleanupEnabled()).isFalse();
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Isolated runtime with retention cleanup enabled purges unheld expired source and protects held source
        try (ConfigurableApplicationContext cleanupCtx = start(upgraded, true, true)) {
            ResultRetentionService enabledRetention = cleanupCtx.getBean(ResultRetentionService.class);
            asUser(f.owner());
            try {
                RetentionCleanupResult result = enabledRetention.runRetentionCleanup(
                        Instant.now().plus(10, ChronoUnit.DAYS), new MockHttpServletRequest());
                assertThat(result.cleanupEnabled()).isTrue();
                assertThat(result.purgedSources()).isGreaterThanOrEqualTo(1);
                assertThat(result.skippedHeldSources()).isGreaterThanOrEqualTo(1);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
        getJson(ROOT + "/sources/" + heldSrc.id() + "/download", f.owner()).andExpect(status().isOk());
        getJson(ROOT + "/sources/" + unheldSrc.id() + "/download", f.owner()).andExpect(status().isNotFound());
    }

    @Test
    void ac74_10_mixedContextsPartialConfirmationAndSharedBlocker() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        CandidateDetail mixed;
        try {
            SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "f-mix", "mix.csv", "text/csv", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());

            mixed = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "PARTIAL", "v1", "d1",
                    new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                            f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null),
                    List.of(
                            new ObservationInput("PART_OK", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "r2c3", "90",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("90"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("PART_BAD", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "r3c3", "50",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("50"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of(new PreliminaryIssueInput("PART_BAD", "BAD_MAPPING_IN_PARTITION", IssueSeverity.BLOCKER,
                            BlockingStage.CONFIRMATION, "PART_BAD", "r3c3", "Partition mapping invalid", null))),
                    new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Confirming only PART_OK succeeds; PART_BAD is skipped
        mutate(post(ROOT + "/candidates/" + mixed.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(mixed.candidate().currentRevision(), mixed.candidate().currentPreviewDigest(),
                        List.of("PART_OK"), "idem-mix-1", mixed.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(1));

        getJson(ROOT + "/candidates/" + mixed.candidate().id() + "/receipts", f.owner())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].confirmedCount").value(1));
    }

    @Test
    void obs74_01_partialConfirmationContinuationAndImmutability() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        CandidateDetail initial;
        SourceSummary src;
        try {
            src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "m-obs01", null, null, null, "v1", "d1",
                    RetentionClass.MANUAL_DRAFT, false, Map.of()), new MockHttpServletRequest());

            AcademicContextInput ctx = new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                    f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null);

            initial = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "PARTIAL", "v1", "d1", ctx,
                    List.of(
                            new ObservationInput("PART_A", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:a", "82",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("82"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("PART_B", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS, "m:b", "75",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("75"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of(new PreliminaryIssueInput("PART_B", "PART_B_BLOCKER", IssueSeverity.BLOCKER,
                            BlockingStage.CONFIRMATION, "PART_B", "m:b", "Needs fix", null))),
                    new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // 1. Confirm PART_A -> PARTIALLY_CONFIRMED; PART_B gets SKIPPED receipt (must not block future confirmation)
        mutate(post(ROOT + "/candidates/" + initial.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(initial.candidate().currentRevision(), initial.candidate().currentPreviewDigest(),
                        List.of("PART_A"), "idem-obs01-step1", initial.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(1));

        getJson(ROOT + "/candidates/" + initial.candidate().id(), f.owner())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidate.lifecycleState").value("PARTIALLY_CONFIRMED"));

        // 2. Attempting to mutate confirmed PART_A in successor revision is rejected
        asUser(f.owner());
        CandidateDetail rev2;
        try {
            CandidateDetail afterStep1 = stagingService.getCandidate(initial.candidate().id());
            AcademicContextInput ctx = new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                    f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null);

            assertThatThrownBy(() -> stagingService.stageCandidate(new CandidateStageCommand(
                    afterStep1.candidate().id(), afterStep1.candidate().version(), src.id(),
                    CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(
                            new ObservationInput("PART_A", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:a", "99",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("99"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("PART_B", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS, "m:b", "75",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("75"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest()))
                    .hasMessageContaining("immutable");

            // 3. Stage successor revision 2 keeping PART_A unchanged and fixing PART_B
            rev2 = stagingService.stageCandidate(new CandidateStageCommand(
                    afterStep1.candidate().id(), afterStep1.candidate().version(), src.id(),
                    CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(
                            new ObservationInput("PART_A", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:a", "82",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("82"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("PART_B", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS, "m:b", "75",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("75"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // 4. Confirm PART_B on revision 2 -> PART_A is skipped as already confirmed; candidate becomes CONFIRMED
        mutate(post(ROOT + "/candidates/" + rev2.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(rev2.candidate().currentRevision(), rev2.candidate().currentPreviewDigest(),
                        List.of("PART_B"), "idem-obs01-step2", rev2.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(1));

        getJson(ROOT + "/candidates/" + rev2.candidate().id(), f.owner())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidate.lifecycleState").value("CONFIRMED"));

        // 5. Same-revision continuation for an initially SKIPPED eligible partition
        asUser(f.owner());
        CandidateDetail sameRev;
        try {
            AcademicContextInput ctx = new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                    f.authorityScopeId(), null, null, "S2", List.of(f.curriculumSubjectId()), null, null);
            sameRev = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(
                            new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:1", "60",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("60"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("P2", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS, "m:2", "70",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("70"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }
        mutate(post(ROOT + "/candidates/" + sameRev.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(sameRev.candidate().currentRevision(), sameRev.candidate().currentPreviewDigest(),
                        List.of("P1"), "idem-obs01-same-1", sameRev.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1));

        asUser(f.owner());
        CandidateDetail reloaded;
        try {
            reloaded = stagingService.getCandidate(sameRev.candidate().id());
        } finally {
            SecurityContextHolder.clearContext();
        }
        mutate(post(ROOT + "/candidates/" + reloaded.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(reloaded.candidate().currentRevision(), reloaded.candidate().currentPreviewDigest(),
                        List.of("P2"), "idem-obs01-same-2", reloaded.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.skippedCount").value(1));
    }

    @Test
    void obs74_02_wholeRequestIdempotencyAcrossPartitionsAndDbConstraints() throws Exception {
        Fixture f = createFixture(true);
        asUser(f.owner());
        CandidateDetail staged;
        try {
            SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.MANUAL, "m-obs02", null, null, null, "v1", "d1",
                    RetentionClass.MANUAL_DRAFT, false, Map.of()), new MockHttpServletRequest());
            AcademicContextInput ctx = new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseId(),
                    f.authorityScopeId(), null, null, "S1", List.of(f.curriculumSubjectId()), null, null);
            staged = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "d1", ctx,
                    List.of(
                            new ObservationInput("P1", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", null, MetricCode.MARKS, "m:1", "80",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("80"),
                                    new DecimalText("100"), null, null, null, null, null, null),
                            new ObservationInput("P2", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "CS101", "LAB", MetricCode.MARKS, "m:2", "85",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("85"),
                                    new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // First confirmation with key idem-whole-1
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                        List.of("P1"), "idem-whole-1", staged.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1));

        // Exact replay returns 200
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                        List.of("P1"), "idem-whole-1", staged.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1));

        // Reusing idem-whole-1 with different selectedPartitions is rejected (409)
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                        List.of("P2"), "idem-whole-1", staged.candidate().version()))
                .andExpect(status().isConflict());

        // Reusing idem-whole-1 with different expectedVersion is rejected (409)
        mutate(post(ROOT + "/candidates/" + staged.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(staged.candidate().currentRevision(), staged.candidate().currentPreviewDigest(),
                        List.of("P1"), "idem-whole-1", staged.candidate().version() + 1))
                .andExpect(status().isConflict());

        // DB constraint checks: primary_idempotency_key and (candidate_id, confirmed_partition_key)
        long revId = staged.currentRevision().id();
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_confirmation_receipt(college_id,candidate_id,candidate_revision_id,partition_key,
                    idempotency_key,is_primary_receipt,request_digest,preview_digest,outcome,confirmed_count,
                    blocked_count,skipped_count,receipt_json,actor_user_id,confirmed_at)
                VALUES (?,?,?,'P2','idem-whole-1',TRUE,'d','p','CONFIRMED',1,0,0,'{}',?,NOW(6))
                """, f.collegeId(), staged.candidate().id(), revId, f.owner().getUserId()))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_confirmation_receipt(college_id,candidate_id,candidate_revision_id,partition_key,
                    idempotency_key,is_primary_receipt,request_digest,preview_digest,outcome,confirmed_count,
                    blocked_count,skipped_count,receipt_json,actor_user_id,confirmed_at)
                VALUES (?,?,?,'P1','idem-db-dup',TRUE,'d','p','CONFIRMED',1,0,0,'{}',?,NOW(6))
                """, f.collegeId(), staged.candidate().id(), revId, f.owner().getUserId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void obs74_03_independentMixedAcademicContextsAndDistinctPolicies() throws Exception {
        Fixture f = createFixture(true);
        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);

        // Add Semester 2, Subject 2, Regulation 2, AuthorityScope 2, ExamContext 2, Release 2, and Policy v2
        jdbc.update("""
                INSERT INTO semesters(college_id,curriculum_id,semester_number,name)
                VALUES(?,?,2,'Sem 2')
                """, f.collegeId(), f.curriculumId());
        long sem2Id = last("semesters", f.collegeId());

        jdbc.update("""
                INSERT INTO subjects(college_id,code,name,default_unit_type)
                VALUES(?,?,?,'THEORY')
                """, f.collegeId(), "SUB2-" + f.collegeId(), "Subject 2");
        long sub2Id = last("subjects", f.collegeId());

        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, f.collegeId(), f.curriculumId(), sem2Id, sub2Id, "SUB2-" + f.collegeId(), "Subject 2");
        long cs2Id = last("curriculum_subjects", f.collegeId());

        jdbc.update("""
                INSERT INTO academic_years(college_id,code,name,start_date,end_date)
                VALUES(?,?,?,?,?)
                """, f.collegeId(), "AY2-" + f.collegeId(), "AY 2", today.plusDays(1), today.plusDays(300));
        long ay2Id = last("academic_years", f.collegeId());

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,2,'ACTIVE')
                """, f.collegeId(), f.enrollmentId(), f.curriculumId(), sem2Id, ay2Id);
        long sse2Id = last("student_semester_enrollments", f.collegeId());

        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'THEORY','CORE',4.00)
                """, f.collegeId(), sse2Id, cs2Id, "SUB2-" + f.collegeId(), "Subject 2");

        ResultReferenceService refService = runtime.getBean(ResultReferenceService.class);
        ResultPolicyService policyService = runtime.getBean(ResultPolicyService.class);
        ResultPolicyImpactService impactService = runtime.getBean(ResultPolicyImpactService.class);

        asUser(f.owner());
        long exam2Id;
        long rel2Id;
        long policy2VersionId;
        CandidateDetail mixed;
        try {
            long reg2Id = ((Number) refService.createRegulation(
                    new Regulation(f.authorityId(), "REG2-" + f.collegeId(), 1, "Reg 2", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long scope2Id = ((Number) refService.createScope(
                    new AuthorityScope(reg2Id, f.courseId(), f.curriculumId(), f.batchId(), ay2Id,
                            today.plusDays(1), null, null, null, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            exam2Id = ((Number) refService.createExam(
                    new ExamContext(f.batchId(), sem2Id, ay2Id, "SEM2-" + f.collegeId(), ExamKind.REGULAR,
                            today.plusDays(2), "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            rel2Id = ((Number) refService.createRelease(exam2Id,
                    new PublicationRelease(null, "REL2-" + f.collegeId(), today.plusDays(2),
                            CoverageKind.FULL, "Sem 2 subjects", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();

            Policy pol2 = policyService.createPolicy(new NewPolicy("POL2-" + f.collegeId(), "Policy 2"), new MockHttpServletRequest());
            Draft d2 = policyService.createDraft(pol2.id(), new NewDraft(null, null), new MockHttpServletRequest());
            Configuration cfg2 = new Configuration(
                    Mode.IMPORT_OFFICIAL, f.authorityId(), reg2Id, "Synthetic",
                    null, null, null, null, false, null, CreditRule.NO_CREDIT,
                    null, null, List.of(), List.of(), List.of(),
                    List.of(new Metric(MetricCode.GRADE, true, false)), List.of(), List.of());
            Draft upd2 = policyService.updateDraft(d2.version().id(), new DraftPatch(d2.version().version(), cfg2, List.of()),
                    new MockHttpServletRequest());
            Preview prev2 = impactService.preview(
                    new ImpactCommand(Operation.CUSTOM, d2.version().id(), upd2.version().version(),
                            List.of(new Selection(f.courseId(), false, scope2Id)), null),
                    new MockHttpServletRequest());
            impactService.activate(new ActivationCommand(prev2.id(), upd2.version().version(),
                    prev2.confirmationDigest(), true, "Scope 2 custom policy", "init-pol2-" + f.collegeId()),
                    new MockHttpServletRequest());
            policy2VersionId = d2.version().id();

            SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "f-mixed-ctx", "mixed.csv", "text/csv", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());

            AcademicContextInput headCtx = new AcademicContextInput(f.enrollmentId(), null, null,
                    null, null, null, "MIXED", null, null, null);

            mixed = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, src.id(), CandidateState.PREVIEW, "PARTIAL", "v1", "d1", headCtx,
                    List.of(
                            new ObservationInput("PART_SEM1", ObservationScope.SUBJECT, UnitType.THEORY,
                                    f.curriculumSubjectId(), "SUB1", null, MetricCode.MARKS, "r2c3", "88",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("88"),
                                    new DecimalText("100"), null, null, null, null, null, null,
                                    f.examContextId(), f.releaseId(), null),
                            new ObservationInput("PART_SEM2", ObservationScope.SUBJECT, UnitType.THEORY,
                                    cs2Id, "SUB2", null, MetricCode.GRADE, "r3c3", "A+",
                                    RawValueType.GRADE_TEXT, ValueDisposition.GRADE_ONLY, null,
                                    null, "A+", null, null, null, null, null,
                                    exam2Id, rel2Id, null),
                            new ObservationInput("PART_UNRESOLVED", ObservationScope.SUBJECT, UnitType.THEORY,
                                    null, "SUBX", null, MetricCode.MARKS, "r4c3", "70",
                                    RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("70"),
                                    new DecimalText("100"), null, null, null, null, null, null,
                                    999999L, 999999L, null)),
                    List.of()), new MockHttpServletRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Verify each eligible partition preserved its own examContextId and distinct policyVersionId
        @SuppressWarnings("unchecked")
        Map<String, Map<String, Object>> partCtx = (Map<String, Map<String, Object>>) mixed.currentRevision()
                .context().get("partitionContexts");
        assertThat(partCtx).containsKeys("PART_SEM1", "PART_SEM2");
        assertThat(((Number) partCtx.get("PART_SEM1").get("examContextId")).longValue()).isEqualTo(f.examContextId());
        assertThat(((Number) partCtx.get("PART_SEM1").get("policyVersionId")).longValue()).isEqualTo(f.policyVersionId());
        assertThat(((Number) partCtx.get("PART_SEM2").get("examContextId")).longValue()).isEqualTo(exam2Id);
        assertThat(((Number) partCtx.get("PART_SEM2").get("policyVersionId")).longValue()).isEqualTo(policy2VersionId);

        // PART_UNRESOLVED has partition-level CONFIRMATION blocker and does NOT block PART_SEM1 / PART_SEM2
        mutate(post(ROOT + "/candidates/" + mixed.candidate().id() + "/confirmations"), f.owner(),
                new ConfirmCommand(mixed.candidate().currentRevision(), mixed.candidate().currentPreviewDigest(),
                        List.of("PART_SEM1", "PART_SEM2"), "idem-obs03-1", mixed.candidate().version()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(2))
                .andExpect(jsonPath("$.skippedCount").value(1));
    }

    private Fixture createFixture(boolean activatePolicy) {
        int n = ++tenantSequence;
        String code = "C" + n + suffix;
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES (?,?, 'APPROVED', 'ACTIVE')",
                "College " + n, code);
        long collegeId = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, code);
        AcadlyticUserPrincipal owner = principal(1000L + n * 10L, Role.COLLEGE_OWNER, collegeId);
        AcadlyticUserPrincipal admin = principal(1000L + n * 10L + 1, Role.COLLEGE_ADMIN, collegeId);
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

        jdbc.update("""
                INSERT INTO semesters(college_id,curriculum_id,semester_number,name)
                VALUES(?,?,1,'Sem 1')
                """, collegeId, curriculumId);
        long semesterId = last("semesters", collegeId);

        jdbc.update("""
                INSERT INTO subjects(college_id,code,name,default_unit_type)
                VALUES(?,?,?,'THEORY')
                """, collegeId, "SUB" + n, "Subject " + n);
        long subjectId = last("subjects", collegeId);

        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, curriculumId, semesterId, subjectId, "SUB" + n, "Subject " + n);
        long curriculumSubjectId = last("curriculum_subjects", collegeId);

        LocalDate today = LocalDate.now(java.time.ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO academic_years(college_id,code,name,start_date,end_date)
                VALUES(?,?,?,?,?)
                """, collegeId, "AY" + n, "AY " + n, today.minusDays(30), today.plusDays(300));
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
        long semesterEnrollmentId = last("student_semester_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, semesterEnrollmentId, curriculumSubjectId, "SUB" + n, "Subject " + n);

        ResultReferenceService refService = runtime.getBean(ResultReferenceService.class);
        ResultPolicyService policyService = runtime.getBean(ResultPolicyService.class);
        ResultPolicyImpactService impactService = runtime.getBean(ResultPolicyImpactService.class);

        asUser(owner);
        try {
            long authorityId = ((Number) refService.createAuthority(
                    new com.acadlytic.modules.results.dto.ResultReferenceDtos.Authority(
                            "AUTH" + n, "Auth " + n,
                            com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityKind.INDEPENDENT,
                            "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long regulationId = ((Number) refService.createRegulation(
                    new Regulation(authorityId, "REG" + n, 1, "Reg " + n, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long authorityScopeId = ((Number) refService.createScope(
                    new AuthorityScope(regulationId, courseId, curriculumId, batchId, academicYearId,
                            today.minusDays(30), null, null, null, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long examContextId = ((Number) refService.createExam(
                    new ExamContext(batchId, semesterId, academicYearId, "DEC25-" + n, ExamKind.REGULAR,
                            LocalDate.now(java.time.ZoneOffset.UTC), "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long releaseId = ((Number) refService.createRelease(examContextId,
                    new PublicationRelease(null, "REL-" + n, today,
                            CoverageKind.FULL, "All subjects", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();

            long policyVersionId = 0L;
            if (activatePolicy) {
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
                policyVersionId = versionId;
            }

            return new Fixture(collegeId, owner, admin, courseId, curriculumId, semesterId, academicYearId,
                    batchId, studentId, enrollmentId, semesterEnrollmentId, subjectId, curriculumSubjectId,
                    authorityId, regulationId, authorityScopeId, examContextId, releaseId, policyVersionId);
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
                VALUES (?,?,?,'unused','Staging','Fixture',?,'ACTIVE',CURRENT_TIMESTAMP)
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
        return new AcadlyticUserPrincipal(id, "r74-" + id + "@example.com", role, college);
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

    private static MockMvc web(ConfigurableApplicationContext app) {
        return webAppContextSetup((WebApplicationContext) app).apply(springSecurity()).build();
    }

    private static ConfigurableApplicationContext start(DriverManagerDataSource database, boolean enabled,
                                                        boolean retentionCleanupEnabled) {
        return new SpringApplicationBuilder(AcadlyticApplication.class).run("--server.port=0",
                "--server.address=127.0.0.1", "--spring.profiles.active=dev", "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never", "--app.scheduling.enabled=false", "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + database.getUrl(), "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(), "--app.results.references.enabled=" + enabled,
                "--app.results.policies.enabled=" + enabled, "--app.results.governance.enabled=" + enabled,
                "--app.results.staging.enabled=" + enabled,
                "--app.results.staging.retention-cleanup.enabled=" + retentionCleanupEnabled,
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
        String schema = "acadlytic_74_" + profile + "_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        return new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
    }

    private static MySQLContainer<?> container(String profile) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_74_" + profile)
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
