import { apiClient } from './api';
import type { ApiResponse, PageResponse } from '@/types';
import type {
  AcademicYearListParams,
  AcademicYearResponse,
  AcademicYearSummaryResponse,
  AcademicYearVersionRequest,
  CreateAcademicYearRequest,
  UpdateAcademicYearRequest,
} from '@/types/academicYears';

export const academicYearService = {
  getSummary: async (): Promise<AcademicYearSummaryResponse> => {
    const response = await apiClient.get<ApiResponse<AcademicYearSummaryResponse>>(
      '/college/academic-years/summary'
    );
    return response.data.data;
  },

  list: async (params?: AcademicYearListParams): Promise<PageResponse<AcademicYearResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) cleanParams.search = params.search.trim();
    if (params?.status) cleanParams.status = params.status;

    const response = await apiClient.get<ApiResponse<PageResponse<AcademicYearResponse>>>(
      '/college/academic-years',
      { params: cleanParams }
    );
    return response.data.data;
  },

  getById: async (academicYearId: number): Promise<AcademicYearResponse> => {
    const response = await apiClient.get<ApiResponse<AcademicYearResponse>>(
      `/college/academic-years/${academicYearId}`
    );
    return response.data.data;
  },

  create: async (payload: CreateAcademicYearRequest): Promise<AcademicYearResponse> => {
    const response = await apiClient.post<ApiResponse<AcademicYearResponse>>(
      '/college/academic-years',
      payload
    );
    return response.data.data;
  },

  update: async (
    academicYearId: number,
    payload: UpdateAcademicYearRequest
  ): Promise<AcademicYearResponse> => {
    const response = await apiClient.put<ApiResponse<AcademicYearResponse>>(
      `/college/academic-years/${academicYearId}`,
      payload
    );
    return response.data.data;
  },

  setCurrent: async (
    academicYearId: number,
    payload: AcademicYearVersionRequest
  ): Promise<AcademicYearResponse> => {
    const response = await apiClient.post<ApiResponse<AcademicYearResponse>>(
      `/college/academic-years/${academicYearId}/set-current`,
      payload
    );
    return response.data.data;
  },

  close: async (
    academicYearId: number,
    payload: AcademicYearVersionRequest
  ): Promise<AcademicYearResponse> => {
    const response = await apiClient.post<ApiResponse<AcademicYearResponse>>(
      `/college/academic-years/${academicYearId}/close`,
      payload
    );
    return response.data.data;
  },
};
