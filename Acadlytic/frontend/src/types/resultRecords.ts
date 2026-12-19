import type {
  CoverageKind,
  DiscrepancyComponentDetailView,
  DiscrepancyState,
  FinalityState,
  ProcessingMode,
} from './resultProcessing';

export type MetricCode =
  | 'SGPA'
  | 'CGPA'
  | 'GPA'
  | 'WAM'
  | 'PERCENTAGE'
  | 'TOTAL_MARKS'
  | 'ASSIGNED_CREDITS'
  | 'EARNED_CREDITS'
  | 'ELIGIBLE_CREDITS';

export type ExamKind =
  | 'REGULAR'
  | 'SUPPLEMENTARY'
  | 'BACKLOG'
  | 'IMPROVEMENT';

export type CoverageCompleteness = 'COMPLETE' | 'PARTIAL';

export type AttemptSelectionRule =
  | 'LATEST_ELIGIBLE'
  | 'BEST_ELIGIBLE'
  | 'ORIGINAL_ELIGIBLE'
  | 'EXPLICIT_BLOCKED';

export interface DecimalText {
  text: string;
}

export interface MetricValueView {
  metricCode: MetricCode;
  value: DecimalText;
}

export interface StudentResultDirectoryRowView {
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseId: number;
  courseCode: string;
  courseName: string;
  batchId: number;
  batchCode: string;
  curriculumId: number;
  processedSemesterCount: number;
  latestSemesterNumber: number;
  latestFinalityState: FinalityState;
  hasPendingDiscrepancy: boolean;
  metrics: MetricValueView[];
}

export interface StudentResultDirectoryPage {
  items: StudentResultDirectoryRowView[];
  page: number;
  size: number;
  totalElements: number;
}

export interface ProcessedSemesterTabView {
  semesterId: number;
  semesterNumber: number;
  semesterName: string;
  finalityState: FinalityState;
  discrepancyState: DiscrepancyState;
  coverageCompleteness: CoverageCompleteness;
  policyVersionId: number;
  policyName: string;
  processingMode: ProcessingMode;
}

export interface RecordSubjectOutcomeView {
  subjectOutcomeId: number;
  canonicalCurriculumSubjectId: number;
  subjectCode: string;
  unitType: string;
  requirementType: string;
  officialMarks?: DecimalText | null;
  calculatedMarks?: DecimalText | null;
  effectiveMarks?: DecimalText | null;
  maxMarks?: DecimalText | null;
  officialGrade?: string | null;
  calculatedGrade?: string | null;
  effectiveGrade?: string | null;
  officialGradePoints?: DecimalText | null;
  calculatedGradePoints?: DecimalText | null;
  effectiveGradePoints?: DecimalText | null;
  officialAssignedCredits?: DecimalText | null;
  calculatedAssignedCredits?: DecimalText | null;
  effectiveAssignedCredits?: DecimalText | null;
  officialEarnedCredits?: DecimalText | null;
  calculatedEarnedCredits?: DecimalText | null;
  effectiveEarnedCredits?: DecimalText | null;
  officialEligibleCredits?: DecimalText | null;
  calculatedEligibleCredits?: DecimalText | null;
  effectiveEligibleCredits?: DecimalText | null;
  officialOutcome?: string | null;
  calculatedOutcome?: string | null;
  effectiveOutcome?: string | null;
  exceptionalStatusCode?: string | null;
  discrepancyDisposition?: string | null;
  components: DiscrepancyComponentDetailView[];
}

export interface RecordAggregateMetricView {
  metricCode: MetricCode;
  officialValue?: DecimalText | null;
  calculatedValue?: DecimalText | null;
  effectiveValue?: DecimalText | null;
  coverageCompleteness: CoverageCompleteness;
  finalityState: FinalityState;
}

export interface RevisionLineageView {
  attemptId: number;
  examContextId: number;
  sessionCode: string;
  examKind: ExamKind;
  revisionId: number;
  revisionNumber: number;
  predecessorRevisionId?: number | null;
  recalculationRunId?: number | null;
  publicationReleaseCode?: string | null;
  coverageKind: CoverageKind;
  createdAt: string;
}

export interface StudentSemesterDetailView {
  semesterId: number;
  semesterNumber: number;
  semesterName: string;
  subjects: RecordSubjectOutcomeView[];
  semesterMetrics: RecordAggregateMetricView[];
  cumulativeMetrics: RecordAggregateMetricView[];
  revisionLineage: RevisionLineageView;
}

export interface StudentResultDetailView {
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseId: number;
  courseCode: string;
  courseName: string;
  batchId: number;
  batchCode: string;
  curriculumId: number;
  curriculumVersionLabel: string;
  semesters: ProcessedSemesterTabView[];
  selectedSemester?: StudentSemesterDetailView | null;
}

export interface SemesterResultDirectoryRowView {
  attemptId: number;
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  courseCode: string;
  batchCode: string;
  semesterId: number;
  semesterNumber: number;
  examContextId: number;
  sessionCode: string;
  examKind: ExamKind;
  publicationReleaseCode?: string | null;
  coverageKind: CoverageKind;
  revisionId: number;
  revisionNumber: number;
  finalityState: FinalityState;
  discrepancyState: DiscrepancyState;
  metrics: MetricValueView[];
}

export interface SemesterResultDirectoryPage {
  items: SemesterResultDirectoryRowView[];
  page: number;
  size: number;
  totalElements: number;
}

export interface RevisionSourcePartitionRow {
  id: number;
  collegeId: number;
  revisionId: number;
  candidateId: number;
  candidateRevision: number;
  correctionRevision: number;
  partitionKey: string;
  confirmationReceiptId: number;
  validationRunId: number;
  publicationReleaseId: number;
  policyVersionId: number;
  validationDigest: string;
  dependencyDigest: string;
  contributionKind: string;
  createdAt: string;
}

export interface AttemptRevisionHistoryItemView {
  revisionId: number;
  revisionNumber: number;
  predecessorRevisionId?: number | null;
  recalculationRunId?: number | null;
  policyVersionId: number;
  policyName: string;
  processingMode: ProcessingMode;
  coverageKind: CoverageKind;
  finalityState: FinalityState;
  discrepancyState: DiscrepancyState;
  reason?: string | null;
  createdAt: string;
  sourcePartitions: RevisionSourcePartitionRow[];
}

export interface EffectiveContributionSummaryView {
  canonicalCurriculumSubjectId: number;
  subjectCode: string;
  activeAttemptId: number;
  activeRevisionId: number;
  selectionRule: AttemptSelectionRule;
  selectionEvidenceJson?: string | null;
}

export interface AttemptHistoryItemView {
  attemptId: number;
  semesterId: number;
  semesterNumber: number;
  examContextId: number;
  sessionCode: string;
  examKind: ExamKind;
  attemptNumber: number;
  effectiveRevisionId?: number | null;
  revisions: AttemptRevisionHistoryItemView[];
}

export interface StudentAttemptHistoryView {
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  studentCode: string;
  fullName: string;
  attempts: AttemptHistoryItemView[];
  effectiveContributions: EffectiveContributionSummaryView[];
}
