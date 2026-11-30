import React from 'react';
import {
  CheckCircle2,
  AlertTriangle,
  AlertCircle,
  Info,
  Loader2,
} from 'lucide-react';
import { clsx } from 'clsx';
import { BrandLogo } from '@/components/brand/BrandLogo';

export type AuthStatusVariant =
  | 'loading'
  | 'info'
  | 'success'
  | 'warning'
  | 'error';

export interface AuthStatusCardProps {
  variant: AuthStatusVariant;
  title: string;
  description: string;
  icon?: React.ReactNode;
  guidance?: React.ReactNode;
  primaryAction?: React.ReactNode;
  secondaryAction?: React.ReactNode;
  showBrandHeader?: boolean;
  className?: string;
}

const VARIANT_ICON_STYLES: Record<AuthStatusVariant, string> = {
  loading: 'bg-info/10 text-info border-info/25',
  info: 'bg-info/10 text-info border-info/25',
  success: 'bg-success/10 text-success border-success/25',
  warning: 'bg-warning/10 text-warning border-warning/25',
  error: 'bg-error/10 text-error border-error/25',
};

function getDefaultIcon(variant: AuthStatusVariant): React.ReactNode {
  switch (variant) {
    case 'loading':
      return <Loader2 className="h-7 w-7 animate-spin" aria-hidden="true" />;
    case 'success':
      return <CheckCircle2 className="h-7 w-7" aria-hidden="true" />;
    case 'warning':
      return <AlertTriangle className="h-7 w-7" aria-hidden="true" />;
    case 'error':
      return <AlertCircle className="h-7 w-7" aria-hidden="true" />;
    case 'info':
    default:
      return <Info className="h-7 w-7" aria-hidden="true" />;
  }
}

export const AuthStatusCard: React.FC<AuthStatusCardProps> = ({
  variant,
  title,
  description,
  icon,
  guidance,
  primaryAction,
  secondaryAction,
  showBrandHeader = false,
  className,
}) => {
  const isAlert = variant === 'error' || variant === 'warning';

  return (
    <div
      role={isAlert ? 'alert' : 'status'}
      aria-live={isAlert ? 'assertive' : 'polite'}
      className={clsx('space-y-5 text-center', className)}
    >
      {showBrandHeader && (
        <div className="flex justify-center">
          <BrandLogo variant="card" />
        </div>
      )}

      <div
        className={clsx(
          'mx-auto flex h-14 w-14 items-center justify-center rounded-2xl border shadow-sm',
          VARIANT_ICON_STYLES[variant]
        )}
      >
        {icon ?? getDefaultIcon(variant)}
      </div>

      <div className="space-y-1.5">
        <h2 className="text-xl font-bold tracking-tight text-content-primary sm:text-2xl">
          {title}
        </h2>
        <p className="mx-auto max-w-md text-sm leading-relaxed text-content-secondary">
          {description}
        </p>
      </div>

      {guidance && (
        <div className="rounded-xl border border-line bg-subtle/60 p-4 text-left text-xs text-content-primary">
          {guidance}
        </div>
      )}

      {(primaryAction || secondaryAction) && (
        <div className="flex flex-col gap-2.5 pt-1">
          {primaryAction}
          {secondaryAction}
        </div>
      )}
    </div>
  );
};
