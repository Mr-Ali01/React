import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup, within } from '@testing-library/react';
import Swal from 'sweetalert2';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { academicService } from '@/services/academicService';
import { academicYearService } from '@/services/academicYearService';
import { BatchManagementPage } from '@/pages/academic/BatchManagementPage';
import { SectionManagementPage } from '@/pages/academic/SectionManagementPage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';
import type { BatchSectionResponse, CourseBatchResponse } from '@/types/batchSectionMentor';

vi.mock('@/services/batchSectionMentorService', () => ({
  batchSectionMentorService: {
    getBatchSummary: vi.fn(),
    listBatches: vi.fn(),
    getBatch: vi.fn(),
    createBatch: vi.fn(),
    updateBatch: vi.fn(),
    closeBatch: vi.fn(),
    listSections: vi.fn(),
    getSection: vi.fn(),
    createSection: vi.fn(),
    updateSection: vi.fn(),
    deleteSection: vi.fn(),
    listMentors: vi.fn(),
    createMentor: vi.fn(),
    updateMentor: vi.fn(),
    listSectionAllocations: vi.fn(),
    allocateMentor: vi.fn(),
    closeAllocation: vi.fn(),
  },
}));

vi.mock('@/services/academicService', () => ({
  academicService: {
    listCourses: vi.fn(),
    getCourseDetail: vi.fn(),
  },
}));

vi.mock('@/services/academicYearService', () => ({
  academicYearService: {
    list: vi.fn(),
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

const sampleBatch: CourseBatchResponse = {
  id: 101,
  collegeId: 7,
  courseId: 10,
  courseCode: 'BCA',
  courseName: 'Bachelor of Computer Applications',
  durationSemesters: 6,
  curriculumId: 50,
  curriculumVersionNumber: 1,
  curriculumVersionLabel: 'v1.0',
  academicYearId: 1,
  academicYearCode: 'AY-2026-27',
  academicYearName: 'Academic Year 2026-27',
  code: 'BCA-2026',
  name: 'BCA 2026-29',
  intakeCapacity: 120,
  sectionRequired: false,
  activeSectionCount: 1,
  totalActiveSectionCapacity: 60,
  currentStrength: 0,
  hasOperationalReferences: true,
  status: 'ACTIVE',
  closedAt: null,
  version: 1,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

const sampleSection: BatchSectionResponse = {
  id: 201,
  collegeId: 7,
  batchId: 101,
  batchCode: 'BCA-2026',
  batchName: 'BCA 2026-29',
  courseId: 10,
  courseCode: 'BCA',
  courseName: 'Bachelor of Computer Applications',
  code: 'A',
  name: 'Section A',
  capacity: 60,
  currentStrength: 0,
  hasOperationalReferences: false,
  status: 'ACTIVE',
  activeMentorAllocations: [
    {
      id: 301,
      collegeId: 7,
      sectionId: 201,
      mentorId: 401,
      mentorStaffCode: 'FAC-01',
      mentorFullName: 'Dr. Rao',
      mentorDepartment: 'CS',
      rollStart: 1,
      rollEnd: 30,
      status: 'ACTIVE',
      effectiveFrom: '2026-01-01T00:00:00Z',
      effectiveTo: null,
      version: 1,
    },
  ],
  version: 1,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

function renderWithClient(ui: React.ReactElement) {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 6.2 Batch, Section & Mentor Management UI', () => {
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
    vi.mocked(academicYearService.list).mockResolvedValue({
      content: [],
      page: 0,
      size: 100,
      totalElements: 0,
      totalPages: 0,
      last: true,
    });
    vi.mocked(batchSectionMentorService.getBatchSummary).mockResolvedValue({
      totalBatches: 1,
      activeBatches: 1,
      totalCoursesWithBatches: 1,
      totalStudents: 0,
    });
    vi.mocked(batchSectionMentorService.listBatches).mockResolvedValue({
      content: [sampleBatch],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    vi.mocked(batchSectionMentorService.getBatch).mockResolvedValue(sampleBatch);
    vi.mocked(batchSectionMentorService.listSections).mockResolvedValue({
      content: [sampleSection],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    vi.mocked(batchSectionMentorService.getSection).mockResolvedValue(sampleSection);
    vi.mocked(batchSectionMentorService.listMentors).mockResolvedValue({
      content: [
        {
          id: 401,
          collegeId: 7,
          staffCode: 'FAC-01',
          fullName: 'Dr. Rao',
          email: null,
          phone: null,
          department: 'CS',
          linkedUserId: null,
          status: 'ACTIVE',
          version: 1,
          createdAt: '2026-01-01T00:00:00Z',
          updatedAt: '2026-01-01T00:00:00Z',
        },
      ],
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
      last: true,
    });
    vi.mocked(batchSectionMentorService.listSectionAllocations).mockResolvedValue(
      sampleSection.activeMentorAllocations
    );
  });

  it('renders BatchManagementPage with View-only listing and opens Batch Details', async () => {
    renderWithClient(<BatchManagementPage />);
    await waitFor(() => expect(screen.getByText('BCA-2026')).toBeInTheDocument());
    const viewBtn = screen.getByRole('button', { name: /view/i });
    fireEvent.click(viewBtn);
    await waitFor(() => expect(screen.getByText(/Batch Details — BCA-2026/i)).toBeInTheDocument());
    expect(screen.getByText(/Pinned Curriculum: v1 \(v1.0\)/i)).toBeInTheDocument();
  });

  it('creates and edits a Batch, closing both forms after acknowledgement', async () => {
    const course = {
      id: sampleBatch.courseId, code: 'BCA', name: 'BCA', degreeType: 'UG' as const,
      durationSemesters: 6, status: 'ACTIVE' as const, version: 1,
      createdAt: sampleBatch.createdAt, updatedAt: sampleBatch.updatedAt,
    };
    const page = { page: 0, size: 100, totalElements: 1, totalPages: 1, last: true };
    vi.mocked(academicService.listCourses).mockResolvedValue({ ...page, content: [course] });
    vi.mocked(academicService.getCourseDetail).mockResolvedValue({
      ...course, curricula: [{
        id: sampleBatch.curriculumId, versionNumber: 1, versionLabel: 'v1.0', status: 'PUBLISHED',
      }],
    } as Awaited<ReturnType<typeof academicService.getCourseDetail>>);
    vi.mocked(academicYearService.list).mockResolvedValue({ ...page, content: [{
      id: sampleBatch.academicYearId, collegeId: 7, code: '2026', name: '2026 intake',
      startDate: '2026-06-01', endDate: '2027-05-31', current: true, status: 'ACTIVE',
      hasOperationalReferences: false, closedAt: null, version: 0,
      createdAt: sampleBatch.createdAt, updatedAt: sampleBatch.updatedAt,
    }] });
    vi.mocked(batchSectionMentorService.createBatch).mockResolvedValue(sampleBatch);
    vi.mocked(batchSectionMentorService.updateBatch).mockResolvedValue(sampleBatch);
    renderWithClient(<BatchManagementPage />);

    fireEvent.click(await screen.findByRole('button', { name: 'Create Batch' }));
    const create = within(screen.getByRole('dialog'));
    await create.findByRole('option', { name: /BCA/ });
    fireEvent.change(create.getByLabelText(/^Course\b/i), { target: { value: String(course.id) } });
    await create.findByRole('option', { name: /v1.*v1.0/ });
    fireEvent.change(create.getByLabelText(/Published Curriculum/i), {
      target: { value: String(sampleBatch.curriculumId) },
    });
    fireEvent.change(create.getByLabelText(/^Admission Academic Year\b/i), {
      target: { value: String(sampleBatch.academicYearId) },
    });
    fireEvent.change(create.getByLabelText(/^Batch Code\b/i), { target: { value: 'BCA-NEXT' } });
    fireEvent.change(create.getByLabelText(/^Batch Name\b/i), { target: { value: 'Next intake' } });
    fireEvent.click(create.getByRole('button', { name: 'Create Batch' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(batchSectionMentorService.createBatch).toHaveBeenCalledOnce();

    fireEvent.click(screen.getByRole('button', { name: /^view$/i }));
    const edit = within(screen.getByRole('dialog'));
    fireEvent.change(await edit.findByLabelText(/^Batch Name\b/i), { target: { value: 'Revised intake' } });
    fireEvent.click(edit.getByRole('button', { name: /save changes/i }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ titleText: 'Batch created successfully' }));
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ titleText: 'Batch updated successfully' }));
  });

  it('creates and edits a Section independently of mentor management', async () => {
    vi.mocked(batchSectionMentorService.createSection).mockResolvedValue(sampleSection);
    vi.mocked(batchSectionMentorService.updateSection).mockResolvedValue(sampleSection);
    renderWithClient(<SectionManagementPage />);
    fireEvent.click(await screen.findByRole('button', { name: 'Create Section' }));
    const create = within(screen.getByRole('dialog'));
    await create.findByRole('option', { name: /BCA-2026/ });
    fireEvent.change(create.getByLabelText(/^Course Batch\b/i), { target: { value: String(sampleBatch.id) } });
    fireEvent.change(create.getByLabelText(/^Section Code\b/i), { target: { value: 'C' } });
    fireEvent.change(create.getByLabelText(/^Section Name\b/i), { target: { value: 'Section C' } });
    fireEvent.change(create.getByLabelText(/^Section Capacity\b/i), { target: { value: '20' } });
    fireEvent.click(create.getByRole('button', { name: 'Create Section' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(batchSectionMentorService.createSection).toHaveBeenCalledOnce();

    fireEvent.click(screen.getByRole('button', { name: /^view$/i }));
    const edit = within(screen.getByRole('dialog'));
    fireEvent.change(await edit.findByLabelText(/^Section Name\b/i), { target: { value: 'Section A Revised' } });
    fireEvent.click(edit.getByRole('button', { name: 'Save Section' }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(batchSectionMentorService.updateSection).toHaveBeenCalledOnce();
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ titleText: 'Section created successfully' }));
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ titleText: 'Section updated successfully' }));
  });

  it('renders SectionManagementPage and supports mentor roll-range allocation in details modal', async () => {
    vi.mocked(batchSectionMentorService.allocateMentor).mockResolvedValue({
      id: 302,
      collegeId: 7,
      sectionId: 201,
      mentorId: 401,
      mentorStaffCode: 'FAC-01',
      mentorFullName: 'Dr. Rao',
      mentorDepartment: 'CS',
      rollStart: 31,
      rollEnd: 60,
      status: 'ACTIVE',
      effectiveFrom: '2026-01-02T00:00:00Z',
      effectiveTo: null,
      version: 1,
    });

    renderWithClient(<SectionManagementPage />);
    await waitFor(() => expect(screen.getByText('Section A')).toBeInTheDocument());
    fireEvent.click(screen.getByRole('button', { name: /view/i }));
    await waitFor(() => expect(screen.getByText(/Section A — BCA-2026/i)).toBeInTheDocument());

    const mentorSelect = screen.getByLabelText(/Mentor/i);
    fireEvent.change(mentorSelect, { target: { value: '401' } });
    fireEvent.change(screen.getByLabelText(/Roll Start/i), { target: { value: '31' } });
    fireEvent.change(screen.getByLabelText(/Roll End/i), { target: { value: '60' } });
    fireEvent.click(screen.getByRole('button', { name: /allocate mentor/i }));

    await waitFor(() => {
      expect(batchSectionMentorService.allocateMentor).toHaveBeenCalledWith(201, {
        mentorId: 401,
        rollStart: 31,
        rollEnd: 60,
      });
    });
  });

  it('registers Batches, Sections, and Mentors in College navigation only', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/academic/batches' && c.available)).toBe(true);
    expect(collegeChildren.some((c) => c.to === '/college/academic/sections' && c.available)).toBe(true);
    expect(collegeChildren.some((c) => c.to === '/college/academic/mentors' && c.available)).toBe(true);

    const saAll = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items).flatMap((i) => [
      i,
      ...(i.children ?? []),
    ]);
    expect(saAll.some((i) => i.to?.includes('/batches') || i.to?.includes('/sections') || i.to?.includes('/mentors'))).toBe(false);
  });
});
