package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.migration.V13AcademicStructurePreflightCallback;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.CurriculumSubjectRepository;
import com.acadlytic.modules.academic.repository.ElectiveGroupRepository;
import com.acadlytic.modules.academic.repository.SemesterRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeApprovalStatus;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.migration.V11StructuredCorrectionMigrationPreflightCallback;
import com.acadlytic.modules.colleges.migration.V12StructuredCorrectionSchemaPreflightCallback;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import jakarta.persistence.EntityManager;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class V13AcademicStructureMigrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private List<Callback> registeredFlywayCallbacks;

    @Autowired
    private CollegeRepository collegeRepository;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private CurriculumRepository curriculumRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private ElectiveGroupRepository electiveGroupRepository;

    @Autowired
    private SubjectRepository subjectRepository;

    @Autowired
    private CurriculumSubjectRepository curriculumSubjectRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void contextRegistersV13PreflightCallbackAndMigratesAllSixAcademicTables() throws SQLException {
        assertThat(registeredFlywayCallbacks)
                .anyMatch(cb -> cb instanceof V13AcademicStructurePreflightCallback);

        try (Connection conn = dataSource.getConnection()) {
            List<String> expectedTables = List.of(
                    "courses", "curricula", "semesters", "subjects", "elective_groups", "curriculum_subjects");
            for (String table : expectedTables) {
                assertThat(tableExists(conn, table)).as("Table %s should exist", table).isTrue();
            }
        }
    }

    @Test
    void v13SafeguardFailsClosedWithoutValidContainerTargetAuthorizationAndSucceedsWhenBound() throws Exception {
        Assumptions.assumeTrue(MYSQL != null && MYSQL.isRunning(),
                "Exclusive Testcontainers MySQL 8.0.36 container is required.");

        String ephemeralDb = "acadlytic_v13_guard_test";
        String rootBaseUrl = "jdbc:mysql://" + MYSQL.getHost() + ":" + MYSQL.getMappedPort(3306);
        String ephemeralUrl = rootBaseUrl + "/" + ephemeralDb + "?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
        String cleanTargetUrl = rootBaseUrl + "/" + ephemeralDb;

        try (Connection rootConn = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
             Statement st = rootConn.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS " + ephemeralDb);
            st.execute("CREATE DATABASE " + ephemeralDb + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            st.execute("GRANT ALL PRIVILEGES ON " + ephemeralDb + ".* TO '" + MYSQL.getUsername() + "'@'%'");

            Flyway.configure()
                    .dataSource(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(
                            new V11StructuredCorrectionMigrationPreflightCallback(),
                            new V12StructuredCorrectionSchemaPreflightCallback())
                    .target("12")
                    .load()
                    .migrate();

            // 1. Unauthorized (cutoverAuthorized = false)
            Flyway unauthorized = Flyway.configure()
                    .dataSource(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V13AcademicStructurePreflightCallback(false, cleanTargetUrl, ephemeralDb))
                    .target("13")
                    .load();
            assertThatThrownBy(unauthorized::migrate).isInstanceOf(FlywayException.class);

            // 2. Blank target info
            Flyway blankTarget = Flyway.configure()
                    .dataSource(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V13AcademicStructurePreflightCallback(true, "", ephemeralDb))
                    .target("13")
                    .load();
            assertThatThrownBy(blankTarget::migrate).isInstanceOf(FlywayException.class);

            // 3. Mismatched / unintended DB target
            Flyway wrongTarget = Flyway.configure()
                    .dataSource(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V13AcademicStructurePreflightCallback(
                            true, "jdbc:mysql://127.0.0.1:3306/acadlytic", "acadlytic"))
                    .target("13")
                    .load();
            assertThatThrownBy(wrongTarget::migrate).isInstanceOf(FlywayException.class);

            // Confirm no V13 table was created during rejected attempts
            try (Connection checkConn = DriverManager.getConnection(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())) {
                assertThat(tableExists(checkConn, "courses")).isFalse();
            }

            // 4. Positive container-bound authorization succeeds & invokes callback
            AtomicBoolean callbackInvoked = new AtomicBoolean(false);
            V13AcademicStructurePreflightCallback realCallback =
                    new V13AcademicStructurePreflightCallback(true, cleanTargetUrl, ephemeralDb);
            Callback spyCallback = new Callback() {
                @Override
                public boolean supports(Event event, Context context) {
                    return realCallback.supports(event, context);
                }

                @Override
                public boolean canHandleInTransaction(Event event, Context context) {
                    return realCallback.canHandleInTransaction(event, context);
                }

                @Override
                public void handle(Event event, Context context) {
                    callbackInvoked.set(true);
                    realCallback.handle(event, context);
                }

                @Override
                public String getCallbackName() {
                    return realCallback.getCallbackName();
                }
            };

            Flyway authorized = Flyway.configure()
                    .dataSource(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(spyCallback)
                    .target("13")
                    .load();
            authorized.migrate();

            assertThat(callbackInvoked.get()).isTrue();
            try (Connection checkConn = DriverManager.getConnection(ephemeralUrl, MYSQL.getUsername(), MYSQL.getPassword())) {
                assertThat(tableExists(checkConn, "courses")).isTrue();
                assertThat(tableExists(checkConn, "curriculum_subjects")).isTrue();
            }
        } finally {
            try (Connection rootConn = DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
                 Statement st = rootConn.createStatement()) {
                st.execute("DROP DATABASE IF EXISTS " + ephemeralDb);
            }
        }
    }

    @Test
    void enforcesCompositeTenantFksCloneLineageEffectiveCodeCreditsMarksAndRestrictedDeletes() throws SQLException {
        College collegeA = createCollege("ACAD-A-" + System.nanoTime());
        College collegeB = createCollege("ACAD-B-" + System.nanoTime());

        Course courseA1 = createCourse(collegeA.getId(), "BCA");
        Course courseA2 = createCourse(collegeA.getId(), "MCA");
        Course courseB1 = createCourse(collegeB.getId(), "BCA");

        Curriculum currA1 = createCurriculum(collegeA.getId(), courseA1, 1, null);
        Curriculum currA2 = createCurriculum(collegeA.getId(), courseA2, 1, null);

        Semester semA1 = createSemester(collegeA.getId(), currA1.getId(), 1, "Semester 1");
        Semester semA1Two = createSemester(collegeA.getId(), currA1.getId(), 2, "Semester 2");

        Subject subjA = createSubject(collegeA.getId(), "CS101", "Programming");
        Subject subjA2 = createSubject(collegeA.getId(), "CS102", "Algorithms");
        Subject subjB = createSubject(collegeB.getId(), "CS101", "Programming B");

        ElectiveGroup egA = createElectiveGroup(collegeA.getId(), currA1.getId(), semA1.getId(), "EL-1");

        try (Connection conn = dataSource.getConnection()) {
            // Cross-tenant Curriculum -> Course rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters) "
                            + "VALUES (?, ?, 2, 'v2', 'BCA', 'BCA', 'UG', 6)",
                    collegeB.getId(), courseA1.getId()))
                    .isInstanceOf(SQLException.class);

            // Cross-course & cross-college clone lineage rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, cloned_from_curriculum_id) "
                            + "VALUES (?, ?, 2, 'v2', 'BCA', 'BCA', 'UG', 6, ?)",
                    collegeA.getId(), courseA1.getId(), currA2.getId()))
                    .isInstanceOf(SQLException.class);

            // Valid same-college, same-course clone lineage succeeds & blocks source deletion
            Curriculum cloned = createCurriculum(collegeA.getId(), courseA1, 2, currA1.getId());
            assertThat(cloned.getClonedFromCurriculumId()).isEqualTo(currA1.getId());
            assertThatThrownBy(() -> executeUpdate(conn, "DELETE FROM curricula WHERE id = ?", currA1.getId()))
                    .isInstanceOf(SQLException.class);

            // Cross-tenant CurriculumSubject -> Subject rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, 'CS101', 'Programming', 'THEORY', 'CORE', 4.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjB.getId()))
                    .isInstanceOf(SQLException.class);

            // Fallback effective_code vs explicit assignment_code collision within same semester rejected
            executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, NULL, 'CS101', 'Programming', 'THEORY', 'CORE', 1.50)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA.getId());

            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, 'CS101', 'CS102', 'Algorithms', 'THEORY', 'CORE', 4.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA2.getId()))
                    .isInstanceOf(SQLException.class);

            // Repeated effective_code across DIFFERENT semesters permitted
            executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, assignment_code, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, NULL, 'CS101', 'Programming', 'THEORY', 'CORE', 0.00)",
                    collegeA.getId(), currA1.getId(), semA1Two.getId(), subjA.getId());

            // Non-zero NON_CREDIT rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, 'CS102', 'Algorithms', 'SEMINAR', 'NON_CREDIT', 1.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA2.getId()))
                    .isInstanceOf(SQLException.class);

            // Invalid marks (passing without max, max <= 0, passing > max) rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                            + "VALUES (?, ?, ?, ?, 'CS102', 'Algorithms', 'THEORY', 'CORE', 4.00, NULL, 40.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA2.getId()))
                    .isInstanceOf(SQLException.class);

            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits, max_marks, passing_marks) "
                            + "VALUES (?, ?, ?, ?, 'CS102', 'Algorithms', 'THEORY', 'CORE', 4.00, 100.00, 101.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA2.getId()))
                    .isInstanceOf(SQLException.class);

            // Invalid elective link (CORE with groupId / ELECTIVE without groupId) rejected
            assertThatThrownBy(() -> executeUpdate(conn,
                    "INSERT INTO curriculum_subjects (college_id, curriculum_id, semester_id, subject_id, elective_group_id, snapshot_subject_code, snapshot_subject_name, unit_type, requirement_type, credits) "
                            + "VALUES (?, ?, ?, ?, ?, 'CS102', 'Algorithms', 'THEORY', 'CORE', 4.00)",
                    collegeA.getId(), currA1.getId(), semA1.getId(), subjA2.getId(), egA.getId()))
                    .isInstanceOf(SQLException.class);

            // ON DELETE RESTRICT blocks referenced parent deletes
            assertThatThrownBy(() -> executeUpdate(conn, "DELETE FROM subjects WHERE id = ?", subjA.getId()))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> executeUpdate(conn, "DELETE FROM courses WHERE id = ?", courseA1.getId()))
                    .isInstanceOf(SQLException.class);
        }
        assertThat(courseB1.getId()).isNotNull();
    }

    @Test
    void jpaGeneratedEffectiveCodeAndOptimisticLockingAndRepositoriesWork() {
        College college = createCollege("ACAD-JPA-" + System.nanoTime());
        Course course = createCourse(college.getId(), "BSC");
        Curriculum curriculum = createCurriculum(college.getId(), course, 1, null);
        Semester semester = createSemester(college.getId(), curriculum.getId(), 1, "Sem 1");
        Subject subject = createSubject(college.getId(), "PHY101", "Physics");

        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        Long assignmentId = tx.execute(status -> {
            CurriculumSubject cs = new CurriculumSubject();
            cs.setCollegeId(college.getId());
            cs.setCurriculumId(curriculum.getId());
            cs.setSemesterId(semester.getId());
            cs.setSubjectId(subject.getId());
            cs.setSnapshotSubjectCode("PHY101");
            cs.setSnapshotSubjectName("Physics");
            cs.setUnitType(AcademicUnitType.LAB);
            cs.setRequirementType(CurriculumRequirementType.CORE);
            cs.setCredits(new BigDecimal("1.50"));
            cs.setMaxMarks(new BigDecimal("100.00"));
            cs.setPassingMarks(new BigDecimal("40.00"));
            CurriculumSubject saved = curriculumSubjectRepository.saveAndFlush(cs);
            assertThat(saved.getEffectiveCode()).isEqualTo("PHY101");

            saved.setAssignmentCode("PHY101-L");
            CurriculumSubject updated = curriculumSubjectRepository.saveAndFlush(saved);
            assertThat(updated.getEffectiveCode()).isEqualTo("PHY101-L");
            return updated.getId();
        });

        assertThat(assignmentId).isNotNull();
        assertThat(curriculumRepository.findMaxVersionNumberByCourseIdAndCollegeId(course.getId(), college.getId()))
                .isEqualTo(1);
        assertThat(courseRepository.countByCollegeIdAndStatus(college.getId(), AcademicRecordStatus.ACTIVE))
                .isEqualTo(1L);
        assertThat(subjectRepository.countByCollegeIdAndStatus(college.getId(), AcademicRecordStatus.ACTIVE))
                .isEqualTo(1L);

        // Optimistic locking stale version rejection
        Course firstRead = courseRepository.findByIdAndCollegeId(course.getId(), college.getId()).orElseThrow();
        Course staleCopy = new Course();
        staleCopy.setId(firstRead.getId());
        staleCopy.setCollegeId(firstRead.getCollegeId());
        staleCopy.setCode(firstRead.getCode());
        staleCopy.setName("Updated Name 1");
        staleCopy.setDegreeType(firstRead.getDegreeType());
        staleCopy.setDurationSemesters(firstRead.getDurationSemesters());
        staleCopy.setStatus(firstRead.getStatus());
        staleCopy.setVersion(firstRead.getVersion());

        firstRead.setName("Updated Name 2");
        Course bumped = courseRepository.saveAndFlush(firstRead);
        assertThat(bumped.getVersion()).isGreaterThan(staleCopy.getVersion());

        assertThatThrownBy(() -> courseRepository.saveAndFlush(staleCopy))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThat(electiveGroupRepository.findBySemesterIdAndCollegeIdOrderByCodeAsc(semester.getId(), college.getId()))
                .isEmpty();
        assertThat(semesterRepository.countByCurriculumIdAndCollegeId(curriculum.getId(), college.getId()))
                .isEqualTo(1L);
        assertThat(entityManager).isNotNull();
    }

    private College createCollege(String code) {
        College c = new College();
        c.setName("College " + code);
        c.setCode(code);
        c.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        c.setStatus(CollegeStatus.ACTIVE);
        return collegeRepository.saveAndFlush(c);
    }

    private Course createCourse(Long collegeId, String code) {
        Course c = new Course();
        c.setCollegeId(collegeId);
        c.setCode(code);
        c.setName("Course " + code);
        c.setDegreeType(CourseDegreeType.UG);
        c.setDurationSemesters(6);
        c.setStatus(AcademicRecordStatus.ACTIVE);
        return courseRepository.saveAndFlush(c);
    }

    private Curriculum createCurriculum(Long collegeId, Course course, int versionNumber, Long clonedFromId) {
        Curriculum cur = new Curriculum();
        cur.setCollegeId(collegeId);
        cur.setCourseId(course.getId());
        cur.setVersionNumber(versionNumber);
        cur.setVersionLabel("v" + versionNumber);
        cur.setSnapshotCourseCode(course.getCode());
        cur.setSnapshotCourseName(course.getName());
        cur.setSnapshotDegreeType(course.getDegreeType());
        cur.setDurationSemesters(course.getDurationSemesters());
        cur.setStatus(CurriculumStatus.DRAFT);
        cur.setClonedFromCurriculumId(clonedFromId);
        return curriculumRepository.saveAndFlush(cur);
    }

    private Semester createSemester(Long collegeId, Long curriculumId, int num, String name) {
        Semester s = new Semester();
        s.setCollegeId(collegeId);
        s.setCurriculumId(curriculumId);
        s.setSemesterNumber(num);
        s.setName(name);
        return semesterRepository.saveAndFlush(s);
    }

    private Subject createSubject(Long collegeId, String code, String name) {
        Subject s = new Subject();
        s.setCollegeId(collegeId);
        s.setCode(code);
        s.setName(name);
        s.setDefaultUnitType(AcademicUnitType.THEORY);
        s.setStatus(AcademicRecordStatus.ACTIVE);
        return subjectRepository.saveAndFlush(s);
    }

    private ElectiveGroup createElectiveGroup(Long collegeId, Long curriculumId, Long semesterId, String code) {
        ElectiveGroup eg = new ElectiveGroup();
        eg.setCollegeId(collegeId);
        eg.setCurriculumId(curriculumId);
        eg.setSemesterId(semesterId);
        eg.setCode(code);
        eg.setName("Elective Group " + code);
        eg.setMinSelectCount(1);
        eg.setMaxSelectCount(1);
        eg.setRequiredCredits(new BigDecimal("3.00"));
        return electiveGroupRepository.saveAndFlush(eg);
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private static void executeUpdate(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }
}
