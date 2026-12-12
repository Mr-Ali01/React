package com.acadlytic.modules.students.dto;

import java.util.List;

public record BulkPromotionExecuteResponse(
        int totalRequested,
        int succeededCount,
        int skippedCount,
        int failedCount,
        List<ItemResult> results
) {
    public record ItemResult(
            Long enrollmentId,
            String studentCode,
            String fullName,
            String outcome,
            String errorCode,
            String errorMessage,
            Integer newSemesterNumber
    ) {
    }
}
