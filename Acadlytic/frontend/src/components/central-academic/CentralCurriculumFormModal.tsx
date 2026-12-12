import { useFormFeedback } from '@/hooks/useFormFeedback';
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
  universityId: z.string().optional(),
  platformDefault: z.boolean().optional(),
  syllabusSourceTitle: z.string().trim().max(255, 'Max 255 characters.').optional(),
  syllabusSourceUrl: z.string().trim().max(512, 'Max 512 characters.').optional(),
});

export type CentralCurriculumFormValues = z.infer<typeof centralCurriculumSchema>;

interface CentralCurriculumFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  defaultDurationSemesters: number;
  universities?: Array<{ id: number; code: string; name: string }>;
  defaultUniversityId?: number | null;
  onSubmit: (values: CentralCurriculumFormValues) => Promise<{ id: number }>;
  onSaved?: (id: number) => void;
  isSubmitting: boolean;
}

export const CentralCurriculumFormModal: React.FC<CentralCurriculumFormModalProps> = ({
  isOpen,
  onClose,
  defaultDurationSemesters,
  universities = [],
  defaultUniversityId = null,
  onSubmit,
  onSaved,
  isSubmitting,
}) => {
  const feedback = useFormFeedback(isOpen);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors },
  } = useForm<CentralCurriculumFormValues>({
    resolver: zodResolver(centralCurriculumSchema),
    defaultValues: {
      versionLabel: '',
      schemeLabel: '',
      academicYearRef: '',
      durationSemesters: defaultDurationSemesters,
      universityId: defaultUniversityId ? String(defaultUniversityId) : '',
      platformDefault: !defaultUniversityId,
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
        universityId: defaultUniversityId ? String(defaultUniversityId) : '',
        platformDefault: !defaultUniversityId,
        syllabusSourceTitle: '',
        syllabusSourceUrl: '',
      });
    }
  }, [isOpen, defaultDurationSemesters, defaultUniversityId, reset]);

  const watchedUniversityId = watch('universityId');

  useEffect(() => {
    if (watchedUniversityId) {
      setValue('platformDefault', false);
    }
  }, [watchedUniversityId, setValue]);

  const handleFormSubmit = async (values: CentralCurriculumFormValues) => {
    setSubmitError(null);
    if (!feedback.begin()) return;
    try {
      const { id } = await onSubmit(values);
      await feedback.saved('Central curriculum created successfully');
      onClose();
      onSaved?.(id);
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save central curriculum'))) return;
      setSubmitError(
        getCentralAcademicErrorMessage(err, 'Failed to create central curriculum template.')
      );
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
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

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div>
            <label className="block text-sm font-medium text-content-primary mb-1.5">
              University Scope (Optional)
            </label>
            <select
              disabled={isSubmitting}
              className="w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary"
              {...register('universityId')}
            >
              <option value="">Global / Platform Template</option>
              {universities.map((u) => (
                <option key={u.id} value={String(u.id)}>
                  {u.code} — {u.name}
                </option>
              ))}
            </select>
          </div>
          <label className="flex items-center gap-2 pt-6 text-sm text-content-primary cursor-pointer">
            <input
              type="checkbox"
              disabled={isSubmitting || Boolean(watchedUniversityId)}
              className="h-4 w-4 rounded border-line"
              {...register('platformDefault')}
            />
            <span>
              Mark as Platform Default template
              {watchedUniversityId ? ' (global templates only)' : ''}
            </span>
          </label>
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
          <Button type="submit" isLoading={feedback.busy || isSubmitting} disabled={Boolean(feedback.reconciliationMessage)}>
            Create Draft Template
          </Button>
        </div>
      </form>
    </Modal>
  );
};
