import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import { getCentralAcademicErrorMessage, UNIVERSITY_TYPE_LABELS } from './centralAcademicLabels';
import type { UniversityResponse, UniversityType } from '@/types/centralAcademic';

const universitySchema = z.object({
  code: z
    .string()
    .trim()
    .min(2, 'University code must be at least 2 characters.')
    .max(32, 'University code must not exceed 32 characters.')
    .regex(/^[A-Za-z0-9_-]+$/, 'Code may contain only letters, numbers, underscores, or hyphens.'),
  name: z
    .string()
    .trim()
    .min(2, 'University name is required.')
    .max(200, 'University name must not exceed 200 characters.'),
  shortName: z.string().trim().max(64, 'Short name must not exceed 64 characters.').optional(),
  location: z.string().trim().max(200, 'Location must not exceed 200 characters.').optional(),
  universityType: z.enum(['STATE', 'CENTRAL', 'DEEMED', 'PRIVATE', 'AUTONOMOUS', 'OTHER']),
});

export type UniversityFormValues = z.infer<typeof universitySchema>;

interface UniversityFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  initialUniversity?: UniversityResponse | null;
  onSubmit: (values: UniversityFormValues) => Promise<void>;
  isSubmitting: boolean;
}

const UNIVERSITY_TYPE_OPTIONS = (Object.keys(UNIVERSITY_TYPE_LABELS) as UniversityType[]).map(
  (value) => ({ value, label: UNIVERSITY_TYPE_LABELS[value] })
);

export const UniversityFormModal: React.FC<UniversityFormModalProps> = ({
  isOpen,
  onClose,
  initialUniversity,
  onSubmit,
  isSubmitting,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(initialUniversity);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<UniversityFormValues>({
    resolver: zodResolver(universitySchema),
    defaultValues: {
      code: '',
      name: '',
      shortName: '',
      location: '',
      universityType: 'STATE',
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      if (initialUniversity) {
        reset({
          code: initialUniversity.code,
          name: initialUniversity.name,
          shortName: initialUniversity.shortName ?? '',
          location: initialUniversity.location ?? '',
          universityType: initialUniversity.universityType,
        });
      } else {
        reset({
          code: '',
          name: '',
          shortName: '',
          location: '',
          universityType: 'STATE',
        });
      }
    }
  }, [isOpen, initialUniversity, reset]);

  const handleFormSubmit = async (values: UniversityFormValues) => {
    setSubmitError(null);
    if (!feedback.begin()) return;
    try {
      await onSubmit(values);
      await feedback.saved(isEdit ? 'University updated successfully' : 'University created successfully');
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save university'))) return;
      setSubmitError(getCentralAcademicErrorMessage(err, 'Failed to save university.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={onClose}
      title={isEdit ? `Edit University — ${initialUniversity?.code}` : 'Add University'}
      description={
        isEdit
          ? 'Update university master metadata. University code is immutable after creation.'
          : 'Create an authoritative university record for central catalog and college affiliation governance.'
      }
      size="lg"
    >
      <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
        {submitError && <Alert variant="error">{submitError}</Alert>}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="University Code *"
            placeholder="e.g. OU, JNTUH"
            disabled={isEdit || isSubmitting}
            error={errors.code?.message}
            {...register('code')}
          />
          <Select
            label="University Type *"
            options={UNIVERSITY_TYPE_OPTIONS}
            disabled={isSubmitting}
            error={errors.universityType?.message}
            {...register('universityType')}
          />
        </div>

        <Input
          label="University Legal Name *"
          placeholder="e.g. Osmania University"
          disabled={isSubmitting}
          error={errors.name?.message}
          {...register('name')}
        />

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Short Name"
            placeholder="e.g. OU"
            disabled={isSubmitting}
            error={errors.shortName?.message}
            {...register('shortName')}
          />
          <Input
            label="Location"
            placeholder="e.g. Hyderabad, Telangana"
            disabled={isSubmitting}
            error={errors.location?.message}
            {...register('location')}
          />
        </div>

        <div className="flex justify-end gap-2 pt-3 border-t border-line">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isSubmitting} disabled={Boolean(feedback.reconciliationMessage)}>
            {isEdit ? 'Save Changes' : 'Create University'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
