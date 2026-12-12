import { apiClient } from './api';
import type { ApiResponse, PageResponse } from '@/types';
import type { CurriculumVersionRequest, UpdateAcademicStatusRequest } from '@/types/academic';
import type {
  ApproveCentralSubjectRequest,
  AssociateUniversityCourseRequest,
  AuthorizeDeviationRequest,
  CentralCourseListParams,
  CentralCourseResponse,
  CentralCurriculumDetailResponse,
  CentralCurriculumSummaryResponse,
  CentralSubjectListParams,
  CentralSubjectRequestListParams,
  CentralSubjectRequestResponse,
  CentralSubjectResponse,
  CloneCentralCurriculumRequest,
  CreateCentralCourseRequest,
  CreateCentralCurriculumRequest,
  CreateCentralCurriculumSubjectRequest,
  CreateCentralElectiveGroupRequest,
  CreateCentralSemesterRequest,
  CreateCentralSubjectRequest,
  CreateUniversityRequest,
  DeviationAuthorizationResponse,
  MatchCentralSubjectRequest,
  ReconcileCollegeUniversityRequest,
  ReconcileCollegeUniversityResponse,
  RejectCentralSubjectRequest,
  SuperAdminDeviationCurriculumResponse,
  SuperAdminDeviationSubjectResponse,
  UniversityCentralCourseResponse,
  UniversityListParams,
  UniversityResponse,
  UpdateCentralCourseRequest,
  UpdateCentralCurriculumRequest,
  UpdateCentralCurriculumSubjectRequest,
  UpdateCentralElectiveGroupRequest,
  UpdateCentralSemesterRequest,
  UpdateCentralSubjectRequest,
  UpdateUniversityCourseAssociationRequest,
  UpdateUniversityRequest,
} from '@/types/centralAcademic';

export const centralAcademicService = {
  // ==========================================
  // Universities (A1, A2)
  // ==========================================
  listUniversities: async (
    params: UniversityListParams = {}
  ): Promise<PageResponse<UniversityResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params.page ?? 0,
      size: params.size ?? 20,
    };
    if (params.search?.trim()) cleanParams.search = params.search.trim();
    if (params.status) cleanParams.status = params.status;
    const response = await apiClient.get<ApiResponse<PageResponse<UniversityResponse>>>(
      '/super-admin/universities',
      { params: cleanParams }
    );
    return response.data.data!;
  },

  getUniversity: async (id: number): Promise<UniversityResponse> => {
    const response = await apiClient.get<ApiResponse<UniversityResponse>>(
      `/super-admin/universities/${id}`
    );
    return response.data.data!;
  },

  createUniversity: async (payload: CreateUniversityRequest): Promise<UniversityResponse> => {
    const response = await apiClient.post<ApiResponse<UniversityResponse>>(
      '/super-admin/universities',
      payload
    );
    return response.data.data!;
  },

  updateUniversity: async (
    id: number,
    payload: UpdateUniversityRequest
  ): Promise<UniversityResponse> => {
    const response = await apiClient.put<ApiResponse<UniversityResponse>>(
      `/super-admin/universities/${id}`,
      payload
    );
    return response.data.data!;
  },

  updateUniversityStatus: async (
    id: number,
    payload: UpdateAcademicStatusRequest
  ): Promise<UniversityResponse> => {
    const response = await apiClient.patch<ApiResponse<UniversityResponse>>(
      `/super-admin/universities/${id}/status`,
      payload
    );
    return response.data.data!;
  },

  // ==========================================
  // Affiliation Reconciliation (A7)
  // ==========================================
  reconcileCollegeUniversity: async (
    collegeId: number,
    payload: ReconcileCollegeUniversityRequest
  ): Promise<ReconcileCollegeUniversityResponse> => {
    const response = await apiClient.patch<ApiResponse<ReconcileCollegeUniversityResponse>>(
      `/super-admin/colleges/${collegeId}/university`,
      payload
    );
    return response.data.data!;
  },

  // ==========================================
  // Central Courses (A3, A4)
  // ==========================================
  listCentralCourses: async (
    params: CentralCourseListParams = {}
  ): Promise<PageResponse<CentralCourseResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params.page ?? 0,
      size: params.size ?? 20,
    };
    if (params.universityId) cleanParams.universityId = params.universityId;
    if (params.status) cleanParams.status = params.status;
    if (params.degreeType) cleanParams.degreeType = params.degreeType;
    if (params.courseFamily?.trim()) cleanParams.courseFamily = params.courseFamily.trim();
    if (params.search?.trim()) cleanParams.search = params.search.trim();

    const response = await apiClient.get<ApiResponse<PageResponse<CentralCourseResponse>>>(
      '/super-admin/central-catalog/courses',
      { params: cleanParams }
    );
    return response.data.data!;
  },

  createCentralCourse: async (
    payload: CreateCentralCourseRequest
  ): Promise<CentralCourseResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCourseResponse>>(
      '/super-admin/central-catalog/courses',
      payload
    );
    return response.data.data!;
  },

  updateCentralCourse: async (
    id: number,
    payload: UpdateCentralCourseRequest
  ): Promise<CentralCourseResponse> => {
    const response = await apiClient.put<ApiResponse<CentralCourseResponse>>(
      `/super-admin/central-catalog/courses/${id}`,
      payload
    );
    return response.data.data!;
  },

  updateCentralCourseStatus: async (
    id: number,
    payload: UpdateAcademicStatusRequest
  ): Promise<CentralCourseResponse> => {
    const response = await apiClient.patch<ApiResponse<CentralCourseResponse>>(
      `/super-admin/central-catalog/courses/${id}/status`,
      payload
    );
    return response.data.data!;
  },

  deleteCentralCourse: async (id: number, expectedVersion: number): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(`/super-admin/central-catalog/courses/${id}`, {
      params: { expectedVersion },
    });
  },

  getCentralCourse: async (id: number): Promise<CentralCourseResponse> => {
    const response = await apiClient.get<ApiResponse<CentralCourseResponse>>(
      `/super-admin/central-catalog/courses/${id}`
    );
    return response.data.data!;
  },

  listUniversityCourses: async (
    universityId: number
  ): Promise<UniversityCentralCourseResponse[]> => {
    const response = await apiClient.get<ApiResponse<UniversityCentralCourseResponse[]>>(
      `/super-admin/universities/${universityId}/courses`
    );
    return response.data.data!;
  },

  associateUniversityCourse: async (
    universityId: number,
    payload: AssociateUniversityCourseRequest
  ): Promise<UniversityCentralCourseResponse> => {
    const response = await apiClient.post<ApiResponse<UniversityCentralCourseResponse>>(
      `/super-admin/universities/${universityId}/courses`,
      payload
    );
    return response.data.data!;
  },

  updateUniversityCourseAssociation: async (
    universityId: number,
    associationId: number,
    payload: UpdateUniversityCourseAssociationRequest
  ): Promise<UniversityCentralCourseResponse> => {
    const response = await apiClient.patch<ApiResponse<UniversityCentralCourseResponse>>(
      `/super-admin/universities/${universityId}/courses/${associationId}`,
      payload
    );
    return response.data.data!;
  },

  removeUniversityCourseAssociation: async (
    universityId: number,
    associationId: number
  ): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(
      `/super-admin/universities/${universityId}/courses/${associationId}`
    );
  },

  // ==========================================
  // Central Subjects (A6)
  // ==========================================
  listCentralSubjects: async (
    params: CentralSubjectListParams = {}
  ): Promise<PageResponse<CentralSubjectResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params.page ?? 0,
      size: params.size ?? 20,
    };
    if (params.universityId) cleanParams.universityId = params.universityId;
    if (params.status) cleanParams.status = params.status;
    if (params.unitType) cleanParams.unitType = params.unitType;
    if (params.search?.trim()) cleanParams.search = params.search.trim();

    const response = await apiClient.get<ApiResponse<PageResponse<CentralSubjectResponse>>>(
      '/super-admin/central-catalog/subjects',
      { params: cleanParams }
    );
    return response.data.data!;
  },

  createCentralSubject: async (
    payload: CreateCentralSubjectRequest
  ): Promise<CentralSubjectResponse> => {
    const response = await apiClient.post<ApiResponse<CentralSubjectResponse>>(
      '/super-admin/central-catalog/subjects',
      payload
    );
    return response.data.data!;
  },

  updateCentralSubject: async (
    id: number,
    payload: UpdateCentralSubjectRequest
  ): Promise<CentralSubjectResponse> => {
    const response = await apiClient.put<ApiResponse<CentralSubjectResponse>>(
      `/super-admin/central-catalog/subjects/${id}`,
      payload
    );
    return response.data.data!;
  },

  updateCentralSubjectStatus: async (
    id: number,
    payload: UpdateAcademicStatusRequest
  ): Promise<CentralSubjectResponse> => {
    const response = await apiClient.patch<ApiResponse<CentralSubjectResponse>>(
      `/super-admin/central-catalog/subjects/${id}/status`,
      payload
    );
    return response.data.data!;
  },

  // ==========================================
  // Central Curricula & Builder (A4, A5)
  // ==========================================
  listCentralCurricula: async (
    centralCourseId: number
  ): Promise<CentralCurriculumSummaryResponse[]> => {
    const response = await apiClient.get<ApiResponse<CentralCurriculumSummaryResponse[]>>(
      `/super-admin/central-catalog/courses/${centralCourseId}/curricula`
    );
    return response.data.data!;
  },

  getCentralCurriculumDetail: async (
    curriculumId: number
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.get<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}`
    );
    return response.data.data!;
  },

  createCentralCurriculum: async (
    centralCourseId: number,
    payload: CreateCentralCurriculumRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/courses/${centralCourseId}/curricula`,
      payload
    );
    return response.data.data!;
  },

  addCentralSemester: async (
    curriculumId: number,
    payload: CreateCentralSemesterRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters`,
      payload
    );
    return response.data.data!;
  },

  addCentralElectiveGroup: async (
    curriculumId: number,
    semesterId: number,
    payload: CreateCentralElectiveGroupRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/elective-groups`,
      payload
    );
    return response.data.data!;
  },

  assignCentralSubject: async (
    curriculumId: number,
    semesterId: number,
    payload: CreateCentralCurriculumSubjectRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/subjects`,
      payload
    );
    return response.data.data!;
  },

  verifyCentralCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/verify`,
      payload
    );
    return response.data.data!;
  },

  markCentralCurriculumAsDefault: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/mark-default`,
      payload
    );
    return response.data.data!;
  },

  updateCentralCurriculum: async (
    curriculumId: number,
    payload: UpdateCentralCurriculumRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}`,
      payload
    );
    return response.data.data!;
  },

  deleteDraftCentralCurriculum: async (
    curriculumId: number,
    expectedVersion: number
  ): Promise<void> => {
    await apiClient.delete<ApiResponse<void>>(
      `/super-admin/central-catalog/curricula/${curriculumId}`,
      { params: { expectedVersion } }
    );
  },

  cloneCentralCurriculum: async (
    curriculumId: number,
    payload: CloneCentralCurriculumRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/clone`,
      payload
    );
    return response.data.data!;
  },

  updateCentralSemester: async (
    curriculumId: number,
    semesterId: number,
    payload: UpdateCentralSemesterRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}`,
      payload
    );
    return response.data.data!;
  },

  deleteCentralSemester: async (
    curriculumId: number,
    semesterId: number,
    expectedCurriculumVersion: number
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.delete<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}`,
      { params: { expectedCurriculumVersion } }
    );
    return response.data.data!;
  },

  updateCentralElectiveGroup: async (
    curriculumId: number,
    semesterId: number,
    groupId: number,
    payload: UpdateCentralElectiveGroupRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/elective-groups/${groupId}`,
      payload
    );
    return response.data.data!;
  },

  deleteCentralElectiveGroup: async (
    curriculumId: number,
    semesterId: number,
    groupId: number,
    expectedCurriculumVersion: number
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.delete<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/elective-groups/${groupId}`,
      { params: { expectedCurriculumVersion } }
    );
    return response.data.data!;
  },

  updateCentralAssignment: async (
    curriculumId: number,
    semesterId: number,
    assignmentId: number,
    payload: UpdateCentralCurriculumSubjectRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.put<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/subjects/${assignmentId}`,
      payload
    );
    return response.data.data!;
  },

  removeCentralAssignment: async (
    curriculumId: number,
    semesterId: number,
    assignmentId: number,
    expectedCurriculumVersion: number
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.delete<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/semesters/${semesterId}/subjects/${assignmentId}`,
      { params: { expectedCurriculumVersion } }
    );
    return response.data.data!;
  },

  publishCentralCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/publish`,
      payload
    );
    return response.data.data!;
  },

  archiveCentralCurriculum: async (
    curriculumId: number,
    payload: CurriculumVersionRequest
  ): Promise<CentralCurriculumDetailResponse> => {
    const response = await apiClient.post<ApiResponse<CentralCurriculumDetailResponse>>(
      `/super-admin/central-catalog/curricula/${curriculumId}/archive`,
      payload
    );
    return response.data.data!;
  },

  // ==========================================
  // Academic Deviation Authorizations (A8)
  // ==========================================
  listCollegeDeviationCurricula: async (
    collegeId: number,
    status: 'DRAFT' = 'DRAFT'
  ): Promise<SuperAdminDeviationCurriculumResponse[]> => {
    const response = await apiClient.get<ApiResponse<SuperAdminDeviationCurriculumResponse[]>>(
      `/super-admin/colleges/${collegeId}/curricula`,
      { params: { status } }
    );
    return response.data.data!;
  },

  listCollegeDeviationSubjects: async (
    collegeId: number,
    curriculumId: number
  ): Promise<SuperAdminDeviationSubjectResponse[]> => {
    const response = await apiClient.get<ApiResponse<SuperAdminDeviationSubjectResponse[]>>(
      `/super-admin/colleges/${collegeId}/curricula/${curriculumId}/subjects`
    );
    return response.data.data!;
  },

  listDeviations: async (
    collegeId: number,
    curriculumId: number
  ): Promise<DeviationAuthorizationResponse[]> => {
    const response = await apiClient.get<ApiResponse<DeviationAuthorizationResponse[]>>(
      `/super-admin/colleges/${collegeId}/curricula/${curriculumId}/deviations`
    );
    return response.data.data!;
  },

  authorizeDeviation: async (
    collegeId: number,
    curriculumId: number,
    payload: AuthorizeDeviationRequest
  ): Promise<DeviationAuthorizationResponse> => {
    const response = await apiClient.post<ApiResponse<DeviationAuthorizationResponse>>(
      `/super-admin/colleges/${collegeId}/curricula/${curriculumId}/deviations`,
      payload
    );
    return response.data.data!;
  },

  listSubjectRequests: async (
    params?: CentralSubjectRequestListParams
  ): Promise<PageResponse<CentralSubjectRequestResponse>> => {
    const cleanParams: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 20,
    };
    if (params?.status) cleanParams.status = params.status;
    if (params?.unitType) cleanParams.unitType = params.unitType;
    if (params?.search?.trim()) cleanParams.search = params.search.trim();
    const response = await apiClient.get<ApiResponse<PageResponse<CentralSubjectRequestResponse>>>(
      '/super-admin/central-catalog/subject-requests',
      { params: cleanParams }
    );
    return response.data.data!;
  },

  getPendingSubjectRequestCount: async (): Promise<number> => {
    const response = await apiClient.get<ApiResponse<{ pendingCount: number }>>(
      '/super-admin/central-catalog/subject-requests/pending-count'
    );
    return response.data.data?.pendingCount ?? 0;
  },

  approveSubjectRequest: async (
    id: number,
    payload: ApproveCentralSubjectRequest
  ): Promise<CentralSubjectRequestResponse> => {
    const response = await apiClient.post<ApiResponse<CentralSubjectRequestResponse>>(
      `/super-admin/central-catalog/subject-requests/${id}/approve`,
      payload
    );
    return response.data.data!;
  },

  matchSubjectRequest: async (
    id: number,
    payload: MatchCentralSubjectRequest
  ): Promise<CentralSubjectRequestResponse> => {
    const response = await apiClient.post<ApiResponse<CentralSubjectRequestResponse>>(
      `/super-admin/central-catalog/subject-requests/${id}/match`,
      payload
    );
    return response.data.data!;
  },

  rejectSubjectRequest: async (
    id: number,
    payload: RejectCentralSubjectRequest
  ): Promise<CentralSubjectRequestResponse> => {
    const response = await apiClient.post<ApiResponse<CentralSubjectRequestResponse>>(
      `/super-admin/central-catalog/subject-requests/${id}/reject`,
      payload
    );
    return response.data.data!;
  },
};
