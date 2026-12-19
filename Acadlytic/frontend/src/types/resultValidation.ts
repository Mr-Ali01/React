export type ObservationScope = 'COMPONENT' | 'SUBJECT' | 'AGGREGATE';

export type MetricCode =
  | 'MARKS'
  | 'GRADE'
  | 'GRADE_POINTS'
  | 'CREDITS'
  | 'SGPA'
  | 'CGPA'
  | 'PERCENTAGE'
  | 'WAM'
  | 'GPA'
  | 'ACADEMIC_OUTCOME';

export interface ValidationPage<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
}

export type ValidationTriggerKind =
  | 'STAGING_CONFIRMED'
  | 'CORRECTION_APPLIED'
  | 'MANUAL_REVALIDATION'
  | 'MANUAL_RETRY'
  | 'DEPENDENCY_CHANGE';

export type ValidationOutboxStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'SUPERSEDED'
  | 'FAILED';

export type ValidationRunStatus = 'COMPLETED' | 'SUPERSEDED' | 'TECHNICAL_ERROR';

export type ValidationIssueSeverity = 'BLOCKING' | 'WARNING' | 'INFORMATION';

export type WarningKind = 'ADVISORY' | 'ACK_REQUIRED';

export type CorrectionSourceKind =
  | 'INDIVIDUAL'
  | 'BULK_GRID'
  | 'REIMPORT'
  | 'MAPPING';

export type CorrectionOperation =
  | 'REPLACE'
  | 'ADD'
  | 'MAPPING_CORRECTION'
  | 'EXCLUDE'
  | 'CONFLICT_RECONCILE';

export type AcknowledgmentStatus = 'ACTIVE' | 'REVOKED';

export type ReadinessState = 'NOT_READY' | 'READY_FOR_PROCESSING' | 'STALE';

export type ReconcileDisposition =
  | 'UNCHANGED'
  | 'CHANGED'
  | 'ADDED'
  | 'OMITTED'
  | 'CONFLICT'
  | 'AMBIGUOUS';

export interface ValidationOutboxView {
  id: number;
  collegeId: number;
  candidateId: number;
  candidateRevision: number;
  correctionRevision: number;
  partitionKey: string;
  triggerKind: ValidationTriggerKind;
  requestGeneration: number;
  dedupKey: string;
  idempotencyKey?: string | null;
  requestPayloadDigest: string;
  dependencyDigest: string;
  status: ValidationOutboxStatus;
  attemptCount: number;
  claimToken?: string | null;
  leaseExpiresAt?: string | null;
  nextAttemptAt?: string | null;
  lastErrorCode?: string | null;
  lastErrorMessage?: string | null;
  createdAt: string;
  updatedAt: string;
  version: number;
}

export interface ValidationRunView {
  id: number;
  collegeId: number;
  candidateId: number;
  partitionKey: string;
  candidateRevision: number;
  correctionRevision: number;
  requestGeneration: number;
  outboxId?: number | null;
  policyVersionId: number;
  dependencyDigest: string;
  validationDigest: string;
  status: ValidationRunStatus;
  blockingCount: number;
  ackRequiredWarningCount: number;
  advisoryWarningCount: number;
  infoCount: number;
  executedAt: string;
  version: number;
}

export interface ValidationIssueView {
  id: number;
  validationRunId: number;
  candidateId: number;
  partitionKey: string;
  observationRef?: string | null;
  issueCode: string;
  severity: ValidationIssueSeverity;
  warningKind?: WarningKind | null;
  warningFingerprint?: string | null;
  affectedScope: string;
  message: string;
  createdAt: string;
}

export interface WarningAcknowledgmentView {
  id: number;
  collegeId: number;
  candidateId: number;
  partitionKey: string;
  warningFingerprint: string;
  policyVersionId: number;
  status: AcknowledgmentStatus;
  reason: string;
  actorUserId: number;
  revokedReason?: string | null;
  revokedByUserId?: number | null;
  idempotencyKey: string;
  createdAt: string;
  revokedAt?: string | null;
  version: number;
}

export interface ValidationIssueDetailView {
  issue: ValidationIssueView;
  currentRun: boolean;
  acknowledgeable: boolean;
  activeAcknowledgment?: WarningAcknowledgmentView | null;
}

export interface CorrectionRevisionView {
  id: number;
  collegeId: number;
  candidateId: number;
  partitionKey: string;
  correctionRevision: number;
  parentCorrectionRevision?: number | null;
  sourceKind: CorrectionSourceKind;
  reason: string;
  actorUserId: number;
  idempotencyKey: string;
  previewDigest?: string | null;
  dependencyDigest?: string | null;
  createdAt: string;
  version: number;
}

export interface EffectiveObservationView {
  effectiveObservationKey: string;
  originalObservationId?: number | null;
  activeCorrectionEntryId?: number | null;
  activeCorrectionRevision?: number | null;
  lastOperation?: CorrectionOperation | null;
  excluded: boolean;
  scope: ObservationScope;
  curriculumSubjectId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: MetricCode | null;
  rawToken?: string | null;
  normalizedDecimal?: string | null;
  normalizedMaxDecimal?: string | null;
  gradeCode?: string | null;
  exceptionalStatus?: string | null;
  assignedCredits?: string | null;
  earnedCredits?: string | null;
  eligibleCredits?: string | null;
}

export interface PartitionReadinessView {
  id: number;
  collegeId: number;
  candidateId: number;
  partitionKey: string;
  candidateRevision: number;
  correctionRevision: number;
  requestGeneration: number;
  validationRunId: number;
  policyVersionId: number;
  validationDigest: string;
  dependencyDigest: string;
  readinessState: ReadinessState;
  updatedAt: string;
  version: number;
}

export interface PartitionValidationHistoryView {
  candidateId: number;
  partitionKey: string;
  candidateRevision: number;
  currentCorrectionRevision: number;
  validationRuns: ValidationRunView[];
  correctionRevisions: CorrectionRevisionView[];
  acknowledgments: WarningAcknowledgmentView[];
  effectiveObservations: EffectiveObservationView[];
}

export interface ReadinessDetailView {
  candidateId: number;
  partitionKey: string;
  confirmedRevision: number;
  currentCorrectionRevision: number;
  readiness?: PartitionReadinessView | null;
  latestRun?: ValidationRunView | null;
  unresolvedBlockingIssues: ValidationIssueView[];
  unacknowledgedWarnings: ValidationIssueView[];
  latestOutboxGeneration: number;
}

export interface ValidationDashboardSummaryView {
  confirmedPartitionCount: number;
  readyCount: number;
  notReadyCount: number;
  staleCount: number;
  unvalidatedCount: number;
  pendingOutboxCount: number;
  failedOutboxCount: number;
  autoWorkerEnabled: boolean;
}

export interface ReadinessQueueRowView {
  candidateId: number;
  partitionKey: string;
  sourceKind: string;
  sourceRef?: string | null;
  studentName?: string | null;
  studentCode?: string | null;
  examSessionCode?: string | null;
  releaseCode?: string | null;
  policyName?: string | null;
  confirmedRevision: number;
  currentCorrectionRevision: number;
  readinessState?: ReadinessState | null;
  blockingCount?: number | null;
  ackRequiredWarningCount?: number | null;
  latestValidationRunId?: number | null;
  validationDigest?: string | null;
  dependencyDigest?: string | null;
  updatedAt?: string | null;
}

export interface IndividualCorrectionCommand {
  partitionKey: string;
  expectedCandidateRevision: number;
  expectedCorrectionRevision: number;
  expectedCandidateVersion: number;
  idempotencyKey: string;
  reason: string;
  operation: CorrectionOperation;
  originalObservationId?: number | null;
  priorCorrectionEntryId?: number | null;
  effectiveObservationKey?: string | null;
  observationScope: ObservationScope;
  curriculumSubjectId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: MetricCode | null;
  rawToken?: string | null;
  normalizedDecimal?: string | null;
  normalizedMaxDecimal?: string | null;
  gradeCode?: string | null;
  exceptionalStatus?: string | null;
  assignedCredits?: string | null;
  earnedCredits?: string | null;
  eligibleCredits?: string | null;
}

export interface IndividualCorrectionResult {
  revision: CorrectionRevisionView;
  entry: Record<string, unknown>;
  effectiveObservations: EffectiveObservationView[];
  revalidationOutbox: ValidationOutboxView;
}

export interface WarningAckCommand {
  partitionKey: string;
  warningFingerprint: string;
  validationRunId: number;
  idempotencyKey: string;
  reason: string;
}

export interface WarningRevokeCommand {
  partitionKey: string;
  warningFingerprint: string;
  expectedVersion: number;
  idempotencyKey: string;
  reason: string;
}

export interface WarningAckResult {
  acknowledgment: WarningAcknowledgmentView;
  revalidationOutbox: ValidationOutboxView;
}

export interface BulkCorrectionItem {
  candidateId: number;
  partitionKey: string;
  expectedCandidateRevision: number;
  expectedCorrectionRevision: number;
  expectedCandidateVersion: number;
  dependencyGroupKey?: string | null;
  operation: CorrectionOperation;
  originalObservationId?: number | null;
  priorCorrectionEntryId?: number | null;
  effectiveObservationKey?: string | null;
  observationScope: ObservationScope;
  curriculumSubjectId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: MetricCode | null;
  rawToken?: string | null;
  normalizedDecimal?: string | null;
  normalizedMaxDecimal?: string | null;
  gradeCode?: string | null;
  exceptionalStatus?: string | null;
  assignedCredits?: string | null;
  earnedCredits?: string | null;
  eligibleCredits?: string | null;
  itemReason?: string | null;
}

export interface BulkCorrectionPreviewCommand {
  reason: string;
  items: BulkCorrectionItem[];
}

export interface BulkCorrectionItemPreview {
  index: number;
  candidateId: number;
  partitionKey: string;
  dependencyGroupKey: string;
  operation: CorrectionOperation;
  targetKey: string;
  eligible: boolean;
  errorCode?: string | null;
  message?: string | null;
}

export interface BulkCorrectionPreviewResult {
  previewDigest: string;
  totalItems: number;
  distinctPartitions: number;
  eligibleGroupCount: number;
  blockedGroupCount: number;
  items: BulkCorrectionItemPreview[];
}

export interface BulkCorrectionConfirmCommand {
  previewDigest: string;
  idempotencyKey: string;
  reason: string;
  selectedDependencyGroups?: string[];
  items: BulkCorrectionItem[];
}

export interface BulkGroupOutcome {
  dependencyGroupKey: string;
  status: string;
  appliedCount: number;
  correctionRevisions: number[];
  errorCode?: string | null;
  message?: string | null;
}

export interface BulkCorrectionConfirmResult {
  previewDigest: string;
  idempotencyKey: string;
  appliedGroups: number;
  blockedGroups: number;
  skippedGroups: number;
  groups: BulkGroupOutcome[];
}

export interface ReimportReconcilePreviewCommand {
  correctedImportJobId: number;
  targetCandidateId: number;
  partitionKey: string;
}

export interface ReimportReconcileItem {
  canonicalKey: string;
  targetEffectiveKey?: string | null;
  originalObservationId?: number | null;
  disposition: ReconcileDisposition;
  proposedOperation?: CorrectionOperation | null;
  scope: ObservationScope;
  curriculumSubjectId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: MetricCode | null;
  currentEffectiveValue?: string | null;
  incomingValue?: string | null;
  sourceCoordinate?: string | null;
  message?: string | null;
}

export interface ReimportReconcilePreviewResult {
  previewDigest: string;
  correctedImportJobId: number;
  targetCandidateId: number;
  partitionKey: string;
  candidateRevision: number;
  currentCorrectionRevision: number;
  fileDigest: string;
  mappingDigest: string;
  unchangedCount: number;
  changedCount: number;
  addedCount: number;
  omittedCount: number;
  conflictCount: number;
  ambiguousCount: number;
  items: ReimportReconcileItem[];
}

export interface ReimportReconcileConfirmCommand {
  correctedImportJobId: number;
  targetCandidateId: number;
  partitionKey: string;
  expectedCandidateRevision: number;
  expectedCorrectionRevision: number;
  expectedCandidateVersion: number;
  previewDigest: string;
  idempotencyKey: string;
  reason: string;
  selectedCanonicalKeys: string[];
}

export interface ReimportReconcileConfirmResult {
  previewDigest: string;
  idempotencyKey: string;
  appliedCount: number;
  newCorrectionRevision?: number | null;
  effectiveObservations: EffectiveObservationView[];
  revalidationOutbox: ValidationOutboxView;
}

export interface RevalidateCommand {
  expectedCandidateRevision: number;
  expectedCorrectionRevision: number;
  idempotencyKey: string;
}

export interface RevalidateResult {
  outbox: ValidationOutboxView;
  validationRun?: ValidationRunView | null;
  readiness?: PartitionReadinessView | null;
}

export interface DiscoveryResult {
  discoveredCount: number;
  enqueuedCount: number;
}

export type ValidationIssuePage = ValidationPage<ValidationIssueDetailView>;
export type ReadinessQueuePage = ValidationPage<ReadinessQueueRowView>;
export type ValidationOutboxPage = ValidationPage<ValidationOutboxView>;
