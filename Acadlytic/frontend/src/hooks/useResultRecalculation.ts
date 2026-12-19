import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import { resultRecalculationService } from '@/services/resultRecalculationService';
import { useAuthStore } from '@/stores/authStore';
import type {
  RecalculationConfirmCommand,
  RecalculationPreviewCommand,
} from '@/types/resultRecalculation';

function useCollegeId() {
  return useAuthStore((s) => s.user?.collegeId);
}

export function useRecalculationIntents() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recalculationIntents(collegeId),
    queryFn: () => resultRecalculationService.listIntents(),
  });
}

export function useRecalculationRuns(page = 0, size = 20) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recalculationRuns(collegeId, page, size),
    queryFn: () => resultRecalculationService.listRuns(page, size),
  });
}

export function useRecalculationRunDetail(runId: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.recalculationRunDetail(collegeId, runId),
    queryFn: () => resultRecalculationService.getRunDetail(runId),
    enabled: runId > 0,
  });
}

export function usePreviewRecalculation() {
  return useMutation({
    mutationFn: (command: RecalculationPreviewCommand) =>
      resultRecalculationService.previewRecalculation(command),
  });
}

export function useConfirmRecalculation() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return useMutation({
    mutationFn: (command: RecalculationConfirmCommand) =>
      resultRecalculationService.confirmRecalculation(command),
    onSuccess: () => {
      // Invalidate all tenant-scoped Result Records, Processing & Recalculation queries (OBS-97B3-04)
      qc.invalidateQueries({ queryKey: queryKeys.results.tenant(collegeId) });
    },
  });
}
