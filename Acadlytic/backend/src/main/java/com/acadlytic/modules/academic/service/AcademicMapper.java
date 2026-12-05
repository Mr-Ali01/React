package com.acadlytic.modules.academic.service;

import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CourseSummaryResponse;
import com.acadlytic.modules.academic.dto.CurriculumCreditSummary;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.ElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.entity.CurriculumSubject;
import com.acadlytic.modules.academic.entity.ElectiveGroup;
import com.acadlytic.modules.academic.entity.Semester;
import com.acadlytic.modules.academic.entity.Subject;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AcademicMapper {

    public CourseSummaryResponse toCourseSummary(Course c) {
        return new CourseSummaryResponse(
                c.getId(),
                c.getCode(),
                c.getName(),
                c.getDegreeType(),
                c.getDurationSemesters(),
                c.getStatus(),
                c.getVersion(),
                c.getCreatedAt(),
                c.getUpdatedAt());
    }

    public CourseDetailResponse toCourseDetail(Course c, List<Curriculum> curricula) {
        return new CourseDetailResponse(
                c.getId(),
                c.getCode(),
                c.getName(),
                c.getDegreeType(),
                c.getDurationSemesters(),
                c.getStatus(),
                c.getVersion(),
                c.getCreatedAt(),
                c.getUpdatedAt(),
                curricula.stream().map(this::toCurriculumSummary).toList());
    }

    public CurriculumSummaryResponse toCurriculumSummary(Curriculum cur) {
        return new CurriculumSummaryResponse(
                cur.getId(),
                cur.getCourseId(),
                cur.getVersionNumber(),
                cur.getVersionLabel(),
                cur.getSnapshotCourseCode(),
                cur.getSnapshotCourseName(),
                cur.getSnapshotDegreeType(),
                cur.getDurationSemesters(),
                cur.getStatus(),
                cur.getClonedFromCurriculumId(),
                cur.getPublishedAt(),
                cur.getArchivedAt(),
                cur.getVersion(),
                cur.getCreatedAt(),
                cur.getUpdatedAt());
    }

    public SubjectResponse toSubjectResponse(Subject s) {
        return new SubjectResponse(
                s.getId(),
                s.getCode(),
                s.getName(),
                s.getDefaultUnitType(),
                s.getStatus(),
                s.getVersion(),
                s.getCreatedAt(),
                s.getUpdatedAt());
    }

    public ElectiveGroupResponse toElectiveGroupResponse(ElectiveGroup eg) {
        return new ElectiveGroupResponse(
                eg.getId(),
                eg.getSemesterId(),
                eg.getCode(),
                eg.getName(),
                eg.getMinSelectCount(),
                eg.getMaxSelectCount(),
                eg.getRequiredCredits(),
                eg.getVersion(),
                eg.getCreatedAt(),
                eg.getUpdatedAt());
    }

    public CurriculumSubjectResponse toCurriculumSubjectResponse(CurriculumSubject cs) {
        return new CurriculumSubjectResponse(
                cs.getId(),
                cs.getSemesterId(),
                cs.getSubjectId(),
                cs.getElectiveGroupId(),
                cs.getAssignmentCode(),
                cs.getSnapshotSubjectCode(),
                cs.getSnapshotSubjectName(),
                cs.getEffectiveCode(),
                cs.getUnitType(),
                cs.getRequirementType(),
                cs.getCredits(),
                cs.getMaxMarks(),
                cs.getPassingMarks(),
                cs.getDisplayOrder(),
                cs.getVersion(),
                cs.getCreatedAt(),
                cs.getUpdatedAt());
    }

    public CurriculumDetailResponse toCurriculumDetail(
            Curriculum cur,
            List<SemesterDetailResponse> semesters,
            CurriculumCreditSummary creditSummary) {
        return new CurriculumDetailResponse(
                cur.getId(),
                cur.getCourseId(),
                cur.getVersionNumber(),
                cur.getVersionLabel(),
                cur.getSnapshotCourseCode(),
                cur.getSnapshotCourseName(),
                cur.getSnapshotDegreeType(),
                cur.getDurationSemesters(),
                cur.getStatus(),
                cur.getClonedFromCurriculumId(),
                cur.getPublishedAt(),
                cur.getArchivedAt(),
                cur.getVersion(),
                cur.getCreatedAt(),
                cur.getUpdatedAt(),
                semesters,
                creditSummary);
    }
}
