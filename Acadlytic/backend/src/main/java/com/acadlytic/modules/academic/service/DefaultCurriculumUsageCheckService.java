package com.acadlytic.modules.academic.service;

import org.springframework.stereotype.Component;

/**
 * Phase 05 default implementation prior to Student Enrollment and Result Processing modules.
 */
@Component
public class DefaultCurriculumUsageCheckService implements CurriculumUsageCheckPort {

    @Override
    public boolean hasOperationalUsage(Long collegeId, Long curriculumId) {
        return false;
    }
}
