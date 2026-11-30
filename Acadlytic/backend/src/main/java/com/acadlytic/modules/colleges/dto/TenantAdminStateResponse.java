package com.acadlytic.modules.colleges.dto;

public record TenantAdminStateResponse(
        ActiveAdminSummary owner,
        ActiveAdminSummary activeAdmin,
        PendingAdminSummary pendingInvitation,
        Long collegeVersion,
        boolean canManageAdministrators
) {}
