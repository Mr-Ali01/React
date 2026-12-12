import { useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { z } from 'zod';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import {
  DEGREE_TYPE_LABELS,
  getCentralAcademicErrorMessage,
  OFFERING_SCOPE_LABELS,
} from './centralAcademicLabels';
import type { CourseDegreeType } from '@/types/academic';
import type {
  CentralCourseOfferingScope,
  CentralCourseResponse,
  UniversityResponse,
} from '@/types/centralAcademic';

const centralCourseSchema = z.object({
  universityId: z
    .union([z.coerce.number().int().positive(), z.literal(''), z.null(), z.undefined()])
    .optional(),
  code: z
    .string()
    .trim()
    .min(2, 'Course code must be at least 2 characters.')
    .max(32, 'Course code must not exceed 32 characters.')
    .regex(/^[A-Za-z0-9_-]+$/, 'Code may contain only letters, numbers, underscores, or hyphens.'),
  name: z
    .string()
    .trim()
    .min(2, 'Course name is required.')
    .max(200, 'Course name must not exceed 200 characters.'),
  degreeType: z.enum(['UG', 'PG', 'DIPLOMA', 'CERTIFICATE']),
  courseFamily: z
    .string()
    .trim()
    .min(1, 'Course family is required.')
    .max(64, 'Course family must not exceed 64 characters.'),
  variantName: z.string().trim().max(200, 'Variant name must not exceed 200 characters.').optional(),
  offeringScope: z.enum(['AFFILIATED_COLLEGE', 'CAMPUS_ONLY', 'AUTONOMOUS', 'ALL']),
  durationSemesters: z.coerce
    .number()
    .int()
    .min(1, 'Duration must be at least 1 semester.')
    .max(20, 'Duration must not exceed 20 semesters.'),
});

export type CentralCourseFormValues = z.infer<typeof centralCourseSchema>;

interface CentralCourseFormModalProps {
  isOpen: boolean;
  onClose: () => void;
  universities: UniversityResponse[];
  defaultUniversityId?: number;
  initialCourse?: CentralCourseResponse | null;
  onSubmit: (values: CentralCourseFormValues) => Promise<void>;
  isSubmitting: boolean;
}

const DEGREE_OPTIONS = (Object.keys(DEGREE_TYPE_LABELS) as CourseDegreeType[]).map((v) => ({
  value: v,
  label: DEGREE_TYPE_LABELS[v],
}));

const SCOPE_OPTIONS = (Object.keys(OFFERING_SCOPE_LABELS) as CentralCourseOfferingScope[]).map(
  (v) => ({
    value: v,
    label: OFFERING_SCOPE_LABELS[v],
  })
);

export const CentralCourseFormModal: React.FC<CentralCourseFormModalProps> = ({
  isOpen,
  onClose,
  universities,
  defaultUniversityId,
  initialCourse,
  onSubmit,
  isSubmitting,
}) => {
  const feedback = useFormFeedback(isOpen);
  const isEdit = Boolean(initialCourse);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const universityOptions = [
    { value: '', label: 'Global Course (No specific university)' },
    ...universities.map((u) => ({ value: String(u.id), label: `${u.name} (${u.code})` })),
  ];

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<CentralCourseFormValues>({
    resolver: zodResolver(centralCourseSchema),
    defaultValues: {
      universityId: defaultUniversityId ?? '',
      code: '',
      name: '',
      degreeType: 'UG',
      courseFamily: '',
      variantName: '',
      offeringScope: 'AFFILIATED_COLLEGE',
      durationSemesters: 6,
    },
  });

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      if (initialCourse) {
        reset({
          universityId: initialCourse.universityId ?? '',
          code: initialCourse.code,
          name: initialCourse.name,
          degreeType: initialCourse.degreeType,
          courseFamily: initialCourse.courseFamily,
          variantName: initialCourse.variantName ?? '',
          offeringScope: initialCourse.offeringScope,
          durationSemesters: initialCourse.durationSemesters,
        });
      } else {
        reset({
          universityId: defaultUniversityId ?? '',
          code: '',
          name: '',
          degreeType: 'UG',
          courseFamily: '',
          variantName: '',
          offeringScope: 'AFFILIATED_COLLEGE',
          durationSemesters: 6,
        });
      }
    }
  }, [isOpen, initialCourse, defaultUniversityId, reset]);

  const handleFormSubmit = async (values: CentralCourseFormValues) => {
    setSubmitError(null);
    if (!feedback.begin()) return;
    try {
      await onSubmit(values);
      await feedback.saved(isEdit ? 'Central course updated successfully' : 'Central course created successfully');
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to save central course'))) return;
      setSubmitError(getCentralAcademicErrorMessage(err, 'Failed to save central course.'));
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal
      formFeedback={feedback}
      isOpen={isOpen}
      onClose={onClose}
      title={isEdit ? `Edit Central Course — ${initialCourse?.code}` : 'Add Central Course'}
      description={
        isEdit
          ? 'Update permitted central course metadata. Course scope, code, degree category, and course family are locked; manage university associations from each University page.'
          : 'Define a globally reusable central course. Optionally associate an initial university or keep it global.'
      }
      size="lg"
    >
      <form onSubmit={handleSubmit(handleFormSubmit)} className="space-y-4">
        {submitError && <Alert variant="error">{submitError}</Alert>}

        <Select
          label={isEdit ? 'Course Ownership Scope' : 'Initial University Association (Optional)'}
          options={universityOptions}
          disabled={isEdit || isSubmitting}
          error={errors.universityId?.message}
          {...register('universityId')}
        />

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Course Code *"
            placeholder="e.g. BCA, BSC_CS"
            disabled={isEdit || isSubmitting}
            error={errors.code?.message}
            {...register('code')}
          />
          <Select
            label="Degree Category *"
            options={DEGREE_OPTIONS}
            disabled={isEdit || isSubmitting}
            error={errors.degreeType?.message}
            {...register('degreeType')}
          />
        </div>

        <Input
          label="Course Name *"
          placeholder="e.g. Bachelor of Computer Applications"
          disabled={isSubmitting}
          error={errors.name?.message}
          {...register('name')}
        />

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Input
            label="Course Family *"
            placeholder="e.g. BCA, BSC"
            disabled={isEdit || isSubmitting}
            error={errors.courseFamily?.message}
            {...register('courseFamily')}
          />
          <Input
            label="Variant Name (Optional)"
            placeholder="e.g. Honours, Data Science"
            disabled={isSubmitting}
            error={errors.variantName?.message}
            {...register('variantName')}
          />
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <Select
            label="Offering Scope *"
            options={SCOPE_OPTIONS}
            disabled={isSubmitting}
            error={errors.offeringScope?.message}
            {...register('offeringScope')}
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

        <div className="flex justify-end gap-2 pt-3 border-t border-line">
          <Button type="button" variant="outline" onClick={onClose} disabled={isSubmitting}>
            Cancel
          </Button>
          <Button type="submit" isLoading={feedback.busy || isSubmitting} disabled={Boolean(feedback.reconciliationMessage)}>
            {isEdit ? 'Save Changes' : 'Create Central Course'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
