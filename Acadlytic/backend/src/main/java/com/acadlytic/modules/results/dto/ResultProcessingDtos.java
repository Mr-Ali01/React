package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.EvidenceStatus;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;

import java.time.Instant;

/**
 * Module 9.1 Authoritative Result Domain & Persistence Foundation DTOs.
 * Preserves exact DecimalText / BigDecimal precision and explicit UTC Instant timestamps.
 */
public final class ResultProcessingDtos {
    private ResultProcessingDtos() {}

    public enum ProcessingRuleState { DRAFT, SEALED }
    public enum AttemptSelectionRule { LATEST_ELIGIBLE, BEST_ELIGIBLE, ORIGINAL_ELIGIBLE, EXPLICIT_BLOCKED }
    public enum DiscrepancyDispositionRule { ACCEPTABLE_WITHIN_TOLERANCE, REVIEW_REQUIRED, BLOCKING }
    public enum PreferredSource { OFFICIAL, CALCULATED, NONE }
    public enum ProcessingRequestStatus { IN_PROGRESS, COMPLETED, PARTIAL, FAILED }
    public enum PartitionProcessingOutcome {
        PENDING, PROCESSED, IDEMPOTENT_REPLAY, BLOCKED, STALE, SKIPPED, FAILED, DISCREPANCY_REVIEW_REQUIRED
    }
    public enum ExamKind { REGULAR, SUPPLEMENTARY, BACKLOG, IMPROVEMENT }
    public enum CoverageKind { PARTIAL, FULL }
    public enum ContributionKind { NEW_PARTITION, CARRIED_FORWARD_SNAPSHOT }
    public enum FinalityState { PROVISIONAL, FINAL, SUPERSEDED, CANCELLED }
    public enum DiscrepancyState { NONE, ACCEPTABLE, REVIEW_REQUIRED, BLOCKED, RESOLVED }
    public enum CoverageCompleteness { COMPLETE, PARTIAL }
    public enum DiscrepancyScopeKind { SUBJECT, SEMESTER_METRIC, CUMULATIVE_METRIC }
    public enum DiscrepancyDecision { APPROVED_OFFICIAL, APPROVED_CALCULATED, REJECTED }
    public enum RecalculationRunStatus { PREVIEWED, CONFIRMED, FAILED }

    public record PolicyProcessingRuleView(
            long id,
            long collegeId,
            long policyVersionId,
            ProcessingRuleState state,
            AttemptSelectionRule attemptSelectionRule,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            DecimalText toleranceDecimal,
            PreferredSource preferredSource,
            EvidenceStatus evidenceStatus,
            String sourceEvidence,
            long createdByUserId,
            Instant createdAt,
            Instant sealedAt,
            long version) {}

    public record ProcessingRequestView(
            long id,
            long collegeId,
            String idempotencyKey,
            String requestScopeJson,
            String requestPayloadDigest,
            String previewDigest,
            String dependencyDigest,
            ProcessingRequestStatus status,
            String claimToken,
            long claimGeneration,
            Instant leaseExpiresAt,
            long requestedByUserId,
            Instant startedAt,
            Instant completedAt,
            long version) {}

    public record ProcessingPartitionOutcomeView(
            long id,
            long collegeId,
            long requestId,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            String dependencyGroupKey,
            PartitionProcessingOutcome outcome,
            Long attemptId,
            Long resultRevisionId,
            String errorCode,
            String message,
            Instant updatedAt) {}

    public record ExamAttemptView(
            long id,
            long collegeId,
            long enrollmentId,
            long studentId,
            long courseId,
            long batchId,
            long curriculumId,
            long semesterId,
            long academicYearId,
            long examContextId,
            ExamKind examKind,
            int attemptNumber,
            Long effectiveRevisionId,
            Instant createdAt,
            long version) {}

    public record AuthoritativeRevisionView(
            long id,
            long collegeId,
            long attemptId,
            int revisionNumber,
            Long predecessorRevisionId,
            long policyVersionId,
            Mode processingMode,
            long sourceRequestId,
            Long recalculationRunId,
            CoverageKind coverageKind,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            String reason,
            long createdByUserId,
            Instant createdAt) {}

    public record RevisionSourcePartitionView(
            long id,
            long collegeId,
            long revisionId,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            long confirmationReceiptId,
            long validationRunId,
            long publicationReleaseId,
            long policyVersionId,
            String validationDigest,
            String dependencyDigest,
            ContributionKind contributionKind,
            Instant createdAt) {}

    public record SubjectOutcomeCommand(
            long revisionId,
            long canonicalCurriculumSubjectId,
            long deliveredCurriculumSubjectId,
            Long equivalenceId,
            long sourcePartitionId,
            String subjectCode,
            UnitType unitType,
            RequirementType requirementType,
            DecimalText officialMarks,
            DecimalText calculatedMarks,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            String officialGrade,
            String calculatedGrade,
            String effectiveGrade,
            DecimalText officialGradePoints,
            DecimalText calculatedGradePoints,
            DecimalText effectiveGradePoints,
            DecimalText officialAssignedCredits,
            DecimalText calculatedAssignedCredits,
            DecimalText effectiveAssignedCredits,
            DecimalText officialEarnedCredits,
            DecimalText calculatedEarnedCredits,
            DecimalText effectiveEarnedCredits,
            DecimalText officialEligibleCredits,
            DecimalText calculatedEligibleCredits,
            DecimalText effectiveEligibleCredits,
            String officialOutcome,
            String calculatedOutcome,
            String effectiveOutcome,
            String exceptionalStatusCode,
            String discrepancyDisposition,
            String provenanceJson) {}

    public record SubjectOutcomeView(
            long id,
            long collegeId,
            long revisionId,
            long canonicalCurriculumSubjectId,
            long deliveredCurriculumSubjectId,
            Long equivalenceId,
            long sourcePartitionId,
            String subjectCode,
            UnitType unitType,
            RequirementType requirementType,
            DecimalText officialMarks,
            DecimalText calculatedMarks,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            String officialGrade,
            String calculatedGrade,
            String effectiveGrade,
            DecimalText officialGradePoints,
            DecimalText calculatedGradePoints,
            DecimalText effectiveGradePoints,
            DecimalText officialAssignedCredits,
            DecimalText calculatedAssignedCredits,
            DecimalText effectiveAssignedCredits,
            DecimalText officialEarnedCredits,
            DecimalText calculatedEarnedCredits,
            DecimalText effectiveEarnedCredits,
            DecimalText officialEligibleCredits,
            DecimalText calculatedEligibleCredits,
            DecimalText effectiveEligibleCredits,
            String officialOutcome,
            String calculatedOutcome,
            String effectiveOutcome,
            String exceptionalStatusCode,
            String discrepancyDisposition,
            String provenanceJson) {}

    public record ComponentOutcomeCommand(
            long subjectOutcomeId,
            String componentCode,
            DecimalText officialMarks,
            DecimalText calculatedMarks,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            DecimalText passMarks,
            String officialOutcome,
            String calculatedOutcome,
            String effectiveOutcome,
            String exceptionalStatusCode,
            String provenanceJson) {}

    public record EffectiveContributionView(
            long id,
            long collegeId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            long canonicalCurriculumSubjectId,
            long activeAttemptId,
            long activeRevisionId,
            long activeSubjectOutcomeId,
            AttemptSelectionRule selectionRule,
            String selectionEvidenceJson,
            Instant updatedAt,
            long version) {}

    public record SemesterAggregateCommand(
            long revisionId,
            long enrollmentId,
            long curriculumId,
            long semesterId,
            MetricCode metricCode,
            DecimalText officialValue,
            DecimalText calculatedValue,
            DecimalText effectiveValue,
            CoverageCompleteness coverageCompleteness,
            FinalityState finalityState,
            String discrepancyDisposition,
            String inputContributionDigest,
            String calculationEvidenceJson) {}

    public record CumulativeAggregateCommand(
            long enrollmentId,
            long curriculumId,
            long upToSemesterId,
            long snapshotSeq,
            long policyVersionId,
            long sourceRevisionId,
            MetricCode metricCode,
            DecimalText officialValue,
            DecimalText calculatedValue,
            DecimalText effectiveValue,
            CoverageCompleteness coverageCompleteness,
            FinalityState finalityState,
            String discrepancyDisposition,
            String inputContributionDigest,
            String calculationEvidenceJson) {}

    public record DiscrepancyReviewView(
            long id,
            long collegeId,
            long revisionId,
            DiscrepancyScopeKind scopeKind,
            Long subjectOutcomeId,
            MetricCode metricCode,
            String officialValueText,
            String calculatedValueText,
            String deltaText,
            String disposition,
            DiscrepancyDecision decision,
            String reason,
            long reviewedByUserId,
            Instant reviewedAt) {}

    public record RecalculationRunView(
            long id,
            long collegeId,
            Long intentId,
            long actorUserId,
            String idempotencyKey,
            String impactDigest,
            String impactJson,
            RecalculationRunStatus status,
            String reason,
            Instant createdAt,
            Instant confirmedAt,
            long version) {}

    // --- Module 9.5 Orchestration, Preview, Receipts & Discrepancy Governance DTOs ---

    public record ProcessingPartitionSelectionItem(
            @jakarta.validation.constraints.Positive long candidateId,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String partitionKey,
            @jakarta.validation.constraints.Positive int expectedCandidateRevision,
            @jakarta.validation.constraints.PositiveOrZero int expectedCorrectionRevision,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 64) String expectedValidationDigest,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 64) String expectedDependencyDigest) {}

    public record ProcessingPreviewCommand(
            @jakarta.validation.Valid @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max = 100)
            java.util.List<@jakarta.validation.Valid @jakarta.validation.constraints.NotNull ProcessingPartitionSelectionItem> partitions) {}

    public record ProcessingPreviewPartitionView(
            long candidateId,
            String partitionKey,
            String dependencyGroupKey,
            boolean eligible,
            String blockCode,
            String blockReason,
            Mode processingMode,
            int subjectCount,
            int discrepancyCount) {}

    public record ProcessingPreviewResult(
            String previewDigest,
            String dependencyDigest,
            int eligibleCount,
            int blockedCount,
            java.util.List<ProcessingPreviewPartitionView> partitions) {}

    public record ProcessingConfirmCommand(
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 128) String idempotencyKey,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 64) String previewDigest,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 64) String dependencyDigest,
            @jakarta.validation.Valid @jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max = 100)
            java.util.List<@jakarta.validation.Valid @jakarta.validation.constraints.NotNull ProcessingPartitionSelectionItem> partitions) {}

    public record ProcessingConfirmResult(
            ProcessingRequestView request,
            java.util.List<ProcessingPartitionOutcomeView> outcomes,
            boolean idempotentReplay) {}

    public record ProcessingDashboardSummaryView(
            int readyPartitions,
            int notReadyPartitions,
            int stalePartitions,
            int processedPartitions,
            int failedRequests,
            java.util.List<ProcessingRequestView> recentRequests) {}

    public record DiscrepancyReviewCommand(
            @jakarta.validation.constraints.Positive long revisionId,
            @jakarta.validation.constraints.NotNull DiscrepancyScopeKind scopeKind,
            @jakarta.validation.constraints.Positive Long subjectOutcomeId,
            MetricCode metricCode,
            @jakarta.validation.constraints.NotNull DiscrepancyDecision decision,
            @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 500) String reason,
            @jakarta.validation.constraints.NotNull @jakarta.validation.constraints.PositiveOrZero Long expectedAttemptVersion) {}

    public record DiscrepancyReviewResult(
            DiscrepancyReviewView review,
            DiscrepancyState revisionDiscrepancyState,
            int updatedContributionCount) {}

    // --- Stage 9.7-A BE-97-02 / BE-97-03 Discrepancy Queue & Detail DTOs ---

    public record DiscrepancyQueueRowView(
            long revisionId,
            long attemptId,
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            String courseCode,
            int semesterNumber,
            String examSessionCode,
            long policyVersionId,
            String policyName,
            DiscrepancyState discrepancyState,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            FinalityState finalityState,
            boolean effectiveRevision,
            boolean reviewable,
            String nonReviewableReason,
            int subjectCount,
            int reviewCount,
            Instant createdAt) {}

    public record DiscrepancyComponentDetailView(
            long id,
            String componentCode,
            DecimalText officialMarks,
            DecimalText calculatedMarks,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            DecimalText passMarks,
            String officialOutcome,
            String calculatedOutcome,
            String effectiveOutcome,
            String exceptionalStatusCode) {}

    public record DiscrepancySubjectDetailView(
            long subjectOutcomeId,
            long canonicalCurriculumSubjectId,
            String subjectCode,
            UnitType unitType,
            RequirementType requirementType,
            DecimalText officialMarks,
            DecimalText calculatedMarks,
            DecimalText effectiveMarks,
            DecimalText maxMarks,
            String officialGrade,
            String calculatedGrade,
            String effectiveGrade,
            DecimalText officialGradePoints,
            DecimalText calculatedGradePoints,
            DecimalText effectiveGradePoints,
            DecimalText officialAssignedCredits,
            DecimalText calculatedAssignedCredits,
            DecimalText effectiveAssignedCredits,
            DecimalText officialEarnedCredits,
            DecimalText calculatedEarnedCredits,
            DecimalText effectiveEarnedCredits,
            DecimalText officialEligibleCredits,
            DecimalText calculatedEligibleCredits,
            DecimalText effectiveEligibleCredits,
            String officialOutcome,
            String calculatedOutcome,
            String effectiveOutcome,
            String exceptionalStatusCode,
            String discrepancyDisposition,
            java.util.List<DiscrepancyComponentDetailView> components) {}

    public record DiscrepancyDetailView(
            long revisionId,
            int revisionNumber,
            long attemptId,
            long attemptVersion,
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            String courseCode,
            int semesterNumber,
            String examSessionCode,
            long policyVersionId,
            String policyName,
            Mode processingMode,
            DiscrepancyDispositionRule discrepancyDispositionRule,
            DecimalText toleranceDecimal,
            PreferredSource preferredSource,
            CoverageKind coverageKind,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            boolean effectiveRevision,
            boolean reviewable,
            String nonReviewableReason,
            java.util.List<DiscrepancySubjectDetailView> subjects,
            java.util.List<DiscrepancyReviewView> reviews) {}
}
