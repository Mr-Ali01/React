import { apiClient } from './api';
import type { ApiResponse, PageResponse } from '@/types';
import type {
  AcademicSummaryResponse,
  AdoptCourseRequest,
  AdoptTemplateRequest,
  CentralCatalogDiscoveryResponse,
  CentralCatalogListParams,
  CloneCurriculumRequest,
  CourseDetailResponse,
  CourseListParams,
  CourseSummaryResponse,
  CreateCourseRequest,
  CreateCurriculumRequest,
  CreateCurriculumSubjectRequest,
  CreateElectiveGroupRequest,
  CreateSemesterRequest,
  CreateSubjectRequest,
  CurriculumDetailResponse,
  CurriculumMutationResponse,
  CurriculumSubjectResponse,
  CurriculumSummaryResponse,
  CurriculumVersionRequest,
  ElectiveGroupResponse,
  InlineCreateCurriculumSubjectRequest,
  InlineReplaceCurriculumSubjectRequest,
  SemesterDetailResponse,
  SubjectListParams,
  SubjectResponse,
  UpdateAcademicStatusRequest,
  UpdateCourseRequest,
  UpdateCurriculumRequest,
  UpdateCurriculumSubjectRequest,
  UpdateElectiveGroupRequest,
  UpdateSemesterRequest,
  UpdateSubjectRequest,
} from '@/types/academic';
import type {
  CentralCurriculumDetailResponse,
  DeviationAuthorizationResponse,
} from '@/types/centralAcademic';

export const academicService = {
  getSummary: async (): Promise<AcademicSummaryResponse> => {
    const response = await apiClient.get<ApiResponse<AcademicSummaryResponse>>('/academic/summary');
    return response.data.data;
  },

  listCourses: async (params?: CourseListParams): Promise<PageResponse<CourseSummaryResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) cleanParams.search = params.search.trim();
    if (params?.status) cleanParams.status = params.status;
    if (params?.degreeType) cleanParams.degreeType = params.degreeType;
    const response = await apiClient.get<ApiResponse<PageResponse<CourseSummaryResponse>>>(
      '/academic/courses',
      { params: cleanParams }
    );
    return response.data.data;
  },

  getCourseDetail: async (courseId: number): Promise<CourseDetailResponse> => {
    const response = await apiClient.get<ApiResponse<CourseDetailResponse>>(
      `/academic/courses/${courseId}`
    );
    return response.data.data;
  },

  createCourse: async (payload: CreateCourseRequest): Promise<CourseDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CourseDetailResponse>>('/academic/courses', payload);
    return response.data.data;
  },

  updateCourse: async (
    courseId: number,
    payload: UpdateCourseRequest
  ): Promise<CourseDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CourseDetailResponse>>(
      `/academic/courses/${courseId}`,
      payload
    );
    return response.data.data;
  },

  updateCourseStatus: async (
    courseId: number,
    payload: UpdateAcademicStatusRequest
  ): Promise<CourseDetailResponse> => {
    const response = await apiClient.patch<ApiResponse<CourseDetailResponse>>(
      `/academic/courses/${courseId}/status`,
      payload
    );
    return response.data.data;
  },

  deleteCourse: async (courseId: number, expectedVersion: number): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(`/academic/courses/${courseId}`, {
      params: { expectedVersion },
    });
  },

  createCurriculum: async (
    courseId: number,
    payload: CreateCurriculumRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/courses/${courseId}/curricula`,
      payload
    );
    return response.data.data;
  },

  getCurriculumDetail: async (curriculumId: number): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.get<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}`
    );
    return response.data.data;
  },

  updateDraftCurriculum: async (
    curriculumId: number,
    payload: UpdateCurriculumRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}`,
      payload
    );
    return response.data.data;
  },

  cloneCurriculum: async (
    curriculumId: number,
    payload: CloneCurriculumRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}/clone`,
      payload
    );
    return response.data.data;
  },

  refreshSnapshots: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}/refresh-snapshots`,
      payload
    );
    return response.data.data;
  },

  publishCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}/publish`,
      payload
    );
    return response.data.data;
  },

  reopenCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}/reopen`,
      payload
    );
    return response.data.data;
  },

  archiveCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumDetailResponse>>(
      `/academic/curricula/${curriculumId}/archive`,
      payload
    );
    return response.data.data;
  },

  deleteDraftCurriculum: async (
    curriculumId: number,
    expectedCurriculumVersion: number
  ): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(`/academic/curricula/${curriculumId}`, {
      params: { expectedCurriculumVersion },
    });
  },

  createSemester: async (
    curriculumId: number,
    payload: CreateSemesterRequest
  ): Promise<CurriculumMutationResponse<SemesterDetailResponse>> => {
    const response = await apiClient.post<ApiResponse<CurriculumMutationResponse<SemesterDetailResponse>>>(
      `/academic/curricula/${curriculumId}/semesters`,
      payload
    );
    return response.data.data;
  },

  updateSemester: async (
    curriculumId: number,
    semesterId: number,
    payload: UpdateSemesterRequest
  ): Promise<CurriculumMutationResponse<SemesterDetailResponse>> => {
    const response = await apiClient.put<ApiResponse<CurriculumMutationResponse<SemesterDetailResponse>>>(
      `/academic/curricula/${curriculumId}/semesters/${semesterId}`,
      payload
    );
    return response.data.data;
  },

  deleteSemester: async (
    curriculumId: number,
    semesterId: number,
    expectedCurriculumVersion: number,
    expectedVersion: number
  ): Promise<CurriculumMutationResponse<void>> => {
    const response = await apiClient.delete<ApiResponse<CurriculumMutationResponse<void>>>(
      `/academic/curricula/${curriculumId}/semesters/${semesterId}`,
      { params: { expectedCurriculumVersion, expectedVersion } }
    );
    return response.data.data;
  },

  createElectiveGroup: async (
    semesterId: number,
    payload: CreateElectiveGroupRequest
  ): Promise<CurriculumMutationResponse<ElectiveGroupResponse>> => {
    const response = await apiClient.post<ApiResponse<CurriculumMutationResponse<ElectiveGroupResponse>>>(
      `/academic/semesters/${semesterId}/elective-groups`,
      payload
    );
    return response.data.data;
  },

  updateElectiveGroup: async (
    semesterId: number,
    groupId: number,
    payload: UpdateElectiveGroupRequest
  ): Promise<CurriculumMutationResponse<ElectiveGroupResponse>> => {
    const response = await apiClient.put<ApiResponse<CurriculumMutationResponse<ElectiveGroupResponse>>>(
      `/academic/semesters/${semesterId}/elective-groups/${groupId}`,
      payload
    );
    return response.data.data;
  },

  deleteElectiveGroup: async (
    semesterId: number,
    groupId: number,
    expectedCurriculumVersion: number,
    expectedVersion: number
  ): Promise<CurriculumMutationResponse<void>> => {
    const response = await apiClient.delete<ApiResponse<CurriculumMutationResponse<void>>>(
      `/academic/semesters/${semesterId}/elective-groups/${groupId}`,
      { params: { expectedCurriculumVersion, expectedVersion } }
    );
    return response.data.data;
  },

  assignSubject: async (
    semesterId: number,
    payload: CreateCurriculumSubjectRequest
  ): Promise<CurriculumMutationResponse<CurriculumSubjectResponse>> => {
    const response = await apiClient.post<ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>>>(
      `/academic/semesters/${semesterId}/subjects`,
      payload
    );
    return response.data.data;
  },

  createAndAssignSubject: async (
    semesterId: number,
    payload: InlineCreateCurriculumSubjectRequest
  ): Promise<CurriculumMutationResponse<CurriculumSubjectResponse>> => {
    const response = await apiClient.post<ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>>>(
      `/academic/semesters/${semesterId}/subjects/inline`,
      payload
    );
    return response.data.data;
  },

  updateAssignment: async (
    semesterId: number,
    assignmentId: number,
    payload: UpdateCurriculumSubjectRequest
  ): Promise<CurriculumMutationResponse<CurriculumSubjectResponse>> => {
    const response = await apiClient.put<ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>>>(
      `/academic/semesters/${semesterId}/subjects/${assignmentId}`,
      payload
    );
    return response.data.data;
  },

  replaceAssignmentWithNewSubject: async (
    semesterId: number,
    assignmentId: number,
    payload: InlineReplaceCurriculumSubjectRequest
  ): Promise<CurriculumMutationResponse<CurriculumSubjectResponse>> => {
    const response = await apiClient.put<ApiResponse<CurriculumMutationResponse<CurriculumSubjectResponse>>>(
      `/academic/semesters/${semesterId}/subjects/${assignmentId}/replace-inline`,
      payload
    );
    return response.data.data;
  },

  removeAssignment: async (
    semesterId: number,
    assignmentId: number,
    expectedCurriculumVersion: number,
    expectedVersion: number
  ): Promise<CurriculumMutationResponse<void>> => {
    const response = await apiClient.delete<ApiResponse<CurriculumMutationResponse<void>>>(
      `/academic/semesters/${semesterId}/subjects/${assignmentId}`,
      { params: { expectedCurriculumVersion, expectedVersion } }
    );
    return response.data.data;
  },

  listSubjects: async (params?: SubjectListParams): Promise<PageResponse<SubjectResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) cleanParams.search = params.search.trim();
    if (params?.unitType) cleanParams.unitType = params.unitType;
    if (params?.status) cleanParams.status = params.status;
    const response = await apiClient.get<ApiResponse<PageResponse<SubjectResponse>>>(
      '/academic/subjects',
      { params: cleanParams }
    );
    return response.data.data;
  },

  createSubject: async (payload: CreateSubjectRequest): Promise<SubjectResponse> => {
    const response = await apiClient.post<ApiResponse<SubjectResponse>>('/academic/subjects', payload);
    return response.data.data;
  },

  updateSubject: async (
    subjectId: number,
    payload: UpdateSubjectRequest
  ): Promise<SubjectResponse> => {
    const response = await apiClient.put<ApiResponse<SubjectResponse>>(
      `/academic/subjects/${subjectId}`,
      payload
    );
    return response.data.data;
  },

  updateSubjectStatus: async (
    subjectId: number,
    payload: UpdateAcademicStatusRequest
  ): Promise<SubjectResponse> => {
    const response = await apiClient.patch<ApiResponse<SubjectResponse>>(
      `/academic/subjects/${subjectId}/status`,
      payload
    );
    return response.data.data;
  },

  deleteSubject: async (subjectId: number, expectedVersion: number): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(`/academic/subjects/${subjectId}`, {
      params: { expectedVersion },
    });
  },

  listCentralCatalogCourses: async (
    params?: CentralCatalogListParams
  ): Promise<CentralCatalogDiscoveryResponse[]> => {
    const cleanParams: Record<string, unknown> = {};
    if (params?.search?.trim()) cleanParams.search = params.search.trim();
    if (params?.degreeType) cleanParams.degreeType = params.degreeType;
    if (params?.courseFamily?.trim()) cleanParams.courseFamily = params.courseFamily.trim();
    const response = await apiClient.get<ApiResponse<CentralCatalogDiscoveryResponse[]>>(
      '/academic/central-catalog/courses',
      { params: cleanParams }
    );
    return response.data.data ?? [];
  },

  adoptCourse: async (payload: AdoptCourseRequest): Promise<CourseDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CourseDetailResponse>>(
      '/academic/courses/adopt',
      payload
    );
    return response.data.data;
  },

  adoptTemplate: async (
    courseId: number,
    payload: AdoptTemplateRequest
  ): Promise<CurriculumSummaryResponse> => {
    const response = await apiClient.post<ApiResponse<CurriculumSummaryResponse>>(
      `/academic/courses/${courseId}/adopt-template`,
      payload
    );
    return response.data.data;
  },

  previewCentralCurriculum: async (
    curriculumId: number
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.get<ApiResponse<CentralCurriculumDetailResponse>>(
      `/academic/central-catalog/curricula/${curriculumId}`
    );
    return response.data.data;
  },

  listActiveCurriculumDeviations: async (
    curriculumId: number
  ): Promise<DeviationAuthorizationResponse[]> => {
    const response = await apiClient.get<ApiResponse<DeviationAuthorizationResponse[]>>(
      `/academic/curricula/${curriculumId}/deviations`
    );
    return response.data.data ?? [];
  },
};
