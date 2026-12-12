import { apiClient } from './api';
import type { ApiResponse, PageResponse } from '@/types';
import type {
  AllocateSemesterSubjectsRequest,
  BulkPromotionExecuteRequest,
  BulkPromotionExecuteResponse,
  BulkPromotionPreviewResponse,
  ConfirmStudentImportRequest,
  CorrectHallTicketRequest,
  ImportFileFormat,
  LifecycleRecordItemResponse,
  LifecycleRecordsListParams,
  LifecycleSummaryResponse,
  PromoteSemesterRequest,
  PromoteSemesterResponse,
  SemesterAllocationPreviewResponse,
  StudentDirectoryItemResponse,
  StudentDirectoryListParams,
  StudentDirectorySummaryResponse,
  StudentDocumentResponse,
  StudentEnrollmentSummaryResponse,
  StudentImportJobResponse,
  StudentImportTemplateMetadataResponse,
  StudentProfileResponse,
  StudentRegistrationRequest,
  StudentRegistrationResponse,
  StudentSemesterEnrollmentResponse,
  TransferSectionRequest,
  TransitionLifecycleRequest,
  UpdateStudentProfileRequest,
} from '@/types/students';

export const studentService = {
  getSummary: async (): Promise<StudentDirectorySummaryResponse> => {
    const res = await apiClient.get<ApiResponse<StudentDirectorySummaryResponse>>('/college/students/summary');
    return res.data.data;
  },

  listStudents: async (
    params?: StudentDirectoryListParams
  ): Promise<PageResponse<StudentDirectoryItemResponse>> => {
    const clean: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) clean.search = params.search.trim();
    if (params?.courseId) clean.courseId = params.courseId;
    if (params?.batchId) clean.batchId = params.batchId;
    if (params?.sectionId) clean.sectionId = params.sectionId;
    if (params?.status) clean.status = params.status;
    if (params?.lifecycleStatus) clean.lifecycleStatus = params.lifecycleStatus;
    const res = await apiClient.get<ApiResponse<PageResponse<StudentDirectoryItemResponse>>>(
      '/college/students',
      { params: clean }
    );
    return res.data.data;
  },

  getProfile: async (studentId: number): Promise<StudentProfileResponse> => {
    const res = await apiClient.get<ApiResponse<StudentProfileResponse>>(`/college/students/${studentId}`);
    return res.data.data;
  },

  updateProfile: async (
    studentId: number,
    payload: UpdateStudentProfileRequest
  ): Promise<StudentProfileResponse> => {
    const res = await apiClient.put<ApiResponse<StudentProfileResponse>>(
      `/college/students/${studentId}`,
      payload
    );
    return res.data.data;
  },

  correctHallTicket: async (
    enrollmentId: number,
    payload: CorrectHallTicketRequest
  ): Promise<StudentEnrollmentSummaryResponse> => {
    const res = await apiClient.post<ApiResponse<StudentEnrollmentSummaryResponse>>(
      `/college/enrollments/${enrollmentId}/hall-ticket`,
      payload
    );
    return res.data.data;
  },

  uploadDocument: async (
    studentId: number,
    documentType: string,
    file: File
  ): Promise<StudentDocumentResponse> => {
    const formData = new FormData();
    formData.append('documentType', documentType);
    formData.append('file', file);
    const res = await apiClient.post<ApiResponse<StudentDocumentResponse>>(
      `/college/students/${studentId}/documents`,
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return res.data.data;
  },

  deleteDocument: async (studentId: number, documentId: number): Promise<void> => {
    await apiClient.delete(`/college/students/${studentId}/documents/${documentId}`);
  },

  getDocumentDownloadUrl: (studentId: number, documentId: number): string =>
    `/api/v1/college/students/${studentId}/documents/${documentId}/download`,

  submitRegistration: async (
    payload: StudentRegistrationRequest
  ): Promise<StudentRegistrationResponse> => {
    const res = await apiClient.post<ApiResponse<StudentRegistrationResponse>>(
      '/college/students/registrations',
      payload
    );
    return res.data.data;
  },

  previewSemesterAllocation: async (
    batchId: number,
    semesterNumber: number
  ): Promise<SemesterAllocationPreviewResponse> => {
    const res = await apiClient.get<ApiResponse<SemesterAllocationPreviewResponse>>(
      `/college/batches/${batchId}/semesters/${semesterNumber}/allocation-preview`
    );
    return res.data.data;
  },

  listEnrollmentSemesters: async (
    enrollmentId: number
  ): Promise<StudentSemesterEnrollmentResponse[]> => {
    const res = await apiClient.get<ApiResponse<StudentSemesterEnrollmentResponse[]>>(
      `/college/enrollments/${enrollmentId}/semesters`
    );
    return res.data.data;
  },

  allocateSemesterElectives: async (
    enrollmentId: number,
    semesterNumber: number,
    payload: AllocateSemesterSubjectsRequest
  ): Promise<StudentSemesterEnrollmentResponse> => {
    const res = await apiClient.post<ApiResponse<StudentSemesterEnrollmentResponse>>(
      `/college/enrollments/${enrollmentId}/semesters/${semesterNumber}/subjects`,
      payload
    );
    return res.data.data;
  },

  getImportTemplateMetadata: async (): Promise<StudentImportTemplateMetadataResponse> => {
    const res = await apiClient.get<ApiResponse<StudentImportTemplateMetadataResponse>>(
      '/college/students/imports/template-metadata'
    );
    return res.data.data;
  },

  getImportTemplateDownloadUrl: (format: ImportFileFormat): string =>
    `/api/v1/college/students/imports/template?format=${format}`,

  previewBulkImport: async (
    file: File,
    columnMapping?: Record<string, string>
  ): Promise<StudentImportJobResponse> => {
    const formData = new FormData();
    formData.append('file', file);
    if (columnMapping && Object.keys(columnMapping).length > 0) {
      formData.append('columnMapping', JSON.stringify(columnMapping));
    }
    const res = await apiClient.post<ApiResponse<StudentImportJobResponse>>(
      '/college/students/imports/preview',
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return res.data.data;
  },

  confirmBulkImport: async (
    jobId: number,
    payload: ConfirmStudentImportRequest
  ): Promise<StudentImportJobResponse> => {
    const res = await apiClient.post<ApiResponse<StudentImportJobResponse>>(
      `/college/students/imports/${jobId}/confirm`,
      payload
    );
    return res.data.data;
  },

  resumeBulkImport: async (
    jobId: number,
    payload: ConfirmStudentImportRequest
  ): Promise<StudentImportJobResponse> => {
    const res = await apiClient.post<ApiResponse<StudentImportJobResponse>>(
      `/college/students/imports/${jobId}/resume`,
      payload
    );
    return res.data.data;
  },

  listImportJobs: async (): Promise<StudentImportJobResponse[]> => {
    const res = await apiClient.get<ApiResponse<StudentImportJobResponse[]>>(
      '/college/students/imports'
    );
    return res.data.data;
  },

  getImportJob: async (jobId: number): Promise<StudentImportJobResponse> => {
    const res = await apiClient.get<ApiResponse<StudentImportJobResponse>>(
      `/college/students/imports/${jobId}`
    );
    return res.data.data;
  },

  getImportReportDownloadUrl: (jobId: number, format: ImportFileFormat): string =>
    `/api/v1/college/students/imports/${jobId}/report?format=${format}`,

  promoteIndividual: async (
    enrollmentId: number,
    payload: PromoteSemesterRequest
  ): Promise<PromoteSemesterResponse> => {
    const res = await apiClient.post<ApiResponse<PromoteSemesterResponse>>(
      `/college/enrollments/${enrollmentId}/promote`,
      payload
    );
    return res.data.data;
  },

  previewBulkPromotion: async (params: {
    courseId: number;
    batchId: number;
    fromSemesterNumber: number;
    sectionId?: number | '';
    targetAcademicYearId: number;
  }): Promise<BulkPromotionPreviewResponse> => {
    const clean: Record<string, unknown> = {
      courseId: params.courseId,
      batchId: params.batchId,
      fromSemesterNumber: params.fromSemesterNumber,
      targetAcademicYearId: params.targetAcademicYearId,
    };
    if (params.sectionId) clean.sectionId = params.sectionId;
    const res = await apiClient.get<ApiResponse<BulkPromotionPreviewResponse>>(
      '/college/promotions/preview',
      { params: clean }
    );
    return res.data.data;
  },

  executeBulkPromotion: async (
    payload: BulkPromotionExecuteRequest
  ): Promise<BulkPromotionExecuteResponse> => {
    const res = await apiClient.post<ApiResponse<BulkPromotionExecuteResponse>>(
      '/college/promotions/execute',
      payload
    );
    return res.data.data;
  },

  getLifecycleSummary: async (): Promise<LifecycleSummaryResponse> => {
    const res = await apiClient.get<ApiResponse<LifecycleSummaryResponse>>(
      '/college/lifecycle/summary'
    );
    return res.data.data;
  },

  listLifecycleRecords: async (
    params?: LifecycleRecordsListParams
  ): Promise<PageResponse<LifecycleRecordItemResponse>> => {
    const clean: Record<string, unknown> = {
      page: params?.page ?? 0,
      size: params?.size ?? 10,
    };
    if (params?.search?.trim()) clean.search = params.search.trim();
    if (params?.courseId) clean.courseId = params.courseId;
    if (params?.batchId) clean.batchId = params.batchId;
    if (params?.sectionId) clean.sectionId = params.sectionId;
    if (params?.lifecycleStatus) clean.lifecycleStatus = params.lifecycleStatus;
    const res = await apiClient.get<ApiResponse<PageResponse<LifecycleRecordItemResponse>>>(
      '/college/lifecycle/records',
      { params: clean }
    );
    return res.data.data;
  },

  transitionLifecycle: async (
    enrollmentId: number,
    payload: TransitionLifecycleRequest
  ): Promise<StudentEnrollmentSummaryResponse> => {
    const res = await apiClient.post<ApiResponse<StudentEnrollmentSummaryResponse>>(
      `/college/enrollments/${enrollmentId}/lifecycle`,
      payload
    );
    return res.data.data;
  },

  transferSection: async (
    enrollmentId: number,
    payload: TransferSectionRequest
  ): Promise<StudentEnrollmentSummaryResponse> => {
    const res = await apiClient.post<ApiResponse<StudentEnrollmentSummaryResponse>>(
      `/college/enrollments/${enrollmentId}/section-transfer`,
      payload
    );
    return res.data.data;
  },
};
