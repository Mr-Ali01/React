package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.CourseDetailResponse;
import com.acadlytic.modules.academic.dto.CourseSummaryResponse;
import com.acadlytic.modules.academic.dto.CreateCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCourseRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.service.AcademicCourseService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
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
@RequestMapping("/api/v1/academic/courses")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "Academic Courses", description = "Course and draft curriculum creation APIs")
public class AcademicCourseController {

    private final AcademicCourseService courseService;
    private final AcademicCurriculumService curriculumService;

    public AcademicCourseController(
            AcademicCourseService courseService,
            AcademicCurriculumService curriculumService) {
        this.courseService = courseService;
        this.curriculumService = curriculumService;
    }

    @GetMapping
    @Operation(summary = "List courses for the authenticated college")
    public ApiResponse<PageResponse<CourseSummaryResponse>> listCourses(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(required = false) CourseDegreeType degreeType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Courses retrieved successfully.",
                courseService.listCourses(search, status, degreeType, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new course")
    public ApiResponse<CourseDetailResponse> createCourse(
            @Valid @RequestBody CreateCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course created successfully.",
                courseService.createCourse(request, httpRequest));
    }

    @GetMapping("/{courseId}")
    @Operation(summary = "Get course details and curriculum summaries")
    public ApiResponse<CourseDetailResponse> getCourseDetail(@PathVariable Long courseId) {
        return ApiResponse.success(
                "Course details retrieved successfully.",
                courseService.getCourseDetail(courseId));
    }

    @PutMapping("/{courseId}")
    @Operation(summary = "Update course metadata")
    public ApiResponse<CourseDetailResponse> updateCourse(
            @PathVariable Long courseId,
            @Valid @RequestBody UpdateCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course updated successfully.",
                courseService.updateCourse(courseId, request, httpRequest));
    }

    @PatchMapping("/{courseId}/status")
    @Operation(summary = "Activate or deactivate a course")
    public ApiResponse<CourseDetailResponse> updateCourseStatus(
            @PathVariable Long courseId,
            @Valid @RequestBody UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course status updated successfully.",
                courseService.updateCourseStatus(courseId, request, httpRequest));
    }

    @DeleteMapping("/{courseId}")
    @Operation(summary = "Delete an unused course")
    public ApiResponse<Void> deleteCourse(
            @PathVariable Long courseId,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        courseService.deleteCourse(courseId, expectedVersion, httpRequest);
        return ApiResponse.success("Course deleted successfully.", null);
    }

    @PostMapping("/{courseId}/curricula")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new DRAFT curriculum for a course")
    public ApiResponse<CurriculumDetailResponse> createCurriculum(
            @PathVariable Long courseId,
            @Valid @RequestBody CreateCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Draft curriculum created successfully.",
                curriculumService.createCurriculum(courseId, request, httpRequest));
    }
}
