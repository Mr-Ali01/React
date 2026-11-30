import React from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Clock, Mail, MailCheck } from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';
import { CollegeRegistrationResponse } from '@/types';

interface RegistrationSuccessViewProps {
  registration: CollegeRegistrationResponse;
}

export const RegistrationSuccessView: React.FC<
  RegistrationSuccessViewProps
> = ({ registration }) => {
  return (
    <AuthStatusCard
      variant="success"
      icon={<MailCheck className="h-7 w-7" aria-hidden="true" />}
      title="Registration Submitted!"
      description={`Your registration for ${registration.collegeName} (${registration.collegeCode}) has been received in ${registration.status} status.`}
      guidance={
        <div className="space-y-4">
          {/* Submitted Summary */}
          <div className="rounded-lg border border-line bg-surface p-3 space-y-2">
            <div className="flex items-center justify-between gap-2">
              <span className="text-content-secondary font-medium">
                Institution:
              </span>
              <span className="font-semibold text-content-primary text-right">
                {registration.collegeName}
              </span>
            </div>
            <div className="flex items-center justify-between gap-2">
              <span className="text-content-secondary font-medium">
                College Code:
              </span>
              <span className="font-mono font-semibold text-content-primary">
                {registration.collegeCode}
              </span>
            </div>
            <div className="flex items-center justify-between gap-2">
              <span className="text-content-secondary font-medium">
                College Owner Email:
              </span>
              <span className="inline-flex items-center gap-1.5 font-semibold text-primary break-all">
                <Mail className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                {registration.adminEmail}
              </span>
            </div>
          </div>

          {/* 48-Hour Email Verification Notice */}
          <div className="rounded-lg border border-info/30 bg-info/10 p-3 space-y-2">
            <div className="flex items-start gap-2">
              <Clock
                className="h-4 w-4 text-info shrink-0 mt-0.5"
                aria-hidden="true"
              />
              <div className="space-y-1">
                <p className="font-semibold text-content-primary">
                  Verify Your Email Within 48 Hours
                </p>
                <p className="text-content-secondary leading-relaxed">
                  A verification email has been queued for{' '}
                  <strong className="text-content-primary">
                    {registration.adminEmail}
                  </strong>
                  . Please check your <strong>Inbox</strong> and{' '}
                  <strong>Spam / Junk</strong> folder and click the link within{' '}
                  <strong className="text-content-primary">48 hours</strong>.
                </p>
              </div>
            </div>
          </div>

          {/* Onboarding Next Steps */}
          <div className="space-y-2">
            <p className="text-[11px] font-semibold uppercase tracking-wider text-content-secondary">
              Next Onboarding Steps
            </p>
            <ol className="list-decimal pl-4 space-y-1 text-content-secondary">
              <li>Verify your primary administrator email address.</li>
              <li>Sign in to Acadlytic with your registered credentials.</li>
              <li>Complete your restricted institutional onboarding details.</li>
              <li>Upload required institutional and signatory documents.</li>
              <li>Submit your application for Super Admin review and approval.</li>
            </ol>
          </div>
        </div>
      }
      primaryAction={
        <Link to="/auth/login" className="w-full">
          <Button className="w-full gap-2">
            Proceed to Sign In
            <ArrowRight className="h-4 w-4" />
          </Button>
        </Link>
      }
      secondaryAction={
        <p className="text-[11px] text-content-secondary">
          Once verified, sign in to access your restricted onboarding dashboard
          or request a new verification link if needed.
        </p>
      }
    />
  );
};
