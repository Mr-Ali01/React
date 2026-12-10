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
        Long version,
        boolean universityMapped,
        String mappedUniversityName
) {
    public CentralCourseResponse(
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
            Long version) {
        this(id, universityId, code, name, degreeType, courseFamily, variantName,
                offeringScope, durationSemesters, status, curriculumReady, adopted, version, false, null);
    }
}
