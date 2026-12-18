import type { PageResponse } from './index';

/** Exact decimal representation serialized as plain decimal string (DECIMAL(24,10)). */
export type DecimalText = string;

export interface SpringPage<T> extends Omit<PageResponse<T>, 'page'> {
  page?: number;
  number?: number;
}

// ============================================================================
// Module 7.1 — Academic Authorities, Regulations, Contexts & References
// ============================================================================

export type AuthorityKind = 'AFFILIATED' | 'AUTONOMOUS' | 'INDEPENDENT';
export type ExamContextKind = 'REGULAR' | 'SUPPLEMENTARY' | 'BACKLOG' | 'IMPROVEMENT';
export type ReleaseCoverageKind = 'FULL' | 'PARTIAL';

export interface AcademicAuthorityView {
  id: number;
  code: string;
  name: string;
  kind: AuthorityKind;
  evidence?: string | null;
  version: number;
  createdAt?: string;
}

export interface AcademicRegulationView {
  id: number;
  authorityId: number;
  authorityCode?: string;
  code: string;
  revision: number;
  name: string;
  evidence?: string | null;
  version: number;
  createdAt?: string;
}

export interface AuthorityScopeView {
  id: number;
  regulationId: number;
  courseId: number;
  curriculumId?: number | null;
  batchId?: number | null;
  academicYearId?: number | null;
  validFrom: string;
  validTo?: string | null;
  supersedesId?: number | null;
  evidence?: string | null;
  version: number;
}

export interface ExternalIdentifierView {
  id: number;
  authorityId: number;
  enrollmentId: number;
  examContextId?: number | null;
  namespace: string;
  originalValue: string;
  historicalAlias?: string | null;
  validFrom: string;
  validTo?: string | null;
  supersedesId?: number | null;
  evidence?: string | null;
  version: number;
}

export interface SubjectEquivalenceView {
  id: number;
  authorityScopeId: number;
  sourceAssignmentId: number;
  targetAssignmentId: number;
  validFrom: string;
  validTo?: string | null;
  evidence?: string | null;
  version: number;
}

export interface ExamContextView {
  id: number;
  batchId: number;
  semesterId: number;
  academicYearId: number;
  sessionCode: string;
  kind: ExamContextKind;
  examDate: string;
  evidence?: string | null;
  version: number;
}

export interface PublicationReleaseView {
  id: number;
  examContextId: number;
  previousReleaseId?: number | null;
  releaseCode: string;
  publishedOn: string;
  coverageKind: ReleaseCoverageKind;
  declaredCoverage: Record<string, unknown>;
  evidence?: string | null;
  version: number;
}

export interface EnrollmentOptionView {
  enrollmentId: number;
  studentId: number;
  hallTicketNumber: string;
  fullName: string;
  courseId: number;
  courseCode?: string;
  batchId: number;
  batchCode?: string;
  curriculumId?: number | null;
  semesterId?: number | null;
  semesterNumber?: number | null;
  entryType?: string;
  status?: string;
}

// ============================================================================
// Module 7.2 — Result System Setup & Policy Library
// ============================================================================

export type ResultPolicyMode = 'IMPORT_OFFICIAL' | 'CALCULATE_FROM_DATA' | 'IMPORT_AND_VERIFY';
export type PolicyVersionStatus = 'DRAFT' | 'SEALED' | 'ARCHIVED';

export interface GradeScaleEntry {
  gradeCode: string;
  gradePoint: DecimalText;
  minPercentage?: DecimalText | null;
  maxPercentage?: DecimalText | null;
  aliases?: string[];
  passFlag?: boolean;
}

export interface AssessmentComponentConfig {
  code: string;
  name: string;
  weight?: DecimalText | null;
  maxMarks?: DecimalText | null;
  passMarks?: DecimalText | null;
  required?: boolean;
}

export interface ExceptionalStatusConfig {
  code: string;
  label: string;
  countsAsAttempt?: boolean;
  blocksCalculation?: boolean;
}

export interface PolicyConfigurationPayload {
  mode: ResultPolicyMode;
  authorityId?: number | null;
  regulationId?: number | null;
  officialMetrics?: string[];
  derivedMetrics?: string[];
  verificationMetrics?: string[];
  intermediatePrecision?: number;
  outputPrecision?: number;
  roundingMode?: string;
  gradeScale?: GradeScaleEntry[];
  components?: AssessmentComponentConfig[];
  exceptionalStatuses?: ExceptionalStatusConfig[];
  creditEligibilityRule?: string;
  calculationRuleSummary?: string;
  blockedReason?: string | null;
}

export interface DisplayPreferenceItem {
  metricCode: 'SGPA' | 'CGPA' | 'PERCENTAGE' | 'TOTAL_MARKS' | 'WAM' | string;
  decimalPlaces: number;
}

export interface PolicyDisplayPreferences {
  displayPrecision?: number;
  showGradePoints?: boolean;
  showPercentage?: boolean;
  preferredMetricOrder?: string[];
  items?: DisplayPreferenceItem[];
}

export interface PolicyDraftView {
  id: number;
  policyId: number;
  policyCode?: string;
  policyName?: string;
  versionNumber: number;
  status: PolicyVersionStatus;
  configuration: PolicyConfigurationPayload;
  displayPreferences?: PolicyDisplayPreferences;
  validationIssues?: string[];
  readinessPassed?: boolean;
  blockedReason?: string | null;
  version: number;
  createdAt?: string;
  updatedAt?: string;
}

export interface SetupReadinessView {
  stagingAuthorized: boolean;
  stagingStatus: string;
  draft?: PolicyDraftView | null;
}

export interface ResultPolicySummary {
  id: number;
  code: string;
  name: string;
  latestSealedVersionId?: number | null;
  latestSealedVersionNumber?: number | null;
  draftCount?: number;
  version: number;
  createdAt?: string;
}

export interface ResultPolicyVersionView {
  id: number;
  policyId: number;
  versionNumber: number;
  status: PolicyVersionStatus;
  configuration: PolicyConfigurationPayload;
  displayPreferences?: PolicyDisplayPreferences;
  sealedAt?: string | null;
  blockedReason?: string | null;
  version: number;
}

// ============================================================================
// Module 7.3 — Policy Assignments & Governance
// ============================================================================

export type AssignmentKind = 'INHERITED' | 'CUSTOM' | 'RETAINED' | 'HISTORICAL';
export type GovernanceOperationKind = 'GLOBAL' | 'CUSTOM' | 'RESTORE_INHERITANCE' | 'HISTORICAL';

export interface CoursePolicyAssignmentView {
  id?: number | null;
  courseId: number;
  courseCode: string;
  courseName: string;
  assignmentKind: AssignmentKind;
  policyVersionId?: number | null;
  policyCode?: string | null;
  policyVersionNumber?: number | null;
  authorityScopeId?: number | null;
  effectiveFrom?: string | null;
  activatedAt?: string | null;
  displayPreferences?: PolicyDisplayPreferences;
  incompatibleReason?: string | null;
  version?: number;
}

export interface CourseAssignmentsOverview {
  globalPolicyVersionId?: number | null;
  globalPolicyCode?: string | null;
  globalPolicyVersionNumber?: number | null;
  courses: SpringPage<CoursePolicyAssignmentView>;
}

export interface PolicyComparisonView {
  beforeVersionId: number;
  afterVersionId: number;
  differences: Array<{
    path: string;
    beforeValue: unknown;
    afterValue: unknown;
    impact?: string;
  }>;
}

export interface PolicyImpactSelection {
  courseId: number;
  replaceCustom: boolean;
  authorityScopeId?: number | null;
}

export interface PolicyImpactPreview {
  impactId: number;
  operation: GovernanceOperationKind;
  confirmationDigest: string;
  expectedVersion?: number | null;
  affectedScopesCount: number;
  retainedScopesCount: number;
  protectedCustomCount: number;
  incompatibleScopesCount: number;
  affectedStudentsCount?: number | null;
  affectedRecordsCount?: number | null;
  recalculationIntent?: string | null;
  items: Array<{
    courseId: number;
    courseCode?: string;
    courseName?: string;
    disposition: 'AFFECTED' | 'RETAINED' | 'PROTECTED_CUSTOM' | 'INCOMPATIBLE';
    reason?: string | null;
  }>;
}

export interface PolicyActivationReceipt {
  receiptId: number;
  impactId: number;
  operation: GovernanceOperationKind;
  activatedAt: string;
  affectedScopesCount: number;
  retainedScopesCount: number;
  recalculationIntent?: string | null;
}

export interface GovernanceAuditEventView {
  id: number;
  eventType: string;
  actorId?: number | null;
  actorEmail?: string | null;
  actorRole?: string | null;
  targetType?: string | null;
  targetId?: string | null;
  versionNumber?: number | null;
  outcome: string;
  reason?: string | null;
  occurredAt: string;
}

// ============================================================================
// Module 7.4 — Common Result Staging Foundation
// ============================================================================

export type SourceOriginKind = 'SPREADSHEET' | 'MANUAL';
export type CandidateLifecycleState =
  | 'DRAFT'
  | 'PREVIEWED'
  | 'PARTIALLY_CONFIRMED'
  | 'CONFIRMED'
  | 'DISCARDED';
export type PartitionOutcome = 'CONFIRMED' | 'BLOCKED' | 'SKIPPED';
export type IssueSeverity = 'INFO' | 'WARNING' | 'PHASE_08_BLOCKER' | 'STAGING_BLOCKER';
export type ValueState =
  | 'PRESENT'
  | 'BLANK'
  | 'MISSING_COLUMN'
  | 'UNMAPPED_FIELD'
  | 'MISSING_SUBJECT'
  | 'ZERO'
  | 'ABSENT'
  | 'WITHHELD'
  | 'NOT_APPLICABLE'
  | 'UNKNOWN_TOKEN'
  | 'UNSUPPORTED';

export interface CandidateSummaryView {
  id: number;
  sourceId: number;
  sourceKind: SourceOriginKind;
  lifecycleState: CandidateLifecycleState;
  currentRevision: number;
  confirmedRevision?: number | null;
  currentPreviewDigest?: string | null;
  provisionalKey?: string | null;
  enrollmentId?: number | null;
  studentId?: number | null;
  courseId?: number | null;
  batchId?: number | null;
  curriculumId?: number | null;
  semesterId?: number | null;
  academicYearId?: number | null;
  authorityScopeId?: number | null;
  examContextId?: number | null;
  publicationReleaseId?: number | null;
  policyVersionId?: number | null;
  blockerCount: number;
  confirmationBlockerCount: number;
  phase08BlockerCount: number;
  lastActivityAt?: string | null;
  expiresAt?: string | null;
  createdAt?: string;
  updatedAt?: string;
  version: number;
}

export interface ObservationView {
  id?: number;
  partitionKey: string;
  scopeKind: 'SUBJECT' | 'COMPONENT' | 'AGGREGATE';
  subjectAssignmentId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: string | null;
  rawToken?: string | null;
  rawSourceType?: string | null;
  valueState: ValueState;
  numericValue?: DecimalText | null;
  maxValue?: DecimalText | null;
  gradeCode?: string | null;
  gradePoint?: DecimalText | null;
  creditsAssigned?: DecimalText | null;
  creditsEarned?: DecimalText | null;
  exceptionalStatus?: string | null;
  sourceCoordinate?: string | null;
  examContextId?: number | null;
  policyVersionId?: number | null;
}

export interface PreliminaryIssueView {
  id?: number;
  code: string;
  severity: IssueSeverity;
  blockingStaging: boolean;
  affectedScope: string;
  partitionKey?: string | null;
  sourceCoordinate?: string | null;
  message: string;
}

export interface CandidatePartitionView {
  partitionKey: string;
  label?: string;
  examContextId?: number | null;
  publicationReleaseId?: number | null;
  policyVersionId?: number | null;
  eligible: boolean;
  confirmed: boolean;
  confirmedRevision?: number | null;
  blockingReason?: string | null;
}

export interface ConfirmationReceiptView {
  candidateId: number;
  revisionNumber: number;
  idempotencyKey: string;
  previewDigest: string;
  confirmedCount: number;
  blockedCount: number;
  skippedCount: number;
  partitions: Array<{
    partitionKey: string;
    outcome: PartitionOutcome;
    blockingIssueCodes?: string[];
    message?: string | null;
  }>;
  confirmedAt: string;
}

export interface EvidenceHoldView {
  id: number;
  sourceId: number;
  active: boolean;
  reason: string;
  holdUntil?: string | null;
  placedAt: string;
  releasedAt?: string | null;
  version: number;
}

export interface SourceSummaryView {
  id: number;
  sourceKind: SourceOriginKind;
  originalFilename?: string | null;
  fileDigest?: string | null;
  retentionClass?: string | null;
  expiresAt?: string | null;
  holdActive?: boolean;
  activeHold?: EvidenceHoldView | null;
}

export interface CandidateDetailView {
  candidate: CandidateSummaryView;
  source: SourceSummaryView;
  currentRevision?: {
    revisionNumber: number;
    previewDigest?: string | null;
    createdAt: string;
  } | null;
  observations: ObservationView[];
  issues: PreliminaryIssueView[];
  receipts: ConfirmationReceiptView[];
  duplicateReviews: Array<{
    provisionalKey: string;
    conflict: boolean;
    message?: string;
  }>;
}

// ============================================================================
// Module 7.5 — Bulk Result Import & Mapping Profiles
// ============================================================================

export type ImportLayoutKind = 'LONG' | 'WIDE';
export type ImportJobStatus =
  | 'UPLOADED'
  | 'INSPECTED'
  | 'PREVIEWED'
  | 'PARTIALLY_CONFIRMED'
  | 'CONFIRMED'
  | 'FAILED'
  | 'DISCARDED';
export type ComparisonDisposition =
  | 'UNCHANGED'
  | 'CHANGED'
  | 'ADDED'
  | 'OMITTED'
  | 'CONFLICT_WITH_CONFIRMED';

export interface ImportJobSummary {
  id: number;
  sourceId: number;
  previousJobId?: number | null;
  sourceFilename?: string;
  fileFormat: 'XLSX' | 'CSV';
  jobStatus: ImportJobStatus;
  jobRevision: number;
  mappingProfileVersionId?: number | null;
  oneTimeMappingDigest?: string | null;
  layoutKind?: ImportLayoutKind | null;
  createdAt: string;
  updatedAt?: string;
  version: number;
}

export interface ImportSheetInfo {
  name: string;
  index: number;
  hidden: boolean;
  rowCountEstimate: number;
}

export interface InspectionResult {
  fileFormat: 'XLSX' | 'CSV';
  fileDigest: string;
  sheets: ImportSheetInfo[];
  selectedSheetName?: string | null;
  headerRows: string[][];
  sampleRows: Array<Array<{ rawToken: string; cellType: string; potentialLeadingZeroLoss: boolean }>>;
  diagnostics: string[];
}

export interface MappingTargetConfig {
  sourceColumnIndex: number;
  headerPath: string;
  targetCategory:
    | 'IGNORE'
    | 'STUDENT_ID'
    | 'HALL_TICKET'
    | 'EXTERNAL_ID'
    | 'COURSE_CODE'
    | 'BATCH_CODE'
    | 'SEMESTER'
    | 'EXAM_CONTEXT'
    | 'PUBLICATION_RELEASE'
    | 'SUBJECT_CODE'
    | 'COMPONENT_CODE'
    | 'MARKS'
    | 'MAX_MARKS'
    | 'GRADE'
    | 'GRADE_POINT'
    | 'CREDITS'
    | 'OFFICIAL_METRIC'
    | 'EXCEPTIONAL_STATUS';
  subjectAssignmentId?: number | null;
  componentCode?: string | null;
  metricCode?: string | null;
  namespace?: string | null;
}

export interface ImportMappingConfiguration {
  sheetName: string;
  headerRowIndex: number;
  layoutKind: ImportLayoutKind;
  defaultExamContextId?: number | null;
  defaultPublicationReleaseId?: number | null;
  defaultCourseId?: number | null;
  defaultAuthorityScopeId?: number | null;
  columns: MappingTargetConfig[];
}

export interface ImportPreviewSummary {
  jobId: number;
  jobRevision: number;
  jobStatus: ImportJobStatus;
  sourceId: number;
  fileDigest: string;
  sourceRows: number;
  distinctStudents: number;
  distinctEnrollments: number;
  totalObservations: number;
  totalPartitions: number;
  eligiblePartitions: number;
  blockedPartitions: number;
  warningCount: number;
  unresolvedIdentifierCount: number;
  unresolvedMappingCount: number;
  duplicateCount: number;
  conflictCount: number;
  mappingDigest?: string | null;
  headerSignature?: string | null;
  mappingProfileVersionId?: number | null;
  candidateIds: number[];
  diagnostics: string[];
  reimportComparison?: {
    countsByDisposition?: Record<ComparisonDisposition, number>;
    items?: Array<{ provisionalKey: string; disposition: ComparisonDisposition }>;
  } | null;
}

export interface ImportJobDetail {
  job: ImportJobSummary;
  inspection?: InspectionResult | null;
  mapping?: ImportMappingConfiguration | null;
  previewSummary?: ImportPreviewSummary | null;
}

export interface ImportConfirmationResult {
  jobId: number;
  jobStatus: ImportJobStatus;
  confirmedCandidates: number;
  confirmedPartitions: number;
  blockedPartitions: number;
  skippedPartitions: number;
  receipts: ConfirmationReceiptView[];
}

export interface MappingProfileSummary {
  id: number;
  code: string;
  name: string;
  layoutKind: ImportLayoutKind;
  fileFormat: 'XLSX' | 'CSV';
  courseId?: number | null;
  authorityScopeId?: number | null;
  status?: string;
  currentVersion?: number;
  latestVersionNumber?: number;
  latestVersionId?: number;
  archived?: boolean;
  version: number;
}

export interface ProfileVersionView {
  id: number;
  profileId: number;
  versionNumber: number;
  headerSignature?: string;
  mappingDigest?: string;
  config: ImportMappingConfiguration;
  createdAt?: string;
}

export interface MappingProfileDetail {
  profile?: MappingProfileSummary;
  latestVersion?: ProfileVersionView;
  // Backward-compatible optional flat fields
  id?: number;
  code?: string;
  name?: string;
  layoutKind?: ImportLayoutKind;
  fileFormat?: 'XLSX' | 'CSV';
  latestVersionNumber?: number;
  latestVersionId?: number;
  archived?: boolean;
  version?: number;
  courseId?: number | null;
  authorityScopeId?: number | null;
  headerPaths?: string[];
  config?: ImportMappingConfiguration;
  compatibleWithCurrentHeaders?: boolean;
  compatibilityWarnings?: string[];
}

// ============================================================================
// Module 7.6 — Individual Manual Result Entry
// ============================================================================

export type FieldRequirement = 'REQUIRED' | 'OPTIONAL' | 'INAPPLICABLE';

export interface ManualComponentField {
  componentCode: string;
  componentName: string;
  maxMarks?: DecimalText | null;
  passingMarks?: DecimalText | null;
  requirement: FieldRequirement;
}

export interface ManualSubjectFieldPlan {
  curriculumSubjectId: number;
  subjectCode: string;
  subjectName: string;
  unitType: string;
  requirementType: string;
  assignedCredits?: DecimalText | null;
  subjectMaxMarks?: DecimalText | null;
  subjectPassingMarks?: DecimalText | null;
  coveredByRelease: boolean;
  subjectMarksRequirement: FieldRequirement;
  gradeRequirement: FieldRequirement;
  gradePointsRequirement: FieldRequirement;
  outcomeRequirement: FieldRequirement;
  exceptionalStatusRequirement: FieldRequirement;
  components: ManualComponentField[];
}

export interface ManualAggregateFieldPlan {
  fieldPath: string;
  metricCode: string;
  label: string;
  requirement: FieldRequirement;
}

export interface ManualFieldPlan {
  resolutionStatus: string;
  enrollmentId: number;
  studentId: number;
  courseId: number;
  batchId: number;
  curriculumId?: number | null;
  semesterId: number;
  academicYearId: number;
  examContextId: number;
  publicationReleaseId: number;
  coverageKind: string;
  declaredCoverage?: string | null;
  policyBinding?: {
    policyVersionId: number;
    policyCode?: string;
    versionNumber?: number;
  } | null;
  policyMode: ResultPolicyMode;
  dependencyToken?: string | null;
  subjects: ManualSubjectFieldPlan[];
  aggregates: ManualAggregateFieldPlan[];
  allowedGradeCodes: string[];
  allowedExceptionalStatusCodes: string[];
  warnings: string[];
}

export interface ManualDraftObservationInput {
  partitionKey?: string;
  scope: 'SUBJECT' | 'COMPONENT' | 'AGGREGATE';
  curriculumSubjectId?: number | null;
  subjectCode?: string | null;
  componentCode?: string | null;
  metricCode?: string | null;
  fieldPath: string;
  rawValue?: string | null;
  maxMarks?: DecimalText | null;
  assignedCredits?: DecimalText | null;
  earnedCredits?: DecimalText | null;
  eligibleCredits?: DecimalText | null;
  explicitlyOmitted?: boolean;
}

export interface ManualDraftResumeView {
  candidateDetail: CandidateDetailView;
  fieldPlan: ManualFieldPlan;
  dependencyChanged: boolean;
  resumeWarnings: string[];
}
