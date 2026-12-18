package com.acadlytic.modules.results.service;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@org.springframework.stereotype.Component
public class PolicyRuleValidator {
    private static final Set<MetricCode> NUMERIC = Set.of(MetricCode.MARKS, MetricCode.MAX_MARKS,
            MetricCode.PERCENTAGE, MetricCode.GRADE_POINTS, MetricCode.GPA, MetricCode.SGPA, MetricCode.CGPA,
            MetricCode.CREDITS, MetricCode.ASSIGNED_CREDITS, MetricCode.EARNED_CREDITS,
            MetricCode.ELIGIBLE_CREDITS, MetricCode.WAM);

    public Validation validate(Configuration configuration, List<DisplayPreference> preferences) {
        List<Issue> issues = new ArrayList<>();
        if (configuration.mode() == null) {
            incomplete(issues, "mode", "Choose a workflow mode.");
        }
        if (configuration.sourceEvidence() == null || configuration.sourceEvidence().isBlank()) {
            incomplete(issues, "sourceEvidence", "Record the configuration source.");
        }
        validateGrades(configuration, issues);
        Map<String, Component> components = validateComponents(configuration, issues);
        Map<MetricCode, Metric> metrics = new HashMap<>();
        configuration.metrics().forEach(metric -> {
            if (metrics.putIfAbsent(metric.code(), metric) != null || !metric.officialReported() && !metric.derivedIntent()) {
                invalid(issues, "metrics", "Define each metric once with at least one intent.");
            }
        });
        Set<MetricCode> displayMetrics = new HashSet<>();
        preferences.forEach(preference -> {
            if (!displayMetrics.add(preference.metricCode()) || !metrics.containsKey(preference.metricCode())
                    || !NUMERIC.contains(preference.metricCode())) {
                invalid(issues, "displayPreferences", "Display precision applies once per configured numeric metric.");
            }
        });
        Map<MetricCode, Disposition> calculation = new HashMap<>();
        Map<MetricCode, Set<MetricCode>> dependencies = new HashMap<>();
        for (CalculationRule rule : configuration.rules()) {
            Metric output = metrics.get(rule.output());
            if (output == null || !output.derivedIntent() || calculation.containsKey(rule.output())) {
                invalid(issues, "rules", "Each rule must target a distinct configured derived metric.");
                continue;
            }
            calculation.put(rule.output(), validateRule(rule, configuration, metrics, components, issues));
            dependencies.put(rule.output(), inputs(rule));
        }
        validateGradeLookups(configuration, metrics, calculation, dependencies, issues);
        for (MetricCode metric : dependencies.keySet()) {
            if (hasCycle(metric, dependencies, new HashSet<>(), new HashSet<>())) {
                invalid(issues, "rules." + metric, "Derived metric dependencies must not be cyclic.");
                break;
            }
        }
        boolean officialRequired = configuration.mode() == Mode.IMPORT_OFFICIAL || configuration.mode() == Mode.IMPORT_AND_VERIFY;
        boolean derivedRequired = configuration.mode() == Mode.CALCULATE_FROM_DATA || configuration.mode() == Mode.IMPORT_AND_VERIFY;
        if ((officialRequired && metrics.values().stream().noneMatch(Metric::officialReported))
                || (derivedRequired && metrics.values().stream().noneMatch(Metric::derivedIntent))) {
            incomplete(issues, "metrics", "Configure the metric intent required by the workflow mode.");
        }
        if (configuration.mode() == Mode.IMPORT_AND_VERIFY
                && metrics.values().stream().noneMatch(metric -> metric.officialReported() && metric.derivedIntent())) {
            incomplete(issues, "metrics", "Select a metric with both official and derived intent for comparison.");
        }
        List<MetricSupport> support = new ArrayList<>();
        boolean unsupportedSelected = false;
        for (Metric metric : configuration.metrics()) {
            Disposition derived = calculation.getOrDefault(metric.code(), Disposition.INCOMPLETE_CONFIGURATION);
            if (derivedRequired && metric.derivedIntent()) {
                if (derived == Disposition.INCOMPLETE_CONFIGURATION) {
                    incomplete(issues, "metrics." + metric.code(), "Complete the requested calculation configuration.");
                }
                unsupportedSelected |= derived == Disposition.UNSUPPORTED_OPERATION;
            }
            support.add(new MetricSupport(metric.code(), metric.officialReported(),
                    metric.officialReported() ? Disposition.SUPPORTED : Disposition.NOT_CONFIGURED,
                    metric.derivedIntent(), metric.derivedIntent() ? derived : Disposition.NOT_CONFIGURED));
        }
        boolean complete = issues.stream().noneMatch(issue -> !issue.code().equals("UNSUPPORTED_OPERATION"));
        Disposition disposition = unsupportedSelected ? Disposition.UNSUPPORTED_OPERATION
                : complete ? Disposition.SUPPORTED : Disposition.INCOMPLETE_CONFIGURATION;
        return new Validation(complete, disposition, List.copyOf(issues), List.copyOf(support));
    }

    private void validateGrades(Configuration configuration, List<Issue> issues) {
        BigDecimal pointMin = decimal(configuration.pointMin(), "pointMin", issues);
        BigDecimal pointMax = decimal(configuration.pointMax(), "pointMax", issues);
        BigDecimal rangeMax = decimal(configuration.gradeRangeMax(), "gradeRangeMax", issues);
        if (negative(pointMin) || negative(pointMax) || exceeds(pointMin, pointMax)
                || rangeMax != null && rangeMax.signum() <= 0) {
            invalid(issues, "gradeScale", "Grade scale bounds must be ordered and non-negative, with a positive range maximum.");
        }
        Set<String> grades = new HashSet<>();
        List<Interval> ranges = new ArrayList<>();
        for (Grade grade : configuration.gradeBands()) {
            String code = canonicalCode(grade.code(), "gradeBands.code", issues);
            if (!grades.add(code)) {
                invalid(issues, "gradeBands.code", "Duplicate normalized grade code.");
            }
            String field = "gradeBands." + code;
            BigDecimal points = decimal(grade.points(), field + ".points", issues);
            if (negative(points) || exceeds(pointMin, points) || exceeds(points, pointMax)) {
                invalid(issues, field + ".points", "Grade points must be within the configured scale.");
            } else if (points != null && (pointMin == null || pointMax == null)) {
                incomplete(issues, field + ".points", "Provide both point scale bounds.");
            }
            Interval interval = interval(grade.lower(), grade.upper(), grade.lowerInclusive(), grade.upperInclusive(),
                    field, rangeMax, issues);
            if (interval != null) {
                ranges.add(interval);
            }
        }
        Set<String> codes = new HashSet<>(grades);
        for (GradeAlias alias : configuration.gradeAliases()) {
            String code = canonicalCode(alias.code(), "gradeAliases.code", issues);
            if (!codes.add(code) || !grades.contains(normalize(alias.gradeCode()))) {
                invalid(issues, "gradeAliases." + code, "Alias conflicts or references an unknown grade.");
            }
        }
        for (ExceptionalStatus status : configuration.exceptionalStatuses()) {
            if (!codes.add(canonicalCode(status.code(), "exceptionalStatuses.code", issues))) {
                invalid(issues, "exceptionalStatuses.code", "Status conflicts with an existing status, grade or alias.");
            }
        }
        checkRanges(ranges, rangeMax, configuration.requireGradeCoverage(), "gradeBands", issues);
    }

    private Map<String, Component> validateComponents(Configuration configuration, List<Issue> issues) {
        Map<String, Component> components = new HashMap<>();
        for (Component component : configuration.components()) {
            String code = canonicalCode(component.code(), "components.code", issues);
            if (components.putIfAbsent(code, component) != null) {
                invalid(issues, "components.code", "Duplicate normalized component code.");
            }
            canonicalCode(component.type(), "components." + code + ".type", issues);
            String field = "components." + code;
            BigDecimal min = decimal(component.minimum(), field + ".minimum", issues);
            BigDecimal max = decimal(component.maximum(), field + ".maximum", issues);
            BigDecimal pass = decimal(component.passThreshold(), field + ".passThreshold", issues);
            BigDecimal weight = decimal(component.weight(), field + ".weight", issues);
            if (negative(min) || max != null && max.signum() <= 0 || exceeds(min, max)
                    || negative(pass) || exceeds(min, pass) || exceeds(pass, max) || negative(weight)
                    || exceeds(weight, BigDecimal.ONE)
                    || component.requirementType() == RequirementType.NON_CREDIT && component.creditEligible()) {
                invalid(issues, field, "Invalid marks, passing threshold, weight or non-credit eligibility.");
            } else if (max == null && (min != null || pass != null)) {
                incomplete(issues, field + ".maximum", "Provide a maximum for applicable marks.");
            }
        }
        BigDecimal aggregate = decimal(configuration.aggregatePass(), "aggregatePass", issues);
        if (negative(aggregate)) {
            invalid(issues, "aggregatePass", "Aggregate passing threshold cannot be negative.");
        }
        return components;
    }

    private Disposition validateRule(CalculationRule rule, Configuration configuration, Map<MetricCode, Metric> metrics,
                                    Map<String, Component> components, List<Issue> issues) {
        String field = "rules." + rule.output();
        int firstIssue = issues.size();
        RuleParameters params = rule.parameters();
        BigDecimal denominator = decimal(params.denominator(), field + ".denominator", issues);
        decimal(params.factor(), field + ".factor", issues);
        decimal(params.offset(), field + ".offset", issues);
        BigDecimal maximum = decimal(params.inputMaximum(), field + ".inputMaximum", issues);
        if (denominator != null && denominator.signum() <= 0 || maximum != null && maximum.signum() <= 0) {
            invalid(issues, field, "Denominators and input maxima must be positive.");
        }
        Set<String> supplied = new HashSet<>();
        if (params.input() != null) supplied.add("input");
        if (params.denominator() != null) supplied.add("denominator");
        if (params.factor() != null) supplied.add("factor");
        if (params.offset() != null) supplied.add("offset");
        if (params.inputMaximum() != null) supplied.add("inputMaximum");
        if (params.clearance() != null) supplied.add("clearance");
        if (!params.componentCodes().isEmpty()) supplied.add("componentCodes");
        if (!params.bands().isEmpty()) supplied.add("bands");
        Set<String> allowed = switch (rule.family()) {
            case MARKS_PERCENTAGE -> Set.of("denominator");
            case ADDITIVE_COMPONENTS, WEIGHTED_COMPONENTS -> Set.of("componentCodes");
            case WEIGHTED_GRADE_POINTS, WEIGHTED_MARKS -> Set.of();
            case LINEAR_OFFSET -> Set.of("input", "factor", "offset");
            case CONDITIONAL_RANGES -> Set.of("input", "inputMaximum", "bands");
            case CLEARANCE_ELIGIBILITY -> Set.of("clearance");
        };
        if (!allowed.containsAll(supplied)) {
            invalid(issues, field, "A supplied parameter does not apply to this bounded family.");
        }
        boolean compatible = switch (rule.family()) {
            case MARKS_PERCENTAGE -> rule.output() == MetricCode.PERCENTAGE;
            case ADDITIVE_COMPONENTS, WEIGHTED_COMPONENTS -> rule.output() == MetricCode.MARKS;
            case WEIGHTED_GRADE_POINTS -> Set.of(MetricCode.GPA, MetricCode.SGPA, MetricCode.CGPA).contains(rule.output());
            case WEIGHTED_MARKS -> rule.output() == MetricCode.WAM;
            case LINEAR_OFFSET, CONDITIONAL_RANGES -> NUMERIC.contains(rule.output());
            case CLEARANCE_ELIGIBILITY -> Set.of(MetricCode.ACADEMIC_OUTCOME, MetricCode.ELIGIBLE_CREDITS,
                    MetricCode.EARNED_CREDITS).contains(rule.output());
        };
        if (!compatible) {
            invalid(issues, field + ".output", "The output metric does not apply to this family.");
        }
        switch (rule.family()) {
            case MARKS_PERCENTAGE -> {
                if ((!metrics.containsKey(MetricCode.MAX_MARKS) && params.denominator() == null)
                        || !metrics.containsKey(MetricCode.MARKS)) {
                    incomplete(issues, field, "Configure marks and a maximum or positive fixed denominator.");
                }
            }
            case ADDITIVE_COMPONENTS, WEIGHTED_COMPONENTS -> validateComponentRule(rule, components,
                    configuration.aggregatePass(), issues, field);
            case WEIGHTED_GRADE_POINTS, WEIGHTED_MARKS -> {
                MetricCode required = rule.family() == Family.WEIGHTED_GRADE_POINTS ? MetricCode.GRADE_POINTS : MetricCode.MARKS;
                if (!metrics.containsKey(required) || !metrics.containsKey(MetricCode.ELIGIBLE_CREDITS)) {
                    incomplete(issues, field, "Configure the weighted input metric and eligible credits.");
                }
            }
            case LINEAR_OFFSET, CONDITIONAL_RANGES -> {
                if (params.input() == null || !metrics.containsKey(params.input())) {
                    incomplete(issues, field + ".input", "Configure the source metric.");
                } else if (!NUMERIC.contains(params.input()) || params.input() == rule.output()) {
                    invalid(issues, field + ".input", "Use a distinct numeric input metric.");
                }
                if (rule.family() == Family.LINEAR_OFFSET && (params.factor() == null || params.offset() == null)) {
                    incomplete(issues, field, "Provide both factor and offset explicitly.");
                }
                if (rule.family() == Family.CONDITIONAL_RANGES) {
                    List<Interval> ranges = new ArrayList<>();
                    for (ConditionalBand band : params.bands()) {
                        decimal(band.output(), field + ".bands.output", issues);
                        Interval interval = interval(band.lower(), band.upper(), band.lowerInclusive(),
                                band.upperInclusive(), field + ".bands", maximum, issues);
                        if (interval != null) ranges.add(interval);
                    }
                    checkRanges(ranges, maximum, true, field + ".bands", issues);
                }
            }
            case CLEARANCE_ELIGIBILITY -> {
                if (params.clearance() == null || configuration.creditRule() == null) {
                    incomplete(issues, field, "Select an explicit clearance and credit rule.");
                } else if (configuration.creditRule() != params.clearance() || params.clearance() == CreditRule.NO_CREDIT) {
                    invalid(issues, field, "The clearance rule conflicts with policy credit eligibility.");
                } else {
                    CreditRule clearance = params.clearance();
                    if ((clearance == CreditRule.OVERALL_PASS || clearance == CreditRule.BOTH)
                            && configuration.aggregatePass() == null) {
                        incomplete(issues, field, "Configure the aggregate passing threshold.");
                    }
                    if ((clearance == CreditRule.REQUIRED_COMPONENTS_PASS || clearance == CreditRule.BOTH)
                            && (components.values().stream().noneMatch(Component::required)
                                || components.values().stream().filter(Component::required)
                                    .anyMatch(component -> component.passThreshold() == null))) {
                        incomplete(issues, field, "Configure passing thresholds for required components.");
                    }
                    if (rule.output() != MetricCode.ACADEMIC_OUTCOME && !metrics.containsKey(MetricCode.ASSIGNED_CREDITS)) {
                        incomplete(issues, field, "Configure the assigned-credit input.");
                    }
                }
            }
        }
        if (NUMERIC.contains(rule.output()) && (configuration.intermediateRounding() == null
                || configuration.outputRounding() == null)) {
            incomplete(issues, field + ".rounding", "Specify intermediate and output rounding independently.");
        }
        if (rule.evidenceStatus() != EvidenceStatus.VERIFIED) {
            issues.add(new Issue(field + ".sourceEvidence", "UNSUPPORTED_OPERATION",
                    "Unverified or contradictory evidence blocks this calculation."));
            return Disposition.UNSUPPORTED_OPERATION;
        }
        if (rule.sourceEvidence() == null || rule.sourceEvidence().isBlank()) {
            incomplete(issues, field + ".sourceEvidence", "Provide verified rule evidence.");
        }
        return issues.size() == firstIssue ? Disposition.SUPPORTED : Disposition.INCOMPLETE_CONFIGURATION;
    }

    private void validateGradeLookups(Configuration config, Map<MetricCode, Metric> metrics,
                                      Map<MetricCode, Disposition> calculation,
                                      Map<MetricCode, Set<MetricCode>> dependencies, List<Issue> issues) {
        MetricCode basis = config.gradeBasis();
        if (basis != null && basis != MetricCode.MARKS && basis != MetricCode.PERCENTAGE) {
            invalid(issues, "gradeBasis", "Grade bands apply to marks or percentage.");
        }
        Metric grade = metrics.get(MetricCode.GRADE);
        if (grade != null && grade.derivedIntent()) {
            if (basis == null || !metrics.containsKey(basis) || !config.requireGradeCoverage()
                    || issues.stream().anyMatch(issue -> issue.field().startsWith("gradeBand")
                            || issue.field().equals("gradeBasis") || issue.field().equals("gradeScale"))) {
                incomplete(issues, "metrics.GRADE", "Choose a configured grade basis and complete grade bands.");
            } else {
                calculation.put(MetricCode.GRADE, Disposition.SUPPORTED);
                dependencies.put(MetricCode.GRADE, Set.of(basis));
            }
        }
        Metric points = metrics.get(MetricCode.GRADE_POINTS);
        if (points != null && points.derivedIntent() && !calculation.containsKey(MetricCode.GRADE_POINTS)
                && grade != null && config.pointMin() != null && config.pointMax() != null
                && !config.gradeBands().isEmpty() && config.gradeBands().stream().allMatch(band -> band.points() != null)) {
            calculation.put(MetricCode.GRADE_POINTS, Disposition.SUPPORTED);
            dependencies.put(MetricCode.GRADE_POINTS, Set.of(MetricCode.GRADE));
        }
    }

    private Set<MetricCode> inputs(CalculationRule rule) {
        return switch (rule.family()) {
            case MARKS_PERCENTAGE -> rule.parameters().denominator() == null
                    ? Set.of(MetricCode.MARKS, MetricCode.MAX_MARKS) : Set.of(MetricCode.MARKS);
            case WEIGHTED_GRADE_POINTS -> Set.of(MetricCode.GRADE_POINTS, MetricCode.ELIGIBLE_CREDITS);
            case WEIGHTED_MARKS -> Set.of(MetricCode.MARKS, MetricCode.ELIGIBLE_CREDITS);
            case LINEAR_OFFSET, CONDITIONAL_RANGES -> rule.parameters().input() == null
                    ? Set.of() : Set.of(rule.parameters().input());
            case CLEARANCE_ELIGIBILITY -> rule.output() == MetricCode.ACADEMIC_OUTCOME
                    ? Set.of() : Set.of(MetricCode.ASSIGNED_CREDITS);
            case ADDITIVE_COMPONENTS, WEIGHTED_COMPONENTS -> Set.of();
        };
    }

    private boolean hasCycle(MetricCode code, Map<MetricCode, Set<MetricCode>> edges,
                             Set<MetricCode> visiting, Set<MetricCode> checked) {
        if (checked.contains(code)) return false;
        if (!visiting.add(code)) return true;
        for (MetricCode input : edges.getOrDefault(code, Set.of())) {
            if (hasCycle(input, edges, visiting, checked)) return true;
        }
        visiting.remove(code);
        checked.add(code);
        return false;
    }

    private void validateComponentRule(CalculationRule rule, Map<String, Component> components, DecimalText pass,
                                       List<Issue> issues, String field) {
        Set<String> seen = new HashSet<>();
        BigDecimal weights = BigDecimal.ZERO;
        BigDecimal maximum = BigDecimal.ZERO;
        boolean weighted = rule.family() == Family.WEIGHTED_COMPONENTS;
        boolean missingWeight = false;
        boolean missingMaximum = false;
        if (rule.parameters().componentCodes().isEmpty()) {
            incomplete(issues, field, "Select applicable component codes.");
        }
        for (String code : rule.parameters().componentCodes()) {
            Component component = components.get(normalize(code));
            if (component == null || !seen.add(normalize(code))) {
                invalid(issues, field + ".componentCodes", "Components must exist and may only appear once.");
                continue;
            }
            BigDecimal weight = decimal(component.weight(), field + ".weight", issues);
            BigDecimal max = decimal(component.maximum(), field + ".maximum", issues);
            if (weight == null) missingWeight = true;
            if (max == null) missingMaximum = true;
            if (weight != null) weights = weights.add(weight);
            if (max != null && (!weighted || weight != null)) {
                maximum = maximum.add(weighted ? max.multiply(weight) : max);
            }
        }
        if (!seen.isEmpty()) {
            if (missingMaximum || weighted && missingWeight) {
                incomplete(issues, field, "Provide component maxima and all applicable weights.");
            } else {
                if (weighted && weights.compareTo(BigDecimal.ONE) != 0) {
                    invalid(issues, field + ".weight", "Selected weights must sum exactly to one.");
                }
                if (exceeds(decimal(pass, "aggregatePass", issues), maximum)) {
                    invalid(issues, "aggregatePass", "Threshold exceeds the configured aggregate maximum.");
                }
            }
        }
    }

    private record Interval(BigDecimal lower, BigDecimal upper, boolean lowerInclusive, boolean upperInclusive) {}

    private Interval interval(DecimalText lower, DecimalText upper, boolean lowerInclusive, boolean upperInclusive,
                              String field, BigDecimal max, List<Issue> issues) {
        BigDecimal lo = decimal(lower, field + ".lower", issues);
        BigDecimal hi = decimal(upper, field + ".upper", issues);
        if (lower == null && upper == null) return null;
        if (lo == null || hi == null || negative(lo) || exceeds(lo, hi) || exceeds(hi, max)
                || lo.compareTo(hi) == 0 && !(lowerInclusive && upperInclusive)) {
            invalid(issues, field, "Provide a non-empty ordered interval within the configured range.");
            return null;
        }
        return new Interval(lo, hi, lowerInclusive, upperInclusive);
    }

    private void checkRanges(List<Interval> ranges, BigDecimal maximum, boolean requireCoverage,
                             String field, List<Issue> issues) {
        ranges.sort(Comparator.comparing(Interval::lower).thenComparing(range -> !range.lowerInclusive()));
        Interval previous = null;
        boolean gap = false;
        for (Interval range : ranges) {
            if (previous != null) {
                int join = previous.upper().compareTo(range.lower());
                if (join > 0 || join == 0 && previous.upperInclusive() && range.lowerInclusive()) {
                    invalid(issues, field, "Ranges overlap or share an inclusive boundary.");
                }
                gap |= join < 0 || join == 0 && !previous.upperInclusive() && !range.lowerInclusive();
            }
            if (previous == null || range.upper().compareTo(previous.upper()) >= 0) previous = range;
        }
        if (requireCoverage && (ranges.isEmpty() || maximum == null || gap
                || ranges.getFirst().lower().signum() != 0 || !ranges.getFirst().lowerInclusive()
                || previous.upper().compareTo(maximum) != 0 || !previous.upperInclusive())) {
            incomplete(issues, field, "Ranges must fully and unambiguously cover zero through the configured maximum.");
        }
    }

    private static BigDecimal decimal(DecimalText value, String field, List<Issue> issues) {
        if (value == null) return null;
        if (!value.isValid()) {
            invalid(issues, field, "Use a plain decimal string with up to 14 whole and 10 fractional digits.");
            return null;
        }
        return value.value();
    }

    private static boolean negative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    private static boolean exceeds(BigDecimal left, BigDecimal right) {
        return left != null && right != null && left.compareTo(right) > 0;
    }

    private static String canonicalCode(String value, String field, List<Issue> issues) {
        String code = normalize(value);
        if (code.isBlank() || code.length() > 64) invalid(issues, field, "Use a nonempty code of at most 64 characters.");
        return code;
    }

    public static String normalize(String value) {
        return value.strip().toUpperCase(Locale.ROOT);
    }

    private static void invalid(List<Issue> issues, String field, String message) {
        issues.add(new Issue(field, "INVALID_CONFIGURATION", message));
    }

    private static void incomplete(List<Issue> issues, String field, String message) {
        issues.add(new Issue(field, "INCOMPLETE_CONFIGURATION", message));
    }
}
