package com.acadlytic.modules.students;

import com.acadlytic.modules.academic.migration.V14CentralAcademicPreflightCallback;
import com.acadlytic.modules.academic.migration.V15GlobalAcademicCatalogPreflightCallback;
import com.acadlytic.modules.academic.migration.V16SubjectCustomizationPreflightCallback;
import com.acadlytic.modules.students.migration.V17StudentRecordsPreflightCallback;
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
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class V17StudentRecordsMigrationTest {

    @Test
    void v16ToV17UpgradeFailClosedGuardAndConstraintsWorkOnMysql84() throws Exception {
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0")
                .withDatabaseName("acadlytic_v17_test")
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
                    .target("16")
                    .callbacks(
                            new V14CentralAcademicPreflightCallback(true, jdbcUrl, "acadlytic_v17_test"),
                            new V15GlobalAcademicCatalogPreflightCallback(true, jdbcUrl, "acadlytic_v17_test"),
                            new V16SubjectCustomizationPreflightCallback(true, jdbcUrl, "acadlytic_v17_test"))
                    .load()
                    .migrate();

            // Hibernate validate against V16 fails because V17 tables (e.g. academic_years) are not yet applied
            assertThatThrownBy(() -> validateHibernateSchema(jdbcUrl, user, pass))
                    .hasRootCauseInstanceOf(SchemaManagementException.class);

            // Fail-closed V17 guard rejects missing authorization
            assertThatThrownBy(() -> Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("17")
                    .callbacks(new V17StudentRecordsPreflightCallback(false, jdbcUrl, "acadlytic_v17_test"))
                    .load()
                    .migrate())
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("V17 migration aborted");

            // Fail-closed V17 guard rejects mismatched schema
            assertThatThrownBy(() -> Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("17")
                    .callbacks(new V17StudentRecordsPreflightCallback(true, jdbcUrl, "wrong_schema"))
                    .load()
                    .migrate())
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("V17 migration aborted");

            // Authorized V16 -> V17 migration succeeds
            Flyway.configure()
                    .dataSource(jdbcUrl, user, pass)
                    .locations("classpath:db/migration")
                    .target("17")
                    .callbacks(new V17StudentRecordsPreflightCallback(true, jdbcUrl, "acadlytic_v17_test"))
                    .load()
                    .migrate();

            // Hibernate schema validation passes on V17
            validateHibernateSchema(jdbcUrl, user, pass);

            try (Connection conn = DriverManager.getConnection(jdbcUrl, user, pass);
                 Statement st = conn.createStatement()) {
                try (ResultSet rs = st.executeQuery(
                        """
                        SELECT COUNT(*) FROM information_schema.tables
                        WHERE table_schema = 'acadlytic_v17_test'
                          AND table_name IN (
                            'academic_years', 'course_batches', 'batch_sections', 'mentors',
                            'section_mentor_allocations', 'student_id_sequences', 'students',
                            'student_documents', 'student_enrollments', 'student_semester_enrollments',
                            'student_subject_allocations', 'student_lifecycle_events',
                            'student_import_jobs', 'student_import_rows'
                          )
                        """)) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt(1)).isEqualTo(14);
                }

                // Seed college to test academic_years constraints
                st.executeUpdate("""
                        INSERT INTO colleges (id, name, code, approval_status, status)
                        VALUES (1, 'Test College', 'TC01', 'APPROVED', 'ACTIVE')
                        """);

                // chk_ay_dates rejects end_date < start_date
                assertThatThrownBy(() -> st.executeUpdate("""
                        INSERT INTO academic_years (college_id, code, name, start_date, end_date, is_current, status)
                        VALUES (1, 'AY-BAD', 'Bad Dates', '2026-06-01', '2026-05-01', 0, 'ACTIVE')
                        """))
                        .isInstanceOf(SQLException.class);

                // chk_ay_closed_not_current rejects CLOSED + is_current = 1
                assertThatThrownBy(() -> st.executeUpdate("""
                        INSERT INTO academic_years (college_id, code, name, start_date, end_date, is_current, status)
                        VALUES (1, 'AY-CLOSED-CUR', 'Closed Current', '2026-06-01', '2027-05-31', 1, 'CLOSED')
                        """))
                        .isInstanceOf(SQLException.class);

                // uq_ay_current_college enforces single current academic year per college
                st.executeUpdate("""
                        INSERT INTO academic_years (college_id, code, name, start_date, end_date, is_current, status)
                        VALUES (1, 'AY-2026', '2026-27', '2026-06-01', '2027-05-31', 1, 'ACTIVE')
                        """);
                assertThatThrownBy(() -> st.executeUpdate("""
                        INSERT INTO academic_years (college_id, code, name, start_date, end_date, is_current, status)
                        VALUES (1, 'AY-2027', '2027-28', '2027-06-01', '2028-05-31', 1, 'ACTIVE')
                        """))
                        .isInstanceOf(SQLException.class);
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
