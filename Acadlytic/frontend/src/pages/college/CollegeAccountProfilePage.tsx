import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
  Building2,
  CheckCircle2,
  ChevronRight,
  GraduationCap,
  Home,
  Info,
  Mail,
  Pencil,
  Save,
  ShieldCheck,
  User,
  UserRound,
} from 'lucide-react';
import { clsx } from 'clsx';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, ErrorState, Input, LoadingSpinner } from '@/components/ui';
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

const ROLE_LABELS: Record<string, string> = {
  COLLEGE_OWNER: 'College Owner',
  COLLEGE_ADMIN: 'College Administrator',
};

const USER_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  INACTIVE: 'Inactive',
};

const userStatusBadgeClass = (status: string) => {
  switch (status) {
    case 'ACTIVE':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200 dark:bg-emerald-950/50 dark:text-emerald-300 dark:border-emerald-800/70';
    case 'SUSPENDED':
      return 'bg-amber-50 text-amber-800 border-amber-200 dark:bg-amber-950/50 dark:text-amber-300 dark:border-amber-800/70';
    case 'INACTIVE':
      return 'bg-rose-50 text-rose-700 border-rose-200 dark:bg-rose-950/50 dark:text-rose-300 dark:border-rose-800/70';
    default:
      return 'bg-subtle text-content-secondary border-line';
  }
};

function computeInitials(firstName?: string | null, lastName?: string | null, email?: string | null): string {
  const f = (firstName ?? '').trim();
  const l = (lastName ?? '').trim();
  if (f && l) {
    return `${f[0]}${l[0]}`.toUpperCase();
  }
  if (f) {
    return f.slice(0, 2).toUpperCase();
  }
  if (email) {
    return email.slice(0, 2).toUpperCase();
  }
  return 'U';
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
    if (updateMutation.isPending) return;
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
        isApiError(err)
          ? err.message
          : 'Failed to update profile. Please try again.'
      );
    } finally {
      formSubmission.end();
    }
  };

  if (isLoading) {
    return (
      <PageContainer maxWidth="7xl">
        <div
          role="status"
          className="py-16 flex flex-col items-center justify-center rounded-2xl border border-line bg-surface shadow-sm"
        >
          <LoadingSpinner size="lg" />
          <p className="mt-3 text-sm text-content-secondary font-medium">
            Loading profile...
          </p>
        </div>
      </PageContainer>
    );
  }

  if (isError || !profile) {
    return (
      <PageContainer maxWidth="7xl">
        <ErrorState
          title="Unable to Load Profile"
          message={
            isApiError(error) ? error.message : 'Unable to load your profile.'
          }
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const persistedFullName =
    [profile.firstName, profile.lastName].filter(Boolean).join(' ').trim() ||
    profile.email;
  const initials = computeInitials(
    profile.firstName,
    profile.lastName,
    profile.email
  );
  const roleLabel = ROLE_LABELS[profile.role] || profile.role;
  const statusLabel = USER_STATUS_LABELS[profile.status] || profile.status;
  const collegeAssociation = profile.collegeName
    ? profile.collegeCode
      ? `${profile.collegeName} (${profile.collegeCode})`
      : profile.collegeName
    : profile.collegeCode || '—';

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
              <Home className="h-3.5 w-3.5" />
              <span>Settings</span>
            </span>
            <ChevronRight className="h-3.5 w-3.5" />
            <span className="font-semibold text-primary">My Profile</span>
          </nav>

          <div className="flex items-start gap-3.5">
            <div className="h-11 w-11 rounded-xl bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
              <UserRound className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-content-primary">
                My Profile
              </h1>
              <p className="text-sm text-content-secondary mt-0.5">
                View your account identity and update your personal contact details.
              </p>
            </div>
          </div>
        </div>

        {/* Profile Summary Banner */}
        <div className="rounded-2xl border border-line bg-surface p-4 sm:p-5 shadow-sm">
          <div className="rounded-xl bg-subtle/50 border border-line/70 p-4 sm:p-5 flex flex-col sm:flex-row sm:items-center gap-4">
            <div
              aria-hidden="true"
              className="h-14 w-14 rounded-full bg-primary text-white font-bold text-lg flex items-center justify-center shrink-0 shadow-xs"
            >
              {initials}
            </div>
            <div className="min-w-0 space-y-1.5">
              <h2 className="text-lg sm:text-xl font-bold text-content-primary tracking-tight break-words">
                {persistedFullName}
              </h2>
              <div className="flex flex-wrap items-center gap-2">
                <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold bg-blue-50 text-blue-700 border border-blue-200 dark:bg-blue-950/50 dark:text-blue-300 dark:border-blue-800/70">
                  <GraduationCap className="h-3.5 w-3.5" />
                  <span>{roleLabel}</span>
                </span>
                <span
                  className={clsx(
                    'inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border',
                    userStatusBadgeClass(profile.status)
                  )}
                >
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  <span>{statusLabel}</span>
                </span>
              </div>
            </div>
          </div>
        </div>

        {/* Two-Column Main Content */}
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-stretch">
          {/* Left Column: Account Identity (Read-Only) */}
          <section className="lg:col-span-6 rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm flex flex-col">
            <div className="flex items-start gap-3 pb-4 border-b border-line">
              <div className="h-9 w-9 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                <ShieldCheck className="h-4 w-4" />
              </div>
              <div>
                <h2 className="text-base font-bold text-content-primary tracking-tight">
                  Account Identity (Read-Only)
                </h2>
                <p className="text-xs text-content-secondary mt-0.5">
                  Your account and institutional association details.
                </p>
              </div>
            </div>

            <dl className="divide-y divide-line text-sm flex-1">
              <div className="py-3.5 grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                <dt className="sm:col-span-5 flex items-center gap-2.5 text-content-secondary text-xs sm:text-sm">
                  <span className="h-8 w-8 rounded-lg bg-blue-50/70 dark:bg-blue-950/40 text-primary flex items-center justify-center shrink-0">
                    <Mail className="h-4 w-4" />
                  </span>
                  <span>Email</span>
                </dt>
                <dd className="sm:col-span-7 font-medium text-content-primary break-all">
                  {profile.email || '—'}
                </dd>
              </div>

              <div className="py-3.5 grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                <dt className="sm:col-span-5 flex items-center gap-2.5 text-content-secondary text-xs sm:text-sm">
                  <span className="h-8 w-8 rounded-lg bg-blue-50/70 dark:bg-blue-950/40 text-primary flex items-center justify-center shrink-0">
                    <User className="h-4 w-4" />
                  </span>
                  <span>Role</span>
                </dt>
                <dd className="sm:col-span-7 font-medium text-content-primary">
                  {roleLabel}
                </dd>
              </div>

              <div className="py-3.5 grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                <dt className="sm:col-span-5 flex items-center gap-2.5 text-content-secondary text-xs sm:text-sm">
                  <span className="h-8 w-8 rounded-lg bg-blue-50/70 dark:bg-blue-950/40 text-primary flex items-center justify-center shrink-0">
                    <CheckCircle2 className="h-4 w-4" />
                  </span>
                  <span>Account Status</span>
                </dt>
                <dd className="sm:col-span-7">
                  <span
                    className={clsx(
                      'inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-xs font-semibold border',
                      userStatusBadgeClass(profile.status)
                    )}
                  >
                    <CheckCircle2 className="h-3 w-3" />
                    <span>{statusLabel}</span>
                  </span>
                </dd>
              </div>

              <div className="py-3.5 grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                <dt className="sm:col-span-5 flex items-center gap-2.5 text-content-secondary text-xs sm:text-sm">
                  <span className="h-8 w-8 rounded-lg bg-blue-50/70 dark:bg-blue-950/40 text-primary flex items-center justify-center shrink-0">
                    <Building2 className="h-4 w-4" />
                  </span>
                  <span>College Association</span>
                </dt>
                <dd className="sm:col-span-7 font-medium text-content-primary break-words">
                  {collegeAssociation}
                </dd>
              </div>
            </dl>
          </section>

          {/* Right Column: Personal Details */}
          <form
            onSubmit={handleSubmit(onSubmit)}
            noValidate
            className="lg:col-span-6 rounded-2xl border border-line bg-surface p-5 sm:p-6 shadow-sm flex flex-col justify-between space-y-5"
          >
            <div className="space-y-5">
              <div className="flex items-start gap-3 pb-4 border-b border-line">
                <div className="h-9 w-9 rounded-lg bg-blue-50 dark:bg-blue-950/50 border border-blue-100 dark:border-blue-800/60 text-primary flex items-center justify-center shrink-0">
                  <Pencil className="h-4 w-4" />
                </div>
                <div>
                  <h2 className="text-base font-bold text-content-primary tracking-tight">
                    Personal Details
                  </h2>
                  <p className="text-xs text-content-secondary mt-0.5">
                    Update your personal contact information.
                  </p>
                </div>
              </div>

              {formSubmission.reconciliationMessage && (
          <p role="alert" className="rounded-lg bg-subtle p-3 text-sm">
            {formSubmission.reconciliationMessage}
          </p>
        )}

              {submitError && (
                <Alert variant="error" title="Update Failed">
                  {submitError}
                </Alert>
              )}

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <Input
                  id="firstName"
                  label="First Name *"
                  type="text"
                  {...register('firstName')}
                  error={errors.firstName?.message}
                />

                <Input
                  id="lastName"
                  label="Last Name *"
                  type="text"
                  {...register('lastName')}
                  error={errors.lastName?.message}
                />

                <div className="sm:col-span-2">
                  <Input
                    id="contactPhone"
                    label="Contact Phone"
                    type="text"
                    {...register('contactPhone')}
                    error={errors.contactPhone?.message}
                  />
                </div>
              </div>

              <div className="rounded-xl border border-blue-200/80 dark:border-blue-800/60 bg-blue-50/70 dark:bg-blue-950/30 p-3.5 flex items-start gap-3">
                <Info className="h-4 w-4 text-primary shrink-0 mt-0.5" />
                <p className="text-xs text-content-secondary leading-relaxed">
                  You can update your name and contact phone here. Your email,
                  role, account status and college association are read-only on
                  this page.
                </p>
              </div>
            </div>

            <div className="flex justify-end pt-4 border-t border-line">
              <Button
                type="submit"
                variant="primary"
                disabled={!isDirty || updateMutation.isPending || formSubmission.busy || Boolean(formSubmission.reconciliationMessage)}
                isLoading={updateMutation.isPending || formSubmission.busy}
              >
                <Save className="h-4 w-4 mr-1.5" />
                {updateMutation.isPending || formSubmission.busy ? 'Saving...' : 'Save Changes'}
              </Button>
            </div>
          </form>
        </div>
      </div>
    </PageContainer>
  );
};
