import React, { useState } from 'react';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  Download,
  Eye,
  FileText,
  Info,
  Lock,
  Pencil,
  RefreshCw,
  Upload,
  XCircle,
} from 'lucide-react';
import {
  CollegeProfileResponse,
  CorrectionRequestDto,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { Button } from '@/components/ui/Button';
import {
  DOCUMENT_CATEGORY_LABELS,
  formatBytes,
} from './DocumentManagementSection';

interface StructuredCorrectionTasksCardProps {
  corrections: CorrectionRequestDto[];
  explanations: Record<number, string>;
  onExplanationChange: (id: number, value: string) => void;
  onEditInfo: () => void;
  onUploadDocument: (category?: DocumentCategory, replacesDocumentId?: number) => void;
  onReplaceDocument?: (doc: DocumentResponse) => void;
  onPreviewDocument?: (doc: DocumentResponse) => void;
  onDownloadDocument?: (doc: DocumentResponse) => void;
  profile?: CollegeProfileResponse | null;
  activeDocuments?: DocumentResponse[];
  isEditable: boolean;
  isEmailVerified?: boolean;
}

type CorrectionFilter = 'all' | 'info' | 'doc' | 'additional';

const FIELD_LABELS: Record<string, string> = {
  legalName: 'Legal Institution Name',
  INSTITUTIONAL_PROFILE: 'Institutional Profile (Legal Name)',
  affiliatedUniversityName: 'Affiliated University',
  UNIVERSITY_AFFILIATION: 'University Affiliation (Section)',
  addressLine1: 'Address Line 1',
  addressLine2: 'Address Line 2',
  city: 'City',
  state: 'State / Province',
  country: 'Country',
  postalCode: 'Postal Code',
  websiteUrl: 'Website URL',
  contactPhone: 'Contact Phone',
  CONTACT_AND_ADDRESS: 'Contact & Address (Section)',
};

function getProfileFieldValue(
  profile: CollegeProfileResponse | null | undefined,
  field: string | null
): string | null {
  if (!profile || !field) return null;
  const record = profile as unknown as Record<string, unknown>;
  const val = record[field];
  return typeof val === 'string' && val.trim().length > 0 ? val : null;
}

export const StructuredCorrectionTasksCard: React.FC<
  StructuredCorrectionTasksCardProps
> = ({
  corrections,
  explanations,
  onExplanationChange,
  onEditInfo,
  onUploadDocument,
  onReplaceDocument,
  onPreviewDocument,
  onDownloadDocument,
  profile,
  activeDocuments = [],
  isEditable,
  isEmailVerified = true,
}) => {
  const [filter, setFilter] = useState<CorrectionFilter>('all');

  if (!corrections || corrections.length === 0) {
    return null;
  }

  const infoIssues = corrections.filter((c) => c.targetType === 'INFO_ISSUE');
  const docIssues = corrections.filter((c) => c.targetType === 'DOCUMENT_ISSUE');
  const additionalDocs = corrections.filter(
    (c) => c.targetType === 'ADDITIONAL_DOCUMENT'
  );

  const visibleInfo =
    filter === 'all' || filter === 'info' ? infoIssues : [];
  const visibleDocTasks = [
    ...(filter === 'all' || filter === 'doc' ? docIssues : []),
    ...(filter === 'all' || filter === 'additional' ? additionalDocs : []),
  ];

  const isItemAddressed = (item: CorrectionRequestDto) =>
    Boolean(item.draftAddressed) ||
    item.resolutionStatus === 'ACCEPTED' ||
    item.resolutionStatus === 'PENDING_REVIEW';

  const statusBadge = (item: CorrectionRequestDto) => {
    switch (item.resolutionStatus) {
      case 'ACCEPTED':
        return {
          classes:
            'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
          label: 'Accepted',
          icon: <CheckCircle2 className="h-3 w-3" />,
        };
      case 'PENDING_REVIEW':
        return {
          classes:
            'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70',
          label: 'Pending Review',
          icon: <Clock className="h-3 w-3" />,
        };
      case 'REJECTED':
        return {
          classes:
            'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70',
          label: 'Rejected',
          icon: <XCircle className="h-3 w-3" />,
        };
      case 'CARRIED_FORWARD':
        if (item.draftAddressed) {
          return {
            classes:
              'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
            label: 'Addressed',
            icon: <CheckCircle2 className="h-3 w-3" />,
          };
        }
        return {
          classes:
            'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
          label: 'Carried Forward',
          icon: <AlertCircle className="h-3 w-3" />,
        };
      default:
        if (item.draftAddressed) {
          return {
            classes:
              'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70',
            label: 'Addressed',
            icon: <CheckCircle2 className="h-3 w-3" />,
          };
        }
        return {
          classes:
            'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70',
          label: 'Open',
          icon: <AlertCircle className="h-3 w-3" />,
        };
    }
  };

  const renderTaskIcon = (item: CorrectionRequestDto) => {
    if (
      item.resolutionStatus === 'ACCEPTED' ||
      item.resolutionStatus === 'PENDING_REVIEW' ||
      ((item.resolutionStatus === 'OPEN' || item.resolutionStatus === 'CARRIED_FORWARD') &&
        Boolean(item.draftAddressed))
    ) {
      return (
        <CheckCircle2 className="h-5 w-5 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
      );
    }
    if (item.resolutionStatus === 'REJECTED') {
      return (
        <XCircle className="h-5 w-5 text-rose-600 dark:text-rose-400 shrink-0 mt-0.5" />
      );
    }
    return (
      <AlertCircle className="h-5 w-5 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
    );
  };

  const findMatchingDocument = (item: CorrectionRequestDto): DocumentResponse | undefined => {
    if (item.targetDocumentId) {
      const byId = activeDocuments.find((d) => d.id === item.targetDocumentId);
      if (byId) return byId;
    }
    if (item.targetDocumentCategory) {
      return activeDocuments.find(
        (d) => d.documentCategory === item.targetDocumentCategory
      );
    }
    return undefined;
  };

  const filterButtons: Array<{ id: CorrectionFilter; label: string; count: number }> = [
    { id: 'all', label: 'All', count: corrections.length },
    { id: 'info', label: 'Information Issues', count: infoIssues.length },
    { id: 'doc', label: 'Document Issues', count: docIssues.length },
    { id: 'additional', label: 'Additional Documents', count: additionalDocs.length },
  ];

  const infoAddressedCount = infoIssues.filter(isItemAddressed).length;
  const docTasksAll = [...docIssues, ...additionalDocs];
  const docAddressedCount = docTasksAll.filter(isItemAddressed).length;

  return (
    <div className="space-y-5">
      {/* Filter Pills */}
      <div className="flex flex-wrap items-center gap-2">
        {filterButtons.map((btn) => {
          const active = filter === btn.id;
          const isEmpty = btn.count === 0;
          return (
            <button
              key={btn.id}
              type="button"
              disabled={isEmpty}
              onClick={() => setFilter(btn.id)}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-semibold border transition-colors ${
                active
                  ? 'bg-primary text-white border-primary shadow-xs'
                  : isEmpty
                  ? 'bg-subtle/50 text-content-secondary/60 border-line cursor-not-allowed'
                  : 'bg-surface text-content-secondary border-line hover:text-content-primary hover:bg-subtle'
              }`}
            >
              <span>{btn.label}</span>
              <span
                className={`px-1.5 py-0.2 rounded-full text-[11px] ${
                  active
                    ? 'bg-white/20 text-white'
                    : 'bg-subtle text-content-primary'
                }`}
              >
                {btn.count}
              </span>
            </button>
          );
        })}
      </div>

      {/* Group 1: Institutional Information Corrections (INFO_ISSUE) */}
      {visibleInfo.length > 0 && (
        <div className="rounded-2xl border border-line bg-surface shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-line bg-subtle/40 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <Info className="h-5 w-5" />
              </div>
              <div>
                <h3 className="text-sm sm:text-base font-semibold text-content-primary">
                  Institutional Information ({visibleInfo.length})
                </h3>
                <p className="text-xs text-content-secondary">
                  Update the following institutional details as requested by the reviewer.
                </p>
              </div>
            </div>
            <span className="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border bg-surface text-content-primary border-line">
              {infoAddressedCount} of {infoIssues.length} addressed
            </span>
          </div>

          <div className="divide-y divide-line">
            {visibleInfo.map((item) => {
              const badge = statusBadge(item);
              const fieldLabel = item.targetSectionOrField
                ? FIELD_LABELS[item.targetSectionOrField] || item.targetSectionOrField
                : 'Institutional Profile';
              const currentValue = getProfileFieldValue(
                profile,
                item.targetSectionOrField
              );

              return (
                <div key={item.id} className="p-5 space-y-3.5">
                  <div className="flex flex-col lg:flex-row lg:items-start justify-between gap-4">
                    <div className="flex items-start gap-3 min-w-0 flex-1">
                      {renderTaskIcon(item)}
                      <div className="space-y-1.5 min-w-0 flex-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="text-sm font-semibold text-content-primary">
                            {fieldLabel}
                          </span>
                          <span
                            className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold border ${badge.classes}`}
                          >
                            {badge.icon}
                            {badge.label}
                          </span>
                        </div>
                        <div className="text-xs space-y-1 text-content-secondary leading-relaxed">
                          <p>
                            <span className="font-semibold text-content-primary">
                              Reviewer Reason:
                            </span>{' '}
                            {item.reason}
                          </p>
                          <p>
                            <span className="font-semibold text-content-primary">
                              Reviewer Instruction:
                            </span>{' '}
                            {item.instructions}
                          </p>
                        </div>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-2.5 shrink-0 lg:max-w-xs">
                      {currentValue && (
                        <div className="rounded-lg border border-line bg-subtle/60 px-3 py-1.5 text-xs">
                          <span className="block text-[10px] uppercase tracking-wide text-content-secondary font-semibold">
                            Current Value
                          </span>
                          <span className="font-medium text-content-primary break-all">
                            {currentValue}
                          </span>
                        </div>
                      )}
                      {isEditable && (
                        <Button
                          type="button"
                          variant="outline"
                          size="sm"
                          onClick={onEditInfo}
                          className="text-xs"
                        >
                          <Pencil className="h-3.5 w-3.5 mr-1.5" />
                          Edit Info
                        </Button>
                      )}
                    </div>
                  </div>

                  {item.clarificationAllowed && (
                    <div className="pl-8 space-y-1.5">
                      <label
                        htmlFor={`clarification-${item.id}`}
                        className="block text-xs font-semibold text-content-primary"
                      >
                        Your Explanation (Clarification permitted by reviewer)
                      </label>
                      {isEditable ? (
                        <textarea
                          id={`clarification-${item.id}`}
                          rows={2}
                          value={
                            explanations[item.id] ?? item.applicantExplanation ?? ''
                          }
                          onChange={(e) =>
                            onExplanationChange(item.id, e.target.value)
                          }
                          placeholder="Provide clarification for the reviewer if the value does not need to change or to explain your update..."
                          className="w-full rounded-xl border border-line bg-surface px-3 py-2 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary"
                        />
                      ) : (
                        <p className="rounded-xl border border-line bg-subtle/40 px-3 py-2 text-xs text-content-secondary">
                          {item.applicantExplanation || 'No explanation recorded.'}
                        </p>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Group 2: Verification Document Corrections & Additional Requests */}
      {visibleDocTasks.length > 0 && (
        <div className="rounded-2xl border border-line bg-surface shadow-sm overflow-hidden">
          <div className="px-5 py-4 border-b border-line bg-subtle/40 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <div className="h-9 w-9 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <FileText className="h-5 w-5" />
              </div>
              <div>
                <h3 className="text-sm sm:text-base font-semibold text-content-primary">
                  Verification Documents ({visibleDocTasks.length})
                </h3>
                <p className="text-xs text-content-secondary">
                  Upload or replace documents as requested by the reviewer.
                </p>
              </div>
            </div>
            <span className="inline-flex items-center px-2.5 py-1 rounded-full text-xs font-semibold border bg-surface text-content-primary border-line">
              {docAddressedCount} of {docTasksAll.length} addressed
            </span>
          </div>

          <div className="divide-y divide-line">
            {visibleDocTasks.map((item) => {
              const badge = statusBadge(item);
              const categoryLabel = item.targetDocumentCategory
                ? DOCUMENT_CATEGORY_LABELS[item.targetDocumentCategory] ||
                  item.targetDocumentCategory
                : item.targetType === 'ADDITIONAL_DOCUMENT'
                ? 'Additional Supporting Document'
                : 'Verification Document';
              const matchingDoc = findMatchingDocument(item);
              const isAdditional = item.targetType === 'ADDITIONAL_DOCUMENT';

              return (
                <div
                  key={item.id}
                  className="p-5 flex flex-col xl:flex-row xl:items-start justify-between gap-4"
                >
                  <div className="flex items-start gap-3 min-w-0 flex-1">
                    {renderTaskIcon(item)}
                    <div className="space-y-1.5 min-w-0 flex-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="text-sm font-semibold text-content-primary">
                          {categoryLabel}
                        </span>
                        <span
                          className={`inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold border ${badge.classes}`}
                        >
                          {badge.icon}
                          {badge.label}
                        </span>
                        <span className="inline-flex items-center px-2 py-0.5 rounded-full text-[11px] font-medium bg-subtle text-content-secondary border border-line">
                          {isAdditional ? 'Additional Request' : 'Document Issue'}
                        </span>
                      </div>

                      <div className="text-xs space-y-1 text-content-secondary leading-relaxed">
                        <p>
                          <span className="font-semibold text-content-primary">
                            Reviewer Reason:
                          </span>{' '}
                          {item.reason}
                        </p>
                        <p>
                          <span className="font-semibold text-content-primary">
                            Reviewer Instruction:
                          </span>{' '}
                          {item.instructions}
                        </p>
                      </div>
                    </div>
                  </div>

                  {/* Right Side: Existing / Replacement Document Card or Upload CTA */}
                  <div className="w-full xl:w-96 shrink-0">
                    {matchingDoc ? (
                      <div className="rounded-xl border border-line bg-subtle/40 p-3 space-y-2.5 text-xs">
                        <div className="flex items-start justify-between gap-2">
                          <div className="min-w-0">
                            <p
                              className="font-semibold text-content-primary break-all"
                              title={matchingDoc.originalFilename}
                            >
                              {matchingDoc.originalFilename}
                            </p>
                            <p className="text-[11px] text-content-secondary mt-0.5">
                              {formatBytes(matchingDoc.fileSizeBytes)} · Uploaded{' '}
                              {new Date(matchingDoc.createdAt).toLocaleDateString()}
                            </p>
                          </div>
                          {matchingDoc.verificationStatus === 'REJECTED' ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-rose-50 text-rose-700 border border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70 shrink-0">
                              Rejected
                            </span>
                          ) : matchingDoc.verificationStatus === 'ACCEPTED' ? (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-emerald-50 text-emerald-700 border border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70 shrink-0">
                              Accepted
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] font-semibold bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70 shrink-0">
                              Uploaded
                            </span>
                          )}
                        </div>

                        {matchingDoc.rejectionReason && (
                          <p className="text-[11px] text-rose-600 dark:text-rose-400">
                            Rejection reason: {matchingDoc.rejectionReason}
                          </p>
                        )}

                        <div className="flex flex-wrap items-center justify-end gap-1.5 pt-1 border-t border-line/70">
                          {onPreviewDocument && (
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => onPreviewDocument(matchingDoc)}
                              className="h-7 px-2.5 text-xs"
                            >
                              <Eye className="h-3.5 w-3.5 mr-1" />
                              Preview
                            </Button>
                          )}
                          {onDownloadDocument && (
                            <Button
                              type="button"
                              variant="outline"
                              size="sm"
                              onClick={() => onDownloadDocument(matchingDoc)}
                              className="h-7 px-2 text-xs"
                              title="Download"
                            >
                              <Download className="h-3.5 w-3.5" />
                            </Button>
                          )}
                          {isEditable && isEmailVerified && (
                            <Button
                              type="button"
                              variant="primary"
                              size="sm"
                              onClick={() =>
                                onReplaceDocument
                                  ? onReplaceDocument(matchingDoc)
                                  : onUploadDocument(
                                      item.targetDocumentCategory ?? undefined
                                    )
                              }
                              className="h-7 px-2.5 text-xs"
                            >
                              <RefreshCw className="h-3.5 w-3.5 mr-1" />
                              Replace Document
                            </Button>
                          )}
                        </div>
                      </div>
                    ) : (
                      <div className="rounded-xl border-2 border-dashed border-line bg-subtle/30 p-3.5 text-center space-y-1.5">
                        {isEditable && isEmailVerified ? (
                          <>
                            <Button
                              type="button"
                              variant="primary"
                              size="sm"
                              onClick={() =>
                                onUploadDocument(
                                  item.targetDocumentCategory ?? undefined,
                                  item.targetType === 'DOCUMENT_ISSUE'
                                    ? (item.targetDocumentId ?? undefined)
                                    : undefined
                                )
                              }
                              className="text-xs font-semibold"
                            >
                              <Upload className="h-3.5 w-3.5 mr-1.5" />
                              Upload {categoryLabel}
                            </Button>
                            <p className="text-[11px] text-content-secondary">
                              PDF, JPG, JPEG, PNG · Max 10 MB
                            </p>
                          </>
                        ) : (
                          <div className="flex items-center justify-center gap-1.5 text-xs text-content-secondary py-1">
                            <Lock className="h-3.5 w-3.5 shrink-0" />
                            <span>
                              {!isEmailVerified
                                ? 'Verify email to upload'
                                : 'Start correction draft to upload'}
                            </span>
                          </div>
                        )}
                      </div>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
};
