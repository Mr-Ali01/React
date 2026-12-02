import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  Calendar,
  CheckCircle2,
  Download,
  ExternalLink,
  Eye,
  FileText,
  History,
  Info,
  Lock,
  RefreshCw,
  RotateCcw,
  User,
  X,
  XCircle,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Textarea } from '@/components/ui/Textarea';
import { Alert } from '@/components/ui/Alert';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import { DocumentStatusBadge } from './DocumentStatusBadge';
import {
  formatBytes,
  MANDATORY_DOCUMENT_CATEGORIES,
  REVIEW_DOCUMENT_CATEGORY_LABELS,
} from './ReviewDocumentListCard';
import type { StructuredCorrectionDraftItem } from './StructuredCorrectionBuilder';
import {
  useDocumentReviewHistory,
  useRecordDocumentDecision,
} from '@/hooks/useCollegeReview';
import { reviewService } from '@/services/reviewService';
import { isApiError } from '@/services/api';
import type {
  CollegeApprovalStatus,
  DocumentResponse,
  DocumentReviewDecisionResponse,
  DocumentReviewHistoryItemResponse,
  DocumentVerificationStatus,
} from '@/types';

interface DocumentPreviewReviewModalProps {
  isOpen: boolean;
  onClose: () => void;
  collegeId: number;
  document: DocumentResponse | null;
  collegeApprovalStatus?: CollegeApprovalStatus;
  totalDocuments?: number;
  reviewedDocumentsCount?: number;
  onDecisionSuccess?: (response: DocumentReviewDecisionResponse) => void;
  onStaleConflict?: () => void;
  onPrepareReplacement?: (item: StructuredCorrectionDraftItem) => void;
}

const ISSUE_REASON_OPTIONS = [
  {
    id: 'unreadable',
    label: 'Unreadable scan / poor quality',
    text: 'Unreadable scan or poor image quality. Please upload a clear, high-resolution copy.',
  },
  {
    id: 'wrong-type',
    label: 'Wrong document type',
    text: 'Wrong document type uploaded for this category. Please upload the correct document.',
  },
  {
    id: 'missing-seal',
    label: 'Missing seal / signature',
    text: 'Missing official seal, stamp, or authorized signature on the document.',
  },
  {
    id: 'expired',
    label: 'Expired or incomplete evidence',
    text: 'Document appears expired or incomplete. Please provide a valid, complete document.',
  },
];

export const DocumentPreviewReviewModal: React.FC<
  DocumentPreviewReviewModalProps
> = ({
  isOpen,
  onClose,
  collegeId,
  document,
  collegeApprovalStatus = 'PENDING',
  totalDocuments = 0,
  reviewedDocumentsCount = 0,
  onDecisionSuccess,
  onStaleConflict,
  onPrepareReplacement,
}) => {
  const isCollegeIdValid = typeof collegeId === 'number' && collegeId > 0;
  const isDocValid = document !== null;

  // Authoritative document version safety: version 0 is strictly valid
  const hasValidVersion =
    document !== null &&
    typeof document.version === 'number' &&
    Number.isSafeInteger(document.version) &&
    document.version >= 0;

  const isLifecycleFrozen = collegeApprovalStatus !== 'PENDING';

  // Preview state
  const [previewState, setPreviewState] = useState<
    'idle' | 'loading' | 'success' | 'unsupported' | 'error'
  >('idle');
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [previewContentType, setPreviewContentType] = useState<string | null>(
    null
  );
  const [previewError, setPreviewError] = useState<string | null>(null);
  const [zoom, setZoom] = useState(100);
  const previewUrlRef = useRef<string | null>(null);

  // Header Tab: 'preview' | 'history'
  const [activeTab, setActiveTab] = useState<'preview' | 'history'>('preview');

  // Decision UI state (Document Only: ACCEPT | REJECT; REQUEST_REPLACEMENT requires B4)
  const [selectedAction, setSelectedAction] = useState<
    'ACCEPT' | 'REQUEST_REPLACEMENT' | 'REJECT' | null
  >(null);
  const [selectedIssueIds, setSelectedIssueIds] = useState<string[]>([]);
  const [rejectionReason, setRejectionReason] = useState('');
  const [notes, setNotes] = useState('');
  const [rejectionValidation, setRejectionValidation] = useState<string | null>(
    null
  );
  const [serverError, setServerError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  // Local document state tracking after decision confirmation
  const [localStatus, setLocalStatus] =
    useState<DocumentVerificationStatus | null>(null);
  const [effectiveVersion, setEffectiveVersion] = useState<number | null>(null);

  const handlePrepareReplacementClick = () => {
    if (!document || !onPrepareReplacement) return;
    const trimmedReason = rejectionReason.trim();
    if (trimmedReason.length < 10) {
      setRejectionValidation(
        'Please provide at least 10 characters explaining why replacement is needed.'
      );
      return;
    }
    setRejectionValidation(null);
    const docLabel =
      REVIEW_DOCUMENT_CATEGORY_LABELS[document.documentCategory] ||
      document.documentCategory;
    const trimmedInstructions = notes.trim();
    const draftItem: StructuredCorrectionDraftItem = {
      targetType: 'DOCUMENT_ISSUE',
      targetDocumentId: document.id,
      targetDocumentCategory: document.documentCategory,
      reason: trimmedReason,
      instructions:
        trimmedInstructions ||
        `Please upload a clear, valid replacement for ${docLabel}.`,
      clarificationAllowed: false,
    };
    onClose();
    onPrepareReplacement(draftItem);
  };
  const [isDownloading, setIsDownloading] = useState(false);
  const [downloadError, setDownloadError] = useState<string | null>(null);

  const { mutateAsync: recordDecision, isPending: isSubmittingDecision } =
    useRecordDocumentDecision(isCollegeIdValid ? collegeId : 0);

  // History query (enabled when History tab is active)
  const {
    data: historyItems = [],
    isLoading: isLoadingHistory,
    error: historyError,
    refetch: refetchHistory,
  } = useDocumentReviewHistory(
    isCollegeIdValid ? collegeId : 0,
    document?.id ?? 0,
    isOpen && isDocValid && activeTab === 'history'
  );

  // Lock background page scroll and support Escape key while open (blocked during submission)
  const handleKeyDown = useCallback(
    (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !isSubmittingDecision) {
        onClose();
      }
    },
    [onClose, isSubmittingDecision]
  );

  useEffect(() => {
    if (isOpen) {
      window.document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    } else {
      window.document.body.style.overflow = 'unset';
    }
    return () => {
      window.document.body.style.overflow = 'unset';
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, handleKeyDown]);

  // Preview Blob retrieval and lifecycle cleanup
  useEffect(() => {
    if (previewUrlRef.current) {
      window.URL.revokeObjectURL(previewUrlRef.current);
      previewUrlRef.current = null;
    }

    if (!isOpen || !document || !isCollegeIdValid) {
      setPreviewState('idle');
      setPreviewUrl(null);
      setPreviewContentType(null);
      setPreviewError(null);
      setZoom(100);
      setSelectedAction(null);
      setSelectedIssueIds([]);
      setRejectionReason('');
      setNotes('');
      setRejectionValidation(null);
      setServerError(null);
      setSuccessMessage(null);
      setLocalStatus(null);
      setEffectiveVersion(null);
      setActiveTab('preview');
      return;
    }

    setLocalStatus(document.verificationStatus ?? null);
    setEffectiveVersion(document.version ?? null);
    setSelectedIssueIds([]);
    setSelectedAction(
      document.verificationStatus === 'ACCEPTED'
        ? 'ACCEPT'
        : document.verificationStatus === 'REJECTED'
        ? 'REJECT'
        : null
    );
    setZoom(100);
    setPreviewState('loading');
    setPreviewError(null);
    setServerError(null);
    setSuccessMessage(null);

    let isCancelled = false;

    reviewService
      .getDocumentPreviewBlob(collegeId, document.id)
      .then(({ blob, contentType }) => {
        if (isCancelled) return;
        const objectUrl = window.URL.createObjectURL(blob);
        previewUrlRef.current = objectUrl;
        setPreviewUrl(objectUrl);
        setPreviewContentType(contentType);

        const isPdf =
          contentType.includes('pdf') ||
          document.mimeType?.includes('pdf') ||
          document.originalFilename.toLowerCase().endsWith('.pdf');
        const isImage =
          contentType.startsWith('image/') ||
          document.mimeType?.startsWith('image/') ||
          /\.(jpg|jpeg|png|webp|gif|svg)$/i.test(document.originalFilename);

        if (isPdf || isImage) {
          setPreviewState('success');
        } else {
          setPreviewState('unsupported');
        }
      })
      .catch((err: unknown) => {
        if (isCancelled) return;
        setPreviewState('error');
        setPreviewError(
          isApiError(err)
            ? err.message
            : err instanceof Error
            ? err.message
            : 'Unable to load document preview stream from server.'
        );
      });

    return () => {
      isCancelled = true;
      if (previewUrlRef.current) {
        window.URL.revokeObjectURL(previewUrlRef.current);
        previewUrlRef.current = null;
      }
    };
  }, [isOpen, document?.id, collegeId]);

  useEffect(() => {
    return () => {
      if (previewUrlRef.current) {
        window.URL.revokeObjectURL(previewUrlRef.current);
        previewUrlRef.current = null;
      }
    };
  }, []);

  if (!isOpen || !document) return null;

  const currentStatus = localStatus || document.verificationStatus;
  const isDocRejected = currentStatus === 'REJECTED';
  const isMandatory = MANDATORY_DOCUMENT_CATEGORIES.includes(
    document.documentCategory
  );
  const categoryLabel =
    REVIEW_DOCUMENT_CATEGORY_LABELS[document.documentCategory] ||
    document.documentCategory;

  const isPdf =
    previewContentType?.includes('pdf') ||
    document.mimeType?.includes('pdf') ||
    document.originalFilename.toLowerCase().endsWith('.pdf');
  const isImage =
    previewContentType?.startsWith('image/') ||
    document.mimeType?.startsWith('image/') ||
    /\.(jpg|jpeg|png|webp|gif|svg)$/i.test(document.originalFilename);

  const progressPercent =
    totalDocuments > 0
      ? Math.round((reviewedDocumentsCount / totalDocuments) * 100)
      : 0;

  const handleDownload = async () => {
    if (!isCollegeIdValid) return;
    try {
      setIsDownloading(true);
      setDownloadError(null);
      await reviewService.downloadReviewDocument(
        collegeId,
        document.id,
        document.originalFilename
      );
    } catch {
      setDownloadError(
        `Failed to download ${document.originalFilename}. Please try again.`
      );
    } finally {
      setIsDownloading(false);
    }
  };

  const handleSaveDecision = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedAction) return;

    const activeVersion = effectiveVersion ?? document.version;
    if (!isCollegeIdValid || !hasValidVersion || activeVersion == null) {
      setServerError(
        'Cannot record decision: authoritative document version is missing or invalid.'
      );
      return;
    }

    if (selectedAction === 'ACCEPT') {
      try {
        setServerError(null);
        setRejectionValidation(null);
        setSuccessMessage(null);

        const result = await recordDecision({
          documentId: document.id,
          request: {
            action: 'ACCEPT',
            expectedDocumentVersion: activeVersion,
          },
        });

        setLocalStatus('ACCEPTED');
        setEffectiveVersion(result.version ?? activeVersion + 1);
        setSelectedAction(null);
        setSuccessMessage(
          `Document "${document.originalFilename}" accepted successfully.`
        );
        if (onDecisionSuccess) onDecisionSuccess(result);
      } catch (err: unknown) {
        if (isApiError(err)) {
          if (
            err.errorCode === 'STALE_DOCUMENT_VERSION' ||
            (err.status === 409 &&
              err.errorCode !== 'APPLICATION_NOT_AWAITING_REVIEW')
          ) {
            onClose();
            if (onStaleConflict) onStaleConflict();
            return;
          }
          if (err.errorCode === 'APPLICATION_NOT_AWAITING_REVIEW') {
            setServerError(
              'Document reviews are frozen because this college is no longer awaiting review.'
            );
            return;
          }
          setServerError(
            err.message || `Failed to accept ${document.originalFilename}.`
          );
          return;
        }
        setServerError('An unexpected error occurred while accepting document.');
      }
      return;
    }

    // REJECT validation (10-1000 chars)
    const trimmedReason = rejectionReason.trim();
    if (trimmedReason.length < 10) {
      setRejectionValidation(
        'Rejection reason must be at least 10 characters explaining what corrections are required.'
      );
      return;
    }
    if (trimmedReason.length > 1000) {
      setRejectionValidation(
        'Rejection reason must not exceed 1000 characters.'
      );
      return;
    }
    if (notes.trim().length > 1000) {
      setRejectionValidation(
        'Reviewer notes must not exceed 1000 characters.'
      );
      return;
    }

    try {
      setRejectionValidation(null);
      setServerError(null);
      setSuccessMessage(null);

      const result = await recordDecision({
        documentId: document.id,
        request: {
          action: 'REJECT',
          expectedDocumentVersion: activeVersion,
          rejectionReason: trimmedReason,
          notes: notes.trim() ? notes.trim() : null,
        },
      });

      setLocalStatus('REJECTED');
      setEffectiveVersion(result.version ?? activeVersion + 1);
      setSelectedAction(null);
      setSuccessMessage(
        `Document "${document.originalFilename}" was rejected. Include this in your application correction request when ready.`
      );
      if (onDecisionSuccess) onDecisionSuccess(result);
    } catch (err: unknown) {
      if (isApiError(err)) {
        if (
          err.errorCode === 'STALE_DOCUMENT_VERSION' ||
          (err.status === 409 &&
            err.errorCode !== 'APPLICATION_NOT_AWAITING_REVIEW')
        ) {
          onClose();
          if (onStaleConflict) onStaleConflict();
          return;
        }
        if (err.errorCode === 'APPLICATION_NOT_AWAITING_REVIEW') {
          setServerError(
            'Document reviews are frozen because this college is no longer awaiting review.'
          );
          return;
        }
        setServerError(
          err.message || `Failed to reject ${document.originalFilename}.`
        );
        return;
      }
      setServerError('An unexpected error occurred while rejecting document.');
    }
  };

  const showDecisionFooter =
    activeTab === 'preview' && !isLifecycleFrozen && hasValidVersion;

  return (
    <div
      className="fixed inset-0 z-50 h-dvh w-screen overflow-hidden flex items-center justify-center p-3 sm:p-6"
      role="dialog"
      aria-modal="true"
      aria-label={`Review ${document.originalFilename}`}
    >
      {/* Full-Viewport Backdrop */}
      <div
        className="fixed inset-0 bg-slate-900/60 backdrop-blur-sm transition-opacity"
        aria-hidden="true"
        onClick={() => {
          if (!isSubmittingDecision) onClose();
        }}
      />

      {/* Viewport-Contained Modal Shell */}
      <div className="relative z-10 w-full max-w-6xl max-h-[calc(100dvh-1.5rem)] sm:max-h-[calc(100dvh-3rem)] flex flex-col overflow-hidden rounded-2xl border border-line bg-surface shadow-2xl text-left">
        {/* Sticky Dialog Header */}
        <div className="shrink-0 px-5 sm:px-6 py-4 border-b border-line flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-surface">
          <div className="flex items-start gap-3 min-w-0">
            <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <FileText className="h-5 w-5" />
            </div>
            <div className="min-w-0 space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center px-2 py-0.5 rounded-md text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70">
                  {categoryLabel}
                </span>
                <DocumentStatusBadge status={currentStatus} />
                {hasValidVersion ? (
                  <span className="text-[11px] font-mono font-semibold text-content-secondary bg-subtle px-2 py-0.5 rounded border border-line">
                    v{document.version}
                  </span>
                ) : (
                  <span className="text-[11px] font-bold text-rose-600 dark:text-rose-400 bg-rose-50 dark:bg-rose-950/50 px-2 py-0.5 rounded border border-rose-200 dark:border-rose-800/70">
                    Version Invalid
                  </span>
                )}
              </div>
              <h2
                className="text-sm sm:text-base font-bold text-content-primary truncate max-w-xl"
                title={document.originalFilename}
              >
                {document.originalFilename}
              </h2>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 shrink-0">
            {/* Preview / History Tabs */}
            <div
              role="tablist"
              aria-label="Document workspace view"
              className="inline-flex p-0.5 rounded-lg bg-subtle border border-line text-xs font-semibold"
            >
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === 'preview'}
                onClick={() => setActiveTab('preview')}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md transition-colors ${
                  activeTab === 'preview'
                    ? 'bg-surface text-primary shadow-xs'
                    : 'text-content-secondary hover:text-content-primary'
                }`}
              >
                <Eye className="h-3.5 w-3.5" />
                <span>Preview</span>
              </button>
              <button
                type="button"
                role="tab"
                aria-selected={activeTab === 'history'}
                onClick={() => setActiveTab('history')}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-md transition-colors ${
                  activeTab === 'history'
                    ? 'bg-surface text-primary shadow-xs'
                    : 'text-content-secondary hover:text-content-primary'
                }`}
              >
                <History className="h-3.5 w-3.5" />
                <span>History</span>
              </button>
            </div>

            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={handleDownload}
              disabled={isDownloading}
              isLoading={isDownloading}
              className="h-8 px-3 text-xs"
            >
              <Download className="h-3.5 w-3.5 mr-1.5" />
              Download
            </Button>

            <button
              type="button"
              onClick={onClose}
              aria-label="Close document review"
              className="h-8 w-8 rounded-lg border border-line bg-surface text-content-secondary hover:text-content-primary hover:bg-subtle flex items-center justify-center transition-colors"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        </div>

        {/* Internally Scrollable Workspace Body */}
        <div className="flex-1 min-h-0 overflow-y-auto px-5 sm:px-6 py-4 space-y-4">
          {downloadError && (
            <Alert variant="error" title="Download Failed" className="text-xs">
              {downloadError}
            </Alert>
          )}

          {activeTab === 'preview' ? (
            <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
              {/* Left Panel — 6-Column Secure Document Preview */}
              <div className="lg:col-span-6 flex flex-col rounded-2xl border border-line bg-subtle/40 overflow-hidden min-w-0">
                <div className="px-4 py-2.5 border-b border-line bg-surface/80 flex flex-wrap items-center justify-between gap-2 text-xs">
                  <span className="font-medium text-content-secondary">
                    {isPdf ? 'PDF Document' : isImage ? 'Image Document' : 'File'} ·{' '}
                    {formatBytes(document.fileSizeBytes)}
                  </span>

                  <div className="flex items-center gap-1.5">
                    {isImage && previewState === 'success' && (
                      <>
                        <button
                          type="button"
                          onClick={() => setZoom((z) => Math.max(50, z - 25))}
                          className="p-1.5 rounded-md border border-line bg-surface text-content-secondary hover:text-content-primary"
                          title="Zoom out"
                          aria-label="Zoom out"
                        >
                          <ZoomOut className="h-3.5 w-3.5" />
                        </button>
                        <span className="px-2 font-mono font-semibold text-content-primary min-w-[48px] text-center">
                          {zoom}%
                        </span>
                        <button
                          type="button"
                          onClick={() => setZoom((z) => Math.min(200, z + 25))}
                          className="p-1.5 rounded-md border border-line bg-surface text-content-secondary hover:text-content-primary"
                          title="Zoom in"
                          aria-label="Zoom in"
                        >
                          <ZoomIn className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setZoom(100)}
                          className="p-1.5 rounded-md border border-line bg-surface text-content-secondary hover:text-content-primary"
                          title="Reset zoom"
                          aria-label="Reset zoom"
                        >
                          <RotateCcw className="h-3.5 w-3.5" />
                        </button>
                      </>
                    )}

                    {previewUrl && previewState === 'success' && (
                      <a
                        href={previewUrl}
                        target="_blank"
                        rel="noreferrer noopener"
                        className="p-1.5 rounded-md border border-line bg-surface text-content-secondary hover:text-primary"
                        title="Open preview in new tab"
                        aria-label="Open preview in new tab"
                      >
                        <ExternalLink className="h-3.5 w-3.5" />
                      </a>
                    )}
                  </div>
                </div>

                <div className="p-3 h-[320px] sm:h-[400px] lg:h-[52vh] min-h-[280px] flex items-center justify-center overflow-auto">
                  {previewState === 'loading' && (
                    <div className="flex flex-col items-center justify-center gap-2.5">
                      <LoadingSpinner size="lg" />
                      <p className="text-xs text-content-secondary font-medium">
                        Loading secure document preview...
                      </p>
                    </div>
                  )}

                  {previewState === 'error' && (
                    <div className="text-center max-w-sm space-y-3">
                      <AlertCircle className="h-8 w-8 text-rose-500 mx-auto" />
                      <p className="text-xs text-content-secondary">
                        {previewError || 'Unable to load preview.'}
                      </p>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={handleDownload}
                      >
                        <Download className="h-3.5 w-3.5 mr-1.5" />
                        Download Document
                      </Button>
                    </div>
                  )}

                  {previewState === 'unsupported' && (
                    <div className="text-center max-w-sm space-y-3">
                      <FileText className="h-8 w-8 text-content-secondary mx-auto" />
                      <p className="text-xs text-content-secondary">
                        Inline preview is not supported for this file format. Download the file to inspect it.
                      </p>
                      <Button
                        type="button"
                        variant="outline"
                        size="sm"
                        onClick={handleDownload}
                      >
                        <Download className="h-3.5 w-3.5 mr-1.5" />
                        Download Document
                      </Button>
                    </div>
                  )}

                  {previewState === 'success' && previewUrl && isPdf && (
                    <iframe
                      src={previewUrl}
                      title={document.originalFilename}
                      className="w-full h-full rounded-lg border border-line bg-white"
                    />
                  )}

                  {previewState === 'success' && previewUrl && isImage && (
                    <img
                      src={previewUrl}
                      alt={document.originalFilename}
                      style={{
                        width: zoom === 100 ? 'auto' : `${zoom}%`,
                        maxWidth: zoom > 100 ? 'none' : '100%',
                        maxHeight: zoom > 100 ? 'none' : '100%',
                      }}
                      className="object-contain rounded-lg transition-all"
                    />
                  )}
                </div>
              </div>

              {/* Right Panel — 6-Column Review Workspace */}
              <div className="lg:col-span-6 space-y-4 min-w-0">
                {/* Document Review Progress */}
                {totalDocuments > 0 && (
                  <div className="rounded-xl border border-line bg-subtle/40 p-3.5 space-y-2">
                    <div className="flex items-center justify-between text-xs gap-2">
                      <span className="font-semibold text-content-primary">
                        Document Review Progress
                      </span>
                      <span className="text-content-secondary font-medium">
                        {reviewedDocumentsCount} of {totalDocuments} documents reviewed
                      </span>
                    </div>
                    <div className="h-2 w-full rounded-full bg-subtle overflow-hidden">
                      <div
                        className="h-full rounded-full bg-primary transition-all duration-300"
                        style={{ width: `${progressPercent}%` }}
                      />
                    </div>
                  </div>
                )}

                {/* Document Details */}
                <div className="rounded-xl border border-line bg-surface p-4 space-y-2.5 text-xs">
                  <h3 className="text-sm font-semibold text-content-primary pb-2 border-b border-line">
                    Document Details
                  </h3>
                  <dl className="space-y-2">
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Category</dt>
                      <dd className="font-medium text-content-primary text-right">
                        {categoryLabel}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Requirement</dt>
                      <dd>
                        <span
                          className={`inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold border ${
                            isMandatory
                              ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                              : 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                          }`}
                        >
                          {isMandatory ? 'Mandatory' : 'Additional'}
                        </span>
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Uploaded At</dt>
                      <dd className="font-medium text-content-primary">
                        {new Date(document.createdAt).toLocaleString()}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">File Size</dt>
                      <dd className="font-medium text-content-primary">
                        {formatBytes(document.fileSizeBytes)}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Checksum / Version</dt>
                      <dd className="font-mono text-[11px] text-content-primary">
                        {document.sha256Checksum
                          ? `${document.sha256Checksum.slice(0, 8)}...${document.sha256Checksum.slice(-6)}`
                          : '—'}{' '}
                        | v{document.version ?? 0}
                      </dd>
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <dt className="text-content-secondary">Verification Status</dt>
                      <dd>
                        <DocumentStatusBadge status={currentStatus} />
                      </dd>
                    </div>
                  </dl>

                  {isDocRejected && document.rejectionReason && (
                    <div className="mt-2 rounded-lg border border-rose-200 dark:border-rose-800/60 bg-rose-50/75 dark:bg-rose-950/35 p-2.5 text-rose-900 dark:text-rose-200">
                      <p className="font-semibold text-[11px] uppercase tracking-wide mb-0.5">
                        Recorded Rejection Reason
                      </p>
                      <p className="text-xs whitespace-pre-wrap">
                        {document.rejectionReason}
                      </p>
                    </div>
                  )}
                </div>

                {/* Review & Issue Form (Document Only) */}
                <form
                  id="b3-document-review-form"
                  onSubmit={handleSaveDecision}
                  className="rounded-xl border border-line bg-surface p-4 space-y-3.5"
                >
                  <div className="flex items-center gap-2">
                    <CheckCircle2 className="h-4 w-4 text-primary shrink-0" />
                    <div>
                      <h3 className="text-sm font-semibold text-content-primary">
                        Review &amp; Issue
                      </h3>
                      <p className="text-[11px] text-content-secondary">
                        Review Action (Document Only) — separate from final application decision.
                      </p>
                    </div>
                  </div>

                  {successMessage && (
                    <Alert variant="success" title="Decision Recorded" className="text-xs">
                      {successMessage}
                    </Alert>
                  )}

                  {serverError && (
                    <Alert variant="error" title="Decision Failed" className="text-xs">
                      {serverError}
                    </Alert>
                  )}

                  {isLifecycleFrozen ? (
                    <div className="rounded-xl border border-amber-200 dark:border-amber-800/60 bg-amber-50/75 dark:bg-amber-950/30 p-3 flex items-start gap-2.5 text-xs text-amber-900 dark:text-amber-200">
                      <Lock className="h-4 w-4 shrink-0 mt-0.5" />
                      <span>
                        Document reviews are frozen because this application is {collegeApprovalStatus}.
                      </span>
                    </div>
                  ) : !hasValidVersion ? (
                    <div className="rounded-xl border border-rose-200 dark:border-rose-800/60 bg-rose-50 dark:bg-rose-950/30 p-3 flex items-start gap-2.5 text-xs text-rose-900 dark:text-rose-200">
                      <AlertCircle className="h-4 w-4 shrink-0 mt-0.5" />
                      <span>
                        Authoritative document version is unavailable. Decisions are locked.
                      </span>
                    </div>
                  ) : (
                    <>
                      {/* 3 Equal-Width Semantic Action Cards */}
                      <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
                        <button
                          type="button"
                          onClick={() => {
                            setSelectedAction('ACCEPT');
                            setRejectionValidation(null);
                          }}
                          className={`text-left rounded-xl border p-3 transition-all ${
                            selectedAction === 'ACCEPT'
                              ? 'border-emerald-500 bg-emerald-50/85 dark:bg-emerald-950/45 ring-2 ring-emerald-500/20'
                              : 'border-line bg-surface hover:bg-subtle/60'
                          }`}
                        >
                          <div className="flex items-center gap-1.5 text-xs font-semibold text-emerald-700 dark:text-emerald-300">
                            <CheckCircle2 className="h-4 w-4 shrink-0" />
                            <span>Accept Document</span>
                          </div>
                          <p className="text-[11px] text-content-secondary mt-1 leading-snug">
                            Document is valid and satisfies the requirement.
                          </p>
                        </button>

                        <button
                          type="button"
                          onClick={() => {
                            setSelectedAction('REQUEST_REPLACEMENT');
                            setRejectionValidation(null);
                          }}
                          className={`text-left rounded-xl border p-3 transition-all ${
                            selectedAction === 'REQUEST_REPLACEMENT'
                              ? 'border-amber-500 bg-amber-50/85 dark:bg-amber-950/45 ring-2 ring-amber-500/20'
                              : 'border-line bg-surface hover:bg-subtle/60'
                          }`}
                        >
                          <div className="flex items-center gap-1.5 text-xs font-semibold text-amber-700 dark:text-amber-300">
                            <AlertTriangle className="h-4 w-4 shrink-0" />
                            <span>Request Replacement</span>
                          </div>
                          <p className="text-[11px] text-content-secondary mt-1 leading-snug">
                            Prepare a corrected or clearer version request.
                          </p>
                        </button>

                        <button
                          type="button"
                          onClick={() => setSelectedAction('REJECT')}
                          className={`text-left rounded-xl border p-3 transition-all ${
                            selectedAction === 'REJECT'
                              ? 'border-rose-500 bg-rose-50/85 dark:bg-rose-950/45 ring-2 ring-rose-500/20'
                              : 'border-line bg-surface hover:bg-subtle/60'
                          }`}
                        >
                          <div className="flex items-center gap-1.5 text-xs font-semibold text-rose-700 dark:text-rose-300">
                            <XCircle className="h-4 w-4 shrink-0" />
                            <span>Reject Document</span>
                          </div>
                          <p className="text-[11px] text-content-secondary mt-1 leading-snug">
                            Document is not acceptable for this requirement.
                          </p>
                        </button>
                      </div>

                      {selectedAction === 'REQUEST_REPLACEMENT' && (
                        <div className="space-y-3 pt-1">
                          <div className="rounded-xl border border-amber-200 dark:border-amber-800/60 bg-amber-50/75 dark:bg-amber-950/30 p-3 flex items-start gap-2.5 text-xs text-amber-900 dark:text-amber-200">
                            <Info className="h-4 w-4 shrink-0 mt-0.5 text-amber-600 dark:text-amber-400" />
                            <p className="leading-relaxed text-amber-800 dark:text-amber-300">
                              Clicking <strong>Prepare Correction</strong> adds this document to the Request Corrections modal (B4) without modifying the document or application status yet.
                            </p>
                          </div>

                          <div className="space-y-1.5">
                            <span className="block text-[11px] font-semibold text-content-secondary">
                              Issue Reason (if applicable)
                            </span>
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                              {ISSUE_REASON_OPTIONS.map((opt) => {
                                const checked = selectedIssueIds.includes(opt.id);
                                return (
                                  <label
                                    key={opt.id}
                                    className={`flex items-center gap-2 rounded-lg border px-2.5 py-2 text-[11px] cursor-pointer transition-colors ${
                                      checked
                                        ? 'border-primary bg-blue-50/60 dark:bg-blue-950/40 text-content-primary font-medium'
                                        : 'border-line bg-subtle/30 text-content-secondary hover:text-content-primary'
                                    }`}
                                  >
                                    <input
                                      type="checkbox"
                                      checked={checked}
                                      onChange={() => {
                                        const nextIds = checked
                                          ? selectedIssueIds.filter((id) => id !== opt.id)
                                          : [...selectedIssueIds, opt.id];
                                        setSelectedIssueIds(nextIds);
                                        setRejectionReason((prev) => {
                                          if (checked) {
                                            return prev
                                              .replace(opt.text, '')
                                              .replace(/\s{2,}/g, ' ')
                                              .trim();
                                          }
                                          const trimmed = prev.trim();
                                          return trimmed
                                            ? `${trimmed} ${opt.text}`
                                            : opt.text;
                                        });
                                        if (rejectionValidation) {
                                          setRejectionValidation(null);
                                        }
                                      }}
                                      className="rounded border-line text-primary focus:ring-primary"
                                    />
                                    <span>{opt.label}</span>
                                  </label>
                                );
                              })}
                            </div>
                          </div>

                          <div className="space-y-1">
                            <Textarea
                              label="Replacement Reason (Required, 10–1000 chars)"
                              required
                              rows={3}
                              maxLength={1000}
                              value={rejectionReason}
                              onChange={(e) => {
                                setRejectionReason(e.target.value);
                                if (rejectionValidation) {
                                  setRejectionValidation(null);
                                }
                              }}
                              error={rejectionValidation ?? undefined}
                              placeholder="Explain why a replacement copy is needed..."
                            />
                            <div className="text-right text-[11px] text-content-secondary font-mono">
                              {rejectionReason.length} / 1000
                            </div>
                          </div>

                          <div className="space-y-1">
                            <Textarea
                              label="Replacement Instructions (Optional)"
                              rows={2}
                              maxLength={1000}
                              value={notes}
                              onChange={(e) => setNotes(e.target.value)}
                              placeholder="Specify what the institution should upload instead (e.g., clear high-res PDF with registrar seal)..."
                            />
                            <div className="text-right text-[11px] text-content-secondary font-mono">
                              {notes.length} / 1000
                            </div>
                          </div>
                        </div>
                      )}

                      {selectedAction === 'REJECT' && (
                        <div className="space-y-3 pt-1">
                          <div className="space-y-1.5">
                            <span className="block text-[11px] font-semibold text-content-secondary">
                              Issue Reason (if applicable)
                            </span>
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                              {ISSUE_REASON_OPTIONS.map((opt) => {
                                const checked = selectedIssueIds.includes(opt.id);
                                return (
                                  <label
                                    key={opt.id}
                                    className={`flex items-center gap-2 rounded-lg border px-2.5 py-2 text-[11px] cursor-pointer transition-colors ${
                                      checked
                                        ? 'border-primary bg-blue-50/60 dark:bg-blue-950/40 text-content-primary font-medium'
                                        : 'border-line bg-subtle/30 text-content-secondary hover:text-content-primary'
                                    }`}
                                  >
                                    <input
                                      type="checkbox"
                                      checked={checked}
                                      onChange={() => {
                                        const nextIds = checked
                                          ? selectedIssueIds.filter((id) => id !== opt.id)
                                          : [...selectedIssueIds, opt.id];
                                        setSelectedIssueIds(nextIds);
                                        setRejectionReason((prev) => {
                                          if (checked) {
                                            return prev
                                              .replace(opt.text, '')
                                              .replace(/\s{2,}/g, ' ')
                                              .trim();
                                          }
                                          const trimmed = prev.trim();
                                          return trimmed
                                            ? `${trimmed} ${opt.text}`
                                            : opt.text;
                                        });
                                        if (rejectionValidation) {
                                          setRejectionValidation(null);
                                        }
                                      }}
                                      className="rounded border-line text-primary focus:ring-primary"
                                    />
                                    <span>{opt.label}</span>
                                  </label>
                                );
                              })}
                            </div>
                          </div>

                          <div className="space-y-1">
                            <Textarea
                              label="Rejection Reason (Required, 10–1000 chars)"
                              required
                              rows={3}
                              maxLength={1000}
                              value={rejectionReason}
                              onChange={(e) => {
                                setRejectionReason(e.target.value);
                                if (rejectionValidation) {
                                  setRejectionValidation(null);
                                }
                              }}
                              error={rejectionValidation ?? undefined}
                              placeholder="Explain clearly why this document is rejected and what corrections are required..."
                            />
                            <div className="text-right text-[11px] text-content-secondary font-mono">
                              {rejectionReason.length} / 1000
                            </div>
                          </div>

                          <div className="space-y-1">
                            <Textarea
                              label="Reviewer Notes (Optional, max 1000 chars)"
                              rows={2}
                              maxLength={1000}
                              value={notes}
                              onChange={(e) => setNotes(e.target.value)}
                              placeholder="Add optional internal review notes..."
                            />
                            <div className="text-right text-[11px] text-content-secondary font-mono">
                              {notes.length} / 1000
                            </div>
                          </div>
                        </div>
                      )}
                    </>
                  )}
                </form>
              </div>
            </div>
          ) : (
            /* HISTORY TAB */
            <div className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-line bg-subtle/40 p-4 text-xs">
                <div className="space-y-0.5">
                  <p className="font-semibold text-content-primary">
                    Document Audit Trail &amp; Replacement Lineage
                  </p>
                  <p className="text-content-secondary">
                    Document #{document.id} · Version #{document.version ?? 0}
                    {document.replacesDocumentId != null
                      ? ` · Replaces predecessor #${document.replacesDocumentId}`
                      : ''}
                  </p>
                </div>
                <Button
                  type="button"
                  variant="outline"
                  size="sm"
                  onClick={() => refetchHistory()}
                  disabled={isLoadingHistory}
                  className="text-xs"
                >
                  <RefreshCw className="h-3.5 w-3.5 mr-1.5" />
                  Refresh
                </Button>
              </div>

              {historyError && (
                <Alert variant="error" title="Failed to Load History" className="text-xs">
                  Unable to retrieve the audit trail for this document.
                </Alert>
              )}

              {isLoadingHistory && (
                <div className="py-14 flex flex-col items-center justify-center gap-2">
                  <LoadingSpinner size="md" />
                  <p className="text-xs text-content-secondary">
                    Loading document review history...
                  </p>
                </div>
              )}

              {!isLoadingHistory && !historyError && historyItems.length === 0 && (
                <div className="rounded-xl border border-dashed border-line bg-subtle/30 py-12 px-6 text-center space-y-2">
                  <History className="h-8 w-8 text-content-secondary mx-auto" />
                  <p className="text-sm font-semibold text-content-primary">
                    No Review History Recorded
                  </p>
                  <p className="text-xs text-content-secondary max-w-md mx-auto">
                    This document has not undergone any formal verification decisions yet.
                  </p>
                </div>
              )}

              {!isLoadingHistory && !historyError && historyItems.length > 0 && (
                <div className="space-y-3">
                  {historyItems.map(
                    (item: DocumentReviewHistoryItemResponse, idx: number) => {
                      const isAccepted = item.action === 'ACCEPTED';
                      return (
                        <div
                          key={item.id ?? idx}
                          className={`rounded-xl border p-4 text-xs space-y-2 ${
                            isAccepted
                              ? 'border-emerald-200 dark:border-emerald-800/60 bg-emerald-50/40 dark:bg-emerald-950/25'
                              : 'border-rose-200 dark:border-rose-800/60 bg-rose-50/40 dark:bg-rose-950/25'
                          }`}
                        >
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <span
                              className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold border ${
                                isAccepted
                                  ? 'bg-emerald-100 text-emerald-800 border-emerald-300 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-700'
                                  : 'bg-rose-100 text-rose-800 border-rose-300 dark:bg-rose-950/60 dark:text-rose-300 dark:border-rose-700'
                              }`}
                            >
                              {isAccepted ? (
                                <CheckCircle2 className="h-3.5 w-3.5" />
                              ) : (
                                <XCircle className="h-3.5 w-3.5" />
                              )}
                              {item.action}
                            </span>

                            <span className="inline-flex items-center gap-1 text-content-secondary">
                              <Calendar className="h-3.5 w-3.5" />
                              {new Date(item.reviewedAt).toLocaleString()}
                            </span>
                          </div>

                          <div className="flex items-center gap-1.5 text-content-secondary">
                            <User className="h-3.5 w-3.5" />
                            <span>
                              Reviewed by:{' '}
                              <strong className="text-content-primary font-medium">
                                {item.reviewerEmail ||
                                  (item.reviewerUserId
                                    ? `User #${item.reviewerUserId}`
                                    : 'Super Admin Reviewer')}
                              </strong>
                            </span>
                          </div>

                          {item.rejectionReason && (
                            <div className="rounded-lg border border-rose-200 dark:border-rose-800/60 bg-surface p-2.5 text-rose-900 dark:text-rose-200">
                              <p className="font-semibold text-[11px] uppercase tracking-wide mb-0.5">
                                Rejection Reason
                              </p>
                              <p className="whitespace-pre-wrap">
                                {item.rejectionReason}
                              </p>
                            </div>
                          )}

                          {item.notes && (
                            <div className="rounded-lg border border-line bg-surface p-2.5 text-content-primary">
                              <p className="font-semibold text-[11px] uppercase tracking-wide text-content-secondary mb-0.5">
                                Internal Reviewer Notes
                              </p>
                              <p className="whitespace-pre-wrap">{item.notes}</p>
                            </div>
                          )}
                        </div>
                      );
                    }
                  )}
                </div>
              )}
            </div>
          )}
        </div>

        {/* Dedicated Sticky Action Footer */}
        <div className="shrink-0 px-5 sm:px-6 py-3.5 border-t border-line bg-subtle/40 flex flex-wrap items-center justify-between gap-3">
          <span className="text-xs text-content-secondary">
            {isLifecycleFrozen
              ? `Read-only (${collegeApprovalStatus})`
              : 'Document-level verification only'}
          </span>

          <div className="flex items-center gap-2.5">
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={onClose}
              disabled={isSubmittingDecision}
            >
              {showDecisionFooter ? 'Cancel' : 'Close'}
            </Button>

            {showDecisionFooter &&
              (selectedAction === 'REQUEST_REPLACEMENT' ? (
                <Button
                  type="button"
                  variant="primary"
                  size="sm"
                  onClick={handlePrepareReplacementClick}
                  disabled={!onPrepareReplacement}
                >
                  Prepare Correction
                </Button>
              ) : (
                <Button
                  type="submit"
                  form="b3-document-review-form"
                  variant={selectedAction === 'REJECT' ? 'danger' : 'primary'}
                  size="sm"
                  disabled={!selectedAction || isSubmittingDecision}
                  isLoading={isSubmittingDecision}
                >
                  {selectedAction === 'ACCEPT'
                    ? 'Confirm Accept'
                    : selectedAction === 'REJECT'
                    ? 'Confirm Reject'
                    : 'Save Review'}
                </Button>
              ))}
          </div>
        </div>
      </div>
    </div>
  );
};
