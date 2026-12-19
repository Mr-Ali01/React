package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.*;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import com.acadlytic.modules.results.dto.ResultValidationDtos.EffectiveObservationView;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.*;

/**
 * Module 9.2 — Deterministic, University-Independent Subject & Assessment Component Calculation Engine.
 * Supports IMPORT_OFFICIAL, CALCULATE_FROM_DATA, and IMPORT_AND_VERIFY without hardcoded university formulas.
 * Fails closed on unverified, contradictory, incomplete, or unsupported rules (IG-09-08, IG-09-09, IG-09-10).
 */
@Service
public class ResultSubjectCalculationService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal DECIMAL_24_10_MAX = new BigDecimal("99999999999999.9999999999");
    private final ObjectMapper objectMapper;

    public ResultSubjectCalculationService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public record SubjectAllocationContext(
            long canonicalCurriculumSubjectId,
            long deliveredCurriculumSubjectId,
            Long equivalenceId,
            String subjectCode,
            UnitType unitType,
            RequirementType requirementType,
            BigDecimal assignedCredits,
            BigDecimal authoritativeMaxMarks,
            BigDecimal authoritativePassMarks) {}

    public record SubjectCalculationInput(
            long revisionId,
            long sourcePartitionId,
            Configuration policyConfig,
            PolicyProcessingRuleView processingRule,
            CoverageKind publicationCoverage,
            boolean subjectCoveredInRelease,
            SubjectAllocationContext allocation,
            List<EffectiveObservationView> observations) {}

    public record SubjectCalculationResult(
            boolean covered,
            SubjectOutcomeCommand subjectOutcome,
            List<ComponentOutcomeCommand> componentOutcomes,
            String discrepancyDisposition,
            boolean discrepancyBlocking) {}

    public SubjectCalculationResult calculateSubject(SubjectCalculationInput input) {
        Objects.requireNonNull(input, "SubjectCalculationInput is required");
        Configuration cfg = Objects.requireNonNull(input.policyConfig(), "Policy configuration is required");
        SubjectAllocationContext alloc = Objects.requireNonNull(input.allocation(), "Subject allocation is required");
        Mode mode = cfg.mode();
        if (mode == null) {
            throw failClosed("POLICY_MODE_MISSING", "Sealed policy has no processing mode configured.");
        }

        // Partial publication coverage check: unpublished subjects are not evaluated as FAIL/missing.
        if (input.publicationCoverage() == CoverageKind.PARTIAL && !input.subjectCoveredInRelease()) {
            return new SubjectCalculationResult(false, null, List.of(), "UNPUBLISHED_SKIPPED", false);
        }

        // Fail closed on unverified or contradictory calculation rules (e.g., EXT-07-02 SPPU blocker)
        if (mode != Mode.IMPORT_OFFICIAL) {
            for (CalculationRule rule : cfg.rules()) {
                if (rule.evidenceStatus() != EvidenceStatus.VERIFIED) {
                    throw failClosed("POLICY_RULE_UNVERIFIED_OR_CONTRADICTORY",
                            "Calculation rule for " + rule.output() + " has evidenceStatus=" + rule.evidenceStatus());
                }
            }
        }

        if (mode == Mode.IMPORT_AND_VERIFY) {
            if (input.processingRule() == null
                    || input.processingRule().state() != ProcessingRuleState.SEALED
                    || input.processingRule().evidenceStatus() != EvidenceStatus.VERIFIED) {
                throw failClosed("POLICY_PROCESSING_RULE_UNVERIFIED_OR_UNSEALED",
                        "IMPORT_AND_VERIFY requires a SEALED and VERIFIED result_policy_processing_rule.");
            }
        }

        Map<String, Component> policyComponents = indexComponents(cfg.components());
        Map<String, ExceptionalStatus> exceptionalMap = indexExceptionalStatuses(cfg.exceptionalStatuses());
        Map<String, String> aliasToGrade = indexGradeAliases(cfg.gradeAliases());
        Map<String, Grade> gradeByCode = indexGrades(cfg.gradeBands());

        List<EffectiveObservationView> activeObs = input.observations() == null ? List.of()
                : input.observations().stream().filter(o -> !o.excluded()).toList();

        // Group observations by component and subject scope
        Map<String, List<EffectiveObservationView>> byComponent = new LinkedHashMap<>();
        List<EffectiveObservationView> subjectScopeObs = new ArrayList<>();
        for (EffectiveObservationView obs : activeObs) {
            if (obs.scope() == ObservationScope.COMPONENT && obs.componentCode() != null) {
                byComponent.computeIfAbsent(norm(obs.componentCode()), k -> new ArrayList<>()).add(obs);
            } else if (obs.scope() == ObservationScope.SUBJECT) {
                subjectScopeObs.add(obs);
            }
        }

        // 1. Evaluate components
        List<ComponentEval> compEvals = evaluateComponents(
                mode, cfg, policyComponents, exceptionalMap, byComponent);

        // 2. Official Subject values (for IMPORT_OFFICIAL & IMPORT_AND_VERIFY)
        SubjectValues official = (mode == Mode.IMPORT_OFFICIAL || mode == Mode.IMPORT_AND_VERIFY)
                ? extractOfficialSubjectValues(subjectScopeObs, compEvals, alloc, aliasToGrade, exceptionalMap, cfg)
                : SubjectValues.empty();

        // 3. Calculated Subject values (for CALCULATE_FROM_DATA & IMPORT_AND_VERIFY)
        SubjectValues calculated = (mode == Mode.CALCULATE_FROM_DATA || mode == Mode.IMPORT_AND_VERIFY)
                ? computeCalculatedSubjectValues(cfg, alloc, subjectScopeObs, compEvals, gradeByCode, exceptionalMap)
                : SubjectValues.empty();

        // 4. Determine Effective values & Discrepancy Disposition
        EffectiveResolution effectiveRes = resolveEffectiveValues(mode, input.processingRule(), official, calculated);

        String provJson = toJson(Map.of(
                "mode", mode.name(),
                "unitType", alloc.unitType().name(),
                "requirementType", alloc.requirementType().name(),
                "publicationCoverage", input.publicationCoverage().name(),
                "discrepancyDisposition", effectiveRes.discrepancyDisposition()));

        SubjectOutcomeCommand subjCmd = new SubjectOutcomeCommand(
                input.revisionId(),
                alloc.canonicalCurriculumSubjectId(),
                alloc.deliveredCurriculumSubjectId(),
                alloc.equivalenceId(),
                input.sourcePartitionId(),
                alloc.subjectCode(),
                alloc.unitType(),
                alloc.requirementType(),
                dt(official.marks()), dt(calculated.marks()), dt(effectiveRes.values().marks()),
                dt(effectiveRes.maxMarks()),
                official.grade(), calculated.grade(), effectiveRes.values().grade(),
                dt(official.gradePoints()), dt(calculated.gradePoints()), dt(effectiveRes.values().gradePoints()),
                dt(official.assignedCredits()), dt(calculated.assignedCredits()), dt(effectiveRes.values().assignedCredits()),
                dt(official.earnedCredits()), dt(calculated.earnedCredits()), dt(effectiveRes.values().earnedCredits()),
                dt(official.eligibleCredits()), dt(calculated.eligibleCredits()), dt(effectiveRes.values().eligibleCredits()),
                official.outcome(), calculated.outcome(), effectiveRes.values().outcome(),
                effectiveRes.exceptionalStatusCode(),
                effectiveRes.discrepancyDisposition(),
                provJson);

        List<ComponentOutcomeCommand> compCmds = compEvals.stream()
                .map(ce -> new ComponentOutcomeCommand(
                        0L, // populated with persisted subjectOutcomeId by caller
                        ce.code(),
                        dt(ce.officialMarks()),
                        dt(ce.calculatedMarks()),
                        effectiveRes.discrepancyBlocking() ? null : dt(ce.effectiveMarks(mode, input.processingRule())),
                        dt(ce.maxMarks()),
                        dt(ce.passMarks()),
                        ce.officialOutcome(),
                        ce.calculatedOutcome(),
                        effectiveRes.discrepancyBlocking() ? null : ce.effectiveOutcome(mode, input.processingRule()),
                        ce.exceptionalStatusCode(),
                        toJson(Map.of("required", ce.required()))))
                .toList();

        return new SubjectCalculationResult(
                true, subjCmd, compCmds,
                effectiveRes.discrepancyDisposition(),
                effectiveRes.discrepancyBlocking());
    }

    private List<ComponentEval> evaluateComponents(
            Mode mode,
            Configuration cfg,
            Map<String, Component> policyComponents,
            Map<String, ExceptionalStatus> exceptionalMap,
            Map<String, List<EffectiveObservationView>> byComponent) {
        List<ComponentEval> evals = new ArrayList<>();
        for (Component comp : cfg.components()) {
            String key = norm(comp.code());
            List<EffectiveObservationView> obsList = byComponent.getOrDefault(key, List.of());
            BigDecimal maxMarks = comp.maximum() != null ? comp.maximum().value() : null;
            BigDecimal passMarks = comp.passThreshold() != null ? comp.passThreshold().value() : null;

            BigDecimal offMarks = null;
            String offOut = null;
            BigDecimal calcMarks = null;
            String calcOut = null;
            String exStatus = null;

            EffectiveObservationView marksObs = findMetric(obsList, MetricCode.MARKS);
            EffectiveObservationView outObs = findMetric(obsList, MetricCode.ACADEMIC_OUTCOME);

            if (marksObs != null && marksObs.exceptionalStatus() != null) {
                exStatus = normalizeExceptionalStatus(marksObs.exceptionalStatus(), exceptionalMap);
            } else if (marksObs != null && marksObs.normalizedDecimal() != null) {
                BigDecimal val = marksObs.normalizedDecimal().value();
                if (comp.minimum() != null && val.compareTo(comp.minimum().value()) < 0) {
                    throw failClosed("COMPONENT_MARKS_BELOW_MIN",
                            "Component " + comp.code() + " marks below configured minimum.");
                }
                if (maxMarks != null && val.compareTo(maxMarks) > 0) {
                    throw failClosed("COMPONENT_MARKS_EXCEED_MAX",
                            "Component " + comp.code() + " marks exceed authoritative maximum.");
                }
                if (mode != Mode.CALCULATE_FROM_DATA) {
                    offMarks = val;
                }
                if (mode != Mode.IMPORT_OFFICIAL) {
                    calcMarks = applyRounding(val, cfg.intermediateRounding());
                    if (passMarks != null) {
                        calcOut = calcMarks.compareTo(passMarks) >= 0 ? "PASS" : "FAIL";
                    } else {
                        calcOut = "PASS";
                    }
                }
            } else if (comp.required() && mode != Mode.IMPORT_OFFICIAL) {
                throw failClosed("REQUIRED_COMPONENT_OBSERVATION_MISSING",
                        "Missing required observation for component " + comp.code());
            }

            if (outObs != null && outObs.rawToken() != null && mode != Mode.CALCULATE_FROM_DATA) {
                offOut = outObs.rawToken().trim().toUpperCase(Locale.ROOT);
            }
            if (exStatus != null && mode != Mode.IMPORT_OFFICIAL) {
                calcOut = exStatus;
            }

            evals.add(new ComponentEval(
                    comp.code(), comp.required(), maxMarks, passMarks,
                    offMarks, calcMarks, offOut, calcOut, exStatus));
        }
        return evals;
    }

    private SubjectValues extractOfficialSubjectValues(
            List<EffectiveObservationView> subjectScopeObs,
            List<ComponentEval> compEvals,
            SubjectAllocationContext alloc,
            Map<String, String> aliasToGrade,
            Map<String, ExceptionalStatus> exceptionalMap,
            Configuration cfg) {
        EffectiveObservationView marksObs = findMetric(subjectScopeObs, MetricCode.MARKS);
        EffectiveObservationView gradeObs = findMetric(subjectScopeObs, MetricCode.GRADE);
        EffectiveObservationView gpObs = findMetric(subjectScopeObs, MetricCode.GRADE_POINTS);
        EffectiveObservationView outObs = findMetric(subjectScopeObs, MetricCode.ACADEMIC_OUTCOME);
        EffectiveObservationView assCrObs = findMetric(subjectScopeObs, MetricCode.ASSIGNED_CREDITS);
        EffectiveObservationView earnCrObs = findMetric(subjectScopeObs, MetricCode.EARNED_CREDITS);
        EffectiveObservationView eligCrObs = findMetric(subjectScopeObs, MetricCode.ELIGIBLE_CREDITS);

        String exStatus = null;
        if (marksObs != null && marksObs.exceptionalStatus() != null) {
            exStatus = normalizeExceptionalStatus(marksObs.exceptionalStatus(), exceptionalMap);
        } else if (outObs != null && outObs.exceptionalStatus() != null) {
            exStatus = normalizeExceptionalStatus(outObs.exceptionalStatus(), exceptionalMap);
        } else {
            exStatus = compEvals.stream().map(ComponentEval::exceptionalStatusCode).filter(Objects::nonNull).findFirst().orElse(null);
        }

        BigDecimal marks = marksObs != null && marksObs.normalizedDecimal() != null ? marksObs.normalizedDecimal().value() : null;
        String grade = null;
        if (gradeObs != null && gradeObs.gradeCode() != null) {
            String rawGrade = gradeObs.gradeCode().trim();
            grade = aliasToGrade.getOrDefault(norm(rawGrade), rawGrade);
        }
        BigDecimal gp = gpObs != null && gpObs.normalizedDecimal() != null ? gpObs.normalizedDecimal().value() : null;
        String outcome = outObs != null && outObs.rawToken() != null ? outObs.rawToken().trim().toUpperCase(Locale.ROOT) : exStatus;

        BigDecimal assigned = assCrObs != null && assCrObs.assignedCredits() != null
                ? assCrObs.assignedCredits().value()
                : (alloc.requirementType() == RequirementType.NON_CREDIT ? BigDecimal.ZERO : alloc.assignedCredits());
        BigDecimal earned = earnCrObs != null && earnCrObs.earnedCredits() != null ? earnCrObs.earnedCredits().value() : null;
        BigDecimal eligible = eligCrObs != null && eligCrObs.eligibleCredits() != null ? eligCrObs.eligibleCredits().value() : null;

        BigDecimal maxMarks = alloc.authoritativeMaxMarks();
        if (marks != null && maxMarks != null && marks.compareTo(maxMarks) > 0) {
            throw failClosed("SUBJECT_OFFICIAL_MARKS_EXCEED_MAX", "Official subject marks exceed authoritative maximum.");
        }

        return new SubjectValues(marks, maxMarks, grade, gp, assigned, earned, eligible, outcome, exStatus);
    }

    private SubjectValues computeCalculatedSubjectValues(
            Configuration cfg,
            SubjectAllocationContext alloc,
            List<EffectiveObservationView> subjectScopeObs,
            List<ComponentEval> compEvals,
            Map<String, Grade> gradeByCode,
            Map<String, ExceptionalStatus> exceptionalMap) {
        // Check exceptional statuses across subject & components
        EffectiveObservationView subjectMarksObs = findMetric(subjectScopeObs, MetricCode.MARKS);
        String exStatus = null;
        if (subjectMarksObs != null && subjectMarksObs.exceptionalStatus() != null) {
            exStatus = normalizeExceptionalStatus(subjectMarksObs.exceptionalStatus(), exceptionalMap);
        } else {
            exStatus = compEvals.stream()
                    .filter(ComponentEval::required)
                    .map(ComponentEval::exceptionalStatusCode)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse(null);
        }

        BigDecimal assignedCredits = alloc.requirementType() == RequirementType.NON_CREDIT
                ? BigDecimal.ZERO
                : (alloc.assignedCredits() != null ? alloc.assignedCredits() : BigDecimal.ZERO);

        if (exStatus != null) {
            // Preserve exceptional status without coercing to 0 or PASS
            return new SubjectValues(
                    null, alloc.authoritativeMaxMarks(), null, null,
                    assignedCredits, BigDecimal.ZERO, BigDecimal.ZERO, exStatus, exStatus);
        }

        // Compute marks from ADDITIVE_COMPONENTS / WEIGHTED_COMPONENTS or direct SUBJECT marks
        CalculationRule marksRule = findRule(cfg.rules(), MetricCode.MARKS);
        BigDecimal rawTotalMarks = null;
        BigDecimal resolvedMaxMarks = alloc.authoritativeMaxMarks();

        if (marksRule != null && (marksRule.family() == Family.ADDITIVE_COMPONENTS || marksRule.family() == Family.WEIGHTED_COMPONENTS)) {
            boolean weighted = marksRule.family() == Family.WEIGHTED_COMPONENTS;
            Map<String, Component> compCfgMap = indexComponents(cfg.components());
            Map<String, ComponentEval> compEvalMap = new LinkedHashMap<>();
            compEvals.forEach(ce -> compEvalMap.put(norm(ce.code()), ce));

            BigDecimal sum = BigDecimal.ZERO;
            BigDecimal maxSum = BigDecimal.ZERO;
            for (String code : marksRule.parameters().componentCodes()) {
                ComponentEval ce = compEvalMap.get(norm(code));
                Component cCfg = compCfgMap.get(norm(code));
                if (ce == null || cCfg == null || ce.calculatedMarks() == null) {
                    throw failClosed("COMPONENT_MARKS_MISSING_FOR_AGGREGATION",
                            "Missing calculated marks for component " + code);
                }
                BigDecimal weight = weighted ? cCfg.weight().value() : BigDecimal.ONE;
                sum = sum.add(ce.calculatedMarks().multiply(weight));
                if (cCfg.maximum() != null) {
                    maxSum = maxSum.add(cCfg.maximum().value().multiply(weight));
                }
            }
            rawTotalMarks = applyRounding(sum, cfg.intermediateRounding());
            if (resolvedMaxMarks == null && maxSum.compareTo(BigDecimal.ZERO) > 0) {
                resolvedMaxMarks = maxSum;
            }
        } else if (subjectMarksObs != null && subjectMarksObs.normalizedDecimal() != null) {
            rawTotalMarks = subjectMarksObs.normalizedDecimal().value();
        }

        if (rawTotalMarks != null && resolvedMaxMarks != null && rawTotalMarks.compareTo(resolvedMaxMarks) > 0) {
            throw failClosed("SUBJECT_CALCULATED_MARKS_EXCEED_MAX",
                    "Calculated subject marks exceed authoritative maximum.");
        }

        // Optional percentage calculation (for gradeBasis == PERCENTAGE or PERCENTAGE metric)
        BigDecimal percentage = null;
        CalculationRule pctRule = findRule(cfg.rules(), MetricCode.PERCENTAGE);
        if (pctRule != null && rawTotalMarks != null) {
            percentage = evaluateNumericRule(pctRule, rawTotalMarks, resolvedMaxMarks, cfg.intermediateRounding(), cfg.outputRounding());
        } else if (cfg.gradeBasis() == MetricCode.PERCENTAGE && rawTotalMarks != null) {
            if (resolvedMaxMarks == null || resolvedMaxMarks.compareTo(BigDecimal.ZERO) <= 0) {
                throw failClosed("INVALID_PERCENTAGE_DENOMINATOR", "Positive maximum marks required for percentage grade basis.");
            }
            percentage = divideWithPolicyRounding(rawTotalMarks.multiply(HUNDRED), resolvedMaxMarks, cfg.intermediateRounding(), cfg.outputRounding());
        }

        // Grade & Grade Points lookup
        String gradeCode = null;
        BigDecimal gradePoints = null;
        Outcome gradeOutcome = null;
        if (cfg.gradeBasis() != null && !cfg.gradeBands().isEmpty()) {
            BigDecimal basisVal = cfg.gradeBasis() == MetricCode.PERCENTAGE ? percentage : rawTotalMarks;
            if (basisVal != null) {
                Grade matched = matchGradeBand(basisVal, cfg.gradeBands());
                if (matched == null) {
                    throw failClosed("GRADE_BAND_NOT_MATCHED",
                            "No configured grade band matched value " + basisVal.toPlainString());
                }
                gradeCode = matched.code();
                gradePoints = matched.points() != null ? applyRounding(matched.points().value(), cfg.outputRounding()) : null;
                gradeOutcome = matched.outcome();
            }
        }

        // Mandatory component passing + aggregate passing
        boolean requiredComponentsPassed = compEvals.stream()
                .filter(ComponentEval::required)
                .allMatch(ce -> "PASS".equals(ce.calculatedOutcome()));

        BigDecimal passThreshold = cfg.aggregatePass() != null ? cfg.aggregatePass().value() : alloc.authoritativePassMarks();
        boolean aggregatePassed = true;
        if (passThreshold != null && rawTotalMarks != null) {
            aggregatePassed = rawTotalMarks.compareTo(passThreshold) >= 0;
        }
        if (gradeOutcome == Outcome.FAIL) {
            aggregatePassed = false;
        }

        if (cfg.creditRule() == null) {
            throw failClosed("CREDIT_RULE_MISSING", "Explicit creditRule is required for calculated subjects.");
        }
        boolean subjectPassed = switch (cfg.creditRule()) {
            case REQUIRED_COMPONENTS_PASS -> requiredComponentsPassed;
            case OVERALL_PASS -> aggregatePassed;
            case BOTH, NO_CREDIT -> requiredComponentsPassed && aggregatePassed;
        };

        String subjectOutcome = subjectPassed ? "PASS" : "FAIL";
        BigDecimal finalMarks = checkDecimalBounds(applyRounding(rawTotalMarks, cfg.outputRounding()));

        BigDecimal earnedCredits;
        BigDecimal eligibleCredits;
        if (alloc.requirementType() == RequirementType.NON_CREDIT || cfg.creditRule() == CreditRule.NO_CREDIT) {
            earnedCredits = BigDecimal.ZERO;
            eligibleCredits = BigDecimal.ZERO;
        } else {
            eligibleCredits = assignedCredits;
            earnedCredits = subjectPassed ? assignedCredits : BigDecimal.ZERO;
        }

        return new SubjectValues(
                finalMarks, resolvedMaxMarks, gradeCode, gradePoints,
                assignedCredits, earnedCredits, eligibleCredits, subjectOutcome, null);
    }

    private BigDecimal evaluateNumericRule(
            CalculationRule rule, BigDecimal marks, BigDecimal maxMarks, Rounding intermediateRounding, Rounding outputRounding) {
        RuleParameters p = rule.parameters();
        return switch (rule.family()) {
            case MARKS_PERCENTAGE -> {
                BigDecimal denom = p.denominator() != null ? p.denominator().value() : maxMarks;
                if (denom == null || denom.compareTo(BigDecimal.ZERO) <= 0) {
                    throw failClosed("INVALID_DENOMINATOR", "Denominator must be positive for MARKS_PERCENTAGE.");
                }
                yield divideWithPolicyRounding(marks.multiply(HUNDRED), denom, intermediateRounding, outputRounding);
            }
            case LINEAR_OFFSET -> applyRounding(marks.multiply(p.factor().value()).add(p.offset().value()), intermediateRounding);
            case CONDITIONAL_RANGES -> {
                ConditionalBand matched = p.bands().stream()
                        .filter(b -> inBand(marks, b.lower().value(), b.upper().value(), b.lowerInclusive(), b.upperInclusive()))
                        .findFirst()
                        .orElseThrow(() -> failClosed("CONDITIONAL_BAND_UNMATCHED", "No conditional band matched " + marks));
                yield applyRounding(matched.output().value(), intermediateRounding);
            }
            default -> throw failClosed("UNSUPPORTED_SUBJECT_RULE_FAMILY",
                    "Rule family " + rule.family() + " is not supported for subject numeric evaluation.");
        };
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
                        "Non-terminating division requires explicit policy rounding configuration.");
            }
            return numerator.divide(denominator, MathContext.DECIMAL128);
        }
    }

    private static BigDecimal checkDecimalBounds(BigDecimal value) {
        if (value == null) return null;
        if (value.abs().compareTo(DECIMAL_24_10_MAX) > 0) {
            throw failClosed("DECIMAL_PRECISION_OVERFLOW", "Value exceeds DECIMAL(24,10) bounds: " + value.toPlainString());
        }
        return value;
    }

    private EffectiveResolution resolveEffectiveValues(
            Mode mode,
            PolicyProcessingRuleView processingRule,
            SubjectValues official,
            SubjectValues calculated) {
        if (mode == Mode.IMPORT_OFFICIAL) {
            return new EffectiveResolution(official, official.maxMarks(), official.exceptionalStatusCode(), "NONE", false);
        }
        if (mode == Mode.CALCULATE_FROM_DATA) {
            return new EffectiveResolution(calculated, calculated.maxMarks(), calculated.exceptionalStatusCode(), "NONE", false);
        }

        // IMPORT_AND_VERIFY: compare official vs calculated without silent replacement
        boolean sameMarks = eqDec(official.marks(), calculated.marks());
        boolean sameGrade = Objects.equals(official.grade(), calculated.grade());
        boolean sameOutcome = Objects.equals(official.outcome(), calculated.outcome());
        boolean sameEarned = eqDec(official.earnedCredits(), calculated.earnedCredits());

        BigDecimal maxMarks = calculated.maxMarks() != null ? calculated.maxMarks() : official.maxMarks();
        String exStatus = calculated.exceptionalStatusCode() != null ? calculated.exceptionalStatusCode() : official.exceptionalStatusCode();

        if (sameMarks && sameGrade && sameOutcome && sameEarned) {
            SubjectValues merged = preferredValues(PreferredSource.CALCULATED, official, calculated);
            return new EffectiveResolution(merged, maxMarks, exStatus, "NONE", false);
        }

        boolean withinTolerance = false;
        if (processingRule.discrepancyDispositionRule() == DiscrepancyDispositionRule.ACCEPTABLE_WITHIN_TOLERANCE
                && sameGrade && sameOutcome && sameEarned
                && official.marks() != null && calculated.marks() != null
                && processingRule.toleranceDecimal() != null) {
            BigDecimal diff = official.marks().subtract(calculated.marks()).abs();
            withinTolerance = diff.compareTo(processingRule.toleranceDecimal().value()) <= 0;
        }

        if (withinTolerance) {
            SubjectValues chosen = preferredValues(processingRule.preferredSource(), official, calculated);
            return new EffectiveResolution(chosen, maxMarks, exStatus, "ACCEPTABLE", false);
        }

        if (processingRule.discrepancyDispositionRule() == DiscrepancyDispositionRule.BLOCKING) {
            return new EffectiveResolution(SubjectValues.empty(), maxMarks, exStatus, "BLOCKING", true);
        }

        // REVIEW_REQUIRED (or exceeded tolerance) -> do not publish arbitrary effective values
        return new EffectiveResolution(SubjectValues.empty(), maxMarks, exStatus, "REVIEW_REQUIRED", true);
    }

    private SubjectValues preferredValues(PreferredSource pref, SubjectValues official, SubjectValues calculated) {
        if (pref == PreferredSource.OFFICIAL) {
            return official;
        }
        return calculated;
    }

    private static Grade matchGradeBand(BigDecimal value, List<Grade> bands) {
        List<Grade> matched = new ArrayList<>();
        for (Grade g : bands) {
            if (g.lower() == null || g.upper() == null) continue;
            if (inBand(value, g.lower().value(), g.upper().value(), g.lowerInclusive(), g.upperInclusive())) {
                matched.add(g);
            }
        }
        if (matched.size() > 1) {
            throw failClosed("AMBIGUOUS_GRADE_BAND_MATCH",
                    "Multiple grade bands matched value " + value.toPlainString());
        }
        return matched.isEmpty() ? null : matched.getFirst();
    }

    private static boolean inBand(BigDecimal v, BigDecimal lo, BigDecimal hi, boolean loInc, boolean hiInc) {
        int cLo = v.compareTo(lo);
        int cHi = v.compareTo(hi);
        return (loInc ? cLo >= 0 : cLo > 0) && (hiInc ? cHi <= 0 : cHi < 0);
    }

    private static BigDecimal applyRounding(BigDecimal value, Rounding rounding) {
        if (value == null || rounding == null) return value;
        return value.setScale(rounding.scale(), rounding.mode());
    }

    private static String normalizeExceptionalStatus(String raw, Map<String, ExceptionalStatus> map) {
        String key = norm(raw);
        ExceptionalStatus found = map.get(key);
        if (found != null) return found.code();
        if (Set.of("ABSENT", "WITHHELD", "NOT_APPLICABLE", "BLANK", "INCOMPLETE", "PENDING").contains(key)) {
            return key;
        }
        throw failClosed("UNKNOWN_EXCEPTIONAL_STATUS", "Unconfigured exceptional status: " + raw);
    }

    private static CalculationRule findRule(List<CalculationRule> rules, MetricCode output) {
        return rules.stream().filter(r -> r.output() == output).findFirst().orElse(null);
    }

    private static EffectiveObservationView findMetric(List<EffectiveObservationView> list, MetricCode metric) {
        return list.stream().filter(o -> o.metricCode() == metric).findFirst().orElse(null);
    }

    private static Map<String, Component> indexComponents(List<Component> list) {
        Map<String, Component> map = new LinkedHashMap<>();
        for (Component c : list) map.put(norm(c.code()), c);
        return map;
    }

    private static Map<String, ExceptionalStatus> indexExceptionalStatuses(List<ExceptionalStatus> list) {
        Map<String, ExceptionalStatus> map = new LinkedHashMap<>();
        for (ExceptionalStatus e : list) map.put(norm(e.code()), e);
        return map;
    }

    private static Map<String, String> indexGradeAliases(List<GradeAlias> list) {
        Map<String, String> map = new LinkedHashMap<>();
        for (GradeAlias a : list) map.put(norm(a.code()), a.gradeCode());
        return map;
    }

    private static Map<String, Grade> indexGrades(List<Grade> list) {
        Map<String, Grade> map = new LinkedHashMap<>();
        for (Grade g : list) map.put(norm(g.code()), g);
        return map;
    }

    private static boolean eqDec(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.compareTo(b) == 0;
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }

    private static DecimalText dt(BigDecimal v) {
        return DecimalText.fromSql(v);
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize calculation provenance", e);
        }
    }

    private static AppException failClosed(String code, String message) {
        return new AppException(code, message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    private record SubjectValues(
            BigDecimal marks,
            BigDecimal maxMarks,
            String grade,
            BigDecimal gradePoints,
            BigDecimal assignedCredits,
            BigDecimal earnedCredits,
            BigDecimal eligibleCredits,
            String outcome,
            String exceptionalStatusCode) {
        static SubjectValues empty() {
            return new SubjectValues(null, null, null, null, null, null, null, null, null);
        }
    }

    private record ComponentEval(
            String code,
            boolean required,
            BigDecimal maxMarks,
            BigDecimal passMarks,
            BigDecimal officialMarks,
            BigDecimal calculatedMarks,
            String officialOutcome,
            String calculatedOutcome,
            String exceptionalStatusCode) {
        BigDecimal effectiveMarks(Mode mode, PolicyProcessingRuleView rule) {
            if (mode == Mode.IMPORT_OFFICIAL) return officialMarks;
            if (mode == Mode.CALCULATE_FROM_DATA) return calculatedMarks;
            return (rule != null && rule.preferredSource() == PreferredSource.OFFICIAL) ? officialMarks : calculatedMarks;
        }

        String effectiveOutcome(Mode mode, PolicyProcessingRuleView rule) {
            if (mode == Mode.IMPORT_OFFICIAL) return officialOutcome;
            if (mode == Mode.CALCULATE_FROM_DATA) return calculatedOutcome;
            return (rule != null && rule.preferredSource() == PreferredSource.OFFICIAL) ? officialOutcome : calculatedOutcome;
        }
    }

    private record EffectiveResolution(
            SubjectValues values,
            BigDecimal maxMarks,
            String exceptionalStatusCode,
            String discrepancyDisposition,
            boolean discrepancyBlocking) {}
}
