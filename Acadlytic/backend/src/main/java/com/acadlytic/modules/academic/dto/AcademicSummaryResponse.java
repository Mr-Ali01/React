package com.acadlytic.modules.academic.dto;

public record AcademicSummaryResponse(
        long activeCoursesCount,
        long draftCurriculaCount,
        long publishedCurriculaCount,
        long activeSubjectsCount,
        boolean universityReconciled,
        boolean manualSubjectCreationAllowed,
        String manualSubjectCreationBlockedReason
) {
}
