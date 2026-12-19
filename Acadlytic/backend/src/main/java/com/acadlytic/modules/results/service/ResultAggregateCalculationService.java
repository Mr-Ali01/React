package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.EffectiveAggregatePointerView;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.EffectiveContributionDetailRow;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

/**
 * Module 9.3 — Deterministic, University-Independent Semester & Cumulative Calculation Engine.
 * Enforces DV-09-04 (exact BigDecimal, non-terminating division, no double-rounding, DECIMAL(24,10) bounds),
 * DV-09-06 (blocking/review discrepancy exclusion), DV-09-07 (live contribution revalidation),
 * DV-09-08 (cross-semester policy/scale compatibility), and DV-08-11 (single canonical contribution).
 */
@Service
public class ResultAggregateCalculationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal DECIMAL_24_10_MAX = new BigDecimal("99999999999999.9999999999");

    private final ResultProcessingFoundationRepository repository;
    private final AcademicTenantSupport tenant;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public ResultAggregateCalculationService(
            ResultProcessingFoundationRepository repository,
            AcademicTenantSupport tenant,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.tenant = tenant;
        this.objectMapper = objectMapper;
    }

    public record AggregateMetricResult(
            MetricCode metricCode,
            BigDecimal officialValue,
            BigDecimal calculatedValue,
            BigDecimal effectiveValue,
            CoverageCompleteness coverageCompleteness,
            FinalityState finalityState,
            String discrepancyDisposition,
            boolean discrepancyBlocking,
            String inputContributionDigest,
            String calculationEvidenceJson) {}

    /**
     * Pure deterministic aggregate computation for Semester or Cumulative scope.
     */
    public List<AggregateMetricResult> calculateAggregates(
            Configuration policyConfig,
            PolicyProcessingRuleView processingRule,
            List<EffectiveContributionDetailRow> contributions,
            Map<MetricCode, BigDecimal> officialAggregateMetrics,
            CoverageCompleteness coverageCompleteness,
            boolean allowCrossPolicyInCumulative,
            Set<Long> compatiblePolicyVersionIds) {
        Objects.requireNonNull(policyConfig, "Policy configuration is required");
        Mode mode = policyConfig.mode();
        if (mode == null) {
            throw failClosed("POLICY_MODE_MISSING", "Policy mode is required.");
        }
        if (mode != Mode.IMPORT_OFFICIAL) {
            for (CalculationRule rule : policyConfig.rules()) {
                if (rule.evidenceStatus() != EvidenceStatus.VERIFIED) {
                    throw failClosed("POLICY_RULE_UNVERIFIED_OR_CONTRADICTORY",
                            "Aggregate rule for " + rule.output() + " has evidenceStatus=" + rule.evidenceStatus());
                }
            }
        }
        if (mode == Mode.IMPORT_AND_VERIFY) {
            if (processingRule == null
                    || processingRule.state() != ProcessingRuleState.SEALED
                    || processingRule.evidenceStatus() != EvidenceStatus.VERIFIED) {
                throw failClosed("POLICY_PROCESSING_RULE_UNVERIFIED_OR_UNSEALED",
                        "IMPORT_AND_VERIFY requires a SEALED and VERIFIED result_policy_processing_rule.");
            }
        }

        List<EffectiveContributionDetailRow> rows = contributions == null ? List.of() : contributions;
        // DV-09-07 & DV-08-11: Revalidate every contribution and reject duplicates
        revalidateContributions(rows, allowCrossPolicyInCumulative, compatiblePolicyVersionIds);

        String digest = computeContributionDigest(rows);
        Map<MetricCode, BigDecimal> calculatedMap = new LinkedHashMap<>();

        if (mode != Mode.IMPORT_OFFICIAL) {
            // Compute base credit/marks totals first
            BigDecimal totalAssigned = sum(rows, EffectiveContributionDetailRow::effectiveAssignedCredits);
            BigDecimal totalEarned = sum(rows, EffectiveContributionDetailRow::effectiveEarnedCredits);
            BigDecimal totalEligible = sum(rows, EffectiveContributionDetailRow::effectiveEligibleCredits);
            BigDecimal totalMarks = sum(rows, EffectiveContributionDetailRow::effectiveMarks);
            BigDecimal totalMaxMarks = sum(rows, EffectiveContributionDetailRow::maxMarks);

            calculatedMap.put(MetricCode.ASSIGNED_CREDITS, applyOutputRounding(totalAssigned, policyConfig.outputRounding()));
            calculatedMap.put(MetricCode.EARNED_CREDITS, applyOutputRounding(totalEarned, policyConfig.outputRounding()));
            calculatedMap.put(MetricCode.ELIGIBLE_CREDITS, applyOutputRounding(totalEligible, policyConfig.outputRounding()));
            if (totalMarks != null) {
                calculatedMap.put(MetricCode.MARKS, applyOutputRounding(totalMarks, policyConfig.outputRounding()));
            }
            if (totalMaxMarks != null) {
                calculatedMap.put(MetricCode.MAX_MARKS, applyOutputRounding(totalMaxMarks, policyConfig.outputRounding()));
            }

            // Evaluate configured aggregate calculation rules in dependency order (up to 2 passes for derived metrics like LINEAR_OFFSET on CGPA)
            List<CalculationRule> aggregateRules = policyConfig.rules().stream()
                    .filter(r -> Set.of(MetricCode.SGPA, MetricCode.CGPA, MetricCode.GPA, MetricCode.WAM, MetricCode.PERCENTAGE).contains(r.output()))
                    .toList();

            Map<MetricCode, BigDecimal> unroundedDerived = new LinkedHashMap<>();
            unroundedDerived.put(MetricCode.MARKS, totalMarks);
            unroundedDerived.put(MetricCode.MAX_MARKS, totalMaxMarks);
            unroundedDerived.put(MetricCode.ELIGIBLE_CREDITS, totalEligible);

            for (int pass = 0; pass < Math.max(2, aggregateRules.size()); pass++) {
                for (CalculationRule rule : aggregateRules) {
                    if (unroundedDerived.containsKey(rule.output())) continue;
                    BigDecimal computed = tryEvaluateAggregateRule(rule, rows, unroundedDerived, policyConfig);
                    if (computed != null) {
                        unroundedDerived.put(rule.output(), computed);
                        calculatedMap.put(rule.output(), applyOutputRounding(computed, policyConfig.outputRounding()));
                    }
                }
            }
            // OBS-93-06: Fail closed on unresolved or cyclic metric dependencies
            for (CalculationRule rule : aggregateRules) {
                if (!unroundedDerived.containsKey(rule.output())) {
                    throw failClosed("UNRESOLVED_OR_CYCLIC_AGGREGATE_DEPENDENCY",
                            "Aggregate metric " + rule.output() + " has an unresolved or cyclic dependency.");
                }
            }
        }

        // Collect all target metrics across official + calculated
        Set<MetricCode> targetMetrics = new LinkedHashSet<>();
        if (officialAggregateMetrics != null) targetMetrics.addAll(officialAggregateMetrics.keySet());
        targetMetrics.addAll(calculatedMap.keySet());

        List<AggregateMetricResult> results = new ArrayList<>();
        for (MetricCode metric : targetMetrics) {
            BigDecimal offVal = officialAggregateMetrics == null ? null : officialAggregateMetrics.get(metric);
            BigDecimal calcVal = calculatedMap.get(metric);

            EffectiveAggregateResolution effRes = resolveAggregateEffective(mode, processingRule, offVal, calcVal);
            FinalityState finality = (coverageCompleteness == CoverageCompleteness.PARTIAL || effRes.blocking())
                    ? FinalityState.PROVISIONAL
                    : FinalityState.FINAL;

            String evJson = toJson(Map.of(
                    "mode", mode.name(),
                    "metric", metric.name(),
                    "contributionCount", rows.size(),
                    "coverageCompleteness", coverageCompleteness.name(),
                    "discrepancyDisposition", effRes.disposition()));

            results.add(new AggregateMetricResult(
                    metric,
                    checkDecimalBounds(offVal),
                    checkDecimalBounds(calcVal),
                    checkDecimalBounds(effRes.effectiveValue()),
                    coverageCompleteness,
                    finality,
                    effRes.disposition(),
                    effRes.blocking(),
                    digest,
                    evJson));
        }
        return results;
    }

    @Transactional
    public List<AggregateMetricResult> calculateAndPersistSemesterAggregates(
            long enrollmentId,
            long curriculumId,
            long semesterId,
            int semesterNumber,
            long revisionId,
            Configuration policyConfig,
            PolicyProcessingRuleView processingRule,
            Map<MetricCode, BigDecimal> officialAggregateMetrics,
            CoverageCompleteness coverageCompleteness) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        List<EffectiveContributionDetailRow> allUpToSem = repository.listEffectiveContributionsUpToSemester(
                collegeId, enrollmentId, curriculumId, semesterNumber);
        List<EffectiveContributionDetailRow> semRows = allUpToSem.stream()
                .filter(r -> r.semesterId() == semesterId)
                .toList();
        if (semRows.isEmpty()) {
            throw failClosed("NO_EFFECTIVE_CONTRIBUTIONS_FOR_SEMESTER",
                    "No effective contributions exist for semesterId=" + semesterId);
        }

        List<AggregateMetricResult> computed = calculateAggregates(
                policyConfig, processingRule, semRows, officialAggregateMetrics,
                coverageCompleteness, false, Set.of());
        Instant now = clock.instant();

        for (AggregateMetricResult res : computed) {
            long aggId = repository.insertSemesterAggregate(collegeId, new SemesterAggregateCommand(
                    revisionId, enrollmentId, curriculumId, semesterId, res.metricCode(),
                    dt(res.officialValue()), dt(res.calculatedValue()), dt(res.effectiveValue()),
                    res.coverageCompleteness(), res.finalityState(), res.discrepancyDisposition(),
                    res.inputContributionDigest(), res.calculationEvidenceJson()), now);

            if (res.discrepancyBlocking()) {
                // OBS-93-05: Never expose stale effective aggregate when blocked/review-required
                repository.deleteEffectiveSemesterAggregatePointer(
                        collegeId, enrollmentId, curriculumId, semesterId, res.metricCode());
            } else {
                EffectiveAggregatePointerView ptr = repository.findEffectiveSemesterAggregatePointer(
                        collegeId, enrollmentId, curriculumId, semesterId, res.metricCode()).orElse(null);
                if (ptr == null) {
                    repository.insertEffectiveSemesterAggregate(
                            collegeId, enrollmentId, curriculumId, semesterId, res.metricCode(), revisionId, aggId, now);
                } else {
                    int updated = repository.updateEffectiveSemesterAggregate(
                            collegeId, ptr.id(), revisionId, aggId, ptr.version(), now);
                    if (updated == 0) {
                        throw new AppException("EFFECTIVE_SEMESTER_AGGREGATE_CONFLICT",
                                "Concurrent update on effective semester aggregate.", HttpStatus.CONFLICT);
                    }
                }
            }
        }
        return computed;
    }

    @Transactional
    public List<AggregateMetricResult> calculateAndPersistCumulativeAggregates(
            long enrollmentId,
            long curriculumId,
            long upToSemesterId,
            int upToSemesterNumber,
            long policyVersionId,
            long sourceRevisionId,
            Configuration policyConfig,
            PolicyProcessingRuleView processingRule,
            Map<MetricCode, BigDecimal> officialAggregateMetrics,
            CoverageCompleteness coverageCompleteness,
            Set<Long> compatiblePolicyVersionIds) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        List<EffectiveContributionDetailRow> rows = repository.listEffectiveContributionsUpToSemester(
                collegeId, enrollmentId, curriculumId, upToSemesterNumber);
        if (rows.isEmpty()) {
            throw failClosed("NO_EFFECTIVE_CONTRIBUTIONS_FOR_CUMULATIVE",
                    "No effective contributions exist up to semesterNumber=" + upToSemesterNumber);
        }

        List<AggregateMetricResult> computed = calculateAggregates(
                policyConfig, processingRule, rows, officialAggregateMetrics,
                coverageCompleteness, true, compatiblePolicyVersionIds);
        Instant now = clock.instant();
        long seq = repository.nextCumulativeSnapshotSeq(collegeId, enrollmentId, curriculumId, upToSemesterId);

        for (AggregateMetricResult res : computed) {
            long aggId = repository.insertCumulativeAggregate(collegeId, new CumulativeAggregateCommand(
                    enrollmentId, curriculumId, upToSemesterId, seq, policyVersionId, sourceRevisionId,
                    res.metricCode(), dt(res.officialValue()), dt(res.calculatedValue()), dt(res.effectiveValue()),
                    res.coverageCompleteness(), res.finalityState(), res.discrepancyDisposition(),
                    res.inputContributionDigest(), res.calculationEvidenceJson()), now);

            if (res.discrepancyBlocking()) {
                // OBS-93-05: Never expose stale effective aggregate when blocked/review-required
                repository.deleteEffectiveCumulativeAggregatePointer(
                        collegeId, enrollmentId, curriculumId, upToSemesterId, res.metricCode());
            } else {
                EffectiveAggregatePointerView ptr = repository.findEffectiveCumulativeAggregatePointer(
                        collegeId, enrollmentId, curriculumId, upToSemesterId, res.metricCode()).orElse(null);
                if (ptr == null) {
                    repository.insertEffectiveCumulativeAggregate(
                            collegeId, enrollmentId, curriculumId, upToSemesterId, res.metricCode(), aggId, now);
                } else {
                    int updated = repository.updateEffectiveCumulativeAggregate(
                            collegeId, ptr.id(), aggId, ptr.version(), now);
                    if (updated == 0) {
                        throw new AppException("EFFECTIVE_CUMULATIVE_AGGREGATE_CONFLICT",
                                "Concurrent update on effective cumulative aggregate.", HttpStatus.CONFLICT);
                    }
                }
            }
        }
        return computed;
    }

    private static void revalidateContributions(
            List<EffectiveContributionDetailRow> rows,
            boolean allowCrossPolicyInCumulative,
            Set<Long> compatiblePolicyVersionIds) {
        if (rows.isEmpty()) {
            throw failClosed("EMPTY_CONTRIBUTION_SCOPE", "Cannot calculate aggregate with zero contributions.");
        }
        Set<String> seenKeys = new HashSet<>();
        Long firstPolicyId = rows.getFirst().policyVersionId();

        for (EffectiveContributionDetailRow r : rows) {
            // DV-08-11: Canonical subject uniqueness within scope
            String canonicalKey = r.semesterId() + ":" + r.canonicalCurriculumSubjectId();
            if (!seenKeys.add(canonicalKey)) {
                throw new AppException("DUPLICATE_CANONICAL_CONTRIBUTION_IN_AGGREGATE",
                        "Duplicate canonical subject contribution detected: " + canonicalKey, HttpStatus.CONFLICT);
            }
            // DV-09-07: Live contribution eligibility revalidation
            if (r.finalityState() == FinalityState.CANCELLED || r.finalityState() == FinalityState.SUPERSEDED) {
                throw failClosed("STALE_OR_CANCELLED_CONTRIBUTION",
                        "Contribution revision " + r.activeRevisionId() + " has finality=" + r.finalityState());
            }
            if (r.revisionDiscrepancyState() == DiscrepancyState.BLOCKED
                    || r.revisionDiscrepancyState() == DiscrepancyState.REVIEW_REQUIRED
                    || "BLOCKING".equals(r.subjectDiscrepancyDisposition())
                    || "REVIEW_REQUIRED".equals(r.subjectDiscrepancyDisposition())) {
                throw failClosed("UNRESOLVED_DISCREPANCY_CONTRIBUTION",
                        "Contribution revision " + r.activeRevisionId() + " has unresolved discrepancy.");
            }
            if (r.effectiveOutcome() != null && Set.of("WITHHELD", "PENDING", "INCOMPLETE").contains(r.effectiveOutcome())) {
                throw failClosed("NON_FINAL_CONTRIBUTION_OUTCOME",
                        "Contribution outcome is " + r.effectiveOutcome() + "; cannot finalize aggregate.");
            }
            // DV-09-08: Historical policy compatibility check
            if (r.policyVersionId() != firstPolicyId) {
                if (!allowCrossPolicyInCumulative
                        || compatiblePolicyVersionIds == null
                        || !compatiblePolicyVersionIds.contains(r.policyVersionId())) {
                    throw failClosed("INCOMPATIBLE_HISTORICAL_POLICY_SCALES",
                            "Incompatible policyVersionId=" + r.policyVersionId() + " mixed with " + firstPolicyId);
                }
            } else if (allowCrossPolicyInCumulative
                    && compatiblePolicyVersionIds != null
                    && !compatiblePolicyVersionIds.isEmpty()
                    && !compatiblePolicyVersionIds.contains(r.policyVersionId())) {
                throw failClosed("INCOMPATIBLE_HISTORICAL_POLICY_SCALES",
                        "Incompatible historical policyVersionId=" + r.policyVersionId() + " outside compatible scope.");
            }
        }
    }

    private static BigDecimal tryEvaluateAggregateRule(
            CalculationRule rule,
            List<EffectiveContributionDetailRow> rows,
            Map<MetricCode, BigDecimal> unroundedDerived,
            Configuration cfg) {
        RuleParameters p = rule.parameters();
        return switch (rule.family()) {
            case WEIGHTED_GRADE_POINTS -> {
                BigDecimal num = BigDecimal.ZERO;
                BigDecimal den = BigDecimal.ZERO;
                for (EffectiveContributionDetailRow r : rows) {
                    if (r.requirementType() == RequirementType.NON_CREDIT) continue;
                    BigDecimal elig = r.effectiveEligibleCredits() == null ? BigDecimal.ZERO : r.effectiveEligibleCredits().value();
                    if (elig.compareTo(BigDecimal.ZERO) <= 0) continue;
                    if (r.effectiveGradePoints() == null) {
                        throw failClosed("MISSING_GRADE_POINTS_FOR_WEIGHTED_GPA",
                                "Missing effective grade points for subject " + r.canonicalCurriculumSubjectId());
                    }
                    num = num.add(r.effectiveGradePoints().value().multiply(elig));
                    den = den.add(elig);
                }
                if (den.compareTo(BigDecimal.ZERO) <= 0) {
                    throw failClosed("ZERO_OR_INVALID_AGGREGATE_DENOMINATOR",
                            "Eligible credits denominator must be positive for " + rule.output());
                }
                yield divideWithPolicyRounding(num, den, cfg.intermediateRounding(), cfg.outputRounding());
            }
            case WEIGHTED_MARKS -> {
                BigDecimal num = BigDecimal.ZERO;
                BigDecimal den = BigDecimal.ZERO;
                BigDecimal baseMax = null;
                for (EffectiveContributionDetailRow r : rows) {
                    if (r.requirementType() == RequirementType.NON_CREDIT) continue;
                    BigDecimal elig = r.effectiveEligibleCredits() == null ? BigDecimal.ZERO : r.effectiveEligibleCredits().value();
                    if (elig.compareTo(BigDecimal.ZERO) <= 0) continue;
                    if (r.effectiveMarks() == null) {
                        throw failClosed("MISSING_MARKS_FOR_WAM",
                                "Missing effective marks for subject " + r.canonicalCurriculumSubjectId());
                    }
                    if (r.maxMarks() != null) {
                        BigDecimal m = r.maxMarks().value();
                        if (baseMax == null) baseMax = m;
                        else if (baseMax.compareTo(m) != 0) {
                            throw failClosed("INCOMPATIBLE_SUBJECT_MAX_MARKS_FOR_WAM",
                                    "Cannot compute raw WAM across differing subject maximum marks (" + baseMax + " vs " + m + ").");
                        }
                    }
                    num = num.add(r.effectiveMarks().value().multiply(elig));
                    den = den.add(elig);
                }
                if (den.compareTo(BigDecimal.ZERO) <= 0) {
                    throw failClosed("ZERO_OR_INVALID_AGGREGATE_DENOMINATOR",
                            "Eligible credits denominator must be positive for WAM.");
                }
                yield divideWithPolicyRounding(num, den, cfg.intermediateRounding(), cfg.outputRounding());
            }
            case MARKS_PERCENTAGE -> {
                BigDecimal totalMarks = unroundedDerived.get(MetricCode.MARKS);
                BigDecimal denom = p.denominator() != null ? p.denominator().value() : unroundedDerived.get(MetricCode.MAX_MARKS);
                if (totalMarks == null || denom == null || denom.compareTo(BigDecimal.ZERO) <= 0) {
                    throw failClosed("ZERO_OR_INVALID_AGGREGATE_DENOMINATOR",
                            "Total marks and positive denominator required for aggregate PERCENTAGE.");
                }
                yield divideWithPolicyRounding(totalMarks.multiply(HUNDRED), denom, cfg.intermediateRounding(), cfg.outputRounding());
            }
            case LINEAR_OFFSET -> {
                BigDecimal inVal = unroundedDerived.get(p.input());
                if (inVal == null) yield null; // Wait for pass 2 if input is derived (e.g. CGPA -> PERCENTAGE)
                yield applyRounding(inVal.multiply(p.factor().value()).add(p.offset().value()), cfg.intermediateRounding());
            }
            case CONDITIONAL_RANGES -> {
                BigDecimal inVal = unroundedDerived.get(p.input());
                if (inVal == null) yield null;
                ConditionalBand matched = p.bands().stream()
                        .filter(b -> inBand(inVal, b.lower().value(), b.upper().value(), b.lowerInclusive(), b.upperInclusive()))
                        .findFirst()
                        .orElseThrow(() -> failClosed("CONDITIONAL_BAND_UNMATCHED", "No band matched " + inVal));
                yield applyRounding(matched.output().value(), cfg.intermediateRounding());
            }
            default -> throw failClosed("UNSUPPORTED_AGGREGATE_RULE_FAMILY",
                    "Rule family " + rule.family() + " is unsupported at aggregate level.");
        };
    }

    private static EffectiveAggregateResolution resolveAggregateEffective(
            Mode mode, PolicyProcessingRuleView rule, BigDecimal official, BigDecimal calculated) {
        if (mode == Mode.IMPORT_OFFICIAL) {
            return new EffectiveAggregateResolution(official, "NONE", false);
        }
        if (mode == Mode.CALCULATE_FROM_DATA) {
            return new EffectiveAggregateResolution(calculated, "NONE", false);
        }
        if (official == null && calculated == null) {
            return new EffectiveAggregateResolution(null, "NONE", false);
        }
        if (official != null && calculated != null && official.compareTo(calculated) == 0) {
            BigDecimal chosen = rule.preferredSource() == PreferredSource.OFFICIAL ? official : calculated;
            return new EffectiveAggregateResolution(chosen, "NONE", false);
        }
        boolean withinTol = rule.discrepancyDispositionRule() == DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE
                && official != null && calculated != null && rule.toleranceDecimal() != null
                && official.subtract(calculated).abs().compareTo(rule.toleranceDecimal().value()) <= 0;
        if (withinTol) {
            BigDecimal chosen = rule.preferredSource() == PreferredSource.OFFICIAL ? official : calculated;
            return new EffectiveAggregateResolution(chosen, "ACCEPTABLE", false);
        }
        String disp = rule.discrepancyDispositionRule() == DiscrepancyDispositionRule.BLOCKING ? "BLOCKING" : "REVIEW_REQUIRED";
        return new EffectiveAggregateResolution(null, disp, true);
    }

    private static BigDecimal divideWithPolicyRounding(
            BigDecimal numerator, BigDecimal denominator, Rounding intermediateRounding, Rounding outputRounding) {
        if (intermediateRounding != null) {
            return numerator.divide(denominator, intermediateRounding.scale(), intermediateRounding.mode());
        }
        try {
            return numerator.divide(denominator);
        } catch (ArithmeticException nonTerminating) {
            if (outputRounding == null) {
                throw failClosed("NON_TERMINATING_DIVISION_WITHOUT_ROUNDING_POLICY",
                        "Non-terminating aggregate division requires explicit policy rounding configuration.");
            }
            return numerator.divide(denominator, MathContext.DECIMAL128);
        }
    }

    private static BigDecimal applyOutputRounding(BigDecimal val, Rounding outputRounding) {
        return applyRounding(val, outputRounding);
    }

    private static BigDecimal applyRounding(BigDecimal val, Rounding rounding) {
        if (val == null || rounding == null) return val;
        return val.setScale(rounding.scale(), rounding.mode());
    }

    private static BigDecimal sum(
            List<EffectiveContributionDetailRow> rows,
            java.util.function.Function<EffectiveContributionDetailRow, DecimalText> extractor) {
        BigDecimal total = BigDecimal.ZERO;
        boolean any = false;
        for (EffectiveContributionDetailRow r : rows) {
            DecimalText dt = extractor.apply(r);
            if (dt != null) {
                total = total.add(dt.value());
                any = true;
            }
        }
        return any ? total : null;
    }

    private static boolean inBand(BigDecimal v, BigDecimal lo, BigDecimal hi, boolean loInc, boolean hiInc) {
        int cLo = v.compareTo(lo);
        int cHi = v.compareTo(hi);
        return (loInc ? cLo >= 0 : cLo > 0) && (hiInc ? cHi <= 0 : cHi < 0);
    }

    private static BigDecimal checkDecimalBounds(BigDecimal value) {
        if (value == null) return null;
        if (value.abs().compareTo(DECIMAL_24_10_MAX) > 0) {
            throw failClosed("DECIMAL_PRECISION_OVERFLOW", "Value exceeds DECIMAL(24,10) bounds.");
        }
        return value;
    }

    private static String computeContributionDigest(List<EffectiveContributionDetailRow> rows) {
        StringBuilder sb = new StringBuilder();
        for (EffectiveContributionDetailRow r : rows) {
            sb.append(r.semesterId()).append(':')
                    .append(r.canonicalCurriculumSubjectId()).append(':')
                    .append(r.activeAttemptId()).append(':')
                    .append(r.activeRevisionId()).append(':')
                    .append(r.activeSubjectOutcomeId()).append(';');
        }
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static DecimalText dt(BigDecimal v) {
        return DecimalText.fromSql(v);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize aggregate calculation evidence", e);
        }
    }

    private static AppException failClosed(String code, String message) {
        return new AppException(code, message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    private record EffectiveAggregateResolution(BigDecimal effectiveValue, String disposition, boolean blocking) {}
}
