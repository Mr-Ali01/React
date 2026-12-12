import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { AlertTriangle, RefreshCw, Save, User } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import {
  useSuperAdminProfile,
  useUpdateSuperAdminProfile,
} from '@/hooks/useSuperAdminProfile';
import { isApiError } from '@/services/api';
import type { SuperAdminProfileResponse } from '@/types';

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

function toFormValues(profile: SuperAdminProfileResponse): FormValues {
  return {
    firstName: profile.firstName ?? '',
    lastName: profile.lastName ?? '',
    contactPhone: profile.contactPhone ?? '',
  };
}

export const SuperAdminProfilePage: React.FC = () => {
  const { data: profile, isLoading, isError, error, refetch } = useSuperAdminProfile();
  const updateMutation = useUpdateSuperAdminProfile();
  const formSubmission = useFormFeedback();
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
    setSubmitError(null);
    const trimmedPhone = (values.contactPhone ?? '').trim();
    if (!formSubmission.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync({
        firstName: values.firstName.trim(),
        lastName: values.lastName.trim(),
        contactPhone: trimmedPhone === '' ? null : trimmedPhone,
      }));
      await formSubmission.saved('Profile updated successfully');
      reset(toFormValues(updated));
    } catch (err) {
      if (!(await formSubmission.failed(err, 'Unable to update profile'))) return;
      setSubmitError(
        isApiError(err) ? err.message : 'Failed to update profile. Please try again.'
      );
    } finally {
      formSubmission.end();
    }
  };

  if (isLoading) {
    return (
      <PageContainer title="My Profile" subtitle="Manage your Super Admin account details" maxWidth="5xl">
        <div role="status" className="bg-white rounded-xl border border-slate-200 p-8 text-center text-sm text-slate-500">
          Loading profile...
        </div>
      </PageContainer>
    );
  }

  if (isError || !profile) {
    return (
      <PageContainer title="My Profile" subtitle="Manage your Super Admin account details" maxWidth="5xl">
        <div className="bg-rose-50 border border-rose-200 rounded-xl p-6 flex items-center justify-between gap-4">
          <p className="text-sm text-rose-800">
            {isApiError(error) ? error.message : 'Unable to load your profile.'}
          </p>
          <button
            type="button"
            onClick={() => refetch()}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-lg text-sm font-medium bg-white border border-rose-300 text-rose-800 hover:bg-rose-100"
          >
            <RefreshCw className="h-4 w-4" />
            Retry
          </button>
        </div>
      </PageContainer>
    );
  }

  return (
    <PageContainer title="My Profile" subtitle="View account identity and update your contact details" maxWidth="5xl">
      <div className="space-y-6">
        <section className="bg-white rounded-xl border border-slate-200 shadow-sm p-6">
          <div className="flex items-center gap-2.5 pb-4 border-b border-slate-100">
            <User className="h-5 w-5 text-sky-600" />
            <h2 className="text-base font-semibold text-slate-900">Account Identity (Read-Only)</h2>
          </div>
          <dl className="mt-4 grid grid-cols-1 sm:grid-cols-3 gap-4 text-sm">
            <div>
              <dt className="text-xs font-medium text-slate-500">Email</dt>
              <dd className="mt-1 font-medium text-slate-900">{profile.email}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">Role</dt>
              <dd className="mt-1 font-medium text-slate-900">{profile.role}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">Account Status</dt>
              <dd className="mt-1 font-medium text-slate-900">{profile.status}</dd>
            </div>
          </dl>
        </section>

        {formSubmission.reconciliationMessage && (
          <p role="alert" className="rounded-lg bg-subtle p-3 text-sm">
            {formSubmission.reconciliationMessage}
          </p>
        )}

        {submitError && (
          <div role="alert" className="bg-rose-50 border border-rose-200 rounded-xl p-4 flex items-center gap-3 text-sm text-rose-800">
            <AlertTriangle className="h-5 w-5 text-rose-600 shrink-0" />
            <span>{submitError}</span>
          </div>
        )}

        <form onSubmit={handleSubmit(onSubmit)} noValidate className="bg-white rounded-xl border border-slate-200 shadow-sm p-6 space-y-5">
          <h2 className="text-base font-semibold text-slate-900 pb-3 border-b border-slate-100">
            Personal Details
          </h2>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div>
              <label htmlFor="firstName" className="block text-sm font-medium text-slate-700">
                First Name *
              </label>
              <input
                id="firstName"
                type="text"
                {...register('firstName')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.firstName && (
                <p className="mt-1 text-xs text-rose-600">{errors.firstName.message}</p>
              )}
            </div>
            <div>
              <label htmlFor="lastName" className="block text-sm font-medium text-slate-700">
                Last Name *
              </label>
              <input
                id="lastName"
                type="text"
                {...register('lastName')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.lastName && (
                <p className="mt-1 text-xs text-rose-600">{errors.lastName.message}</p>
              )}
            </div>
            <div className="sm:col-span-2">
              <label htmlFor="contactPhone" className="block text-sm font-medium text-slate-700">
                Contact Phone
              </label>
              <input
                id="contactPhone"
                type="text"
                {...register('contactPhone')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.contactPhone && (
                <p className="mt-1 text-xs text-rose-600">{errors.contactPhone.message}</p>
              )}
            </div>
          </div>
          <div className="pt-4 border-t border-slate-100 flex justify-end">
            <button
              type="submit"
              disabled={!isDirty || updateMutation.isPending || formSubmission.busy || Boolean(formSubmission.reconciliationMessage)}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg text-sm font-medium bg-sky-600 text-white hover:bg-sky-700 disabled:opacity-50"
            >
              <Save className="h-4 w-4" />
              {updateMutation.isPending || formSubmission.busy ? 'Saving...' : 'Save Changes'}
            </button>
          </div>
        </form>
      </div>
    </PageContainer>
  );
};
