import React from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  Clock,
  RefreshCw,
  ShieldCheck,
  XCircle,
} from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Alert } from '@/components/ui/Alert';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';
import { VerifyEmailResponse } from '@/types';
import { ResendVerificationButton } from './ResendVerificationButton';

export type VerificationUIState =
  | 'LOADING'
  | 'SUCCESS'
  | 'ALREADY_VERIFIED'
  | 'INVALID_OR_EXPIRED'
  | 'MISSING_TOKEN'
  | 'ACCOUNT_INACTIVE'
  | 'SERVER_ERROR';

interface VerifyEmailStatusCardProps {
  state: VerificationUIState;
  data?: VerifyEmailResponse | null;
  errorMessage?: string | null;
  isAuthenticated?: boolean;
  canResend?: boolean;
  onRetry?: () => void;
}

export const VerifyEmailStatusCard: React.FC<VerifyEmailStatusCardProps> = ({
  state,
  data,
  errorMessage,
  isAuthenticated = false,
  canResend = false,
  onRetry,
}) => {
  if (state === 'LOADING') {
    return (
      <AuthStatusCard
        variant="loading"
        title="Verifying Email Address"
        description="Please wait while we validate your single-use 48-hour security token..."
      />
    );
  }

  if (state === 'SUCCESS' && data) {
    const formattedDate = data.verifiedAt
      ? new Date(data.verifiedAt).toLocaleString()
      : 'Just now';

    return (
      <AuthStatusCard
        variant="success"
        icon={<CheckCircle2 className="h-7 w-7" aria-hidden="true" />}
        title="Email Verified Successfully"
        description={`Your administrator email address (${data.email}) has been verified. You can now sign in and complete your institutional onboarding.`}
        guidance={
          <div className="space-y-3">
            <div className="rounded-lg border border-line bg-surface p-3 space-y-1.5">
              <div className="flex justify-between items-center gap-2">
                <span className="text-content-secondary font-medium">
                  Verified Email:
                </span>
                <span className="font-semibold text-content-primary break-all">
                  {data.email}
                </span>
              </div>
              <div className="flex justify-between items-center gap-2">
                <span className="text-content-secondary font-medium">
                  Verified At:
                </span>
                <span className="font-mono text-content-primary">
                  {formattedDate}
                </span>
              </div>
              <div className="flex justify-between items-center gap-2">
                <span className="text-content-secondary font-medium">
                  Email Status:
                </span>
                <span className="inline-flex items-center gap-1 font-semibold text-success">
                  <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
                  Confirmed
                </span>
              </div>
            </div>

            <div className="space-y-1.5">
              <p className="font-semibold text-content-primary">Next Steps:</p>
              <ol className="list-decimal pl-4 space-y-1 text-content-secondary">
                <li>Sign in to your Acadlytic account.</li>
                <li>Complete your institutional onboarding details.</li>
                <li>Upload the required accreditation and signatory documents.</li>
                <li>Submit your application for Super Admin review and approval.</li>
              </ol>
            </div>

            <Alert
              variant="info"
              title="College Approval Remains Separate"
              className="text-xs"
            >
              Email verification confirms your administrator identity. Full
              academic access unlocks only after Super Admin review and
              approval.
            </Alert>
          </div>
        }
        primaryAction={
          isAuthenticated ? (
            <Link to="/onboarding-status" className="w-full">
              <Button className="w-full gap-2">
                Go to Onboarding Dashboard
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          ) : (
            <Link to="/auth/login" className="w-full">
              <Button className="w-full gap-2">
                Sign In to Acadlytic
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          )
        }
      />
    );
  }

  if (state === 'ALREADY_VERIFIED') {
    return (
      <AuthStatusCard
        variant="info"
        icon={<CheckCircle2 className="h-7 w-7" aria-hidden="true" />}
        title="Email Already Verified"
        description="Your administrator email address has already been confirmed. You do not need to verify it again."
        primaryAction={
          isAuthenticated ? (
            <Link to="/onboarding-status" className="w-full">
              <Button className="w-full gap-2">
                Go to Onboarding Dashboard
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          ) : (
            <Link to="/auth/login" className="w-full">
              <Button className="w-full gap-2">
                Sign In to Acadlytic
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          )
        }
      />
    );
  }

  if (state === 'INVALID_OR_EXPIRED') {
    return (
      <AuthStatusCard
        variant="warning"
        icon={<Clock className="h-7 w-7" aria-hidden="true" />}
        title="Verification Link Invalid or Expired"
        description={
          errorMessage ||
          'This verification link is invalid, has expired (links are valid for 48 hours), or has already been used.'
        }
        guidance={
          isAuthenticated && canResend ? (
            <div className="space-y-3">
              <p className="font-medium text-content-primary">
                You are currently signed in. You can request a fresh
                verification link below:
              </p>
              <ResendVerificationButton variant="primary" className="w-full" />
            </div>
          ) : (
            <div className="space-y-1.5">
              <p className="font-semibold text-content-primary">
                Need a fresh verification link?
              </p>
              <p className="text-content-secondary leading-relaxed">
                Sign in with your administrator email and password. Your
                restricted onboarding dashboard provides an option to resend the
                verification email.
              </p>
            </div>
          )
        }
        primaryAction={
          !(isAuthenticated && canResend) ? (
            <Link to="/auth/login" className="w-full">
              <Button className="w-full gap-2">
                Sign In to Request New Link
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          ) : undefined
        }
      />
    );
  }

  if (state === 'MISSING_TOKEN') {
    return (
      <AuthStatusCard
        variant="warning"
        icon={<AlertCircle className="h-7 w-7" aria-hidden="true" />}
        title="No Verification Token Found"
        description="The verification URL did not include a valid token parameter. Please open the full link from your verification email."
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button className="w-full">Sign In to Acadlytic</Button>
          </Link>
        }
        secondaryAction={
          <Link to="/auth/register-college" className="w-full">
            <Button variant="outline" className="w-full">
              Register an Institution
            </Button>
          </Link>
        }
      />
    );
  }

  if (state === 'ACCOUNT_INACTIVE') {
    return (
      <AuthStatusCard
        variant="error"
        icon={<XCircle className="h-7 w-7" aria-hidden="true" />}
        title="Account Inactive"
        description="Your administrator account has been deactivated or suspended. Please contact Acadlytic support for assistance."
        primaryAction={
          <Link to="/" className="w-full">
            <Button variant="outline" className="w-full">
              Back to Home
            </Button>
          </Link>
        }
      />
    );
  }

  return (
    <AuthStatusCard
      variant="error"
      icon={<AlertTriangle className="h-7 w-7" aria-hidden="true" />}
      title="Verification Failed"
      description={
        errorMessage ||
        'Unable to communicate with the verification server. Please check your internet connection and try again.'
      }
      primaryAction={
        onRetry ? (
          <Button onClick={onRetry} className="w-full gap-2">
            <RefreshCw className="h-4 w-4" />
            Try Again
          </Button>
        ) : undefined
      }
      secondaryAction={
        <Link to="/auth/login" className="w-full">
          <Button variant="outline" className="w-full">
            Proceed to Sign In
          </Button>
        </Link>
      }
    />
  );
};
