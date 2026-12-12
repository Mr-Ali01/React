package com.acadlytic.modules.academic.controller;

import com.acadlytic.common.dto.PageResponse;
import com.acadlytic.common.exception.AppException;
import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.academic.dto.ApproveCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.AssociateUniversityCourseRequest;
import com.acadlytic.modules.academic.dto.AuthorizeDeviationRequest;
import com.acadlytic.modules.academic.dto.CentralCourseResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumDetailResponse;
import com.acadlytic.modules.academic.dto.CentralCurriculumSummaryResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectRequestResponse;
import com.acadlytic.modules.academic.dto.CentralSubjectResponse;
import com.acadlytic.modules.academic.dto.CloneCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.CreateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.CreateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.CreateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.CurriculumVersionRequest;
import com.acadlytic.modules.academic.dto.DeviationAuthorizationResponse;
import com.acadlytic.modules.academic.dto.MatchCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.RejectCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationCurriculumResponse;
import com.acadlytic.modules.academic.dto.SuperAdminDeviationSubjectResponse;
import com.acadlytic.modules.academic.dto.UpdateAcademicStatusRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCourseRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCurriculumRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralCurriculumSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralElectiveGroupRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSemesterRequest;
import com.acadlytic.modules.academic.dto.UpdateCentralSubjectRequest;
import com.acadlytic.modules.academic.dto.UpdateUniversityCourseAssociationRequest;
import com.acadlytic.modules.academic.dto.UniversityCentralCourseResponse;
import com.acadlytic.modules.academic.entity.AcademicRecordStatus;
import com.acadlytic.modules.academic.entity.AcademicUnitType;
import com.acadlytic.modules.academic.entity.CentralSubjectRequestStatus;
import com.acadlytic.modules.academic.entity.CourseDegreeType;
import com.acadlytic.modules.academic.entity.CurriculumStatus;
import com.acadlytic.modules.academic.service.AcademicDeviationService;
import com.acadlytic.modules.academic.service.CentralAcademicCatalogService;
import com.acadlytic.modules.academic.service.CentralSubjectContributionService;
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
    private final CentralSubjectContributionService subjectContributionService;

    public SuperAdminCentralCatalogController(
            CentralAcademicCatalogService centralCatalogService,
            AcademicDeviationService deviationService,
            CentralSubjectContributionService subjectContributionService) {
        this.centralCatalogService = centralCatalogService;
        this.deviationService = deviationService;
        this.subjectContributionService = subjectContributionService;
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

    @GetMapping("/central-catalog/courses/{id}")
    @Operation(summary = "Get a central course by ID")
    public ApiResponse<CentralCourseResponse> getCentralCourse(@PathVariable Long id) {
        return ApiResponse.success(
                "Central course retrieved successfully.",
                centralCatalogService.getCentralCourse(id));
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

    @GetMapping("/universities/{universityId}/courses")
    @Operation(summary = "List global courses associated with a university")
    public ApiResponse<List<UniversityCentralCourseResponse>> listUniversityCourses(
            @PathVariable Long universityId) {
        return ApiResponse.success(
                "University course associations retrieved successfully.",
                centralCatalogService.listUniversityCourses(universityId));
    }

    @PostMapping("/universities/{universityId}/courses")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Associate a global course with a university")
    public ApiResponse<UniversityCentralCourseResponse> associateUniversityCourse(
            @PathVariable Long universityId,
            @Valid @RequestBody AssociateUniversityCourseRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Course associated with university successfully.",
                centralCatalogService.associateUniversityCourse(universityId, request, httpRequest));
    }

    @PatchMapping("/universities/{universityId}/courses/{associationId}")
    @Operation(summary = "Update a university course association")
    public ApiResponse<UniversityCentralCourseResponse> updateUniversityCourseAssociation(
            @PathVariable Long universityId,
            @PathVariable Long associationId,
            @Valid @RequestBody UpdateUniversityCourseAssociationRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "University course association updated successfully.",
                centralCatalogService.updateUniversityCourseAssociation(universityId, associationId, request, httpRequest));
    }

    @DeleteMapping("/universities/{universityId}/courses/{associationId}")
    @Operation(summary = "Remove a university course association")
    public ApiResponse<Void> removeUniversityCourseAssociation(
            @PathVariable Long universityId,
            @PathVariable Long associationId,
            HttpServletRequest httpRequest) {
        centralCatalogService.removeUniversityCourseAssociation(universityId, associationId, httpRequest);
        return ApiResponse.success("University course association removed successfully.", null);
    }

    @GetMapping("/central-catalog/subjects")
    @Operation(summary = "List central subjects")
    public ApiResponse<PageResponse<CentralSubjectResponse>> listCentralSubjects(
            @RequestParam(required = false) Long universityId,
            @RequestParam(required = false) AcademicRecordStatus status,
            @RequestParam(required = false) AcademicUnitType unitType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Central subjects retrieved successfully.",
                centralCatalogService.listCentralSubjects(universityId, status, unitType, search, page, size));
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

    @PutMapping("/central-catalog/curricula/{curriculumId}")
    @Operation(summary = "Update a draft central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> updateCentralCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody UpdateCentralCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template updated successfully.",
                centralCatalogService.updateCentralCurriculum(curriculumId, request, httpRequest));
    }

    @DeleteMapping("/central-catalog/curricula/{curriculumId}")
    @Operation(summary = "Delete a draft central curriculum template")
    public ApiResponse<Void> deleteDraftCentralCurriculum(
            @PathVariable Long curriculumId,
            @RequestParam Long expectedVersion,
            HttpServletRequest httpRequest) {
        centralCatalogService.deleteDraftCentralCurriculum(curriculumId, expectedVersion, httpRequest);
        return ApiResponse.success("Central curriculum draft deleted successfully.", null);
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/clone")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Clone a central curriculum template into a new editable draft")
    public ApiResponse<CentralCurriculumDetailResponse> cloneCentralCurriculum(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CloneCentralCurriculumRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template cloned successfully.",
                centralCatalogService.cloneCentralCurriculum(curriculumId, request, httpRequest));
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

    @PutMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}")
    @Operation(summary = "Update a semester in a draft central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> updateCentralSemester(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @Valid @RequestBody UpdateCentralSemesterRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central semester updated successfully.",
                centralCatalogService.updateCentralSemester(curriculumId, semesterId, request, httpRequest));
    }

    @DeleteMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}")
    @Operation(summary = "Delete an empty semester from a draft central curriculum template")
    public ApiResponse<CentralCurriculumDetailResponse> deleteCentralSemester(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @RequestParam Long expectedCurriculumVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central semester deleted successfully.",
                centralCatalogService.deleteCentralSemester(curriculumId, semesterId, expectedCurriculumVersion, httpRequest));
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

    @PutMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/elective-groups/{groupId}")
    @Operation(summary = "Update an elective group in a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> updateCentralElectiveGroup(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @PathVariable Long groupId,
            @Valid @RequestBody UpdateCentralElectiveGroupRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central elective group updated successfully.",
                centralCatalogService.updateCentralElectiveGroup(curriculumId, semesterId, groupId, request, httpRequest));
    }

    @DeleteMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/elective-groups/{groupId}")
    @Operation(summary = "Delete an unused elective group from a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> deleteCentralElectiveGroup(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @PathVariable Long groupId,
            @RequestParam Long expectedCurriculumVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central elective group deleted successfully.",
                centralCatalogService.deleteCentralElectiveGroup(curriculumId, semesterId, groupId, expectedCurriculumVersion, httpRequest));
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

    @PutMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/subjects/{assignmentId}")
    @Operation(summary = "Update a central subject assignment in a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> updateCentralAssignment(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @PathVariable Long assignmentId,
            @Valid @RequestBody UpdateCentralCurriculumSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject assignment updated successfully.",
                centralCatalogService.updateCentralAssignment(curriculumId, semesterId, assignmentId, request, httpRequest));
    }

    @DeleteMapping("/central-catalog/curricula/{curriculumId}/semesters/{semesterId}/subjects/{assignmentId}")
    @Operation(summary = "Remove a central subject assignment from a draft central semester")
    public ApiResponse<CentralCurriculumDetailResponse> removeCentralAssignment(
            @PathVariable Long curriculumId,
            @PathVariable Long semesterId,
            @PathVariable Long assignmentId,
            @RequestParam Long expectedCurriculumVersion,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central subject assignment removed successfully.",
                centralCatalogService.removeCentralAssignment(curriculumId, semesterId, assignmentId, expectedCurriculumVersion, httpRequest));
    }

    @PostMapping("/central-catalog/curricula/{curriculumId}/mark-default")
    @Operation(summary = "Mark a draft central curriculum template as PLATFORM_DEFAULT")
    public ApiResponse<CentralCurriculumDetailResponse> markAsPlatformDefault(
            @PathVariable Long curriculumId,
            @Valid @RequestBody CurriculumVersionRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Central curriculum template marked as platform default.",
                centralCatalogService.markAsPlatformDefault(curriculumId, request, httpRequest));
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
    @Operation(summary = "Retired: academic deviation authorizations are no longer required")
    public ApiResponse<DeviationAuthorizationResponse> authorizeDeviation(
            @PathVariable Long collegeId,
            @PathVariable Long curriculumId,
            @Valid @RequestBody AuthorizeDeviationRequest request,
            HttpServletRequest httpRequest) {
        throw new AppException(
                "DEVIATION_AUTHORIZATION_RETIRED",
                "Academic deviation authorization has been retired; colleges may manage draft curricula directly.",
                HttpStatus.GONE);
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

    @GetMapping("/central-catalog/subject-requests")
    @Operation(summary = "List global catalog subject contribution requests")
    public ApiResponse<PageResponse<CentralSubjectRequestResponse>> listSubjectRequests(
            @RequestParam(required = false) CentralSubjectRequestStatus status,
            @RequestParam(required = false) AcademicUnitType unitType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(
                "Subject requests retrieved successfully.",
                subjectContributionService.listRequests(status, unitType, search, page, size));
    }

    @GetMapping("/central-catalog/subject-requests/pending-count")
    @Operation(summary = "Get pending global catalog subject contribution request count")
    public ApiResponse<java.util.Map<String, Long>> getPendingSubjectRequestCount() {
        return ApiResponse.success(
                "Pending subject request count retrieved successfully.",
                java.util.Map.of("pendingCount", subjectContributionService.getPendingCount()));
    }

    @PostMapping("/central-catalog/subject-requests/{id}/approve")
    @Operation(summary = "Approve a subject request and create a new global central subject")
    public ApiResponse<CentralSubjectRequestResponse> approveSubjectRequest(
            @PathVariable Long id,
            @Valid @RequestBody ApproveCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject request approved and global subject created.",
                subjectContributionService.approveAndCreateGlobal(id, request, httpRequest));
    }

    @PostMapping("/central-catalog/subject-requests/{id}/match")
    @Operation(summary = "Match a subject request to an existing global central subject")
    public ApiResponse<CentralSubjectRequestResponse> matchSubjectRequest(
            @PathVariable Long id,
            @Valid @RequestBody MatchCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject request matched to existing global subject.",
                subjectContributionService.matchExistingGlobal(id, request, httpRequest));
    }

    @PostMapping("/central-catalog/subject-requests/{id}/reject")
    @Operation(summary = "Reject a subject request with reason")
    public ApiResponse<CentralSubjectRequestResponse> rejectSubjectRequest(
            @PathVariable Long id,
            @Valid @RequestBody RejectCentralSubjectRequest request,
            HttpServletRequest httpRequest) {
        return ApiResponse.success(
                "Subject request rejected.",
                subjectContributionService.rejectRequest(id, request, httpRequest));
    }
}
