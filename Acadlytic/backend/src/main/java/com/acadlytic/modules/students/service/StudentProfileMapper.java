package com.acadlytic.modules.students.service;

import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.students.dto.StudentDocumentResponse;
import com.acadlytic.modules.students.dto.StudentEnrollmentSummaryResponse;
import com.acadlytic.modules.students.dto.StudentLifecycleEventResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.StudentDocument;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleEvent;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import org.springframework.stereotype.Component;

@Component
public class StudentProfileMapper {

    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;

    public StudentProfileMapper(
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository) {
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.academicYearRepository = academicYearRepository;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
    }

    public StudentEnrollmentSummaryResponse toEnrollmentSummary(StudentEnrollment se) {
        Long collegeId = se.getCollegeId();
        Course course = courseRepository.findByIdAndCollegeId(se.getCourseId(), collegeId).orElse(null);
        Curriculum curr = curriculumRepository.findByIdAndCollegeId(se.getCurriculumId(), collegeId).orElse(null);
        AcademicYear ay = academicYearRepository.findByIdAndCollegeId(se.getAcademicYearId(), collegeId).orElse(null);
        CourseBatch batch = batchRepository.findByIdAndCollegeId(se.getBatchId(), collegeId).orElse(null);
        BatchSection section = se.getSectionId() != null
                ? sectionRepository.findByIdAndCollegeId(se.getSectionId(), collegeId).orElse(null)
                : null;

        return new StudentEnrollmentSummaryResponse(
                se.getId(),
                collegeId,
                se.getStudentId(),
                se.getCourseId(),
                course != null ? course.getCode() : "UNKNOWN",
                course != null ? course.getName() : "Unknown Course",
                se.getCurriculumId(),
                curr != null ? curr.getVersionNumber() : 0,
                curr != null ? curr.getVersionLabel() : "Unknown",
                se.getAcademicYearId(),
                ay != null ? ay.getCode() : "UNKNOWN",
                ay != null ? ay.getName() : "Unknown Academic Year",
                se.getBatchId(),
                batch != null ? batch.getCode() : "UNKNOWN",
                batch != null ? batch.getName() : "Unknown Batch",
                se.getSectionId(),
                section != null ? section.getCode() : null,
                section != null ? section.getName() : null,
                se.getHallTicketNumber(),
                se.getSectionRollNumber(),
                se.getAdmissionDate(),
                se.getStartingSemesterNumber(),
                se.getCurrentSemesterNumber(),
                se.getLifecycleStatus(),
                se.getVersion(),
                se.getCreatedAt(),
                se.getUpdatedAt()
        );
    }

    public StudentDocumentResponse toDocumentResponse(StudentDocument doc) {
        return new StudentDocumentResponse(
                doc.getId(),
                doc.getStudentId(),
                doc.getDocumentType(),
                doc.getOriginalFilename(),
                doc.getMimeType(),
                doc.getFileSizeBytes(),
                doc.getSha256Checksum(),
                doc.getCreatedAt()
        );
    }

    public StudentLifecycleEventResponse toLifecycleEventResponse(StudentLifecycleEvent evt) {
        return new StudentLifecycleEventResponse(
                evt.getId(),
                evt.getEnrollmentId(),
                evt.getEventType(),
                evt.getFromValue(),
                evt.getToValue(),
                evt.getReason(),
                evt.getActorUserId(),
                evt.getCreatedAt()
        );
    }
}
