package com.acadlytic.modules.academic.migration;

import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URISyntaxException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;

/**
 * Fail-closed Flyway preflight callback for Migration V13 (Academic Structure Schema Foundation).
 * Enforces explicit V13 authorization, positive connection target verification (single-host JDBC URL
 * and live schema identity), V12 prerequisite presence, and absence of V13 tables prior to DDL execution.
 */
@Component
public class V13AcademicStructurePreflightCallback implements Callback {

    private static final Logger log = LoggerFactory.getLogger(V13AcademicStructurePreflightCallback.class);
    private static final String TARGET_VERSION = "13";
    private static final List<String> V13_TABLES = List.of(
            "courses",
            "curricula",
            "semesters",
            "subjects",
            "elective_groups",
            "curriculum_subjects"
    );

    private final boolean cutoverAuthorized;
    private final String authorizedJdbcUrl;
    private final String authorizedSchema;

    @Autowired
    public V13AcademicStructurePreflightCallback(
            @Value("${app.flyway.v13.cutover-authorized:false}") boolean cutoverAuthorized,
            @Value("${app.flyway.v13.authorized-jdbc-url:}") String authorizedJdbcUrl,
            @Value("${app.flyway.v13.authorized-schema:}") String authorizedSchema) {
        this.cutoverAuthorized = cutoverAuthorized;
        this.authorizedJdbcUrl = authorizedJdbcUrl;
        this.authorizedSchema = authorizedSchema;
    }

    @Override
    public String getCallbackName() {
        return "V13AcademicStructurePreflightCallback";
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
        if (!cutoverAuthorized) {
            throw new FlywayException(
                    "V13 migration aborted (fail-closed): app.flyway.v13.cutover-authorized is false.");
        }
        if (authorizedJdbcUrl == null || authorizedJdbcUrl.isBlank()
                || authorizedSchema == null || authorizedSchema.isBlank()) {
            throw new FlywayException(
                    "V13 migration aborted (fail-closed): authorized JDBC URL and authorized schema must both be explicitly configured.");
        }

        Connection conn = context.getConnection();
        try {
            String actualUrl = conn.getMetaData().getURL();
            String actualSchema = resolveCurrentSchema(conn);

            JdbcTarget expectedTarget = parseSingleHostMysqlTarget(authorizedJdbcUrl, "authorizedJdbcUrl");
            JdbcTarget actualTarget = parseSingleHostMysqlTarget(actualUrl, "actualConnectionUrl");

            if (!expectedTarget.equals(actualTarget)) {
                throw new FlywayException(
                        "V13 migration aborted (fail-closed): connection target [" + actualTarget
                                + "] does not match authorized target [" + expectedTarget + "].");
            }
            if (!authorizedSchema.trim().equals(actualSchema)
                    || !expectedTarget.schema().equals(actualSchema)) {
                throw new FlywayException(
                        "V13 migration aborted (fail-closed): active schema [" + actualSchema
                                + "] does not match authorized schema [" + authorizedSchema + "].");
            }

            checkTableExists(conn, "college_correction_explanations");
            for (String table : V13_TABLES) {
                checkTableMissing(conn, table);
            }

            log.info("V13 Academic Structure preflight validation passed for schema '{}'.", actualSchema);
        } catch (SQLException ex) {
            throw new FlywayException("V13 preflight validation failed due to SQL error: " + ex.getMessage(), ex);
        }
    }

    private static String resolveCurrentSchema(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT DATABASE()");
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next() || rs.getString(1) == null || rs.getString(1).isBlank()) {
                throw new FlywayException("V13 preflight abort: unable to determine active DATABASE().");
            }
            return rs.getString(1).trim();
        }
    }

    private static JdbcTarget parseSingleHostMysqlTarget(String rawUrl, String label) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new FlywayException("V13 preflight abort: " + label + " is blank.");
        }
        String trimmed = rawUrl.trim();
        if (!trimmed.toLowerCase(Locale.ROOT).startsWith("jdbc:mysql://")) {
            throw new FlywayException("V13 preflight abort: " + label + " must use single-host jdbc:mysql:// scheme.");
        }
        if (trimmed.contains("loadbalance:") || trimmed.contains("replication:") || trimmed.contains("failover")) {
            throw new FlywayException("V13 preflight abort: multi-host/failover JDBC URL is not permitted for " + label + ".");
        }
        String withoutJdbcPrefix = trimmed.substring("jdbc:".length());
        int queryIdx = withoutJdbcPrefix.indexOf('?');
        String basePart = queryIdx >= 0 ? withoutJdbcPrefix.substring(0, queryIdx) : withoutJdbcPrefix;
        if (basePart.contains(",")) {
            throw new FlywayException("V13 preflight abort: multi-host authority is not permitted for " + label + ".");
        }
        try {
            URI uri = new URI(basePart);
            String host = uri.getHost();
            int port = uri.getPort();
            String path = uri.getPath();
            if (host == null || host.isBlank() || port <= 0 || path == null || path.length() <= 1) {
                throw new FlywayException("V13 preflight abort: " + label + " must specify explicit host, port, and schema.");
            }
            String schema = path.substring(1);
            if (schema.contains("/")) {
                throw new FlywayException("V13 preflight abort: invalid schema path in " + label + ".");
            }
            return new JdbcTarget(host.toLowerCase(Locale.ROOT), port, schema);
        } catch (URISyntaxException ex) {
            throw new FlywayException("V13 preflight abort: invalid JDBC URI syntax for " + label + ".", ex);
        }
    }

    private void checkTableExists(Connection conn, String tableName) throws SQLException {
        String sql = """
            SELECT COUNT(*) FROM information_schema.tables
            WHERE table_schema = DATABASE()
              AND table_name = ?
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getInt(1) == 0) {
                    throw new FlywayException("V13 preflight abort: expected V12 prerequisite table " + tableName + " is missing.");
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
                    throw new FlywayException("V13 preflight abort: table " + tableName + " already exists.");
                }
            }
        }
    }

    private record JdbcTarget(String host, int port, String schema) {
        @Override
        public String toString() {
            return "jdbc:mysql://" + host + ":" + port + "/" + schema;
        }
    }
}
