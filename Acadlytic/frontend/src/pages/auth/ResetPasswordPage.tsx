import React, { useState, useEffect, useRef } from 'react';
import { Link, useSearchParams, useLocation } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { ArrowLeft, Info, KeyRound, Lock, RefreshCw } from 'lucide-react';

import { authService } from '@/services/authService';
import { isApiError } from '@/services/api';
import { PasswordInput } from '@/components/ui/PasswordInput';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';
import { PasswordStrengthMeter } from '@/components/registration/PasswordStrengthMeter';
import {
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  createPasswordFieldSchema,
} from '@/schemas/passwordPolicy';

const resetPasswordSchema = z
  .object({
    newPassword: createPasswordFieldSchema('Password'),
    confirmPassword: z.string().min(1, 'Please confirm your new password'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });

type ResetPasswordFormValues = z.infer<typeof resetPasswordSchema>;

export const ResetPasswordPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();

  // Capture token once into memory; never persist in browser storage or log
  const initialToken = searchParams.get('token') || '';
  const tokenRef = useRef<string>(initialToken);
  const [hasToken, setHasToken] = useState<boolean>(
    initialToken.trim().length > 0
  );
  const [tokenInvalid, setTokenInvalid] = useState<boolean>(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isSuccess, setIsSuccess] = useState<boolean>(false);

  useEffect(() => {
    const rawToken = searchParams.get('token');
    if (rawToken && rawToken.trim().length > 0) {
      tokenRef.current = rawToken.trim();
      setHasToken(true);

      // Scrub only the token parameter while preserving unrelated params and location.state
      const nextParams = new URLSearchParams(searchParams);
      nextParams.delete('token');
      setSearchParams(nextParams, {
        replace: true,
        state: location.state,
      });
    } else if (!tokenRef.current) {
      setHasToken(false);
    }
  }, [searchParams, setSearchParams, location.state]);

  const {
    register,
    handleSubmit,
    watch,
    formState: { errors, isSubmitting },
  } = useForm<ResetPasswordFormValues>({
    resolver: zodResolver(resetPasswordSchema),
    defaultValues: {
      newPassword: '',
      confirmPassword: '',
    },
    mode: 'onTouched',
  });

  const watchedNewPassword = watch('newPassword');

  const onSubmit = async (values: ResetPasswordFormValues) => {
    if (isSubmitting || !tokenRef.current) {
      return;
    }

    setErrorMessage(null);

    try {
      await authService.resetPassword({
        token: tokenRef.current,
        newPassword: values.newPassword,
      });
      setIsSuccess(true);
    } catch (err) {
      if (isApiError(err)) {
        if (err.errorCode === 'INVALID_OR_EXPIRED_TOKEN') {
          setTokenInvalid(true);
          setErrorMessage(
            err.message ||
              'This password reset link is invalid, has expired, or has already been used.'
          );
          return;
        }
        if (err.errorCode === 'PASSWORD_POLICY_VIOLATION') {
          setErrorMessage(
            err.message ||
              'The new password violates the security policy. Please choose a different password.'
          );
          return;
        }
        if (err.status === 429 || err.errorCode === 'RATE_LIMIT_EXCEEDED') {
          setErrorMessage(
            'Too many reset attempts. Please wait a while before retrying.'
          );
          return;
        }
        if (err.errorCode === 'CSRF_TOKEN_INVALID') {
          setErrorMessage(
            'Security token expired. Please refresh the page and try again.'
          );
          return;
        }
        setErrorMessage(
          err.message || 'Unable to reset password right now. Please try again.'
        );
      } else if (
        err instanceof Error &&
        err.message.includes('Network Error')
      ) {
        setErrorMessage(
          'Unable to connect to the server. Please check your network connection and try again.'
        );
      } else {
        setErrorMessage(
          'An unexpected error occurred while resetting your password. Please try again.'
        );
      }
    }
  };

  if (isSuccess) {
    return (
      <AuthStatusCard
        variant="success"
        title="Password reset successful"
        description="Your password has been updated and all prior active sessions have been revoked. You can now sign in with your new password."
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button className="w-full">Sign In to Acadlytic</Button>
          </Link>
        }
      />
    );
  }

  if (!hasToken || tokenInvalid) {
    return (
      <AuthStatusCard
        variant={tokenInvalid ? 'error' : 'warning'}
        title="Password reset link invalid or expired"
        description={
          errorMessage ||
          'This password reset link is missing, invalid, or no longer valid because it has expired or already been used.'
        }
        guidance={
          <div className="space-y-1.5">
            <p className="font-semibold text-content-primary">
              What you can do:
            </p>
            <ul className="list-disc pl-4 space-y-1 text-content-secondary">
              <li>Request a new password reset link.</li>
              <li>Use the new link within the 60-minute validity period.</li>
            </ul>
          </div>
        }
        primaryAction={
          <Link to="/auth/forgot-password" className="w-full">
            <Button className="w-full gap-2">
              <RefreshCw className="h-4 w-4" />
              Request new reset link
            </Button>
          </Link>
        }
        secondaryAction={
          <Link to="/auth/login" className="w-full">
            <Button variant="outline" className="w-full gap-2">
              <ArrowLeft className="h-4 w-4" />
              Back to sign in
            </Button>
          </Link>
        }
      />
    );
  }

  return (
    <div className="space-y-6">
      <div className="text-center space-y-2">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl border border-primary/20 bg-primary/10 text-primary">
          <KeyRound className="h-6 w-6" aria-hidden="true" />
        </div>
        <h2 className="text-xl sm:text-2xl font-bold text-content-primary tracking-tight">
          Set a new password
        </h2>
        <p className="text-sm text-content-secondary">
          Enter and confirm your new password to reset your account.
        </p>
      </div>

      {errorMessage && <Alert variant="error">{errorMessage}</Alert>}

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        <div>
          <PasswordInput
            label="New Password"
            placeholder="Enter new password"
            autoComplete="new-password"
            leadingIcon={<Lock className="h-4 w-4" />}
            error={errors.newPassword?.message}
            disabled={isSubmitting}
            required
            {...register('newPassword')}
          />
          <PasswordStrengthMeter
            password={watchedNewPassword}
            showEmailRule={false}
          />
        </div>

        <PasswordInput
          label="Confirm Password"
          placeholder="Re-enter new password"
          autoComplete="new-password"
          leadingIcon={<Lock className="h-4 w-4" />}
          error={errors.confirmPassword?.message}
          disabled={isSubmitting}
          required
          {...register('confirmPassword')}
        />

        <div className="rounded-xl border border-line bg-subtle/60 p-3.5 text-xs space-y-1.5">
          <div className="flex items-center gap-1.5 font-semibold text-content-primary">
            <Info className="h-4 w-4 text-primary shrink-0" aria-hidden="true" />
            <span>Password Requirements</span>
          </div>
          <ul className="list-disc pl-5 space-y-0.5 text-content-secondary">
            <li>
              {PASSWORD_MIN_LENGTH} to {PASSWORD_MAX_LENGTH} characters
            </li>
            <li>Must not be a commonly used or breached password</li>
            <li>Must not contain your account email address</li>
          </ul>
        </div>

        <Button
          type="submit"
          className="w-full gap-2"
          disabled={isSubmitting}
          isLoading={isSubmitting}
        >
          <RefreshCw className="h-4 w-4" />
          Reset Password
        </Button>

        <div className="pt-1 text-center">
          <Link
            to="/auth/login"
            className="text-xs font-medium text-primary hover:underline inline-flex items-center gap-1.5"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Sign In
          </Link>
        </div>
      </form>
    </div>
  );
};
