package com.acadlytic.modules.colleges.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record SubmitApplicationRequest(
        @Min(value = 0, message = "Expected draft version must be non-negative.")
        Long expectedDraftVersion,

        Map<Long, @Size(max = 1000, message = "Clarification explanation must not exceed 1000 characters.") String> correctionExplanations
) {
    public SubmitApplicationRequest(Map<Long, String> correctionExplanations) {
        this(null, correctionExplanations);
    }
}
