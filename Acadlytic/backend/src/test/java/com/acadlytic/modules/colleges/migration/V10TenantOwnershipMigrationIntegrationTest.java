package com.acadlytic.modules.colleges.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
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

class V10TenantOwnershipMigrationIntegrationTest {

    @Test
    void freshMigrationEnforcesOwnerAndDelegatedAdminInvariants() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("acadlytic_v10_fresh")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--log-bin-trust-function-creators=1")) {
            mysql.start();

            Flyway flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V10TenantOwnershipMigrationPreflightCallback())
                    .load();
            flyway.migrate();

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                st.executeUpdate("INSERT INTO colleges (id, name, code, approval_status, status) VALUES (1, 'Test College', 'TC-01', 'APPROVED', 'ACTIVE')");
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (10, 1, 'owner@tc.edu', 'hash', 'Owner', 'One', 'COLLEGE_OWNER', 'ACTIVE')");

                // Status-independent owner uniqueness: second COLLEGE_OWNER even INACTIVE fails
                assertThatThrownBy(() -> st.executeUpdate(
                        "INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (11, 1, 'owner2@tc.edu', 'hash', 'Owner', 'Two', 'COLLEGE_OWNER', 'INACTIVE')"))
                        .isInstanceOf(SQLException.class);

                // COLLEGE_OWNER requires non-null college_id
                assertThatThrownBy(() -> st.executeUpdate(
                        "INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (12, NULL, 'orphan@tc.edu', 'hash', 'Orphan', 'Owner', 'COLLEGE_OWNER', 'ACTIVE')"))
                        .isInstanceOf(SQLException.class);

                // Delegated COLLEGE_ADMIN: SUSPENDED occupies slot, blocking second ACTIVE admin
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (20, 1, 'admin1@tc.edu', 'hash', 'Admin', 'One', 'COLLEGE_ADMIN', 'SUSPENDED')");
                assertThatThrownBy(() -> st.executeUpdate(
                        "INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (21, 1, 'admin2@tc.edu', 'hash', 'Admin', 'Two', 'COLLEGE_ADMIN', 'ACTIVE')"))
                        .isInstanceOf(SQLException.class);

                // Historical INACTIVE COLLEGE_ADMIN rows are retained without conflict
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (22, 1, 'oldadmin@tc.edu', 'hash', 'Old', 'Admin', 'COLLEGE_ADMIN', 'INACTIVE')");
            }
        }
    }

    @Test
    void v9ToV10UpgradePromotesOwnersRetiresLegacyInvitesAndInvalidatesOwnerSessions() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("acadlytic_v10_upgrade")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--log-bin-trust-function-creators=1")) {
            mysql.start();

            Flyway v9Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("9")
                    .callbacks(new V10TenantOwnershipMigrationPreflightCallback())
                    .load();
            v9Flyway.migrate();

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                // Seed Super Admin, active college + pending invitee, and permanently rejected college
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (1, NULL, 'super@acadlytic.edu', 'h1', 'Super', 'Admin', 'SUPER_ADMIN', 'ACTIVE')");
                st.executeUpdate("INSERT INTO colleges (id, name, code, approval_status, status) VALUES (1, 'Active College', 'AC-01', 'APPROVED', 'ACTIVE')");
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (2, 1, 'owner@ac.edu', 'h2', 'Orig', 'Owner', 'COLLEGE_ADMIN', 'ACTIVE')");
                st.executeUpdate("INSERT INTO audit_events (event_type, actor_user_id, actor_role, target_user_id, college_id, outcome) VALUES ('COLLEGE_REGISTRATION_CREATED', 2, 'COLLEGE_ADMIN', 2, 1, 'SUCCESS')");
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status, email_verified_at, email_released) VALUES (3, 1, 'pending@ac.edu', 'h3', 'Pend', 'Admin', 'COLLEGE_ADMIN', 'INACTIVE', NULL, FALSE)");
                st.executeUpdate("UPDATE colleges SET pending_admin_user_id = 3 WHERE id = 1");

                st.executeUpdate("INSERT INTO colleges (id, name, code, approval_status, status, permanently_rejected) VALUES (2, 'Rejected College', 'RC-01', 'REJECTED', 'INACTIVE', TRUE)");
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status, email_released) VALUES (4, 2, 'rej@rc.edu', 'h4', 'Rej', 'Owner', 'COLLEGE_ADMIN', 'INACTIVE', TRUE)");
                st.executeUpdate("INSERT INTO audit_events (event_type, actor_user_id, actor_role, target_user_id, college_id, outcome) VALUES ('COLLEGE_REGISTRATION_CREATED', 4, 'COLLEGE_ADMIN', 4, 2, 'SUCCESS')");

                // Legacy INVITATION token + unrelated PASSWORD_RESET token
                st.executeUpdate("INSERT INTO auth_tokens (user_id, token_type, token_hash, target_email, expires_at) VALUES (3, 'INVITATION', 'invhash123456789012345678901234567890123456789012345678901234567', 'pending@ac.edu', DATE_ADD(NOW(), INTERVAL 24 HOUR))");
                st.executeUpdate("INSERT INTO auth_tokens (user_id, token_type, token_hash, target_email, expires_at) VALUES (2, 'PASSWORD_RESET', 'rsthash123456789012345678901234567890123456789012345678901234567', 'owner@ac.edu', DATE_ADD(NOW(), INTERVAL 1 HOUR))");

                // Legacy outbox invitation + unrelated EMAIL_VERIFICATION outbox
                st.executeUpdate("INSERT INTO outbox_emails (event_type, recipient_email, subject, template_key, payload_json, status) VALUES ('COLLEGE_ADMIN_INVITATION', 'pending@ac.edu', 'Invite', 'COLLEGE_ADMIN_INVITATION', '{\"token\":\"secret\"}', 'PENDING')");
                st.executeUpdate("INSERT INTO outbox_emails (event_type, recipient_email, subject, template_key, payload_json, status) VALUES ('EMAIL_VERIFICATION', 'other@ac.edu', 'Verify', 'EMAIL_VERIFICATION', '{\"token\":\"keep\"}', 'PENDING')");

                // Spring Sessions: user:2 (migrated owner) and user:1 (SUPER_ADMIN)
                st.executeUpdate("INSERT INTO SPRING_SESSION (PRIMARY_ID, SESSION_ID, CREATION_TIME, LAST_ACCESS_TIME, MAX_INACTIVE_INTERVAL, EXPIRY_TIME, PRINCIPAL_NAME) VALUES ('p1', 's1', 1, 1, 1800, 9999999999999, 'user:1')");
                st.executeUpdate("INSERT INTO SPRING_SESSION (PRIMARY_ID, SESSION_ID, CREATION_TIME, LAST_ACCESS_TIME, MAX_INACTIVE_INTERVAL, EXPIRY_TIME, PRINCIPAL_NAME) VALUES ('p2', 's2', 1, 1, 1800, 9999999999999, 'user:2')");
            }

            Flyway v10Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V10TenantOwnershipMigrationPreflightCallback())
                    .load();
            v10Flyway.migrate();

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                assertThat(queryString(st, "SELECT role FROM users WHERE id = 2")).isEqualTo("COLLEGE_OWNER");
                assertThat(queryString(st, "SELECT role FROM users WHERE id = 4")).isEqualTo("COLLEGE_OWNER");
                assertThat(queryString(st, "SELECT status FROM users WHERE id = 4")).isEqualTo("INACTIVE");
                assertThat(queryInt(st, "SELECT email_released FROM users WHERE id = 3")).isEqualTo(1);
                assertThat(queryInt(st, "SELECT COUNT(*) FROM colleges WHERE pending_admin_user_id IS NOT NULL")).isEqualTo(0);
                assertThat(queryInt(st, "SELECT COUNT(*) FROM auth_tokens WHERE token_type = 'INVITATION' AND revoked_at IS NULL")).isEqualTo(0);
                assertThat(queryInt(st, "SELECT COUNT(*) FROM auth_tokens WHERE token_type = 'PASSWORD_RESET' AND revoked_at IS NULL")).isEqualTo(1);
                assertThat(queryString(st, "SELECT status FROM outbox_emails WHERE event_type = 'COLLEGE_ADMIN_INVITATION'")).isEqualTo("FAILED_PERMANENT");
                assertThat(queryString(st, "SELECT payload_json FROM outbox_emails WHERE event_type = 'COLLEGE_ADMIN_INVITATION'")).isEqualTo("{\"scrubbed\":true}");
                assertThat(queryString(st, "SELECT status FROM outbox_emails WHERE event_type = 'EMAIL_VERIFICATION'")).isEqualTo("PENDING");
                assertThat(queryInt(st, "SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME = 'user:2'")).isEqualTo(0);
                assertThat(queryInt(st, "SELECT COUNT(*) FROM SPRING_SESSION WHERE PRINCIPAL_NAME = 'user:1'")).isEqualTo(1);
            }
        }
    }

    @Test
    void v10PreflightAbortsOnAmbiguousReplacementHistoryBeforeDdl() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("acadlytic_v10_abort")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--log-bin-trust-function-creators=1")) {
            mysql.start();

            Flyway v9Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("9")
                    .callbacks(new V10TenantOwnershipMigrationPreflightCallback())
                    .load();
            v9Flyway.migrate();

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                st.executeUpdate("INSERT INTO colleges (id, name, code, approval_status, status) VALUES (1, 'Ambiguous', 'AMB-01', 'APPROVED', 'ACTIVE')");
                st.executeUpdate("INSERT INTO users (id, college_id, email, password_hash, first_name, last_name, role, status) VALUES (2, 1, 'rep@amb.edu', 'h2', 'Rep', 'Admin', 'COLLEGE_ADMIN', 'ACTIVE')");
                st.executeUpdate("INSERT INTO audit_events (event_type, actor_user_id, actor_role, target_user_id, college_id, outcome) VALUES ('COLLEGE_ADMIN_REPLACED', 1, 'SUPER_ADMIN', 2, 1, 'SUCCESS')");
            }

            Flyway v10Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .callbacks(new V10TenantOwnershipMigrationPreflightCallback())
                    .load();
            assertThatThrownBy(v10Flyway::migrate)
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("COLLEGE_ADMIN_REPLACED");

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                // Confirm V10 DDL/DML did not execute
                assertThat(queryString(st, "SELECT role FROM users WHERE id = 2")).isEqualTo("COLLEGE_ADMIN");
            }
        }
    }

    private String queryString(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getString(1);
        }
    }

    private int queryInt(Statement st, String sql) throws SQLException {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getInt(1);
        }
    }
}
