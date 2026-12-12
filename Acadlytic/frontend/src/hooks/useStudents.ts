import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { isApiError } from '@/services/api';
import { studentService, StudentResponseContractError } from '@/services/studentService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type {
  AllocateSemesterSubjectsRequest,
  BulkPromotionExecuteRequest,
  ConfirmStudentImportRequest,
  CorrectHallTicketRequest,
  LifecycleRecordsListParams,
  PromoteSemesterRequest,
  StudentDirectoryListParams,
  StudentRegistrationRequest,
  TransferSectionRequest,
  TransitionLifecycleRequest,
  UpdateStudentProfileRequest,
} from '@/types/students';

export function getStudentErrorMessage(error: unknown, fallback = 'Operation failed.'): string {
  if (isApiError(error)) {
    return error.message || fallback;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

export function useStudentSummary() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.summary(collegeId),
    queryFn: () => studentService.getSummary(),
    enabled: Boolean(collegeId),
  });
}

export function useStudentDirectory(params?: StudentDirectoryListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.list(collegeId, params),
    queryFn: () => studentService.listStudents(params),
    enabled: Boolean(collegeId),
  });
}

export function useStudentProfile(studentId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.profile(collegeId, studentId ?? 0),
    queryFn: () => studentService.getProfile(studentId!),
    enabled: Boolean(collegeId && studentId),
  });
}

export function useUpdateStudentProfile() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      studentId,
      payload,
    }: {
      studentId: number;
      payload: UpdateStudentProfileRequest;
    }) => studentService.updateProfile(studentId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useCorrectHallTicket() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      enrollmentId,
      payload,
    }: {
      enrollmentId: number;
      payload: CorrectHallTicketRequest;
    }) => studentService.correctHallTicket(enrollmentId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useUploadStudentDocument() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      studentId,
      documentType,
      file,
    }: {
      studentId: number;
      documentType: string;
      file: File;
    }) => studentService.uploadDocument(studentId, documentType, file),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useDeleteStudentDocument() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ studentId, documentId }: { studentId: number; documentId: number }) =>
      studentService.deleteDocument(studentId, documentId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useSemesterAllocationPreview(batchId: number | null, semesterNumber: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.allocationPreview(collegeId, batchId ?? 0, semesterNumber ?? 1),
    queryFn: () => studentService.previewSemesterAllocation(batchId!, semesterNumber!),
    enabled: Boolean(
      collegeId && batchId && Number.isInteger(batchId) && batchId > 0 &&
      semesterNumber && Number.isInteger(semesterNumber) && semesterNumber > 0
    ),
  });
}

export function useEnrollmentSemesters(enrollmentId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.enrollmentSemesters(collegeId, enrollmentId ?? 0),
    queryFn: () => studentService.listEnrollmentSemesters(enrollmentId!),
    enabled: Boolean(collegeId && enrollmentId),
  });
}

export function useSubmitStudentRegistration() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (payload: StudentRegistrationRequest) => studentService.submitRegistration(payload),
    retry: false,
    onSettled: (_result, error) => {
      if (error && !(error instanceof StudentResponseContractError)) return;
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useAllocateSemesterElectives() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      enrollmentId,
      semesterNumber,
      payload,
    }: {
      enrollmentId: number;
      semesterNumber: number;
      payload: AllocateSemesterSubjectsRequest;
    }) => studentService.allocateSemesterElectives(enrollmentId, semesterNumber, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useImportTemplateMetadata() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.importMetadata(collegeId),
    queryFn: () => studentService.getImportTemplateMetadata(),
    enabled: Boolean(collegeId),
  });
}

export function useImportJobs() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.importJobs(collegeId),
    queryFn: () => studentService.listImportJobs(),
    enabled: Boolean(collegeId),
  });
}

export function useImportJob(jobId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.importJob(collegeId, jobId ?? 0),
    queryFn: () => studentService.getImportJob(jobId!),
    enabled: Boolean(collegeId && jobId),
  });
}

export function usePreviewBulkImport() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      file,
      columnMapping,
    }: {
      file: File;
      columnMapping?: Record<string, string>;
    }) => studentService.previewBulkImport(file, columnMapping),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.importJobs(collegeId) });
    },
  });
}

export function useConfirmBulkImport() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      jobId,
      payload,
    }: {
      jobId: number;
      payload: ConfirmStudentImportRequest;
    }) => studentService.confirmBulkImport(jobId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useResumeBulkImport() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      jobId,
      payload,
    }: {
      jobId: number;
      payload: ConfirmStudentImportRequest;
    }) => studentService.resumeBulkImport(jobId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useBulkPromotionPreview(params: {
  courseId: number | null;
  batchId: number | null;
  fromSemesterNumber: number | null;
  sectionId?: number | '';
  targetAcademicYearId: number | null;
} | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  const enabled = Boolean(
    collegeId &&
      params &&
      params.courseId &&
      params.batchId &&
      params.fromSemesterNumber &&
      params.targetAcademicYearId
  );
  return useQuery({
    queryKey: queryKeys.students.promotionPreview(collegeId, params ?? {}),
    queryFn: () =>
      studentService.previewBulkPromotion({
        courseId: params!.courseId!,
        batchId: params!.batchId!,
        fromSemesterNumber: params!.fromSemesterNumber!,
        sectionId: params!.sectionId,
        targetAcademicYearId: params!.targetAcademicYearId!,
      }),
    enabled,
  });
}

export function usePromoteIndividual() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      enrollmentId,
      payload,
    }: {
      enrollmentId: number;
      payload: PromoteSemesterRequest;
    }) => studentService.promoteIndividual(enrollmentId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useExecuteBulkPromotion() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (payload: BulkPromotionExecuteRequest) =>
      studentService.executeBulkPromotion(payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
    },
  });
}

export function useLifecycleSummary() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.lifecycleSummary(collegeId),
    queryFn: () => studentService.getLifecycleSummary(),
    enabled: Boolean(collegeId),
  });
}

export function useLifecycleRecords(params?: LifecycleRecordsListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.students.lifecycleRecords(collegeId, params),
    queryFn: () => studentService.listLifecycleRecords(params),
    enabled: Boolean(collegeId),
  });
}

export function useTransitionLifecycle() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      enrollmentId,
      payload,
    }: {
      enrollmentId: number;
      payload: TransitionLifecycleRequest;
    }) => studentService.transitionLifecycle(enrollmentId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useTransferSection() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      enrollmentId,
      payload,
    }: {
      enrollmentId: number;
      payload: TransferSectionRequest;
    }) => studentService.transferSection(enrollmentId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.students.tenant(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}
