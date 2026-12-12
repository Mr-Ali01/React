import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { isApiError } from '@/services/api';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type {
  AllocateSectionMentorRequest,
  BatchSectionListParams,
  CourseBatchListParams,
  CreateBatchSectionRequest,
  CreateCourseBatchRequest,
  CreateMentorRequest,
  MentorListParams,
  UpdateBatchSectionRequest,
  UpdateCourseBatchRequest,
  UpdateMentorRequest,
} from '@/types/batchSectionMentor';

export function getBatchSectionMentorError(error: unknown, fallback = 'Operation failed.'): string {
  if (isApiError(error)) {
    return error.message || fallback;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

export function useBatchSummary() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.batchSummary(collegeId),
    queryFn: () => batchSectionMentorService.getBatchSummary(),
    enabled: Boolean(collegeId),
  });
}

export function useCourseBatches(params?: CourseBatchListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.batches(collegeId, params),
    queryFn: () => batchSectionMentorService.listBatches(params),
    enabled: Boolean(collegeId),
  });
}

export function useCourseBatchDetail(batchId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.batchDetail(collegeId, batchId ?? 0),
    queryFn: () => batchSectionMentorService.getBatch(batchId!),
    enabled: Boolean(collegeId && batchId),
  });
}

export function useCreateCourseBatch() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (payload: CreateCourseBatchRequest) => batchSectionMentorService.createBatch(payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useUpdateCourseBatch() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ batchId, payload }: { batchId: number; payload: UpdateCourseBatchRequest }) =>
      batchSectionMentorService.updateBatch(batchId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useCloseCourseBatch() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ batchId, expectedVersion }: { batchId: number; expectedVersion: number }) =>
      batchSectionMentorService.closeBatch(batchId, expectedVersion),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useBatchSections(params?: BatchSectionListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.sections(collegeId, params),
    queryFn: () => batchSectionMentorService.listSections(params),
    enabled: Boolean(collegeId),
  });
}

export function useBatchSectionDetail(sectionId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.sectionDetail(collegeId, sectionId ?? 0),
    queryFn: () => batchSectionMentorService.getSection(sectionId!),
    enabled: Boolean(collegeId && sectionId),
  });
}

export function useCreateBatchSection() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ batchId, payload }: { batchId: number; payload: CreateBatchSectionRequest }) =>
      batchSectionMentorService.createSection(batchId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useUpdateBatchSection() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ sectionId, payload }: { sectionId: number; payload: UpdateBatchSectionRequest }) =>
      batchSectionMentorService.updateSection(sectionId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useDeleteBatchSection() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (sectionId: number) => batchSectionMentorService.deleteSection(sectionId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useMentors(params?: MentorListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.mentors(collegeId, params),
    queryFn: () => batchSectionMentorService.listMentors(params),
    enabled: Boolean(collegeId),
  });
}

export function useCreateMentor() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (payload: CreateMentorRequest) => batchSectionMentorService.createMentor(payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useUpdateMentor() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({ mentorId, payload }: { mentorId: number; payload: UpdateMentorRequest }) =>
      batchSectionMentorService.updateMentor(mentorId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useSectionAllocations(sectionId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.batchSectionMentor.sectionAllocations(collegeId, sectionId ?? 0),
    queryFn: () => batchSectionMentorService.listSectionAllocations(sectionId!),
    enabled: Boolean(collegeId && sectionId),
  });
}

export function useAllocateSectionMentor() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      sectionId,
      payload,
    }: {
      sectionId: number;
      payload: AllocateSectionMentorRequest;
    }) => batchSectionMentorService.allocateMentor(sectionId, payload),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}

export function useCloseSectionMentorAllocation() {
  const qc = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      sectionId,
      allocationId,
      expectedVersion,
    }: {
      sectionId: number;
      allocationId: number;
      expectedVersion: number;
    }) => batchSectionMentorService.closeAllocation(sectionId, allocationId, expectedVersion),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.batchSectionMentor.tenant(collegeId) });
    },
  });
}
