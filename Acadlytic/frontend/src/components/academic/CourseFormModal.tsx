import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import { courseFormSchema, type CourseFormValues } from '@/schemas/academicSchemas';
import { getAcademicErrorMessage, isStaleVersionConflict } from '@/hooks/useAcademic';
import type { CourseDetailResponse } from '@/types/academic';

interface CourseFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  course: CourseDetailResponse | null;
  onSubmitCreate: (values: CourseFormValues) => Promise<unknown>;
  onSubmitUpdate: (values: CourseFormValues, capturedVersion: number) => Promise<unknown>;
  onRefreshAuthoritative?: () => Promise<unknown>;
  isPending: boolean;
}

const DEGREE_OPTIONS = [
  { value: 'UG', label: 'Undergraduate (UG)' },
  { value: 'PG', label: 'Postgraduate (PG)' },
  { value: 'DIPLOMA', label: 'Diploma' },
  { value: 'CERTIFICATE', label: 'Certificate' },
];

export const CourseFormModal: React.FC<CourseFormModalProps> = ({
  isOpen,
  onClose,
  course,
  onSubmitCreate,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(course);
  const codeLocked = Boolean(course && course.curricula.length > 0);
  const [capturedVersion, setCapturedVersion] = useState<number>(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CourseFormValues>({
    resolver: zodResolver(courseFormSchema),
    defaultValues: {
      code: '',
      name: '',
      degreeType: 'UG',
      durationSemesters: 6,
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      if (course) {
        setCapturedVersion(course.version);
        reset({
          code: course.code,
          name: course.name,
          degreeType: course.degreeType,
          durationSemesters: course.durationSemesters,
        });
      } else {
        setCapturedVersion(0);
        reset({
          code: '',
          name: '',
          degreeType: 'UG',
          durationSemesters: 6,
        });
      }
    }
    // Intentionally capture version only when modal opens or target course ID changes (IG-5.3-01)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, course?.id]);

  useEffect(() => {
    if (isOpen && pendingReconcile && course) {
      setCapturedVersion(course.version);
      reset({
        code: course.code,
        name: course.name,
        degreeType: course.degreeType,
        durationSemesters: course.durationSemesters,
      });
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest server revision (v${course.version}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, course, reset]);

  const handleRefreshRevision = async () => {
    if (!onRefreshAuthoritative || !course) return;
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: CourseFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    if (!feedback.begin()) return;
    try {
      if (isEdit) {
        await onSubmitUpdate(values, capturedVersion);
      } else {
        await onSubmitCreate(values);
      }
      await feedback.saved((isEdit ? 'Course updated successfully' : 'Course created successfully'));
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save course'))) return;
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        if (onRefreshAuthoritative) {
          await onRefreshAuthoritative();
        }
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save course.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={isEdit ? `Edit Course — ${course?.code}` : 'Add Course'}
      description={
        isEdit
          ? 'Update course metadata. Existing curriculum snapshots and durations remain unchanged.'
          : 'Create a new degree course for your college.'
      }
      size="md"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && course && (
                <div className="flex items-center justify-between gap-2 text-xs">
                  <span>
                    Captured v{capturedVersion}; latest server v{course.version}.
                  </span>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    onClick={handleRefreshRevision}
                  >
                    Use Latest Revision (v{course.version})
                  </Button>
                </div>
              )}
            </div>
          </Alert>
        )}

        <Input
          label="Course Code"
          required
          disabled={codeLocked || isPending}
          placeholder="e.g., BCA"
          helperText={
            codeLocked
              ? 'Course code is locked because curriculum versions already exist.'
              : 'Normalized to uppercase; unique per college.'
          }
          error={errors.code?.message}
          {...register('code')}
        />

        <Input
          label="Course Name"
          required
          disabled={isPending}
          placeholder="e.g., Bachelor of Computer Applications"
          error={errors.name?.message}
          {...register('name')}
        />

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Select
            label="Degree Level"
            required
            disabled={isPending}
            options={DEGREE_OPTIONS}
            error={errors.degreeType?.message}
            {...register('degreeType')}
          />

          <Input
            label="Duration (Semesters)"
            type="number"
            min={1}
            max={20}
            required
            disabled={isPending}
            error={errors.durationSemesters?.message}
            {...register('durationSemesters')}
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isPending} disabled={Boolean(feedback.reconciliationMessage) || isStaleConflict}>
            {isEdit ? 'Save Changes' : 'Create Course'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
