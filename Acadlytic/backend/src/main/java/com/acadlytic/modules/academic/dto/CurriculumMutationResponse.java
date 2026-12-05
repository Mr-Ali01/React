package com.acadlytic.modules.academic.dto;

public record CurriculumMutationResponse<T>(
        Long curriculumId,
        Long curriculumVersion,
        T data,
        CurriculumCreditSummary creditSummary
) {
}
