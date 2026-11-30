package com.acadlytic.modules.colleges.migration;

import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Version-scoped Flyway preflight validation callback for Migration V10 (Tenant Ownership).
 * Aborts V10 BEFORE any DDL/DML executes if any college has ambiguous ownership,
 * prior administrator replacement history, orphaned institutional users, or missing owner candidates.
 */
@Component
public class V10TenantOwnershipMigrationPreflightCallback implements Callback {

    private static final Logger log = LoggerFactory.getLogger(V10TenantOwnershipMigrationPreflightCallback.class);
    private static final String TARGET_VERSION = "10";

    @Override
    public boolean supports(Event event, Context context) {
        if (event != Event.BEFORE_EACH_MIGRATE) {
            return false;
        }
        MigrationInfo info = context.getMigrationInfo();
        return info != null && info.getVersion() != null && TARGET_VERSION.equals(info.getVersion().getVersion());
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return true;
    }

    @Override
    public void handle(Event event, Context context) {
        Connection conn = context.getConnection();
        try {
            checkOrphanedCollegeAdmins(conn);
            checkAmbiguousReplacementHistory(conn);
            checkActiveCollegeAdminCardinality(conn);
            checkOriginalRegistrationEvidence(conn);
            checkArchivedOrRejectedOwnership(conn);
            log.info("V10 Tenant Ownership preflight validation passed.");
        } catch (SQLException ex) {
            throw new FlywayException("V10 preflight validation failed due to SQL error: " + ex.getMessage(), ex);
        }
    }

    private void checkOrphanedCollegeAdmins(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM users WHERE role = 'COLLEGE_ADMIN' AND college_id IS NULL";
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getInt(1) > 0) {
                throw new FlywayException("V10 preflight abort: found " + rs.getInt(1) + " COLLEGE_ADMIN user(s) with NULL college_id.");
            }
        }
    }

    private void checkAmbiguousReplacementHistory(Connection conn) throws SQLException {
        String sql = """
            SELECT c.id, c.code
            FROM colleges c
            WHERE c.permanently_rejected = FALSE
              AND c.archived_at IS NULL
              AND EXISTS (
                  SELECT 1 FROM audit_events ae
                  WHERE ae.college_id = c.id AND ae.event_type = 'COLLEGE_ADMIN_REPLACED'
              )
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                throw new FlywayException("V10 preflight abort: ambiguous ownership on college id="
                        + rs.getLong("id") + " (" + rs.getString("code") + ") due to COLLEGE_ADMIN_REPLACED history.");
            }
        }
    }

    private void checkActiveCollegeAdminCardinality(Connection conn) throws SQLException {
        String sql = """
            SELECT c.id, c.code, COUNT(u.id) AS active_cnt
            FROM colleges c
            LEFT JOIN users u ON u.college_id = c.id AND u.role = 'COLLEGE_ADMIN' AND u.status = 'ACTIVE'
            WHERE c.permanently_rejected = FALSE
              AND c.archived_at IS NULL
            GROUP BY c.id, c.code
            HAVING active_cnt != 1
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                throw new FlywayException("V10 preflight abort: college id=" + rs.getLong("id")
                        + " (" + rs.getString("code") + ") has " + rs.getInt("active_cnt")
                        + " ACTIVE COLLEGE_ADMIN user(s); expected exactly 1.");
            }
        }
    }

    private void checkOriginalRegistrationEvidence(Connection conn) throws SQLException {
        String sql = """
            SELECT c.id, c.code,
                   COUNT(DISTINCT ae.actor_user_id) AS actor_cnt,
                   MIN(ae.actor_user_id) AS actor_id,
                   MIN(u.college_id) AS actor_college_id,
                   MIN(active_u.id) AS active_admin_id
            FROM colleges c
            LEFT JOIN audit_events ae
              ON ae.college_id = c.id
             AND ae.event_type = 'COLLEGE_REGISTRATION_CREATED'
             AND ae.actor_user_id IS NOT NULL
            LEFT JOIN users u ON u.id = ae.actor_user_id
            LEFT JOIN users active_u
              ON active_u.college_id = c.id
             AND active_u.role = 'COLLEGE_ADMIN'
             AND active_u.status = 'ACTIVE'
            GROUP BY c.id, c.code, c.permanently_rejected, c.archived_at
            HAVING actor_cnt <> 1
                OR actor_college_id IS NULL
                OR actor_college_id <> c.id
                OR (c.permanently_rejected = FALSE AND c.archived_at IS NULL AND (active_admin_id IS NULL OR active_admin_id <> actor_id))
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                throw new FlywayException("V10 preflight abort: college id=" + rs.getLong("id")
                        + " (" + rs.getString("code") + ") failed original-registration ownership evidence check (actor_cnt="
                        + rs.getInt("actor_cnt") + ").");
            }
        }
    }

    private void checkArchivedOrRejectedOwnership(Connection conn) throws SQLException {
        String sql = """
            SELECT c.id, c.code, COUNT(DISTINCT ae.actor_user_id) AS actor_cnt
            FROM colleges c
            JOIN audit_events ae ON ae.college_id = c.id AND ae.event_type = 'COLLEGE_REGISTRATION_CREATED'
            WHERE (c.permanently_rejected = TRUE OR c.archived_at IS NOT NULL)
            GROUP BY c.id, c.code
            HAVING actor_cnt > 1
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                throw new FlywayException("V10 preflight abort: archived/rejected college id=" + rs.getLong("id")
                        + " (" + rs.getString("code") + ") has ambiguous registration actors ("
                        + rs.getInt("actor_cnt") + ").");
            }
        }
    }

    @Override
    public String getCallbackName() {
        return "V10TenantOwnershipMigrationPreflightCallback";
    }
}
