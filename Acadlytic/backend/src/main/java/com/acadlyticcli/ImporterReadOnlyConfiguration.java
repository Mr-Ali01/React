package com.acadlyticcli;

import com.acadlytic.modules.academic.importer.GenericAcademicDatasetImporter;
import com.acadlytic.modules.academic.repository.UniversityRepository;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import javax.sql.DataSource;
import java.util.Map;
import java.util.Objects;

/** Outside com.acadlytic component scan: only the explicit CLI registers this configuration. */
@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(basePackageClasses = UniversityRepository.class)
@EnableTransactionManagement
@Import(GenericAcademicDatasetImporter.class)
public class ImporterReadOnlyConfiguration {
    public record ConnectionSettings(String endpoint, String user, String password, boolean readOnly) {
        public ConnectionSettings(String endpoint, String user, String password) { this(endpoint, user, password, true); }
        public static ConnectionSettings fromEnvironment(String expectedEndpoint) {
            return fromEnvironment(expectedEndpoint, true);
        }
        public static ConnectionSettings fromEnvironment(String expectedEndpoint, boolean readOnly) {
            String endpoint = System.getenv("ACADLYTIC_IMPORT_JDBC_URL");
            String user = System.getenv(readOnly ? "ACADLYTIC_IMPORT_DB_USER" : "ACADLYTIC_IMPORT_WRITE_DB_USER");
            String password = System.getenv(readOnly ? "ACADLYTIC_IMPORT_DB_PASSWORD" : "ACADLYTIC_IMPORT_WRITE_DB_PASSWORD");
            if (!Objects.equals(expectedEndpoint, endpoint) || endpoint == null
                    || !endpoint.matches("jdbc:mysql://[A-Za-z0-9.\\-:\\[\\]]+/[A-Za-z0-9_]+")
                    || user == null || user.isBlank() || password == null) throw new IllegalArgumentException("Explicit plain JDBC endpoint and read-only credentials required");
            return new ConnectionSettings(endpoint, user, password, readOnly);
        }
        @Override public String toString() { return "Importer connection settings (credentials redacted)"; }
    }

    @Bean(destroyMethod = "close")
    HikariDataSource dataSource(ConnectionSettings settings) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(settings.endpoint());
        config.setUsername(settings.user());
        config.setPassword(settings.password());
        config.setReadOnly(settings.readOnly());
        config.setMaximumPoolSize(2);
        config.setMinimumIdle(0);
        config.setConnectionTimeout(10000);
        config.addDataSourceProperty("connectionTimeZone", "UTC");
        // Local development/test only may use MySQL public-key retrieval; remote connections require verified TLS.
        boolean local = settings.endpoint().matches("jdbc:mysql://(?:localhost|127\\.0\\.0\\.1|\\[::1\\])(?::[0-9]+)?/.*");
        config.addDataSourceProperty("sslMode", local ? "PREFERRED" : "VERIFY_IDENTITY");
        config.addDataSourceProperty("allowPublicKeyRetrieval", Boolean.toString(local));
        return new HikariDataSource(config);
    }

    @Bean LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource dataSource) {
        var em = new LocalContainerEntityManagerFactoryBean();
        em.setDataSource(dataSource);
        em.setPackagesToScan("com.acadlytic.modules.academic.entity");
        var vendor = new HibernateJpaVendorAdapter();
        vendor.setGenerateDdl(false);
        em.setJpaVendorAdapter(vendor);
        em.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", "none", "jakarta.persistence.schema-generation.database.action", "none", "hibernate.jdbc.time_zone", "UTC", "hibernate.connection.handling_mode", "DELAYED_ACQUISITION_AND_HOLD"));
        return em;
    }
    @Bean JpaTransactionManager transactionManager(EntityManagerFactory emf, DataSource ds) {
        var manager = new JpaTransactionManager(emf);
        manager.setDataSource(ds);
        return manager;
    }
    @Bean JdbcTemplate jdbcTemplate(DataSource ds) { return new JdbcTemplate(ds); }
}
