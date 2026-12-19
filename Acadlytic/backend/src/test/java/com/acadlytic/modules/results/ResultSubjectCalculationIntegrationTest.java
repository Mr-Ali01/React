package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultSubjectCalculationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository repo;
    private ResultSubjectCalculationService calcService;

    private long collegeId;
    private long userId;
    private long revisionId;
    private long sourcePartitionId;
    private long canonicalSubjectId;
    private long policyVersionId;

    @BeforeAll
    void setup() {
        String directory = System.getProperty("result.test.isolated-datadir");
        assertThat(directory).isNotBlank();
        Path dir = Path.of(directory).toAbsolutePath().normalize();
        assertThat(dir.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();

        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);

        String schema = "acadlytic_92_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        DriverManagerDataSource ds = new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
        jdbc = new JdbcTemplate(ds);

        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("24").load().migrate();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class)).isEqualTo(98);

        seedMinimalFixtures();

        runtime = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + ds.getUrl(),
                "--spring.datasource.username=root",
                "--spring.datasource.password=",
                "--spring.flyway.enabled=false",
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.results.processing.enabled=false",
                "--app.results.records.enabled=false");

        repo = runtime.getBean(ResultProcessingFoundationRepository.class);
        calcService = runtime.getBean(ResultSubjectCalculationService.class);
    }

    @AfterAll
    void tearDown() {
        if (runtime != null) runtime.close();
    }

    private void seedMinimalFixtures() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'College 92', 'ACTIVE', 'APPROVED')", "C92_" + suffix);
        collegeId = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C92_" + suffix);
        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES (?, ?, 'h', 'O', '92', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeId, "o92_" + suffix + "@test.local");
        userId = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS92', 'CS', 'UG', 6)", collegeId);
        long courseId = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS92', 'CS', 'UG', 6, 'PUBLISHED')", collegeId, courseId);
        long currId = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1')", collegeId, currId);
        long semId = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeId);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'B26', 60)", collegeId, courseId, currId, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'S92', 'Algo', 'THEORY')", collegeId);
        long subjId = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'S92', 'Algo', 'THEORY', 'CORE', 4.00)",
                collegeId, currId, semId, subjId);
        canonicalSubjectId = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST92', 'Stu 92', 'ACTIVE')", collegeId);
        long stuId = jdbc.queryForObject("SELECT id FROM students WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '009201', 'ACTIVE')",
                collegeId, stuId, courseId, currId, ayId, batchId);
        long enrId = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU92', 'Auth 92', 'AUTONOMOUS', 'ev')", collegeId);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG92', 1, 'Reg 92', 'ev')", collegeId, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeId, regId, courseId);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15')",
                collegeId, scopeId, batchId, currId, semId, ayId);
        long examId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL')",
                collegeId, examId);
        long relId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P92', 'Policy 92')", collegeId);
        long polId = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id) VALUES (?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?)",
                collegeId, polId, authId, regId);
        policyVersionId = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', 'm92', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeId, userId);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeId, srcId, enrId, stuId, courseId, batchId, currId, semId, ayId, authId, scopeId, examId, relId, policyVersionId, userId);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeId, candId, srcId, userId);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', 'idem92', TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeId, candId, candRevId, userId);
        long recId = jdbc.queryForObject("SELECT id FROM result_confirmation_receipt WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_validation_run (college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, policy_version_id, dependency_digest, validation_digest, status, executed_at) VALUES (?, ?, 'P1', 1, 0, 1, ?, REPEAT('b', 64), REPEAT('d', 64), 'COMPLETED', UTC_TIMESTAMP(6))",
                collegeId, candId, policyVersionId);
        long valRunId = jdbc.queryForObject("SELECT id FROM result_validation_run WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO result_processing_request (college_id, idempotency_key, request_scope_json, request_payload_digest, preview_digest, dependency_digest, status, claim_token, claim_generation, lease_expires_at, requested_by_user_id, started_at) VALUES (?, 'req92', '{}', REPEAT('1', 64), REPEAT('2', 64), REPEAT('3', 64), 'IN_PROGRESS', 'tok', 1, UTC_TIMESTAMP(6) + INTERVAL 5 MINUTE, ?, UTC_TIMESTAMP(6))",
                collegeId, userId);
        long reqId = jdbc.queryForObject("SELECT id FROM result_processing_request WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_exam_attempt (college_id, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, exam_context_id, exam_kind, attempt_number, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'REGULAR', 1, UTC_TIMESTAMP(6))",
                collegeId, enrId, stuId, courseId, batchId, currId, semId, ayId, examId);
        long attId = jdbc.queryForObject("SELECT id FROM result_exam_attempt WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_authoritative_revision (college_id, attempt_id, revision_number, policy_version_id, processing_mode, source_request_id, coverage_kind, finality_state, discrepancy_state, created_by_user_id, created_at) VALUES (?, ?, 1, ?, 'CALCULATE_FROM_DATA', ?, 'FULL', 'FINAL', 'NONE', ?, UTC_TIMESTAMP(6))",
                collegeId, attId, policyVersionId, reqId, userId);
        revisionId = jdbc.queryForObject("SELECT id FROM result_authoritative_revision WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_revision_source_partition (college_id, revision_id, candidate_id, candidate_revision, correction_revision, partition_key, confirmation_receipt_id, validation_run_id, publication_release_id, policy_version_id, validation_digest, dependency_digest, contribution_kind, created_at) VALUES (?, ?, ?, 1, 0, 'P1', ?, ?, ?, ?, REPEAT('d', 64), REPEAT('b', 64), 'NEW_PARTITION', UTC_TIMESTAMP(6))",
                collegeId, revisionId, candId, recId, valRunId, relId, policyVersionId);
        sourcePartitionId = jdbc.queryForObject("SELECT id FROM result_revision_source_partition WHERE college_id=?", Long.class, collegeId);
    }

    @Test
    void calculateAndPersistSubjectAndComponentOutcomes_inV24On33371() {
        Configuration cfg = new Configuration(
                Mode.CALCULATE_FROM_DATA, 1L, 1L, "Ref",
                new DecimalText("0"), new DecimalText("10"), new DecimalText("100"),
                MetricCode.PERCENTAGE, true, new DecimalText("40"), CreditRule.BOTH,
                new Rounding(4, RoundingMode.HALF_UP), new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new Component("INT", "Internal", "ASSESSMENT", null, RequirementType.CORE, new DecimalText("0"), new DecimalText("30"), new DecimalText("1"), new DecimalText("12"), true, true),
                        new Component("EXT", "External", "ASSESSMENT", null, RequirementType.CORE, new DecimalText("0"), new DecimalText("70"), new DecimalText("1"), new DecimalText("28"), true, true)
                ),
                List.of(
                        new Grade("O", "Outstanding", new DecimalText("10"), new DecimalText("80"), new DecimalText("100"), true, true, Outcome.PASS),
                        new Grade("A", "Very Good", new DecimalText("9"), new DecimalText("60"), new DecimalText("80"), true, false, Outcome.PASS)
                ),
                List.of(),
                List.of(new Metric(MetricCode.MARKS, true, true), new Metric(MetricCode.PERCENTAGE, false, true),
                        new Metric(MetricCode.GRADE, true, true), new Metric(MetricCode.GRADE_POINTS, true, true)),
                List.of(
                        new CalculationRule(MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, EvidenceStatus.VERIFIED, "Additive",
                                new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of())),
                        new CalculationRule(MetricCode.PERCENTAGE, Family.MARKS_PERCENTAGE, EvidenceStatus.VERIFIED, "Pct",
                                new RuleParameters(null, new DecimalText("100"), null, null, null, null, List.of(), List.of()))
                ),
                List.of());

        List<EffectiveObservationView> obs = List.of(
                new EffectiveObservationView("o1", 1L, null, 0, null, false, ObservationScope.COMPONENT, canonicalSubjectId, "S92", "INT", MetricCode.MARKS, "25.5", new DecimalText("25.5"), new DecimalText("30"), null, null, null, null, null),
                new EffectiveObservationView("o2", 2L, null, 0, null, false, ObservationScope.COMPONENT, canonicalSubjectId, "S92", "EXT", MetricCode.MARKS, "56.5", new DecimalText("56.5"), new DecimalText("70"), null, null, null, null, null)
        );

        SubjectCalculationResult calc = calcService.calculateSubject(new SubjectCalculationInput(
                revisionId, sourcePartitionId, cfg, null, CoverageKind.FULL, true,
                new SubjectAllocationContext(canonicalSubjectId, canonicalSubjectId, null, "S92", UnitType.THEORY, RequirementType.CORE,
                        new BigDecimal("4"), new BigDecimal("100"), new BigDecimal("40")),
                obs));

        long subjOutId = repo.insertSubjectOutcome(collegeId, calc.subjectOutcome());
        for (ComponentOutcomeCommand compCmd : calc.componentOutcomes()) {
            repo.insertComponentOutcome(collegeId, new ComponentOutcomeCommand(
                    subjOutId, compCmd.componentCode(), compCmd.officialMarks(), compCmd.calculatedMarks(),
                    compCmd.effectiveMarks(), compCmd.maxMarks(), compCmd.passMarks(),
                    compCmd.officialOutcome(), compCmd.calculatedOutcome(), compCmd.effectiveOutcome(),
                    compCmd.exceptionalStatusCode(), compCmd.provenanceJson()));
        }

        SubjectOutcomeView persisted = repo.findSubjectOutcome(collegeId, subjOutId).orElseThrow();
        assertThat(persisted.effectiveMarks().value()).isEqualByComparingTo("82.00");
        assertThat(persisted.effectiveGrade()).isEqualTo("O");
        assertThat(persisted.effectiveGradePoints().value()).isEqualByComparingTo("10.00");
        assertThat(persisted.effectiveEarnedCredits().value()).isEqualByComparingTo("4");

        Integer compCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_component_outcome WHERE college_id=? AND subject_outcome_id=?",
                Integer.class, collegeId, subjOutId);
        assertThat(compCount).isEqualTo(2);
    }
}
