import type { ReadinessState } from './resultValidation';

export type ProcessingRequestStatus =
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'PARTIAL'
  | 'FAILED';

export type PartitionProcessingOutcome =
  | 'PENDING'
  | 'PROCESSED'
  | 'IDEMPOTENT_REPLAY'
  | 'BLOCKED'
  | 'STALE'
  | 'SKIPPED'
  | 'FAILED'
  | 'DISCREPANCY_REVIEW_REQUIRED';

export type ProcessingMode =
  | 'IMPORT_OFFICIAL'
  | 'CALCULATE_FROM_DATA'
  | 'IMPORT_AND_VERIFY';

export interface ProcessingRequestView {
  id: number;
  collegeId: number;
  idempotencyKey: string;
  requestScopeJson: string;
  requestPayloadDigest: string;
  previewDigest: string;
  dependencyDigest: string;
  status: ProcessingRequestStatus;
  claimToken?: string | null;
  claimGeneration: number;
  leaseExpiresAt?: string | null;
  requestedByUserId: number;
  startedAt: string;
  completedAt?: string | null;
  version: number;
}

export interface ProcessingDashboardSummaryView {
  readyPartitions: number;
  notReadyPartitions: number;
  stalePartitions: number;
  processedPartitions: number;
  failedRequests: number;
  recentRequests: ProcessingRequestView[];
}

export interface EligiblePartitionsFilterParams {
  readinessState?: ReadinessState;
  academicYearId?: number;
  courseId?: number;
  batchId?: number;
  semesterId?: number;
  examContextId?: number;
  publicationReleaseId?: number;
  search?: string;
  page?: number;
  size?: number;
}

export interface ProcessingPartitionSelectionItem {
  candidateId: number;
  partitionKey: string;
  expectedCandidateRevision: number;
  expectedCorrectionRevision: number;
  expectedValidationDigest: string;
  expectedDependencyDigest: string;
}

export interface ProcessingPreviewCommand {
  partitions: ProcessingPartitionSelectionItem[];
}

export interface ProcessingPreviewPartitionView {
  candidateId: number;
  partitionKey: string;
  dependencyGroupKey: string;
  eligible: boolean;
  blockCode?: string | null;
  blockReason?: string | null;
  processingMode?: ProcessingMode | null;
  subjectCount: number;
  discrepancyCount: number;
}

export interface ProcessingPreviewResult {
  previewDigest: string;
  dependencyDigest: string;
  eligibleCount: number;
  blockedCount: number;
  partitions: ProcessingPreviewPartitionView[];
}

export interface ProcessingConfirmCommand {
  idempotencyKey: string;
  previewDigest: string;
  dependencyDigest: string;
  partitions: ProcessingPartitionSelectionItem[];
}

export interface ProcessingPartitionOutcomeView {
  id: number;
  collegeId: number;
  requestId: number;
  candidateId: number;
  candidateRevision: number;
  correctionRevision: number;
  partitionKey: string;
  dependencyGroupKey: string;
  outcome: PartitionProcessingOutcome;
  attemptId?: number | null;
  resultRevisionId?: number | null;
  errorCode?: string | null;
  message?: string | null;
  updatedAt: string;
}

export interface ProcessingConfirmResult {
  request: ProcessingRequestView;
  outcomes: ProcessingPartitionOutcomeView[];
  idempotentReplay: boolean;
}

export interface ProcessingRequestsPage {
  items: ProcessingRequestView[];
  page: number;
  size: number;
  totalElements: number;
}

// --- Stage 9.7-B2 Discrepancy Management DTOs ---

export type DiscrepancyState =
  | 'NONE'
  | 'ACCEPTABLE'
  | 'REVIEW_REQUIRED'
  | 'BLOCKED'
  | 'RESOLVED';

export type DiscrepancyDispositionRule =
  | 'ACCEPTABLE_WITHIN_TOLERANCE'
  | 'REVIEW_REQUIRED'
  | 'BLOCKING';

export type PreferredSource = 'OFFICIAL' | 'CALCULATED' | 'NONE';

export type FinalityState =
  | 'PROVISIONAL'
  | 'FINAL'
  | 'SUPERSEDED'
  | 'CANCELLED';

export type CoverageKind = 'PARTIAL' | 'FULL';

export type DiscrepancyScopeKind =
  | 'SUBJECT'
  | 'SEMESTER_METRIC'
  | 'CUMULATIVE_METRIC';

export type DiscrepancyDecision =
  | 'APPROVED_OFFICIAL'
  | 'APPROVED_CALCULATED'
  | 'REJECTED';

export interface DiscrepancyQueueFilterParams {
  discrepancyState?: DiscrepancyState;
  courseId?: number;
  semesterId?: number;
  reviewableOnly?: boolean;
  search?: string;
  page?: number;
  size?: number;
}

export interface DiscrepancyQueueRowView {
  revisionId: number;
  attemptId: number;
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseCode: string;
  semesterNumber: number;
  examSessionCode: string;
  policyVersionId: number;
  policyName: string;
  discrepancyState: DiscrepancyState;
  discrepancyDispositionRule?: DiscrepancyDispositionRule | null;
  finalityState: FinalityState;
  effectiveRevision: boolean;
  reviewable: boolean;
  nonReviewableReason?: string | null;
  subjectCount: number;
  reviewCount: number;
  createdAt: string;
}

export interface DiscrepancyQueuePage {
  items: DiscrepancyQueueRowView[];
  page: number;
  size: number;
  totalElements: number;
}

export interface DiscrepancyComponentDetailView {
  id: number;
  componentCode: string;
  officialMarks?: { text: string } | null;
  calculatedMarks?: { text: string } | null;
  effectiveMarks?: { text: string } | null;
  maxMarks?: { text: string } | null;
  passMarks?: { text: string } | null;
  officialOutcome?: string | null;
  calculatedOutcome?: string | null;
  effectiveOutcome?: string | null;
  exceptionalStatusCode?: string | null;
}

export interface DiscrepancySubjectDetailView {
  subjectOutcomeId: number;
  canonicalCurriculumSubjectId: number;
  subjectCode: string;
  unitType: string;
  requirementType: string;
  officialMarks?: { text: string } | null;
  calculatedMarks?: { text: string } | null;
  effectiveMarks?: { text: string } | null;
  maxMarks?: { text: string } | null;
  officialGrade?: string | null;
  calculatedGrade?: string | null;
  effectiveGrade?: string | null;
  officialGradePoints?: { text: string } | null;
  calculatedGradePoints?: { text: string } | null;
  effectiveGradePoints?: { text: string } | null;
  officialAssignedCredits?: { text: string } | null;
  calculatedAssignedCredits?: { text: string } | null;
  effectiveAssignedCredits?: { text: string } | null;
  officialEarnedCredits?: { text: string } | null;
  calculatedEarnedCredits?: { text: string } | null;
  effectiveEarnedCredits?: { text: string } | null;
  officialEligibleCredits?: { text: string } | null;
  calculatedEligibleCredits?: { text: string } | null;
  effectiveEligibleCredits?: { text: string } | null;
  officialOutcome?: string | null;
  calculatedOutcome?: string | null;
  effectiveOutcome?: string | null;
  exceptionalStatusCode?: string | null;
  discrepancyDisposition?: string | null;
  components: DiscrepancyComponentDetailView[];
}

export interface DiscrepancyReviewView {
  id: number;
  collegeId: number;
  revisionId: number;
  scopeKind: DiscrepancyScopeKind;
  subjectOutcomeId?: number | null;
  metricCode?: string | null;
  officialValueText?: string | null;
  calculatedValueText?: string | null;
  deltaText?: string | null;
  disposition: string;
  decision: DiscrepancyDecision;
  reason: string;
  reviewedByUserId: number;
  reviewedAt: string;
}

export interface DiscrepancyDetailView {
  revisionId: number;
  revisionNumber: number;
  attemptId: number;
  attemptVersion: number;
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseCode: string;
  semesterNumber: number;
  examSessionCode: string;
  policyVersionId: number;
  policyName: string;
  processingMode: ProcessingMode;
  discrepancyDispositionRule?: DiscrepancyDispositionRule | null;
  toleranceDecimal?: { text: string } | null;
  preferredSource?: PreferredSource | null;
  coverageKind: CoverageKind;
  finalityState: FinalityState;
  discrepancyState: DiscrepancyState;
  effectiveRevision: boolean;
  reviewable: boolean;
  nonReviewableReason?: string | null;
  subjects: DiscrepancySubjectDetailView[];
  reviews: DiscrepancyReviewView[];
}

export interface DiscrepancyReviewCommand {
  revisionId: number;
  scopeKind: DiscrepancyScopeKind;
  subjectOutcomeId?: number | null;
  metricCode?: string | null;
  decision: DiscrepancyDecision;
  reason: string;
  expectedAttemptVersion: number;
}

export interface DiscrepancyReviewResult {
  review: DiscrepancyReviewView;
  revisionDiscrepancyState: DiscrepancyState;
  updatedContributionCount: number;
}

