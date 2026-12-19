package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.AttemptCandidateRow;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;

/**
 * Module 9.4 — Deterministic, University-Independent Effective Examination Attempt Selection.
 * Enforces DV-08-11 duplicate-contribution prevention, DV-09-02 sealed rule immutability,
 * and DV-09-06 unresolved discrepancy exclusion.
 */
@Service
public class ResultEffectiveAttemptSelectionService {

    private final ResultProcessingFoundationRepository repository;
    private final AcademicTenantSupport tenant;
    private final ObjectMapper objectMapper;
    private final Clock clock = Clock.systemUTC();

    public ResultEffectiveAttemptSelectionService(
            ResultProcessingFoundationRepository repository,
            AcademicTenantSupport tenant,
            ObjectMapper objectMapper) {
        this.repository = repository;
        this.tenant = tenant;
        this.objectMapper = objectMapper;
    }

    public record SelectionOutcome(
            EffectiveContributionView contribution,
            String selectionStatus,
            String reasonCode,
            List<AttemptCandidateAudit> evaluatedCandidates) {}

    public record AttemptCandidateAudit(
            long attemptId,
            ExamKind examKind,
            int attemptNumber,
            long revisionId,
            int revisionNumber,
            boolean eligible,
            String exclusionReason,
            String effectiveOutcome,
            String effectiveMarks) {}

    /**
     * Pure deterministic selection across candidate attempt/revision rows under a SEALED & VERIFIED rule.
     */
    public SelectionPlan evaluateSelectionPlan(
            PolicyProcessingRuleView rule,
            List<AttemptCandidateRow> candidates) {
        validateProcessingRule(rule);
        if (candidates == null || candidates.isEmpty()) {
            throw failClosed("NO_ATTEMPT_CANDIDATES", "No attempt candidates exist for canonical subject.");
        }

        // Group by attemptId and pick the latest eligible revision per attempt (an amended revision supersedes earlier R_prev of same attempt)
        Map<Long, List<AttemptCandidateRow>> byAttempt = new LinkedHashMap<>();
        for (AttemptCandidateRow row : candidates) {
            byAttempt.computeIfAbsent(row.attemptId(), k -> new ArrayList<>()).add(row);
        }

        List<AttemptCandidateAudit> audits = new ArrayList<>();
        List<AttemptCandidateRow> eligibleAttempts = new ArrayList<>();

        for (List<AttemptCandidateRow> attemptRevs : byAttempt.values()) {
            attemptRevs.sort(Comparator.comparingInt(AttemptCandidateRow::revisionNumber).reversed());
            AttemptCandidateRow latestRev = attemptRevs.getFirst();
            String exclusion = checkEligibilityExclusion(latestRev);
            boolean eligible = (exclusion == null);
            audits.add(new AttemptCandidateAudit(
                    latestRev.attemptId(),
                    latestRev.examKind(),
                    latestRev.attemptNumber(),
                    latestRev.revisionId(),
                    latestRev.revisionNumber(),
                    eligible,
                    exclusion,
                    latestRev.effectiveOutcome(),
                    latestRev.effectiveMarks() == null ? null : latestRev.effectiveMarks().text()));
            if (eligible) {
                eligibleAttempts.add(latestRev);
            }
        }

        if (eligibleAttempts.isEmpty()) {
            throw failClosed("NO_ELIGIBLE_EFFECTIVE_ATTEMPT",
                    "All candidate attempts/revisions are excluded (blocked, review-required, cancelled, or incomplete).");
        }

        if (rule.attemptSelectionRule() == AttemptSelectionRule.BEST_ELIGIBLE && eligibleAttempts.size() > 1) {
            verifyComparableScales(eligibleAttempts);
        }

        AttemptCandidateRow winner = switch (rule.attemptSelectionRule()) {
            case LATEST_ELIGIBLE -> eligibleAttempts.stream()
                    .max(Comparator.comparing(AttemptCandidateRow::examDate)
                            .thenComparingInt(AttemptCandidateRow::attemptNumber)
                            .thenComparingLong(AttemptCandidateRow::attemptId))
                    .orElseThrow();
            case ORIGINAL_ELIGIBLE -> eligibleAttempts.stream()
                    .min(Comparator.comparing(AttemptCandidateRow::examDate)
                            .thenComparingInt(AttemptCandidateRow::attemptNumber)
                            .thenComparingLong(AttemptCandidateRow::attemptId))
                    .orElseThrow();
            case BEST_ELIGIBLE -> eligibleAttempts.stream()
                    .max(Comparator.comparingInt((AttemptCandidateRow r) -> "PASS".equals(r.effectiveOutcome()) ? 1 : 0)
                            .thenComparing(r -> r.effectiveMarks() == null ? BigDecimal.valueOf(-1) : r.effectiveMarks().value())
                            .thenComparing(r -> r.effectiveGradePoints() == null ? BigDecimal.valueOf(-1) : r.effectiveGradePoints().value())
                            .thenComparing(AttemptCandidateRow::examDate)
                            .thenComparingInt(AttemptCandidateRow::attemptNumber)
                            .thenComparingLong(AttemptCandidateRow::attemptId))
                    .orElseThrow();
            case EXPLICIT_BLOCKED -> throw failClosed("ATTEMPT_SELECTION_EXPLICITLY_BLOCKED",
                    "Policy attemptSelectionRule is EXPLICIT_BLOCKED.");
        };

        String reasonCode = "SELECTED_" + rule.attemptSelectionRule().name();
        return new SelectionPlan(winner, reasonCode, audits);
    }

    /**
     * Transactional effective-attempt selection & DV-08-11 canonical contribution persistence.
     */
    @Transactional
    public SelectionOutcome selectAndPersistEffectiveContribution(
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long canonicalCurriculumSubjectId,
            PolicyProcessingRuleView rule) {
        long collegeId = tenant.requireLockedEligibleCollege().getId();
        List<AttemptCandidateRow> candidates = repository.listAttemptCandidatesForSubject(
                collegeId, enrollmentId, curriculumId, semesterId, canonicalCurriculumSubjectId);

        SelectionPlan plan = evaluateSelectionPlan(rule, candidates);
        AttemptCandidateRow winner = plan.winner();
        if (winner.policyVersionId() != rule.policyVersionId()) {
            throw failClosed("POLICY_VERSION_MISMATCH",
                    "Selected revision policyVersionId=" + winner.policyVersionId()
                            + " does not match sealed processing rule policyVersionId=" + rule.policyVersionId());
        }
        Instant now = clock.instant();

        String evidenceJson = toJson(Map.of(
                "selectionRule", rule.attemptSelectionRule().name(),
                "policyVersionId", rule.policyVersionId(),
                "reasonCode", plan.reasonCode(),
                "selectedAttemptId", winner.attemptId(),
                "selectedRevisionId", winner.revisionId(),
                "selectedSubjectOutcomeId", winner.subjectOutcomeId(),
                "evaluatedCandidates", plan.audits()));

        EffectiveContributionView existing = repository.findEffectiveContribution(
                collegeId, enrollmentId, curriculumId, semesterId, canonicalCurriculumSubjectId).orElse(null);

        if (existing == null) {
            repository.insertEffectiveContribution(
                    collegeId, enrollmentId, curriculumId, semesterId, canonicalCurriculumSubjectId,
                    winner.attemptId(), winner.revisionId(), winner.subjectOutcomeId(),
                    rule.attemptSelectionRule(), evidenceJson, now);
            EffectiveContributionView created = repository.findEffectiveContribution(
                    collegeId, enrollmentId, curriculumId, semesterId, canonicalCurriculumSubjectId).orElseThrow();
            return new SelectionOutcome(created, "CREATED", plan.reasonCode(), plan.audits());
        }

        if (existing.activeAttemptId() == winner.attemptId()
                && existing.activeRevisionId() == winner.revisionId()
                && existing.activeSubjectOutcomeId() == winner.subjectOutcomeId()) {
            return new SelectionOutcome(existing, "UNCHANGED_REPLAY", "IDEMPOTENT_SAME_EFFECTIVE_CONTRIBUTION", plan.audits());
        }

        int updated = repository.updateEffectiveContribution(
                collegeId, existing.id(),
                winner.attemptId(), winner.revisionId(), winner.subjectOutcomeId(),
                rule.attemptSelectionRule(), evidenceJson, existing.version(), now);
        if (updated == 0) {
            throw new AppException("EFFECTIVE_CONTRIBUTION_CONFLICT",
                    "Concurrent update detected on effective academic contribution.", HttpStatus.CONFLICT);
        }
        EffectiveContributionView refreshed = repository.findEffectiveContribution(
                collegeId, enrollmentId, curriculumId, semesterId, canonicalCurriculumSubjectId).orElseThrow();
        return new SelectionOutcome(refreshed, "UPDATED", plan.reasonCode(), plan.audits());
    }

    private static void validateProcessingRule(PolicyProcessingRuleView rule) {
        if (rule == null) {
            throw failClosed("POLICY_PROCESSING_RULE_MISSING", "Sealed result_policy_processing_rule is required.");
        }
        if (rule.state() != ProcessingRuleState.SEALED) {
            throw failClosed("POLICY_PROCESSING_RULE_NOT_SEALED", "Processing rule must be SEALED.");
        }
        if (rule.evidenceStatus() != EvidenceStatus.VERIFIED) {
            throw failClosed("POLICY_PROCESSING_RULE_UNVERIFIED",
                    "Processing rule evidenceStatus=" + rule.evidenceStatus() + " fails closed.");
        }
        if (rule.attemptSelectionRule() == null || rule.attemptSelectionRule() == AttemptSelectionRule.EXPLICIT_BLOCKED) {
            throw failClosed("ATTEMPT_SELECTION_RULE_UNSUPPORTED_OR_BLOCKED",
                    "Attempt selection rule is missing or EXPLICIT_BLOCKED.");
        }
    }

    private static void verifyComparableScales(List<AttemptCandidateRow> eligibleAttempts) {
        BigDecimal baseMax = eligibleAttempts.getFirst().maxMarks() == null
                ? null : eligibleAttempts.getFirst().maxMarks().value();
        boolean baseHasMarks = eligibleAttempts.getFirst().effectiveMarks() != null;
        for (int i = 1; i < eligibleAttempts.size(); i++) {
            AttemptCandidateRow row = eligibleAttempts.get(i);
            boolean hasMarks = row.effectiveMarks() != null;
            if (hasMarks != baseHasMarks) {
                throw failClosed("INCOMPARABLE_ATTEMPT_SCALES_FOR_BEST_SELECTION",
                        "Cannot compare marks-based and marks-absent attempts under BEST_ELIGIBLE.");
            }
            BigDecimal max = row.maxMarks() == null ? null : row.maxMarks().value();
            if (baseMax != null && max != null && baseMax.compareTo(max) != 0) {
                throw failClosed("INCOMPARABLE_ATTEMPT_SCALES_FOR_BEST_SELECTION",
                        "Cannot compare attempts with differing maximum marks (" + baseMax + " vs " + max + ") under BEST_ELIGIBLE.");
            }
        }
    }

    private static String checkEligibilityExclusion(AttemptCandidateRow row) {
        if (row.finalityState() == FinalityState.CANCELLED || row.finalityState() == FinalityState.SUPERSEDED) {
            return "FINALITY_" + row.finalityState().name();
        }
        if (row.revisionDiscrepancyState() == DiscrepancyState.BLOCKED
                || row.revisionDiscrepancyState() == DiscrepancyState.REVIEW_REQUIRED) {
            return "REVISION_DISCREPANCY_" + row.revisionDiscrepancyState().name();
        }
        if ("BLOCKING".equals(row.subjectDiscrepancyDisposition())
                || "REVIEW_REQUIRED".equals(row.subjectDiscrepancyDisposition())) {
            return "SUBJECT_DISCREPANCY_" + row.subjectDiscrepancyDisposition();
        }
        if ("WITHHELD".equals(row.effectiveOutcome()) || "PENDING".equals(row.effectiveOutcome())
                || "INCOMPLETE".equals(row.effectiveOutcome())) {
            return "NON_FINAL_OUTCOME_" + row.effectiveOutcome();
        }
        if (row.effectiveOutcome() == null && row.effectiveMarks() == null && row.effectiveGrade() == null) {
            return "NO_EFFECTIVE_OUTCOME";
        }
        return null;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize attempt selection evidence", e);
        }
    }

    private static AppException failClosed(String code, String message) {
        return new AppException(code, message, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    public record SelectionPlan(
            AttemptCandidateRow winner,
            String reasonCode,
            List<AttemptCandidateAudit> audits) {}
}
