import React, { useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { ChevronRight, KeyRound, Settings, ShieldCheck } from 'lucide-react';
import { useQueryClient } from '@tanstack/react-query';

import { authService } from '@/services/authService';
import { queryKeys } from '@/services/queryKeys';
import { isApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
import { PageContainer } from '@/components/layout/PageContainer';
import { PasswordInput } from '@/components/ui/PasswordInput';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import {
  containsNormalizedEmail,
  createPasswordFieldSchema,
} from '@/schemas/passwordPolicy';

function buildChangePasswordSchema(userEmail?: string | null) {
  return z
    .object({
      currentPassword: z.string().min(1, 'Current password is required'),
      newPassword: createPasswordFieldSchema('New password'),
      confirmPassword: z.string().min(1, 'Please confirm your new password'),
    })
    .refine((data) => data.newPassword !== data.currentPassword, {
      message: 'New password must be different from current password',
      path: ['newPassword'],
    })
    .refine(
      (data) => !containsNormalizedEmail(data.newPassword, userEmail),
      {
        message: 'New password must not contain your email address',
        path: ['newPassword'],
      }
    )
    .refine((data) => data.newPassword === data.confirmPassword, {
      message: 'Passwords do not match',
      path: ['confirmPassword'],
    });
}

type ChangePasswordFormValues = z.infer<
  ReturnType<typeof buildChangePasswordSchema>
>;

export const ChangePasswordPage: React.FC = () => {
  const queryClient = useQueryClient();
  const { user } = useAuthStore();
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const schema = useMemo(
    () => buildChangePasswordSchema(user?.email),
    [user?.email]
  );

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<ChangePasswordFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      currentPassword: '',
      newPassword: '',
      confirmPassword: '',
    },
    mode: 'onTouched',
  });

  const onSubmit = async (values: ChangePasswordFormValues) => {
    if (isSubmitting) return;
    setErrorMessage(null);
    setSuccessMessage(null);

    try {
      await authService.changePassword({
        currentPassword: values.currentPassword,
        newPassword: values.newPassword,
      });

      setSuccessMessage(
        'Your password has been changed successfully. All other active sessions have been revoked.'
      );
      reset();

      await queryClient.invalidateQueries({
        queryKey: queryKeys.auth.currentUser(),
      });
    } catch (err) {
      if (isApiError(err)) {
        if (err.errorCode === 'INVALID_CURRENT_PASSWORD') {
          setErrorMessage('Current password is incorrect.');
        } else if (err.errorCode === 'PASSWORD_POLICY_VIOLATION') {
          setErrorMessage(
            err.message || 'New password violates policy requirements.'
          );
        } else {
          setErrorMessage(err.message || 'Failed to update password.');
        }
      } else if (err instanceof Error) {
        setErrorMessage(err.message);
      } else {
        setErrorMessage('An unexpected error occurred.');
      }
    }
  };

  return (
    <PageContainer maxWidth="7xl">
      <div className="space-y-6">
        {/* Breadcrumb & Page Header */}
        <div className="space-y-3">
          <nav
            aria-label="Breadcrumb"
            className="flex items-center gap-1.5 text-xs text-content-secondary"
          >
            <span className="inline-flex items-center gap-1">
              <Settings className="h-3.5 w-3.5" />
              <span>Settings</span>
            </span>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">Change Password</span>
          </nav>

          <div className="flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <ShieldCheck className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                Security Settings
              </h1>
              <p className="text-sm text-content-secondary mt-0.5">
                Manage your credentials and password security.
              </p>
            </div>
          </div>
        </div>

        {/* Centered Password Form Card */}
        <div className="max-w-2xl mx-auto w-full rounded-2xl border border-line bg-surface p-5 sm:p-7 shadow-sm space-y-5">
          {/* Session Security Information Banner */}
          <div className="rounded-xl border border-blue-200/80 dark:border-blue-800/60 bg-blue-50/70 dark:bg-blue-950/30 p-3.5 sm:p-4 flex items-start gap-3">
            <ShieldCheck className="h-5 w-5 text-primary shrink-0 mt-0.5" />
            <p className="text-xs sm:text-sm text-content-primary leading-relaxed">
              Changing your password immediately revokes all other active
              sessions and securely rotates your current session ID.
            </p>
          </div>

          {successMessage && (
            <Alert variant="success" title="Password Changed">
              {successMessage}
            </Alert>
          )}

          {errorMessage && (
            <Alert variant="error" title="Unable to Change Password">
              {errorMessage}
            </Alert>
          )}

          <form
            onSubmit={handleSubmit(onSubmit)}
            className="space-y-4"
            noValidate
          >
            <PasswordInput
              label="Current Password"
              placeholder="Enter current password"
              autoComplete="current-password"
              error={errors.currentPassword?.message}
              disabled={isSubmitting}
              required
              {...register('currentPassword')}
            />

            <PasswordInput
              label="New Password"
              placeholder="Minimum 12 characters"
              autoComplete="new-password"
              helperText="12 to 128 characters; must not contain your email address or match common blocked passwords."
              error={errors.newPassword?.message}
              disabled={isSubmitting}
              required
              {...register('newPassword')}
            />

            <PasswordInput
              label="Confirm New Password"
              placeholder="Re-enter new password"
              autoComplete="new-password"
              error={errors.confirmPassword?.message}
              disabled={isSubmitting}
              required
              {...register('confirmPassword')}
            />

            <div className="pt-3 border-t border-line flex justify-end">
              <Button
                type="submit"
                variant="primary"
                disabled={isSubmitting}
                isLoading={isSubmitting}
              >
                <KeyRound className="h-4 w-4 mr-1.5" />
                {isSubmitting ? 'Updating...' : 'Change Password'}
              </Button>
            </div>
          </form>
        </div>
      </div>
    </PageContainer>
  );
};
