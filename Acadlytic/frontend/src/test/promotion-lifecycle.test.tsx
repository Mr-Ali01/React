import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { studentService } from '@/services/studentService';
import { academicService } from '@/services/academicService';
import { academicYearService } from '@/services/academicYearService';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { SemesterPromotionPage } from '@/pages/students/SemesterPromotionPage';
import { StudentLifecyclePage } from '@/pages/students/StudentLifecyclePage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';

vi.mock('@/services/studentService', () => ({
  studentService: {
    previewSemesterAllocation: vi.fn(),
    previewBulkPromotion: vi.fn(),
    executeBulkPromotion: vi.fn(),
    getLifecycleSummary: vi.fn(),
    listLifecycleRecords: vi.fn(),
    transitionLifecycle: vi.fn(),
    transferSection: vi.fn(),
  },
}));

vi.mock('@/services/academicService', () => ({
  academicService: { listCourses: vi.fn() },
}));

vi.mock('@/services/academicYearService', () => ({
  academicYearService: { list: vi.fn() },
}));

vi.mock('@/services/batchSectionMentorService', () => ({
  batchSectionMentorService: {
    listBatches: vi.fn(),
    listSections: vi.fn(),
  },
}));

const collegeOwner: CurrentUser = {
  id: 11,
  email: 'owner@college.test',
  firstName: 'College',
  lastName: 'Owner',
  role: 'COLLEGE_OWNER',
  collegeId: 7,
  status: 'ACTIVE',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  emailVerified: true,
  managementUnlocked: true,
};

function renderWithQuery(ui: React.ReactElement, path: string) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path={path} element={ui} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 6.6 Semester Promotion & Student Lifecycle UI', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({
      user: collegeOwner,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });
    vi.mocked(academicService.listCourses).mockResolvedValue({
      content: [{ id: 101, code: 'BCA', name: 'Bachelor of Computer Applications', status: 'ACTIVE' }],
    } as never);
    vi.mocked(academicYearService.list).mockResolvedValue({
      content: [{ id: 802, code: '2027-2028', status: 'ACTIVE' }],
    } as never);
    vi.mocked(batchSectionMentorService.listBatches).mockResolvedValue({
      content: [{ id: 201, code: 'BCA-2026', academicYearCode: '2026-2027' }],
    } as never);
    vi.mocked(batchSectionMentorService.listSections).mockResolvedValue({
      content: [
        { id: 701, code: 'A', name: 'Section A', currentStrength: 10, capacity: 60 },
        { id: 702, code: 'B', name: 'Section B', currentStrength: 5, capacity: 60 },
      ],
    } as never);
  });

  it('exposes Semester Promotion and Lifecycle Management only in college navigation', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/students/promotion' && c.available)).toBe(true);
    expect(collegeChildren.some((c) => c.to === '/college/students/lifecycle' && c.available)).toBe(true);

    const saItems = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items);
    expect(saItems.some((i) => i.to?.includes('/college/students/promotion'))).toBe(false);
    expect(saItems.some((i) => i.to?.includes('/college/students/lifecycle'))).toBe(false);
  });

  it('loads promotion preview, selects eligible students, and executes bulk promotion', async () => {
    vi.mocked(studentService.previewBulkPromotion).mockResolvedValue({
      courseId: 101,
      courseCode: 'BCA',
      batchId: 201,
      batchCode: 'BCA-2026',
      fromSemesterNumber: 1,
      toSemesterNumber: 2,
      targetAcademicYearId: 802,
      targetAcademicYearCode: '2027-2028',
      totalEvaluated: 2,
      eligibleCount: 1,
      ineligibleCount: 1,
      candidates: [
        {
          enrollmentId: 601,
          studentId: 501,
          studentCode: 'BCA-2026-0001',
          hallTicketNumber: 'HT001',
          fullName: 'Aarav Mehta',
          sectionCode: 'A',
          currentSemesterNumber: 1,
          targetSemesterNumber: 2,
          lifecycleStatus: 'ACTIVE',
          enrollmentVersion: 1,
          eligible: true,
          ineligibilityCode: null,
          ineligibilityReason: null,
        },
        {
          enrollmentId: 602,
          studentId: 502,
          studentCode: 'BCA-2026-0002',
          hallTicketNumber: 'HT002',
          fullName: 'Karan Hold',
          sectionCode: 'A',
          currentSemesterNumber: 1,
          targetSemesterNumber: 2,
          lifecycleStatus: 'ON_HOLD',
          enrollmentVersion: 1,
          eligible: false,
          ineligibilityCode: 'LIFECYCLE_ON_HOLD',
          ineligibilityReason: 'Enrollment lifecycle status is ON_HOLD.',
        },
      ],
    });
    vi.mocked(studentService.previewSemesterAllocation).mockResolvedValue({
      batchId: 201,
      batchCode: 'BCA-2026',
      curriculumId: 301,
      curriculumVersionNumber: 1,
      curriculumVersionLabel: 'v1',
      semesterId: 402,
      semesterNumber: 2,
      semesterName: 'Semester 2',
      mandatorySubjects: [],
      electiveGroups: [],
    });
    vi.mocked(studentService.executeBulkPromotion).mockResolvedValue({
      totalRequested: 1,
      succeededCount: 1,
      skippedCount: 0,
      failedCount: 0,
      results: [
        {
          enrollmentId: 601,
          studentCode: 'BCA-2026-0001',
          fullName: 'Aarav Mehta',
          outcome: 'SUCCEEDED',
          errorCode: null,
          errorMessage: null,
          newSemesterNumber: 2,
        },
      ],
    });

    renderWithQuery(<SemesterPromotionPage />, '/college/students/promotion');

    const courseSelect = await screen.findByLabelText(/course \*/i);
    await waitFor(() => expect(courseSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(courseSelect, { target: { value: '101' } });

    const batchSelect = await screen.findByLabelText(/batch \*/i);
    await waitFor(() => expect(batchSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(batchSelect, { target: { value: '201' } });

    const aySelect = await screen.findByLabelText(/target academic year \*/i);
    await waitFor(() => expect(aySelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(aySelect, { target: { value: '802' } });

    expect(await screen.findByText('Aarav Mehta')).toBeInTheDocument();
    expect(screen.getByText('Karan Hold')).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText(/select aarav mehta/i));
    fireEvent.click(screen.getByRole('button', { name: /promote 1 selected/i }));

    await waitFor(() => {
      expect(studentService.executeBulkPromotion).toHaveBeenCalledWith(
        expect.objectContaining({
          courseId: 101,
          batchId: 201,
          fromSemesterNumber: 1,
          targetAcademicYearId: 802,
          items: [{ enrollmentId: 601, expectedEnrollmentVersion: 1 }],
        })
      );
    });
    expect(await screen.findByText('SUCCEEDED')).toBeInTheDocument();
  });

  it('manages lifecycle transitions and section transfers on StudentLifecyclePage', async () => {
    vi.mocked(studentService.getLifecycleSummary).mockResolvedValue({
      admittedCount: 0,
      activeCount: 1,
      onHoldCount: 0,
      discontinuedCount: 0,
      transferredCount: 0,
      completedCount: 0,
    });
    vi.mocked(studentService.listLifecycleRecords).mockResolvedValue({
      content: [
        {
          enrollmentId: 601,
          studentId: 501,
          studentCode: 'BCA-2026-0001',
          hallTicketNumber: 'HT001',
          fullName: 'Aisha Rahman',
          courseId: 101,
          courseCode: 'BCA',
          courseName: 'BCA',
          batchId: 201,
          batchCode: 'BCA-2026',
          sectionId: 701,
          sectionCode: 'A',
          sectionRollNumber: 1,
          currentSemesterNumber: 1,
          durationSemesters: 6,
          lifecycleStatus: 'ACTIVE',
          enrollmentVersion: 2,
          updatedAt: '2026-07-01T10:00:00Z',
          allowedTransitions: ['ON_HOLD', 'DISCONTINUED', 'TRANSFERRED'],
        },
      ],
      page: 0,
      size: 10,
      totalElements: 11,
      totalPages: 2,
      first: true,
      last: false,
    });
    vi.mocked(studentService.transitionLifecycle).mockResolvedValue({} as never);
    vi.mocked(studentService.transferSection).mockResolvedValue({} as never);

    renderWithQuery(<StudentLifecyclePage />, '/college/students/lifecycle');

    expect(await screen.findByText('Aisha Rahman')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    await waitFor(() => expect(studentService.listLifecycleRecords).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, size: 10 })
    ));
    await screen.findByText('Aisha Rahman');
    fireEvent.click(screen.getByRole('button', { name: 'Previous' }));
    await screen.findByText('Aisha Rahman');

    fireEvent.click(screen.getByRole('button', { name: /manage status/i }));
    fireEvent.change(screen.getByPlaceholderText(/medical leave/i), {
      target: { value: 'Medical leave' },
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm transition/i }));

    await waitFor(() => {
      expect(studentService.transitionLifecycle).toHaveBeenCalledWith(
        601,
        expect.objectContaining({
          targetStatus: 'ON_HOLD',
          reason: 'Medical leave',
          expectedEnrollmentVersion: 2,
        })
      );
    });

    fireEvent.click(screen.getByRole('button', { name: /^section$/i }));
    const secSelect = await screen.findByLabelText(/target section/i);
    await waitFor(() => expect(secSelect.querySelectorAll('option').length).toBeGreaterThan(1));
    fireEvent.change(secSelect, { target: { value: '702' } });
    expect(screen.getByText(/destination section roll number will be assigned automatically/i)).toBeInTheDocument();
    expect(screen.queryByRole('spinbutton', { name: /roll/i })).not.toBeInTheDocument();
    fireEvent.change(screen.getByPlaceholderText(/section capacity balancing/i), {
      target: { value: 'Section balancing' },
    });
    fireEvent.click(screen.getByRole('button', { name: /confirm transfer/i }));

    await waitFor(() => {
      expect(studentService.transferSection).toHaveBeenCalledWith(
        601,
        expect.objectContaining({
          targetSectionId: 702,
          reason: 'Section balancing',
          expectedEnrollmentVersion: 2,
        })
      );
    });
  });
});
