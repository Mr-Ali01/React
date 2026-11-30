import { apiClient } from './api';
import type {
  ApiResponse,
  CollegeAdminProfileResponse,
  UpdateOwnCollegeProfileRequest,
} from '@/types';

export const collegeProfileService = {
  async getOwnProfile(): Promise<CollegeAdminProfileResponse> {
    const response = await apiClient.get<
      ApiResponse<CollegeAdminProfileResponse>
    >('/college/profile');
    return response.data.data!;
  },

  async updateOwnProfile(
    payload: UpdateOwnCollegeProfileRequest
  ): Promise<CollegeAdminProfileResponse> {
    const response = await apiClient.put<
      ApiResponse<CollegeAdminProfileResponse>
    >('/college/profile', payload);
    return response.data.data!;
  },
};
