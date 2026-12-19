package com.acadlytic.modules.results.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.academic.service.AcademicTenantSupport;
import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultRecordsDtos.*;
import com.acadlytic.modules.results.repository.ResultRecordsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stage 9.7-A BE-97-04–07 — Read-Only Authoritative Result Records Service.
 */
@Service
public class ResultRecordsService {

    private final ResultRecordsRepository repository;
    private final AcademicTenantSupport tenant;

    public ResultRecordsService(ResultRecordsRepository repository, AcademicTenantSupport tenant) {
        this.repository = repository;
        this.tenant = tenant;
    }

    @Transactional(readOnly = true)
    public Page<StudentResultDirectoryRowView> listStudentResults(
            Long courseId, Long batchId, Long semesterId, String search, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.listStudentResults(collegeId, courseId, batchId, semesterId, search, page, size);
    }

    @Transactional(readOnly = true)
    public StudentResultDetailView getStudentResultDetail(long enrollmentId, Long semesterId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.findStudentResultDetail(collegeId, enrollmentId, semesterId)
                .orElseThrow(() -> new AppException("RESULT_RECORD_NOT_FOUND",
                        "Processed student result record not found.", HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Page<SemesterResultDirectoryRowView> listSemesterResults(
            Long academicYearId, Long courseId, Long batchId, Long semesterId, Long examContextId,
            Long publicationReleaseId, String search, int page, int size) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.listSemesterResults(
                collegeId, academicYearId, courseId, batchId, semesterId, examContextId,
                publicationReleaseId, search, page, size);
    }

    @Transactional(readOnly = true)
    public StudentAttemptHistoryView getStudentAttemptHistory(long enrollmentId, Long semesterId) {
        long collegeId = tenant.requireEligibleCollegeForRead().getId();
        return repository.findAttemptHistory(collegeId, enrollmentId, semesterId)
                .orElseThrow(() -> new AppException("ENROLLMENT_NOT_FOUND",
                        "Student enrollment not found.", HttpStatus.NOT_FOUND));
    }
}
