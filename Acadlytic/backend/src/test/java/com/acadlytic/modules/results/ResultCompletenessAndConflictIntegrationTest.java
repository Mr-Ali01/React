package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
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
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine;
import com.acadlytic.modules.results.service.ResultPolicyValidationEngine.ValidationRunResult;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultStagingService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.testcontainers.containers.MySQLContainer;

import javax.sql.DataSource;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultCompletenessAndConflictIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private int seq = 0;
    private MySQLContainer<?> container;
    private DriverManagerDataSource ds;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;

    private ResultReferenceService refService;
    private ResultPolicyService policyService;
    private ResultPolicyImpactService impactService;
    private ResultStagingService stagingService;
    private ResultPolicyValidationEngine validationEngine;
    private ResultValidationOutboxService outboxService;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = new MySQLContainer<>("mysql:8.4.0")
                    .withDatabaseName("acadlytic_83_" + suffix)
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
            String schema = "acadlytic_83_" + suffix;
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

        refService = runtime.getBean(ResultReferenceService.class);
        policyService = runtime.getBean(ResultPolicyService.class);
        impactService = runtime.getBean(ResultPolicyImpactService.class);
        stagingService = runtime.getBean(ResultStagingService.class);
        validationEngine = runtime.getBean(ResultPolicyValidationEngine.class);
        outboxService = runtime.getBean(ResultValidationOutboxService.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
        if (container != null) container.stop();
    }

    @Test
    void fullPartialAndAmendedCoverageRespectAllocatedSubjectsElectivesAndUnpublishedUnits() {
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();
        Fixture f = createFixture(Mode.IMPORT_OFFICIAL);

        // 1. FULL release missing allocated core subject (labCsId) & nonCreditCsId, while unselected elective is omitted
        long fullMissingCand = stageAndConfirm(f, SourceKind.FILE, null, f.examContextId(), f.fullReleaseId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "80", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("80"), "O")
        ));
        ValidationRunResult fullRes = validationEngine.validateConfirmedPartition(
                f.collegeId(), fullMissingCand, "PART-A", 1, 0, 1L, null, "1".repeat(64));
        List<String> fullCodes = fullRes.issues().stream().map(ValidationIssueView::issueCode).toList();
        assertThat(fullCodes).contains("COMP_MISSING_ALLOCATED_SUBJECT", "COMP_MISSING_NON_CREDIT_SUBJECT");
        assertThat(fullRes.issues().stream()
                .filter(i -> "COMP_MISSING_ALLOCATED_SUBJECT".equals(i.issueCode()))
                .map(ValidationIssueView::affectedScope))
                .doesNotContain("SUBJECT:EL2-" + f.seqTag());

        // 2. PARTIAL release covering only TH: missing TH -> COMP_MISSING_COVERED_SUBJECT; omitting LB -> NO false blocker!
        Fixture fp = createFixture(Mode.IMPORT_OFFICIAL);
        long partialOkCand = stageAndConfirm(fp, SourceKind.MANUAL, null, fp.examContextId(), fp.partialTheoryReleaseId(), List.of(
                subjectObs("PART-A", fp.theoryCsId(), "TH" + fp.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "82", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("82"), "O")
        ));
        ValidationRunResult partialOkRes = validationEngine.validateConfirmedPartition(
                fp.collegeId(), partialOkCand, "PART-A", 1, 0, 1L, null, "2".repeat(64));
        assertThat(partialOkRes.run().blockingCount()).isZero();

        long partialMissingCand = stageAndConfirm(fp, SourceKind.MANUAL, null, fp.examContextId(), fp.partialTheoryReleaseId(), List.of(
                subjectObs("PART-A", fp.labCsId(), "LB" + fp.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "40", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("40"), "A")
        ));
        ValidationRunResult partialMissingRes = validationEngine.validateConfirmedPartition(
                fp.collegeId(), partialMissingCand, "PART-A", 1, 0, 1L, null, "3".repeat(64));
        assertThat(partialMissingRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_COVERED_SUBJECT");

        // 3. AMENDED release (superseding fullRelId) in same exam context preserves prior fullRelId evidence without conflict blocker
        Fixture fa = createFixture(Mode.IMPORT_OFFICIAL);
        stageAndConfirm(fa, SourceKind.FILE, "orig-full".getBytes(StandardCharsets.UTF_8),
                fa.examContextId(), fa.fullReleaseId(), List.of(
                        subjectObs("PART-A", fa.theoryCsId(), "TH" + fa.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                                "80", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("80"), "O"),
                        subjectObs("PART-A", fa.labCsId(), "LB" + fa.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                                "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                        subjectObs("PART-A", fa.nonCreditCsId(), "NC" + fa.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                                "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
                ));
        long amendedCand = stageAndConfirm(fa, SourceKind.FILE, "amend-bytes".getBytes(StandardCharsets.UTF_8),
                fa.examContextId(), fa.amendedReleaseId(), List.of(
                        subjectObs("PART-A", fa.theoryCsId(), "TH" + fa.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                                "85", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("85"), "O")
                ));
        ValidationRunResult amendedRes = validationEngine.validateConfirmedPartition(
                fa.collegeId(), amendedCand, "PART-A", 1, 0, 1L, null, "4".repeat(64));
        assertThat(amendedRes.run().blockingCount()).isZero();
        assertThat(amendedRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("INFO_AMENDED_PUBLICATION_EVIDENCE");
    }

    @Test
    void threeModeCompletenessAndMissingBlankVsExplicitZeroAbsentWithheldNotApplicable() {
        // IMPORT_AND_VERIFY requires both numeric marks & official grade (when GRADE is officialReported=true)
        Fixture fVerify = createFixture(Mode.IMPORT_AND_VERIFY);
        long missingOfficialGradeCand = stageAndConfirm(fVerify, SourceKind.FILE, null, fVerify.examContextId(), fVerify.fullReleaseId(), List.of(
                subjectObs("PART-A", fVerify.theoryCsId(), "TH" + fVerify.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null),
                subjectObs("PART-A", fVerify.theoryCsId(), "TH" + fVerify.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "56", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("56"), null),
                subjectObs("PART-A", fVerify.labCsId(), "LB" + fVerify.seqTag(), UnitType.LAB, "INT", MetricCode.MARKS,
                        "0", RawValueType.NUMERIC_TEXT, ValueDisposition.ZERO, dt("0"), null),
                subjectObs("PART-A", fVerify.labCsId(), "LB" + fVerify.seqTag(), UnitType.LAB, "EXT", MetricCode.MARKS,
                        "AB", RawValueType.STATUS_TOKEN, ValueDisposition.ABSENT, null, null),
                subjectObs("PART-A", fVerify.nonCreditCsId(), "NC" + fVerify.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));
        ValidationRunResult verifyRes = validationEngine.validateConfirmedPartition(
                fVerify.collegeId(), missingOfficialGradeCand, "PART-A", 1, 0, 1L, null, "5".repeat(64));
        assertThat(verifyRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_OFFICIAL_OUTCOME");

        // CALCULATE_FROM_DATA with GRADE_ONLY (no numeric marks) + BLANK disposition -> COMP_MISSING_CALCULATION_INPUT + COMP_MISSING_OBSERVATION_VALUE
        Fixture fCalc = createFixture(Mode.CALCULATE_FROM_DATA);
        long calcMissingNumCand = stageAndConfirm(fCalc, SourceKind.MANUAL, null, fCalc.examContextId(), fCalc.fullReleaseId(), List.of(
                subjectObs("PART-A", fCalc.theoryCsId(), "TH" + fCalc.seqTag(), UnitType.THEORY, "INT", MetricCode.GRADE,
                        "O", RawValueType.GRADE_TEXT, ValueDisposition.GRADE_ONLY, null, "O"),
                subjectObs("PART-A", fCalc.theoryCsId(), "TH" + fCalc.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "", RawValueType.BLANK, ValueDisposition.BLANK, null, null)
        ));
        ValidationRunResult calcRes = validationEngine.validateConfirmedPartition(
                fCalc.collegeId(), calcMissingNumCand, "PART-A", 1, 0, 1L, null, "6".repeat(64));
        assertThat(calcRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_CALCULATION_INPUT", "COMP_MISSING_OBSERVATION_VALUE");
    }

    @Test
    void detectsWithinPartitionAndCrossSourceDuplicatesConflictsAndIndependentSittings() {
        Fixture f = createFixture(Mode.IMPORT_OFFICIAL);
        byte[] sharedCsv = "ht,subj,marks\n0083,TH,75\n".getBytes(StandardCharsets.UTF_8);

        // Baseline confirmed FILE candidate in REGULAR sitting
        stageAndConfirm(f, SourceKind.FILE, sharedCsv, f.examContextId(), f.fullReleaseId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "75", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("75"), "A"),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));

        // 1. Repeated identical FILE digest -> DUP_IDENTICAL_SOURCE_EVIDENCE (ACK_REQUIRED warning)
        long sameFileCand = stageAndConfirm(f, SourceKind.FILE, sharedCsv, f.examContextId(), f.fullReleaseId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "75", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("75"), "A"),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));
        ValidationRunResult sameFileRes = validationEngine.validateConfirmedPartition(
                f.collegeId(), sameFileCand, "PART-A", 1, 0, 1L, null, "7".repeat(64));
        assertThat(sameFileRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("DUP_IDENTICAL_SOURCE_EVIDENCE");
        assertThat(sameFileRes.run().blockingCount()).isZero();

        // 2. Manual entry with identical values -> DUP_CROSS_SOURCE_IDENTICAL; plus within-partition identical & conflict
        long manualDupAndWithinCand = stageAndConfirm(f, SourceKind.MANUAL, null, f.examContextId(), f.fullReleaseId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "75", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("75"), "A"),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "75", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("75"), "A"),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "48", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("48"), "A"),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));
        ValidationRunResult manualRes = validationEngine.validateConfirmedPartition(
                f.collegeId(), manualDupAndWithinCand, "PART-A", 1, 0, 1L, null, "8".repeat(64));
        assertThat(manualRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("DUP_CROSS_SOURCE_IDENTICAL", "DUP_WITHIN_PARTITION_IDENTICAL", "DUP_WITHIN_PARTITION_CONFLICT");

        // 3. Conflicting value in manual vs file (88 vs 75) -> CONF_CROSS_SOURCE_CONFLICT (BLOCKING)
        long conflictCand = stageAndConfirm(f, SourceKind.MANUAL, null, f.examContextId(), f.fullReleaseId(), List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "88", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("88"), "O"),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));
        ValidationRunResult conflictRes = validationEngine.validateConfirmedPartition(
                f.collegeId(), conflictCand, "PART-A", 1, 0, 1L, null, "9".repeat(64));
        assertThat(conflictRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("CONF_CROSS_SOURCE_CONFLICT");
        assertThat(conflictRes.run().blockingCount()).isGreaterThan(0);

        // 4. Separate SUPPLEMENTARY sitting -> INFO_DISTINCT_EXAM_SITTING, zero conflict blockers
        long suppCand = stageAndConfirm(f, SourceKind.FILE, "supp-bytes".getBytes(StandardCharsets.UTF_8),
                f.suppExamContextId(), f.suppReleaseId(), List.of(
                        subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                                "88", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("88"), "O"),
                        subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                                "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                        subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                                "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
                ));
        ValidationRunResult suppRes = validationEngine.validateConfirmedPartition(
                f.collegeId(), suppCand, "PART-A", 1, 0, 1L, null, "a".repeat(64));
        assertThat(suppRes.run().blockingCount()).isZero();
        assertThat(suppRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("INFO_DISTINCT_EXAM_SITTING")
                .doesNotContain("CONF_CROSS_SOURCE_CONFLICT");
    }

    @Test
    void obs83_publicationComponentCompletenessPolicyMetricsAmendmentLineageAndEnrollmentIsolation() {
        // OBS-83-01: PARTIAL release declaring TH under CALCULATE_FROM_DATA must still enforce required components (no blanket skip)
        Fixture fCalc = createFixture(Mode.CALCULATE_FROM_DATA);
        long partialMissingExtCand = stageAndConfirm(fCalc, SourceKind.MANUAL, null, fCalc.examContextId(), fCalc.partialTheoryReleaseId(), List.of(
                subjectObs("PART-A", fCalc.theoryCsId(), "TH" + fCalc.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null)
        ));
        ValidationRunResult partialCompRes = validationEngine.validateConfirmedPartition(
                fCalc.collegeId(), partialMissingExtCand, "PART-A", 1, 0, 1L, null, "b".repeat(64));
        assertThat(partialCompRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("VAL_MISSING_REQUIRED_COMPONENT");

        // OBS-83-01: Ambiguous PARTIAL declared_coverage emits COMP_AMBIGUOUS_PUBLICATION_COVERAGE
        long ambigRelId = ((Number) refService.createRelease(fCalc.examContextId(),
                new PublicationRelease(null, "AMBIG-" + fCalc.seqTag(), LocalDate.now(), CoverageKind.PARTIAL, "UNRESOLVABLE_TOKEN", "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long ambigCand = stageAndConfirm(fCalc, SourceKind.MANUAL, null, fCalc.examContextId(), ambigRelId, List.of(
                subjectObs("PART-A", fCalc.theoryCsId(), "TH" + fCalc.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null)
        ));
        ValidationRunResult ambigRes = validationEngine.validateConfirmedPartition(
                fCalc.collegeId(), ambigCand, "PART-A", 1, 0, 1L, null, "c".repeat(64));
        assertThat(ambigRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_AMBIGUOUS_PUBLICATION_COVERAGE");

        // OBS-83-02: IMPORT_OFFICIAL with both MARKS and GRADE officialReported=true rejects subject missing official GRADE
        Fixture fOff = createFixture(Mode.IMPORT_OFFICIAL);
        long offMissingGradeCand = stageAndConfirm(fOff, SourceKind.FILE, null, fOff.examContextId(), fOff.fullReleaseId(), List.of(
                subjectObs("PART-A", fOff.theoryCsId(), "TH" + fOff.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "80", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("80"), null),
                subjectObs("PART-A", fOff.labCsId(), "LB" + fOff.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                subjectObs("PART-A", fOff.nonCreditCsId(), "NC" + fOff.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
        ));
        ValidationRunResult offRes = validationEngine.validateConfirmedPartition(
                fOff.collegeId(), offMissingGradeCand, "PART-A", 1, 0, 1L, null, "d".repeat(64));
        assertThat(offRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_MISSING_OFFICIAL_OUTCOME");

        // OBS-83-03: Amended release declaring TH rejects observation for LB (outside declared coverage)
        long outOfScopeAmendCand = stageAndConfirm(fOff, SourceKind.FILE, null, fOff.examContextId(), fOff.amendedReleaseId(), List.of(
                subjectObs("PART-A", fOff.labCsId(), "LB" + fOff.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                        "48", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("48"), "A")
        ));
        ValidationRunResult amendScopeRes = validationEngine.validateConfirmedPartition(
                fOff.collegeId(), outOfScopeAmendCand, "PART-A", 1, 0, 1L, null, "e".repeat(64));
        assertThat(amendScopeRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("COMP_OUTSIDE_DECLARED_COVERAGE");

        // OBS-83-03: Two conflicting candidates in the SAME amended release still emit CONF_CROSS_SOURCE_CONFLICT
        stageAndConfirm(fOff, SourceKind.FILE, "am1".getBytes(StandardCharsets.UTF_8), fOff.examContextId(), fOff.amendedReleaseId(), List.of(
                subjectObs("PART-A", fOff.theoryCsId(), "TH" + fOff.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "82", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("82"), "O")
        ));
        long sameAmendConflictCand = stageAndConfirm(fOff, SourceKind.MANUAL, null, fOff.examContextId(), fOff.amendedReleaseId(), List.of(
                subjectObs("PART-A", fOff.theoryCsId(), "TH" + fOff.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                        "90", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("90"), "O")
        ));
        ValidationRunResult sameAmendRes = validationEngine.validateConfirmedPartition(
                fOff.collegeId(), sameAmendConflictCand, "PART-A", 1, 0, 1L, null, "f".repeat(64));
        assertThat(sameAmendRes.issues().stream().map(ValidationIssueView::issueCode))
                .contains("CONF_CROSS_SOURCE_CONFLICT");

        // OBS-83-04: Separate enrollmentId for the same studentId does NOT produce false cross-source conflict
        long studentId = jdbc.queryForObject("SELECT student_id FROM student_enrollments WHERE id = ?", Long.class, fOff.enrollmentId());
        long courseId = jdbc.queryForObject("SELECT course_id FROM student_enrollments WHERE id = ?", Long.class, fOff.enrollmentId());
        long ayId = jdbc.queryForObject("SELECT academic_year_id FROM student_enrollments WHERE id = ?", Long.class, fOff.enrollmentId());
        long batchId = jdbc.queryForObject("SELECT batch_id FROM student_enrollments WHERE id = ?", Long.class, fOff.enrollmentId());
        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, fOff.collegeId(), studentId, courseId, fOff.curriculumId(), ayId, batchId, "0083-ALT-" + fOff.seqTag());
        long secondEnrId = last("student_enrollments", fOff.collegeId());
        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, fOff.collegeId(), secondEnrId, fOff.curriculumId(), fOff.semesterId(), ayId);
        long secondSemEnrId = last("student_semester_enrollments", fOff.collegeId());
        for (long csId : List.of(fOff.theoryCsId(), fOff.labCsId(), fOff.nonCreditCsId())) {
            jdbc.update("""
                    INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                        snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                    SELECT college_id, ?, id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits
                    FROM curriculum_subjects WHERE id = ?
                    """, secondSemEnrId, csId);
        }
        asUser(fOff.owner());
        SourceSummary altSrc = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL, "alt-" + nextSeq(), null, null, null,
                "v1", "map-alt-" + nextSeq(), RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                new MockHttpServletRequest());
        CandidateDetail altStaged = stagingService.stageCandidate(new CandidateStageCommand(
                null, null, altSrc.id(), CandidateState.PREVIEW, "FULL", "v1", "map-alt-" + nextSeq(),
                new AcademicContextInput(secondEnrId, fOff.examContextId(), fOff.fullReleaseId(), fOff.authorityScopeId(),
                        null, null, "REG-1", List.of(fOff.theoryCsId(), fOff.labCsId(), fOff.nonCreditCsId()), null, null),
                List.of(
                        subjectObs("PART-A", fOff.theoryCsId(), "TH" + fOff.seqTag(), UnitType.THEORY, null, MetricCode.MARKS,
                                "65", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("65"), "A"),
                        subjectObs("PART-A", fOff.labCsId(), "LB" + fOff.seqTag(), UnitType.LAB, null, MetricCode.MARKS,
                                "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A"),
                        subjectObs("PART-A", fOff.nonCreditCsId(), "NC" + fOff.seqTag(), UnitType.SEMINAR, null, MetricCode.MARKS,
                                "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O")
                ),
                List.of()), new MockHttpServletRequest());
        stagingService.confirmCandidate(altStaged.candidate().id(), new ConfirmCommand(
                altStaged.candidate().currentRevision(), altStaged.candidate().currentPreviewDigest(),
                List.of("PART-A"), UUID.randomUUID().toString(), altStaged.candidate().version()),
                new MockHttpServletRequest());
        ValidationRunResult altEnrRes = validationEngine.validateConfirmedPartition(
                fOff.collegeId(), altStaged.candidate().id(), "PART-A", 1, 0, 1L, null, "0".repeat(64));
        assertThat(altEnrRes.run().blockingCount()).isZero();
        assertThat(altEnrRes.issues().stream().map(ValidationIssueView::issueCode))
                .doesNotContain("CONF_CROSS_SOURCE_CONFLICT");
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
        ObservationScope scope = componentCode == null ? ObservationScope.SUBJECT : ObservationScope.COMPONENT;
        return new ObservationInput(
                partitionKey, scope, unitType, curriculumSubjectId, subjectCode,
                componentCode, metricCode, "manual:" + nextSeq(), rawToken, rawType, disp,
                normDec, null, grade, null, null, null,
                null, subjectCode + ":" + (componentCode == null ? "SUBJECT" : componentCode));
    }

    private long stageAndConfirm(
            Fixture f, SourceKind sourceKind, byte[] fileContent,
            long examContextId, long releaseId, List<ObservationInput> observations) {
        asUser(f.owner());
        byte[] effectiveContent = sourceKind == SourceKind.FILE && fileContent == null
                ? ("ht,marks\n0083-" + nextSeq() + ",80\n").getBytes(StandardCharsets.UTF_8)
                : fileContent;
        SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                sourceKind, "ref-" + nextSeq(),
                sourceKind == SourceKind.FILE ? "res.csv" : null,
                sourceKind == SourceKind.FILE ? "text/csv" : null,
                effectiveContent,
                "v1", "map-" + nextSeq(), RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                new MockHttpServletRequest());
        AcademicContextInput ctx = new AcademicContextInput(
                f.enrollmentId(), examContextId, releaseId, f.authorityScopeId(),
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
        return staged.candidate().id();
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
            long nonCreditCsId,
            long unselectedElectiveCsId,
            long authorityScopeId,
            long examContextId,
            long fullReleaseId,
            long partialTheoryReleaseId,
            long amendedReleaseId,
            long suppExamContextId,
            long suppReleaseId) {}

    private Fixture createFixture(Mode mode) {
        int n = nextSeq();
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Col83 " + n, "C83-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','83','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner83-" + n + "@test.local");
        long userId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(
                userId, "owner83-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);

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
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0083" + n);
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
        long fullRelId = ((Number) refService.createRelease(examId,
                new PublicationRelease(null, "FULL-" + n, today, CoverageKind.FULL, "ALL", "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long partialRelId = ((Number) refService.createRelease(examId,
                new PublicationRelease(null, "PART-" + n, today, CoverageKind.PARTIAL, "TH" + n, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long amendedRelId = ((Number) refService.createRelease(examId,
                new PublicationRelease(fullRelId, "AMEND-" + n, today.plusDays(1), CoverageKind.PARTIAL, "TH" + n, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();

        long suppExamId = ((Number) refService.createExam(
                new ExamContext(batchId, semesterId, ayId, "SUPP-" + n, ExamKind.SUPPLEMENTARY, today.plusDays(10), "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long suppRelId = ((Number) refService.createRelease(suppExamId,
                new PublicationRelease(null, "SUPP-REL-" + n, today.plusDays(10), CoverageKind.FULL, "ALL", "Test"),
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
                preview.confirmationDigest(), true, "Init", "init-83-" + n), new MockHttpServletRequest());

        return new Fixture(
                n, collegeId, owner, curriculumId, semesterId, enrollmentId,
                theoryCsId, labCsId, nonCreditCsId, unselectedElectiveCsId,
                scopeId, examId, fullRelId, partialRelId, amendedRelId, suppExamId, suppRelId);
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
