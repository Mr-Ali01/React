import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import { resultProcessingService } from '@/services/resultProcessingService';
import { useAuthStore } from '@/stores/authStore';
import type {
  DiscrepancyQueueFilterParams,
  DiscrepancyReviewCommand,
  EligiblePartitionsFilterParams,
  ProcessingConfirmCommand,
  ProcessingPreviewCommand,
} from '@/types/resultProcessing';

function useCollegeId() {
  return useAuthStore((s) => s.user?.collegeId);
}

export function useProcessingDashboard() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.processingDashboard(collegeId),
    queryFn: () => resultProcessingService.getDashboardSummary(),
  });
}

export function useEligiblePartitions(params: EligiblePartitionsFilterParams) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.processingEligiblePartitions(
      collegeId,
      params as Record<string, unknown>
    ),
    queryFn: () => resultProcessingService.listEligiblePartitions(params),
  });
}

export function usePreviewProcessing() {
  return useMutation({
    mutationFn: (command: ProcessingPreviewCommand) =>
      resultProcessingService.previewProcessing(command),
  });
}

export function useConfirmProcessing() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return useMutation({
    mutationFn: (command: ProcessingConfirmCommand) =>
      resultProcessingService.confirmProcessing(command),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.results.tenant(collegeId) });
    },
  });
}

export function useProcessingRequests(page = 0, size = 20) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.processingRequests(collegeId, page, size),
    queryFn: () => resultProcessingService.listRequests(page, size),
  });
}

export function useProcessingRequestDetail(requestId: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.processingRequestDetail(collegeId, requestId),
    queryFn: () => resultProcessingService.getRequestDetail(requestId),
    enabled: requestId > 0,
  });
}

export function useRetryFailedRequest() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return useMutation({
    mutationFn: (requestId: number) =>
      resultProcessingService.retryFailedRequest(requestId),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.results.tenant(collegeId) });
    },
  });
}

export function useDiscrepancyQueue(params: DiscrepancyQueueFilterParams) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.discrepancyQueue(
      collegeId,
      params as Record<string, unknown>
    ),
    queryFn: () => resultProcessingService.listDiscrepancyQueue(params),
  });
}

export function useDiscrepancyDetail(revisionId: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.discrepancyDetail(collegeId, revisionId),
    queryFn: () => resultProcessingService.getDiscrepancyDetail(revisionId),
    enabled: revisionId > 0,
  });
}

export function useReviewDiscrepancy() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return useMutation({
    mutationFn: (command: DiscrepancyReviewCommand) =>
      resultProcessingService.reviewDiscrepancy(command),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: queryKeys.results.tenant(collegeId) });
    },
  });
}
