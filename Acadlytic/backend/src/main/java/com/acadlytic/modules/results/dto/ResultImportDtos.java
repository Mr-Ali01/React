package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ConfirmationReceiptView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ResultImportDtos {
    private ResultImportDtos() {}

    public enum ImportFileFormat { XLSX, CSV }
    public enum LayoutKind { LONG, WIDE }
    public enum JobStatus { UPLOADED, PREVIEWED, PARTIALLY_CONFIRMED, CONFIRMED, DISCARDED, FAILED }
    public enum ProfileStatus { ACTIVE, ARCHIVED }

    public enum MappingTarget {
        STUDENT_ID,
        HALL_TICKET,
        EXTERNAL_IDENTIFIER,
        COURSE_CODE,
        BATCH_CODE,
        SEMESTER_NUMBER,
        EXAM_CONTEXT_ID,
        PUBLICATION_RELEASE_ID,
        SITTING_CODE,
        SUBJECT_CODE,
        SUBJECT_NAME,
        UNIT_TYPE,
        COMPONENT_CODE,
        MARKS,
        MAX_MARKS,
        GRADE,
        GRADE_POINTS,
        AGGREGATE_METRIC,
        ASSIGNED_CREDITS,
        EARNED_CREDITS,
        ELIGIBLE_CREDITS,
        ACADEMIC_OUTCOME,
        EXCEPTIONAL_STATUS,
        IGNORE
    }

    public record SheetInfo(String name, int index, boolean hidden, int rowCountEstimate) {}

    public record SampleCell(String rawToken, String cellType, boolean potentialLeadingZeroLoss) {}

    public record InspectionResult(
            ImportFileFormat format,
            String fileDigest,
            long fileSizeBytes,
            List<SheetInfo> sheets,
            List<List<String>> sampleHeaders,
            List<List<SampleCell>> sampleRows,
            List<String> diagnostics,
            long parseDurationMs,
            long visitedCells,
            long expandedBytes) {}

    public record ColumnMapping(
            @NotBlank @Size(max = 256) String headerPath,
            Integer columnIndex,
            @NotNull MappingTarget target,
            @Size(max = 64) String subjectCode,
            UnitType unitType,
            @Size(max = 64) String componentCode,
            MetricCode metricCode,
            @Size(max = 64) String externalNamespace,
            @Positive Long examContextId,
            @Positive Long publicationReleaseId) {
        public ColumnMapping(
                String headerPath, Integer columnIndex, MappingTarget target, String subjectCode,
                UnitType unitType, String componentCode, MetricCode metricCode, String externalNamespace) {
            this(headerPath, columnIndex, target, subjectCode, unitType, componentCode, metricCode,
                    externalNamespace, null, null);
        }
    }

    public record MappingConfig(
            @NotNull LayoutKind layoutKind,
            @Size(max = 4) List<@NotBlank @Size(max = 128) String> selectedSheets,
            @Min(1) @Max(3) int headerRowCount,
            @Min(1) int headerStartRow,
            Long defaultExamContextId,
            Long defaultPublicationReleaseId,
            @Size(max = 64) String defaultSittingCode,
            @Size(max = 64) String defaultExternalNamespace,
            @NotNull @Size(max = 256) List<@Valid @NotNull ColumnMapping> columns) {
        public MappingConfig {
            selectedSheets = selectedSheets == null ? List.of() : List.copyOf(selectedSheets);
            columns = columns == null ? List.of() : List.copyOf(columns);
        }
    }

    public record PreviewCommand(
            @NotNull @PositiveOrZero Long expectedJobVersion,
            @Positive Long mappingProfileVersionId,
            @Valid MappingConfig mapping) {}

    public record ProfileCreateCommand(
            @NotBlank @Size(max = 64) String code,
            @NotBlank @Size(max = 200) String name,
            @NotNull LayoutKind layoutKind,
            @NotNull ImportFileFormat fileFormat,
            @Positive Long courseId,
            @Positive Long authorityScopeId,
            List<@Size(max = 256) String> headerPaths,
            @NotNull @Valid MappingConfig config) {}

    public record ProfileVersionCommand(
            @NotNull @PositiveOrZero Long expectedVersion,
            List<@Size(max = 256) String> headerPaths,
            @NotNull @Valid MappingConfig config) {}

    public record ProfileVersionView(
            long id,
            long profileId,
            int versionNumber,
            String headerSignature,
            String mappingDigest,
            MappingConfig config,
            Instant createdAt) {}

    public record ProfileSummary(
            long id,
            String code,
            String name,
            LayoutKind layoutKind,
            ImportFileFormat fileFormat,
            Long courseId,
            Long authorityScopeId,
            ProfileStatus status,
            int currentVersion,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record ProfileDetail(
            ProfileSummary profile,
            ProfileVersionView latestVersion) {}

    public record ReimportDiffItem(
            String provisionalKey,
            String scopeKey,
            String status,
            String previousValue,
            String currentValue,
            boolean previousConfirmed) {}

    public record ReimportComparison(
            long previousJobId,
            int unchangedCount,
            int changedCount,
            int addedCount,
            int omittedCount,
            int conflictingWithConfirmedCount,
            List<ReimportDiffItem> items) {}

    public record ImportPreviewSummary(
            long jobId,
            int jobRevision,
            JobStatus jobStatus,
            long sourceId,
            String fileDigest,
            int sourceRows,
            int distinctStudents,
            int distinctEnrollments,
            int totalObservations,
            int totalPartitions,
            int eligiblePartitions,
            int blockedPartitions,
            int warningCount,
            int unresolvedIdentifierCount,
            int unresolvedMappingCount,
            int duplicateCount,
            int conflictCount,
            String mappingDigest,
            String headerSignature,
            Long mappingProfileVersionId,
            List<Long> candidateIds,
            List<String> diagnostics,
            ReimportComparison reimportComparison) {}

    public record ImportJobSummary(
            long id,
            long sourceId,
            Long previousJobId,
            ImportFileFormat fileFormat,
            JobStatus jobStatus,
            int jobRevision,
            Long mappingProfileVersionId,
            String oneTimeMappingDigest,
            LayoutKind layoutKind,
            Instant createdAt,
            Instant updatedAt,
            long version) {}

    public record ImportJobDetail(
            ImportJobSummary job,
            InspectionResult inspection,
            MappingConfig mapping,
            ImportPreviewSummary previewSummary) {}

    public record CandidatePartitionSelection(
            @Positive long candidateId,
            @Positive int expectedRevision,
            @PositiveOrZero long expectedVersion,
            @NotBlank @Size(max = 64) String previewDigest,
            List<@NotBlank @Size(max = 128) String> selectedPartitions) {}

    public record ImportConfirmCommand(
            @NotNull @PositiveOrZero Long expectedJobVersion,
            @NotBlank @Size(max = 100) String idempotencyKey,
            List<@Valid @NotNull CandidatePartitionSelection> selections) {}

    public record ImportConfirmationResult(
            long jobId,
            JobStatus jobStatus,
            int confirmedCandidates,
            int confirmedPartitions,
            int blockedPartitions,
            int skippedPartitions,
            List<ConfirmationReceiptView> receipts) {}
}
