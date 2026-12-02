import React, { useEffect, useState } from 'react';
import {
  AlertCircle,
  Award,
  Building2,
  CheckCircle2,
  Clock,
  Download,
  Eye,
  FileText,
  HardDrive,
  Info,
  Lock,
  Paperclip,
  RefreshCw,
  Trash2,
  Upload,
  UserCheck,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Modal } from '@/components/ui/Modal';
import { LoadingSpinner } from '@/components/ui/LoadingSpinner';
import {
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { onboardingService } from '@/services/onboardingService';
import { computeDocumentRequirements } from '@/utils/documentRequirements';

export const DOCUMENT_CATEGORY_LABELS: Record<DocumentCategory, string> = {
  UNIVERSITY_AFFILIATION_CERTIFICATE: 'University Affiliation Certificate',
  AUTHORIZED_SIGNATORY_ID: 'Authorized Signatory Identity Proof',
  INSTITUTION_REGISTRATION_PROOF: 'Institution Registration Proof',
  INSTITUTIONAL_AUTHORIZATION_LETTER: 'Institutional Authorization Letter',
  ADDITIONAL_SUPPORTING_DOCUMENT: 'Additional Supporting Document',
};

export function formatBytes(bytes: number, decimals = 2): string {
  if (bytes === 0) return '0 Bytes';
  const k = 1024;
  const dm = decimals < 0 ? 0 : decimals;
  const sizes = ['Bytes', 'KB', 'MB', 'GB'];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(dm))} ${sizes[i]}`;
}

interface CategoryMetadata {
  category: DocumentCategory;
  title: string;
  description: string;
  icon: React.ComponentType<{ className?: string }>;
  isMandatory: boolean;
}

const MANDATORY_CATEGORIES: CategoryMetadata[] = [
  {
    category: 'UNIVERSITY_AFFILIATION_CERTIFICATE',
    title: 'University Affiliation Certificate',
    description:
      'Certificate or official document showing affiliation with a recognized university.',
    icon: FileText,
    isMandatory: true,
  },
  {
    category: 'AUTHORIZED_SIGNATORY_ID',
    title: 'Authorized Signatory Identity Proof',
    description:
      'Government-issued photo identity of the authorized signatory (e.g., Aadhaar, PAN, Passport, etc.).',
    icon: UserCheck,
    isMandatory: true,
  },
];

const CONDITIONAL_CATEGORIES: CategoryMetadata[] = [
  {
    category: 'INSTITUTION_REGISTRATION_PROOF',
    title: 'Institution Registration Proof',
    description:
      'Registration certificate or other legal proof of the institution (if applicable).',
    icon: Building2,
    isMandatory: false,
  },
  {
    category: 'INSTITUTIONAL_AUTHORIZATION_LETTER',
    title: 'Institutional Authorization Letter',
    description:
      'Official authorization letter allowing the representative to act on behalf of the institution (if applicable).',
    icon: Award,
    isMandatory: false,
  },
  {
    category: 'ADDITIONAL_SUPPORTING_DOCUMENT',
    title: 'Additional Supporting Document',
    description:
      'Any other relevant document requested by the reviewer (e.g., compliance, accreditation, or clarification).',
    icon: Paperclip,
    isMandatory: false,
  },
];

interface DocumentManagementSectionProps {
  documents: DocumentResponse[];
  isEditable: boolean;
  isEmailVerified: boolean;
  corrections?: CorrectionRequestDto[];
  onUploadClick: (category?: DocumentCategory) => void;
  onReplaceClick: (doc: DocumentResponse) => void;
  onDeleteClick: (doc: DocumentResponse) => void;
  isDeletingId?: number | null;
}

export const DocumentManagementSection: React.FC<
  DocumentManagementSectionProps
> = ({
  documents,
  isEditable,
  isEmailVerified,
  corrections = [],
  onUploadClick,
  onReplaceClick,
  onDeleteClick,
  isDeletingId,
}) => {
  const [downloadingId, setDownloadingId] = useState<number | null>(null);
  const [previewDoc, setPreviewDoc] = useState<DocumentResponse | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [previewMime, setPreviewMime] = useState<string>('');
  const [isLoadingPreview, setIsLoadingPreview] = useState(false);
  const [previewError, setPreviewError] = useState<string | null>(null);

  const activeCount = documents.length;
  const isLimitReached = activeCount >= 5;
  const canUpload = isEditable && isEmailVerified && !isLimitReached;

  // Cleanup preview blob URL on close/unmount
  useEffect(() => {
    return () => {
      if (previewUrl) {
        window.URL.revokeObjectURL(previewUrl);
      }
    };
  }, [previewUrl]);

  const handleClosePreview = () => {
    if (previewUrl) {
      window.URL.revokeObjectURL(previewUrl);
    }
    setPreviewDoc(null);
    setPreviewUrl(null);
    setPreviewMime('');
    setPreviewError(null);
  };

  const handlePreview = async (doc: DocumentResponse) => {
    setPreviewDoc(doc);
    setIsLoadingPreview(true);
    setPreviewError(null);
    try {
      const { url, mimeType } = await onboardingService.getDocumentPreviewUrl(
        doc.id
      );
      setPreviewUrl(url);
      setPreviewMime(mimeType || doc.mimeType);
    } catch {
      setPreviewError('Unable to load document preview. Please try downloading instead.');
    } finally {
      setIsLoadingPreview(false);
    }
  };

  const handleDownload = async (doc: DocumentResponse) => {
    try {
      setDownloadingId(doc.id);
      await onboardingService.downloadDocument(doc.id, doc.originalFilename);
    } catch {
      // Handled in download service
    } finally {
      setDownloadingId(null);
    }
  };

  // Compute required document completion accurately (UX-BD-13..16)
  const docCorrections = corrections.filter(
    (c) => c.targetType === 'ADDITIONAL_DOCUMENT' || c.targetType === 'DOCUMENT_ISSUE'
  );
  const docReqs = computeDocumentRequirements(documents, corrections);
  const {
    visibleAdditionalCategories,
    satisfiedRequiredCount,
    requiredTotalCount,
    requiredCompletionPercent,
  } = docReqs;
  const visibleConditionalMeta = CONDITIONAL_CATEGORIES.filter((meta) =>
    visibleAdditionalCategories.includes(meta.category)
  );

  const renderVerificationPill = (doc: DocumentResponse) => {
    if (doc.verificationStatus === 'ACCEPTED') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70">
          <CheckCircle2 className="h-3.5 w-3.5" />
          Accepted
        </span>
      );
    }
    if (doc.verificationStatus === 'REJECTED') {
      return (
        <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70">
          <XCircle className="h-3.5 w-3.5" />
          Rejected
        </span>
      );
    }
    return (
      <span className="inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-medium bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70">
        <Clock className="h-3.5 w-3.5" />
        Pending Verification
      </span>
    );
  };

  const renderCategoryCard = (meta: CategoryMetadata) => {
    const Icon = meta.icon;
    const categoryDocs = documents.filter(
      (d) => d.documentCategory === meta.category
    );
    const matchingCorrections = docCorrections.filter(
      (c) => c.targetDocumentCategory === meta.category
    );
    const openCorrection = matchingCorrections.find(
      (c) => c.resolutionStatus === 'OPEN' || c.resolutionStatus === 'REJECTED'
    );
    const hasRejectedDoc = categoryDocs.some(
      (d) => d.verificationStatus === 'REJECTED'
    );
    const hasAcceptedDoc =
      categoryDocs.length > 0 &&
      categoryDocs.every((d) => d.verificationStatus === 'ACCEPTED');

    const cardAccentClass =
      hasRejectedDoc || openCorrection
        ? 'border-l-4 border-l-rose-500 dark:border-l-rose-400'
        : hasAcceptedDoc
        ? 'border-l-4 border-l-emerald-500 dark:border-l-emerald-400'
        : categoryDocs.length > 0
        ? 'border-l-4 border-l-amber-500 dark:border-l-amber-400'
        : '';

    const requirementBadge = meta.isMandatory ? (
      <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70 shrink-0">
        Required
      </span>
    ) : openCorrection ? (
      <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-amber-50 text-amber-800 border border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70 shrink-0">
        {openCorrection.targetType === 'DOCUMENT_ISSUE'
          ? 'Replacement Required'
          : 'Requested'}
      </span>
    ) : (
      <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70 shrink-0">
        Optional
      </span>
    );

    return (
      <div
        key={meta.category}
        className={`rounded-2xl border border-line bg-surface p-5 shadow-sm flex flex-col justify-between gap-4 ${cardAccentClass}`}
      >
        <div className="space-y-3">
          {/* Card Header */}
          <div className="flex items-start gap-3">
            <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <Icon className="h-5 w-5" />
            </div>
            <div className="min-w-0 flex-1 space-y-1">
              <div className="flex flex-wrap items-center gap-2">
                <h4 className="text-sm sm:text-base font-semibold text-content-primary leading-snug">
                  {meta.title}
                </h4>
                {requirementBadge}
              </div>
              <p className="text-xs text-content-secondary leading-relaxed">
                {meta.description}
              </p>
            </div>
          </div>

          {/* Reviewer Correction Instructions if applicable */}
          {openCorrection && (
            <div className="rounded-xl border border-amber-200 dark:border-amber-800/60 bg-amber-50/75 dark:bg-amber-950/25 p-3 text-xs space-y-1">
              <div className="flex items-center gap-1.5 font-semibold text-amber-800 dark:text-amber-300">
                <AlertCircle className="h-3.5 w-3.5 shrink-0" />
                <span>Reviewer Request</span>
              </div>
              <p className="text-content-primary">
                <span className="font-medium">Reason:</span> {openCorrection.reason}
              </p>
              <p className="text-content-secondary">
                <span className="font-medium text-content-primary">Instructions:</span>{' '}
                {openCorrection.instructions}
              </p>
            </div>
          )}
        </div>

        {/* Uploaded Documents or Empty State */}
        <div className="space-y-2.5">
          {categoryDocs.length > 0 ? (
            <>
              {categoryDocs.map((doc) => {
                const isPdf = doc.mimeType?.toLowerCase().includes('pdf');
                const formattedTimestamp = new Date(doc.createdAt).toLocaleString(
                  undefined,
                  {
                    day: '2-digit',
                    month: 'short',
                    year: 'numeric',
                    hour: 'numeric',
                    minute: '2-digit',
                  }
                );

                return (
                  <div
                    key={doc.id}
                    className="rounded-xl border border-line bg-subtle/40 p-3 space-y-2.5"
                  >
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2.5 min-w-0 flex-1">
                        <span
                          className={`inline-flex items-center justify-center h-9 w-9 rounded-lg text-[10px] font-bold uppercase shrink-0 border ${
                            isPdf
                              ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/60'
                              : 'bg-indigo-50 text-indigo-700 border-indigo-200 dark:bg-indigo-950/50 dark:text-indigo-300 dark:border-indigo-800/60'
                          }`}
                        >
                          {isPdf ? 'PDF' : 'IMG'}
                        </span>
                        <div className="min-w-0 flex-1">
                          <p
                            className="text-xs sm:text-sm font-semibold text-content-primary break-all"
                            title={doc.originalFilename}
                          >
                            {doc.originalFilename}
                          </p>
                          <p className="text-[11px] text-content-secondary mt-0.5">
                            {formatBytes(doc.fileSizeBytes)} · Uploaded on {formattedTimestamp}
                          </p>
                        </div>
                      </div>

                      <div className="flex items-center gap-1.5 shrink-0">
                        {renderVerificationPill(doc)}
                      </div>
                    </div>

                    {doc.verificationStatus === 'REJECTED' && (
                      <div className="rounded-lg bg-rose-50/80 dark:bg-rose-950/35 border border-rose-200 dark:border-rose-800/60 p-2.5 text-xs text-rose-900 dark:text-rose-200 space-y-1">
                        <p className="font-semibold">
                          Rejection Reason: {doc.rejectionReason || 'Document did not meet verification requirements.'}
                        </p>
                        {isEditable && (
                          <p className="text-rose-800 dark:text-rose-300">
                            Please upload a corrected replacement file using the Replace action.
                          </p>
                        )}
                      </div>
                    )}

                    <div className="flex flex-wrap items-center justify-between gap-2 pt-1 border-t border-line/70">
                      <div className="text-[11px] text-content-secondary">
                        {doc.replacesDocumentId
                          ? `Replaces document #${doc.replacesDocumentId}`
                          : `Document #${doc.id}`}
                      </div>
                      <div className="flex items-center gap-1.5">
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={() => handlePreview(doc)}
                          className="h-8 px-2.5 text-xs"
                          title="Preview document"
                        >
                          <Eye className="h-3.5 w-3.5 mr-1" />
                          Preview
                        </Button>
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={() => handleDownload(doc)}
                          disabled={downloadingId === doc.id}
                          className="h-8 px-2.5 text-xs"
                          title="Download document"
                        >
                          <Download className="h-3.5 w-3.5" />
                        </Button>
                        {isEditable && isEmailVerified && (
                          <>
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => onReplaceClick(doc)}
                              className="h-8 px-2.5 text-xs"
                              title="Replace with updated version"
                            >
                              <RefreshCw className="h-3.5 w-3.5 mr-1" />
                              Replace
                            </Button>
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => onDeleteClick(doc)}
                              disabled={isDeletingId === doc.id}
                              className="h-8 px-2 text-xs text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/40"
                              title="Remove document"
                            >
                              <Trash2 className="h-3.5 w-3.5" />
                            </Button>
                          </>
                        )}
                      </div>
                    </div>
                  </div>
                );
              })}

              {meta.category === 'ADDITIONAL_SUPPORTING_DOCUMENT' && canUpload && (
                <button
                  type="button"
                  onClick={() => onUploadClick(meta.category)}
                  className="w-full rounded-xl border border-dashed border-line py-2 px-3 text-xs font-semibold text-primary hover:bg-subtle/60 transition-colors flex items-center justify-center gap-1.5"
                >
                  <Upload className="h-3.5 w-3.5" />
                  Add Another Supporting Document
                </button>
              )}
            </>
          ) : (
            <div className="rounded-xl border-2 border-dashed border-line bg-subtle/30 p-4 text-center space-y-2">
              {canUpload ? (
                <>
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    onClick={() => onUploadClick(meta.category)}
                    className="text-xs font-semibold"
                  >
                    <Upload className="h-3.5 w-3.5 mr-1.5" />
                    Upload Document
                  </Button>
                  <p className="text-[11px] text-content-secondary">
                    PDF, JPG, JPEG, PNG · Up to 10 MB
                  </p>
                </>
              ) : (
                <div className="flex items-center justify-center gap-1.5 text-xs text-content-secondary py-1">
                  <Lock className="h-3.5 w-3.5 shrink-0" />
                  <span>
                    {!isEmailVerified
                      ? 'Verify email to unlock upload'
                      : !isEditable
                      ? 'No document uploaded (Read-only)'
                      : 'Maximum 5 active document slots used'}
                  </span>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      {/* Required Document Completion Summary Panel */}
      <div className="rounded-2xl border border-line bg-surface p-5 shadow-sm grid grid-cols-1 md:grid-cols-12 gap-5 items-center">
        <div className="md:col-span-8 flex items-center gap-4">
          <div className="relative h-14 w-14 shrink-0 flex items-center justify-center rounded-full border-4 border-primary/20 bg-blue-50/40 dark:bg-blue-950/30">
            <span className="text-xs font-bold text-content-primary">
              {satisfiedRequiredCount} / {requiredTotalCount}
            </span>
          </div>
          <div className="min-w-0 flex-1 space-y-1.5">
            <div>
              <h3 className="text-sm font-semibold text-content-primary">
                Required Document Completion
              </h3>
              <p className="text-xs text-content-secondary">
                {satisfiedRequiredCount} of {requiredTotalCount} required document{' '}
                {requiredTotalCount === 1 ? 'category has' : 'categories have'} an active document.
              </p>
            </div>
            <div className="flex items-center gap-3">
              <div className="h-2 flex-1 rounded-full bg-subtle overflow-hidden">
                <div
                  className="h-full rounded-full bg-primary transition-all duration-300"
                  style={{ width: `${requiredCompletionPercent}%` }}
                />
              </div>
              <span className="text-xs font-semibold text-content-primary shrink-0">
                {requiredCompletionPercent}%
              </span>
            </div>
          </div>
        </div>

        <div className="md:col-span-4 md:border-l md:border-line md:pl-5 flex items-center gap-3">
          <div className="h-10 w-10 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
            <HardDrive className="h-5 w-5" />
          </div>
          <div>
            <p className="text-xs text-content-secondary">Maximum File Size (per file)</p>
            <p className="text-lg font-bold text-content-primary">10 MB</p>
          </div>
        </div>
      </div>

      {/* Unverified Email Warning */}
      {!isEmailVerified && (
        <div className="text-xs bg-amber-50 dark:bg-amber-950/35 text-amber-900 dark:text-amber-200 border border-amber-200 dark:border-amber-800/60 p-3.5 rounded-xl flex items-center gap-2.5">
          <Lock className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
          <span>
            Document upload and management is locked until you verify your College Owner email address.
          </span>
        </div>
      )}

      {/* Document Limit Notice */}
      {isLimitReached && isEditable && (
        <div className="text-xs bg-subtle text-content-secondary border border-line p-3 rounded-xl">
          All 5 active document slots are in use. To upload a different file, replace an existing document or delete an unneeded optional file.
        </div>
      )}

      {/* Mandatory Documents (2) */}
      <section className="space-y-3">
        <div>
          <h3 className="text-base font-bold text-content-primary">
            Mandatory Documents (2)
          </h3>
          <p className="text-xs text-content-secondary mt-0.5">
            <span className="font-semibold text-rose-600 dark:text-rose-400">
              Required
            </span>{' '}
            for verification and approval.
          </p>
        </div>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          {MANDATORY_CATEGORIES.map(renderCategoryCard)}
        </div>
      </section>

      {/* Additional Documents (only visible when requested or uploaded) */}
      {visibleConditionalMeta.length > 0 && (
        <section className="space-y-3">
          <div>
            <h3 className="text-base font-bold text-content-primary">
              Additional Documents ({visibleConditionalMeta.length})
            </h3>
            <p className="text-xs text-content-secondary mt-0.5">
              Additional document categories requested during verification or with existing uploaded evidence.
            </p>
          </div>
          <div
            className={`grid grid-cols-1 gap-4 ${
              visibleConditionalMeta.length === 1
                ? 'lg:grid-cols-1'
                : visibleConditionalMeta.length === 2
                ? 'lg:grid-cols-2'
                : 'md:grid-cols-2 xl:grid-cols-3'
            }`}
          >
            {visibleConditionalMeta.map(renderCategoryCard)}
          </div>
        </section>
      )}

      {/* Concise Additional Documents Info Notice */}
      <div className="rounded-xl border border-line bg-subtle/40 px-4 py-3 flex items-center gap-2.5 text-xs text-content-secondary">
        <Info className="h-4 w-4 text-primary shrink-0" />
        <span>
          Additional documents may be requested during institutional verification if necessary.
        </span>
      </div>

      {/* Authenticated Document Preview Modal */}
      <Modal
        isOpen={Boolean(previewDoc)}
        onClose={handleClosePreview}
        title={previewDoc?.originalFilename || 'Document Preview'}
        description={
          previewDoc
            ? `${DOCUMENT_CATEGORY_LABELS[previewDoc.documentCategory]} · ${formatBytes(
                previewDoc.fileSizeBytes
              )}`
            : undefined
        }
        size="xl"
      >
        <div className="space-y-4">
          {isLoadingPreview && (
            <div className="py-16 flex flex-col items-center justify-center gap-3">
              <LoadingSpinner size="lg" />
              <p className="text-xs text-content-secondary">
                Loading secure document preview...
              </p>
            </div>
          )}

          {previewError && (
            <div className="rounded-xl border border-rose-200 dark:border-rose-800/60 bg-rose-50 dark:bg-rose-950/30 p-4 text-xs text-rose-800 dark:text-rose-200">
              {previewError}
            </div>
          )}

          {!isLoadingPreview && !previewError && previewUrl && (
            <div className="rounded-xl border border-line bg-subtle/40 overflow-hidden">
              {previewMime.toLowerCase().includes('pdf') ? (
                <iframe
                  src={previewUrl}
                  title={previewDoc?.originalFilename || 'PDF Preview'}
                  className="w-full h-[65vh] bg-white"
                />
              ) : (
                <div className="p-4 flex justify-center max-h-[65vh] overflow-auto">
                  <img
                    src={previewUrl}
                    alt={previewDoc?.originalFilename || 'Document preview'}
                    className="max-w-full max-h-[60vh] object-contain rounded"
                  />
                </div>
              )}
            </div>
          )}

          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            {previewDoc && (
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => handleDownload(previewDoc)}
              >
                <Download className="h-3.5 w-3.5 mr-1.5" />
                Download
              </Button>
            )}
            <Button type="button" variant="primary" size="sm" onClick={handleClosePreview}>
              Close
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
};
