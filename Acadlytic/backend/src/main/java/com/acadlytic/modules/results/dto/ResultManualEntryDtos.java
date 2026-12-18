package com.acadlytic.modules.results.dto;

import com.acadlytic.modules.results.dto.ResultGovernanceDtos.PolicyBinding;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.DecimalText;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.MetricCode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Mode;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.RequirementType;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.UnitType;
import com.acadlytic.modules.results.dto.ResultStagingDtos.CandidateDetail;
import com.acadlytic.modules.results.dto.ResultStagingDtos.ObservationScope;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ResultManualEntryDtos {
    private ResultManualEntryDtos() {}

    public enum FieldRequirement { REQUIRED, OPTIONAL, INAPPLICABLE }

    public record StudentEnrollmentOption(
            long enrollmentId,
            long studentId,
            String studentCode,
            String studentName,
            String hallTicketNumber,
            long courseId,
            long batchId,
            long curriculumId,
            long academicYearId,
            String lifecycleStatus,
            boolean hasHistoricalPlacement) {}

    public record ComponentFieldDef(
            String fieldPath,
            String componentCode,
            String label,
            String componentType,
            FieldRequirement requirement,
            DecimalText minMarks,
            DecimalText maxMarks,
            DecimalText passThreshold,
            boolean creditEligible) {}

    public record SubjectFieldDef(
            long curriculumSubjectId,
            String subjectCode,
            String subjectName,
            UnitType unitType,
            RequirementType requirementType,
            DecimalText assignedCredits,
            DecimalText subjectMaxMarks,
            DecimalText subjectPassingMarks,
            boolean coveredByRelease,
            FieldRequirement subjectMarksRequirement,
            FieldRequirement gradeRequirement,
            FieldRequirement gradePointsRequirement,
            FieldRequirement outcomeRequirement,
            FieldRequirement exceptionalStatusRequirement,
            List<ComponentFieldDef> components) {}

    public record AggregateFieldDef(
            String fieldPath,
            MetricCode metricCode,
            String label,
            FieldRequirement requirement) {}

    public record ManualFieldPlan(
            String resolutionStatus,
            Long enrollmentId,
            Long studentId,
            Long courseId,
            Long batchId,
            Long curriculumId,
            Long semesterId,
            Long academicYearId,
            Long examContextId,
            Long publicationReleaseId,
            String coverageKind,
            String declaredCoverage,
            PolicyBinding policyBinding,
            Mode policyMode,
            String dependencyToken,
            List<SubjectFieldDef> subjects,
            List<AggregateFieldDef> aggregates,
            List<String> allowedGradeCodes,
            List<String> allowedExceptionalStatusCodes,
            List<String> warnings) {}

    public record ManualObservationEntry(
            @Size(max = 128) String partitionKey,
            @NotNull ObservationScope scope,
            @Positive Long curriculumSubjectId,
            @Size(max = 64) String subjectCode,
            @Size(max = 64) String componentCode,
            MetricCode metricCode,
            @NotBlank @Size(max = 200) String fieldPath,
            @Size(max = 255) String rawValue,
            DecimalText maxMarks,
            DecimalText assignedCredits,
            DecimalText earnedCredits,
            DecimalText eligibleCredits,
            boolean explicitlyOmitted) {}

    public record ManualDraftCreateCommand(
            @Positive Long enrollmentId,
            @Positive Long examContextId,
            @Positive Long publicationReleaseId,
            @Size(max = 64) String sittingCode,
            @NotBlank @Size(max = 500) String evidenceReference,
            @Size(max = 1000) String declaredCoverage,
            @NotNull @Size(max = 200) List<@Valid @NotNull ManualObservationEntry> entries) {
        public ManualDraftCreateCommand {
            entries = entries == null ? List.of() : List.copyOf(entries);
        }
    }

    public record ManualDraftUpdateCommand(
            @NotNull @PositiveOrZero Long expectedVersion,
            @Positive Long enrollmentId,
            @Positive Long examContextId,
            @Positive Long publicationReleaseId,
            @Size(max = 64) String sittingCode,
            @Size(max = 500) String evidenceReference,
            @Size(max = 1000) String declaredCoverage,
            @NotNull @Size(max = 200) List<@Valid @NotNull ManualObservationEntry> entries) {
        public ManualDraftUpdateCommand {
            entries = entries == null ? List.of() : List.copyOf(entries);
        }
    }

    public record ManualDraftPreviewCommand(
            @NotNull @PositiveOrZero Long expectedVersion) {}

    public record ManualDraftResumeView(
            CandidateDetail candidateDetail,
            ManualFieldPlan fieldPlan,
            boolean dependencyChanged,
            List<String> resumeWarnings) {}
}
