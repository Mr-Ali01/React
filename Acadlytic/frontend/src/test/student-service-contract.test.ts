import { AxiosError, type AxiosAdapter } from 'axios';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiClient } from '@/services/api';
import { studentService, StudentResponseContractError } from '@/services/studentService';
import type { StudentRegistrationRequest } from '@/types/students';

const defaultAdapter = apiClient.defaults.adapter;
beforeEach(() => { document.cookie = 'XSRF-TOKEN=student-contract-fixture; path=/'; });
afterEach(() => {
  apiClient.defaults.adapter = defaultAdapter;
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

function respondWith(data: unknown, status = 200) {
  const adapter: AxiosAdapter = async (config) => {
    const response = { data, status, statusText: String(status), headers: {}, config };
    if (status >= 400) throw new AxiosError('Request failed', undefined, config, undefined, response);
    return response;
  };
  const mock = vi.fn(adapter);
  apiClient.defaults.adapter = mock;
  return mock;
}

const registrationRequest: StudentRegistrationRequest = {
  mode: 'SAVE_DRAFT', fullName: 'Fictional Student', courseId: 2, batchId: 1,
};
const enrollment = { id: 7, studentId: 6, version: 0, lifecycleStatus: 'DRAFT' };
const registration = { student: { id: 6 }, enrollment };
const semester = {
  id: 8, enrollmentId: 7, semesterNumber: 1, version: 0, status: 'ACTIVE',
  electiveSelectionStatus: 'NOT_REQUIRED', subjectAllocations: [],
};
const allocation = {
  batchId: 1, curriculumId: 2, semesterNumber: 1, semesterName: 'Semester 1',
  mandatorySubjects: [], electiveGroups: [],
};
const metadata = { columns: [], courses: [], batches: [], sections: [] };
const job = {
  id: 5, sourceFilename: 'sample.xlsx', status: 'PREVIEWED', version: 0, totalRows: 0,
  validRows: 0, invalidRows: 0, duplicateRows: 0, succeededRows: 0,
  failedRows: 0, skippedRows: 0, pendingRows: 0, rows: [],
};
const confirm = { mode: 'REGISTER' as const, expectedVersion: 0 };
const summary = {
  admittedCount: 0, activeCount: 0, onHoldCount: 0,
  discontinuedCount: 0, transferredCount: 0, completedCount: 0,
};
const page = { page: 1, size: 10, totalElements: 0, totalPages: 0, last: true, content: [] };
const promotionScope = { courseId: 2, batchId: 1, fromSemesterNumber: 1, targetAcademicYearId: 3 };

describe('Student API transport contracts', () => {
  it.each([
    ['registration', () => studentService.submitRegistration(registrationRequest), registration, 201],
    ['draft completion', () => studentService.submitRegistration({ ...registrationRequest, draftEnrollmentId: 7 }), registration, 200],
    ['allocation preview', () => studentService.previewSemesterAllocation(1, 1), allocation, 200],
    ['semester history', () => studentService.listEnrollmentSemesters(7), [semester], 200],
    ['empty semester history', () => studentService.listEnrollmentSemesters(7), [], 200],
    ['elective allocation', () => studentService.allocateSemesterElectives(7, 1, {
      selectedElectiveCurriculumSubjectIds: [],
    }), semester, 200],
    ['template metadata', () => studentService.getImportTemplateMetadata(), metadata, 200],
    ['job list', () => studentService.listImportJobs(), [job], 200],
    ['empty job list', () => studentService.listImportJobs(), [], 200],
    ['job detail', () => studentService.getImportJob(5), job, 200],
    ['preview', () => studentService.previewBulkImport(new File(['sample'], 'sample.csv')), job, 201],
    ['confirmation', () => studentService.confirmBulkImport(5, confirm), job, 200],
    ['resume', () => studentService.resumeBulkImport(5, confirm), job, 200],
    ['individual promotion', () => studentService.promoteIndividual(7, {
      targetAcademicYearId: 3, expectedCurrentSemester: 1, expectedEnrollmentVersion: 0,
    }), { enrollment, previousSemester: semester, newSemester: semester }, 200],
    ['promotion preview', () => studentService.previewBulkPromotion(promotionScope), {
      ...promotionScope, toSemesterNumber: 2, totalEvaluated: 0, eligibleCount: 0,
      ineligibleCount: 0, candidates: [],
    }, 200],
    ['promotion execution', () => studentService.executeBulkPromotion({ ...promotionScope, items: [] }), {
      totalRequested: 0, succeededCount: 0, skippedCount: 0, failedCount: 0, results: [],
    }, 200],
    ['lifecycle summary', () => studentService.getLifecycleSummary(), summary, 200],
    ['lifecycle page', () => studentService.listLifecycleRecords({ page: 1 }), {
      ...page, content: [{
        enrollmentId: 7, studentId: 6, batchId: 1, fullName: 'Fictional Student',
        lifecycleStatus: 'ACTIVE', enrollmentVersion: 0, allowedTransitions: [],
      }],
    }, 200],
    ['empty lifecycle page', () => studentService.listLifecycleRecords({ page: 1 }), page, 200],
    ['transition', () => studentService.transitionLifecycle(7, {
      targetStatus: 'ACTIVE', expectedEnrollmentVersion: 0,
    }), enrollment, 200],
    ['transfer', () => studentService.transferSection(7, {
      targetSectionId: null, reason: 'Test', expectedEnrollmentVersion: 0,
    }), enrollment, 200],
  ] as const)('returns the bare %s response', async (_name, request, body, status) => {
    respondWith(body, status);
    expect(await request()).toEqual(body);
  });

  it('keeps pagination and sends only nonempty filters', async () => {
    const adapter = respondWith(page);
    await studentService.listLifecycleRecords({ page: 1, size: 10, search: '   ', courseId: 2, batchId: '' });
    expect(adapter).toHaveBeenCalledWith(expect.objectContaining({
      url: '/college/lifecycle/records', params: { page: 1, size: 10, courseId: 2 },
    }));
  });

  it('keeps the envelope for existing Student endpoints', async () => {
    const wrapped = { success: true, data: { id: 6 } };
    respondWith(wrapped);
    const requests = [
      studentService.getSummary(),
      studentService.listStudents(),
      studentService.getProfile(6),
      studentService.updateProfile(6, { fullName: 'Test', expectedVersion: 0 }),
      studentService.correctHallTicket(7, { hallTicketNumber: '001A', reason: 'Test', expectedVersion: 0 }),
      studentService.uploadDocument(6, 'OTHER', new File(['test'], 'sample.pdf')),
    ];
    expect(await Promise.all(requests)).toEqual(requests.map(() => wrapped.data));
  });

  it('reads Student preview from the authorized binary endpoint with cancellation', async () => {
    const content = new Blob(['%PDF-1.7'], { type: 'application/pdf' });
    const adapter = respondWith(content);
    const { signal } = new AbortController();
    await expect(studentService.fetchDocument(6, 9, signal)).resolves.toBe(content);
    expect(adapter).toHaveBeenCalledWith(expect.objectContaining({
      url: '/college/students/6/documents/9/download', responseType: 'blob', signal,
    }));
  });

  it('retains direct authenticated download and export URLs', async () => {
    const urls = [
      studentService.getDocumentDownloadUrl(6, 9),
      studentService.getImportTemplateDownloadUrl('XLSX'),
      studentService.getImportReportDownloadUrl(5, 'CSV'),
    ];
    expect(urls).toEqual([
      '/api/v1/college/students/6/documents/9/download',
      '/api/v1/college/students/imports/template?format=XLSX',
      '/api/v1/college/students/imports/5/report?format=CSV',
    ]);
    const blob = new Blob(['fixture'], { type: 'application/octet-stream' });
    respondWith(blob);
    for (const url of urls) {
      expect((await apiClient.get<Blob>(url, { responseType: 'blob' })).data).toBe(blob);
    }
  });

  it.each([
    [undefined, () => studentService.submitRegistration(registrationRequest), 'student registration'],
    [{ student: { id: 6 }, enrollment: { ...enrollment, studentId: 9 } },
      () => studentService.submitRegistration(registrationRequest), 'enrollment.studentId'],
    [{ data: allocation }, () => studentService.previewSemesterAllocation(1, 1), 'batchId'],
    [{ ...job, validRows: undefined }, () => studentService.getImportJob(5), 'validRows'],
    [{ ...page, content: undefined }, () => studentService.listLifecycleRecords(), 'content'],
  ] as const)('rejects a malformed 2xx body (%#)', async (body, request, field) => {
    respondWith(body);
    await expect(request()).rejects.toBeInstanceOf(StudentResponseContractError);
    await expect(request()).rejects.toThrow(field);
  });

  it.each([
    [400, 'IMPORT_REQUIRED_HEADERS_MISSING', 'Missing required columns: Full Name *.',
      () => studentService.previewBulkImport(new File(['Candidate Name'], 'sample.csv'))],
    [409, 'HALL_TICKET_ALREADY_EXISTS', 'Hall Ticket Number is already assigned.',
      () => studentService.submitRegistration(registrationRequest)],
  ] as const)('preserves a genuine %s response', async (status, errorCode, message, request) => {
    const adapter = respondWith({ errorCode, message }, status);
    await expect(request()).rejects.toMatchObject({ status, errorCode, message });
    expect(adapter).toHaveBeenCalledTimes(1);
  });
});
