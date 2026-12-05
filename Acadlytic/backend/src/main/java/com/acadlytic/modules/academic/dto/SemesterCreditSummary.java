package com.acadlytic.modules.academic.dto;

import java.math.BigDecimal;

public record SemesterCreditSummary(
        BigDecimal coreCredits,
        BigDecimal requiredElectiveCredits,
        BigDecimal availableElectiveCredits,
        BigDecimal totalRequiredCredits
) {
}
