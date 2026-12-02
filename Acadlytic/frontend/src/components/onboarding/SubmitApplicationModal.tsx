import React from 'react';
import { CheckCircle2, Lock, Send } from 'lucide-react';
import { Modal } from '@/components/ui/Modal';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { OnboardingChecklistResponse } from '@/types';

interface SubmitApplicationModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: () => void;
  isSubmitting: boolean;
  versionNumber: number;
  checklist: OnboardingChecklistResponse;
  error?: string | null;
}

export const SubmitApplicationModal: React.FC<SubmitApplicationModalProps> = ({
  isOpen,
  onClose,
  onSubmit,
  isSubmitting,
  versionNumber,
  error,
}) => {
  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title={`Submit Application for Review (v${versionNumber})`}
      size="md"
    >
      <div className="space-y-4">
        {/* Warning Callout */}
        <div className="bg-amber-50 dark:bg-amber-950/35 border border-amber-200 dark:border-amber-800/60 rounded-lg p-3.5 flex items-start gap-3 text-amber-900 dark:text-amber-200 text-sm">
          <Lock className="h-5 w-5 text-amber-600 dark:text-amber-400 mt-0.5 shrink-0" />
          <div className="space-y-1">
            <p className="font-semibold">Irrevocable Submission & Review Lock</p>
            <p className="text-xs text-amber-800 dark:text-amber-300/90 leading-relaxed">
              Once submitted, your application and uploaded documents will be
              <strong> locked and frozen</strong>. You will not be able to edit profile details, upload new documents, or delete files until the Super Admin team completes their review.
            </p>
          </div>
        </div>

        {/* Verification Requirements Check */}
        <div className="space-y-2 bg-subtle border border-line rounded-lg p-3 text-xs text-content-secondary">
          <p className="font-semibold text-content-primary uppercase tracking-wider text-[11px]">
            Requirements Verified:
          </p>
          <div className="space-y-1.5">
            <div className="flex items-center gap-2">
              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
              <span>College Owner email verified</span>
            </div>
            <div className="flex items-center gap-2">
              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
              <span>Institutional profile complete</span>
            </div>
            <div className="flex items-center gap-2">
              <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400" />
              <span>Mandatory verification documents uploaded</span>
            </div>
          </div>
        </div>

        <p className="text-xs text-content-secondary">
          Are you sure you want to proceed and submit Revision v{versionNumber} for official verification?
        </p>

        {error && (
          <Alert variant="error" title="Submission Failed">
            {error}
          </Alert>
        )}

        {/* Action Buttons */}
        <div className="flex justify-end gap-3 pt-4 border-t border-line">
          <Button
            type="button"
            variant="outline"
            onClick={onClose}
            disabled={isSubmitting}
          >
            Cancel
          </Button>
          <Button
            type="button"
            variant="primary"
            onClick={onSubmit}
            isLoading={isSubmitting}
          >
            <Send className="h-3.5 w-3.5 mr-1.5" />
            Confirm & Submit
          </Button>
        </div>
      </div>
    </Modal>
  );
};
