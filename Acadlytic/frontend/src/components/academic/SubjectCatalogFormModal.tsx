import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import {
  subjectCatalogFormSchema,
  type SubjectCatalogFormValues,
} from '@/schemas/academicSchemas';
import { getAcademicErrorMessage, isStaleVersionConflict } from '@/hooks/useAcademic';
import type { AcademicUnitType, SubjectResponse } from '@/types/academic';

interface SubjectCatalogFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  subject: SubjectResponse | null;
  initialUnitType?: AcademicUnitType;
  onSubmitCreate: (values: SubjectCatalogFormValues) => Promise<unknown>;
  onSubmitUpdate: (values: SubjectCatalogFormValues, capturedVersion: number) => Promise<unknown>;
  onRefreshAuthoritative?: () => Promise<unknown>;
  isPending: boolean;
}

const UNIT_TYPE_OPTIONS = [
  { value: 'THEORY', label: 'Theory' },
  { value: 'LAB', label: 'Lab' },
  { value: 'PRACTICAL', label: 'Practical' },
  { value: 'PROJECT', label: 'Project' },
  { value: 'SEMINAR', label: 'Seminar' },
];

export const SubjectCatalogFormModal: React.FC<SubjectCatalogFormModalProps> = ({
  isOpen,
  onClose,
  subject,
  initialUnitType = 'THEORY',
  onSubmitCreate,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(subject);
  const [capturedVersion, setCapturedVersion] = useState(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<SubjectCatalogFormValues>({
    resolver: zodResolver(subjectCatalogFormSchema),
    defaultValues: { code: '', name: '', defaultUnitType: initialUnitType },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      if (subject) {
        setCapturedVersion(subject.version);
        reset({
          code: subject.code,
          name: subject.name,
          defaultUnitType: subject.defaultUnitType,
        });
      } else {
        setCapturedVersion(0);
        reset({ code: '', name: '', defaultUnitType: initialUnitType });
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, subject?.id, initialUnitType]);

  useEffect(() => {
    if (isOpen && pendingReconcile && subject) {
      setCapturedVersion(subject.version);
      reset({
        code: subject.code,
        name: subject.name,
        defaultUnitType: subject.defaultUnitType,
      });
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest revision (v${subject.version}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, subject, reset]);

  const handleRefreshRevision = async () => {
    if (!onRefreshAuthoritative || !subject) return;
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: SubjectCatalogFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    if (!feedback.begin()) return;
    try {
      if (isEdit) {
        await onSubmitUpdate(values, capturedVersion);
      } else {
        await onSubmitCreate(values);
      }
      await feedback.saved((isEdit ? 'Subject updated successfully' : 'Subject created successfully'));
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save subject'))) return;
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        if (onRefreshAuthoritative) {
          await onRefreshAuthoritative();
        }
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save catalog item.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={
        isEdit
          ? `Edit Catalog Item — ${subject?.code}`
          : initialUnitType === 'LAB'
            ? 'Add Lab to Catalog'
            : 'Add Subject to Catalog'
      }
      description="Catalog items are reusable across courses and curricula. New local subjects or labs are immediately usable in your college, and if no global match exists, a catalog contribution request is automatically suggested for Super Admin review."
      size="md"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && subject && (
                <Button type="button" size="sm" variant="secondary" onClick={handleRefreshRevision}>
                  Use Latest Revision (v{subject.version})
                </Button>
              )}
            </div>
          </Alert>
        )}

        <Input
          label="Catalog Code"
          required
          disabled={isPending}
          placeholder={initialUnitType === 'LAB' ? 'e.g., CSL101' : 'e.g., CS101'}
          helperText="Code changes are rejected if curriculum assignments already reference this item."
          error={errors.code?.message}
          {...register('code')}
        />

        <Input
          label="Subject / Lab Name"
          required
          disabled={isPending}
          placeholder={initialUnitType === 'LAB' ? 'e.g., Programming Lab' : 'e.g., Programming Fundamentals'}
          error={errors.name?.message}
          {...register('name')}
        />

        <Select
          label="Academic Unit Type"
          required
          disabled={isPending}
          options={UNIT_TYPE_OPTIONS}
          error={errors.defaultUnitType?.message}
          {...register('defaultUnitType')}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isPending} disabled={Boolean(feedback.reconciliationMessage) || isStaleConflict}>
            {isEdit ? 'Save Changes' : initialUnitType === 'LAB' ? 'Create Lab' : 'Create Subject'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
