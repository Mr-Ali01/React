package com.acadlytic.modules.academic.dto;

import java.math.BigDecimal;

public record CentralElectiveGroupResponse(
        Long id,
        String code,
        String name,
        Integer minSelectCount,
        Integer maxSelectCount,
        BigDecimal requiredCredits
) {}
