import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
  AlertTriangle,
  CheckCircle2,
  RefreshCw,
  Save,
  User,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import {
  useCollegeAccountProfile,
  useUpdateCollegeAccountProfile,
} from '@/hooks/useCollegeAccountProfile';
import { isApiError } from '@/services/api';
import type { CollegeAccountProfileResponse } from '@/types';

const schema = z.object({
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
  contactPhone: z
    .string()
    .trim()
    .max(50, 'Contact phone must not exceed 50 characters')
    .optional()
    .or(z.literal('')),
});

type FormValues = z.infer<typeof schema>;

function toFormValues(profile: CollegeAccountProfileResponse): FormValues {
  return {
    firstName: profile.firstName ?? '',
    lastName: profile.lastName ?? '',
    contactPhone: profile.contactPhone ?? '',
  };
}

export const CollegeAccountProfilePage: React.FC = () => {
  const {
    data: profile,
    isLoading,
    isError,
    error,
    refetch,
  } = useCollegeAccountProfile();
  const updateMutation = useUpdateCollegeAccountProfile();
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isDirty },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { firstName: '', lastName: '', contactPhone: '' },
  });

  useEffect(() => {
    if (profile) {
      reset(toFormValues(profile));
    }
  }, [profile, reset]);

  const onSubmit = async (values: FormValues) => {
    setSuccessMessage(null);
    setSubmitError(null);
    const trimmedPhone = (values.contactPhone ?? '').trim();
    try {
      const updated = await updateMutation.mutateAsync({
        firstName: values.firstName.trim(),
        lastName: values.lastName.trim(),
        contactPhone: trimmedPhone === '' ? null : trimmedPhone,
      });
      reset(toFormValues(updated));
      setSuccessMessage('Your personal profile has been updated.');
    } catch (err) {
      setSubmitError(
        isApiError(err)
          ? err.message
          : 'Failed to update profile. Please try again.'
      );
    }
  };

  if (isLoading) {
    return (
      <PageContainer
        title="My Profile"
        subtitle="Manage your personal College Administrator account details"
        maxWidth="5xl"
      >
        <div
          role="status"
          className="rounded-card border border-line bg-surface p-8 text-center text-sm text-content-secondary"
        >
          Loading profile...
        </div>
      </PageContainer>
    );
  }

  if (isError || !profile) {
    return (
      <PageContainer
        title="My Profile"
        subtitle="Manage your personal College Administrator account details"
        maxWidth="5xl"
      >
        <div className="flex items-center justify-between gap-4 rounded-card border border-error/40 bg-surface p-6">
          <p className="text-sm text-error">
            {isApiError(error) ? error.message : 'Unable to load your profile.'}
          </p>
          <button
            type="button"
            onClick={() => refetch()}
            className="inline-flex items-center gap-2 rounded-lg border border-line bg-subtle px-4 py-2 text-sm font-medium text-content-primary hover:bg-line"
          >
            <RefreshCw className="h-4 w-4" />
            Retry
          </button>
        </div>
      </PageContainer>
    );
  }

  return (
    <PageContainer
      title="My Profile"
      subtitle="View your account identity and update your personal contact details"
      maxWidth="5xl"
    >
      <div className="space-y-6">
        <section className="rounded-card border border-line bg-surface p-6 shadow-sm">
          <div className="flex items-center gap-2.5 border-b border-line pb-4">
            <User className="h-5 w-5 text-primary" />
            <h2 className="text-base font-semibold text-content-primary">
              Account Identity (Read-Only)
            </h2>
          </div>
          <dl className="mt-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 text-sm">
            <div>
              <dt className="text-xs font-medium text-content-secondary">
                Email
              </dt>
              <dd className="mt-1 font-medium text-content-primary">
                {profile.email}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-content-secondary">
                Role
              </dt>
              <dd className="mt-1 font-medium text-content-primary">
                {profile.role}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-content-secondary">
                Account Status
              </dt>
              <dd className="mt-1 font-medium text-content-primary">
                {profile.status}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-content-secondary">
                College Association
              </dt>
              <dd className="mt-1 font-medium text-content-primary">
                {profile.collegeName} ({profile.collegeCode})
              </dd>
            </div>
          </dl>
        </section>

        {successMessage && (
          <div
            role="status"
            className="flex items-center gap-3 rounded-card border border-success/40 bg-surface p-4 text-sm text-success"
          >
            <CheckCircle2 className="h-5 w-5 shrink-0" />
            <span>{successMessage}</span>
          </div>
        )}

        {submitError && (
          <div
            role="alert"
            className="flex items-center gap-3 rounded-card border border-error/40 bg-surface p-4 text-sm text-error"
          >
            <AlertTriangle className="h-5 w-5 shrink-0" />
            <span>{submitError}</span>
          </div>
        )}

        <form
          onSubmit={handleSubmit(onSubmit)}
          noValidate
          className="space-y-5 rounded-card border border-line bg-surface p-6 shadow-sm"
        >
          <h2 className="border-b border-line pb-3 text-base font-semibold text-content-primary">
            Personal Details
          </h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div>
              <label
                htmlFor="firstName"
                className="block text-sm font-medium text-content-primary"
              >
                First Name *
              </label>
              <input
                id="firstName"
                type="text"
                {...register('firstName')}
                className="mt-1 block w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
              />
              {errors.firstName && (
                <p className="mt-1 text-xs text-error">
                  {errors.firstName.message}
                </p>
              )}
            </div>
            <div>
              <label
                htmlFor="lastName"
                className="block text-sm font-medium text-content-primary"
              >
                Last Name *
              </label>
              <input
                id="lastName"
                type="text"
                {...register('lastName')}
                className="mt-1 block w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
              />
              {errors.lastName && (
                <p className="mt-1 text-xs text-error">
                  {errors.lastName.message}
                </p>
              )}
            </div>
            <div className="sm:col-span-2">
              <label
                htmlFor="contactPhone"
                className="block text-sm font-medium text-content-primary"
              >
                Contact Phone
              </label>
              <input
                id="contactPhone"
                type="text"
                {...register('contactPhone')}
                className="mt-1 block w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm text-content-primary focus:border-primary focus:outline-none focus:ring-1 focus:ring-primary"
              />
              {errors.contactPhone && (
                <p className="mt-1 text-xs text-error">
                  {errors.contactPhone.message}
                </p>
              )}
            </div>
          </div>
          <div className="flex justify-end border-t border-line pt-4">
            <button
              type="submit"
              disabled={!isDirty || updateMutation.isPending}
              className="inline-flex items-center gap-2 rounded-lg bg-btn-primary px-4 py-2 text-sm font-medium text-white hover:bg-primary-hover disabled:opacity-50"
            >
              <Save className="h-4 w-4" />
              {updateMutation.isPending ? 'Saving...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </PageContainer>
  );
};
