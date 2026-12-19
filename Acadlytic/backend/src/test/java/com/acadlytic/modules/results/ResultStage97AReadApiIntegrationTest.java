package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.controller.ResultProcessingController;
import com.acadlytic.modules.results.controller.ResultRecalculationController;
import com.acadlytic.modules.results.controller.ResultRecordsController;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultRecalculationDtos.*;
import com.acadlytic.modules.results.dto.ResultRecordsDtos.*;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessQueueRowView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ResultStage97AReadApiIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository procRepo;
    private ResultProcessingController procController;
    private ResultRecordsController recordsController;
    private ResultRecalculationController recalcController;
    private ResultValidationOrchestrator valOrchestrator;
    private MockMvc mvc;

    private long collegeA, collegeB, ownerA, adminA, ownerB, superAdmin;
    private long courseA, semA, enrProcessed, enrUnprocessed, subjA;
    private long pvPrior, pvAmended, intentA;
    private long attempt1Id, revReviewableId, revBlockedId, recalcRunId;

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

        String schema = "acadlytic_97a_" + suffix;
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
                "--app.results.records.enabled=true",
                "--app.results.validation.auto-worker.enabled=false",
                "--app.results.staging.retention-cleanup.enabled=false");

        procRepo = runtime.getBean(ResultProcessingFoundationRepository.class);
        procController = runtime.getBean(ResultProcessingController.class);
        recordsController = runtime.getBean(ResultRecordsController.class);
        recalcController = runtime.getBean(ResultRecalculationController.class);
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
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'Col 97A', 'ACTIVE', 'APPROVED'), (?, 'Col 97B', 'ACTIVE', 'APPROVED')",
                "C97A_" + suffix, "C97B_" + suffix);
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C97A_" + suffix);
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C97B_" + suffix);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES " +
                        "(?, ?, 'h', 'O', 'A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'A', 'A', 'COLLEGE_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, ?, 'h', 'O', 'B', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(NULL, ?, 'h', 'S', 'A', 'SUPER_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "o97a_" + suffix + "@t.local",
                collegeA, "a97a_" + suffix + "@t.local",
                collegeB, "o97b_" + suffix + "@t.local",
                "sa97_" + suffix + "@t.local");
        ownerA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o97a_" + suffix + "@t.local");
        adminA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "a97a_" + suffix + "@t.local");
        ownerB = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "o97b_" + suffix + "@t.local");
        superAdmin = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "sa97_" + suffix + "@t.local");

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS97', 'Computer Science', 'UG', 6)", collegeA);
        courseA = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS97', 'Computer Science', 'UG', 6, 'PUBLISHED')", collegeA, courseA);
        long currA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Semester 1')", collegeA, currA);
        semA = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeA);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'Batch 26', 60)", collegeA, courseA, currA, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'CS101', 'DSA', 'THEORY')", collegeA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00)",
                collegeA, currA, semA, s1);
        subjA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST97_1', 'Aarav Rao', 'ACTIVE'), (?, 'ST97_2', 'Unprocessed Stu', 'ACTIVE')", collegeA, collegeA);
        long stu1 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST97_1'", Long.class, collegeA);
        long stu2 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST97_2'", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES " +
                        "(?, ?, ?, ?, ?, ?, '009701', 'ACTIVE'), (?, ?, ?, ?, ?, ?, '009702', 'ACTIVE')",
                collegeA, stu1, courseA, currA, ayId, batchId, collegeA, stu2, courseA, currA, ayId, batchId);
        enrProcessed = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009701'", Long.class, collegeA);
        enrUnprocessed = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009702'", Long.class, collegeA);

        for (long enr : List.of(enrProcessed, enrUnprocessed)) {
            jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE')",
                    collegeA, enr, currA, semA, ayId);
            long sseId = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=?", Long.class, collegeA, enr);
            jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00, 100.00, 40.00)",
                    collegeA, sseId, subjA);
        }

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU97', 'Auth 97', 'AUTONOMOUS', 'ev')", collegeA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG97', 1, 'Reg 97', 'ev')", collegeA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regId, courseA);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15')",
                collegeA, scopeId, batchId, currA, semA, ayId);
        long examId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL')",
                collegeA, examId);
        long relId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P97_1', 'Policy 97 Prior'), (?, 'P97_2', 'Policy 97 Amended')", collegeA, collegeA);
        long pol1 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P97_1'", Long.class, collegeA);
        long pol2 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='P97_2'", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeA, pol1, authId, regId, collegeA, pol2, authId, regId);
        pvPrior = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol1);
        pvAmended = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, pol2);

        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                        "(?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 80, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL'), " +
                        "(?, ?, 'O', 'Out', 10, 75, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 75, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL')",
                collegeA, pvPrior, collegeA, pvPrior, collegeA, pvPrior,
                collegeA, pvAmended, collegeA, pvAmended, collegeA, pvAmended);
        for (long pv : List.of(pvPrior, pvAmended)) {
            jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES (?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE)",
                    collegeA, pv, collegeA, pv);
            jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES (?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'SGPA rule', '{}')",
                    collegeA, pv);
            procRepo.insertPolicyProcessingRule(
                    collegeA, pv, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                    DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.OFFICIAL,
                    EvidenceStatus.VERIFIED, "Ref", ownerA, Instant.now());
        }

        // V20 intent
        jdbc.update("INSERT INTO result_policy_impact (college_id, target_version_id, command_json, review_json, dependencies_digest, confirmation_digest, created_at, expires_at) VALUES (?, ?, '{}', '{}', REPEAT('a', 64), REPEAT('b', 64), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 1 DAY)",
                collegeA, pvAmended);
        long impA = jdbc.queryForObject("SELECT id FROM result_policy_impact WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_activation (college_id, impact_id, policy_version_id, idempotency_key, request_digest, operation, actor_user_id, reason, effective_at, reviewed_inventory) VALUES (?, ?, ?, 'act97', REPEAT('c', 64), 'CUSTOM', ?, 'Amend', UTC_TIMESTAMP(6), '{}')",
                collegeA, impA, pvAmended, ownerA);
        long actA = jdbc.queryForObject("SELECT id FROM result_policy_activation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_recalculation_intent (college_id, activation_id, course_id, authority_scope_id, prior_policy_version_id, next_policy_version_id, state) VALUES (?, ?, ?, ?, ?, ?, 'DEFERRED')",
                collegeA, actA, courseA, scopeId, pvPrior, pvAmended);
        intentA = jdbc.queryForObject("SELECT id FROM result_recalculation_intent WHERE college_id=?", Long.class, collegeA);

        // Stage & validate both enrollments (009701 processed + recalculated, 009702 left unprocessed in staging)
        long cand1 = stageAndValidate(stu1, enrProcessed, courseA, batchId, currA, semA, ayId, authId, scopeId, examId, relId, pvPrior, "78", "m97_1");
        stageAndValidate(stu2, enrUnprocessed, courseA, batchId, currA, semA, ayId, authId, scopeId, examId, relId, pvPrior, "82", "m97_2");

        auth(ownerA, collegeA, "o97a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        var rd1 = runtime.getBean(com.acadlytic.modules.results.service.ResultReadinessService.class).getReadinessDetail(cand1, "P1");
        ProcessingPartitionSelectionItem item1 = new ProcessingPartitionSelectionItem(
                cand1, "P1", 1, 0, rd1.latestRun().validationDigest(), rd1.latestRun().dependencyDigest());
        ProcessingPreviewResult prev = procController.preview(new ProcessingPreviewCommand(List.of(item1)), new MockHttpServletRequest());
        ProcessingConfirmResult conf = procController.confirm(
                new ProcessingConfirmCommand("idem-p97", prev.previewDigest(), prev.dependencyDigest(), List.of(item1)),
                new MockHttpServletRequest());
        attempt1Id = conf.outcomes().getFirst().attemptId();
        long r1Id = conf.outcomes().getFirst().resultRevisionId();

        // Owner recalculates attempt1Id via intentA -> R2 (SGPA 9.00 -> 10.00)
        RecalculationPreviewResult rPrev = recalcController.preview(new RecalculationPreviewCommand(
                intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended, List.of(attempt1Id), "Band update"),
                new MockHttpServletRequest());
        RecalculationRunResult rRun = recalcController.confirm(new RecalculationConfirmCommand(
                "idem-r97", intentA, RecalculationMode.AUTHORIZED_POLICY_AMENDMENT, pvAmended,
                rPrev.impactDigest(), rPrev.dependencyDigest(), "Band update",
                List.of(new RecalculationAttemptSelection(attempt1Id, 1L, r1Id, pvPrior))),
                new MockHttpServletRequest());
        recalcRunId = rRun.run().id();
        long r2Id = rRun.outcomes().getFirst().newRevisionId();

        // Seed two discrepancy revisions on a supplementary attempt for BE-97-02/03: one REVIEW_REQUIRED, one BLOCKED
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'SUP27', 'SUPPLEMENTARY', '2027-02-15')",
                collegeA, scopeId, batchId, currA, semA, ayId);
        long suppExamId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='SUP27'", Long.class, collegeA);
        long suppAttId = procRepo.insertExamAttempt(collegeA, enrProcessed, stu1, courseA, batchId, currA, semA, ayId, suppExamId, ExamKind.SUPPLEMENTARY, 2, Instant.now());
        long reqId = conf.request().id();
        revReviewableId = procRepo.insertAuthoritativeRevision(
                collegeA, suppAttId, 1, null, pvAmended, Mode.IMPORT_AND_VERIFY, reqId, null,
                CoverageKind.FULL, FinalityState.PROVISIONAL, DiscrepancyState.REVIEW_REQUIRED, null, ownerA, Instant.now());
        revBlockedId = procRepo.insertAuthoritativeRevision(
                collegeA, suppAttId, 2, revReviewableId, pvAmended, Mode.IMPORT_AND_VERIFY, reqId, null,
                CoverageKind.FULL, FinalityState.PROVISIONAL, DiscrepancyState.BLOCKED, null, ownerA, Instant.now());
        // Make revReviewableId the effective revision of suppAttId so it is reviewable while revBlockedId is BLOCKED
        procRepo.updateEffectiveRevisionPointer(collegeA, suppAttId, revReviewableId, 0L);
        long spId = procRepo.listRevisionSourcePartitions(collegeA, r2Id).getFirst().id();
        procRepo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                revReviewableId, subjA, subjA, null, spId, "CS101", UnitType.THEORY, RequirementType.CORE,
                new DecimalText("90"), new DecimalText("78"), null, new DecimalText("100"),
                "O", "O", null, new DecimalText("10"), new DecimalText("10"), null,
                new DecimalText("4"), new DecimalText("4"), null,
                new DecimalText("4"), new DecimalText("4"), null,
                new DecimalText("4"), new DecimalText("4"), null,
                "PASS", "PASS", null, null, "REVIEW_REQUIRED", "{}"));
    }

    private long stageAndValidate(
            long stuId, long enrId, long courseId, long batchId, long currId, long semId, long ayId,
            long authId, long scopeId, long examId, long relId, long pvId, String marks, String ref) {
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', ?, 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, ref, ownerA);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=? AND origin_reference=?", Long.class, collegeA, ref);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcId, enrId, stuId, courseId, batchId, currId, semId, ayId, authId, scopeId, examId, relId, pvId, ownerA);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=? AND source_id=?", Long.class, collegeA, srcId);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candId, srcId, ownerA);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candId);
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, academic_scope_key) VALUES (?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'MARKS', 'manual:0', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, 100.00, 'CS101')",
                collegeA, candId, candRevId, subjA, marks, marks);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', ?, TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candId, candRevId, "idem_" + ref, ownerA);
        auth(ownerA, collegeA, "o97a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        valOrchestrator.requestManualRevalidation(candId, "P1", new com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand(1, 0, "init_" + ref));
        valOrchestrator.pollAndProcessBatch();
        return candId;
    }

    private void auth(long userId, Long collegeId, String email, Role role) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, role, collegeId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    @Order(1)
    void allReadApiExtensions_be97_01_to_08_securityAndIntegrity() throws Exception {
        // OBS-98-06 / REV-97C-04: Capture representative persisted rows & pointers before all BE-97-01..08 reads
        var attemptsBefore = jdbc.queryForList("SELECT id, effective_revision_id, version FROM result_exam_attempt WHERE college_id=? ORDER BY id", collegeA);
        var contribsBefore = jdbc.queryForList("SELECT id, active_attempt_id, active_revision_id, active_subject_outcome_id, version FROM result_effective_contribution WHERE college_id=? ORDER BY id", collegeA);
        var semPtrsBefore = jdbc.queryForList("SELECT id, semester_aggregate_id, version FROM result_effective_semester_aggregate WHERE college_id=? ORDER BY id", collegeA);
        var cumPtrsBefore = jdbc.queryForList("SELECT id, cumulative_aggregate_id, version FROM result_effective_cumulative_aggregate WHERE college_id=? ORDER BY id", collegeA);
        var revsBefore = jdbc.queryForList("SELECT id, revision_number, finality_state, discrepancy_state FROM result_authoritative_revision WHERE college_id=? ORDER BY id", collegeA);
        var recalcRunsBefore = jdbc.queryForList("SELECT * FROM result_recalculation_run WHERE college_id=? ORDER BY id", collegeA);

        // BE-97-01: Filtered eligible partitions (search by leading-zero Hall Ticket '009702')
        auth(adminA, collegeA, "a97a_" + suffix + "@t.local", Role.COLLEGE_ADMIN);
        Page<ReadinessQueueRowView> filtered = procController.eligiblePartitions(
                ReadinessState.READY_FOR_PROCESSING, null, courseA, null, semA, null, null, "009702", 0, 20);
        assertThat(filtered.items()).hasSize(1);
        assertThat(filtered.items().getFirst().studentCode()).isEqualTo("ST97_2");

        // BE-97-02 & BE-97-03: Discrepancy queue & detail distinguishing REVIEW_REQUIRED vs BLOCKED
        Page<DiscrepancyQueueRowView> dq = procController.discrepancyQueue(null, courseA, semA, null, "009701", 0, 20);
        assertThat(dq.items()).hasSize(2);
        DiscrepancyDetailView revDetail = procController.discrepancyDetail(revReviewableId);
        assertThat(revDetail.reviewable()).isTrue();
        assertThat(revDetail.subjects()).hasSize(1);
        assertThat(revDetail.subjects().getFirst().officialMarks().text()).isEqualTo("90");
        assertThat(revDetail.subjects().getFirst().calculatedMarks().text()).isEqualTo("78");

        DiscrepancyDetailView blkDetail = procController.discrepancyDetail(revBlockedId);
        assertThat(blkDetail.reviewable()).isFalse();
        assertThat(blkDetail.nonReviewableReason()).contains("BLOCKED");

        // BE-97-04 & BE-97-05: Student Result Directory & Detail (unprocessed 009702 excluded; leading-zero 009701 preserved; SGPA=10)
        Page<StudentResultDirectoryRowView> stuDir = recordsController.listStudents(courseA, null, semA, "0097", 0, 20);
        assertThat(stuDir.items()).hasSize(1);
        assertThat(stuDir.items().getFirst().hallTicketNumber()).isEqualTo("009701");
        assertThat(stuDir.items().getFirst().metrics().stream()
                .filter(m -> m.metricCode() == MetricCode.SGPA).findFirst().orElseThrow().value().value())
                .isEqualByComparingTo("10");

        StudentResultDetailView stuDetail = recordsController.studentDetail(enrProcessed, semA);
        assertThat(stuDetail.hallTicketNumber()).isEqualTo("009701");
        assertThat(stuDetail.selectedSemester().semesterMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.SGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo("10");
                })
                .noneMatch(m -> m.metricCode() == MetricCode.CGPA);
        assertThat(stuDetail.selectedSemester().cumulativeMetrics()).isEmpty(); // Not configured -> not fabricated!
        assertThat(stuDetail.selectedSemester().revisionLineage().recalculationRunId()).isEqualTo(recalcRunId);

        // BE-97-06: Semester Results Directory
        Page<SemesterResultDirectoryRowView> semDir = recordsController.listSemesters(null, courseA, null, semA, null, null, "009701", 0, 20);
        assertThat(semDir.items()).hasSize(2); // REGULAR + SUPPLEMENTARY attempts

        // BE-97-07: Attempt History (REGULAR R1->R2 + SUPPLEMENTARY + effective contribution)
        StudentAttemptHistoryView attHist = recordsController.attemptHistory(enrProcessed, semA);
        assertThat(attHist.attempts()).hasSize(2);
        assertThat(attHist.attempts().getFirst().revisions()).hasSize(2);
        assertThat(attHist.effectiveContributions()).hasSize(1);

        // BE-97-08: Enriched Recalculation Run Detail (run + intent + R1->R2 before/after deltas)
        RecalculationRunDetailView runDetail = recalcController.runDetail(recalcRunId);
        assertThat(runDetail.intent().id()).isEqualTo(intentA);
        assertThat(runDetail.revisions()).hasSize(1);
        assertThat(runDetail.revisions().getFirst().subjectDeltas().getFirst().beforeGrade()).isEqualTo("A");
        assertThat(runDetail.revisions().getFirst().subjectDeltas().getFirst().afterGrade()).isEqualTo("O");

        // OBS-98-06 / REV-97C-04: Assert zero mutations across all persisted rows & pointers after BE-97-01..08 reads
        assertThat(jdbc.queryForList("SELECT id, effective_revision_id, version FROM result_exam_attempt WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(attemptsBefore);
        assertThat(jdbc.queryForList("SELECT id, active_attempt_id, active_revision_id, active_subject_outcome_id, version FROM result_effective_contribution WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(contribsBefore);
        assertThat(jdbc.queryForList("SELECT id, semester_aggregate_id, version FROM result_effective_semester_aggregate WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(semPtrsBefore);
        assertThat(jdbc.queryForList("SELECT id, cumulative_aggregate_id, version FROM result_effective_cumulative_aggregate WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(cumPtrsBefore);
        assertThat(jdbc.queryForList("SELECT id, revision_number, finality_state, discrepancy_state FROM result_authoritative_revision WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(revsBefore);
        assertThat(jdbc.queryForList("SELECT * FROM result_recalculation_run WHERE college_id=? ORDER BY id", collegeA)).isEqualTo(recalcRunsBefore);

        // Security: SUPER_ADMIN denied (403) on MockMvc; College B cross-tenant denied (404)
        AcadlyticUserPrincipal adminP = new AcadlyticUserPrincipal(adminA, "a97a_" + suffix + "@t.local", Role.COLLEGE_ADMIN, collegeA);
        AcadlyticUserPrincipal saP = new AcadlyticUserPrincipal(superAdmin, "sa97_" + suffix + "@t.local", Role.SUPER_ADMIN, null);
        mvc.perform(get("/api/v1/college/results/records/students").with(SecurityMockMvcRequestPostProcessors.user(adminP)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/college/results/records/students").with(SecurityMockMvcRequestPostProcessors.user(saP)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/college/results/processing/discrepancies/queue").with(SecurityMockMvcRequestPostProcessors.user(saP)))
                .andExpect(status().isForbidden());

        auth(ownerB, collegeB, "o97b_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        assertThatThrownBy(() -> recordsController.studentDetail(enrProcessed, semA)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> procController.discrepancyDetail(revReviewableId)).isInstanceOf(AppException.class);
        assertThatThrownBy(() -> recalcController.runDetail(recalcRunId)).isInstanceOf(AppException.class);
    }

    @Test
    @Order(2)
    void obs97A_focusedVerificationAssertions() throws Exception {
        auth(ownerA, collegeA, "o97a_" + suffix + "@t.local", Role.COLLEGE_OWNER);

        // OBS-97A-01: publicationReleaseId filter on BE-97-06
        Long relId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id = ? LIMIT 1", Long.class, collegeA);
        Page<SemesterResultDirectoryRowView> byRel = recordsController.listSemesters(null, courseA, null, semA, null, relId, "009701", 0, 20);
        assertThat(byRel.items()).isNotEmpty();
        Page<SemesterResultDirectoryRowView> noRel = recordsController.listSemesters(null, courseA, null, semA, null, relId + 99999L, "009701", 0, 20);
        assertThat(noRel.items()).isEmpty();

        // OBS-97A-02: effective contributions, BLOCKED/SUPERSEDED exclusion & missing-pointer negative fallback
        StudentAttemptHistoryView hist = recordsController.attemptHistory(enrProcessed, semA);
        assertThat(hist.effectiveContributions()).isNotEmpty();
        StudentResultDetailView stuDetail = recordsController.studentDetail(enrProcessed, semA);
        assertThat(stuDetail.selectedSemester().revisionLineage().revisionId()).isNotEqualTo(revBlockedId);
        assertThat(stuDetail.selectedSemester().subjects()).hasSize(1);

        // Negative fallback: deleting result_effective_contribution must NOT silently promote lineage.revisionId() finalized outcomes
        var savedEc = jdbc.queryForMap("SELECT * FROM result_effective_contribution WHERE college_id = ? AND enrollment_id = ? LIMIT 1", collegeA, enrProcessed);
        jdbc.update("DELETE FROM result_effective_contribution WHERE college_id = ? AND enrollment_id = ?", collegeA, enrProcessed);
        try {
            StudentResultDetailView noEcDetail = recordsController.studentDetail(enrProcessed, semA);
            assertThat(noEcDetail.selectedSemester().subjects()).isEmpty();
        } finally {
            jdbc.update("INSERT INTO result_effective_contribution (college_id, enrollment_id, curriculum_id, semester_id, canonical_curriculum_subject_id, active_attempt_id, active_revision_id, active_subject_outcome_id, selection_rule, selection_evidence_json, updated_at, version) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    savedEc.get("college_id"), savedEc.get("enrollment_id"), savedEc.get("curriculum_id"), savedEc.get("semester_id"),
                    savedEc.get("canonical_curriculum_subject_id"), savedEc.get("active_attempt_id"), savedEc.get("active_revision_id"),
                    savedEc.get("active_subject_outcome_id"), savedEc.get("selection_rule"), savedEc.get("selection_evidence_json"),
                    savedEc.get("updated_at"), savedEc.get("version"));
        }

        // OBS-97A-03: live dependency drift filters out drifted READY_FOR_PROCESSING row without false empty pages
        Long cand2Id = jdbc.queryForObject(
                "SELECT id FROM result_candidate WHERE college_id = ? AND enrollment_id = ?", Long.class, collegeA, enrUnprocessed);
        assertThat(procController.eligiblePartitions(
                ReadinessState.READY_FOR_PROCESSING, null, courseA, null, semA, null, null, "009702", 0, 20).items()).hasSize(1);
        // Add a second READY_FOR_PROCESSING partition for enrUnprocessed (P2) so total=2, drift cand2/P1, and verify page=0,size=1 returns P2 (no false empty page)
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, academic_scope_key) " +
                        "VALUES (?, ?, (SELECT id FROM result_candidate_revision WHERE candidate_id=? LIMIT 1), 'P2', 'SUBJECT', 'THEORY', ?, 'CS101', 'MARKS', 'manual:1', '85', 'NUMERIC_TEXT', 'NUMERIC', 85, 100.00, 'CS101')",
                collegeA, cand2Id, cand2Id, subjA);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) " +
                        "VALUES (?, ?, (SELECT id FROM result_candidate_revision WHERE candidate_id=? LIMIT 1), 'P2', 'idem_p2_97b1', TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, cand2Id, cand2Id, ownerA);
        valOrchestrator.requestManualRevalidation(cand2Id, "P2", new com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand(1, 0, "init_p2_97b1"));
        valOrchestrator.pollAndProcessBatch();
        jdbc.update("UPDATE result_observation SET normalized_decimal = 83.00 WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P1'", collegeA, cand2Id);
        try {
            Page<ReadinessQueueRowView> driftedPage0 = procController.eligiblePartitions(
                    ReadinessState.READY_FOR_PROCESSING, null, courseA, null, semA, null, null, "009702", 0, 1);
            assertThat(driftedPage0.items()).hasSize(1);
            assertThat(driftedPage0.items().getFirst().partitionKey()).isEqualTo("P2");
            assertThat(driftedPage0.totalElements()).isEqualTo(1L);
            Page<ReadinessQueueRowView> driftedPage1 = procController.eligiblePartitions(
                    ReadinessState.READY_FOR_PROCESSING, null, courseA, null, semA, null, null, "009702", 1, 1);
            assertThat(driftedPage1.items()).isEmpty();
            assertThat(driftedPage1.totalElements()).isEqualTo(1L);
        } finally {
            jdbc.update("UPDATE result_observation SET normalized_decimal = 82.00 WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P1'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_partition_readiness WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_validation_issue WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_validation_run WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_validation_outbox WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_confirmation_receipt WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
            jdbc.update("DELETE FROM result_observation WHERE college_id = ? AND candidate_id = ? AND partition_key = 'P2'", collegeA, cand2Id);
        }

        // OBS-97A-04: subject-level BLOCKING disposition makes revision non-reviewable
        jdbc.update("UPDATE result_subject_outcome SET discrepancy_disposition = 'BLOCKING' WHERE college_id = ? AND revision_id = ?",
                collegeA, revReviewableId);
        try {
            DiscrepancyDetailView blkSubjDetail = procController.discrepancyDetail(revReviewableId);
            assertThat(blkSubjDetail.reviewable()).isFalse();
            assertThat(blkSubjDetail.nonReviewableReason()).contains("BLOCKING");
            Page<DiscrepancyQueueRowView> revOnly = procController.discrepancyQueue(null, courseA, semA, true, "009701", 0, 20);
            assertThat(revOnly.items()).noneMatch(r -> r.revisionId() == revReviewableId);
        } finally {
            jdbc.update("UPDATE result_subject_outcome SET discrepancy_disposition = 'REVIEW_REQUIRED' WHERE college_id = ? AND revision_id = ?",
                    collegeA, revReviewableId);
        }

        // OBS-97A-05: exact before/after subject & semester deltas, cumulativeAggregateDeltas, FAILED run empty revisions, and earlier run immutability
        RecalculationRunDetailView okDetail = recalcController.runDetail(recalcRunId);
        var revOutcome = okDetail.revisions().getFirst();
        assertThat(revOutcome.cumulativeAggregateDeltas()).isNotNull();
        assertThat(revOutcome.subjectDeltas().getFirst().beforeMarks().value()).isEqualByComparingTo("78");
        assertThat(revOutcome.subjectDeltas().getFirst().afterMarks().value()).isEqualByComparingTo("78");
        assertThat(revOutcome.subjectDeltas().getFirst().beforeGrade()).isEqualTo("A");
        assertThat(revOutcome.subjectDeltas().getFirst().afterGrade()).isEqualTo("O");
        assertThat(revOutcome.subjectDeltas().getFirst().beforeGradePoints().value()).isEqualByComparingTo("9");
        assertThat(revOutcome.subjectDeltas().getFirst().afterGradePoints().value()).isEqualByComparingTo("10");
        assertThat(revOutcome.semesterAggregateDeltas())
                .anySatisfy(d -> {
                    assertThat(d.metricCode()).isEqualTo(MetricCode.SGPA);
                    assertThat(d.changed()).isTrue();
                    assertThat(d.beforeValue().value()).isEqualByComparingTo("9");
                    assertThat(d.afterValue().value()).isEqualByComparingTo("10");
                });
        jdbc.update("INSERT INTO result_recalculation_run (college_id, intent_id, actor_user_id, idempotency_key, impact_digest, impact_json, status, reason, created_at) " +
                        "VALUES (?, ?, ?, 'idem-fail-97a', REPEAT('d', 64), '{}', 'FAILED', 'Failed test', UTC_TIMESTAMP(6))",
                collegeA, intentA, ownerA);
        Long failedRunId = jdbc.queryForObject("SELECT id FROM result_recalculation_run WHERE college_id=? AND idempotency_key='idem-fail-97a'", Long.class, collegeA);
        RecalculationRunDetailView failedDetail = recalcController.runDetail(failedRunId);
        assertThat(failedDetail.run().status().name()).isEqualTo("FAILED");
        assertThat(failedDetail.revisions()).isEmpty();
        // Verify COLLEGE_ADMIN can read intents/runs/detail but is denied preview (403)
        AcadlyticUserPrincipal adminReadP = new AcadlyticUserPrincipal(adminA, "a97a_" + suffix + "@t.local", Role.COLLEGE_ADMIN, collegeA);
        mvc.perform(get("/api/v1/college/results/recalculation/intents").with(SecurityMockMvcRequestPostProcessors.user(adminReadP)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/college/results/recalculation/runs/" + recalcRunId).with(SecurityMockMvcRequestPostProcessors.user(adminReadP)))
                .andExpect(status().isOk());
        auth(ownerA, collegeA, "o97a_" + suffix + "@t.local", Role.COLLEGE_OWNER);

        // OBS-97A-06: zero business writes during all GET calls
        int revCountBefore = jdbc.queryForObject("SELECT COUNT(*) FROM result_authoritative_revision WHERE college_id = ?", Integer.class, collegeA);
        int effCountBefore = jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_contribution WHERE college_id = ?", Integer.class, collegeA);
        int reqCountBefore = jdbc.queryForObject("SELECT COUNT(*) FROM result_processing_request WHERE college_id = ?", Integer.class, collegeA);
        int recCountBefore = jdbc.queryForObject("SELECT COUNT(*) FROM result_recalculation_run WHERE college_id = ?", Integer.class, collegeA);

        procController.eligiblePartitions(ReadinessState.READY_FOR_PROCESSING, null, courseA, null, semA, null, null, null, 0, 20);
        procController.discrepancyQueue(null, courseA, semA, null, null, 0, 20);
        procController.discrepancyDetail(revReviewableId);
        recordsController.listStudents(courseA, null, semA, null, 0, 20);
        recordsController.studentDetail(enrProcessed, semA);
        recordsController.listSemesters(null, courseA, null, semA, null, relId, null, 0, 20);
        recordsController.attemptHistory(enrProcessed, semA);
        recalcController.runDetail(recalcRunId);

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_authoritative_revision WHERE college_id = ?", Integer.class, collegeA)).isEqualTo(revCountBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_contribution WHERE college_id = ?", Integer.class, collegeA)).isEqualTo(effCountBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_processing_request WHERE college_id = ?", Integer.class, collegeA)).isEqualTo(reqCountBefore);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_recalculation_run WHERE college_id = ?", Integer.class, collegeA)).isEqualTo(recCountBefore);
    }

    @Test
    @Order(3)
    void obs97A_05_cumulativeDeltasAndSubsequentRunImmutability() {
        auth(ownerA, collegeA, "o97a_" + suffix + "@t.local", Role.COLLEGE_OWNER);
        // Verify earlier recalculation run evidence remains immutable even after a subsequent run on the same attempt
        RecalculationRunDetailView beforeSubsequent = recalcController.runDetail(recalcRunId);
        long r2Id = beforeSubsequent.revisions().getFirst().newRevisionId();

        // Execute a second recalculation (HISTORICAL_POLICY, R2 -> R3)
        RecalculationPreviewResult prev2 = recalcController.preview(new RecalculationPreviewCommand(
                null, RecalculationMode.HISTORICAL_POLICY, pvAmended, List.of(attempt1Id), "Subsequent audit"),
                new MockHttpServletRequest());
        RecalculationRunResult run2 = recalcController.confirm(new RecalculationConfirmCommand(
                "idem-r97-subseq", null, RecalculationMode.HISTORICAL_POLICY, pvAmended,
                prev2.impactDigest(), prev2.dependencyDigest(), "Subsequent audit",
                List.of(new RecalculationAttemptSelection(attempt1Id, 2L, r2Id, pvAmended))),
                new MockHttpServletRequest());
        long r3Id = run2.outcomes().getFirst().newRevisionId();

        // Seed persisted cumulative aggregate snapshots for R1 (CGPA=8.50) and R2 (CGPA=9.25) to verify BE-97-08 exact cumulative deltas
        long r1Id = beforeSubsequent.revisions().getFirst().predecessorRevisionId();
        Long currId = jdbc.queryForObject("SELECT curriculum_id FROM result_exam_attempt WHERE id = ?", Long.class, attempt1Id);
        jdbc.update("INSERT INTO result_cumulative_aggregate (college_id, enrollment_id, curriculum_id, up_to_semester_id, snapshot_seq, policy_version_id, source_revision_id, metric_code, calculated_value, effective_value, coverage_completeness, finality_state, discrepancy_disposition, input_contribution_digest, calculation_evidence_json, created_at) " +
                        "VALUES (?, ?, ?, ?, 1, ?, ?, 'CGPA', 8.50, 8.50, 'COMPLETE', 'SUPERSEDED', 'NONE', REPEAT('a', 64), '{}', UTC_TIMESTAMP(6)), " +
                        "(?, ?, ?, ?, 2, ?, ?, 'CGPA', 9.25, 9.25, 'COMPLETE', 'FINAL', 'NONE', REPEAT('b', 64), '{}', UTC_TIMESTAMP(6))",
                collegeA, enrProcessed, currId, semA, pvPrior, r1Id,
                collegeA, enrProcessed, currId, semA, pvAmended, r2Id);

        RecalculationRunDetailView afterSubsequent = recalcController.runDetail(recalcRunId);
        var revOutcome = afterSubsequent.revisions().getFirst();
        assertThat(revOutcome.newRevisionId()).isEqualTo(r2Id);
        assertThat(revOutcome.cumulativeAggregateDeltas())
                .anySatisfy(cd -> {
                    assertThat(cd.metricCode()).isEqualTo(MetricCode.CGPA);
                    assertThat(cd.changed()).isTrue();
                    assertThat(cd.beforeValue().value()).isEqualByComparingTo("8.50");
                    assertThat(cd.afterValue().value()).isEqualByComparingTo("9.25");
                });
        RecalculationRunDetailView run2Detail = recalcController.runDetail(run2.run().id());
        assertThat(run2Detail.revisions().getFirst().predecessorRevisionId()).isEqualTo(r2Id);
        assertThat(run2Detail.revisions().getFirst().newRevisionId()).isEqualTo(r3Id);
    }

    @Test
    @Order(4)
    void v23FeatureDisabledCompatibility_startsCleanlyWithoutPhase09Controllers() {
        try (ConfigurableApplicationContext disabledCtx = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + ((DriverManagerDataSource) jdbc.getDataSource()).getUrl(),
                "--spring.datasource.username=root",
                "--spring.datasource.password=",
                "--spring.flyway.enabled=false",
                "--spring.jpa.hibernate.ddl-auto=none",
                "--app.results.references.enabled=true",
                "--app.results.policies.enabled=true",
                "--app.results.governance.enabled=true",
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=true",
                "--app.results.processing.enabled=false",
                "--app.results.records.enabled=false")) {
            assertThat(disabledCtx.getBeansOfType(ResultProcessingController.class)).isEmpty();
            assertThat(disabledCtx.getBeansOfType(ResultRecordsController.class)).isEmpty();
            assertThat(disabledCtx.getBeansOfType(ResultRecalculationController.class)).isEmpty();
        }
    }
}
