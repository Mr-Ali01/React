package com.acadlytic.modules.results;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SharedDatasetStage4PreparationTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String UAT_SCHEMA = "acadlytic_stage4_uat";

    private static Path datasetRoot() {
        Path p = Path.of("..", "testing", "shared-dataset").toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            p = Path.of("testing", "shared-dataset").toAbsolutePath().normalize();
        }
        return p;
    }

    @Test
    void verifyStage4Artifacts_rejectPersistentTargets_andPrepareIsolatedUatSchema() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        assertThat(directory).isNotBlank();
        Path dir = Path.of(directory).toAbsolutePath().normalize();

        // 1. Fail-closed guard verification: persistent 3306 / acadlytic / non-disposable datadir MUST be rejected
        assertThatThrownBy(() -> SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget(
                "jdbc:mysql://127.0.0.1:3306/acadlytic", "acadlytic", dir))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget(
                "jdbc:mysql://127.0.0.1:33371/acadlytic", "acadlytic", dir))
                .isInstanceOf(SecurityException.class);

        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        SharedDatasetStage1VerificationTest.assertDisposableDatabaseTarget(endpoint + UAT_SCHEMA, UAT_SCHEMA, dir);

        // 2. Verify Stage 1-3 preservation and Stage 4 artifacts
        Path root = datasetRoot();
        JsonNode m1 = JSON.readTree(Files.readString(root.resolve("manifest.json")));
        JsonNode m2 = JSON.readTree(Files.readString(root.resolve("stage2_manifest.json")));
        JsonNode m3 = JSON.readTree(Files.readString(root.resolve("stage3_manifest.json")));
        JsonNode m4 = JSON.readTree(Files.readString(root.resolve("stage4_manifest.json")));
        assertThat(m1.get("datasetVersion").asText()).isEqualTo("1.0.0");
        assertThat(m2.get("datasetVersion").asText()).isEqualTo("2.0.0");
        assertThat(m3.get("datasetVersion").asText()).isEqualTo("3.0.0");
        assertThat(m4.get("datasetVersion").asText()).isEqualTo("4.0.0");
        assertThat(m4.get("schemaBaseline").asText()).isEqualTo("V24");
        assertThat(m4.get("stage4ScenarioCount").asInt()).isEqualTo(21);
        assertThat(Files.exists(root.resolve("files/stage4_invalid_conflicting.csv"))).isTrue();

        JsonNode s4 = JSON.readTree(Files.readString(root.resolve("data/stage4_uat_scenarios.json")));
        assertThat(s4.get("ownerAcceptanceStatus").asText()).isEqualTo("NOT_EXECUTED");
        assertThat(s4.get("scenarios")).hasSize(21);
        for (JsonNode sc : s4.get("scenarios")) {
            assertThat(sc.get("status").asText()).isEqualTo("NOT_EXECUTED");
        }
        assertThat(sha256(Files.readAllBytes(root.resolve("stage4_manifest.json")))).hasSize(64);
        assertThat(sha256(Files.readAllBytes(root.resolve("data/stage4_uat_scenarios.json")))).hasSize(64);
        assertThat(sha256(Files.readAllBytes(root.resolve("files/stage4_invalid_conflicting.csv")))).hasSize(64);

        // 3. Verify disposable MySQL 8.4.0 identity and prepare clean acadlytic_stage4_uat V24 schema
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        assertThat(server.queryForObject("SELECT @@port", Integer.class)).isEqualTo(33371);
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);

        server.execute("DROP DATABASE IF EXISTS " + UAT_SCHEMA);
        server.execute("CREATE DATABASE " + UAT_SCHEMA);
        DriverManagerDataSource ds = new DriverManagerDataSource(endpoint + UAT_SCHEMA + "?sslMode=DISABLED", "root", "");
        JdbcTemplate jdbc = new JdbcTemplate(ds);

        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("24").load().migrate();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class)).isEqualTo(98);

        seedStage4UatWorld(jdbc);

        // 4. Verify seeded UAT counts & relationships
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM colleges WHERE code IN ('SYN-AFF-01','SYN-AUT-01')", Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM students WHERE student_code LIKE 'STU-UAT-%'", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM student_enrollments WHERE hall_ticket_number = '0026BCA001'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_policy_version WHERE state = 'SEALED'", Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_recalculation_intent WHERE state = 'DEFERRED'", Integer.class)).isEqualTo(1);
    }

    private void seedStage4UatWorld(JdbcTemplate jdbc) {
        String runtimePass = System.getProperty("stage4.uat.password", System.getenv().getOrDefault("STAGE4_UAT_PASSWORD", "Acadlytic@UAT2026"));
        String hash = new BCryptPasswordEncoder().encode(runtimePass);

        jdbc.update("INSERT INTO colleges (code, name, status, approval_status) VALUES ('SYN-AFF-01', 'Deccan Affiliated Arts & Science College', 'ACTIVE', 'APPROVED'), ('SYN-AUT-01', 'Vindhya Autonomous Institute of Technology', 'ACTIVE', 'APPROVED')");
        long colA = jdbc.queryForObject("SELECT id FROM colleges WHERE code='SYN-AFF-01'", Long.class);
        long colB = jdbc.queryForObject("SELECT id FROM colleges WHERE code='SYN-AUT-01'", Long.class);

        jdbc.update("INSERT INTO users (college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) VALUES " +
                        "(?, 'uat_owner@syn-aff-01.test', ?, 'UAT', 'OwnerA', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, 'uat_admin@syn-aff-01.test', ?, 'UAT', 'AdminA', 'COLLEGE_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(?, 'uat_owner@syn-aut-01.test', ?, 'UAT', 'OwnerB', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6)), " +
                        "(NULL, 'uat_superadmin@acadlytic.test', ?, 'UAT', 'SuperAdmin', 'SUPER_ADMIN', 'ACTIVE', UTC_TIMESTAMP(6))",
                colA, hash, colA, hash, colB, hash, hash);
        long ownerA = jdbc.queryForObject("SELECT id FROM users WHERE email='uat_owner@syn-aff-01.test'", Long.class);

        jdbc.update("INSERT INTO academic_years (college_id, code, name, start_date, end_date) VALUES (?, '2025-26', '2025-2026', '2025-07-01', '2026-06-30')", colA);
        long ayId = jdbc.queryForObject("SELECT id FROM academic_years WHERE college_id=?", Long.class, colA);

        jdbc.update("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, 'BCA', 'Bachelor of Computer Applications', 'UG', 6)", colA);
        long courseId = jdbc.queryForObject("SELECT id FROM courses WHERE college_id=?", Long.class, colA);

        jdbc.update("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status) VALUES (?, ?, 1, 'v1', 'BCA', 'Bachelor of Computer Applications', 'UG', 6, 'PUBLISHED')", colA, courseId);
        long currId = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=?", Long.class, colA);

        jdbc.update("INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, 1, 'Semester 1'), (?, ?, 2, 'Semester 2')", colA, currId, colA, currId);
        long sem1Id = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=1", Long.class, colA);
        long sem2Id = jdbc.queryForObject("SELECT id FROM semesters WHERE college_id=? AND semester_number=2", Long.class, colA);

        jdbc.update("INSERT INTO course_batches (college_id, course_id, curriculum_id, academic_year_id, code, name, intake_capacity) VALUES (?, ?, ?, ?, 'B2025', '2025-2028', 60)",
                colA, courseId, currId, ayId);
        long batchId = jdbc.queryForObject("SELECT id FROM course_batches WHERE college_id=?", Long.class, colA);

        jdbc.update("INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES " +
                        "(?, 'CS101', 'Programming in C', 'THEORY'), " +
                        "(?, 'CS102L', 'C Programming Lab', 'LAB'), " +
                        "(?, 'CS104E', 'Cloud Fundamentals', 'THEORY'), " +
                        "(?, 'ENV100', 'Environmental Studies', 'SEMINAR'), " +
                        "(?, 'CS201', 'Data Structures', 'THEORY')",
                colA, colA, colA, colA, colA);
        long s1 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS101'", Long.class, colA);
        long s2 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS102L'", Long.class, colA);
        long s3 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS104E'", Long.class, colA);
        long s4 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='ENV100'", Long.class, colA);
        long s5 = jdbc.queryForObject("SELECT id FROM subjects WHERE college_id=? AND code='CS201'", Long.class, colA);

        jdbc.update("INSERT INTO elective_groups (college_id, curriculum_id, semester_id, code, name, min_select_count, max_select_count, required_credits) VALUES (?, ?, ?, 'ELG1', 'Open Elective Group', 1, 1, 2.00)",
                colA, currId, sem1Id);
        long egId = jdbc.queryForObject("SELECT id FROM elective_groups WHERE college_id=? AND code='ELG1'", Long.class, colA);

        jdbc.update("INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, elective_group_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) VALUES " +
                        "(?, ?, ?, ?, NULL, 'CS101', 'Programming in C', 'THEORY', 'CORE', 4.00), " +
                        "(?, ?, ?, ?, NULL, 'CS102L', 'C Programming Lab', 'LAB', 'CORE', 2.00), " +
                        "(?, ?, ?, ?, ?, 'CS104E', 'Cloud Fundamentals', 'THEORY', 'ELECTIVE', 2.00), " +
                        "(?, ?, ?, ?, NULL, 'ENV100', 'Environmental Studies', 'SEMINAR', 'NON_CREDIT', 0.00), " +
                        "(?, ?, ?, ?, NULL, 'CS201', 'Data Structures', 'THEORY', 'CORE', 2.00)",
                colA, currId, sem1Id, s1,
                colA, currId, sem1Id, s2,
                colA, currId, sem1Id, s3, egId,
                colA, currId, sem1Id, s4,
                colA, currId, sem2Id, s5);
        long cs101 = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='CS101'", Long.class, colA);
        long cs201 = jdbc.queryForObject("SELECT id FROM curriculum_subjects WHERE college_id=? AND snapshot_subject_code='CS201'", Long.class, colA);

        jdbc.update("INSERT INTO students (college_id, student_code, full_name, status) VALUES " +
                        "(?, 'STU-UAT-001', 'Aarav Synthetic', 'ACTIVE'), " +
                        "(?, 'STU-UAT-002', 'Bhavna Synthetic', 'ACTIVE'), " +
                        "(?, 'STU-UAT-003', 'Charan Synthetic', 'ACTIVE'), " +
                        "(?, 'STU-UAT-004', 'Divya Synthetic', 'ACTIVE')",
                colA, colA, colA, colA);
        for (int i = 1; i <= 4; i++) {
            String sc = String.format("STU-UAT-%03d", i);
            String ht = String.format("0026BCA%03d", i);
            long stuId = jdbc.queryForObject("SELECT id FROM students WHERE college_id=? AND student_code=?", Long.class, colA, sc);
            jdbc.update("INSERT INTO student_enrollments (college_id, student_id, course_id, curriculum_id, academic_year_id, batch_id, hall_ticket_number, lifecycle_status) VALUES (?, ?, ?, ?, ?, ?, ?, 'ACTIVE')",
                    colA, stuId, courseId, currId, ayId, batchId, ht);
            long enrId = jdbc.queryForObject("SELECT id FROM student_enrollments WHERE college_id=? AND hall_ticket_number=?", Long.class, colA, ht);
            jdbc.update("INSERT INTO student_semester_enrollments (college_id, enrollment_id, curriculum_id, semester_id, academic_year_id, semester_number, status) VALUES (?, ?, ?, ?, ?, 1, 'ACTIVE'), (?, ?, ?, ?, ?, 2, 'ACTIVE')",
                    colA, enrId, currId, sem1Id, ayId, colA, enrId, currId, sem2Id, ayId);
            long sse1 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, colA, enrId, sem1Id);
            long sse2 = jdbc.queryForObject("SELECT id FROM student_semester_enrollments WHERE college_id=? AND enrollment_id=? AND semester_id=?", Long.class, colA, enrId, sem2Id);
            jdbc.update("INSERT INTO student_subject_allocations (college_id, semester_enrollment_id, curriculum_subject_id, snapshot_subject_code, snapshot_subject_name, snapshot_unit_type, snapshot_requirement_type, snapshot_credits, snapshot_max_marks, snapshot_passing_marks) VALUES " +
                            "(?, ?, ?, 'CS101', 'Programming in C', 'THEORY', 'CORE', 4.00, 100.00, 40.00), " +
                            "(?, ?, ?, 'CS201', 'Data Structures', 'THEORY', 'CORE', 2.00, 100.00, 40.00)",
                    colA, sse1, cs101, colA, sse2, cs201);
        }

        jdbc.update("INSERT INTO result_authority (college_id, code, name, kind, evidence) VALUES (?, 'OU-SYN', 'Osmania Synthetic Reference Authority', 'AFFILIATED', 'Stage 4 UAT')", colA);
        long authId = jdbc.queryForObject("SELECT id FROM result_authority WHERE college_id=?", Long.class, colA);
        jdbc.update("INSERT INTO result_regulation (college_id, authority_id, code, revision, name, evidence) VALUES (?, ?, 'R26-SYN', 1, 'Regulation 2026 Synthetic', 'Stage 4 UAT')", colA, authId);
        long regId = jdbc.queryForObject("SELECT id FROM result_regulation WHERE college_id=?", Long.class, colA);
        jdbc.update("INSERT INTO result_authority_scope (college_id, regulation_id, course_id, valid_from, evidence) VALUES (?, ?, ?, '2025-07-01', 'Stage 4 UAT')", colA, regId, courseId);
        long scopeId = jdbc.queryForObject("SELECT id FROM result_authority_scope WHERE college_id=?", Long.class, colA);

        jdbc.update("INSERT INTO result_exam_context (college_id, evidence, authority_scope_id, batch_id, curriculum_id, semester_id, academic_year_id, session_code, kind, exam_date) VALUES " +
                        "(?, 'Stage 4 UAT', ?, ?, ?, ?, ?, 'NOV-2025-REG', 'REGULAR', '2025-11-20'), " +
                        "(?, 'Stage 4 UAT', ?, ?, ?, ?, ?, 'APR-2026-REG', 'REGULAR', '2026-04-20'), " +
                        "(?, 'Stage 4 UAT', ?, ?, ?, ?, ?, 'JUN-2026-SUP', 'SUPPLEMENTARY', '2026-06-20')",
                colA, scopeId, batchId, currId, sem1Id, ayId,
                colA, scopeId, batchId, currId, sem2Id, ayId,
                colA, scopeId, batchId, currId, sem2Id, ayId);
        long ec1 = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='NOV-2025-REG'", Long.class, colA);
        long ec2 = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='APR-2026-REG'", Long.class, colA);
        long ec2s = jdbc.queryForObject("SELECT id FROM result_exam_context WHERE college_id=? AND session_code='JUN-2026-SUP'", Long.class, colA);

        jdbc.update("INSERT INTO result_publication_release (college_id, evidence, exam_context_id, release_code, published_on, coverage_kind, declared_coverage) VALUES " +
                        "(?, 'Stage 4 UAT', ?, 'REL-NOV25-FULL', '2025-12-15', 'FULL', 'ALL'), " +
                        "(?, 'Stage 4 UAT', ?, 'REL-APR26-FULL', '2026-05-15', 'FULL', 'ALL'), " +
                        "(?, 'Stage 4 UAT', ?, 'REL-JUN26-SUP', '2026-07-15', 'FULL', 'ALL')",
                colA, ec1, colA, ec2, colA, ec2s);

        jdbc.update("INSERT INTO result_policy (college_id, code, name) VALUES (?, 'UAT_OFFICIAL', 'UAT Official Import Policy'), (?, 'UAT_CALC', 'UAT Calculation Policy'), (?, 'UAT_VERIFY', 'UAT Import & Verify Policy'), (?, 'UAT_CALC_V2', 'UAT Amended Calculation Policy')",
                colA, colA, colA, colA);
        long pOff = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='UAT_OFFICIAL'", Long.class, colA);
        long pCalc = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='UAT_CALC'", Long.class, colA);
        long pVer = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='UAT_VERIFY'", Long.class, colA);
        long pAmend = jdbc.queryForObject("SELECT id FROM result_policy WHERE college_id=? AND code='UAT_CALC_V2'", Long.class, colA);

        jdbc.update("INSERT INTO result_policy_version (college_id, policy_id, revision, state, mode, authority_id, regulation_id, point_min, point_max, grade_range_max, grade_basis, require_grade_coverage, aggregate_pass, credit_rule, output_scale, output_rounding) VALUES " +
                        "(?, ?, 1, 'SEALED', 'IMPORT_OFFICIAL', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'IMPORT_AND_VERIFY', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP'), " +
                        "(?, ?, 1, 'SEALED', 'CALCULATE_FROM_DATA', ?, ?, 0, 10, 100, 'PERCENTAGE', TRUE, 40, 'BOTH', 2, 'HALF_UP')",
                colA, pOff, authId, regId,
                colA, pCalc, authId, regId,
                colA, pVer, authId, regId,
                colA, pAmend, authId, regId);
        long pvCalc = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, colA, pCalc);
        long pvAmend = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, colA, pAmend);
        long pvOff = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, colA, pOff);
        long pvVer = jdbc.queryForObject("SELECT id FROM result_policy_version WHERE college_id=? AND policy_id=?", Long.class, colA, pVer);

        for (long pv : new long[]{pvOff, pvCalc, pvVer}) {
            jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                            "(?, ?, 'O', 'Outstanding', 10, 80, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'Very Good', 9, 70, 80, TRUE, FALSE, 'PASS'), (?, ?, 'B', 'Good', 7, 60, 70, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 60, TRUE, FALSE, 'FAIL')",
                    colA, pv, colA, pv, colA, pv, colA, pv);
        }
        jdbc.update("INSERT INTO result_grade_band (college_id, policy_version_id, code, label, points, lower_bound, upper_bound, lower_inclusive, upper_inclusive, outcome) VALUES " +
                        "(?, ?, 'O', 'Outstanding', 10, 75, 100, TRUE, TRUE, 'PASS'), (?, ?, 'A', 'Very Good', 9, 65, 75, TRUE, FALSE, 'PASS'), (?, ?, 'F', 'Fail', 0, 0, 65, TRUE, FALSE, 'FAIL')",
                colA, pvAmend, colA, pvAmend, colA, pvAmend);

        for (long pv : new long[]{pvCalc, pvVer, pvAmend}) {
            jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES (?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', FALSE, TRUE), (?, ?, 'CGPA', FALSE, TRUE)", colA, pv, colA, pv, colA, pv);
            jdbc.update("INSERT INTO result_calculation_rule (college_id, policy_version_id, metric_code, family, evidence_status, source_evidence, parameters) VALUES (?, ?, 'SGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'UAT SGPA', '{}'), (?, ?, 'CGPA', 'WEIGHTED_GRADE_POINTS', 'VERIFIED', 'UAT CGPA', '{}')", colA, pv, colA, pv);
        }
        jdbc.update("INSERT INTO result_metric (college_id, policy_version_id, code, official_reported, derived_intent) VALUES (?, ?, 'MARKS', TRUE, FALSE), (?, ?, 'SGPA', TRUE, FALSE)", colA, pvOff, colA, pvOff);

        for (long pv : new long[]{pvOff, pvCalc, pvVer, pvAmend}) {
            jdbc.update("INSERT INTO result_policy_processing_rule (college_id, policy_version_id, state, attempt_selection_rule, discrepancy_disposition_rule, tolerance_decimal, preferred_source, evidence_status, source_evidence, created_by_user_id, created_at, sealed_at) VALUES (?, ?, 'SEALED', 'BEST_ELIGIBLE', 'REVIEW_REQUIRED', NULL, 'CALCULATED', 'VERIFIED', 'Stage 4 UAT', ?, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))",
                    colA, pv, ownerA);
        }

        // Deferred historical recalculation intent for UAT-09-08
        jdbc.update("INSERT INTO result_policy_impact (college_id, target_version_id, command_json, review_json, dependencies_digest, confirmation_digest, created_at, expires_at) VALUES (?, ?, '{}', '{}', REPEAT('a', 64), REPEAT('b', 64), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6) + INTERVAL 30 DAY)", colA, pvAmend);
        long impId = jdbc.queryForObject("SELECT id FROM result_policy_impact WHERE college_id=?", Long.class, colA);
        jdbc.update("INSERT INTO result_policy_activation (college_id, impact_id, policy_version_id, idempotency_key, request_digest, operation, actor_user_id, reason, effective_at, reviewed_inventory) VALUES (?, ?, ?, 'uat-act-1', REPEAT('c', 64), 'CUSTOM', ?, 'UAT policy amendment', UTC_TIMESTAMP(6), '{}')",
                colA, impId, pvAmend, ownerA);
        long actId = jdbc.queryForObject("SELECT id FROM result_policy_activation WHERE college_id=?", Long.class, colA);
        jdbc.update("INSERT INTO result_recalculation_intent (college_id, activation_id, course_id, authority_scope_id, prior_policy_version_id, next_policy_version_id, state) VALUES (?, ?, ?, ?, ?, ?, 'DEFERRED')",
                colA, actId, courseId, scopeId, pvCalc, pvAmend);
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
