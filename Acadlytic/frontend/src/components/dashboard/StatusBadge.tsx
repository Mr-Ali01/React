import React from 'react';
import { clsx } from 'clsx';

export type BadgeVariant = 'success' | 'warning' | 'error' | 'info' | 'neutral';

export function resolveStatusBadgeVariant(status: string): BadgeVariant {
  switch (status.toUpperCase()) {
    case 'ACTIVE':
    case 'APPROVED':
    case 'UP':
    case 'CONNECTED':
      return 'success';
    case 'PENDING':
    case 'PENDING_REVIEW':
    case 'UNDER_REVIEW':
    case 'ACTION_REQUIRED':
    case 'SUSPENDED':
      return 'warning';
    case 'REJECTED':
    case 'DOWN':
    case 'ERROR':
      return 'error';
    case 'INFO':
      return 'info';
    default:
      return 'neutral';
  }
}

const VARIANT_CLASSES: Record<BadgeVariant, string> = {
  success: 'border-success/30 bg-subtle text-success',
  warning: 'border-warning/30 bg-subtle text-warning',
  error: 'border-error/30 bg-subtle text-error',
  info: 'border-info/30 bg-subtle text-info',
  neutral: 'border-line bg-subtle text-content-secondary',
};

interface StatusBadgeProps {
  label: string;
  variant?: BadgeVariant;
  className?: string;
}

export const StatusBadge: React.FC<StatusBadgeProps> = ({
  label,
  variant = 'neutral',
  className,
}) => {
  return (
    <span
      className={clsx(
        'inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold',
        VARIANT_CLASSES[variant],
        className
      )}
    >
      {label}
    </span>
  );
};
