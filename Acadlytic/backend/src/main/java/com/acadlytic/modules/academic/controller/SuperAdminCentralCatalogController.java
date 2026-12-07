package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.AuthorizeDeviationRequest;
import com.acadlytic.modules.academic.dto.CentralCourseResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectResponse;
import com.acadlytic.modules.academic.dto.CreateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.DeviationAuthorizationResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationCurriculumResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationSubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSubjectRequest;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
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

import java.util.List;

@RestController
@RequestMapping("/api/v1/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Super Admin Central Catalog", description = "Central academic catalog management and college deviation authorizations")
public class SuperAdminCentralCatalogController {

    private final CentralAcademicCatalogService centralCatalogService;
    private final AcademicDeviationService deviationService;

    public SuperAdminCentralCatalogController(
            CentralAcademicCatalogService centralCatalogService,
            AcademicDeviationService deviationService) {
        this.centralCatalogService = centralCatalogService;
        this.deviationService = deviationService;
    }

    @GetMapping("/central-catalog/courses")
    @Operation(summary = "List central courses")
    public ApiResponse<PageResponse<CentralCourseResponse>> listCentralCourses(
            @RequestParam(required = false) Long universityId,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(required = false) CourseDegreeType degreeType,
            @RequestParam(required = false) String courseFamily,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Central courses retrieved successfully.",
                centralCatalogService.listCentralCourses(
                        universityId, status, degreeType, courseFamily, search, page, size));
    }

    @PostMapping("/central-catalog/courses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a central course")
    public ApiResponse<CentralCourseResponse> createCentralCourse(
            @Valid @RequestBody CreateCentralCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central course created successfully.",
                centralCatalogService.createCentralCourse(request, httpRequest));
    }

    @PutMapping("/central-catalog/courses/{id}")
    @Operation(summary = "Update a central course")
    public ApiResponse<CentralCourseResponse> updateCentralCourse(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCentralCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central course updated successfully.",
                centralCatalogService.updateCentralCourse(id, request, httpRequest));
    }

    @PatchMapping("/central-catalog/courses/{id}/status")
    @Operation(summary = "Update central course status")
    public ApiResponse<CentralCourseResponse> updateCentralCourseStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central course status updated successfully.",
                centralCatalogService.updateCentralCourseStatus(id, request, httpRequest));
    }

    @DeleteMapping("/central-catalog/courses/{id}")
    @Operation(summary = "Delete an unused central course")
    public ApiResponse<Void> deleteCentralCourse(
            @PathVariable Long id,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        centralCatalogService.deleteCentralCourse(id, expectedVersion, httpRequest);
        return ApiResponse.success("Central course deleted successfully.", null);
    }

    @GetMapping("/central-catalog/subjects")
    @Operation(summary = "List central subjects")
    public ApiResponse<PageResponse<CentralSubjectResponse>> listCentralSubjects(
            @RequestParam(required = false) Long universityId,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Central subjects retrieved successfully.",
                centralCatalogService.listCentralSubjects(universityId, status, search, page, size));
    }

    @PostMapping("/central-catalog/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a central subject")
    public ApiResponse<CentralSubjectResponse> createCentralSubject(
            @Valid @RequestBody CreateCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject created successfully.",
                centralCatalogService.createCentralSubject(request, httpRequest));
    }

    @PutMapping("/central-catalog/subjects/{id}")
    @Operation(summary = "Update a central subject")
    public ApiResponse<CentralSubjectResponse> updateCentralSubject(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject updated successfully.",
                centralCatalogService.updateCentralSubject(id, request, httpRequest));
    }

    @PatchMapping("/central-catalog/subjects/{id}/status")
    @Operation(summary = "Update central subject status")
    public ApiResponse<CentralSubjectResponse> updateCentralSubjectStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAcademicStatusRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject status updated successfully.",
                centralCatalogService.updateCentralSubjectStatus(id, request, httpRequest));
    }

    @GetMapping("/central-catalog/courses/{centralCourseId}/curricula")
    @Operation(summary = "List central curriculum templates for a central course")
    public ApiResponse<List<CentralCurriculumSummaryResponse>> listCentralCurricula(
            @PathVariable Long centralCourseId) {
        return ApiResponse.success(
                "Central curriculum templates retrieved successfully.",
                centralCatalogService.listCentralCurricula(centralCourseId));
    }

    @GetMapping("/central-catalog/curricula/{curriculumId}")
    @Operation(summary = "Get central curriculum template detail")
    public ApiResponse<CentralCurriculumDetailResponse> getCentralCurriculumDetail(
            @PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Central curriculum template retrieved successfully.",
                centralCatalogService.getCentralCurriculumDetail(curriculumId));
    }

    @PostMapping("/central-catalog/courses/{centralCourseId}/curricula")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a central curriculum template draft")
    public ApiResponse<CentralCurriculumDetailResponse> createCentralCurriculum(
            @PathVariable Long centralCourseId,
            @Valid @RequestBody CreateCentralCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template created successfully.",
                centralCatalogService.createCentralCurriculum(centralCourseId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/semesters")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a semester to a draft central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> addCentralSemester(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CreateCentralSemesterRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central semester added successfully.",
                centralCatalogService.addCentralSemester(curriculumId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/elective-groups")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an elective group to a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> addCentralElectiveGroup(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @Valid @RequestBody CreateCentralElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central elective group added successfully.",
                centralCatalogService.addCentralElectiveGroup(curriculumId, semesterId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Assign a central subject to a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> assignCentralSubject(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @Valid @RequestBody CreateCentralCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject assigned successfully.",
                centralCatalogService.assignCentralSubject(curriculumId, semesterId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/verify")
    @Operation(summary = "Mark a draft central curriculum template as VERIFIED_OFFICIAL")
    public ApiResponse<CentralCurriculumDetailResponse> verifyCentralCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template verified successfully.",
                centralCatalogService.verifyCentralCurriculum(curriculumId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/publish")
    @Operation(summary = "Publish a verified central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> publishCentralCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template published successfully.",
                centralCatalogService.publishCentralCurriculum(curriculumId, request, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/archive")
    @Operation(summary = "Archive a published central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> archiveCentralCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template archived successfully.",
                centralCatalogService.archiveCentralCurriculum(curriculumId, request, httpRequest));
    }

    @GetMapping("/colleges/{collegeId}/curricula")
    @Operation(summary = "List adopted DRAFT curricula eligible for deviation authorization")
    public ApiResponse<List<SuperAdminDeviationCurriculumResponse>> listCollegeDeviationCurricula(
            @PathVariable Long collegeId,
            @RequestParam(required = false, defaultValue = "DRAFT") CurriculumStatus status) {
        return ApiResponse.success(
                "Eligible college curricula retrieved successfully.",
                deviationService.listEligibleDraftCurriculaForCollege(collegeId, status));
    }

    @GetMapping("/colleges/{collegeId}/curricula/{curriculumId}/subjects")
    @Operation(summary = "List official centrally adopted subject assignments for a college DRAFT curriculum")
    public ApiResponse<List<SuperAdminDeviationSubjectResponse>> listCollegeDeviationSubjects(
            @PathVariable Long collegeId,
            @PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Official curriculum subject assignments retrieved successfully.",
                deviationService.listOfficialAssignmentsForCurriculum(collegeId, curriculumId));
    }

    @PostMapping("/colleges/{collegeId}/curricula/{curriculumId}/deviations")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Authorize a one-time scoped deviation for a college draft curriculum")
    public ApiResponse<DeviationAuthorizationResponse> authorizeDeviation(
            @PathVariable Long collegeId,
            @PathVariable Long curriculumId,
            @Valid @RequestBody AuthorizeDeviationRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Deviation authorized successfully.",
                deviationService.authorizeDeviation(collegeId, curriculumId, request, httpRequest));
    }

    @GetMapping("/colleges/{collegeId}/curricula/{curriculumId}/deviations")
    @Operation(summary = "List deviation authorizations for a college curriculum")
    public ApiResponse<List<DeviationAuthorizationResponse>> listDeviations(
            @PathVariable Long collegeId,
            @PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Deviation authorizations retrieved successfully.",
                deviationService.listForCurriculum(collegeId, curriculumId));
    }
}
