package com.acadlytic.modules.academic.dto;

import java.math.BigDecimal;

public record CurriculumCreditSummary(
        BigDecimal totalCoreCredits,
        BigDecimal totalRequiredElectiveCredits,
        BigDecimal totalAvailableElectiveCredits,
        BigDecimal totalRequiredCredits
) {
}
