import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import {
  curriculumCreateSchema,
  type CurriculumCreateFormValues,
} from '@/schemas/academicSchemas';
import { getAcademicErrorMessage, isStaleVersionConflict } from '@/hooks/useAcademic';
import type { CurriculumStatus } from '@/types/academic';

interface CloneCurriculumModalProps {
  isOpen: boolean;
  onClose: () => void;
  source: {
    id: number;
    versionLabel: string;
    versionNumber: number;
    status: CurriculumStatus;
    version: number;
  } | null;
  onSubmitClone: (versionLabel: string, capturedSourceVersion?: number) => Promise<unknown>;
  onRefreshAuthoritative?: () => Promise<unknown>;
  isPending: boolean;
}

export const CloneCurriculumModal: React.FC<CloneCurriculumModalProps> = ({
  isOpen,
  onClose,
  source,
  onSubmitClone,
  onRefreshAuthoritative,
  isPending,
}) => {
  const [capturedSourceVersion, setCapturedSourceVersion] = useState<number | undefined>(undefined);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);
  const [pendingReconcile, setPendingReconcile] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CurriculumCreateFormValues>({
    resolver: zodResolver(curriculumCreateSchema),
    defaultValues: { versionLabel: '' },
  });

  useEffect(() => {
    if (isOpen && source) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      setCapturedSourceVersion(source.status === 'DRAFT' ? source.version : undefined);
      reset({ versionLabel: `${source.versionLabel} (Copy)` });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, source?.id]);

  useEffect(() => {
    if (isOpen && pendingReconcile && source) {
      setCapturedSourceVersion(source.status === 'DRAFT' ? source.version : undefined);
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Source curriculum reconciled to "${source.versionLabel}" (v${source.versionNumber}, rev ${source.version}). Review the source details and version label before cloning.`
      );
    }
  }, [isOpen, pendingReconcile, source]);

  const handleRefreshRevision = async () => {
    if (!onRefreshAuthoritative || !source) return;
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: CurriculumCreateFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    try {
      await onSubmitClone(values.versionLabel, capturedSourceVersion);
      onClose();
    } catch (err) {
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        if (onRefreshAuthoritative) {
          await onRefreshAuthoritative();
        }
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to clone curriculum.'));
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title="Clone Curriculum Version"
      description={
        source
          ? `Deep-copies "${source.versionLabel}" (v${source.versionNumber}) with all semesters, elective groups, and historical snapshots into a new DRAFT.`
          : undefined
      }
      size="md"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {source && (
          <div className="rounded-lg border border-line bg-subtle px-3 py-2 text-xs text-content-secondary">
            <span className="font-semibold text-content-primary">Source:</span>{' '}
            {source.versionLabel} (v{source.versionNumber}) · {source.status}
            {capturedSourceVersion !== undefined ? ` · captured rev ${capturedSourceVersion}` : ''}
          </div>
        )}
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && source && (
                <div className="flex items-center justify-between gap-2 text-xs">
                  <span>Source changed to v{source.version}.</span>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    onClick={handleRefreshRevision}
                  >
                    Use Latest Revision (v{source.version})
                  </Button>
                </div>
              )}
            </div>
          </Alert>
        )}

        <Input
          label="New Draft Version Label"
          required
          disabled={isPending}
          placeholder="e.g., Curriculum 2027"
          error={errors.versionLabel?.message}
          {...register('versionLabel')}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isPending} disabled={isStaleConflict}>
            Clone to New Draft
          </Button>
        </div>
      </form>
    </Modal>
  );
};
