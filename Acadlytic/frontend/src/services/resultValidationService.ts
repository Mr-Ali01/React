import { apiClient } from './api';
import type {
  BulkCorrectionConfirmCommand,
  BulkCorrectionConfirmResult,
  BulkCorrectionPreviewCommand,
  BulkCorrectionPreviewResult,
  DiscoveryResult,
  IndividualCorrectionCommand,
  IndividualCorrectionResult,
  PartitionValidationHistoryView,
  ReadinessDetailView,
  ReadinessQueuePage,
  ReadinessState,
  ReimportReconcileConfirmCommand,
  ReimportReconcileConfirmResult,
  ReimportReconcilePreviewCommand,
  ReimportReconcilePreviewResult,
  RevalidateCommand,
  RevalidateResult,
  ValidationDashboardSummaryView,
  ValidationIssuePage,
  ValidationIssueSeverity,
  ValidationOutboxPage,
  ValidationOutboxStatus,
  ValidationOutboxView,
  WarningAckCommand,
  WarningAckResult,
  WarningRevokeCommand,
} from '@/types/resultValidation';

const BASE = '/college/results';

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

export const resultValidationService = {
  async getDashboardSummary(): Promise<ValidationDashboardSummaryView> {
    const res = await apiClient.get<ValidationDashboardSummaryView>(
      `${BASE}/validation/summary`
    );
    return unwrap(res.data);
  },

  async listReadinessQueue(params: {
    readinessState?: ReadinessState;
    candidateId?: number;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<ReadinessQueuePage> {
    const res = await apiClient.get<ReadinessQueuePage>(
      `${BASE}/validation/readiness`,
      { params }
    );
    return unwrap(res.data);
  },

  async listOutbox(params: {
    status?: ValidationOutboxStatus;
    candidateId?: number;
    partitionKey?: string;
    page?: number;
    size?: number;
  }): Promise<ValidationOutboxPage> {
    const res = await apiClient.get<ValidationOutboxPage>(
      `${BASE}/validation/outbox`,
      { params }
    );
    return unwrap(res.data);
  },

  async listIssues(params: {
    candidateId?: number;
    partitionKey?: string;
    severity?: ValidationIssueSeverity;
    issueCode?: string;
    currentOnly?: boolean;
    page?: number;
    size?: number;
  }): Promise<ValidationIssuePage> {
    const res = await apiClient.get<ValidationIssuePage>(
      `${BASE}/validation/issues`,
      { params }
    );
    return unwrap(res.data);
  },

  async getPartitionHistory(
    candidateId: number,
    partitionKey: string
  ): Promise<PartitionValidationHistoryView> {
    const res = await apiClient.get<PartitionValidationHistoryView>(
      `${BASE}/candidates/${candidateId}/partitions/${encodeURIComponent(
        partitionKey
      )}/validation-history`
    );
    return unwrap(res.data);
  },

  async getReadinessDetail(
    candidateId: number,
    partitionKey: string
  ): Promise<ReadinessDetailView> {
    const res = await apiClient.get<ReadinessDetailView>(
      `${BASE}/candidates/${candidateId}/partitions/${encodeURIComponent(
        partitionKey
      )}/readiness`
    );
    return unwrap(res.data);
  },

  async applyIndividualCorrection(
    candidateId: number,
    command: IndividualCorrectionCommand
  ): Promise<IndividualCorrectionResult> {
    const res = await apiClient.post<IndividualCorrectionResult>(
      `${BASE}/candidates/${candidateId}/corrections`,
      command
    );
    return unwrap(res.data);
  },

  async acknowledgeWarning(
    candidateId: number,
    command: WarningAckCommand
  ): Promise<WarningAckResult> {
    const res = await apiClient.post<WarningAckResult>(
      `${BASE}/candidates/${candidateId}/warning-acknowledgments`,
      command
    );
    return unwrap(res.data);
  },

  async revokeWarningAcknowledgment(
    candidateId: number,
    ackId: number,
    command: WarningRevokeCommand
  ): Promise<WarningAckResult> {
    const res = await apiClient.post<WarningAckResult>(
      `${BASE}/candidates/${candidateId}/warning-acknowledgments/${ackId}/revoke`,
      command
    );
    return unwrap(res.data);
  },

  async previewBulkCorrections(
    command: BulkCorrectionPreviewCommand
  ): Promise<BulkCorrectionPreviewResult> {
    const res = await apiClient.post<BulkCorrectionPreviewResult>(
      `${BASE}/validation/bulk-corrections/previews`,
      command
    );
    return unwrap(res.data);
  },

  async confirmBulkCorrections(
    command: BulkCorrectionConfirmCommand
  ): Promise<BulkCorrectionConfirmResult> {
    const res = await apiClient.post<BulkCorrectionConfirmResult>(
      `${BASE}/validation/bulk-corrections/confirmations`,
      command
    );
    return unwrap(res.data);
  },

  async previewReimportReconciliation(
    command: ReimportReconcilePreviewCommand
  ): Promise<ReimportReconcilePreviewResult> {
    const res = await apiClient.post<ReimportReconcilePreviewResult>(
      `${BASE}/validation/reimports/previews`,
      command
    );
    return unwrap(res.data);
  },

  async confirmReimportReconciliation(
    command: ReimportReconcileConfirmCommand
  ): Promise<ReimportReconcileConfirmResult> {
    const res = await apiClient.post<ReimportReconcileConfirmResult>(
      `${BASE}/validation/reimports/confirmations`,
      command
    );
    return unwrap(res.data);
  },

  async requestManualRevalidation(
    candidateId: number,
    partitionKey: string,
    command: RevalidateCommand
  ): Promise<RevalidateResult> {
    const res = await apiClient.post<RevalidateResult>(
      `${BASE}/candidates/${candidateId}/partitions/${encodeURIComponent(
        partitionKey
      )}/revalidate`,
      command
    );
    return unwrap(res.data);
  },

  async retryFailedOutbox(outboxId: number): Promise<ValidationOutboxView> {
    const res = await apiClient.post<ValidationOutboxView>(
      `${BASE}/validation/outbox/${outboxId}/retry`
    );
    return unwrap(res.data);
  },

  async discoverUnvalidated(limit = 20): Promise<DiscoveryResult> {
    const res = await apiClient.post<DiscoveryResult>(
      `${BASE}/validation/discover-unvalidated`,
      null,
      { params: { limit } }
    );
    return unwrap(res.data);
  },
};
