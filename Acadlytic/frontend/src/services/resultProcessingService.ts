import { apiClient } from './api';
import type {
  DiscrepancyDetailView,
  DiscrepancyQueueFilterParams,
  DiscrepancyQueuePage,
  DiscrepancyReviewCommand,
  DiscrepancyReviewResult,
  DiscrepancyReviewView,
  EligiblePartitionsFilterParams,
  ProcessingConfirmCommand,
  ProcessingConfirmResult,
  ProcessingDashboardSummaryView,
  ProcessingPreviewCommand,
  ProcessingPreviewResult,
  ProcessingRequestsPage,
} from '@/types/resultProcessing';
import type { ReadinessQueuePage } from '@/types/resultValidation';

const BASE = '/college/results/processing';

function unwrap<T>(payload: T | { data: T }): T {
  if (
    payload !== null &&
    typeof payload === 'object' &&
    'data' in payload &&
    'success' in payload
  ) {
    return (payload as { data: T }).data;
  }
  return payload as T;
}

export const resultProcessingService = {
  async getDashboardSummary(): Promise<ProcessingDashboardSummaryView> {
    const res = await apiClient.get<ProcessingDashboardSummaryView>(
      `${BASE}/dashboard`
    );
    return unwrap(res.data);
  },

  async listEligiblePartitions(
    params: EligiblePartitionsFilterParams
  ): Promise<ReadinessQueuePage> {
    const res = await apiClient.get<ReadinessQueuePage>(
      `${BASE}/eligible-partitions`,
      { params }
    );
    return unwrap(res.data);
  },

  async previewProcessing(
    command: ProcessingPreviewCommand
  ): Promise<ProcessingPreviewResult> {
    const res = await apiClient.post<ProcessingPreviewResult>(
      `${BASE}/preview`,
      command
    );
    return unwrap(res.data);
  },

  async confirmProcessing(
    command: ProcessingConfirmCommand
  ): Promise<ProcessingConfirmResult> {
    const res = await apiClient.post<ProcessingConfirmResult>(
      `${BASE}/confirm`,
      command
    );
    return unwrap(res.data);
  },

  async listRequests(page = 0, size = 20): Promise<ProcessingRequestsPage> {
    const res = await apiClient.get<ProcessingRequestsPage>(`${BASE}/requests`, {
      params: { page, size },
    });
    return unwrap(res.data);
  },

  async getRequestDetail(requestId: number): Promise<ProcessingConfirmResult> {
    const res = await apiClient.get<ProcessingConfirmResult>(
      `${BASE}/requests/${requestId}`
    );
    return unwrap(res.data);
  },

  async retryFailedRequest(requestId: number): Promise<ProcessingConfirmResult> {
    const res = await apiClient.post<ProcessingConfirmResult>(
      `${BASE}/requests/${requestId}/retry-failed`
    );
    return unwrap(res.data);
  },

  async listDiscrepancyQueue(
    params: DiscrepancyQueueFilterParams
  ): Promise<DiscrepancyQueuePage> {
    const res = await apiClient.get<DiscrepancyQueuePage>(
      `${BASE}/discrepancies/queue`,
      { params }
    );
    return unwrap(res.data);
  },

  async getDiscrepancyDetail(revisionId: number): Promise<DiscrepancyDetailView> {
    const res = await apiClient.get<DiscrepancyDetailView>(
      `${BASE}/discrepancies/${revisionId}`
    );
    return unwrap(res.data);
  },

  async listDiscrepancyReviews(
    revisionId: number
  ): Promise<DiscrepancyReviewView[]> {
    const res = await apiClient.get<DiscrepancyReviewView[]>(
      `${BASE}/discrepancies`,
      { params: { revisionId } }
    );
    return unwrap(res.data);
  },

  async reviewDiscrepancy(
    command: DiscrepancyReviewCommand
  ): Promise<DiscrepancyReviewResult> {
    const res = await apiClient.post<DiscrepancyReviewResult>(
      `${BASE}/discrepancies/review`,
      command
    );
    return unwrap(res.data);
  },
};
