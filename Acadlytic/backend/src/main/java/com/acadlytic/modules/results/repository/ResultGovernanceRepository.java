package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultGovernanceDtos.*;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DisplayPreference;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;

@Repository
public class ResultGovernanceRepository {
    public record Course(long id, String code, String name, String status, long version, Instant createdAt) {}
    public record AcademicScope(long id, long authority, long regulation, Long curriculum, Long batch, Long year,
                                LocalDate from, LocalDate to, long version, boolean published) {}
    public record Assignment(long id, long course, Long scopeId, long policy, long activation, AssignmentKind kind,
                             long version, Instant from) {}
    public record Global(long policy, long activation, long version) {}
    public record Activation(long id, long impact, long policy, Operation operation, Instant effectiveAt,
                             String requestDigest, List<Long> inventory) {}
    public record Impact(long id, long target, ImpactCommand command, ImpactReview review, String dependencies,
                         String confirmation, Instant expires) {}
    public record EnrollmentEvidence(long enrollment, long student) {}
    public record HistoricalExam(long id, LocalDate date, long batch, long curriculum, long semester, long year) {}

    private static final TypeReference<List<Long>> IDS = new TypeReference<>() {};
    private static final TypeReference<List<DisplayPreference>> DISPLAY = new TypeReference<>() {};
    private static final RowMapper<Course> COURSE = (row, i) -> new Course(row.getLong("id"), row.getString("code"),
            row.getString("name"), row.getString("status"), row.getLong("version"),
            row.getTimestamp("created_at").toInstant());
    private static final RowMapper<Assignment> ASSIGNMENT = (row, i) -> new Assignment(row.getLong("id"),
            row.getLong("course_id"), row.getObject("authority_scope_id", Long.class),
            row.getLong("policy_version_id"), row.getLong("activation_id"),
            AssignmentKind.valueOf(row.getString("kind")), row.getLong("version"), instant(row, "effective_from"));
    private static final RowMapper<AcademicScope> SCOPE = (row, i) -> new AcademicScope(
            row.getLong("id"), row.getLong("authority_id"), row.getLong("regulation_id"),
            row.getObject("curriculum_id", Long.class), row.getObject("batch_id", Long.class),
            row.getObject("academic_year_id", Long.class), row.getObject("valid_from", LocalDate.class),
            row.getObject("valid_to", LocalDate.class), row.getLong("version"), row.getBoolean("published"));
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public ResultGovernanceRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Course course(long college, long course) {
        return jdbc.query("SELECT * FROM courses WHERE college_id=:c AND id=:id", params("c", college, "id", course),
                COURSE).stream().findFirst().orElseThrow(() -> missing("Course"));
    }

    public List<Course> allCourses(long college) {
        return jdbc.query("SELECT * FROM courses WHERE college_id=:c ORDER BY id", params("c", college), COURSE);
    }

    public Page<Course> courses(long college, int page, int size) {
        return page("courses", "", "id", params("c", college), page, size, COURSE);
    }

    public List<AcademicScope> scopes(long college, long course, LocalDate date) {
        return jdbc.query("""
                SELECT s.*, r.authority_id, EXISTS (SELECT 1 FROM curricula cv WHERE cv.college_id=s.college_id
                  AND cv.course_id=s.course_id AND cv.status='PUBLISHED'
                  AND (s.curriculum_id IS NULL OR cv.id=s.curriculum_id)) AS published
                FROM result_authority_scope s JOIN result_regulation r ON r.college_id=s.college_id AND r.id=s.regulation_id
                WHERE s.college_id=:c AND s.course_id=:course AND (s.valid_to IS NULL OR s.valid_to>=:day)
                ORDER BY s.id
                """, params("c", college, "course", course, "day", date), SCOPE);
    }

    public AcademicScope scope(long college, ScopeKey key) {
        return jdbc.query("""
                SELECT s.*, r.authority_id, EXISTS (SELECT 1 FROM curricula cv WHERE cv.college_id=s.college_id
                  AND cv.course_id=s.course_id AND cv.status IN ('PUBLISHED','ARCHIVED')
                  AND (s.curriculum_id IS NULL OR cv.id=s.curriculum_id)) AS published
                FROM result_authority_scope s JOIN result_regulation r ON r.college_id=s.college_id AND r.id=s.regulation_id
                WHERE s.college_id=:c AND s.course_id=:course AND s.id=:id
                """, params("c", college, "course", key.courseId(), "id", key.authorityScopeId()), SCOPE)
                .stream().findFirst().orElseThrow(() -> missing("Academic scope"));
    }

    public List<HistoricalExam> historicalExams(long college, long scope, HistoricalApplicability period) {
        return jdbc.query("""
                SELECT e.id, e.exam_date, e.batch_id, e.curriculum_id, e.semester_id, e.academic_year_id
                FROM result_exam_context e
                JOIN curricula cv ON cv.id=e.curriculum_id AND cv.college_id=e.college_id
                WHERE e.college_id=:c AND e.authority_scope_id=:scope AND e.exam_date BETWEEN :from AND :to
                  AND cv.status IN ('PUBLISHED','ARCHIVED')
                ORDER BY e.id
                """, params("c", college, "scope", scope, "from", period.academicFrom(), "to", period.academicTo()),
                (row, i) -> new HistoricalExam(row.getLong("id"), row.getObject("exam_date", LocalDate.class),
                        row.getLong("batch_id"), row.getLong("curriculum_id"), row.getLong("semester_id"),
                        row.getLong("academic_year_id")));
    }

    public List<EnrollmentEvidence> enrollmentEvidence(long college, long course, AcademicScope scope) {
        return jdbc.query("""
                SELECT e.id, e.student_id FROM student_enrollments e
                WHERE e.college_id=:c AND e.course_id=:course AND e.lifecycle_status<>'DRAFT'
                  AND (:curriculum IS NULL OR e.curriculum_id=:curriculum)
                  AND (:batch IS NULL OR e.batch_id=:batch)
                  AND (:year IS NULL OR EXISTS (SELECT 1 FROM student_semester_enrollments p
                      WHERE p.college_id=e.college_id AND p.enrollment_id=e.id AND p.academic_year_id=:year))
                ORDER BY e.id
                """, params("c", college, "course", course, "curriculum", scope.curriculum(), "batch", scope.batch(),
                "year", scope.year()), (row, i) -> new EnrollmentEvidence(row.getLong("id"), row.getLong("student_id")));
    }

    public Assignment assignment(long college, ScopeKey key, Instant asOf) {
        List<Assignment> matches = jdbc.query("""
                SELECT * FROM result_policy_assignment WHERE college_id=:c AND course_id=:course
                  AND scope_key=:scope AND academic_from IS NULL
                  AND effective_from<=:asOf AND (effective_to IS NULL OR effective_to>:asOf)
                ORDER BY id LIMIT 2
                """, params("c", college, "course", key.courseId(), "scope", key.authorityScopeId() == null
                        ? 0L : key.authorityScopeId(), "asOf", time(asOf)), ASSIGNMENT);
        return singleAssignment(matches);
    }

    public Assignment historicalAssignment(long college, ScopeKey key, LocalDate examDate, Instant knownAt) {
        return singleAssignment(jdbc.query("""
                SELECT * FROM result_policy_assignment WHERE college_id=:c AND course_id=:course AND scope_key=:scope
                  AND academic_from<=:day AND academic_to>=:day AND effective_from<=:known
                ORDER BY id LIMIT 2
                """, params("c", college, "course", key.courseId(), "scope", key.authorityScopeId(),
                "day", examDate, "known", time(knownAt)), ASSIGNMENT));
    }

    public boolean historicalOverlap(long college, ScopeKey key, HistoricalApplicability dates) {
        return !jdbc.queryForList("""
                SELECT id FROM result_policy_assignment WHERE college_id=:c AND course_id=:course AND scope_key=:scope
                  AND academic_from<=:last AND academic_to>=:first LIMIT 1
                """, params("c", college, "course", key.courseId(), "scope", key.authorityScopeId(),
                "first", dates.academicFrom(), "last", dates.academicTo()), Long.class).isEmpty();
    }

    private Assignment singleAssignment(List<Assignment> matches) {
        if (matches.size() > 1) {
            throw new AppException("RESULT_ASSIGNMENT_AMBIGUOUS", "Multiple effective policy assignments.",
                    HttpStatus.CONFLICT);
        }
        return matches.isEmpty() ? null : matches.getFirst();
    }

    public Global global(long college) {
        return jdbc.query("SELECT * FROM result_global_default WHERE college_id=:c", params("c", college),
                (row, i) -> new Global(row.getLong("policy_version_id"), row.getLong("activation_id"),
                        row.getLong("version"))).stream().findFirst().orElse(null);
    }

    public Activation globalAt(long college, Instant asOf) {
        return jdbc.query("""
                SELECT * FROM result_policy_activation WHERE college_id=:c AND operation='GLOBAL'
                  AND effective_at<=:asOf ORDER BY effective_at DESC, id DESC LIMIT 1
                """, params("c", college, "asOf", time(asOf)), this::activation).stream().findFirst().orElse(null);
    }

    public Activation replay(long college, String key) {
        return jdbc.query("SELECT * FROM result_policy_activation WHERE college_id=:c AND idempotency_key=:key",
                params("c", college, "key", key), this::activation).stream().findFirst().orElse(null);
    }

    public Impact impact(long college, long id) {
        return jdbc.query("SELECT * FROM result_policy_impact WHERE college_id=:c AND id=:id",
                params("c", college, "id", id), (row, i) -> new Impact(id, row.getLong("target_version_id"),
                        decode(row.getString("command_json"), ImpactCommand.class),
                        decode(row.getString("review_json"), ImpactReview.class), row.getString("dependencies_digest"),
                        row.getString("confirmation_digest"), instant(row, "expires_at")))
                .stream().findFirst().orElseThrow(() -> missing("Impact preview"));
    }

    public long saveImpact(long college, long target, ImpactCommand command, ImpactReview review, String dependencies,
                           String confirmation, Instant now, Instant expires) {
        return insert("result_policy_impact", params("college_id", college, "target_version_id", target,
                "command_json", encode(command), "review_json", encode(review), "dependencies_digest", dependencies,
                "confirmation_digest", confirmation, "created_at", time(now), "expires_at", time(expires)));
    }

    public long activate(long college, Impact impact, ActivationCommand command, long actor, String digest,
                         Instant now, List<Long> inventory) {
        return insert("result_policy_activation", params("college_id", college, "impact_id", impact.id(),
                "policy_version_id", impact.target(), "idempotency_key", command.idempotencyKey(), "request_digest", digest,
                "operation", impact.command().operation().name(), "actor_user_id", actor, "reason", command.reason().strip(),
                "effective_at", time(now), "reviewed_inventory", encode(inventory)));
    }

    public boolean seal(long college, long id, long version) {
        return jdbc.update("""
                UPDATE result_policy_version SET state='SEALED', version=version+1
                 WHERE college_id=:c AND id=:id AND state='DRAFT' AND version=:version
                """, params("c", college, "id", id, "version", version)) == 1;
    }

    public boolean setGlobal(long college, long policy, long activation, Global previous) {
        if (previous == null) {
            return jdbc.update("""
                    INSERT INTO result_global_default (college_id,policy_version_id,activation_id)
                    VALUES (:c,:policy,:activation)
                    """, params("c", college, "policy", policy, "activation", activation)) == 1;
        }
        return jdbc.update("""
                UPDATE result_global_default SET policy_version_id=:policy, activation_id=:activation, version=version+1
                 WHERE college_id=:c AND version=:version
                """, params("c", college, "policy", policy, "activation", activation, "version", previous.version())) == 1;
    }

    public boolean close(long college, Assignment assignment, Instant end) {
        return jdbc.update("""
                UPDATE result_policy_assignment SET effective_to=:end, version=version+1
                 WHERE college_id=:c AND id=:id AND version=:version AND effective_to IS NULL
                """, params("c", college, "id", assignment.id(), "end", time(end), "version", assignment.version())) == 1;
    }

    public void assign(long college, ScopeKey scope, long policy, long activation, AssignmentKind kind, Instant now,
                       HistoricalApplicability historical) {
        insert("result_policy_assignment", params("college_id", college, "course_id", scope.courseId(),
                "authority_scope_id", scope.authorityScopeId(), "policy_version_id", policy, "activation_id", activation,
                "kind", kind.name(), "effective_from", time(now),
                "academic_from", historical == null ? null : historical.academicFrom(),
                "academic_to", historical == null ? null : historical.academicTo()));
    }

    public void defer(long college, long activation, ScopeKey scope, long before, long after) {
        insert("result_recalculation_intent", params("college_id", college, "activation_id", activation,
                "course_id", scope.courseId(), "authority_scope_id", scope.authorityScopeId(),
                "prior_policy_version_id", before, "next_policy_version_id", after));
    }

    public List<Long> deferred(long college, long activation) {
        return jdbc.queryForList("""
                SELECT DISTINCT course_id FROM result_recalculation_intent
                 WHERE college_id=:c AND activation_id=:id ORDER BY course_id
                """, params("c", college, "id", activation), Long.class);
    }

    public CourseDisplay display(long college, long course) {
        return jdbc.query("""
                SELECT version, preferences FROM result_course_display_preference WHERE college_id=:c AND course_id=:id
                """, params("c", college, "id", course), (row, i) ->
                new CourseDisplay(course, row.getLong("version"), decode(row.getString("preferences"), DISPLAY)))
                .stream().findFirst().orElse(new CourseDisplay(course, null, List.of()));
    }

    public boolean saveDisplay(long college, long course, Long expected, List<DisplayPreference> preferences) {
        Map<String, Object> args = params("c", college, "id", course, "version", expected, "preferences", encode(preferences));
        if (expected == null) {
            return jdbc.update("""
                    INSERT INTO result_course_display_preference (college_id,course_id,preferences) VALUES (:c,:id,:preferences)
                    """, args) == 1;
        }
        return jdbc.update("""
                UPDATE result_course_display_preference SET preferences=:preferences,version=version+1
                 WHERE college_id=:c AND course_id=:id AND version=:version
                """, args) == 1;
    }

    public Page<Audit> audit(long college, int page, int size) {
        return page("audit_events", " AND event_type IN (:events)", "id DESC",
                params("c", college, "events", List.of("RESULT_POLICY_ACTIVATED", "RESULT_POLICY_IMPACT_PREVIEWED",
                        "RESULT_COURSE_DISPLAY_UPDATED")), page, size, (row, i) ->
                        new Audit(row.getLong("id"), row.getLong("actor_user_id"), row.getString("event_type"),
                                row.getString("outcome"), decode(row.getString("metadata_json"),
                                com.fasterxml.jackson.databind.JsonNode.class), row.getTimestamp("created_at").toInstant()));
    }

    private <T> Page<T> page(String table, String filter, String order, Map<String, Object> bindings,
                             int page, int size, RowMapper<T> mapper) {
        String from = " FROM " + table + " WHERE college_id=:c" + filter;
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        return new Page<>(jdbc.query("SELECT *" + from + " ORDER BY " + order + " LIMIT :limit OFFSET :offset",
                bindings, mapper), page, size, total);
    }

    private Activation activation(ResultSet row, int index) throws SQLException {
        return new Activation(row.getLong("id"), row.getLong("impact_id"), row.getLong("policy_version_id"),
                Operation.valueOf(row.getString("operation")), instant(row, "effective_at"),
                row.getString("request_digest"), decode(row.getString("reviewed_inventory"), IDS));
    }

    private long insert(String table, Map<String, Object> fields) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO " + table + " (" + String.join(", ", fields.keySet()) + ") VALUES (:"
                        + String.join(", :", fields.keySet()) + ")",
                new MapSqlParameterSource(fields), key, new String[]{"id"});
        return key.getKey().longValue();
    }

    public String encode(Object item) {
        try {
            return json.writeValueAsString(item);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize governance record.", ex);
        }
    }

    private <T> T decode(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted governance record.", ex);
        }
    }

    private <T> T decode(String value, TypeReference<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted governance record.", ex);
        }
    }

    // V20 uses DATETIME(6) for system history. Store the literal UTC value without JDBC TIMESTAMP conversion.
    private static LocalDateTime time(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static AppException missing(String resource) {
        return new AppException("RESULT_GOVERNANCE_NOT_FOUND", resource + " not found in this College.", HttpStatus.NOT_FOUND);
    }
}
