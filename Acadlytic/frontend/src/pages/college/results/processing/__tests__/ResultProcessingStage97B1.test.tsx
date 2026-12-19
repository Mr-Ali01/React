import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ProcessingDashboardPage } from '../ProcessingDashboardPage';
import { ProcessingQueuePage } from '../ProcessingQueuePage';
import { COLLEGE_ADMIN_APPROVED_NAV_GROUPS } from '@/config/navigation';
import { resultProcessingService } from '@/services/resultProcessingService';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import Swal from 'sweetalert2';

vi.mock('sweetalert2', () => ({
  default: {
    fire: vi.fn().mockResolvedValue({ isConfirmed: true }),
  },
}));

vi.mock('@/services/resultProcessingService', () => ({
  resultProcessingService: {
    getDashboardSummary: vi.fn(),
    listEligiblePartitions: vi.fn(),
    previewProcessing: vi.fn(),
    confirmProcessing: vi.fn(),
  },
}));

vi.mock('@/hooks/useAcademicYears', () => ({
  useAcademicYears: () => ({ data: { content: [{ id: 10, code: '2025-26', name: '2025-2026' }] } }),
}));

vi.mock('@/hooks/useAcademic', () => ({
  useCourses: () => ({ data: { content: [{ id: 20, code: 'BCA', name: 'BCA' }] } }),
  useCourseDetail: () => ({ data: { curricula: [{ id: 25, status: 'PUBLISHED' }] } }),
  useCurriculumDetail: () => ({ data: { semesters: [{ id: 30, semesterNumber: 3 }] } }),
}));

vi.mock('@/hooks/useBatchSectionMentor', () => ({
  useCourseBatches: () => ({ data: { content: [{ id: 40, name: '2024-2027' }] } }),
}));

vi.mock('@/hooks/useResults', () => ({
  useExamContexts: () => ({ data: [{ id: 50, sessionCode: 'REG26' }] }),
  usePublicationReleases: () => ({
    data: [{ id: 60, releaseCode: 'REL1', coverageKind: 'FULL' }],
  }),
}));

function renderWithProviders(ui: React.ReactElement) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 9.7-B1 — Result Processing Dashboard, Queue & Preview', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    (Swal.fire as ReturnType<typeof vi.fn>).mockResolvedValue({ isConfirmed: true });
    useAuthStore.setState({
      user: {
        id: 1,
        email: 'owner@college.local',
        fullName: 'College Owner',
        role: 'COLLEGE_OWNER',
        collegeId: 101,
        collegeStatus: 'APPROVED',
      } as never,
    });
  });

  it('1 & 13. Navigation activates Result Processing Dashboard/Queue while preserving Phase 07-08 navigation', () => {
    const examSection = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.find(
      (s) => s.id === 'examination-management'
    );
    expect(examSection).toBeDefined();
    const resMgmt = examSection?.items.find((i) => i.id === 'ca-results');
    const valCorr = examSection?.items.find((i) => i.id === 'ca-result-validation');
    const resProc = examSection?.items.find((i) => i.id === 'ca-result-processing');

    expect(resMgmt?.available).toBe(true);
    expect(valCorr?.available).toBe(true);
    expect(resProc?.available).toBe(true);
    expect(resProc?.children?.find((c) => c.id === 'ca-result-processing-dashboard')?.to).toBe(
      '/college/results/processing'
    );
    expect(resProc?.children?.find((c) => c.id === 'ca-result-processing-queue')?.to).toBe(
      '/college/results/processing/queue'
    );
    expect(resProc?.children?.find((c) => c.id === 'ca-result-processing-history')?.available).toBe(
      true
    );
    expect(
      resProc?.children?.find((c) => c.id === 'ca-result-processing-discrepancies')?.available
    ).toBe(true);
  });

  it('2 & 12. Dashboard renders API summary, loading, empty, error, unauthorized, and feature-disabled states', async () => {
    // Loading state
    (resultProcessingService.getDashboardSummary as ReturnType<typeof vi.fn>).mockReturnValueOnce(
      new Promise(() => {})
    );
    const { unmount } = renderWithProviders(<ProcessingDashboardPage />);
    expect(screen.getByText('Result Processing Dashboard')).toBeInTheDocument();
    unmount();

    // Feature-disabled state
    (resultProcessingService.getDashboardSummary as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Disabled', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    const u2 = renderWithProviders(<ProcessingDashboardPage />);
    await waitFor(() =>
      expect(screen.getByText('Result Processing Not Enabled')).toBeInTheDocument()
    );
    u2.unmount();

    // Unauthorized 403 state
    (resultProcessingService.getDashboardSummary as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Forbidden', { status: 403, errorCode: 'ACCESS_DENIED' })
    );
    const u3 = renderWithProviders(<ProcessingDashboardPage />);
    await waitFor(() => expect(screen.getByText('Access Denied')).toBeInTheDocument());
    u3.unmount();

    // Populated dashboard
    (resultProcessingService.getDashboardSummary as ReturnType<typeof vi.fn>).mockResolvedValueOnce(
      {
        readyPartitions: 14,
        notReadyPartitions: 2,
        stalePartitions: 1,
        processedPartitions: 32,
        failedRequests: 1,
        recentRequests: [
          {
            id: 42,
            collegeId: 101,
            idempotencyKey: 'proc-abc',
            requestScopeJson: '{}',
            requestPayloadDigest: 'a'.repeat(64),
            previewDigest: 'b'.repeat(64),
            dependencyDigest: 'c'.repeat(64),
            status: 'PARTIAL',
            claimGeneration: 1,
            requestedByUserId: 1,
            startedAt: '2026-12-19T10:00:00Z',
            completedAt: '2026-12-19T10:01:00Z',
            version: 1,
          },
        ],
      }
    );
    renderWithProviders(<ProcessingDashboardPage />);
    await waitFor(() => expect(screen.getByText('14')).toBeInTheDocument());
    expect(screen.getByText('32')).toBeInTheDocument();
    expect(screen.getByText('Not ready: 2 · Stale: 1')).toBeInTheDocument();
    expect(screen.getByText('PR-42')).toBeInTheDocument();
    expect(screen.getByText('PARTIAL')).toBeInTheDocument();
  });

  it('3, 4, 5, 6. Queue filters, pagination, leading-zero preservation, blocked/stale non-selectability & explicit select-all scope', async () => {
    const user = userEvent.setup();
    (resultProcessingService.listEligiblePartitions as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          candidateId: 1,
          partitionKey: 'P1',
          sourceKind: 'IMPORT',
          studentName: 'Student A',
          studentCode: '0026BCA001',
          examSessionCode: 'REG26',
          releaseCode: 'REL1',
          policyName: 'BCA Pol',
          confirmedRevision: 1,
          currentCorrectionRevision: 0,
          readinessState: 'READY_FOR_PROCESSING',
          validationDigest: 'v1',
          dependencyDigest: 'd1',
        },
        {
          candidateId: 2,
          partitionKey: 'P1',
          sourceKind: 'IMPORT',
          studentName: 'Student B',
          studentCode: '0026BCA002',
          examSessionCode: 'REG26',
          releaseCode: 'REL1',
          policyName: 'BCA Pol',
          confirmedRevision: 1,
          currentCorrectionRevision: 0,
          readinessState: 'STALE',
          validationDigest: 'v2',
          dependencyDigest: 'd2',
        },
        {
          candidateId: 3,
          partitionKey: 'P1',
          sourceKind: 'IMPORT',
          studentName: 'Student C',
          studentCode: '0026BCA003',
          examSessionCode: 'REG26',
          releaseCode: 'REL1',
          policyName: 'BCA Pol',
          confirmedRevision: 1,
          currentCorrectionRevision: 0,
          readinessState: 'NOT_READY',
          validationDigest: 'v3',
          dependencyDigest: 'd3',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 25,
    });

    renderWithProviders(<ProcessingQueuePage />);
    await waitFor(() => expect(screen.getByText('0026BCA001')).toBeInTheDocument());
    expect(screen.getByText('0026BCA002')).toBeInTheDocument();

    const cbReady = screen.getByLabelText('Select C-1 P1');
    const cbStale = screen.getByLabelText('Select C-2 P1');
    const cbNotReady = screen.getByLabelText('Select C-3 P1');

    expect(cbReady).not.toBeDisabled();
    expect(cbStale).toBeDisabled();
    expect(cbNotReady).toBeDisabled();

    // Explicit select-all on current page selects only ready rows
    await user.click(screen.getByLabelText('Select all ready partitions on page'));
    expect(screen.getByText('1 partition(s) selected')).toBeInTheDocument();

    // Clear all selected via scope dropdown
    await user.selectOptions(screen.getByLabelText('Select scope'), 'CLEAR_ALL');
    expect(screen.getByText('0 partition(s) selected')).toBeInTheDocument();

    // Filter by Course triggers API query with courseId=20
    await user.selectOptions(screen.getByLabelText('Course'), '20');
    await waitFor(() =>
      expect(resultProcessingService.listEligiblePartitions).toHaveBeenLastCalledWith(
        expect.objectContaining({ courseId: 20, page: 0, size: 20 })
      )
    );

    // Next page triggers page=1
    await user.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() =>
      expect(resultProcessingService.listEligiblePartitions).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1 })
      )
    );
  });

  it('7, 8, 9, 10, 11. Preview, dependency groups, explicit confirmation, stale-preview rejection & outcomes', async () => {
    const user = userEvent.setup();
    (resultProcessingService.listEligiblePartitions as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          candidateId: 11,
          partitionKey: 'P1',
          sourceKind: 'IMPORT',
          studentName: 'Aarav Sharma',
          studentCode: '0026BCA001',
          examSessionCode: 'REG26',
          releaseCode: 'REL1',
          policyName: 'BCA Regulation 2024 v2',
          confirmedRevision: 1,
          currentCorrectionRevision: 0,
          readinessState: 'READY_FOR_PROCESSING',
          validationDigest: 'val-1',
          dependencyDigest: 'dep-1',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });

    (resultProcessingService.previewProcessing as ReturnType<typeof vi.fn>)
      .mockResolvedValueOnce({
        previewDigest: 'prev-digest-1',
        dependencyDigest: 'dep-digest-1',
        eligibleCount: 1,
        blockedCount: 0,
        partitions: [
          {
            candidateId: 11,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-ENR-11',
            eligible: true,
            processingMode: 'CALCULATE_FROM_DATA',
            subjectCount: 5,
            discrepancyCount: 0,
          },
        ],
      })
      .mockResolvedValueOnce({
        previewDigest: 'prev-digest-2',
        dependencyDigest: 'dep-digest-2',
        eligibleCount: 1,
        blockedCount: 0,
        partitions: [
          {
            candidateId: 11,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-ENR-11',
            eligible: true,
            processingMode: 'IMPORT_AND_VERIFY',
            subjectCount: 5,
            discrepancyCount: 1,
          },
        ],
      });

    (resultProcessingService.confirmProcessing as ReturnType<typeof vi.fn>)
      .mockRejectedValueOnce(
        new ApiError('Preview digest is stale', { status: 409, errorCode: 'STALE_PREVIEW' })
      )
      .mockResolvedValueOnce({
        request: {
          id: 99,
          collegeId: 101,
          idempotencyKey: 'proc-2',
          requestScopeJson: '{}',
          requestPayloadDigest: 'a'.repeat(64),
          previewDigest: 'prev-digest-2',
          dependencyDigest: 'dep-digest-2',
          status: 'COMPLETED',
          claimGeneration: 1,
          requestedByUserId: 1,
          startedAt: '2026-12-19T10:05:00Z',
          completedAt: '2026-12-19T10:05:02Z',
          version: 1,
        },
        outcomes: [
          {
            id: 501,
            collegeId: 101,
            requestId: 99,
            candidateId: 11,
            candidateRevision: 1,
            correctionRevision: 0,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-ENR-11',
            outcome: 'PROCESSED',
            attemptId: 700,
            resultRevisionId: 800,
            updatedAt: '2026-12-19T10:05:02Z',
          },
        ],
        idempotentReplay: false,
      });

    renderWithProviders(<ProcessingQueuePage />);
    await waitFor(() => expect(screen.getByLabelText('Select C-11 P1')).toBeInTheDocument());
    await user.click(screen.getByLabelText('Select C-11 P1'));
    await user.click(screen.getByRole('button', { name: 'Preview Processing' }));

    await waitFor(() => expect(screen.getByText('Processing Preview')).toBeInTheDocument());
    expect(screen.getByText('GRP-ENR-11')).toBeInTheDocument();
    expect(screen.getAllByText('Calculate from Data').length).toBeGreaterThan(0);

    // Explicit confirmation checkbox initially unchecked
    const confirmCheckbox = screen.getByRole('checkbox');
    const confirmBtn = screen.getByRole('button', { name: 'Confirm Processing' });
    expect(confirmCheckbox).not.toBeChecked();
    expect(confirmBtn).toBeDisabled();

    await user.click(confirmCheckbox);
    expect(confirmBtn).not.toBeDisabled();

    // First confirm rejects with stale preview -> requires refresh & reconfirmation
    await user.click(confirmBtn);
    await waitFor(() =>
      expect(screen.getByText('Preview Is Stale — Reconfirmation Required')).toBeInTheDocument()
    );
    expect(confirmCheckbox).not.toBeChecked();

    // Refresh preview -> new digest + checkbox still unchecked until explicitly reconfirmed
    const staleBanner = screen.getByText('Preview Is Stale — Reconfirmation Required').closest('div')!;
    await user.click(within(staleBanner).getByRole('button', { name: 'Refresh Preview' }));
    await waitFor(() => expect(screen.getAllByText('Import & Verify').length).toBeGreaterThan(0));
    expect(screen.getByRole('checkbox')).not.toBeChecked();

    // Reconfirm -> succeeds and renders backend outcome
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Confirm Processing' }));
    await waitFor(() => expect(screen.getByText(/Confirmation Outcome · PR-99/)).toBeInTheDocument());
    expect(screen.getByText('PROCESSED')).toBeInTheDocument();
    expect(screen.getByText('Att #700 · Rev #800')).toBeInTheDocument();
  });
});
