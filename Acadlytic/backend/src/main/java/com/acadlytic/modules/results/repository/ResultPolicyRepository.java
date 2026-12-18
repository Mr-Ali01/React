package com.acadlytic.modules.results.repository;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.acadlytic.modules.results.repository.ResultReferenceRepository.params;
import static com.acadlytic.modules.results.service.PolicyRuleValidator.normalize;

@Repository
public class ResultPolicyRepository {
    private static final RowMapper<Policy> POLICY = (row, index) ->
            new Policy(row.getLong("id"), row.getString("code"), row.getString("name"));
    private static final RowMapper<Version> VERSION = (row, index) -> new Version(row.getLong("id"),
            row.getLong("policy_id"), row.getInt("revision"), row.getLong("version"), row.getString("state"),
            row.getObject("source_version_id", Long.class), row.getObject("source_edit_version", Long.class));

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;

    public ResultPolicyRepository(NamedParameterJdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public Policy createPolicy(long college, String code, String name) {
        return policy(college, insert("result_policy", params("college_id", college, "code", code, "name", name)));
    }

    public Policy policy(long college, long id) {
        return one("SELECT * FROM result_policy WHERE college_id=:college AND id=:id", college, id, POLICY);
    }

    public Version version(long college, long id) {
        return one("SELECT * FROM result_policy_version WHERE college_id=:college AND id=:id", college, id, VERSION);
    }

    public Version createDraft(long college, long policy, Version source) {
        int revision = jdbc.queryForObject("""
                SELECT COALESCE(MAX(revision),0)+1 FROM result_policy_version WHERE college_id=:college AND policy_id=:id
                """, params("college", college, "id", policy), Integer.class);
        long id = insert("result_policy_version", params("college_id", college, "policy_id", policy,
                "source_version_id", source == null ? null : source.id(),
                "source_edit_version", source == null ? null : source.version(), "revision", revision));
        return version(college, id);
    }

    public Page<Policy> policies(long college, int page, int size) {
        return page("result_policy", "id DESC", params("college", college), "", page, size, POLICY);
    }

    public Page<Version> versions(long college, long policy, int page, int size) {
        return page("result_policy_version", "revision DESC", params("college", college, "policy", policy),
                " AND policy_id=:policy", page, size, VERSION);
    }

    public Configuration configuration(long college, long id) {
        List<Component> components = children("result_assessment_component", college, id, (row, i) ->
                new Component(row.getString("code"), row.getString("label"), row.getString("component_type"),
                        enumValue(row, "unit_type", UnitType.class), enumValue(row, "requirement_type", RequirementType.class),
                        decimal(row, "min_marks"), decimal(row, "max_marks"), decimal(row, "weight"),
                        decimal(row, "pass_marks"), row.getBoolean("required_component"), row.getBoolean("credit_eligible")));
        List<Grade> grades = children("result_grade_band", college, id, (row, i) ->
                new Grade(row.getString("code"), row.getString("label"), decimal(row, "points"),
                        decimal(row, "lower_bound"), decimal(row, "upper_bound"), row.getBoolean("lower_inclusive"),
                        row.getBoolean("upper_inclusive"), enumValue(row, "outcome", Outcome.class)));
        List<GradeAlias> aliases = jdbc.query("""
                SELECT a.code, g.code AS grade_code FROM result_grade_alias a JOIN result_grade_band g
                  ON g.id=a.grade_id AND g.college_id=a.college_id AND g.policy_version_id=a.policy_version_id
                WHERE a.college_id=:college AND a.policy_version_id=:id ORDER BY a.id
                """, params("college", college, "id", id),
                (row, i) -> new GradeAlias(row.getString("code"), row.getString("grade_code")));
        List<Metric> metrics = children("result_metric", college, id, (row, i) ->
                new Metric(enumValue(row, "code", MetricCode.class), row.getBoolean("official_reported"),
                        row.getBoolean("derived_intent")));
        List<CalculationRule> rules = children("result_calculation_rule", college, id, (row, i) ->
                new CalculationRule(enumValue(row, "metric_code", MetricCode.class), enumValue(row, "family", Family.class),
                        enumValue(row, "evidence_status", EvidenceStatus.class), row.getString("source_evidence"),
                        decode(row.getString("parameters"))));
        List<ExceptionalStatus> exceptional = children("result_exceptional_status", college, id, (row, i) ->
                new ExceptionalStatus(row.getString("code"), row.getString("label"),
                        enumValue(row, "category", StatusCategory.class)));
        return one("SELECT * FROM result_policy_version WHERE college_id=:college AND id=:id", college, id,
                (row, i) -> new Configuration(enumValue(row, "mode", Mode.class),
                        row.getObject("authority_id", Long.class), row.getObject("regulation_id", Long.class),
                        row.getString("source_evidence"), decimal(row, "point_min"), decimal(row, "point_max"),
                        decimal(row, "grade_range_max"), enumValue(row, "grade_basis", MetricCode.class),
                        row.getBoolean("require_grade_coverage"),
                        decimal(row, "aggregate_pass"), enumValue(row, "credit_rule", CreditRule.class),
                        rounding(row, "intermediate"), rounding(row, "output"), components, grades, aliases,
                        metrics, rules, exceptional));
    }

    public List<DisplayPreference> display(long college, long id) {
        return children("result_display_preference", college, id, (row, i) ->
                new DisplayPreference(enumValue(row, "metric_code", MetricCode.class), row.getInt("decimal_places")));
    }

    public boolean advanceDraft(long college, long id, long expectedVersion) {
        return jdbc.update("""
                UPDATE result_policy_version SET version=version+1 WHERE college_id=:college AND id=:id
                  AND version=:version AND state='DRAFT'
                """, params("college", college, "id", id, "version", expectedVersion)) == 1;
    }

    public void replaceConfiguration(long college, long id, Configuration config) {
        lockDraft(college, id);
        Map<String, Object> fields = params("mode", name(config.mode()), "authority_id", config.authorityId(),
                "regulation_id", config.regulationId(), "source_evidence", config.sourceEvidence(),
                "point_min", value(config.pointMin()), "point_max", value(config.pointMax()),
                "grade_range_max", value(config.gradeRangeMax()), "grade_basis", name(config.gradeBasis()),
                "require_grade_coverage", config.requireGradeCoverage(),
                "aggregate_pass", value(config.aggregatePass()), "credit_rule", name(config.creditRule()));
        putRounding(fields, "intermediate", config.intermediateRounding());
        putRounding(fields, "output", config.outputRounding());
        String updates = String.join(", ", fields.keySet().stream().map(key -> key + "=:" + key).toList());
        fields.put("college", college);
        fields.put("id", id);
        jdbc.update("UPDATE result_policy_version SET " + updates + " WHERE college_id=:college AND id=:id", fields);
        for (String table : List.of("result_display_preference", "result_calculation_rule", "result_metric",
                "result_grade_alias", "result_grade_band", "result_assessment_component", "result_exceptional_status")) {
            deleteChildren(table, college, id);
        }
        for (Component component : config.components()) {
            child("result_assessment_component", college, id, params("code", normalize(component.code()),
                    "label", component.label().trim(), "component_type", normalize(component.type()),
                    "unit_type", name(component.unitType()), "requirement_type", name(component.requirementType()),
                    "min_marks", value(component.minimum()), "max_marks", value(component.maximum()),
                    "weight", value(component.weight()), "pass_marks", value(component.passThreshold()),
                    "required_component", component.required(), "credit_eligible", component.creditEligible()));
        }
        Map<String, Long> gradeIds = new HashMap<>();
        for (Grade grade : config.gradeBands()) {
            String code = normalize(grade.code());
            gradeIds.put(code, child("result_grade_band", college, id, params("code", code, "label", grade.label().trim(),
                    "points", value(grade.points()), "lower_bound", value(grade.lower()), "upper_bound", value(grade.upper()),
                    "lower_inclusive", grade.lowerInclusive(), "upper_inclusive", grade.upperInclusive(),
                    "outcome", name(grade.outcome()))));
        }
        for (GradeAlias alias : config.gradeAliases()) {
            child("result_grade_alias", college, id, params("code", normalize(alias.code()),
                    "grade_id", gradeIds.get(normalize(alias.gradeCode()))));
        }
        for (Metric metric : config.metrics()) {
            child("result_metric", college, id, params("code", metric.code().name(),
                    "official_reported", metric.officialReported(), "derived_intent", metric.derivedIntent()));
        }
        for (CalculationRule rule : config.rules()) {
            child("result_calculation_rule", college, id, params("metric_code", rule.output().name(),
                    "family", rule.family().name(), "evidence_status", rule.evidenceStatus().name(),
                    "source_evidence", rule.sourceEvidence(), "parameters", encode(rule.parameters())));
        }
        for (ExceptionalStatus status : config.exceptionalStatuses()) {
            child("result_exceptional_status", college, id, params("code", normalize(status.code()),
                    "label", status.label().trim(), "category", status.category().name()));
        }
    }

    public void replaceDisplay(long college, long id, List<DisplayPreference> preferences) {
        lockDraft(college, id);
        deleteChildren("result_display_preference", college, id);
        for (DisplayPreference preference : preferences) {
            child("result_display_preference", college, id, params("metric_code", preference.metricCode().name(),
                    "decimal_places", preference.decimalPlaces()));
        }
    }

    private <T> T one(String sql, long college, long id, RowMapper<T> mapper) {
        return jdbc.query(sql, params("college", college, "id", id), mapper).stream().findFirst()
                .orElseThrow(() -> new AppException("RESULT_POLICY_NOT_FOUND", "Policy reference not found.",
                        HttpStatus.NOT_FOUND));
    }

    private void lockDraft(long college, long id) {
        String state = one("SELECT state FROM result_policy_version WHERE college_id=:college AND id=:id FOR UPDATE",
                college, id, (row, index) -> row.getString("state"));
        if (!"DRAFT".equals(state)) {
            throw new AppException("RESULT_POLICY_VERSION_SEALED", "Sealed versions are immutable.", HttpStatus.CONFLICT);
        }
    }

    private <T> Page<T> page(String table, String order, Map<String, Object> bindings, String filter, int page, int size,
                             RowMapper<T> mapper) {
        String from = " FROM " + table + " WHERE college_id=:college" + filter;
        long total = jdbc.queryForObject("SELECT COUNT(*)" + from, bindings, Long.class);
        bindings.put("limit", size);
        bindings.put("offset", (long) page * size);
        List<T> items = jdbc.query("SELECT *" + from + " ORDER BY " + order + " LIMIT :limit OFFSET :offset",
                bindings, mapper);
        return new Page<>(items, page, size, total);
    }

    private <T> List<T> children(String table, long college, long id, RowMapper<T> mapper) {
        return jdbc.query("SELECT * FROM " + table + " WHERE college_id=:college AND policy_version_id=:id ORDER BY id",
                params("college", college, "id", id), mapper);
    }

    private long child(String table, long college, long id, Map<String, Object> fields) {
        fields.put("college_id", college);
        fields.put("policy_version_id", id);
        return insert(table, fields);
    }

    private void deleteChildren(String table, long college, long id) {
        jdbc.update("DELETE FROM " + table + " WHERE college_id=:college AND policy_version_id=:id",
                params("college", college, "id", id));
    }

    private long insert(String table, Map<String, Object> values) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.update("INSERT INTO " + table + " (" + String.join(", ", values.keySet()) + ") VALUES (:"
                        + String.join(", :", values.keySet()) + ")",
                new MapSqlParameterSource(values), key, new String[]{"id"});
        return key.getKey().longValue();
    }

    private static <E extends Enum<E>> E enumValue(ResultSet row, String column, Class<E> type) throws SQLException {
        String value = row.getString(column);
        return value == null ? null : Enum.valueOf(type, value);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static DecimalText decimal(ResultSet row, String column) throws SQLException {
        return DecimalText.fromSql(row.getBigDecimal(column));
    }

    private static BigDecimal value(DecimalText value) {
        return value == null ? null : value.value();
    }

    private static Rounding rounding(ResultSet row, String prefix) throws SQLException {
        Integer scale = row.getObject(prefix + "_scale", Integer.class);
        return scale == null ? null : new Rounding(scale, enumValue(row, prefix + "_rounding", RoundingMode.class));
    }

    private static void putRounding(Map<String, Object> fields, String prefix, Rounding rounding) {
        fields.put(prefix + "_scale", rounding == null ? null : rounding.scale());
        fields.put(prefix + "_rounding", rounding == null ? null : rounding.mode().name());
    }

    private String encode(RuleParameters parameters) {
        try {
            return json.writeValueAsString(parameters);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize validated rule parameters.", ex);
        }
    }

    private RuleParameters decode(String parameters) {
        try {
            return json.readValue(parameters, RuleParameters.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Invalid persisted rule parameters.", ex);
        }
    }
}
