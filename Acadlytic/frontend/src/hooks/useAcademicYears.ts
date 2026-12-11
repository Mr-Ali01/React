import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { isApiError } from '@/services/api';
import { academicYearService } from '@/services/academicYearService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type {
  AcademicYearListParams,
  AcademicYearVersionRequest,
  CreateAcademicYearRequest,
  UpdateAcademicYearRequest,
} from '@/types/academicYears';

export function getAcademicYearErrorMessage(error: unknown, fallback = 'Operation failed.'): string {
  if (isApiError(error)) {
    return error.message || fallback;
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return fallback;
}

export function useAcademicYearSummary() {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.academicYears.summary(collegeId),
    queryFn: () => academicYearService.getSummary(),
    enabled: Boolean(collegeId),
  });
}

export function useAcademicYears(params?: AcademicYearListParams) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.academicYears.list(collegeId, params),
    queryFn: () => academicYearService.list(params),
    enabled: Boolean(collegeId),
  });
}

export function useAcademicYearDetail(academicYearId: number | null) {
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useQuery({
    queryKey: queryKeys.academicYears.detail(collegeId, academicYearId ?? 0),
    queryFn: () => academicYearService.getById(academicYearId!),
    enabled: Boolean(collegeId && academicYearId),
  });
}

export function useCreateAcademicYear() {
  const queryClient = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: (payload: CreateAcademicYearRequest) => academicYearService.create(payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.academicYears.tenant(collegeId) });
    },
  });
}

export function useUpdateAcademicYear() {
  const queryClient = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      academicYearId,
      payload,
    }: {
      academicYearId: number;
      payload: UpdateAcademicYearRequest;
    }) => academicYearService.update(academicYearId, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.academicYears.tenant(collegeId) });
    },
  });
}

export function useSetCurrentAcademicYear() {
  const queryClient = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      academicYearId,
      payload,
    }: {
      academicYearId: number;
      payload: AcademicYearVersionRequest;
    }) => academicYearService.setCurrent(academicYearId, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.academicYears.tenant(collegeId) });
    },
  });
}

export function useCloseAcademicYear() {
  const queryClient = useQueryClient();
  const collegeId = useAuthStore((s) => s.user?.collegeId ?? null);
  return useMutation({
    mutationFn: ({
      academicYearId,
      payload,
    }: {
      academicYearId: number;
      payload: AcademicYearVersionRequest;
    }) => academicYearService.close(academicYearId, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.academicYears.tenant(collegeId) });
    },
  });
}
