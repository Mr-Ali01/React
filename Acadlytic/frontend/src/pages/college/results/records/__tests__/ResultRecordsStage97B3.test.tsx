import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { StudentResultsDirectoryPage } from '../StudentResultsDirectoryPage';
import { StudentResultDetailPage } from '../StudentResultDetailPage';
import { SemesterResultsDirectoryPage } from '../SemesterResultsDirectoryPage';
import { AttemptHistoryPage } from '../AttemptHistoryPage';
import { COLLEGE_ADMIN_APPROVED_NAV_GROUPS } from '@/config/navigation';
import { resultRecordsService } from '@/services/resultRecordsService';
import { resultProcessingService } from '@/services/resultProcessingService';
import { useConfirmProcessing, useReviewDiscrepancy } from '@/hooks/useResultProcessing';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';

vi.mock('@/services/resultRecordsService', () => ({
  resultRecordsService: {
    listStudents: vi.fn(),
    getStudentDetail: vi.fn(),
    listSemesters: vi.fn(),
    getAttemptHistory: vi.fn(),
  },
}));

vi.mock('@/services/resultProcessingService', () => ({
  resultProcessingService: {
    confirmProcessing: vi.fn(),
    reviewDiscrepancy: vi.fn(),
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

describe('Module 9.7-B3 — Result Records & Examination Attempt History', () => {
  beforeEach(() => {
    vi.clearAllMocks();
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

  it('1, 2, 12, 14. Navigation activates Result Records while preserving B1/B2; Student directory preserves independent enrollments & read-only state', async () => {
    const user = userEvent.setup();
    const examSection = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.find(
      (s) => s.id === 'examination-management'
    );
    const resRec = examSection?.items.find((i) => i.id === 'ca-result-records');
    const resProc = examSection?.items.find((i) => i.id === 'ca-result-processing');
    expect(resProc?.available).toBe(true);
    expect(resRec?.available).toBe(true);
    expect(resRec?.children?.map((c) => c.to)).toEqual([
      '/college/results/records/students',
      '/college/results/records/semesters',
    ]);

    (resultRecordsService.listStudents as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          enrollmentId: 101,
          studentId: 1,
          hallTicketNumber: '0026BCA001',
          studentCode: 'STU-001',
          fullName: 'Student A',
          courseId: 20,
          courseCode: 'BCA',
          courseName: 'BCA',
          batchId: 40,
          batchCode: '2024-2027',
          curriculumId: 25,
          processedSemesterCount: 2,
          latestSemesterNumber: 3,
          latestFinalityState: 'FINAL',
          hasPendingDiscrepancy: false,
          metrics: [{ metricCode: 'SGPA', value: { text: '8.50' } }],
        },
        {
          enrollmentId: 102,
          studentId: 1,
          hallTicketNumber: '0026MCA001',
          studentCode: 'STU-001',
          fullName: 'Student A',
          courseId: 21,
          courseCode: 'MCA',
          courseName: 'MCA',
          batchId: 41,
          batchCode: '2026-2028',
          curriculumId: 26,
          processedSemesterCount: 1,
          latestSemesterNumber: 1,
          latestFinalityState: 'PROVISIONAL',
          hasPendingDiscrepancy: true,
          metrics: [],
        },
      ],
      page: 0,
      size: 20,
      totalElements: 25,
    });

    renderWithRoute(
      '/college/results/records/students',
      <StudentResultsDirectoryPage />,
      '/college/results/records/students'
    );

    await waitFor(() => expect(screen.getByText('0026BCA001')).toBeInTheDocument());
    expect(screen.getByText('0026MCA001')).toBeInTheDocument();
    expect(screen.getByText('SGPA: 8.50')).toBeInTheDocument();
    expect(screen.getByText('Pending Review')).toBeInTheDocument();
    // Read-only: zero edit or delete buttons
    expect(screen.queryByRole('button', { name: /Edit|Delete/i })).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() =>
      expect(resultRecordsService.listStudents).toHaveBeenLastCalledWith(
        expect.objectContaining({ page: 1, size: 20 })
      )
    );
  });

  it('3, 4, 5, 6, 7, 8, 12. Student Detail renders semester tabs, policy-configured metrics, official/calculated/effective separation & credits', async () => {
    const user = userEvent.setup();
    (resultRecordsService.getStudentDetail as ReturnType<typeof vi.fn>).mockResolvedValue({
      enrollmentId: 101,
      studentId: 1,
      hallTicketNumber: '0026BCA001',
      studentCode: 'STU-001',
      fullName: 'Student A',
      courseId: 20,
      courseCode: 'BCA',
      courseName: 'Bachelor of Computer Applications',
      batchId: 40,
      batchCode: '2024-2027',
      curriculumId: 25,
      curriculumVersionLabel: 'v2',
      semesters: [
        {
          semesterId: 30,
          semesterNumber: 3,
          semesterName: 'Semester 3',
          finalityState: 'FINAL',
          discrepancyState: 'NONE',
          coverageCompleteness: 'COMPLETE',
          policyVersionId: 2,
          policyName: 'BCA Regulation 2024 v2',
          processingMode: 'IMPORT_AND_VERIFY',
        },
        {
          semesterId: 31,
          semesterNumber: 4,
          semesterName: 'Semester 4',
          finalityState: 'PROVISIONAL',
          discrepancyState: 'REVIEW_REQUIRED',
          coverageCompleteness: 'PARTIAL',
          policyVersionId: 2,
          policyName: 'BCA Regulation 2024 v2',
          processingMode: 'IMPORT_AND_VERIFY',
        },
      ],
      selectedSemester: {
        semesterId: 30,
        semesterNumber: 3,
        semesterName: 'Semester 3',
        subjects: [
          {
            subjectOutcomeId: 501,
            canonicalCurriculumSubjectId: 12,
            subjectCode: 'CS301',
            unitType: 'THEORY',
            requirementType: 'CORE',
            officialMarks: { text: '78.00' },
            calculatedMarks: { text: '82.00' },
            effectiveMarks: { text: '82.00' },
            maxMarks: { text: '100.00' },
            officialGrade: 'A',
            calculatedGrade: 'O',
            effectiveGrade: 'O',
            officialGradePoints: { text: '9.00' },
            calculatedGradePoints: { text: '10.00' },
            effectiveGradePoints: { text: '10.00' },
            effectiveAssignedCredits: { text: '4.00' },
            effectiveEarnedCredits: { text: '4.00' },
            effectiveEligibleCredits: { text: '4.00' },
            officialOutcome: 'PASS',
            calculatedOutcome: 'PASS',
            effectiveOutcome: 'PASS',
            components: [],
          },
          {
            subjectOutcomeId: 502,
            canonicalCurriculumSubjectId: 13,
            subjectCode: 'CS302',
            unitType: 'THEORY',
            requirementType: 'CORE',
            officialMarks: { text: '60.00' },
            calculatedMarks: { text: '72.00' },
            effectiveMarks: null,
            maxMarks: { text: '100.00' },
            effectiveAssignedCredits: { text: '4.00' },
            effectiveEarnedCredits: { text: '0.00' },
            effectiveEligibleCredits: { text: '4.00' },
            officialOutcome: 'PASS',
            calculatedOutcome: 'PASS',
            effectiveOutcome: null,
            discrepancyDisposition: 'BLOCKING',
            components: [],
          },
        ],
        semesterMetrics: [
          {
            metricCode: 'WAM',
            effectiveValue: { text: '82.00' },
            coverageCompleteness: 'COMPLETE',
            finalityState: 'FINAL',
          },
        ],
        cumulativeMetrics: [],
        revisionLineage: {
          attemptId: 10,
          examContextId: 50,
          sessionCode: 'REG26',
          examKind: 'REGULAR',
          revisionId: 88,
          revisionNumber: 2,
          predecessorRevisionId: 87,
          recalculationRunId: 5,
          publicationReleaseCode: 'REL1',
          coverageKind: 'FULL',
          createdAt: '2026-12-19T10:00:00Z',
        },
      },
    });

    renderWithRoute(
      '/college/results/records/students/101',
      <StudentResultDetailPage />,
      '/college/results/records/students/:enrollmentId'
    );

    await waitFor(() => expect(screen.getByText('0026BCA001')).toBeInTheDocument());
    expect(screen.getByText('Semester WAM')).toBeInTheDocument();
    expect(screen.getByText('82.00')).toBeInTheDocument();
    // Unconfigured CGPA is NOT fabricated
    expect(screen.queryByText(/CGPA/i)).not.toBeInTheDocument();
    // Assigned / Earned / Eligible credit distinction
    expect(screen.getByText('4.00 / 0.00 / 4.00')).toBeInTheDocument();
    // Unresolved outcome shown cleanly
    expect(screen.getByText('Unresolved')).toBeInTheDocument();

    // Switch to Official / Calculated tab
    await user.click(screen.getByRole('button', { name: 'Official / Calculated' }));
    expect(screen.getByText('78.00 / A / PASS')).toBeInTheDocument();
    expect(screen.getAllByText('82.00 / O / PASS').length).toBeGreaterThanOrEqual(2);

    // Switch semester tab
    await user.click(screen.getByRole('button', { name: /Semester 4/ }));
    await waitFor(() =>
      expect(resultRecordsService.getStudentDetail).toHaveBeenLastCalledWith(101, 31)
    );
  });

  it('9. Semester Results supports publicationReleaseId filter & links to enrollment+semester detail', async () => {
    const user = userEvent.setup();
    (resultRecordsService.listSemesters as ReturnType<typeof vi.fn>).mockResolvedValue({
      items: [
        {
          attemptId: 10,
          enrollmentId: 101,
          studentId: 1,
          hallTicketNumber: '0026BCA001',
          studentCode: 'STU-001',
          fullName: 'Student A',
          courseCode: 'BCA',
          batchCode: '2024-2027',
          semesterId: 30,
          semesterNumber: 3,
          examContextId: 50,
          sessionCode: 'REG26',
          examKind: 'REGULAR',
          publicationReleaseCode: 'REL1',
          coverageKind: 'FULL',
          revisionId: 88,
          revisionNumber: 2,
          finalityState: 'FINAL',
          discrepancyState: 'NONE',
          metrics: [{ metricCode: 'SGPA', value: { text: '8.50' } }],
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
    });

    renderWithRoute(
      '/college/results/records/semesters',
      <SemesterResultsDirectoryPage />,
      '/college/results/records/semesters'
    );

    await waitFor(() => expect(screen.getByText('0026BCA001')).toBeInTheDocument());
    expect(screen.getByRole('link', { name: 'View Results' })).toHaveAttribute(
      'href',
      '/college/results/records/students/101?semesterId=30'
    );

    await user.selectOptions(screen.getByLabelText('Publication Release'), '60');
    await waitFor(() =>
      expect(resultRecordsService.listSemesters).toHaveBeenLastCalledWith(
        expect.objectContaining({ publicationReleaseId: 60 })
      )
    );
  });

  it('10, 11, 12. Attempt History distinguishes Effective, Historical, and Superseded revisions with zero selection-override controls', async () => {
    (resultRecordsService.getAttemptHistory as ReturnType<typeof vi.fn>).mockResolvedValue({
      enrollmentId: 101,
      studentId: 1,
      hallTicketNumber: '0026BCA001',
      studentCode: 'STU-001',
      fullName: 'Student A',
      effectiveContributions: [
        {
          canonicalCurriculumSubjectId: 12,
          subjectCode: 'CS301',
          activeAttemptId: 11,
          activeRevisionId: 90,
          selectionRule: 'BEST_ELIGIBLE',
        },
      ],
      attempts: [
        {
          attemptId: 10,
          semesterId: 30,
          semesterNumber: 3,
          examContextId: 50,
          sessionCode: 'REG26',
          examKind: 'REGULAR',
          attemptNumber: 1,
          effectiveRevisionId: 88,
          revisions: [
            {
              revisionId: 87,
              revisionNumber: 1,
              policyVersionId: 1,
              policyName: 'Pol v1',
              processingMode: 'CALCULATE_FROM_DATA',
              coverageKind: 'FULL',
              finalityState: 'SUPERSEDED',
              discrepancyState: 'NONE',
              createdAt: '2026-12-19T09:00:00Z',
              sourcePartitions: [],
            },
            {
              revisionId: 88,
              revisionNumber: 2,
              predecessorRevisionId: 87,
              policyVersionId: 2,
              policyName: 'Pol v2',
              processingMode: 'CALCULATE_FROM_DATA',
              coverageKind: 'FULL',
              finalityState: 'FINAL',
              discrepancyState: 'NONE',
              createdAt: '2026-12-19T09:30:00Z',
              sourcePartitions: [],
            },
          ],
        },
        {
          attemptId: 11,
          semesterId: 30,
          semesterNumber: 3,
          examContextId: 51,
          sessionCode: 'SUP26',
          examKind: 'SUPPLEMENTARY',
          attemptNumber: 2,
          effectiveRevisionId: 90,
          revisions: [
            {
              revisionId: 90,
              revisionNumber: 1,
              policyVersionId: 2,
              policyName: 'Pol v2',
              processingMode: 'CALCULATE_FROM_DATA',
              coverageKind: 'FULL',
              finalityState: 'FINAL',
              discrepancyState: 'NONE',
              createdAt: '2026-12-19T10:00:00Z',
              sourcePartitions: [],
            },
          ],
        },
      ],
    });

    renderWithRoute(
      '/college/results/records/students/101/attempts',
      <AttemptHistoryPage />,
      '/college/results/records/students/:enrollmentId/attempts'
    );

    await waitFor(() => expect(screen.getByText('CS301')).toBeInTheDocument());
    expect(screen.getByText('BEST ELIGIBLE')).toBeInTheDocument();
    expect(screen.getByText('Historical')).toBeInTheDocument();
    expect(screen.getAllByText('Effective').length).toBeGreaterThanOrEqual(2);
    expect(screen.getAllByText('SUPERSEDED').length).toBeGreaterThanOrEqual(1);
    expect(screen.queryByRole('button', { name: /Select|Override|Edit/i })).not.toBeInTheDocument();
  });

  it('13. Feature-disabled and 403 unauthorized states render cleanly on Result Records pages', async () => {
    (resultRecordsService.listStudents as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Disabled', { status: 404, errorCode: 'FEATURE_DISABLED' })
    );
    const u1 = renderWithRoute(
      '/college/results/records/students',
      <StudentResultsDirectoryPage />,
      '/college/results/records/students'
    );
    await waitFor(() =>
      expect(screen.getByText('Result Records Not Enabled')).toBeInTheDocument()
    );
    u1.unmount();

    (resultRecordsService.listSemesters as ReturnType<typeof vi.fn>).mockRejectedValueOnce(
      new ApiError('Forbidden', { status: 403, errorCode: 'ACCESS_DENIED' })
    );
    renderWithRoute(
      '/college/results/records/semesters',
      <SemesterResultsDirectoryPage />,
      '/college/results/records/semesters'
    );
    await waitFor(() => expect(screen.getByText('Access Denied')).toBeInTheDocument());
  });

  it('14. REV-97C-02 / OBS-98-04: Rendered Result Records refresh automatically after normal processing and discrepancy resolution', async () => {
    const user = userEvent.setup();
    const baseDetail = (cgpa: string) => ({
      enrollmentId: 101,
      studentId: 1,
      studentCode: 'STU-001',
      fullName: 'Student A',
      hallTicketNumber: '0026BCA001',
      courseId: 20,
      courseCode: 'BCA',
      courseName: 'BCA',
      batchId: 40,
      batchCode: '2024-2027',
      curriculumId: 25,
      curriculumVersionLabel: 'v2',
      semesters: [
        {
          semesterId: 30,
          semesterNumber: 3,
          semesterName: 'Semester 3',
          finalityState: 'FINAL',
          discrepancyState: 'NONE',
          coverageCompleteness: 'COMPLETE',
          policyVersionId: 1,
          policyName: 'BCA Regulation 2024',
          processingMode: 'CALCULATE_FROM_DATA',
        },
      ],
      selectedSemester: {
        semesterId: 30,
        semesterNumber: 3,
        semesterName: 'Semester 3',
        finalityState: 'FINAL',
        discrepancyState: 'NONE',
        coverageCompleteness: 'COMPLETE',
        policyVersionId: 1,
        policyName: 'BCA Regulation 2024',
        processingMode: 'CALCULATE_FROM_DATA',
        subjects: [],
        semesterMetrics: [{ metricCode: 'SGPA', finalityState: 'FINAL', effectiveValue: { text: '9.00' } }],
        cumulativeMetrics: [{ metricCode: 'CGPA', finalityState: 'FINAL', effectiveValue: { text: cgpa } }],
        revisionLineage: {
          revisionId: 1,
          revisionNumber: 1,
          publicationReleaseCode: 'REL1',
          coverageKind: 'FULL',
          createdAt: '2026-12-19T10:00:00Z',
        },
      },
    });

    (resultRecordsService.getStudentDetail as ReturnType<typeof vi.fn>)
      .mockResolvedValueOnce(baseDetail('8.50'))
      .mockResolvedValueOnce(baseDetail('9.67'))
      .mockResolvedValueOnce(baseDetail('9.80'));
    (resultProcessingService.confirmProcessing as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      request: { id: 1, status: 'COMPLETED' },
      outcomes: [],
    });
    (resultProcessingService.reviewDiscrepancy as ReturnType<typeof vi.fn>).mockResolvedValueOnce({
      review: { id: 1 },
      discrepancyState: 'RESOLVED',
      updatedEffectiveContributions: 1,
    });

    const TriggerBar: React.FC = () => {
      const confirmMut = useConfirmProcessing();
      const reviewMut = useReviewDiscrepancy();
      return (
        <div>
          <button
            type="button"
            onClick={() =>
              confirmMut.mutate({
                idempotencyKey: 'k1',
                previewDigest: 'p1',
                dependencyDigest: 'd1',
                partitions: [],
              })
            }
          >
            TriggerConfirm
          </button>
          <button
            type="button"
            onClick={() =>
              reviewMut.mutate({
                revisionId: 1,
                expectedAttemptVersion: 1,
                scopeKind: 'SUBJECT',
                subjectOutcomeId: 1,
                decision: 'APPROVED_CALCULATED',
                reason: 'Verified',
              })
            }
          >
            TriggerReview
          </button>
        </div>
      );
    };

    renderWithRoute(
      '/college/results/records/students/101',
      <>
        <TriggerBar />
        <StudentResultDetailPage />
      </>,
      '/college/results/records/students/:enrollmentId'
    );

    await waitFor(() => expect(screen.getByText('8.50')).toBeInTheDocument());

    await user.click(screen.getByRole('button', { name: 'TriggerConfirm' }));
    await waitFor(() => expect(screen.getByText('9.67')).toBeInTheDocument());

    await user.click(screen.getByRole('button', { name: 'TriggerReview' }));
    await waitFor(() => expect(screen.getByText('9.80')).toBeInTheDocument());
  });
});
