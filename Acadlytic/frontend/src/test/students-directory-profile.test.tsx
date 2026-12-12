import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { studentService } from '@/services/studentService';
import { academicService } from '@/services/academicService';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { StudentDirectoryPage } from '@/pages/students/StudentDirectoryPage';
import { StudentProfilePage } from '@/pages/students/StudentProfilePage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';
import type { StudentProfileResponse } from '@/types/students';

vi.mock('@/services/studentService', () => ({
  studentService: {
    getSummary: vi.fn(),
    listStudents: vi.fn(),
    getProfile: vi.fn(),
    updateProfile: vi.fn(),
    correctHallTicket: vi.fn(),
    uploadDocument: vi.fn(),
    deleteDocument: vi.fn(),
    getDocumentDownloadUrl: vi.fn(() => '/api/v1/college/students/1/documents/1/download'),
  },
}));

vi.mock('@/services/academicService', () => ({
  academicService: { listCourses: vi.fn() },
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

const sampleProfile: StudentProfileResponse = {
  id: 501,
  collegeId: 7,
  studentCode: 'BCA-2026-0001',
  fullName: 'Aarav R. Mehta',
  dateOfBirth: '2004-08-14',
  gender: 'MALE',
  email: 'aarav@acad.test',
  phone: '9876543210',
  guardianName: 'Rajesh Mehta',
  guardianPhone: '9876500000',
  addressLine: 'Dwarka, New Delhi',
  universityRegistrationNumber: 'OU-REG-001',
  status: 'ACTIVE',
  version: 1,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
  enrollments: [
    {
      id: 701,
      collegeId: 7,
      studentId: 501,
      courseId: 10,
      courseCode: 'BCA',
      courseName: 'Bachelor of Computer Applications',
      curriculumId: 50,
      curriculumVersionNumber: 1,
      curriculumVersionLabel: 'v1.0',
      academicYearId: 1,
      academicYearCode: 'AY-2026-27',
      academicYearName: 'Academic Year 2026-27',
      batchId: 101,
      batchCode: 'BCA-2026',
      batchName: 'BCA 2026-29',
      sectionId: 201,
      sectionCode: 'A',
      sectionName: 'Section A',
      hallTicketNumber: '024101',
      sectionRollNumber: 1,
      admissionDate: '2026-06-01',
      startingSemesterNumber: 1,
      currentSemesterNumber: 1,
      lifecycleStatus: 'ACTIVE',
      version: 2,
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
    },
  ],
  documents: [],
  lifecycleEvents: [],
};

function renderWithClient(ui: React.ReactElement, initialEntry = '/') {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter initialEntries={[initialEntry]}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 6.3 Student Directory & Profile UI', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({ user: collegeOwner, isAuthenticated: true });
    vi.mocked(academicService.listCourses).mockResolvedValue({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(batchSectionMentorService.listBatches).mockResolvedValue({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(batchSectionMentorService.listSections).mockResolvedValue({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(studentService.getSummary).mockResolvedValue({
      totalStudents: 1,
      activeStudents: 1,
      draftStudents: 0,
      inactiveStudents: 0,
      activeEnrollments: 1,
    });
    vi.mocked(studentService.listStudents).mockResolvedValue({
      content: [
        {
          id: 501,
          studentCode: 'BCA-2026-0001',
          hallTicketNumber: '024101',
          fullName: 'Aarav R. Mehta',
          email: 'aarav@acad.test',
          phone: '9876543210',
          status: 'ACTIVE',
          primaryEnrollmentId: 701,
          courseCode: 'BCA',
          courseName: 'Bachelor of Computer Applications',
          batchCode: 'BCA-2026',
          sectionCode: 'A',
          academicYearCode: 'AY-2026-27',
          currentSemesterNumber: 1,
          lifecycleStatus: 'ACTIVE',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    vi.mocked(studentService.getProfile).mockResolvedValue(sampleProfile);
  });

  it('renders StudentDirectoryPage with Hall Ticket Number and View Profile only', async () => {
    renderWithClient(<StudentDirectoryPage />);
    await waitFor(() => expect(screen.getByText('024101')).toBeInTheDocument());
    expect(screen.getByText('BCA-2026-0001')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /view profile/i })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /register student/i })).not.toBeInTheDocument();
  });

  it('renders StudentProfilePage and supports audited Hall Ticket correction', async () => {
    vi.mocked(studentService.correctHallTicket).mockResolvedValue({
      ...sampleProfile.enrollments[0],
      hallTicketNumber: '024999',
      version: 3,
    });

    renderWithClient(
      <Routes>
        <Route path="/college/students/:studentId" element={<StudentProfilePage />} />
      </Routes>,
      '/college/students/501'
    );

    await waitFor(() => expect(screen.getAllByText('Aarav R. Mehta').length).toBeGreaterThanOrEqual(1));
    fireEvent.click(screen.getByRole('button', { name: /Academic Placement/i }));
    await waitFor(() => expect(screen.getByRole('button', { name: /Correct Hall Ticket/i })).toBeInTheDocument());

    fireEvent.click(screen.getByRole('button', { name: /Correct Hall Ticket/i }));
    fireEvent.change(screen.getByLabelText(/New Hall Ticket Number/i), { target: { value: '024999' } });
    fireEvent.change(screen.getByLabelText(/Reason for Correction/i), { target: { value: 'Register typo' } });
    fireEvent.click(screen.getByRole('button', { name: /Confirm Correction/i }));

    await waitFor(() => {
      expect(studentService.correctHallTicket).toHaveBeenCalledWith(701, {
        hallTicketNumber: '024999',
        reason: 'Register typo',
        expectedVersion: 2,
      });
    });
  });

  it('activates Student Directory in College navigation only', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/students' && c.available)).toBe(true);

    const saAll = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items).flatMap((i) => [
      i,
      ...(i.children ?? []),
    ]);
    expect(saAll.some((i) => i.to?.includes('/college/students'))).toBe(false);
  });
});
