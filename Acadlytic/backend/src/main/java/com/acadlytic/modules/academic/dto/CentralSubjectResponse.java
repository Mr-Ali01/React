package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;

public record CentralSubjectResponse(
        Long id,
        Long universityId,
        String officialCode,
        String officialName,
        String contextKey,
        AcademicUnitType defaultUnitType,
        AcademicRecordStatus status,
        Long version
) {}
