import React, { useState, useEffect } from 'react';
import { useForm, FieldErrors } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Link } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRight,
  Building2,
  ClipboardCheck,
  Globe,
  GraduationCap,
  Hash,
  Link2,
  Lock,
  Mail,
  MapPin,
  Phone,
  RefreshCw,
  Search,
  Send,
  User,
  UserCheck,
} from 'lucide-react';
import { Input } from '@/components/ui/Input';
import { PasswordInput } from '@/components/ui/PasswordInput';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import {
  RegisterCollegeFormValues,
  STEP_1_FIELDS,
  STEP_2_FIELDS,
  STEP_3_FIELDS,
  getStepForField,
  registerCollegeSchema,
} from '@/schemas/registrationSchema';
import {
  useCollegeRegistration,
  usePublicUniversities,
  extractRetryAfter,
} from '@/hooks/useCollegeRegistration';
import {
  RegistrationStepNumber,
  RegistrationStepper,
} from './RegistrationStepper';
import { RegistrationReviewSection } from './RegistrationReviewSection';
import { PasswordStrengthMeter } from './PasswordStrengthMeter';
import { CollegeRegistrationResponse } from '@/types';
import { isApiError } from '@/services/api';

interface RegistrationFormProps {
  onSuccess: (data: CollegeRegistrationResponse) => void;
}

export const RegistrationForm: React.FC<RegistrationFormProps> = ({
  onSuccess,
}) => {
  const [currentStep, setCurrentStep] = useState<RegistrationStepNumber>(1);
  const [generalError, setGeneralError] = useState<{
    variant: 'error' | 'warning';
    title?: string;
    message: string;
    action?: React.ReactNode;
  } | null>(null);
  const [retryCountdown, setRetryCountdown] = useState<number | null>(null);

  const {
    register,
    handleSubmit,
    watch,
    setValue,
    trigger,
    setError,
    setFocus,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<RegisterCollegeFormValues>({
    resolver: zodResolver(registerCollegeSchema),
    mode: 'onTouched',
    defaultValues: {
      legalName: '',
      code: '',
      universitySelectionMode: 'listed',
      universityId: null,
      affiliatedUniversityName: '',
      affiliationRequestNote: '',
      websiteUrl: '',
      contactPhone: '',
      addressLine1: '',
      addressLine2: '',
      city: '',
      state: '',
      country: '',
      postalCode: '',
      adminFirstName: '',
      adminLastName: '',
      adminEmail: '',
      password: '',
      confirmPassword: '',
    },
  });

  const registrationMutation = useCollegeRegistration();
  const {
    data: publicUniversities,
    isLoading: universitiesLoading,
    isError: universitiesError,
    refetch: refetchUniversities,
  } = usePublicUniversities();
  const [universitySearch, setUniversitySearch] = useState('');
  const [universityDropdownOpen, setUniversityDropdownOpen] = useState(false);

  const watchedPassword = watch('password');
  const watchedEmail = watch('adminEmail');
  const watchedSelectionMode = watch('universitySelectionMode') ?? 'listed';
  const watchedUniversityId = watch('universityId');
  const watchedAffiliatedUniversityName = watch('affiliatedUniversityName') ?? '';
  const allValues = watch();

  const filteredUniversities = React.useMemo(() => {
    const list = publicUniversities ?? [];
    if (!universitySearch.trim()) return list;
    const q = universitySearch.trim().toLowerCase();
    return list.filter(
      (u) =>
        u.name.toLowerCase().includes(q) ||
        u.code.toLowerCase().includes(q) ||
        (u.shortName && u.shortName.toLowerCase().includes(q))
    );
  }, [publicUniversities, universitySearch]);

  useEffect(() => {
    if (retryCountdown === null || retryCountdown <= 0) return;

    const timer = setInterval(() => {
      setRetryCountdown((prev) => {
        if (prev === null || prev <= 1) {
          clearInterval(timer);
          return null;
        }
        return prev - 1;
      });
    }, 1000);

    return () => clearInterval(timer);
  }, [retryCountdown]);

  const navigateAndFocusField = (
    step: 1 | 2 | 3,
    field: keyof RegisterCollegeFormValues
  ) => {
    setCurrentStep(step);
    requestAnimationFrame(() => {
      setFocus(field);
    });
  };

  const handleNextStep = async () => {
    setGeneralError(null);

    if (currentStep === 1) {
      const valid = await trigger(STEP_1_FIELDS);
      if (valid) setCurrentStep(2);
      return;
    }

    if (currentStep === 2) {
      const valid = await trigger(STEP_2_FIELDS);
      if (valid) setCurrentStep(3);
      return;
    }

    if (currentStep === 3) {
      const valid = await trigger(STEP_3_FIELDS);
      if (valid) setCurrentStep(4);
    }
  };

  const handleBackStep = () => {
    setGeneralError(null);
    if (currentStep > 1) {
      setCurrentStep((prev) => (prev - 1) as RegistrationStepNumber);
    }
  };

  const handleEditSection = (step: 1 | 2 | 3) => {
    setGeneralError(null);
    setCurrentStep(step);
  };

  const onInvalidSubmit = (formErrors: FieldErrors<RegisterCollegeFormValues>) => {
    const firstKey = Object.keys(formErrors)[0] as
      | keyof RegisterCollegeFormValues
      | undefined;
    if (firstKey) {
      const targetStep = getStepForField(firstKey);
      navigateAndFocusField(targetStep, firstKey);
    }
  };

  const onSubmit = async (values: RegisterCollegeFormValues) => {
    if (isSubmitting || registrationMutation.isPending) return;
    setGeneralError(null);

    try {
      const response = await registrationMutation.mutateAsync(values);
      reset();
      onSuccess(response);
    } catch (err: unknown) {
      if (isApiError(err)) {
        const errorCode = err.errorCode;

        if (
          errorCode === 'VALIDATION_ERROR' &&
          typeof err.errors === 'object' &&
          err.errors !== null
        ) {
          const fieldMap = err.errors as Record<string, string>;
          const entries = Object.entries(fieldMap);
          let earliestStep: 1 | 2 | 3 = 3;
          let focusField: keyof RegisterCollegeFormValues | null = null;

          entries.forEach(([field, msg]) => {
            const typedField = field as keyof RegisterCollegeFormValues;
            setError(typedField, {
              type: 'server',
              message: msg,
            });
            const stepForField = getStepForField(typedField);
            if (!focusField || stepForField < earliestStep) {
              earliestStep = stepForField;
              focusField = typedField;
            }
          });

          if (focusField) {
            navigateAndFocusField(earliestStep, focusField);
          }

          setGeneralError({
            variant: 'error',
            title: 'Validation Failed',
            message: 'Please correct the highlighted fields and try again.',
          });
          return;
        }

        if (errorCode === 'PASSWORD_POLICY_VIOLATION') {
          setError('password', {
            type: 'server',
            message: err.message,
          });
          navigateAndFocusField(3, 'password');
          setGeneralError({
            variant: 'error',
            title: 'Password Rejected',
            message: err.message,
          });
          return;
        }

        if (errorCode === 'COLLEGE_CODE_ALREADY_EXISTS') {
          setError('code', {
            type: 'server',
            message: 'This college code is already registered.',
          });
          navigateAndFocusField(1, 'code');
          setGeneralError({
            variant: 'error',
            title: 'College Code Unavailable',
            message:
              'The requested college code is already registered. Please choose a different code.',
          });
          return;
        }

        if (errorCode === 'EMAIL_ALREADY_EXISTS') {
          setError('adminEmail', {
            type: 'server',
            message:
              'An active account with this email address already exists.',
          });
          navigateAndFocusField(3, 'adminEmail');
          setGeneralError({
            variant: 'error',
            title: 'Email Already Registered',
            message:
              'An active account with this administrator email address already exists.',
            action: (
              <Link
                to="/auth/login"
                className="font-semibold underline text-primary ml-1"
              >
                Sign in to your account
              </Link>
            ),
          });
          return;
        }

        if (errorCode === 'RATE_LIMIT_EXCEEDED' || err.status === 429) {
          const retryAfter = extractRetryAfter(err);
          if (retryAfter !== null && retryAfter > 0) {
            setRetryCountdown(retryAfter);
          } else {
            setGeneralError({
              variant: 'warning',
              title: 'Rate Limit Exceeded',
              message:
                'Too many registration requests from this IP address. Please wait a while before retrying.',
              action: (
                <button
                  type="button"
                  onClick={() => setGeneralError(null)}
                  className="font-semibold underline ml-2"
                >
                  Dismiss
                </button>
              ),
            });
          }
          return;
        }

        if (errorCode === 'CSRF_TOKEN_INVALID') {
          setGeneralError({
            variant: 'error',
            title: 'Security Token Error',
            message:
              'Your security token expired. Please refresh the page or try submitting again.',
          });
          return;
        }

        setGeneralError({
          variant: 'error',
          title: 'Registration Error',
          message:
            err.message ||
            'An error occurred while submitting your application.',
        });
        if (
          err.message?.toLowerCase().includes('university') ||
          errorCode === 'VALIDATION_ERROR'
        ) {
          void refetchUniversities();
        }
        return;
      }

      setGeneralError({
        variant: 'error',
        title: 'Connection Error',
        message:
          'Unable to reach the Acadlytic platform. Please verify your internet connection and try again.',
      });
    }
  };

  const isRateLimited = retryCountdown !== null && retryCountdown > 0;
  const isPending = isSubmitting || registrationMutation.isPending;

  return (
    <form
      onSubmit={handleSubmit(onSubmit, onInvalidSubmit)}
      className="space-y-6"
      noValidate
    >
      <RegistrationStepper
        currentStep={currentStep}
        onSelectStep={(step) => {
          if (step < currentStep) {
            setGeneralError(null);
            setCurrentStep(step);
          }
        }}
      />

      {isRateLimited && (
        <Alert variant="warning" title="Rate Limit Exceeded">
          Too many registration requests from this IP address. Please wait{' '}
          <strong>{retryCountdown} seconds</strong> before trying again.
        </Alert>
      )}

      {generalError && (
        <Alert variant={generalError.variant} title={generalError.title}>
          <div className="flex flex-wrap items-center gap-1">
            <span>{generalError.message}</span>
            {generalError.action}
          </div>
        </Alert>
      )}

      {/* Step 1: Institution Details */}
      {currentStep === 1 && (
        <div className="rounded-xl border border-line bg-surface p-4 sm:p-5 space-y-4">
          <div className="flex items-start gap-3 pb-2 border-b border-line/60">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-nav-active text-nav-active-text">
              <Building2 className="h-4 w-4" aria-hidden="true" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-content-primary">
                Institution Details
              </h3>
              <p className="text-xs text-content-secondary">
                Provide the basic information about your college or institution.
              </p>
            </div>
          </div>

          <Input
            label="College Legal Name"
            placeholder="e.g. Horizon Institute of Science & Technology"
            leadingIcon={<Building2 className="h-4 w-4" />}
            error={errors.legalName?.message}
            disabled={isPending}
            required
            {...register('legalName')}
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input
              label="College Code"
              placeholder="e.g. HORIZON-TECH"
              leadingIcon={<Hash className="h-4 w-4" />}
              helperText="Letters, numbers, underscores, and hyphens (normalized to uppercase)."
              error={errors.code?.message}
              disabled={isPending}
              required
              {...register('code')}
            />
            <Input
              label="Contact Phone"
              type="tel"
              placeholder="+1-555-0199"
              leadingIcon={<Phone className="h-4 w-4" />}
              error={errors.contactPhone?.message}
              disabled={isPending}
              required
              {...register('contactPhone')}
            />
          </div>

          <div className="space-y-3 rounded-xl border border-line/80 bg-subtle/30 p-3.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold text-content-primary flex items-center gap-1.5">
                <GraduationCap className="h-4 w-4 text-primary" />
                University Affiliation *
              </span>
              {watchedSelectionMode === 'not_listed' && (
                <button
                  type="button"
                  disabled={isPending}
                  onClick={() => {
                    setValue('universitySelectionMode', 'listed', { shouldValidate: false });
                    setValue('affiliationRequestNote', '', { shouldValidate: false });
                    setValue('affiliatedUniversityName', '', { shouldValidate: false });
                    setUniversitySearch('');
                    setUniversityDropdownOpen(true);
                  }}
                  className="rounded-md px-2.5 py-1 text-xs font-medium bg-surface border border-line text-content-secondary hover:text-content-primary transition-colors"
                >
                  Choose Listed University
                </button>
              )}
            </div>

            {watchedSelectionMode === 'listed' ? (
              <div className="space-y-2.5">
                {universitiesError ? (
                  <Alert variant="error">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span>
                        Failed to load active universities. Retry or choose &quot;Other
                        University&quot; if your university is unavailable.
                      </span>
                      <div className="flex items-center gap-2">
                        <Button
                          type="button"
                          size="sm"
                          variant="outline"
                          onClick={() => refetchUniversities()}
                        >
                          <RefreshCw className="h-3.5 w-3.5 mr-1" />
                          Retry
                        </Button>
                        <Button
                          type="button"
                          size="sm"
                          variant="outline"
                          onClick={() => {
                            setValue('universitySelectionMode', 'not_listed', {
                              shouldValidate: false,
                            });
                            setValue('universityId', null, { shouldValidate: false });
                          }}
                        >
                          Other University
                        </Button>
                      </div>
                    </div>
                  </Alert>
                ) : (
                  <div className="relative">
                    <Input
                      label="Affiliated University"
                      role="combobox"
                      aria-expanded={universityDropdownOpen}
                      aria-autocomplete="list"
                      placeholder={
                        universitiesLoading
                          ? 'Loading active universities...'
                          : 'Search or select affiliated university...'
                      }
                      value={
                        universityDropdownOpen
                          ? universitySearch
                          : watchedUniversityId
                            ? watchedAffiliatedUniversityName
                            : universitySearch
                      }
                      onFocus={() => setUniversityDropdownOpen(true)}
                      onBlur={() => {
                        setTimeout(() => setUniversityDropdownOpen(false), 150);
                      }}
                      onChange={(e) => {
                        setUniversitySearch(e.target.value);
                        setUniversityDropdownOpen(true);
                        if (watchedUniversityId) {
                          setValue('universityId', null, { shouldValidate: true });
                          setValue('affiliatedUniversityName', '', { shouldValidate: true });
                        }
                      }}
                      leadingIcon={<Search className="h-4 w-4" />}
                      error={errors.affiliatedUniversityName?.message || errors.universityId?.message}
                      disabled={isPending || universitiesLoading}
                    />
                    {universityDropdownOpen && !universitiesLoading && (
                      <div
                        role="listbox"
                        aria-label="Affiliated Universities"
                        className="absolute z-20 mt-1 max-h-60 w-full overflow-y-auto rounded-lg border border-line bg-surface shadow-lg divide-y divide-line"
                      >
                        {filteredUniversities.length === 0 ? (
                          <div className="px-3 py-2.5 text-xs text-content-secondary">
                            No matching universities found
                            {universitySearch.trim() ? ` for "${universitySearch.trim()}"` : ''}.
                          </div>
                        ) : (
                          filteredUniversities.map((u) => (
                            <button
                              key={u.id}
                              type="button"
                              role="option"
                              aria-selected={watchedUniversityId === u.id}
                              onMouseDown={(e) => e.preventDefault()}
                              onClick={() => {
                                setValue('universitySelectionMode', 'listed', {
                                  shouldValidate: true,
                                });
                                setValue('universityId', u.id, { shouldValidate: true });
                                setValue('affiliatedUniversityName', u.name, {
                                  shouldValidate: true,
                                });
                                setValue('affiliationRequestNote', '', { shouldValidate: false });
                                setUniversitySearch(u.name);
                                setUniversityDropdownOpen(false);
                              }}
                              className={`w-full px-3 py-2 text-left text-xs hover:bg-subtle transition-colors flex items-center justify-between gap-2 ${
                                watchedUniversityId === u.id
                                  ? 'bg-primary/10 text-primary font-semibold'
                                  : 'text-content-primary'
                              }`}
                            >
                              <span>
                                {u.name} ({u.code})
                              </span>
                              {u.location && (
                                <span className="text-[11px] text-content-secondary shrink-0">
                                  {u.location}
                                </span>
                              )}
                            </button>
                          ))
                        )}
                        <button
                          type="button"
                          role="option"
                          aria-selected={false}
                          onMouseDown={(e) => e.preventDefault()}
                          onClick={() => {
                            const searched = universitySearch.trim();
                            setValue('universitySelectionMode', 'not_listed', {
                              shouldValidate: false,
                            });
                            setValue('universityId', null, { shouldValidate: false });
                            setValue('affiliatedUniversityName', searched, {
                              shouldValidate: Boolean(searched),
                            });
                            setUniversityDropdownOpen(false);
                          }}
                          className="w-full px-3 py-2.5 text-left text-xs font-medium text-primary hover:bg-primary/10 transition-colors"
                        >
                          Other University (Not Listed)
                          {universitySearch.trim()
                            ? ` — use "${universitySearch.trim()}"`
                            : ''}
                        </button>
                      </div>
                    )}
                  </div>
                )}
              </div>
            ) : (
              <div className="space-y-3">
                <Alert variant="info">
                  <span className="text-xs">
                    Your university is not currently available in the academic catalog. Provide its
                    correct affiliation details. Your college can continue the registration process,
                    and Super Admin can reconcile the affiliation during or after review.
                  </span>
                </Alert>
                <Input
                  label="Affiliated University Name"
                  placeholder="e.g. State Technological University"
                  leadingIcon={<GraduationCap className="h-4 w-4" />}
                  error={errors.affiliatedUniversityName?.message}
                  disabled={isPending}
                  required
                  {...register('affiliatedUniversityName')}
                />
                <Input
                  label="Affiliation Request Note (Optional)"
                  placeholder="e.g. University code, state, or official affiliation reference"
                  error={errors.affiliationRequestNote?.message}
                  disabled={isPending}
                  maxLength={500}
                  {...register('affiliationRequestNote')}
                />
              </div>
            )}
          </div>

          <Input
            label="Official Website URL"
            type="url"
            placeholder="https://www.horizon.edu (Optional)"
            leadingIcon={<Link2 className="h-4 w-4" />}
            error={errors.websiteUrl?.message}
            disabled={isPending}
            {...register('websiteUrl')}
          />

          <div className="pt-3 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3 border-t border-line/60">
            <Link
              to="/auth/login"
              className="inline-flex items-center justify-center gap-1.5 text-xs font-medium text-primary hover:underline"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              Already registered? Sign in
            </Link>
            <Button
              type="button"
              onClick={handleNextStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              Continue to Address
              <ArrowRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}

      {/* Step 2: Campus Address */}
      {currentStep === 2 && (
        <div className="rounded-xl border border-line bg-surface p-4 sm:p-5 space-y-4">
          <div className="flex items-start gap-3 pb-2 border-b border-line/60">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-nav-active text-nav-active-text">
              <MapPin className="h-4 w-4" aria-hidden="true" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-content-primary">
                Campus Address
              </h3>
              <p className="text-xs text-content-secondary">
                Provide the physical address and location of your college campus.
              </p>
            </div>
          </div>

          <Input
            label="Address Line 1"
            placeholder="e.g. Street Address, Campus Building"
            leadingIcon={<MapPin className="h-4 w-4" />}
            error={errors.addressLine1?.message}
            disabled={isPending}
            required
            {...register('addressLine1')}
          />

          <Input
            label="Address Line 2"
            placeholder="e.g. Suite, Wing, Landmark (Optional)"
            leadingIcon={<MapPin className="h-4 w-4" />}
            error={errors.addressLine2?.message}
            disabled={isPending}
            {...register('addressLine2')}
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input
              label="City"
              placeholder="e.g. Bengaluru"
              error={errors.city?.message}
              disabled={isPending}
              required
              {...register('city')}
            />
            <Input
              label="State / Province"
              placeholder="e.g. Karnataka"
              error={errors.state?.message}
              disabled={isPending}
              required
              {...register('state')}
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input
              label="Country"
              placeholder="e.g. India"
              leadingIcon={<Globe className="h-4 w-4" />}
              error={errors.country?.message}
              disabled={isPending}
              required
              {...register('country')}
            />
            <Input
              label="Postal / PIN Code"
              placeholder="e.g. 560001"
              error={errors.postalCode?.message}
              disabled={isPending}
              required
              {...register('postalCode')}
            />
          </div>

          <div className="pt-3 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3 border-t border-line/60">
            <Button
              type="button"
              variant="outline"
              onClick={handleBackStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              <ArrowLeft className="h-4 w-4" />
              Back to Institution Details
            </Button>
            <Button
              type="button"
              onClick={handleNextStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              Continue to College Owner Account
              <ArrowRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}

      {/* Step 3: Administrator Account */}
      {currentStep === 3 && (
        <div className="rounded-xl border border-line bg-surface p-4 sm:p-5 space-y-4">
          <div className="flex items-start gap-3 pb-2 border-b border-line/60">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-nav-active text-nav-active-text">
              <UserCheck className="h-4 w-4" aria-hidden="true" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-content-primary">
                College Owner Account
              </h3>
              <p className="text-xs text-content-secondary">
                Create the primary administrator account for your institution.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input
              label="Administrator First Name"
              placeholder="e.g. John"
              leadingIcon={<User className="h-4 w-4" />}
              autoComplete="given-name"
              error={errors.adminFirstName?.message}
              disabled={isPending}
              required
              {...register('adminFirstName')}
            />
            <Input
              label="Administrator Last Name"
              placeholder="e.g. Doe"
              leadingIcon={<User className="h-4 w-4" />}
              autoComplete="family-name"
              error={errors.adminLastName?.message}
              disabled={isPending}
              required
              {...register('adminLastName')}
            />
          </div>

          <Input
            label="Administrator Official Email"
            type="email"
            placeholder="e.g. admin@college.edu"
            leadingIcon={<Mail className="h-4 w-4" />}
            autoComplete="email"
            helperText="This will be your login email for Acadlytic."
            error={errors.adminEmail?.message}
            disabled={isPending}
            required
            {...register('adminEmail')}
          />

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <PasswordInput
              label="Password"
              placeholder="Minimum 12 characters"
              leadingIcon={<Lock className="h-4 w-4" />}
              autoComplete="new-password"
              error={errors.password?.message}
              disabled={isPending}
              required
              {...register('password')}
            />
            <PasswordInput
              label="Confirm Password"
              placeholder="Re-enter the password"
              leadingIcon={<Lock className="h-4 w-4" />}
              autoComplete="new-password"
              error={errors.confirmPassword?.message}
              disabled={isPending}
              required
              {...register('confirmPassword')}
            />
          </div>

          <PasswordStrengthMeter
            password={watchedPassword}
            adminEmail={watchedEmail}
          />

          <div className="pt-3 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3 border-t border-line/60">
            <Button
              type="button"
              variant="outline"
              onClick={handleBackStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              <ArrowLeft className="h-4 w-4" />
              Back to Campus Address
            </Button>
            <Button
              type="button"
              onClick={handleNextStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              Continue to Review &amp; Submit
              <ArrowRight className="h-4 w-4" />
            </Button>
          </div>
        </div>
      )}

      {/* Step 4: Review & Submit */}
      {currentStep === 4 && (
        <div className="rounded-xl border border-line bg-surface p-4 sm:p-5 space-y-4">
          <div className="flex items-start gap-3 pb-2 border-b border-line/60">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-nav-active text-nav-active-text">
              <ClipboardCheck className="h-4 w-4" aria-hidden="true" />
            </div>
            <div>
              <h3 className="text-base font-semibold text-content-primary">
                Review &amp; Submit
              </h3>
              <p className="text-xs text-content-secondary">
                Please verify all details below. You can edit any section before
                submitting.
              </p>
            </div>
          </div>

          <div className="space-y-3">
            <RegistrationReviewSection
              title="Institution Details"
              icon={Building2}
              onEdit={() => handleEditSection(1)}
              items={[
                {
                  label: 'College Legal Name',
                  value: allValues.legalName.trim() || 'Not provided',
                },
                {
                  label: 'College Code',
                  value: allValues.code.trim().toUpperCase() || 'Not provided',
                  isMono: true,
                },
                {
                  label: 'Contact Phone',
                  value: allValues.contactPhone.trim() || 'Not provided',
                },
                {
                  label: 'Affiliated University',
                  value:
                    allValues.affiliatedUniversityName.trim() || 'Not provided',
                },
                {
                  label: 'Official Website',
                  value: allValues.websiteUrl?.trim() || 'Not provided',
                },
              ]}
            />

            <RegistrationReviewSection
              title="Campus Address"
              icon={MapPin}
              onEdit={() => handleEditSection(2)}
              items={[
                {
                  label: 'Address Line 1',
                  value: allValues.addressLine1.trim() || 'Not provided',
                },
                {
                  label: 'Address Line 2',
                  value: allValues.addressLine2?.trim() || 'Not provided',
                },
                {
                  label: 'City',
                  value: allValues.city.trim() || 'Not provided',
                },
                {
                  label: 'State / Province',
                  value: allValues.state.trim() || 'Not provided',
                },
                {
                  label: 'Country',
                  value: allValues.country.trim() || 'Not provided',
                },
                {
                  label: 'Postal / PIN Code',
                  value: allValues.postalCode.trim() || 'Not provided',
                  isMono: true,
                },
              ]}
            />

            <RegistrationReviewSection
              title="College Owner Account"
              icon={UserCheck}
              onEdit={() => handleEditSection(3)}
              items={[
                {
                  label: 'Administrator Name',
                  value:
                    `${allValues.adminFirstName.trim()} ${allValues.adminLastName.trim()}`.trim() ||
                    'Not provided',
                },
                {
                  label: 'Official Email',
                  value:
                    allValues.adminEmail.trim().toLowerCase() || 'Not provided',
                },
                {
                  label: 'Password',
                  value: 'Password configured',
                },
              ]}
            />
          </div>

          <div className="pt-3 flex flex-col-reverse sm:flex-row sm:items-center sm:justify-between gap-3 border-t border-line/60">
            <Button
              type="button"
              variant="outline"
              onClick={handleBackStep}
              disabled={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              <ArrowLeft className="h-4 w-4" />
              Back to College Owner Account
            </Button>
            <Button
              type="submit"
              disabled={isPending || isRateLimited}
              isLoading={isPending}
              className="gap-2 w-full sm:w-auto"
            >
              <Send className="h-4 w-4" />
              Submit Registration
            </Button>
          </div>
        </div>
      )}
    </form>
  );
};
