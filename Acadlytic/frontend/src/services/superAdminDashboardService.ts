import { apiClient } from './api';
import type { ApiResponse, SuperAdminDashboardSummaryResponse } from '@/types';

export const superAdminDashboardService = {
  async getSummary(): Promise<SuperAdminDashboardSummaryResponse> {
    const response = await apiClient.get<
      ApiResponse<SuperAdminDashboardSummaryResponse>
    >('/super-admin/dashboard/summary');
    return response.data.data!;
  },
};
