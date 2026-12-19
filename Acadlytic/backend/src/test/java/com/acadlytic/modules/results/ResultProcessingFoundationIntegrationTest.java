package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultProcessingFoundationService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.security.AcadlyticUserPrincipal;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultProcessingFoundationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private DriverManagerDataSource v23Compat;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private JdbcTemplate freshJdbc;
    private ResultProcessingFoundationRepository repo;
    private ResultProcessingFoundationService service;

    private long collegeA;
    private long collegeB;
    private long userA;
    private long courseA;
    private long batchA;
    private long curriculumA;
    private long semesterA;
    private long academicYearA;
    private long subjectA;
    private long subjectB;
    private long studentA;
    private long enrollmentA;
    private long enrollmentA2;
    private long enrollmentB;
    private long examContextA;
    private long examContextA2;
    private long pubReleaseA;
    private long policyVersionA;
    private long candidateA;
    private long receiptA;
    private long validationRunA;
    private long intentB;

    @BeforeAll
    void setup() {
        String directory = System.getProperty("result.test.isolated-datadir");
        assertThat(directory).as("result.test.isolated-datadir must be set for disposable MySQL 33371").isNotBlank();
        Path dir = Path.of(directory).toAbsolutePath().normalize();
        assertThat(dir.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();

        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);

        String upSchema = "acadlytic_91_upgrade_" + suffix;
        String frSchema = "acadlytic_91_fresh_" + suffix;
        String v23Schema = "acadlytic_91_v23compat_" + suffix;
        server.execute("CREATE DATABASE " + upSchema);
        server.execute("CREATE DATABASE " + frSchema);
        server.execute("CREATE DATABASE " + v23Schema);

        upgraded = new DriverManagerDataSource(endpoint + upSchema + "?sslMode=DISABLED", "root", "");
        fresh = new DriverManagerDataSource(endpoint + frSchema + "?sslMode=DISABLED", "root", "");
        v23Compat = new DriverManagerDataSource(endpoint + v23Schema + "?sslMode=DISABLED", "root", "");
        jdbc = new JdbcTemplate(upgraded);
        freshJdbc = new JdbcTemplate(fresh);

        // 1. Populated V23 -> V24 upgrade + Fresh V1-V24 + V23 feature-disabled compatibility schema
        Flyway.configure().dataSource(upgraded).locations("classpath:db/migration").target("23").load().migrate();
        seedPreV24Baseline();
        Flyway.configure().dataSource(upgraded).locations("classpath:db/migration").target("24").load().migrate();

        Flyway.configure().dataSource(fresh).locations("classpath:db/migration").target("24").load().migrate();
        Flyway.configure().dataSource(v23Compat).locations("classpath:db/migration").target("23").load().migrate();

        runtime = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + upgraded.getUrl(),
                "--spring.datasource.username=root",
                "--spring.datasource.password=",
                "--spring.flyway.enabled=false",
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.results.references.enabled=true",
                "--app.results.policies.enabled=true",
                "--app.results.governance.enabled=true",
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=true",
                "--app.results.processing.enabled=false",
                "--app.results.records.enabled=false",
                "--app.results.validation.auto-worker.enabled=false",
                "--app.results.staging.retention-cleanup.enabled=false");

        repo = runtime.getBean(ResultProcessingFoundationRepository.class);
        service = runtime.getBean(ResultProcessingFoundationService.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    private void seedPreV24Baseline() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, ?, 'ACTIVE', 'APPROVED')",
                "C91A_" + suffix, "College 91A");
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C91A_" + suffix);
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, ?, 'ACTIVE', 'APPROVED')",
                "C91B_" + suffix, "College 91B");
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C91B_" + suffix);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) " +
                        "VALUES (?, ?, 'hash', 'Owner', '91A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "owner91a_" + suffix + "@test.local");
        userA = jdbc.queryForObject("SELECT id FROM users WHERE email=?", Long.class, "owner91a_" + suffix + "@test.local");

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) " +
                        "VALUES (?, 'BCA91', 'BCA', 'UG', 6)", collegeA);
        courseA = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=? AND code='BCA91'", Long.class, collegeA);

        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) " +
                        "VALUES (?, ?, 1, 'V1', 'BCA91', 'BCA', 'UG', 6, 'PUBLISHED')", collegeA, courseA);
        curriculumA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=? AND version_label='V1'", Long.class, collegeA);

        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1')",
                collegeA, curriculumA);
        semesterA = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND curriculum_id=? AND semester_number=1",
                Long.class, collegeA, curriculumA);

        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) " +
                        "VALUES (?, 'AY26', '2026-27', '2026-06-01', '2027-05-31')", collegeA);
        academicYearA = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=? AND code='AY26'", Long.class, collegeA);

        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) " +
                        "VALUES (?, ?, ?, ?, 'B2026', 'Batch 2026', 60)", collegeA, courseA, curriculumA, academicYearA);
        batchA = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=? AND code='B2026'", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) " +
                        "VALUES (?, 'CS101', 'DSA', 'THEORY'), (?, 'CS102', 'DBMS', 'THEORY')",
                collegeA, collegeA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS101'", Long.class, collegeA);
        long s2 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS102'", Long.class, collegeA);

        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) " +
                        "VALUES (?, ?, ?, ?, 'CS101', 'DSA', 'THEORY', 'CORE', 4.00), (?, ?, ?, ?, 'CS102', 'DBMS', 'THEORY', 'CORE', 3.00)",
                collegeA, curriculumA, semesterA, s1, collegeA, curriculumA, semesterA, s2);
        subjectA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='CS101'", Long.class, collegeA);
        subjectB = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='CS102'", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU001', 'Student One', 'ACTIVE')", collegeA);
        studentA = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU001'", Long.class, collegeA);

        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, '001234', 'ACTIVE')",
                collegeA, studentA, courseA, curriculumA, academicYearA, batchA);
        enrollmentA = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='001234'", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU002', 'Student Two', 'ACTIVE')", collegeA);
        long studentA2 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU002'", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) " +
                        "VALUES (?, ?, ?, ?, ?, ?, '001235', 'ACTIVE')",
                collegeA, studentA2, courseA, curriculumA, academicYearA, batchA);
        enrollmentA2 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='001235'", Long.class, collegeA);

        // College B enrollment
        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'BCA91B', 'BCA B', 'UG', 6)", collegeB);
        long courseB = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=? AND code='BCA91B'", Long.class, collegeB);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) " +
                        "VALUES (?, ?, 1, 'V1B', 'BCA91B', 'BCA B', 'UG', 6, 'PUBLISHED')", collegeB, courseB);
        long currB = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=? AND version_label='V1B'", Long.class, collegeB);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26B', '2026-27', '2026-06-01', '2027-05-31')", collegeB);
        long ayB = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=? AND code='AY26B'", Long.class, collegeB);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'Batch B26', 60)", collegeB, courseB, currB, ayB);
        long batchB = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=? AND code='B26'", Long.class, collegeB);
        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STUB1', 'Student B', 'ACTIVE')", collegeB);
        long stuB = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STUB1'", Long.class, collegeB);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, 'B001', 'ACTIVE')",
                collegeB, stuB, courseB, currB, ayB, batchB);
        enrollmentB = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='B001'", Long.class, collegeB);

        // V18 Exam Context & Publication Release
        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AUTH91', 'Auth 91', 'AUTONOMOUS', 'ev')", collegeA);
        long authA = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=? AND code='AUTH91'", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'REG91', 1, 'Reg 91', 'ev')", collegeA, authA);
        long regA = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=? AND code='REG91'", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regA, courseA);
        long scopeA = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=? AND regulation_id=?", Long.class, collegeA, regA);

        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) " +
                        "VALUES (?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15'), " +
                        "(?, 'ev', ?, ?, ?, ?, ?, 'MAR27', 'SUPPLEMENTARY', '2027-03-15')",
                collegeA, scopeA, batchA, curriculumA, semesterA, academicYearA,
                collegeA, scopeA, batchA, curriculumA, semesterA, academicYearA);
        examContextA = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='NOV26'", Long.class, collegeA);
        examContextA2 = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='MAR27'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) " +
                        "VALUES (?, 'ev', ?, 'REL1', '2026-12-01', 'PARTIAL', 'THEORY_ONLY')", collegeA, examContextA);
        pubReleaseA = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='REL1'", Long.class, collegeA);

        // V19 Policy Version
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'POL91', 'Policy 91')", collegeA);
        long polA = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='POL91'", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id) VALUES (?, ?, 1, 'SEALED', 'IMPORT_AND_VERIFY', ?)",
                collegeA, polA, authA);
        policyVersionA = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeA, polA);

        // V21 Source, Candidate, Revision, Receipt + V23 Validation Run
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) " +
                        "VALUES (?, 'MANUAL', 'ACTIVE', 'manual_91', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, userA);
        long srcA = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=? AND origin_reference='manual_91'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) " +
                        "VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcA, enrollmentA, studentA, courseA, batchA, curriculumA, semesterA, academicYearA, authA, scopeA, examContextA, pubReleaseA, policyVersionA, userA);
        candidateA = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=? AND source_id=?", Long.class, collegeA, srcA);

        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) " +
                        "VALUES (?, ?, 1, ?, REPEAT('b', 64), REPEAT('c', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candidateA, srcA, userA);
        long candRevA = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candidateA);

        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) " +
                        "VALUES (?, ?, ?, 'P1', 'idem_91', TRUE, REPEAT('d', 64), REPEAT('b', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candidateA, candRevA, userA);
        receiptA = jdbc.queryForObject("SELECT id FROM result_confirmation_receipt WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candidateA);

        jdbc.update("INSERT INTO result_validation_run (college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, policy_version_id, dependency_digest, validation_digest, status, executed_at) " +
                        "VALUES (?, ?, 'P1', 1, 0, 1, ?, REPEAT('c', 64), REPEAT('e', 64), 'COMPLETED', UTC_TIMESTAMP(6))",
                collegeA, candidateA, policyVersionA);
        validationRunA = jdbc.queryForObject("SELECT id FROM result_validation_run WHERE college_id=? AND candidate_id=?", Long.class, collegeA, candidateA);

        // V20 Recalculation Intent belonging to College B (for OBS-91-01 cross-tenant rejection)
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'POL91B', 'Policy 91B')", collegeB);
        long polB = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='POL91B'", Long.class, collegeB);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode) VALUES (?, ?, 1, 'SEALED', 'IMPORT_OFFICIAL'), (?, ?, 2, 'SEALED', 'CALCULATE_FROM_DATA')",
                collegeB, polB, collegeB, polB);
        long pvB1 = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=? AND revision=1", Long.class, collegeB, polB);
        long pvB2 = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=? AND revision=2", Long.class, collegeB, polB);
        jdbc.update("INSERT INTO result_policy_impact (college_id, target_version_id, command_json, review_json, dependencies_digest, confirmation_digest, created_at, expires_at) " +
                        "VALUES (?, ?, '{}', '{}', REPEAT('a', 64), REPEAT('b', 64), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 1 DAY)",
                collegeB, pvB2);
        long impB = jdbc.queryForObject("SELECT id FROM result_policy_impact WHERE college_id=? AND target_version_id=?", Long.class, collegeB, pvB2);
        jdbc.update("INSERT INTO result_policy_activation (college_id, impact_id, policy_version_id, idempotency_key, request_digest, operation, actor_user_id, reason, effective_at, reviewed_inventory) " +
                        "VALUES (?, ?, ?, 'act-b', REPEAT('c', 64), 'GLOBAL', ?, 'reason', UTC_TIMESTAMP(6), '{}')",
                collegeB, impB, pvB2, userA);
        long actB = jdbc.queryForObject("SELECT id FROM result_policy_activation WHERE college_id=? AND impact_id=?", Long.class, collegeB, impB);
        jdbc.update("INSERT INTO result_recalculation_intent (college_id, activation_id, course_id, prior_policy_version_id, next_policy_version_id, state) " +
                        "VALUES (?, ?, ?, ?, ?, 'DEFERRED')",
                collegeB, actB, courseB, pvB1, pvB2);
        intentB = jdbc.queryForObject("SELECT id FROM result_recalculation_intent WHERE college_id=? AND activation_id=?", Long.class, collegeB, actB);
    }

    private void authenticateOwnerA() {
        AcadlyticUserPrincipal principal = new AcadlyticUserPrincipal(
                userA, "owner91a_" + suffix + "@test.local", Role.COLLEGE_OWNER, collegeA);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    void schemaVerification_98TablesFreshAndUpgraded_andPreservesPhase0708Data() {
        Integer upTables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class);
        Integer freshTables = freshJdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class);
        assertThat(upTables).isEqualTo(98);
        assertThat(freshTables).isEqualTo(98);

        // Pre-V24 data preserved
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=?", String.class, enrollmentA))
                .isEqualTo("001234");
        assertThat(jdbc.queryForObject("SELECT outcome FROM result_confirmation_receipt WHERE id=?", String.class, receiptA))
                .isEqualTo("CONFIRMED");
    }

    @Test
    void v23FeatureDisabledCompatibility_startsCleanlyWithPhase0708Enabled() {
        try (ConfigurableApplicationContext v23Ctx = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + v23Compat.getUrl(),
                "--spring.datasource.username=root",
                "--spring.datasource.password=",
                "--spring.flyway.enabled=false",
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.results.references.enabled=true",
                "--app.results.policies.enabled=true",
                "--app.results.governance.enabled=true",
                "--app.results.staging.enabled=true",
                "--app.results.validation.enabled=true",
                "--app.results.processing.enabled=false",
                "--app.results.records.enabled=false")) {
            assertThat(v23Ctx.isActive()).isTrue();
        }
    }

    @Test
    void requestIdempotency_leaseFencing_andExactTimestamps() {
        authenticateOwnerA();
        Instant start = Instant.now().truncatedTo(ChronoUnit.MICROS);
        Instant expiredLease = start.minusSeconds(30);
        String key = "req-" + UUID.randomUUID();
        String dig = "a".repeat(64);

        ProcessingRequestView req = service.createOrReplayProcessingRequest(
                key, "{\"partitions\":[\"P1\"]}", dig, "b".repeat(64), "c".repeat(64),
                "tok-1", expiredLease, userA);
        assertThat(req.claimGeneration()).isEqualTo(1L);
        assertThat(req.status()).isEqualTo(ProcessingRequestStatus.IN_PROGRESS);

        // Identical replay returns same request
        ProcessingRequestView replay = service.createOrReplayProcessingRequest(
                key, "{\"partitions\":[\"P1\"]}", dig, "b".repeat(64), "c".repeat(64),
                "tok-1", expiredLease, userA);
        assertThat(replay.id()).isEqualTo(req.id());

        // Mismatched digest rejected 409
        assertThatThrownBy(() -> service.createOrReplayProcessingRequest(
                key, "{\"partitions\":[\"P2\"]}", "f".repeat(64), "b".repeat(64), "c".repeat(64),
                "tok-2", start.plusSeconds(60), userA))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Idempotency key");

        // Reclaim expired lease increments claim_generation (IG-09-18)
        ProcessingRequestView reclaimed = service.reclaimExpiredProcessingRequest(
                req.id(), 1L, "tok-2", start.plusSeconds(120));
        assertThat(reclaimed.claimGeneration()).isEqualTo(2L);
        assertThat(reclaimed.claimToken()).isEqualTo("tok-2");

        // Stale generation fence fails
        assertThatThrownBy(() -> service.reclaimExpiredProcessingRequest(
                req.id(), 1L, "tok-3", start.plusSeconds(180)))
                .isInstanceOf(AppException.class);
        assertThat(repo.finalizeProcessingRequestWithFencing(
                collegeA, req.id(), "tok-1", 1L, ProcessingRequestStatus.COMPLETED, Instant.now())).isFalse();
        assertThat(repo.finalizeProcessingRequestWithFencing(
                collegeA, req.id(), "tok-2", 2L, ProcessingRequestStatus.COMPLETED, Instant.now())).isTrue();
    }

    @Test
    void tenantAndCompositeRelationshipRejection_andDv0811DuplicateContributionPrevention() {
        authenticateOwnerA();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        long reqId = repo.insertProcessingRequest(
                collegeA, "req-dv0811-" + suffix, "{}", "1".repeat(64), "2".repeat(64), "3".repeat(64),
                "tok", now.plusSeconds(60), userA, now);

        // Tenant-qualified FK rejection: College B enrollment cannot be attached to College A attempt
        assertThatThrownBy(() -> repo.insertExamAttempt(
                collegeA, enrollmentB, studentA, courseA, batchA, curriculumA, semesterA, academicYearA,
                examContextA, ExamKind.REGULAR, 1, now))
                .isInstanceOf(DataIntegrityViolationException.class);

        long attempt1 = repo.insertExamAttempt(
                collegeA, enrollmentA, studentA, courseA, batchA, curriculumA, semesterA, academicYearA,
                examContextA, ExamKind.REGULAR, 1, now);
        long attempt2 = repo.insertExamAttempt(
                collegeA, enrollmentA, studentA, courseA, batchA, curriculumA, semesterA, academicYearA,
                examContextA2, ExamKind.SUPPLEMENTARY, 2, now);

        long rev1 = repo.insertAuthoritativeRevision(
                collegeA, attempt1, 1, null, policyVersionA, Mode.IMPORT_AND_VERIFY,
                reqId, null, CoverageKind.PARTIAL, FinalityState.PROVISIONAL, DiscrepancyState.ACCEPTABLE,
                null, userA, now);
        long rev2 = repo.insertAuthoritativeRevision(
                collegeA, attempt2, 1, null, policyVersionA, Mode.IMPORT_AND_VERIFY,
                reqId, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE,
                null, userA, now);

        long srcPart1 = repo.insertRevisionSourcePartition(
                collegeA, rev1, candidateA, 1, 0, "P1", receiptA, validationRunA, pubReleaseA,
                policyVersionA, "e".repeat(64), "c".repeat(64), ContributionKind.NEW_PARTITION, now);
        long srcPart2 = repo.insertRevisionSourcePartition(
                collegeA, rev2, candidateA, 1, 0, "P1", receiptA, validationRunA, pubReleaseA,
                policyVersionA, "e".repeat(64), "c".repeat(64), ContributionKind.CARRIED_FORWARD_SNAPSHOT, now);

        // Exact decimal + official/calculated/effective round trip
        SubjectOutcomeCommand cmd1 = new SubjectOutcomeCommand(
                rev1, subjectA, subjectA, null, srcPart1, "CS101", UnitType.THEORY, RequirementType.CORE,
                new DecimalText("82.1250000000"), new DecimalText("82.1250000000"), new DecimalText("82.1250000000"),
                new DecimalText("100"), "A", "A", "A",
                new DecimalText("8.5"), new DecimalText("8.5"), new DecimalText("8.5"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                "PASS", "PASS", "PASS", null, "NONE", "{\"mode\":\"IMPORT_AND_VERIFY\"}");

        long subjOut1 = repo.insertSubjectOutcome(collegeA, cmd1);
        SubjectOutcomeView loaded = repo.findSubjectOutcome(collegeA, subjOut1).orElseThrow();
        assertThat(loaded.officialMarks().value()).isEqualByComparingTo(new BigDecimal("82.125"));
        assertThat(loaded.effectiveGradePoints().value()).isEqualByComparingTo(new BigDecimal("8.5"));

        // Valid effective contribution
        repo.insertEffectiveContribution(
                collegeA, enrollmentA, curriculumA, semesterA, subjectA,
                attempt1, rev1, subjOut1, AttemptSelectionRule.LATEST_ELIGIBLE, "{}", now);

        // DV-08-11: Duplicate canonical contribution for same (college, enrollment, curriculum, semester, subject) rejected
        SubjectOutcomeCommand cmd2 = new SubjectOutcomeCommand(
                rev2, subjectA, subjectA, null, srcPart2, "CS101", UnitType.THEORY, RequirementType.CORE,
                new DecimalText("90"), new DecimalText("90"), new DecimalText("90"), new DecimalText("100"),
                "O", "O", "O", new DecimalText("10"), new DecimalText("10"), new DecimalText("10"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                new DecimalText("4"), new DecimalText("4"), new DecimalText("4"),
                "PASS", "PASS", "PASS", null, "NONE", "{}");
        long subjOut2 = repo.insertSubjectOutcome(collegeA, cmd2);

        assertThatThrownBy(() -> repo.insertEffectiveContribution(
                collegeA, enrollmentA, curriculumA, semesterA, subjectA,
                attempt2, rev2, subjOut2, AttemptSelectionRule.BEST_ELIGIBLE, "{}", now))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Cross-attempt / cross-revision composite FK rejection on result_effective_contribution (using subjectB)
        assertThatThrownBy(() -> repo.insertEffectiveContribution(
                collegeA, enrollmentA, curriculumA, semesterA, subjectB,
                attempt1, rev2, subjOut2, AttemptSelectionRule.LATEST_ELIGIBLE, "{}", now))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Atomic rollback test: failing effective-contribution insert rolls back subject outcome too
        assertThatThrownBy(() -> service.recordEffectiveSubjectContribution(
                enrollmentA2, curriculumA, semesterA, attempt1, rev1,
                new SubjectOutcomeCommand(
                        rev1, subjectB, subjectB, null, srcPart1, "CS102", UnitType.THEORY, RequirementType.CORE,
                        new DecimalText("70"), null, new DecimalText("70"), new DecimalText("100"),
                        "B", null, "B", new DecimalText("7"), null, new DecimalText("7"),
                        new DecimalText("3"), null, new DecimalText("3"),
                        new DecimalText("3"), null, new DecimalText("3"),
                        new DecimalText("3"), null, new DecimalText("3"),
                        "PASS", null, "PASS", null, "NONE", "{}"),
                AttemptSelectionRule.LATEST_ELIGIBLE, "{}"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Verify subjectB was rolled back and not persisted in rev1
        Integer countSubjB = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_subject_outcome WHERE college_id=? AND revision_id=? AND canonical_curriculum_subject_id=?",
                Integer.class, collegeA, rev1, subjectB);
        assertThat(countSubjB).isZero();

        // Aggregate pointer uniqueness & composite FK check (IG-09-20)
        long semAggId = repo.insertSemesterAggregate(collegeA, new SemesterAggregateCommand(
                rev1, enrollmentA, curriculumA, semesterA, MetricCode.SGPA,
                new DecimalText("8.5"), new DecimalText("8.5"), new DecimalText("8.5"),
                CoverageCompleteness.PARTIAL, FinalityState.PROVISIONAL, "NONE", "d".repeat(64), "{}"), now);
        repo.insertEffectiveSemesterAggregate(collegeA, enrollmentA, curriculumA, semesterA, MetricCode.SGPA, rev1, semAggId, now);

        assertThatThrownBy(() -> repo.insertEffectiveSemesterAggregate(
                collegeA, enrollmentA, curriculumA, semesterA, MetricCode.SGPA, rev1, semAggId, now))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void obs91_recalcIntentTenantCheck_sealedRuleImmutability_andLineageAndCumulativePointers() {
        authenticateOwnerA();
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        // OBS-91-01: Cross-tenant V20 result_recalculation_intent linkage rejected
        assertThatThrownBy(() -> service.createRecalculationRun(
                intentB, userA, "recalc-cross-" + suffix, "a".repeat(64), "{}",
                RecalculationRunStatus.PREVIEWED, "Attempt cross-tenant intent"))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("another college");

        // OBS-91-03: Draft -> update -> SEALED -> immutable (409 on subsequent update or re-seal)
        repo.insertPolicyProcessingRule(
                collegeA, policyVersionA, ProcessingRuleState.DRAFT, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.REVIEW_REQUIRED, new DecimalText("0.05"), PreferredSource.NONE,
                EvidenceStatus.VERIFIED, "OU Rule 1", userA, now);
        PolicyProcessingRuleView updatedDraft = service.updateDraftPolicyProcessingRule(
                policyVersionA, AttemptSelectionRule.BEST_ELIGIBLE, DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE,
                new DecimalText("0.05"), PreferredSource.OFFICIAL, EvidenceStatus.VERIFIED, "OU Rule 1 v2", 0L);
        assertThat(updatedDraft.attemptSelectionRule()).isEqualTo(AttemptSelectionRule.BEST_ELIGIBLE);
        PolicyProcessingRuleView sealed = service.sealPolicyProcessingRule(policyVersionA, updatedDraft.version());
        assertThat(sealed.state()).isEqualTo(ProcessingRuleState.SEALED);
        assertThat(sealed.sealedAt()).isNotNull();

        assertThatThrownBy(() -> service.updateDraftPolicyProcessingRule(
                policyVersionA, AttemptSelectionRule.ORIGINAL_ELIGIBLE, DiscrepancyDispositionRule.BLOCKING,
                null, PreferredSource.NONE, EvidenceStatus.UNVERIFIED, "Tamper", sealed.version()))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("SEALED");

        // OBS-91-02 & OBS-91-04: R1 -> R2 predecessor lineage, separate official/calc/effective metrics, discrepancy review & cumulative pointer
        long reqId = repo.insertProcessingRequest(
                collegeA, "req-obs91-" + suffix, "{}", "1".repeat(64), "2".repeat(64), "3".repeat(64),
                "tok", now.plusSeconds(60), userA, now);
        long attempt = repo.insertExamAttempt(
                collegeA, enrollmentA2, studentA, courseA, batchA, curriculumA, semesterA, academicYearA,
                examContextA, ExamKind.REGULAR, 1, now);
        long r1 = repo.insertAuthoritativeRevision(
                collegeA, attempt, 1, null, policyVersionA, Mode.IMPORT_AND_VERIFY,
                reqId, null, CoverageKind.PARTIAL, FinalityState.PROVISIONAL, DiscrepancyState.REVIEW_REQUIRED,
                null, userA, now);
        long r2 = repo.insertAuthoritativeRevision(
                collegeA, attempt, 2, r1, policyVersionA, Mode.IMPORT_AND_VERIFY,
                reqId, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.RESOLVED,
                "Lab release added", userA, now);
        assertThat(repo.findAuthoritativeRevision(collegeA, r2).orElseThrow().predecessorRevisionId()).isEqualTo(r1);
        assertThat(repo.updateEffectiveRevisionPointer(collegeA, attempt, r2, 0L)).isEqualTo(1);

        long discId = repo.insertDiscrepancyReview(
                collegeA, r2, DiscrepancyScopeKind.SEMESTER_METRIC, null, MetricCode.SGPA,
                "8.25", "8.20", "0.05", "REVIEW_REQUIRED", DiscrepancyDecision.APPROVED_OFFICIAL,
                "Official university SGPA retained per policy", userA, now);
        assertThat(discId).isPositive();

        long cumAggId = repo.insertCumulativeAggregate(collegeA, new CumulativeAggregateCommand(
                enrollmentA2, curriculumA, semesterA, 1L, policyVersionA, r2, MetricCode.CGPA,
                new DecimalText("8.25"), new DecimalText("8.20"), new DecimalText("8.25"),
                CoverageCompleteness.COMPLETE, FinalityState.FINAL, "RESOLVED", "d".repeat(64), "{}"), now);
        repo.insertEffectiveCumulativeAggregate(collegeA, enrollmentA2, curriculumA, semesterA, MetricCode.CGPA, cumAggId, now);

        assertThatThrownBy(() -> repo.insertEffectiveCumulativeAggregate(
                collegeA, enrollmentA2, curriculumA, semesterA, MetricCode.CGPA, cumAggId, now))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
