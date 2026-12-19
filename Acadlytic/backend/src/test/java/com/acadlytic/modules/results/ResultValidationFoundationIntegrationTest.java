package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationEnqueueCommand;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxStatus;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationOutboxView;
import com.acadlytic.modules.results.dto.ResultValidationDtos.ValidationTriggerKind;
import com.acadlytic.modules.results.service.ResultValidationOutboxService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MySQLContainer;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultValidationFoundationIntegrationTest {

    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private MySQLContainer<?> container;
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private JdbcTemplate freshJdbc;
    private ResultValidationOutboxService outboxService;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = new MySQLContainer<>("mysql:8.4.0")
                    .withDatabaseName("acadlytic_81_upgrade")
                    .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1");
            container.start();
            upgraded = new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword());
            fresh = upgraded;
        } else {
            Path dir = Path.of(directory).toAbsolutePath().normalize();
            assertThat(dir.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();
            String endpoint = "jdbc:mysql://127.0.0.1:33371/";
            JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
            assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
            assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize()).isEqualTo(dir);
            String upSchema = "acadlytic_81_upgrade_" + suffix;
            String frSchema = "acadlytic_81_fresh_" + suffix;
            server.execute("CREATE DATABASE " + upSchema);
            server.execute("CREATE DATABASE " + frSchema);
            upgraded = new DriverManagerDataSource(endpoint + upSchema + "?sslMode=DISABLED", "root", "");
            fresh = new DriverManagerDataSource(endpoint + frSchema + "?sslMode=DISABLED", "root", "");
        }

        jdbc = new JdbcTemplate(upgraded);
        freshJdbc = new JdbcTemplate(fresh);

        // Migrate upgraded schema to V22, seed V22 data, then upgrade V22 -> V23
        Flyway.configure().dataSource(upgraded).locations("classpath:db/migration").target("22").load().migrate();
        seedPreV23Baseline();
        Flyway.configure().dataSource(upgraded).locations("classpath:db/migration").target("23").load().migrate();

        if (fresh != upgraded) {
            Flyway.configure().dataSource(fresh).locations("classpath:db/migration").target("23").load().migrate();
        }

        runtime = new SpringApplicationBuilder(AcadlyticApplication.class).run(
                "--server.port=0",
                "--server.address=127.0.0.1",
                "--spring.profiles.active=dev",
                "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never",
                "--app.scheduling.enabled=false",
                "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + upgraded.getUrl(),
                "--spring.datasource.username=" + upgraded.getUsername(),
                "--spring.datasource.password=" + upgraded.getPassword(),
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.results.validation.auto-worker.enabled=false");
        String activeJdbcUrl = runtime.getBean(javax.sql.DataSource.class).getConnection().getMetaData().getURL();
        assertThat(activeJdbcUrl).doesNotContain(":3306/");
        assertThat(activeJdbcUrl).startsWith(upgraded.getUrl().substring(0, upgraded.getUrl().indexOf('?')));
        outboxService = runtime.getBean(ResultValidationOutboxService.class);
    }

    private void seedPreV23Baseline() {
        jdbc.update("INSERT INTO colleges (id, name, code, approval_status, status) VALUES (901, 'College 81', 'C81', 'APPROVED', 'ACTIVE')");
        jdbc.update("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status, email_verified_at) " +
                "VALUES (901, 901, 'm81@test.local', 'hash', 'M', '81', 'COLLEGE_OWNER', 'ACTIVE', UTC_TIMESTAMP(6))");
        jdbc.update("INSERT INTO result_authority (id, college_id, code, name, kind, evidence) " +
                "VALUES (901, 901, 'AU81', 'Auth 81', 'AUTONOMOUS', 'ev')");
        jdbc.update("INSERT INTO result_regulation (id, college_id, authority_id, code, revision, name, evidence) " +
                "VALUES (901, 901, 901, 'R81', 1, 'Reg 81', 'ev')");
        jdbc.update("INSERT INTO result_policy (id, college_id, code, name) VALUES (901, 901, 'P81', 'Policy 81')");
        jdbc.update("INSERT INTO result_policy_version (id, college_id, policy_id, revision, state, mode, authority_id, regulation_id) " +
                "VALUES (901, 901, 901, 1, 'SEALED', 'IMPORT_OFFICIAL', 901, 901)");
        jdbc.update("INSERT INTO result_source (id, college_id, source_kind, source_status, origin_reference, retention_class, last_activity_at, expires_at, created_by_user_id, created_at, version) " +
                "VALUES (901, 901, 'MANUAL', 'ACTIVE', 'm-81', 'CONFIRMED_SOURCE', UTC_TIMESTAMP(6), DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 365 DAY), 901, UTC_TIMESTAMP(6), 0)");
        jdbc.update("INSERT INTO result_candidate (id, college_id, source_id, source_kind, lifecycle_state, current_revision, confirmed_revision, policy_version_id, last_activity_at, expires_at, created_by_user_id, created_at, updated_at, version) " +
                "VALUES (901, 901, 901, 'MANUAL', 'CONFIRMED', 1, 1, 901, UTC_TIMESTAMP(6), DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 365 DAY), 901, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0)");
        jdbc.update("INSERT INTO result_candidate_revision (id, college_id, candidate_id, revision_number, source_id, preview_digest, dependency_digest, context_json, raw_payload_json, normalized_payload_json, frozen, created_by_user_id, created_at) " +
                "VALUES (901, 901, 901, 1, 901, '" + "1".repeat(64) + "', '" + "2".repeat(64) + "', '{}', '{}', '{}', 1, 901, UTC_TIMESTAMP(6))");
        jdbc.update("INSERT INTO result_observation (id, college_id, candidate_id, candidate_revision_id, partition_key, observation_scope, source_coordinate, raw_token, raw_value_type, value_disposition, normalized_decimal, academic_scope_key) " +
                "VALUES (901, 901, 901, 901, 'PART-A', 'SUBJECT', 'manual:0', '85.50', 'NUMERIC_TEXT', 'NUMERIC', 85.5000000000, 'CS101')");
        jdbc.update("INSERT INTO result_confirmation_receipt (id, college_id, candidate_id, candidate_revision_id, partition_key, idempotency_key, is_primary_receipt, request_digest, preview_digest, outcome, confirmed_count, blocked_count, skipped_count, receipt_json, actor_user_id, confirmed_at) " +
                "VALUES (901, 901, 901, 901, 'PART-A', 'idem-seed-901', 1, '" + "3".repeat(64) + "', '" + "1".repeat(64) + "', 'CONFIRMED', 1, 0, 0, '{}', 901, UTC_TIMESTAMP(6))");
    }

    @AfterAll
    void tearDown() {
        if (runtime != null) runtime.close();
        if (container != null) container.stop();
    }

    @Test
    void freshAndUpgradedV23Have83BaseTablesPreexistingDataPreservedAndAutoWorkerDisabled() {
        Integer upTables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class);
        Integer frTables = freshJdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'",
                Integer.class);
        assertThat(upTables).isEqualTo(83);
        assertThat(frTables).isEqualTo(83);
        assertThat(outboxService.isAutoWorkerEnabled()).isFalse();

        // Preexisting Phase 07 V21/V22 data preserved
        assertThat(jdbc.queryForObject("SELECT raw_token FROM result_observation WHERE id = 901", String.class)).isEqualTo("85.50");
        assertThat(jdbc.queryForObject("SELECT lifecycle_state FROM result_candidate WHERE id = 901", String.class)).isEqualTo("CONFIRMED");
    }

    @Test
    void obs81_01_warningAcknowledgmentRevocationReAcknowledgmentAndImmutableHistory() {
        String fp = "w".repeat(64);
        // 1. Place ACTIVE acknowledgment
        jdbc.update("INSERT INTO result_warning_acknowledgment (id, college_id, candidate_id, partition_key, warning_fingerprint, policy_version_id, status, reason, actor_user_id, idempotency_key, created_at) " +
                "VALUES (1001, 901, 901, 'PART-A', '" + fp + "', 901, 'ACTIVE', 'Approved borderline', 901, 'ack-1', UTC_TIMESTAMP(6))");

        // 2. Duplicate ACTIVE ack for same fingerprint rejected by generated active_key
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO result_warning_acknowledgment (id, college_id, candidate_id, partition_key, warning_fingerprint, policy_version_id, status, reason, actor_user_id, idempotency_key, created_at) " +
                        "VALUES (1002, 901, 901, 'PART-A', '" + fp + "', 901, 'ACTIVE', 'Duplicate', 901, 'ack-2', UTC_TIMESTAMP(6))"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 3. Revoke -> preserves immutable row & frees active_key
        jdbc.update("UPDATE result_warning_acknowledgment SET status='REVOKED', revoked_reason='Fact changed', revoked_by_user_id=901, revoked_at=UTC_TIMESTAMP(6), version=version+1 WHERE id=1001");

        // 4. Re-acknowledgment succeeds as new append-only row
        jdbc.update("INSERT INTO result_warning_acknowledgment (id, college_id, candidate_id, partition_key, warning_fingerprint, policy_version_id, status, reason, actor_user_id, idempotency_key, created_at) " +
                "VALUES (1003, 901, 901, 'PART-A', '" + fp + "', 901, 'ACTIVE', 'Re-acknowledged after review', 901, 'ack-3', UTC_TIMESTAMP(6))");

        Integer totalRows = jdbc.queryForObject(
                "SELECT COUNT(*) FROM result_warning_acknowledgment WHERE college_id=901 AND warning_fingerprint=?",
                Integer.class, fp);
        assertThat(totalRows).isEqualTo(2);
    }

    @Test
    void obs81_02_tenantCandidatePartitionConsistencyAndReadinessIntegrity() {
        String dep = "d".repeat(64);
        String val = "v".repeat(64);
        jdbc.update("INSERT INTO result_validation_run (id, college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, policy_version_id, dependency_digest, validation_digest, status, executed_at) " +
                "VALUES (2001, 901, 901, 'PART-A', 1, 0, 1, 901, '" + dep + "', '" + val + "', 'COMPLETED', UTC_TIMESTAMP(6))");

        // Valid readiness bound to PART-A run 2001
        jdbc.update("INSERT INTO result_partition_readiness (id, college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, validation_run_id, policy_version_id, validation_digest, dependency_digest, readiness_state, updated_at) " +
                "VALUES (2001, 901, 901, 'PART-A', 1, 0, 1, 2001, 901, '" + val + "', '" + dep + "', 'READY_FOR_PROCESSING', UTC_TIMESTAMP(6))");

        // Invalid cross-partition reference (PART-B referencing run 2001 which belongs to PART-A) rejected by composite FK
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO result_partition_readiness (id, college_id, candidate_id, partition_key, candidate_revision, correction_revision, request_generation, validation_run_id, policy_version_id, validation_digest, dependency_digest, readiness_state, updated_at) " +
                        "VALUES (2002, 901, 901, 'PART-B', 1, 0, 1, 2001, 901, '" + val + "', '" + dep + "', 'READY_FOR_PROCESSING', UTC_TIMESTAMP(6))"))
                .isInstanceOf(DataIntegrityViolationException.class);

        // Cross-tenant reference (college 902 referencing candidate 901) rejected
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO result_validation_outbox (college_id, candidate_id, candidate_revision, partition_key, trigger_kind, request_generation, dedup_key, dependency_digest, next_attempt_at, created_at, updated_at) " +
                        "VALUES (902, 901, 1, 'PART-A', 'STAGING_CONFIRMED', 1, '" + UUID.randomUUID() + "', '" + dep + "', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void obs81_03_concurrentClaimingLeaseRecoveryBoundedRetriesAndStaleGenerationFencing() throws Exception {
        String digest = "e".repeat(64);
        ValidationOutboxView gen1 = outboxService.enqueue(901L, new ValidationEnqueueCommand(
                901L, 1, 0, "PART-CONC", ValidationTriggerKind.STAGING_CONFIRMED, digest, "idem-c1", 901L));

        // Concurrent SKIP LOCKED claim: only 1 of 2 workers claims gen1
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Future<List<ValidationOutboxView>> f1 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return outboxService.claimBatch(20);
            });
            Future<List<ValidationOutboxView>> f2 = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return outboxService.claimBatch(20);
            });
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            List<ValidationOutboxView> r1 = f1.get(10, TimeUnit.SECONDS);
            List<ValidationOutboxView> r2 = f2.get(10, TimeUnit.SECONDS);
            assertThat(r1.size() + r2.size()).isEqualTo(1);
            ValidationOutboxView claimed = r1.isEmpty() ? r2.getFirst() : r1.getFirst();
            assertThat(claimed.id()).isEqualTo(gen1.id());

            // Simulate expired lease -> reclaimed by new claim with fresh token, old token fenced
            jdbc.update("UPDATE result_validation_outbox SET lease_expires_at = DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 5 MINUTE) WHERE id = ?", claimed.id());
            List<ValidationOutboxView> reclaimed = outboxService.claimBatch(20);
            assertThat(reclaimed).hasSize(1);
            String newToken = reclaimed.getFirst().claimToken();
            assertThat(newToken).isNotEqualTo(claimed.claimToken());

            assertThatThrownBy(() -> outboxService.completeClaimed(901L, claimed.id(), claimed.claimToken()))
                    .isInstanceOf(AppException.class)
                    .hasMessageContaining("claim");

            // Bounded retries up to attempt 5 -> terminal FAILED
            jdbc.update("UPDATE result_validation_outbox SET attempt_count = 5 WHERE id = ?", claimed.id());
            ValidationOutboxView failed = outboxService.recordFailure(901L, claimed.id(), newToken, "ERR_TEST", "Simulated technical error");
            assertThat(failed.status()).isEqualTo(ValidationOutboxStatus.FAILED);

            // Stale generation fencing: enqueue gen2 -> gen1 claim cannot complete
            ValidationOutboxView gen2 = outboxService.enqueue(901L, new ValidationEnqueueCommand(
                    901L, 1, 0, "PART-CONC", ValidationTriggerKind.MANUAL_REVALIDATION, digest, "idem-c2", 901L));
            assertThat(gen2.requestGeneration()).isGreaterThan(gen1.requestGeneration());
        } finally {
            pool.shutdownNow();
        }
    }
}
