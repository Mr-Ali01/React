import React from 'react';
import { clsx } from 'clsx';

export interface KpiCardProps {
  label: string;
  value?: string | number | null;
  helperText?: string;
  icon?: React.ComponentType<{ className?: string }>;
  tone?: 'primary' | 'success' | 'warning' | 'error' | 'info';
  isLoading?: boolean;
  unavailableText?: string;
}

const TONE_CLASSES: Record<NonNullable<KpiCardProps['tone']>, string> = {
  primary: 'text-primary bg-nav-active',
  success: 'text-success bg-subtle',
  warning: 'text-warning bg-subtle',
  error: 'text-error bg-subtle',
  info: 'text-info bg-subtle',
};

export const KpiCard: React.FC<KpiCardProps> = ({
  label,
  value,
  helperText,
  icon: Icon,
  tone = 'primary',
  isLoading = false,
  unavailableText = 'Unavailable',
}) => {
  return (
    <div className="rounded-card border border-line bg-surface p-5 shadow-sm">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium text-content-secondary">{label}</p>
          {isLoading ? (
            <div className="mt-2 h-7 w-20 animate-pulse rounded bg-subtle" />
          ) : value === null || value === undefined ? (
            <p className="mt-2 text-sm font-medium text-content-secondary">
              {unavailableText}
            </p>
          ) : (
            <p className="mt-1.5 text-2xl font-bold tracking-tight text-content-primary">
              {value}
            </p>
          )}
          {helperText && (
            <p className="mt-1 text-xs text-content-secondary">{helperText}</p>
          )}
        </div>
        {Icon && (
          <div
            className={clsx(
              'flex h-10 w-10 shrink-0 items-center justify-center rounded-lg',
              TONE_CLASSES[tone]
            )}
          >
            <Icon className="h-5 w-5" />
          </div>
        )}
      </div>
    </div>
  );
};
