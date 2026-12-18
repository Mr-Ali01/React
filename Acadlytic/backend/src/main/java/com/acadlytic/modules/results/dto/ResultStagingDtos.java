package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class ResultStagingDtos {
    private ResultStagingDtos() {}

    public enum SourceKind { FILE, MANUAL }
    public enum SourceStatus { ACTIVE, FAILED_PARSE, PURGED }
    public enum RetentionClass { TEMP_PREVIEW, FAILED_PARSE, MANUAL_DRAFT, CONFIRMED_SOURCE }
    public enum CandidateState { DRAFT, PREVIEW, PARTIALLY_CONFIRMED, CONFIRMED, EXPIRED, DISCARDED }
    public enum ObservationScope { SUBJECT, COMPONENT, AGGREGATE }
    public enum RawValueType {
        NUMERIC_TEXT, GRADE_TEXT, STATUS_TOKEN, BLANK, MISSING_COLUMN, UNMAPPED_FIELD, NOT_APPLICABLE, UNKNOWN
    }
    public enum ValueDisposition {
        NUMERIC, ZERO, ABSENT, WITHHELD, NOT_APPLICABLE, BLANK, MISSING_COLUMN,
        UNMAPPED_FIELD, MISSING_SUBJECT, UNKNOWN_TOKEN, GRADE_ONLY, EXPLICIT_OUTCOME
    }
    public enum IssueSeverity { INFO, WARNING, BLOCKER }
    public enum BlockingStage { NONE, CONFIRMATION, PHASE_08_VALIDATION }
    public enum IssueStatus { OPEN, REVIEWED, RESOLVED }
    public enum ReceiptOutcome { CONFIRMED, BLOCKED, SKIPPED }
    public enum HoldStatus { ACTIVE, RELEASED }
    public enum HoldAction { PLACE, RELEASE }

    public record SourceRegistrationCommand(
            @NotNull SourceKind sourceKind,
            @Size(max = 200) String originReference,
            @Size(max = 255) String originalFilename,
            @Size(max = 128) String mimeType,
            byte[] content,
            @Size(max = 64) String mappingVersion,
            @Size(max = 64) String mappingDigest,
            @NotNull RetentionClass retentionClass,
            boolean failedParse,
            Map<String, Object> metadata) {}

    public record AcademicContextInput(
            Long enrollmentId,
            Long examContextId,
            Long publicationReleaseId,
            Long authorityScopeId,
            String externalNamespace,
            String externalIdentifier,
            String sittingCode,
            List<Long> allocatedSubjectIds,
            PolicyBinding establishedBinding,
            Map<String, Object> extraContext) {}

    public record ObservationInput(
            String partitionKey,
            @NotNull ObservationScope scope,
            UnitType unitType,
            Long curriculumSubjectId,
            String subjectCode,
            String componentCode,
            MetricCode metricCode,
            @NotBlank @Size(max = 200) String sourceCoordinate,
            @Size(max = 255) String rawToken,
            @NotNull RawValueType rawValueType,
            @NotNull ValueDisposition valueDisposition,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            @Size(max = 128) String normalizedText,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits,
            Map<String, Object> derivedIntent,
            String academicScopeKey,
            Long examContextId,
            Long publicationReleaseId,
            PolicyBinding establishedBinding) {
        public ObservationInput(
                String partitionKey, ObservationScope scope, UnitType unitType, Long curriculumSubjectId,
                String subjectCode, String componentCode, MetricCode metricCode, String sourceCoordinate,
                String rawToken, RawValueType rawValueType, ValueDisposition valueDisposition,
                DecimalText normalizedDecimal, DecimalText normalizedMaxDecimal, String normalizedText,
                DecimalText assignedCredits, DecimalText earnedCredits, DecimalText eligibleCredits,
                Map<String, Object> derivedIntent, String academicScopeKey) {
            this(partitionKey, scope, unitType, curriculumSubjectId, subjectCode, componentCode, metricCode,
                    sourceCoordinate, rawToken, rawValueType, valueDisposition, normalizedDecimal,
                    normalizedMaxDecimal, normalizedText, assignedCredits, earnedCredits, eligibleCredits,
                    derivedIntent, academicScopeKey, null, null, null);
        }
    }

    public record PreliminaryIssueInput(
            String partitionKey,
            @NotBlank @Size(max = 64) String issueCode,
            @NotNull IssueSeverity severity,
            @NotNull BlockingStage blockingStage,
            @NotBlank @Size(max = 128) String affectedScope,
            @Size(max = 200) String sourceCoordinate,
            @NotBlank @Size(max = 500) String message,
            Map<String, Object> details) {}

    public record CandidateStageCommand(
            Long candidateId,
            Long expectedVersion,
            long sourceId,
            @NotNull CandidateState targetState,
            @Size(max = 1000) String declaredCoverage,
            @Size(max = 64) String mappingVersion,
            @Size(max = 64) String mappingDigest,
            @Valid AcademicContextInput context,
            @NotNull List<@Valid @NotNull ObservationInput> observations,
            List<@Valid @NotNull PreliminaryIssueInput> producerIssues) {
        public CandidateStageCommand {
            observations = observations == null ? List.of() : List.copyOf(observations);
            producerIssues = producerIssues == null ? List.of() : List.copyOf(producerIssues);
        }
    }

    public record SourceSummary(
            long id,
            SourceKind sourceKind,
            SourceStatus sourceStatus,
            String originReference,
            String originalFilename,
            String mimeType,
            Long fileSizeBytes,
            String fileDigest,
            String mappingVersion,
            String mappingDigest,
            RetentionClass retentionClass,
            Instant lastActivityAt,
            Instant expiresAt,
            Instant bytesPurgedAt,
            long activeHoldCount,
            Instant createdAt) {}

    public record CandidateSummary(
            long id,
            long sourceId,
            SourceKind sourceKind,
            CandidateState lifecycleState,
            int currentRevision,
            Integer confirmedRevision,
            String currentPreviewDigest,
            String provisionalKey,
            Long enrollmentId,
            Long studentId,
            Long courseId,
            Long batchId,
            Long curriculumId,
            Long semesterId,
            Long academicYearId,
            Long authorityScopeId,
            Long examContextId,
            Long publicationReleaseId,
            Long policyVersionId,
            long blockerCount,
            long confirmationBlockerCount,
            long phase08BlockerCount,
            Instant lastActivityAt,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record CandidateRevisionView(
            long id,
            int revisionNumber,
            long sourceId,
            String previewDigest,
            String dependencyDigest,
            String mappingVersion,
            String mappingDigest,
            String declaredCoverage,
            Map<String, Object> context,
            PolicyBinding policyBinding,
            boolean frozen,
            Instant createdAt) {}

    public record ObservationView(
            long id,
            String partitionKey,
            ObservationScope scope,
            UnitType unitType,
            Long curriculumSubjectId,
            String subjectCode,
            String componentCode,
            MetricCode metricCode,
            String sourceCoordinate,
            String rawToken,
            RawValueType rawValueType,
            ValueDisposition valueDisposition,
            DecimalText normalizedDecimal,
            DecimalText normalizedMaxDecimal,
            String normalizedText,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits,
            Map<String, Object> derivedIntent,
            String academicScopeKey) {}

    public record IssueView(
            long id,
            Long observationId,
            String partitionKey,
            String issueCode,
            IssueSeverity severity,
            BlockingStage blockingStage,
            String affectedScope,
            String sourceCoordinate,
            String message,
            Map<String, Object> details,
            IssueStatus issueStatus,
            Instant createdAt) {}

    public record DuplicateReviewItem(
            long otherCandidateId,
            long otherSourceId,
            SourceKind otherSourceKind,
            CandidateState otherState,
            String relationType,
            String provisionalKey,
            boolean conflictingValues) {}

    public record CandidateDetail(
            CandidateSummary candidate,
            SourceSummary source,
            CandidateRevisionView currentRevision,
            List<ObservationView> observations,
            List<IssueView> issues,
            List<ConfirmationReceiptView> receipts,
            List<DuplicateReviewItem> duplicateReviews) {}

    public record ConfirmCommand(
            @NotNull @Positive Integer expectedRevision,
            @NotBlank @Size(max = 64) String previewDigest,
            List<@NotBlank @Size(max = 128) String> selectedPartitions,
            @NotBlank @Size(max = 100) String idempotencyKey,
            @NotNull @PositiveOrZero Long expectedVersion) {}

    public record PartitionOutcome(
            String partitionKey,
            ReceiptOutcome outcome,
            List<String> blockingIssueCodes,
            String message) {}

    public record ConfirmationReceiptView(
            long candidateId,
            int revisionNumber,
            String idempotencyKey,
            String previewDigest,
            int confirmedCount,
            int blockedCount,
            int skippedCount,
            Instant confirmedAt,
            List<PartitionOutcome> partitions) {}

    public record HoldCommand(
            @NotNull HoldAction action,
            @NotBlank @Size(max = 500) String reason,
            Instant holdUntil,
            @Positive Long holdId,
            @PositiveOrZero Long expectedVersion) {}

    public record EvidenceHoldView(
            long id,
            long sourceId,
            HoldStatus holdStatus,
            String reason,
            Instant holdUntil,
            long placedByUserId,
            Instant placedAt,
            Long releasedByUserId,
            Instant releasedAt,
            String releaseReason,
            long version) {}

    public record RetentionCleanupResult(
            boolean cleanupEnabled,
            int purgedSources,
            int expiredCandidates,
            int skippedHeldSources) {}
}
