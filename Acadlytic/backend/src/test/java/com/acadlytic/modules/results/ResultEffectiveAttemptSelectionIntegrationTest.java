package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultEffectiveAttemptSelectionService;
import com.acadlytic.modules.results.service.ResultEffectiveAttemptSelectionService.SelectionOutcome;
import com.acadlytic.security.AcadlyticUserPrincipal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Path;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultEffectiveAttemptSelectionIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingFoundationRepository repo;
    private ResultEffectiveAttemptSelectionService selectionService;

    private long collegeA, collegeB, userA, userB;
    private long courseA, batchA, currA, semA, ayA, canonSubjA, equivSubjA, equivIdA;
    private long stuA1, enrA1, stuA2, enrA2;
    private long examRegA, examSuppA, examImpA, relA, pvA, candA, recA, valRunA, reqA;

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

        String schema = "acadlytic_94_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        DriverManagerDataSource ds = new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
        jdbc = new JdbcTemplate(ds);

        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("24").load().migrate();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class)).isEqualTo(98);

        seedFixtures();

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
        selectionService = runtime.getBean(ResultEffectiveAttemptSelectionService.class);
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    private void seedFixtures() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'Col 94A', 'ACTIVE', 'APPROVED'), (?, 'Col 94B', 'ACTIVE', 'APPROVED')",
                "C94A_" + suffix, "C94B_" + suffix);
        collegeA = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C94A_" + suffix);
        collegeB = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "C94B_" + suffix);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES (?, ?, 'h', 'O', 'A', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), (?, ?, 'h', 'O', 'B', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeA, "o94a_" + suffix + "@t.local", collegeB, "o94b_" + suffix + "@t.local");
        userA = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeA);
        userB = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeB);

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'CS94', 'CS', 'UG', 6)", collegeA);
        courseA = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'V1', 'CS94', 'CS', 'UG', 6, 'PUBLISHED')", collegeA, courseA);
        currA = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Sem 1')", collegeA, currA);
        semA = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, 'AY26', '2026', '2026-06-01', '2027-05-31')", collegeA);
        ayA = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', 'B26', 60)", collegeA, courseA, currA, ayA);
        batchA = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'S94_OLD', 'Algo Old', 'THEORY'), (?, 'S94_NEW', 'Algo New', 'THEORY')", collegeA, collegeA);
        long sOld = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='S94_OLD'", Long.class, collegeA);
        long sNew = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='S94_NEW'", Long.class, collegeA);
        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'S94_OLD', 'Algo Old', 'THEORY', 'CORE', 4.00), (?, ?, ?, ?, 'S94_NEW', 'Algo New', 'THEORY', 'CORE', 4.00)",
                collegeA, currA, semA, sOld, collegeA, currA, semA, sNew);
        canonSubjA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='S94_OLD'", Long.class, collegeA);
        equivSubjA = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='S94_NEW'", Long.class, collegeA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'ST94A', 'Stu A1', 'ACTIVE'), (?, 'ST94B', 'Stu A2', 'ACTIVE')", collegeA, collegeA);
        stuA1 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST94A'", Long.class, collegeA);
        stuA2 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='ST94B'", Long.class, collegeA);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '009401', 'ACTIVE'), (?, ?, ?, ?, ?, ?, '009402', 'ACTIVE')",
                collegeA, stuA1, courseA, currA, ayA, batchA, collegeA, stuA2, courseA, currA, ayA, batchA);
        enrA1 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009401'", Long.class, collegeA);
        enrA2 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='009402'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'AU94', 'Auth 94', 'AUTONOMOUS', 'ev')", collegeA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'RG94', 1, 'Reg 94', 'ev')", collegeA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeA, regId, courseA);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_subject_equivalence (college_id, evidence, authority_scope_id, source_assignment_id, target_assignment_id, valid_from) VALUES (?, 'equiv', ?, ?, ?, '2026-01-01')",
                collegeA, scopeId, equivSubjA, canonSubjA);
        equivIdA = jdbc.queryForObject("SELECT id FROM result_subject_equivalence WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES " +
                        "(?, 'ev', ?, ?, ?, ?, ?, 'NOV26', 'REGULAR', '2026-11-15'), " +
                        "(?, 'ev', ?, ?, ?, ?, ?, 'MAR27', 'SUPPLEMENTARY', '2027-03-15'), " +
                        "(?, 'ev', ?, ?, ?, ?, ?, 'MAY27', 'IMPROVEMENT', '2027-05-15')",
                collegeA, scopeId, batchA, currA, semA, ayA,
                collegeA, scopeId, batchA, currA, semA, ayA,
                collegeA, scopeId, batchA, currA, semA, ayA);
        examRegA = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='NOV26'", Long.class, collegeA);
        examSuppA = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='MAR27'", Long.class, collegeA);
        examImpA = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='MAY27'", Long.class, collegeA);

        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'R1', '2026-12-01', 'FULL', 'ALL')",
                collegeA, examRegA);
        relA = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'P94', 'Policy 94')", collegeA);
        long polId = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id) VALUES (?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?)",
                collegeA, polId, authId, regId);
        pvA = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', 'm94', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeA, userA);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeA, srcId, enrA1, stuA1, courseA, batchA, currA, semA, ayA, authId, scopeId, examRegA, relA, pvA, userA);
        candA = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeA, candA, srcId, userA);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', 'idem94', TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeA, candA, candRevId, userA);
        recA = jdbc.queryForObject("SELECT id FROM result_confirmation_receipt WHERE college_id=?", Long.class, collegeA);
        jdbc.update("INSERT INTO result_validation_run (college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, policy_version_id, dependency_digest, validation_digest, status, executed_at) VALUES (?, ?, 'P1', 1, 0, 1, ?, REPEAT('b', 64), REPEAT('d', 64), 'COMPLETED', UTC_TIMESTAMP(6))",
                collegeA, candA, pvA);
        valRunA = jdbc.queryForObject("SELECT id FROM result_validation_run WHERE college_id=?", Long.class, collegeA);

        jdbc.update("INSERT INTO result_processing_request (college_id, idempotency_key, request_scope_json, request_payload_digest, preview_digest, dependency_digest, status, claim_token, claim_generation, lease_expires_at, requested_by_user_id, started_at) VALUES (?, 'req94', '{}', REPEAT('1', 64), REPEAT('2', 64), REPEAT('3', 64), 'IN_PROGRESS', 'tok', 1, UTC_TIMESTAMP(6) + INTERVAL 5 MINUTE, ?, UTC_TIMESTAMP(6))",
                collegeA, userA);
        reqA = jdbc.queryForObject("SELECT id FROM result_processing_request WHERE college_id=?", Long.class, collegeA);
    }

    private void auth(long userId, long collegeId, String email) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, Role.COLLEGE_OWNER, collegeId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void multiAttempt_equivalence_dv0811Uniqueness_replay_enrollmentIsolation_andCrossTenantRejection() {
        auth(userA, collegeA, "o94a_" + suffix + "@t.local");
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

        repo.insertPolicyProcessingRule(
                collegeA, pvA, ProcessingRuleState.SEALED, AttemptSelectionRule.BEST_ELIGIBLE,
                DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.CALCULATED,
                EvidenceStatus.VERIFIED, "Best eligible", userA, now);
        PolicyProcessingRuleView ruleBest = repo.findPolicyProcessingRule(collegeA, pvA).orElseThrow();

        // 1. Regular FAIL (32) for Enrollment 1
        long attReg = repo.insertExamAttempt(collegeA, enrA1, stuA1, courseA, batchA, currA, semA, ayA, examRegA, ExamKind.REGULAR, 1, now);
        long revReg = repo.insertAuthoritativeRevision(collegeA, attReg, 1, null, pvA, Mode.CALCULATE_FROM_DATA, reqA, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE, null, userA, now);
        long srcReg = repo.insertRevisionSourcePartition(collegeA, revReg, candA, 1, 0, "P1", recA, valRunA, relA, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);
        repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                revReg, canonSubjA, canonSubjA, null, srcReg, "S94_OLD", UnitType.THEORY, RequirementType.CORE,
                null, new DecimalText("32"), new DecimalText("32"), new DecimalText("100"),
                null, "F", "F", null, new DecimalText("0"), new DecimalText("0"),
                null, new DecimalText("4"), new DecimalText("4"), null, new DecimalText("0"), new DecimalText("0"),
                null, new DecimalText("4"), new DecimalText("4"), null, "FAIL", "FAIL", null, "NONE", "{}"));

        SelectionOutcome out1 = selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, ruleBest);
        assertThat(out1.selectionStatus()).isEqualTo("CREATED");
        assertThat(out1.contribution().activeAttemptId()).isEqualTo(attReg);

        // Idempotent replay produces UNCHANGED_REPLAY and zero duplicate rows
        SelectionOutcome replay = selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, ruleBest);
        assertThat(replay.selectionStatus()).isEqualTo("UNCHANGED_REPLAY");

        // 2. Supplementary PASS (66) via directional equivalence (delivered equivSubjA -> canonical canonSubjA)
        long attSupp = repo.insertExamAttempt(collegeA, enrA1, stuA1, courseA, batchA, currA, semA, ayA, examSuppA, ExamKind.SUPPLEMENTARY, 2, now);
        long revSupp = repo.insertAuthoritativeRevision(collegeA, attSupp, 1, null, pvA, Mode.CALCULATE_FROM_DATA, reqA, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE, null, userA, now);
        long srcSupp = repo.insertRevisionSourcePartition(collegeA, revSupp, candA, 1, 0, "P1", recA, valRunA, relA, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);
        repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                revSupp, canonSubjA, equivSubjA, equivIdA, srcSupp, "S94_NEW", UnitType.THEORY, RequirementType.CORE,
                null, new DecimalText("66"), new DecimalText("66"), new DecimalText("100"),
                null, "B", "B", null, new DecimalText("7"), new DecimalText("7"),
                null, new DecimalText("4"), new DecimalText("4"), null, new DecimalText("4"), new DecimalText("4"),
                null, new DecimalText("4"), new DecimalText("4"), null, "PASS", "PASS", null, "NONE", "{}"));

        SelectionOutcome out2 = selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, ruleBest);
        assertThat(out2.selectionStatus()).isEqualTo("UPDATED");
        assertThat(out2.contribution().activeAttemptId()).isEqualTo(attSupp);

        // 3. Improvement attempt with REVIEW_REQUIRED discrepancy (95 marks) -> excluded by DV-09-06; Supp (66) stays active!
        long attImp = repo.insertExamAttempt(collegeA, enrA1, stuA1, courseA, batchA, currA, semA, ayA, examImpA, ExamKind.IMPROVEMENT, 3, now);
        long revImp = repo.insertAuthoritativeRevision(collegeA, attImp, 1, null, pvA, Mode.IMPORT_AND_VERIFY, reqA, null, CoverageKind.FULL, FinalityState.PROVISIONAL, DiscrepancyState.REVIEW_REQUIRED, null, userA, now);
        long srcImp = repo.insertRevisionSourcePartition(collegeA, revImp, candA, 1, 0, "P1", recA, valRunA, relA, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);
        repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                revImp, canonSubjA, canonSubjA, null, srcImp, "S94_OLD", UnitType.THEORY, RequirementType.CORE,
                new DecimalText("95"), new DecimalText("90"), null, new DecimalText("100"),
                "O", "O", null, new DecimalText("10"), new DecimalText("10"), null,
                new DecimalText("4"), new DecimalText("4"), null, new DecimalText("4"), new DecimalText("4"), null,
                new DecimalText("4"), new DecimalText("4"), null, "PASS", "PASS", null, null, "REVIEW_REQUIRED", "{}"));

        SelectionOutcome out3 = selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, ruleBest);
        assertThat(out3.selectionStatus()).isEqualTo("UNCHANGED_REPLAY");
        assertThat(out3.contribution().activeAttemptId()).isEqualTo(attSupp);

        // DV-08-11: Strictly 1 effective contribution row for Enrollment 1 + canonSubjA; all 3 attempts preserved!
        Integer contribCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_effective_contribution WHERE college_id=? AND enrollment_id=? AND canonical_curriculum_subject_id=?",
                Integer.class, collegeA, enrA1, canonSubjA);
        Integer attemptCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_exam_attempt WHERE college_id=? AND enrollment_id=?",
                Integer.class, collegeA, enrA1);
        assertThat(contribCount).isEqualTo(1);
        assertThat(attemptCount).isEqualTo(3);

        // 4. Independent enrollment isolation: Enrollment 2 gets its own contribution without merging with Enrollment 1
        long attEnr2 = repo.insertExamAttempt(collegeA, enrA2, stuA2, courseA, batchA, currA, semA, ayA, examRegA, ExamKind.REGULAR, 1, now);
        long revEnr2 = repo.insertAuthoritativeRevision(collegeA, attEnr2, 1, null, pvA, Mode.CALCULATE_FROM_DATA, reqA, null, CoverageKind.FULL, FinalityState.FINAL, DiscrepancyState.NONE, null, userA, now);
        long srcEnr2 = repo.insertRevisionSourcePartition(collegeA, revEnr2, candA, 1, 0, "P1", recA, valRunA, relA, pvA, "d".repeat(64), "b".repeat(64), ContributionKind.NEW_PARTITION, now);
        repo.insertSubjectOutcome(collegeA, new SubjectOutcomeCommand(
                revEnr2, canonSubjA, canonSubjA, null, srcEnr2, "S94_OLD", UnitType.THEORY, RequirementType.CORE,
                null, new DecimalText("80"), new DecimalText("80"), new DecimalText("100"),
                null, "O", "O", null, new DecimalText("10"), new DecimalText("10"),
                null, new DecimalText("4"), new DecimalText("4"), null, new DecimalText("4"), new DecimalText("4"),
                null, new DecimalText("4"), new DecimalText("4"), null, "PASS", "PASS", null, "NONE", "{}"));
        SelectionOutcome outEnr2 = selectionService.selectAndPersistEffectiveContribution(enrA2, currA, semA, canonSubjA, ruleBest);
        assertThat(outEnr2.selectionStatus()).isEqualTo("CREATED");
        assertThat(outEnr2.contribution().enrollmentId()).isEqualTo(enrA2);

        // 5. OBS-94-03: Unrelated policyVersionId on rule must fail closed (POLICY_VERSION_MISMATCH)
        PolicyProcessingRuleView wrongPvRule = new PolicyProcessingRuleView(
                ruleBest.id(), collegeA, pvA + 999L, ProcessingRuleState.SEALED, AttemptSelectionRule.BEST_ELIGIBLE,
                DiscrepancyDispositionRule.REVIEW_REQUIRED, null, PreferredSource.CALCULATED,
                EvidenceStatus.VERIFIED, "Wrong PV", userA, now, now, 0L);
        assertThatThrownBy(() -> selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, wrongPvRule))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("policyVersionId");

        // 6. OBS-94-05: Optimistic locking on result_effective_contribution (stale version returns 0)
        int staleUpdate = repo.updateEffectiveContribution(
                collegeA, out2.contribution().id(), attSupp, revSupp, out2.contribution().activeSubjectOutcomeId(),
                AttemptSelectionRule.LATEST_ELIGIBLE, "{}", out2.contribution().version() + 99L, now);
        assertThat(staleUpdate).isZero();

        // 7. Cross-tenant isolation: College B cannot see or select College A attempts
        auth(userB, collegeB, "o94b_" + suffix + "@t.local");
        assertThatThrownBy(() -> selectionService.selectAndPersistEffectiveContribution(enrA1, currA, semA, canonSubjA, ruleBest))
                .isInstanceOf(AppException.class);
    }
}
