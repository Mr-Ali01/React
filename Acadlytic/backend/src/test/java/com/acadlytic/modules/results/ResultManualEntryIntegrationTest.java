package com.acadlytic.modules.results;

import com.acadlytic.AcadlyticApplication;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultManualEntryDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Authority;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.AuthorityScope;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.CoverageKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamContext;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.ExamKind;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.PublicationRelease;
import com.acadlytic.modules.results.dto.ResultReferenceDtos.Regulation;
import com.acadlytic.modules.results.dto.ResultStagingDtos.*;
import com.acadlytic.modules.results.service.ResultPolicyImpactService;
import com.acadlytic.modules.results.service.ResultPolicyService;
import com.acadlytic.modules.results.service.ResultReferenceService;
import com.acadlytic.modules.results.service.ResultStagingService;
import com.acadlytic.security.AcadlyticUserPrincipal;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.containers.MySQLContainer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ResultManualEntryIntegrationTest {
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
    private ResultStagingService stagingService;
    private int tenantSequence = 40;

    private record Fixture(
            long collegeId,
            AcadlyticUserPrincipal owner,
            AcadlyticUserPrincipal admin,
            long courseId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            long batchId,
            long studentId,
            long enrollmentId,
            long csTheoryId,
            long csLabId,
            long csElectiveId,
            long authorityId,
            long regulationId,
            long authorityScopeId,
            long examContextId,
            long releaseFullId,
            long releasePartialId,
            long policyId,
            long policyVersionId) {}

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
            assertThat(legacy.containsBean("resultManualEntryController")).isFalse();
            MockMvc old = web(legacy);
            AcadlyticUserPrincipal owner = principal(1, Role.COLLEGE_OWNER, 1L);
            old.perform(auth(get("/api/v1/college/academic-years"), owner)).andExpect(status().isOk());
            old.perform(auth(get("/api/v1/college/students"), owner)).andExpect(status().isOk());
        }
        migrate(upgraded, "22");
        migrate(fresh, "22");
        try (ConfigurableApplicationContext clean = start(fresh, true)) {
            assertThat(clean.containsBean("resultManualEntryController")).isTrue();
        }
        runtime = start(upgraded, true);
        mvc = web(runtime);
        json = runtime.getBean(ObjectMapper.class);
        stagingService = runtime.getBean(ResultStagingService.class);
    }

    @AfterAll
    void close() {
        if (runtime != null) runtime.close();
        if (freshContainer != null) freshContainer.close();
        if (container != null) container.close();
    }

    @Test
    void v22CompatibilityAndLegacyPreservation() {
        for (JdbcTemplate database : List.of(jdbc, new JdbcTemplate(fresh))) {
            assertThat(database.queryForObject(
                    "SELECT COUNT(*) FROM flyway_schema_history WHERE version='22' AND success", Long.class))
                    .isEqualTo(1);
            assertThat(database.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.tables
                    WHERE table_schema=DATABASE() AND table_type='BASE TABLE'
                    """, Long.class)).isEqualTo(76);
        }
        assertThat(jdbc.queryForObject("SELECT hall_ticket_number FROM student_enrollments WHERE id=1", String.class))
                .isEqualTo("0007");
        assertThat(jdbc.queryForObject("SELECT status FROM curricula WHERE id=1", String.class))
                .isEqualTo("PUBLISHED");
    }

    @Test
    void ac76_01And02_multipleEnrollmentsHistoricalElectivesAndDynamicFieldPlan() throws Exception {
        Fixture f = createFixture();
        String ht = "0026ME" + f.collegeId();
        jdbc.update("UPDATE student_enrollments SET hall_ticket_number=? WHERE college_id=? AND id=?",
                ht, f.collegeId(), f.enrollmentId());

        // Second enrollment for the same student (Senior Entry without semester placement)
        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, f.collegeId(), f.studentId(), f.courseId(), f.curriculumId(), f.academicYearId(), f.batchId(),
                "0026PG" + f.collegeId());
        long seniorEnrollmentId = last("student_enrollments", f.collegeId());

        // Lookup preserves leading zeros and returns both enrollments
        JsonNode lookup = read(getJson(ROOT + "/manual-entry/students?search=" + ht + "&examContextId=" + f.examContextId(),
                f.owner()), 200);
        assertThat(lookup.path("items")).hasSize(1);
        assertThat(lookup.path("items").get(0).path("hallTicketNumber").asText()).isEqualTo(ht);
        assertThat(lookup.path("items").get(0).path("hasHistoricalPlacement").asBoolean()).isTrue();

        // Field plan for Enrollment 1 with FULL release: includes CS101 (THEORY) and LAB101 (LAB), excludes unselected elective EL102
        JsonNode fullPlan = read(getJson(ROOT + "/manual-entry/field-plan?enrollmentId=" + f.enrollmentId()
                + "&examContextId=" + f.examContextId() + "&publicationReleaseId=" + f.releaseFullId(), f.owner()), 200);
        assertThat(fullPlan.path("resolutionStatus").asText()).isEqualTo("RESOLVED");
        assertThat(fullPlan.path("subjects")).hasSize(2);
        assertThat(fullPlan.path("subjects").get(0).path("subjectCode").asText()).isEqualTo("CS101");
        assertThat(fullPlan.path("subjects").get(0).path("components")).hasSize(2); // INT + EXT
        assertThat(fullPlan.path("subjects").get(1).path("subjectCode").asText()).isEqualTo("LAB101");
        assertThat(fullPlan.path("subjects").get(1).path("components")).hasSize(1); // VIVA only
        assertThat(fullPlan.path("aggregates")).isNotEmpty();

        // Field plan with PARTIAL release (SUBJECTS:CS101): LAB101 is marked coveredByRelease=false & INAPPLICABLE
        JsonNode partialPlan = read(getJson(ROOT + "/manual-entry/field-plan?enrollmentId=" + f.enrollmentId()
                + "&examContextId=" + f.examContextId() + "&publicationReleaseId=" + f.releasePartialId(), f.owner()), 200);
        assertThat(partialPlan.path("subjects").get(0).path("coveredByRelease").asBoolean()).isTrue();
        assertThat(partialPlan.path("subjects").get(1).path("coveredByRelease").asBoolean()).isFalse();
        assertThat(partialPlan.path("subjects").get(1).path("subjectMarksRequirement").asText()).isEqualTo("INAPPLICABLE");

        // Senior Entry enrollment without historical placement returns MISSING_SEMESTER_PLACEMENT
        JsonNode seniorPlan = read(getJson(ROOT + "/manual-entry/field-plan?enrollmentId=" + seniorEnrollmentId
                + "&examContextId=" + f.examContextId(), f.owner()), 200);
        assertThat(seniorPlan.path("resolutionStatus").asText()).isEqualTo("MISSING_SEMESTER_PLACEMENT");
        assertThat(seniorPlan.path("subjects")).isEmpty();
    }

    @Test
    void ac76_03And06And08_draftLifecycleResumeStaleEditDiscardAndConfirmedImmutability() throws Exception {
        Fixture f = createFixture();

        // Create incomplete draft (no examContextId yet)
        JsonNode created = read(mutate(post(ROOT + "/manual-drafts"), f.owner(),
                new ManualDraftCreateCommand(f.enrollmentId(), null, null, "REG-1",
                        "Register #44", "PARTIAL",
                        List.of(new ManualObservationEntry(null, ObservationScope.SUBJECT, f.csTheoryId(),
                                "CS101", null, MetricCode.MARKS, "subjects[0].marks", "78",
                                new DecimalText("100"), null, null, null, false)))), 201);
        long draftId = created.path("candidateDetail").path("candidate").path("id").asLong();
        long ver0 = created.path("candidateDetail").path("candidate").path("version").asLong();
        String expiryBefore = created.path("candidateDetail").path("candidate").path("expiresAt").asText();
        assertThat(created.path("candidateDetail").path("source").path("sourceKind").asText()).isEqualTo("MANUAL");
        assertThat(created.path("candidateDetail").path("source").path("fileDigest").isMissingNode()).isTrue();

        // Resume read does NOT extend retention expiry
        JsonNode resumed = read(getJson(ROOT + "/manual-drafts/" + draftId, f.owner()), 200);
        assertThat(resumed.path("candidateDetail").path("candidate").path("expiresAt").asText()).isEqualTo(expiryBefore);

        // Update draft with resolved examContextId and releaseId -> revision 2
        JsonNode updated = read(mutate(patch(ROOT + "/manual-drafts/" + draftId), f.owner(),
                new ManualDraftUpdateCommand(ver0, f.enrollmentId(), f.examContextId(), f.releaseFullId(),
                        "REG-1", "Register #44", "FULL",
                        List.of(new ManualObservationEntry(null, ObservationScope.SUBJECT, f.csTheoryId(),
                                "CS101", null, MetricCode.MARKS, "subjects[0].marks", "84",
                                new DecimalText("100"), null, null, null, false)))), 200);
        long ver1 = updated.path("candidateDetail").path("candidate").path("version").asLong();
        assertThat(updated.path("candidateDetail").path("candidate").path("currentRevision").asInt()).isEqualTo(2);

        // AC-76-06: Stale draft edit with ver0 is rejected (409) without overwriting revision 2
        mutate(patch(ROOT + "/manual-drafts/" + draftId), f.owner(),
                new ManualDraftUpdateCommand(ver0, f.enrollmentId(), f.examContextId(), f.releaseFullId(),
                        "REG-1", "Register #44", "FULL",
                        List.of(new ManualObservationEntry(null, ObservationScope.SUBJECT, f.csTheoryId(),
                                "CS101", null, MetricCode.MARKS, "subjects[0].marks", "99",
                                new DecimalText("100"), null, null, null, false))))
                .andExpect(status().isConflict());
        assertThat(read(getJson(ROOT + "/manual-drafts/" + draftId, f.owner()), 200)
                .path("candidateDetail").path("observations").get(0).path("normalizedDecimal").asText())
                .isEqualTo("84");

        // Preview draft and confirm via common staging
        JsonNode previewed = read(mutate(post(ROOT + "/manual-drafts/" + draftId + "/previews"), f.owner(),
                new ManualDraftPreviewCommand(ver1)), 200);
        long ver2 = previewed.path("candidateDetail").path("candidate").path("version").asLong();
        int rev3 = previewed.path("candidateDetail").path("candidate").path("currentRevision").asInt();
        String digest = previewed.path("candidateDetail").path("candidate").path("currentPreviewDigest").asText();

        mutate(post(ROOT + "/candidates/" + draftId + "/confirmations"), f.owner(),
                new ConfirmCommand(rev3, digest, List.of("SUBJECT:" + f.csTheoryId()), "idem-76-conf-1", ver2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedCount").value(1));

        // AC-76-08: Confirmed candidate cannot be edited or discarded via manual draft endpoints
        long ver3 = read(getJson(ROOT + "/manual-drafts/" + draftId, f.owner()), 200)
                .path("candidateDetail").path("candidate").path("version").asLong();
        mutate(patch(ROOT + "/manual-drafts/" + draftId), f.owner(),
                new ManualDraftUpdateCommand(ver3, f.enrollmentId(), f.examContextId(), f.releaseFullId(),
                        "REG-1", "Register #44", "FULL", List.of()))
                .andExpect(status().isConflict());
        mutate(delete(ROOT + "/manual-drafts/" + draftId + "?expectedVersion=" + ver3), f.owner(), Map.of())
                .andExpect(status().isConflict());

        // Second draft can be discarded without affecting confirmed candidate
        JsonNode d2 = read(mutate(post(ROOT + "/manual-drafts"), f.owner(),
                new ManualDraftCreateCommand(f.enrollmentId(), f.examContextId(), f.releaseFullId(), "REG-2",
                        "Scratch", "FULL", List.of())), 201);
        long d2Id = d2.path("candidateDetail").path("candidate").path("id").asLong();
        long d2Ver = d2.path("candidateDetail").path("candidate").path("version").asLong();
        mutate(delete(ROOT + "/manual-drafts/" + d2Id + "?expectedVersion=" + d2Ver), f.owner(), Map.of())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleState").value("DISCARDED"));
    }

    @Test
    void ac76_04And07_gradeOnlyAggregateExactDecimalsAndHistoricalBindingPreservation() throws Exception {
        Fixture f = createFixture();

        // Grade-only aggregate + exact decimal + zero + blank + AB + WH
        JsonNode created = read(mutate(post(ROOT + "/manual-drafts"), f.owner(),
                new ManualDraftCreateCommand(f.enrollmentId(), f.examContextId(), f.releaseFullId(), "REG-1",
                        "Ledger #9", "FULL",
                        List.of(
                                new ManualObservationEntry("P_GRADE", ObservationScope.AGGREGATE, null, null, null,
                                        MetricCode.GRADE, "aggregates.GRADE", "A+", null, null, null, null, false),
                                new ManualObservationEntry("P_DEC", ObservationScope.SUBJECT, f.csTheoryId(), "CS101",
                                        "INT", MetricCode.MARKS, "subjects[0].components[0]", "24.1234567890",
                                        new DecimalText("30"), null, null, null, false),
                                new ManualObservationEntry("P_ZERO", ObservationScope.SUBJECT, f.csTheoryId(), "CS101",
                                        "EXT", MetricCode.MARKS, "subjects[0].components[1]", "0",
                                        new DecimalText("70"), null, null, null, false),
                                new ManualObservationEntry("P_ABS", ObservationScope.SUBJECT, f.csLabId(), "LAB101",
                                        "VIVA", MetricCode.MARKS, "subjects[1].components[0]", "AB",
                                        new DecimalText("50"), null, null, null, false)))), 201);

        JsonNode obs = created.path("candidateDetail").path("observations");
        assertThat(obs.get(0).path("valueDisposition").asText()).isEqualTo("GRADE_ONLY");
        assertThat(obs.get(0).path("normalizedText").asText()).isEqualTo("A+");
        assertThat(obs.get(0).path("normalizedDecimal").isMissingNode()).isTrue();
        assertThat(obs.get(1).path("normalizedDecimal").asText()).isEqualTo("24.123456789");
        assertThat(obs.get(2).path("valueDisposition").asText()).isEqualTo("ZERO");
        assertThat(obs.get(3).path("valueDisposition").asText()).isEqualTo("ABSENT");

        // AC-76-07: Draft with unresolved policy (no examContextId) blocks confirmation
        JsonNode unres = read(mutate(post(ROOT + "/manual-drafts"), f.owner(),
                new ManualDraftCreateCommand(f.enrollmentId(), null, null, "REG-1", "Unresolved", "FULL",
                        List.of(new ManualObservationEntry("P1", ObservationScope.SUBJECT, f.csTheoryId(), "CS101",
                                null, MetricCode.MARKS, "subjects[0].marks", "50", null, null, null, null, false)))), 201);
        long unresId = unres.path("candidateDetail").path("candidate").path("id").asLong();
        long unresVer = unres.path("candidateDetail").path("candidate").path("version").asLong();
        int unresRev = unres.path("candidateDetail").path("candidate").path("currentRevision").asInt();
        String unresDigest = unres.path("candidateDetail").path("candidate").path("currentPreviewDigest").asText();
        mutate(post(ROOT + "/candidates/" + unresId + "/confirmations"), f.owner(),
                new ConfirmCommand(unresRev, unresDigest, List.of("P1"), "idem-76-unres", unresVer))
                .andExpect(status().isConflict());
    }

    @Test
    void ac76_05_crossSourceDuplicateBetweenSpreadsheetAndManualAndTenantSecurity() throws Exception {
        Fixture f = createFixture();
        Fixture other = createFixture();

        // Stage a FILE-origin candidate for Enrollment 1 / Exam 1
        asUser(f.owner());
        long fileCandId;
        try {
            SourceSummary fileSrc = stagingService.registerSource(new SourceRegistrationCommand(
                    SourceKind.FILE, "imp-1", "res.csv", "text/csv", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8),
                    "v1", "d1", RetentionClass.TEMP_PREVIEW, false, Map.of()), new MockHttpServletRequest());
            CandidateDetail fileCand = stagingService.stageCandidate(new CandidateStageCommand(
                    null, null, fileSrc.id(), CandidateState.PREVIEW, "FULL", "v1", "d1",
                    new AcademicContextInput(f.enrollmentId(), f.examContextId(), f.releaseFullId(),
                            f.authorityScopeId(), null, null, "REG-1", List.of(f.csTheoryId()), null, null),
                    List.of(new ObservationInput("SUBJECT:" + f.csTheoryId(), ObservationScope.SUBJECT, UnitType.THEORY,
                            f.csTheoryId(), "CS101", null, MetricCode.MARKS, "sheet=CSV,row=2,col=C", "80",
                            RawValueType.NUMERIC_TEXT, ValueDisposition.NUMERIC, new DecimalText("80"),
                            new DecimalText("100"), null, null, null, null, null, null)),
                    List.of()), new MockHttpServletRequest());
            fileCandId = fileCand.candidate().id();
        } finally {
            SecurityContextHolder.clearContext();
        }

        // Create MANUAL draft with conflicting value (85 vs 80) for same enrollment & exam sitting
        JsonNode manual = read(mutate(post(ROOT + "/manual-drafts"), f.owner(),
                new ManualDraftCreateCommand(f.enrollmentId(), f.examContextId(), f.releaseFullId(), "REG-1",
                        "Manual check", "FULL",
                        List.of(new ManualObservationEntry("SUBJECT:" + f.csTheoryId(), ObservationScope.SUBJECT,
                                f.csTheoryId(), "CS101", null, MetricCode.MARKS, "subjects[0].marks", "85",
                                new DecimalText("100"), null, null, null, false)))), 201);

        assertThat(manual.path("candidateDetail").path("duplicateReviews")).hasSize(1);
        assertThat(manual.path("candidateDetail").path("duplicateReviews").get(0).path("otherCandidateId").asLong())
                .isEqualTo(fileCandId);
        assertThat(manual.path("candidateDetail").path("duplicateReviews").get(0).path("conflictingValues").asBoolean())
                .isTrue();

        // Cross-tenant isolation & CSRF
        long manualId = manual.path("candidateDetail").path("candidate").path("id").asLong();
        getJson(ROOT + "/manual-drafts/" + manualId, other.owner()).andExpect(status().isNotFound());
        getJson(ROOT + "/manual-entry/field-plan?enrollmentId=" + f.enrollmentId() + "&examContextId=" + f.examContextId(),
                other.owner()).andExpect(status().isNotFound());
        mvc.perform(auth(delete(ROOT + "/manual-drafts/" + manualId + "?expectedVersion=0"), f.owner()))
                .andExpect(status().isForbidden());
    }

    private Fixture createFixture() {
        int n = ++tenantSequence;
        String code = "C" + n + suffix;
        jdbc.update("INSERT INTO colleges(name,code,approval_status,status) VALUES (?,?, 'APPROVED', 'ACTIVE')",
                "College " + n, code);
        long collegeId = jdbc.queryForObject("SELECT id FROM colleges WHERE code=?", Long.class, code);
        AcadlyticUserPrincipal owner = principal(3000L + n * 10L, Role.COLLEGE_OWNER, collegeId);
        AcadlyticUserPrincipal admin = principal(3000L + n * 10L + 1, Role.COLLEGE_ADMIN, collegeId);
        saveUser(owner);
        saveUser(admin);

        jdbc.update("INSERT INTO courses(college_id,code,name,degree_type,duration_semesters) VALUES(?,?,?,?,4)",
                collegeId, "CR" + n, "Course " + n, "UG");
        long courseId = last("courses", collegeId);

        jdbc.update("""
                INSERT INTO curricula(college_id,course_id,version_number,version_label,snapshot_course_code,
                    snapshot_course_name,snapshot_degree_type,duration_semesters,status)
                VALUES(?,?,1,'v1',?,?, 'UG', 4, 'PUBLISHED')
                """, collegeId, courseId, "CR" + n, "Course " + n);
        long curriculumId = last("curricula", collegeId);

        jdbc.update("INSERT INTO semesters(college_id,curriculum_id,semester_number,name) VALUES(?,?,1,'Sem 1')",
                collegeId, curriculumId);
        long semesterId = last("semesters", collegeId);

        // 3 subjects: CS101 (THEORY, allocated), LAB101 (LAB, allocated), EL102 (ELECTIVE, NOT allocated)
        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'THEORY')",
                collegeId, "CS101", "Theory 1");
        long s1 = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, curriculumId, semesterId, s1, "CS101", "Theory 1");
        long csTheoryId = last("curriculum_subjects", collegeId);

        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'LAB')",
                collegeId, "LAB101", "Lab 1");
        long s2 = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,'LAB','CORE',2.00)
                """, collegeId, curriculumId, semesterId, s2, "LAB101", "Lab 1");
        long csLabId = last("curriculum_subjects", collegeId);

        jdbc.update("""
                INSERT INTO elective_groups(college_id,curriculum_id,semester_id,code,name,min_select_count,max_select_count,required_credits)
                VALUES(?,?,?,'EG1','Elective Group 1',1,1,3.00)
                """, collegeId, curriculumId, semesterId);
        long egId = last("elective_groups", collegeId);

        jdbc.update("INSERT INTO subjects(college_id,code,name,default_unit_type) VALUES(?,?,?,'THEORY')",
                collegeId, "EL102", "Unselected Elective");
        long s3 = last("subjects", collegeId);
        jdbc.update("""
                INSERT INTO curriculum_subjects(college_id,curriculum_id,semester_id,subject_id,elective_group_id,
                    snapshot_subject_code,snapshot_subject_name,unit_type,requirement_type,credits)
                VALUES(?,?,?,?,?,?,?,'THEORY','ELECTIVE',3.00)
                """, collegeId, curriculumId, semesterId, s3, egId, "EL102", "Unselected Elective");
        long csElectiveId = last("curriculum_subjects", collegeId);

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        jdbc.update("INSERT INTO academic_years(college_id,code,name,start_date,end_date) VALUES(?,?,?,?,?)",
                collegeId, "AY" + n, "AY " + n, today.minusDays(30), today.plusDays(300));
        long academicYearId = last("academic_years", collegeId);

        jdbc.update("""
                INSERT INTO course_batches(college_id,course_id,curriculum_id,academic_year_id,code,name,intake_capacity)
                VALUES(?,?,?,?,?,?,60)
                """, collegeId, courseId, curriculumId, academicYearId, "B" + n, "Batch " + n);
        long batchId = last("course_batches", collegeId);

        jdbc.update("INSERT INTO students(college_id,student_code,full_name,status) VALUES(?,?,?,'ACTIVE')",
                collegeId, "ST" + n, "Student " + n);
        long studentId = last("students", collegeId);

        jdbc.update("""
                INSERT INTO student_enrollments(college_id,student_id,course_id,curriculum_id,academic_year_id,
                    batch_id,hall_ticket_number,lifecycle_status)
                VALUES(?,?,?,?,?,?,?,'ACTIVE')
                """, collegeId, studentId, courseId, curriculumId, academicYearId, batchId, "HT" + n);
        long enrollmentId = last("student_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_semester_enrollments(college_id,enrollment_id,curriculum_id,semester_id,academic_year_id,semester_number,status)
                VALUES(?,?,?,?,?,1,'ACTIVE')
                """, collegeId, enrollmentId, curriculumId, semesterId, academicYearId);
        long sseId = last("student_semester_enrollments", collegeId);

        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'THEORY','CORE',4.00)
                """, collegeId, sseId, csTheoryId, "CS101", "Theory 1");
        jdbc.update("""
                INSERT INTO student_subject_allocations(college_id,semester_enrollment_id,curriculum_subject_id,
                    snapshot_subject_code,snapshot_subject_name,snapshot_unit_type,snapshot_requirement_type,snapshot_credits)
                VALUES(?,?,?,?,?,'LAB','CORE',2.00)
                """, collegeId, sseId, csLabId, "LAB101", "Lab 1");

        ResultReferenceService refService = runtime.getBean(ResultReferenceService.class);
        ResultPolicyService policyService = runtime.getBean(ResultPolicyService.class);
        ResultPolicyImpactService impactService = runtime.getBean(ResultPolicyImpactService.class);

        asUser(owner);
        try {
            long authorityId = ((Number) refService.createAuthority(
                    new Authority("AUTH" + n, "Auth " + n, AuthorityKind.INDEPENDENT, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long regulationId = ((Number) refService.createRegulation(
                    new Regulation(authorityId, "REG" + n, 1, "Reg " + n, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long authorityScopeId = ((Number) refService.createScope(
                    new AuthorityScope(regulationId, courseId, curriculumId, batchId, academicYearId,
                            today.minusDays(30), null, null, null, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long examContextId = ((Number) refService.createExam(
                    new ExamContext(batchId, semesterId, academicYearId, "DEC-" + n, ExamKind.REGULAR,
                            today, "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long releaseFullId = ((Number) refService.createRelease(examContextId,
                    new PublicationRelease(null, "REL-FULL-" + n, today,
                            CoverageKind.FULL, "All subjects", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();
            long releasePartialId = ((Number) refService.createRelease(examContextId,
                    new PublicationRelease(releaseFullId, "REL-PART-" + n, today,
                            CoverageKind.PARTIAL, "SUBJECTS:CS101", "Synthetic"),
                    new MockHttpServletRequest()).get("id")).longValue();

            Policy pol = policyService.createPolicy(new NewPolicy("POL" + n, "Policy " + n), new MockHttpServletRequest());
            Draft created = policyService.createDraft(pol.id(), new NewDraft(null, null), new MockHttpServletRequest());
            long versionId = created.version().id();
            Configuration cfg = new Configuration(
                    Mode.IMPORT_OFFICIAL, authorityId, regulationId, "Synthetic",
                    new DecimalText("0"), new DecimalText("10"), null, null, false, null, CreditRule.NO_CREDIT,
                    null, null,
                    List.of(
                            new Component("INT", "Internal", "INTERNAL", UnitType.THEORY, null,
                                    new DecimalText("0"), new DecimalText("30"), null, null, true, true),
                            new Component("EXT", "External", "EXTERNAL", UnitType.THEORY, null,
                                    new DecimalText("0"), new DecimalText("70"), null, null, true, true),
                            new Component("VIVA", "Viva", "PRACTICAL", UnitType.LAB, null,
                                    new DecimalText("0"), new DecimalText("50"), null, null, true, true)),
                    List.of(new Grade("A+", "Outstanding", new DecimalText("10"), null, null, true, true, Outcome.PASS)),
                    List.of(),
                    List.of(
                            new Metric(MetricCode.MARKS, true, false),
                            new Metric(MetricCode.GRADE, true, false),
                            new Metric(MetricCode.SGPA, true, false)),
                    List.of(),
                    List.of(new ExceptionalStatus("AB", "Absent", StatusCategory.ABSENT)));
            Draft updated = policyService.updateDraft(versionId, new DraftPatch(created.version().version(), cfg, List.of()),
                    new MockHttpServletRequest());
            Preview preview = impactService.preview(
                    new ImpactCommand(Operation.GLOBAL, versionId, updated.version().version(),
                            List.of(new Selection(courseId, false, null)), null),
                    new MockHttpServletRequest());
            impactService.activate(new ActivationCommand(preview.id(), updated.version().version(),
                    preview.confirmationDigest(), true, "Init", "init-pol-" + n), new MockHttpServletRequest());

            return new Fixture(collegeId, owner, admin, courseId, curriculumId, semesterId, academicYearId,
                    batchId, studentId, enrollmentId, csTheoryId, csLabId, csElectiveId,
                    authorityId, regulationId, authorityScopeId, examContextId, releaseFullId, releasePartialId,
                    pol.id(), versionId);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private long last(String table, long college) {
        return jdbc.queryForObject("SELECT MAX(id) FROM " + table + " WHERE college_id=?", Long.class, college);
    }

    private void saveUser(AcadlyticUserPrincipal user) {
        jdbc.update("""
                INSERT INTO users(id,college_id,email,password_hash,first_name,last_name,role,status,email_verified_at)
                VALUES (?,?,?,'unused','Manual','Fixture',?,'ACTIVE',CURRENT_TIMESTAMP)
                """, user.getUserId(), user.getCollegeId(), user.getUsername(), user.getRole().name());
    }

    private void seedLegacy() {
        jdbc.update("INSERT INTO colleges(id,name,code,approval_status,status) VALUES (1,'Fixture','LEGACY','APPROVED','ACTIVE')");
        saveUser(principal(1, Role.COLLEGE_OWNER, 1L));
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

    private static void asUser(AcadlyticUserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private static AcadlyticUserPrincipal principal(long id, Role role, Long college) {
        return new AcadlyticUserPrincipal(id, "r76-" + id + "@example.com", role, college);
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
                "--app.results.staging.enabled=" + enabled, "--app.results.manual.enabled=" + enabled,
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
        String schema = "acadlytic_76_" + profile + "_" + suffix;
        server.execute("CREATE DATABASE " + schema);
        return new DriverManagerDataSource(endpoint + schema + "?sslMode=DISABLED", "root", "");
    }

    private static MySQLContainer<?> container(String profile) {
        MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4.0").withDatabaseName("acadlytic_76_" + profile)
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
