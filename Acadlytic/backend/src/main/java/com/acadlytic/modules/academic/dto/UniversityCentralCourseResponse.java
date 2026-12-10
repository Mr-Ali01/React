package com.acadlytic.modules.academic.dto;

import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;

public record UniversityCentralCourseResponse(
        Long id,
        Long universityId,
        Long centralCourseId,
        String courseCode,
        String courseName,
        CourseDegreeType degreeType,
        String courseFamily,
        String variantName,
        Integer durationSemesters,
        String sourceCourseCode,
        AcademicRecordStatus status,
        Long defaultCentralCurriculumId,
        Long version
) {}
