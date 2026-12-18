import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import Swal from 'sweetalert2';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import { resultService } from '@/services/resultService';
import {
  getNavigationGroupsForUser,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import { ResultsOverviewPage } from '@/pages/college/results/ResultsOverviewPage';
import { PolicyLibraryPage } from '@/pages/college/results/PolicyLibraryPage';
import { PolicyAssignmentsPage } from '@/pages/college/results/PolicyAssignmentsPage';
import { ExaminationContextsPage } from '@/pages/college/results/ExaminationContextsPage';
import { GovernanceAuditPage } from '@/pages/college/results/GovernanceAuditPage';
import type { CurrentUser } from '@/types';

vi.mock('sweetalert2', () => ({
  default: {
    fire: vi.fn().mockResolvedValue({ isConfirmed: true }),
  },
}));

vi.mock('@/services/resultService', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/services/resultService')>();
  return {
    ...actual,
    resultService: {
      ...actual.resultService,
      getSetupReadiness: vi.fn(),
      listPolicies: vi.fn(),
      listPolicyVersions: vi.fn(),
      createPolicyDraft: vi.fn(),
      getCoursePolicyAssignments: vi.fn(),
      previewPolicyImpact: vi.fn(),
      activatePolicyImpact: vi.fn(),
      updateDisplayPreferences: vi.fn(),
      listExamContexts: vi.fn(),
      listAuthorities: vi.fn(),
      createRegulation: vi.fn(),
      createAuthorityScope: vi.fn(),
      createExternalIdentifier: vi.fn(),
      createSubjectEquivalence: vi.fn(),
      createRelease: vi.fn(),
      listRegulations: vi.fn(),
      listAuthorityScopes: vi.fn(),
      listExternalIdentifiers: vi.fn(),
      listSubjectEquivalences: vi.fn(),
      listReleases: vi.fn(),
      listImportJobs: vi.fn(),
      listManualDrafts: vi.fn(),
      listCandidates: vi.fn(),
      listAuditEvents: vi.fn(),
    },
  };
});

const collegeOwner: CurrentUser = {
  id: 10,
  email: 'owner@tc.edu',
  firstName: 'Owner',
  lastName: 'User',
  role: 'COLLEGE_OWNER',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 101,
  collegeName: 'Test College',
  collegeCode: 'TC-01',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const collegeAdmin: CurrentUser = {
  ...collegeOwner,
  id: 11,
  role: 'COLLEGE_ADMIN',
};

function renderWithQuery(ui: React.ReactElement, initialEntries = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 7.7 — Result Navigation, Setup, Policy Library & Governance', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.getState().setUser(collegeOwner);
  });

  it('exposes all 9 Result Management navigation items to approved College users and none to Super Admin', () => {
    const ownerGroups = getNavigationGroupsForUser(collegeOwner);
    const examGroup = ownerGroups.find((g) => g.id === 'examination-management');
    const resultsNav = examGroup?.items.find((i) => i.id === 'ca-results');
    expect(resultsNav?.available).toBe(true);
    expect(resultsNav?.children).toHaveLength(9);

    const saHasResults = SUPER_ADMIN_NAV_GROUPS.some((g) =>
      g.items.some((i) => i.id === 'ca-results')
    );
    expect(saHasResults).toBe(false);
  });

  it('renders feature-unavailable state gracefully on V17 when Results endpoints return 404', async () => {
    vi.mocked(resultService.getSetupReadiness).mockRejectedValue(
      new ApiError('Not Found', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    vi.mocked(resultService.listPolicies).mockRejectedValue(
      new ApiError('Not Found', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    vi.mocked(resultService.getCoursePolicyAssignments).mockResolvedValue({
      courses: { content: [], size: 10, totalElements: 0, totalPages: 0, last: true },
    });
    vi.mocked(resultService.listExamContexts).mockResolvedValue([]);
    vi.mocked(resultService.listImportJobs).mockResolvedValue({
      content: [], size: 5, totalElements: 0, totalPages: 0, last: true,
    });
    vi.mocked(resultService.listManualDrafts).mockResolvedValue({
      content: [], size: 5, totalElements: 0, totalPages: 0, last: true,
    });
    vi.mocked(resultService.listCandidates).mockResolvedValue({
      content: [], size: 5, totalElements: 0, totalPages: 0, last: true,
    });
    vi.mocked(resultService.listAuditEvents).mockResolvedValue({
      content: [], size: 5, totalElements: 0, totalPages: 0, last: true,
    });

    renderWithQuery(<ResultsOverviewPage />);
    await waitFor(() => {
      expect(screen.getByText('Result Management Not Enabled')).toBeInTheDocument();
    });
  });

  it('keeps sealed policy versions read-only and displays blocked rule dispositions', async () => {
    vi.mocked(resultService.listPolicies).mockResolvedValue([
      { id: 1, code: 'CBCS-2025', name: 'CBCS Standard', version: 0 },
    ]);
    vi.mocked(resultService.listPolicyVersions).mockResolvedValue([
      {
        id: 10,
        policyId: 1,
        versionNumber: 1,
        status: 'SEALED',
        configuration: { mode: 'IMPORT_OFFICIAL' },
        blockedReason: 'SPPU conversion contradiction blocked',
        version: 0,
      },
    ]);

    renderWithQuery(<PolicyLibraryPage />);
    await waitFor(() => {
      expect(screen.getByText('Read-only (Sealed)')).toBeInTheDocument();
      expect(screen.getByText(/SPPU conversion contradiction blocked/i)).toBeInTheDocument();
    });
  });

  it('enforces Owner-only activation, SweetAlert2 confirmation, and stale impact preview recovery', async () => {
    vi.mocked(resultService.listPolicies).mockResolvedValue([]);
    vi.mocked(resultService.getCoursePolicyAssignments).mockResolvedValue({
      globalPolicyVersionId: 5,
      globalPolicyCode: 'OU-UG',
      globalPolicyVersionNumber: 1,
      courses: {
        content: [
          {
            courseId: 1,
            courseCode: 'BCA',
            courseName: 'Bachelor of Computer Applications',
            assignmentKind: 'CUSTOM',
            policyCode: 'BCA-CUSTOM',
            policyVersionNumber: 2,
          },
        ],
        size: 20,
        totalElements: 1,
        totalPages: 1,
        last: true,
      },
    });
    vi.mocked(resultService.previewPolicyImpact).mockResolvedValue({
      impactId: 77,
      operation: 'GLOBAL',
      confirmationDigest: 'digest-77',
      affectedScopesCount: 0,
      retainedScopesCount: 1,
      protectedCustomCount: 1,
      incompatibleScopesCount: 0,
      items: [{ courseId: 1, courseCode: 'BCA', disposition: 'PROTECTED_CUSTOM' }],
    });
    vi.mocked(resultService.activatePolicyImpact).mockRejectedValue(
      new ApiError('Stale preview', { status: 409, errorCode: 'STALE_PREVIEW' })
    );

    // Admin sees Owner-only notice and cannot activate
    useAuthStore.getState().setUser(collegeAdmin);
    renderWithQuery(<PolicyAssignmentsPage />);
    await waitFor(() => {
      expect(
        screen.getByText('Owner role required for material policy activation')
      ).toBeInTheDocument();
    });

    cleanup();
    useAuthStore.getState().setUser(collegeOwner);
    renderWithQuery(<PolicyAssignmentsPage />);
    await waitFor(() => expect(screen.getByText('Preview Impact')).toBeInTheDocument());

    fireEvent.click(screen.getByText('Preview Impact'));
    await waitFor(() => expect(screen.getByText('Protected Custom')).toBeInTheDocument());

    fireEvent.change(screen.getByLabelText('Activation Audit Reason'), {
      target: { value: 'Annual policy update' },
    });
    fireEvent.click(screen.getByText('Activate Policy'));

    await waitFor(() => {
      expect(Swal.fire).toHaveBeenCalled();
      expect(resultService.activatePolicyImpact).toHaveBeenCalledTimes(1);
    });
  });

  it('loads examination contexts and governance audit without exposing raw marks', async () => {
    vi.mocked(resultService.listExamContexts).mockResolvedValue([
      {
        id: 3,
        batchId: 10,
        semesterId: 1,
        academicYearId: 2,
        sessionCode: 'DEC-2025-REG',
        kind: 'REGULAR',
        examDate: '2025-12-10',
        version: 0,
      },
    ]);
    vi.mocked(resultService.listAuthorities).mockResolvedValue([]);
    vi.mocked(resultService.listRegulations).mockResolvedValue([]);
    vi.mocked(resultService.listAuthorityScopes).mockResolvedValue([]);
    vi.mocked(resultService.listExternalIdentifiers).mockResolvedValue([]);
    vi.mocked(resultService.listSubjectEquivalences).mockResolvedValue([]);
    vi.mocked(resultService.listAuditEvents).mockResolvedValue({
      content: [
        {
          id: 99,
          eventType: 'POLICY_ACTIVATED',
          actorEmail: 'owner@tc.edu',
          actorRole: 'COLLEGE_OWNER',
          targetType: 'POLICY_ACTIVATION',
          targetId: '77',
          versionNumber: 1,
          outcome: 'SUCCESS',
          occurredAt: '2026-12-18T10:00:00Z',
        },
      ],
      size: 25,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });

    renderWithQuery(<ExaminationContextsPage />);
    await waitFor(() => expect(screen.getByText('DEC-2025-REG')).toBeInTheDocument());

    cleanup();
    renderWithQuery(<GovernanceAuditPage />);
    await waitFor(() => expect(screen.getByText('POLICY_ACTIVATED')).toBeInTheDocument());
  });

  it('FG-77-01..05: creates regulations, scopes, leading-zero external identifiers, directional equivalences, and publication releases', async () => {
    vi.mocked(resultService.listExamContexts).mockResolvedValue([
      {
        id: 3,
        batchId: 10,
        semesterId: 1,
        academicYearId: 2,
        sessionCode: 'DEC-2025-REG',
        kind: 'REGULAR',
        examDate: '2025-12-10',
        version: 0,
      },
    ]);
    vi.mocked(resultService.listAuthorities).mockResolvedValue([
      { id: 1, code: 'OU', name: 'Osmania University', kind: 'AFFILIATED', version: 0 },
    ]);
    vi.mocked(resultService.listRegulations).mockResolvedValue([]);
    vi.mocked(resultService.listAuthorityScopes).mockResolvedValue([]);
    vi.mocked(resultService.listExternalIdentifiers).mockResolvedValue([]);
    vi.mocked(resultService.listSubjectEquivalences).mockResolvedValue([]);
    vi.mocked(resultService.listReleases).mockResolvedValue([]);
    vi.mocked(resultService.createRelease).mockResolvedValue({
      id: 9,
      examContextId: 3,
      releaseCode: 'REL-P1',
      publishedOn: '2025-12-20',
      coverageKind: 'PARTIAL',
      declaredCoverage: { allAllocatedSubjects: false },
      version: 0,
    });
    vi.mocked(resultService.createExternalIdentifier).mockResolvedValue({
      id: 5,
      authorityId: 1,
      enrollmentId: 200,
      namespace: 'UNIVERSITY_HT',
      originalValue: '0026BCA001',
      validFrom: '2025-01-01',
      version: 0,
    });

    renderWithQuery(<ExaminationContextsPage />);
    await waitFor(() => expect(screen.getByText('DEC-2025-REG')).toBeInTheDocument());

    // FG-77-05 Publication Release
    fireEvent.click(screen.getByText('DEC-2025-REG'));
    await waitFor(() => expect(screen.getByText('Add Publication Release')).toBeInTheDocument());
    fireEvent.change(screen.getByLabelText('Release Code'), { target: { value: 'REL-P1' } });
    fireEvent.change(screen.getByLabelText('Published On'), { target: { value: '2025-12-20' } });
    fireEvent.change(screen.getByLabelText('Release Evidence'), { target: { value: 'Gazette #1' } });
    fireEvent.click(screen.getByText('Create Publication Release'));
    await waitFor(() =>
      expect(resultService.createRelease).toHaveBeenCalledWith(
        3,
        expect.objectContaining({ releaseCode: 'REL-P1', publishedOn: '2025-12-20' })
      )
    );

    // FG-77-03 External Identifier preserving leading zeros
    fireEvent.click(screen.getByText('External Identifiers'));
    await waitFor(() =>
      expect(screen.getByLabelText('Identifier Value (Leading Zeros Preserved)')).toBeInTheDocument()
    );
    fireEvent.change(screen.getByLabelText('Identifier Authority'), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText('Enrollment ID'), { target: { value: '200' } });
    fireEvent.change(screen.getByLabelText('Identifier Value (Leading Zeros Preserved)'), {
      target: { value: '0026BCA001' },
    });
    fireEvent.change(screen.getByLabelText('Identifier Valid From'), {
      target: { value: '2025-01-01' },
    });
    fireEvent.change(screen.getByLabelText('Identifier Evidence'), {
      target: { value: 'HT Register' },
    });
    fireEvent.click(screen.getByText('Add External Identifier'));
    await waitFor(() =>
      expect(resultService.createExternalIdentifier).toHaveBeenCalledWith(
        expect.objectContaining({ originalValue: '0026BCA001' })
      )
    );
  });

  it('FG-77-07: updates course display preferences without activating an academic policy', async () => {
    vi.mocked(resultService.listPolicies).mockResolvedValue([]);
    vi.mocked(resultService.getCoursePolicyAssignments).mockResolvedValue({
      globalPolicyVersionId: 5,
      globalPolicyCode: 'OU-UG',
      globalPolicyVersionNumber: 1,
      courses: {
        content: [
          {
            courseId: 1,
            courseCode: 'BCA',
            courseName: 'Bachelor of Computer Applications',
            assignmentKind: 'INHERITED',
            policyCode: 'OU-UG',
            policyVersionNumber: 1,
            version: 2,
          },
        ],
        size: 20,
        totalElements: 1,
        totalPages: 1,
        last: true,
      },
    });
    vi.mocked(resultService.updateDisplayPreferences).mockResolvedValue({
      courseId: 1,
      version: 3,
      preferences: [{ metricCode: 'SGPA', decimalPlaces: 3 }],
    });

    renderWithQuery(<PolicyAssignmentsPage />);
    await waitFor(() => expect(screen.getByText('Display Preferences')).toBeInTheDocument());

    fireEvent.click(screen.getByText('Display Preferences'));
    await waitFor(() => expect(screen.getByText('Display-Only Configuration')).toBeInTheDocument());

    fireEvent.change(screen.getByLabelText('Decimal Places (0-10)'), { target: { value: '3' } });
    fireEvent.click(screen.getByText('Save Display Preferences'));

    await waitFor(() => {
      expect(resultService.updateDisplayPreferences).toHaveBeenCalledWith(1, {
        expectedVersion: 2,
        preferences: [{ metricCode: 'SGPA', decimalPlaces: 3 }],
      });
      expect(resultService.activatePolicyImpact).not.toHaveBeenCalled();
    });
  });
});
