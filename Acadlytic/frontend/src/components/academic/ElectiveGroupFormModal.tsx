import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import {
  electiveGroupFormSchema,
  type ElectiveGroupFormInput,
  type ElectiveGroupFormValues,
} from '@/schemas/academicSchemas';
import {
  getAcademicErrorMessage,
  isCurriculumRefreshError,
  isStaleVersionConflict,
} from '@/hooks/useAcademic';
import type { ElectiveGroupResponse } from '@/types/academic';

interface ElectiveGroupFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  semesterNumber: number;
  curriculumVersion: number;
  group: ElectiveGroupResponse | null;
  onSubmitCreate: (
    values: ElectiveGroupFormValues,
    capturedCurriculumVersion: number
  ) => Promise<unknown>;
  onSubmitUpdate: (
    values: ElectiveGroupFormValues,
    capturedCurriculumVersion: number,
    capturedGroupVersion: number
  ) => Promise<unknown>;
  onRefreshAuthoritative: () => Promise<unknown>;
  isPending: boolean;
}

export const ElectiveGroupFormModal: React.FC<ElectiveGroupFormModalProps> = ({
  isOpen,
  onClose,
  semesterNumber,
  curriculumVersion,
  group,
  onSubmitCreate,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(group);
  const [capturedCurriculumVersion, setCapturedCurriculumVersion] = useState(curriculumVersion);
  const [capturedGroupVersion, setCapturedGroupVersion] = useState(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    formState: { errors },
  } = useForm<ElectiveGroupFormInput, unknown, ElectiveGroupFormValues>({
    resolver: zodResolver(electiveGroupFormSchema) as never,
    defaultValues: {
      code: '',
      name: '',
      minSelectCount: 1,
      maxSelectCount: 1,
      requiredCredits: '4.00',
    },
  });

  const minSel = Number(watch('minSelectCount') || 1);
  const maxSel = Number(watch('maxSelectCount') || 1);
  const reqCredits = watch('requiredCredits') || '0.00';

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      setCapturedCurriculumVersion(curriculumVersion);
      if (group) {
        setCapturedGroupVersion(group.version);
        reset({
          code: group.code,
          name: group.name,
          minSelectCount: group.minSelectCount,
          maxSelectCount: group.maxSelectCount,
          requiredCredits: group.requiredCredits.toFixed(2),
        });
      } else {
        setCapturedGroupVersion(0);
        reset({
          code: '',
          name: '',
          minSelectCount: 1,
          maxSelectCount: 1,
          requiredCredits: '4.00',
        });
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, group?.id]);

  useEffect(() => {
    if (isOpen && pendingReconcile) {
      setCapturedCurriculumVersion(curriculumVersion);
      if (group) {
        setCapturedGroupVersion(group.version);
        reset({
          code: group.code,
          name: group.name,
          minSelectCount: group.minSelectCount,
          maxSelectCount: group.maxSelectCount,
          requiredCredits: group.requiredCredits.toFixed(2),
        });
      }
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest revision (v${curriculumVersion}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, curriculumVersion, group, reset]);

  const handleRefreshRevision = async () => {
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: ElectiveGroupFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    if (!feedback.begin()) return;
    try {
      if (isEdit) {
        await onSubmitUpdate(values, capturedCurriculumVersion, capturedGroupVersion);
      } else {
        await onSubmitCreate(values, capturedCurriculumVersion);
      }
      await feedback.saved((isEdit ? 'Elective group updated successfully' : 'Elective group created successfully'));
      onClose();
    } catch (err) {
      if (isCurriculumRefreshError(err)) {
        onClose();
        return;
      }
      if (!(await feedback.failed(err, 'Unable to save elective group'))) return;
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        await onRefreshAuthoritative();
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save elective group.'));
    } finally {
      feedback.end();
    }
  };

  const selectionSummary =
    minSel === maxSel
      ? `Choose ${minSel} ${minSel === 1 ? 'subject' : 'subjects'}`
      : `Choose ${minSel}–${maxSel} subjects`;

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={isEdit ? `Edit Elective Group — ${group?.code}` : `Add Elective Group — Semester ${semesterNumber}`}
      description="Define elective selection rules for this semester and control how required elective credits are calculated."
      size="md"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && (
                <Button type="button" size="sm" variant="secondary" onClick={handleRefreshRevision}>
                  Use Latest Revision (v{curriculumVersion})
                </Button>
              )}
            </div>
          </Alert>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Input
            label="Group Code"
            required
            disabled={isPending}
            placeholder="e.g., OEG-A"
            error={errors.code?.message}
            {...register('code')}
          />

          <Input
            label="Group Name"
            required
            disabled={isPending}
            placeholder="e.g., Open Elective Group A"
            error={errors.name?.message}
            {...register('name')}
          />

          <Input
            label="Minimum Selections"
            type="number"
            min={1}
            required
            disabled={isPending}
            error={errors.minSelectCount?.message}
            {...register('minSelectCount')}
          />

          <Input
            label="Maximum Selections"
            type="number"
            min={1}
            required
            disabled={isPending}
            error={errors.maxSelectCount?.message}
            {...register('maxSelectCount')}
          />
        </div>

        <Input
          label="Required Credits"
          required
          disabled={isPending}
          placeholder="e.g., 4.00"
          error={errors.requiredCredits?.message}
          {...register('requiredCredits')}
        />

        <Alert variant="info">
          <ul className="list-disc pl-4 space-y-0.5 text-xs">
            <li>Required credits contribute to semester required totals.</li>
            <li>Available elective credits are calculated from assigned elective subjects.</li>
            <li>Publishing will validate that the configured selection rules are achievable.</li>
          </ul>
        </Alert>

        <div className="flex items-center justify-between rounded-lg border border-line bg-subtle px-3 py-2 text-xs">
          <span>
            <span className="text-content-secondary">Selection Rule: </span>
            <strong className="text-content-primary">{selectionSummary}</strong>
          </span>
          <span>
            <span className="text-content-secondary">Required Credits: </span>
            <strong className="text-content-primary">{reqCredits}</strong>
          </span>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isPending} disabled={Boolean(feedback.reconciliationMessage) || isStaleConflict}>
            Save Elective Group
          </Button>
        </div>
      </form>
    </Modal>
  );
};
