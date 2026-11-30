import { z } from 'zod';

export const PASSWORD_MIN_LENGTH = 12;
export const PASSWORD_MAX_LENGTH = 128;

/**
 * Mirrors backend PasswordPolicyValidator length & non-blank rules:
 * - Non-blank
 * - 12 to 128 characters (never trims or alters submitted password characters)
 * - No mandatory uppercase/lowercase/digit/special character composition rules
 */
export function createPasswordFieldSchema(label = 'Password') {
  return z
    .string()
    .refine(
      (val) => val.trim().length > 0,
      `${label} must be between ${PASSWORD_MIN_LENGTH} and ${PASSWORD_MAX_LENGTH} characters`
    )
    .refine(
      (val) => val.length >= PASSWORD_MIN_LENGTH,
      `${label} must be at least ${PASSWORD_MIN_LENGTH} characters`
    )
    .refine(
      (val) => val.length <= PASSWORD_MAX_LENGTH,
      `${label} must not exceed ${PASSWORD_MAX_LENGTH} characters`
    );
}

/**
 * Mirrors backend PasswordPolicyValidator email-substring exclusion:
 * normalized password equals or contains normalized email address.
 */
export function containsNormalizedEmail(
  password: string,
  email?: string | null
): boolean {
  if (!email || email.trim().length < 3) {
    return false;
  }
  const normalizedEmail = email.trim().toLowerCase();
  const normalizedPassword = password.trim().toLowerCase();
  return (
    normalizedPassword === normalizedEmail ||
    normalizedPassword.includes(normalizedEmail)
  );
}
