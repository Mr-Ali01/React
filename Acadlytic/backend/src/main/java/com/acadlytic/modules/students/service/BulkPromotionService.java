package com.acadlytic.modules.students.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.entity.Course;
import com.acadlytic.modules.academic.entity.Curriculum;
import com.acadlytic.modules.academic.repository.CourseRepository;
import com.acadlytic.modules.academic.repository.CurriculumRepository;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.auth.entity.AuditEventType;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.students.dto.BulkPromotionCandidateResponse;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteRequest;
import com.acadlytic.modules.students.dto.BulkPromotionExecuteResponse;
import com.acadlytic.modules.students.dto.BulkPromotionPreviewResponse;
import com.acadlytic.modules.students.dto.PromoteSemesterRequest;
import com.acadlytic.modules.students.dto.PromoteSemesterResponse;
import com.acadlytic.modules.students.entity.AcademicYear;
import com.acadlytic.modules.students.entity.AcademicYearStatus;
import com.acadlytic.modules.students.entity.BatchSection;
import com.acadlytic.modules.students.entity.CourseBatch;
import com.acadlytic.modules.students.entity.SemesterEnrollmentStatus;
import com.acadlytic.modules.students.entity.Student;
import com.acadlytic.modules.students.entity.StudentEnrollment;
import com.acadlytic.modules.students.entity.StudentLifecycleStatus;
import com.acadlytic.modules.students.entity.StudentSemesterEnrollment;
import com.acadlytic.modules.students.repository.AcademicYearRepository;
import com.acadlytic.modules.students.repository.BatchSectionRepository;
import com.acadlytic.modules.students.repository.CourseBatchRepository;
import com.acadlytic.modules.students.repository.StudentEnrollmentRepository;
import com.acadlytic.modules.students.repository.StudentRepository;
import com.acadlytic.modules.students.repository.StudentSemesterEnrollmentRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BulkPromotionService {

    private final AcademicTenantSupport tenantSupport;
    private final CourseRepository courseRepository;
    private final CurriculumRepository curriculumRepository;
    private final AcademicYearRepository academicYearRepository;
    private final CourseBatchRepository batchRepository;
    private final BatchSectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final StudentEnrollmentRepository enrollmentRepository;
    private final StudentSemesterEnrollmentRepository semesterEnrollmentRepository;
    private final SemesterPromotionService promotionService;

    public BulkPromotionService(
            AcademicTenantSupport tenantSupport,
            CourseRepository courseRepository,
            CurriculumRepository curriculumRepository,
            AcademicYearRepository academicYearRepository,
            CourseBatchRepository batchRepository,
            BatchSectionRepository sectionRepository,
            StudentRepository studentRepository,
            StudentEnrollmentRepository enrollmentRepository,
            StudentSemesterEnrollmentRepository semesterEnrollmentRepository,
            SemesterPromotionService promotionService) {
        this.tenantSupport = tenantSupport;
        this.courseRepository = courseRepository;
        this.curriculumRepository = curriculumRepository;
        this.academicYearRepository = academicYearRepository;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.semesterEnrollmentRepository = semesterEnrollmentRepository;
        this.promotionService = promotionService;
    }

    @Transactional(readOnly = true)
    public BulkPromotionPreviewResponse previewBulkPromotion(
            Long courseId,
            Long batchId,
            int fromSemesterNumber,
            Long sectionId,
            Long targetAcademicYearId) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        Course course = courseRepository.findByIdAndCollegeId(courseId, collegeId)
                .orElseThrow(() -> new AppException("COURSE_NOT_FOUND", "Course not found.", HttpStatus.NOT_FOUND));
        CourseBatch batch = batchRepository.findByIdAndCollegeId(batchId, collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));
        if (!batch.getCourseId().equals(course.getId())) {
            throw new AppException("BATCH_COURSE_MISMATCH",
                    "Selected batch does not belong to the selected course.", HttpStatus.BAD_REQUEST);
        }
        Curriculum curriculum = curriculumRepository.findByIdAndCollegeId(batch.getCurriculumId(), collegeId)
                .orElseThrow(() -> new AppException("CURRICULUM_NOT_FOUND",
                        "Pinned curriculum not found.", HttpStatus.NOT_FOUND));
        AcademicYear targetAy = academicYearRepository.findByIdAndCollegeId(targetAcademicYearId, collegeId)
                .orElseThrow(() -> new AppException("ACADEMIC_YEAR_NOT_FOUND",
                        "Target academic year not found.", HttpStatus.NOT_FOUND));

        if (sectionId != null) {
            BatchSection sec = sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
                    .orElseThrow(() -> new AppException("SECTION_NOT_FOUND", "Section not found.", HttpStatus.NOT_FOUND));
            if (!sec.getBatchId().equals(batch.getId())) {
                throw new AppException("SECTION_BATCH_MISMATCH",
                        "Selected section does not belong to the selected batch.", HttpStatus.BAD_REQUEST);
            }
        }

        Integer toSem = fromSemesterNumber < curriculum.getDurationSemesters() ? fromSemesterNumber + 1 : null;
        List<StudentEnrollment> enrollments = enrollmentRepository
                .findByCollegeIdAndBatchIdAndCurrentSemesterNumberOrderByIdAsc(collegeId, batchId, fromSemesterNumber);
        if (sectionId != null) {
            enrollments = enrollments.stream()
                    .filter(e -> sectionId.equals(e.getSectionId()))
                    .toList();
        }

        Map<Long, String> sectionCodes = new HashMap<>();
        sectionRepository.findByBatchIdAndCollegeIdOrderByCodeAsc(batchId, collegeId)
                .forEach(s -> sectionCodes.put(s.getId(), s.getCode()));

        List<BulkPromotionCandidateResponse> candidates = new ArrayList<>();
        int eligibleCount = 0;
        int ineligibleCount = 0;

        for (StudentEnrollment enr : enrollments) {
            Student student = studentRepository.findByIdAndCollegeId(enr.getStudentId(), collegeId).orElse(null);
            String studentCode = student != null ? student.getStudentCode() : null;
            String fullName = student != null ? student.getFullName() : "Unknown";
            String secCode = enr.getSectionId() != null ? sectionCodes.get(enr.getSectionId()) : null;

            String ineligCode = null;
            String ineligReason = null;

            if (enr.getLifecycleStatus() != StudentLifecycleStatus.ACTIVE) {
                ineligCode = "LIFECYCLE_" + enr.getLifecycleStatus().name();
                ineligReason = "Enrollment lifecycle status is " + enr.getLifecycleStatus() + " (must be ACTIVE).";
            } else if (toSem == null) {
                ineligCode = "FINAL_SEMESTER_REACHED";
                ineligReason = "Already in final curriculum semester (" + fromSemesterNumber + ").";
            } else if (targetAy.getStatus() != AcademicYearStatus.ACTIVE) {
                ineligCode = "ACADEMIC_YEAR_CLOSED";
                ineligReason = "Target academic year '" + targetAy.getCode() + "' is closed.";
            } else {
                StudentSemesterEnrollment curSse = semesterEnrollmentRepository
                        .findByCollegeIdAndEnrollmentIdAndSemesterNumber(collegeId, enr.getId(), fromSemesterNumber)
                        .orElse(null);
                if (curSse == null || curSse.getStatus() != SemesterEnrollmentStatus.ACTIVE) {
                    ineligCode = "CURRENT_SEMESTER_NOT_ACTIVE";
                    ineligReason = "Current semester enrollment record is not ACTIVE.";
                } else if (semesterEnrollmentRepository
                        .findByCollegeIdAndEnrollmentIdAndSemesterNumber(collegeId, enr.getId(), toSem)
                        .isPresent()) {
                    ineligCode = "DUPLICATE_SEMESTER_PROMOTION";
                    ineligReason = "Semester " + toSem + " enrollment already exists.";
                }
            }

            boolean eligible = ineligCode == null;
            if (eligible) eligibleCount++;
            else ineligibleCount++;

            candidates.add(new BulkPromotionCandidateResponse(
                    enr.getId(),
                    enr.getStudentId(),
                    studentCode,
                    enr.getHallTicketNumber(),
                    fullName,
                    secCode,
                    enr.getCurrentSemesterNumber(),
                    toSem,
                    enr.getLifecycleStatus(),
                    enr.getVersion(),
                    eligible,
                    ineligCode,
                    ineligReason));
        }

        return new BulkPromotionPreviewResponse(
                course.getId(),
                course.getCode(),
                batch.getId(),
                batch.getCode(),
                fromSemesterNumber,
                toSem,
                targetAy.getId(),
                targetAy.getCode(),
                candidates.size(),
                eligibleCount,
                ineligibleCount,
                candidates);
    }

    public BulkPromotionExecuteResponse executeBulkPromotion(
            BulkPromotionExecuteRequest request,
            HttpServletRequest httpRequest) {
        College college = tenantSupport.requireEligibleCollegeForRead();
        Long collegeId = college.getId();

        CourseBatch batch = batchRepository.findByIdAndCollegeId(request.batchId(), collegeId)
                .orElseThrow(() -> new AppException("BATCH_NOT_FOUND", "Batch not found.", HttpStatus.NOT_FOUND));
        if (!batch.getCourseId().equals(request.courseId())) {
            throw new AppException("BATCH_COURSE_MISMATCH",
                    "Selected batch does not belong to the selected course.", HttpStatus.BAD_REQUEST);
        }

        Set<Long> seenIds = new HashSet<>();
        List<BulkPromotionExecuteResponse.ItemResult> results = new ArrayList<>();
        int succeeded = 0;
        int skipped = 0;
        int failed = 0;

        for (BulkPromotionExecuteRequest.Item item : request.items()) {
            if (!seenIds.add(item.enrollmentId())) {
                skipped++;
                results.add(new BulkPromotionExecuteResponse.ItemResult(
                        item.enrollmentId(), null, "", "SKIPPED",
                        "DUPLICATE_SELECTION", "Duplicate enrollment ID in bulk promotion request.", null));
                continue;
            }

            StudentEnrollment enr = enrollmentRepository.findByIdAndCollegeId(item.enrollmentId(), collegeId).orElse(null);
            Student student = enr != null
                    ? studentRepository.findByIdAndCollegeId(enr.getStudentId(), collegeId).orElse(null)
                    : null;
            String studentCode = student != null ? student.getStudentCode() : null;
            String fullName = student != null ? student.getFullName() : "";

            if (enr == null || !enr.getBatchId().equals(batch.getId())) {
                failed++;
                results.add(new BulkPromotionExecuteResponse.ItemResult(
                        item.enrollmentId(), studentCode, fullName, "FAILED",
                        "ENROLLMENT_BATCH_MISMATCH",
                        "Enrollment does not belong to the selected batch.", null));
                continue;
            }

            try {
                PromoteSemesterResponse promoted = promotionService.promoteIndividual(
                        item.enrollmentId(),
                        new PromoteSemesterRequest(
                                request.targetAcademicYearId(),
                                request.fromSemesterNumber(),
                                item.expectedEnrollmentVersion(),
                                request.selectedElectiveCurriculumSubjectIds(),
                                request.remarks()),
                        httpRequest);
                succeeded++;
                results.add(new BulkPromotionExecuteResponse.ItemResult(
                        item.enrollmentId(), studentCode, fullName, "SUCCEEDED",
                        null, null, promoted.enrollment().currentSemesterNumber()));
            } catch (AppException ex) {
                failed++;
                results.add(new BulkPromotionExecuteResponse.ItemResult(
                        item.enrollmentId(), studentCode, fullName, "FAILED",
                        ex.getErrorCode(), ex.getMessage(), null));
            } catch (Exception ex) {
                failed++;
                results.add(new BulkPromotionExecuteResponse.ItemResult(
                        item.enrollmentId(), studentCode, fullName, "FAILED",
                        "PROMOTION_ERROR", "Unable to promote student.", null));
            }
        }

        Map<String, Object> auditMeta = new LinkedHashMap<>();
        auditMeta.put("courseId", request.courseId());
        auditMeta.put("batchId", request.batchId());
        auditMeta.put("fromSemesterNumber", request.fromSemesterNumber());
        auditMeta.put("targetAcademicYearId", request.targetAcademicYearId());
        auditMeta.put("totalRequested", request.items().size());
        auditMeta.put("succeededCount", succeeded);
        auditMeta.put("skippedCount", skipped);
        auditMeta.put("failedCount", failed);
        tenantSupport.recordAudit(AuditEventType.STUDENT_BULK_PROMOTION_EXECUTED, collegeId, httpRequest, auditMeta);

        return new BulkPromotionExecuteResponse(
                request.items().size(),
                succeeded,
                skipped,
                failed,
                results);
    }
}
