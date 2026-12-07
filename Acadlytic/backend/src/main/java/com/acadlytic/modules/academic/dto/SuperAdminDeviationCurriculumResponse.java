package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.CurriculumStatus;

public record SuperAdminDeviationCurriculumResponse(
        Long curriculumId,
        Long courseId,
        String courseCode,
        String courseName,
        Integer versionNumber,
        String versionLabel,
        CurriculumStatus status,
        Long version,
        Long sourceCentralCurriculumId,
        String sourceSchemeLabel
) {}
