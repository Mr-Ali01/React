package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultProcessingOrchestratorService;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import com.acadlytic.modules.results.controller.ResultProcessingController;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultProcessingOrchestrationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository procRepo;
    private ResultProcessingOrchestratorService orchestrator;
    private ResultProcessingController controller;
    private ResultValidationOrchestrator valOrchestrator;
    private MockMvc mvc;

    private long collegeA, collegeB, ownerA, adminA, ownerB, superAdmin;
    private long enrA1, enrA2, currA, semA, subjA, pvCalcA, pvVerifyA;
    private long cand1, cand2;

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

        String schema = "acadlytic_95_" + suffix;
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
                "--app.results.references.enabled=true",
                "--app.results.policies.enabled=true",
                "--app.results.governance.enabled=true",
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=true",
                "--app.results.processing.enabled=true",
                "--app.results.validation.auto-worker.enabled=false",
                "--app.results.staging.retention-cleanup.enabled=false");

        procRepo = runtime.getBean(ResultProcessingFoundationRepository.class);
        orchestrator = runtime.getBean(ResultProcessingOrchestratorService.class);
        controller = runtime.getBean(ResultProcessingController.class);
        valOrchestrator = runtime.getBean(ResultValidationOrchestrator.class);
        mvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) runtime)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        seedFixtures();
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    private void seedFixtures() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'Col 95A', 'ACTIVE', 'APPROVED'), (?, 'Col 95B', 'ACTIVE', 'APPROVED')",
                "C95A_" + suffix, "C95B_" + suffix);
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C95A_" + suffix);
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C95B_" + suffix);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES " +
                        "(?, ?, 'h', 'O', 'A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'A', 'A', 'COLLEGE_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'O', 'B', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(NULL, ?, 'h', 'S', 'A', 'SUPER_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "o95a_" + suffix + "@t.local",
                collegeA, "a95a_" + suffix + "@t.local",
                collegeB, "o95b_" + suffix + "@t.local",
                "sa95_" + suffix + "@t.local");
        ownerA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o95a_" + suffix + "@t.local");
        adminA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "a95a_" + suffix + "@t.local");
        ownerB = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o95b_" + suffix + "@t.local");
        superAdmin = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "sa95_" + suffix + "@t.local");

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS95', 'CS', 'UG', 6)", collegeA);
        long courseId = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS95', 'CS', 'UG', 6, 'PUBLISHED')", collegeA, courseId);
        currA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1')", collegeA, currA);
        semA = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeA);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'B26', 60)", collegeA, courseId, currA, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'CS101', 'DSA', 'THEORY')", collegeA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00)",
                collegeA, currA, semA, s1);
        subjA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST95_1', 'Stu 1', 'ACTIVE'), (?, 'ST95_2', 'Stu 2', 'ACTIVE')", collegeA, collegeA);
        long stu1 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST95_1'", Long.class, collegeA);
        long stu2 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST95_2'", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES " +
                        "(?, ?, ?, ?, ?, ?, '009501', 'ACTIVE'), (?, ?, ?, ?, ?, ?, '009502', 'ACTIVE')",
                collegeA, stu1, courseId, currA, ayId, batchId, collegeA, stu2, courseId, currA, ayId, batchId);
        enrA1 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009501'", Long.class, collegeA);
        enrA2 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009502'", Long.class, collegeA);

        for (long enr : List.of(enrA1, enrA2)) {
            jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE')",
                    collegeA, enr, currA, semA, ayId);
            long sseId = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=?", Long.class, collegeA, enr);
            jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) " +
                            "VALUES (?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00, 100.00, 40.00)",
                    collegeA, sseId, subjA);
        }

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU95', 'Auth 95', 'AUTONOMOUS', 'ev')", collegeA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG95', 1, 'Reg 95', 'ev')", collegeA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regId, courseId);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15')",
                collegeA, scopeId, batchId, currA, semA, ayId);
        long examId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL')",
                collegeA, examId);
        long relId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=?", Long.class, collegeA);

        // Policy 1 (CALCULATE_FROM_DATA) & Policy 2 (IMPORT_AND_VERIFY)
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P95C', 'Calc'), (?, 'P95V', 'Verify')", collegeA, collegeA);
        long polC = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P95C'", Long.class, collegeA);
        long polV = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P95V'", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'IMPORT_AND_VERIFY', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeA, polC, authId, regId, collegeA, polV, authId, regId);
        pvCalcA = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, polC);
        pvVerifyA = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, polV);

        for (long pv : List.of(pvCalcA, pvVerifyA)) {
            jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                            "(?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 80, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL')",
                    collegeA, pv, collegeA, pv, collegeA, pv);
            jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES " +
                            "(?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'GRADE_POINTS', TRUE, FALSE), (?, ?, 'ELIGIBLE_CREDITS', TRUE, FALSE), (?, ?, 'ACADEMIC_OUTCOME', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE)",
                    collegeA, pv, collegeA, pv, collegeA, pv, collegeA, pv, collegeA, pv);
            jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES " +
                            "(?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'SGPA rule', '{}')",
                    collegeA, pv);
            procRepo.insertPolicyProcessingRule(
                    collegeA, pv, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                    DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.OFFICIAL,
                    EvidenceStatus.VERIFIED, "Ref", ownerA, Instant.now());
        }

        // Seed Candidate 1 (CALCULATE_FROM_DATA, 85 marks) & Candidate 2 (IMPORT_AND_VERIFY, 85 marks vs official 90 -> REVIEW_REQUIRED)
        cand1 = seedConfirmedCandidate(stu1, enrA1, courseId, batchId, ayId, authId, scopeId, examId, relId, pvCalcA, "85", null);
        cand2 = seedConfirmedCandidate(stu2, enrA2, courseId, batchId, ayId, authId, scopeId, examId, relId, pvVerifyA, "85", "90");
    }

    private long seedConfirmedCandidate(
            long stuId, long enrId, long courseId, long batchId, long ayId, long authId, long scopeId,
            long examId, long relId, long pvId, String calcMarks, String officialMarks) {
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', ?, 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, "m95_" + enrId, ownerA);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=? AND origin_reference=?", Long.class, collegeA, "m95_" + enrId);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcId, enrId, stuId, courseId, batchId, currA, semA, ayId, authId, scopeId, examId, relId, pvId, ownerA);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=? AND source_id=?", Long.class, collegeA, srcId);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candId, srcId, ownerA);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candId);
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, academic_scope_key) " +
                        "VALUES (?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'MARKS', 'manual:0', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, 100.00, 'CS101')",
                collegeA, candId, candRevId, subjA, officialMarks != null ? officialMarks : calcMarks, officialMarks != null ? officialMarks : calcMarks);
        if (officialMarks != null) {
            jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, eligible_credits, academic_scope_key) " +
                            "VALUES (?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'GRADE_POINTS', 'manual:1', '10', 'NUMERIC_TEXT', 'NUMERIC', 10.00, NULL, NULL, 'CS101'), " +
                            "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'ELIGIBLE_CREDITS', 'manual:2', '4', 'NUMERIC_TEXT', 'NUMERIC', 4.00, NULL, 4.00, 'CS101'), " +
                            "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'ACADEMIC_OUTCOME', 'manual:3', 'PASS', 'STATUS_TOKEN', 'EXPLICIT_OUTCOME', NULL, NULL, NULL, 'CS101')",
                    collegeA, candId, candRevId, subjA, collegeA, candId, candRevId, subjA, collegeA, candId, candRevId, subjA);
        }
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', ?, TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candId, candRevId, "idem95_" + enrId, ownerA);

        // Run Phase 08 validation so candidate is READY_FOR_PROCESSING
        auth(ownerA, collegeA, "o95a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        valOrchestrator.requestManualRevalidation(candId, "P1", new com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand(1, 0, "init-" + candId));
        valOrchestrator.pollAndProcessBatch();
        return candId;
    }

    private void auth(long userId, Long collegeId, String email, Role role) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, role, collegeId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void fullLifecycle_previewConfirmReplay_partialAndDiscrepancyReview_andSecurity() {
        auth(adminA, collegeA, "a95a_" + suffix + "@t.local", Role.COLLEGE_ADMIN);
        var rd1 = runtime.getBean(com.acadlytic.modules.results.service.ResultReadinessService.class).getReadinessDetail(cand1, "P1");
        assertThat(rd1.readiness().readinessState())
                .describedAs("blocking=%s warnings=%s", rd1.unresolvedBlockingIssues(), rd1.unacknowledgedWarnings())
                .isEqualTo(ReadinessState.READY_FOR_PROCESSING);

        ProcessingPartitionSelectionItem item1 = new ProcessingPartitionSelectionItem(
                cand1, "P1", rd1.confirmedRevision(), rd1.currentCorrectionRevision(),
                rd1.latestRun().validationDigest(), rd1.latestRun().dependencyDigest());

        // 1. Zero-write preview as COLLEGE_ADMIN
        ProcessingPreviewResult prev = controller.preview(new ProcessingPreviewCommand(List.of(item1)), new MockHttpServletRequest());
        assertThat(prev.eligibleCount()).isEqualTo(1);
        assertThat(procRepo.countProcessingRequests(collegeA)).isZero();

        // 2. Confirm processing -> PROCESSED + SGPA=10.00 (OBS-95-01: tampered preview rejected)
        assertThatThrownBy(() -> controller.confirm(
                new ProcessingConfirmCommand("idem-bad-prev", "0".repeat(64), prev.dependencyDigest(), List.of(item1)),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Preview or dependency digest");

        ProcessingConfirmResult conf = controller.confirm(
                new ProcessingConfirmCommand("idem-conf-1", prev.previewDigest(), prev.dependencyDigest(), List.of(item1)),
                new MockHttpServletRequest());
        assertThat(conf.idempotentReplay()).isFalse();
        assertThat(conf.request().status()).isEqualTo(ProcessingRequestStatus.COMPLETED);
        assertThat(conf.outcomes().getFirst().outcome()).isEqualTo(PartitionProcessingOutcome.PROCESSED);

        // 3. Idempotent replay returns cached receipt; conflicting payload rejected 409
        ProcessingConfirmResult replay = controller.confirm(
                new ProcessingConfirmCommand("idem-conf-1", prev.previewDigest(), prev.dependencyDigest(), List.of(item1)),
                new MockHttpServletRequest());
        assertThat(replay.idempotentReplay()).isTrue();

        assertThatThrownBy(() -> controller.confirm(
                new ProcessingConfirmCommand("idem-conf-1", "tampered".repeat(8), prev.dependencyDigest(), List.of(item1)),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");

        // 4. Stale validation digest (against valid server preview) fails group cleanly as STALE
        var rd2 = runtime.getBean(com.acadlytic.modules.results.service.ResultReadinessService.class).getReadinessDetail(cand2, "P1");
        ProcessingPartitionSelectionItem item2 = new ProcessingPartitionSelectionItem(
                cand2, "P1", rd2.confirmedRevision(), rd2.currentCorrectionRevision(),
                rd2.latestRun().validationDigest(), rd2.latestRun().dependencyDigest());
        ProcessingPreviewResult prev2 = controller.preview(new ProcessingPreviewCommand(List.of(item2)), new MockHttpServletRequest());
        // Mutate readiness validation_digest after preview to simulate concurrent revalidation
        jdbc.update("UPDATE result_partition_readiness SET validation_digest = REPEAT('z', 64) WHERE college_id=? AND candidate_id=?",
                collegeA, cand2);
        ProcessingConfirmResult staleRes = controller.confirm(
                new ProcessingConfirmCommand("idem-stale-1", prev2.previewDigest(), prev2.dependencyDigest(), List.of(item2)),
                new MockHttpServletRequest());
        assertThat(staleRes.request().status()).isEqualTo(ProcessingRequestStatus.FAILED);
        assertThat(staleRes.outcomes().getFirst().outcome()).isEqualTo(PartitionProcessingOutcome.STALE);
        // Restore validation_digest for test 2
        jdbc.update("UPDATE result_partition_readiness SET validation_digest = ? WHERE college_id=? AND candidate_id=?",
                rd2.latestRun().validationDigest(), collegeA, cand2);

        // 5. HTTP MockMvc security, CSRF, pagination, validation, SUPER_ADMIN exclusion & cross-tenant denial (OBS-95-07)
        try {
            AcadlyticUserPrincipal adminP = new AcadlyticUserPrincipal(adminA, "a95a_" + suffix + "@t.local", Role.COLLEGE_ADMIN, collegeA);
            mvc.perform(get("/api/v1/college/results/processing/dashboard")
                            .with(SecurityMockMvcRequestPostProcessors.user(adminP)))
                    .andExpect(status().isOk());
            mvc.perform(get("/api/v1/college/results/processing/requests?page=0&size=10")
                            .with(SecurityMockMvcRequestPostProcessors.user(adminP)))
                    .andExpect(status().isOk());
            mvc.perform(post("/api/v1/college/results/processing/preview")
                            .with(SecurityMockMvcRequestPostProcessors.user(adminP))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"partitions\":[]}"))
                    .andExpect(status().isForbidden()); // Missing CSRF token
            mvc.perform(post("/api/v1/college/results/processing/confirm")
                            .with(SecurityMockMvcRequestPostProcessors.user(adminP))
                            .with(SecurityMockMvcRequestPostProcessors.csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"idempotencyKey\":\"\",\"previewDigest\":\"x\",\"dependencyDigest\":\"y\",\"partitions\":[]}"))
                    .andExpect(status().isBadRequest()); // Bean validation

            AcadlyticUserPrincipal saP = new AcadlyticUserPrincipal(superAdmin, "sa95_" + suffix + "@t.local", Role.SUPER_ADMIN, null);
            mvc.perform(get("/api/v1/college/results/processing/dashboard")
                            .with(SecurityMockMvcRequestPostProcessors.user(saP)))
                    .andExpect(status().isForbidden());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        auth(superAdmin, null, "sa95_" + suffix + "@t.local", Role.SUPER_ADMIN);
        assertThatThrownBy(() -> controller.dashboard()).isInstanceOf(AccessDeniedException.class);

        auth(ownerB, collegeB, "o95b_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        assertThatThrownBy(() -> orchestrator.getProcessingRequestDetail(conf.request().id()))
                .isInstanceOf(AppException.class);

        // 6. Phase 07 observation preserved untouched
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_observation WHERE college_id=?", Integer.class, collegeA))
                .isEqualTo(5);
    }

    @Test
    void fencingReclaim_retryPartial_andDiscrepancyGovernance_withAggregateRefresh() {
        auth(ownerA, collegeA, "o95a_" + suffix + "@t.local", Role.COLLEGE_OWNER);

        // A. Claim-generation fencing & expired lease reclaim (OBS-95-02, DV-09-03)
        Instant past = Instant.now().minusSeconds(60);
        long fencedReqId = procRepo.insertProcessingRequest(
                collegeA, "req-fence-" + suffix, "[]", "1".repeat(64), "2".repeat(64), "3".repeat(64),
                "tok-gen1", past, ownerA, past.minusSeconds(300));
        boolean reclaimed = procRepo.tryReclaimExpiredRequest(
                collegeA, fencedReqId, 1L, "tok-gen2", Instant.now().plusSeconds(300), Instant.now());
        assertThat(reclaimed).isTrue();
        // Stale gen=1 executor MUST be rejected by both FOR UPDATE claim check and finalization
        assertThat(procRepo.lockAndVerifyActiveClaim(collegeA, fencedReqId, "tok-gen1", 1L)).isFalse();
        assertThat(procRepo.finalizeProcessingRequestWithFencing(
                collegeA, fencedReqId, "tok-gen1", 1L, ProcessingRequestStatus.COMPLETED, Instant.now())).isFalse();
        // Active gen=2 executor succeeds
        assertThat(procRepo.lockAndVerifyActiveClaim(collegeA, fencedReqId, "tok-gen2", 2L)).isTrue();
        assertThat(procRepo.finalizeProcessingRequestWithFencing(
                collegeA, fencedReqId, "tok-gen2", 2L, ProcessingRequestStatus.COMPLETED, Instant.now())).isTrue();

        // Committed PROCESSED partition outcome MUST NOT be overwritten by recovery updatePartitionOutcome (REV-95-02)
        procRepo.insertPartitionOutcome(collegeA, fencedReqId, cand1, 1, 0, "P1", enrA1 + ":" + currA,
                PartitionProcessingOutcome.PROCESSED, Instant.now());
        procRepo.updatePartitionOutcome(collegeA, fencedReqId, cand1, "P1",
                PartitionProcessingOutcome.FAILED, null, null, "LATE_FAIL", "late", Instant.now());
        assertThat(procRepo.listPartitionOutcomes(collegeA, fencedReqId).stream()
                .filter(o -> o.candidateId() == cand1).findFirst().orElseThrow().outcome())
                .isEqualTo(PartitionProcessingOutcome.PROCESSED);

        // Actual concurrent reclaim race: 2 threads race on expired lease -> exactly 1 wins (REV-95-02)
        long raceReqId = procRepo.insertProcessingRequest(
                collegeA, "req-race-" + suffix, "[]", "7".repeat(64), "8".repeat(64), "9".repeat(64),
                "tok-race1", past, ownerA, past.minusSeconds(300));
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var latch = new java.util.concurrent.CountDownLatch(1);
            var f1 = pool.submit(() -> {
                latch.await();
                return procRepo.tryReclaimExpiredRequest(collegeA, raceReqId, 1L, "t1", Instant.now().plusSeconds(60), Instant.now());
            });
            var f2 = pool.submit(() -> {
                latch.await();
                return procRepo.tryReclaimExpiredRequest(collegeA, raceReqId, 1L, "t2", Instant.now().plusSeconds(60), Instant.now());
            });
            latch.countDown();
            int wins = (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0);
            assertThat(wins).isEqualTo(1);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        // B. PARTIAL request exact-scope retry (OBS-95-06): already-PROCESSED cand1 skipped, FAILED cand2 retried
        var rd2 = runtime.getBean(com.acadlytic.modules.results.service.ResultReadinessService.class).getReadinessDetail(cand2, "P1");
        assertThat(rd2.readiness().readinessState()).isEqualTo(ReadinessState.READY_FOR_PROCESSING);
        ProcessingPartitionSelectionItem item2 = new ProcessingPartitionSelectionItem(
                cand2, "P1", rd2.confirmedRevision(), rd2.currentCorrectionRevision(),
                rd2.latestRun().validationDigest(), rd2.latestRun().dependencyDigest());
        String scopeJson = "[{\"candidateId\":" + cand2 + ",\"partitionKey\":\"P1\",\"expectedCandidateRevision\":1," +
                "\"expectedCorrectionRevision\":0,\"expectedValidationDigest\":\"" + rd2.latestRun().validationDigest() +
                "\",\"expectedDependencyDigest\":\"" + rd2.latestRun().dependencyDigest() + "\"}]";
        long retryReqId = procRepo.insertProcessingRequest(
                collegeA, "req-retry-" + suffix, scopeJson, "4".repeat(64), "5".repeat(64), "6".repeat(64),
                "tok-r1", Instant.now().plusSeconds(60), ownerA, Instant.now());
        procRepo.insertPartitionOutcome(collegeA, retryReqId, cand2, 1, 0, "P1", enrA2 + ":" + currA,
                PartitionProcessingOutcome.FAILED, Instant.now());
        procRepo.finalizeProcessingRequestWithFencing(
                collegeA, retryReqId, "tok-r1", 1L, ProcessingRequestStatus.FAILED, Instant.now());

        ProcessingConfirmResult retried = controller.retryFailed(retryReqId, new MockHttpServletRequest());
        assertThat(retried.request().claimGeneration()).isEqualTo(2L);
        assertThat(retried.outcomes().getFirst().outcome()).isEqualTo(PartitionProcessingOutcome.DISCREPANCY_REVIEW_REQUIRED);
        long revId = retried.outcomes().getFirst().resultRevisionId();
        long attId = retried.outcomes().getFirst().attemptId();

        // C. Discrepancy review (DV-09-06) + missing-evidence guard + atomic effective aggregate refresh (OBS-95-04) + double-review rejection
        ExamAttemptView att = procRepo.findExamAttempt(collegeA, attId).orElseThrow();
        long soId = jdbc.queryForObject("SELECT id FROM result_subject_outcome WHERE college_id=? AND revision_id=?",
                Long.class, collegeA, revId);

        // Missing calculated side / non-reviewable NONE revision cannot be reviewed (OBS-95-04)
        Long cand1RevId = jdbc.queryForObject(
                "SELECT r.id FROM result_authoritative_revision r JOIN result_revision_source_partition p ON p.revision_id=r.id WHERE r.college_id=? AND p.candidate_id=? LIMIT 1",
                Long.class, collegeA, cand1);
        Long cand1AttId = jdbc.queryForObject("SELECT attempt_id FROM result_authoritative_revision WHERE id=?", Long.class, cand1RevId);
        ExamAttemptView cand1Att = procRepo.findExamAttempt(collegeA, cand1AttId).orElseThrow();
        assertThatThrownBy(() -> controller.reviewDiscrepancy(new DiscrepancyReviewCommand(
                cand1RevId, DiscrepancyScopeKind.SUBJECT, soId, null,
                DiscrepancyDecision.APPROVED_OFFICIAL, "No discrepancy on NONE", cand1Att.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("no policy-reviewable discrepancy");

        DiscrepancyReviewResult revRes = controller.reviewDiscrepancy(new DiscrepancyReviewCommand(
                revId, DiscrepancyScopeKind.SUBJECT, soId, null,
                DiscrepancyDecision.APPROVED_OFFICIAL, "Approved official university score", att.version()),
                new MockHttpServletRequest());
        assertThat(revRes.revisionDiscrepancyState()).isEqualTo(DiscrepancyState.RESOLVED);
        assertThat(revRes.updatedContributionCount()).isEqualTo(1);
        assertThat(procRepo.findSubjectOutcome(collegeA, soId).orElseThrow().effectiveMarks().value())
                .isEqualByComparingTo("90");
        assertThat(procRepo.findEffectiveContribution(collegeA, enrA2, currA, semA, subjA)).isPresent();
        // Effective semester aggregate MUST be refreshed atomically on discrepancy resolution (OBS-95-04)
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_effective_semester_aggregate WHERE college_id=? AND enrollment_id=? AND semester_id=?",
                Integer.class, collegeA, enrA2, semA)).isGreaterThanOrEqualTo(1);
        // Re-reviewing an already RESOLVED revision MUST be rejected
        ExamAttemptView refreshedAtt = procRepo.findExamAttempt(collegeA, attId).orElseThrow();
        assertThatThrownBy(() -> controller.reviewDiscrepancy(new DiscrepancyReviewCommand(
                revId, DiscrepancyScopeKind.SUBJECT, soId, null,
                DiscrepancyDecision.APPROVED_CALCULATED, "Cannot re-review", refreshedAtt.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("no policy-reviewable discrepancy");

        // REV-95-01: BLOCKED revision under SEALED/VERIFIED policy CANNOT be overridden via reviewDiscrepancy
        int nextRevNum = procRepo.nextRevisionNumberForAttempt(collegeA, attId);
        long blockedRevId = procRepo.insertAuthoritativeRevision(
                collegeA, attId, nextRevNum, revId, pvVerifyA, Mode.IMPORT_AND_VERIFY, retryReqId, null,
                CoverageKind.FULL, FinalityState.PROVISIONAL, DiscrepancyState.BLOCKED, null, ownerA, Instant.now());
        assertThatThrownBy(() -> controller.reviewDiscrepancy(new DiscrepancyReviewCommand(
                blockedRevId, DiscrepancyScopeKind.SUBJECT, soId, null,
                DiscrepancyDecision.APPROVED_OFFICIAL, "Attempt override of BLOCKED", refreshedAtt.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("no policy-reviewable discrepancy");

        // REV-95-01: Older non-effective historical revision CANNOT bypass Owner-only historical recalculation
        long histRevId = procRepo.insertAuthoritativeRevision(
                collegeA, attId, nextRevNum + 1, null, pvVerifyA, Mode.IMPORT_AND_VERIFY, retryReqId, null,
                CoverageKind.FULL, FinalityState.PROVISIONAL, DiscrepancyState.REVIEW_REQUIRED, null, ownerA, Instant.now());
        assertThatThrownBy(() -> controller.reviewDiscrepancy(new DiscrepancyReviewCommand(
                histRevId, DiscrepancyScopeKind.SUBJECT, soId, null,
                DiscrepancyDecision.APPROVED_OFFICIAL, "Attempt historical bypass", refreshedAtt.version()),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Owner-only historical recalculation");
    }
}
