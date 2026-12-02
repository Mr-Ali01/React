import React from 'react';
import {
  AlertCircle,
  CheckCircle2,
  FilePlus2,
  FileText,
  Info,
  Plus,
  Trash2,
} from 'lucide-react';
import {
  CollegeProfileResponse,
  CorrectionTargetType,
  DocumentCategory,
  DocumentResponse,
} from '@/types';
import { Button } from '@/components/ui/Button';
import {
  formatBytes,
  MANDATORY_DOCUMENT_CATEGORIES,
  REVIEW_DOCUMENT_CATEGORY_LABELS,
} from './ReviewDocumentListCard';
import { DocumentStatusBadge } from './DocumentStatusBadge';

export interface StructuredCorrectionDraftItem {
  targetType: CorrectionTargetType;
  targetDocumentCategory?: DocumentCategory;
  targetDocumentId?: number;
  targetSectionOrField?: string;
  reason: string;
  instructions: string;
  clarificationAllowed: boolean;
}

const INFO_TARGETS = [
  { value: 'legalName', label: 'Legal Institution Name' },
  { value: 'INSTITUTIONAL_PROFILE', label: 'Institutional Profile (Legal Name)' },
  { value: 'affiliatedUniversityName', label: 'Affiliated University Name' },
  { value: 'UNIVERSITY_AFFILIATION', label: 'University Affiliation (Section)' },
  { value: 'addressLine1', label: 'Address Line 1' },
  { value: 'addressLine2', label: 'Address Line 2' },
  { value: 'city', label: 'City' },
  { value: 'state', label: 'State' },
  { value: 'country', label: 'Country' },
  { value: 'postalCode', label: 'Postal Code' },
  { value: 'contactPhone', label: 'Contact Phone' },
  { value: 'websiteUrl', label: 'Website URL' },
  { value: 'CONTACT_AND_ADDRESS', label: 'Contact & Address (Section)' },
];

const ADDITIONAL_CATEGORIES: { value: DocumentCategory; label: string }[] = [
  {
    value: 'INSTITUTION_REGISTRATION_PROOF',
    label: 'Institution Registration Proof',
  },
  {
    value: 'INSTITUTIONAL_AUTHORIZATION_LETTER',
    label: 'Institutional Authorization Letter',
  },
  {
    value: 'ADDITIONAL_SUPPORTING_DOCUMENT',
    label: 'Additional Supporting Document',
  },
];

interface StructuredCorrectionBuilderProps {
  items: StructuredCorrectionDraftItem[];
  onChange: (items: StructuredCorrectionDraftItem[]) => void;
  documents: DocumentResponse[];
  currentProfile?: {
    [K in keyof CollegeProfileResponse]?: CollegeProfileResponse[K] | null;
  } | null;
  validationError?: string | null;
}

export const StructuredCorrectionBuilder: React.FC<
  StructuredCorrectionBuilderProps
> = ({ items, onChange, documents, currentProfile, validationError }) => {
  const usedInfoFields = new Set(
    items
      .filter((i) => i.targetType === 'INFO_ISSUE')
      .map((i) => i.targetSectionOrField)
      .filter(Boolean)
  );
  const usedDocIds = new Set(
    items
      .filter((i) => i.targetType === 'DOCUMENT_ISSUE')
      .map((i) => i.targetDocumentId)
      .filter((id): id is number => typeof id === 'number')
  );
  const usedAdditionalCategories = new Set(
    items
      .filter((i) => i.targetType === 'ADDITIONAL_DOCUMENT')
      .map((i) => i.targetDocumentCategory)
      .filter(Boolean)
  );

  const uploadedOptionalCategories = new Set(
    documents
      .filter(
        (d) =>
          !MANDATORY_DOCUMENT_CATEGORIES.includes(d.documentCategory) &&
          d.verificationStatus !== 'REJECTED'
      )
      .map((d) => d.documentCategory)
  );
  const unionOptionalCategories = new Set([
    ...Array.from(uploadedOptionalCategories),
    ...Array.from(usedAdditionalCategories),
  ]);
  const isCapacityReached = 2 + unionOptionalCategories.size >= 5;

  const availableInfoTarget = INFO_TARGETS.find(
    (t) => !usedInfoFields.has(t.value)
  );
  const availableDoc = documents.find((d) => !usedDocIds.has(d.id));
  const availableAdditionalCat = !isCapacityReached
    ? ADDITIONAL_CATEGORIES.find((c) => !usedAdditionalCategories.has(c.value))
    : undefined;

  const validPreparedCount = items.filter(
    (i) =>
      i.reason.trim().length >= 5 &&
      i.reason.trim().length <= 500 &&
      i.instructions.trim().length >= 5 &&
      i.instructions.trim().length <= 1000
  ).length;

  const getCurrentFieldValue = (field?: string): string | null => {
    if (!currentProfile || !field) return null;
    switch (field) {
      case 'legalName':
      case 'INSTITUTIONAL_PROFILE':
        return currentProfile.legalName ?? null;
      case 'affiliatedUniversityName':
      case 'UNIVERSITY_AFFILIATION':
        return currentProfile.affiliatedUniversityName ?? null;
      case 'addressLine1':
        return currentProfile.addressLine1 ?? null;
      case 'addressLine2':
        return currentProfile.addressLine2 ?? '—';
      case 'city':
        return currentProfile.city ?? null;
      case 'state':
        return currentProfile.state ?? null;
      case 'country':
        return currentProfile.country ?? null;
      case 'postalCode':
        return currentProfile.postalCode ?? null;
      case 'contactPhone':
        return currentProfile.contactPhone ?? null;
      case 'websiteUrl':
        return currentProfile.websiteUrl ?? '—';
      case 'CONTACT_AND_ADDRESS':
        return `${currentProfile.addressLine1 ?? ''}, ${currentProfile.city ?? ''}, ${currentProfile.state ?? ''} ${currentProfile.postalCode ?? ''} · ${currentProfile.contactPhone ?? ''}`;
      default:
        return null;
    }
  };

  const addItem = (targetType: CorrectionTargetType) => {
    if (targetType === 'INFO_ISSUE' && !availableInfoTarget) return;
    if (targetType === 'DOCUMENT_ISSUE' && !availableDoc) return;
    if (targetType === 'ADDITIONAL_DOCUMENT' && !availableAdditionalCat) return;

    const next: StructuredCorrectionDraftItem = {
      targetType,
      targetSectionOrField:
        targetType === 'INFO_ISSUE' ? availableInfoTarget?.value : undefined,
      targetDocumentId:
        targetType === 'DOCUMENT_ISSUE' ? availableDoc?.id : undefined,
      targetDocumentCategory:
        targetType === 'DOCUMENT_ISSUE'
          ? availableDoc?.documentCategory
          : targetType === 'ADDITIONAL_DOCUMENT'
          ? availableAdditionalCat?.value
          : undefined,
      reason: '',
      instructions: '',
      clarificationAllowed: false,
    };
    onChange([...items, next]);
  };

  const updateItem = (
    idx: number,
    patch: Partial<StructuredCorrectionDraftItem>
  ) => {
    onChange(items.map((item, i) => (i === idx ? { ...item, ...patch } : item)));
  };

  const removeItem = (idx: number) => {
    onChange(items.filter((_, i) => i !== idx));
  };

  const indexedItems = items.map((item, idx) => ({ item, idx }));
  const infoItems = indexedItems.filter(
    (x) => x.item.targetType === 'INFO_ISSUE'
  );
  const docItems = indexedItems.filter(
    (x) => x.item.targetType === 'DOCUMENT_ISSUE'
  );
  const additionalItems = indexedItems.filter(
    (x) => x.item.targetType === 'ADDITIONAL_DOCUMENT'
  );

  return (
    <div className="space-y-4">
      {/* Structured Corrections Summary Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-2 border-b border-line">
        <div>
          <h3 className="text-sm font-bold text-content-primary">
            Structured Corrections
          </h3>
          <p className="text-xs text-content-secondary">
            Provide structured information, document, or additional document corrections for the College Owner.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 shrink-0">
          <span
            className={`inline-flex items-center gap-1 px-2.5 py-1 rounded-full text-xs font-semibold border ${
              items.length > 0 && validPreparedCount === items.length
                ? 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70'
                : 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70'
            }`}
          >
            {items.length > 0 && validPreparedCount === items.length ? (
              <CheckCircle2 className="h-3.5 w-3.5" />
            ) : (
              <AlertCircle className="h-3.5 w-3.5" />
            )}
            {validPreparedCount} of {items.length}{' '}
            {items.length === 1 ? 'correction' : 'corrections'} valid
          </span>
          <span className="inline-flex items-center px-2.5 py-1 rounded-full text-[11px] font-medium bg-subtle text-content-secondary border border-line">
            Minimum 1 structured correction required
          </span>
        </div>
      </div>

      {validationError && (
        <div className="rounded-xl border border-rose-200 dark:border-rose-800/60 bg-rose-50 dark:bg-rose-950/30 p-3 flex items-center gap-2 text-xs text-rose-800 dark:text-rose-200">
          <AlertCircle className="h-4 w-4 shrink-0 text-rose-600 dark:text-rose-400" />
          <span>{validationError}</span>
        </div>
      )}

      {/* 1. Information Corrections (INFO_ISSUE) */}
      <section className="rounded-xl border border-line bg-subtle/30 p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <Info className="h-4 w-4 text-primary shrink-0" />
            <div>
              <h4 className="text-xs sm:text-sm font-semibold text-content-primary">
                1. Information Corrections ({infoItems.length})
              </h4>
              <p className="text-[11px] text-content-secondary">
                Request updates to institutional profile, affiliation, address, or contact details.
              </p>
            </div>
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => addItem('INFO_ISSUE')}
            disabled={!availableInfoTarget}
            className="text-xs"
          >
            <Plus className="h-3.5 w-3.5 mr-1" />
            Add Information Correction
          </Button>
        </div>

        {infoItems.length > 0 && (
          <div className="space-y-3">
            {infoItems.map(({ item, idx }) => (
              <div
                key={`info-${idx}`}
                className="rounded-xl border border-line bg-surface p-3.5 space-y-3"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Field / Section *
                    </label>
                    <select
                      value={item.targetSectionOrField ?? ''}
                      onChange={(e) =>
                        updateItem(idx, {
                          targetSectionOrField: e.target.value,
                        })
                      }
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    >
                      {INFO_TARGETS.map((t) => (
                        <option
                          key={t.value}
                          value={t.value}
                          disabled={
                            usedInfoFields.has(t.value) &&
                            t.value !== item.targetSectionOrField
                          }
                        >
                          {t.label}
                        </option>
                      ))}
                    </select>
                  </div>
                  <button
                    type="button"
                    onClick={() => removeItem(idx)}
                    aria-label="Remove information correction"
                    className="mt-5 p-1.5 rounded-lg text-content-secondary hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30 transition-colors"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Issue Reason *
                    </label>
                    <textarea
                      rows={2}
                      maxLength={500}
                      value={item.reason}
                      onChange={(e) =>
                        updateItem(idx, { reason: e.target.value })
                      }
                      placeholder="e.g., Contact phone does not match official records"
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    />
                    <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                      {item.reason.length} / 500
                    </div>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Requested Change / Instructions *
                    </label>
                    <textarea
                      rows={2}
                      maxLength={1000}
                      value={item.instructions}
                      onChange={(e) =>
                        updateItem(idx, { instructions: e.target.value })
                      }
                      placeholder="e.g., Update to official college landline number"
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    />
                    <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                      {item.instructions.length} / 1000
                    </div>
                  </div>
                </div>

                {getCurrentFieldValue(item.targetSectionOrField) !== null && (
                  <div className="rounded-lg bg-subtle/50 border border-line px-3 py-1.5 text-[11px] text-content-secondary">
                    Current submitted value:{' '}
                    <span className="font-medium text-content-primary break-words">
                      {getCurrentFieldValue(item.targetSectionOrField)}
                    </span>
                  </div>
                )}

                <label className="flex items-center gap-2 text-xs text-content-secondary cursor-pointer">
                  <input
                    type="checkbox"
                    checked={item.clarificationAllowed}
                    onChange={(e) =>
                      updateItem(idx, {
                        clarificationAllowed: e.target.checked,
                      })
                    }
                    className="rounded border-line text-primary focus:ring-primary"
                  />
                  <span>
                    Allow College Owner to provide clarification without changing the field value
                  </span>
                </label>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* 2. Document Corrections (DOCUMENT_ISSUE) */}
      <section className="rounded-xl border border-line bg-subtle/30 p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <FileText className="h-4 w-4 text-primary shrink-0" />
            <div>
              <h4 className="text-xs sm:text-sm font-semibold text-content-primary">
                2. Document Corrections ({docItems.length})
              </h4>
              <p className="text-[11px] text-content-secondary">
                Request replacement or fixes for existing submitted documents.
              </p>
            </div>
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => addItem('DOCUMENT_ISSUE')}
            disabled={!availableDoc}
            className="text-xs"
          >
            <Plus className="h-3.5 w-3.5 mr-1" />
            Add Document Correction
          </Button>
        </div>

        {docItems.length > 0 && (
          <div className="space-y-3">
            {docItems.map(({ item, idx }) => {
              const selectedDoc = documents.find(
                (d) => d.id === item.targetDocumentId
              );
              const isMandatory = selectedDoc
                ? MANDATORY_DOCUMENT_CATEGORIES.includes(
                    selectedDoc.documentCategory
                  )
                : false;

              return (
                <div
                  key={`doc-${idx}`}
                  className="rounded-xl border border-line bg-surface p-3.5 space-y-3"
                >
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex-1 min-w-0 space-y-2">
                      <label className="block text-[11px] font-semibold text-content-secondary">
                        Target Submitted Document *
                      </label>
                      <select
                        value={item.targetDocumentId ?? ''}
                        onChange={(e) => {
                          const docId = Number(e.target.value);
                          const matched = documents.find((d) => d.id === docId);
                          updateItem(idx, {
                            targetDocumentId: docId,
                            targetDocumentCategory: matched?.documentCategory,
                          });
                        }}
                        className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary focus:outline-none focus:ring-2 focus:ring-primary/30"
                      >
                        {documents.map((d) => (
                          <option
                            key={d.id}
                            value={d.id}
                            disabled={
                              usedDocIds.has(d.id) &&
                              d.id !== item.targetDocumentId
                            }
                          >
                            {REVIEW_DOCUMENT_CATEGORY_LABELS[d.documentCategory] ||
                              d.documentCategory}{' '}
                            — {d.originalFilename}
                          </option>
                        ))}
                      </select>

                      {selectedDoc && (
                        <div className="flex flex-wrap items-center gap-2 text-[11px] text-content-secondary bg-subtle/50 rounded-lg px-2.5 py-1.5 border border-line/70">
                          <span
                            className={`inline-flex items-center px-2 py-0.5 rounded-full text-[10px] font-semibold border ${
                              isMandatory
                                ? 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70'
                                : 'bg-blue-50 text-blue-700 border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70'
                            }`}
                          >
                            {isMandatory ? 'Mandatory' : 'Additional'}
                          </span>
                          <span className="font-medium text-content-primary truncate max-w-[220px]">
                            {selectedDoc.originalFilename}
                          </span>
                          <span>· {formatBytes(selectedDoc.fileSizeBytes)}</span>
                          <DocumentStatusBadge
                            status={selectedDoc.verificationStatus}
                          />
                        </div>
                      )}
                    </div>

                    <button
                      type="button"
                      onClick={() => removeItem(idx)}
                      aria-label="Remove document correction"
                      className="mt-5 p-1.5 rounded-lg text-content-secondary hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30 transition-colors"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                        Issue Reason *
                      </label>
                      <textarea
                        rows={2}
                        maxLength={500}
                        value={item.reason}
                        onChange={(e) =>
                          updateItem(idx, { reason: e.target.value })
                        }
                        placeholder="e.g., Document scan is blurry or expired"
                        className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                      />
                      <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                        {item.reason.length} / 500
                      </div>
                    </div>
                    <div>
                      <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                        Replacement Instructions *
                      </label>
                      <textarea
                        rows={2}
                        maxLength={1000}
                        value={item.instructions}
                        onChange={(e) =>
                          updateItem(idx, { instructions: e.target.value })
                        }
                        placeholder="e.g., Re-upload a clear, signed PDF or image up to 10 MB"
                        className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                      />
                      <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                        {item.instructions.length} / 1000
                      </div>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* 3. Additional Document Requests (ADDITIONAL_DOCUMENT) */}
      <section className="rounded-xl border border-line bg-subtle/30 p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <FilePlus2 className="h-4 w-4 text-primary shrink-0" />
            <div>
              <h4 className="text-xs sm:text-sm font-semibold text-content-primary">
                3. Additional Document Requests ({additionalItems.length})
              </h4>
              <p className="text-[11px] text-content-secondary">
                Explicitly request an additional supporting or authorization document when required.
              </p>
            </div>
          </div>
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => addItem('ADDITIONAL_DOCUMENT')}
            disabled={!availableAdditionalCat}
            title={
              isCapacityReached
                ? '5-document maximum capacity reached'
                : !availableAdditionalCat
                ? 'All conditional categories already requested'
                : 'Add additional document request'
            }
            className="text-xs"
          >
            <Plus className="h-3.5 w-3.5 mr-1" />
            Add Additional Document
          </Button>
        </div>

        {isCapacityReached && (
          <p className="text-[11px] text-amber-700 dark:text-amber-300">
            5-document active capacity reached across mandatory, uploaded, and requested categories.
          </p>
        )}

        {additionalItems.length > 0 && (
          <div className="space-y-3">
            {additionalItems.map(({ item, idx }) => (
              <div
                key={`add-${idx}`}
                className="rounded-xl border border-line bg-surface p-3.5 space-y-3"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="flex-1 min-w-0">
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Additional Document Category *
                    </label>
                    <select
                      value={item.targetDocumentCategory ?? ''}
                      onChange={(e) =>
                        updateItem(idx, {
                          targetDocumentCategory: e.target
                            .value as DocumentCategory,
                        })
                      }
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    >
                      {ADDITIONAL_CATEGORIES.map((c) => (
                        <option
                          key={c.value}
                          value={c.value}
                          disabled={
                            usedAdditionalCategories.has(c.value) &&
                            c.value !== item.targetDocumentCategory
                          }
                        >
                          {c.label}
                        </option>
                      ))}
                    </select>
                  </div>
                  <button
                    type="button"
                    onClick={() => removeItem(idx)}
                    aria-label="Remove additional document request"
                    className="mt-5 p-1.5 rounded-lg text-content-secondary hover:text-rose-600 dark:hover:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30 transition-colors"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>

                <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                  <div>
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Reason *
                    </label>
                    <textarea
                      rows={2}
                      maxLength={500}
                      value={item.reason}
                      onChange={(e) =>
                        updateItem(idx, { reason: e.target.value })
                      }
                      placeholder="e.g., Representative authorization required"
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    />
                    <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                      {item.reason.length} / 500
                    </div>
                  </div>
                  <div>
                    <label className="block text-[11px] font-semibold text-content-secondary mb-1">
                      Upload Instructions *
                    </label>
                    <textarea
                      rows={2}
                      maxLength={1000}
                      value={item.instructions}
                      onChange={(e) =>
                        updateItem(idx, { instructions: e.target.value })
                      }
                      placeholder="e.g., Upload a signed letter on institution letterhead"
                      className="w-full rounded-lg border border-line bg-surface px-3 py-1.5 text-xs text-content-primary placeholder:text-content-secondary focus:outline-none focus:ring-2 focus:ring-primary/30"
                    />
                    <div className="text-right text-[10px] font-mono text-content-secondary mt-0.5">
                      {item.instructions.length} / 1000
                    </div>
                  </div>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};
