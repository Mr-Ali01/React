import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import { semesterFormSchema, type SemesterFormValues } from '@/schemas/academicSchemas';
import {
  getAcademicErrorMessage,
  isCurriculumRefreshError,
  isStaleVersionConflict,
} from '@/hooks/useAcademic';
import type { SemesterDetailResponse } from '@/types/academic';

interface SemesterFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  curriculumDuration: number;
  curriculumVersion: number;
  suggestedNumber: number;
  semester: SemesterDetailResponse | null;
  onSubmitCreate: (values: SemesterFormValues, capturedCurriculumVersion: number) => Promise<unknown>;
  onSubmitUpdate: (
    values: SemesterFormValues,
    capturedCurriculumVersion: number,
    capturedSemesterVersion: number
  ) => Promise<unknown>;
  onRefreshAuthoritative: () => Promise<unknown>;
  isPending: boolean;
}

export const SemesterFormModal: React.FC<SemesterFormModalProps> = ({
  isOpen,
  onClose,
  curriculumDuration,
  curriculumVersion,
  suggestedNumber,
  semester,
  onSubmitCreate,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(semester);
  const [capturedCurriculumVersion, setCapturedCurriculumVersion] = useState(curriculumVersion);
  const [capturedSemesterVersion, setCapturedSemesterVersion] = useState(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<SemesterFormValues>({
    resolver: zodResolver(semesterFormSchema),
    defaultValues: { semesterNumber: suggestedNumber, name: `Semester ${suggestedNumber}` },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      setCapturedCurriculumVersion(curriculumVersion);
      if (semester) {
        setCapturedSemesterVersion(semester.version);
        reset({ semesterNumber: semester.semesterNumber, name: semester.name });
      } else {
        setCapturedSemesterVersion(0);
        reset({ semesterNumber: suggestedNumber, name: `Semester ${suggestedNumber}` });
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, semester?.id]);

  useEffect(() => {
    if (isOpen && pendingReconcile) {
      setCapturedCurriculumVersion(curriculumVersion);
      if (semester) {
        setCapturedSemesterVersion(semester.version);
        reset({ semesterNumber: semester.semesterNumber, name: semester.name });
      }
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest revision (v${curriculumVersion}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, curriculumVersion, semester, reset]);

  const handleRefreshRevision = async () => {
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: SemesterFormValues) => {
    if (values.semesterNumber > curriculumDuration) {
      setSubmitError(`Semester number must not exceed curriculum duration (${curriculumDuration}).`);
      return;
    }
    setSubmitError(null);
    setIsStaleConflict(false);
    if (!feedback.begin()) return;
    try {
      if (isEdit) {
        await onSubmitUpdate(values, capturedCurriculumVersion, capturedSemesterVersion);
      } else {
        await onSubmitCreate(values, capturedCurriculumVersion);
      }
      await feedback.saved((isEdit ? 'Semester updated successfully' : 'Semester created successfully'));
      onClose();
    } catch (err) {
      if (isCurriculumRefreshError(err)) {
        onClose();
        return;
      }
      if (!(await feedback.failed(err, 'Unable to save semester'))) return;
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        await onRefreshAuthoritative();
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save semester.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={isEdit ? `Edit Semester ${semester?.semesterNumber}` : 'Add Semester'}
      description={`Configure semester number (1–${curriculumDuration}) and display name.`}
      size="sm"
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

        <Input
          label="Semester Number"
          type="number"
          min={1}
          max={curriculumDuration}
          required
          disabled={isPending}
          error={errors.semesterNumber?.message}
          {...register('semesterNumber')}
        />

        <Input
          label="Semester Name"
          required
          disabled={isPending}
          placeholder="e.g., Semester 1"
          error={errors.name?.message}
          {...register('name')}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isPending} disabled={Boolean(feedback.reconciliationMessage) || isStaleConflict}>
            {isEdit ? 'Save Semester' : 'Add Semester'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
