import { apiClient } from './api';
import type {
  ApiResponse,
  CollegeAccountProfileResponse,
  UpdateCollegeAccountProfileRequest,
} from '@/types';

export const collegeAccountProfileService = {
  async getOwnAccountProfile(): Promise<CollegeAccountProfileResponse> {
    const response = await apiClient.get<
      ApiResponse<CollegeAccountProfileResponse>
    >('/college/account/profile');
    return response.data.data!;
  },

  async updateOwnAccountProfile(
    payload: UpdateCollegeAccountProfileRequest
  ): Promise<CollegeAccountProfileResponse> {
    const response = await apiClient.put<
      ApiResponse<CollegeAccountProfileResponse>
    >('/college/account/profile', payload);
    return response.data.data!;
  },
};
