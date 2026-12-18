import { apiClient, isApiError } from './api';
import type {
  AcademicAuthorityView,
  AcademicRegulationView,
  AuthorityScopeView,
  CandidateDetailView,
  CandidateSummaryView,
  ConfirmationReceiptView,
  CourseAssignmentsOverview,
  EnrollmentOptionView,
  EvidenceHoldView,
  ExamContextView,
  ExternalIdentifierView,
  GovernanceAuditEventView,
  GovernanceOperationKind,
  ImportConfirmationResult,
  ImportJobDetail,
  ImportJobSummary,
  ImportMappingConfiguration,
  ImportPreviewSummary,
  ManualDraftObservationInput,
  ManualDraftResumeView,
  ManualFieldPlan,
  MappingProfileDetail,
  MappingProfileSummary,
  PolicyActivationReceipt,
  PolicyComparisonView,
  PolicyConfigurationPayload,
  PolicyDisplayPreferences,
  PolicyDraftView,
  PolicyImpactPreview,
  PolicyImpactSelection,
  PreliminaryIssueView,
  PublicationReleaseView,
  ResultPolicySummary,
  ResultPolicyVersionView,
  SetupReadinessView,
  SpringPage,
  SubjectEquivalenceView,
} from '@/types/results';

const BASE = '/college/results';

/**
 * Results controllers return raw DTOs directly (not wrapped in { success, data }).
 * If an older or mocked envelope is ever encountered, unwrap safely.
 */
function unwrapResult<T>(payload: T | { data: T; success?: boolean }): T {
  if (
    payload !== null &&
    typeof payload === 'object' &&
    'success' in payload &&
    'data' in payload
  ) {
    return (payload as { data: T }).data;
  }
  return payload as T;
}

export function isResultFeatureDisabledError(error: unknown): boolean {
  if (!isApiError(error)) return false;
  return (
    error.status === 404 ||
    error.errorCode === 'FEATURE_DISABLED' ||
    error.errorCode === 'RESULTS_FEATURE_DISABLED'
  );
}

export function generateIdempotencyKey(prefix = 'res'): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return `${prefix}-${crypto.randomUUID()}`;
  }
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

function triggerBlobDownload(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}

export const resultService = {
  // ---- 7.1 Reference & Contexts ----
  async listAuthorities(): Promise<AcademicAuthorityView[]> {
    const res = await apiClient.get<AcademicAuthorityView[]>(`${BASE}/authorities`);
    return unwrapResult(res.data);
  },
  async createAuthority(payload: {
    code: string;
    name: string;
    kind: string;
    evidence: string;
  }): Promise<AcademicAuthorityView> {
    const res = await apiClient.post<AcademicAuthorityView>(`${BASE}/authorities`, payload);
    return unwrapResult(res.data);
  },
  async listRegulations(authorityId?: number): Promise<AcademicRegulationView[]> {
    const res = await apiClient.get<AcademicRegulationView[]>(`${BASE}/regulations`, {
      params: authorityId ? { authorityId } : undefined,
    });
    return unwrapResult(res.data);
  },
  async createRegulation(payload: {
    authorityId: number;
    code: string;
    revision: number;
    name: string;
    evidence: string;
  }): Promise<AcademicRegulationView> {
    const res = await apiClient.post<AcademicRegulationView>(`${BASE}/regulations`, payload);
    return unwrapResult(res.data);
  },
  async listAuthorityScopes(): Promise<AuthorityScopeView[]> {
    const res = await apiClient.get<AuthorityScopeView[]>(`${BASE}/authority-scopes`);
    return unwrapResult(res.data);
  },
  async createAuthorityScope(payload: {
    regulationId: number;
    courseId: number;
    curriculumId?: number | null;
    batchId?: number | null;
    academicYearId?: number | null;
    validFrom: string;
    validTo?: string | null;
    supersedesId?: number | null;
    expectedVersion?: number | null;
    evidence: string;
  }): Promise<AuthorityScopeView> {
    const res = await apiClient.post<AuthorityScopeView>(`${BASE}/authority-scopes`, payload);
    return unwrapResult(res.data);
  },
  async listExternalIdentifiers(): Promise<ExternalIdentifierView[]> {
    const res = await apiClient.get<ExternalIdentifierView[]>(`${BASE}/external-identifiers`);
    return unwrapResult(res.data);
  },
  async createExternalIdentifier(payload: {
    authorityId: number;
    enrollmentId: number;
    examContextId?: number | null;
    namespace: string;
    originalValue: string;
    historicalAlias?: string | null;
    validFrom: string;
    validTo?: string | null;
    supersedesId?: number | null;
    expectedVersion?: number | null;
    evidence: string;
  }): Promise<ExternalIdentifierView> {
    const res = await apiClient.post<ExternalIdentifierView>(
      `${BASE}/external-identifiers`,
      payload
    );
    return unwrapResult(res.data);
  },
  async listSubjectEquivalences(): Promise<SubjectEquivalenceView[]> {
    const res = await apiClient.get<SubjectEquivalenceView[]>(`${BASE}/subject-equivalences`);
    return unwrapResult(res.data);
  },
  async createSubjectEquivalence(payload: {
    authorityScopeId: number;
    sourceAssignmentId: number;
    targetAssignmentId: number;
    validFrom: string;
    validTo?: string | null;
    evidence: string;
  }): Promise<SubjectEquivalenceView> {
    const res = await apiClient.post<SubjectEquivalenceView>(
      `${BASE}/subject-equivalences`,
      payload
    );
    return unwrapResult(res.data);
  },
  async listExamContexts(): Promise<ExamContextView[]> {
    const res = await apiClient.get<ExamContextView[]>(`${BASE}/exam-contexts`);
    return unwrapResult(res.data);
  },
  async createExamContext(payload: {
    batchId: number;
    semesterId: number;
    academicYearId: number;
    sessionCode: string;
    kind: string;
    examDate: string;
    evidence: string;
  }): Promise<ExamContextView> {
    const res = await apiClient.post<ExamContextView>(`${BASE}/exam-contexts`, payload);
    return unwrapResult(res.data);
  },
  async listReleases(examContextId: number): Promise<PublicationReleaseView[]> {
    const res = await apiClient.get<PublicationReleaseView[]>(
      `${BASE}/exam-contexts/${examContextId}/releases`
    );
    return unwrapResult(res.data);
  },
  async createRelease(
    examContextId: number,
    payload: {
      previousReleaseId?: number | null;
      releaseCode: string;
      publishedOn: string;
      coverageKind: string;
      declaredCoverage: Record<string, unknown>;
      evidence: string;
    }
  ): Promise<PublicationReleaseView> {
    const res = await apiClient.post<PublicationReleaseView>(
      `${BASE}/exam-contexts/${examContextId}/releases`,
      payload
    );
    return unwrapResult(res.data);
  },
  async listEnrollmentOptions(params: {
    examContextId?: number;
    search?: string;
    page?: number;
    size?: number;
  }): Promise<SpringPage<EnrollmentOptionView>> {
    const res = await apiClient.get<SpringPage<EnrollmentOptionView>>(
      `${BASE}/enrollment-options`,
      { params }
    );
    return unwrapResult(res.data);
  },

  // ---- 7.2 Setup & Policy Library ----
  async getSetupReadiness(draftId?: number): Promise<SetupReadinessView> {
    const res = await apiClient.get<SetupReadinessView>(`${BASE}/setup-readiness`, {
      params: draftId ? { draftId } : undefined,
    });
    return unwrapResult(res.data);
  },
  async listPolicies(): Promise<ResultPolicySummary[]> {
    const res = await apiClient.get<ResultPolicySummary[]>(`${BASE}/policies`);
    return unwrapResult(res.data);
  },
  async createPolicy(payload: { code: string; name: string }): Promise<ResultPolicySummary> {
    const res = await apiClient.post<ResultPolicySummary>(`${BASE}/policies`, payload);
    return unwrapResult(res.data);
  },
  async listPolicyVersions(policyId: number): Promise<ResultPolicyVersionView[]> {
    const res = await apiClient.get<ResultPolicyVersionView[]>(
      `${BASE}/policies/${policyId}/versions`
    );
    return unwrapResult(res.data);
  },
  async createPolicyDraft(
    policyId: number,
    payload?: { sourceVersionId?: number | null; sourceExpectedVersion?: number | null }
  ): Promise<PolicyDraftView> {
    const res = await apiClient.post<PolicyDraftView>(
      `${BASE}/policies/${policyId}/drafts`,
      payload ?? {}
    );
    return unwrapResult(res.data);
  },
  async getPolicyDraft(draftId: number): Promise<PolicyDraftView> {
    const res = await apiClient.get<PolicyDraftView>(`${BASE}/policy-drafts/${draftId}`);
    return unwrapResult(res.data);
  },
  async updatePolicyDraft(
    draftId: number,
    payload: {
      expectedVersion: number;
      configuration: PolicyConfigurationPayload;
      displayPreferences?: PolicyDisplayPreferences;
    }
  ): Promise<PolicyDraftView> {
    const res = await apiClient.patch<PolicyDraftView>(`${BASE}/policy-drafts/${draftId}`, payload);
    return unwrapResult(res.data);
  },
  async validatePolicyDraft(draftId: number): Promise<PolicyDraftView> {
    const res = await apiClient.post<PolicyDraftView>(
      `${BASE}/policy-drafts/${draftId}/validate`,
      {}
    );
    return unwrapResult(res.data);
  },

  // ---- 7.3 Governance & Assignments ----
  async getCoursePolicyAssignments(page = 0, size = 20): Promise<CourseAssignmentsOverview> {
    const res = await apiClient.get<CourseAssignmentsOverview>(
      `${BASE}/course-policy-assignments`,
      { params: { page, size } }
    );
    return unwrapResult(res.data);
  },
  async comparePolicies(
    beforeVersionId: number,
    afterVersionId: number
  ): Promise<PolicyComparisonView> {
    const res = await apiClient.get<PolicyComparisonView>(`${BASE}/policy-comparisons`, {
      params: { beforeVersionId, afterVersionId },
    });
    return unwrapResult(res.data);
  },
  async listAuditEvents(page = 0, size = 25): Promise<SpringPage<GovernanceAuditEventView>> {
    const res = await apiClient.get<SpringPage<GovernanceAuditEventView>>(`${BASE}/audit-events`, {
      params: { page, size },
    });
    return unwrapResult(res.data);
  },
  async previewPolicyImpact(payload: {
    operation: GovernanceOperationKind;
    draftId?: number | null;
    expectedVersion?: number | null;
    selections: PolicyImpactSelection[];
    historicalApplicability?: Record<string, unknown> | null;
  }): Promise<PolicyImpactPreview> {
    const res = await apiClient.post<PolicyImpactPreview>(`${BASE}/policy-impacts`, payload);
    return unwrapResult(res.data);
  },
  async activatePolicyImpact(payload: {
    impactId: number;
    expectedVersion?: number | null;
    confirmationDigest: string;
    confirmed: boolean;
    reason: string;
    idempotencyKey: string;
  }): Promise<PolicyActivationReceipt> {
    const res = await apiClient.post<PolicyActivationReceipt>(
      `${BASE}/policy-activations`,
      payload
    );
    return unwrapResult(res.data);
  },
  async updateDisplayPreferences(
    courseId: number,
    payload: {
      expectedVersion?: number | null;
      preferences: Array<{ metricCode: string; decimalPlaces: number }>;
    }
  ): Promise<{ courseId: number; version?: number | null; preferences: Array<{ metricCode: string; decimalPlaces: number }> }> {
    const res = await apiClient.patch(`${BASE}/display-preferences/${courseId}`, payload);
    return unwrapResult(res.data);
  },

  // ---- 7.4 Common Staging ----
  async listCandidates(params?: {
    state?: string;
    sourceId?: number;
    page?: number;
    size?: number;
  }): Promise<SpringPage<CandidateSummaryView>> {
    const res = await apiClient.get<SpringPage<CandidateSummaryView>>(`${BASE}/candidates`, {
      params,
    });
    return unwrapResult(res.data);
  },
  async getCandidateDetail(candidateId: number): Promise<CandidateDetailView> {
    const res = await apiClient.get<CandidateDetailView>(`${BASE}/candidates/${candidateId}`);
    return unwrapResult(res.data);
  },
  async getCandidateIssues(candidateId: number): Promise<PreliminaryIssueView[]> {
    const res = await apiClient.get<PreliminaryIssueView[]>(
      `${BASE}/candidates/${candidateId}/issues`
    );
    return unwrapResult(res.data);
  },
  async getCandidateReceipts(candidateId: number): Promise<ConfirmationReceiptView[]> {
    const res = await apiClient.get<ConfirmationReceiptView[]>(
      `${BASE}/candidates/${candidateId}/receipts`
    );
    return unwrapResult(res.data);
  },
  async confirmCandidate(
    candidateId: number,
    payload: {
      expectedRevision: number;
      previewDigest: string;
      selectedPartitions?: string[];
      idempotencyKey: string;
      expectedVersion: number;
    }
  ): Promise<ConfirmationReceiptView> {
    const res = await apiClient.post<ConfirmationReceiptView>(
      `${BASE}/candidates/${candidateId}/confirmations`,
      payload
    );
    return unwrapResult(res.data);
  },
  async manageEvidenceHold(
    sourceId: number,
    payload: {
      action: 'PLACE' | 'RELEASE';
      reason: string;
      holdUntil?: string | null;
      holdId?: number | null;
      expectedVersion?: number | null;
    }
  ): Promise<EvidenceHoldView> {
    const res = await apiClient.post<EvidenceHoldView>(
      `${BASE}/sources/${sourceId}/holds`,
      payload
    );
    return unwrapResult(res.data);
  },
  async downloadSourceFile(sourceId: number, fallbackFilename = `source-${sourceId}`): Promise<void> {
    const res = await apiClient.get<Blob>(`${BASE}/sources/${sourceId}/download`, {
      responseType: 'blob',
    });
    triggerBlobDownload(res.data, fallbackFilename);
  },

  // ---- 7.5 Bulk Result Import & Mapping Profiles ----
  async listImportJobs(params?: {
    status?: string;
    page?: number;
    size?: number;
  }): Promise<SpringPage<ImportJobSummary>> {
    const res = await apiClient.get<SpringPage<ImportJobSummary>>(`${BASE}/imports`, { params });
    return unwrapResult(res.data);
  },
  async getImportJobDetail(jobId: number): Promise<ImportJobDetail> {
    const res = await apiClient.get<ImportJobDetail>(`${BASE}/imports/${jobId}`);
    return unwrapResult(res.data);
  },
  async uploadImportFile(
    file: File,
    previousJobId?: number | null,
    onProgress?: (pct: number) => void
  ): Promise<ImportJobDetail> {
    const form = new FormData();
    form.append('file', file);
    const res = await apiClient.post<ImportJobDetail>(`${BASE}/imports`, form, {
      params: previousJobId ? { previousJobId } : undefined,
      headers: { 'Content-Type': 'multipart/form-data' },
      onUploadProgress: (evt) => {
        if (onProgress && evt.total) {
          onProgress(Math.round((evt.loaded * 100) / evt.total));
        }
      },
    });
    return unwrapResult(res.data);
  },
  async previewImportJob(
    jobId: number,
    payload: {
      expectedJobVersion: number;
      mappingProfileVersionId?: number | null;
      mapping?: ImportMappingConfiguration | null;
    }
  ): Promise<ImportPreviewSummary> {
    const res = await apiClient.post<ImportPreviewSummary>(
      `${BASE}/imports/${jobId}/previews`,
      payload
    );
    return unwrapResult(res.data);
  },
  async confirmImportJob(
    jobId: number,
    payload: {
      expectedJobVersion: number;
      idempotencyKey: string;
      selections?: Array<{
        candidateId: number;
        expectedRevision: number;
        expectedVersion: number;
        previewDigest: string;
        selectedPartitions?: string[];
      }>;
    }
  ): Promise<ImportConfirmationResult> {
    const res = await apiClient.post<ImportConfirmationResult>(
      `${BASE}/imports/${jobId}/confirmations`,
      payload
    );
    return unwrapResult(res.data);
  },
  async discardImportJob(jobId: number, expectedVersion: number): Promise<ImportJobSummary> {
    const res = await apiClient.post<ImportJobSummary>(
      `${BASE}/imports/${jobId}/discard`,
      {},
      { params: { expectedVersion } }
    );
    return unwrapResult(res.data);
  },
  async downloadImportTemplate(): Promise<void> {
    const res = await apiClient.get<Blob>(`${BASE}/imports/template`, { responseType: 'blob' });
    triggerBlobDownload(res.data, 'acadlytic-result-import-template.csv');
  },
  async downloadImportDiagnostics(jobId: number): Promise<void> {
    const res = await apiClient.get<Blob>(`${BASE}/imports/${jobId}/diagnostics`, {
      responseType: 'blob',
    });
    triggerBlobDownload(res.data, `result-import-${jobId}-diagnostics.csv`);
  },
  async listMappingProfiles(): Promise<MappingProfileSummary[]> {
    const res = await apiClient.get<MappingProfileSummary[]>(`${BASE}/mapping-profiles`);
    return unwrapResult(res.data);
  },
  async getMappingProfileDetail(profileId: number): Promise<MappingProfileDetail> {
    const res = await apiClient.get<MappingProfileDetail>(`${BASE}/mapping-profiles/${profileId}`);
    return unwrapResult(res.data);
  },
  async createMappingProfile(payload: {
    code: string;
    name: string;
    layoutKind: 'LONG' | 'WIDE';
    fileFormat: 'XLSX' | 'CSV';
    courseId?: number | null;
    authorityScopeId?: number | null;
    headerPaths?: string[];
    config: ImportMappingConfiguration;
  }): Promise<MappingProfileDetail> {
    const res = await apiClient.post<MappingProfileDetail>(`${BASE}/mapping-profiles`, payload);
    return unwrapResult(res.data);
  },
  async createMappingProfileVersion(
    profileId: number,
    payload: {
      expectedVersion: number;
      headerPaths?: string[];
      config: ImportMappingConfiguration;
    }
  ): Promise<MappingProfileDetail> {
    const res = await apiClient.post<MappingProfileDetail>(
      `${BASE}/mapping-profiles/${profileId}/versions`,
      payload
    );
    return unwrapResult(res.data);
  },
  async archiveMappingProfile(profileId: number, expectedVersion: number): Promise<MappingProfileSummary> {
    const res = await apiClient.post<MappingProfileSummary>(
      `${BASE}/mapping-profiles/${profileId}/archive`,
      {},
      { params: { expectedVersion } }
    );
    return unwrapResult(res.data);
  },

  // ---- 7.6 Individual Manual Result Entry ----
  async searchManualStudents(params: {
    search?: string;
    examContextId?: number;
    page?: number;
    size?: number;
  }): Promise<SpringPage<EnrollmentOptionView>> {
    const res = await apiClient.get<SpringPage<EnrollmentOptionView>>(
      `${BASE}/manual-entry/students`,
      { params }
    );
    return unwrapResult(res.data);
  },
  async getManualFieldPlan(params: {
    enrollmentId: number;
    examContextId: number;
    publicationReleaseId: number;
  }): Promise<ManualFieldPlan> {
    const res = await apiClient.get<ManualFieldPlan>(`${BASE}/manual-entry/field-plan`, {
      params,
    });
    return unwrapResult(res.data);
  },
  async listManualDrafts(page = 0, size = 20): Promise<SpringPage<CandidateSummaryView>> {
    const res = await apiClient.get<SpringPage<CandidateSummaryView>>(`${BASE}/manual-drafts`, {
      params: { page, size },
    });
    return unwrapResult(res.data);
  },
  async createManualDraft(payload: {
    enrollmentId: number;
    examContextId: number;
    publicationReleaseId: number;
    evidenceReference: string;
    entries: ManualDraftObservationInput[];
  }): Promise<ManualDraftResumeView> {
    const res = await apiClient.post<ManualDraftResumeView>(`${BASE}/manual-drafts`, payload);
    return unwrapResult(res.data);
  },
  async getManualDraft(candidateId: number): Promise<ManualDraftResumeView> {
    const res = await apiClient.get<ManualDraftResumeView>(`${BASE}/manual-drafts/${candidateId}`);
    return unwrapResult(res.data);
  },
  async updateManualDraft(
    candidateId: number,
    payload: {
      expectedVersion: number;
      evidenceReference?: string | null;
      entries: ManualDraftObservationInput[];
    }
  ): Promise<ManualDraftResumeView> {
    const res = await apiClient.patch<ManualDraftResumeView>(
      `${BASE}/manual-drafts/${candidateId}`,
      payload
    );
    return unwrapResult(res.data);
  },
  async previewManualDraft(
    candidateId: number,
    expectedVersion: number
  ): Promise<ManualDraftResumeView> {
    const res = await apiClient.post<ManualDraftResumeView>(
      `${BASE}/manual-drafts/${candidateId}/previews`,
      { expectedVersion }
    );
    return unwrapResult(res.data);
  },
  async discardManualDraft(
    candidateId: number,
    expectedVersion: number
  ): Promise<CandidateSummaryView> {
    const res = await apiClient.delete<CandidateSummaryView>(
      `${BASE}/manual-drafts/${candidateId}`,
      { params: { expectedVersion } }
    );
    return unwrapResult(res.data);
  },
};
