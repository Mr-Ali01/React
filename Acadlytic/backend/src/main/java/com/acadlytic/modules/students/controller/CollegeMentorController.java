package com.acadlytic.modules.students.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.students.dto.AllocateSectionMentorRequest;
import com.acadlytic.modules.students.dto.CourseBatchVersionRequest;
import com.acadlytic.modules.students.dto.CreateMentorRequest;
import com.acadlytic.modules.students.dto.MentorResponse;
import com.acadlytic.modules.students.dto.SectionMentorAllocationResponse;
import com.acadlytic.modules.students.dto.UpdateMentorRequest;
import com.acadlytic.modules.students.entity.MentorStatus;
import com.acadlytic.modules.students.service.MentorService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/college")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "College Mentors", description = "College-scoped Mentor Directory and Section Mentor Range Allocation APIs")
public class CollegeMentorController {

    private final MentorService mentorService;

    public CollegeMentorController(MentorService mentorService) {
        this.mentorService = mentorService;
    }

    @GetMapping("/mentors")
    @Operation(summary = "List mentors in the college directory")
    public ApiResponse<PageResponse<MentorResponse>> listMentors(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) MentorStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Mentors retrieved successfully.",
                mentorService.listMentors(search, status, page, size));
    }

    @PostMapping("/mentors")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a mentor in the college directory")
    public ApiResponse<MentorResponse> createMentor(
            @Valid @RequestBody CreateMentorRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Mentor created successfully.",
                mentorService.createMentor(request, httpRequest));
    }

    @PutMapping("/mentors/{mentorId}")
    @Operation(summary = "Update a mentor in the college directory")
    public ApiResponse<MentorResponse> updateMentor(
            @PathVariable Long mentorId,
            @Valid @RequestBody UpdateMentorRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Mentor updated successfully.",
                mentorService.updateMentor(mentorId, request, httpRequest));
    }

    @GetMapping("/sections/{sectionId}/mentors")
    @Operation(summary = "List active and historical mentor roll-range allocations for a section")
    public ApiResponse<List<SectionMentorAllocationResponse>> listSectionAllocations(@PathVariable Long sectionId) {
        return ApiResponse.success(
                "Section mentor allocations retrieved successfully.",
                mentorService.listSectionAllocations(sectionId));
    }

    @PostMapping("/sections/{sectionId}/mentors")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Allocate a mentor to a non-overlapping roll number range in a section")
    public ApiResponse<SectionMentorAllocationResponse> allocateMentor(
            @PathVariable Long sectionId,
            @Valid @RequestBody AllocateSectionMentorRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Mentor allocated to section successfully.",
                mentorService.allocateMentorToSection(sectionId, request, httpRequest));
    }

    @PostMapping("/sections/{sectionId}/mentors/{allocationId}/close")
    @Operation(summary = "Close an active section mentor allocation while preserving history")
    public ApiResponse<SectionMentorAllocationResponse> closeAllocation(
            @PathVariable Long sectionId,
            @PathVariable Long allocationId,
            @Valid @RequestBody CourseBatchVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Mentor allocation closed successfully.",
                mentorService.closeSectionMentorAllocation(sectionId, allocationId, request, httpRequest));
    }
}
