import { z } from 'zod';
import {
  containsNormalizedEmail,
  createPasswordFieldSchema,
} from '@/schemas/passwordPolicy';

/**
 * Frontend-only form state interface (16 controls).
 * Includes client-side confirmPassword.
 */
export interface RegisterCollegeFormValues {
  legalName: string;
  code: string;
  universitySelectionMode?: 'listed' | 'not_listed';
  universityId?: number | null;
  affiliatedUniversityName: string;
  affiliationRequestNote?: string;
  websiteUrl?: string;
  contactPhone: string;
  addressLine1: string;
  addressLine2?: string;
  city: string;
  state: string;
  country: string;
  postalCode: string;
  adminFirstName: string;
  adminLastName: string;
  adminEmail: string;
  password: string;
  confirmPassword: string;
}

/**
 * Backend API Request DTO (Exact 15 contract fields).
 * confirmPassword is strictly excluded.
 */
export interface RegisterCollegeRequest {
  legalName: string;
  code: string;
  affiliatedUniversityName: string;
  universityId?: number | null;
  affiliationRequestNote?: string | null;
  addressLine1: string;
  addressLine2?: string | null;
  city: string;
  state: string;
  country: string;
  postalCode: string;
  websiteUrl?: string | null;
  contactPhone: string;
  adminFirstName: string;
  adminLastName: string;
  adminEmail: string;
  password: string;
}

export const STEP_1_FIELDS: (keyof RegisterCollegeFormValues)[] = [
  'legalName',
  'code',
  'contactPhone',
  'universityId',
  'affiliatedUniversityName',
  'affiliationRequestNote',
  'websiteUrl',
];

export const STEP_2_FIELDS: (keyof RegisterCollegeFormValues)[] = [
  'addressLine1',
  'addressLine2',
  'city',
  'state',
  'country',
  'postalCode',
];

export const STEP_3_FIELDS: (keyof RegisterCollegeFormValues)[] = [
  'adminFirstName',
  'adminLastName',
  'adminEmail',
  'password',
  'confirmPassword',
];

export function getStepForField(
  field: keyof RegisterCollegeFormValues
): 1 | 2 | 3 {
  if (STEP_1_FIELDS.includes(field)) return 1;
  if (STEP_2_FIELDS.includes(field)) return 2;
  return 3;
}

/**
 * Transforms client form values into the exact 15-field backend payload.
 * - Trims required string fields.
 * - Uppercases college code after trimming.
 * - Lowercases admin email after trimming.
 * - Converts blank/whitespace-only optional fields (addressLine2, websiteUrl) to null.
 * - Preserves password exactly as entered (never trimmed or altered).
 * - Excludes confirmPassword.
 */
export function toRegisterCollegeRequest(
  values: RegisterCollegeFormValues
): RegisterCollegeRequest {
  const {
    confirmPassword: _confirmPassword,
    universitySelectionMode,
    universityId,
    affiliationRequestNote,
    ...rest
  } = values;

  const isNotListed = universitySelectionMode === 'not_listed';
  const resolvedUniversityId =
    !isNotListed && typeof universityId === 'number' && universityId > 0
      ? universityId
      : null;
  const resolvedNote =
    isNotListed && affiliationRequestNote && affiliationRequestNote.trim().length > 0
      ? affiliationRequestNote.trim()
      : null;

  return {
    ...rest,
    code: rest.code.trim().toUpperCase(),
    legalName: rest.legalName.trim(),
    affiliatedUniversityName: rest.affiliatedUniversityName.trim(),
    universityId: resolvedUniversityId,
    affiliationRequestNote: resolvedNote,
    addressLine1: rest.addressLine1.trim(),
    addressLine2:
      rest.addressLine2 && rest.addressLine2.trim().length > 0
        ? rest.addressLine2.trim()
        : null,
    city: rest.city.trim(),
    state: rest.state.trim(),
    country: rest.country.trim(),
    postalCode: rest.postalCode.trim(),
    websiteUrl:
      rest.websiteUrl && rest.websiteUrl.trim().length > 0
        ? rest.websiteUrl.trim()
        : null,
    contactPhone: rest.contactPhone.trim(),
    adminFirstName: rest.adminFirstName.trim(),
    adminLastName: rest.adminLastName.trim(),
    adminEmail: rest.adminEmail.trim().toLowerCase(),
    password: rest.password,
  };
}

/**
 * Zod validation schema for the 16-control college registration form.
 * Reuses shared passwordPolicy.ts rules (12-128 chars, email-substring exclusion).
 */
export const registerCollegeSchema = z
  .object({
    // Step 1: Institution Details
    legalName: z
      .string()
      .trim()
      .min(1, 'College legal name is required')
      .max(255, 'College legal name must not exceed 255 characters'),
    code: z
      .string()
      .trim()
      .min(2, 'College code must be between 2 and 50 characters')
      .max(50, 'College code must be between 2 and 50 characters')
      .regex(
        /^[A-Za-z0-9_-]+$/,
        'College code must contain only letters, numbers, underscores, and hyphens'
      ),
    universitySelectionMode: z.enum(['listed', 'not_listed']).optional(),
    universityId: z.number().int().positive().nullable().optional(),
    affiliatedUniversityName: z
      .string()
      .trim()
      .min(1, 'Affiliated university name is required')
      .max(255, 'Affiliated university name must not exceed 255 characters'),
    affiliationRequestNote: z
      .string()
      .trim()
      .max(500, 'Affiliation request note must not exceed 500 characters')
      .optional()
      .or(z.literal('')),
    websiteUrl: z
      .string()
      .trim()
      .max(255, 'Website URL must not exceed 255 characters')
      .optional()
      .or(z.literal('')),
    contactPhone: z
      .string()
      .trim()
      .min(1, 'Contact phone is required')
      .max(50, 'Contact phone must not exceed 50 characters'),

    // Step 2: Campus Address
    addressLine1: z
      .string()
      .trim()
      .min(1, 'Address line 1 is required')
      .max(255, 'Address line 1 must not exceed 255 characters'),
    addressLine2: z
      .string()
      .trim()
      .max(255, 'Address line 2 must not exceed 255 characters')
      .optional()
      .or(z.literal('')),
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

    // Step 3: Administrator Account
    adminFirstName: z
      .string()
      .trim()
      .min(1, 'Administrator first name is required')
      .max(100, 'Administrator first name must not exceed 100 characters'),
    adminLastName: z
      .string()
      .trim()
      .min(1, 'Administrator last name is required')
      .max(100, 'Administrator last name must not exceed 100 characters'),
    adminEmail: z
      .string()
      .trim()
      .min(1, 'Administrator email is required')
      .email('A valid administrator email address is required')
      .max(255, 'Administrator email must not exceed 255 characters'),
    password: createPasswordFieldSchema('Password'),
    confirmPassword: z.string().min(1, 'Please confirm your password'),
  })
  .refine(
    (data) => !containsNormalizedEmail(data.password, data.adminEmail),
    {
      message: 'Password must not contain your email address',
      path: ['password'],
    }
  )
  .refine((data) => data.password === data.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });
