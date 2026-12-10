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
import com.acadlytic.modules.academic.entity.Subject;
import com.acadlytic.modules.academic.entity.University;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AcademicMapper {

    public CourseSummaryResponse toCourseSummary(Course c) {
        return toCourseSummary(c, null);
    }

    public CourseSummaryResponse toCourseSummary(Course c, University sourceUniversity) {
        return new CourseSummaryResponse(
                c.getId(),
                c.getCode(),
                c.getName(),
                c.getDegreeType(),
                c.getDurationSemesters(),
                c.getStatus(),
                c.getCentralCourseId(),
                c.getSourceUniversityId(),
                sourceUniversity != null ? sourceUniversity.getCode() : null,
                sourceUniversity != null ? sourceUniversity.getName() : null,
                c.getAdoptedAt(),
                c.getVersion(),
                c.getCreatedAt(),
                c.getUpdatedAt());
    }

    public CourseDetailResponse toCourseDetail(Course c, List<Curriculum> curricula) {
        return toCourseDetail(c, null, curricula);
    }

    public CourseDetailResponse toCourseDetail(
            Course c, University sourceUniversity, List<Curriculum> curricula) {
        return new CourseDetailResponse(
                c.getId(),
                c.getCode(),
                c.getName(),
                c.getDegreeType(),
                c.getDurationSemesters(),
                c.getStatus(),
                c.getCentralCourseId(),
                c.getSourceUniversityId(),
                sourceUniversity != null ? sourceUniversity.getCode() : null,
                sourceUniversity != null ? sourceUniversity.getName() : null,
                c.getAdoptedAt(),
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
                cur.getSourceCentralCurriculumId(),
                cur.getSourceSchemeLabel(),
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
                s.getCentralSubjectId(),
                s.getOfficialSubjectCode(),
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
        return toCurriculumSubjectResponse(cs, null);
    }

    public CurriculumSubjectResponse toCurriculumSubjectResponse(
            CurriculumSubject cs, Long centralSubjectId) {
        return new CurriculumSubjectResponse(
                cs.getId(),
                cs.getSemesterId(),
                cs.getSubjectId(),
                cs.getElectiveGroupId(),
                cs.getAssignmentCode(),
                cs.getAssignmentName(),
                cs.getSnapshotSubjectCode(),
                cs.getSnapshotSubjectName(),
                cs.getEffectiveCode(),
                cs.getEffectiveName(),
                cs.getUnitType(),
                cs.getRequirementType(),
                cs.getCredits(),
                cs.getMaxMarks(),
                cs.getPassingMarks(),
                cs.getDisplayOrder(),
                cs.getSourceCentralCsId(),
                centralSubjectId,
                cs.getOfficialSubjectCode(),
                cs.getOfficialSubjectName(),
                cs.getOfficialCredits(),
                cs.getOfficialMaxMarks(),
                cs.getOfficialPassingMarks(),
                Boolean.TRUE.equals(cs.getIsMandatoryOfficial()),
                cs.getCustomizationOrigin(),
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
                cur.getSourceCentralCurriculumId(),
                cur.getSourceSchemeLabel(),
                cur.getPublishedAt(),
                cur.getArchivedAt(),
                cur.getVersion(),
                cur.getCreatedAt(),
                cur.getUpdatedAt(),
                semesters,
                creditSummary);
    }
}
