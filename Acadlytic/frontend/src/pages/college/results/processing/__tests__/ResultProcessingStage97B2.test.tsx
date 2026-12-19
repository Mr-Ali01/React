import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { ProcessingHistoryPage } from '../ProcessingHistoryPage';
import { ProcessingReceiptDetailPage } from '../ProcessingReceiptDetailPage';
import { DiscrepancyManagementPage } from '../DiscrepancyManagementPage';
import { DiscrepancyDetailPage } from '../DiscrepancyDetailPage';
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
    listRequests: vi.fn(),
    getRequestDetail: vi.fn(),
    retryFailedRequest: vi.fn(),
    listDiscrepancyQueue: vi.fn(),
    getDiscrepancyDetail: vi.fn(),
    listDiscrepancyReviews: vi.fn(),
    reviewDiscrepancy: vi.fn(),
  },
}));

vi.mock('@/hooks/useAcademic', () => ({
  useCourses: () => ({ data: { content: [{ id: 20, code: 'BCA', name: 'BCA' }] } }),
  useCourseDetail: () => ({ data: { curricula: [{ id: 25, status: 'PUBLISHED' }] } }),
  useCurriculumDetail: () => ({ data: { semesters: [{ id: 30, semesterNumber: 3 }] } }),
}));

function renderWithRoute(initialEntry: string, element: React.ReactElement, path: string) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path={path} element={element} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 9.7-B2 — Processing History, Receipts & Discrepancy Management', () => {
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

  it('1 & 12. Navigation activates History & Discrepancy Management; Processing History renders & paginates', async () => {
    const user = userEvent.setup();
    const examSection = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.find(
      (s) => s.id === 'examination-management'
    );
    const resProc = examSection?.items.find((i) => i.id === 'ca-result-processing');
    expect(resProc?.children?.find((c) => c.id === 'ca-result-processing-history')?.available).toBe(
      true
    );
    expect(
      resProc?.children?.find((c) => c.id === 'ca-result-processing-discrepancies')?.available
    ).toBe(true);

    (resultProcessingService.listRequests as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          id: 41,
          collegeId: 101,
          idempotencyKey: 'proc-41',
          requestScopeJson: '{}',
          requestPayloadDigest: 'a'.repeat(64),
          previewDigest: 'b'.repeat(64),
          dependencyDigest: 'c'.repeat(64),
          status: 'PARTIAL',
          claimGeneration: 1,
          requestedByUserId: 1,
          startedAt: '2026-12-19T09:17:00Z',
          completedAt: '2026-12-19T09:18:00Z',
          version: 1,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 25,
    });

    renderWithRoute(
      '/college/results/processing/history',
      <ProcessingHistoryPage />,
      '/college/results/processing/history'
    );
    await waitFor(() => expect(screen.getByText('PR-41')).toBeInTheDocument());
    expect(screen.getByText('PARTIAL')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'View Receipt' })).toHaveAttribute(
      'href',
      '/college/results/processing/history/41'
    );

    await user.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() =>
      expect(resultProcessingService.listRequests).toHaveBeenLastCalledWith(1, 20)
    );
  });

  it('2, 3, 4. Receipt Detail renders dependency groups, retries failed scope without checkboxes & never retries COMPLETED', async () => {
    const user = userEvent.setup();
    (resultProcessingService.getRequestDetail as ReturnType<typeof vi.fn>)
      .mockResolvedValueOnce({
        request: {
          id: 41,
          collegeId: 101,
          idempotencyKey: 'proc-41',
          requestScopeJson: '{}',
          requestPayloadDigest: 'a'.repeat(64),
          previewDigest: 'b'.repeat(64),
          dependencyDigest: 'c'.repeat(64),
          status: 'PARTIAL',
          claimGeneration: 1,
          requestedByUserId: 1,
          startedAt: '2026-12-19T09:17:00Z',
          completedAt: '2026-12-19T09:18:00Z',
          version: 1,
        },
        outcomes: [
          {
            id: 1,
            collegeId: 101,
            requestId: 41,
            candidateId: 10,
            candidateRevision: 1,
            correctionRevision: 0,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-10',
            outcome: 'PROCESSED',
            attemptId: 200,
            resultRevisionId: 300,
            updatedAt: '2026-12-19T09:18:00Z',
          },
          {
            id: 2,
            collegeId: 101,
            requestId: 41,
            candidateId: 11,
            candidateRevision: 1,
            correctionRevision: 0,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-11',
            outcome: 'FAILED',
            errorCode: 'DEPENDENCY_CHANGED',
            message: 'Dependency changed',
            updatedAt: '2026-12-19T09:18:00Z',
          },
        ],
        idempotentReplay: false,
      })
      .mockResolvedValue({
        request: {
          id: 41,
          collegeId: 101,
          idempotencyKey: 'proc-41',
          requestScopeJson: '{}',
          requestPayloadDigest: 'a'.repeat(64),
          previewDigest: 'b'.repeat(64),
          dependencyDigest: 'c'.repeat(64),
          status: 'COMPLETED',
          claimGeneration: 2,
          requestedByUserId: 1,
          startedAt: '2026-12-19T09:17:00Z',
          completedAt: '2026-12-19T09:20:00Z',
          version: 2,
        },
        outcomes: [
          {
            id: 1,
            collegeId: 101,
            requestId: 41,
            candidateId: 10,
            candidateRevision: 1,
            correctionRevision: 0,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-10',
            outcome: 'PROCESSED',
            attemptId: 200,
            resultRevisionId: 300,
            updatedAt: '2026-12-19T09:18:00Z',
          },
          {
            id: 2,
            collegeId: 101,
            requestId: 41,
            candidateId: 11,
            candidateRevision: 1,
            correctionRevision: 0,
            partitionKey: 'P1',
            dependencyGroupKey: 'GRP-11',
            outcome: 'PROCESSED',
            attemptId: 201,
            resultRevisionId: 301,
            updatedAt: '2026-12-19T09:20:00Z',
          },
        ],
        idempotentReplay: false,
      });

    (resultProcessingService.retryFailedRequest as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      request: { id: 41, status: 'COMPLETED' },
      outcomes: [],
      idempotentReplay: false,
    });

    renderWithRoute(
      '/college/results/processing/history/41',
      <ProcessingReceiptDetailPage />,
      '/college/results/processing/history/:requestId'
    );

    await waitFor(() => expect(screen.getByText('GRP-10')).toBeInTheDocument());
    expect(screen.getByText('GRP-11')).toBeInTheDocument();
    // No partition-selection checkboxes for retry
    expect(screen.queryByRole('checkbox')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Retry Failed Partitions' }));
    await waitFor(() =>
      expect(resultProcessingService.retryFailedRequest).toHaveBeenCalledWith(41)
    );
    await waitFor(() =>
      expect(
        screen.queryByRole('button', { name: 'Retry Failed Partitions' })
      ).not.toBeInTheDocument()
    );
  });

  it('5 & 10. Discrepancy Queue filters, leading-zero Hall Ticket & reviewability indicators', async () => {
    const user = userEvent.setup();
    (resultProcessingService.listDiscrepancyQueue as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          revisionId: 88,
          attemptId: 10,
          enrollmentId: 5,
          studentId: 1,
          hallTicketNumber: '0026BCA001',
          studentCode: '0026ST1',
          fullName: 'Student A',
          courseCode: 'BCA',
          semesterNumber: 3,
          examSessionCode: 'REG26',
          policyVersionId: 2,
          policyName: 'BCA Pol',
          discrepancyState: 'REVIEW_REQUIRED',
          discrepancyDispositionRule: 'REVIEW_REQUIRED',
          finalityState: 'PROVISIONAL',
          effectiveRevision: true,
          reviewable: true,
          subjectCount: 1,
          reviewCount: 0,
          createdAt: '2026-12-19T10:00:00Z',
        },
        {
          revisionId: 89,
          attemptId: 11,
          enrollmentId: 6,
          studentId: 2,
          hallTicketNumber: '0026BCA002',
          studentCode: '0026ST2',
          fullName: 'Student B',
          courseCode: 'BCA',
          semesterNumber: 3,
          examSessionCode: 'REG26',
          policyVersionId: 2,
          policyName: 'BCA Pol',
          discrepancyState: 'BLOCKED',
          discrepancyDispositionRule: 'BLOCKING',
          finalityState: 'PROVISIONAL',
          effectiveRevision: true,
          reviewable: false,
          nonReviewableReason: 'Discrepancy state BLOCKED is not policy-reviewable.',
          subjectCount: 1,
          reviewCount: 0,
          createdAt: '2026-12-19T10:00:00Z',
        },
      ],
      page: 0,
      size: 20,
      totalElements: 2,
    });

    renderWithRoute(
      '/college/results/processing/discrepancies',
      <DiscrepancyManagementPage />,
      '/college/results/processing/discrepancies'
    );

    await waitFor(() => expect(screen.getByText('0026BCA001')).toBeInTheDocument());
    expect(screen.getByText('0026BCA002')).toBeInTheDocument();
    expect(screen.getByText('Reviewable')).toBeInTheDocument();
    expect(screen.getByText('Non-reviewable')).toBeInTheDocument();
    expect(
      screen.getByText('Discrepancy state BLOCKED is not policy-reviewable.')
    ).toBeInTheDocument();

    await user.click(screen.getByRole('checkbox'));
    await waitFor(() =>
      expect(resultProcessingService.listDiscrepancyQueue).toHaveBeenLastCalledWith(
        expect.objectContaining({ reviewableOnly: true })
      )
    );
  });

  it('6, 7, 8, 9, 10. Discrepancy Detail separates Official/Calculated/Effective, enforces reason & concurrency, and blocks non-reviewable revisions', async () => {
    const user = userEvent.setup();

    // Non-reviewable BLOCKED / SUPERSEDED revision exposes zero resolution controls
    (resultProcessingService.getDiscrepancyDetail as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      revisionId: 89,
      revisionNumber: 1,
      attemptId: 11,
      attemptVersion: 3,
      enrollmentId: 6,
      studentId: 2,
      hallTicketNumber: '0026BCA002',
      studentCode: '0026ST2',
      fullName: 'Student B',
      courseCode: 'BCA',
      semesterNumber: 3,
      examSessionCode: 'REG26',
      policyVersionId: 2,
      policyName: 'BCA Pol',
      processingMode: 'IMPORT_AND_VERIFY',
      discrepancyDispositionRule: 'BLOCKING',
      coverageKind: 'FULL',
      finalityState: 'SUPERSEDED',
      discrepancyState: 'BLOCKED',
      effectiveRevision: false,
      reviewable: false,
      nonReviewableReason: 'Revision finality SUPERSEDED cannot be reviewed.',
      subjects: [],
      reviews: [],
    });

    const uBlocked = renderWithRoute(
      '/college/results/processing/discrepancies/89',
      <DiscrepancyDetailPage />,
      '/college/results/processing/discrepancies/:revisionId'
    );
    await waitFor(() =>
      expect(screen.getByText('Revision finality SUPERSEDED cannot be reviewed.')).toBeInTheDocument()
    );
    expect(screen.queryByRole('button', { name: 'Review & Confirm' })).not.toBeInTheDocument();
    uBlocked.unmount();

    // Reviewable revision: official/calculated/effective separation + mandatory reason + 409 conflict preserves reason
    (resultProcessingService.getDiscrepancyDetail as ReturnType<typeof vi.fn>).mockResolvedValue({
      revisionId: 88,
      revisionNumber: 1,
      attemptId: 10,
      attemptVersion: 4,
      enrollmentId: 5,
      studentId: 1,
      hallTicketNumber: '0026BCA001',
      studentCode: '0026ST1',
      fullName: 'Student A',
      courseCode: 'BCA',
      semesterNumber: 3,
      examSessionCode: 'REG26',
      policyVersionId: 2,
      policyName: 'BCA Pol',
      processingMode: 'IMPORT_AND_VERIFY',
      discrepancyDispositionRule: 'REVIEW_REQUIRED',
      toleranceDecimal: { text: '1.00' },
      preferredSource: 'CALCULATED',
      coverageKind: 'FULL',
      finalityState: 'PROVISIONAL',
      discrepancyState: 'REVIEW_REQUIRED',
      effectiveRevision: true,
      reviewable: true,
      subjects: [
        {
          subjectOutcomeId: 501,
          canonicalCurriculumSubjectId: 12,
          subjectCode: 'CS301',
          unitType: 'THEORY',
          requirementType: 'CORE',
          officialMarks: { text: '78.00' },
          calculatedMarks: { text: '81.00' },
          effectiveMarks: null,
          maxMarks: { text: '100.00' },
          officialGrade: 'A',
          calculatedGrade: 'O',
          effectiveGrade: null,
          officialGradePoints: { text: '9.00' },
          calculatedGradePoints: { text: '10.00' },
          effectiveGradePoints: null,
          officialEarnedCredits: { text: '4.00' },
          calculatedEarnedCredits: { text: '4.00' },
          effectiveEarnedCredits: null,
          officialOutcome: 'PASS',
          calculatedOutcome: 'PASS',
          effectiveOutcome: null,
          discrepancyDisposition: 'REVIEW_REQUIRED',
          components: [],
        },
      ],
      reviews: [],
    });

    (resultProcessingService.reviewDiscrepancy as ReturnType<typeof vi.fn>)
      .mockRejectedValueOnce(new ApiError('Attempt version conflict', { status: 409, errorCode: 'CONFLICT' }))
      .mockResolvedValueOnce({
        review: { id: 1 },
        revisionDiscrepancyState: 'RESOLVED',
        updatedContributionCount: 1,
      });

    renderWithRoute(
      '/college/results/processing/discrepancies/88',
      <DiscrepancyDetailPage />,
      '/college/results/processing/discrepancies/:revisionId'
    );

    await waitFor(() => expect(screen.getByText('78.00')).toBeInTheDocument());
    expect(screen.getByText('81.00')).toBeInTheDocument();
    expect(screen.getByText('0026BCA001')).toBeInTheDocument();

    const submitBtn = screen.getByRole('button', { name: 'Review & Confirm' });
    expect(submitBtn).toBeDisabled();

    await user.click(screen.getByLabelText('Approve Calculated Result'));
    expect(submitBtn).toBeDisabled(); // reason still blank

    const reasonInput = screen.getByLabelText(/Reason/);
    await user.type(reasonInput, 'Verified internal calculation sheet');
    expect(submitBtn).not.toBeDisabled();

    // 409 conflict preserves entered reason
    await user.click(submitBtn);
    await waitFor(() =>
      expect(screen.getByText('Discrepancy Review Conflict / Error')).toBeInTheDocument()
    );
    expect(reasonInput).toHaveValue('Verified internal calculation sheet');

    // Second submit succeeds
    await user.click(submitBtn);
    await waitFor(() =>
      expect(resultProcessingService.reviewDiscrepancy).toHaveBeenLastCalledWith({
        revisionId: 88,
        scopeKind: 'SUBJECT',
        subjectOutcomeId: 501,
        decision: 'APPROVED_CALCULATED',
        reason: 'Verified internal calculation sheet',
        expectedAttemptVersion: 4,
      })
    );
  });

  it('11. Feature-disabled and 403 unauthorized states render cleanly on Stage 9.7-B2 pages', async () => {
    (resultProcessingService.listRequests as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Disabled', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    const u1 = renderWithRoute(
      '/college/results/processing/history',
      <ProcessingHistoryPage />,
      '/college/results/processing/history'
    );
    await waitFor(() =>
      expect(screen.getByText('Result Processing Not Enabled')).toBeInTheDocument()
    );
    u1.unmount();

    (resultProcessingService.listDiscrepancyQueue as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Forbidden', { status: 403, errorCode: 'ACCESS_DENIED' })
    );
    renderWithRoute(
      '/college/results/processing/discrepancies',
      <DiscrepancyManagementPage />,
      '/college/results/processing/discrepancies'
    );
    await waitFor(() => expect(screen.getByText('Access Denied')).toBeInTheDocument());
  });

  it('OBS-97B2-01 & OBS-97B2-02: Active IN_PROGRESS lease disables retry; multi-subject revision restricts review to REVIEW_REQUIRED subject only', async () => {
    (resultProcessingService.getRequestDetail as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      request: {
        id: 55,
        collegeId: 101,
        idempotencyKey: 'proc-55',
        requestScopeJson: '{}',
        requestPayloadDigest: 'a'.repeat(64),
        previewDigest: 'b'.repeat(64),
        dependencyDigest: 'c'.repeat(64),
        status: 'IN_PROGRESS',
        claimGeneration: 1,
        leaseExpiresAt: new Date(Date.now() + 600_000).toISOString(),
        requestedByUserId: 1,
        startedAt: '2026-12-19T10:00:00Z',
        version: 1,
      },
      outcomes: [
        {
          id: 1,
          collegeId: 101,
          requestId: 55,
          candidateId: 10,
          candidateRevision: 1,
          correctionRevision: 0,
          partitionKey: 'P1',
          dependencyGroupKey: 'GRP-10',
          outcome: 'PENDING',
          updatedAt: '2026-12-19T10:00:00Z',
        },
      ],
      idempotentReplay: false,
    });

    const uInProg = renderWithRoute(
      '/college/results/processing/history/55',
      <ProcessingReceiptDetailPage />,
      '/college/results/processing/history/:requestId'
    );
    await waitFor(() => expect(screen.getByText('GRP-10')).toBeInTheDocument());
    expect(
      screen.queryByRole('button', { name: 'Retry Failed Partitions' })
    ).not.toBeInTheDocument();
    uInProg.unmount();

    // REV-97C-01: Mixed REVIEW_REQUIRED + BLOCKING subjects in one revision -> backend returns reviewable=false (cannot override)
    (resultProcessingService.getDiscrepancyDetail as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      revisionId: 95,
      revisionNumber: 1,
      attemptId: 12,
      attemptVersion: 1,
      enrollmentId: 7,
      studentId: 3,
      hallTicketNumber: '0026BCA009',
      studentCode: '0026ST9',
      fullName: 'Student Nine',
      courseCode: 'BCA',
      semesterNumber: 3,
      examSessionCode: 'REG26',
      policyVersionId: 2,
      policyName: 'BCA Pol',
      processingMode: 'IMPORT_AND_VERIFY',
      discrepancyDispositionRule: 'REVIEW_REQUIRED',
      coverageKind: 'FULL',
      finalityState: 'PROVISIONAL',
      discrepancyState: 'REVIEW_REQUIRED',
      effectiveRevision: true,
      reviewable: false,
      nonReviewableReason: 'Revision contains subject outcomes with BLOCKING discrepancy disposition.',
      subjects: [
        {
          subjectOutcomeId: 701,
          canonicalCurriculumSubjectId: 12,
          subjectCode: 'CS301',
          unitType: 'THEORY',
          requirementType: 'CORE',
          officialMarks: { text: '78.00' },
          calculatedMarks: { text: '81.00' },
          officialOutcome: 'PASS',
          calculatedOutcome: 'PASS',
          discrepancyDisposition: 'REVIEW_REQUIRED',
          components: [],
        },
        {
          subjectOutcomeId: 702,
          canonicalCurriculumSubjectId: 13,
          subjectCode: 'CS302',
          unitType: 'THEORY',
          requirementType: 'CORE',
          officialMarks: { text: '40.00' },
          calculatedMarks: { text: '90.00' },
          officialOutcome: 'FAIL',
          calculatedOutcome: 'PASS',
          discrepancyDisposition: 'BLOCKING',
          components: [],
        },
      ],
      reviews: [],
    });

    renderWithRoute(
      '/college/results/processing/discrepancies/95',
      <DiscrepancyDetailPage />,
      '/college/results/processing/discrepancies/:revisionId'
    );
    await waitFor(() => expect(screen.getByText('CS301 · THEORY (CORE)')).toBeInTheDocument());
    expect(screen.getByText('CS302 · THEORY (CORE)')).toBeInTheDocument();
    expect(
      screen.getByText('Revision contains subject outcomes with BLOCKING discrepancy disposition.')
    ).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Review & Confirm' })).not.toBeInTheDocument();
  });
});
