package com.acadlytic.modules.students.dto;

public record AcademicYearSummaryResponse(
        long totalCount,
        long activeCount,
        long closedCount,
        Long currentAcademicYearId,
        String currentAcademicYearCode,
        String currentAcademicYearName
) {
}
