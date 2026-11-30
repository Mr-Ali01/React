package com.acadlytic.modules.colleges.controller;

import com.acadlytic.common.response.ApiResponse;
import com.acadlytic.modules.colleges.dto.InviteCollegeAdminRequest;
import com.acadlytic.modules.colleges.dto.TargetAdminActionRequest;
import com.acadlytic.modules.colleges.dto.TenantAdminStateResponse;
import com.acadlytic.modules.colleges.service.TenantAdminManagementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/college/administrators")
@PreAuthorize("hasRole('COLLEGE_OWNER')")
@Tag(name = "Tenant Administrator Management", description = "Owner-controlled delegated administrator lifecycle operations")
public class TenantAdminManagementController {

    private final TenantAdminManagementService service;

    public TenantAdminManagementController(TenantAdminManagementService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Retrieve authoritative institutional owner, delegated administrator, and pending invitation state")
    public ApiResponse<TenantAdminStateResponse> getAdministratorState() {
        return ApiResponse.success(service.getAdministratorState());
    }

    @PostMapping("/invite")
    @Operation(summary = "Invite or reinstate a delegated COLLEGE_ADMIN")
    public ApiResponse<TenantAdminStateResponse> inviteAdministrator(
            @Valid @RequestBody InviteCollegeAdminRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.success("Administrator invitation sent successfully.", service.inviteAdministrator(request, httpRequest));
    }

    @PostMapping("/pending-invitation/resend")
    @Operation(summary = "Resend the current pending administrator invitation")
    public ApiResponse<TenantAdminStateResponse> resendPendingInvitation(
            @Valid @RequestBody TargetAdminActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.success("Administrator invitation resent successfully.", service.resendPendingInvitation(request, httpRequest));
    }

    @DeleteMapping("/pending-invitation")
    @Operation(summary = "Cancel the current pending administrator invitation")
    public ApiResponse<TenantAdminStateResponse> cancelPendingInvitation(
            @RequestParam("expectedCollegeVersion") Long expectedCollegeVersion,
            @RequestParam("expectedTargetUserId") Long expectedTargetUserId,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.success("Pending administrator invitation cancelled.", service.cancelPendingInvitation(expectedCollegeVersion, expectedTargetUserId, httpRequest));
    }

    @PostMapping("/active/revoke")
    @Operation(summary = "Revoke access for the currently assigned delegated COLLEGE_ADMIN")
    public ApiResponse<TenantAdminStateResponse> revokeActiveAdministrator(
            @Valid @RequestBody TargetAdminActionRequest request,
            HttpServletRequest httpRequest
    ) {
        return ApiResponse.success("Administrator access revoked.", service.revokeActiveAdministrator(request, httpRequest));
    }
}
