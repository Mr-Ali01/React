package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ActivationCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.ImpactCommand;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Operation;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Preview;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.Selection;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Component;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Configuration;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.CreditRule;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Draft;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DraftPatch;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.ExceptionalStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Grade;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.GradeAlias;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Metric;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.NewDraft;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.NewPolicy;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Outcome;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Policy;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Rounding;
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
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueSeverity;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationIssueView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationRunStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.WarningKind;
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
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultPolicyValidationEngineIntegrationTest {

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
                    .withDatabaseName("acadlytic_82_" + suffix)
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
            String schema = "acadlytic_82_" + suffix;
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
        assertThat(activeJdbcUrl).startsWith(ds.getUrl().substring(0, ds.getUrl().indexOf('?')));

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
    void unconfirmedPartitionAndCrossTenantRejectedAndAutoWorkerRemainsDisabled() {
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();
        Fixture f = createFixture(Mode.IMPORT_OFFICIAL);

        CandidateDetail draft = stagePreview(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, null, null, null, null)
        ));
        long draftCandidateId = draft.candidate().id();
        assertThatThrownBy(() -> validationEngine.validateConfirmedPartition(
                f.collegeId(), draftCandidateId, "PART-A", 1, 0, 1L, null, "d".repeat(64)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Only confirmed staged partitions");

        assertThatThrownBy(() -> validationEngine.validateConfirmedPartition(
                f.collegeId() + 99999L, draftCandidateId, "PART-A", 1, 0, 1L, null, "d".repeat(64)))
                .isInstanceOf(AppException.class);
    }

    @Test
    void historicalContextPolicyAndVariableSubjectsWithDirectionalEquivalenceValidateCleanly() {
        Fixture f = createFixture(Mode.IMPORT_AND_VERIFY);
        // Student also has a Semester 2 placement which must NOT override Semester 1 historical placement
        long sem2Id = insertSemester(f.collegeId(), f.curriculumId(), 2);
        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,2,'ACTIVE')
                """, f.collegeId(), f.enrollmentId(), f.curriculumId(), sem2Id, f.academicYearId());

        // Directional equivalence: unallocatedLegacyCsId -> allocatedEquivTargetCsId (forward only, distinct from theoryCsId)
        long equivTargetCsId = insertSubjectAndCs(f.collegeId(), f.curriculumId(), f.semesterId(), "EQT" + f.seqTag(), "THEORY", "CORE", "2.00", null);
        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                SELECT college_id, (SELECT MAX(id) FROM student_semester_enrollments WHERE enrollment_id=? AND semester_id=?),
                       id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits
                FROM curriculum_subjects WHERE id = ?
                """, f.enrollmentId(), f.semesterId(), equivTargetCsId);
        jdbc.update("""
                INSERT INTO result_subject_equivalence(college_id,authority_scope_id,source_assignment_id,target_assignment_id,valid_from,evidence)
                VALUES(?,?,?,?,?,'Approved equivalence')
                """, f.collegeId(), f.authorityScopeId(), f.unallocatedLegacyCsId(), equivTargetCsId, LocalDate.now().minusDays(10));

        List<ObservationInput> obs = List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24.50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24.50"), null, null, null, null, null),
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "58.25", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("58.25"), "DIST", dt("70.00"), dt("3.50"), dt("3.50"), dt("3.50")),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null, null, null, null),
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, "EXT", MetricCode.MARKS,
                        "45", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("45"), "A", dt("70.00"), dt("1.50"), dt("1.50"), dt("1.50")),
                subjectObs("PART-A", f.practicalCsId(), "PR" + f.seqTag(), UnitType.PRACTICAL, "INT", MetricCode.MARKS,
                        "0", RawValueType.NUMERIC_TEXT, ValueDisposition.ZERO, dt("0"), null, null, null, null, null),
                subjectObs("PART-A", f.practicalCsId(), "PR" + f.seqTag(), UnitType.PRACTICAL, "EXT", MetricCode.MARKS,
                        "0", RawValueType.NUMERIC_TEXT, ValueDisposition.ZERO, dt("0"), "F", dt("70.00"), dt("1.00"), dt("0"), dt("1.00")),
                subjectObs("PART-A", f.projectCsId(), "PJ" + f.seqTag(), UnitType.PROJECT, "INT", MetricCode.MARKS,
                        "AB", RawValueType.STATUS_TOKEN, ValueDisposition.ABSENT, null, null, null, null, null, null),
                subjectObs("PART-A", f.projectCsId(), "PJ" + f.seqTag(), UnitType.PROJECT, "EXT", MetricCode.MARKS,
                        "AB", RawValueType.STATUS_TOKEN, ValueDisposition.ABSENT, null, null, null, dt("2.00"), dt("0"), dt("2.00")),
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "NA", RawValueType.NOT_APPLICABLE, ValueDisposition.NOT_APPLICABLE, null, "O", dt("70.00"), dt("0"), dt("0"), dt("0")),
                subjectObs("PART-A", f.selectedElectiveCsId(), "EL1-" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null, null, null, null),
                subjectObs("PART-A", f.selectedElectiveCsId(), "EL1-" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("50"), "A", dt("70.00"), dt("3.00"), dt("3.00"), dt("3.00")),
                subjectObs("PART-A", f.unallocatedLegacyCsId(), "LEG" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "18", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("18"), null, null, null, null, null),
                subjectObs("PART-A", f.unallocatedLegacyCsId(), "LEG" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "42", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("42"), "A", dt("70.00"), dt("2.00"), dt("2.00"), dt("2.00"))
        );

        long candidateId = stageAndConfirm(f, obs);
        ValidationRunResult run1 = validationEngine.validateConfirmedPartition(
                f.collegeId(), candidateId, "PART-A", 1, 0, 1L, null, "a".repeat(64));

        assertThat(run1.run().status()).isEqualTo(ValidationRunStatus.COMPLETED);
        assertThat(run1.run().policyVersionId()).isEqualTo(f.policyVersionId());
        assertThat(run1.issues().stream().filter(i -> i.severity() == ValidationIssueSeverity.BLOCKING).toList()).isEmpty();
        assertThat(run1.run().blockingCount()).isZero();
        assertThat(run1.run().ackRequiredWarningCount()).isZero();

        ValidationRunResult run2 = validationEngine.validateConfirmedPartition(
                f.collegeId(), candidateId, "PART-A", 1, 0, 2L, null, "a".repeat(64));
        assertThat(run2.run().validationDigest()).isEqualTo(run1.run().validationDigest());

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_observation WHERE college_id = ? AND candidate_id = ?",
                Integer.class, f.collegeId(), candidateId)).isEqualTo(obs.size());
    }

    @Test
    void detectsInvalidMarksGradesCreditsComponentsExceptionalStatesAndUnselectedElectives() {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);
        List<ObservationInput> obs = List.of(
                // Unselected elective -> VAL_UNALLOCATED_SUBJECT
                subjectObs("PART-A", f.unselectedElectiveCsId(), "EL2-" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null, null, null, null),
                // Negative INT marks + scale 4 (>2 output rounding) on theoryCsId (missing EXT -> VAL_MISSING_REQUIRED_COMPONENT)
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "-5.1234", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("-5.1234"), null, null, null, null, null),
                // Marks exceed max (500 > 70) + unknown grade + earned > assigned + eligible > assigned
                subjectObs("PART-A", f.labCsId(), "LB" + f.seqTag(), UnitType.LAB, "EXT", MetricCode.MARKS,
                        "500", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("500"), "ZZZ", null, dt("2.00"), dt("3.00"), dt("2.50")),
                // Grade point > pointMax (12.50 > 10.00)
                subjectObs("PART-A", f.selectedElectiveCsId(), "EL1-" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.GRADE_POINTS,
                        "12.50", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("12.50"), null, null, null, null, null),
                // Non-credit earned > 0 -> VAL_NON_CREDIT_EARNED_POSITIVE (ACK_REQUIRED warning)
                subjectObs("PART-A", f.nonCreditCsId(), "NC" + f.seqTag(), UnitType.SEMINAR, "EXT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), "O", null, dt("0.00"), dt("1.00"), dt("0.00")),
                // Unknown component + unknown token + unsupported WITHHELD status
                subjectObs("PART-A", f.practicalCsId(), "PR" + f.seqTag(), UnitType.PRACTICAL, "BOGUS", MetricCode.MARKS,
                        "10", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("10"), null, null, null, null, null),
                subjectObs("PART-A", f.projectCsId(), "PJ" + f.seqTag(), UnitType.PROJECT, "EXT", MetricCode.MARKS,
                        "???", RawValueType.UNKNOWN, ValueDisposition.UNKNOWN_TOKEN, null, null, null, null, null, null),
                subjectObs("PART-A", f.selectedElectiveCsId(), "EL1-" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "WH", RawValueType.STATUS_TOKEN, ValueDisposition.WITHHELD, null, null, null, null, null, null)
        );

        long candidateId = stageAndConfirm(f, obs);
        ValidationRunResult res = validationEngine.validateConfirmedPartition(
                f.collegeId(), candidateId, "PART-A", 1, 0, 1L, null, "b".repeat(64));

        List<String> codes = res.issues().stream().map(ValidationIssueView::issueCode).toList();
        assertThat(codes).contains(
                "VAL_UNALLOCATED_SUBJECT",
                "VAL_MISSING_REQUIRED_COMPONENT",
                "VAL_NEGATIVE_VALUE",
                "VAL_PRECISION_EXCEEDS_OUTPUT_SCALE",
                "VAL_MARKS_EXCEED_MAX",
                "VAL_UNKNOWN_GRADE",
                "VAL_GRADE_POINT_OUT_OF_RANGE",
                "VAL_CREDIT_EARNED_EXCEEDS_ASSIGNED",
                "VAL_CREDIT_ELIGIBLE_EXCEEDS_ASSIGNED",
                "VAL_NON_CREDIT_EARNED_POSITIVE",
                "VAL_UNKNOWN_COMPONENT",
                "VAL_UNKNOWN_TOKEN",
                "VAL_UNSUPPORTED_EXCEPTIONAL_STATUS"
        );

        ValidationIssueView nonCreditWarn = res.issues().stream()
                .filter(i -> "VAL_NON_CREDIT_EARNED_POSITIVE".equals(i.issueCode()))
                .findFirst().orElseThrow();
        assertThat(nonCreditWarn.severity()).isEqualTo(ValidationIssueSeverity.WARNING);
        assertThat(nonCreditWarn.warningKind()).isEqualTo(WarningKind.ACK_REQUIRED);
        assertThat(nonCreditWarn.warningFingerprint()).hasSize(64);

        ValidationIssueView precisionWarn = res.issues().stream()
                .filter(i -> "VAL_PRECISION_EXCEEDS_OUTPUT_SCALE".equals(i.issueCode()))
                .findFirst().orElseThrow();
        assertThat(precisionWarn.severity()).isEqualTo(ValidationIssueSeverity.WARNING);
        assertThat(precisionWarn.warningKind()).isEqualTo(WarningKind.ADVISORY);
    }

    @Test
    void seniorEntryWithoutHistoricalPlacementProducesBlockingFindingAndImportOfficialSkipsRequiredComponentCheck() {
        Fixture f = createFixture(Mode.IMPORT_OFFICIAL);
        long candidateId = stageAndConfirm(f, List.of(
                new ObservationInput("PART-A", ObservationScope.AGGREGATE, null, null, null, null,
                        MetricCode.GRADE, "manual:0", "O", RawValueType.GRADE_TEXT, ValueDisposition.GRADE_ONLY,
                        null, null, "O", null, null, null, null, "AGGREGATE")
        ));
        // Simulate missing/invalidated historical semester placement after confirmation (e.g. Senior Entry / dependency change)
        jdbc.update("DELETE FROM student_subject_allocations WHERE college_id = ?", f.collegeId());
        jdbc.update("DELETE FROM student_semester_enrollments WHERE college_id = ?", f.collegeId());

        ValidationRunResult res = validationEngine.validateConfirmedPartition(
                f.collegeId(), candidateId, "PART-A", 1, 0, 1L, null, "c".repeat(64));
        List<String> codes = res.issues().stream().map(ValidationIssueView::issueCode).toList();
        assertThat(codes).contains("VAL_HISTORICAL_PLACEMENT_MISSING");
        assertThat(codes).doesNotContain("VAL_MISSING_REQUIRED_COMPONENT");
    }

    @Test
    void obs82_partialCoverageAuthoritativeMaxGradePointMismatchAndEffectiveDatedEquivalence() {
        Fixture f = createFixture(Mode.CALCULATE_FROM_DATA);

        // OBS-82-01: PARTIAL release with only INT component must NOT emit false VAL_MISSING_REQUIRED_COMPONENT
        jdbc.update("UPDATE result_publication_release SET coverage_kind = 'PARTIAL', declared_coverage = 'INT only' WHERE id = ?",
                f.publicationReleaseId());
        long partialCandId = stageAndConfirm(f, List.of(
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "24", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("24"), null, dt("30"), null, null, null)
        ));
        ValidationRunResult partialRun = validationEngine.validateConfirmedPartition(
                f.collegeId(), partialCandId, "PART-A", 1, 0, 1L, null, "e".repeat(64));
        assertThat(partialRun.issues()).isEmpty();

        // Restore FULL coverage and test OBS-82-02, OBS-82-03, OBS-82-05
        jdbc.update("UPDATE result_publication_release SET coverage_kind = 'FULL' WHERE id = ?", f.publicationReleaseId());

        // Expired equivalence (valid_to in the past) -> must NOT match -> VAL_UNALLOCATED_SUBJECT
        jdbc.update("""
                INSERT INTO result_subject_equivalence(college_id,authority_scope_id,source_assignment_id,target_assignment_id,valid_from,valid_to,evidence)
                VALUES(?,?,?,?,?,?,'Expired')
                """, f.collegeId(), f.authorityScopeId(), f.unallocatedLegacyCsId(), f.theoryCsId(),
                LocalDate.now().minusDays(30), LocalDate.now().minusDays(5));

        // Ambiguous equivalence: another unallocated subject with TWO active equivalences to allocated subjects
        long ambigCsId = insertSubjectAndCs(f.collegeId(), f.curriculumId(), f.semesterId(), "AMB" + f.seqTag(), "THEORY", "CORE", "2.00", null);
        jdbc.update("""
                INSERT INTO result_subject_equivalence(college_id,authority_scope_id,source_assignment_id,target_assignment_id,valid_from,evidence)
                VALUES(?,?,?,?,?,'Eq1'), (?,?,?,?,?,'Eq2')
                """,
                f.collegeId(), f.authorityScopeId(), ambigCsId, f.theoryCsId(), LocalDate.now().minusDays(10),
                f.collegeId(), f.authorityScopeId(), ambigCsId, f.labCsId(), LocalDate.now().minusDays(10));

        long cand2Id = stageAndConfirm(f, List.of(
                // OBS-82-02: Imported max 1000 must NOT override authoritative component max 70; 120 > 70 -> both INCONSISTENT_MAX_MARKS & MARKS_EXCEED_MAX
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "EXT", MetricCode.MARKS,
                        "120", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("120"), null, dt("1000"), null, null, null),
                // OBS-82-03: GRADE_POINTS 8.00 paired with grade 'O' (points=10) -> VAL_GRADE_POINT_MISMATCH
                subjectObs("PART-A", f.theoryCsId(), "TH" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.GRADE_POINTS,
                        "8.00", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("8.00"), "O", null, null, null, null),
                // OBS-82-05: Expired equivalence -> VAL_UNALLOCATED_SUBJECT
                subjectObs("PART-A", f.unallocatedLegacyCsId(), "LEG" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null, null, null, null),
                // OBS-82-05: Ambiguous equivalence -> VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE
                subjectObs("PART-A", ambigCsId, "AMB" + f.seqTag(), UnitType.THEORY, "INT", MetricCode.MARKS,
                        "20", RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, dt("20"), null, null, null, null, null)
        ));

        ValidationRunResult run2 = validationEngine.validateConfirmedPartition(
                f.collegeId(), cand2Id, "PART-A", 1, 0, 1L, null, "f".repeat(64));
        List<String> codes = run2.issues().stream().map(ValidationIssueView::issueCode).toList();
        assertThat(codes).contains(
                "VAL_INCONSISTENT_MAX_MARKS",
                "VAL_MARKS_EXCEED_MAX",
                "VAL_GRADE_POINT_MISMATCH",
                "VAL_UNALLOCATED_SUBJECT",
                "VAL_AMBIGUOUS_SUBJECT_EQUIVALENCE"
        );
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
            RawValueType rawType, ValueDisposition disp, DecimalText normDec, String grade,
            DecimalText maxDec, DecimalText assigned, DecimalText earned, DecimalText eligible) {
        return new ObservationInput(
                partitionKey, ObservationScope.COMPONENT, unitType, curriculumSubjectId, subjectCode,
                componentCode, metricCode, "manual:" + nextSeq(), rawToken, rawType, disp,
                normDec, maxDec, grade, assigned, earned, eligible,
                null, subjectCode + ":" + componentCode);
    }

    private CandidateDetail stagePreview(Fixture f, List<ObservationInput> observations) {
        asUser(f.owner());
        SourceSummary src = stagingService.registerSource(new SourceRegistrationCommand(
                SourceKind.MANUAL, "m-" + nextSeq(), null, null, null,
                "v1", "map-" + nextSeq(), RetentionClass.MANUAL_DRAFT, false, Map.of("actor", "owner")),
                new MockHttpServletRequest());
        AcademicContextInput ctx = new AcademicContextInput(
                f.enrollmentId(), f.examContextId(), f.publicationReleaseId(), f.authorityScopeId(),
                null, null, "REG-1",
                List.of(f.theoryCsId(), f.labCsId(), f.practicalCsId(), f.projectCsId(), f.nonCreditCsId(), f.selectedElectiveCsId()),
                null, null);
        return stagingService.stageCandidate(new CandidateStageCommand(
                null, null, src.id(), CandidateState.PREVIEW, "FULL", "v1", "map-" + nextSeq(),
                ctx, observations, List.of()),
                new MockHttpServletRequest());
    }

    private long stageAndConfirm(Fixture f, List<ObservationInput> observations) {
        CandidateDetail staged = stagePreview(f, observations);
        asUser(f.owner());
        stagingService.confirmCandidate(staged.candidate().id(), new ConfirmCommand(
                staged.candidate().currentRevision(),
                staged.candidate().currentPreviewDigest(),
                List.of("PART-A"),
                UUID.randomUUID().toString(),
                staged.candidate().version()),
                new MockHttpServletRequest());
        return staged.candidate().id();
    }

    private long insertSemester(long collegeId, long curriculumId, int num) {
        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,?,?)",
                collegeId, curriculumId, num, "Sem " + num);
        return last("semesters", collegeId);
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
            long courseId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            long batchId,
            long studentId,
            long enrollmentId,
            long theoryCsId,
            long labCsId,
            long practicalCsId,
            long projectCsId,
            long nonCreditCsId,
            long selectedElectiveCsId,
            long unselectedElectiveCsId,
            long unallocatedLegacyCsId,
            long authorityScopeId,
            long examContextId,
            long publicationReleaseId,
            long policyVersionId) {}

    private Fixture createFixture(Mode mode) {
        int n = nextSeq();
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES(?,?,'APPROVED','ACTIVE')",
                "Col82 " + n, "C82-" + n);
        long collegeId = jdbc.queryForObject("SELECT MAX(id) FROM colleges", Long.class);
        jdbc.update("""
                INSERT INTO users(college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES(?,?,'h','Owner','82','COLLEGE_OWNER','ACTIVE',UTC_TIMESTAMP(6))
                """, collegeId, "owner82-" + n + "@test.local");
        long userId = last("users", collegeId);
        AcadlyticUserPrincipal owner = new AcadlyticUserPrincipal(
                userId, "owner82-" + n + "@test.local", Role.COLLEGE_OWNER, collegeId);

        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES(?,?,?,'UG',4)",
                collegeId, "CRS" + n, "Course " + n);
        long courseId = last("courses", collegeId);

        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,1,'v1',?,?,'UG',4,'PUBLISHED')
                """, collegeId, courseId, "CRS" + n, "Course " + n);
        long curriculumId = last("curricula", collegeId);

        long semesterId = insertSemester(collegeId, curriculumId, 1);

        jdbc.update("""
                INSERT INTO elective_groups(college_id,curriculum_id,semester_id,code,name,min_select_count,max_select_count,required_credits)
                VALUES(?,?,?,?,?,1,2,3.00)
                """, collegeId, curriculumId, semesterId, "EG" + n, "Elective Group " + n);
        long electiveGroupId = last("elective_groups", collegeId);

        long theoryCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "TH" + n, "THEORY", "CORE", "4.00", null);
        long labCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "LB" + n, "LAB", "CORE", "1.50", null);
        long practicalCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "PR" + n, "PRACTICAL", "CORE", "1.00", null);
        long projectCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "PJ" + n, "PROJECT", "CORE", "2.00", null);
        long nonCreditCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "NC" + n, "SEMINAR", "NON_CREDIT", "0.00", null);
        long selectedElectiveCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "EL1-" + n, "THEORY", "ELECTIVE", "3.00", electiveGroupId);
        long unselectedElectiveCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "EL2-" + n, "THEORY", "ELECTIVE", "3.00", electiveGroupId);
        long unallocatedLegacyCsId = insertSubjectAndCs(collegeId, curriculumId, semesterId, "LEG" + n, "THEORY", "CORE", "2.00", null);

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
                """, collegeId, studentId, courseId, curriculumId, ayId, batchId, "0082" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, ayId);
        long semEnrId = last("student_semester_enrollments", collegeId);

        for (long csId : List.of(theoryCsId, labCsId, practicalCsId, projectCsId, nonCreditCsId, selectedElectiveCsId)) {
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
                new ExamContext(batchId, semesterId, ayId, "EX" + n, ExamKind.REGULAR, today, "Test"),
                new MockHttpServletRequest()).get("id")).longValue();
        long releaseId = ((Number) refService.createRelease(examId,
                new PublicationRelease(null, "RL" + n, today, CoverageKind.FULL, "All", "Test"),
                new MockHttpServletRequest()).get("id")).longValue();

        Policy pol = policyService.createPolicy(new NewPolicy("P" + n, "Policy " + n), new MockHttpServletRequest());
        Draft created = policyService.createDraft(pol.id(), new NewDraft(null, null), new MockHttpServletRequest());
        long versionId = created.version().id();

        List<com.acadlytic.modules.results.dto.ResultPolicyDtos.CalculationRule> rules = (mode == Mode.IMPORT_OFFICIAL)
                ? List.of()
                : List.of(new com.acadlytic.modules.results.dto.ResultPolicyDtos.CalculationRule(
                        MetricCode.MARKS,
                        com.acadlytic.modules.results.dto.ResultPolicyDtos.Family.ADDITIVE_COMPONENTS,
                        com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus.VERIFIED,
                        "Test additive",
                        new com.acadlytic.modules.results.dto.ResultPolicyDtos.RuleParameters(
                                null, null, null, null, null, null, List.of("INT", "EXT"), List.of())));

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
                List.of(new GradeAlias("DIST", "O")),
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
                preview.confirmationDigest(), true, "Init", "init-82-" + n), new MockHttpServletRequest());

        return new Fixture(
                n, collegeId, owner, courseId, curriculumId, semesterId, ayId, batchId, studentId, enrollmentId,
                theoryCsId, labCsId, practicalCsId, projectCsId, nonCreditCsId,
                selectedElectiveCsId, unselectedElectiveCsId, unallocatedLegacyCsId,
                scopeId, examId, releaseId, versionId);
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
