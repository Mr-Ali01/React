package com.acadlytic.modules.students.dto;

public record LifecycleSummaryResponse(
        long admittedCount,
        long activeCount,
        long onHoldCount,
        long discontinuedCount,
        long transferredCount,
        long completedCount
) {
}
