import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { queryKeys } from '@/services/queryKeys';
import { resultService } from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';

function useCollegeId() {
  return useAuthStore((s) => s.user?.collegeId);
}

// ---- Queries ----

export function useResultSetupReadiness(draftId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.setupReadiness(collegeId, draftId),
    queryFn: () => resultService.getSetupReadiness(draftId),
    retry: false,
  });
}

export function useAuthorities() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.authorities(collegeId),
    queryFn: () => resultService.listAuthorities(),
    retry: false,
  });
}

export function useRegulations(authorityId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.regulations(collegeId, authorityId),
    queryFn: () => resultService.listRegulations(authorityId),
    retry: false,
  });
}

export function useAuthorityScopes() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.authorityScopes(collegeId),
    queryFn: () => resultService.listAuthorityScopes(),
    retry: false,
  });
}

export function useExternalIdentifiers() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.externalIdentifiers(collegeId),
    queryFn: () => resultService.listExternalIdentifiers(),
    retry: false,
  });
}

export function useSubjectEquivalences() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.subjectEquivalences(collegeId),
    queryFn: () => resultService.listSubjectEquivalences(),
    retry: false,
  });
}

export function useExamContexts() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.examContexts(collegeId),
    queryFn: () => resultService.listExamContexts(),
    retry: false,
  });
}

export function usePublicationReleases(examContextId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.releases(collegeId, examContextId ?? 0),
    queryFn: () => resultService.listReleases(examContextId!),
    enabled: Boolean(examContextId),
    retry: false,
  });
}

export function useResultPolicies() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.policies(collegeId),
    queryFn: () => resultService.listPolicies(),
    retry: false,
  });
}

export function usePolicyVersions(policyId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.policyVersions(collegeId, policyId ?? 0),
    queryFn: () => resultService.listPolicyVersions(policyId!),
    enabled: Boolean(policyId),
    retry: false,
  });
}

export function usePolicyDraft(draftId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.policyDraft(collegeId, draftId ?? 0),
    queryFn: () => resultService.getPolicyDraft(draftId!),
    enabled: Boolean(draftId),
    retry: false,
  });
}

export function useCoursePolicyAssignments(page = 0, size = 20) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.courseAssignments(collegeId, page, size),
    queryFn: () => resultService.getCoursePolicyAssignments(page, size),
    retry: false,
  });
}

export function useGovernanceAuditEvents(page = 0, size = 25) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.auditEvents(collegeId, page, size),
    queryFn: () => resultService.listAuditEvents(page, size),
    retry: false,
  });
}

export function useResultCandidates(params?: {
  state?: string;
  sourceId?: number;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.candidates(collegeId, params),
    queryFn: () => resultService.listCandidates(params),
    retry: false,
  });
}

export function useCandidateDetail(candidateId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.candidateDetail(collegeId, candidateId ?? 0),
    queryFn: () => resultService.getCandidateDetail(candidateId!),
    enabled: Boolean(candidateId),
    retry: false,
  });
}

export function useImportJobs(params?: { status?: string; page?: number; size?: number }) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.importJobs(collegeId, params),
    queryFn: () => resultService.listImportJobs(params),
    retry: false,
  });
}

export function useImportJobDetail(jobId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.importJobDetail(collegeId, jobId ?? 0),
    queryFn: () => resultService.getImportJobDetail(jobId!),
    enabled: Boolean(jobId),
    retry: false,
  });
}

export function useMappingProfiles() {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.mappingProfiles(collegeId),
    queryFn: () => resultService.listMappingProfiles(),
    retry: false,
  });
}

export function useMappingProfileDetail(profileId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.mappingProfileDetail(collegeId, profileId ?? 0),
    queryFn: () => resultService.getMappingProfileDetail(profileId!),
    enabled: Boolean(profileId),
    retry: false,
  });
}

export function useManualStudents(params: {
  search?: string;
  examContextId?: number;
  page?: number;
  size?: number;
}) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.manualStudents(collegeId, params),
    queryFn: () => resultService.searchManualStudents(params),
    enabled: Boolean(params.search && params.search.trim().length >= 1) || Boolean(params.examContextId),
    retry: false,
  });
}

export function useManualFieldPlan(
  enrollmentId?: number,
  examContextId?: number,
  publicationReleaseId?: number
) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.manualFieldPlan(
      collegeId,
      enrollmentId ?? 0,
      examContextId ?? 0,
      publicationReleaseId ?? 0
    ),
    queryFn: () =>
      resultService.getManualFieldPlan({
        enrollmentId: enrollmentId!,
        examContextId: examContextId!,
        publicationReleaseId: publicationReleaseId!,
      }),
    enabled: Boolean(enrollmentId && examContextId && publicationReleaseId),
    retry: false,
  });
}

export function useManualDrafts(page = 0, size = 20) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.manualDrafts(collegeId, page, size),
    queryFn: () => resultService.listManualDrafts(page, size),
    retry: false,
  });
}

export function useManualDraftDetail(candidateId?: number) {
  const collegeId = useCollegeId();
  return useQuery({
    queryKey: queryKeys.results.manualDraftDetail(collegeId, candidateId ?? 0),
    queryFn: () => resultService.getManualDraft(candidateId!),
    enabled: Boolean(candidateId),
    retry: false,
  });
}

// ---- Mutations with targeted invalidation ----

export function useInvalidateResults() {
  const qc = useQueryClient();
  const collegeId = useCollegeId();
  return {
    setup: () =>
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'setupReadiness'] }),
    references: () => {
      qc.invalidateQueries({ queryKey: queryKeys.results.authorities(collegeId) });
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'regulations'] });
      qc.invalidateQueries({ queryKey: queryKeys.results.authorityScopes(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.results.externalIdentifiers(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.results.subjectEquivalences(collegeId) });
      qc.invalidateQueries({ queryKey: queryKeys.results.examContexts(collegeId) });
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'releases'] });
    },
    policies: (policyId?: number) => {
      qc.invalidateQueries({ queryKey: queryKeys.results.policies(collegeId) });
      if (policyId) {
        qc.invalidateQueries({ queryKey: queryKeys.results.policyVersions(collegeId, policyId) });
      }
    },
    governance: () => {
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'courseAssignments'] });
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'auditEvents'] });
    },
    candidates: (candidateId?: number) => {
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'candidates'] });
      if (candidateId) {
        qc.invalidateQueries({ queryKey: queryKeys.results.candidateDetail(collegeId, candidateId) });
      }
    },
    imports: (jobId?: number) => {
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'importJobs'] });
      if (jobId) {
        qc.invalidateQueries({ queryKey: queryKeys.results.importJobDetail(collegeId, jobId) });
      }
    },
    manualDrafts: (candidateId?: number) => {
      qc.invalidateQueries({ queryKey: [...queryKeys.results.tenant(collegeId), 'manualDrafts'] });
      if (candidateId) {
        qc.invalidateQueries({ queryKey: queryKeys.results.manualDraftDetail(collegeId, candidateId) });
      }
    },
  };
}

export function useConfirmCandidateMutation(candidateId: number) {
  const inv = useInvalidateResults();
  return useMutation({
    mutationFn: (payload: {
      expectedRevision: number;
      previewDigest: string;
      selectedPartitions?: string[];
      idempotencyKey: string;
      expectedVersion: number;
    }) => resultService.confirmCandidate(candidateId, payload),
    onSuccess: () => {
      inv.candidates(candidateId);
      inv.manualDrafts(candidateId);
      inv.governance();
    },
  });
}
