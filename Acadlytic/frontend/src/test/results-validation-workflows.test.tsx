import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import Swal from 'sweetalert2';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import { getNavigationGroupsForUser } from '@/config/navigation';
import { resultService } from '@/services/resultService';
import { resultValidationService } from '@/services/resultValidationService';
import { ValidationDashboardPage } from '@/pages/college/results/validation/ValidationDashboardPage';
import { ValidationQueuePage } from '@/pages/college/results/validation/ValidationQueuePage';
import { CandidateValidationDetailPage } from '@/pages/college/results/validation/CandidateValidationDetailPage';
import { BulkCorrectionPage } from '@/pages/college/results/validation/BulkCorrectionPage';
import { ReimportReconciliationPage } from '@/pages/college/results/validation/ReimportReconciliationPage';
import { ProcessingReadinessQueuePage } from '@/pages/college/results/validation/ProcessingReadinessQueuePage';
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
      getCandidateDetail: vi.fn(),
      listCandidates: vi.fn(),
      listImportJobs: vi.fn(),
      uploadImportFile: vi.fn(),
      getImportJobDetail: vi.fn(),
      previewImportJob: vi.fn(),
      listMappingProfiles: vi.fn(),
      getMappingProfileDetail: vi.fn(),
    },
  };
});

vi.mock('@/services/resultValidationService', () => ({
  resultValidationService: {
    getDashboardSummary: vi.fn(),
    listReadinessQueue: vi.fn(),
    listOutbox: vi.fn(),
    listIssues: vi.fn(),
    getPartitionHistory: vi.fn(),
    getReadinessDetail: vi.fn(),
    applyIndividualCorrection: vi.fn(),
    acknowledgeWarning: vi.fn(),
    revokeWarningAcknowledgment: vi.fn(),
    previewBulkCorrections: vi.fn(),
    confirmBulkCorrections: vi.fn(),
    previewReimportReconciliation: vi.fn(),
    confirmReimportReconciliation: vi.fn(),
    requestManualRevalidation: vi.fn(),
    retryFailedOutbox: vi.fn(),
    discoverUnvalidated: vi.fn(),
  },
}));

const collegeOwner: CurrentUser = {
  id: 10,
  email: 'owner@demo.edu',
  firstName: 'Demo',
  lastName: 'Owner',
  role: 'COLLEGE_OWNER',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 1,
  collegeName: 'Demo College',
  collegeCode: 'DC-01',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const superAdmin: CurrentUser = {
  id: 1,
  email: 'sa@acadlytic.edu',
  firstName: 'Super',
  lastName: 'Admin',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: null,
  managementUnlocked: true,
};

function wrap(ui: React.ReactElement, initialEntries = ['/']) {
  const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 8.7 Validation & Correction Workflows (AC-87-01..07)', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({ user: collegeOwner, isAuthenticated: true });
  });

  it('AC-87-01: renders ValidationDashboardPage with FG-87-01 counts, worker status, and excludes SUPER_ADMIN nav', async () => {
    vi.mocked(resultValidationService.getDashboardSummary).mockResolvedValue({
      confirmedPartitionCount: 18,
      readyCount: 11,
      notReadyCount: 4,
      staleCount: 3,
      unvalidatedCount: 0,
      pendingOutboxCount: 1,
      failedOutboxCount: 0,
      autoWorkerEnabled: false,
    });
    vi.mocked(resultValidationService.listReadinessQueue).mockResolvedValue({
      items: [
        {
          candidateId: 18,
          partitionKey: 'PART-A',
          sourceKind: 'FILE',
          sourceRef: 'MSC_S3.xlsx',
          studentName: 'Asha Demo',
          studentCode: '0007',
          examSessionCode: 'EX-031',
          releaseCode: 'REL-014',
          policyName: 'Demo CBCS v2',
          confirmedRevision: 1,
          currentCorrectionRevision: 1,
          readinessState: 'READY_FOR_PROCESSING',
          blockingCount: 0,
          ackRequiredWarningCount: 0,
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
    });

    wrap(<ValidationDashboardPage />);
    await waitFor(() => {
      expect(screen.getByText('Validation Dashboard')).toBeInTheDocument();
      expect(screen.getByText('18')).toBeInTheDocument();
      expect(screen.getByText('11')).toBeInTheDocument();
      expect(screen.getByText(/disabled by default/i)).toBeInTheDocument();
      expect(screen.getByText(/Asha Demo \(0007\)/)).toBeInTheDocument();
    });

    const ownerNav = getNavigationGroupsForUser(collegeOwner).flatMap((g) => g.items);
    const saNav = getNavigationGroupsForUser(superAdmin).flatMap((g) => g.items);
    expect(ownerNav.some((i) => i.id === 'ca-result-validation' && i.available)).toBe(true);
    expect(saNav.some((i) => i.id === 'ca-result-validation')).toBe(false);
  });

  it('AC-87-02: renders ValidationQueuePage with BLOCKING and ACK_REQUIRED issues', async () => {
    vi.mocked(resultValidationService.listIssues).mockResolvedValue({
      items: [
        {
          issue: {
            id: 1,
            validationRunId: 15,
            candidateId: 19,
            partitionKey: 'PART-B',
            observationRef: '44',
            issueCode: 'VAL_MARKS_EXCEEDS_MAX',
            severity: 'BLOCKING',
            affectedScope: 'CS301:EXT',
            message: 'Marks 85 exceed max 70',
            createdAt: '2026-12-18T10:00:00Z',
          },
          currentRun: true,
          acknowledgeable: false,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });

    wrap(<ValidationQueuePage />);
    await waitFor(() => {
      expect(screen.getByText('VAL_MARKS_EXCEEDS_MAX')).toBeInTheDocument();
      expect(screen.getAllByText('BLOCKING').length).toBeGreaterThan(0);
    });
  });

  it('AC-87-03 & AC-87-06: CandidateValidationDetailPage preserves inputs on 409 stale conflict and supports warning ack', async () => {
    vi.mocked(resultService.getCandidateDetail).mockResolvedValue({
      candidate: {
        id: 19,
        collegeId: 1,
        sourceId: 5,
        sourceKind: 'FILE',
        lifecycleState: 'CONFIRMED',
        currentRevision: 1,
        confirmedRevision: 1,
        provisionalKey: '0008',
        examContextId: 31,
        publicationReleaseId: 14,
        policyVersionId: 2,
        version: 4,
      },
      observations: [],
      issues: [],
      revisions: [],
      receipts: [],
    } as never);
    vi.mocked(resultValidationService.getReadinessDetail).mockResolvedValue({
      candidateId: 19,
      partitionKey: 'PART-B',
      confirmedRevision: 1,
      currentCorrectionRevision: 0,
      latestOutboxGeneration: 1,
      latestRun: {
        id: 15,
        collegeId: 1,
        candidateId: 19,
        partitionKey: 'PART-B',
        candidateRevision: 1,
        correctionRevision: 0,
        requestGeneration: 1,
        policyVersionId: 2,
        dependencyDigest: 'd',
        validationDigest: 'v',
        status: 'COMPLETED',
        blockingCount: 1,
        ackRequiredWarningCount: 1,
        advisoryWarningCount: 0,
        infoCount: 0,
        executedAt: '2026-12-18T10:00:00Z',
        version: 0,
      },
      unresolvedBlockingIssues: [
        {
          id: 101,
          validationRunId: 15,
          candidateId: 19,
          partitionKey: 'PART-B',
          issueCode: 'VAL_MARKS_EXCEEDS_MAX',
          severity: 'BLOCKING',
          affectedScope: 'CS301:EXT',
          message: 'Marks 85 exceed max 70',
          createdAt: '2026-12-18T10:00:00Z',
        },
      ],
      unacknowledgedWarnings: [
        {
          id: 102,
          validationRunId: 15,
          candidateId: 19,
          partitionKey: 'PART-B',
          issueCode: 'COMP_MISSING_NON_CREDIT_SUBJECT',
          severity: 'WARNING',
          warningKind: 'ACK_REQUIRED',
          warningFingerprint: 'a'.repeat(64),
          affectedScope: 'SUBJECT:NC1',
          message: 'Non-credit subject missing',
          createdAt: '2026-12-18T10:00:00Z',
        },
      ],
    });
    vi.mocked(resultValidationService.getPartitionHistory).mockResolvedValue({
      candidateId: 19,
      partitionKey: 'PART-B',
      candidateRevision: 1,
      currentCorrectionRevision: 0,
      validationRuns: [],
      correctionRevisions: [],
      acknowledgments: [],
      effectiveObservations: [
        {
          effectiveObservationKey: 'OBS:44',
          originalObservationId: 44,
          excluded: false,
          scope: 'COMPONENT',
          subjectCode: 'CS301',
          componentCode: 'EXT',
          metricCode: 'MARKS',
          rawToken: '85',
          normalizedDecimal: '85',
          normalizedMaxDecimal: '70',
        },
      ],
    });
    vi.mocked(resultValidationService.applyIndividualCorrection).mockRejectedValue(
      new ApiError('Stale correction revision', { status: 409, errorCode: 'RESULT_VALIDATION_STALE' })
    );

    wrap(
      <Routes>
        <Route
          path="/college/results/validation/candidates/:candidateId/partitions/:partitionKey"
          element={<CandidateValidationDetailPage />}
        />
      </Routes>,
      ['/college/results/validation/candidates/19/partitions/PART-B']
    );

    await waitFor(() => {
      expect(screen.getByText('VAL_MARKS_EXCEEDS_MAX')).toBeInTheDocument();
      expect(screen.getByText('COMP_MISSING_NON_CREDIT_SUBJECT')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText(/Effective vs Original/i));
    fireEvent.click(screen.getByText('Replace'));
    const decInput = screen.getByPlaceholderText('e.g. 58.00') as HTMLInputElement;
    fireEvent.change(decInput, { target: { value: '58.00' } });
    const reasonInput = screen.getByPlaceholderText('Audit reason for correction') as HTMLInputElement;
    fireEvent.change(reasonInput, { target: { value: 'Marksheet verification' } });
    fireEvent.click(screen.getByText('Confirm REPLACE'));

    await waitFor(() => {
      expect(Swal.fire).toHaveBeenCalledWith(
        expect.objectContaining({ title: expect.stringMatching(/Stale revision/i) })
      );
      expect(decInput.value).toBe('58.00');
      expect(reasonInput.value).toBe('Marksheet verification');
    });
  });

  it('AC-87-04: BulkCorrectionPage previews dependency groups and shows partial-success outcomes', async () => {
    vi.mocked(resultValidationService.listIssues).mockResolvedValue({
      items: [
        {
          issue: {
            id: 1,
            validationRunId: 15,
            candidateId: 19,
            partitionKey: 'PART-B',
            observationRef: '44',
            issueCode: 'VAL_MARKS_EXCEEDS_MAX',
            severity: 'BLOCKING',
            affectedScope: 'CS301:EXT',
            message: 'Exceeds max',
            createdAt: '2026-12-18T10:00:00Z',
          },
          currentRun: true,
          acknowledgeable: false,
        },
      ],
      page: 0,
      size: 50,
      totalElements: 1,
    });
    vi.mocked(resultValidationService.previewBulkCorrections).mockResolvedValue({
      previewDigest: 'p'.repeat(64),
      totalItems: 1,
      distinctPartitions: 1,
      eligibleGroupCount: 1,
      blockedGroupCount: 1,
      items: [
        {
          index: 0,
          candidateId: 19,
          partitionKey: 'PART-B',
          dependencyGroupKey: 'GRP-1',
          operation: 'REPLACE',
          targetKey: 'OBS:44',
          eligible: true,
          message: 'Eligible',
        },
      ],
    });
    vi.mocked(resultValidationService.confirmBulkCorrections).mockResolvedValue({
      previewDigest: 'p'.repeat(64),
      idempotencyKey: 'bulk-1',
      appliedGroups: 1,
      blockedGroups: 1,
      skippedGroups: 0,
      groups: [
        {
          dependencyGroupKey: 'GRP-1',
          status: 'APPLIED',
          appliedCount: 1,
          correctionRevisions: [1],
        },
      ],
    });

    wrap(<BulkCorrectionPage />);
    await waitFor(() => expect(screen.getByText('Load Flagged Observations')).not.toBeDisabled());
    fireEvent.click(screen.getByText('Load Flagged Observations'));
    fireEvent.change(screen.getByPlaceholderText('Exact decimal string'), { target: { value: '58.00' } });
    fireEvent.change(screen.getByPlaceholderText('Scrutiny batch reason'), { target: { value: 'Batch fix' } });
    fireEvent.click(screen.getByText('Preview Dependency Groups'));

    await waitFor(() => expect(screen.getByText('Confirm Eligible Groups')).toBeInTheDocument());
    fireEvent.click(screen.getByText('Confirm Eligible Groups'));

    await waitFor(() => {
      expect(Swal.fire).toHaveBeenCalledWith(
        expect.objectContaining({ title: 'Partial bulk correction completed' })
      );
    });
  });

  it('REV-87-02 / AC-87-05: ReimportReconciliationPage connects upload, mapping preview, reconciliation, and selected confirmation', async () => {
    vi.mocked(resultService.listImportJobs).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0, last: true });
    vi.mocked(resultService.listCandidates).mockResolvedValue({ content: [], page: 0, size: 50, totalElements: 0, totalPages: 0, last: true });
    vi.mocked(resultService.listMappingProfiles).mockResolvedValue([
      { id: 7, code: 'MSC_W', name: 'MSC Wide', layoutKind: 'WIDE', fileFormat: 'XLSX', currentVersion: 1, archived: false },
    ] as never);
    vi.mocked(resultService.getMappingProfileDetail).mockResolvedValue({
      profile: { id: 7, code: 'MSC_W', name: 'MSC Wide', layoutKind: 'WIDE', fileFormat: 'XLSX', currentVersion: 1, archived: false },
      latestVersion: { id: 71, profileId: 7, versionNumber: 1, createdAt: '2026-12-18T10:00:00Z', config: {} as never },
    } as never);
    vi.mocked(resultService.uploadImportFile).mockResolvedValue({
      job: { id: 12, sourceFilename: 'corrected.xlsx', version: 1 },
    } as never);
    vi.mocked(resultService.previewImportJob).mockResolvedValue({
      sourceRows: 3,
      eligiblePartitions: 1,
      blockedPartitions: 0,
    } as never);
    vi.mocked(resultService.getCandidateDetail).mockResolvedValue({
      candidate: { id: 18, version: 2 },
      observations: [],
      issues: [],
      revisions: [],
      receipts: [],
    } as never);
    vi.mocked(resultValidationService.previewReimportReconciliation).mockResolvedValue({
      previewDigest: 'r'.repeat(64),
      correctedImportJobId: 12,
      targetCandidateId: 18,
      partitionKey: 'PART-A',
      candidateRevision: 1,
      currentCorrectionRevision: 0,
      fileDigest: 'f'.repeat(64),
      mappingDigest: 'm'.repeat(64),
      unchangedCount: 0,
      changedCount: 1,
      addedCount: 0,
      omittedCount: 1,
      conflictCount: 1,
      ambiguousCount: 1,
      items: [
        { canonicalKey: 'CS301:EXT', disposition: 'CHANGED', proposedOperation: 'REPLACE', scope: 'COMPONENT', currentEffectiveValue: '85', incomingValue: '58' },
        { canonicalKey: 'CS303:LAB', disposition: 'OMITTED', scope: 'COMPONENT', currentEffectiveValue: '81' },
        { canonicalKey: 'CS304:EXT', disposition: 'CONFLICT', scope: 'COMPONENT', currentEffectiveValue: 'EXCLUDED', incomingValue: '45' },
        { canonicalKey: 'CS305:EXT', disposition: 'AMBIGUOUS', scope: 'COMPONENT', currentEffectiveValue: '50', incomingValue: '55' },
      ],
    });
    vi.mocked(resultValidationService.confirmReimportReconciliation).mockResolvedValue({
      previewDigest: 'r'.repeat(64),
      idempotencyKey: 'reimp-1',
      appliedCount: 1,
      newCorrectionRevision: 1,
      effectiveObservations: [],
      revalidationOutbox: {} as never,
    });

    wrap(<ReimportReconciliationPage />);
    const fileInput = screen.getByLabelText('Corrected result file') as HTMLInputElement;
    const file = new File(['dummy'], 'corrected.xlsx', { type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' });
    fireEvent.change(fileInput, { target: { files: [file] } });
    fireEvent.click(screen.getByText('Upload & Inspect File'));
    await waitFor(() => expect(resultService.uploadImportFile).toHaveBeenCalled());

    fireEvent.click(screen.getByText('Run Mapping Preview'));
    await waitFor(() => expect(screen.getByText(/Mapping Preview Ready/i)).toBeInTheDocument());

    fireEvent.change(screen.getByPlaceholderText('e.g. 18'), { target: { value: '18' } });
    fireEvent.click(screen.getByText('Generate Reconciliation Preview'));

    await waitFor(() => {
      expect(screen.getByText('CHANGED')).toBeInTheDocument();
      expect(screen.getByText('OMITTED')).toBeInTheDocument();
      expect(screen.getByText('CONFLICT')).toBeInTheDocument();
      expect(screen.getByText('AMBIGUOUS')).toBeInTheDocument();
      expect(screen.getByText('Confirm Selected (1)')).toBeInTheDocument();
    });

    fireEvent.change(screen.getByPlaceholderText('Reason for applying selected reimport changes'), {
      target: { value: 'Apply corrected file' },
    });
    fireEvent.click(screen.getByText('Confirm Selected (1)'));
    await waitFor(() => expect(resultValidationService.confirmReimportReconciliation).toHaveBeenCalled());
  });

  it('REV-87-03: CandidateValidationDetailPage blocks unconfirmed or skipped partitions from validation actions', async () => {
    vi.mocked(resultService.getCandidateDetail).mockResolvedValue({
      candidate: { id: 25, lifecycleState: 'PARTIALLY_CONFIRMED', version: 1 },
      observations: [],
      issues: [],
      revisions: [],
      receipts: [],
    } as never);
    vi.mocked(resultValidationService.getReadinessDetail).mockRejectedValue(
      new ApiError('Confirmed result candidate not found', { status: 404, errorCode: 'RESULT_CANDIDATE_NOT_FOUND' })
    );
    vi.mocked(resultValidationService.getPartitionHistory).mockRejectedValue(
      new ApiError('Confirmed result candidate not found', { status: 404, errorCode: 'RESULT_CANDIDATE_NOT_FOUND' })
    );

    wrap(
      <Routes>
        <Route
          path="/college/results/validation/candidates/:candidateId/partitions/:partitionKey"
          element={<CandidateValidationDetailPage />}
        />
      </Routes>,
      ['/college/results/validation/candidates/25/partitions/BLOCKED-PART']
    );

    await waitFor(() => {
      expect(screen.getByText('Partition Ineligible for Validation')).toBeInTheDocument();
      expect(screen.queryByText('Confirm REPLACE')).not.toBeInTheDocument();
    });
  });

  it('AC-87-07 & FG-87-02: ProcessingReadinessQueuePage renders readiness and retries FAILED outbox jobs', async () => {
    vi.mocked(resultValidationService.listReadinessQueue).mockResolvedValue({
      items: [
        {
          candidateId: 18,
          partitionKey: 'PART-A',
          sourceKind: 'FILE',
          confirmedRevision: 1,
          currentCorrectionRevision: 1,
          readinessState: 'READY_FOR_PROCESSING',
          blockingCount: 0,
          ackRequiredWarningCount: 0,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });
    vi.mocked(resultValidationService.listOutbox).mockResolvedValue({
      items: [
        {
          id: 99,
          collegeId: 1,
          candidateId: 19,
          candidateRevision: 1,
          correctionRevision: 0,
          partitionKey: 'PART-B',
          triggerKind: 'STAGING_CONFIRMED',
          requestGeneration: 1,
          dedupKey: 'd',
          requestPayloadDigest: 'p',
          dependencyDigest: 'dep',
          status: 'FAILED',
          attemptCount: 5,
          lastErrorCode: 'TECHNICAL_ERROR',
          lastErrorMessage: 'Transient timeout',
          createdAt: '2026-12-18T10:00:00Z',
          updatedAt: '2026-12-18T10:05:00Z',
          version: 1,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });
    vi.mocked(resultValidationService.retryFailedOutbox).mockResolvedValue({ id: 100 } as never);

    wrap(<ProcessingReadinessQueuePage />);
    await waitFor(() => expect(screen.getAllByText('READY_FOR_PROCESSING').length).toBeGreaterThan(0));
    fireEvent.click(screen.getByText('Validation Outbox Jobs'));
    await waitFor(() => expect(screen.getByText('Retry')).toBeInTheDocument());
    fireEvent.click(screen.getByText('Retry'));
    await waitFor(() => expect(resultValidationService.retryFailedOutbox).toHaveBeenCalledWith(99));
  });
});
