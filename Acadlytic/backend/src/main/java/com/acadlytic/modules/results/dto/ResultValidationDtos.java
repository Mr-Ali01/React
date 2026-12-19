package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ResultValidationDtos {
    private ResultValidationDtos() {}

    public enum ValidationTriggerKind {
        STAGING_CONFIRMED,
        CORRECTION_APPLIED,
        MANUAL_REVALIDATION,
        MANUAL_RETRY,
        DEPENDENCY_CHANGE
    }

    public enum ValidationOutboxStatus {
        PENDING,
        PROCESSING,
        COMPLETED,
        SUPERSEDED,
        FAILED
    }

    public enum ValidationRunStatus {
        COMPLETED,
        SUPERSEDED,
        TECHNICAL_ERROR
    }

    public enum ValidationIssueSeverity {
        BLOCKING,
        WARNING,
        INFORMATION
    }

    public enum WarningKind {
        ADVISORY,
        ACK_REQUIRED
    }

    public enum CorrectionSourceKind {
        INDIVIDUAL,
        BULK_GRID,
        REIMPORT,
        MAPPING
    }

    public enum CorrectionOperation {
        REPLACE,
        ADD,
        MAPPING_CORRECTION,
        EXCLUDE,
        CONFLICT_RECONCILE
    }

    public enum AcknowledgmentStatus {
        ACTIVE,
        REVOKED
    }

    public enum ReadinessState {
        NOT_READY,
        READY_FOR_PROCESSING,
        STALE
    }

    public record ValidationEnqueueCommand(
            @Positive long candidateId,
            @Positive int candidateRevision,
            @PositiveOrZero int correctionRevision,
            @NotBlank @Size(max = 128) String partitionKey,
            @NotNull ValidationTriggerKind triggerKind,
            @NotBlank @Size(min = 64, max = 64) String dependencyDigest,
            @Size(max = 100) String idempotencyKey,
            Long createdByUserId) {}

    public record ValidationOutboxView(
            long id,
            long collegeId,
            long candidateId,
            int candidateRevision,
            int correctionRevision,
            String partitionKey,
            ValidationTriggerKind triggerKind,
            long requestGeneration,
            String dedupKey,
            String idempotencyKey,
            String requestPayloadDigest,
            String dependencyDigest,
            ValidationOutboxStatus status,
            int attemptCount,
            String claimToken,
            Instant leaseExpiresAt,
            Instant nextAttemptAt,
            String lastErrorCode,
            String lastErrorMessage,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record ValidationRunView(
            long id,
            long collegeId,
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int correctionRevision,
            long requestGeneration,
            Long outboxId,
            long policyVersionId,
            String dependencyDigest,
            String validationDigest,
            ValidationRunStatus status,
            int blockingCount,
            int ackRequiredWarningCount,
            int advisoryWarningCount,
            int infoCount,
            Instant executedAt,
            long version) {}

    public record ValidationIssueView(
            long id,
            long validationRunId,
            long candidateId,
            String partitionKey,
            String observationRef,
            String issueCode,
            ValidationIssueSeverity severity,
            WarningKind warningKind,
            String warningFingerprint,
            String affectedScope,
            String message,
            Instant createdAt) {}

    public record CorrectionRevisionView(
            long id,
            long collegeId,
            long candidateId,
            String partitionKey,
            int correctionRevision,
            Integer parentCorrectionRevision,
            CorrectionSourceKind sourceKind,
            String reason,
            long actorUserId,
            String idempotencyKey,
            String previewDigest,
            String dependencyDigest,
            Instant createdAt,
            long version) {}

    public record CorrectionEntryView(
            long id,
            long correctionRevisionId,
            long candidateId,
            String partitionKey,
            CorrectionOperation operation,
            String effectiveObservationKey,
            Long originalObservationId,
            Long priorCorrectionEntryId,
            ObservationScope observationScope,
            Long curriculumSubjectId,
            String subjectCode,
            String componentCode,
            MetricCode metricCode,
            String rawToken,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            String gradeCode,
            String exceptionalStatus,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits,
            Instant createdAt) {}

    public record WarningAcknowledgmentView(
            long id,
            long collegeId,
            long candidateId,
            String partitionKey,
            String warningFingerprint,
            long policyVersionId,
            AcknowledgmentStatus status,
            String reason,
            long actorUserId,
            String revokedReason,
            Long revokedByUserId,
            String idempotencyKey,
            Instant createdAt,
            Instant revokedAt,
            long version) {}

    public record PartitionReadinessView(
            long id,
            long collegeId,
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int correctionRevision,
            long requestGeneration,
            long validationRunId,
            long policyVersionId,
            String validationDigest,
            String dependencyDigest,
            ReadinessState readinessState,
            Instant updatedAt,
            long version) {}

    public record EffectiveObservationView(
            String effectiveObservationKey,
            Long originalObservationId,
            Long activeCorrectionEntryId,
            Integer activeCorrectionRevision,
            CorrectionOperation lastOperation,
            boolean excluded,
            ObservationScope scope,
            Long curriculumSubjectId,
            String subjectCode,
            String componentCode,
            MetricCode metricCode,
            String rawToken,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            String gradeCode,
            String exceptionalStatus,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits) {}

    public record ValidationIssueDetailView(
            ValidationIssueView issue,
            boolean currentRun,
            boolean acknowledgeable,
            WarningAcknowledgmentView activeAcknowledgment) {}

    public record IndividualCorrectionCommand(
            @NotBlank @Size(max = 128) String partitionKey,
            @NotNull @Positive Integer expectedCandidateRevision,
            @NotNull @PositiveOrZero Integer expectedCorrectionRevision,
            @NotNull @PositiveOrZero Long expectedCandidateVersion,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotBlank @Size(max = 500) String reason,
            @NotNull CorrectionOperation operation,
            @Positive Long originalObservationId,
            @Positive Long priorCorrectionEntryId,
            @Size(max = 128) String effectiveObservationKey,
            @NotNull ObservationScope observationScope,
            @Positive Long curriculumSubjectId,
            @Size(max = 64) String subjectCode,
            @Size(max = 64) String componentCode,
            MetricCode metricCode,
            @Size(max = 255) String rawToken,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            @Size(max = 64) String gradeCode,
            @Size(max = 64) String exceptionalStatus,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits) {}

    public record IndividualCorrectionResult(
            CorrectionRevisionView revision,
            CorrectionEntryView entry,
            List<EffectiveObservationView> effectiveObservations,
            ValidationOutboxView revalidationOutbox) {}

    public record WarningAckCommand(
            @NotBlank @Size(max = 128) String partitionKey,
            @NotBlank @Size(min = 64, max = 64) String warningFingerprint,
            @NotNull @Positive Long validationRunId,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotBlank @Size(max = 500) String reason) {}

    public record WarningRevokeCommand(
            @NotBlank @Size(max = 128) String partitionKey,
            @NotBlank @Size(min = 64, max = 64) String warningFingerprint,
            @NotNull @PositiveOrZero Long expectedVersion,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotBlank @Size(max = 500) String reason) {}

    public record WarningAckResult(
            WarningAcknowledgmentView acknowledgment,
            ValidationOutboxView revalidationOutbox) {}

    public record PartitionValidationHistoryView(
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int currentCorrectionRevision,
            List<ValidationRunView> validationRuns,
            List<CorrectionRevisionView> correctionRevisions,
            List<WarningAcknowledgmentView> acknowledgments,
            List<EffectiveObservationView> effectiveObservations) {}

    public record BulkCorrectionItem(
            @Positive long candidateId,
            @NotBlank @Size(max = 128) String partitionKey,
            @NotNull @Positive Integer expectedCandidateRevision,
            @NotNull @PositiveOrZero Integer expectedCorrectionRevision,
            @NotNull @PositiveOrZero Long expectedCandidateVersion,
            @Size(max = 128) String dependencyGroupKey,
            @NotNull CorrectionOperation operation,
            @Positive Long originalObservationId,
            @Positive Long priorCorrectionEntryId,
            @Size(max = 128) String effectiveObservationKey,
            @NotNull ObservationScope observationScope,
            @Positive Long curriculumSubjectId,
            @Size(max = 64) String subjectCode,
            @Size(max = 64) String componentCode,
            MetricCode metricCode,
            @Size(max = 255) String rawToken,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            @Size(max = 64) String gradeCode,
            @Size(max = 64) String exceptionalStatus,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits,
            @Size(max = 500) String itemReason) {}

    public record BulkCorrectionPreviewCommand(
            @NotBlank @Size(max = 500) String reason,
            @jakarta.validation.constraints.NotEmpty List<@jakarta.validation.Valid @NotNull BulkCorrectionItem> items) {}

    public record BulkCorrectionItemPreview(
            int index,
            long candidateId,
            String partitionKey,
            String dependencyGroupKey,
            CorrectionOperation operation,
            String targetKey,
            boolean eligible,
            String errorCode,
            String message) {}

    public record BulkCorrectionPreviewResult(
            String previewDigest,
            int totalItems,
            int distinctPartitions,
            int eligibleGroupCount,
            int blockedGroupCount,
            List<BulkCorrectionItemPreview> items) {}

    public record BulkCorrectionConfirmCommand(
            @NotBlank @Size(min = 64, max = 64) String previewDigest,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotBlank @Size(max = 500) String reason,
            List<@NotBlank @Size(max = 128) String> selectedDependencyGroups,
            @jakarta.validation.constraints.NotEmpty List<@jakarta.validation.Valid @NotNull BulkCorrectionItem> items) {}

    public record BulkGroupOutcome(
            String dependencyGroupKey,
            String status,
            int appliedCount,
            List<Integer> correctionRevisions,
            String errorCode,
            String message) {}

    public record BulkCorrectionConfirmResult(
            String previewDigest,
            String idempotencyKey,
            int appliedGroups,
            int blockedGroups,
            int skippedGroups,
            List<BulkGroupOutcome> groups) {}

    public enum ReconcileDisposition {
        UNCHANGED,
        CHANGED,
        ADDED,
        OMITTED,
        CONFLICT,
        AMBIGUOUS
    }

    public record ReimportReconcilePreviewCommand(
            @Positive long correctedImportJobId,
            @Positive long targetCandidateId,
            @NotBlank @Size(max = 128) String partitionKey) {}

    public record ReimportReconcileItem(
            String canonicalKey,
            String targetEffectiveKey,
            Long originalObservationId,
            ReconcileDisposition disposition,
            CorrectionOperation proposedOperation,
            ObservationScope scope,
            Long curriculumSubjectId,
            String subjectCode,
            String componentCode,
            MetricCode metricCode,
            String currentEffectiveValue,
            String incomingValue,
            String sourceCoordinate,
            String message) {}

    public record ReimportReconcilePreviewResult(
            String previewDigest,
            long correctedImportJobId,
            long targetCandidateId,
            String partitionKey,
            int candidateRevision,
            int currentCorrectionRevision,
            String fileDigest,
            String mappingDigest,
            int unchangedCount,
            int changedCount,
            int addedCount,
            int omittedCount,
            int conflictCount,
            int ambiguousCount,
            List<ReimportReconcileItem> items) {}

    public record ReimportReconcileConfirmCommand(
            @Positive long correctedImportJobId,
            @Positive long targetCandidateId,
            @NotBlank @Size(max = 128) String partitionKey,
            @NotNull @Positive Integer expectedCandidateRevision,
            @NotNull @PositiveOrZero Integer expectedCorrectionRevision,
            @NotNull @PositiveOrZero Long expectedCandidateVersion,
            @NotBlank @Size(min = 64, max = 64) String previewDigest,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotBlank @Size(max = 500) String reason,
            @jakarta.validation.constraints.NotEmpty List<@NotBlank @Size(max = 128) String> selectedCanonicalKeys) {}

    public record ReimportReconcileConfirmResult(
            String previewDigest,
            String idempotencyKey,
            int appliedCount,
            Integer newCorrectionRevision,
            List<EffectiveObservationView> effectiveObservations,
            ValidationOutboxView revalidationOutbox) {}

    public record RevalidateCommand(
            @NotNull @Positive Integer expectedCandidateRevision,
            @NotNull @PositiveOrZero Integer expectedCorrectionRevision,
            @NotBlank @Size(max = 100) String idempotencyKey) {}

    public record RevalidateResult(
            ValidationOutboxView outbox,
            ValidationRunView validationRun,
            PartitionReadinessView readiness) {}

    public record ReadinessDetailView(
            long candidateId,
            String partitionKey,
            int confirmedRevision,
            int currentCorrectionRevision,
            PartitionReadinessView readiness,
            ValidationRunView latestRun,
            List<ValidationIssueView> unresolvedBlockingIssues,
            List<ValidationIssueView> unacknowledgedWarnings,
            long latestOutboxGeneration) {}

    public record DiscoveryResult(
            int discoveredCount,
            int enqueuedCount) {}

    public record ValidationDashboardSummaryView(
            int confirmedPartitionCount,
            int readyCount,
            int notReadyCount,
            int staleCount,
            int unvalidatedCount,
            int pendingOutboxCount,
            int failedOutboxCount,
            boolean autoWorkerEnabled) {}

    public record ReadinessQueueRowView(
            long candidateId,
            String partitionKey,
            String sourceKind,
            String sourceRef,
            String studentName,
            String studentCode,
            String examSessionCode,
            String releaseCode,
            String policyName,
            int confirmedRevision,
            int currentCorrectionRevision,
            ReadinessState readinessState,
            Integer blockingCount,
            Integer ackRequiredWarningCount,
            Long latestValidationRunId,
            String validationDigest,
            String dependencyDigest,
            Instant updatedAt) {}

    public record ProcessingHandoffPayload(
            long collegeId,
            long candidateId,
            String partitionKey,
            int candidateRevision,
            int correctionRevision,
            long policyVersionId,
            long validationRunId,
            String validationDigest,
            String dependencyDigest,
            ResultPolicyDtos.Configuration policyConfig,
            List<EffectiveObservationView> effectiveObservations) {}
}
