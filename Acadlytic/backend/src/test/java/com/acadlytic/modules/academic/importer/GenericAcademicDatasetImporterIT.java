package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.dto.AdoptCourseRequest;
import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.repository.*;
import com.acadlytic.modules.academic.service.CourseAdoptionService;
import com.acadlytic.modules.auth.entity.*;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.*;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.modules.outbox.service.EmailSender;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlyticcli.ImporterReadOnlyConfiguration;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static com.acadlytic.modules.academic.importer.SyntheticDatasetFixtures.*;

/**
 * Dedicated disposable MySQL only. Deliberately does not use the local-MySQL
 * fallback base class.
 */
@SpringBootTest(properties = { "app.scheduling.enabled=false", "app.bootstrap.super-admin.enabled=false",
        "spring.session.jdbc.initialize-schema=never" })
@ActiveProfiles("test")
@Testcontainers
@Import(GenericAcademicDatasetImporterIT.TestTrustConfiguration.class)
class GenericAcademicDatasetImporterIT {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36")
            .withDatabaseName("acadlytic_test").withUsername("acadlytic_test").withPassword("acadlytic_test_pass")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci",
                    "--default-time-zone=+00:00", "--log-bin-trust-function-creators=1");

    private static String jdbcUrl() {
        String url = MYSQL.getJdbcUrl();
        return url + (url.contains("?") ? "&" : "?") + "useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", GenericAcademicDatasetImporterIT::jdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        r.add("spring.flyway.target", () -> "15");
        r.add("app.flyway.v13.cutover-authorized", () -> "true");
        r.add("app.flyway.v13.authorized-jdbc-url", MYSQL::getJdbcUrl);
        r.add("app.flyway.v13.authorized-schema", MYSQL::getDatabaseName);
        r.add("app.flyway.v14.cutover-authorized", () -> "true");
        r.add("app.flyway.v14.authorized-jdbc-url", MYSQL::getJdbcUrl);
        r.add("app.flyway.v14.authorized-schema", MYSQL::getDatabaseName);
        r.add("app.flyway.v15.cutover-authorized", () -> "true");
        r.add("app.flyway.v15.authorized-jdbc-url", MYSQL::getJdbcUrl);
        r.add("app.flyway.v15.authorized-schema", MYSQL::getDatabaseName);
    }

    @Autowired
    GenericAcademicDatasetImporter importer;
    @Autowired
    TestTrustPolicy trust;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ApplicationContext applicationContext;
    @Autowired
    UniversityRepository universities;
    @Autowired
    CentralCourseRepository courses;
    @Autowired
    UniversityCentralCourseRepository universityCourses;
    @Autowired
    CentralCurriculumRepository curricula;
    @Autowired
    CentralSubjectRepository subjects;
    @Autowired
    CentralSemesterRepository semesters;
    @Autowired
    CentralElectiveGroupRepository groups;
    @Autowired
    CentralCurriculumSubjectRepository assignments;
    @Autowired
    CourseAdoptionService adoptionService;
    @Autowired
    CollegeRepository colleges;
    @Autowired
    UserRepository users;
    @Autowired
    CurriculumRepository localCurricula;
    @MockBean
    EmailSender emailSender;
    @TempDir
    Path temp;

    @BeforeEach
    void cleanAcademicCatalog() {
        jdbc.execute("DELETE FROM curriculum_subjects");
        jdbc.execute("DELETE FROM elective_groups");
        jdbc.execute("DELETE FROM semesters");
        jdbc.execute("DELETE FROM curricula");
        jdbc.execute("DELETE FROM subjects");
        jdbc.execute("DELETE FROM courses");
        jdbc.execute("DELETE FROM users WHERE college_id IS NOT NULL");
        jdbc.execute("DELETE FROM colleges");
        jdbc.execute("DELETE FROM central_curriculum_subjects");
        jdbc.execute("DELETE FROM central_elective_groups");
        jdbc.execute("DELETE FROM central_semesters");
        jdbc.execute("DELETE FROM central_curricula");
        jdbc.execute("DELETE FROM university_central_courses");
        jdbc.execute("DELETE FROM central_subjects");
        jdbc.execute("DELETE FROM central_courses");
        jdbc.execute("DELETE FROM universities");
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        trust.clearBlock();
    }

    @Test
    void realCliDryRunAndNormalStartupHaveNoDatabaseMutations() throws Exception {
        assertFalse(applicationContext.containsBean("academicDatasetImportCliRunner"));
        assertTrue(applicationContext.getBeansOfType(ImporterReadOnlyConfiguration.class).isEmpty());
        Path root = write(temp.resolve("cli"), full("SYN_CLI"));
        DatasetBundle bundle = new DatasetContractReader().readAndVerify(root);
        Map<String, String> before = snapshot();
        ImportReport dry = importer.importBundle(bundle, ImportMode.DRY_RUN, MYSQL.getDatabaseName(), null);
        assertTrue(dry.valid(), () -> dry.validationErrors() + " " + dry.conflicts());
        assertEquals("DRY_RUN_NO_MUTATION", dry.transactionOutcome());
        assertEquals(12, dry.plannedOperations().size());
        assertTrue(dry.actualOperations().isEmpty());
        assertEquals(before, snapshot());

        var target = importer.verifyActualDatabaseTarget(MYSQL.getDatabaseName());
        ProcessResult cli = runCli(root, target, "DRY_RUN", target.serverUuid());
        assertEquals(0, cli.exitCode(), cli.output());
        assertTrue(cli.output().contains("DRY_RUN_NO_MUTATION"), cli.output());
        assertEquals(before, snapshot(), "All table contents unchanged after actual CLI process");

        ProcessResult rejected = runCli(root, target, "EXECUTE", target.serverUuid());
        assertEquals(1, rejected.exitCode(), rejected.output());
        assertTrue(rejected.output().contains("NOT_EXECUTED"));
        ProcessResult mismatch = runCli(root, target, "DRY_RUN", UUID.randomUUID().toString());
        assertEquals(1, mismatch.exitCode(), mismatch.output());
        assertEquals(before, snapshot());
    }

    @Test
    void trustedAuthorizationFullGraphIdempotencyAndPublishedAdoptedPreservation() throws Exception {
        DatasetBundle base = full("SYN_GRAPH");
        DatasetBundle bundle = read(temp.resolve("graph"), base);
        var before = snapshot();
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), null).valid());
        var forged = new TrustedExecutionAuthorization("arbitrary", "arbitrary", bundle.datasetFingerprint(),
                MYSQL.getDatabaseName(), ImportMode.EXECUTE, Instant.now().plusSeconds(600), null, true);
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), forged).valid());
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                trust.issue(bundle, Instant.now().minusSeconds(60))).valid());
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, "wrong_schema", trust.issue(bundle)).valid());
        var wrongFp = new TrustedExecutionAuthorization("op", "ref", "wrong-fingerprint", MYSQL.getDatabaseName(),
                ImportMode.EXECUTE, Instant.now().plusSeconds(600), null, true);
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), wrongFp).valid());
        var wrongSchema = new TrustedExecutionAuthorization("op", "ref", bundle.datasetFingerprint(), "wrong_schema",
                ImportMode.EXECUTE, Instant.now().plusSeconds(600), null, true);
        assertFalse(importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), wrongSchema).valid());
        DatasetBundle notSynthetic = read(temp.resolve("real-not-approved"),
                withManifest(base, "CANONICAL_READY", false));
        assertFalse(importer
                .importBundle(notSynthetic, ImportMode.EXECUTE, MYSQL.getDatabaseName(), trust.issue(notSynthetic))
                .valid());
        assertEquals(before, snapshot());

        ImportReport executed = execute(bundle);
        assertEquals("COMMITTED", executed.transactionOutcome());
        assertEquals(12, executed.actualOperations().size());
        assertCounts(executed, OperationType.CREATE, 1, 1, 3, 1, 2, 1, 3);
        University u = universities.findByCode("SYN_GRAPH").orElseThrow();
        List<UniversityCentralCourse> uCourses = universityCourses.findAllByUniversityIdOrderByIdAsc(u.getId());
        assertEquals(1, uCourses.size());
        CentralCourse c = courses.findById(uCourses.get(0).getCentralCourseId()).orElseThrow();
        CentralCurriculum cur = curricula.findAllByCentralCourseIdOrderByVersionNumberDesc(c.getId()).get(0);
        assertEquals(CurriculumStatus.DRAFT, cur.getStatus());
        assertEquals(CentralTemplateVerificationStatus.UNVERIFIED, cur.getVerificationStatus());
        assertEquals(2, semesters.countByCentralCurriculumId(cur.getId()));
        assertEquals(1, groups.findAllByCentralCurriculumIdOrderByCentralSemesterIdAscIdAsc(cur.getId()).size());
        assertEquals(3, assignments
                .findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(cur.getId()).size());
        var afterCreate = snapshot();
        assertCounts(execute(bundle), OperationType.SKIP_IDENTICAL, 1, 1, 3, 1, 2, 1, 3);
        assertEquals(afterCreate, snapshot());

        // Explicit test setup; importer itself must never verify/publish or adopt.
        cur.setStatus(CurriculumStatus.PUBLISHED);
        cur.setVerificationStatus(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL);
        cur.setPublishedAt(Instant.now());
        curricula.saveAndFlush(cur);
        College college = new College();
        college.setName("Importer test college");
        college.setCode("COL_IMPORTER_GRAPH");
        college.setApprovalStatus(CollegeApprovalStatus.APPROVED);
        college.setStatus(CollegeStatus.ACTIVE);
        college.setPermanentlyRejected(false);
        college.setResubmissionCount(0);
        college.setActionRequiredCount(0);
        college.setUniversityId(u.getId());
        college = colleges.saveAndFlush(college);
        User owner = new User();
        owner.setCollegeId(college.getId());
        owner.setFirstName("Test");
        owner.setLastName("Owner");
        owner.setEmail("importer-owner@example.invalid");
        owner.setPasswordHash("test-only-hash");
        owner.setRole(Role.COLLEGE_OWNER);
        owner.setStatus(UserStatus.ACTIVE);
        owner.setEmailVerifiedAt(Instant.now());
        owner = users.saveAndFlush(owner);
        var principal = new AcadlyticUserPrincipal(owner.getId(), owner.getEmail(), owner.getRole(),
                owner.getCollegeId());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        var request = new MockHttpServletRequest();
        request.setRemoteAddr("127.0.0.1");
        var adopted = adoptionService.adoptCourse(new AdoptCourseRequest(c.getId(), cur.getId()), request);
        assertEquals(1, adopted.curricula().size());
        Long adoptedId = adopted.curricula().get(0).id();
        assertTrue(localCurricula.findById(adoptedId).isPresent());
        SecurityContextHolder.clearContext();
        var publishedAndAdopted = snapshot();
        assertCounts(execute(bundle), OperationType.SKIP_IDENTICAL, 1, 1, 3, 1, 2, 1, 3);
        assertEquals(publishedAndAdopted, snapshot());
        assertEquals(CurriculumStatus.PUBLISHED, curricula.findById(cur.getId()).orElseThrow().getStatus());
        assertEquals(CentralTemplateVerificationStatus.VERIFIED_OFFICIAL,
                curricula.findById(cur.getId()).orElseThrow().getVerificationStatus());
        assertTrue(localCurricula.findById(adoptedId).isPresent());

        DatasetBundle groupConflict = read(temp.resolve("group-conflict"),
                withGroupName(base, "Changed elective group"));
        ImportReport rejected = importer.importBundle(groupConflict, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                trust.issue(groupConflict));
        assertFalse(rejected.valid());
        assertEquals("CONFLICTS_DETECTED_NO_WRITES", rejected.transactionOutcome());
        assertTrue(rejected.conflicts().stream().anyMatch(x -> x.contains("elective group differs")));
        DatasetBundle creditConflict = read(temp.resolve("credit-conflict"),
                withCore(base, coreWith(base, "5.00", "100.00", "40.00")));
        rejected = importer.importBundle(creditConflict, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                trust.issue(creditConflict));
        assertFalse(rejected.valid());
        assertEquals("CONFLICTS_DETECTED_NO_WRITES", rejected.transactionOutcome());
        assertTrue(rejected.conflicts().stream().anyMatch(x -> x.contains("assignment differs")));
        assertEquals(publishedAndAdopted, snapshot());
    }

    @Test
    void incrementalReleasesMultiUniversityIsolationAndStaleDryRun() throws Exception {
        DatasetBundle base = full("SYN_INC");
        assertCounts(
                execute(read(temp.resolve("university"),
                        release(base, "UNIVERSITY_ONLY", List.of(), List.of(), List.of()))),
                OperationType.CREATE, 1, 0, 0, 0, 0, 0, 0);
        assertCounts(
                execute(read(temp.resolve("directory"),
                        release(base, "DIRECTORY_ONLY", base.courses(), List.of(), List.of()))),
                OperationType.CREATE, 0, 1, 0, 0, 0, 0, 0);
        assertCounts(
                execute(read(temp.resolve("subjects"),
                        release(base, "SUBJECT_CATALOG", List.of(), base.subjects(), List.of()))),
                OperationType.CREATE, 0, 0, 3, 0, 0, 0, 0);
        DatasetBundle incremental = read(temp.resolve("curriculum"),
                release(base, "CURRICULUM_FULL", List.of(), List.of(), base.curricula()));
        assertCounts(execute(incremental), OperationType.CREATE, 0, 0, 0, 1, 2, 1, 3);
        CurriculumFile v1 = base.curricula().get(0);
        CurriculumFile v2 = new CurriculumFile(v1.schemaVersion(), v1.universityCode(), v1.courseCode(), 2,
                v1.versionLabel(), v1.schemeLabel(), v1.academicYearRef(), v1.durationSemesters(),
                v1.syllabusSourceTitle(), v1.syllabusSourceUrl(), v1.sourceRefs(), v1.semesters());
        DatasetBundle nextVersion = read(temp.resolve("version2"),
                release(base, "CURRICULUM_FULL", List.of(), List.of(), List.of(v2)));
        assertCounts(execute(nextVersion), OperationType.CREATE, 0, 0, 0, 1, 2, 1, 3);
        ImportReport otherReport = execute(read(temp.resolve("other"), full("SYN_OTHER")));
        assertCounts(otherReport, OperationType.CREATE, 1, 0, 0, 1, 2, 1, 3);
        assertCounts(otherReport, OperationType.SKIP_IDENTICAL, 0, 1, 3, 0, 0, 0, 0);
        University a = universities.findByCode("SYN_INC").orElseThrow(),
                b = universities.findByCode("SYN_OTHER").orElseThrow();
        UniversityCentralCourse ca = universityCourses.findAllByUniversityIdOrderByIdAsc(a.getId()).get(0);
        UniversityCentralCourse cb = universityCourses.findAllByUniversityIdOrderByIdAsc(b.getId()).get(0);
        assertEquals(ca.getCentralCourseId(), cb.getCentralCourseId());
        assertNotEquals(ca.getId(), cb.getId());
        assertEquals(List.of(2, 1), curricula
                .findAllByCentralCourseIdAndUniversityIdOrderByVersionNumberDesc(ca.getCentralCourseId(), a.getId())
                .stream().map(CentralCurriculum::getVersionNumber).toList());
        for (University u : List.of(a, b)) {
            CentralCourse c = courses.findAllByUniversityId(u.getId()).get(0);
            CentralCurriculum cur = curricula.findAllByCentralCourseIdOrderByVersionNumberDesc(c.getId()).get(0);
            for (CentralCurriculumSubject row : assignments
                    .findAllByCentralCurriculumIdOrderByCentralSemesterIdAscDisplayOrderAscIdAsc(cur.getId())) {
                assertEquals(u.getId(), row.getUniversityId());
                assertTrue(subjects.findByIdAndUniversityId(row.getCentralSubjectId(), u.getId()).isPresent());
            }
        }
        // The actual V14 collation treats S and Ś as equivalent; dry-run must not plan
        // both.
        DatasetBundle collationBase = full("SYN_COLLATION");
        CoursePayload original = collationBase.courses().get(0);
        CoursePayload accentCollision = new CoursePayload("CŚ101", original.name(), original.degreeType(),
                original.courseFamily(), original.variantName(), original.offeringScope(), original.durationSemesters(),
                original.status(), original.sourceRefs());
        DatasetBundle collision = read(temp.resolve("collation"),
                release(collationBase, "DIRECTORY_ONLY", List.of(original, accentCollision), List.of(), List.of()));
        var collationReport = importer.importBundle(collision, ImportMode.DRY_RUN, MYSQL.getDatabaseName(), null);
        assertFalse(collationReport.valid());
        assertTrue(
                collationReport.validationErrors().stream()
                        .anyMatch(e -> e.contains("collides under database collation")),
                collationReport.validationErrors().toString());
        DatasetBundle staleBase = full("SYN_STALE"), stale = read(temp.resolve("stale"), staleBase);
        assertTrue(importer.importBundle(stale, ImportMode.DRY_RUN, MYSQL.getDatabaseName(), null).valid());
        DatasetBundle winner = read(temp.resolve("winner"),
                withCore(staleBase, coreWith(staleBase, "5.00", "100.00", "40.00")));
        execute(winner);
        var before = snapshot();
        ImportReport conflict = importer.importBundle(stale, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                trust.issue(stale));
        assertFalse(conflict.valid());
        assertEquals("CONFLICTS_DETECTED_NO_WRITES", conflict.transactionOutcome());
        assertEquals(before, snapshot());
    }

    @Test
    void actualPartialWritesRollbackOnInjectedPersistenceFailure() throws Exception {
        DatasetBundle bundle = read(temp.resolve("rollback"), full("SYN_ROLLBACK"));
        var before = snapshot();
        // Temporary trigger exists only in this disposable test database. It fails only
        // after
        // the new University, Course and Curriculum are visible in the current
        // transaction.
        jdbc.execute(
                """
                        CREATE TRIGGER importer_it_rollback_fixture BEFORE INSERT ON central_curriculum_subjects
                        FOR EACH ROW
                        BEGIN
                          IF EXISTS (SELECT 1 FROM universities u WHERE u.id = NEW.university_id AND u.code = 'SYN_ROLLBACK')
                             AND EXISTS (SELECT 1 FROM central_curricula c WHERE c.id = NEW.central_curriculum_id)
                             AND EXISTS (SELECT 1 FROM central_courses cc JOIN central_curricula c ON c.central_course_id=cc.id WHERE c.id=NEW.central_curriculum_id)
                          THEN SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Importer IT late persistence failure';
                          END IF;
                        END
                        """);
        try {
            ImportReport failed = importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                    trust.issue(bundle));
            assertFalse(failed.valid());
            assertEquals("ROLLED_BACK", failed.transactionOutcome());
            assertTrue(failed.validationErrors().stream().anyMatch(e -> e.contains("SQLState=45000")),
                    "The conditional trigger proves actual earlier writes: " + failed.validationErrors());
            assertTrue(failed.actualOperations().isEmpty());
            assertEquals(12, failed.plannedOperations().size());
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS importer_it_rollback_fixture");
        }
        assertEquals(before, snapshot(), "No committed partial records after rollback");
    }

    @Test
    void concurrentImportsSerializeAcrossTransactionCompletion() throws Exception {
        DatasetBundle bundle = read(temp.resolve("race"), full("SYN_RACE"));
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        trust.blockNextTransaction(entered, release);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            TrustedExecutionAuthorization auth1 = trust.issue(bundle), auth2 = trust.issue(bundle);
            Future<ImportReport> first = pool
                    .submit(() -> importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), auth1));
            assertTrue(entered.await(10, TimeUnit.SECONDS), "First import must acquire lock and enter transaction");
            assertNotNull(jdbc.queryForObject("SELECT IS_USED_LOCK('acadlytic_dataset_import')", Long.class));
            CountDownLatch secondAuthorized = new CountDownLatch(1);
            trust.observeNextOutsideTransaction(secondAuthorized);
            Future<ImportReport> second = pool
                    .submit(() -> importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(), auth2));
            assertTrue(secondAuthorized.await(3, TimeUnit.SECONDS), "Second import reaches its pre-lock authorization");
            assertFalse(second.isDone(), "Second import cannot complete while first owns the lock");
            release.countDown();
            ImportReport r1 = first.get(20, TimeUnit.SECONDS), r2 = second.get(20, TimeUnit.SECONDS);
            assertTrue(r1.valid(), r1.validationErrors().toString());
            assertCounts(r1, OperationType.CREATE, 1, 1, 3, 1, 2, 1, 3);
            if (!r2.valid()) {
                assertTrue(r2.validationErrors().stream().anyMatch(e -> e.contains("lock busy")),
                        r2.validationErrors().toString());
                assertTrue(r2.actualOperations().isEmpty());
                r2 = execute(bundle);
            }
            assertCounts(r2, OperationType.SKIP_IDENTICAL, 1, 1, 3, 1, 2, 1, 3);
            assertNull(jdbc.queryForObject("SELECT IS_USED_LOCK('acadlytic_dataset_import')", Long.class));
            University u = universities.findByCode("SYN_RACE").orElseThrow();
            assertEquals(1, universityCourses.findAllByUniversityIdOrderByIdAsc(u.getId()).size());
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
    }

    @Test
    void signedDirectoryExecutionThroughIsolatedCliAndReplayProtection() throws Exception {
        // This fixture intentionally uses the shared-directory code branch, ONLY in the
        // disposable Testcontainers DB.
        Path root = write(temp.resolve("signed-dir-release"),
                SignedDirectoryPolicyChecks.directoryFixture("SIGNED_IT"));
        DatasetBundle bundle = new DatasetContractReader().readAndVerify(root);
        var target = importer.verifyActualDatabaseTarget(MYSQL.getDatabaseName());
        ImportReport dry = importer.dryRunAgainst(bundle, target);
        assertTrue(dry.valid(), () -> dry.validationErrors() + " " + dry.conflicts());
        assertCounts(dry, OperationType.CREATE, 1, 1, 0, 0, 0, 0, 0);
        var before = snapshot();
        Path trustDir = temp.resolve("isolated-authority"), backup = temp.resolve("disposable-test-backup.sql");
        var key = SignedDirectoryPolicyChecks.createAuthority(trustDir);
        var dump = MYSQL.execInContainer("sh", "-c",
                "mysqldump --no-tablespaces --single-transaction --triggers -uacadlytic_test -pacadlytic_test_pass acadlytic_test > /tmp/signed-dir-test-backup.sql");
        assertEquals(0, dump.getExitCode(), dump.getStderr());
        MYSQL.copyFileFromContainer("/tmp/signed-dir-test-backup.sql", backup.toString());
        assertTrue(Files.size(backup) > 0);
        var grant = SignedDirectoryPolicyChecks.grant("test-grant", bundle, target, backup, dry,
                Instant.now().plusSeconds(600));
        SignedDirectoryPolicyChecks.sign(trustDir, grant, key.getPrivate());
        // Stale-plan grant is signed against the same initial CREATE plan but must fail
        // after the first commit.
        SignedDirectoryPolicyChecks.sign(trustDir, SignedDirectoryPolicyChecks.grant("stale-grant", bundle, target,
                backup, dry, Instant.now().plusSeconds(600)), key.getPrivate());
        ProcessResult committed = runCli(root, target, "EXECUTE", target.serverUuid(), trustDir, "test-grant");
        assertEquals(0, committed.exitCode(), committed.output());
        assertTrue(committed.output().contains("AUTHORIZED_SIGNED_DIRECTORY"), committed.output());
        assertTrue(committed.output().contains("COMMITTED"), committed.output());
        assertTrue(Files.isRegularFile(trustDir.resolve("receipts/test-grant.attempt.json")));
        assertTrue(Files.readString(trustDir.resolve("receipts/test-grant.outcome.json")).contains("COMMITTED"));
        var after = snapshot();
        for (String table : before.keySet()) {
            if (!Set.of("universities", "central_courses", "university_central_courses").contains(table))
                assertEquals(before.get(table), after.get(table), table);
        }
        University u = universities.findByCode("SIGNED_IT").orElseThrow();
        assertEquals(1, universityCourses.findAllByUniversityIdOrderByIdAsc(u.getId()).size());
        ProcessResult replay = runCli(root, target, "EXECUTE", target.serverUuid(), trustDir, "test-grant");
        assertEquals(1, replay.exitCode(), replay.output());
        assertTrue(replay.output().contains("NOT_EXECUTED"), replay.output());
        ProcessResult stale = runCli(root, target, "EXECUTE", target.serverUuid(), trustDir, "stale-grant");
        assertEquals(1, stale.exitCode(), stale.output());
        assertTrue(stale.output().contains("SIGNED_DRY_RUN_VERIFICATION"), stale.output());
        assertFalse(Files.exists(trustDir.resolve("receipts/stale-grant.attempt.json")));
        assertEquals(after, snapshot(), "Replay and stale plan must not mutate any table");
        var identical = importer.dryRunAgainst(bundle, target);
        assertTrue(identical.valid());
        assertCounts(identical, OperationType.SKIP_IDENTICAL, 1, 1, 0, 0, 0, 0, 0);
        // Verify university_central_courses link was created
        assertEquals(1, universityCourses.findAllByUniversityIdOrderByIdAsc(u.getId()).size());
    }

    private ImportReport execute(DatasetBundle bundle) {
        ImportReport report = importer.importBundle(bundle, ImportMode.EXECUTE, MYSQL.getDatabaseName(),
                trust.issue(bundle));
        assertTrue(report.valid(), () -> report.validationErrors() + " " + report.conflicts());
        return report;
    }

    private static void assertCounts(ImportReport report, OperationType op, int... expected) {
        List<String> entities = List.of("University", "CentralCourse", "CentralSubject", "CentralCurriculum",
                "CentralSemester", "CentralElectiveGroup", "CentralCurriculumSubject");
        for (int i = 0; i < entities.size(); i++)
            assertEquals(expected[i], report.operationsByEntity().get(entities.get(i)).get(op).intValue(),
                    entities.get(i));
    }

    /**
     * Counts and content checksums of every base table; rollback may advance
     * nontransactional AUTO_INCREMENT counters.
     */
    private Map<String, String> snapshot() {
        Map<String, String> result = new TreeMap<>();
        for (String table : jdbc.queryForList(
                "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_TYPE='BASE TABLE' ORDER BY TABLE_NAME",
                String.class)) {
            assertTrue(table.matches("[A-Za-z0-9_]+"));
            Long count = jdbc.queryForObject("SELECT COUNT(*) FROM `" + table + "`", Long.class);
            Object checksum = jdbc.queryForMap("CHECKSUM TABLE `" + table + "` EXTENDED").get("Checksum");
            assertNotNull(checksum, "Content checksum for " + table);
            result.put(table, count + ":" + checksum);
        }
        assertTrue(result.size() >= 28, "All V14 tables included");
        return result;
    }

    record ProcessResult(int exitCode, String output) {
    }

    private ProcessResult runCli(Path root, GenericAcademicDatasetImporter.VerifiedDbTarget target, String mode,
            String uuid) throws Exception {
        return runCli(root, target, mode, uuid, null, null);
    }

    private ProcessResult runCli(Path root, GenericAcademicDatasetImporter.VerifiedDbTarget target, String mode,
            String uuid, Path testTrustDir, String authorizationRef) throws Exception {
        Path argfile = Files.createTempFile(temp, "cli-", ".args"), output = Files.createTempFile(temp, "cli-", ".log");
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        List<String> args = new ArrayList<>(List.of("-cp", classpath,
                testTrustDir == null ? "com.acadlytic.AcadlyticApplication"
                        : "com.acadlytic.modules.academic.importer.SignedDirectoryCliTestMain",
                "--acadlytic.importer.enabled=true", "--acadlytic.importer.mode=" + mode,
                "--acadlytic.importer.dataset-path=" + root.toAbsolutePath(),
                "--acadlytic.importer.target-schema=" + target.schema(),
                "--acadlytic.importer.target-endpoint=" + target.endpoint(),
                "--acadlytic.importer.target-server-uuid=" + uuid));
        if (testTrustDir != null) {
            args.add(3, testTrustDir.toAbsolutePath().toString());
            args.add("--acadlytic.importer.authorization-ref=" + authorizationRef);
        }
        Files.writeString(argfile,
                String.join("\n", args.stream().map(GenericAcademicDatasetImporterIT::quoteJavaArg).toList()),
                StandardCharsets.UTF_8);
        String executable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").toString();
        ProcessBuilder process = new ProcessBuilder(executable, "@" + argfile.toAbsolutePath())
                .redirectErrorStream(true).redirectOutput(output.toFile());
        process.environment().put("ACADLYTIC_IMPORT_JDBC_URL", target.endpoint());
        process.environment().put("ACADLYTIC_IMPORT_DB_USER", MYSQL.getUsername());
        process.environment().put("ACADLYTIC_IMPORT_DB_PASSWORD", MYSQL.getPassword());
        process.environment().remove("ACADLYTIC_IMPORT_WRITE_DB_USER");
        process.environment().remove("ACADLYTIC_IMPORT_WRITE_DB_PASSWORD");
        if (testTrustDir != null) {
            process.environment().put("ACADLYTIC_IMPORT_WRITE_DB_USER", MYSQL.getUsername());
            process.environment().put("ACADLYTIC_IMPORT_WRITE_DB_PASSWORD", MYSQL.getPassword());
        }
        process.environment().put("APP_BOOTSTRAP_SUPER_ADMIN_ENABLED", "true");
        process.environment().put("APP_SCHEDULING_ENABLED", "true");
        process.environment().put("SPRING_FLYWAY_ENABLED", "true");
        Process child = process.start();
        if (!child.waitFor(120, TimeUnit.SECONDS)) {
            child.destroyForcibly();
            fail("CLI process did not exit");
        }
        return new ProcessResult(child.exitValue(), Files.readString(output));
    }

    private static String quoteJavaArg(String s) {
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /**
     * Exists only in src/test, is not component scanned, and never trusts a schema
     * name or flag alone.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class TestTrustConfiguration {
        @Bean
        TestTrustPolicy testTrustPolicy() throws Exception {
            return new TestTrustPolicy();
        }
    }

    static final class TestTrustPolicy implements ImportExecutionPolicy {
        private final String uuid;
        private final String endpoint;
        private final String containerId;
        private final Map<String, TrustedExecutionAuthorization> issued = new ConcurrentHashMap<>();
        private final Map<String, DatasetBundle> issuedBundles = new ConcurrentHashMap<>();
        private final AtomicBoolean blockOnce = new AtomicBoolean();
        private volatile CountDownLatch entered, release, outsideProbe;

        TestTrustPolicy() throws Exception {
            if (!MYSQL.isRunning())
                throw new IllegalStateException("Disposable Testcontainers instance required");
            containerId = MYSQL.getContainerId();
            try (var c = DriverManager.getConnection(jdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
                    var st = c.createStatement();
                    var rs = st.executeQuery("SELECT @@server_uuid")) {
                assertTrue(rs.next());
                uuid = rs.getString(1);
                endpoint = c.getMetaData().getURL().split("\\?", 2)[0];
            }
        }

        TrustedExecutionAuthorization issue(DatasetBundle bundle) {
            return issue(bundle, Instant.now().plusSeconds(600));
        }

        TrustedExecutionAuthorization issue(DatasetBundle bundle, Instant expiry) {
            String ref = "test-only-" + UUID.randomUUID();
            var auth = new TrustedExecutionAuthorization("isolated-test-operator", ref, bundle.datasetFingerprint(),
                    MYSQL.getDatabaseName(), ImportMode.EXECUTE, expiry, null, true);
            issued.put(ref, auth);
            issuedBundles.put(ref, bundle);
            return auth;
        }

        @Override
        public boolean isDisposableTarget(GenericAcademicDatasetImporter.VerifiedDbTarget target) {
            return MYSQL.isRunning() && containerId.equals(MYSQL.getContainerId()) && uuid.equals(target.serverUuid())
                    && endpoint.equals(target.endpoint()) && MYSQL.getDatabaseName().equals(target.schema());
        }

        @Override
        public boolean permits(DatasetBundle bundle, GenericAcademicDatasetImporter.VerifiedDbTarget target,
                TrustedExecutionAuthorization auth) {
            boolean allowed = isDisposableTarget(target) && issued.get(auth.authorizationRef()) == auth
                    && issuedBundles.get(auth.authorizationRef()) == bundle;
            if (allowed && !TransactionSynchronizationManager.isActualTransactionActive() && outsideProbe != null) {
                outsideProbe.countDown();
                outsideProbe = null;
            }
            if (allowed && TransactionSynchronizationManager.isActualTransactionActive()
                    && blockOnce.compareAndSet(true, false)) {
                entered.countDown();
                try {
                    if (!release.await(10, TimeUnit.SECONDS))
                        throw new IllegalStateException("Test synchronization timeout");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(ex);
                }
            }
            return allowed;
        }

        void blockNextTransaction(CountDownLatch entered, CountDownLatch release) {
            this.entered = entered;
            this.release = release;
            blockOnce.set(true);
        }

        void observeNextOutsideTransaction(CountDownLatch latch) {
            outsideProbe = latch;
        }

        void clearBlock() {
            outsideProbe = null;
            blockOnce.set(false);
            if (release != null)
                release.countDown();
        }
    }
}
