import type { AxiosResponse } from 'axios';
import { z } from 'zod';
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

// Validate the fields these consumers need while preserving the complete DTO from Axios.
const id = z.number().int().positive();
const count = z.number().int().nonnegative();
const label = z.string();
const enrollment = z.object({ id, studentId: id, version: count, lifecycleStatus: label });
const subjectAllocation = z.object({ id, subjectCode: label, subjectName: label, credits: z.number() });
const semesterEnrollment = z.object({
  id,
  enrollmentId: id,
  semesterNumber: id,
  version: count,
  status: label,
  electiveSelectionStatus: label,
  subjectAllocations: z.array(subjectAllocation),
});
const semesterHistory = z.array(semesterEnrollment);
const registration = z.object({
  student: z.object({ id }),
  enrollment,
  semesterEnrollment: semesterEnrollment.nullish(),
}).refine(({ student, enrollment }) => student.id === enrollment.studentId, {
  path: ['enrollment', 'studentId'],
  message: 'must match student.id',
});
const previewSubject = z.object({
  curriculumSubjectId: id, effectiveCode: label, effectiveName: label, credits: z.number(),
});
const allocationPreview = z.object({
  batchId: id,
  curriculumId: id,
  semesterNumber: id,
  semesterName: label,
  mandatorySubjects: z.array(previewSubject),
  electiveGroups: z.array(z.object({
    electiveGroupId: id, code: label, name: label, minSelectCount: count,
    maxSelectCount: count, requiredCredits: z.number(), options: z.array(previewSubject),
  })),
});
const importMetadata = z.object({
  columns: z.array(z.object({ key: label, label, required: z.boolean() })),
  courses: z.array(z.object({ id, code: label, name: label })),
  batches: z.array(z.object({ id, code: label, courseCode: label, academicYearCode: label })),
  sections: z.array(z.object({ id, code: label, batchCode: label })),
});
const importJob = z.object({
  id, sourceFilename: label, status: label, version: count, totalRows: count,
  validRows: count, invalidRows: count, duplicateRows: count, succeededRows: count,
  failedRows: count, skippedRows: count, pendingRows: count,
  rows: z.array(z.object({
    id, importRowNumber: id, validationStatus: label, executionStatus: label,
  })),
});
const importJobs = z.array(importJob);
const individualPromotion = z.object({
  enrollment, previousSemester: semesterEnrollment, newSemester: semesterEnrollment,
});
const promotionPreview = z.object({
  courseId: id, batchId: id, fromSemesterNumber: id, toSemesterNumber: id.nullish(),
  targetAcademicYearId: id, totalEvaluated: count, eligibleCount: count, ineligibleCount: count,
  candidates: z.array(z.object({
    enrollmentId: id, fullName: label, enrollmentVersion: count,
    eligible: z.boolean(), lifecycleStatus: label,
  })),
});
const promotionResult = z.object({
  totalRequested: count, succeededCount: count, skippedCount: count, failedCount: count,
  results: z.array(z.object({ enrollmentId: id, fullName: label, outcome: label })),
});
const lifecycleSummary = z.object({
  admittedCount: count, activeCount: count, onHoldCount: count,
  discontinuedCount: count, transferredCount: count, completedCount: count,
});
const lifecyclePage = z.object({
  page: count, size: id, totalElements: count, totalPages: count, last: z.boolean(),
  content: z.array(z.object({
    enrollmentId: id, studentId: id, batchId: id, fullName: label, lifecycleStatus: label,
    enrollmentVersion: count, allowedTransitions: z.array(label),
  })),
});

export class StudentResponseContractError extends Error {
  constructor(operation: string, issue: z.ZodIssue) {
    const field = issue.path.join('.') || 'body';
    super(`Unexpected response for ${operation} (${field}: ${issue.message}).`);
    this.name = 'StudentResponseContractError';
  }
}

function readStudentResponse<T>(response: AxiosResponse<T>, schema: z.ZodType<unknown>, operation: string): T {
  const result = schema.safeParse(response.data);
  if (!result.success) throw new StudentResponseContractError(operation, result.error.issues[0]);
  return response.data;
}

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

  fetchDocument: async (studentId: number, documentId: number, signal: AbortSignal): Promise<Blob> => {
    const response = await apiClient.get<Blob>(
      `/college/students/${studentId}/documents/${documentId}/download`,
      { responseType: 'blob', signal }
    );
    return response.data;
  },

  submitRegistration: async (
    payload: StudentRegistrationRequest
  ): Promise<StudentRegistrationResponse> => {
    const res = await apiClient.post<StudentRegistrationResponse>(
      '/college/students/registrations',
      payload
    );
    return readStudentResponse(res, registration, 'student registration');
  },

  previewSemesterAllocation: async (
    batchId: number,
    semesterNumber: number
  ): Promise<SemesterAllocationPreviewResponse> => {
    const res = await apiClient.get<SemesterAllocationPreviewResponse>(
      `/college/batches/${batchId}/semesters/${semesterNumber}/allocation-preview`
    );
    return readStudentResponse(res, allocationPreview, 'semester allocation preview');
  },

  listEnrollmentSemesters: async (
    enrollmentId: number
  ): Promise<StudentSemesterEnrollmentResponse[]> => {
    const res = await apiClient.get<StudentSemesterEnrollmentResponse[]>(
      `/college/enrollments/${enrollmentId}/semesters`
    );
    return readStudentResponse(res, semesterHistory, 'enrollment semester history');
  },

  allocateSemesterElectives: async (
    enrollmentId: number,
    semesterNumber: number,
    payload: AllocateSemesterSubjectsRequest
  ): Promise<StudentSemesterEnrollmentResponse> => {
    const res = await apiClient.post<StudentSemesterEnrollmentResponse>(
      `/college/enrollments/${enrollmentId}/semesters/${semesterNumber}/subjects`,
      payload
    );
    return readStudentResponse(res, semesterEnrollment, 'semester elective allocation');
  },

  getImportTemplateMetadata: async (): Promise<StudentImportTemplateMetadataResponse> => {
    const res = await apiClient.get<StudentImportTemplateMetadataResponse>(
      '/college/students/imports/template-metadata'
    );
    return readStudentResponse(res, importMetadata, 'import template metadata');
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
    const res = await apiClient.post<StudentImportJobResponse>(
      '/college/students/imports/preview',
      formData,
      { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return readStudentResponse(res, importJob, 'import preview');
  },

  confirmBulkImport: async (
    jobId: number,
    payload: ConfirmStudentImportRequest
  ): Promise<StudentImportJobResponse> => {
    const res = await apiClient.post<StudentImportJobResponse>(
      `/college/students/imports/${jobId}/confirm`,
      payload
    );
    return readStudentResponse(res, importJob, 'import confirmation');
  },

  resumeBulkImport: async (
    jobId: number,
    payload: ConfirmStudentImportRequest
  ): Promise<StudentImportJobResponse> => {
    const res = await apiClient.post<StudentImportJobResponse>(
      `/college/students/imports/${jobId}/resume`,
      payload
    );
    return readStudentResponse(res, importJob, 'import resume');
  },

  listImportJobs: async (): Promise<StudentImportJobResponse[]> => {
    const res = await apiClient.get<StudentImportJobResponse[]>(
      '/college/students/imports'
    );
    return readStudentResponse(res, importJobs, 'recent import jobs');
  },

  getImportJob: async (jobId: number): Promise<StudentImportJobResponse> => {
    const res = await apiClient.get<StudentImportJobResponse>(
      `/college/students/imports/${jobId}`
    );
    return readStudentResponse(res, importJob, 'import job details');
  },

  getImportReportDownloadUrl: (jobId: number, format: ImportFileFormat): string =>
    `/api/v1/college/students/imports/${jobId}/report?format=${format}`,

  promoteIndividual: async (
    enrollmentId: number,
    payload: PromoteSemesterRequest
  ): Promise<PromoteSemesterResponse> => {
    const res = await apiClient.post<PromoteSemesterResponse>(
      `/college/enrollments/${enrollmentId}/promote`,
      payload
    );
    return readStudentResponse(res, individualPromotion, 'individual promotion');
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
    const res = await apiClient.get<BulkPromotionPreviewResponse>(
      '/college/promotions/preview',
      { params: clean }
    );
    return readStudentResponse(res, promotionPreview, 'promotion preview');
  },

  executeBulkPromotion: async (
    payload: BulkPromotionExecuteRequest
  ): Promise<BulkPromotionExecuteResponse> => {
    const res = await apiClient.post<BulkPromotionExecuteResponse>(
      '/college/promotions/execute',
      payload
    );
    return readStudentResponse(res, promotionResult, 'promotion execution');
  },

  getLifecycleSummary: async (): Promise<LifecycleSummaryResponse> => {
    const res = await apiClient.get<LifecycleSummaryResponse>(
      '/college/lifecycle/summary'
    );
    return readStudentResponse(res, lifecycleSummary, 'lifecycle summary');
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
    const res = await apiClient.get<PageResponse<LifecycleRecordItemResponse>>(
      '/college/lifecycle/records',
      { params: clean }
    );
    return readStudentResponse(res, lifecyclePage, 'lifecycle records');
  },

  transitionLifecycle: async (
    enrollmentId: number,
    payload: TransitionLifecycleRequest
  ): Promise<StudentEnrollmentSummaryResponse> => {
    const res = await apiClient.post<StudentEnrollmentSummaryResponse>(
      `/college/enrollments/${enrollmentId}/lifecycle`,
      payload
    );
    return readStudentResponse(res, enrollment, 'lifecycle transition');
  },

  transferSection: async (
    enrollmentId: number,
    payload: TransferSectionRequest
  ): Promise<StudentEnrollmentSummaryResponse> => {
    const res = await apiClient.post<StudentEnrollmentSummaryResponse>(
      `/college/enrollments/${enrollmentId}/section-transfer`,
      payload
    );
    return readStudentResponse(res, enrollment, 'section transfer');
  },
};
