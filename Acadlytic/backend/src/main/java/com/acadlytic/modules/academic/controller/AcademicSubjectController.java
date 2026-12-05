package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.CreateSubjectRequest;
import com.acadlytic.modules.academic.dto.SubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.service.AcademicSubjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/academic/subjects")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "Academic Subject Catalog", description = "Shared Subject and Lab catalog management APIs")
public class AcademicSubjectController {

    private final AcademicSubjectService subjectService;

    public AcademicSubjectController(AcademicSubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping
    @Operation(summary = "List catalog subjects and labs for the authenticated college")
    public ApiResponse<PageResponse<SubjectResponse>> listSubjects(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AcademicUnitType unitType,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Subjects retrieved successfully.",
                subjectService.listSubjects(search, unitType, status, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new catalog subject or lab")
    public ApiResponse<SubjectResponse> createSubject(
            @Valid @RequestBody CreateSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject created successfully.",
                subjectService.createSubject(request, httpRequest));
    }

    @GetMapping("/{subjectId}")
    @Operation(summary = "Get catalog subject details")
    public ApiResponse<SubjectResponse> getSubject(@PathVariable Long subjectId) {
        return ApiResponse.success(
                "Subject retrieved successfully.",
                subjectService.getSubject(subjectId));
    }

    @PutMapping("/{subjectId}")
    @Operation(summary = "Update catalog subject metadata")
    public ApiResponse<SubjectResponse> updateSubject(
            @PathVariable Long subjectId,
            @Valid @RequestBody UpdateSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject updated successfully.",
                subjectService.updateSubject(subjectId, request, httpRequest));
    }

    @PatchMapping("/{subjectId}/status")
    @Operation(summary = "Activate or deactivate a catalog subject")
    public ApiResponse<SubjectResponse> updateSubjectStatus(
            @PathVariable Long subjectId,
            @Valid @RequestBody UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject status updated successfully.",
                subjectService.updateSubjectStatus(subjectId, request, httpRequest));
    }

    @DeleteMapping("/{subjectId}")
    @Operation(summary = "Delete an unreferenced catalog subject")
    public ApiResponse<Void> deleteSubject(
            @PathVariable Long subjectId,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        subjectService.deleteSubject(subjectId, expectedVersion, httpRequest);
        return ApiResponse.success("Subject deleted successfully.", null);
    }
}
