import { apiClient } from './api';
import type { ApiResponse, PageResponse } from '@/types';
import type {
  AllocateSectionMentorRequest,
  BatchSectionListParams,
  BatchSectionResponse,
  CourseBatchListParams,
  CourseBatchResponse,
  CourseBatchSummaryResponse,
  CreateBatchSectionRequest,
  CreateCourseBatchRequest,
  CreateMentorRequest,
  MentorListParams,
  MentorResponse,
  SectionMentorAllocationResponse,
  UpdateBatchSectionRequest,
  UpdateCourseBatchRequest,
  UpdateMentorRequest,
} from '@/types/batchSectionMentor';

export const batchSectionMentorService = {
  getBatchSummary: async (): Promise<CourseBatchSummaryResponse> => {
    const res = await apiClient.get<ApiResponse<CourseBatchSummaryResponse>>('/college/batches/summary');
    return res.data.data;
  },

  listBatches: async (params?: CourseBatchListParams): Promise<PageResponse<CourseBatchResponse>> => {
    const clean: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) clean.search = params.search.trim();
    if (params?.courseId) clean.courseId = params.courseId;
    if (params?.academicYearId) clean.academicYearId = params.academicYearId;
    if (params?.status) clean.status = params.status;
    const res = await apiClient.get<ApiResponse<PageResponse<CourseBatchResponse>>>('/college/batches', {
      params: clean,
    });
    return res.data.data;
  },

  getBatch: async (batchId: number): Promise<CourseBatchResponse> => {
    const res = await apiClient.get<ApiResponse<CourseBatchResponse>>(`/college/batches/${batchId}`);
    return res.data.data;
  },

  createBatch: async (payload: CreateCourseBatchRequest): Promise<CourseBatchResponse> => {
    const res = await apiClient.post<ApiResponse<CourseBatchResponse>>('/college/batches', payload);
    return res.data.data;
  },

  updateBatch: async (batchId: number, payload: UpdateCourseBatchRequest): Promise<CourseBatchResponse> => {
    const res = await apiClient.put<ApiResponse<CourseBatchResponse>>(`/college/batches/${batchId}`, payload);
    return res.data.data;
  },

  closeBatch: async (batchId: number, expectedVersion: number): Promise<CourseBatchResponse> => {
    const res = await apiClient.post<ApiResponse<CourseBatchResponse>>(`/college/batches/${batchId}/close`, {
      expectedVersion,
    });
    return res.data.data;
  },

  listSections: async (params?: BatchSectionListParams): Promise<PageResponse<BatchSectionResponse>> => {
    const clean: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.batchId) clean.batchId = params.batchId;
    if (params?.search?.trim()) clean.search = params.search.trim();
    if (params?.status) clean.status = params.status;
    const res = await apiClient.get<ApiResponse<PageResponse<BatchSectionResponse>>>('/college/sections', {
      params: clean,
    });
    return res.data.data;
  },

  getSection: async (sectionId: number): Promise<BatchSectionResponse> => {
    const res = await apiClient.get<ApiResponse<BatchSectionResponse>>(`/college/sections/${sectionId}`);
    return res.data.data;
  },

  createSection: async (batchId: number, payload: CreateBatchSectionRequest): Promise<BatchSectionResponse> => {
    const res = await apiClient.post<ApiResponse<BatchSectionResponse>>(
      `/college/batches/${batchId}/sections`,
      payload
    );
    return res.data.data;
  },

  updateSection: async (sectionId: number, payload: UpdateBatchSectionRequest): Promise<BatchSectionResponse> => {
    const res = await apiClient.put<ApiResponse<BatchSectionResponse>>(
      `/college/sections/${sectionId}`,
      payload
    );
    return res.data.data;
  },

  deleteSection: async (sectionId: number): Promise<void> => {
    await apiClient.delete(`/college/sections/${sectionId}`);
  },

  listMentors: async (params?: MentorListParams): Promise<PageResponse<MentorResponse>> => {
    const clean: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 20,
    };
    if (params?.search?.trim()) clean.search = params.search.trim();
    if (params?.status) clean.status = params.status;
    const res = await apiClient.get<ApiResponse<PageResponse<MentorResponse>>>('/college/mentors', {
      params: clean,
    });
    return res.data.data;
  },

  createMentor: async (payload: CreateMentorRequest): Promise<MentorResponse> => {
    const res = await apiClient.post<ApiResponse<MentorResponse>>('/college/mentors', payload);
    return res.data.data;
  },

  updateMentor: async (mentorId: number, payload: UpdateMentorRequest): Promise<MentorResponse> => {
    const res = await apiClient.put<ApiResponse<MentorResponse>>(`/college/mentors/${mentorId}`, payload);
    return res.data.data;
  },

  listSectionAllocations: async (sectionId: number): Promise<SectionMentorAllocationResponse[]> => {
    const res = await apiClient.get<ApiResponse<SectionMentorAllocationResponse[]>>(
      `/college/sections/${sectionId}/mentors`
    );
    return res.data.data;
  },

  allocateMentor: async (
    sectionId: number,
    payload: AllocateSectionMentorRequest
  ): Promise<SectionMentorAllocationResponse> => {
    const res = await apiClient.post<ApiResponse<SectionMentorAllocationResponse>>(
      `/college/sections/${sectionId}/mentors`,
      payload
    );
    return res.data.data;
  },

  closeAllocation: async (
    sectionId: number,
    allocationId: number,
    expectedVersion: number
  ): Promise<SectionMentorAllocationResponse> => {
    const res = await apiClient.post<ApiResponse<SectionMentorAllocationResponse>>(
      `/college/sections/${sectionId}/mentors/${allocationId}/close`,
      { expectedVersion }
    );
    return res.data.data;
  },
};
