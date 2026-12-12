import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import { getCentralAcademicErrorMessage, UNIT_TYPE_LABELS } from './centralAcademicLabels';
import type { AcademicUnitType } from '@/types/academic';
import type { CentralSubjectResponse, UniversityResponse } from '@/types/centralAcademic';

const centralSubjectSchema = z.object({
  universityId: z
    .union([z.coerce.number().int().positive(), z.literal(''), z.null(), z.undefined()])
    .optional(),
  officialCode: z
    .string()
    .trim()
    .min(2, 'Official code must be at least 2 characters.')
    .max(32, 'Official code must not exceed 32 characters.')
    .regex(/^[A-Za-z0-9_-]+$/, 'Code may contain only letters, numbers, underscores, or hyphens.'),
  officialName: z
    .string()
    .trim()
    .min(2, 'Official subject name is required.')
    .max(200, 'Official subject name must not exceed 200 characters.'),
  contextKey: z
    .string()
    .trim()
    .min(1, 'Context key is required (e.g. BCA_SEM1 or COMMON).')
    .max(64, 'Context key must not exceed 64 characters.'),
  defaultUnitType: z.enum(['THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR']),
});

export type CentralSubjectFormValues = z.infer<typeof centralSubjectSchema>;

interface CentralSubjectFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  universities: UniversityResponse[];
  defaultUniversityId?: number;
  defaultUnitType?: AcademicUnitType;
  initialSubject?: CentralSubjectResponse | null;
  onSubmit: (values: CentralSubjectFormValues) => Promise<void>;
  isSubmitting: boolean;
}

const UNIT_OPTIONS = (Object.keys(UNIT_TYPE_LABELS) as AcademicUnitType[]).map((v) => ({
  value: v,
  label: UNIT_TYPE_LABELS[v],
}));

export const CentralSubjectFormModal: React.FC<CentralSubjectFormModalProps> = ({
  isOpen,
  onClose,
  universities,
  defaultUniversityId,
  defaultUnitType = 'THEORY',
  initialSubject,
  onSubmit,
  isSubmitting,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(initialSubject);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const universityOptions = [
    { value: '', label: 'Global Subject (No specific university)' },
    ...universities.map((u) => ({ value: String(u.id), label: `${u.name} (${u.code})` })),
  ];

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CentralSubjectFormValues>({
    resolver: zodResolver(centralSubjectSchema),
    defaultValues: {
      universityId: defaultUniversityId ?? '',
      officialCode: '',
      officialName: '',
      contextKey: 'COMMON',
      defaultUnitType,
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      if (initialSubject) {
        reset({
          universityId: initialSubject.universityId ?? '',
          officialCode: initialSubject.officialCode,
          officialName: initialSubject.officialName,
          contextKey: initialSubject.contextKey,
          defaultUnitType: initialSubject.defaultUnitType,
        });
      } else {
        reset({
          universityId: defaultUniversityId ?? '',
          officialCode: '',
          officialName: '',
          contextKey: 'COMMON',
          defaultUnitType,
        });
      }
    }
  }, [isOpen, initialSubject, defaultUniversityId, defaultUnitType, reset]);

  const handleFormSubmit = async (values: CentralSubjectFormValues) => {
    setSubmitError(null);
    if (!feedback.begin()) return;
    try {
      await onSubmit(values);
      await feedback.saved(isEdit ? 'Central subject updated successfully' : 'Central subject created successfully');
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save central subject'))) return;
      setSubmitError(getCentralAcademicErrorMessage(err, 'Failed to save central subject.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={onClose}
      title={
        isEdit
          ? `Edit Central Subject — ${initialSubject?.officialCode}`
          : defaultUnitType === 'LAB'
            ? 'Add Central Lab'
            : 'Add Central Subject'
      }
      description="Credits and marks are configured per curriculum assignment, not globally on reusable central subjects."
      size="lg"
    >
      <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
        {submitError && <Alert variant="error">{submitError}</Alert>}

        <Select
          label="University Scope (Optional)"
          options={universityOptions}
          disabled={isEdit || isSubmitting}
          error={errors.universityId?.message}
          {...register('universityId')}
        />

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Official Subject Code *"
            placeholder="e.g. CS101, CSL101"
            disabled={isEdit || isSubmitting}
            error={errors.officialCode?.message}
            {...register('officialCode')}
          />
          <Input
            label="Context Key *"
            placeholder="e.g. BCA_SEM1, COMMON"
            disabled={isEdit || isSubmitting}
            error={errors.contextKey?.message}
            {...register('contextKey')}
          />
        </div>

        <Input
          label="Official Subject / Lab Name *"
          placeholder="e.g. Programming Fundamentals"
          disabled={isSubmitting}
          error={errors.officialName?.message}
          {...register('officialName')}
        />

        <Select
          label="Default Academic Unit Type *"
          options={UNIT_OPTIONS}
          disabled={isSubmitting}
          error={errors.defaultUnitType?.message}
          {...register('defaultUnitType')}
        />

        <div className="flex justify-end gap-2 pt-3 border-t border-line">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isSubmitting} disabled={Boolean(feedback.reconciliationMessage)}>
            {isEdit ? 'Save Changes' : 'Create Subject'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
