package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.service.PolicyAssignmentService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultGovernanceIntegrationTest {
    private static final String ROOT = "/api/v1/college/results";
    @TempDir
    static Path documentDirectory;
    private final String suffix = Long.toUnsignedString(System.nanoTime(), 36);
    private MySQLContainer<?> container;
    private MySQLContainer<?> freshContainer;
    private DriverManagerDataSource upgraded;
    private DriverManagerDataSource fresh;
    private ConfigurableApplicationContext runtime;
    private JdbcTemplate jdbc;
    private MockMvc mvc;
    private ObjectMapper json;
    private int tenantSequence = 10;
    private int policySequence;

    private record Fixture(long college, AcadlyticUserPrincipal owner, AcadlyticUserPrincipal admin,
                           long authority, long regulation, long year, List<Long> courses) {}
    private record Draft(long id, long version) {}
    private record Review(long id, String digest, Long version, JsonNode result) {}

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
        seedLegacy();
        try (ConfigurableApplicationContext legacy = start(upgraded, false)) {
            assertThat(legacy.containsBean("collegeResultGovernanceController")).isFalse();
            assertThat(legacy.containsBean("collegeResultPolicyController")).isFalse();
            assertThat(legacy.containsBean("collegeResultReferenceController")).isFalse();
            MockMvc old = web(legacy);
            AcadlyticUserPrincipal owner = principal(1, Role.COLLEGE_OWNER, 1L);
            old.perform(auth(get("/api/v1/college/academic-years"), owner)).andExpect(status().isOk());
            old.perform(auth(get("/api/v1/college/students"), owner)).andExpect(status().isOk());
        }
        migrate(upgraded, "19");
        jdbc.update("""
                INSERT INTO result_authority (id,college_id,code,name,kind,evidence)
                VALUES (1,1,'LEGACY-AUTH','Legacy authority','INDEPENDENT','Synthetic pre-V20 fixture')
                """);
        jdbc.update("INSERT INTO result_policy (id,college_id,code,name) VALUES (1,1,'LEGACY','Legacy reusable policy')");
        jdbc.update("""
                INSERT INTO result_policy_version (id,college_id,policy_id,revision,mode,source_evidence)
                VALUES (1,1,1,1,'IMPORT_OFFICIAL','Synthetic pre-V20 fixture')
                """);
        jdbc.update("INSERT INTO result_metric (college_id,policy_version_id,code,official_reported,derived_intent) VALUES (1,1,'GRADE',1,0)");
        migrate(upgraded, "20");
        migrate(fresh, "20");
        try (ConfigurableApplicationContext clean = start(fresh, true)) {
            assertThat(clean.containsBean("collegeResultGovernanceController")).isTrue();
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
    void bothMigrationPathsPreserveVersionedConfigurationAndLegacyRecords() throws Exception {
        for (JdbcTemplate database : List.of(jdbc, new JdbcTemplate(fresh))) {
            assertThat(database.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE version='20' AND success",
                    Long.class)).isEqualTo(1);
            assertThat(database.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()
                      AND table_type='BASE TABLE'
                    """, Long.class)).isEqualTo(66);
        }
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0007");
        assertThat(jdbc.queryForObject("SELECT status FROM curricula WHERE id=1", String.class)).isEqualTo("PUBLISHED");
        assertThat(jdbc.queryForObject("SELECT code FROM result_authority WHERE id=1", String.class)).isEqualTo("LEGACY-AUTH");
        getJson(ROOT + "/policy-drafts/1", principal(1, Role.COLLEGE_OWNER, 1L))
                .andExpect(jsonPath("$.configuration.metrics[0].code").value("GRADE"));
        assertThat(count("result_global_default", 1)).isZero();
    }

    @Test
    void ac01InitialReviewedCompatibilityAndNewCourseInheritance() throws Exception {
        Fixture fixture = fixture(3);
        long compatible = fixture.courses().getFirst();
        long unresolved = fixture.courses().get(1);
        long mismatch = fixture.courses().getLast();
        jdbc.update("DELETE FROM result_authority_scope WHERE college_id=? AND course_id=?", fixture.college(), unresolved);
        jdbc.update("DELETE FROM result_authority_scope WHERE college_id=? AND course_id=?", fixture.college(), mismatch);
        jdbc.update("""
                INSERT INTO result_regulation(college_id,authority_id,code,revision,name,evidence)
                VALUES (?,?,'REG-OTHER',1,'Other regulation','Synthetic')
                """, fixture.college(), fixture.authority());
        addScope(fixture, mismatch, last("result_regulation", fixture.college()));
        Draft draft = draft(fixture, true, false);
        assertThat(assignment(fixture, compatible).path("status").asText()).isEqualTo("POLICY_UNCONFIGURED");
        Review rejected = preview(fixture, "GLOBAL", draft, List.of(selection(mismatch, false)));
        assertThat(rejected.result().path("selectedEligibleCourses").asInt()).isZero();
        assertThat(rejected.result().path("courses").get(2).path("applicability").asText())
                .isEqualTo("POLICY_INCOMPATIBLE");
        activate(fixture.owner(), rejected, "bad", true).andExpect(status().isConflict());
        Review preview = preview(fixture, "GLOBAL", draft, List.of(selection(compatible, false)));
        assertThat(preview.result().path("applicableCourses").asInt()).isEqualTo(1);
        assertThat(preview.result().path("distinctStudents").asInt()).isZero();
        assertThat(preview.result().path("resultCandidates").asText()).isEqualTo("NOT_IMPLEMENTED");
        activate(fixture.owner(), preview, "initial", true).andExpect(status().isOk());
        assertThat(count("result_global_default", fixture.college())).isEqualTo(1);
        assertThat(assignment(fixture, compatible).path("kind").asText()).isEqualTo("INHERITED");
        assertThat(assignment(fixture, mismatch).path("status").asText()).isEqualTo("POLICY_UNCONFIGURED");
        assertThat(assignment(fixture, unresolved).path("status").asText()).isEqualTo("POLICY_UNCONFIGURED");
        long newCourse = course(fixture, fixture.regulation());
        assertThat(assignment(fixture, newCourse).path("policyVersionId").asLong()).isEqualTo(draft.id());
        assertThat(count("result_policy_assignment", fixture.college())).isEqualTo(1);
        getJson(ROOT + "/setup-readiness", fixture.owner()).andExpect(jsonPath("$.stagingStatus").value("ACTIVE_GLOBAL_DEFAULT"))
                .andExpect(jsonPath("$.stagingAuthorized").value(false));
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_global_default (college_id,policy_version_id,activation_id)
                SELECT college_id,policy_version_id,activation_id FROM result_global_default WHERE college_id=?
                """, fixture.college())).isInstanceOf(DataIntegrityViolationException.class);
        Fixture other = fixture(0);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_global_default (college_id,policy_version_id,activation_id)
                SELECT ?,policy_version_id,activation_id FROM result_global_default WHERE college_id=?
                """, other.college(), fixture.college())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void ac02And03SelectiveGlobalUpdateRetainsOldPolicyCustomAndDisplay() throws Exception {
        Fixture f = fixture(3);
        long selected = f.courses().get(0);
        long excluded = f.courses().get(1);
        long custom = f.courses().get(2);
        Draft initial = draft(f, true, false);
        activate(f.owner(), preview(f, "GLOBAL", initial, f.courses().stream().map(id -> selection(id, false)).toList()),
                "initial", true).andExpect(status().isOk());
        Draft override = draft(f, true, true);
        activate(f.owner(), preview(f, "CUSTOM", override, List.of(selection(custom, false))),
                "custom", true).andExpect(status().isOk());
        int beforeIntent = count("result_recalculation_intent", f.college());
        mutate(patch(ROOT + "/display-preferences/" + custom), f.admin(), Map.of(
                "preferences", List.of(Map.of("metricCode", "MARKS", "decimalPlaces", 3))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        assertThat(count("result_recalculation_intent", f.college())).isEqualTo(beforeIntent);
        long sealedVersion = jdbc.queryForObject("SELECT version FROM result_policy_version WHERE id=?", Long.class, override.id());
        Draft change = draft(f, true, true);
        Review impact = preview(f, "GLOBAL", change, List.of(selection(selected, false)));
        assertThat(impact.result().path("retainedCourses").asInt()).isEqualTo(1);
        assertThat(impact.result().path("preservedCustomCourses").asInt()).isEqualTo(1);
        activate(f.owner(), impact, "next", true).andExpect(status().isOk());
        assertThat(assignment(f, selected).path("policyVersionId").asLong()).isEqualTo(change.id());
        assertThat(assignment(f, excluded).path("kind").asText()).isEqualTo("RETAINED");
        assertThat(assignment(f, excluded).path("policyVersionId").asLong()).isEqualTo(initial.id());
        JsonNode remaining = assignment(f, custom);
        assertThat(remaining.path("kind").asText()).isEqualTo("CUSTOM");
        assertThat(remaining.path("policyVersionId").asLong()).isEqualTo(override.id());
        assertThat(remaining.path("display").path("preferences").get(0).path("decimalPlaces").asInt()).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT version FROM result_policy_version WHERE id=?", Long.class, override.id()))
                .isEqualTo(sealedVersion);
    }

    @Test
    void ac04CustomReplacementAndForwardRestorationRequireOwnerAndReview() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        Draft initial = draft(f, true, false);
        activate(f.owner(), preview(f, "GLOBAL", initial, List.of(selection(course, false))), "global", true)
                .andExpect(status().isOk());
        Draft custom = draft(f, true, true);
        activate(f.owner(), preview(f, "CUSTOM", custom, List.of(selection(course, false))), "custom", true)
                .andExpect(status().isOk());
        Draft replacement = draft(f, true, false);
        Review unauthorizedSelection = preview(f, "CUSTOM", replacement, List.of(selection(course, false)));
        activate(f.owner(), unauthorizedSelection, "rejected-selection", true).andExpect(status().isConflict());
        Review impact = preview(f, "CUSTOM", replacement, List.of(selection(course, true)));
        activate(f.admin(), impact, "admin", true).andExpect(status().isForbidden());
        activate(f.owner(), impact, "replace", true).andExpect(status().isOk());
        assertThat(assignment(f, course).path("policyVersionId").asLong()).isEqualTo(replacement.id());
        int revisions = count("result_policy_version", f.college());
        Review restore = preview(f, "RESTORE_INHERITANCE", null, List.of(selection(course, true)));
        activate(f.owner(), restore, "restore", true).andExpect(status().isOk());
        assertThat(assignment(f, course).path("kind").asText()).isEqualTo("INHERITED");
        assertThat(assignment(f, course).path("policyVersionId").asLong()).isEqualTo(initial.id());
        assertThat(count("result_policy_version", f.college())).isEqualTo(revisions);
        assertThat(count("result_policy_assignment", f.college())).isEqualTo(4);
    }

    @Test
    void ac06And08ZeroImpactConfirmationCancellationAndPermissions() throws Exception {
        Fixture f = fixture(0);
        Draft draft = draft(f, false, false);
        getJson(ROOT + "/setup-readiness", f.owner()).andExpect(jsonPath("$.stagingAuthorized").value(false));
        Review impact = preview(f, "GLOBAL", draft, List.of());
        assertThat(impact.result().path("applicableCourses").asInt()).isZero();
        mutate(post(ROOT + "/policy-activations"), f.owner(), activationPayload(
                new Review(99999, impact.digest(), impact.version(), impact.result()), "missing", true))
                .andExpect(status().isNotFound());
        activate(f.owner(), impact, "cancelled", false).andExpect(status().isBadRequest());
        activate(f.admin(), impact, "denied", true).andExpect(status().isForbidden());
        assertThat(count("result_global_default", f.college())).isZero();
        activate(f.owner(), impact, "approved-zero", true).andExpect(status().isOk());
        assertThat(count("result_recalculation_intent", f.college())).isZero();
    }

    @Test
    void ac07DraftScopeExpiryAndAmbiguousAuthorityBlockStaleActivation() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        Draft draft = draft(f, true, false);
        Review beforeEdit = preview(f, "GLOBAL", draft, List.of(selection(course, false)));
        JsonNode edited = read(mutate(patch(ROOT + "/policy-drafts/" + draft.id()), f.owner(), Map.of(
                "expectedVersion", draft.version(), "displayPreferences", List.of(Map.of("metricCode", "MARKS",
                        "decimalPlaces", 2)))), 200);
        activate(f.owner(), beforeEdit, "old-draft", true).andExpect(status().isConflict());
        Draft next = new Draft(draft.id(), edited.path("version").path("version").asLong());
        Review beforeScopeEdit = preview(f, "GLOBAL", next, List.of(selection(course, false)));
        jdbc.update("UPDATE result_authority_scope SET version=version+1 WHERE college_id=? AND course_id=?", f.college(), course);
        activate(f.owner(), beforeScopeEdit, "old-scope", true).andExpect(status().isConflict());
        Review expiring = preview(f, "GLOBAL", next, List.of(selection(course, false)));
        jdbc.update("""
                UPDATE result_policy_impact SET created_at=CURRENT_TIMESTAMP(6)-INTERVAL 2 DAY,
                expires_at=CURRENT_TIMESTAMP(6)-INTERVAL 1 DAY WHERE id=?
                """, expiring.id());
        activate(f.owner(), expiring, "expired", true).andExpect(status().isConflict());
        addScope(f, course, f.regulation());
        Review ambiguous = preview(f, "GLOBAL", next, List.of(selection(course, false)));
        assertThat(ambiguous.result().path("courses").get(0).path("applicability").asText())
                .isEqualTo("ACADEMIC_SCOPE_AMBIGUOUS");
        activate(f.owner(), ambiguous, "ambiguous", true).andExpect(status().isConflict());
        assertThat(count("result_global_default", f.college())).isZero();
    }

    @Test
    void ac05And09HistoricalBindingAndSealedRulesAreStableAcrossGlobalChanges() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        Draft initial = draft(f, true, false);
        activate(f.owner(), preview(f, "GLOBAL", initial, List.of(selection(course, false))), "initial", true)
                .andExpect(status().isOk());
        long exam = createExam(f, course);
        PolicyBinding original = resolve(f, exam, null);
        Draft change = draft(f, true, true);
        assertThat(resolve(f, exam, null)).usingRecursiveComparison().ignoringFields("resolvedAt").isEqualTo(original);
        Review impact = preview(f, "GLOBAL", change, List.of(selection(course, false)));
        assertThat(impact.result().path("distinctStudents").asInt()).isEqualTo(1);
        assertThat(impact.result().path("distinctEnrollments").asInt()).isEqualTo(1);
        activate(f.owner(), impact, "change", true).andExpect(status().isOk());
        assertThat(resolve(f, exam, original)).isEqualTo(original);
        assertThat(resolve(f, exam, null).policyVersionId()).isEqualTo(change.id());
        mutate(patch(ROOT + "/policy-drafts/" + initial.id()), f.owner(), Map.of("expectedVersion", 2,
                "displayPreferences", List.of())).andExpect(status().isConflict());
        getJson(ROOT + "/policy-comparisons?beforeVersionId=" + initial.id() + "&afterVersionId=" + change.id(), f.admin())
                .andExpect(jsonPath("$.differences[0].field").value("metrics"));
    }

    @Test
    void ac10AuditDeferredIntentReplayAndTenantFence() throws Exception {
        Fixture f = fixture(1);
        Fixture other = fixture(0);
        long course = f.courses().getFirst();
        Draft old = draft(f, true, false);
        activate(f.owner(), preview(f, "GLOBAL", old, List.of(selection(course, false))), "initial", true)
                .andExpect(status().isOk());
        Draft next = draft(f, true, true);
        Review review = preview(f, "GLOBAL", next, List.of(selection(course, false)));
        activate(other.owner(), review, "other", true).andExpect(status().isNotFound());
        JsonNode committed = read(activate(f.owner(), review, "replay", true), 200);
        assertThat(read(activate(f.owner(), review, "replay", true), 200)).isEqualTo(committed);
        mutate(post(ROOT + "/policy-activations"), f.owner(), changeReason(review, "replay"))
                .andExpect(status().isConflict());
        assertThat(count("result_policy_activation", f.college())).isEqualTo(2);
        assertThat(count("result_recalculation_intent", f.college())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT state FROM result_recalculation_intent WHERE college_id=?",
                String.class, f.college())).isEqualTo("DEFERRED");
        getJson(ROOT + "/audit-events", f.admin()).andExpect(jsonPath("$.items[0].action").value("RESULT_POLICY_ACTIVATED"))
                .andExpect(jsonPath("$.items[0].metadata.afterVersionId").value(next.id()))
                .andExpect(jsonPath("$.items[0].metadata.selectedCourseIds[0]").value(course));
        getJson(ROOT + "/audit-events", other.admin()).andExpect(jsonPath("$.totalElements").value(0));
        getJson(ROOT + "/audit-events", principal(4, Role.SUPER_ADMIN, null)).andExpect(status().isForbidden());
    }

    @Test
    void concurrentConfirmationsYieldOneReceiptAndFailedCommitRollsBack() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        Draft initial = draft(f, true, false);
        Review impact = preview(f, "GLOBAL", initial, List.of(selection(course, false)));
        try (var threads = Executors.newFixedThreadPool(2)) {
            var pending = new CountDownLatch(1);
            var first = threads.submit(() -> {
                pending.await();
                return activate(f.owner(), impact, "one", true).andReturn().getResponse().getStatus();
            });
            var second = threads.submit(() -> {
                pending.await();
                return activate(f.owner(), impact, "two", true).andReturn().getResponse().getStatus();
            });
            pending.countDown();
            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }
        assertThat(count("result_policy_activation", f.college())).isEqualTo(1);
        Draft change = draft(f, true, true);
        Review failing = preview(f, "GLOBAL", change, List.of(selection(course, false)));
        jdbc.execute("""
                CREATE TRIGGER test_r73_rollback BEFORE INSERT ON result_recalculation_intent FOR EACH ROW
                SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='Synthetic V20 rollback test'
                """);
        try {
            activate(f.owner(), failing, "rolled-back", true).andExpect(status().is5xxServerError());
        } finally {
            jdbc.execute("DROP TRIGGER test_r73_rollback");
        }
        assertThat(count("result_policy_activation", f.college())).isEqualTo(1);
        assertThat(count("result_policy_assignment", f.college())).isEqualTo(1);
        assertThat(count("result_recalculation_intent", f.college())).isZero();
        assertThat(jdbc.queryForObject("SELECT policy_version_id FROM result_global_default WHERE college_id=?",
                Long.class, f.college())).isEqualTo(initial.id());
        getJson(ROOT + "/policy-drafts/" + change.id(), f.owner()).andExpect(jsonPath("$.version.state").value("DRAFT"));
        activate(f.owner(), failing, "rolled-back", true).andExpect(status().isOk());
    }

    @Test
    void distinctRegulationsAndCurriculaPreserveExcludedScopedInheritanceAndCustom() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        clearScopes(f, course);
        long first = last("curricula", f.college());
        long second = newCurriculum(f, course, 2);
        long third = newCurriculum(f, course, 3);
        long otherRegulation = addRegulation(f, "OTHER");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        long scope1 = narrowScope(f, course, first, null, f.regulation(), today.minusDays(30));
        long scope2 = narrowScope(f, course, second, null, otherRegulation, today.minusDays(30));
        long scope3 = narrowScope(f, course, third, null, f.regulation(), today.minusDays(30));
        long exam1 = scopedExam(f, scopedBatch(f, course, first, "R1"), first, "EX1", today);
        long exam2 = scopedExam(f, scopedBatch(f, course, second, "R2"), second, "EX2", today);
        long exam3 = scopedExam(f, scopedBatch(f, course, third, "R3"), third, "EX3", today);
        Draft initial = draft(f, true, false);
        Review firstImpact = preview(f, "GLOBAL", initial, List.of(selection(course, scope1), selection(course, scope3)));
        assertThat(firstImpact.result().path("selectedEligibleCourses").asInt()).isEqualTo(1);
        assertThat(firstImpact.result().path("selectedEligibleScopes").asInt()).isEqualTo(2);
        activate(f.owner(), firstImpact, "scope-initial", true).andExpect(status().isOk());
        Draft custom = draft(f, otherRegulation, true);
        activate(f.owner(), preview(f, "CUSTOM", custom, List.of(selection(course, scope2))), "scope-custom", true)
                .andExpect(status().isOk());
        assertThat(resolve(f, exam1, null).policyVersionId()).isEqualTo(initial.id());
        assertThat(resolve(f, exam2, null).policyVersionId()).isEqualTo(custom.id());
        Draft next = draft(f, true, true);
        JsonNode receipt = read(activate(f.owner(), preview(f, "GLOBAL", next, List.of(selection(course, scope1))),
                "scope-selective", true), 200);
        assertThat(receipt.path("affectedScopes").findValuesAsText("authorityScopeId"))
                .containsExactlyInAnyOrder(Long.toString(scope1), Long.toString(scope3));
        assertThat(resolve(f, exam1, null).policyVersionId()).isEqualTo(next.id());
        assertThat(resolve(f, exam2, null).policyVersionId()).isEqualTo(custom.id());
        assertThat(resolve(f, exam3, null).policyVersionId()).isEqualTo(initial.id());
        JsonNode scopes = assignment(f, course).path("scopes");
        assertThat(scopes.findValuesAsText("kind")).containsExactly("INHERITED", "CUSTOM", "RETAINED");

        long fourth = newCurriculum(f, course, 4);
        narrowScope(f, course, fourth, null, f.regulation(), today.minusDays(30));
        long exam4 = scopedExam(f, scopedBatch(f, course, fourth, "R4"), fourth, "EX4", today);
        Draft fallback = draft(f, true, false);
        activate(f.owner(), preview(f, "GLOBAL", fallback, List.of(selection(course, false))),
                "course-fallback", true).andExpect(status().isOk());
        assertThat(assignment(f, course).path("status").asText()).isEqualTo("COMPATIBLE");
        assertThat(resolve(f, exam4, null).policyVersionId()).isEqualTo(fallback.id());
        assertThat(resolve(f, exam2, null).policyVersionId()).isEqualTo(custom.id());
    }

    @Test
    void batchSpecificScopesResolveAndConflictingOverlapsFailClosed() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        clearScopes(f, course);
        long curriculum = last("curricula", f.college());
        long batchA = scopedBatch(f, course, curriculum, "BA");
        long batchB = scopedBatch(f, course, curriculum, "BB");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        long scopeA = narrowScope(f, course, curriculum, batchA, f.regulation(), today.minusDays(30));
        long scopeB = narrowScope(f, course, curriculum, batchB, f.regulation(), today.minusDays(30));
        long examA = scopedExam(f, batchA, curriculum, "EA", today);
        long examB = scopedExam(f, batchB, curriculum, "EB", today);
        Draft draftA = draft(f, true, false);
        Draft draftB = draft(f, true, true);
        activate(f.owner(), preview(f, "CUSTOM", draftA, List.of(selection(course, scopeA))), "batch-a", true)
                .andExpect(status().isOk());
        activate(f.owner(), preview(f, "CUSTOM", draftB, List.of(selection(course, scopeB))), "batch-b", true)
                .andExpect(status().isOk());
        assertThat(resolve(f, examA, null).policyVersionId()).isEqualTo(draftA.id());
        assertThat(resolve(f, examB, null).policyVersionId()).isEqualTo(draftB.id());
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO result_policy_assignment(college_id,course_id,authority_scope_id,policy_version_id,
                    activation_id,kind,effective_from)
                SELECT college_id,course_id,authority_scope_id,policy_version_id,activation_id,kind,
                       effective_from+INTERVAL 1 SECOND
                  FROM result_policy_assignment WHERE college_id=? AND authority_scope_id=?
                """, f.college(), scopeA)).isInstanceOf(DataIntegrityViolationException.class);
        narrowScope(f, course, curriculum, null, f.regulation(), today.minusDays(30));
        assertThat(resolveStatus(f, examA, null).status()).isEqualTo("AUTHORITY_AMBIGUOUS");
        Review ambiguous = preview(f, "CUSTOM", draft(f, true, false),
                List.of(Map.of("courseId", course, "authorityScopeId", scopeA, "replaceCustom", true)));
        assertThat(ambiguous.result().path("courses").get(0).path("applicability").asText())
                .isEqualTo("ACADEMIC_SCOPE_AMBIGUOUS");
        activate(f.owner(), ambiguous, "scope-ambiguous", true).andExpect(status().isConflict());
    }

    @Test
    void pastExaminationRequiresAuthorizedEvidenceAndRetainsTrueSystemTimestamps() throws Exception {
        Fixture f = fixture(1);
        long course = f.courses().getFirst();
        clearScopes(f, course);
        long curriculum = last("curricula", f.college());
        long batch = scopedBatch(f, course, curriculum, "PAST");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate examDate = today.minusDays(14);
        long scope = narrowScope(f, course, curriculum, batch, f.regulation(), today.minusDays(90));
        long past = scopedExam(f, batch, curriculum, "PAST-EXAM", examDate);
        long outside = scopedExam(f, batch, curriculum, "OUTSIDE-EXAM", examDate.minusDays(7));
        assertThat(resolveStatus(f, past, null).status()).isEqualTo("POLICY_UNCONFIGURED");
        Draft historic = draft(f, true, false);
        Map<String, Object> unsupported = historicalCommand(course, scope, historic, examDate.minusDays(1),
                examDate.plusDays(1), "CONTRADICTORY");
        mutate(post(ROOT + "/policy-impacts"), f.admin(), unsupported).andExpect(status().isConflict());
        Map<String, Object> noExam = historicalCommand(course, scope, historic, examDate.plusDays(2),
                examDate.plusDays(3), "VERIFIED");
        mutate(post(ROOT + "/policy-impacts"), f.admin(), noExam).andExpect(status().isConflict());
        Map<String, Object> verified = historicalCommand(course, scope, historic, examDate.minusDays(1),
                examDate.plusDays(1), "VERIFIED");
        JsonNode raw = read(mutate(post(ROOT + "/policy-impacts"), f.admin(), verified), 201);
        Review review = new Review(raw.path("id").asLong(), raw.path("confirmationDigest").asText(), historic.version(),
                raw.path("review"));
        activate(f.admin(), review, "historical-denied", true).andExpect(status().isForbidden());
        Instant confirmation = Instant.now();
        JsonNode receipt = read(activate(f.owner(), review, "historical-confirmed", true), 200);
        Instant effectiveAt = Instant.parse(receipt.path("effectiveAt").asText());
        assertThat(effectiveAt).isAfterOrEqualTo(confirmation);
        Instant storedActivation = jdbc.queryForObject("SELECT effective_at FROM result_policy_activation WHERE id=?",
                (row, index) -> row.getObject(1, java.time.LocalDateTime.class).toInstant(ZoneOffset.UTC),
                receipt.path("id").asLong());
        assertThat(storedActivation).isEqualTo(effectiveAt);
        assertThat(receipt.path("historicalApplicability").path("academicFrom").asText())
                .isEqualTo(examDate.minusDays(1).toString());
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM result_policy_assignment a JOIN result_policy_activation r ON r.id=a.activation_id
                WHERE a.college_id=? AND a.effective_from=r.effective_at AND DATE(r.effective_at)>a.academic_to
                """, Integer.class, f.college())).isEqualTo(1);
        getJson(ROOT + "/audit-events", f.owner()).andExpect(jsonPath("$.items[0].metadata.academicTo")
                .value(examDate.plusDays(1).toString()));
        PolicyBinding binding = resolve(f, past, null);
        assertThat(binding.policyVersionId()).isEqualTo(historic.id());
        assertThat(resolveStatus(f, outside, null).status()).isEqualTo("POLICY_UNCONFIGURED");
        Draft future = draft(f, true, true);
        activate(f.owner(), preview(f, "GLOBAL", future, List.of(selection(course, scope))),
                "new-global", true).andExpect(status().isOk());
        assertThat(resolve(f, past, binding)).isEqualTo(binding);
        assertThat(resolve(f, past, null).policyVersionId()).isEqualTo(historic.id());
        assertThat(resolveStatus(f, outside, null).status()).isEqualTo("POLICY_UNCONFIGURED");
        mutate(post(ROOT + "/policy-impacts"), f.owner(), historicalCommand(course, scope, draft(f, true, true),
                examDate, examDate.plusDays(2), "VERIFIED")).andExpect(status().isConflict());
    }

    private Map<String, Object> historicalCommand(long course, long scope, Draft draft,
                                                   LocalDate from, LocalDate to, String evidenceStatus) {
        return Map.of("operation", "HISTORICAL", "draftId", draft.id(), "expectedVersion", draft.version(),
                "selections", List.of(selection(course, scope)), "historicalApplicability",
                Map.of("academicFrom", from.toString(), "academicTo", to.toString(),
                        "evidenceStatus", evidenceStatus, "evidence", "Synthetic archived publication and regulation"));
    }

    private void clearScopes(Fixture f, long course) {
        jdbc.update("DELETE FROM result_authority_scope WHERE college_id=? AND course_id=?", f.college(), course);
    }

    private long addRegulation(Fixture f, String code) {
        jdbc.update("""
                INSERT INTO result_regulation(college_id,authority_id,code,revision,name,evidence)
                VALUES (?,?,?,1,'Synthetic regulation','Synthetic')
                """, f.college(), f.authority(), code);
        return last("result_regulation", f.college());
    }

    private long newCurriculum(Fixture f, long course, int version) {
        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES (?,?,?,?,'PG','Course','PG',4,'PUBLISHED')
                """, f.college(), course, version, "v" + version);
        return last("curricula", f.college());
    }

    private long narrowScope(Fixture f, long course, long curriculum, Long batch, long regulation, LocalDate from) {
        jdbc.update("""
                INSERT INTO result_authority_scope(college_id,regulation_id,course_id,curriculum_id,batch_id,valid_from,evidence)
                VALUES (?,?,?,?,?,?,'Synthetic')
                """, f.college(), regulation, course, curriculum, batch, from);
        return last("result_authority_scope", f.college());
    }

    private long scopedBatch(Fixture f, long course, long curriculum, String code) {
        jdbc.update("""
                INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES (?,?,?,?,?,'Synthetic',20)
                """, f.college(), course, curriculum, f.year(), code);
        return last("course_batches", f.college());
    }

    private long scopedExam(Fixture f, long batch, long curriculum, String session, LocalDate date) throws Exception {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM semesters WHERE curriculum_id=?", Integer.class, curriculum) == 0) {
            jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES (?,?,1,'Semester')",
                    f.college(), curriculum);
        }
        long semester = jdbc.queryForObject("SELECT id FROM semesters WHERE curriculum_id=?", Long.class, curriculum);
        return read(mutate(post(ROOT + "/exam-contexts"), f.owner(), Map.of("batchId", batch, "semesterId", semester,
                "academicYearId", f.year(), "sessionCode", session, "kind", "SUPPLEMENTARY",
                "examDate", date.toString(), "evidence", "Synthetic historical examination fixture")), 201).path("id").asLong();
    }

    private Fixture fixture(int courseCount) {
        long college = ++tenantSequence;
        jdbc.update("INSERT INTO colleges(id,name,code,approval_status,status) VALUES (?,'Fixture',?,'APPROVED','ACTIVE')",
                college, "R73-" + college);
        AcadlyticUserPrincipal owner = principal(college * 10, Role.COLLEGE_OWNER, college);
        AcadlyticUserPrincipal admin = principal(college * 10 + 1, Role.COLLEGE_ADMIN, college);
        saveUser(owner);
        saveUser(admin);
        jdbc.update("""
                INSERT INTO result_authority(college_id,code,name,kind,evidence)
                VALUES (?,'AUTH','Authority','INDEPENDENT','Synthetic')
                """, college);
        long authority = last("result_authority", college);
        jdbc.update("""
                INSERT INTO result_regulation(college_id,authority_id,code,revision,name,evidence)
                VALUES (?,?,'REG',1,'Regulation','Synthetic')
                """, college, authority);
        long regulation = last("result_regulation", college);
        LocalDate day = LocalDate.now(ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO academic_years(college_id,code,name,start_date,end_date)
                VALUES (?,'AY','Fixture',?,?)
                """, college, day.minusMonths(6), day.plusYears(2));
        long year = last("academic_years", college);
        Fixture fixture = new Fixture(college, owner, admin, authority, regulation, year, new ArrayList<>());
        for (int i = 0; i < courseCount; i++) fixture.courses().add(course(fixture, regulation));
        return fixture;
    }

    private long course(Fixture f, long regulation) {
        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES (?,?,'Course','PG',4)",
                f.college(), "C" + System.nanoTime());
        long id = last("courses", f.college());
        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES (?, ?, 1, 'v1', 'PG', 'Course', 'PG', 4, 'PUBLISHED')
                """, f.college(), id);
        addScope(f, id, regulation);
        return id;
    }

    private void addScope(Fixture f, long course, long regulation) {
        jdbc.update("""
                INSERT INTO result_authority_scope(college_id,regulation_id,course_id,valid_from,evidence)
                VALUES (?,?,?,?,'Synthetic')
                """, f.college(), regulation, course, LocalDate.now(ZoneOffset.UTC).minusMonths(1));
    }

    private long createExam(Fixture f, long course) throws Exception {
        long curriculum = jdbc.queryForObject("SELECT id FROM curricula WHERE college_id=? AND course_id=?",
                Long.class, f.college(), course);
        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES (?,?,1,'Semester')",
                f.college(), curriculum);
        long semester = last("semesters", f.college());
        jdbc.update("""
                INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES (?,?,?,?,'B','Fixture',20)
                """, f.college(), course, curriculum, f.year());
        long batch = last("course_batches", f.college());
        jdbc.update("""
                INSERT INTO students(college_id,student_code,full_name,status) VALUES (?,'S1','Synthetic','ACTIVE')
                """, f.college());
        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status) VALUES (?,?,?,?,?,?,'0001','ACTIVE')
                """, f.college(), last("students", f.college()), course, curriculum, f.year(), batch);
        return read(mutate(post(ROOT + "/exam-contexts"), f.admin(), Map.of("batchId", batch,
                "semesterId", semester, "academicYearId", f.year(), "sessionCode", "SESSION", "kind", "SUPPLEMENTARY",
                "examDate", LocalDate.now(ZoneOffset.UTC).toString(), "evidence", "Synthetic fixture")), 201).path("id").asLong();
    }

    private PolicyBinding resolve(Fixture f, long exam, PolicyBinding prior) {
        var result = resolveStatus(f, exam, prior);
        assertThat(result.status()).isEqualTo("RESOLVED");
        return result.binding();
    }

    private com.acadlytic.modules.results.dto.ResultGovernanceDtos.Resolution resolveStatus(Fixture f, long exam,
                                                                                           PolicyBinding prior) {
        try {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    f.owner(), null, f.owner().getAuthorities()));
            return runtime.getBean(PolicyAssignmentService.class).resolveExam(exam, prior);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private Draft draft(Fixture f, boolean scoped, boolean addGrade) throws Exception {
        return draft(f, scoped ? f.regulation() : null, addGrade);
    }

    private Draft draft(Fixture f, Long regulation, boolean addGrade) throws Exception {
        long policy = read(mutate(post(ROOT + "/policies"), f.owner(), Map.of("code", "P" + ++policySequence,
                "name", "Synthetic Policy")), 201).path("id").asLong();
        long id = read(mutate(post(ROOT + "/policies/" + policy + "/drafts"), f.owner(), Map.of()),
                201).path("version").path("id").asLong();
        Map<String, Object> config = new LinkedHashMap<>();
        config.put("mode", "IMPORT_OFFICIAL");
        config.put("sourceEvidence", "Synthetic evidence");
        if (regulation != null) {
            config.put("authorityId", f.authority());
            config.put("regulationId", regulation);
        }
        List<Map<String, Object>> metrics = new ArrayList<>();
        metrics.add(Map.of("code", "MARKS", "officialReported", true));
        if (addGrade) metrics.add(Map.of("code", "GRADE", "officialReported", true));
        config.put("metrics", metrics);
        long version = read(mutate(patch(ROOT + "/policy-drafts/" + id), f.owner(), Map.of(
                "expectedVersion", 0, "configuration", config)), 200).path("version").path("version").asLong();
        return new Draft(id, version);
    }

    private Review preview(Fixture f, String operation, Draft draft, List<Map<String, Object>> selection) throws Exception {
        Map<String, Object> command = new LinkedHashMap<>();
        command.put("operation", operation);
        command.put("selections", selection);
        if (draft != null) {
            command.put("draftId", draft.id());
            command.put("expectedVersion", draft.version());
        }
        JsonNode reply = read(mutate(post(ROOT + "/policy-impacts"), f.admin(), command), 201);
        return new Review(reply.path("id").asLong(), reply.path("confirmationDigest").asText(),
                draft == null ? null : draft.version(), reply.path("review"));
    }

    private Map<String, Object> selection(long course, boolean replacement) {
        return Map.of("courseId", course, "replaceCustom", replacement);
    }

    private Map<String, Object> selection(long course, long scope) {
        return Map.of("courseId", course, "authorityScopeId", scope, "replaceCustom", false);
    }

    private ResultActions activate(AcadlyticUserPrincipal user, Review review, String key, boolean confirmed) throws Exception {
        return mutate(post(ROOT + "/policy-activations"), user, activationPayload(review, key, confirmed));
    }

    private Map<String, Object> activationPayload(Review review, String key, boolean confirmed) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("impactId", review.id());
        payload.put("expectedVersion", review.version());
        payload.put("confirmationDigest", review.digest());
        payload.put("confirmed", confirmed);
        payload.put("reason", "Synthetic reviewed change");
        payload.put("idempotencyKey", key);
        return payload;
    }

    private Map<String, Object> changeReason(Review review, String key) {
        Map<String, Object> payload = activationPayload(review, key, true);
        payload.put("reason", "Different reason");
        return payload;
    }

    private JsonNode assignment(Fixture f, long course) throws Exception {
        JsonNode list = read(getJson(ROOT + "/course-policy-assignments", f.owner()), 200).path("courses").path("items");
        for (JsonNode item : list) if (item.path("courseId").asLong() == course) return item;
        throw new AssertionError("Missing Course " + course);
    }

    private long last(String table, long college) {
        return jdbc.queryForObject("SELECT MAX(id) FROM " + table + " WHERE college_id=?", Long.class, college);
    }

    private int count(String table, long college) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE college_id=?", Integer.class, college);
    }

    private void saveUser(AcadlyticUserPrincipal user) {
        jdbc.update("""
                INSERT INTO users(id,college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES (?,?,?,'unused','Governance','Fixture',?,'ACTIVE',CURRENT_TIMESTAMP)
                """, user.getUserId(), user.getCollegeId(), user.getUsername(), user.getRole().name());
    }

    private void seedLegacy() {
        jdbc.update("INSERT INTO colleges(id,name,code,approval_status,status) VALUES (1,'Fixture','LEGACY','APPROVED','ACTIVE')");
        saveUser(principal(1, Role.COLLEGE_OWNER, 1L));
        saveUser(principal(4, Role.SUPER_ADMIN, null));
        jdbc.update("INSERT INTO courses(id,college_id,code,name,degree_type,duration_semesters) VALUES(1,1,'PG','Course','PG',4)");
        jdbc.update("""
                INSERT INTO curricula(id,college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(1,1,1,1,'v1','PG','Course','PG',4,'PUBLISHED')
                """);
        jdbc.update("""
                INSERT INTO academic_years(id,college_id,code,name,start_date,end_date)
                VALUES(1,1,'AY','Legacy','2025-07-01','2026-07-01')
                """);
        jdbc.update("""
                INSERT INTO course_batches(id,college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES(1,1,1,1,1,'B','Legacy',20)
                """);
        jdbc.update("INSERT INTO students(id,college_id,student_code,full_name,status) VALUES(1,1,'S1','Fixture','ACTIVE')");
        jdbc.update("""
                INSERT INTO student_enrollments(id,college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status) VALUES(1,1,1,1,1,1,1,'0007','ACTIVE')
                """);
    }

    private static AcadlyticUserPrincipal principal(long id, Role role, Long college) {
        return new AcadlyticUserPrincipal(id, "r73-" + id + "@example.com", role, college);
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, AcadlyticUserPrincipal user) {
        return request.session(new MockHttpSession()).with(user(user));
    }

    private ResultActions getJson(String route, AcadlyticUserPrincipal user) throws Exception {
        return mvc.perform(auth(get(route), user));
    }

    private ResultActions mutate(MockHttpServletRequestBuilder request, AcadlyticUserPrincipal user, Object payload)
            throws Exception {
        Cookie token = mvc.perform(get("/api/v1/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(token).isNotNull();
        return mvc.perform(auth(request, user).cookie(token).header("X-XSRF-TOKEN", token.getValue())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(payload)));
    }

    private JsonNode read(ResultActions response, int status) throws Exception {
        var actual = response.andReturn().getResponse();
        assertThat(actual.getStatus()).as("HTTP response: %s", actual.getContentAsString()).isEqualTo(status);
        return json.readTree(actual.getContentAsString());
    }

    private static MockMvc web(ConfigurableApplicationContext app) {
        return webAppContextSetup((WebApplicationContext) app).apply(springSecurity()).build();
    }

    private static ConfigurableApplicationContext start(DriverManagerDataSource database, boolean enabled) {
        return new SpringApplicationBuilder(AcadlyticApplication.class).run("--server.port=0",
                "--server.address=127.0.0.1", "--spring.profiles.active=dev", "--spring.flyway.enabled=false",
                "--spring.sql.init.mode=never", "--app.scheduling.enabled=false", "--app.bootstrap.super-admin.enabled=false",
                "--spring.datasource.url=" + database.getUrl(), "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(), "--app.results.references.enabled=" + enabled,
                "--app.results.policies.enabled=" + enabled, "--app.results.governance.enabled=" + enabled,
                "--spring.jpa.hibernate.ddl-auto=validate", "--acadlytic.documents.storage-dir=" + documentDirectory);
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
        String schema = "acadlytic_73_" + profile + "_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        return new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
    }

    private static MySQLContainer<?> container(String profile) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_73_" + profile)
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
}
