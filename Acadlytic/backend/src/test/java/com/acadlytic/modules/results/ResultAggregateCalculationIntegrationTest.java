package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.EffectiveAggregatePointerView;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService.AggregateMetricResult;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultAggregateCalculationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository repo;
    private ResultAggregateCalculationService aggService;

    private long collegeA, collegeB, userA, userB;
    private long currA, sem1A, sem2A, enrA, pvA, rev1A, rev2A;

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

        String schema = "acadlytic_93_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        DriverManagerDataSource ds = new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
        jdbc = new JdbcTemplate(ds);

        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("24").load().migrate();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class)).isEqualTo(98);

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
        aggService = runtime.getBean(ResultAggregateCalculationService.class);
        seedFixtures();
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    private void seedFixtures() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'Col 93A', 'ACTIVE', 'APPROVED'), (?, 'Col 93B', 'ACTIVE', 'APPROVED')",
                "C93A_" + suffix, "C93B_" + suffix);
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C93A_" + suffix);
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C93B_" + suffix);
        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES (?, ?, 'h', 'O', 'A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), (?, ?, 'h', 'O', 'B', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "o93a_" + suffix + "@t.local", collegeB, "o93b_" + suffix + "@t.local");
        userA = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeA);
        userB = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeB);

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS93', 'CS', 'UG', 6)", collegeA);
        long courseId = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS93', 'CS', 'UG', 6, 'PUBLISHED')", collegeA, courseId);
        currA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1'), (?, ?, 2, 'Sem 2')", collegeA, currA, collegeA, currA);
        sem1A = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=1", Long.class, collegeA);
        sem2A = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=2", Long.class, collegeA);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeA);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'B26', 60)", collegeA, courseId, currA, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'S1', 'Sub 1', 'THEORY'), (?, 'S2', 'Sub 2', 'THEORY')", collegeA, collegeA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='S1'", Long.class, collegeA);
        long s2 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='S2'", Long.class, collegeA);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'S1', 'Sub 1', 'THEORY', 'CORE', 4.00), (?, ?, ?, ?, 'S2', 'Sub 2', 'THEORY', 'CORE', 6.00)",
                collegeA, currA, sem1A, s1, collegeA, currA, sem2A, s2);
        long cs1 = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='S1'", Long.class, collegeA);
        long cs2 = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='S2'", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST93', 'Stu 93', 'ACTIVE')", collegeA);
        long stuId = jdbc.queryForObject("SELECT id FROM students WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '009301', 'ACTIVE')",
                collegeA, stuId, courseId, currA, ayId, batchId);
        enrA = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU93', 'Auth 93', 'AUTONOMOUS', 'ev')", collegeA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG93', 1, 'Reg 93', 'ev')", collegeA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regId, courseId);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES " +
                        "(?, 'ev', ?, ?, ?, ?, ?, 'S1E', 'REGULAR', '2026-11-15'), (?, 'ev', ?, ?, ?, ?, ?, 'S2E', 'REGULAR', '2027-04-15')",
                collegeA, scopeId, batchId, currA, sem1A, ayId, collegeA, scopeId, batchId, currA, sem2A, ayId);
        long ex1 = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='S1E'", Long.class, collegeA);
        long ex2 = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='S2E'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL'), (?, 'ev', ?, 'R2', '2027-05-01', 'FULL', 'ALL')",
                collegeA, ex1, collegeA, ex2);
        long rel1 = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='R1'", Long.class, collegeA);
        long rel2 = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='R2'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P93', 'Policy 93')", collegeA);
        long polId = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id) VALUES (?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?)",
                collegeA, polId, authId, regId);
        pvA = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', 'm93', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, userA);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcId, enrA, stuId, courseId, batchId, currA, sem1A, ayId, authId, scopeId, ex1, rel1, pvA, userA);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candId, srcId, userA);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', 'idem93', TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candId, candRevId, userA);
        long recId = jdbc.queryForObject("SELECT id FROM result_confirmation_receipt WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_validation_run (college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, policy_version_id, dependency_digest, validation_digest, status, executed_at) VALUES (?, ?, 'P1', 1, 0, 1, ?, REPEAT('b', 64), REPEAT('d', 64), 'COMPLETED', UTC_TIMESTAMP(6))",
                collegeA, candId, pvA);
        long valRunId = jdbc.queryForObject("SELECT id FROM result_validation_run WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_processing_request (college_id, idempotency_key, request_scope_json, request_payload_digest, preview_digest, dependency_digest, status, claim_token, claim_generation, lease_expires_at, requested_by_user_id, started_at) VALUES (?, 'req93', '{}', REPEAT('1', 64), REPEAT('2', 64), REPEAT('3', 64), 'IN_PROGRESS', 'tok', 1, UTC_TIMESTAMP(6) + INTERVAL 5 MINUTE, ?, UTC_TIMESTAMP(6))",
                collegeA, userA);
        long reqId = jdbc.queryForObject("SELECT id FROM result_processing_request WHERE college_id=?", Long.class, collegeA);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        long att1 = repo.insertExamAttempt(collegeA, enrA, stuId, courseId, batchId, currA, sem1A, ayId, ex1, ExamKind.REGULAR, 1, now);
        long att2 = repo.insertExamAttempt(collegeA, enrA, stuId, courseId, batchId, currA, sem2A, ayId, ex2, ExamKind.REGULAR, 1, now);
        rev1A = repo.insertAuthoritativeRevision(collegeA, att1, 1, null, pvA, Mode.CALCULATE_FROM_DATA, reqId, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE, null, userA, now);
        rev2A = repo.insertAuthoritativeRevision(collegeA, att2, 1, null, pvA, Mode.CALCULATE_FROM_DATA, reqId, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE, null, userA, now);
        long sp1 = repo.insertRevisionSourcePartition(collegeA, rev1A, candId, 1, 0, "P1", recId, valRunId, rel1, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);
        long sp2 = repo.insertRevisionSourcePartition(collegeA, rev2A, candId, 1, 0, "P1", recId, valRunId, rel2, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);

        // Sem 1: 4 cr, GP=9; Sem 2: 6 cr, GP=7 -> CGPA = (36 + 42) / 10 = 7.80
        long so1 = repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                rev1A, cs1, cs1, null, sp1, "S1", UnitType.THEORY, RequirementType.CORE,
                null, new DecimalText("85"), new DecimalText("85"), new DecimalText("100"),
                null, "A", "A", null, new DecimalText("9"), new DecimalText("9"),
                null, new DecimalText("4"), new DecimalText("4"), null, new DecimalText("4"), new DecimalText("4"),
                null, new DecimalText("4"), new DecimalText("4"), null, "PASS", "PASS", null, "NONE", "{}"));
        long so2 = repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                rev2A, cs2, cs2, null, sp2, "S2", UnitType.THEORY, RequirementType.CORE,
                null, new DecimalText("65"), new DecimalText("65"), new DecimalText("100"),
                null, "B", "B", null, new DecimalText("7"), new DecimalText("7"),
                null, new DecimalText("6"), new DecimalText("6"), null, new DecimalText("6"), new DecimalText("6"),
                null, new DecimalText("6"), new DecimalText("6"), null, "PASS", "PASS", null, "NONE", "{}"));

        repo.insertEffectiveContribution(collegeA, enrA, currA, sem1A, cs1, att1, rev1A, so1, AttemptSelectionRule.LATEST_ELIGIBLE, "{}", now);
        repo.insertEffectiveContribution(collegeA, enrA, currA, sem2A, cs2, att2, rev2A, so2, AttemptSelectionRule.LATEST_ELIGIBLE, "{}", now);
    }

    private void auth(long userId, long collegeId, String email) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, Role.COLLEGE_OWNER, collegeId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void persistSemesterAndCumulativeAggregates_andEffectivePointers_andCrossTenantIsolation() {
        auth(userA, collegeA, "o93a_" + suffix + "@t.local");
        Configuration cfg = new Configuration(
                Mode.CALCULATE_FROM_DATA, 1L, 1L, "Ref", new DecimalText("0"), new DecimalText("10"), new DecimalText("100"),
                MetricCode.PERCENTAGE, true, new DecimalText("40"), CreditRule.BOTH,
                null, new Rounding(2, RoundingMode.HALF_UP), List.of(), List.of(), List.of(),
                List.of(new Metric(MetricCode.SGPA, true, true), new Metric(MetricCode.CGPA, true, true)),
                List.of(
                        new CalculationRule(MetricCode.SGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "SGPA", new RuleParameters(null, null, null, null, null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.CGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "CGPA", new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))
                ),
                List.of());

        List<AggregateMetricResult> sem1Res = aggService.calculateAndPersistSemesterAggregates(
                enrA, currA, sem1A, 1, rev1A, cfg, null, Map.of(), CoverageCompleteness.COMPLETE);
        assertThat(sem1Res.stream().filter(r -> r.metricCode() == MetricCode.SGPA).findFirst().orElseThrow().effectiveValue())
                .isEqualByComparingTo("9.00");

        List<AggregateMetricResult> cumRes = aggService.calculateAndPersistCumulativeAggregates(
                enrA, currA, sem2A, 2, pvA, rev2A, cfg, null, Map.of(), CoverageCompleteness.COMPLETE, Set.of(pvA));
        assertThat(cumRes.stream().filter(r -> r.metricCode() == MetricCode.CGPA).findFirst().orElseThrow().effectiveValue())
                .isEqualByComparingTo("7.80");

        EffectiveAggregatePointerView semPtr = repo.findEffectiveSemesterAggregatePointer(collegeA, enrA, currA, sem1A, MetricCode.SGPA).orElseThrow();
        EffectiveAggregatePointerView cumPtr = repo.findEffectiveCumulativeAggregatePointer(collegeA, enrA, currA, sem2A, MetricCode.CGPA).orElseThrow();
        assertThat(semPtr.targetAggregateId()).isPositive();
        assertThat(cumPtr.targetAggregateId()).isPositive();

        // OBS-93-05: REVIEW_REQUIRED discrepancy under IMPORT_AND_VERIFY clears stale effective pointer
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        repo.insertPolicyProcessingRule(
                collegeA, pvA, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "Strict review", userA, now);
        PolicyProcessingRuleView strictRule = repo.findPolicyProcessingRule(collegeA, pvA).orElseThrow();
        Configuration verifyCfg = new Configuration(
                Mode.IMPORT_AND_VERIFY, cfg.authorityId(), cfg.regulationId(), cfg.sourceEvidence(),
                cfg.pointMin(), cfg.pointMax(), cfg.gradeRangeMax(), cfg.gradeBasis(),
                cfg.requireGradeCoverage(), cfg.aggregatePass(), cfg.creditRule(),
                cfg.intermediateRounding(), cfg.outputRounding(), cfg.components(), cfg.gradeBands(),
                cfg.gradeAliases(), cfg.metrics(), cfg.rules(), cfg.exceptionalStatuses());
        aggService.calculateAndPersistSemesterAggregates(
                enrA, currA, sem1A, 1, rev2A, verifyCfg, strictRule,
                Map.of(MetricCode.SGPA, new java.math.BigDecimal("8.00")), CoverageCompleteness.COMPLETE);
        assertThat(repo.findEffectiveSemesterAggregatePointer(collegeA, enrA, currA, sem1A, MetricCode.SGPA)).isEmpty();

        // Cross-tenant isolation: College B cannot calculate College A aggregates
        auth(userB, collegeB, "o93b_" + suffix + "@t.local");
        assertThatThrownBy(() -> aggService.calculateAndPersistCumulativeAggregates(
                enrA, currA, sem2A, 2, pvA, rev2A, cfg, null, Map.of(), CoverageCompleteness.COMPLETE, Set.of(pvA)))
                .isInstanceOf(AppException.class);
    }
}
