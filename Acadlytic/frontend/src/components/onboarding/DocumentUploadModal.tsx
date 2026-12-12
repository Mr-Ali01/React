import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useRef, useState } from 'react';
import { FileUp, Upload } from 'lucide-react';
import { Modal } from '@/components/ui/Modal';
import { Select } from '@/components/ui/Select';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { useMyApplication, useUploadDocument } from '@/hooks/useOnboarding';
import {
  ALLOWED_DOCUMENT_EXTENSIONS,
  MAX_DOCUMENT_FILE_SIZE,
  probeFileMagicBytes,
} from '@/schemas/onboardingSchema';
import { DocumentCategory, DocumentResponse } from '@/types';
import { isApiError } from '@/services/api';
import { MANDATORY_DOCUMENT_CATEGORIES } from '@/utils/documentRequirements';

interface DocumentUploadModalProps {
  isOpen: boolean;
  onClose: () => void;
  existingReplacingDoc?: DocumentResponse | null;
  replacesDocumentIdOverride?: number | null;
  initialCategory?: DocumentCategory | null;
  allowedCategories?: DocumentCategory[];
  expectedDraftVersion?: number;
}

const CATEGORY_OPTIONS: { value: DocumentCategory; label: string }[] = [
  {
    value: 'UNIVERSITY_AFFILIATION_CERTIFICATE',
    label: 'University Affiliation Certificate (Required)',
  },
  {
    value: 'AUTHORIZED_SIGNATORY_ID',
    label: 'Authorized Signatory Identity Proof (Required)',
  },
  {
    value: 'INSTITUTION_REGISTRATION_PROOF',
    label: 'Institution Registration Proof (Conditional)',
  },
  {
    value: 'INSTITUTIONAL_AUTHORIZATION_LETTER',
    label: 'Institutional Authorization Letter (Conditional)',
  },
  {
    value: 'ADDITIONAL_SUPPORTING_DOCUMENT',
    label: 'Additional Supporting Document (Conditional)',
  },
];

export const DocumentUploadModal: React.FC<DocumentUploadModalProps> = ({
  isOpen,
  onClose,
  existingReplacingDoc,
  replacesDocumentIdOverride,
  initialCategory,
  allowedCategories,
  expectedDraftVersion,
}) => {
  const feedback = useFormFeedback(isOpen);
  const { data: appData } = useMyApplication();
  const effectiveAllowed = React.useMemo(() => {
    const base = new Set<DocumentCategory>(
      allowedCategories && allowedCategories.length > 0
        ? allowedCategories
        : MANDATORY_DOCUMENT_CATEGORIES
    );
    if (existingReplacingDoc?.documentCategory) {
      base.add(existingReplacingDoc.documentCategory);
    }
    if (initialCategory) {
      base.add(initialCategory);
    }
    return base;
  }, [allowedCategories, existingReplacingDoc, initialCategory]);

  const filteredCategoryOptions = React.useMemo(
    () => CATEGORY_OPTIONS.filter((opt) => effectiveAllowed.has(opt.value)),
    [effectiveAllowed]
  );

  const { mutateAsync: uploadDocument, isPending } = useUploadDocument();
  const fileInputRef = useRef<HTMLInputElement>(null);

  const [category, setCategory] = useState<DocumentCategory>(
    existingReplacingDoc?.documentCategory ||
      initialCategory ||
      'UNIVERSITY_AFFILIATION_CERTIFICATE'
  );
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [validationError, setValidationError] = useState<string | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);

  useEffect(() => {
    if (isOpen) {
      setCategory(
        existingReplacingDoc?.documentCategory ||
          initialCategory ||
          'UNIVERSITY_AFFILIATION_CERTIFICATE'
      );
      setSelectedFile(null);
      setValidationError(null);
      setServerError(null);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  }, [isOpen, existingReplacingDoc, initialCategory]);

  const isReplacing = Boolean(existingReplacingDoc);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setValidationError(null);
    setServerError(null);
    const file = e.target.files?.[0];
    if (!file) {
      setSelectedFile(null);
      return;
    }

    if (file.size > MAX_DOCUMENT_FILE_SIZE) {
      setValidationError(
        `File exceeds maximum allowed size of 10 MB (${(
          file.size /
          (1024 * 1024)
        ).toFixed(2)} MB).`
      );
      setSelectedFile(null);
      return;
    }

    const extension = `.${file.name.split('.').pop()?.toLowerCase()}`;
    if (!ALLOWED_DOCUMENT_EXTENSIONS.includes(extension)) {
      setValidationError(
        `Invalid file extension "${extension}". Allowed: ${ALLOWED_DOCUMENT_EXTENSIONS.join(
          ', '
        )}`
      );
      setSelectedFile(null);
      return;
    }

    setSelectedFile(file);
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setValidationError(null);
    setServerError(null);

    if (!selectedFile) {
      setValidationError('Please select a file to upload.');
      return;
    }

    if (!feedback.begin()) return;
    try {
      const magicValid = await probeFileMagicBytes(selectedFile);
      if (!magicValid) {
        setValidationError(
          'File binary header is invalid or corrupted. Please upload a genuine PDF, JPEG, or PNG document.'
        );
        return;
      }

      requireSavedResponse(await uploadDocument({
        documentCategory: category,
        file: selectedFile,
        replacesDocumentId: existingReplacingDoc?.id ?? replacesDocumentIdOverride ?? undefined,
        expectedDraftVersion: expectedDraftVersion ?? appData?.currentRevision?.draftVersion ?? 0,
      }));
      await feedback.saved(isReplacing ? 'Document replaced successfully' : 'Document uploaded successfully');
      setSelectedFile(null);
      if (fileInputRef.current) fileInputRef.current.value = '';
      onClose();
    } catch (err) {
      const message = isApiError(err) ? err.message : 'An unexpected error occurred during upload.';
      if (await feedback.failed(err, 'Unable to upload document', message)) setServerError(message);
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      formFeedback={feedback}
      onClose={onClose}
      title={
        isReplacing
          ? `Replace Document: ${existingReplacingDoc?.originalFilename}`
          : 'Upload Verification Document'
      }
      description={
        isReplacing
          ? `Uploading a new file will replace document "${existingReplacingDoc?.originalFilename}". The previous version remains archived in the revision lineage.`
          : 'Upload institutional credentials for Super Admin review. Supported formats: PDF, JPG, JPEG, PNG up to 10 MB.'
      }
      size="md"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {validationError && (
          <Alert variant="error" title="Validation Error">
            {validationError}
          </Alert>
        )}

        {serverError && (
          <Alert variant="error" title="Upload Failed">
            {serverError}
          </Alert>
        )}

        <Select
          label="Document Category"
          required
          options={filteredCategoryOptions}
          value={category}
          onChange={(e) => setCategory(e.target.value as DocumentCategory)}
          disabled={isReplacing || isPending}
          helperText={
            isReplacing
              ? 'Category cannot be modified when replacing an existing document.'
              : undefined
          }
        />

        <div className="space-y-1.5">
          <label className="block text-sm font-medium text-content-primary select-none">
            Document File <span className="text-rose-500">*</span>
          </label>
          <div className="border-2 border-dashed border-line rounded-xl p-5 text-center hover:bg-subtle/60 transition-colors">
            <input
              ref={fileInputRef}
              type="file"
              id="document-upload-file"
              accept=".pdf,.jpg,.jpeg,.png,application/pdf,image/jpeg,image/png"
              onChange={handleFileChange}
              disabled={isPending}
              className="hidden"
            />
            <label
              htmlFor="document-upload-file"
              className="cursor-pointer flex flex-col items-center justify-center space-y-2"
            >
              <FileUp className="h-8 w-8 text-content-secondary" />
              <div className="text-sm text-content-secondary">
                <span className="font-semibold text-primary hover:text-primary-hover">
                  Click to select file
                </span>{' '}
                or drag and drop
              </div>
              <p className="text-xs text-content-secondary">
                PDF, JPG, JPEG, or PNG up to 10 MB
              </p>
            </label>
          </div>
          {selectedFile && (
            <div className="flex items-center justify-between text-xs bg-subtle border border-line p-2.5 rounded-lg text-content-primary">
              <span className="truncate font-medium">{selectedFile.name}</span>
              <span className="font-mono text-content-secondary ml-2 shrink-0">
                {(selectedFile.size / (1024 * 1024)).toFixed(2)} MB
              </span>
            </div>
          )}
        </div>

        <div className="flex justify-end gap-3 pt-4 border-t border-line">
          <Button
            type="button"
            variant="outline"
            onClick={onClose}
            disabled={isPending}
          >
            Cancel
          </Button>
          <Button
            type="submit"
            variant="primary"
            isLoading={isPending || feedback.busy}
            disabled={!selectedFile || Boolean(feedback.reconciliationMessage)}
          >
            <Upload className="h-3.5 w-3.5 mr-1.5" />
            {isReplacing ? 'Replace Document' : 'Upload Document'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
