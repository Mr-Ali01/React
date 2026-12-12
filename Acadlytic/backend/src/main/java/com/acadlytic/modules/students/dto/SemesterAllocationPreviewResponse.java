package com.acadlytic.modules.students.dto;

import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CurriculumRequirementType;

import java.math.BigDecimal;
import java.util.List;

public record SemesterAllocationPreviewResponse(
        Long batchId,
        String batchCode,
        Long curriculumId,
        int curriculumVersionNumber,
        String curriculumVersionLabel,
        Long semesterId,
        int semesterNumber,
        String semesterName,
        List<PreviewSubjectItem> mandatorySubjects,
        List<PreviewElectiveGroup> electiveGroups
) {
    public record PreviewSubjectItem(
            Long curriculumSubjectId,
            String effectiveCode,
            String effectiveName,
            AcademicUnitType unitType,
            CurriculumRequirementType requirementType,
            BigDecimal credits,
            BigDecimal maxMarks,
            BigDecimal passingMarks,
            Long electiveGroupId
    ) {
    }

    public record PreviewElectiveGroup(
            Long electiveGroupId,
            String code,
            String name,
            int minSelectCount,
            int maxSelectCount,
            BigDecimal requiredCredits,
            List<PreviewSubjectItem> options
    ) {
    }
}
