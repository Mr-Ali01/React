import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { RecalculationIntentsPage } from '../RecalculationIntentsPage';
import { RecalculationImpactPreviewPage } from '../RecalculationImpactPreviewPage';
import { RecalculationHistoryPage } from '../RecalculationHistoryPage';
import { RecalculationDetailPage } from '../RecalculationDetailPage';
import { COLLEGE_ADMIN_APPROVED_NAV_GROUPS } from '@/config/navigation';
import { resultRecalculationService } from '@/services/resultRecalculationService';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import { queryKeys } from '@/services/queryKeys';
import { resultRecordsService } from '@/services/resultRecordsService';
import { StudentResultsDirectoryPage } from '@/pages/college/results/records/StudentResultsDirectoryPage';
import Swal from 'sweetalert2';

vi.mock('@/services/resultRecordsService', () => ({
  resultRecordsService: {
    listStudents: vi.fn(),
    getStudentDetail: vi.fn(),
    listSemesters: vi.fn(),
    getAttemptHistory: vi.fn(),
  },
}));

vi.mock('sweetalert2', () => ({
  default: {
    fire: vi.fn().mockResolvedValue({ isConfirmed: true }),
  },
}));

vi.mock('@/services/resultRecalculationService', () => ({
  resultRecalculationService: {
    listIntents: vi.fn(),
    listRuns: vi.fn(),
    getRunDetail: vi.fn(),
    previewRecalculation: vi.fn(),
    confirmRecalculation: vi.fn(),
  },
}));

vi.mock('@/hooks/useAcademic', () => ({
  useCourses: () => ({ data: { content: [{ id: 20, code: 'BCA', name: 'BCA' }] } }),
  useCourseDetail: () => ({ data: { curricula: [{ id: 25, status: 'PUBLISHED' }] } }),
  useCurriculumDetail: () => ({ data: { semesters: [{ id: 30, semesterNumber: 3 }] } }),
}));

vi.mock('@/hooks/useBatchSectionMentor', () => ({
  useCourseBatches: () => ({ data: { content: [{ id: 40, name: '2024-2027' }] } }),
}));

function renderWithRoute(
  initialEntry: string,
  element: React.ReactElement,
  path: string,
  qc?: QueryClient
) {
  const client =
    qc ??
    new QueryClient({
      defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
    });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path={path} element={element} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 9.7-B4 — Historical Recalculation Frontend', () => {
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

  it('1, 2, 3, 17. Navigation activates Historical Recalculation; Owner sees Preview Impact while College Admin gets read-only Intents', async () => {
    const examSection = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.find(
      (s) => s.id === 'examination-management'
    );
    const recalc = examSection?.items.find((i) => i.id === 'ca-historical-recalculation');
    expect(recalc?.available).toBe(true);
    expect(recalc?.children?.map((c) => c.to)).toEqual([
      '/college/results/recalculation/intents',
      '/college/results/recalculation/history',
    ]);

    (resultRecalculationService.listIntents as ReturnType<typeof vi.fn>).mockResolvedValue([
      {
        id: 1,
        collegeId: 101,
        activationId: 55,
        courseId: 20,
        authorityScopeId: 3,
        priorPolicyVersionId: 2,
        nextPolicyVersionId: 3,
        state: 'DEFERRED',
      },
    ]);

    // Owner sees Preview Impact
    const uOwner = renderWithRoute(
      '/college/results/recalculation/intents',
      <RecalculationIntentsPage />,
      '/college/results/recalculation/intents'
    );
    await waitFor(() => expect(screen.getByText('INT-1')).toBeInTheDocument());
    expect(screen.getByRole('button', { name: 'Preview Impact' })).toBeInTheDocument();
    uOwner.unmount();

    // College Admin gets read-only access without Preview Impact
    useAuthStore.setState({
      user: {
        id: 2,
        email: 'admin@college.local',
        fullName: 'College Admin',
        role: 'COLLEGE_ADMIN',
        collegeId: 101,
        collegeStatus: 'APPROVED',
      } as never,
    });
    renderWithRoute(
      '/college/results/recalculation/intents',
      <RecalculationIntentsPage />,
      '/college/results/recalculation/intents'
    );
    await waitFor(() => expect(screen.getByText('INT-1')).toBeInTheDocument());
    expect(screen.queryByRole('button', { name: 'Preview Impact' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Open Impact Preview' })).not.toBeInTheDocument();
  });

  it('4 & 5. Direct route access to Impact Preview is denied for COLLEGE_ADMIN and SUPER_ADMIN', () => {
    useAuthStore.setState({
      user: {
        id: 2,
        email: 'admin@college.local',
        role: 'COLLEGE_ADMIN',
        collegeId: 101,
      } as never,
    });
    const uAdmin = renderWithRoute(
      '/college/results/recalculation/preview',
      <RecalculationImpactPreviewPage />,
      '/college/results/recalculation/preview'
    );
    expect(screen.getByText('Owner Authorization Required')).toBeInTheDocument();
    uAdmin.unmount();

    useAuthStore.setState({
      user: {
        id: 99,
        email: 'super@acadlytic.local',
        role: 'SUPER_ADMIN',
        collegeId: null,
      } as never,
    });
    renderWithRoute(
      '/college/results/recalculation/preview',
      <RecalculationImpactPreviewPage />,
      '/college/results/recalculation/preview'
    );
    expect(screen.getByText('Owner Authorization Required')).toBeInTheDocument();
  });

  it('6, 7, 8, 9, 10, 11, 12, 15. Owner-only Impact Preview, digest binding, stale rejection, idempotency, atomicity & Result Records cache invalidation', async () => {
    const user = userEvent.setup();
    const qc = new QueryClient({
      defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
    });
    const invalidateSpy = vi.spyOn(qc, 'invalidateQueries');

    (resultRecalculationService.listIntents as ReturnType<typeof vi.fn>).mockResolvedValue([
      {
        id: 1,
        collegeId: 101,
        activationId: 55,
        courseId: 20,
        priorPolicyVersionId: 2,
        nextPolicyVersionId: 3,
        state: 'DEFERRED',
      },
    ]);

    (resultRecalculationService.previewRecalculation as ReturnType<typeof vi.fn>)
      .mockResolvedValueOnce({
        intentId: 1,
        mode: 'AUTHORIZED_POLICY_AMENDMENT',
        impactDigest: 'imp-digest-1',
        dependencyDigest: 'dep-digest-1',
        scopeDigest: 'scope-1',
        eligibleCount: 1,
        blockedCount: 0,
        changedCount: 1,
        unchangedCount: 0,
        attempts: [
          {
            attemptId: 101,
            attemptVersion: 1,
            enrollmentId: 10,
            curriculumId: 25,
            semesterId: 30,
            examContextId: 50,
            currentEffectiveRevisionId: 500,
            currentPolicyVersionId: 2,
            proposedPolicyVersionId: 3,
            eligible: true,
            hasMaterialChange: true,
            dependencyGroupKey: 'GRP-10',
            subjectDeltas: [
              {
                canonicalCurriculumSubjectId: 12,
                subjectCode: 'CS301',
                changed: true,
                blocked: false,
                beforeMarks: { text: '78.00' },
                afterMarks: { text: '78.00' },
                beforeGrade: 'A',
                afterGrade: 'O',
                beforeGradePoints: { text: '9.00' },
                afterGradePoints: { text: '10.00' },
              },
            ],
            semesterAggregateDeltas: [
              {
                metricCode: 'SGPA',
                changed: true,
                beforeValue: { text: '9.00' },
                afterValue: { text: '10.00' },
              },
            ],
            cumulativeImpactSemesterIds: [30],
          },
        ],
      })
      .mockResolvedValueOnce({
        intentId: 1,
        mode: 'AUTHORIZED_POLICY_AMENDMENT',
        impactDigest: 'imp-digest-2',
        dependencyDigest: 'dep-digest-2',
        scopeDigest: 'scope-2',
        eligibleCount: 1,
        blockedCount: 0,
        changedCount: 1,
        unchangedCount: 0,
        attempts: [
          {
            attemptId: 101,
            attemptVersion: 2,
            enrollmentId: 10,
            curriculumId: 25,
            semesterId: 30,
            examContextId: 50,
            currentEffectiveRevisionId: 500,
            currentPolicyVersionId: 2,
            proposedPolicyVersionId: 3,
            eligible: true,
            hasMaterialChange: true,
            dependencyGroupKey: 'GRP-10',
            subjectDeltas: [],
            semesterAggregateDeltas: [],
            cumulativeImpactSemesterIds: [30],
          },
        ],
      });

    (resultRecalculationService.confirmRecalculation as ReturnType<typeof vi.fn>)
      .mockRejectedValueOnce(new ApiError('Impact digest is stale', { status: 409, errorCode: 'STALE' }))
      .mockResolvedValueOnce({
        run: {
          id: 14,
          collegeId: 101,
          intentId: 1,
          actorUserId: 1,
          idempotencyKey: 'recalc-2',
          impactDigest: 'imp-digest-2',
          impactJson: '{}',
          status: 'CONFIRMED',
          reason: 'Apply Policy v3 amendment',
          createdAt: '2026-12-19T14:30:00Z',
          confirmedAt: '2026-12-19T14:32:08Z',
          version: 1,
        },
        idempotentReplay: false,
        outcomes: [
          {
            attemptId: 101,
            previousRevisionId: 500,
            newRevisionId: 501,
            outcome: 'CONFIRMED',
          },
        ],
      });

    renderWithRoute(
      '/college/results/recalculation/preview?intentId=1',
      <RecalculationImpactPreviewPage />,
      '/college/results/recalculation/preview',
      qc
    );

    await waitFor(() =>
      expect(screen.getByLabelText('Target Policy Version ID')).toHaveValue('3')
    );
    await user.type(screen.getByLabelText('Examination Attempt IDs'), '101');
    await user.type(screen.getByLabelText(/Reason/), 'Apply Policy v3 amendment');
    await user.click(screen.getByRole('button', { name: 'Generate Impact Preview' }));

    await waitFor(() => expect(screen.getByText('CS301')).toBeInTheDocument());
    expect(screen.getByText('78.00 → 78.00')).toBeInTheDocument();
    expect(screen.getByText('A → O')).toBeInTheDocument();
    expect(screen.getByText('9.00 → 10.00')).toBeInTheDocument();

    // Initially unselected confirmation checkbox
    const confirmCheckbox = screen.getByRole('checkbox');
    const confirmBtn = screen.getByRole('button', { name: 'Confirm Recalculation' });
    expect(confirmCheckbox).not.toBeChecked();
    expect(confirmBtn).toBeDisabled();

    await user.click(confirmCheckbox);
    expect(confirmBtn).not.toBeDisabled();

    // Stale preview rejection preserves reason and resets confirmation
    await user.click(confirmBtn);
    await waitFor(() =>
      expect(screen.getByText('Preview Is Stale — Reconfirmation Required')).toBeInTheDocument()
    );
    expect(screen.getByLabelText(/Reason/)).toHaveValue('Apply Policy v3 amendment');
    expect(screen.getByRole('checkbox')).not.toBeChecked();

    // Refresh preview and reconfirm
    await user.click(screen.getByRole('button', { name: 'Generate Impact Preview' }));
    await waitFor(() => expect(screen.getByText('imp-digest-2')).toBeInTheDocument());
    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Confirm Recalculation' }));

    await waitFor(() => expect(screen.getByText('Recalculation Outcome · RUN-14')).toBeInTheDocument());
    // OBS-97B3-04: tenant-scoped Result Records & Recalculation cache invalidated
    expect(invalidateSpy).toHaveBeenCalledWith({
      queryKey: queryKeys.results.tenant(101),
    });
  });

  it('13, 14, 16. Recalculation History & Detail render immutable lineage, exact decimals, leading-zero Hall Tickets, and FAILED runs cleanly', async () => {
    (resultRecalculationService.listRuns as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          id: 14,
          collegeId: 101,
          intentId: 1,
          actorUserId: 1,
          idempotencyKey: 'recalc-14',
          impactDigest: 'a'.repeat(64),
          impactJson: '{}',
          status: 'CONFIRMED',
          reason: 'Apply Policy v3',
          createdAt: '2026-12-19T14:32:08Z',
          confirmedAt: '2026-12-19T14:32:08Z',
          version: 1,
        },
        {
          id: 13,
          collegeId: 101,
          actorUserId: 1,
          idempotencyKey: 'recalc-13',
          impactDigest: 'b'.repeat(64),
          impactJson: '{}',
          status: 'FAILED',
          reason: 'Failed check',
          createdAt: '2026-12-19T12:00:00Z',
          version: 1,
        },
      ],
      page: 0,
      size: 20,
      totalElements: 2,
    });

    const uHist = renderWithRoute(
      '/college/results/recalculation/history',
      <RecalculationHistoryPage />,
      '/college/results/recalculation/history'
    );
    await waitFor(() => expect(screen.getByText('RUN-14')).toBeInTheDocument());
    expect(screen.getByText('RUN-13')).toBeInTheDocument();
    expect(screen.getByText('FAILED')).toBeInTheDocument();
    uHist.unmount();

    // Detail for CONFIRMED run
    (resultRecalculationService.getRunDetail as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      run: {
        id: 14,
        collegeId: 101,
        intentId: 1,
        actorUserId: 1,
        idempotencyKey: 'recalc-14',
        impactDigest: 'a'.repeat(64),
        impactJson: '{}',
        status: 'CONFIRMED',
        reason: 'Apply Policy v3',
        createdAt: '2026-12-19T14:32:08Z',
        confirmedAt: '2026-12-19T14:32:08Z',
        version: 1,
      },
      intent: {
        id: 1,
        collegeId: 101,
        activationId: 55,
        courseId: 20,
        priorPolicyVersionId: 2,
        nextPolicyVersionId: 3,
        state: 'EXECUTED',
      },
      revisions: [
        {
          attemptId: 101,
          enrollmentId: 10,
          hallTicketNumber: '0007',
          studentCode: 'STU-007',
          fullName: 'Student Seven',
          courseCode: 'BCA',
          semesterNumber: 3,
          predecessorRevisionId: 500,
          newRevisionId: 501,
          priorPolicyVersionId: 2,
          targetPolicyVersionId: 3,
          finalityState: 'FINAL',
          discrepancyState: 'NONE',
          subjectDeltas: [
            {
              canonicalCurriculumSubjectId: 12,
              subjectCode: 'CS301',
              changed: true,
              blocked: false,
              beforeMarks: { text: '78.00' },
              afterMarks: { text: '78.00' },
              beforeGrade: 'A',
              afterGrade: 'O',
              beforeGradePoints: { text: '9.00' },
              afterGradePoints: { text: '10.00' },
              beforeEarnedCredits: { text: '4.00' },
              afterEarnedCredits: { text: '4.00' },
            },
          ],
          semesterAggregateDeltas: [
            { metricCode: 'SGPA', changed: true, beforeValue: { text: '9.00' }, afterValue: { text: '10.00' } },
          ],
          cumulativeAggregateDeltas: [
            { metricCode: 'CGPA', changed: true, beforeValue: { text: '8.40' }, afterValue: { text: '8.80' } },
          ],
        },
      ],
    });

    const uDet = renderWithRoute(
      '/college/results/recalculation/history/14',
      <RecalculationDetailPage />,
      '/college/results/recalculation/history/:runId'
    );
    await waitFor(() => expect(screen.getByText(/0007/)).toBeInTheDocument());
    expect(screen.getByText('Rev #500')).toBeInTheDocument();
    expect(screen.getByText('Rev #501')).toBeInTheDocument();
    expect(screen.getByText('8.40')).toBeInTheDocument();
    expect(screen.getByText('8.80')).toBeInTheDocument();
    uDet.unmount();

    // Detail for FAILED run
    (resultRecalculationService.getRunDetail as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      run: {
        id: 13,
        collegeId: 101,
        actorUserId: 1,
        idempotencyKey: 'recalc-13',
        impactDigest: 'b'.repeat(64),
        impactJson: '{}',
        status: 'FAILED',
        reason: 'Failed check',
        createdAt: '2026-12-19T12:00:00Z',
        version: 1,
      },
      intent: null,
      revisions: [],
    });
    renderWithRoute(
      '/college/results/recalculation/history/13',
      <RecalculationDetailPage />,
      '/college/results/recalculation/history/:runId'
    );
    await waitFor(() => expect(screen.getByText('Recalculation Run Failed')).toBeInTheDocument());
  });

  it('17. Feature-disabled compatibility on Recalculation pages', async () => {
    (resultRecalculationService.listIntents as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Disabled', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    renderWithRoute(
      '/college/results/recalculation/intents',
      <RecalculationIntentsPage />,
      '/college/results/recalculation/intents'
    );
    await waitFor(() =>
      expect(screen.getByText('Historical Recalculation Not Enabled')).toBeInTheDocument()
    );
  });

  it('OBS-97B4-01, OBS-97B4-02 & OBS-97B3-04: HISTORICAL_POLICY preserves idempotencyKey on 500 retry and refreshes live Result Records DOM on confirm', async () => {
    const user = userEvent.setup();
    const qc = new QueryClient({
      defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
    });

    (resultRecalculationService.listIntents as ReturnType<typeof vi.fn>).mockResolvedValue([]);
    (resultRecordsService.listStudents as ReturnType<typeof vi.fn>)
      .mockResolvedValueOnce({
        items: [
          {
            enrollmentId: 10,
            studentId: 1,
            hallTicketNumber: '0007',
            studentCode: 'STU-007',
            fullName: 'Student Seven',
            courseId: 20,
            courseCode: 'BCA',
            courseName: 'BCA',
            batchId: 40,
            batchCode: '2024-2027',
            curriculumId: 25,
            processedSemesterCount: 1,
            latestSemesterNumber: 3,
            latestFinalityState: 'FINAL',
            hasPendingDiscrepancy: false,
            metrics: [{ metricCode: 'SGPA', value: { text: '9.00' } }],
          },
        ],
        page: 0,
        size: 20,
        totalElements: 1,
      })
      .mockResolvedValueOnce({
        items: [
          {
            enrollmentId: 10,
            studentId: 1,
            hallTicketNumber: '0007',
            studentCode: 'STU-007',
            fullName: 'Student Seven',
            courseId: 20,
            courseCode: 'BCA',
            courseName: 'BCA',
            batchId: 40,
            batchCode: '2024-2027',
            curriculumId: 25,
            processedSemesterCount: 1,
            latestSemesterNumber: 3,
            latestFinalityState: 'FINAL',
            hasPendingDiscrepancy: false,
            metrics: [{ metricCode: 'SGPA', value: { text: '10.00' } }],
          },
        ],
        page: 0,
        size: 20,
        totalElements: 1,
      });

    (resultRecalculationService.previewRecalculation as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      intentId: null,
      mode: 'HISTORICAL_POLICY',
      impactDigest: 'hist-imp-1',
      dependencyDigest: 'hist-dep-1',
      scopeDigest: 'hist-scope-1',
      eligibleCount: 1,
      blockedCount: 0,
      changedCount: 1,
      unchangedCount: 0,
      attempts: [
        {
          attemptId: 101,
          attemptVersion: 1,
          enrollmentId: 10,
          curriculumId: 25,
          semesterId: 30,
          examContextId: 50,
          currentEffectiveRevisionId: 500,
          currentPolicyVersionId: 2,
          proposedPolicyVersionId: 2,
          eligible: true,
          hasMaterialChange: true,
          dependencyGroupKey: 'GRP-10',
          subjectDeltas: [],
          semesterAggregateDeltas: [
            { metricCode: 'SGPA', changed: true, beforeValue: { text: '9.00' }, afterValue: { text: '10.00' } },
          ],
          cumulativeImpactSemesterIds: [],
        },
      ],
    });

    (resultRecalculationService.confirmRecalculation as ReturnType<typeof vi.fn>)
      .mockRejectedValueOnce(new ApiError('Gateway timeout', { status: 504, errorCode: 'TIMEOUT' }))
      .mockResolvedValueOnce({
        run: {
          id: 15,
          collegeId: 101,
          actorUserId: 1,
          idempotencyKey: 'same',
          impactDigest: 'hist-imp-1',
          impactJson: '{}',
          status: 'CONFIRMED',
          reason: 'Historical recheck',
          createdAt: '2026-12-19T11:00:00Z',
          confirmedAt: '2026-12-19T11:00:00Z',
          version: 1,
        },
        idempotentReplay: false,
        outcomes: [{ attemptId: 101, previousRevisionId: 500, newRevisionId: 501, outcome: 'CONFIRMED' }],
      });

    render(
      <QueryClientProvider client={qc}>
        <MemoryRouter initialEntries={['/college/results/recalculation/preview']}>
          <Routes>
            <Route
              path="/college/results/recalculation/preview"
              element={
                <>
                  <RecalculationImpactPreviewPage />
                  <StudentResultsDirectoryPage />
                </>
              }
            />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>
    );

    await waitFor(() => expect(screen.getByText('SGPA: 9.00')).toBeInTheDocument());
    await user.selectOptions(screen.getByLabelText('Recalculation Mode'), 'HISTORICAL_POLICY');
    await user.type(screen.getByLabelText('Target Policy Version ID'), '2');
    await user.type(screen.getByLabelText('Examination Attempt IDs'), '101');
    await user.type(screen.getByLabelText(/Reason/), 'Historical recheck');
    await user.click(screen.getByRole('button', { name: 'Generate Impact Preview' }));
    await waitFor(() => expect(screen.getByText('hist-imp-1')).toBeInTheDocument());

    await user.click(screen.getByRole('checkbox'));
    await user.click(screen.getByRole('button', { name: 'Confirm Recalculation' }));
    await waitFor(() => expect(screen.getByText('Gateway timeout')).toBeInTheDocument());

    // Identical retry preserves the exact same idempotencyKey
    await user.click(screen.getByRole('button', { name: 'Confirm Recalculation' }));
    await waitFor(() => expect(screen.getByText('Recalculation Outcome · RUN-15')).toBeInTheDocument());
    await waitFor(() => expect(screen.getByText('SGPA: 10.00')).toBeInTheDocument());
    const calls = (resultRecalculationService.confirmRecalculation as ReturnType<typeof vi.fn>).mock.calls;
    expect(calls[0][0].idempotencyKey).toBe(calls[1][0].idempotencyKey);
  });
});
