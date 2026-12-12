package com.acadlytic.modules.academic.importer;

import com.acadlytic.modules.academic.entity.*;
import com.acadlytic.modules.academic.importer.CanonicalDatasetModels.*;
import com.acadlytic.modules.academic.repository.*;
import com.acadlytic.modules.outbox.service.EmailSender;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "app.scheduling.enabled=false",
        "app.bootstrap.super-admin.enabled=false",
        "spring.session.jdbc.initialize-schema=never"
})
@ActiveProfiles("test")
@Testcontainers
@Import(V17ImporterCompatibilityIT.DisposableTrustConfig.class)
class V17ImporterCompatibilityIT {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4.0")
            .withDatabaseName("acadlytic_test")
            .withUsername("acadlytic_test")
            .withPassword("acadlytic_test_pass")
            .withCommand("--character-set-server=utf8mb4", "--collation-server=utf8mb4_unicode_ci",
                    "--default-time-zone=+00:00", "--log-bin-trust-function-creators=1");

    private static String jdbcUrl() {
        String url = MYSQL.getJdbcUrl();
        return url + (url.contains("?") ? "&" : "?") + "useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true";
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", V17ImporterCompatibilityIT::jdbcUrl);
        r.add("spring.datasource.username", MYSQL::getUsername);
        r.add("spring.datasource.password", MYSQL::getPassword);
        r.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
        r.add("spring.flyway.target", () -> "17");
        for (String v : List.of("v13", "v14", "v15", "v16", "v17")) {
            r.add("app.flyway." + v + ".cutover-authorized", () -> "true");
            r.add("app.flyway." + v + ".authorized-jdbc-url", MYSQL::getJdbcUrl);
            r.add("app.flyway." + v + ".authorized-schema", MYSQL::getDatabaseName);
        }
    }

    @TestConfiguration
    static class DisposableTrustConfig {
        volatile ImportExecutionPolicy delegate;

        @Bean
        ImportExecutionPolicy testExecutionPolicy() {
            return new ImportExecutionPolicy() {
                @Override
                public boolean isDisposableTarget(GenericAcademicDatasetImporter.VerifiedDbTarget target) {
                    return delegate != null && delegate.isDisposableTarget(target);
                }
                @Override
                public boolean permitsSharedTarget(GenericAcademicDatasetImporter.VerifiedDbTarget target) {
                    return delegate != null && delegate.permitsSharedTarget(target);
                }
                @Override
                public boolean permitsPlan(DatasetBundle bundle, GenericAcademicDatasetImporter.VerifiedDbTarget target,
                        TrustedExecutionAuthorization auth, List<OperationDetail> plan) {
                    return delegate != null && delegate.permitsPlan(bundle, target, auth, plan);
                }
                @Override
                public boolean permits(DatasetBundle bundle, GenericAcademicDatasetImporter.VerifiedDbTarget target,
                        TrustedExecutionAuthorization auth) {
                    return delegate != null && delegate.permits(bundle, target, auth);
                }
            };
        }
    }

    @Autowired GenericAcademicDatasetImporter importer;
    @Autowired UniversityRepository universities;
    @Autowired CentralCourseRepository centralCourses;
    @Autowired UniversityCentralCourseRepository universityCentralCourses;
    @Autowired CentralSubjectRepository centralSubjects;
    @Autowired CentralCurriculumRepository centralCurricula;
    @Autowired CentralSemesterRepository centralSemesters;
    @Autowired CentralElectiveGroupRepository centralElectiveGroups;
    @Autowired CentralCurriculumSubjectRepository centralCurriculumSubjects;
    @Autowired DisposableTrustConfig trustConfig;
    @MockBean EmailSender emailSender;

    @Test
    void verifiesV17TargetDryRunsMscCsPilotAndExecutesOnDisposableV17(@TempDir Path tempDir) throws Exception {
        var target = importer.verifyActualDatabaseTarget("acadlytic_test");
        assertEquals("acadlytic_test", target.schema());
        assertTrue(target.version().startsWith("8.4"));
        assertNotNull(target.migrationFingerprint());

        University ou = new University();
        ou.setCode("OU");
        ou.setName("Osmania University");
        ou.setShortName("OU");
        ou.setLocation("Hyderabad, Telangana, India");
        ou.setUniversityType(UniversityType.STATE);
        ou.setStatus(AcademicRecordStatus.ACTIVE);
        ou = universities.save(ou);

        CentralCourse mscCs = new CentralCourse();
        mscCs.setUniversityId(null);
        mscCs.setCode("MSC-CS");
        mscCs.setName("Master of Science (Computer Science)");
        mscCs.setDegreeType(CourseDegreeType.PG);
        mscCs.setCourseFamily("M.SC.");
        mscCs.setVariantName("Computer Science");
        mscCs.setOfferingScope(CentralCourseOfferingScope.AFFILIATED_COLLEGE);
        mscCs.setDurationSemesters(4);
        mscCs.setStatus(AcademicRecordStatus.ACTIVE);
        mscCs = centralCourses.save(mscCs);

        UniversityCentralCourse ucc = new UniversityCentralCourse();
        ucc.setUniversityId(ou.getId());
        ucc.setCentralCourseId(mscCs.getId());
        ucc.setSourceCourseCode("OU-MSC-CS");
        ucc.setStatus(AcademicRecordStatus.ACTIVE);
        universityCentralCourses.save(ucc);

        Path repoRoot = Path.of("").toAbsolutePath().getFileName().toString().equals("backend")
                ? Path.of("").toAbsolutePath().getParent()
                : Path.of("").toAbsolutePath();
        Path pkg = repoRoot.resolve("datasets/research-staging/Acadlytic_MVP_Academic_Defaults_v1.1");
        Path pilotDir = tempDir.resolve("pilot-msc-cs");
        runPrepareRelease(pkg, pilotDir, List.of("--course", "OU-MSC-CS", "--dataset-id", "OU-MVP-MSC-CS-PILOT-TEST"));

        DatasetBundle pilotBundle = new DatasetContractReader().readAndVerify(pilotDir);
        ImportReport dry = importer.dryRunAgainst(pilotBundle, target);
        assertTrue(dry.valid(), () -> "Dry-run errors: " + dry.validationErrors() + " conflicts: " + dry.conflicts());
        assertEquals("DRY_RUN_NO_MUTATION", dry.transactionOutcome());
        assertEquals(0, dry.actualOperations().size());
        assertEquals(1, dry.operationsByEntity().get("University").get(OperationType.SKIP_IDENTICAL));
        assertEquals(38, dry.operationsByEntity().get("CentralSubject").get(OperationType.CREATE));
        assertEquals(1, dry.operationsByEntity().get("CentralCurriculum").get(OperationType.CREATE));
        assertEquals(4, dry.operationsByEntity().get("CentralSemester").get(OperationType.CREATE));
        assertEquals(3, dry.operationsByEntity().get("CentralElectiveGroup").get(OperationType.CREATE));
        assertEquals(38, dry.operationsByEntity().get("CentralCurriculumSubject").get(OperationType.CREATE));
        assertEquals(0, centralSubjects.count());
        assertEquals(0, centralCurricula.count());

        // SignedDirectoryExecutionPolicy verification on disposable V17 target (not shared DB)
        Path trustRoot = tempDir.resolve("trust");
        Path backup = tempDir.resolve("disposable-backup.sql");
        Files.writeString(backup, "-- disposable V17 test backup\n");
        var keyPair = SignedDirectoryPolicyChecks.createAuthority(trustRoot);
        var grant = SignedDirectoryPolicyChecks.grant("msc-cs-pilot", pilotBundle, target, backup, dry, Instant.now().plusSeconds(600));
        SignedDirectoryPolicyChecks.sign(trustRoot, grant, keyPair.getPrivate());
        var policy = SignedDirectoryExecutionPolicy.load(trustRoot, "msc-cs-pilot");
        policy.reserveAttempt(pilotBundle, target, dry);
        assertTrue(policy.permitsPlan(pilotBundle, target, policy.authorization(), dry.plannedOperations()));
        assertFalse(policy.permitsPlan(pilotBundle, target, policy.authorization(),
                List.of(new OperationDetail("CentralCourse", "OU/MSC-CS", OperationType.CREATE, "CREATE"))));

        // Authorized execution on disposable V17 MySQL 8.4.0 via actual SignedDirectoryExecutionPolicy
        trustConfig.delegate = policy;
        ImportReport exec = importer.executeAgainst(pilotBundle, target, policy.authorization());
        assertTrue(exec.valid(), () -> "Execution errors: " + exec.validationErrors() + " conflicts: " + exec.conflicts());
        assertEquals("COMMITTED", exec.transactionOutcome());
        assertEquals(38, centralSubjects.count());
        assertEquals(1, centralCurricula.count());
        assertEquals(4, centralSemesters.count());
        assertEquals(3, centralElectiveGroups.count());
        assertEquals(38, centralCurriculumSubjects.count());
        CentralCurriculum savedCur = centralCurricula.findAll().get(0);
        assertEquals(CurriculumStatus.DRAFT, savedCur.getStatus());
        assertEquals(CentralTemplateVerificationStatus.UNVERIFIED, savedCur.getVerificationStatus());

        // Idempotency re-run check
        ImportReport rerunDry = importer.dryRunAgainst(pilotBundle, target);
        assertTrue(rerunDry.valid());
        assertEquals(38, rerunDry.operationsByEntity().get("CentralSubject").get(OperationType.SKIP_IDENTICAL));
        assertEquals(1, rerunDry.operationsByEntity().get("CentralCurriculum").get(OperationType.SKIP_IDENTICAL));
        assertEquals(38, rerunDry.operationsByEntity().get("CentralCurriculumSubject").get(OperationType.SKIP_IDENTICAL));

        // Zero unintended modifications to existing Course directory records
        assertEquals(1, centralCourses.count());
        assertEquals(1, universityCentralCourses.count());
        assertEquals("MSC-CS", centralCourses.findById(mscCs.getId()).orElseThrow().getCode());
    }

    private static void runPrepareRelease(Path pkg, Path outDir, List<String> extraArgs) throws Exception {
        List<String> cmd = new java.util.ArrayList<>();
        cmd.add("python");
        cmd.add(pkg.resolve("prepare_release.py").toString());
        cmd.addAll(extraArgs);
        cmd.add("--certification-ref");
        cmd.add("TEST-ONLY-V17-CHECK");
        cmd.add("--reviewed-reference-defaults");
        cmd.add("--out");
        cmd.add(outDir.toString());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(pkg.toFile());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes());
        assertEquals(0, p.waitFor(), () -> "prepare_release.py failed: " + out);
    }
}
