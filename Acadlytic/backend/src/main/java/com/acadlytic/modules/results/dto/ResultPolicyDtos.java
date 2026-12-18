package com.acadlytic.modules.results.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public final class ResultPolicyDtos {
    private ResultPolicyDtos() {}

    public enum Mode { IMPORT_OFFICIAL, CALCULATE_FROM_DATA, IMPORT_AND_VERIFY }
    public enum MetricCode {
        MARKS, MAX_MARKS, PERCENTAGE, GRADE, GRADE_POINTS, GPA, SGPA, CGPA, CREDITS,
        ASSIGNED_CREDITS, EARNED_CREDITS, ELIGIBLE_CREDITS, WAM, ACADEMIC_OUTCOME, EXCEPTIONAL_STATUS
    }
    public enum Outcome { PASS, FAIL }
    public enum StatusCategory { ABSENT, WITHHELD, INCOMPLETE, PENDING, OTHER }
    public enum UnitType { THEORY, PRACTICAL, LAB, PROJECT, SEMINAR }
    public enum RequirementType { CORE, ELECTIVE, NON_CREDIT }
    public enum CreditRule { NO_CREDIT, OVERALL_PASS, REQUIRED_COMPONENTS_PASS, BOTH }
    public enum Family {
        MARKS_PERCENTAGE, ADDITIVE_COMPONENTS, WEIGHTED_COMPONENTS, WEIGHTED_GRADE_POINTS,
        WEIGHTED_MARKS, LINEAR_OFFSET, CONDITIONAL_RANGES, CLEARANCE_ELIGIBILITY
    }
    public enum EvidenceStatus { VERIFIED, UNVERIFIED, CONTRADICTORY }
    public enum Disposition { SUPPORTED, INCOMPLETE_CONFIGURATION, UNSUPPORTED_OPERATION, NOT_CONFIGURED }

    public record DecimalText(@JsonValue String text) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static DecimalText fromJson(JsonNode node) {
            if (!node.isTextual()) {
                throw new IllegalArgumentException("Decimal values must be JSON strings.");
            }
            return new DecimalText(node.textValue());
        }

        public static DecimalText fromSql(BigDecimal value) {
            return value == null ? null : new DecimalText(value.stripTrailingZeros().toPlainString());
        }

        public boolean isValid() {
            return text != null && text.matches("-?(0|[1-9][0-9]{0,13})(\\.[0-9]{1,10})?");
        }

        public BigDecimal value() {
            return new BigDecimal(text);
        }
    }

    public record NewPolicy(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String name) {}
    public record NewDraft(@Positive Long sourceVersionId, @PositiveOrZero Long sourceExpectedVersion) {}
    public record DraftPatch(@NotNull @PositiveOrZero Long expectedVersion,
                             @Valid Configuration configuration,
                             @Size(max = 30) List<@Valid @NotNull DisplayPreference> displayPreferences) {}
    public record Configuration(
            Mode mode, @Positive Long authorityId, @Positive Long regulationId,
            @Size(max = 500) String sourceEvidence,
            DecimalText pointMin, DecimalText pointMax, DecimalText gradeRangeMax, MetricCode gradeBasis,
            boolean requireGradeCoverage, DecimalText aggregatePass, CreditRule creditRule,
            @Valid Rounding intermediateRounding, @Valid Rounding outputRounding,
            @Size(max = 100) List<@Valid @NotNull Component> components,
            @Size(max = 100) List<@Valid @NotNull Grade> gradeBands,
            @Size(max = 300) List<@Valid @NotNull GradeAlias> gradeAliases,
            @Size(max = 30) List<@Valid @NotNull Metric> metrics,
            @Size(max = 30) List<@Valid @NotNull CalculationRule> rules,
            @Size(max = 100) List<@Valid @NotNull ExceptionalStatus> exceptionalStatuses) {
        public Configuration {
            components = copy(components);
            gradeBands = copy(gradeBands);
            gradeAliases = copy(gradeAliases);
            metrics = copy(metrics);
            rules = copy(rules);
            exceptionalStatuses = copy(exceptionalStatuses);
        }
    }

    public record Rounding(@NotNull @Min(0) @Max(10) Integer scale, @NotNull RoundingMode mode) {}
    public record Component(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String label,
                            @NotBlank @Size(max = 64) String type, UnitType unitType, RequirementType requirementType,
                            DecimalText minimum, DecimalText maximum, DecimalText weight, DecimalText passThreshold,
                            boolean required, boolean creditEligible) {}
    public record Grade(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String label,
                        DecimalText points, DecimalText lower, DecimalText upper, boolean lowerInclusive,
                        boolean upperInclusive, Outcome outcome) {}
    public record GradeAlias(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 64) String gradeCode) {}
    public record Metric(@NotNull MetricCode code, boolean officialReported, boolean derivedIntent) {}
    public record ExceptionalStatus(@NotBlank @Size(max = 64) String code, @NotBlank @Size(max = 200) String label,
                                    @NotNull StatusCategory category) {}
    public record DisplayPreference(@NotNull MetricCode metricCode, @NotNull @Min(0) @Max(10) Integer decimalPlaces) {}
    public record CalculationRule(@NotNull MetricCode output, @NotNull Family family,
                                  @NotNull EvidenceStatus evidenceStatus, @Size(max = 500) String sourceEvidence,
                                  @Valid @NotNull RuleParameters parameters) {}
    public record RuleParameters(MetricCode input, DecimalText denominator, DecimalText factor, DecimalText offset,
                                 DecimalText inputMaximum, CreditRule clearance,
                                 @Size(max = 100) List<@NotBlank @Size(max = 64) String> componentCodes,
                                 @Size(max = 100) List<@Valid @NotNull ConditionalBand> bands) {
        public RuleParameters {
            componentCodes = copy(componentCodes);
            bands = copy(bands);
        }

        @JsonAnySetter
        public void rejectUnknownParameter(String field, JsonNode ignored) {
            throw new IllegalArgumentException("Unknown bounded formula parameter: " + field);
        }
    }
    public record ConditionalBand(@NotNull DecimalText lower, @NotNull DecimalText upper, boolean lowerInclusive,
                                  boolean upperInclusive, @NotNull DecimalText output) {}
    public record Issue(String field, String code, String message) {}
    public record MetricSupport(MetricCode metric, boolean officialConfigured, Disposition officialDisposition,
                                boolean calculationConfigured, Disposition calculationDisposition) {}
    public record Validation(boolean configurationComplete, Disposition disposition, List<Issue> issues,
                             List<MetricSupport> metrics) {}
    public record Policy(long id, String code, String name) {}
    public record Version(long id, long policyId, int revision, long version, String state, Long sourceVersionId,
                          Long sourceEditVersion) {}
    public record Draft(Version version, Configuration configuration, List<DisplayPreference> displayPreferences,
                        Validation validation) {}
    public record Readiness(boolean stagingAuthorized, String stagingStatus, Draft draft) {}
    public record Page<T>(List<T> items, int page, int size, long totalElements) {}

    private static <T> List<T> copy(List<T> values) {
        return values == null ? List.of() : java.util.Collections.unmodifiableList(new java.util.ArrayList<>(values));
    }
}
