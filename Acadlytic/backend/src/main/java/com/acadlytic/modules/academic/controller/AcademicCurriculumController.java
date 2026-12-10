package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.CloneCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateSemesterRequest;
import com.acadlytic.modules.academic.dto.CurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CurriculumMutationResponse;
import com.acadlytic.modules.academic.dto.CurriculumSubjectResponse;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.DeviationAuthorizationResponse;
import com.acadlytic.modules.academic.dto.ElectiveGroupResponse;
import com.acadlytic.modules.academic.dto.InlineCreateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.InlineReplaceCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.SemesterDetailResponse;
import com.acadlytic.modules.academic.dto.UpdateCurriculumRequest;
import com.acadlytic.modules.academic.dto.UpdateCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.UpdateSemesterRequest;
import com.acadlytic.modules.academic.service.AcademicCurriculumConfigService;
import com.acadlytic.modules.academic.service.AcademicCurriculumService;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.AcademicSemesterService;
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
@RequestMapping("/api/v1/academic")
@PreAuthorize("hasAnyRole('COLLEGE_OWNER', 'COLLEGE_ADMIN')")
@Tag(name = "Academic Curricula & Configuration", description = "Curriculum lifecycle, semesters, elective groups, and subject assignments")
public class AcademicCurriculumController {

    private final AcademicCurriculumService curriculumService;
    private final AcademicSemesterService semesterService;
    private final AcademicCurriculumConfigService configService;
    private final AcademicDeviationService deviationService;

    public AcademicCurriculumController(
            AcademicCurriculumService curriculumService,
            AcademicSemesterService semesterService,
            AcademicCurriculumConfigService configService,
            AcademicDeviationService deviationService) {
        this.curriculumService = curriculumService;
        this.semesterService = semesterService;
        this.configService = configService;
        this.deviationService = deviationService;
    }

    @GetMapping("/curricula/{curriculumId}/deviations")
    @Operation(summary = "List active scoped deviation authorizations usable for a college curriculum")
    public ApiResponse<java.util.List<DeviationAuthorizationResponse>> listActiveDeviations(
            @PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Active deviation authorizations retrieved successfully.",
                deviationService.listActiveForCollegeCurriculum(curriculumId));
    }

    @GetMapping("/curricula/{curriculumId}")
    @Operation(summary = "Get full curriculum details including semesters, elective groups, subjects, and credit totals")
    public ApiResponse<CurriculumDetailResponse> getCurriculumDetail(@PathVariable Long curriculumId) {
        return ApiResponse.success(
                "Curriculum details retrieved successfully.",
                curriculumService.getCurriculumDetail(curriculumId));
    }

    @PutMapping("/curricula/{curriculumId}")
    @Operation(summary = "Update DRAFT curriculum metadata and duration")
    public ApiResponse<CurriculumDetailResponse> updateDraftCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody UpdateCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Draft curriculum updated successfully.",
                curriculumService.updateDraftMetadata(curriculumId, request, httpRequest));
    }

    @PostMapping("/curricula/{curriculumId}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Clone an existing curriculum into a new DRAFT version")
    public ApiResponse<CurriculumDetailResponse> cloneCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CloneCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Curriculum cloned successfully.",
                curriculumService.cloneCurriculum(curriculumId, request, httpRequest));
    }

    @PostMapping("/curricula/{curriculumId}/refresh-snapshots")
    @Operation(summary = "Explicitly refresh DRAFT snapshots from current course and subject catalog")
    public ApiResponse<CurriculumDetailResponse> refreshSnapshots(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Curriculum snapshots processed successfully.",
                curriculumService.refreshSnapshots(curriculumId, request, httpRequest));
    }

    @PostMapping("/curricula/{curriculumId}/publish")
    @Operation(summary = "Validate completeness and publish a DRAFT curriculum")
    public ApiResponse<CurriculumDetailResponse> publishCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Curriculum published successfully.",
                curriculumService.publishCurriculum(curriculumId, request, httpRequest));
    }

    @PostMapping("/curricula/{curriculumId}/reopen")
    @Operation(summary = "Reopen an unused PUBLISHED curriculum as DRAFT")
    public ApiResponse<CurriculumDetailResponse> reopenCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Curriculum reopened as DRAFT successfully.",
                curriculumService.reopenToDraft(curriculumId, request, httpRequest));
    }

    @PostMapping("/curricula/{curriculumId}/archive")
    @Operation(summary = "Archive a PUBLISHED curriculum")
    public ApiResponse<CurriculumDetailResponse> archiveCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Curriculum archived successfully.",
                curriculumService.archiveCurriculum(curriculumId, request, httpRequest));
    }

    @DeleteMapping("/curricula/{curriculumId}")
    @Operation(summary = "Delete an unused DRAFT curriculum")
    public ApiResponse<Void> deleteDraftCurriculum(
            @PathVariable Long curriculumId,
            @RequestParam Long expectedCurriculumVersion,
            HttpServletRequest httpRequest) {
        curriculumService.deleteDraftCurriculum(curriculumId, expectedCurriculumVersion, httpRequest);
        return ApiResponse.success("Draft curriculum deleted successfully.", null);
    }

    @PostMapping("/curricula/{curriculumId}/semesters")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a semester inside a DRAFT curriculum")
    public ApiResponse<CurriculumMutationResponse<SemesterDetailResponse>> createSemester(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CreateSemesterRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Semester created successfully.",
                semesterService.createSemester(curriculumId, request, httpRequest));
    }

    @PutMapping("/curricula/{curriculumId}/semesters/{semesterId}")
    @Operation(summary = "Update a semester inside a DRAFT curriculum")
    public ApiResponse<CurriculumMutationResponse<SemesterDetailResponse>> updateSemester(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @Valid @RequestBody UpdateSemesterRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Semester updated successfully.",
                semesterService.updateSemester(curriculumId, semesterId, request, httpRequest));
    }

    @DeleteMapping("/curricula/{curriculumId}/semesters/{semesterId}")
    @Operation(summary = "Delete an empty semester from a DRAFT curriculum")
    public ApiResponse<CurriculumMutationResponse<Void>> deleteSemester(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @RequestParam Long expectedCurriculumVersion,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Semester deleted successfully.",
                semesterService.deleteSemester(
                        curriculumId, semesterId, expectedCurriculumVersion, expectedVersion, httpRequest));
    }

    @PostMapping("/semesters/{semesterId}/elective-groups")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an elective group inside a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<ElectiveGroupResponse>> createElectiveGroup(
            @PathVariable Long semesterId,
            @Valid @RequestBody CreateElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Elective group created successfully.",
                configService.createElectiveGroup(semesterId, request, httpRequest));
    }

    @PutMapping("/semesters/{semesterId}/elective-groups/{groupId}")
    @Operation(summary = "Update an elective group inside a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<ElectiveGroupResponse>> updateElectiveGroup(
            @PathVariable Long semesterId,
            @PathVariable Long groupId,
            @Valid @RequestBody UpdateElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Elective group updated successfully.",
                configService.updateElectiveGroup(semesterId, groupId, request, httpRequest));
    }

    @DeleteMapping("/semesters/{semesterId}/elective-groups/{groupId}")
    @Operation(summary = "Delete an unreferenced elective group from a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<Void>> deleteElectiveGroup(
            @PathVariable Long semesterId,
            @PathVariable Long groupId,
            @RequestParam Long expectedCurriculumVersion,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Elective group deleted successfully.",
                configService.deleteElectiveGroup(
                        semesterId, groupId, expectedCurriculumVersion, expectedVersion, httpRequest));
    }

    @PostMapping("/semesters/{semesterId}/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Assign a catalog subject or lab to a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>> assignSubject(
            @PathVariable Long semesterId,
            @Valid @RequestBody CreateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject assigned successfully.",
                configService.assignSubject(semesterId, request, httpRequest));
    }

    @PostMapping("/semesters/{semesterId}/subjects/inline")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a local subject or lab and assign it to a DRAFT semester in one transaction")
    public ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>> createAndAssignSubject(
            @PathVariable Long semesterId,
            @Valid @RequestBody InlineCreateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Local subject created and assigned successfully.",
                configService.createAndAssignSubject(semesterId, request, httpRequest));
    }

    @PutMapping("/semesters/{semesterId}/subjects/{assignmentId}")
    @Operation(summary = "Update a subject or lab assignment inside a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>> updateAssignment(
            @PathVariable Long semesterId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody UpdateCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject assignment updated successfully.",
                configService.updateAssignment(semesterId, assignmentId, request, httpRequest));
    }

    @PutMapping("/semesters/{semesterId}/subjects/{assignmentId}/replace-inline")
    @Operation(summary = "Create a new local subject or lab and replace an assignment's subject in one transaction")
    public ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>> replaceAssignmentWithNewSubject(
            @PathVariable Long semesterId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody InlineReplaceCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Local subject created and assignment updated successfully.",
                configService.replaceAssignmentWithNewSubject(semesterId, assignmentId, request, httpRequest));
    }

    @DeleteMapping("/semesters/{semesterId}/subjects/{assignmentId}")
    @Operation(summary = "Remove a subject or lab assignment from a DRAFT semester")
    public ApiResponse<CurriculumMutationResponse<Void>> removeAssignment(
            @PathVariable Long semesterId,
            @PathVariable Long assignmentId,
            @RequestParam Long expectedCurriculumVersion,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject assignment removed successfully.",
                configService.removeAssignment(
                        semesterId, assignmentId, expectedCurriculumVersion, expectedVersion, httpRequest));
    }
}
