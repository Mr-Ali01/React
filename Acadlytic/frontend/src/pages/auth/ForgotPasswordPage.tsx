import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { ArrowLeft, KeyRound, Mail, MailCheck, RefreshCw, Send } from 'lucide-react';

import { authService } from '@/services/authService';
import { isApiError } from '@/services/api';
import { Input } from '@/components/ui/Input';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';

const forgotPasswordSchema = z.object({
  email: z
    .string()
    .min(1, 'Email is required')
    .email('Please enter a valid institutional email address'),
});

type ForgotPasswordFormValues = z.infer<typeof forgotPasswordSchema>;

function getRecoveryErrorMessage(error: unknown): string {
  if (isApiError(error)) {
    if (error.status === 429 || error.errorCode === 'RATE_LIMIT_EXCEEDED') {
      if (error.retryAfter && error.retryAfter > 0) {
        return `Too many password recovery requests. Please wait ${error.retryAfter} seconds before trying again.`;
      }
      return 'Too many password recovery requests. Please wait a while before trying again.';
    }
    if (error.errorCode === 'CSRF_TOKEN_INVALID') {
      return 'Security token expired. Please refresh the page and try again.';
    }
    if (error.status && error.status >= 500) {
      return 'Unable to process your request right now. Please try again shortly.';
    }
    return error.message || 'Unable to send recovery instructions. Please try again.';
  }

  if (error instanceof Error && error.message.includes('Network Error')) {
    return 'Unable to connect to the server. Please check your network connection and try again.';
  }

  return 'Unable to reach Acadlytic right now. Please check your connection and try again.';
}

export const ForgotPasswordPage: React.FC = () => {
  const [isSubmitted, setIsSubmitted] = useState(false);
  const [submittedEmail, setSubmittedEmail] = useState('');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [isResending, setIsResending] = useState(false);
  const [resendFeedback, setResendFeedback] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<ForgotPasswordFormValues>({
    resolver: zodResolver(forgotPasswordSchema),
    defaultValues: { email: '' },
    mode: 'onTouched',
  });

  const onSubmit = async (values: ForgotPasswordFormValues) => {
    if (isSubmitting) return;
    setErrorMessage(null);
    try {
      await authService.forgotPassword({ email: values.email });
      setSubmittedEmail(values.email);
      setIsSubmitted(true);
    } catch (err) {
      setErrorMessage(getRecoveryErrorMessage(err));
    }
  };

  const handleExplicitResend = async () => {
    if (!submittedEmail || isResending) return;
    setIsResending(true);
    setErrorMessage(null);
    setResendFeedback(null);
    try {
      await authService.forgotPassword({ email: submittedEmail });
      setResendFeedback(
        'If an eligible account exists for the email address provided, a new reset request has been processed.'
      );
    } catch (err) {
      setErrorMessage(getRecoveryErrorMessage(err));
    } finally {
      setIsResending(false);
    }
  };

  if (isSubmitted) {
    return (
      <AuthStatusCard
        variant="info"
        icon={<MailCheck className="h-7 w-7" aria-hidden="true" />}
        title="Check your email"
        description={`If an eligible account exists for ${submittedEmail}, password reset instructions will be sent.`}
        guidance={
          <div className="space-y-3">
            <div className="space-y-1.5">
              <p className="font-semibold text-content-primary">
                Didn&apos;t receive the email?
              </p>
              <ul className="list-disc pl-4 space-y-1 text-content-secondary">
                <li>Check your inbox and spam or junk folder.</li>
                <li>
                  The password reset link is valid for{' '}
                  <strong className="text-content-primary">60 minutes (1 hour)</strong>.
                </li>
                <li>You can request a new reset link below if needed.</li>
              </ul>
            </div>

            {resendFeedback && (
              <Alert variant="success">{resendFeedback}</Alert>
            )}
            {errorMessage && <Alert variant="error">{errorMessage}</Alert>}

            <Button
              type="button"
              variant="outline"
              size="sm"
              className="w-full gap-2"
              onClick={handleExplicitResend}
              disabled={isResending}
              isLoading={isResending}
            >
              <RefreshCw className="h-3.5 w-3.5" />
              Resend Reset Link
            </Button>
          </div>
        }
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

  return (
    <div className="space-y-6">
      <div className="text-center space-y-2">
        <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl border border-primary/20 bg-primary/10 text-primary">
          <KeyRound className="h-6 w-6" aria-hidden="true" />
        </div>
        <h2 className="text-xl sm:text-2xl font-bold text-content-primary tracking-tight">
          Forgot your password?
        </h2>
        <p className="text-sm text-content-secondary">
          Enter your registered institutional email address and we&apos;ll send
          you a link to reset your password.
        </p>
      </div>

      {errorMessage && <Alert variant="error">{errorMessage}</Alert>}

      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
        <Input
          label="Email Address"
          type="email"
          placeholder="admin@college.edu"
          autoComplete="email"
          leadingIcon={<Mail className="h-4 w-4" />}
          error={errors.email?.message}
          disabled={isSubmitting}
          required
          {...register('email')}
        />

        <Button
          type="submit"
          className="w-full gap-2"
          disabled={isSubmitting}
          isLoading={isSubmitting}
        >
          <Send className="h-4 w-4" />
          Send reset link
        </Button>

        <div className="pt-2 text-center">
          <Link
            to="/auth/login"
            className="text-xs font-medium text-primary hover:underline inline-flex items-center gap-1.5"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to sign in
          </Link>
        </div>
      </form>
    </div>
  );
};
