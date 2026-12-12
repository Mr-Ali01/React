import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
  AlertTriangle,
  Building2,
  Lock,
  RefreshCw,
  Save,
  RotateCcw,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import {
  useOwnCollegeProfile,
  useUpdateOwnCollegeProfile,
} from '@/hooks/useCollegeProfile';
import { isApiError } from '@/services/api';
import type {
  CollegeAdminProfileResponse,
  UpdateOwnCollegeProfileRequest,
} from '@/types';

const CURRENT_YEAR = new Date().getFullYear();

const optionalTrimmedString = (max: number, label: string) =>
  z
    .string()
    .trim()
    .max(max, `${label} must not exceed ${max} characters`)
    .optional()
    .or(z.literal(''));

const profileSchema = z.object({
  addressLine1: z
    .string()
    .trim()
    .min(1, 'Address line 1 is required')
    .max(255, 'Address line 1 must not exceed 255 characters'),
  addressLine2: optionalTrimmedString(255, 'Address line 2'),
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
  contactPhone: optionalTrimmedString(50, 'Contact phone'),
  contactEmail: z
    .string()
    .trim()
    .max(255, 'Contact email must not exceed 255 characters')
    .refine(
      (val) => val === '' || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(val),
      'Contact email must be a valid email address'
    ),
  websiteUrl: z
    .string()
    .trim()
    .max(255, 'Website URL must not exceed 255 characters')
    .refine((val) => {
      if (val === '') return true;
      try {
        const parsed = new URL(val);
        return (
          (parsed.protocol === 'http:' || parsed.protocol === 'https:') &&
          Boolean(parsed.hostname)
        );
      } catch {
        return false;
      }
    }, 'Website URL must be a valid http:// or https:// URL'),
  establishedYear: z
    .string()
    .trim()
    .refine((val) => {
      if (val === '') return true;
      if (!/^\d{4}$/.test(val)) return false;
      const year = Number(val);
      return year >= 1800 && year <= CURRENT_YEAR;
    }, `Established year must be between 1800 and ${CURRENT_YEAR}`),
});

type ProfileFormValues = z.infer<typeof profileSchema>;

function toFormValues(profile: CollegeAdminProfileResponse): ProfileFormValues {
  return {
    addressLine1: profile.addressLine1 ?? '',
    addressLine2: profile.addressLine2 ?? '',
    city: profile.city ?? '',
    state: profile.state ?? '',
    country: profile.country ?? '',
    postalCode: profile.postalCode ?? '',
    contactPhone: profile.contactPhone ?? '',
    contactEmail: profile.contactEmail ?? '',
    websiteUrl: profile.websiteUrl ?? '',
    establishedYear:
      profile.establishedYear != null ? String(profile.establishedYear) : '',
  };
}

function toNullableString(value: string | undefined): string | null {
  const trimmed = (value ?? '').trim();
  return trimmed === '' ? null : trimmed;
}

export const CollegeProfilePage: React.FC = () => {
  const {
    data: profile,
    isLoading,
    isError,
    error,
    refetch,
    isFetching,
  } = useOwnCollegeProfile();
  const updateMutation = useUpdateOwnCollegeProfile();

  const formSubmission = useFormFeedback();
  const [conflictError, setConflictError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isDirty },
  } = useForm<ProfileFormValues>({
    resolver: zodResolver(profileSchema),
    defaultValues: {
      addressLine1: '',
      addressLine2: '',
      city: '',
      state: '',
      country: '',
      postalCode: '',
      contactPhone: '',
      contactEmail: '',
      websiteUrl: '',
      establishedYear: '',
    },
  });

  useEffect(() => {
    if (profile) {
      reset(toFormValues(profile));
    }
  }, [profile, reset]);

  const onSubmit = async (values: ProfileFormValues) => {
    if (!profile) return;
    setConflictError(null);
    setSubmitError(null);

    const payload: UpdateOwnCollegeProfileRequest = {
      addressLine1: values.addressLine1.trim(),
      addressLine2: toNullableString(values.addressLine2),
      city: values.city.trim(),
      state: values.state.trim(),
      country: values.country.trim(),
      postalCode: values.postalCode.trim(),
      contactPhone: toNullableString(values.contactPhone),
      contactEmail: toNullableString(values.contactEmail),
      websiteUrl: toNullableString(values.websiteUrl),
      establishedYear:
        values.establishedYear.trim() === ''
          ? null
          : Number(values.establishedYear.trim()),
      version: profile.version,
    };

    if (!formSubmission.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync(payload));
      await formSubmission.saved('College operational profile updated successfully');
      reset(toFormValues(updated));
    } catch (err) {
      if (!(await formSubmission.failed(err, 'Unable to update profile'))) return;
      if (
        isApiError(err) &&
        (err.status === 409 || err.errorCode === 'STALE_COLLEGE_VERSION')
      ) {
        setConflictError(
          err.message ||
            'This college profile was updated elsewhere. Reload the latest profile before saving.'
        );
        return;
      }
      setSubmitError(
        isApiError(err)
          ? err.message
          : 'Failed to update college profile. Please try again.'
      );
    } finally {
      formSubmission.end();
    }
  };

  const handleReloadLatest = async () => {
    setConflictError(null);
    setSubmitError(null);
    const result = await refetch();
    if (result.data) {
      reset(toFormValues(result.data));
    }
  };

  const handleCancel = () => {
    if (profile) {
      reset(toFormValues(profile));
      setConflictError(null);
      setSubmitError(null);
    }
  };

  if (isLoading) {
    return (
      <PageContainer
        title="College Profile"
        subtitle="Manage your institution's operational contact and address details"
        maxWidth="5xl"
      >
        <div
          role="status"
          aria-live="polite"
          className="bg-white rounded-xl border border-slate-200 p-8 text-center text-sm text-slate-500"
        >
          Loading college profile...
        </div>
      </PageContainer>
    );
  }

  if (isError || !profile) {
    return (
      <PageContainer
        title="College Profile"
        subtitle="Manage your institution's operational contact and address details"
        maxWidth="5xl"
      >
        <div className="bg-rose-50 border border-rose-200 rounded-xl p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div className="flex items-start gap-3">
            <AlertTriangle className="h-5 w-5 text-rose-600 mt-0.5 shrink-0" />
            <div>
              <h2 className="text-sm font-semibold text-rose-900">
                Unable to load college profile
              </h2>
              <p className="text-sm text-rose-700 mt-1">
                {isApiError(error)
                  ? error.message
                  : 'An unexpected error occurred while fetching your college profile.'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => refetch()}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-lg text-sm font-medium bg-white border border-rose-300 text-rose-800 hover:bg-rose-100 shrink-0"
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
      title="College Profile"
      subtitle="View institutional governance details and update operational profile information"
      maxWidth="5xl"
    >
      <div className="space-y-6">
        {/* Read-Only Institutional Identity & Governance */}
        <section
          aria-labelledby="governance-heading"
          className="bg-white rounded-xl border border-slate-200 shadow-sm p-6"
        >
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 pb-4 border-b border-slate-100">
            <div className="flex items-center gap-2.5">
              <Building2 className="h-5 w-5 text-sky-600" />
              <h2
                id="governance-heading"
                className="text-base font-semibold text-slate-900"
              >
                Institutional Identity &amp; Governance
              </h2>
            </div>
            <span className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-500 bg-slate-100 px-2.5 py-1 rounded-full">
              <Lock className="h-3.5 w-3.5" />
              Read-only (Super Admin controlled)
            </span>
          </div>

          <dl className="mt-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4 text-sm">
            <div>
              <dt className="text-xs font-medium text-slate-500">
                College Name
              </dt>
              <dd className="mt-1 font-medium text-slate-900">
                {profile.name}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">
                College Code
              </dt>
              <dd className="mt-1 font-mono text-slate-900">{profile.code}</dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">
                Status / Approval
              </dt>
              <dd className="mt-1 flex items-center gap-2">
                <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-emerald-100 text-emerald-800">
                  {profile.status}
                </span>
                <span className="inline-flex items-center px-2 py-0.5 rounded text-xs font-semibold bg-sky-100 text-sky-800">
                  {profile.approvalStatus}
                </span>
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">
                Affiliated University
              </dt>
              <dd className="mt-1 text-slate-900">
                {profile.affiliatedUniversityName || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">
                Accreditation Details
              </dt>
              <dd className="mt-1 text-slate-900">
                {profile.accreditationDetails || '—'}
              </dd>
            </div>
            <div>
              <dt className="text-xs font-medium text-slate-500">
                Institutional Logo
              </dt>
              <dd className="mt-1 text-slate-900">
                {profile.hasLogo ? 'Logo on file' : 'No logo uploaded'}
              </dd>
            </div>
          </dl>
        </section>

        {/* Feedback Banners */}
        {formSubmission.reconciliationMessage && (
          <p role="alert" className="rounded-lg bg-subtle p-3 text-sm">
            {formSubmission.reconciliationMessage}
          </p>
        )}

        {conflictError && (
          <div
            role="alert"
            className="bg-amber-50 border border-amber-300 rounded-xl p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3"
          >
            <div className="flex items-start gap-3">
              <AlertTriangle className="h-5 w-5 text-amber-600 mt-0.5 shrink-0" />
              <div>
                <h3 className="text-sm font-semibold text-amber-900">
                  Version Conflict Detected
                </h3>
                <p className="text-sm text-amber-800 mt-0.5">{conflictError}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={handleReloadLatest}
              disabled={isFetching}
              className="inline-flex items-center gap-2 px-3.5 py-2 rounded-lg text-sm font-medium bg-amber-600 text-white hover:bg-amber-700 disabled:opacity-50 shrink-0"
            >
              <RefreshCw
                className={`h-4 w-4 ${isFetching ? 'animate-spin' : ''}`}
              />
              Reload Latest Profile
            </button>
          </div>
        )}

        {submitError && (
          <div
            role="alert"
            className="bg-rose-50 border border-rose-200 rounded-xl p-4 flex items-center gap-3 text-sm text-rose-800"
          >
            <AlertTriangle className="h-5 w-5 text-rose-600 shrink-0" />
            <span>{submitError}</span>
          </div>
        )}

        {/* Operational Profile Edit Form */}
        <form
          onSubmit={handleSubmit(onSubmit)}
          noValidate
          className="bg-white rounded-xl border border-slate-200 shadow-sm p-6 space-y-6"
        >
          <div className="flex items-center justify-between pb-4 border-b border-slate-100">
            <div>
              <h2 className="text-base font-semibold text-slate-900">
                Operational Profile
              </h2>
              <p className="text-xs text-slate-500 mt-0.5">
                Fields marked with * are required. Leave optional fields blank
                to clear them.
              </p>
            </div>
            <span className="text-xs text-slate-400">
              Version {profile.version}
            </span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-5">
            <div className="sm:col-span-2">
              <label
                htmlFor="addressLine1"
                className="block text-sm font-medium text-slate-700"
              >
                Address Line 1 *
              </label>
              <input
                id="addressLine1"
                type="text"
                {...register('addressLine1')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.addressLine1 && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.addressLine1.message}
                </p>
              )}
            </div>

            <div className="sm:col-span-2">
              <label
                htmlFor="addressLine2"
                className="block text-sm font-medium text-slate-700"
              >
                Address Line 2
              </label>
              <input
                id="addressLine2"
                type="text"
                {...register('addressLine2')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.addressLine2 && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.addressLine2.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="city"
                className="block text-sm font-medium text-slate-700"
              >
                City *
              </label>
              <input
                id="city"
                type="text"
                {...register('city')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.city && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.city.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="state"
                className="block text-sm font-medium text-slate-700"
              >
                State / Province *
              </label>
              <input
                id="state"
                type="text"
                {...register('state')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.state && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.state.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="country"
                className="block text-sm font-medium text-slate-700"
              >
                Country *
              </label>
              <input
                id="country"
                type="text"
                {...register('country')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.country && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.country.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="postalCode"
                className="block text-sm font-medium text-slate-700"
              >
                Postal Code *
              </label>
              <input
                id="postalCode"
                type="text"
                {...register('postalCode')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.postalCode && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.postalCode.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="contactPhone"
                className="block text-sm font-medium text-slate-700"
              >
                Contact Phone
              </label>
              <input
                id="contactPhone"
                type="text"
                {...register('contactPhone')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.contactPhone && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.contactPhone.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="contactEmail"
                className="block text-sm font-medium text-slate-700"
              >
                Contact Email
              </label>
              <input
                id="contactEmail"
                type="email"
                {...register('contactEmail')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.contactEmail && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.contactEmail.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="websiteUrl"
                className="block text-sm font-medium text-slate-700"
              >
                Website URL
              </label>
              <input
                id="websiteUrl"
                type="url"
                placeholder="https://example.edu"
                {...register('websiteUrl')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.websiteUrl && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.websiteUrl.message}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="establishedYear"
                className="block text-sm font-medium text-slate-700"
              >
                Established Year
              </label>
              <input
                id="establishedYear"
                type="text"
                inputMode="numeric"
                placeholder="e.g. 2005"
                {...register('establishedYear')}
                className="mt-1 block w-full rounded-lg border border-slate-300 px-3 py-2 text-sm text-slate-900 focus:border-sky-500 focus:outline-none focus:ring-1 focus:ring-sky-500"
              />
              {errors.establishedYear && (
                <p className="mt-1 text-xs text-rose-600">
                  {errors.establishedYear.message}
                </p>
              )}
            </div>
          </div>

          <div className="pt-4 border-t border-slate-100 flex flex-col sm:flex-row sm:items-center sm:justify-end gap-3">
            <button
              type="button"
              onClick={handleCancel}
              disabled={!isDirty || updateMutation.isPending || formSubmission.busy || Boolean(formSubmission.reconciliationMessage)}
              className="inline-flex items-center justify-center gap-2 px-4 py-2 rounded-lg text-sm font-medium border border-slate-300 text-slate-700 bg-white hover:bg-slate-50 disabled:opacity-50"
            >
              <RotateCcw className="h-4 w-4" />
              Cancel
            </button>
            <button
              type="submit"
              disabled={!isDirty || updateMutation.isPending || formSubmission.busy || Boolean(formSubmission.reconciliationMessage)}
              className="inline-flex items-center justify-center gap-2 px-4 py-2 rounded-lg text-sm font-medium bg-sky-600 text-white hover:bg-sky-700 disabled:opacity-50"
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
