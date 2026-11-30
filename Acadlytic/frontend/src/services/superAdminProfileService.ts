import { apiClient } from './api';
import type {
  ApiResponse,
  SuperAdminProfileResponse,
  UpdateSuperAdminProfileRequest,
} from '@/types';

export const superAdminProfileService = {
  async getOwnProfile(): Promise<SuperAdminProfileResponse> {
    const response = await apiClient.get<
      ApiResponse<SuperAdminProfileResponse>
    >('/super-admin/profile');
    return response.data.data!;
  },

  async updateOwnProfile(
    payload: UpdateSuperAdminProfileRequest
  ): Promise<SuperAdminProfileResponse> {
    const response = await apiClient.put<
      ApiResponse<SuperAdminProfileResponse>
    >('/super-admin/profile', payload);
    return response.data.data!;
  },
};
