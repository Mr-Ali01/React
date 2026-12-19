package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.RecalculationRunView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Module 9.6 — Owner-Authorized Historical Recalculation & Policy Impact DTOs.
 */
public final class ResultRecalculationDtos {
    private ResultRecalculationDtos() {}

    public enum RecalculationMode {
        HISTORICAL_POLICY,
        AUTHORIZED_POLICY_AMENDMENT
    }

    public record RecalculationIntentView(
            long id,
            long collegeId,
            long activationId,
            long courseId,
            Long authorityScopeId,
            long priorPolicyVersionId,
            long nextPolicyVersionId,
            String state) {}

    public record RecalculationPreviewCommand(
            @Positive Long intentId,
            @NotNull RecalculationMode mode,
            @Positive Long targetPolicyVersionId,
            @NotEmpty @Size(max = 100) List<@Positive @NotNull Long> attemptIds,
            @NotBlank @Size(max = 500) String reason) {}

    public record RecalculationSubjectDeltaView(
            long canonicalCurriculumSubjectId,
            String subjectCode,
            boolean changed,
            boolean blocked,
            String blockReason,
            DecimalText beforeMarks,
            DecimalText afterMarks,
            String beforeGrade,
            String afterGrade,
            DecimalText beforeGradePoints,
            DecimalText afterGradePoints,
            DecimalText beforeEarnedCredits,
            DecimalText afterEarnedCredits,
            DecimalText beforeEligibleCredits,
            DecimalText afterEligibleCredits,
            String beforeOutcome,
            String afterOutcome) {}

    public record RecalculationAggregateDeltaView(
            MetricCode metricCode,
            boolean changed,
            DecimalText beforeValue,
            DecimalText afterValue) {}

    public record RecalculationAttemptImpactView(
            long attemptId,
            long attemptVersion,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long examContextId,
            Long currentEffectiveRevisionId,
            Long currentPolicyVersionId,
            Long proposedPolicyVersionId,
            boolean eligible,
            String blockCode,
            String blockReason,
            boolean hasMaterialChange,
            String dependencyGroupKey,
            List<RecalculationSubjectDeltaView> subjectDeltas,
            List<RecalculationAggregateDeltaView> semesterAggregateDeltas,
            List<Long> cumulativeImpactSemesterIds) {}

    public record RecalculationPreviewResult(
            Long intentId,
            RecalculationMode mode,
            String impactDigest,
            String dependencyDigest,
            String scopeDigest,
            int eligibleCount,
            int blockedCount,
            int changedCount,
            int unchangedCount,
            List<RecalculationAttemptImpactView> attempts) {}

    public record RecalculationAttemptSelection(
            @Positive long attemptId,
            @PositiveOrZero long expectedAttemptVersion,
            @Positive long expectedEffectiveRevisionId,
            @Positive long expectedPolicyVersionId) {}

    public record RecalculationConfirmCommand(
            @NotBlank @Size(max = 128) String idempotencyKey,
            @Positive Long intentId,
            @NotNull RecalculationMode mode,
            @Positive Long targetPolicyVersionId,
            @NotBlank @Size(max = 64) String impactDigest,
            @NotBlank @Size(max = 64) String dependencyDigest,
            @NotBlank @Size(max = 500) String reason,
            @NotEmpty @Size(max = 100) List<@Valid @NotNull RecalculationAttemptSelection> attempts) {}

    public record RecalculationAttemptOutcomeView(
            long attemptId,
            long previousRevisionId,
            Long newRevisionId,
            String outcome,
            String errorCode,
            String message) {}

    public record RecalculationRunResult(
            RecalculationRunView run,
            boolean idempotentReplay,
            List<RecalculationAttemptOutcomeView> outcomes) {}

    // --- Stage 9.7-A BE-97-08 Enriched Recalculation Run Detail DTOs ---

    public record RecalculationRevisionOutcomeView(
            long attemptId,
            long enrollmentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            String courseCode,
            int semesterNumber,
            Long predecessorRevisionId,
            long newRevisionId,
            Long priorPolicyVersionId,
            long targetPolicyVersionId,
            String finalityState,
            String discrepancyState,
            List<RecalculationSubjectDeltaView> subjectDeltas,
            List<RecalculationAggregateDeltaView> semesterAggregateDeltas,
            List<RecalculationAggregateDeltaView> cumulativeAggregateDeltas) {}

    public record RecalculationRunDetailView(
            RecalculationRunView run,
            RecalculationIntentView intent,
            List<RecalculationRevisionOutcomeView> revisions) {}
}
