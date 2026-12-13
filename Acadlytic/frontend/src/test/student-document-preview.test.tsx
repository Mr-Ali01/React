import { Blob as BinaryBlob } from 'node:buffer';
import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { StudentDocumentPreviewModal } from '@/components/students/StudentDocumentPreviewModal';
import { ApiError } from '@/services/api';
import { studentService } from '@/services/studentService';

const { draw, cancel, destroy, getDocument } = vi.hoisted(() => ({
  draw: vi.fn(), cancel: vi.fn(), destroy: vi.fn(), getDocument: vi.fn(),
}));

vi.mock('pdfjs-dist', () => ({ GlobalWorkerOptions: {}, getDocument }));
vi.mock('@/services/studentService', () => ({
  studentService: {
    fetchDocument: vi.fn(),
    getDocumentDownloadUrl: (studentId: number, id: number) => `/download/${studentId}/${id}`,
  },
}));

const sample = {
  id: 7, studentId: 3, originalFilename: 'record.pdf', mimeType: 'application/pdf',
  documentType: 'ID_PROOF', fileSizeBytes: 10, sha256Checksum: 'test', createdAt: '2026-12-12',
};
const createUrl = vi.fn(() => 'blob:student-preview');
const revokeUrl = vi.fn();
const fetchDocument = vi.mocked(studentService.fetchDocument);

function binary(type: string, bytes: string | number[]) {
  return new Blob([typeof bytes === 'string' ? bytes : new Uint8Array(bytes)], { type });
}

describe('Student document preview', () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.stubGlobal('Blob', BinaryBlob);
    vi.stubGlobal('URL', Object.assign(class extends URL {}, {
      createObjectURL: createUrl.mockReturnValue('blob:student-preview'), revokeObjectURL: revokeUrl,
    }));
    destroy.mockResolvedValue(undefined);
  });

  afterEach(() => {
    cleanup();
    vi.unstubAllGlobals();
  });

  it('loads an authenticated PDF, renders a page through the PDF display API, and cleans up', async () => {
    fetchDocument.mockResolvedValue(binary('application/pdf', '%PDF-1.7'));
    draw.mockReturnValue({ promise: Promise.resolve(), cancel });
    getDocument.mockReturnValue({
      destroy,
      promise: Promise.resolve({ numPages: 2, getPage: async () => ({
        getViewport: () => ({ width: 700, height: 1000 }), render: draw,
      }) }),
    });
    const { unmount } = render(<StudentDocumentPreviewModal document={sample} onClose={() => {}} />);
    expect(screen.getByRole('status')).toHaveTextContent(/loading document/i);
    await waitFor(() => expect(screen.getByLabelText('PDF page 1 of 2')).not.toHaveClass('hidden'));
    expect(fetchDocument).toHaveBeenCalledWith(3, 7, expect.any(AbortSignal));
    expect(screen.getByRole('link', { name: 'Download' })).toHaveAttribute('href', '/download/3/7');
    expect(draw).toHaveBeenCalledWith(expect.objectContaining({ annotationMode: 0 }));
    expect(createUrl).not.toHaveBeenCalled();
    const next = screen.getByRole('button', { name: 'Next page' });
    await waitFor(() => expect(next).toBeEnabled());
    fireEvent.click(next);
    await waitFor(() => expect(screen.getByLabelText('PDF page 2 of 2')).not.toHaveClass('hidden'));
    unmount();
    expect(destroy).toHaveBeenCalledTimes(1);
    expect(cancel).toHaveBeenCalled();
  });

  it('keeps the download fallback when PDF parsing or browser rendering is unavailable', async () => {
    fetchDocument.mockResolvedValue(binary('application/pdf', '%PDF-1.7'));
    getDocument.mockReturnValue({ destroy, promise: Promise.reject(new Error('Unsupported PDF')) });
    render(<StudentDocumentPreviewModal document={sample} onClose={() => {}} />);
    expect(await screen.findByRole('alert')).toHaveTextContent(/could not be displayed in your browser/i);
    expect(screen.getByRole('link', { name: 'Download' })).toHaveAttribute('href', '/download/3/7');
  });

  it.each([
    ['image/jpeg', [0xff, 0xd8, 0xff]],
    ['image/png', [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]],
  ] as const)('displays and releases %s object URLs', async (type, bytes) => {
    fetchDocument.mockResolvedValue(binary(type, [...bytes]));
    const { unmount } = render(<StudentDocumentPreviewModal
      document={{ ...sample, mimeType: type, originalFilename: 'record image' }} onClose={() => {}} />);
    const image = await screen.findByRole('img', { name: 'record image' });
    expect(image).toHaveAttribute('src', 'blob:student-preview');
    fireEvent.load(image);
    expect(screen.queryByRole('status')).toBeNull();
    unmount();
    expect(revokeUrl).toHaveBeenCalledTimes(1);
    expect(revokeUrl).toHaveBeenCalledWith('blob:student-preview');
  });

  it.each([
    [401, /not authorized/i], [403, /not authorized/i], [404, /removed/i], [500, /unable to retrieve/i],
  ])('shows an actionable error for HTTP %i', async (status, message) => {
    fetchDocument.mockRejectedValue(new ApiError('binary request failed', { status }));
    render(<StudentDocumentPreviewModal document={sample} onClose={() => {}} />);
    expect(await screen.findByRole('alert')).toHaveTextContent(message);
    expect(createUrl).not.toHaveBeenCalled();
  });

  it('rejects unsupported metadata and supported MIME containing HTML bytes', async () => {
    fetchDocument.mockResolvedValue(binary('application/pdf', '<html>'));
    const { rerender } = render(<StudentDocumentPreviewModal document={{ ...sample, mimeType: 'image/svg+xml' }} onClose={() => {}} />);
    expect(screen.getByRole('alert')).toHaveTextContent(/format does not support preview/i);
    expect(fetchDocument).not.toHaveBeenCalled();
    rerender(<StudentDocumentPreviewModal document={sample} onClose={() => {}} />);
    expect(await screen.findByRole('alert')).toHaveTextContent(/does not match its file format/i);
    expect(getDocument).not.toHaveBeenCalled();
  });

  it('aborts obsolete requests when switching and closing and ignores late responses', async () => {
    let resolveOld!: (value: Blob) => void;
    fetchDocument.mockImplementationOnce(() => new Promise(resolve => { resolveOld = resolve; }));
    fetchDocument.mockImplementationOnce(() => new Promise(() => {}));
    const { rerender, unmount } = render(<StudentDocumentPreviewModal document={sample} onClose={() => {}} />);
    const oldSignal = fetchDocument.mock.calls[0][2];
    rerender(<StudentDocumentPreviewModal document={{ ...sample, id: 8 }} onClose={() => {}} />);
    expect(oldSignal.aborted).toBe(true);
    await act(async () => { resolveOld(binary('application/pdf', '%PDF-1.7')); });
    expect(screen.getByRole('status')).toHaveTextContent(/loading document/i);
    expect(getDocument).not.toHaveBeenCalled();
    const newSignal = fetchDocument.mock.calls[1][2];
    unmount();
    expect(newSignal.aborted).toBe(true);
  });
});
