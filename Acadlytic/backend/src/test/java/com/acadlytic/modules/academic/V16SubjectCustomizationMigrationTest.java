package com.acadlytic.modules.academic;

import com.acadlytic.modules.academic.migration.V14CentralAcademicPreflightCallback;
import com.acadlytic.modules.academic.migration.V15GlobalAcademicCatalogPreflightCallback;
import com.acadlytic.modules.academic.migration.V16SubjectCustomizationPreflightCallback;
import jakarta.persistence.EntityManagerFactory;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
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

class V16SubjectCustomizationMigrationTest {

    @Test
    void v15ToV16UpgradeFailClosedGuardAndConstraintsWorkOnMysql84() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0")
                .withDatabaseName("acadlytic_v16_test")
                .withUsername("test")
                .withPassword("test")
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1")) {
            mysql.start();

            String jdbcUrl = mysql.getJdbcUrl();
            String user = mysql.getUsername();
            String pass = mysql.getPassword();

            Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("15")
                    .callbacks(
                            new V14CentralAcademicPreflightCallback(true, jdbcUrl, "acadlytic_v16_test"),
                            new V15GlobalAcademicCatalogPreflightCallback(true, jdbcUrl, "acadlytic_v16_test"))
                    .load()
                    .migrate();

            // Hibernate validate against V15 fails because V16 columns/table are not yet applied
            assertThatThrownBy(() -> validateHibernateSchema(jdbcUrl, user, pass))
                    .hasRootCauseInstanceOf(SchemaManagementException.class);

            // Fail-closed V16 guard rejects missing authorization
            assertThatThrownBy(() -> Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("16")
                    .callbacks(new V16SubjectCustomizationPreflightCallback(false, jdbcUrl, "acadlytic_v16_test"))
                    .load()
                    .migrate())
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("V16 migration aborted");

            // Authorized V15 -> V16 migration succeeds
            Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("16")
                    .callbacks(new V16SubjectCustomizationPreflightCallback(true, jdbcUrl, "acadlytic_v16_test"))
                    .load()
                    .migrate();

            // Hibernate schema validation passes on V16
            validateHibernateSchema(jdbcUrl, user, pass);

            try (Connection conn = DriverManager.getConnection(jdbcUrl, user, pass);
                 Statement st = conn.createStatement()) {
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='acadlytic_v16_test' AND table_name='central_subject_requests'")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(1);
                }
                try (ResultSet rs = st.executeQuery(
                        "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema='acadlytic_v16_test' AND table_name='curriculum_subjects' AND column_name IN ('assignment_name','effective_name')")) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(2);
                }
            }
        }
    }

    private static void validateHibernateSchema(String jdbcUrl, String username, String password) {
        DriverManagerDataSource ds = new DriverManagerDataSource(jdbcUrl, username, password);
        LocalContainerEntityManagerFactoryBean emfBean = new LocalContainerEntityManagerFactoryBean();
        emfBean.setDataSource(ds);
        emfBean.setPackagesToScan("com.acadlytic.modules");
        emfBean.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        Properties props = new Properties();
        props.put("hibernate.hbm2ddl.auto", "validate");
        props.put("hibernate.dialect", "org.hibernate.dialect.MySQLDialect");
        emfBean.setJpaProperties(props);
        emfBean.afterPropertiesSet();
        EntityManagerFactory emf = emfBean.getObject();
        if (emf != null) {
            emf.close();
        }
        emfBean.destroy();
    }
}
