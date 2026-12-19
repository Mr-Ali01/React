package com.acadlytic.modules.results;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.EffectiveContributionDetailRow;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService;
import com.acadlytic.modules.results.service.ResultAggregateCalculationService.AggregateMetricResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResultAggregateCalculationUnitTest {

    private final ResultAggregateCalculationService service =
            new ResultAggregateCalculationService(null, null, new ObjectMapper());

    private static DecimalText dt(String s) {
        return new DecimalText(s);
    }

    private static EffectiveContributionDetailRow contrib(
            long semId, int semNum, long subjId, long policyId,
            RequirementType req, String marks, String maxMarks, String gp,
            String assCr, String earnCr, String eligCr, String outcome,
            FinalityState finality, DiscrepancyState revDisc, String subjDisc) {
        return new EffectiveContributionDetailRow(
                subjId, semId, semNum, subjId, subjId * 10, subjId * 100, subjId * 1000, policyId,
                finality, revDisc, req,
                marks == null ? null : dt(marks), maxMarks == null ? null : dt(maxMarks),
                gp == null ? null : dt(gp),
                assCr == null ? null : dt(assCr), earnCr == null ? null : dt(earnCr), eligCr == null ? null : dt(eligCr),
                outcome, subjDisc);
    }

    private static Configuration aggConfig(
            Mode mode, EvidenceStatus ev, Rounding inter, Rounding out, List<CalculationRule> rules) {
        return new Configuration(
                mode, 1L, 1L, "Ref", dt("0"), dt("10"), dt("100"), MetricCode.PERCENTAGE, true, dt("40"), CreditRule.BOTH,
                inter, out, List.of(), List.of(), List.of(),
                List.of(
                        new Metric(MetricCode.ASSIGNED_CREDITS, true, true),
                        new Metric(MetricCode.EARNED_CREDITS, true, true),
                        new Metric(MetricCode.ELIGIBLE_CREDITS, true, true),
                        new Metric(MetricCode.SGPA, true, true),
                        new Metric(MetricCode.CGPA, true, true),
                        new Metric(MetricCode.WAM, true, true),
                        new Metric(MetricCode.PERCENTAGE, true, true)
                ),
                rules, List.of());
    }

    @Test
    void creditWeightedSgpa_unequalSemesterCgpa_wam_percentage_andNonCreditExclusion() {
        // Sem 1: CS101 (4 cr, GP=9, 82/100), CS102 (3 cr, GP=8, 72/100), NC101 (NON_CREDIT, 0 cr, GP=10, 90/100)
        // Independent SGPA(Sem1) = (4*9 + 3*8) / (4 + 3) = 60 / 7 = 8.57142857... -> output(2, HALF_UP) = 8.57
        // Sem 2: CS201 (6 cr, GP=7, 65/100), CS202 (2 cr, FAIL, GP=0, 25/100 -> earned=0, eligible=2)
        // Independent SGPA(Sem2) = (6*7 + 2*0) / (6 + 2) = 42 / 8 = 5.25
        // Independent Cumulative CGPA (NOT simple avg (8.57+5.25)/2 = 6.91!) = (60 + 42) / (7 + 8) = 102 / 15 = 6.80
        // Independent WAM = (4*82 + 3*72 + 6*65 + 2*25) / 15 = (328 + 216 + 390 + 50) / 15 = 984 / 15 = 65.60
        List<EffectiveContributionDetailRow> sem1 = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "82", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(1L, 1, 102L, 1L, RequirementType.CORE, "72", "100", "8", "3", "3", "3", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(1L, 1, 103L, 1L, RequirementType.NON_CREDIT, "90", "100", "10", "0", "0", "0", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        List<EffectiveContributionDetailRow> sem2 = List.of(
                contrib(2L, 2, 201L, 1L, RequirementType.CORE, "65", "100", "7", "6", "6", "6", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(2L, 2, 202L, 1L, RequirementType.CORE, "25", "100", "0", "2", "0", "2", "FAIL", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );

        Configuration cfg = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED,
                null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new CalculationRule(MetricCode.SGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "SGPA", new RuleParameters(null, null, null, null, null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.CGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "CGPA", new RuleParameters(null, null, null, null, null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.WAM, Family.WEIGHTED_MARKS, EvidenceStatus.VERIFIED, "WAM", new RuleParameters(null, null, null, null, null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.PERCENTAGE, Family.MARKS_PERCENTAGE, EvidenceStatus.VERIFIED, "Pct", new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))
                ));

        List<AggregateMetricResult> sem1Res = service.calculateAggregates(cfg, null, sem1, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of());
        assertThat(find(sem1Res, MetricCode.SGPA).calculatedValue()).isEqualByComparingTo("8.57");
        assertThat(find(sem1Res, MetricCode.ELIGIBLE_CREDITS).calculatedValue()).isEqualByComparingTo("7.00");

        List<EffectiveContributionDetailRow> cumRows = List.of(sem1.get(0), sem1.get(1), sem1.get(2), sem2.get(0), sem2.get(1));
        List<AggregateMetricResult> cumRes = service.calculateAggregates(cfg, null, cumRows, Map.of(), CoverageCompleteness.COMPLETE, true, Set.of(1L));
        assertThat(find(cumRes, MetricCode.CGPA).calculatedValue()).isEqualByComparingTo("6.80");
        assertThat(find(cumRes, MetricCode.WAM).calculatedValue()).isEqualByComparingTo("65.60");
        assertThat(find(cumRes, MetricCode.EARNED_CREDITS).calculatedValue()).isEqualByComparingTo("13.00"); // 4+3+0+6+0
        assertThat(find(cumRes, MetricCode.ELIGIBLE_CREDITS).calculatedValue()).isEqualByComparingTo("15.00"); // 4+3+0+6+2
        assertThat(find(cumRes, MetricCode.CGPA).finalityState()).isEqualTo(FinalityState.FINAL);
    }

    @Test
    void dv0904_nonTerminatingWithoutRoundingFailsClosed_andZeroDenominatorFailsClosed() {
        List<EffectiveContributionDetailRow> sem1 = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "82", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(1L, 1, 102L, 1L, RequirementType.CORE, "72", "100", "8", "3", "3", "3", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        // 60/7 is non-terminating -> null intermediate & null output rounding must fail closed!
        Configuration noRound = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, null,
                List.of(new CalculationRule(MetricCode.SGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "SGPA",
                        new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))));
        assertThatThrownBy(() -> service.calculateAggregates(noRound, null, sem1, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("Non-terminating");

        // Zero eligible credits denominator (only NON_CREDIT subject) -> fail closed!
        List<EffectiveContributionDetailRow> onlyNonCred = List.of(
                contrib(1L, 1, 103L, 1L, RequirementType.NON_CREDIT, "90", "100", "10", "0", "0", "0", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        Configuration withRound = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(new CalculationRule(MetricCode.SGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "SGPA",
                        new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))));
        assertThatThrownBy(() -> service.calculateAggregates(withRound, null, onlyNonCred, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("denominator");
    }

    @Test
    void dv0907_dv0908_dv0811_staleCancelledIncompatibleAndDuplicateContributionsFailClosed() {
        Configuration cfg = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(new CalculationRule(MetricCode.CGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "CGPA",
                        new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))));

        // DV-09-07: Cancelled contribution rejected
        List<EffectiveContributionDetailRow> cancelled = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "80", "100", "9", "4", "4", "4", "PASS", FinalityState.CANCELLED, DiscrepancyState.NONE, "NONE")
        );
        assertThatThrownBy(() -> service.calculateAggregates(cfg, null, cancelled, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("finality");

        // DV-08-11: Duplicate canonical subject in same semester rejected
        List<EffectiveContributionDetailRow> dup = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "80", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "85", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        assertThatThrownBy(() -> service.calculateAggregates(cfg, null, dup, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("Duplicate");

        // DV-09-08: Incompatible historical policy version rejected
        List<EffectiveContributionDetailRow> mixedPolicy = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "80", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(2L, 2, 201L, 99L, RequirementType.CORE, "80", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        assertThatThrownBy(() -> service.calculateAggregates(cfg, null, mixedPolicy, Map.of(), CoverageCompleteness.COMPLETE, true, Set.of(1L)))
                .isInstanceOf(AppException.class).hasMessageContaining("Incompatible");
    }

    @Test
    void dv0906_partialCoverage_andImportAndVerifyDiscrepancyBlocking_andContradictoryRule() {
        List<EffectiveContributionDetailRow> sem1 = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "80", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        Configuration verifyCfg = aggConfig(Mode.IMPORT_AND_VERIFY, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(new CalculationRule(MetricCode.SGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "SGPA",
                        new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))));
        PolicyProcessingRuleView strictRule = new PolicyProcessingRuleView(
                1L, 1L, 1L, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, dt("0.02"), PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "Tol 0.02", 1L, Instant.now(), Instant.now(), 0L);

        // Official SGPA=8.50 vs Calculated=9.00 -> exceeds 0.02 -> REVIEW_REQUIRED, effective=null, finality=PROVISIONAL
        List<AggregateMetricResult> res = service.calculateAggregates(
                verifyCfg, strictRule, sem1, Map.of(MetricCode.SGPA, new BigDecimal("8.50")),
                CoverageCompleteness.PARTIAL, false, Set.of());
        AggregateMetricResult sgpa = find(res, MetricCode.SGPA);
        assertThat(sgpa.officialValue()).isEqualByComparingTo("8.50");
        assertThat(sgpa.calculatedValue()).isEqualByComparingTo("9.00");
        assertThat(sgpa.effectiveValue()).isNull();
        assertThat(sgpa.discrepancyBlocking()).isTrue();
        assertThat(sgpa.finalityState()).isEqualTo(FinalityState.PROVISIONAL);

        // EXT-07-02: CONTRADICTORY linear conversion rule fails closed
        Configuration sppuBlocked = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.CONTRADICTORY, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(new CalculationRule(MetricCode.PERCENTAGE, Family.LINEAR_OFFSET, EvidenceStatus.CONTRADICTORY, "SPPU",
                        new RuleParameters(MetricCode.CGPA, null, dt("8.9"), dt("0"), null, null, List.of(), List.of()))));
        assertThatThrownBy(() -> service.calculateAggregates(sppuBlocked, null, sem1, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("CONTRADICTORY");
    }

    @Test
    void obs93_01_02_06_wamIncompatibleMaxMarks_chainedMetric_andCyclicDependencyFailClosed() {
        List<EffectiveContributionDetailRow> mixedMax = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "80", "100", "8", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE"),
                contrib(1L, 1, 102L, 1L, RequirementType.CORE, "40", "50", "8", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        Configuration wamCfg = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(new CalculationRule(MetricCode.WAM, Family.WEIGHTED_MARKS, EvidenceStatus.VERIFIED, "WAM",
                        new RuleParameters(null, null, null, null, null, null, List.of(), List.of()))));
        assertThatThrownBy(() -> service.calculateAggregates(wamCfg, null, mixedMax, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("differing subject maximum marks");

        // Chained CGPA -> PERCENTAGE (VERIFIED): 9.00 * 10 + 0 = 90.00
        List<EffectiveContributionDetailRow> sem1 = List.of(
                contrib(1L, 1, 101L, 1L, RequirementType.CORE, "85", "100", "9", "4", "4", "4", "PASS", FinalityState.FINAL, DiscrepancyState.NONE, "NONE")
        );
        Configuration chainedCfg = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new CalculationRule(MetricCode.CGPA, Family.WEIGHTED_GRADE_POINTS, EvidenceStatus.VERIFIED, "CGPA",
                                new RuleParameters(null, null, null, null, null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.PERCENTAGE, Family.LINEAR_OFFSET, EvidenceStatus.VERIFIED, "Verified 10x",
                                new RuleParameters(MetricCode.CGPA, null, dt("10"), dt("0"), null, null, List.of(), List.of()))
                ));
        List<AggregateMetricResult> chained = service.calculateAggregates(chainedCfg, null, sem1, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of());
        assertThat(find(chained, MetricCode.PERCENTAGE).calculatedValue()).isEqualByComparingTo("90.00");

        // Cyclic dependency: SGPA -> CGPA, CGPA -> SGPA fails closed
        Configuration cyclicCfg = aggConfig(Mode.CALCULATE_FROM_DATA, EvidenceStatus.VERIFIED, null, new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new CalculationRule(MetricCode.SGPA, Family.LINEAR_OFFSET, EvidenceStatus.VERIFIED, "C1",
                                new RuleParameters(MetricCode.CGPA, null, dt("1"), dt("0"), null, null, List.of(), List.of())),
                        new CalculationRule(MetricCode.CGPA, Family.LINEAR_OFFSET, EvidenceStatus.VERIFIED, "C2",
                                new RuleParameters(MetricCode.SGPA, null, dt("1"), dt("0"), null, null, List.of(), List.of()))
                ));
        assertThatThrownBy(() -> service.calculateAggregates(cyclicCfg, null, sem1, Map.of(), CoverageCompleteness.COMPLETE, false, Set.of()))
                .isInstanceOf(AppException.class).hasMessageContaining("cyclic");
    }

    private static AggregateMetricResult find(List<AggregateMetricResult> list, MetricCode code) {
        return list.stream().filter(r -> r.metricCode() == code).findFirst().orElseThrow();
    }
}
