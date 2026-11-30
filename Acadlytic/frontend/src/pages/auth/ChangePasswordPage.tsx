import React, { useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { KeyRound, ShieldCheck } from 'lucide-react';
import { useQueryClient } from '@tanstack/react-query';

import { authService } from '@/services/authService';
import { queryKeys } from '@/services/queryKeys';
import { isApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
import { PageContainer } from '@/components/layout/PageContainer';
import { Card } from '@/components/ui/Card';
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
    <PageContainer
      title="Security Settings"
      subtitle="Manage your credentials and password security."
      maxWidth="xl"
      breadcrumbs={[
        { label: 'Overview', href: '/' },
        { label: 'Change Password' },
      ]}
    >
      <Card title="Update Password">
        <div className="space-y-4 mt-2">
          {successMessage && (
            <Alert variant="success" title="Success">
              {successMessage}
            </Alert>
          )}

          {errorMessage && (
            <Alert variant="error" title="Error">
              {errorMessage}
            </Alert>
          )}

          <div className="p-3 bg-subtle/60 border border-line rounded-lg text-xs text-content-secondary flex items-start gap-2">
            <ShieldCheck className="h-4 w-4 text-primary flex-shrink-0 mt-0.5" />
            <p>
              Changing your password immediately revokes all other active
              sessions and securely rotates your current session ID.
            </p>
          </div>

          <form
            onSubmit={handleSubmit(onSubmit)}
            className="space-y-4"
            noValidate
          >
            <PasswordInput
              label="Current Password"
              placeholder="••••••••••••"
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
              helperText="12 to 128 characters; must not contain your email address or match common breached passwords."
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

            <div className="pt-2 flex justify-end">
              <Button
                type="submit"
                className="gap-2"
                disabled={isSubmitting}
                isLoading={isSubmitting}
              >
                <KeyRound className="h-4 w-4" />
                Change Password
              </Button>
            </div>
          </form>
        </div>
      </Card>
    </PageContainer>
  );
};
