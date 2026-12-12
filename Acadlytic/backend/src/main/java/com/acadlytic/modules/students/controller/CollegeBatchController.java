package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.students.dto.CourseBatchResponse;
import com.acadlytic.modules.students.dto.CourseBatchSummaryResponse;
import com.acadlytic.modules.students.dto.CourseBatchVersionRequest;
import com.acadlytic.modules.students.dto.CreateCourseBatchRequest;
import com.acadlytic.modules.students.dto.UpdateCourseBatchRequest;
import com.acadlytic.modules.students.entity.CourseBatchStatus;
import com.acadlytic.modules.students.service.CourseBatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/college/batches")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Course Batches", description = "College-scoped Course Batch management APIs")
public class CollegeBatchController {

    private final CourseBatchService batchService;

    public CollegeBatchController(CourseBatchService batchService) {
        this.batchService = batchService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Get course batch summary metrics for the authenticated college")
    public ApiResponse<CourseBatchSummaryResponse> getSummary() {
        return ApiResponse.success("Batch summary retrieved successfully.", batchService.getSummary());
    }

    @GetMapping
    @Operation(summary = "List course batches for the authenticated college")
    public ApiResponse<PageResponse<CourseBatchResponse>> listBatches(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long courseId,
            @RequestParam(required = false) Long academicYearId,
            @RequestParam(required = false) CourseBatchStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(
                "Course batches retrieved successfully.",
                batchService.listBatches(search, courseId, academicYearId, status, page, size));
    }

    @GetMapping("/{batchId}")
    @Operation(summary = "Get course batch details")
    public ApiResponse<CourseBatchResponse> getBatch(@PathVariable Long batchId) {
        return ApiResponse.success("Course batch retrieved successfully.", batchService.getBatch(batchId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new course batch pinned to a published curriculum")
    public ApiResponse<CourseBatchResponse> createBatch(
            @Valid @RequestBody CreateCourseBatchRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course batch created successfully.",
                batchService.createBatch(request, httpRequest));
    }

    @PutMapping("/{batchId}")
    @Operation(summary = "Update an active course batch")
    public ApiResponse<CourseBatchResponse> updateBatch(
            @PathVariable Long batchId,
            @Valid @RequestBody UpdateCourseBatchRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course batch updated successfully.",
                batchService.updateBatch(batchId, request, httpRequest));
    }

    @PostMapping("/{batchId}/close")
    @Operation(summary = "Close an active course batch")
    public ApiResponse<CourseBatchResponse> closeBatch(
            @PathVariable Long batchId,
            @Valid @RequestBody CourseBatchVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course batch closed successfully.",
                batchService.closeBatch(batchId, request, httpRequest));
    }
}
