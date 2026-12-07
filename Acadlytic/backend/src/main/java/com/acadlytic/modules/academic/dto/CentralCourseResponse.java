package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CentralCourseOfferingScope;
import com.acadlytic.modules.academic.entity.CourseDegreeType;

public record CentralCourseResponse(
        Long id,
        Long universityId,
        String code,
        String name,
        CourseDegreeType degreeType,
        String courseFamily,
        String variantName,
        CentralCourseOfferingScope offeringScope,
        Integer durationSemesters,
        AcademicRecordStatus status,
        boolean curriculumReady,
        boolean adopted,
        Long version
) {}
