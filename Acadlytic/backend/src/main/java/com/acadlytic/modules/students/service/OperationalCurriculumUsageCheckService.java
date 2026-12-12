package com.acadlytic.modules.students.service;

import com.acadlytic.modules.academic.service.CurriculumUsageCheckPort;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

/**
 * Live Module 6.2 implementation of {@link CurriculumUsageCheckPort}.
 * Returns true if any Course Batch or Student Enrollment references the
 * given (collegeId, curriculumId), preventing reopening of in-use curricula.
 */
@Service
@Primary
public class OperationalCurriculumUsageCheckService implements CurriculumUsageCheckPort {

    private final CourseBatchRepository courseBatchRepository;

    public OperationalCurriculumUsageCheckService(CourseBatchRepository courseBatchRepository) {
        this.courseBatchRepository = courseBatchRepository;
    }

    @Override
    public boolean hasOperationalUsage(Long collegeId, Long curriculumId) {
        if (collegeId == null || curriculumId == null) {
            return false;
        }
        return courseBatchRepository.hasCurriculumOperationalUsage(collegeId, curriculumId);
    }
}
