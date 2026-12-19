package com.acadlytic.modules.results.controller;

import com.acadlytic.modules.results.dto.ResultPolicyDtos.Page;
import com.acadlytic.modules.results.dto.ResultRecordsDtos.*;
import com.acadlytic.modules.results.service.ResultRecordsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Stage 9.7-A BE-97-04–07 — Read-Only Authoritative Result Records REST API.
 * Feature-gated off by default (app.results.records.enabled=false) to preserve V23 compatibility.
 */
@RestController
@RequestMapping("/api/v1/college/results/records")
@ConditionalOnProperty(name = "app.results.records.enabled", havingValue = "true")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Validated
public class ResultRecordsController {

    private final ResultRecordsService service;

    public ResultRecordsController(ResultRecordsService service) {
        this.service = service;
    }

    @GetMapping("/students")
    public Page<StudentResultDirectoryRowView> listStudents(
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long batchId,
            @RequestParam(required = false) @Positive Long semesterId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listStudentResults(courseId, batchId, semesterId, search, page, size);
    }

    @GetMapping("/students/{enrollmentId}")
    public StudentResultDetailView studentDetail(
            @PathVariable @Positive long enrollmentId,
            @RequestParam(required = false) @Positive Long semesterId) {
        return service.getStudentResultDetail(enrollmentId, semesterId);
    }

    @GetMapping("/semesters")
    public Page<SemesterResultDirectoryRowView> listSemesters(
            @RequestParam(required = false) @Positive Long academicYearId,
            @RequestParam(required = false) @Positive Long courseId,
            @RequestParam(required = false) @Positive Long batchId,
            @RequestParam(required = false) @Positive Long semesterId,
            @RequestParam(required = false) @Positive Long examContextId,
            @RequestParam(required = false) @Positive Long publicationReleaseId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.listSemesterResults(
                academicYearId, courseId, batchId, semesterId, examContextId, publicationReleaseId, search, page, size);
    }

    @GetMapping("/students/{enrollmentId}/attempts")
    public StudentAttemptHistoryView attemptHistory(
            @PathVariable @Positive long enrollmentId,
            @RequestParam(required = false) @Positive Long semesterId) {
        return service.getStudentAttemptHistory(enrollmentId, semesterId);
    }
}
