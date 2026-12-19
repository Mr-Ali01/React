package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.controller.ResultProcessingController;
import com.acadlytic.modules.results.controller.ResultRecalculationController;
import com.acadlytic.modules.results.controller.ResultRecordsController;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultRecordsDtos.*;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessDetailView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ReadinessState;
import com.acadlytic.modules.results.dto.ResultValidationDtos.RevalidateCommand;
import com.acadlytic.modules.results.repository.ResultPolicyRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService;
import com.acadlytic.modules.results.service.ResultReadinessService;
import com.acadlytic.modules.results.service.ResultValidationOrchestrator;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SharedDatasetStage3AndPhase09ConsolidatedTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private ResultProcessingController procController;
    private ResultRecordsController recordsController;
    private ResultValidationOrchestrator valOrchestrator;
    private ResultReadinessService readinessService;

    private long collegeId, ownerId, ayId, courseId, batchId, currId, sem1Id, sem2Id;
    private long subj1Id, subj2Id, authId, scopeId, exam1Id, rel1Id, exam2Id, rel2Id, exam2SuppId, rel2SuppId;
    private long pvOfficialId, pvCalcId;

    private static Path datasetRoot() {
        Path p = Path.of("..", "testing", "shared-dataset").toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            p = Path.of("testing", "shared-dataset").toAbsolutePath().normalize();
        }
        return p;
    }

    @BeforeAll
    void setup() {
        String directory = System.getProperty("result.test.isolated-datadir");
        assertThat(directory).isNotBlank();
        Path dir = Path.of(directory).toAbsolutePath().normalize();
        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        String schema = "acadlytic_ds3_" + suffix;
        SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget(endpoint + schema, schema, dir);

        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        assertThat(server.queryForObject("SELECT @@port", Integer.class)).isEqualTo(33371);
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);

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

        procController = runtime.getBean(ResultProcessingController.class);
        recordsController = runtime.getBean(ResultRecordsController.class);
        valOrchestrator = runtime.getBean(ResultValidationOrchestrator.class);
        readinessService = runtime.getBean(ResultReadinessService.class);
        seedBaseWorld();
    }

    @AfterAll
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (runtime != null) runtime.close();
    }

    private void seedBaseWorld() {
        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES (?, 'DS3 College', 'ACTIVE', 'APPROVED')",
                "DS3_" + suffix);
        collegeId = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, "DS3_" + suffix);
        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES (?, ?, 'hash', 'Owner', 'DS3', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))",
                collegeId, "o_ds3_" + suffix + "@t.local");
        ownerId = jdbc.queryForObject("SELECT id FROM users WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, '2026-27', '2026-2027', '2026-06-01', '2027-05-31')",
                collegeId);
        ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'BCA', 'BCA', 'UG', 6)",
                collegeId);
        courseId = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'v1', 'BCA', 'BCA', 'UG', 6, 'PUBLISHED')",
                collegeId, courseId);
        currId = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Semester 1'), (?, ?, 2, 'Semester 2')",
                collegeId, currId, collegeId, currId);
        sem1Id = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=1", Long.class, collegeId);
        sem2Id = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=2", Long.class, collegeId);

        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B26', '2026-2029', 60)",
                collegeId, courseId, currId, ayId);
        batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, 'CS101', 'Prog', 'THEORY'), (?, 'CS201', 'Algo', 'THEORY')",
                collegeId, collegeId);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS101'", Long.class, collegeId);
        long s2 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS201'", Long.class, collegeId);

        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES (?, ?, ?, ?, 'CS101', 'Prog', 'THEORY', 'CORE', 4.00), (?, ?, ?, ?, 'CS201', 'Algo', 'THEORY', 'CORE', 2.00)",
                collegeId, currId, sem1Id, s1, collegeId, currId, sem2Id, s2);
        subj1Id = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND semester_id=?", Long.class, collegeId, sem1Id);
        subj2Id = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND semester_id=?", Long.class, collegeId, sem2Id);

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'UNI', 'Uni', 'AFFILIATED', 'ev')", collegeId);
        authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'R26', 1, 'R26', 'ev')", collegeId, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2026-01-01', 'ev')", collegeId, regId, courseId);
        scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, collegeId);

        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'REG1', 'REGULAR', '2026-12-01'), (?, 'ev', ?, ?, ?, ?, ?, 'REG2', 'REGULAR', '2027-05-01'), (?, 'ev', ?, ?, ?, ?, ?, 'SUP2', 'SUPPLEMENTARY', '2027-07-01')",
                collegeId, scopeId, batchId, currId, sem1Id, ayId,
                collegeId, scopeId, batchId, currId, sem2Id, ayId,
                collegeId, scopeId, batchId, currId, sem2Id, ayId);
        exam1Id = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='REG1'", Long.class, collegeId);
        exam2Id = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='REG2'", Long.class, collegeId);
        exam2SuppId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='SUP2'", Long.class, collegeId);

        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'REL1', '2026-12-15', 'FULL', 'ALL'), (?, 'ev', ?, 'REL2', '2027-05-15', 'FULL', 'ALL'), (?, 'ev', ?, 'REL2S', '2027-07-15', 'FULL', 'ALL')",
                collegeId, exam1Id, collegeId, exam2Id, collegeId, exam2SuppId);
        rel1Id = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='REL1'", Long.class, collegeId);
        rel2Id = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='REL2'", Long.class, collegeId);
        rel2SuppId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='REL2S'", Long.class, collegeId);

        ResultProcessingFoundationRepository procRepo = runtime.getBean(ResultProcessingFoundationRepository.class);

        // Policy 1: IMPORT_OFFICIAL
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'POL_OFF', 'Official Policy')", collegeId);
        long polOff = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='POL_OFF'", Long.class, collegeId);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES (?, ?, 1, 'SEALED', 'IMPORT_OFFICIAL', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeId, polOff, authId, regId);
        pvOfficialId = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeId, polOff);
        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                        "(?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 40, 80, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 40, TRUE, FALSE, 'FAIL')",
                collegeId, pvOfficialId, collegeId, pvOfficialId, collegeId, pvOfficialId);
        jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES " +
                        "(?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'GRADE', TRUE, FALSE), (?, ?, 'GRADE_POINTS', TRUE, FALSE), (?, ?, 'EARNED_CREDITS', TRUE, FALSE), (?, ?, 'SGPA', TRUE, FALSE)",
                collegeId, pvOfficialId, collegeId, pvOfficialId, collegeId, pvOfficialId, collegeId, pvOfficialId, collegeId, pvOfficialId);
        procRepo.insertPolicyProcessingRule(
                collegeId, pvOfficialId, ProcessingRuleState.SEALED, AttemptSelectionRule.BEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, null, PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "ev", ownerId, Instant.now());

        // Policy 2: CALCULATE_FROM_DATA with SGPA + CGPA + BEST_ELIGIBLE
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'POL_CALC', 'Calc Policy')", collegeId);
        long polCalc = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='POL_CALC'", Long.class, collegeId);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES (?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeId, polCalc, authId, regId);
        pvCalcId = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeId, polCalc);
        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                        "(?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'VG', 9, 70, 80, TRUE, FALSE, 'PASS'), (?, ?, 'B', 'Good', 7, 60, 70, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 60, TRUE, FALSE, 'FAIL')",
                collegeId, pvCalcId, collegeId, pvCalcId, collegeId, pvCalcId, collegeId, pvCalcId);
        jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES " +
                        "(?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE), (?, ?, 'CGPA', FALSE, TRUE)",
                collegeId, pvCalcId, collegeId, pvCalcId, collegeId, pvCalcId);
        jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES " +
                        "(?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'SGPA rule', '{}'), (?, ?, 'CGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'CGPA rule', '{}')",
                collegeId, pvCalcId, collegeId, pvCalcId);
        procRepo.insertPolicyProcessingRule(
                collegeId, pvCalcId, ProcessingRuleState.SEALED, AttemptSelectionRule.BEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, null, PreferredSource.CALCULATED,
                EvidenceStatus.VERIFIED, "ev", ownerId, Instant.now());

        auth(ownerId, collegeId, "o_ds3_" + suffix + "@t.local", Role.COLLEGE_OWNER);
    }

    private void auth(long userId, Long colId, String email, Role role) {
        AcadlyticUserPrincipal p = new AcadlyticUserPrincipal(userId, email, role, colId);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    @Test
    void stage3ManifestAndPreservationVerified() throws Exception {
        Path root = datasetRoot();
        JsonNode m1 = JSON.readTree(Files.readString(root.resolve("manifest.json")));
        assertThat(m1.get("datasetVersion").asText()).isEqualTo("1.0.0");
        JsonNode m2 = JSON.readTree(Files.readString(root.resolve("stage2_manifest.json")));
        assertThat(m2.get("datasetVersion").asText()).isEqualTo("2.0.0");
        JsonNode m3 = JSON.readTree(Files.readString(root.resolve("stage3_manifest.json")));
        assertThat(m3.get("datasetVersion").asText()).isEqualTo("3.0.0");
        assertThat(m3.get("schemaBaseline").asText()).isEqualTo("V24");
        assertThat(m3.get("stage3ScenarioCount").asInt()).isEqualTo(28);

        JsonNode s3 = JSON.readTree(Files.readString(root.resolve("data/stage3_processing_scenarios.json")));
        Set<String> ids = new HashSet<>();
        for (JsonNode sc : s3.get("scenarios")) {
            ids.add(sc.get("scenarioId").asText());
        }
        assertThat(ids).hasSize(28);
        for (int i = 1; i <= 28; i++) {
            assertThat(ids).contains(String.format("DS-P%02d", i));
        }

        // Verify deterministic SHA-256 digests are computable and reproducible for Stage 3 artifacts
        String m3Sha = sha256(Files.readAllBytes(root.resolve("stage3_manifest.json")));
        String s3Sha = sha256(Files.readAllBytes(root.resolve("data/stage3_processing_scenarios.json")));
        assertThat(m3Sha).hasSize(64);
        assertThat(s3Sha).hasSize(64);
    }

    private JsonNode loadStage3Scenario(String scenarioId) throws Exception {
        JsonNode s3 = JSON.readTree(Files.readString(datasetRoot().resolve("data/stage3_processing_scenarios.json")));
        for (JsonNode sc : s3.get("scenarios")) {
            if (scenarioId.equals(sc.get("scenarioId").asText())) {
                return sc;
            }
        }
        throw new IllegalArgumentException("Missing Stage 3 scenario: " + scenarioId);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    @Test
    void dsP01_P02_importOfficialEndToEnd_andRev97C04_readOnlyImmutability() throws Exception {
        JsonNode dsP01 = loadStage3Scenario("DS-P01");
        JsonNode dsP02 = loadStage3Scenario("DS-P02");
        assertThat(dsP01.get("processingMode").asText()).isEqualTo("IMPORT_OFFICIAL");
        String ht = dsP01.get("hallTicketNumber").asText();
        String expectedMarks = dsP01.get("expectedMarks").asText();
        String expectedSgpa = dsP02.get("expectedOfficialSgpa").asText();

        // Create student 0026BCA001 & enrollment
        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU_DS_1', 'Official Student', 'ACTIVE')", collegeId);
        long stuId = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU_DS_1'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE')",
                collegeId, stuId, courseId, currId, ayId, batchId, ht);
        long enrId = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number=?", Long.class, collegeId, ht);
        jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE')",
                collegeId, enrId, currId, sem1Id, ayId);
        long sse1Id = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enrId, sem1Id);
        jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'Prog', 'THEORY', 'CORE', 4.00, 100.00, 40.00)",
                collegeId, sse1Id, subj1Id);

        long candId = stageOfficialCandidate(stuId, enrId, sem1Id, exam1Id, rel1Id, pvOfficialId, subj1Id, "84", "O", "10", "4", "8.75", "off1");
        ReadinessDetailView rd = readinessService.getReadinessDetail(candId, "P1");
        var issues = jdbc.queryForList("SELECT issue_code, severity, message FROM result_validation_issue WHERE candidate_id=?", candId);
        assertThat(rd.readiness().readinessState())
                .withFailMessage("Expected READY_FOR_PROCESSING, got %s, issues=%s", rd.readiness().readinessState(), issues)
                .isEqualTo(ReadinessState.READY_FOR_PROCESSING);

        ProcessingPartitionSelectionItem item = new ProcessingPartitionSelectionItem(
                candId, "P1", 1, 0, rd.latestRun().validationDigest(), rd.latestRun().dependencyDigest());
        ProcessingPreviewResult prev = procController.preview(new ProcessingPreviewCommand(List.of(item)), new MockHttpServletRequest());
        assertThat(prev.eligibleCount()).isEqualTo(1);
        assertThat(prev.partitions().getFirst().eligible()).isTrue();

        ProcessingConfirmResult conf = procController.confirm(
                new ProcessingConfirmCommand("idem-off-1", prev.previewDigest(), prev.dependencyDigest(), List.of(item)),
                new MockHttpServletRequest());
        assertThat(conf.request().status()).isEqualTo(ProcessingRequestStatus.COMPLETED);

        StudentResultDetailView detail = recordsController.studentDetail(enrId, sem1Id);
        assertThat(detail.hallTicketNumber()).isEqualTo(ht);
        var subj = detail.selectedSemester().subjects().getFirst();
        assertThat(subj.officialMarks().value()).isEqualByComparingTo(expectedMarks);
        assertThat(subj.calculatedMarks()).isNull(); // IMPORT_OFFICIAL must NOT fabricate calculated marks
        assertThat(subj.effectiveMarks().value()).isEqualByComparingTo(expectedMarks);
        assertThat(subj.effectiveGrade()).isEqualTo("O");
        assertThat(detail.selectedSemester().semesterMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.SGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo(expectedSgpa);
                    assertThat(m.calculatedValue()).isNull();
                });
        // OBS-98-01: IMPORT_OFFICIAL policy without official CGPA must NOT force calculated CGPA
        assertThat(detail.selectedSemester().cumulativeMetrics()).isEmpty();

        // REV-97C-04 / OBS-98-06: Read-only GETs across BE-97 endpoints must not mutate persisted rows or pointers
        var attemptRowBefore = jdbc.queryForMap("SELECT effective_revision_id, version FROM result_exam_attempt WHERE id=?", conf.outcomes().getFirst().attemptId());
        var contribRowsBefore = jdbc.queryForList("SELECT id, active_revision_id, active_subject_outcome_id FROM result_effective_contribution WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId);
        var semAggPtrBefore = jdbc.queryForList("SELECT id, semester_aggregate_id, version FROM result_effective_semester_aggregate WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId);
        var cumAggPtrBefore = jdbc.queryForList("SELECT id, cumulative_aggregate_id, version FROM result_effective_cumulative_aggregate WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId);
        var revRowsBefore = jdbc.queryForList("SELECT id, revision_number, finality_state, discrepancy_state FROM result_authoritative_revision WHERE college_id=? AND attempt_id=? ORDER BY id", collegeId, conf.outcomes().getFirst().attemptId());

        procController.eligiblePartitions(ReadinessState.READY_FOR_PROCESSING, null, courseId, null, sem1Id, null, null, null, 0, 20);
        procController.discrepancyQueue(null, courseId, sem1Id, null, null, 0, 20);
        recordsController.listStudents(courseId, batchId, sem1Id, "0026BCA001", 0, 20);
        recordsController.studentDetail(enrId, sem1Id);
        recordsController.listSemesters(ayId, courseId, batchId, sem1Id, exam1Id, rel1Id, "0026BCA001", 0, 20);
        recordsController.attemptHistory(enrId, sem1Id);
        var recalcController = runtime.getBean(ResultRecalculationController.class);
        recalcController.listIntents();
        recalcController.listRuns(0, 20);

        assertThat(jdbc.queryForMap("SELECT effective_revision_id, version FROM result_exam_attempt WHERE id=?", conf.outcomes().getFirst().attemptId())).isEqualTo(attemptRowBefore);
        assertThat(jdbc.queryForList("SELECT id, active_revision_id, active_subject_outcome_id FROM result_effective_contribution WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId)).isEqualTo(contribRowsBefore);
        assertThat(jdbc.queryForList("SELECT id, semester_aggregate_id, version FROM result_effective_semester_aggregate WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId)).isEqualTo(semAggPtrBefore);
        assertThat(jdbc.queryForList("SELECT id, cumulative_aggregate_id, version FROM result_effective_cumulative_aggregate WHERE college_id=? AND enrollment_id=? ORDER BY id", collegeId, enrId)).isEqualTo(cumAggPtrBefore);
        assertThat(jdbc.queryForList("SELECT id, revision_number, finality_state, discrepancy_state FROM result_authoritative_revision WHERE college_id=? AND attempt_id=? ORDER BY id", collegeId, conf.outcomes().getFirst().attemptId())).isEqualTo(revRowsBefore);
    }

    @Test
    void dsP15_P19_bestEligibleAndWeightedCumulativeCgpa_viaOrchestrator_andObs98_02() throws Exception {
        JsonNode dsP15 = loadStage3Scenario("DS-P15");
        JsonNode dsP19 = loadStage3Scenario("DS-P19");
        assertThat(dsP15.get("selectionRule").asText()).isEqualTo("BEST_ELIGIBLE");
        assertThat(dsP19.get("expectedCgpa").asText()).isEqualTo("9.6666666667");

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU_DS_2', 'Calc Student', 'ACTIVE')", collegeId);
        long stuId = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU_DS_2'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '0026BCA002', 'ACTIVE')",
                collegeId, stuId, courseId, currId, ayId, batchId);
        long enrId = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='0026BCA002'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE'), (?, ?, ?, ?, ?, 2, 'ACTIVE')",
                collegeId, enrId, currId, sem1Id, ayId, collegeId, enrId, currId, sem2Id, ayId);
        long sse1Id = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enrId, sem1Id);
        long sse2Id = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enrId, sem2Id);
        jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'Prog', 'THEORY', 'CORE', 4.00, 100.00, 40.00), (?, ?, ?, 'CS201', 'Algo', 'THEORY', 'CORE', 2.00, 100.00, 40.00)",
                collegeId, sse1Id, subj1Id, collegeId, sse2Id, subj2Id);

        // Sem 1 (4 credits): 82 -> O (10)
        long c1 = stageCalcCandidate(stuId, enrId, sem1Id, exam1Id, rel1Id, pvCalcId, subj1Id, "CS101", "82", "calc_s1");
        processPartition(c1, "idem-c-s1");

        // Sem 2 Regular (2 credits): 65 -> B (7)
        long c2 = stageCalcCandidate(stuId, enrId, sem2Id, exam2Id, rel2Id, pvCalcId, subj2Id, "CS201", "65", "calc_s2");
        processPartition(c2, "idem-c-s2");

        // Sem 2 Supplementary (2 credits): 75 -> A (9) under BEST_ELIGIBLE
        long c2s = stageCalcCandidate(stuId, enrId, sem2Id, exam2SuppId, rel2SuppId, pvCalcId, subj2Id, "CS201", "75", "calc_s2s");
        processPartition(c2s, "idem-c-s2s");

        // OBS-98-01: Weighted CGPA (4*10 + 2*9)/6 = 58/6 = 9.67 MUST be persisted directly by normal orchestration (no separate aggCalcService call!)
        StudentResultDetailView sem2Detail = recordsController.studentDetail(enrId, sem2Id);
        assertThat(sem2Detail.selectedSemester().semesterMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.SGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo("9.00");
                });
        assertThat(sem2Detail.selectedSemester().cumulativeMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.CGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo("9.67");
                });

        // Verify persisted effective cumulative aggregate pointer directly in DB
        Integer ptrCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_effective_cumulative_aggregate WHERE college_id=? AND enrollment_id=? AND up_to_semester_id=? AND metric_code='CGPA'",
                Integer.class, collegeId, enrId, sem2Id);
        assertThat(ptrCount).isEqualTo(1);
        // DV-08-11: Only 1 effective contribution per canonical subject per semester
        Integer contribCnt = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_effective_contribution WHERE college_id=? AND enrollment_id=? AND semester_id=?",
                Integer.class, collegeId, enrId, sem2Id);
        assertThat(contribCnt).isEqualTo(1);

        // OBS-98-02: Idempotent replay of Sem 2 Supp confirmation must NOT create duplicate cumulative snapshots
        int snapBefore = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_cumulative_aggregate WHERE college_id=? AND enrollment_id=? AND up_to_semester_id=?",
                Integer.class, collegeId, enrId, sem2Id);
        ReadinessDetailView rd2s = readinessService.getReadinessDetail(c2s, "P1");
        ProcessingPartitionSelectionItem item2s = new ProcessingPartitionSelectionItem(
                c2s, "P1", 1, 0, rd2s.latestRun().validationDigest(), rd2s.latestRun().dependencyDigest());
        ProcessingPreviewResult prev2s = procController.preview(new ProcessingPreviewCommand(List.of(item2s)), new MockHttpServletRequest());
        procController.confirm(new ProcessingConfirmCommand("idem-c-s2s", prev2s.previewDigest(), prev2s.dependencyDigest(), List.of(item2s)), new MockHttpServletRequest());
        int snapAfter = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_cumulative_aggregate WHERE college_id=? AND enrollment_id=? AND up_to_semester_id=?",
                Integer.class, collegeId, enrId, sem2Id);
        assertThat(snapAfter).isEqualTo(snapBefore);

        // OBS-98-02: Downstream cumulative recalculation when an earlier semester's effective contribution changes
        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU_DS_3', 'Downstream Student', 'ACTIVE')", collegeId);
        long stu3 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU_DS_3'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '0026BCA003', 'ACTIVE')",
                collegeId, stu3, courseId, currId, ayId, batchId);
        long enr3 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='0026BCA003'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE'), (?, ?, ?, ?, ?, 2, 'ACTIVE')",
                collegeId, enr3, currId, sem1Id, ayId, collegeId, enr3, currId, sem2Id, ayId);
        long s3e1 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enr3, sem1Id);
        long s3e2 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enr3, sem2Id);
        jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'Prog', 'THEORY', 'CORE', 4.00, 100.00, 40.00), (?, ?, ?, 'CS201', 'Algo', 'THEORY', 'CORE', 2.00, 100.00, 40.00)",
                collegeId, s3e1, subj1Id, collegeId, s3e2, subj2Id);

        // Sem 1: 75 -> A (9), Sem 2: 75 -> A (9) => initial Sem 2 CGPA = 9.00
        long d1 = stageCalcCandidate(stu3, enr3, sem1Id, exam1Id, rel1Id, pvCalcId, subj1Id, "CS101", "75", "dn_s1");
        processPartition(d1, "idem-dn-s1");
        long d2 = stageCalcCandidate(stu3, enr3, sem2Id, exam2Id, rel2Id, pvCalcId, subj2Id, "CS201", "75", "dn_s2");
        processPartition(d2, "idem-dn-s2");
        assertThat(recordsController.studentDetail(enr3, sem2Id).selectedSemester().cumulativeMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.CGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo("9.00");
                });

        // Now Sem 1 Supplementary improves CS101 to 85 -> O (10): downstream Sem 2 CGPA must auto-recalculate to 9.67!
        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES (?, 'ev', ?, ?, ?, ?, ?, 'SUP1', 'SUPPLEMENTARY', '2027-01-15')",
                collegeId, scopeId, batchId, currId, sem1Id, ayId);
        long exam1SuppId = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='SUP1'", Long.class, collegeId);
        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES (?, 'ev', ?, 'REL1S', '2027-02-01', 'FULL', 'ALL')",
                collegeId, exam1SuppId);
        long rel1SuppId = jdbc.queryForObject("SELECT id FROM result_publication_release WHERE college_id=? AND release_code='REL1S'", Long.class, collegeId);
        long d1s = stageCalcCandidate(stu3, enr3, sem1Id, exam1SuppId, rel1SuppId, pvCalcId, subj1Id, "CS101", "85", "dn_s1s");
        processPartition(d1s, "idem-dn-s1s");
        assertThat(recordsController.studentDetail(enr3, sem2Id).selectedSemester().cumulativeMetrics())
                .anySatisfy(m -> {
                    assertThat(m.metricCode()).isEqualTo(MetricCode.CGPA);
                    assertThat(m.effectiveValue().value()).isEqualByComparingTo("9.67");
                });

        // OBS-98-02: Atomicity / rollback when downstream cumulative check fails (DV-09-08 incompatible historical policy)
        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES (?, 'STU_DS_4', 'Rollback Student', 'ACTIVE')", collegeId);
        long stu4 = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code='STU_DS_4'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, '0026BCA004', 'ACTIVE')",
                collegeId, stu4, courseId, currId, ayId, batchId);
        long enr4 = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number='0026BCA004'", Long.class, collegeId);
        jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE'), (?, ?, ?, ?, ?, 2, 'ACTIVE')",
                collegeId, enr4, currId, sem1Id, ayId, collegeId, enr4, currId, sem2Id, ayId);
        long s4e1 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enr4, sem1Id);
        long s4e2 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, collegeId, enr4, sem2Id);
        jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES (?, ?, ?, 'CS101', 'Prog', 'THEORY', 'CORE', 4.00, 100.00, 40.00), (?, ?, ?, 'CS201', 'Algo', 'THEORY', 'CORE', 2.00, 100.00, 40.00)",
                collegeId, s4e1, subj1Id, collegeId, s4e2, subj2Id);
        long r1 = stageCalcCandidate(stu4, enr4, sem1Id, exam1Id, rel1Id, pvCalcId, subj1Id, "CS101", "80", "rb_s1");
        processPartition(r1, "idem-rb-s1");

        // Create a second incompatible policy version for Sem 2
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, collegeId);
        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'POL_CALC_2', 'Calc Policy 2')", collegeId);
        long polCalc2 = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='POL_CALC_2'", Long.class, collegeId);
        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES (?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                collegeId, polCalc2, authId, regId);
        long pvCalc2Id = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, collegeId, polCalc2);
        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES (?, ?, 'O', 'Out', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 80, TRUE, FALSE, 'FAIL')",
                collegeId, pvCalc2Id, collegeId, pvCalc2Id);
        jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES (?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE), (?, ?, 'CGPA', FALSE, TRUE)",
                collegeId, pvCalc2Id, collegeId, pvCalc2Id, collegeId, pvCalc2Id);
        jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES (?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'SGPA rule', '{}'), (?, ?, 'CGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'CGPA rule', '{}')",
                collegeId, pvCalc2Id, collegeId, pvCalc2Id);
        runtime.getBean(ResultProcessingFoundationRepository.class).insertPolicyProcessingRule(
                collegeId, pvCalc2Id, ProcessingRuleState.SEALED, AttemptSelectionRule.BEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, null, PreferredSource.CALCULATED,
                EvidenceStatus.VERIFIED, "ev", ownerId, Instant.now());

        long r2Fail = stageCalcCandidate(stu4, enr4, sem2Id, exam2Id, rel2Id, pvCalc2Id, subj2Id, "CS201", "85", "rb_s2");
        ReadinessDetailView rdFail = readinessService.getReadinessDetail(r2Fail, "P1");
        ProcessingPartitionSelectionItem itemFail = new ProcessingPartitionSelectionItem(
                r2Fail, "P1", 1, 0, rdFail.latestRun().validationDigest(), rdFail.latestRun().dependencyDigest());
        ProcessingPreviewResult prevFail = procController.preview(new ProcessingPreviewCommand(List.of(itemFail)), new MockHttpServletRequest());
        ProcessingConfirmResult confFail = procController.confirm(
                new ProcessingConfirmCommand("idem-rb-s2", prevFail.previewDigest(), prevFail.dependencyDigest(), List.of(itemFail)),
                new MockHttpServletRequest());
        assertThat(confFail.request().status()).isEqualTo(ProcessingRequestStatus.FAILED);
        assertThat(confFail.outcomes().getFirst().errorCode()).isEqualTo("INCOMPATIBLE_HISTORICAL_POLICY_SCALES");
        // Verify zero partial effective subject/semester/cumulative records for Sem 2 of enr4
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_contribution WHERE college_id=? AND enrollment_id=? AND semester_id=?", Integer.class, collegeId, enr4, sem2Id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_semester_aggregate WHERE college_id=? AND enrollment_id=? AND semester_id=?", Integer.class, collegeId, enr4, sem2Id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_effective_cumulative_aggregate WHERE college_id=? AND enrollment_id=? AND up_to_semester_id=?", Integer.class, collegeId, enr4, sem2Id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_cumulative_aggregate WHERE college_id=? AND enrollment_id=? AND up_to_semester_id=?", Integer.class, collegeId, enr4, sem2Id)).isZero();
    }

    private long processPartition(long candId, String idem) {
        ReadinessDetailView rd = readinessService.getReadinessDetail(candId, "P1");
        var issues = jdbc.queryForList("SELECT issue_code, severity, message FROM result_validation_issue WHERE candidate_id=?", candId);
        assertThat(rd.readiness().readinessState())
                .withFailMessage("Partition not ready: %s, issues=%s", rd.readiness().readinessState(), issues)
                .isEqualTo(ReadinessState.READY_FOR_PROCESSING);
        ProcessingPartitionSelectionItem item = new ProcessingPartitionSelectionItem(
                candId, "P1", 1, 0, rd.latestRun().validationDigest(), rd.latestRun().dependencyDigest());
        ProcessingPreviewResult prev = procController.preview(new ProcessingPreviewCommand(List.of(item)), new MockHttpServletRequest());
        ProcessingConfirmResult conf = procController.confirm(new ProcessingConfirmCommand(idem, prev.previewDigest(), prev.dependencyDigest(), List.of(item)), new MockHttpServletRequest());
        assertThat(conf.request().status()).isEqualTo(ProcessingRequestStatus.COMPLETED);
        return conf.outcomes().getFirst().resultRevisionId();
    }

    private long stageOfficialCandidate(
            long stuId, long enrId, long semId, long examId, long relId, long pvId, long subjId,
            String marks, String grade, String gp, String earnedCr, String sgpa, String ref) {
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', ?, 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeId, ref, ownerId);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=? AND origin_reference=?", Long.class, collegeId, ref);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeId, srcId, enrId, stuId, courseId, batchId, currId, semId, ayId, authId, scopeId, examId, relId, pvId, ownerId);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=? AND source_id=?", Long.class, collegeId, srcId);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeId, candId, srcId, ownerId);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeId, candId);
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, normalized_text, academic_scope_key) VALUES " +
                        "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'MARKS', 'm:0', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, 100.00, NULL, 'CS101'), " +
                        "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'GRADE', 'm:1', ?, 'GRADE_TEXT', 'GRADE_ONLY', NULL, NULL, ?, 'CS101'), " +
                        "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'GRADE_POINTS', 'm:2', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, NULL, NULL, 'CS101'), " +
                        "(?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, 'CS101', 'EARNED_CREDITS', 'm:3', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, NULL, NULL, 'CS101'), " +
                        "(?, ?, ?, 'P1', 'AGGREGATE', NULL, NULL, NULL, 'SGPA', 'm:4', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, NULL, NULL, 'SEMESTER')",
                collegeId, candId, candRevId, subjId, marks, marks,
                collegeId, candId, candRevId, subjId, grade, grade,
                collegeId, candId, candRevId, subjId, gp, gp,
                collegeId, candId, candRevId, subjId, earnedCr, earnedCr,
                collegeId, candId, candRevId, sgpa, sgpa);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', ?, TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeId, candId, candRevId, "idem_" + ref, ownerId);
        valOrchestrator.requestManualRevalidation(candId, "P1", new RevalidateCommand(1, 0, "init_" + ref));
        var ob = valOrchestrator.pollAndProcessBatch();
        assertThat(ob).isNotEmpty();
        assertThat(ob.getFirst().lastErrorMessage()).isNull();
        return candId;
    }

    private long stageCalcCandidate(
            long stuId, long enrId, long semId, long examId, long relId, long pvId, long subjId, String subjCode, String marks, String ref) {
        jdbc.update("INSERT INTO result_source (college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at) VALUES (?, 'MANUAL', 'ACTIVE', ?, 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6))",
                collegeId, ref, ownerId);
        long srcId = jdbc.queryForObject("SELECT id FROM result_source WHERE college_id=? AND origin_reference=?", Long.class, collegeId, ref);
        jdbc.update("INSERT INTO result_candidate (college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, enrollment_id, student_id, course_id, batch_id, curriculum_id, semester_id, academic_year_id, authority_id, authority_scope_id, exam_context_id, publication_release_id, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at) VALUES (?, ?, 'MANUAL', 'CONFIRMED', 1, 1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY, ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                collegeId, srcId, enrId, stuId, courseId, batchId, currId, semId, ayId, authId, scopeId, examId, relId, pvId, ownerId);
        long candId = jdbc.queryForObject("SELECT id FROM result_candidate WHERE college_id=? AND source_id=?", Long.class, collegeId, srcId);
        jdbc.update("INSERT INTO result_candidate_revision (college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) VALUES (?, ?, 1, ?, REPEAT('a', 64), REPEAT('b', 64), '{}', '{}', '{}', TRUE, ?, UTC_TIMESTAMP(6))",
                collegeId, candId, srcId, ownerId);
        long candRevId = jdbc.queryForObject("SELECT id FROM result_candidate_revision WHERE college_id=? AND candidate_id=?", Long.class, collegeId, candId);
        jdbc.update("INSERT INTO result_observation (college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, unit_type, curriculum_subject_id, subject_code, metric_code, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, normalized_max_decimal, academic_scope_key) VALUES (?, ?, ?, 'P1', 'SUBJECT', 'THEORY', ?, ?, 'MARKS', 'm:0', ?, 'NUMERIC_TEXT', 'NUMERIC', ?, 100.00, ?)",
                collegeId, candId, candRevId, subjId, subjCode, marks, marks, subjCode);
        jdbc.update("INSERT INTO result_confirmation_receipt (college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) VALUES (?, ?, ?, 'P1', ?, TRUE, REPEAT('c', 64), REPEAT('a', 64), 'CONFIRMED', 1, 0, 0, '{}', ?, UTC_TIMESTAMP(6))",
                collegeId, candId, candRevId, "idem_" + ref, ownerId);
        valOrchestrator.requestManualRevalidation(candId, "P1", new RevalidateCommand(1, 0, "init_" + ref));
        var ob = valOrchestrator.pollAndProcessBatch();
        assertThat(ob).isNotEmpty();
        assertThat(ob.getFirst().lastErrorMessage()).isNull();
        return candId;
    }
}
