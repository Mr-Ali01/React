import React from 'react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';
import {
  Info,
  CheckCircle2,
  AlertTriangle,
  AlertCircle,
  X,
} from 'lucide-react';

export interface AlertProps {
  variant?: 'info' | 'success' | 'warning' | 'error';
  title?: string;
  children: React.ReactNode;
  className?: string;
  onClose?: () => void;
}

export const Alert: React.FC<AlertProps> = ({
  variant = 'info',
  title,
  children,
  className,
  onClose,
}) => {
  const variantStyles = {
    info: {
      container: 'bg-info/10 border-info/30 text-content-primary',
      icon: <Info className="h-5 w-5 text-info flex-shrink-0 mt-0.5" />,
      titleColor: 'text-info',
    },
    success: {
      container: 'bg-success/10 border-success/30 text-content-primary',
      icon: (
        <CheckCircle2 className="h-5 w-5 text-success flex-shrink-0 mt-0.5" />
      ),
      titleColor: 'text-success',
    },
    warning: {
      container: 'bg-warning/10 border-warning/30 text-content-primary',
      icon: (
        <AlertTriangle className="h-5 w-5 text-warning flex-shrink-0 mt-0.5" />
      ),
      titleColor: 'text-warning',
    },
    error: {
      container: 'bg-error/10 border-error/30 text-content-primary',
      icon: (
        <AlertCircle className="h-5 w-5 text-error flex-shrink-0 mt-0.5" />
      ),
      titleColor: 'text-error',
    },
  };

  const current = variantStyles[variant];

  return (
    <div
      role="alert"
      className={twMerge(
        clsx(
          'flex items-start gap-3 p-4 border rounded-xl shadow-sm text-sm',
          current.container,
          className
        )
      )}
    >
      {current.icon}
      <div className="flex-1 min-w-0">
        {title && (
          <h4
            className={clsx('font-semibold text-sm mb-1', current.titleColor)}
          >
            {title}
          </h4>
        )}
        <div className="leading-relaxed">{children}</div>
      </div>
      {onClose && (
        <button
          type="button"
          onClick={onClose}
          aria-label="Dismiss alert"
          className="text-content-secondary hover:text-content-primary p-1 -mr-1 -mt-1 rounded-md transition-colors"
        >
          <X className="h-4 w-4" />
        </button>
      )}
    </div>
  );
};
