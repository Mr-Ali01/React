import React from 'react';
import { Check, AlertCircle, Info } from 'lucide-react';
import {
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  containsNormalizedEmail,
} from '@/schemas/passwordPolicy';

interface PasswordStrengthMeterProps {
  password?: string;
  adminEmail?: string;
  showEmailRule?: boolean;
}

export const PasswordStrengthMeter: React.FC<PasswordStrengthMeterProps> = ({
  password = '',
  adminEmail = '',
  showEmailRule = true,
}) => {
  const hasEmailContext = showEmailRule && adminEmail.trim().length >= 3;

  if (!password) {
    return (
      <div className="mt-2 text-xs text-content-secondary flex items-start gap-1.5">
        <Info className="h-3.5 w-3.5 text-content-secondary flex-shrink-0 mt-0.5" />
        <span>
          Must be {PASSWORD_MIN_LENGTH} to {PASSWORD_MAX_LENGTH} characters
          {hasEmailContext ? ' and must not contain your email address' : ''}.
        </span>
      </div>
    );
  }

  const isLengthValid =
    password.trim().length > 0 &&
    password.length >= PASSWORD_MIN_LENGTH &&
    password.length <= PASSWORD_MAX_LENGTH;

  const containsEmail = hasEmailContext
    ? containsNormalizedEmail(password, adminEmail)
    : false;

  // Advisory complexity indicators (recommended for entropy, non-blocking)
  const hasLetters = /[a-zA-Z]/.test(password);
  const hasDigits = /[0-9]/.test(password);
  const hasSymbols = /[^a-zA-Z0-9]/.test(password);

  const advisoryScore =
    (hasLetters ? 1 : 0) + (hasDigits ? 1 : 0) + (hasSymbols ? 1 : 0);

  return (
    <div className="mt-2.5 p-3 bg-subtle/60 border border-line rounded-lg space-y-2 text-xs">
      <div className="font-medium text-content-primary">Password Policy</div>

      <div className="space-y-1">
        <div className="flex items-center gap-2">
          {isLengthValid ? (
            <Check
              className="h-3.5 w-3.5 text-success flex-shrink-0"
              data-testid="length-rule-passed"
            />
          ) : (
            <AlertCircle
              className="h-3.5 w-3.5 text-content-secondary flex-shrink-0"
              data-testid="length-rule-pending"
            />
          )}
          <span
            className={
              isLengthValid
                ? 'text-success font-medium'
                : 'text-content-secondary'
            }
          >
            Between {PASSWORD_MIN_LENGTH} and {PASSWORD_MAX_LENGTH} characters
            (current: {password.length})
          </span>
        </div>

        {hasEmailContext && (
          <div className="flex items-center gap-2">
            {!containsEmail ? (
              <Check
                className="h-3.5 w-3.5 text-success flex-shrink-0"
                data-testid="email-rule-passed"
              />
            ) : (
              <AlertCircle
                className="h-3.5 w-3.5 text-error flex-shrink-0"
                data-testid="email-rule-failed"
              />
            )}
            <span
              className={
                containsEmail
                  ? 'text-error font-medium'
                  : 'text-content-secondary'
              }
            >
              Must not contain your email address
            </span>
          </div>
        )}
      </div>

      {/* Advisory Entropy Guidance (Non-blocking) */}
      <div className="pt-2 border-t border-line/60 flex items-center justify-between text-[11px] text-content-secondary">
        <span>Recommended complexity (advisory):</span>
        <span
          className={
            advisoryScore >= 3
              ? 'text-success font-medium'
              : advisoryScore === 2
                ? 'text-warning font-medium'
                : 'text-content-secondary font-medium'
          }
        >
          {advisoryScore >= 3
            ? 'Strong diversity'
            : advisoryScore === 2
              ? 'Good diversity'
              : 'Simple passphrase'}
        </span>
      </div>
    </div>
  );
};
