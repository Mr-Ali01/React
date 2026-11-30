import { apiClient } from './api';
import type {
  ApiResponse,
  AssignCollegeAdminRequest,
  AssignCollegeAdminResponse,
  CollegeListParams,
  PageResponse,
  ResendInvitationResponse,
  SuperAdminCollegeDetailResponse,
  SuperAdminCollegeSummaryResponse,
  UpdateCollegeProfileRequest,
  UpdateCollegeStatusRequest,
} from '@/types';

export const collegeManagementService = {
  async listColleges(
    params: CollegeListParams = {}
  ): Promise<PageResponse<SuperAdminCollegeSummaryResponse>> {
    const cleanParams: Record<string, string | number> = {
      page: params.page ?? 0,
      size: params.size ?? 20,
      sortBy: params.sortBy ?? 'createdAt',
      sortDirection: params.sortDirection ?? 'ASC',
    };
    if (params.search?.trim()) cleanParams.search = params.search.trim();
    if (params.status) cleanParams.status = params.status;
    if (params.approvalStatus) cleanParams.approvalStatus = params.approvalStatus;
    if (params.affiliatedUniversity?.trim()) {
      cleanParams.affiliatedUniversity = params.affiliatedUniversity.trim();
    }
    if (params.city?.trim()) cleanParams.city = params.city.trim();
    if (params.state?.trim()) cleanParams.state = params.state.trim();

    const response = await apiClient.get<
      ApiResponse<PageResponse<SuperAdminCollegeSummaryResponse>>
    >('/super-admin/colleges', { params: cleanParams });
    return response.data.data!;
  },

  async getCollegeById(id: number): Promise<SuperAdminCollegeDetailResponse> {
    const response = await apiClient.get<
      ApiResponse<SuperAdminCollegeDetailResponse>
    >(`/super-admin/colleges/${id}`);
    return response.data.data!;
  },

  async updateCollegeStatus(
    id: number,
    payload: UpdateCollegeStatusRequest
  ): Promise<SuperAdminCollegeDetailResponse> {
    const response = await apiClient.patch<
      ApiResponse<SuperAdminCollegeDetailResponse>
    >(`/super-admin/colleges/${id}/status`, payload);
    return response.data.data!;
  },

  async updateCollegeProfile(
    id: number,
    payload: UpdateCollegeProfileRequest
  ): Promise<SuperAdminCollegeDetailResponse> {
    const response = await apiClient.put<
      ApiResponse<SuperAdminCollegeDetailResponse>
    >(`/super-admin/colleges/${id}`, payload);
    return response.data.data!;
  },

  async assignCollegeAdmin(
    id: number,
    payload: AssignCollegeAdminRequest
  ): Promise<AssignCollegeAdminResponse> {
    const response = await apiClient.put<
      ApiResponse<AssignCollegeAdminResponse>
    >(`/super-admin/colleges/${id}/admin`, payload);
    return response.data.data!;
  },

  async resendAdminInvitation(id: number): Promise<ResendInvitationResponse> {
    const response = await apiClient.post<
      ApiResponse<ResendInvitationResponse>
    >(`/super-admin/colleges/${id}/admin/resend-invitation`);
    return response.data.data!;
  },
};
