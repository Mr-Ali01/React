import { z } from 'zod';

/**
 * Exact decimal string schema (plain decimal string, no scientific notation, max 10 fractional digits).
 * Prevents floating-point rounding or silent precision loss for DECIMAL(24,10).
 */
export const decimalTextSchema = z
  .string()
  .trim()
  .regex(/^-?\d+(?:\.\d{1,10})?$/, 'Enter a valid decimal number (up to 10 decimal places).');

export const optionalDecimalTextSchema = z
  .string()
  .trim()
  .refine(
    (val) => val === '' || /^-?\d+(?:\.\d{1,10})?$/.test(val),
    'Enter a valid decimal number (up to 10 decimal places).'
  );

export const authorityCreateSchema = z.object({
  code: z.string().trim().min(2, 'Code is required').max(40),
  name: z.string().trim().min(2, 'Name is required').max(150),
  kind: z.enum(['AFFILIATED', 'AUTONOMOUS', 'INDEPENDENT']),
  evidence: z.string().trim().min(3, 'Supporting evidence reference is required').max(500),
});

export const regulationCreateSchema = z.object({
  authorityId: z.number().int().positive('Select an academic authority'),
  code: z.string().trim().min(2, 'Code is required').max(40),
  revision: z.number().int().min(1, 'Revision must be >= 1'),
  name: z.string().trim().min(2, 'Name is required').max(150),
  evidence: z.string().trim().min(3, 'Supporting evidence reference is required').max(500),
});

export const examContextCreateSchema = z.object({
  batchId: z.number().int().positive('Batch is required'),
  semesterId: z.number().int().positive('Semester is required'),
  academicYearId: z.number().int().positive('Academic year is required'),
  sessionCode: z.string().trim().min(2, 'Session code is required').max(60),
  kind: z.enum(['REGULAR', 'SUPPLEMENTARY', 'BACKLOG', 'IMPROVEMENT']),
  examDate: z.string().trim().min(8, 'Examination date is required'),
  evidence: z.string().trim().min(3, 'Evidence reference is required').max(500),
});

export const policyCreateSchema = z.object({
  code: z.string().trim().min(2, 'Policy code is required').max(50),
  name: z.string().trim().min(2, 'Policy name is required').max(150),
});

export const manualDraftCreateSchema = z.object({
  enrollmentId: z.number().int().positive('Student enrollment is required'),
  examContextId: z.number().int().positive('Examination context is required'),
  publicationReleaseId: z.number().int().positive('Publication release is required'),
  evidenceReference: z.string().trim().max(300).optional(),
});

export const evidenceHoldSchema = z.object({
  action: z.enum(['PLACE', 'RELEASE']),
  reason: z.string().trim().min(5, 'Audit reason is required (min 5 chars)').max(500),
  holdUntil: z.string().trim().optional(),
});
