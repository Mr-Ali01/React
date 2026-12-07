package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.DeviationAuthorizationStatus;
import com.acadlytic.modules.academic.entity.DeviationTargetField;

import java.time.Instant;

public record DeviationAuthorizationResponse(
        Long id,
        Long collegeId,
        Long curriculumId,
        Long curriculumSubjectId,
        DeviationTargetField targetField,
        String authorizedValue,
        String reason,
        String provenanceRef,
        Long authorizedByUserId,
        Instant authorizedAt,
        Instant consumedAt,
        DeviationAuthorizationStatus status
) {}
