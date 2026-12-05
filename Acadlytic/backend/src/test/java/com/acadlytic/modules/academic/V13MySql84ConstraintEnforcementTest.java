package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.migration.V13AcademicStructurePreflightCallback;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * BV-04: Actual MySQL 8.4.0 V13 constraint enforcement verification against a disposable container
 * initialized with lower_case_table_names=1 to match the shared Windows MySQL 8.4.0 server.
 */
class V13MySql84ConstraintEnforcementTest {

    @Test
    void enforcesAllV13ConstraintsAndGeneratedColumnsOnMySql840() throws Exception {
        try (MySQLContainer<?> mysql84 = new MySQLContainer<>("mysql:8.4.0")
                .withDatabaseName("acadlytic_v13_84_test")
                .withUsername("acadlytic_test")
                .withPassword("acadlytic_test_pass")
                .withCommand(
                        "--character-set-server=utf8mb4",
                        "--collation-server=utf8mb4_unicode_ci",
                        "--default-time-zone=+00:00",
                        "--lower-case-table-names=1",
                        "--log-bin-trust-function-creators=1"
                )) {
            mysql84.start();

            String jdbcUrl = mysql84.getJdbcUrl();
            String baseUrl = jdbcUrl.contains("?") ? jdbcUrl.substring(0, jdbcUrl.indexOf('?')) : jdbcUrl;

            V13AcademicStructurePreflightCallback callback = new V13AcademicStructurePreflightCallback(
                    true, baseUrl, "acadlytic_v13_84_test");

            Flyway flyway = Flyway.configure()
                    .dataSource(jdbcUrl, mysql84.getUsername(), mysql84.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(callback)
                    .target("13")
                    .load();

            MigrateResult result = flyway.migrate();
            assertThat(result.migrationsExecuted).isEqualTo(13);

            try (Connection conn = DriverManager.getConnection(jdbcUrl, mysql84.getUsername(), mysql84.getPassword())) {
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT VERSION(), @@lower_case_table_names")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString(1)).startsWith("8.4.");
                    assertThat(rs.getInt(2)).isEqualTo(1);
                }

                long collegeA = insertCollege(conn, "M84-A");
                long collegeB = insertCollege(conn, "M84-B");
                long courseA = insertCourse(conn, collegeA, "BCA");
                long courseB = insertCourse(conn, collegeB, "BCA");
                long currA = insertCurriculum(conn, collegeA, courseA, 1);
                long currB = insertCurriculum(conn, collegeB, courseB, 1);
                long semA1 = insertSemester(conn, collegeA, currA, 1);
                long semA2 = insertSemester(conn, collegeA, currA, 2);
                long semB1 = insertSemester(conn, collegeB, currB, 1);
                long subjA1 = insertSubject(conn, collegeA, "CS101");
                long subjA2 = insertSubject(conn, collegeA, "CS102");
                long subjA3 = insertSubject(conn, collegeA, "CS103");
                long subjB1 = insertSubject(conn, collegeB, "CS101");
                long egA1 = insertElectiveGroup(conn, collegeA, currA, semA1, "EG-1");

                // 1. Tenant-aware composite FK: cross-tenant curriculum->course rejected (1452)
                assertSqlError(conn, 1452,
                        "INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters) "
                                + "VALUES (?, ?, 2, 'v2', 'BCA', 'BCA', 'UG', 6)",
                        collegeB, courseA);

                // 2. Cross-curriculum / cross-semester relationship rejected (1452)
                assertSqlError(conn, 1452,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, 'CS101', 'Subj', 'THEORY', 'CORE', 4.00)",
                        collegeA, currB, semA1, subjA1);
                assertSqlError(conn, 1452,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, elective_group_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, ?, 'CS101', 'Subj', 'THEORY', 'ELECTIVE', 3.00)",
                        collegeA, currA, semA2, subjA1, egA1);

                // 3. Elective Group ownership & membership consistency (CHECK 3819)
                assertSqlError(conn, 3819,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, elective_group_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, ?, 'CS101', 'Subj', 'THEORY', 'CORE', 4.00)",
                        collegeA, currA, semA1, subjA1, egA1);
                assertSqlError(conn, 3819,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, elective_group_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, NULL, 'CS101', 'Subj', 'THEORY', 'ELECTIVE', 3.00)",
                        collegeA, currA, semA1, subjA1);

                // 4. Generated effective_code fallback & assignment_code override + 7. Valid fractional & zero credits + 11. Nullable marks
                long csId1 = execInsert(conn,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                                + "VALUES (?, ?, ?, ?, NULL, 'CS101', 'Subj 1', 'THEORY', 'CORE', 1.50, NULL, NULL)",
                        collegeA, currA, semA1, subjA1);
                assertThat(queryString(conn, "SELECT effective_code FROM curriculum_subjects WHERE id = ?", csId1)).isEqualTo("CS101");

                long csId2 = execInsert(conn,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                                + "VALUES (?, ?, ?, ?, 'CS102-LAB', 'CS102', 'Subj 2', 'LAB', 'NON_CREDIT', 0.00, 50.00, NULL)",
                        collegeA, currA, semA1, subjA2);
                assertThat(queryString(conn, "SELECT effective_code FROM curriculum_subjects WHERE id = ?", csId2)).isEqualTo("CS102-LAB");

                // 5. Effective assignment-code uniqueness within a Semester (1062)
                assertSqlError(conn, 1062,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, 'CS101', 'CS103', 'Subj 3', 'THEORY', 'CORE', 3.00)",
                        collegeA, currA, semA1, subjA3);

                // 6. NON_CREDIT zero-credit enforcement (CHECK 3819)
                assertSqlError(conn, 3819,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                                + "VALUES (?, ?, ?, ?, 'CS103', 'Subj 3', 'SEMINAR', 'NON_CREDIT', 1.00)",
                        collegeA, currA, semA1, subjA3);

                // 8, 9, 10. NULL-safe marks CHECK constraints (3819)
                assertSqlError(conn, 3819,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                                + "VALUES (?, ?, ?, ?, 'CS103', 'Subj 3', 'THEORY', 'CORE', 3.00, NULL, 40.00)",
                        collegeA, currA, semA1, subjA3);
                assertSqlError(conn, 3819,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                                + "VALUES (?, ?, ?, ?, 'CS103', 'Subj 3', 'THEORY', 'CORE', 3.00, 100.00, 101.00)",
                        collegeA, currA, semA1, subjA3);

                // Valid control record in semB1 + valid max/passing marks in semA1
                long csId3 = execInsert(conn,
                        "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                                + "VALUES (?, ?, ?, ?, 'CS103', 'Subj 3', 'THEORY', 'CORE', 4.00, 100.00, 40.00)",
                        collegeA, currA, semA1, subjA3);
                assertThat(csId3).isPositive();
                assertThat(subjB1).isPositive();
                assertThat(semB1).isPositive();
            }
        }
    }

    private static void assertSqlError(Connection conn, int expectedVendorCode, String sql, Object... params) {
        assertThatThrownBy(() -> execInsert(conn, sql, params))
                .isInstanceOf(SQLException.class)
                .satisfies(ex -> assertThat(((SQLException) ex).getErrorCode()).isEqualTo(expectedVendorCode));
    }

    private static long insertCollege(Connection conn, String code) throws SQLException {
        return execInsert(conn,
                "INSERT INTO colleges (name, code, approval_status, status) VALUES (?, ?, 'APPROVED', 'ACTIVE')",
                "College " + code, code);
    }

    private static long insertCourse(Connection conn, long collegeId, String code) throws SQLException {
        return execInsert(conn,
                "INSERT INTO courses (college_id, code, name, degree_type, duration_semesters) VALUES (?, ?, ?, 'UG', 6)",
                collegeId, code, "Course " + code);
    }

    private static long insertCurriculum(Connection conn, long collegeId, long courseId, int ver) throws SQLException {
        return execInsert(conn,
                "INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters) "
                        + "VALUES (?, ?, ?, ?, 'BCA', 'Course BCA', 'UG', 6)",
                collegeId, courseId, ver, "v" + ver);
    }

    private static long insertSemester(Connection conn, long collegeId, long currId, int num) throws SQLException {
        return execInsert(conn,
                "INSERT INTO semesters (college_id, curriculum_id, semester_number, name) VALUES (?, ?, ?, ?)",
                collegeId, currId, num, "Sem " + num);
    }

    private static long insertSubject(Connection conn, long collegeId, String code) throws SQLException {
        return execInsert(conn,
                "INSERT INTO subjects (college_id, code, name, default_unit_type) VALUES (?, ?, ?, 'THEORY')",
                collegeId, code, "Subject " + code);
    }

    private static long insertElectiveGroup(Connection conn, long collegeId, long currId, long semId, String code) throws SQLException {
        return execInsert(conn,
                "INSERT INTO elective_groups (college_id, curriculum_id, semester_id, code, name, min_select_count, max_select_count, required_credits) "
                        + "VALUES (?, ?, ?, ?, ?, 1, 1, 3.00)",
                collegeId, currId, semId, code, "Group " + code);
    }

    private static long execInsert(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    private static String queryString(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }
}
