import React from 'react';
import { Outlet, Link, useLocation } from 'react-router-dom';
import {
  Building2,
  ClipboardCheck,
  KeyRound,
  Layers,
  Lock,
  Mail,
  ShieldCheck,
} from 'lucide-react';
import { BrandLogo } from '@/components/brand/BrandLogo';
import { ThemeSwitcher } from '@/components/navigation/ThemeSwitcher';
import {
  AuthBrandFeature,
  AuthBrandPanel,
} from '@/components/auth/AuthBrandPanel';
import { AuthFormCard } from '@/components/auth/AuthFormCard';
import { AuthFooter } from '@/components/auth/AuthFooter';

interface BrandPanelConfig {
  heading: string;
  description: string;
  features: AuthBrandFeature[];
}

function getBrandPanelConfig(pathname: string): BrandPanelConfig {
  if (pathname.includes('/auth/register-college')) {
    return {
      heading: 'Register Your Institution',
      description:
        'Get started with Acadlytic by registering your college and nominating a primary administrator.',
      features: [
        {
          icon: Building2,
          title: 'Institutional Onboarding',
          description:
            'Register your college with official details and administrator account.',
        },
        {
          icon: ShieldCheck,
          title: 'Verification & Approval',
          description:
            'Complete email verification and submit your application for Acadlytic review.',
        },
        {
          icon: Layers,
          title: 'Structured Access',
          description:
            'Once approved, manage institutional governance and academic operations.',
        },
      ],
    };
  }

  if (
    pathname.includes('/auth/forgot-password') ||
    pathname.includes('/auth/reset-password')
  ) {
    return {
      heading: 'Account Recovery',
      description:
        'Reset your account password securely and regain access to your Acadlytic portal.',
      features: [
        {
          icon: ShieldCheck,
          title: 'Secure & Verified',
          description:
            'Recovery links are single-use and valid for a limited security window.',
        },
        {
          icon: Mail,
          title: 'Simple Process',
          description:
            'Follow the instructions sent to your registered institutional email.',
        },
        {
          icon: KeyRound,
          title: 'Account Protection',
          description:
            'Resetting your password revokes prior active sessions automatically.',
        },
      ],
    };
  }

  if (pathname.includes('/accept-invitation')) {
    return {
      heading: 'Administrator Invitation',
      description:
        'Set your password and activate your administrator account to manage your college on Acadlytic.',
      features: [
        {
          icon: ShieldCheck,
          title: 'Account Activation',
          description:
            'Set a secure password to activate your administrator account.',
        },
        {
          icon: Building2,
          title: 'Manage Your Institution',
          description:
            'Access your college dashboard and manage institutional operations.',
        },
        {
          icon: Layers,
          title: 'Role-Based Access',
          description:
            'Operate within your assigned College Administrator permissions.',
        },
      ],
    };
  }

  if (pathname.includes('/verify-email-change')) {
    return {
      heading: 'Email Change Confirmation',
      description:
        'Confirm your updated institutional email address to keep your account secure.',
      features: [
        {
          icon: Mail,
          title: 'Confirm New Address',
          description:
            'Validate your single-use 48-hour email-change confirmation link.',
        },
        {
          icon: ShieldCheck,
          title: 'Session Protection',
          description:
            'Other active sessions are revoked automatically upon confirmation.',
        },
        {
          icon: Lock,
          title: 'Secure Access',
          description:
            'Continue signing in with your verified institutional email address.',
        },
      ],
    };
  }

  if (pathname.includes('/verify-email')) {
    return {
      heading: 'Email Verification',
      description:
        'Confirm your administrator email address to continue your institutional onboarding.',
      features: [
        {
          icon: Mail,
          title: 'Verify Your Address',
          description:
            'Confirm ownership of your registered primary administrator email.',
        },
        {
          icon: ClipboardCheck,
          title: 'Continue Onboarding',
          description:
            'Sign in after verification to upload required documents and submit for review.',
        },
        {
          icon: ShieldCheck,
          title: 'Approval-Based Access',
          description:
            'Institutional portals unlock after Super Admin review and approval.',
        },
      ],
    };
  }

  return {
    heading: 'Academic Intelligence for Colleges',
    description:
      'A secure, approval-based platform that helps colleges streamline academic operations and governance.',
    features: [
      {
        icon: Lock,
        title: 'Secure Access',
        description:
          'Protected institutional authentication and role-based portal access.',
      },
      {
        icon: ShieldCheck,
        title: 'Approval-Based Onboarding',
        description:
          'Colleges are verified and activated through a structured review process.',
      },
      {
        icon: Layers,
        title: 'Institutional Governance',
        description:
          'Manage college profiles, administrators, and onboarding workflows in one place.',
      },
    ],
  };
}

export const AuthLayout: React.FC = () => {
  const location = useLocation();
  const isRegisterCollege = location.pathname.includes('/auth/register-college');
  const brandConfig = getBrandPanelConfig(location.pathname);

  return (
    <div className="min-h-screen w-full bg-app text-content-primary flex flex-col lg:items-center lg:justify-center lg:p-6 xl:p-8">
      <div className="w-full lg:max-w-[1440px] min-h-screen lg:min-h-[760px] flex flex-col lg:flex-row bg-app lg:rounded-2xl lg:border lg:border-line lg:shadow-xl lg:overflow-hidden">
        {/* Left Desktop Brand Panel */}
        <AuthBrandPanel
          heading={brandConfig.heading}
          description={brandConfig.description}
          features={brandConfig.features}
        />

        {/* Right Content Area */}
        <div className="flex-1 flex flex-col justify-between min-w-0 bg-app px-4 py-5 sm:px-8 lg:px-10 lg:py-7">
          {/* Top Bar: Mobile Brand + Reference-Matched Theme Switcher */}
          <div className="flex items-center justify-between gap-3 w-full">
            <Link
              to="/"
              className="lg:hidden focus:outline-none focus:ring-2 focus:ring-primary rounded-lg"
            >
              <BrandLogo variant="compact" />
            </Link>
            <div className="ml-auto">
              <ThemeSwitcher showLabels />
            </div>
          </div>

          {/* Centered Form Card */}
          <main className="flex-1 flex flex-col justify-center py-6 sm:py-8">
            <AuthFormCard
              maxWidth={isRegisterCollege ? 'lg' : 'sm'}
              showCardBrand={!isRegisterCollege}
            >
              <Outlet />
            </AuthFormCard>
          </main>

          {/* Shared Footer */}
          <AuthFooter />
        </div>
      </div>
    </div>
  );
};
