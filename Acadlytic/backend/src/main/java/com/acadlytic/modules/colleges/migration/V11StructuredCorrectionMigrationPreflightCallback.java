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
 * Version-scoped Flyway preflight validation callback for Migration V11 (Structured Corrections).
 * Verifies V10 prerequisites before any non-atomic MySQL DDL executes.
 */
@Component
public class V11StructuredCorrectionMigrationPreflightCallback implements Callback {

    private static final Logger log = LoggerFactory.getLogger(V11StructuredCorrectionMigrationPreflightCallback.class);
    private static final String TARGET_VERSION = "11";

    @Override
    public String getCallbackName() {
        return "V11StructuredCorrectionMigrationPreflightCallback";
    }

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
            checkConstraintExists(conn, "college_registration_documents", "chk_crd_category");
            checkColumnMissing(conn, "college_registrations", "version");
            checkColumnMissing(conn, "college_document_reviews", "review_notes");
            checkTableMissing(conn, "college_correction_requests");
            checkTableMissing(conn, "college_correction_explanations");
            log.info("V11 Structured Correction preflight validation passed.");
        } catch (SQLException ex) {
            throw new FlywayException("V11 preflight validation failed due to SQL error: " + ex.getMessage(), ex);
        }
    }

    private void checkConstraintExists(Connection conn, String tableName, String constraintName) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM information_schema.table_constraints
            WHERE table_schema = DATABASE()
              AND table_name = ?
              AND constraint_name = ?
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, constraintName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) == 0) {
                    throw new FlywayException("V11 preflight abort: expected constraint " + constraintName
                            + " on table " + tableName + " is missing.");
                }
            }
        }
    }

    private void checkColumnMissing(Connection conn, String tableName, String columnName) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = ?
              AND column_name = ?
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, columnName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new FlywayException("V11 preflight abort: column " + columnName
                            + " already exists on table " + tableName + ".");
                }
            }
        }
    }

    private void checkTableMissing(Connection conn, String tableName) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM information_schema.tables
            WHERE table_schema = DATABASE()
              AND table_name = ?
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new FlywayException("V11 preflight abort: table " + tableName + " already exists.");
                }
            }
        }
    }
}
