import { apiClient } from './api';
import type {
  RecalculationConfirmCommand,
  RecalculationIntentView,
  RecalculationPreviewCommand,
  RecalculationPreviewResult,
  RecalculationRunDetailView,
  RecalculationRunResult,
  RecalculationRunsPage,
} from '@/types/resultRecalculation';

const BASE = '/college/results/recalculation';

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

export const resultRecalculationService = {
  async listIntents(): Promise<RecalculationIntentView[]> {
    const res = await apiClient.get<RecalculationIntentView[]>(`${BASE}/intents`);
    return unwrap(res.data);
  },

  async listRuns(page = 0, size = 20): Promise<RecalculationRunsPage> {
    const res = await apiClient.get<RecalculationRunsPage>(`${BASE}/runs`, {
      params: { page, size },
    });
    return unwrap(res.data);
  },

  async getRunDetail(runId: number): Promise<RecalculationRunDetailView> {
    const res = await apiClient.get<RecalculationRunDetailView>(
      `${BASE}/runs/${runId}`
    );
    return unwrap(res.data);
  },

  async previewRecalculation(
    command: RecalculationPreviewCommand
  ): Promise<RecalculationPreviewResult> {
    const res = await apiClient.post<RecalculationPreviewResult>(
      `${BASE}/preview`,
      command
    );
    return unwrap(res.data);
  },

  async confirmRecalculation(
    command: RecalculationConfirmCommand
  ): Promise<RecalculationRunResult> {
    const res = await apiClient.post<RecalculationRunResult>(
      `${BASE}/confirm`,
      command
    );
    return unwrap(res.data);
  },
};
