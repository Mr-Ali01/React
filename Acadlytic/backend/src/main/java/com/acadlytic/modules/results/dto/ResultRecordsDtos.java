package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultProcessingDtos.*;
import com.acadlytic.modules.results.repository.ResultProcessingFoundationRepository.RevisionSourcePartitionRow;

import java.time.Instant;
import java.util.List;

/**
 * Stage 9.7-A BE-97-04–07 — Read-Only Authoritative Result Records DTOs.
 */
public final class ResultRecordsDtos {
    private ResultRecordsDtos() {}

    public record MetricValueView(MetricCode metricCode, DecimalText value) {}

    public record StudentResultDirectoryRowView(
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            long courseId,
            String courseCode,
            String courseName,
            long batchId,
            String batchCode,
            long curriculumId,
            int processedSemesterCount,
            int latestSemesterNumber,
            FinalityState latestFinalityState,
            boolean hasPendingDiscrepancy,
            List<MetricValueView> metrics) {}

    public record ProcessedSemesterTabView(
            long semesterId,
            int semesterNumber,
            String semesterName,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            CoverageCompleteness coverageCompleteness,
            long policyVersionId,
            String policyName,
            Mode processingMode) {}

    public record RecordSubjectOutcomeView(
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
            List<DiscrepancyComponentDetailView> components) {}

    public record RecordAggregateMetricView(
            MetricCode metricCode,
            DecimalText officialValue,
            DecimalText calculatedValue,
            DecimalText effectiveValue,
            CoverageCompleteness coverageCompleteness,
            FinalityState finalityState) {}

    public record RevisionLineageView(
            long attemptId,
            long examContextId,
            String sessionCode,
            ExamKind examKind,
            long revisionId,
            int revisionNumber,
            Long predecessorRevisionId,
            Long recalculationRunId,
            String publicationReleaseCode,
            CoverageKind coverageKind,
            Instant createdAt) {}

    public record StudentSemesterDetailView(
            long semesterId,
            int semesterNumber,
            String semesterName,
            List<RecordSubjectOutcomeView> subjects,
            List<RecordAggregateMetricView> semesterMetrics,
            List<RecordAggregateMetricView> cumulativeMetrics,
            RevisionLineageView revisionLineage) {}

    public record StudentResultDetailView(
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            long courseId,
            String courseCode,
            String courseName,
            long batchId,
            String batchCode,
            long curriculumId,
            String curriculumVersionLabel,
            List<ProcessedSemesterTabView> semesters,
            StudentSemesterDetailView selectedSemester) {}

    public record SemesterResultDirectoryRowView(
            long attemptId,
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            String courseCode,
            String batchCode,
            long semesterId,
            int semesterNumber,
            long examContextId,
            String sessionCode,
            ExamKind examKind,
            String publicationReleaseCode,
            CoverageKind coverageKind,
            long revisionId,
            int revisionNumber,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            List<MetricValueView> metrics) {}

    public record AttemptRevisionHistoryItemView(
            long revisionId,
            int revisionNumber,
            Long predecessorRevisionId,
            Long recalculationRunId,
            long policyVersionId,
            String policyName,
            Mode processingMode,
            CoverageKind coverageKind,
            FinalityState finalityState,
            DiscrepancyState discrepancyState,
            String reason,
            Instant createdAt,
            List<RevisionSourcePartitionRow> sourcePartitions) {}

    public record EffectiveContributionSummaryView(
            long canonicalCurriculumSubjectId,
            String subjectCode,
            long activeAttemptId,
            long activeRevisionId,
            AttemptSelectionRule selectionRule,
            String selectionEvidenceJson) {}

    public record AttemptHistoryItemView(
            long attemptId,
            long semesterId,
            int semesterNumber,
            long examContextId,
            String sessionCode,
            ExamKind examKind,
            int attemptNumber,
            Long effectiveRevisionId,
            List<AttemptRevisionHistoryItemView> revisions) {}

    public record StudentAttemptHistoryView(
            long enrollmentId,
            long studentId,
            String hallTicketNumber,
            String studentCode,
            String fullName,
            List<AttemptHistoryItemView> attempts,
            List<EffectiveContributionSummaryView> effectiveContributions) {}
}
