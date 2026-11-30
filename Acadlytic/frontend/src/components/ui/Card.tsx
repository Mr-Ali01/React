import React from 'react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';

interface CardProps extends React.HTMLAttributes<HTMLDivElement> {
  title?: string;
  subtitle?: string;
}

export const Card: React.FC<CardProps> = ({
  title,
  subtitle,
  children,
  className,
  ...props
}) => {
  return (
    <div
      className={twMerge(
        clsx(
          'bg-surface border border-line rounded-card shadow-sm p-6',
          className
        )
      )}
      {...props}
    >
      {(title || subtitle) && (
        <div className="mb-4">
          {title && (
            <h3 className="text-lg font-semibold text-content-primary">{title}</h3>
          )}
          {subtitle && (
            <p className="text-sm text-content-secondary mt-0.5">{subtitle}</p>
          )}
        </div>
      )}
      {children}
    </div>
  );
};
