import { apiClient } from './api';
import type {
  ApiResponse,
  InviteCollegeAdminRequest,
  TargetAdminActionRequest,
  TenantAdminStateResponse,
} from '@/types';

export const tenantAdminService = {
  getAdministratorState: async (): Promise<TenantAdminStateResponse> => {
    const response = await apiClient.get<ApiResponse<TenantAdminStateResponse>>(
      '/college/administrators'
    );
    return response.data.data;
  },

  inviteAdministrator: async (
    payload: InviteCollegeAdminRequest
  ): Promise<TenantAdminStateResponse> => {
    const response = await apiClient.post<ApiResponse<TenantAdminStateResponse>>(
      '/college/administrators/invite',
      payload
    );
    return response.data.data;
  },

  resendPendingInvitation: async (
    payload: TargetAdminActionRequest
  ): Promise<TenantAdminStateResponse> => {
    const response = await apiClient.post<ApiResponse<TenantAdminStateResponse>>(
      '/college/administrators/pending-invitation/resend',
      payload
    );
    return response.data.data;
  },

  cancelPendingInvitation: async (
    expectedCollegeVersion: number,
    expectedTargetUserId: number
  ): Promise<TenantAdminStateResponse> => {
    const response = await apiClient.delete<ApiResponse<TenantAdminStateResponse>>(
      '/college/administrators/pending-invitation',
      {
        params: { expectedCollegeVersion, expectedTargetUserId },
      }
    );
    return response.data.data;
  },

  revokeActiveAdministrator: async (
    payload: TargetAdminActionRequest
  ): Promise<TenantAdminStateResponse> => {
    const response = await apiClient.post<ApiResponse<TenantAdminStateResponse>>(
      '/college/administrators/active/revoke',
      payload
    );
    return response.data.data;
  },
};
