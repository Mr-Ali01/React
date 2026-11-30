import { z } from 'zod';

const optionalTrimmed = (max: number, label: string) =>
  z
    .string()
    .trim()
    .max(max, `${label} must not exceed ${max} characters`)
    .optional()
    .or(z.literal(''));

export const updateCollegeProfileSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, 'College name is required')
    .max(255, 'College name must not exceed 255 characters'),
  addressLine1: z
    .string()
    .trim()
    .min(1, 'Address line 1 is required')
    .max(255, 'Address line 1 must not exceed 255 characters'),
  addressLine2: optionalTrimmed(255, 'Address line 2'),
  city: z
    .string()
    .trim()
    .min(1, 'City is required')
    .max(100, 'City must not exceed 100 characters'),
  state: z
    .string()
    .trim()
    .min(1, 'State is required')
    .max(100, 'State must not exceed 100 characters'),
  country: z
    .string()
    .trim()
    .min(1, 'Country is required')
    .max(100, 'Country must not exceed 100 characters'),
  postalCode: z
    .string()
    .trim()
    .min(1, 'Postal code is required')
    .max(30, 'Postal code must not exceed 30 characters'),
  contactPhone: optionalTrimmed(50, 'Contact phone'),
  contactEmail: z
    .string()
    .trim()
    .max(255, 'Contact email must not exceed 255 characters')
    .email('Contact email must be a valid email address')
    .optional()
    .or(z.literal('')),
  websiteUrl: optionalTrimmed(255, 'Website URL'),
  affiliatedUniversityName: optionalTrimmed(255, 'Affiliated university name'),
  establishedYear: z
    .union([
      z.literal(''),
      z.coerce
        .number()
        .int('Established year must be a whole number')
        .min(1800, 'Established year must be at least 1800')
        .max(2100, 'Established year must be at most 2100'),
    ])
    .optional(),
  accreditationDetails: optionalTrimmed(255, 'Accreditation details'),
});

export type UpdateCollegeProfileFormValues = z.infer<
  typeof updateCollegeProfileSchema
>;

export const updateCollegeStatusSchema = z.object({
  targetStatus: z.enum(['ACTIVE', 'SUSPENDED', 'INACTIVE'], {
    required_error: 'Target status is required',
  }),
  reason: z
    .string()
    .trim()
    .min(1, 'Status change reason is required')
    .max(500, 'Reason must not exceed 500 characters'),
});

export type UpdateCollegeStatusFormValues = z.infer<
  typeof updateCollegeStatusSchema
>;

export const assignCollegeAdminSchema = z.object({
  email: z
    .string()
    .trim()
    .min(1, 'Email is required')
    .max(255, 'Email must not exceed 255 characters')
    .email('Invalid email format'),
  firstName: z
    .string()
    .trim()
    .min(1, 'First name is required')
    .max(100, 'First name must not exceed 100 characters'),
  lastName: z
    .string()
    .trim()
    .min(1, 'Last name is required')
    .max(100, 'Last name must not exceed 100 characters'),
  reason: z
    .string()
    .trim()
    .min(5, 'Reason must be at least 5 characters')
    .max(500, 'Reason must not exceed 500 characters'),
});

export type AssignCollegeAdminFormValues = z.infer<
  typeof assignCollegeAdminSchema
>;
