package com.acadlytic.modules.results;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService;
import com.acadlytic.modules.results.service.ResultSubjectCalculationService.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResultSubjectCalculationUnitTest {

    private final ResultSubjectCalculationService service = new ResultSubjectCalculationService(new ObjectMapper());

    private static DecimalText dt(String s) {
        return new DecimalText(s);
    }

    private Configuration baseCalculateConfig(EvidenceStatus ruleEvidence, CreditRule creditRule) {
        return new Configuration(
                Mode.CALCULATE_FROM_DATA, 1L, 1L, "Ref",
                dt("0"), dt("10"), dt("100"), MetricCode.PERCENTAGE, true, dt("40"), creditRule,
                new Rounding(4, RoundingMode.HALF_UP), new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new Component("INT", "Internal", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("30"), dt("1"), dt("12"), true, true),
                        new Component("EXT", "External", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("70"), dt("1"), dt("28"), true, true)
                ),
                List.of(
                        new Grade("O", "Outstanding", dt("10"), dt("80"), dt("100"), true, true, Outcome.PASS),
                        new Grade("A", "Very Good", dt("9"), dt("60"), dt("80"), true, false, Outcome.PASS),
                        new Grade("B", "Good", dt("8"), dt("40"), dt("60"), true, false, Outcome.PASS),
                        new Grade("F", "Fail", dt("0"), dt("0"), dt("40"), true, false, Outcome.FAIL)
                ),
                List.of(new GradeAlias("A+", "A")),
                List.of(
                        new Metric(MetricCode.MARKS, true, true),
                        new Metric(MetricCode.PERCENTAGE, false, true),
                        new Metric(MetricCode.GRADE, true, true),
                        new Metric(MetricCode.GRADE_POINTS, true, true)
                ),
                List.of(
                        new CalculationRule(MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, ruleEvidence, "Additive",
                                new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of())),
                        new CalculationRule(MetricCode.PERCENTAGE, Family.MARKS_PERCENTAGE, ruleEvidence, "Percent",
                                new RuleParameters(null, dt("100"), null, null, null, null, List.of(), List.of()))
                ),
                List.of(
                        new ExceptionalStatus("AB", "Absent", StatusCategory.ABSENT),
                        new ExceptionalStatus("WH", "Withheld", StatusCategory.WITHHELD)
                ));
    }

    private SubjectAllocationContext coreAlloc(RequirementType reqType, String credits) {
        return new SubjectAllocationContext(101L, 101L, null, "CS101", UnitType.THEORY, reqType,
                new BigDecimal(credits), new BigDecimal("100"), new BigDecimal("40"));
    }

    private EffectiveObservationView compObs(String comp, String marks, String exStatus) {
        return new EffectiveObservationView(
                "obs-" + comp, 1L, null, 0, null, false, ObservationScope.COMPONENT,
                101L, "CS101", comp, MetricCode.MARKS, marks == null ? exStatus : marks,
                marks == null ? null : dt(marks), dt("100"), null, exStatus, null, null, null);
    }

    @Test
    void additiveComponents_fractionalPrecision_andBoundaryGrade() {
        // Independent truth: INT=24.3350, EXT=55.6650 -> Total=80.0000 -> 80.00% -> Grade O (inclusive lower=80), GP=10.00
        SubjectCalculationResult res = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "24.335", null), compObs("EXT", "55.665", null))));

        assertThat(res.covered()).isTrue();
        assertThat(res.subjectOutcome().calculatedMarks().value()).isEqualByComparingTo("80.00");
        assertThat(res.subjectOutcome().calculatedGrade()).isEqualTo("O");
        assertThat(res.subjectOutcome().calculatedGradePoints().value()).isEqualByComparingTo("10.00");
        assertThat(res.subjectOutcome().calculatedOutcome()).isEqualTo("PASS");
        assertThat(res.subjectOutcome().calculatedAssignedCredits().value()).isEqualByComparingTo("4");
        assertThat(res.subjectOutcome().calculatedEarnedCredits().value()).isEqualByComparingTo("4");
        assertThat(res.subjectOutcome().calculatedEligibleCredits().value()).isEqualByComparingTo("4");
    }

    @Test
    void weightedComponents_fractionalPrecision_andIntermediateRounding() {
        // Independent truth: INT=25/30 (w=0.40 -> 10.00), EXT=55.555/70 (w=0.60 -> 33.3330) -> Total=43.3330 -> output=43.33
        Configuration cfg = new Configuration(
                Mode.CALCULATE_FROM_DATA, 1L, 1L, "Weighted",
                dt("0"), dt("10"), dt("60"), MetricCode.MARKS, true, dt("24"), CreditRule.BOTH,
                new Rounding(4, RoundingMode.HALF_UP), new Rounding(2, RoundingMode.HALF_UP),
                List.of(
                        new Component("INT", "Internal", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("30"), dt("0.4"), dt("10"), true, true),
                        new Component("EXT", "External", "ASSESSMENT", null, RequirementType.CORE, dt("0"), dt("70"), dt("0.6"), dt("20"), true, true)
                ),
                List.of(
                        new Grade("P", "Pass", dt("7"), dt("24"), dt("60"), true, true, Outcome.PASS),
                        new Grade("F", "Fail", dt("0"), dt("0"), dt("24"), true, false, Outcome.FAIL)
                ),
                List.of(),
                List.of(new Metric(MetricCode.MARKS, true, true), new Metric(MetricCode.GRADE, true, true)),
                List.of(new CalculationRule(MetricCode.MARKS, Family.WEIGHTED_COMPONENTS, EvidenceStatus.VERIFIED, "Weighted",
                        new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of()))),
                List.of());

        SubjectCalculationResult res = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, cfg, null, CoverageKind.FULL, true,
                new SubjectAllocationContext(101L, 101L, null, "CS101", UnitType.THEORY, RequirementType.CORE,
                        new BigDecimal("4"), new BigDecimal("60"), new BigDecimal("24")),
                List.of(compObs("INT", "25", null), compObs("EXT", "55.555", null))));

        assertThat(res.subjectOutcome().calculatedMarks().value()).isEqualByComparingTo("43.33");
        assertThat(res.subjectOutcome().calculatedOutcome()).isEqualTo("PASS");
        assertThat(res.subjectOutcome().calculatedGradePoints().value()).isEqualByComparingTo("7.00");
    }

    @Test
    void mandatoryComponentFailure_overridesTotalAboveAggregatePass() {
        // INT=30 (>=12 PASS), EXT=27 (<28 FAIL) -> Total=57 (>=40) -> Must be FAIL & 0 earned credits!
        SubjectCalculationResult res = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "30", null), compObs("EXT", "27", null))));

        assertThat(res.subjectOutcome().calculatedMarks().value()).isEqualByComparingTo("57.00");
        assertThat(res.subjectOutcome().calculatedOutcome()).isEqualTo("FAIL");
        assertThat(res.subjectOutcome().calculatedAssignedCredits().value()).isEqualByComparingTo("4");
        assertThat(res.subjectOutcome().calculatedEarnedCredits().value()).isEqualByComparingTo("0");
        assertThat(res.subjectOutcome().calculatedEligibleCredits().value()).isEqualByComparingTo("4");
    }

    @Test
    void nonCreditSubject_andExceptionalStatuses_andZeroMarksDistinction() {
        // Non-credit subject passes -> assigned=0, earned=0, eligible=0
        SubjectCalculationResult nonCred = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.NON_CREDIT, "0"),
                List.of(compObs("INT", "20", null), compObs("EXT", "40", null))));
        assertThat(nonCred.subjectOutcome().calculatedOutcome()).isEqualTo("PASS");
        assertThat(nonCred.subjectOutcome().calculatedEarnedCredits().value()).isEqualByComparingTo("0");
        assertThat(nonCred.subjectOutcome().calculatedEligibleCredits().value()).isEqualByComparingTo("0");

        // Explicit numeric ZERO (0 + 0 = 0 -> FAIL, not ABSENT)
        SubjectCalculationResult zeroRes = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "0", null), compObs("EXT", "0", null))));
        assertThat(zeroRes.subjectOutcome().calculatedMarks().value()).isEqualByComparingTo("0.00");
        assertThat(zeroRes.subjectOutcome().calculatedOutcome()).isEqualTo("FAIL");
        assertThat(zeroRes.subjectOutcome().exceptionalStatusCode()).isNull();

        // ABSENT preserved without coercing to 0 marks
        SubjectCalculationResult absentRes = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "20", null), compObs("EXT", null, "AB"))));
        assertThat(absentRes.subjectOutcome().calculatedMarks()).isNull();
        assertThat(absentRes.subjectOutcome().calculatedOutcome()).isEqualTo("AB");
        assertThat(absentRes.subjectOutcome().exceptionalStatusCode()).isEqualTo("AB");
    }

    @Test
    void partialPublication_unpublishedSubjectSkipped_andContradictoryRuleFailsClosed() {
        SubjectCalculationResult skipped = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH), null,
                CoverageKind.PARTIAL, false, coreAlloc(RequirementType.CORE, "4"), List.of()));
        assertThat(skipped.covered()).isFalse();
        assertThat(skipped.discrepancyDisposition()).isEqualTo("UNPUBLISHED_SKIPPED");

        // EXT-07-02: CONTRADICTORY rule fails closed
        assertThatThrownBy(() -> service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, baseCalculateConfig(EvidenceStatus.CONTRADICTORY, CreditRule.BOTH), null,
                CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "20", null), compObs("EXT", "40", null)))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("CONTRADICTORY");
    }

    @Test
    void importOfficial_andImportAndVerifyDiscrepancyDispositions() {
        Configuration base = baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.BOTH);
        Configuration verifyCfg = new Configuration(
                Mode.IMPORT_AND_VERIFY, base.authorityId(), base.regulationId(), base.sourceEvidence(),
                base.pointMin(), base.pointMax(), base.gradeRangeMax(), base.gradeBasis(),
                base.requireGradeCoverage(), base.aggregatePass(), base.creditRule(),
                base.intermediateRounding(), base.outputRounding(), base.components(), base.gradeBands(),
                base.gradeAliases(), base.metrics(), base.rules(), base.exceptionalStatuses());

        // Official marks=70.04 (within 0.05 tolerance of calculated 70.00), Grade alias A+ -> A
        List<EffectiveObservationView> obs = List.of(
                compObs("INT", "20", null),
                compObs("EXT", "50", null),
                new EffectiveObservationView("s-m", 2L, null, 0, null, false, ObservationScope.SUBJECT,
                        101L, "CS101", null, MetricCode.MARKS, "70.04", dt("70.04"), dt("100"), null, null, null, null, null),
                new EffectiveObservationView("s-g", 3L, null, 0, null, false, ObservationScope.SUBJECT,
                        101L, "CS101", null, MetricCode.GRADE, "A+", null, null, "A+", null, null, null, null),
                new EffectiveObservationView("s-o", 4L, null, 0, null, false, ObservationScope.SUBJECT,
                        101L, "CS101", null, MetricCode.ACADEMIC_OUTCOME, "PASS", null, null, null, null, null, null, null),
                new EffectiveObservationView("s-ec", 5L, null, 0, null, false, ObservationScope.SUBJECT,
                        101L, "CS101", null, MetricCode.EARNED_CREDITS, "4", null, null, null, null, dt("4"), dt("4"), dt("4"))
        );

        PolicyProcessingRuleView tolRule = new PolicyProcessingRuleView(
                1L, 1L, 1L, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, dt("0.05"), PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "Tol 0.05", 1L, Instant.now(), Instant.now(), 0L);

        SubjectCalculationResult tolRes = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, verifyCfg, tolRule, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"), obs));

        assertThat(tolRes.discrepancyDisposition()).isEqualTo("ACCEPTABLE");
        assertThat(tolRes.discrepancyBlocking()).isFalse();
        assertThat(tolRes.subjectOutcome().officialMarks().value()).isEqualByComparingTo("70.04");
        assertThat(tolRes.subjectOutcome().calculatedMarks().value()).isEqualByComparingTo("70.00");
        assertThat(tolRes.subjectOutcome().effectiveMarks().value()).isEqualByComparingTo("70.04");
        assertThat(tolRes.subjectOutcome().officialGrade()).isEqualTo("A"); // alias A+ -> A

        // Exceeding tolerance (0.01) -> REVIEW_REQUIRED, blocking=true, effectiveMarks=null
        PolicyProcessingRuleView strictRule = new PolicyProcessingRuleView(
                1L, 1L, 1L, ProcessingRuleState.SEALED, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, dt("0.01"), PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "Tol 0.01", 1L, Instant.now(), Instant.now(), 0L);

        SubjectCalculationResult revRes = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, verifyCfg, strictRule, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"), obs));
        assertThat(revRes.discrepancyDisposition()).isEqualTo("REVIEW_REQUIRED");
        assertThat(revRes.discrepancyBlocking()).isTrue();
        assertThat(revRes.subjectOutcome().effectiveMarks()).isNull();
        assertThat(revRes.componentOutcomes()).allSatisfy(c -> {
            assertThat(c.effectiveMarks()).isNull();
            assertThat(c.effectiveOutcome()).isNull();
        });

        // OBS-92-05: DRAFT processingRule must fail closed
        PolicyProcessingRuleView draftRule = new PolicyProcessingRuleView(
                1L, 1L, 1L, ProcessingRuleState.DRAFT, AttemptSelectionRule.LATEST_ELIGIBLE,
                DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE, dt("0.05"), PreferredSource.OFFICIAL,
                EvidenceStatus.VERIFIED, "Draft", 1L, Instant.now(), null, 0L);
        assertThatThrownBy(() -> service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, verifyCfg, draftRule, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"), obs)))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("SEALED");
    }

    @Test
    void obs92_01_02_03_nonTerminatingDivision_creditRules_invalidInput_andAmbiguousGradeBand() {
        // OBS-92-01: 20/30 -> 66.6666...% with FLOOR scale=2 (not hardcoded HALF_UP) -> 66.66% -> Grade A
        Configuration base = baseCalculateConfig(EvidenceStatus.VERIFIED, CreditRule.OVERALL_PASS);
        Configuration floorPctCfg = new Configuration(
                base.mode(), base.authorityId(), base.regulationId(), base.sourceEvidence(),
                base.pointMin(), base.pointMax(), base.gradeRangeMax(), MetricCode.PERCENTAGE,
                true, dt("40"), CreditRule.OVERALL_PASS,
                new Rounding(2, RoundingMode.FLOOR), new Rounding(2, RoundingMode.FLOOR),
                base.components(), base.gradeBands(), base.gradeAliases(), base.metrics(),
                List.of(
                        new CalculationRule(MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, EvidenceStatus.VERIFIED, "Add",
                                new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of())),
                        new CalculationRule(MetricCode.PERCENTAGE, Family.MARKS_PERCENTAGE, EvidenceStatus.VERIFIED, "Pct",
                                new RuleParameters(null, dt("30"), null, null, null, null, List.of(), List.of()))
                ),
                base.exceptionalStatuses());

        // INT=10, EXT=10 (total=20, denominator=30 -> 66.666... -> FLOOR(2)=66.66% -> Grade A).
        // Under OVERALL_PASS, EXT=10 (<28) does NOT fail the subject because total=20? Wait: aggregatePass=40 -> use aggregatePass=20:
        Configuration floorPass20 = new Configuration(
                floorPctCfg.mode(), floorPctCfg.authorityId(), floorPctCfg.regulationId(), floorPctCfg.sourceEvidence(),
                floorPctCfg.pointMin(), floorPctCfg.pointMax(), floorPctCfg.gradeRangeMax(), floorPctCfg.gradeBasis(),
                true, dt("20"), CreditRule.OVERALL_PASS,
                floorPctCfg.intermediateRounding(), floorPctCfg.outputRounding(),
                floorPctCfg.components(), floorPctCfg.gradeBands(), floorPctCfg.gradeAliases(),
                floorPctCfg.metrics(), floorPctCfg.rules(), floorPctCfg.exceptionalStatuses());
        SubjectCalculationResult overallPassRes = service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, floorPass20, null, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "10", null), compObs("EXT", "10", null))));
        assertThat(overallPassRes.subjectOutcome().calculatedGrade()).isEqualTo("A");
        assertThat(overallPassRes.subjectOutcome().calculatedOutcome()).isEqualTo("PASS");

        // OBS-92-01: Non-terminating division without any rounding policy fails closed
        Configuration noRoundCfg = new Configuration(
                floorPass20.mode(), floorPass20.authorityId(), floorPass20.regulationId(), floorPass20.sourceEvidence(),
                floorPass20.pointMin(), floorPass20.pointMax(), floorPass20.gradeRangeMax(), floorPass20.gradeBasis(),
                true, dt("20"), CreditRule.OVERALL_PASS,
                null, null,
                floorPass20.components(), floorPass20.gradeBands(), floorPass20.gradeAliases(),
                floorPass20.metrics(), floorPass20.rules(), floorPass20.exceptionalStatuses());
        assertThatThrownBy(() -> service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, noRoundCfg, null, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "10", null), compObs("EXT", "10", null)))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Non-terminating");

        // OBS-92-02: Invalid negative input (< min=0) rejected vs valid academic failure (10 < pass=12)
        assertThatThrownBy(() -> service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, base, null, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "-1", null), compObs("EXT", "40", null)))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("minimum");

        // OBS-92-03: Ambiguous overlapping grade bands fail closed
        Configuration ambigCfg = new Configuration(
                base.mode(), base.authorityId(), base.regulationId(), base.sourceEvidence(),
                base.pointMin(), base.pointMax(), base.gradeRangeMax(), MetricCode.MARKS,
                true, dt("40"), CreditRule.BOTH,
                new Rounding(2, RoundingMode.HALF_UP), new Rounding(2, RoundingMode.HALF_UP),
                base.components(),
                List.of(
                        new Grade("A", "A", dt("9"), dt("50"), dt("80"), true, true, Outcome.PASS),
                        new Grade("B", "B", dt("8"), dt("40"), dt("60"), true, true, Outcome.PASS)
                ),
                List.of(), base.metrics(),
                List.of(new CalculationRule(MetricCode.MARKS, Family.ADDITIVE_COMPONENTS, EvidenceStatus.VERIFIED, "Add",
                        new RuleParameters(null, null, null, null, null, null, List.of("INT", "EXT"), List.of()))),
                List.of());
        assertThatThrownBy(() -> service.calculateSubject(new SubjectCalculationInput(
                1L, 1L, ambigCfg, null, CoverageKind.FULL, true, coreAlloc(RequirementType.CORE, "4"),
                List.of(compObs("INT", "20", null), compObs("EXT", "35", null)))))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Multiple grade bands");
    }
}
