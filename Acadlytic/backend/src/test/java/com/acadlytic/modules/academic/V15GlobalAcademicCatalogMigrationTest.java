package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.migration.V14CentralAcademicPreflightCallback;
import com.acadlytic.modules.academic.migration.V15GlobalAcademicCatalogPreflightCallback;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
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

class V15GlobalAcademicCatalogMigrationTest {

    @Test
    void v14ToV15PreservesCourseLifecyclesStripsOuPrefixAndPassesHibernateValidate() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0.36")
                .withDatabaseName("acadlytic_v15_test")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--log-bin-trust-function-creators=1")) {
            mysql.start();

            V14CentralAcademicPreflightCallback v14Callback = new V14CentralAcademicPreflightCallback(
                    true, mysql.getJdbcUrl(), "acadlytic_v15_test");
            Flyway v14Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("14")
                    .callbacks(v14Callback)
                    .load();
            v14Flyway.migrate();

            try (Connection conn = DriverManager.getConnection(
                    mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement stmt = conn.createStatement()) {
                stmt.execute("""
                        INSERT INTO universities (code, name, short_name, location, university_type, status, version)
                        VALUES ('OU', 'Osmania University', 'OU', 'Hyderabad', 'STATE', 'ACTIVE', 0)
                        """);
                stmt.execute("""
                        INSERT INTO central_courses (university_id, code, name, degree_type, course_family, offering_scope, duration_semesters, status, version)
                        VALUES
                          (1, 'OU-BCA', 'Bachelor of Computer Applications', 'UG', 'BCA', 'AFFILIATED_COLLEGE', 6, 'ACTIVE', 0),
                          (1, 'OU-OLD', 'Legacy Retired Course', 'UG', 'OLD', 'AFFILIATED_COLLEGE', 6, 'INACTIVE', 0)
                        """);
                stmt.execute("""
                        INSERT INTO central_subjects (university_id, official_code, official_name, context_key, default_unit_type, status, version)
                        VALUES
                          (1, 'CS101', 'Programming in C', 'BCA_SEM1', 'THEORY', 'ACTIVE', 0)
                        """);
            }

            V15GlobalAcademicCatalogPreflightCallback blockedV15 = new V15GlobalAcademicCatalogPreflightCallback(
                    false, mysql.getJdbcUrl(), "acadlytic_v15_test");
            Flyway blockedV15Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("15")
                    .callbacks(blockedV15)
                    .load();
            assertThatThrownBy(blockedV15Flyway::migrate)
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("V15 migration aborted (fail-closed)");

            V15GlobalAcademicCatalogPreflightCallback authorizedV15 = new V15GlobalAcademicCatalogPreflightCallback(
                    true, mysql.getJdbcUrl(), "acadlytic_v15_test");
            Flyway v15Flyway = Flyway.configure()
                    .dataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword())
                    .locations("classpath:db/migration")
                    .target("15")
                    .callbacks(authorizedV15)
                    .load();
            v15Flyway.migrate();

            try (Connection conn = DriverManager.getConnection(
                    mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
                 Statement stmt = conn.createStatement()) {
                try (ResultSet rs = stmt.executeQuery(
                        "SELECT code, status, university_id FROM central_courses ORDER BY id")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString("code")).isEqualTo("BCA");
                    assertThat(rs.getString("status")).isEqualTo("ACTIVE");
                    assertThat(rs.getObject("university_id")).isNull();

                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString("code")).isEqualTo("OLD");
                    assertThat(rs.getString("status")).isEqualTo("INACTIVE");
                    assertThat(rs.getObject("university_id")).isNull();
                }

                try (ResultSet rs = stmt.executeQuery(
                        "SELECT source_course_code, status FROM university_central_courses ORDER BY id")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString("source_course_code")).isEqualTo("OU-BCA");
                    assertThat(rs.getString("status")).isEqualTo("ACTIVE");

                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getString("source_course_code")).isEqualTo("OU-OLD");
                    assertThat(rs.getString("status")).isEqualTo("INACTIVE");
                }
            }

            validateHibernateSchema(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
        }
    }

    private static void validateHibernateSchema(String jdbcUrl, String username, String password) {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
        ds.setUrl(jdbcUrl);
        ds.setUsername(username);
        ds.setPassword(password);

        LocalContainerEntityManagerFactoryBean emf = new LocalContainerEntityManagerFactoryBean();
        emf.setDataSource(ds);
        emf.setPackagesToScan("com.acadlytic.modules");
        emf.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Properties props = new Properties();
        props.setProperty("hibernate.hbm2ddl.auto", "validate");
        props.setProperty("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        emf.setJpaProperties(props);
        emf.afterPropertiesSet();

        EntityManagerFactory factory = emf.getObject();
        if (factory != null) {
            factory.close();
        }
    }
}
