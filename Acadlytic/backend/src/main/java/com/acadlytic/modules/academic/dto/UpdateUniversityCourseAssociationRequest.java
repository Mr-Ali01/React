package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateUniversityCourseAssociationRequest(
        @NotNull AcademicRecordStatus status,
        @Size(max = 32) String sourceCourseCode,
        Long defaultCentralCurriculumId,
        @NotNull Long expectedVersion
) {}
