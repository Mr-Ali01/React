package com.acadlytic.modules.academic.entity;

public enum CentralCourseOfferingScope {
    AFFILIATED_COLLEGE,
    CAMPUS_ONLY,
    AUTONOMOUS,
    ALL;

    public boolean isCollegeAdoptable() {
        return this == AFFILIATED_COLLEGE || this == ALL;
    }
}
