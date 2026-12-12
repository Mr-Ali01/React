import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import {
  curriculumCreateSchema,
  curriculumEditSchema,
  type CurriculumCreateFormValues,
  type CurriculumEditFormValues,
} from '@/schemas/academicSchemas';
import { getAcademicErrorMessage, isStaleVersionConflict } from '@/hooks/useAcademic';

interface CurriculumFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  mode: 'create' | 'edit';
  initialData?: {
    id: number;
    versionLabel: string;
    durationSemesters: number;
    version: number;
  } | null;
  onSubmitCreate?: (values: CurriculumCreateFormValues) => Promise<{ id: number }>;
  onCreated?: (id: number) => void;
  onSubmitUpdate?: (values: CurriculumEditFormValues, capturedVersion: number) => Promise<unknown>;
  onRefreshAuthoritative?: () => Promise<unknown>;
  isPending: boolean;
}

export const CurriculumFormModal: React.FC<CurriculumFormModalProps> = ({
  isOpen,
  onClose,
  mode,
  initialData,
  onSubmitCreate,
  onCreated,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = mode === 'edit' && Boolean(initialData);
  const [capturedVersion, setCapturedVersion] = useState<number>(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const form = useForm<CurriculumEditFormValues>({
    resolver: zodResolver(isEdit ? curriculumEditSchema : curriculumCreateSchema) as never,
    defaultValues: {
      versionLabel: '',
      durationSemesters: 6,
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      if (isEdit && initialData) {
        setCapturedVersion(initialData.version);
        form.reset({
          versionLabel: initialData.versionLabel,
          durationSemesters: initialData.durationSemesters,
        });
      } else {
        setCapturedVersion(0);
        form.reset({
          versionLabel: '',
          durationSemesters: 6,
        });
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, mode, initialData?.id]);

  useEffect(() => {
    if (isOpen && pendingReconcile && initialData) {
      setCapturedVersion(initialData.version);
      form.reset({
        versionLabel: initialData.versionLabel,
        durationSemesters: initialData.durationSemesters,
      });
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest server revision (v${initialData.version}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, initialData, form]);

  const handleRefreshRevision = async () => {
    if (!onRefreshAuthoritative || !initialData) return;
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: CurriculumEditFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    if (!feedback.begin()) return;
    try {
      let createdId: number | undefined;
      if (isEdit && onSubmitUpdate) {
        await onSubmitUpdate(values, capturedVersion);
      } else if (!isEdit && onSubmitCreate) {
        createdId = (await onSubmitCreate({ versionLabel: values.versionLabel })).id;
      } else {
        return;
      }
      await feedback.saved((isEdit ? 'Curriculum updated successfully' : 'Curriculum created successfully'));
      onClose();
      if (createdId !== undefined) onCreated?.(createdId);
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save curriculum'))) return;
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        if (onRefreshAuthoritative) {
          await onRefreshAuthoritative();
        }
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save curriculum.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={isEdit ? 'Edit Draft Curriculum' : 'Create Curriculum Version'}
      description={
        isEdit
          ? 'Update draft label or semester duration.'
          : 'Creates a new DRAFT curriculum version capturing current course metadata.'
      }
      size="md"
    >
      <form onSubmit={form.handleSubmit(onSubmit)} className="space-y-4">
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && initialData && (
                <div className="flex items-center justify-between gap-2 text-xs">
                  <span>
                    Captured v{capturedVersion}; latest v{initialData.version}.
                  </span>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    onClick={handleRefreshRevision}
                  >
                    Use Latest Revision (v{initialData.version})
                  </Button>
                </div>
              )}
            </div>
          </Alert>
        )}

        <Input
          label="Version Label"
          required
          disabled={isPending}
          placeholder="e.g., Curriculum 2026 (NEP)"
          error={form.formState.errors.versionLabel?.message}
          {...form.register('versionLabel')}
        />

        {isEdit && (
          <Input
            label="Duration (Semesters)"
            type="number"
            min={1}
            max={20}
            required
            disabled={isPending}
            helperText="Cannot be reduced below existing configured semester numbers."
            error={form.formState.errors.durationSemesters?.message}
            {...form.register('durationSemesters')}
          />
        )}

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isPending} disabled={Boolean(feedback.reconciliationMessage) || isStaleConflict}>
            {isEdit ? 'Save Draft Metadata' : 'Create Draft'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
