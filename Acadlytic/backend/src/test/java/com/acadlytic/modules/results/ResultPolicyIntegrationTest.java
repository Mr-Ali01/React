package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.controller.CollegeResultPolicyController;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultPolicyIntegrationTest {
    private static final String ROOT = "/api/v1/college/results";
    private static final AcadlyticUserPrincipal OWNER = principal(1, Role.COLLEGE_OWNER, 1L);
    private static final AcadlyticUserPrincipal ADMIN = principal(2, Role.COLLEGE_ADMIN, 1L);
    private static final AcadlyticUserPrincipal OTHER = principal(3, Role.COLLEGE_OWNER, 2L);
    private static final AcadlyticUserPrincipal SUPER = principal(4, Role.SUPER_ADMIN, null);
    @TempDir
    static Path documentDirectory;
    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private MySQLContainer<?> container;
    private MySQLContainer<?> freshContainer;
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private JdbcTemplate jdbc;
    private ConfigurableApplicationContext runtime;
    private MockMvc mvc;
    private ObjectMapper json;
    private int nextPolicy;
    private boolean verifiedV17Compatibility;

    @BeforeAll
    void configure() throws Exception {
        String directory = System.getProperty("result.test.isolated-datadir");
        if (directory == null) {
            container = container("upgrade");
            freshContainer = container("fresh");
            upgraded = dataSource(container);
            fresh = dataSource(freshContainer);
        } else {
            upgraded = local("upgrade", directory);
            fresh = local("fresh", directory);
        }
        jdbc = new JdbcTemplate(upgraded);
        migrate(upgraded, "17");
        seed();
        try (ConfigurableApplicationContext legacy = start(upgraded, false)) {
            assertThat(legacy.containsBean("collegeResultReferenceController")).isFalse();
            assertThat(legacy.getBeansOfType(CollegeResultPolicyController.class)).isEmpty();
            MockMvc v17 = web(legacy);
            v17.perform(auth(get("/api/v1/college/academic-years"), OWNER)).andExpect(status().isOk());
            v17.perform(auth(get("/api/v1/college/students"), OWNER)).andExpect(status().isOk());
            verifiedV17Compatibility = true;
        }
        migrate(upgraded, "19");
        jdbc.update("""
                INSERT INTO result_authority (id,college_id,code,name,kind,evidence)
                VALUES (1,1,'RA1','Fixture One','INDEPENDENT','Synthetic'),
                       (2,2,'RA2','Fixture Two','AUTONOMOUS','Synthetic')
                """);
        jdbc.update("""
                INSERT INTO result_regulation (id,college_id,authority_id,code,revision,name,evidence)
                VALUES (1,1,1,'REG',1,'Fixture regulation','Synthetic')
                """);
        jdbc.update("INSERT INTO result_policy (college_id,code,name) VALUES (1,'FK-POLICY','Fixture FK')");
        migrate(fresh, "19");
        try (ConfigurableApplicationContext clean = start(fresh, true)) {
            assertThat(clean.getBeansOfType(CollegeResultPolicyController.class)).hasSize(1);
        }
        runtime = start(upgraded, true);
        mvc = web(runtime);
        json = runtime.getBean(ObjectMapper.class);
    }

    @AfterAll
    void close() {
        if (runtime != null) runtime.close();
        if (freshContainer != null) freshContainer.close();
        if (container != null) container.close();
    }

    @Test
    void upgradeAndFreshSchemasRetainTenantIntegrityAndV17Records() {
        assertThat(verifiedV17Compatibility).isTrue();
        for (JdbcTemplate database : List.of(jdbc, new JdbcTemplate(fresh))) {
            assertThat(database.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version='19' AND success",
                    Long.class)).isEqualTo(1);
            assertThat(database.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
                      AND table_type='BASE TABLE'
                    """, Long.class)).isEqualTo(60);
        }
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0007");
        assertThat(jdbc.queryForObject("SELECT status FROM curricula WHERE id=1", String.class)).isEqualTo("PUBLISHED");
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_policy_version (college_id,policy_id,revision)
                 SELECT 2,id,999 FROM result_policy WHERE code='FK-POLICY'
                """)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void ac01NoSetupLeavesApprovedWorkflowsAvailable() throws Exception {
        getJson(ROOT + "/setup-readiness", OTHER).andExpect(status().isOk())
                .andExpect(jsonPath("$.stagingAuthorized").value(false))
                .andExpect(jsonPath("$.stagingStatus").value("SETUP_REQUIRED"));
        getJson("/api/v1/college/academic-years", OTHER).andExpect(status().isOk());
        getJson("/api/v1/college/students", OTHER).andExpect(status().isOk());
    }

    @Test
    void ac02IncompleteDraftResumesAndCanBeReusedWithoutActivation() throws Exception {
        long policy = policy("REUSE", ADMIN);
        long draft = draft(policy, ADMIN);
        patch(draft, body(0, """
                {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Synthetic fixture evidence"}
                """), ADMIN).andExpect(status().isOk()).andExpect(jsonPath("$.version.version").value(1))
                .andExpect(jsonPath("$.validation.disposition").value("INCOMPLETE_CONFIGURATION"));
        getJson(ROOT + "/policy-drafts/" + draft, ADMIN).andExpect(jsonPath("$.configuration.mode").value("IMPORT_OFFICIAL"));
        postJson(ROOT + "/policy-drafts/" + draft + "/validate", "", ADMIN).andExpect(status().isOk());
        getJson(ROOT + "/setup-readiness?draftId=" + draft, ADMIN).andExpect(jsonPath("$.stagingAuthorized").value(false));
        postJson(ROOT + "/policies/" + policy + "/drafts", "{\"sourceVersionId\":" + draft
                + ",\"sourceExpectedVersion\":1}", OWNER).andExpect(status().isCreated())
                .andExpect(jsonPath("$.version.sourceVersionId").value(draft))
                .andExpect(jsonPath("$.version.sourceEditVersion").value(1))
                .andExpect(jsonPath("$.configuration.mode").value("IMPORT_OFFICIAL"));
        getJson(ROOT + "/policies/" + policy + "/versions", OWNER).andExpect(jsonPath("$.totalElements").value(2));
        assertThat(jdbc.queryForObject("SELECT version FROM result_policy_version WHERE id=?", Long.class, draft)).isEqualTo(1);
    }

    @Test
    void ac03SharedGradePointsAndConflictingAlias() throws Exception {
        long draft = draft(policy("GRADES", OWNER), OWNER);
        String base = """
                {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Synthetic","pointMin":"0","pointMax":"10",
                "metrics":[{"code":"GRADE","officialReported":true}],
                "gradeBands":[{"code":"A","label":"Grade A","points":"9","outcome":"PASS"},
                {"code":"B","label":"Grade B","points":"9","outcome":"FAIL"}]}
                """;
        patch(draft, body(0, base), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.configuration.gradeBands[1].points").value("9"));
        String alias = append(base, "\"gradeAliases\":[{\"code\":\" a \",\"gradeCode\":\"B\"}]");
        patch(draft, body(1, alias), OWNER).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("gradeAliases.A"));
        getJson(ROOT + "/policy-drafts/" + draft, OWNER).andExpect(jsonPath("$.version.version").value(1));
    }

    @Test
    void ac04OverlappingAndIncompleteRequiredRanges() throws Exception {
        long draft = draft(policy("BANDS", OWNER), OWNER);
        String base = """
                {"mode":"CALCULATE_FROM_DATA","sourceEvidence":"Synthetic","gradeBasis":"MARKS",
                 "gradeRangeMax":"100","requireGradeCoverage":true,
                 "metrics":[{"code":"MARKS","officialReported":true},{"code":"GRADE","derivedIntent":true}]}
                """;
        String gap = append(base, "\"gradeBands\":[" + band("F", "0", "49", true)
                + "," + band("P", "50", "100", true) + "]");
        patch(draft, body(0, gap), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.validation.disposition").value("INCOMPLETE_CONFIGURATION"));
        String overlap = append(base, "\"gradeBands\":[" + band("F", "0", "50", true)
                + "," + band("P", "50", "100", true) + "]");
        patch(draft, body(1, overlap), OWNER).andExpect(status().isBadRequest());
        String complete = append(base, "\"gradeBands\":[" + band("F", "0", "50", false)
                + "," + band("P", "50", "100", true) + "]");
        patch(draft, body(1, complete), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.validation.disposition").value("SUPPORTED"));
    }

    @Test
    void ac05PlainDecimalRoundTripAndPrecisionBounds() throws Exception {
        long draft = draft(policy("DECIMAL", OWNER), OWNER);
        String base = """
                {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Synthetic","pointMin":"0","pointMax":"10",
                "metrics":[{"code":"GRADE","officialReported":true}],
                "gradeBands":[{"code":"A","label":"Grade A","points":"9.1234567891"}]}
                """;
        patch(draft, body(0, base), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.configuration.gradeBands[0].points").value("9.1234567891"));
        for (String invalid : List.of("\"9.12345678911\"", "\"9e0\"", "9.1234567891")) {
            patch(draft, body(1, base.replace("\"9.1234567891\"", invalid)), OWNER).andExpect(status().isBadRequest());
        }
        patch(draft, body(1, base.replace("\"10\"", "\"8\"")), OWNER).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT points FROM result_grade_band WHERE policy_version_id=?", java.math.BigDecimal.class,
                draft)).isEqualByComparingTo("9.1234567891");
    }

    @Test
    void ac06AssessmentWeightsPassingAndNonCreditIndependence() throws Exception {
        long draft = draft(policy("COMPONENTS", OWNER), OWNER);
        String config = """
                {"mode":"CALCULATE_FROM_DATA","sourceEvidence":"Synthetic","aggregatePass":"25","creditRule":"NO_CREDIT",
                "intermediateRounding":{"scale":6,"mode":"HALF_UP"},"outputRounding":{"scale":2,"mode":"HALF_EVEN"},
                "components":[{"code":"VIVA","label":"Viva","type":"ORAL","unitType":"LAB","requirementType":"NON_CREDIT",
                "minimum":"0","maximum":"50","weight":"0.5","passThreshold":"10","required":true},
                {"code":"PROJECT","label":"Project","type":"PRACTICAL","unitType":"PROJECT","maximum":"50","weight":"0.5"}],
                "metrics":[{"code":"MARKS","derivedIntent":true}],
                "rules":[{"output":"MARKS","family":"WEIGHTED_COMPONENTS","evidenceStatus":"VERIFIED",
                "sourceEvidence":"Synthetic verified","parameters":{"componentCodes":["VIVA","PROJECT"]}}]}
                """;
        patch(draft, body(0, config), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.validation.disposition").value("SUPPORTED"))
                .andExpect(jsonPath("$.configuration.components[0].creditEligible").value(false));
        patch(draft, body(1, config.replace("\"required\":true", "\"required\":true,\"creditEligible\":true")),
                OWNER).andExpect(status().isBadRequest());
        patch(draft, body(1, config.replace("\"weight\":\"0.5\"", "\"weight\":\"0.6\"")), OWNER)
                .andExpect(status().isBadRequest());
    }

    @Test
    void ac07ContradictoryConversionPreservesOfficialMetricSupport() throws Exception {
        long draft = draft(policy("RULES", OWNER), OWNER);
        String config = """
                {"mode":"IMPORT_AND_VERIFY","sourceEvidence":"Synthetic contradictory evidence case",
                "intermediateRounding":{"scale":6,"mode":"HALF_UP"},"outputRounding":{"scale":2,"mode":"HALF_EVEN"},
                "metrics":[{"code":"CGPA","officialReported":true},{"code":"PERCENTAGE","officialReported":true,"derivedIntent":true}],
                "rules":[{"output":"PERCENTAGE","family":"LINEAR_OFFSET","evidenceStatus":"CONTRADICTORY",
                "sourceEvidence":"Synthetic conflict","parameters":{"input":"CGPA","factor":"10","offset":"0"}}]}
                """;
        patch(draft, body(0, config), OWNER).andExpect(status().isOk())
                .andExpect(jsonPath("$.validation.metrics[1].officialDisposition").value("SUPPORTED"))
                .andExpect(jsonPath("$.validation.metrics[1].calculationDisposition").value("UNSUPPORTED_OPERATION"));
        getJson(ROOT + "/setup-readiness?draftId=" + draft, OWNER)
                .andExpect(jsonPath("$.stagingStatus").value("UNSUPPORTED_OPERATION"));
        patch(draft, body(1, config.replace("LINEAR_OFFSET", "SCRIPT")), OWNER).andExpect(status().isBadRequest());
        patch(draft, body(1, config.replace("\"offset\":\"0\"", "\"offset\":\"0\",\"script\":\"ignored?\"")), OWNER)
                .andExpect(status().isBadRequest());
    }

    @Test
    void ac08DisplayOnlyPreservesAcademicRows() throws Exception {
        long draft = draft(policy("DISPLAY", OWNER), OWNER);
        patch(draft, body(0, """
                {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Synthetic",
                "metrics":[{"code":"CGPA","officialReported":true}]}
                """), OWNER).andExpect(status().isOk());
        Long metricId = jdbc.queryForObject("SELECT id FROM result_metric WHERE policy_version_id=?", Long.class, draft);
        patch(draft, """
                {"expectedVersion":1,"displayPreferences":[{"metricCode":"CGPA","decimalPlaces":3}]}
                """, ADMIN).andExpect(status().isOk()).andExpect(jsonPath("$.displayPreferences[0].decimalPlaces").value(3));
        assertThat(jdbc.queryForObject("SELECT id FROM result_metric WHERE policy_version_id=?", Long.class, draft))
                .isEqualTo(metricId);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM result_calculation_rule WHERE policy_version_id=?", Long.class, draft))
                .isZero();
    }

    @Test
    void ac09GradeOnlyAndInterimStatusStayNonNumeric() throws Exception {
        long draft = draft(policy("INTERIM", OWNER), OWNER);
        patch(draft, body(0, """
                {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Synthetic","metrics":[{"code":"GRADE","officialReported":true},
                {"code":"EXCEPTIONAL_STATUS","officialReported":true}],
                "gradeBands":[{"code":"P","label":"Pass","outcome":"PASS"}],
                "exceptionalStatuses":[{"code":"W","label":"Withheld","category":"WITHHELD"},
                {"code":"A","label":"Absent","category":"ABSENT"}]}
                """), OWNER).andExpect(status().isOk()).andExpect(jsonPath("$.validation.disposition").value("SUPPORTED"))
                .andExpect(jsonPath("$.configuration.gradeBands[0].points").doesNotExist())
                .andExpect(jsonPath("$.configuration.exceptionalStatuses[0].category").value("WITHHELD"));
        getJson(ROOT + "/setup-readiness?draftId=" + draft, OWNER)
                .andExpect(jsonPath("$.stagingStatus").value("POLICY_ASSIGNMENT_REQUIRED"))
                .andExpect(jsonPath("$.stagingAuthorized").value(false));
    }

    @Test
    void tenantRoleCsrfStaleAndSealedProtection() throws Exception {
        long policy = policy("SECURITY", OWNER);
        long draft = draft(policy, ADMIN);
        getJson(ROOT + "/policy-drafts/" + draft, OTHER).andExpect(status().isNotFound());
        getJson(ROOT + "/policies", SUPER).andExpect(status().isForbidden());
        mvc.perform(auth(post(ROOT + "/policies"), OWNER).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"NO-CSRF\",\"name\":\"Denied\"}")).andExpect(status().isForbidden());
        patch(draft, body(0, "{\"mode\":\"IMPORT_OFFICIAL\",\"authorityId\":1,\"regulationId\":1}"), OWNER)
                .andExpect(status().isOk());
        patch(draft, body(0, "{\"mode\":\"IMPORT_OFFICIAL\"}"), OWNER).andExpect(status().isConflict());
        patch(draft, body(1, "{\"authorityId\":2}"), OWNER).andExpect(status().isNotFound());
        jdbc.update("UPDATE result_policy_version SET state='SEALED' WHERE id=?", draft);
        patch(draft, body(1, "{\"mode\":\"IMPORT_OFFICIAL\"}"), OWNER).andExpect(status().isConflict());
        Long copy = read(postJson(ROOT + "/policies/" + policy + "/drafts", "{\"sourceVersionId\":" + draft + "}", OWNER),
                201).path("version").path("id").asLong();
        assertThat(jdbc.queryForObject("SELECT source_version_id FROM result_policy_version WHERE id=?", Long.class, copy))
                .isEqualTo(draft);
    }

    @Test
    void databaseFailureRollsBackDraftVersionAndPartialAggregate() throws Exception {
        long draft = draft(policy("ROLLBACK", OWNER), OWNER);
        patch(draft, body(0, "{\"mode\":\"IMPORT_OFFICIAL\",\"sourceEvidence\":\"Original\"}"), OWNER)
                .andExpect(status().isOk());
        jdbc.execute("""
                CREATE TRIGGER test_r72_rollback BEFORE INSERT ON result_metric FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Isolated rollback test'
                """);
        try {
            patch(draft, body(1, """
                    {"mode":"IMPORT_OFFICIAL","sourceEvidence":"Replacement",
                    "metrics":[{"code":"CGPA","officialReported":true}]}
                    """), OWNER).andExpect(status().is5xxServerError());
        } finally {
            jdbc.execute("DROP TRIGGER test_r72_rollback");
        }
        getJson(ROOT + "/policy-drafts/" + draft, OWNER).andExpect(jsonPath("$.version.version").value(1))
                .andExpect(jsonPath("$.configuration.sourceEvidence").value("Original"));
    }

    private static AcadlyticUserPrincipal principal(long id, Role role, Long college) {
        return new AcadlyticUserPrincipal(id, "r72-" + id + "@example.com", role, college);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, AcadlyticUserPrincipal user) {
        return request.session(new MockHttpSession()).with(user(user));
    }

    private ResultActions getJson(String path, AcadlyticUserPrincipal user) throws Exception {
        return mvc.perform(auth(get(path), user));
    }

    private ResultActions postJson(String path, String payload, AcadlyticUserPrincipal user) throws Exception {
        return mvc.perform(withCsrf(auth(post(path), user))
                .contentType(MediaType.APPLICATION_JSON).content(payload));
    }

    private ResultActions patch(long id, String payload, AcadlyticUserPrincipal user) throws Exception {
        return mvc.perform(withCsrf(auth(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                ROOT + "/policy-drafts/" + id), user))
                .contentType(MediaType.APPLICATION_JSON).content(payload));
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request) throws Exception {
        Cookie token = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return request.cookie(token).header("X-XSRF-TOKEN", token.getValue());
    }

    private JsonNode read(ResultActions response, int http) throws Exception {
        var actual = response.andReturn().getResponse();
        assertThat(actual.getStatus()).as("HTTP response: %s", actual.getContentAsString()).isEqualTo(http);
        return json.readTree(actual.getContentAsString());
    }

    private long policy(String code, AcadlyticUserPrincipal user) throws Exception {
        return read(postJson(ROOT + "/policies", json.writeValueAsString(Map.of(
                "code", code + "-" + ++nextPolicy, "name", "Synthetic policy")), user), 201).path("id").asLong();
    }

    private long draft(long policy, AcadlyticUserPrincipal user) throws Exception {
        return read(postJson(ROOT + "/policies/" + policy + "/drafts", "{}", user), 201).path("version").path("id").asLong();
    }

    private static String body(long version, String configuration) {
        return "{\"expectedVersion\":" + version + ",\"configuration\":" + configuration + "}";
    }

    private static String append(String object, String field) {
        String trimmed = object.strip();
        return trimmed.substring(0, trimmed.length() - 1) + "," + field + "}";
    }

    private static String band(String code, String lower, String upper, boolean inclusive) {
        return """
                {"code":"%s","label":"Synthetic %s","lower":"%s","upper":"%s","lowerInclusive":true,"upperInclusive":%s}
                """.formatted(code, code, lower, upper, inclusive);
    }

    private static MockMvc web(ConfigurableApplicationContext context) {
        return webAppContextSetup((WebApplicationContext) context).apply(springSecurity()).build();
    }

    private static ConfigurableApplicationContext start(DriverManagerDataSource database, boolean enabled) {
        return new SpringApplicationBuilder(AcadlyticApplication.class).run("--server.port=0",
                "--server.address=127.0.0.1", "--spring.profiles.active=dev", "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never", "--app.scheduling.enabled=false", "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + database.getUrl(), "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(), "--app.results.references.enabled=" + enabled,
                "--app.results.policies.enabled=" + enabled, "--spring.jpa.hibernate.ddl-auto=validate",
                "--acadlytic.documents.storage-dir=" + documentDirectory);
    }

    private DriverManagerDataSource local(String profile, String dir) {
        Path directory = Path.of(dir).toAbsolutePath().normalize();
        assertThat(directory.getParent().getFileName().toString()).startsWith("acadlytic-71-");
        assertThat(directory.startsWith(Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize())).isTrue();
        String endpoint = "jdbc:mysql://127.0.0.1:33371/";
        JdbcTemplate server = new JdbcTemplate(new DriverManagerDataSource(endpoint + "?sslMode=DISABLED", "root", ""));
        assertThat(Path.of(server.queryForObject("SELECT @@datadir", String.class)).toAbsolutePath().normalize())
                .isEqualTo(directory);
        assertThat(server.queryForObject("SELECT VERSION()", String.class)).startsWith("8.4.0");
        String schema = "acadlytic_72_" + profile + "_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        return new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
    }

    private static MySQLContainer<?> container(String profile) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_72_" + profile)
                .withCommand("--lower-case-table-names=1", "--log-bin-trust-function-creators=1");
        mysql.start();
        return mysql;
    }

    private static DriverManagerDataSource dataSource(MySQLContainer<?> mysql) {
        return new DriverManagerDataSource(mysql.getJdbcUrl(), mysql.getUsername(), mysql.getPassword());
    }

    private static void migrate(DriverManagerDataSource database, String target) {
        Flyway.configure().dataSource(database).locations("classpath:db/migration").target(target).load().migrate();
    }

    private void seed() {
        jdbc.update("""
                INSERT INTO colleges (id,name,code,approval_status,status)
                VALUES (1,'Policy fixture','R721','APPROVED','ACTIVE'),(2,'Second fixture','R722','APPROVED','ACTIVE')
                """);
        for (AcadlyticUserPrincipal principal : List.of(OWNER, ADMIN, OTHER, SUPER)) {
            jdbc.update("""
                    INSERT INTO users (id,college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                    VALUES (?,?,?,'unused','Policy','Fixture',?,'ACTIVE',CURRENT_TIMESTAMP)
                    """, principal.getUserId(), principal.getCollegeId(), principal.getUsername(), principal.getRole().name());
        }
        jdbc.update("INSERT INTO courses (id,college_id,code,name,degree_type,duration_semesters) VALUES (1,1,'PG','Course','PG',4)");
        jdbc.update("""
                INSERT INTO curricula (id,college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES (1,1,1,1,'v1','PG','Course','PG',4,'PUBLISHED')
                """);
        jdbc.update("""
                INSERT INTO academic_years (id,college_id,code,name,start_date,end_date)
                VALUES (1,1,'2025','Fixture','2025-07-01','2026-07-01')
                """);
        jdbc.update("""
                INSERT INTO course_batches (id,college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES (1,1,1,1,1,'B1','Fixture Batch',20)
                """);
        jdbc.update("INSERT INTO students (id,college_id,student_code,full_name,status) VALUES (1,1,'S7','Fixture','ACTIVE')");
        jdbc.update("""
                INSERT INTO student_enrollments (id,college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status) VALUES (1,1,1,1,1,1,1,'0007','ACTIVE')
                """);
    }
}
