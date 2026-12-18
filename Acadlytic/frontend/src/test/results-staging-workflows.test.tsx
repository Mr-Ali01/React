import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import Swal from 'sweetalert2';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import { resultService } from '@/services/resultService';
import { BulkResultImportPage } from '@/pages/college/results/BulkResultImportPage';
import { MappingProfilesPage } from '@/pages/college/results/MappingProfilesPage';
import { ManualResultEntryPage } from '@/pages/college/results/ManualResultEntryPage';
import { CandidateDetailPage } from '@/pages/college/results/CandidateDetailPage';
import type { CurrentUser } from '@/types';
import type { CandidateDetailView, ManualDraftResumeView } from '@/types/results';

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
      listImportJobs: vi.fn(),
      getImportJobDetail: vi.fn(),
      previewImportJob: vi.fn(),
      confirmImportJob: vi.fn(),
      discardImportJob: vi.fn(),
      listMappingProfiles: vi.fn(),
      getMappingProfileDetail: vi.fn(),
      createMappingProfileVersion: vi.fn(),
      listExamContexts: vi.fn(),
      downloadImportDiagnostics: vi.fn(),
      listReleases: vi.fn(),
      searchManualStudents: vi.fn(),
      getManualFieldPlan: vi.fn(),
      getManualDraft: vi.fn(),
      updateManualDraft: vi.fn(),
      previewManualDraft: vi.fn(),
      confirmCandidate: vi.fn(),
      discardManualDraft: vi.fn(),
      getCandidateDetail: vi.fn(),
      downloadSourceFile: vi.fn(),
      manageEvidenceHold: vi.fn(),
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

describe('Module 7.7 — Bulk Import, Manual Entry & Common Staging Workflows', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.getState().setUser(collegeOwner);
  });

  it('displays import preview counts, corrected-reimport comparison, immutable confirmed partitions, and stable idempotency', async () => {
    vi.mocked(resultService.listImportJobs).mockResolvedValue({
      content: [
        {
          id: 50,
          sourceId: 500,
          previousJobId: 49,
          fileFormat: 'XLSX',
          jobStatus: 'PARTIALLY_CONFIRMED',
          jobRevision: 1,
          layoutKind: 'LONG',
          createdAt: '2026-12-18T00:00:00Z',
          version: 1,
        },
      ],
      size: 10,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    vi.mocked(resultService.listMappingProfiles).mockResolvedValue([]);
    vi.mocked(resultService.listExamContexts).mockResolvedValue([]);
    vi.mocked(resultService.getImportJobDetail).mockResolvedValue({
      job: {
        id: 50,
        sourceId: 500,
        previousJobId: 49,
        fileFormat: 'XLSX',
        jobStatus: 'PARTIALLY_CONFIRMED',
        jobRevision: 1,
        layoutKind: 'LONG',
        createdAt: '2026-12-18T00:00:00Z',
        version: 1,
      },
      inspection: {
        fileFormat: 'XLSX',
        fileDigest: 'sha256-abc',
        sheets: [{ name: 'Results', index: 0, hidden: false, rowCountEstimate: 10 }],
        headerRows: [['HT', 'SUB', 'MARKS']],
        sampleRows: [],
        diagnostics: [],
      },
      previewSummary: {
        jobId: 50,
        jobRevision: 1,
        jobStatus: 'PARTIALLY_CONFIRMED',
        sourceId: 500,
        fileDigest: 'sha256-abc',
        sourceRows: 10,
        distinctStudents: 2,
        distinctEnrollments: 2,
        totalObservations: 10,
        totalPartitions: 2,
        eligiblePartitions: 1,
        blockedPartitions: 0,
        warningCount: 1,
        unresolvedIdentifierCount: 0,
        unresolvedMappingCount: 0,
        duplicateCount: 0,
        conflictCount: 1,
        candidateIds: [1, 2],
        diagnostics: [],
        reimportComparison: {
          countsByDisposition: {
            UNCHANGED: 6,
            CHANGED: 2,
            ADDED: 1,
            OMITTED: 1,
            CONFLICT_WITH_CONFIRMED: 0,
          },
        },
      },
    });
    vi.mocked(resultService.previewImportJob).mockResolvedValue({
      jobId: 50,
      jobRevision: 1,
      jobStatus: 'PARTIALLY_CONFIRMED',
      sourceId: 500,
      fileDigest: 'sha256-abc',
      sourceRows: 10,
      distinctStudents: 2,
      distinctEnrollments: 2,
      totalObservations: 10,
      totalPartitions: 2,
      eligiblePartitions: 1,
      blockedPartitions: 0,
      warningCount: 1,
      unresolvedIdentifierCount: 0,
      unresolvedMappingCount: 0,
      duplicateCount: 0,
      conflictCount: 1,
      candidateIds: [1, 2],
      diagnostics: [],
    });
    vi.mocked(resultService.getCandidateDetail)
      .mockResolvedValueOnce({
        candidate: {
          id: 1,
          sourceId: 500,
          sourceKind: 'SPREADSHEET',
          lifecycleState: 'CONFIRMED',
          currentRevision: 1,
          currentPreviewDigest: 'prev-1',
          provisionalKey: '0026BCA001',
          blockerCount: 0,
          confirmationBlockerCount: 0,
          phase08BlockerCount: 0,
          version: 1,
        },
        source: { id: 500, sourceKind: 'SPREADSHEET', fileDigest: 'sha256-abc' },
        observations: [],
        issues: [],
        receipts: [],
        duplicateReviews: [],
      })
      .mockResolvedValueOnce({
        candidate: {
          id: 2,
          sourceId: 500,
          sourceKind: 'SPREADSHEET',
          lifecycleState: 'PREVIEWED',
          currentRevision: 1,
          currentPreviewDigest: 'prev-2',
          provisionalKey: '0026BCA002',
          blockerCount: 0,
          confirmationBlockerCount: 0,
          phase08BlockerCount: 0,
          version: 0,
        },
        source: { id: 500, sourceKind: 'SPREADSHEET', fileDigest: 'sha256-abc' },
        observations: [],
        issues: [],
        receipts: [],
        duplicateReviews: [],
      });

    vi.mocked(resultService.confirmImportJob)
      .mockRejectedValueOnce(new ApiError('Transient error', { status: 503, errorCode: 'UNAVAILABLE' }))
      .mockResolvedValueOnce({
        jobId: 50,
        jobStatus: 'CONFIRMED',
        confirmedCandidates: 1,
        confirmedPartitions: 1,
        blockedPartitions: 0,
        skippedPartitions: 0,
        receipts: [],
      });

    renderWithQuery(<BulkResultImportPage />);
    await waitFor(() => expect(screen.getByText(/Reimport of #49/i)).toBeInTheDocument());

    fireEvent.click(screen.getByText('Inspect'));
    await waitFor(() => {
      expect(screen.getByText(/Corrected Reimport Comparison:/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('Generate Staging Preview'));
    await waitFor(() => {
      expect(screen.getByText('Confirmed (Locked)')).toBeInTheDocument();
      expect(screen.getByText('Eligible')).toBeInTheDocument();
    });

    // Retry with identical selection keeps exact same idempotency key; success modal fires only after backend 200
    fireEvent.click(screen.getByText(/Confirm Eligible Partitions \(1\)/i));
    await waitFor(() => expect(resultService.confirmImportJob).toHaveBeenCalledTimes(1));
    const firstKey = vi.mocked(resultService.confirmImportJob).mock.calls[0][1].idempotencyKey;

    fireEvent.click(screen.getByText(/Confirm Eligible Partitions \(1\)/i));
    await waitFor(() => expect(resultService.confirmImportJob).toHaveBeenCalledTimes(2));
    const retryKey = vi.mocked(resultService.confirmImportJob).mock.calls[1][1].idempotencyKey;
    expect(retryKey).toBe(firstKey);
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ icon: 'success' }));

    fireEvent.click(screen.getByText('Diagnostics CSV'));
    expect(resultService.downloadImportDiagnostics).toHaveBeenCalledWith(50);
  });

  it('renders dynamic ManualFieldPlan, preserves exact decimals, surfaces resumeWarnings, and preserves input on 409 stale edit', async () => {
    const resumeDraft: ManualDraftResumeView = {
      candidateDetail: {
        candidate: {
          id: 88,
          sourceId: 880,
          sourceKind: 'MANUAL',
          lifecycleState: 'PREVIEWED',
          currentRevision: 2,
          currentPreviewDigest: 'man-digest-88',
          enrollmentId: 200,
          examContextId: 10,
          publicationReleaseId: 20,
          policyVersionId: 5,
          blockerCount: 0,
          confirmationBlockerCount: 0,
          phase08BlockerCount: 0,
          version: 3,
        },
        source: { id: 880, sourceKind: 'MANUAL' },
        observations: [
          {
            partitionKey: 'MANUAL',
            scopeKind: 'SUBJECT',
            subjectAssignmentId: 101,
            valueState: 'PRESENT',
            numericValue: '85.50',
          },
        ],
        issues: [],
        receipts: [],
        duplicateReviews: [],
      },
      dependencyChanged: true,
      resumeWarnings: ['Global Default changed; historical binding Policy #5 preserved.'],
      fieldPlan: {
        resolutionStatus: 'RESOLVED',
        enrollmentId: 200,
        studentId: 20,
        courseId: 1,
        batchId: 2,
        semesterId: 1,
        academicYearId: 1,
        examContextId: 10,
        publicationReleaseId: 20,
        coverageKind: 'PARTIAL',
        policyBinding: { policyVersionId: 5, policyCode: 'OU-UG', versionNumber: 1 },
        policyMode: 'IMPORT_OFFICIAL',
        allowedGradeCodes: ['O', 'A+'],
        allowedExceptionalStatusCodes: ['AB', 'WH'],
        warnings: [],
        subjects: [
          {
            curriculumSubjectId: 101,
            subjectCode: 'BCA101',
            subjectName: 'Programming in C',
            unitType: 'THEORY',
            requirementType: 'CORE',
            subjectMaxMarks: '100',
            coveredByRelease: true,
            subjectMarksRequirement: 'REQUIRED',
            gradeRequirement: 'OPTIONAL',
            gradePointsRequirement: 'INAPPLICABLE',
            outcomeRequirement: 'OPTIONAL',
            exceptionalStatusRequirement: 'OPTIONAL',
            components: [],
          },
          {
            curriculumSubjectId: 102,
            subjectCode: 'BCA102',
            subjectName: 'Unpublished Elective',
            unitType: 'THEORY',
            requirementType: 'ELECTIVE',
            coveredByRelease: false,
            subjectMarksRequirement: 'INAPPLICABLE',
            gradeRequirement: 'INAPPLICABLE',
            gradePointsRequirement: 'INAPPLICABLE',
            outcomeRequirement: 'INAPPLICABLE',
            exceptionalStatusRequirement: 'INAPPLICABLE',
            components: [],
          },
        ],
        aggregates: [
          { fieldPath: 'aggregates.SGPA', metricCode: 'SGPA', label: 'SGPA', requirement: 'OPTIONAL' },
        ],
      },
    };

    vi.mocked(resultService.listExamContexts).mockResolvedValue([]);
    vi.mocked(resultService.getManualDraft).mockResolvedValue(resumeDraft);
    vi.mocked(resultService.updateManualDraft).mockRejectedValue(
      new ApiError('Version mismatch', { status: 409, errorCode: 'STALE_VERSION' })
    );

    renderWithQuery(<ManualResultEntryPage />, ['/college/results/manual-entry?draftId=88']);

    await waitFor(() => {
      expect(
        screen.getByText(/Global Default changed; historical binding Policy #5 preserved./i)
      ).toBeInTheDocument();
      expect(screen.getByText('Outside Release Coverage')).toBeInTheDocument();
    });

    const marksInput = screen.getByDisplayValue('85.50') as HTMLInputElement;
    fireEvent.change(marksInput, { target: { value: '86.25' } });
    fireEvent.click(screen.getByText('Save Draft'));

    await waitFor(() => {
      expect(screen.getByText('Stale Revision Conflict')).toBeInTheDocument();
      expect((screen.getByDisplayValue('86.25') as HTMLInputElement).value).toBe('86.25');
    });
  });

  it('supports private source download and Owner-only evidence hold on CandidateDetailPage', async () => {
    const detail: CandidateDetailView = {
      candidate: {
        id: 71,
        sourceId: 710,
        sourceKind: 'SPREADSHEET',
        lifecycleState: 'CONFIRMED',
        currentRevision: 1,
        provisionalKey: '0026BCA001',
        policyVersionId: 5,
        blockerCount: 0,
        confirmationBlockerCount: 0,
        phase08BlockerCount: 0,
        version: 1,
      },
      source: {
        id: 710,
        sourceKind: 'SPREADSHEET',
        originalFilename: 'ou-results.xlsx',
        fileDigest: 'sha256-xyz',
        retentionClass: 'CONFIRMED_365_DAYS',
      },
      observations: [],
      issues: [],
      receipts: [],
      duplicateReviews: [],
    };
    vi.mocked(resultService.getCandidateDetail).mockResolvedValue(detail);

    renderWithQuery(
      <Routes>
        <Route path="/college/results/candidates/:candidateId" element={<CandidateDetailPage />} />
      </Routes>,
      ['/college/results/candidates/71']
    );

    await waitFor(() => {
      expect(screen.getByText('Download Source')).toBeInTheDocument();
      expect(screen.getByText('Place Evidence Hold')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('Download Source'));
    expect(resultService.downloadSourceFile).toHaveBeenCalledWith(710, 'ou-results.xlsx');
  });

  it('FG-77-06: creates a new mapping profile version while preserving prior immutable versions', async () => {
    vi.mocked(resultService.listMappingProfiles).mockResolvedValue([
      {
        id: 12,
        code: 'OU-LONG',
        name: 'OU Long Format',
        layoutKind: 'LONG',
        fileFormat: 'XLSX',
        currentVersion: 1,
        latestVersionNumber: 1,
        latestVersionId: 101,
        archived: false,
        version: 0,
      },
    ]);
    vi.mocked(resultService.getMappingProfileDetail).mockResolvedValue({
      profile: {
        id: 12,
        code: 'OU-LONG',
        name: 'OU Long Format',
        layoutKind: 'LONG',
        fileFormat: 'XLSX',
        currentVersion: 1,
        version: 0,
      },
      latestVersion: {
        id: 101,
        profileId: 12,
        versionNumber: 1,
        mappingDigest: 'digest-v1',
        config: {
          sheetName: 'Results',
          headerRowIndex: 0,
          layoutKind: 'LONG',
          columns: [],
        },
      },
    });
    vi.mocked(resultService.createMappingProfileVersion).mockResolvedValue({
      profile: {
        id: 12,
        code: 'OU-LONG',
        name: 'OU Long Format',
        layoutKind: 'LONG',
        fileFormat: 'XLSX',
        currentVersion: 2,
        version: 1,
      },
      latestVersion: {
        id: 102,
        profileId: 12,
        versionNumber: 2,
        mappingDigest: 'digest-v2',
        config: {
          sheetName: 'Results',
          headerRowIndex: 1,
          layoutKind: 'LONG',
          columns: [],
        },
      },
    });

    renderWithQuery(<MappingProfilesPage />);
    await waitFor(() => expect(screen.getByText('Manage Versions')).toBeInTheDocument());

    fireEvent.click(screen.getByText('Manage Versions'));
    await waitFor(() => expect(screen.getByText(/Profile Versioning \(FG-77-06\)/i)).toBeInTheDocument());

    fireEvent.change(screen.getByLabelText('Header Row Index'), { target: { value: '1' } });
    fireEvent.click(screen.getByText('Create New Profile Version'));

    await waitFor(() =>
      expect(resultService.createMappingProfileVersion).toHaveBeenCalledWith(
        12,
        expect.objectContaining({
          expectedVersion: 0,
          config: expect.objectContaining({ headerRowIndex: 1 }),
        })
      )
    );
  });
});
