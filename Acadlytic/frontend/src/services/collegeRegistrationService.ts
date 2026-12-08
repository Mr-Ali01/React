import { apiClient } from '@/services/api';
import {
  ApiResponse,
  CollegeRegistrationResponse,
  RegisterCollegeRequest,
} from '@/types';
import type { UniversityResponse } from '@/types/centralAcademic';

/**
 * Service for public college registration intake (Phase 03, Module 3.1B + Module 5.6C).
 */
export const collegeRegistrationService = {
  async listPublicUniversities(): Promise<UniversityResponse[]> {
    const response = await apiClient.get<ApiResponse<UniversityResponse[]>>(
      '/public/universities'
    );
    return response.data.data ?? [];
  },

  async registerCollege(
    payload: RegisterCollegeRequest
  ): Promise<CollegeRegistrationResponse> {
    const response = await apiClient.post<
      ApiResponse<CollegeRegistrationResponse>
    >('/college-registrations', payload);
    return response.data.data;
  },
};
