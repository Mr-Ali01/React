package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.students.dto.BatchSectionResponse;
import com.acadlytic.modules.students.dto.CreateBatchSectionRequest;
import com.acadlytic.modules.students.dto.UpdateBatchSectionRequest;
import com.acadlytic.modules.students.entity.BatchSectionStatus;
import com.acadlytic.modules.students.service.BatchSectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/v1/college")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Batch Sections", description = "College-scoped Batch Section management APIs")
public class CollegeSectionController {

    private final BatchSectionService sectionService;

    public CollegeSectionController(BatchSectionService sectionService) {
        this.sectionService = sectionService;
    }

    @GetMapping("/sections")
    @Operation(summary = "List sections across batches or filtered by batch")
    public ApiResponse<PageResponse<BatchSectionResponse>> listSections(
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BatchSectionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(
                "Sections retrieved successfully.",
                sectionService.listSections(batchId, search, status, page, size));
    }

    @GetMapping("/batches/{batchId}/sections")
    @Operation(summary = "List sections for a specific course batch")
    public ApiResponse<PageResponse<BatchSectionResponse>> listBatchSections(
            @PathVariable Long batchId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) BatchSectionStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(
                "Batch sections retrieved successfully.",
                sectionService.listSections(batchId, search, status, page, size));
    }

    @PostMapping("/batches/{batchId}/sections")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a section under a course batch")
    public ApiResponse<BatchSectionResponse> createSection(
            @PathVariable Long batchId,
            @Valid @RequestBody CreateBatchSectionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Section created successfully.",
                sectionService.createSection(batchId, request, httpRequest));
    }

    @GetMapping("/sections/{sectionId}")
    @Operation(summary = "Get section details")
    public ApiResponse<BatchSectionResponse> getSection(@PathVariable Long sectionId) {
        return ApiResponse.success("Section retrieved successfully.", sectionService.getSection(sectionId));
    }

    @PutMapping("/sections/{sectionId}")
    @Operation(summary = "Update a batch section")
    public ApiResponse<BatchSectionResponse> updateSection(
            @PathVariable Long sectionId,
            @Valid @RequestBody UpdateBatchSectionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Section updated successfully.",
                sectionService.updateSection(sectionId, request, httpRequest));
    }

    @DeleteMapping("/sections/{sectionId}")
    @Operation(summary = "Delete an unused batch section")
    public ApiResponse<Void> deleteSection(
            @PathVariable Long sectionId,
            HttpServletRequest httpRequest) {
        sectionService.deleteSection(sectionId, httpRequest);
        return ApiResponse.success("Section deleted successfully.", null);
    }
}
