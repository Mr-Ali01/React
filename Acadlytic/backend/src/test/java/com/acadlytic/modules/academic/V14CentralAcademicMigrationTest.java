package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.migration.V14CentralAcademicPreflightCallback;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.hibernate.tool.schema.spi.SchemaManagementException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.testcontainers.containers.MySQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class V14CentralAcademicMigrationTest {

    @Test
    void v13ToV14UpgradeAndDbConstraintsWorkOnMysql84LowerCaseTableNames() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0")
                .withDatabaseName("acadlytic_v14_test")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1")) {
            mysql.start();

            // 1. Migrate to V13 first
            Flyway v13Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("13")
                    .load();
            v13Flyway.migrate();

            // 1b. CF-07: Verify Hibernate schema validation rejects incompatible V13 schema
            assertThatThrownBy(() -> validateHibernateSchema(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword()))
                    .hasRootCauseInstanceOf(SchemaManagementException.class);

            // 2. Verify fail-closed V14 preflight callback rejects missing authorization
            V14CentralAcademicPreflightCallback blockedCallback = new V14CentralAcademicPreflightCallback(
                    false, mysql.getJdbcUrl(), "acadlytic_v14_test");
            FluentConfiguration blockedConfig = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("14")
                    .callbacks(blockedCallback);
            assertThatThrownBy(() -> blockedConfig.load().migrate())
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("V14 migration");

            // 3. Authorize V14 preflight and execute V13 -> V14 upgrade
            V14CentralAcademicPreflightCallback authorizedCallback = new V14CentralAcademicPreflightCallback(
                    true, mysql.getJdbcUrl(), "acadlytic_v14_test");
            Flyway v14Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("14")
                    .callbacks(authorizedCallback)
                    .load();
            v14Flyway.migrate();

            // 3b. CF-07: Verify Hibernate schema validation succeeds against V14 schema
            validateHibernateSchema(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());

            try (Connection conn = DriverManager.getConnection(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement st = conn.createStatement()) {
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM information_schema.tables " +
                        "WHERE table_schema = DATABASE() AND table_name IN (" +
                        "'universities','central_courses','central_subjects','central_curricula'," +
                        "'central_semesters','central_elective_groups','central_curriculum_subjects'," +
                        "'academic_deviation_authorizations')")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(8);
                }

                // Verify cross-university composite FK rejects mismatched university_id on central_curricula
                st.execute("INSERT INTO universities (code, name, university_type, status) VALUES ('OU1', 'Univ 1', 'STATE', 'ACTIVE')");
                st.execute("INSERT INTO universities (code, name, university_type, status) VALUES ('OU2', 'Univ 2', 'STATE', 'ACTIVE')");
                st.execute("INSERT INTO central_courses (university_id, code, name, degree_type, course_family, offering_scope, duration_semesters, status) " +
                        "VALUES (1, 'BCA', 'BCA', 'UG', 'BCA', 'AFFILIATED_COLLEGE', 6, 'ACTIVE')");

                assertThatThrownBy(() -> st.execute(
                        "INSERT INTO central_curricula (university_id, central_course_id, version_number, version_label, scheme_label, duration_semesters, verification_status, status) " +
                        "VALUES (2, 1, 1, 'CBCS', 'CBCS', 6, 'UNVERIFIED', 'DRAFT')"))
                        .hasMessageContaining("fk_ccurr_course_univ");

                // Verify generated column uq_curricula_direct_template_adoption allows clones while blocking duplicate direct adoptions
                st.execute("INSERT INTO central_curricula (university_id, central_course_id, version_number, version_label, scheme_label, duration_semesters, verification_status, status) " +
                        "VALUES (1, 1, 1, 'CBCS 2024', 'CBCS', 6, 'VERIFIED_OFFICIAL', 'PUBLISHED')");
                long validCentralCurId;
                try (ResultSet rs = st.executeQuery("SELECT LAST_INSERT_ID()")) {
                    rs.next();
                    validCentralCurId = rs.getLong(1);
                }
                st.execute("INSERT INTO colleges (name, code, approval_status, status, university_id) VALUES ('Test College', 'TC01', 'APPROVED', 'ACTIVE', 1)");
                st.execute("INSERT INTO courses (college_id, code, name, degree_type, duration_semesters, status, central_course_id, source_university_id) " +
                        "VALUES (1, 'BCA', 'BCA', 'UG', 6, 'ACTIVE', 1, 1)");

                st.execute("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status, source_central_curriculum_id, source_scheme_label) " +
                        "VALUES (1, 1, 1, 'v1', 'BCA', 'BCA', 'UG', 6, 'DRAFT', " + validCentralCurId + ", 'CBCS')");

                assertThatThrownBy(() -> st.execute(
                        "INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status, source_central_curriculum_id, source_scheme_label) " +
                        "VALUES (1, 1, 2, 'v2', 'BCA', 'BCA', 'UG', 6, 'DRAFT', " + validCentralCurId + ", 'CBCS')"))
                        .hasMessageContaining("uq_curricula_direct_template_adoption");

                // Cloned curriculum from v1 with same source_central_curriculum_id must succeed
                st.execute("INSERT INTO curricula (college_id, course_id, version_number, version_label, snapshot_course_code, snapshot_course_name, snapshot_degree_type, duration_semesters, status, cloned_from_curriculum_id, source_central_curriculum_id, source_scheme_label) " +
                        "VALUES (1, 1, 2, 'v2 clone', 'BCA', 'BCA', 'UG', 6, 'DRAFT', 1, " + validCentralCurId + ", 'CBCS')");
            }
        }
    }

    @Test
    void freshV14MigrationSucceedsOnMysql84() {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0")
                .withDatabaseName("acadlytic_v14_fresh")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1")) {
            mysql.start();

            V14CentralAcademicPreflightCallback authorizedCallback = new V14CentralAcademicPreflightCallback(
                    true, mysql.getJdbcUrl(), "acadlytic_v14_fresh");
            Flyway flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("14")
                    .callbacks(authorizedCallback)
                    .load();
            var result = flyway.migrate();
            assertThat(result.migrationsExecuted).isEqualTo(14);
        }
    }

    private static void validateHibernateSchema(String jdbcUrl, String username, String password) {
        DriverManagerDataSource ds = new DriverManagerDataSource(jdbcUrl, username, password);
        LocalContainerEntityManagerFactoryBean emf = new LocalContainerEntityManagerFactoryBean();
        emf.setDataSource(ds);
        emf.setPackagesToScan("com.acadlytic");
        emf.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties props = new Properties();
        props.put("hibernate.hbm2ddl.auto", "validate");
        props.put("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        props.put("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        emf.setJpaProperties(props);
        emf.afterPropertiesSet();
        EntityManagerFactory nativeEmf = emf.getObject();
        if (nativeEmf != null) {
            nativeEmf.close();
        }
    }
}
