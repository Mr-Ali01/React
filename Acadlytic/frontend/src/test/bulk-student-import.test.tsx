import { describe, it, expect, vi, beforeEach } from 'vitest';
import { act, render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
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
  expiresAt: new Date(Date.now() + 60 * 60 * 1000).toISOString(),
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

  it.each([
    ['unsupported', [new File(['x'], 'data.xls')], /unsupported file format/i],
    ['empty', [new File([], 'data.csv')], /file is empty/i],
    ['oversized', [new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'data.xlsx')], /exceeds 5 MiB/i],
    ['multiple', [new File(['a'], 'a.csv'), new File(['b'], 'b.xlsx')], /one CSV or XLSX file/i],
  ])('rejects a %s drop without submitting it', async (_name, files, message) => {
    renderWithQuery(<BulkStudentImportPage />);
    fireEvent.drop(screen.getByRole('group', { name: /spreadsheet file selection/i }), { dataTransfer: { files } });
    expect(screen.getByRole('alert')).toHaveTextContent(message);
    expect(screen.getByRole('button', { name: /validate & preview/i })).toBeDisabled();
    expect(studentService.previewBulkImport).not.toHaveBeenCalled();
    expect(studentService.confirmBulkImport).not.toHaveBeenCalled();
  });

  it('shares browse and drop selection, replaces and removes candidates, and can select the same file again', async () => {
    vi.mocked(studentService.previewBulkImport).mockResolvedValue(samplePreviewJob);
    renderWithQuery(<BulkStudentImportPage />);
    const picker = screen.getByLabelText(/import spreadsheet file/i);
    const csv = new File(['test'], 'candidate.csv'); // MIME is optional for CSV.
    const xlsx = new File(['test'], 'replacement.xlsx');
    const pickerClick = vi.spyOn(picker, 'click');
    fireEvent.click(screen.getByRole('button', { name: /browse files/i }));
    expect(pickerClick).toHaveBeenCalledTimes(1);
    fireEvent.change(picker, { target: { files: [csv] } });
    expect(screen.getByText(csv.name)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    await screen.findByRole('button', { name: /import 1 valid students/i });
    fireEvent.click(screen.getByRole('button', { name: /replace file/i }));
    expect(pickerClick).toHaveBeenCalledTimes(2);
    fireEvent.drop(screen.getByRole('group', { name: /spreadsheet file selection/i }), { dataTransfer: { files: [xlsx] } });
    expect(screen.getByText(xlsx.name)).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /import 1 valid students/i })).not.toBeInTheDocument();
    expect(studentService.previewBulkImport).toHaveBeenCalledTimes(1);
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    await screen.findByRole('button', { name: /import 1 valid students/i });
    fireEvent.click(screen.getByRole('button', { name: /remove file/i }));
    expect(screen.getByRole('button', { name: /validate & preview/i })).toBeDisabled();
    expect(screen.queryByRole('button', { name: /import 1 valid students/i })).not.toBeInTheDocument();
    fireEvent.change(picker, { target: { files: [xlsx] } });
    expect(screen.getByText(xlsx.name)).toBeInTheDocument();
    expect(studentService.confirmBulkImport).not.toHaveBeenCalled();
  });

  it('validates effective custom mapping and keeps the file and input after a server rejection', async () => {
    vi.mocked(studentService.previewBulkImport).mockResolvedValueOnce(samplePreviewJob)
      .mockRejectedValueOnce(new Error('Uploaded column not found'));
    renderWithQuery(<BulkStudentImportPage />);
    const csv = new File(['test'], 'candidate.csv');
    fireEvent.change(screen.getByLabelText(/import spreadsheet file/i), { target: { files: [csv] } });
    fireEvent.click(screen.getByRole('button', { name: /custom column mapping/i }));
    const name = await screen.findByLabelText(/full name/i);
    const hallTicket = screen.getByLabelText(/hall ticket number/i);
    fireEvent.change(name, { target: { value: 'Candidate Name' } });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    await screen.findByRole('button', { name: /import 1 valid students/i });
    expect(studentService.previewBulkImport).toHaveBeenCalledWith(csv, { fullName: 'Candidate Name' });
    fireEvent.change(name, { target: { value: ' candidate-name * ' } });
    expect(screen.getByRole('button', { name: /import 1 valid students/i })).toBeInTheDocument();
    fireEvent.change(hallTicket, { target: { value: 'Candidate Name' } });
    expect(screen.queryByRole('button', { name: /import 1 valid students/i })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    expect(screen.getByRole('alert')).toHaveTextContent(/multiple application fields/i);
    expect(studentService.previewBulkImport).toHaveBeenCalledTimes(1);
    fireEvent.change(hallTicket, { target: { value: 'Wrong Header' } });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/uploaded column not found/i);
    expect(name).toHaveValue(' candidate-name * ');
    expect(hallTicket).toHaveValue('Wrong Header');
    expect(screen.getByText(csv.name)).toBeInTheDocument();
    expect(screen.getByText(/native xlsx date cells/i)).toHaveTextContent('YYYY-MM-DD');
    expect(screen.queryByRole('button', { name: /import 1 valid students/i })).not.toBeInTheDocument();
  });

  it('ignores late previews, disables zero-valid confirmation and keeps historical job selection explicit', async () => {
    let finishOld!: (job: StudentImportJobResponse) => void;
    vi.mocked(studentService.previewBulkImport)
      .mockImplementationOnce(() => new Promise((resolve) => { finishOld = resolve; }))
      .mockResolvedValueOnce({ ...samplePreviewJob, id: 44, validRows: 0 });
    vi.mocked(studentService.listImportJobs).mockResolvedValue([samplePreviewJob]);
    vi.mocked(studentService.getImportJob).mockResolvedValue(samplePreviewJob);
    renderWithQuery(<BulkStudentImportPage />);
    const picker = screen.getByLabelText(/import spreadsheet file/i);
    fireEvent.change(picker, { target: { files: [new File(['a'], 'old.xlsx')] } });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    await waitFor(() => expect(studentService.previewBulkImport).toHaveBeenCalledTimes(1));
    fireEvent.change(picker, { target: { files: [new File(['b'], 'new.csv')] } });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    expect(await screen.findByText(/current candidate preview.*#44/i)).toBeInTheDocument();
    await act(async () => finishOld(samplePreviewJob));
    expect(screen.queryByText(/current candidate preview.*#42/i)).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /import .* valid students/i })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /import history/i }));
    fireEvent.click(await screen.findByRole('button', { name: /inspect/i }));
    expect(await screen.findByText(/historical import job.*#42/i)).toBeInTheDocument();
    expect(screen.getByText(/actions here apply to historical job #42/i)).toBeInTheDocument();
    expect(studentService.confirmBulkImport).not.toHaveBeenCalled();
  });

  it('locks file changes and suppresses duplicate actions during confirmed execution', async () => {
    let finish!: (job: StudentImportJobResponse) => void;
    vi.mocked(studentService.previewBulkImport).mockResolvedValue(samplePreviewJob);
    vi.mocked(studentService.confirmBulkImport).mockImplementationOnce(() => new Promise(resolve => { finish = resolve; }));
    renderWithQuery(<BulkStudentImportPage />);
    fireEvent.change(screen.getByLabelText(/import spreadsheet file/i), {
      target: { files: [new File(['test'], 'students.xlsx')] },
    });
    fireEvent.click(screen.getByRole('button', { name: /validate & preview/i }));
    const confirm = await screen.findByRole('button', { name: /import 1 valid students/i });
    fireEvent.click(confirm);
    fireEvent.click(confirm);
    expect(screen.getByRole('button', { name: /remove file/i })).toBeDisabled();
    await waitFor(() => expect(studentService.confirmBulkImport).toHaveBeenCalledTimes(1));
    await act(async () => finish({ ...samplePreviewJob, status: 'COMPLETED', succeededRows: 1 }));
    expect(screen.getByText(/import finished/i)).toBeInTheDocument();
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
    expect(await screen.findByText(/leave section roll no\. blank for automatic allocation/i)).toBeInTheDocument();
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
