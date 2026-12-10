import { z } from 'zod';

const decimalTwoPlaces = (label: string, max: number, min = 0) =>
  z
    .string()
    .trim()
    .min(1, `${label} is required.`)
    .refine((val) => /^\d+(\.\d{1,2})?$/.test(val), {
      message: `${label} must be a valid number with up to 2 decimal places.`,
    })
    .transform((val) => Number(val))
    .refine((num) => Number.isFinite(num) && num >= min && num <= max, {
      message: `${label} must be between ${min} and ${max}.`,
    });

const optionalDecimalTwoPlaces = (label: string, max: number, min = 0) =>
  z
    .string()
    .trim()
    .refine((val) => val === '' || /^\d+(\.\d{1,2})?$/.test(val), {
      message: `${label} must be a valid number with up to 2 decimal places.`,
    })
    .transform((val) => (val === '' ? null : Number(val)))
    .refine((num) => num === null || (Number.isFinite(num) && num >= min && num <= max), {
      message: `${label} must be between ${min} and ${max}.`,
    });

export const courseFormSchema = z.object({
  code: z
    .string()
    .trim()
    .min(1, 'Course code is required.')
    .max(32, 'Course code must not exceed 32 characters.'),
  name: z
    .string()
    .trim()
    .min(1, 'Course name is required.')
    .max(200, 'Course name must not exceed 200 characters.'),
  degreeType: z.enum(['UG', 'PG', 'DIPLOMA', 'CERTIFICATE']),
  durationSemesters: z.coerce
    .number()
    .int('Duration must be a whole number of semesters.')
    .min(1, 'Duration must be at least 1 semester.')
    .max(20, 'Duration must not exceed 20 semesters.'),
});

export type CourseFormValues = z.infer<typeof courseFormSchema>;

export const curriculumCreateSchema = z.object({
  versionLabel: z
    .string()
    .trim()
    .min(1, 'Version label is required.')
    .max(64, 'Version label must not exceed 64 characters.'),
});

export type CurriculumCreateFormValues = z.infer<typeof curriculumCreateSchema>;

export const curriculumEditSchema = z.object({
  versionLabel: z
    .string()
    .trim()
    .min(1, 'Version label is required.')
    .max(64, 'Version label must not exceed 64 characters.'),
  durationSemesters: z.coerce
    .number()
    .int('Duration must be a whole number of semesters.')
    .min(1, 'Duration must be at least 1 semester.')
    .max(20, 'Duration must not exceed 20 semesters.'),
});

export type CurriculumEditFormValues = z.infer<typeof curriculumEditSchema>;

export const semesterFormSchema = z.object({
  semesterNumber: z.coerce
    .number()
    .int('Semester number must be an integer.')
    .min(1, 'Semester number must be at least 1.')
    .max(20, 'Semester number must not exceed 20.'),
  name: z
    .string()
    .trim()
    .min(1, 'Semester name is required.')
    .max(100, 'Semester name must not exceed 100 characters.'),
});

export type SemesterFormValues = z.infer<typeof semesterFormSchema>;

export const subjectCatalogFormSchema = z.object({
  code: z
    .string()
    .trim()
    .min(1, 'Subject code is required.')
    .max(32, 'Subject code must not exceed 32 characters.'),
  name: z
    .string()
    .trim()
    .min(1, 'Subject name is required.')
    .max(200, 'Subject name must not exceed 200 characters.'),
  defaultUnitType: z.enum(['THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR']),
});

export type SubjectCatalogFormValues = z.infer<typeof subjectCatalogFormSchema>;

export const electiveGroupFormSchema = z
  .object({
    code: z
      .string()
      .trim()
      .min(1, 'Group code is required.')
      .max(32, 'Group code must not exceed 32 characters.'),
    name: z
      .string()
      .trim()
      .min(1, 'Group name is required.')
      .max(120, 'Group name must not exceed 120 characters.'),
    minSelectCount: z.coerce
      .number()
      .int('Minimum selections must be an integer.')
      .min(1, 'Minimum selections must be at least 1.'),
    maxSelectCount: z.coerce
      .number()
      .int('Maximum selections must be an integer.')
      .min(1, 'Maximum selections must be at least 1.'),
    requiredCredits: decimalTwoPlaces('Required credits', 999.99, 0),
  })
  .refine((data) => data.maxSelectCount >= data.minSelectCount, {
    message: 'Maximum selections must be greater than or equal to minimum selections.',
    path: ['maxSelectCount'],
  });

export type ElectiveGroupFormInput = z.input<typeof electiveGroupFormSchema>;
export type ElectiveGroupFormValues = z.output<typeof electiveGroupFormSchema>;

export const curriculumSubjectFormSchema = z
  .object({
    createInline: z.boolean().optional().default(false),
    subjectId: z.coerce.number().int().min(0).optional().default(0),
    inlineSubjectCode: z
      .string()
      .trim()
      .max(32, 'Subject code must not exceed 32 characters.')
      .optional()
      .default(''),
    inlineSubjectName: z
      .string()
      .trim()
      .max(200, 'Subject name must not exceed 200 characters.')
      .optional()
      .default(''),
    inlineDefaultUnitType: z
      .enum(['THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR'])
      .optional()
      .default('THEORY'),
    assignmentCode: z
      .string()
      .trim()
      .max(32, 'Assignment code must not exceed 32 characters.')
      .transform((val) => (val === '' ? null : val)),
    assignmentName: z
      .string()
      .trim()
      .max(200, 'Assignment name must not exceed 200 characters.')
      .optional()
      .default('')
      .transform((val) => (val === '' ? null : val)),
    unitType: z.enum(['THEORY', 'PRACTICAL', 'LAB', 'PROJECT', 'SEMINAR']),
    requirementType: z.enum(['CORE', 'ELECTIVE', 'NON_CREDIT']),
    electiveGroupId: z
      .string()
      .trim()
      .transform((val) => (val === '' ? null : Number(val))),
    credits: decimalTwoPlaces('Credits', 99.99, 0),
    maxMarks: optionalDecimalTwoPlaces('Maximum marks', 9999.99, 0.01),
    passingMarks: optionalDecimalTwoPlaces('Passing marks', 9999.99, 0),
    displayOrder: z.coerce
      .number()
      .int('Display order must be a whole number.')
      .min(1, 'Display order must be at least 1.'),
  })
  .superRefine((data, ctx) => {
    if (data.createInline) {
      if (!data.inlineSubjectCode || data.inlineSubjectCode.trim().length === 0) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'New subject/lab code is required.',
          path: ['inlineSubjectCode'],
        });
      }
      if (!data.inlineSubjectName || data.inlineSubjectName.trim().length === 0) {
        ctx.addIssue({
          code: z.ZodIssueCode.custom,
          message: 'New subject/lab name is required.',
          path: ['inlineSubjectName'],
        });
      }
    } else if (!data.subjectId || data.subjectId <= 0) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'Please select a catalog subject or lab.',
        path: ['subjectId'],
      });
    }
    if (data.requirementType === 'NON_CREDIT' && data.credits !== 0) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'NON_CREDIT assignments must have 0.00 credits.',
        path: ['credits'],
      });
    }
    if (data.requirementType === 'ELECTIVE' && (!data.electiveGroupId || data.electiveGroupId <= 0)) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'Please select an elective group for ELECTIVE assignments.',
        path: ['electiveGroupId'],
      });
    }
    if (data.passingMarks !== null && data.maxMarks === null) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'Maximum marks are required when passing marks are provided.',
        path: ['maxMarks'],
      });
    }
    if (
      data.maxMarks !== null &&
      data.passingMarks !== null &&
      data.passingMarks > data.maxMarks
    ) {
      ctx.addIssue({
        code: z.ZodIssueCode.custom,
        message: 'Passing marks must not exceed maximum marks.',
        path: ['passingMarks'],
      });
    }
  });

export type CurriculumSubjectFormInput = z.input<typeof curriculumSubjectFormSchema>;
export type CurriculumSubjectFormValues = z.output<typeof curriculumSubjectFormSchema>;
