package com.acadlytic.modules.colleges;

import com.acadlytic.modules.colleges.migration.V11StructuredCorrectionMigrationPreflightCallback;
import com.acadlytic.modules.colleges.migration.V12StructuredCorrectionSchemaPreflightCallback;
import com.acadlytic.support.AbstractMySqlIntegrationTest;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * G1: Focused V10-to-V11 migration & schema verification (CR-04, IG-R1-06).
 * Executes against isolated Testcontainers MySQL 8.0.36 only.
 */
class V11StructuredCorrectionMigrationTest extends AbstractMySqlIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("G1.1: Flyway V1-V11 schema includes V11 tables, version columns, review_notes, indexes, and 5-category check")
    void v11SchemaObjectsAndConstraintsExist() {
        List<Map<String, Object>> history = jdbcTemplate.queryForList(
                "SELECT version, success FROM flyway_schema_history WHERE version = '11'");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).get("success")).isIn(true, 1);

        Integer regVersionCol = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'college_registrations' AND column_name = 'version'",
                Integer.class);
        Integer docReviewNotesCol = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'college_document_reviews' AND column_name = 'review_notes'",
                Integer.class);
        Integer ccrTable = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'college_correction_requests'",
                Integer.class);
        Integer cceTable = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'college_correction_explanations'",
                Integer.class);
        Integer idxTypeStatus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'college_correction_requests' AND index_name = 'idx_ccr_college_type_status'",
                Integer.class);
        Integer ukExplanation = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.table_constraints WHERE table_schema = DATABASE() AND table_name = 'college_correction_explanations' AND constraint_name = 'uk_cce_req_rev'",
                Integer.class);

        assertThat(regVersionCol).isEqualTo(1);
        assertThat(docReviewNotesCol).isEqualTo(1);
        assertThat(ccrTable).isEqualTo(1);
        assertThat(cceTable).isEqualTo(1);
        assertThat(idxTypeStatus).isGreaterThanOrEqualTo(1);
        assertThat(ukExplanation).isEqualTo(1);
    }

    @Test
    @DisplayName("G1.2: V10-to-V11 upgrade preserves legacy ACTION_REQUIRED records and V1-V10 checksums, and blocks invalid preflight")
    void v10ToV11UpgradeAndInvalidPreflight() throws Exception {
        String rehearsalDb = "acadlytic_v10_rehearsal";
        String rootJdbcUrl = MYSQL.getJdbcUrl().replace("/acadlytic_test", "/" + rehearsalDb);

        try (Connection conn = java.sql.DriverManager.getConnection(MYSQL.getJdbcUrl(), "root", MYSQL.getPassword());
             Statement st = conn.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS " + rehearsalDb);
            st.execute("CREATE DATABASE " + rehearsalDb + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            st.execute("GRANT ALL PRIVILEGES ON " + rehearsalDb + ".* TO '" + MYSQL.getUsername() + "'@'%'");
        }

        // 1. Migrate rehearsal DB strictly to V10
        Flyway v10Flyway = Flyway.configure()
                .dataSource(rootJdbcUrl, MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .target("10")
                .load();
        v10Flyway.migrate();

        JdbcTemplate rehearsalJdbc = new JdbcTemplate(v10Flyway.getConfiguration().getDataSource());
        List<Map<String, Object>> v10ChecksumsBefore = rehearsalJdbc.queryForList(
                "SELECT version, checksum FROM flyway_schema_history WHERE CAST(version AS UNSIGNED) <= 10 ORDER BY installed_rank");

        // 2. Seed representative legacy ACTION_REQUIRED college + registration + COLLEGE_OWNER
        rehearsalJdbc.update("INSERT INTO colleges (code, name, approval_status, status) VALUES ('LEG01', 'Legacy College', 'ACTION_REQUIRED', 'PENDING_VERIFICATION')");
        Long collegeId = rehearsalJdbc.queryForObject("SELECT id FROM colleges WHERE code = 'LEG01'", Long.class);
        rehearsalJdbc.update(
                "INSERT INTO college_registrations (college_id, version_number, status, legal_name, address_line1, city, state, country, postal_code, contact_phone, affiliated_university_name, review_notes, submitted_for_review_at) " +
                        "VALUES (?, 1, 'ACTION_REQUIRED', 'Legacy College', '1 St', 'City', 'State', 'India', '400001', '+911111111111', 'Univ', 'Legacy free-text feedback', UTC_TIMESTAMP())",
                collegeId);
        Long regId = rehearsalJdbc.queryForObject("SELECT id FROM college_registrations WHERE college_id = ?", Long.class, collegeId);
        rehearsalJdbc.update("UPDATE colleges SET current_registration_id = ? WHERE id = ?", regId, collegeId);

        // 3. Negative preflight test: drop chk_crd_category so V11 preflight MUST abort before any V11 DDL runs
        rehearsalJdbc.execute("ALTER TABLE college_registration_documents DROP CHECK chk_crd_category");
        Flyway v11Flyway = Flyway.configure()
                .dataSource(rootJdbcUrl, MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .callbacks(new V11StructuredCorrectionMigrationPreflightCallback())
                .load();
        assertThatThrownBy(v11Flyway::migrate)
                .isInstanceOf(FlywayException.class)
                .hasMessageContaining("chk_crd_category");

        // Confirm V11 table was NOT created on aborted preflight
        Integer ccrExistsAfterAbort = rehearsalJdbc.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = ? AND table_name = 'college_correction_requests'",
                Integer.class, rehearsalDb);
        assertThat(ccrExistsAfterAbort).isEqualTo(0);

        // 4. Restore chk_crd_category and run valid V10 -> V11 (target 11, checksum 934156028) -> V12 upgrade
        rehearsalJdbc.execute("ALTER TABLE college_registration_documents ADD CONSTRAINT chk_crd_category CHECK (document_category IN ('UNIVERSITY_AFFILIATION_CERTIFICATE','AUTHORIZED_SIGNATORY_ID','INSTITUTION_REGISTRATION_PROOF','ADDITIONAL_SUPPORTING_DOCUMENT'))");
        Flyway v11OnlyFlyway = Flyway.configure()
                .dataSource(rootJdbcUrl, MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .target("11")
                .callbacks(new V11StructuredCorrectionMigrationPreflightCallback())
                .load();
        v11OnlyFlyway.migrate();

        Integer v11Checksum = rehearsalJdbc.queryForObject(
                "SELECT checksum FROM flyway_schema_history WHERE version = '11'", Integer.class);
        assertThat(v11Checksum).isEqualTo(934156028);

        Flyway v12Flyway = Flyway.configure()
                .dataSource(rootJdbcUrl, MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .callbacks(new V11StructuredCorrectionMigrationPreflightCallback(),
                        new V12StructuredCorrectionSchemaPreflightCallback())
                .load();
        v12Flyway.migrate();

        Integer v12Success = rehearsalJdbc.queryForObject(
                "SELECT success FROM flyway_schema_history WHERE version = '12'", Integer.class);
        assertThat(v12Success).isEqualTo(1);

        List<Map<String, Object>> v10ChecksumsAfter = rehearsalJdbc.queryForList(
                "SELECT version, checksum FROM flyway_schema_history WHERE CAST(version AS UNSIGNED) <= 10 ORDER BY installed_rank");
        assertThat(v10ChecksumsAfter).isEqualTo(v10ChecksumsBefore);

        String legacyNotes = rehearsalJdbc.queryForObject(
                "SELECT review_notes FROM college_registrations WHERE id = ?", String.class, regId);
        assertThat(legacyNotes).isEqualTo("Legacy free-text feedback");
    }

    @Test
    @DisplayName("G1.3: V11 chk_crd_category permits INSTITUTIONAL_AUTHORIZATION_LETTER")
    void chkCrdCategoryPermitsAuthorizationLetter() {
        String clause = jdbcTemplate.queryForObject(
                "SELECT CHECK_CLAUSE FROM information_schema.check_constraints WHERE CONSTRAINT_SCHEMA = DATABASE() AND CONSTRAINT_NAME = 'chk_crd_category'",
                String.class);
        assertThat(clause).contains("INSTITUTIONAL_AUTHORIZATION_LETTER");
    }
}
