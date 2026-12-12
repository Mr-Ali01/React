import { useEffect, useRef, useState } from 'react';
import type { PDFDocumentLoadingTask, PDFDocumentProxy, RenderTask } from 'pdfjs-dist';
import pdfWorkerUrl from 'pdfjs-dist/build/pdf.worker.min.mjs?url';
import { Alert, Button, Modal } from '@/components/ui';
import { isApiError } from '@/services/api';
import { studentService } from '@/services/studentService';
import type { StudentDocumentResponse } from '@/types/students';

const signatures = {
  'application/pdf': [0x25, 0x50, 0x44, 0x46, 0x2d],
  'image/jpeg': [0xff, 0xd8, 0xff],
  'image/png': [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a],
};

export function canPreviewStudentDocument(mime: string): mime is keyof typeof signatures {
  return Object.prototype.hasOwnProperty.call(signatures, mime);
}

type Preview =
  | { kind: 'loading' }
  | { kind: 'image'; url: string }
  | { kind: 'pdf'; pdf: PDFDocumentProxy }
  | { kind: 'error'; message: string };

const unavailable = 'This document could not be displayed in your browser. Use Download to open it separately.';

function retrievalMessage(error: unknown) {
  if (isApiError(error)) {
    if (error.status === 401 || error.status === 403) return 'You are not authorized to view this document.';
    if (error.status === 404) return 'This document could not be found. It may have been removed.';
  }
  return 'Unable to retrieve the document. Close the preview and try again.';
}

function PdfPages({ pdf }: { pdf: PDFDocumentProxy }) {
  const canvas = useRef<HTMLCanvasElement>(null);
  const [page, setPage] = useState(1);
  const [status, setStatus] = useState<'loading' | 'ready' | 'unavailable'>('loading');

  useEffect(() => {
    let active = true;
    let render: RenderTask | undefined;
    const element = canvas.current;
    setStatus('loading');
    async function draw() {
      const source = await pdf.getPage(page);
      if (!active || !element) return;
      const size = source.getViewport({ scale: 1 });
      const viewport = source.getViewport({ scale: Math.min(1.5, 1600 / Math.max(size.width, size.height)) });
      element.width = Math.ceil(viewport.width);
      element.height = Math.ceil(viewport.height);
      render = source.render({ canvas: element, viewport, annotationMode: 0 });
      await render.promise;
      if (active) setStatus('ready');
    }
    void draw().catch(() => { if (active) setStatus('unavailable'); });
    return () => { active = false; render?.cancel(); };
  }, [pdf, page]);

  return (
    <div className="space-y-3">
      {status === 'loading' && <p role="status">Rendering PDF page…</p>}
      {status === 'unavailable' && <Alert variant="warning">{unavailable}</Alert>}
      <canvas ref={canvas} aria-label={`PDF page ${page} of ${pdf.numPages}`}
        className={status === 'ready' ? 'mx-auto block h-auto max-w-full' : 'hidden'} />
      <div className="flex flex-wrap items-center justify-center gap-3">
        <Button type="button" variant="secondary" disabled={page === 1 || status === 'loading'} onClick={() => setPage(page - 1)}>Previous page</Button>
        <span aria-live="polite">Page {page} of {pdf.numPages}</span>
        <Button type="button" variant="secondary" disabled={page === pdf.numPages || status === 'loading'} onClick={() => setPage(page + 1)}>Next page</Button>
      </div>
    </div>
  );
}

function DocumentPreview({ document: doc }: { document: StudentDocumentResponse }) {
  const [preview, setPreview] = useState<Preview>({ kind: 'loading' });
  const [imageLoaded, setImageLoaded] = useState(false);

  useEffect(() => {
    const request = new AbortController();
    let imageUrl: string | undefined;
    let pdfTask: PDFDocumentLoadingTask | undefined;
    const show = (result: Preview) => {
      if (!request.signal.aborted) setPreview(result);
    };
    async function load() {
      const mime = doc.mimeType;
      if (!canPreviewStudentDocument(mime)) {
        show({ kind: 'error', message: 'This file format does not support preview.' });
        return;
      }
      let content: Blob;
      try {
        content = await studentService.fetchDocument(doc.studentId, doc.id, request.signal);
      } catch (error) {
        show({ kind: 'error', message: retrievalMessage(error) });
        return;
      }
      if (request.signal.aborted) return;
      const signature = signatures[mime];
      if (!(content instanceof Blob) || content.type !== mime ||
          content.size === 0 || content.size > 10 * 1024 * 1024) {
        show({ kind: 'error', message: 'The document response is not a supported preview file.' });
        return;
      }
      const prefix = new Uint8Array(await content.slice(0, signature.length).arrayBuffer());
      if (request.signal.aborted) return;
      if (!signature.every((byte, index) => prefix[index] === byte)) {
        show({ kind: 'error', message: 'The document content does not match its file format.' });
        return;
      }
      if (mime === 'application/pdf') {
        const [{ getDocument, GlobalWorkerOptions }, data] = await Promise.all([
          import('pdfjs-dist'), content.arrayBuffer(),
        ]);
        if (request.signal.aborted) return;
        GlobalWorkerOptions.workerSrc = pdfWorkerUrl;
        pdfTask = getDocument({ data, enableXfa: false, useWasm: false, maxImageSize: 16_000_000 });
        show({ kind: 'pdf', pdf: await pdfTask.promise });
      } else {
        imageUrl = URL.createObjectURL(content);
        show({ kind: 'image', url: imageUrl });
      }
    }
    void load().catch(() => show({ kind: 'error', message: unavailable }));
    return () => {
      request.abort();
      if (imageUrl) URL.revokeObjectURL(imageUrl);
      void pdfTask?.destroy().catch(() => {});
    };
  }, [doc.id, doc.studentId, doc.mimeType]);

  if (preview.kind === 'loading') return <p role="status">Loading document preview…</p>;
  if (preview.kind === 'error') return <Alert variant="warning">{preview.message}</Alert>;
  if (preview.kind === 'pdf') return <PdfPages pdf={preview.pdf} />;
  return (
    <>
      {!imageLoaded && <p role="status">Displaying image…</p>}
      <img src={preview.url} alt={doc.originalFilename}
        className="mx-auto max-h-[65vh] max-w-full object-contain"
        onLoad={() => setImageLoaded(true)}
        onError={() => setPreview({ kind: 'error', message: unavailable })} />
    </>
  );
}

export function StudentDocumentPreviewModal({ document, onClose }: {
  document: StudentDocumentResponse;
  onClose: () => void;
}) {
  return (
    <Modal isOpen onClose={onClose} title="Document Preview" size="xl">
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="break-all font-medium">{document.originalFilename}</p>
          <a className="underline" href={studentService.getDocumentDownloadUrl(document.studentId, document.id)}>Download</a>
        </div>
        <DocumentPreview key={`${document.studentId}:${document.id}:${document.mimeType}`} document={document} />
      </div>
    </Modal>
  );
}
