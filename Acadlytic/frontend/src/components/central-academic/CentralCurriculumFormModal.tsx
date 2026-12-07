import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import { getCentralAcademicErrorMessage } from './centralAcademicLabels';

const centralCurriculumSchema = z.object({
  versionLabel: z
    .string()
    .trim()
    .min(1, 'Version label is required.')
    .max(64, 'Version label must not exceed 64 characters.'),
  schemeLabel: z
    .string()
    .trim()
    .min(1, 'Scheme label is required.')
    .max(64, 'Scheme label must not exceed 64 characters.'),
  academicYearRef: z.string().trim().max(64, 'Max 64 characters.').optional(),
  durationSemesters: z.coerce.number().int().min(1).max(20),
  syllabusSourceTitle: z.string().trim().max(255, 'Max 255 characters.').optional(),
  syllabusSourceUrl: z.string().trim().max(512, 'Max 512 characters.').optional(),
});

export type CentralCurriculumFormValues = z.infer<typeof centralCurriculumSchema>;

interface CentralCurriculumFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  defaultDurationSemesters: number;
  onSubmit: (values: CentralCurriculumFormValues) => Promise<void>;
  isSubmitting: boolean;
}

export const CentralCurriculumFormModal: React.FC<CentralCurriculumFormModalProps> = ({
  isOpen,
  onClose,
  defaultDurationSemesters,
  onSubmit,
  isSubmitting,
}) => {
  const [submitError, setSubmitError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CentralCurriculumFormValues>({
    resolver: zodResolver(centralCurriculumSchema),
    defaultValues: {
      versionLabel: '',
      schemeLabel: '',
      academicYearRef: '',
      durationSemesters: defaultDurationSemesters,
      syllabusSourceTitle: '',
      syllabusSourceUrl: '',
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      reset({
        versionLabel: '',
        schemeLabel: '',
        academicYearRef: '',
        durationSemesters: defaultDurationSemesters,
        syllabusSourceTitle: '',
        syllabusSourceUrl: '',
      });
    }
  }, [isOpen, defaultDurationSemesters, reset]);

  const handleFormSubmit = async (values: CentralCurriculumFormValues) => {
    setSubmitError(null);
    try {
      await onSubmit(values);
      onClose();
    } catch (err) {
      setSubmitError(
        getCentralAcademicErrorMessage(err, 'Failed to create central curriculum template.')
      );
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={onClose}
      title="New Central Curriculum Version"
      description="Create a DRAFT central curriculum template for this course."
      size="lg"
    >
      <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
        {submitError && <Alert variant="error">{submitError}</Alert>}

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Version Label *"
            placeholder="e.g. CBCS 2024-25 v1"
            disabled={isSubmitting}
            error={errors.versionLabel?.message}
            {...register('versionLabel')}
          />
          <Input
            label="Scheme Label *"
            placeholder="e.g. CBCS, NEP-2020"
            disabled={isSubmitting}
            error={errors.schemeLabel?.message}
            {...register('schemeLabel')}
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Academic Year Reference"
            placeholder="e.g. 2024-25"
            disabled={isSubmitting}
            error={errors.academicYearRef?.message}
            {...register('academicYearRef')}
          />
          <Input
            label="Duration (Semesters) *"
            type="number"
            min={1}
            max={20}
            disabled={isSubmitting}
            error={errors.durationSemesters?.message}
            {...register('durationSemesters')}
          />
        </div>

        <Input
          label="Official Syllabus Source Title"
          placeholder="e.g. Osmania University BCA CBCS Syllabus 2024"
          disabled={isSubmitting}
          error={errors.syllabusSourceTitle?.message}
          {...register('syllabusSourceTitle')}
        />

        <Input
          label="Official Syllabus Source URL"
          placeholder="https://..."
          disabled={isSubmitting}
          error={errors.syllabusSourceUrl?.message}
          {...register('syllabusSourceUrl')}
        />

        <div className="flex justify-end gap-2 pt-3 border-t border-line">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isSubmitting}>
            Create Draft Template
          </Button>
        </div>
      </form>
    </Modal>
  );
};
