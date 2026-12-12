package com.acadlytic.modules.students.dto;

import java.util.List;

public record BulkPromotionPreviewResponse(
        Long courseId,
        String courseCode,
        Long batchId,
        String batchCode,
        int fromSemesterNumber,
        Integer toSemesterNumber,
        Long targetAcademicYearId,
        String targetAcademicYearCode,
        int totalEvaluated,
        int eligibleCount,
        int ineligibleCount,
        List<BulkPromotionCandidateResponse> candidates
) {
}
