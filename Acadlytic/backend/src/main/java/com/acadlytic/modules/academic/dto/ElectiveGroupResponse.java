package com.acadlytic.modules.academic.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record ElectiveGroupResponse(
        Long id,
        Long semesterId,
        String code,
        String name,
        Integer minSelectCount,
        Integer maxSelectCount,
        BigDecimal requiredCredits,
        Long version,
        Instant createdAt,
        Instant updatedAt
) {
}
