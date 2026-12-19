import type { DecimalText, MetricCode } from './resultRecords';

export type RecalculationMode =
  | 'HISTORICAL_POLICY'
  | 'AUTHORIZED_POLICY_AMENDMENT';

export type RecalculationRunStatus = 'PREVIEWED' | 'CONFIRMED' | 'FAILED';

export interface RecalculationIntentView {
  id: number;
  collegeId: number;
  activationId: number;
  courseId: number;
  authorityScopeId?: number | null;
  priorPolicyVersionId: number;
  nextPolicyVersionId: number;
  state: string;
}

export interface RecalculationRunView {
  id: number;
  collegeId: number;
  intentId?: number | null;
  actorUserId: number;
  idempotencyKey: string;
  impactDigest: string;
  impactJson: string;
  status: RecalculationRunStatus;
  reason: string;
  createdAt: string;
  confirmedAt?: string | null;
  version: number;
}

export interface RecalculationPreviewCommand {
  intentId?: number | null;
  mode: RecalculationMode;
  targetPolicyVersionId: number;
  attemptIds: number[];
  reason: string;
}

export interface RecalculationSubjectDeltaView {
  canonicalCurriculumSubjectId: number;
  subjectCode: string;
  changed: boolean;
  blocked: boolean;
  blockReason?: string | null;
  beforeMarks?: DecimalText | null;
  afterMarks?: DecimalText | null;
  beforeGrade?: string | null;
  afterGrade?: string | null;
  beforeGradePoints?: DecimalText | null;
  afterGradePoints?: DecimalText | null;
  beforeEarnedCredits?: DecimalText | null;
  afterEarnedCredits?: DecimalText | null;
  beforeEligibleCredits?: DecimalText | null;
  afterEligibleCredits?: DecimalText | null;
  beforeOutcome?: string | null;
  afterOutcome?: string | null;
}

export interface RecalculationAggregateDeltaView {
  metricCode: MetricCode;
  changed: boolean;
  beforeValue?: DecimalText | null;
  afterValue?: DecimalText | null;
}

export interface RecalculationAttemptImpactView {
  attemptId: number;
  attemptVersion: number;
  enrollmentId: number;
  curriculumId: number;
  semesterId: number;
  examContextId: number;
  currentEffectiveRevisionId?: number | null;
  currentPolicyVersionId?: number | null;
  proposedPolicyVersionId?: number | null;
  eligible: boolean;
  blockCode?: string | null;
  blockReason?: string | null;
  hasMaterialChange: boolean;
  dependencyGroupKey: string;
  subjectDeltas: RecalculationSubjectDeltaView[];
  semesterAggregateDeltas: RecalculationAggregateDeltaView[];
  cumulativeImpactSemesterIds: number[];
}

export interface RecalculationPreviewResult {
  intentId?: number | null;
  mode: RecalculationMode;
  impactDigest: string;
  dependencyDigest: string;
  scopeDigest: string;
  eligibleCount: number;
  blockedCount: number;
  changedCount: number;
  unchangedCount: number;
  attempts: RecalculationAttemptImpactView[];
}

export interface RecalculationAttemptSelection {
  attemptId: number;
  expectedAttemptVersion: number;
  expectedEffectiveRevisionId: number;
  expectedPolicyVersionId: number;
}

export interface RecalculationConfirmCommand {
  idempotencyKey: string;
  intentId?: number | null;
  mode: RecalculationMode;
  targetPolicyVersionId: number;
  impactDigest: string;
  dependencyDigest: string;
  reason: string;
  attempts: RecalculationAttemptSelection[];
}

export interface RecalculationAttemptOutcomeView {
  attemptId: number;
  previousRevisionId: number;
  newRevisionId?: number | null;
  outcome: string;
  errorCode?: string | null;
  message?: string | null;
}

export interface RecalculationRunResult {
  run: RecalculationRunView;
  idempotentReplay: boolean;
  outcomes: RecalculationAttemptOutcomeView[];
}

export interface RecalculationRunsPage {
  items: RecalculationRunView[];
  page: number;
  size: number;
  totalElements: number;
}

export interface RecalculationRevisionOutcomeView {
  attemptId: number;
  enrollmentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseCode: string;
  semesterNumber: number;
  predecessorRevisionId?: number | null;
  newRevisionId: number;
  priorPolicyVersionId?: number | null;
  targetPolicyVersionId: number;
  finalityState: string;
  discrepancyState: string;
  subjectDeltas: RecalculationSubjectDeltaView[];
  semesterAggregateDeltas: RecalculationAggregateDeltaView[];
  cumulativeAggregateDeltas: RecalculationAggregateDeltaView[];
}

export interface RecalculationRunDetailView {
  run: RecalculationRunView;
  intent?: RecalculationIntentView | null;
  revisions: RecalculationRevisionOutcomeView[];
}
