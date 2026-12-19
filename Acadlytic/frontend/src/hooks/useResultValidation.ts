import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import { resultValidationService } from '@/services/resultValidationService';
import { useAuthStore } from '@/stores/authStore';
import type {
  BulkCorrectionConfirmCommand,
  BulkCorrectionPreviewCommand,
  IndividualCorrectionCommand,
  ReadinessState,
  ReimportReconcileConfirmCommand,
  ReimportReconcilePreviewCommand,
  RevalidateCommand,
  ValidationIssueSeverity,
  ValidationOutboxStatus,
  WarningAckCommand,
  WarningRevokeCommand,
} from '@/types/resultValidation';

function useCollegeId() {
  return useAuthStore((s) => s.user?.collegeId);
}

function useInvalidateValidation() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return () => {
    qc.invalidateQueries({ queryKey: queryKeys.results.tenant(collegeId) });
  };
}

export function useValidationSummary() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.validationSummary(collegeId),
    queryFn: () => resultValidationService.getDashboardSummary(),
  });
}

export function useReadinessQueue(params: {
  readinessState?: ReadinessState;
  candidateId?: number;
  search?: string;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.validationReadinessQueue(collegeId, params),
    queryFn: () => resultValidationService.listReadinessQueue(params),
  });
}

export function useValidationOutbox(params: {
  status?: ValidationOutboxStatus;
  candidateId?: number;
  partitionKey?: string;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.validationOutbox(collegeId, params),
    queryFn: () => resultValidationService.listOutbox(params),
  });
}

export function useValidationIssues(params: {
  candidateId?: number;
  partitionKey?: string;
  severity?: ValidationIssueSeverity;
  issueCode?: string;
  currentOnly?: boolean;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.validationIssues(collegeId, params),
    queryFn: () => resultValidationService.listIssues(params),
  });
}

export function usePartitionReadiness(candidateId: number, partitionKey: string) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.partitionReadiness(collegeId, candidateId, partitionKey),
    queryFn: () => resultValidationService.getReadinessDetail(candidateId, partitionKey),
    enabled: candidateId > 0 && partitionKey.trim().length > 0,
  });
}

export function usePartitionValidationHistory(
  candidateId: number,
  partitionKey: string
) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.partitionValidationHistory(
      collegeId,
      candidateId,
      partitionKey
    ),
    queryFn: () =>
      resultValidationService.getPartitionHistory(candidateId, partitionKey),
    enabled: candidateId > 0 && partitionKey.trim().length > 0,
  });
}

export function useApplyIndividualCorrection(candidateId: number) {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (command: IndividualCorrectionCommand) =>
      resultValidationService.applyIndividualCorrection(candidateId, command),
    onSuccess: invalidate,
  });
}

export function useAcknowledgeWarning(candidateId: number) {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (command: WarningAckCommand) =>
      resultValidationService.acknowledgeWarning(candidateId, command),
    onSuccess: invalidate,
  });
}

export function useRevokeWarningAcknowledgment(candidateId: number) {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: ({ ackId, command }: { ackId: number; command: WarningRevokeCommand }) =>
      resultValidationService.revokeWarningAcknowledgment(candidateId, ackId, command),
    onSuccess: invalidate,
  });
}

export function usePreviewBulkCorrections() {
  return useMutation({
    mutationFn: (command: BulkCorrectionPreviewCommand) =>
      resultValidationService.previewBulkCorrections(command),
  });
}

export function useConfirmBulkCorrections() {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (command: BulkCorrectionConfirmCommand) =>
      resultValidationService.confirmBulkCorrections(command),
    onSuccess: invalidate,
  });
}

export function usePreviewReimportReconciliation() {
  return useMutation({
    mutationFn: (command: ReimportReconcilePreviewCommand) =>
      resultValidationService.previewReimportReconciliation(command),
  });
}

export function useConfirmReimportReconciliation() {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (command: ReimportReconcileConfirmCommand) =>
      resultValidationService.confirmReimportReconciliation(command),
    onSuccess: invalidate,
  });
}

export function useRequestManualRevalidation() {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: ({
      candidateId,
      partitionKey,
      command,
    }: {
      candidateId: number;
      partitionKey: string;
      command: RevalidateCommand;
    }) =>
      resultValidationService.requestManualRevalidation(
        candidateId,
        partitionKey,
        command
      ),
    onSuccess: invalidate,
  });
}

export function useRetryFailedOutbox() {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (outboxId: number) =>
      resultValidationService.retryFailedOutbox(outboxId),
    onSuccess: invalidate,
  });
}

export function useDiscoverUnvalidated() {
  const invalidate = useInvalidateValidation();
  return useMutation({
    mutationFn: (limit?: number) =>
      resultValidationService.discoverUnvalidated(limit ?? 20),
    onSuccess: invalidate,
  });
}
