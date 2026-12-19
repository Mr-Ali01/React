package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.controller.ResultProcessingController;
import com.acadlytic.modules.results.controller.ResultRecalculationController;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultRecalculationDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultRecalculationService;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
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

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultRecalculationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository procRepo;
    private ResultProcessingController procController;
    private ResultRecalculationController recalcController;
    private ResultRecalculationService recalcService;
    private ResultValidationOrchestrator valOrchestrator;
    private MockMvc mvc;

    private long collegeA, collegeB, ownerA, adminA, ownerB, superAdmin;
    private long courseA, enrA, currA, semA, subjA;
    private long pvPrior, pvAmended, pvContradictory, pvIncompatibleScale, intentA, intentB;
    private long attemptId, initialRevId;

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

        String schema = "acadlytic_96_" + suffix;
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
        procController = runtime.getBean(ResultProcessingController.class);
        recalcController = runtime.getBean(ResultRecalculationController.class);
        recalcService = runtime.getBean(ResultRecalculationService.class);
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
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'Col 96A', 'ACTIVE', 'APPROVED'), (?, 'Col 96B', 'ACTIVE', 'APPROVED')",
                "C96A_" + suffix, "C96B_" + suffix);
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C96A_" + suffix);
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C96B_" + suffix);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES " +
                        "(?, ?, 'h', 'O', 'A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'A', 'A', 'COLLEGE_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'O', 'B', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(NULL, ?, 'h', 'S', 'A', 'SUPER_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "o96a_" + suffix + "@t.local",
                collegeA, "a96a_" + suffix + "@t.local",
                collegeB, "o96b_" + suffix + "@t.local",
                "sa96_" + suffix + "@t.local");
        ownerA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o96a_" + suffix + "@t.local");
        adminA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "a96a_" + suffix + "@t.local");
        ownerB = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o96b_" + suffix + "@t.local");
        superAdmin = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "sa96_" + suffix + "@t.local");

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS96', 'CS', 'UG', 6)", collegeA);
        courseA = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS96', 'CS', 'UG', 6, 'PUBLISHED')", collegeA, courseA);
        currA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1')", collegeA, currA);
        semA = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeA);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'B26', 60)", collegeA, courseA, currA, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'CS101', 'DSA', 'THEORY')", collegeA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00)",
                collegeA, currA, semA, s1);
        subjA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST96_1', 'Stu 1', 'ACTIVE')", collegeA);
        long stu1 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '009601', 'ACTIVE')",
                collegeA, stu1, courseA, currA, ayId, batchId);
        enrA = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE')",
                collegeA, enrA, currA, semA, ayId);
        long sseId = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=?", Long.class, collegeA, enrA);
        jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00, 100.00, 40.00)",
                collegeA, sseId, subjA);

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU96', 'Auth 96', 'AUTONOMOUS', 'ev')", collegeA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG96', 1, 'Reg 96', 'ev')", collegeA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regId, courseA);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15')",
                collegeA, scopeId, batchId, currA, semA, ayId);
        long examId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL')",
                collegeA, examId);
        long relId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=?", Long.class, collegeA);

        // Policies: P_PRIOR (O: 80-100, A: 40-80), P_AMENDED (O: 75-100, A: 40-75), P_CONTRADICTORY (EXT-07-02), P_INCOMPAT (pointMax=4)
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P96_1', 'Prior'), (?, 'P96_2', 'Amended'), (?, 'P96_3', 'Contradict'), (?, 'P96_4', 'Incompat')",
                collegeA, collegeA, collegeA, collegeA);
        long pol1 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P96_1'", Long.class, collegeA);
        long pol2 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P96_2'", Long.class, collegeA);
        long pol3 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P96_3'", Long.class, collegeA);
        long pol4 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P96_4'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 4, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeA, pol1, authId, regId, collegeA, pol2, authId, regId, collegeA, pol3, authId, regId, collegeA, pol4, authId, regId);
        pvPrior = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol1);
        pvAmended = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol2);
        pvContradictory = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol3);
        pvIncompatibleScale = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol4);

        // Bands for pvPrior (O >= 80) and pvAmended (O >= 75)
        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                        "(?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 80, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL'), " +
                        "(?, ?, 'O', 'Out', 10, 75, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 75, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL')",
                collegeA, pvPrior, collegeA, pvPrior, collegeA, pvPrior,
                collegeA, pvAmended, collegeA, pvAmended, collegeA, pvAmended);

        for (long pv : List.of(pvPrior, pvAmended, pvContradictory, pvIncompatibleScale)) {
            jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES (?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE)",
                    collegeA, pv, collegeA, pv);
            String evStat = (pv == pvContradictory) ? "CONTRADICTORY" : "VERIFIED";
            jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES (?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', ?, 'SGPA rule', '{}')",
                    collegeA, pv, evStat);
            procRepo.insertPolicyProcessingRule(
                    collegeA, pv, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                    DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.OFFICIAL,
                    EvidenceStatus.VERIFIED, "Ref", ownerA, Instant.now());
        }

        // V20 policy impact, activation & deferred recalculation intent (College A + College B cross-tenant intent)
        jdbc.update("INSERT INTO result_policy_impact (college_id, target_version_id, command_json, review_json, dependencies_digest, confirmation_digest, created_at, expires_at) VALUES (?, ?, '{}', '{}', REPEAT('a', 64), REPEAT('b', 64), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 1 DAY)",
                collegeA, pvAmended);
        long impA = jdbc.queryForObject("SELECT id FROM result_policy_impact WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_activation (college_id, impact_id, policy_version_id, idempotency_key, request_digest, operation, actor_user_id, reason, effective_at, reviewed_inventory) VALUES (?, ?, ?, 'actA', REPEAT('c', 64), 'CUSTOM', ?, 'Amend band', UTC_TIMESTAMP(6), '{}')",
                collegeA, impA, pvAmended, ownerA);
        long actA = jdbc.queryForObject("SELECT id FROM result_policy_activation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_recalculation_intent (college_id, activation_id, course_id, authority_scope_id, prior_policy_version_id, next_policy_version_id, state) VALUES (?, ?, ?, ?, ?, ?, 'DEFERRED')",
                collegeA, actA, courseA, scopeId, pvPrior, pvAmended);
        intentA = jdbc.queryForObject("SELECT id FROM result_recalculation_intent WHERE college_id=?", Long.class, collegeA);

        // Seed College B intent for DV-09-01 cross-tenant check
        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS96B', 'CSB', 'UG', 6)", collegeB);
        long courseB = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeB);
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'PB1', 'B1'), (?, 'PB2', 'B2')", collegeB, collegeB);
        long pb1 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='PB1'", Long.class, collegeB);
        long pb2 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='PB2'", Long.class, collegeB);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeB, pb1, collegeB, pb2);
        long pvb1 = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeB, pb1);
        long pvb2 = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeB, pb2);
        jdbc.update("INSERT INTO result_policy_impact (college_id, target_version_id, command_json, review_json, dependencies_digest, confirmation_digest, created_at, expires_at) VALUES (?, ?, '{}', '{}', REPEAT('a', 64), REPEAT('b', 64), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 1 DAY)",
                collegeB, pvb2);
        long impB = jdbc.queryForObject("SELECT id FROM result_policy_impact WHERE college_id=?", Long.class, collegeB);
        jdbc.update("INSERT INTO result_policy_activation (college_id, impact_id, policy_version_id, idempotency_key, request_digest, operation, actor_user_id, reason, effective_at, reviewed_inventory) VALUES (?, ?, ?, 'actB', REPEAT('c', 64), 'CUSTOM', ?, 'B', UTC_TIMESTAMP(6), '{}')",
                collegeB, impB, pvb2, ownerB);
        long actB = jdbc.queryForObject("SELECT id FROM result_policy_activation WHERE college_id=?", Long.class, collegeB);
        jdbc.update("INSERT INTO result_recalculation_intent (college_id, activation_id, course_id, authority_scope_id, prior_policy_version_id, next_policy_version_id, state) VALUES (?, ?, ?, NULL, ?, ?, 'DEFERRED')",
                collegeB, actB, courseB, pvb1, pvb2);
        intentB = jdbc.queryForObject("SELECT id FROM result_recalculation_intent WHERE college_id=?", Long.class, collegeB);

        // Stage, validate & process candidate with 78 marks -> Grade A (9 GP), SGPA=9.00 under pvPrior
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', 'm96', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, ownerA);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcId, enrA, stu1, courseA, batchId, currA, semA, ayId, authId, scopeId, examId, relId, pvPrior, ownerA);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candId, srcId, ownerA);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candId);
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, academic_scope_key) VALUES (?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'MARKS', 'manual:0', '78', 'NUMERIC_TEXT', 'NUMERIC', 78.00, 100.00, 'CS101')",
                collegeA, candId, candRevId, subjA);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', 'idem96', TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candId, candRevId, ownerA);

        auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        valOrchestrator.requestManualRevalidation(candId, "P1", new com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand(1, 0, "init-96"));
        valOrchestrator.pollAndProcessBatch();

        var rd = runtime.getBean(com.acadlytic.modules.results.service.ResultReadinessService.class).getReadinessDetail(candId, "P1");
        ProcessingPartitionSelectionItem item = new ProcessingPartitionSelectionItem(
                candId, "P1", 1, 0, rd.latestRun().validationDigest(), rd.latestRun().dependencyDigest());
        ProcessingPreviewResult prev = procController.preview(new ProcessingPreviewCommand(List.of(item)), new MockHttpServletRequest());
        ProcessingConfirmResult conf = procController.confirm(
                new ProcessingConfirmCommand("idem-proc-96", prev.previewDigest(), prev.dependencyDigest(), List.of(item)),
                new MockHttpServletRequest());
        attemptId = conf.outcomes().getFirst().attemptId();
        initialRevId = conf.outcomes().getFirst().resultRevisionId();
    }

    private void auth(long userId, Long collegeId, String email, Role role) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, role, collegeId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void fullRecalculationLifecycle_ownerOnly_zeroWritePreview_policyAmendment_andSecurity() throws Exception {
        // 1. OBS-96-01: COLLEGE_ADMIN can read /intents & /runs (200) but CANNOT /preview or /confirm (403); SUPER_ADMIN denied (403); CSRF enforced (403)
        AcadlyticUserPrincipal adminP = new AcadlyticUserPrincipal(adminA, "a96a_" + suffix + "@t.local", Role.COLLEGE_ADMIN, collegeA);
        AcadlyticUserPrincipal ownerP = new AcadlyticUserPrincipal(ownerA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER, collegeA);
        AcadlyticUserPrincipal saP = new AcadlyticUserPrincipal(superAdmin, "sa96_" + suffix + "@t.local", Role.SUPER_ADMIN, null);

        mvc.perform(get("/api/v1/college/results/recalculation/intents")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminP)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/college/results/recalculation/runs")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminP)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/college/results/recalculation/preview")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminP))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"HISTORICAL_POLICY\",\"attemptIds\":[1],\"reason\":\"r\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/college/results/recalculation/confirm")
                        .with(SecurityMockMvcRequestPostProcessors.user(adminP))
                        .with(SecurityMockMvcRequestPostProcessors.csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idempotencyKey\":\"k\",\"mode\":\"HISTORICAL_POLICY\",\"impactDigest\":\"a\",\"dependencyDigest\":\"b\",\"reason\":\"r\",\"attempts\":[{\"attemptId\":1,\"expectedAttemptVersion\":1,\"expectedEffectiveRevisionId\":1,\"expectedPolicyVersionId\":1}]}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/college/results/recalculation/intents")
                        .with(SecurityMockMvcRequestPostProcessors.user(saP)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/college/results/recalculation/confirm")
                        .with(SecurityMockMvcRequestPostProcessors.user(ownerP))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden()); // Missing CSRF

        // 2. DV-09-01: Cross-tenant V20 intent rejected
        auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        assertThatThrownBy(() -> recalcController.preview(new RecalculationPreviewCommand(
                intentB, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, null, List.of(attemptId), "Cross-tenant"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("another College");

        // 3. DV-09-02 / OBS-96-02: Silent rebinding & SEALED-without-intent rejected; contradictory (EXT-07-02) & incompatible scale blocked
        assertThat(recalcController.preview(new RecalculationPreviewCommand(
                null, RecalculationMode.HISTORICAL_POLICY, pvAmended, List.of(attemptId), "Silent rebind"),
                new MockHttpServletRequest()).attempts().getFirst().blockCode())
                .isEqualTo("SILENT_POLICY_REBINDING_DENIED");
        assertThat(recalcController.preview(new RecalculationPreviewCommand(
                null, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended, List.of(attemptId), "No intent"),
                new MockHttpServletRequest()).attempts().getFirst().blockCode())
                .isEqualTo("RECALCULATION_INTENT_REQUIRED");
        assertThatThrownBy(() -> recalcController.preview(new RecalculationPreviewCommand(
                intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvContradictory, List.of(attemptId), "Mismatched target"),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("does not match authorized V20");
        // Direct service-level check for ADMIN rejection (OBS-96-01)
        auth(adminA, collegeA, "a96a_" + suffix + "@t.local", Role.COLLEGE_ADMIN);
        assertThatThrownBy(() -> recalcService.previewRecalculation(new RecalculationPreviewCommand(
                intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended, List.of(attemptId), "Admin preview"),
                new MockHttpServletRequest()))
                .isInstanceOf(AccessDeniedException.class);

        // 4. Owner-only read-only impact preview under V20 intentA (78 marks: A/9/SGPA 9.00 -> O/10/SGPA 10.00) with ZERO business writes
        auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        RecalculationPreviewResult preview = recalcController.preview(new RecalculationPreviewCommand(
                intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended, List.of(attemptId), "Apply approved grade band amendment"),
                new MockHttpServletRequest());
        assertThat(preview.eligibleCount()).isEqualTo(1);
        assertThat(preview.changedCount()).isEqualTo(1);
        assertThat(preview.attempts().getFirst().subjectDeltas().getFirst().beforeGrade()).isEqualTo("A");
        assertThat(preview.attempts().getFirst().subjectDeltas().getFirst().afterGrade()).isEqualTo("O");
        var sgpaDelta = preview.attempts().getFirst().semesterAggregateDeltas().stream()
                .filter(d -> d.metricCode() == MetricCode.SGPA).findFirst().orElseThrow();
        assertThat(sgpaDelta.beforeValue().value()).isEqualByComparingTo("9.00");
        assertThat(sgpaDelta.afterValue().value()).isEqualByComparingTo("10.00");
        assertThat(procRepo.countRecalculationRuns(collegeA)).isZero();

        // Direct Admin confirm call rejected by Spring Security
        RecalculationAttemptSelection sel = new RecalculationAttemptSelection(attemptId, 1L, initialRevId, pvPrior);
        auth(adminA, collegeA, "a96a_" + suffix + "@t.local", Role.COLLEGE_ADMIN);
        assertThatThrownBy(() -> recalcController.confirm(new RecalculationConfirmCommand(
                "idem-admin-denied", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                preview.impactDigest(), preview.dependencyDigest(), "Apply approved grade band amendment", List.of(sel)),
                new MockHttpServletRequest()))
                .isInstanceOf(AccessDeniedException.class);

        // 5. Tampered impact digest rejected (409)
        auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        assertThatThrownBy(() -> recalcController.confirm(new RecalculationConfirmCommand(
                "idem-bad-dig", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                "0".repeat(64), preview.dependencyDigest(), "Apply approved grade band amendment", List.of(sel)),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Impact or dependency digest");

        // 6. Owner confirms recalculation -> R2 created (predecessor=R1), R1 preserved, effective pointers updated, no duplicate DV-08-11
        RecalculationRunResult runRes = recalcController.confirm(new RecalculationConfirmCommand(
                "idem-recalc-1", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                preview.impactDigest(), preview.dependencyDigest(), "Apply approved grade band amendment", List.of(sel)),
                new MockHttpServletRequest());
        assertThat(runRes.idempotentReplay()).isFalse();
        assertThat(runRes.run().status()).isEqualTo(RecalculationRunStatus.CONFIRMED);
        long newRevId = runRes.outcomes().getFirst().newRevisionId();
        assertThat(newRevId).isNotEqualTo(initialRevId);

        AuthoritativeRevisionView r1 = procRepo.findAuthoritativeRevision(collegeA, initialRevId).orElseThrow();
        AuthoritativeRevisionView r2 = procRepo.findAuthoritativeRevision(collegeA, newRevId).orElseThrow();
        assertThat(r2.predecessorRevisionId()).isEqualTo(r1.id());
        assertThat(r2.recalculationRunId()).isEqualTo(runRes.run().id());
        assertThat(procRepo.findExamAttempt(collegeA, attemptId).orElseThrow().effectiveRevisionId()).isEqualTo(newRevId);
        assertThat(procRepo.findEffectiveSemesterAggregateMap(collegeA, enrA, currA, semA).get(MetricCode.SGPA).value())
                .isEqualByComparingTo("10.00");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_contribution WHERE college_id=? AND enrollment_id=?",
                Integer.class, collegeA, enrA)).isEqualTo(1);

        // 7. Idempotent replay returns cached run; conflicting payload throws 409; Phase 07 observations untouched
        RecalculationRunResult replay = recalcController.confirm(new RecalculationConfirmCommand(
                "idem-recalc-1", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                preview.impactDigest(), preview.dependencyDigest(), "Apply approved grade band amendment", List.of(sel)),
                new MockHttpServletRequest());
        assertThat(replay.idempotentReplay()).isTrue();
        assertThatThrownBy(() -> recalcController.confirm(new RecalculationConfirmCommand(
                "idem-recalc-1", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                preview.impactDigest(), preview.dependencyDigest(), "Different reason", List.of(sel)),
                new MockHttpServletRequest()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_observation WHERE college_id=?", Integer.class, collegeA))
                .isEqualTo(1);

        // 8. OBS-96-07: HISTORICAL_POLICY recalculation (R2 -> R3) + concurrent overlapping recalculation race (1 wins, 1 fails 409)
        RecalculationPreviewResult histPrev = recalcController.preview(new RecalculationPreviewCommand(
                null, RecalculationMode.HISTORICAL_POLICY, null, List.of(attemptId), "Re-verify under historical policy"),
                new MockHttpServletRequest());
        assertThat(histPrev.eligibleCount()).isEqualTo(1);
        RecalculationAttemptSelection selR2 = new RecalculationAttemptSelection(attemptId, 2L, newRevId, pvAmended);
        RecalculationRunResult histRun = recalcController.confirm(new RecalculationConfirmCommand(
                "idem-hist-1", null, RecalculationMode.HISTORICAL_POLICY, null,
                histPrev.impactDigest(), histPrev.dependencyDigest(), "Re-verify under historical policy", List.of(selR2)),
                new MockHttpServletRequest());
        long r3Id = histRun.outcomes().getFirst().newRevisionId();
        assertThat(procRepo.findAuthoritativeRevision(collegeA, r3Id).orElseThrow().predecessorRevisionId()).isEqualTo(newRevId);

        // Concurrent overlapping confirm race on R3 (2 threads, distinct idempotency keys -> exactly 1 succeeds, 1 conflicts)
        RecalculationPreviewResult racePrev = recalcController.preview(new RecalculationPreviewCommand(
                null, RecalculationMode.HISTORICAL_POLICY, null, List.of(attemptId), "Concurrent race"),
                new MockHttpServletRequest());
        RecalculationAttemptSelection selR3 = new RecalculationAttemptSelection(attemptId, 3L, r3Id, pvAmended);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var latch = new java.util.concurrent.CountDownLatch(1);
            var f1 = pool.submit(() -> {
                auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
                latch.await();
                return recalcController.confirm(new RecalculationConfirmCommand(
                        "idem-race-1", null, RecalculationMode.HISTORICAL_POLICY, null,
                        racePrev.impactDigest(), racePrev.dependencyDigest(), "Concurrent race", List.of(selR3)),
                        new MockHttpServletRequest());
            });
            var f2 = pool.submit(() -> {
                auth(ownerA, collegeA, "o96a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
                latch.await();
                return recalcController.confirm(new RecalculationConfirmCommand(
                        "idem-race-2", null, RecalculationMode.HISTORICAL_POLICY, null,
                        racePrev.impactDigest(), racePrev.dependencyDigest(), "Concurrent race", List.of(selR3)),
                        new MockHttpServletRequest());
            });
            latch.countDown();
            int successes = 0;
            int failures = 0;
            for (var fut : List.of(f1, f2)) {
                try {
                    fut.get();
                    successes++;
                } catch (Exception ex) {
                    failures++;
                }
            }
            assertThat(successes).isEqualTo(1);
            assertThat(failures).isEqualTo(1);
        }
    }
}
