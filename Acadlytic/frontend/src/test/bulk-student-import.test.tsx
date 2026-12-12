import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { studentService } from '@/services/studentService';
import { academicService } from '@/services/academicService';
import { batchSectionMentorService } from '@/services/batchSectionMentorService';
import { BulkStudentImportPage } from '@/pages/students/BulkStudentImportPage';
import { StudentDirectoryPage } from '@/pages/students/StudentDirectoryPage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';
import type { StudentImportJobResponse, StudentImportTemplateMetadataResponse } from '@/types/students';

vi.mock('@/services/studentService', () => ({
  studentService: {
    getSummary: vi.fn(),
    listStudents: vi.fn(),
    getImportTemplateMetadata: vi.fn(),
    getImportTemplateDownloadUrl: vi.fn((fmt: string) => `/api/v1/college/students/imports/template?format=${fmt}`),
    previewBulkImport: vi.fn(),
    confirmBulkImport: vi.fn(),
    resumeBulkImport: vi.fn(),
    listImportJobs: vi.fn(),
    getImportJob: vi.fn(),
    getImportReportDownloadUrl: vi.fn((id: number, fmt: string) => `/api/v1/college/students/imports/${id}/report?format=${fmt}`),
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

const sampleMetadata: StudentImportTemplateMetadataResponse = {
  columns: [
    { key: 'fullName', label: 'Full Name *', required: true, description: 'Full name', sampleValue: 'Ayesha' },
    { key: 'hallTicketNumber', label: 'Hall Ticket Number *', required: true, description: 'HT', sampleValue: '0026BCA001' },
  ],
  courses: [{ id: 101, code: 'BCA', name: 'Bachelor of Computer Applications', durationSemesters: 6 }],
  batches: [{ id: 201, code: 'BCA-2026', name: 'BCA 2026', courseCode: 'BCA', academicYearCode: '2026-2027', sectionRequired: true }],
  sections: [{ id: 701, code: 'A', name: 'Section A', batchCode: 'BCA-2026', capacity: 60 }],
};

const samplePreviewJob: StudentImportJobResponse = {
  id: 42,
  sourceFilename: 'students.xlsx',
  fileFormat: 'XLSX',
  status: 'PREVIEWED',
  totalRows: 2,
  validRows: 1,
  invalidRows: 1,
  duplicateRows: 1,
  succeededRows: 0,
  failedRows: 0,
  skippedRows: 1,
  pendingRows: 1,
  startedAt: null,
  completedAt: null,
  expiresAt: '2026-12-12T12:00:00Z',
  version: 0,
  createdAt: '2026-12-11T12:00:00Z',
  rows: [
    {
      id: 1,
      importRowNumber: 2,
      hallTicketNumber: '0026BCA001',
      fullName: 'Ayesha Rahman',
      courseCode: 'BCA',
      batchCode: 'BCA-2026',
      sectionCode: 'A',
      validationStatus: 'VALID',
      executionStatus: 'PENDING',
      duplicateInFile: false,
      duplicateInDatabase: false,
      errorCode: null,
      errorMessage: null,
      createdStudentId: null,
      createdEnrollmentId: null,
      executedAt: null,
    },
    {
      id: 2,
      importRowNumber: 3,
      hallTicketNumber: '0026BCA001',
      fullName: 'Duplicate Student',
      courseCode: 'BCA',
      batchCode: 'BCA-2026',
      sectionCode: 'A',
      validationStatus: 'INVALID',
      executionStatus: 'SKIPPED',
      duplicateInFile: true,
      duplicateInDatabase: false,
      errorCode: 'DUPLICATE_HALL_TICKET_IN_FILE',
      errorMessage: 'Duplicate Hall Ticket Number within uploaded file.',
      createdStudentId: null,
      createdEnrollmentId: null,
      executedAt: null,
    },
  ],
};

function renderWithQuery(ui: React.ReactElement) {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/college/students/import']}>
        <Routes>
          <Route path="/college/students/import" element={ui} />
          <Route path="/college/students" element={ui} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 6.5 Bulk Student Import UI', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({
      user: collegeOwner,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });
    vi.mocked(studentService.getImportTemplateMetadata).mockResolvedValue(sampleMetadata);
    vi.mocked(studentService.listImportJobs).mockResolvedValue([]);
  });

  it('exposes Bulk Import only in college navigation', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/students/import' && c.available)).toBe(true);
    const saItems = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items);
    expect(saItems.some((i) => i.to?.includes('/college/students/import'))).toBe(false);
  });

  it('renders Bulk Import button on StudentDirectoryPage while keeping row actions View Profile only', async () => {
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
          hallTicketNumber: 'HT2026BCA001',
          fullName: 'Aarav R. Mehta',
          email: 'aarav@acad.test',
          phone: '9876543210',
          status: 'ACTIVE',
          primaryEnrollmentId: 601,
          courseCode: 'BCA',
          courseName: 'BCA',
          batchCode: 'BCA-2026',
          sectionCode: 'A',
          academicYearCode: '2026-2027',
          currentSemesterNumber: 1,
          lifecycleStatus: 'ACTIVE',
        },
      ],
      page: 0,
      size: 10,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    });
    vi.mocked(academicService.listCourses).mockResolvedValue({ content: [] } as never);
    vi.mocked(batchSectionMentorService.listBatches).mockResolvedValue({ content: [] } as never);
    vi.mocked(batchSectionMentorService.listSections).mockResolvedValue({ content: [] } as never);

    renderWithQuery(<StudentDirectoryPage />);
    expect(await screen.findByRole('button', { name: /bulk import/i })).toBeInTheDocument();
    expect(await screen.findByRole('button', { name: /view profile/i })).toBeInTheDocument();
  });

  it('previews spreadsheet, confirms import, and supports resuming interrupted jobs', async () => {
    vi.mocked(studentService.previewBulkImport).mockResolvedValue(samplePreviewJob);
    vi.mocked(studentService.confirmBulkImport).mockResolvedValue({
      ...samplePreviewJob,
      status: 'COMPLETED_WITH_ERRORS',
      succeededRows: 1,
      pendingRows: 0,
      version: 1,
      rows: [
        { ...samplePreviewJob.rows[0], executionStatus: 'SUCCEEDED', createdStudentId: 10, createdEnrollmentId: 20 },
        samplePreviewJob.rows[1],
      ],
    });

    const interruptedJob: StudentImportJobResponse = {
      ...samplePreviewJob,
      id: 99,
      status: 'EXECUTING',
      version: 1,
    };
    vi.mocked(studentService.listImportJobs).mockResolvedValue([interruptedJob]);
    vi.mocked(studentService.getImportJob).mockResolvedValue(interruptedJob);
    vi.mocked(studentService.resumeBulkImport).mockResolvedValue({
      ...interruptedJob,
      status: 'COMPLETED_WITH_ERRORS',
      succeededRows: 1,
      pendingRows: 0,
    });

    renderWithQuery(<BulkStudentImportPage />);

    expect(await screen.findByText(/XLSX Template/i)).toBeInTheDocument();
    const fileInput = screen.getByLabelText(/import spreadsheet file/i);
    const file = new File(['dummy'], 'students.xlsx', {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    });
    fireEvent.change(fileInput, { target: { files: [file] } });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));

    expect((await screen.findAllByText('0026BCA001')).length).toBe(2);
    expect(screen.getByText('DUPLICATE')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /import 1 valid students/i }));

    await waitFor(() => {
      expect(studentService.confirmBulkImport).toHaveBeenCalledWith(42, {
        mode: 'REGISTER_AND_ENROLL',
        expectedVersion: 0,
      });
    });
    expect((await screen.findAllByText(/COMPLETED_WITH_ERRORS/)).length).toBeGreaterThanOrEqual(1);

    // Test Resume Interrupted Import flow from Import History
    fireEvent.click(screen.getByRole('button', { name: /import history/i }));
    fireEvent.click(await screen.findByRole('button', { name: /inspect/i }));
    fireEvent.click(await screen.findByRole('button', { name: /resume interrupted import/i }));

    await waitFor(() => {
      expect(studentService.resumeBulkImport).toHaveBeenCalledWith(99, {
        mode: 'REGISTER_AND_ENROLL',
        expectedVersion: 1,
      });
    });
  });
});
