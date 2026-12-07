package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.AdoptCourseRequest;
import com.acadlytic.modules.academic.dto.AdoptTemplateRequest;
import com.acadlytic.modules.academic.dto.CentralCatalogDiscoveryResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumSummaryResponse;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.service.CourseAdoptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/academic")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "Academic Central Catalog Adoption", description = "College discovery and atomic adoption of central university courses and templates")
public class AcademicCentralAdoptionController {

    private final CourseAdoptionService courseAdoptionService;

    public AcademicCentralAdoptionController(CourseAdoptionService courseAdoptionService) {
        this.courseAdoptionService = courseAdoptionService;
    }

    @GetMapping("/central-catalog/courses")
    @Operation(summary = "List eligible central courses and verified templates for the college's affiliated university")
    public ApiResponse<List<CentralCatalogDiscoveryResponse>> listAdoptableCentralCourses(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CourseDegreeType degreeType,
            @RequestParam(required = false) String courseFamily) {
        return ApiResponse.success(
                "Adoptable central courses retrieved successfully.",
                courseAdoptionService.listAdoptableCentralCourses(search, degreeType, courseFamily));
    }

    @GetMapping("/central-catalog/curricula/{curriculumId}")
    @Operation(summary = "Preview an eligible verified central curriculum template prior to adoption")
    public ApiResponse<CentralCurriculumDetailResponse> previewCentralCurriculum(
            @PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Central curriculum preview retrieved successfully.",
                courseAdoptionService.previewCentralCurriculum(curriculumId));
    }

    @PostMapping("/courses/adopt")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Atomically adopt an official central course and initial verified curriculum template")
    public ApiResponse<CourseDetailResponse> adoptCourse(
            @Valid @RequestBody AdoptCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central course adopted successfully.",
                courseAdoptionService.adoptCourse(request, httpRequest));
    }

    @PostMapping("/courses/{courseId}/adopt-template")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Adopt an additional verified official curriculum template into an already-adopted course")
    public ApiResponse<CurriculumSummaryResponse> adoptTemplate(
            @PathVariable Long courseId,
            @Valid @RequestBody AdoptTemplateRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template adopted successfully.",
                courseAdoptionService.adoptTemplate(courseId, request, httpRequest));
    }
}
