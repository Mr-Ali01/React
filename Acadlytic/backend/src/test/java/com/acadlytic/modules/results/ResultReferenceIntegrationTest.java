package com.acadlytic.modules.results;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.*;
import com.acadlytic.modules.results.repository.ResultReferenceRepository;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.acadlytic.security.SecurityContextService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;

import java.sql.Connection;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultReferenceIntegrationTest {
    private static final LocalDate START = LocalDate.of(2025, 7, 1);
    private static final LocalDate EXAM = LocalDate.of(2026, 8, 1);
    private static final String EVIDENCE = "Isolated fixture, source reference 1";
    private MySQLContainer<?> container;
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private JdbcTemplate jdbc;
    private ResultReferenceService service;
    private AcadlyticUserPrincipal principal;
    private College college;
    private TransactionTemplate transaction;
    private long run;
    private final String localSuffix = Long.toUnsignedString(System.nanoTime(), 36);

    @BeforeAll
    void openIsolatedDatabase() {
        String localDataDir = System.getProperty("result.test.isolated-datadir");
        if (localDataDir == null) {
            container = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_71_upgrade")
                    .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1");
            container.start();
            upgraded = new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword());
            // The configured Testcontainers user owns only its database. A separate fresh-container test
            // migrates the same versions in a single Flyway call using its own isolated schema.
        } else {
            upgraded = local("upgrade", localDataDir);
        }
        jdbc = new JdbcTemplate(upgraded);
        migrate(upgraded, "17");
        seedV17();
        migrate(upgraded, "18");
        if (localDataDir != null) {
            fresh = local("fresh", localDataDir);
            migrate(fresh, "18");
            assertThat(new JdbcTemplate(fresh).queryForObject("SELECT COUNT(*) FROM result_authority", Long.class))
                    .isZero();
            validateHibernate(fresh);
        }
        transaction = new TransactionTemplate(new DataSourceTransactionManager(upgraded));
        transaction.setIsolationLevelName("ISOLATION_READ_COMMITTED");
    }

    private DriverManagerDataSource local(String schema, String directory) {
        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        String schemaName = "acadlytic_71_" + schema + "_" + localSuffix;
        JdbcTemplate local = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(local.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        assertThat(local.queryForObject("SELECT @@datadir", String.class).replace('\\', '/'))
                .isEqualTo(directory.replace('\\', '/') + "/");
        local.execute("CREATE DATABASE " + schemaName);
        return new DriverManagerDataSource(endpoint + schemaName + "?sslMode=DISABLED", "root", "");
    }

    private static void migrate(DriverManagerDataSource source, String target) {
        Flyway.configure().dataSource(source).locations("classpath:db/migration").target(target).load().migrate();
    }

    @AfterAll
    void close() {
        if (container != null) {
            container.stop();
        }
    }

    private static void validateHibernate(DriverManagerDataSource database) {
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(database);
        factory.setPackagesToScan("com.acadlytic.modules");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "validate"));
        factory.afterPropertiesSet();
        factory.destroy();
    }

    @BeforeEach
    void wireService() {
        AcademicTenantSupport tenant = mock(AcademicTenantSupport.class);
        SecurityContextService security = mock(SecurityContextService.class);
        principal = mock(AcadlyticUserPrincipal.class);
        college = new College();
        college.setId(1L);
        when(security.requireCurrentPrincipal()).thenReturn(principal);
        when(principal.getRole()).thenReturn(Role.COLLEGE_OWNER);
        when(tenant.requireEligibleCollegeForRead()).thenAnswer(call -> {
            if (principal.getRole() == Role.SUPER_ADMIN) {
                throw new AppException("ACCESS_DENIED", "No operational tenant role.",
                        org.springframework.http.HttpStatus.FORBIDDEN);
            }
            return college;
        });
        when(tenant.requireLockedEligibleCollege()).thenAnswer(call -> {
            tenant.requireEligibleCollegeForRead();
            jdbc.queryForObject("SELECT id FROM colleges WHERE id=? FOR UPDATE", Long.class, college.getId());
            return college;
        });
        service = new ResultReferenceService(new ResultReferenceRepository(new NamedParameterJdbcTemplate(upgraded)),
                tenant, security);
        run++;
    }

    @Test
    void upgradeValidatesExistingSchemaAndPreservesV17Records() {
        validateHibernate(upgraded);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM information_schema.tables
                 WHERE table_schema=DATABASE() AND LEFT(table_name, 7)='result_'
                """, Long.class)).isEqualTo(7);
        assertThat(jdbc.queryForObject("SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE success",
                Long.class)).isEqualTo(18);
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0001");
        assertThat(jdbc.queryForObject("SELECT status FROM student_semester_enrollments WHERE id=1", String.class))
                .isEqualTo("PROMOTED");
        assertThat(jdbc.queryForObject("SELECT snapshot_subject_code FROM student_subject_allocations WHERE id=1",
                String.class)).isEqualTo("HIST");
    }

    @Test
    void freshMigrationAppliesAllVersionsTogether() {
        if (container == null) {
            assertThat(new JdbcTemplate(fresh).queryForObject(
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE success AND version IS NOT NULL", Long.class))
                    .isEqualTo(18);
            return;
        }
        try (MySQLContainer<?> fresh = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_71_fresh")
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1")) {
            fresh.start();
            DriverManagerDataSource source = new DriverManagerDataSource(fresh.getJdbcUrl(), fresh.getUsername(),
                    fresh.getPassword());
            migrate(source, "18");
            validateHibernate(source);
            assertThat(new JdbcTemplate(source).queryForObject("SELECT COUNT(*) FROM result_authority", Long.class))
                    .isZero();
        }
    }

    @Test
    void independentScopeDoesNotInferAffiliationAndRejectsOverlap() {
        LocalDate day = START.plusDays(run);
        assertThat(service.resolve(new ScopeRequest(1L, 1L, 1L, 1L, day, null,
                null, null, null, null)).status()).isEqualTo("AUTHORITY_UNRESOLVED");
        long regulation = regulation();
        transaction.executeWithoutResult(tx -> service.createScope(new AuthorityScope(regulation, 1L, 1L, 1L,
                1L, day, day, null, null, EVIDENCE), null));
        assertThat(service.resolve(new ScopeRequest(1L, null, 1L, 1L, day, null,
                null, null, null, null)).regulationId()).isEqualTo(regulation);
        assertThatThrownBy(() -> transaction.execute(tx -> service.createScope(new AuthorityScope(regulation, 1L,
                null, null, null, day, day, null, null, EVIDENCE), null)))
                .isInstanceOf(AppException.class).hasMessageContaining("overlaps");
    }

    @Test
    void ownerOnlyGovernanceAndCrossTenantReferences() {
        long regulation = regulation();
        when(principal.getRole()).thenReturn(Role.COLLEGE_ADMIN);
        assertThatThrownBy(() -> service.createScope(new AuthorityScope(regulation, 1L, 1L, 1L, 1L, START,
                START, null, null, EVIDENCE), null)).isInstanceOf(AppException.class).hasMessageContaining("Owner");
        when(principal.getRole()).thenReturn(Role.COLLEGE_OWNER);
        college.setId(2L);
        assertThatThrownBy(() -> transaction.execute(tx -> service.createScope(new AuthorityScope(regulation, 1L,
                1L, 1L, 1L, START, START, null, null, EVIDENCE), null)))
                .isInstanceOf(AppException.class).hasMessageContaining("not found");
        when(principal.getRole()).thenReturn(Role.SUPER_ADMIN);
        assertThatThrownBy(() -> transaction.execute(tx -> service.createExam(new ExamContext(1L, 1L, 2L,
                "DENIED", ExamKind.BACKLOG, EXAM, EVIDENCE), null))).isInstanceOf(AppException.class);
    }

    @Test
    void supplementalReleaseAliasAndHistoricalDirectionalResolution() {
        long regulation = regulation();
        LocalDate day = EXAM.plusDays(run);
        long scope = id(transaction.execute(tx -> service.createScope(new AuthorityScope(regulation, 1L, null,
                1L, 2L, day, day, null, null, EVIDENCE), null)));
        long authority = jdbc.queryForObject("SELECT authority_id FROM result_regulation WHERE id=?", Long.class, regulation);
        when(principal.getRole()).thenReturn(Role.COLLEGE_ADMIN);
        long exam = id(transaction.execute(tx -> service.createExam(new ExamContext(1L, 1L, 2L, "SUPP-" + run,
                ExamKind.SUPPLEMENTARY, day, EVIDENCE), null)));
        long partial = id(transaction.execute(tx -> service.createRelease(exam,
                new PublicationRelease(null, "P1", day, CoverageKind.PARTIAL, "One verified subject", EVIDENCE), null)));
        assertThat(transaction.<Map<String, Object>>execute(tx -> service.createRelease(exam, new PublicationRelease(partial, "P2",
                day.plusDays(1), CoverageKind.PARTIAL, "Second publication", EVIDENCE), null)))
                .containsEntry("previousReleaseId", partial);
        assertThat(service.enrollmentOptions(exam, "0001", 0, 20).totalElements()).isEqualTo(1);
        when(principal.getRole()).thenReturn(Role.COLLEGE_OWNER);
        assertThat(transaction.<Map<String, Object>>execute(tx -> service.createIdentifier(new ExternalIdentifier(authority, 1L, exam, "PRN",
                "0000042", true, day, day, null, null, EVIDENCE), null))).containsEntry("originalValue", "0000042");
        assertThatThrownBy(() -> transaction.execute(tx -> service.createIdentifier(new ExternalIdentifier(authority, 2L,
                null, "PRN", "0000042", false, day, day, null, null, EVIDENCE), null)))
                .isInstanceOf(AppException.class).hasMessageContaining("overlaps");
        transaction.executeWithoutResult(tx -> service.createEquivalence(new SubjectEquivalence(scope, 2L, 1L,
                day, day, EVIDENCE), null));
        ScopeResolution matched = service.resolve(new ScopeRequest(null, null, null, null, null, exam, null,
                "PRN", "0000042", 2L));
        assertThat(matched.status()).isEqualTo("RESOLVED");
        assertThat(matched.allocations()).singleElement().satisfies(row -> assertThat(row)
                .containsEntry("snapshotSubjectCode", "HIST"));
        assertThat(service.resolve(new ScopeRequest(null, null, null, null, null, exam, 2L, null, null, null)).status())
                .isEqualTo("HISTORICAL_PLACEMENT_UNRESOLVED");
        assertThat(service.resolve(new ScopeRequest(null, null, null, null, null, exam, null, "PRN", "42", null)).status())
                .isEqualTo("IDENTIFIER_UNRESOLVED");
        transaction.executeWithoutResult(tx -> {
            // Simulate inconsistent legacy evidence that did not pass the service overlap guard.
            jdbc.update("""
                    INSERT INTO result_external_identifier (college_id,authority_id,enrollment_id,namespace,
                        original_value,normalized_value,historical_alias,valid_from,valid_to,evidence)
                    VALUES (1,?,2,'PRN','0000042','0000042',0,?,?,?)
                    """, authority, day, day, EVIDENCE);
            assertThat(service.resolve(new ScopeRequest(null, null, null, null, null, exam, null,
                    "PRN", "0000042", null)).status()).isEqualTo("IDENTIFIER_AMBIGUOUS");
            tx.setRollbackOnly();
        });
    }

    @Test
    void jsonIdentifierMustUseText() throws Exception {
        ObjectMapper json = new ObjectMapper();
        assertThat(json.readValue("{\"identifier\":\"0004\"}", ScopeRequest.class).identifier()).isEqualTo("0004");
        assertThatThrownBy(() -> json.readValue("{\"identifier\":4}", ScopeRequest.class))
                .isInstanceOf(JsonProcessingException.class);
    }

    @Test
    void identifierCorrectionRetainsHistoryAndRejectsStaleVersion() {
        long regulation = regulation();
        long authority = jdbc.queryForObject("SELECT authority_id FROM result_regulation WHERE id=?", Long.class, regulation);
        long old = id(transaction.execute(tx -> service.createIdentifier(new ExternalIdentifier(authority, 1L, null,
                "SEAT_NUMBER", "0001", false, START, null, null, null, EVIDENCE), null)));
        ExternalIdentifier stale = new ExternalIdentifier(authority, 1L, null, "SEAT_NUMBER", "0002", false,
                START.plusDays(3), null, old, 9L, EVIDENCE);
        assertThatThrownBy(() -> transaction.execute(tx -> service.createIdentifier(stale, null)))
                .isInstanceOf(AppException.class).hasMessageContaining("Reload");
        transaction.executeWithoutResult(tx -> service.createIdentifier(new ExternalIdentifier(authority, 1L, null,
                "SEAT_NUMBER", "0002", false, START.plusDays(3), null, old, 0L, EVIDENCE), null));
        assertThat(jdbc.queryForMap("SELECT original_value, version FROM result_external_identifier WHERE id=?", old))
                .containsEntry("original_value", "0001").containsEntry("version", 1L);
    }

    @Test
    void collegeFirstWriterFenceBlocksUntilTheOtherTransactionReleases() throws Exception {
        try (Connection writer = upgraded.getConnection(); var executor = Executors.newSingleThreadExecutor()) {
            writer.setAutoCommit(false);
            try (var statement = writer.createStatement()) {
                statement.executeQuery("SELECT id FROM colleges WHERE id=1 FOR UPDATE").close();
                var started = new java.util.concurrent.CountDownLatch(1);
                var waiting = executor.submit(() -> {
                    started.countDown();
                    return transaction.execute(tx -> service.createAuthority(
                            new Authority("FENCE", "Fence Authority", AuthorityKind.AUTONOMOUS, EVIDENCE), null));
                });
                try {
                    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                    assertThatThrownBy(() -> waiting.get(300, TimeUnit.MILLISECONDS))
                            .isInstanceOf(java.util.concurrent.TimeoutException.class);
                } finally {
                    writer.rollback();
                }
                assertThat(waiting.get(5, TimeUnit.SECONDS)).containsEntry("code", "FENCE");
            } finally {
                writer.rollback();
            }
        }
    }

    private long regulation() {
        long authority = id(transaction.execute(tx -> service.createAuthority(
                new Authority("AUTH-" + run, "Independent Test Authority", AuthorityKind.INDEPENDENT, EVIDENCE), null)));
        return id(transaction.execute(tx -> service.createRegulation(new Regulation(authority, "REG", 1,
                "Test Regulation", EVIDENCE), null)));
    }

    private static long id(Map<String, Object> row) {
        return ((Number) row.get("id")).longValue();
    }

    private void seedV17() {
        jdbc.update("INSERT INTO colleges (id,name,code,approval_status,status) VALUES (1,'Fixture','R71','APPROVED','ACTIVE'),(2,'Other','R72','APPROVED','ACTIVE')");
        jdbc.update("INSERT INTO courses (id,college_id,code,name,degree_type,duration_semesters) VALUES (1,1,'MSC','Course','PG',4)");
        jdbc.update("""
                INSERT INTO curricula (id,college_id,course_id,version_number,version_label,snapshot_course_code,
                                       snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES (1,1,1,1,'v1','MSC','Course','PG',4,'PUBLISHED'),
                       (2,1,1,2,'v2','MSC','Course','PG',4,'PUBLISHED')
                """);
        jdbc.update("INSERT INTO semesters (id,college_id,curriculum_id,semester_number,name) VALUES (1,1,1,1,'First'),(2,1,2,1,'First new')");
        jdbc.update("INSERT INTO subjects (id,college_id,code,name) VALUES (1,1,'SUB','Subject')");
        jdbc.update("""
                INSERT INTO curriculum_subjects (id,college_id,curriculum_id,semester_id,subject_id,
                                                 snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES (1,1,1,1,1,'OLD','Old subject','THEORY','CORE',3),
                       (2,1,2,2,1,'NEW','New subject','THEORY','CORE',3)
                """);
        jdbc.update("""
                INSERT INTO academic_years (id,college_id,code,name,start_date,end_date)
                VALUES (1,1,'25','2025','2025-07-01','2026-06-30'),(2,1,'26','2026','2026-07-01','2027-06-30')
                """);
        jdbc.update("""
                INSERT INTO course_batches (id,college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES (1,1,1,1,1,'B1','Batch',30)
                """);
        jdbc.update("""
                INSERT INTO students (id,college_id,student_code,full_name,status)
                VALUES (1,1,'S1','First Fixture','ACTIVE'),(2,1,'S2','Second Fixture','ACTIVE')
                """);
        jdbc.update("""
                INSERT INTO student_enrollments (id,college_id,student_id,course_id,curriculum_id,academic_year_id,
                                                batch_id,hall_ticket_number,starting_semester_number,current_semester_number,lifecycle_status)
                VALUES (1,1,1,1,1,1,1,'0001',1,2,'ACTIVE'),(2,1,2,1,1,1,1,'0002',2,2,'ACTIVE')
                """);
        jdbc.update("""
                INSERT INTO student_semester_enrollments (id,college_id,enrollment_id,curriculum_id,semester_id,
                                                          academic_year_id,semester_number,status)
                VALUES (1,1,1,1,1,1,1,'PROMOTED')
                """);
        jdbc.update("""
                INSERT INTO student_subject_allocations (id,college_id,semester_enrollment_id,curriculum_subject_id,
                                                        snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,
                                                        snapshot_requirement_type,snapshot_credits)
                VALUES (1,1,1,1,'HIST','Historical Subject','THEORY','CORE',3)
                """);
    }
}
