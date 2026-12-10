package com.acadlytic.modules.academic.service;

import com.acadlytic.modules.academic.dto.AcademicSummaryResponse;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.repository.SubjectRepository;
import com.acadlytic.modules.colleges.entity.College;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AcademicSummaryService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final SubjectRepository subjectRepository;

    public AcademicSummaryService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            SubjectRepository subjectRepository) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.subjectRepository = subjectRepository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AcademicSummaryResponse getSummary() {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();
        boolean universityReconciled = college.getUniversityId() != null;
        boolean manualSubjectCreationAllowed =
                courseRepository.countByCollegeIdAndStatus(collegeId, AcademicRecordStatus.ACTIVE) > 0
                        || courseRepository.existsByCollegeIdAndCentralCourseIdIsNotNull(collegeId);
        String blockedReason = manualSubjectCreationAllowed
                ? null
                : "COLLEGE_COURSE_ADOPTION_REQUIRED";
        return new AcademicSummaryResponse(
                courseRepository.countByCollegeIdAndStatus(collegeId, AcademicRecordStatus.ACTIVE),
                curriculumRepository.countByCollegeIdAndStatus(collegeId, CurriculumStatus.DRAFT),
                curriculumRepository.countByCollegeIdAndStatus(collegeId, CurriculumStatus.PUBLISHED),
                subjectRepository.countByCollegeIdAndStatus(collegeId, AcademicRecordStatus.ACTIVE),
                universityReconciled,
                manualSubjectCreationAllowed,
                blockedReason);
    }
}
