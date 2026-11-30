import React, { useEffect, useRef, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import {
  AlertCircle,
  ArrowLeft,
  CheckCircle2,
  Clock,
  Info,
  Lock,
  MailCheck,
} from 'lucide-react';
import { authService } from '@/services/authService';
import { isApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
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

const acceptInvitationSchema = z
  .object({
    password: createPasswordFieldSchema('Password'),
    confirmPassword: z.string().min(1, 'Please confirm your password'),
  })
  .refine((data) => data.password === data.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });

type AcceptInvitationFormValues = z.infer<typeof acceptInvitationSchema>;

export const AcceptInvitationPage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();
  const { isAuthenticated, user } = useAuthStore();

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
  } = useForm<AcceptInvitationFormValues>({
    resolver: zodResolver(acceptInvitationSchema),
    defaultValues: {
      password: '',
      confirmPassword: '',
    },
    mode: 'onTouched',
  });

  const watchedPassword = watch('password');

  const onSubmit = async (values: AcceptInvitationFormValues) => {
    if (isSubmitting || !tokenRef.current) {
      return;
    }

    setErrorMessage(null);

    try {
      await authService.acceptInvitation({
        token: tokenRef.current,
        password: values.password,
      });
      setIsSuccess(true);
    } catch (err) {
      if (isApiError(err)) {
        if (err.errorCode === 'INVALID_OR_EXPIRED_TOKEN') {
          setTokenInvalid(true);
          setErrorMessage(
            err.message ||
              'This administrator invitation link is invalid, has expired, was revoked, or has already been used.'
          );
          return;
        }
        if (err.errorCode === 'PASSWORD_POLICY_VIOLATION') {
          setErrorMessage(
            err.message ||
              'The password violates institutional security requirements. Please choose another password.'
          );
          return;
        }
        if (err.status === 429 || err.errorCode === 'RATE_LIMIT_EXCEEDED') {
          setErrorMessage(
            'Too many attempts. Please wait a while before trying again.'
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
          err.message ||
            'Unable to accept invitation right now. Please try again.'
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
          'An unexpected error occurred while activating your account. Please try again.'
        );
      }
    }
  };

  if (isSuccess) {
    return (
      <AuthStatusCard
        variant="success"
        icon={<CheckCircle2 className="h-7 w-7" aria-hidden="true" />}
        title="Invitation accepted successfully"
        description="Your College Administrator account has been activated. You can now sign in to Acadlytic using your email and new password."
        guidance={
          <div className="space-y-2">
            <p className="font-semibold text-content-primary">What&apos;s Next:</p>
            <ul className="list-disc pl-4 space-y-1 text-content-secondary">
              <li>Sign in with your institutional email and password.</li>
              <li>
                Portal access remains subject to your institution&apos;s
                operational and approval status.
              </li>
              {isAuthenticated && user && (
                <li>
                  You are currently signed in as{' '}
                  <strong className="text-content-primary">{user.email}</strong>
                  . Sign out before signing in with the newly activated
                  administrator account.
                </li>
              )}
            </ul>
          </div>
        }
        primaryAction={
          !isAuthenticated ? (
            <Link to="/auth/login" className="w-full">
              <Button className="w-full">Sign In to Acadlytic</Button>
            </Link>
          ) : (
            <Link to="/" className="w-full">
              <Button variant="outline" className="w-full">
                Return to Current Portal
              </Button>
            </Link>
          )
        }
      />
    );
  }

  if (!hasToken) {
    return (
      <AuthStatusCard
        variant="warning"
        icon={<AlertCircle className="h-7 w-7" aria-hidden="true" />}
        title="No invitation token found"
        description="The invitation URL did not include a valid token parameter. Please open the full link from your invitation email."
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button className="w-full gap-2">
              <ArrowLeft className="h-4 w-4" />
              Back to Sign In
            </Button>
          </Link>
        }
      />
    );
  }

  if (tokenInvalid) {
    return (
      <AuthStatusCard
        variant="error"
        icon={<Clock className="h-7 w-7" aria-hidden="true" />}
        title="Invitation link invalid or expired"
        description={
          errorMessage ||
          'This administrator invitation link is invalid, has expired, was revoked, or has already been used.'
        }
        guidance={
          <div className="space-y-1.5">
            <p className="font-semibold text-content-primary">
              What you can do:
            </p>
            <ul className="list-disc pl-4 space-y-1 text-content-secondary">
              <li>
                Contact your institution&apos;s College Owner to issue a fresh
                administrator invitation.
              </li>
              <li>
                New invitation links are valid for{' '}
                <strong className="text-content-primary">72 hours</strong> and
                can only be used once.
              </li>
            </ul>
          </div>
        }
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button variant="outline" className="w-full gap-2">
              <ArrowLeft className="h-4 w-4" />
              Back to Sign In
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
          <MailCheck className="h-6 w-6" aria-hidden="true" />
        </div>
        <h2 className="text-xl sm:text-2xl font-bold text-content-primary tracking-tight">
          Accept administrator invitation
        </h2>
        <p className="text-sm text-content-secondary">
          You&apos;ve been invited to join Acadlytic as a College Administrator.
          Set a password to activate your account.
        </p>
      </div>

      {errorMessage && <Alert variant="error">{errorMessage}</Alert>}

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        <div>
          <PasswordInput
            label="Password"
            placeholder="Enter a new password"
            autoComplete="new-password"
            leadingIcon={<Lock className="h-4 w-4" />}
            error={errors.password?.message}
            disabled={isSubmitting}
            required
            {...register('password')}
          />
          <PasswordStrengthMeter
            password={watchedPassword}
            showEmailRule={false}
          />
        </div>

        <PasswordInput
          label="Confirm Password"
          placeholder="Confirm your new password"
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
            <li>Must not contain your account email address</li>
            <li>Must not be a commonly used or breached password</li>
          </ul>
        </div>

        <Button
          type="submit"
          className="w-full gap-2"
          disabled={isSubmitting}
          isLoading={isSubmitting}
        >
          <CheckCircle2 className="h-4 w-4" />
          Accept Invitation &amp; Activate Account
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
