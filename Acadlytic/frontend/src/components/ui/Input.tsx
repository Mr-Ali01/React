import React, { forwardRef, useId } from 'react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';

export interface InputProps extends React.InputHTMLAttributes<HTMLInputElement> {
  label?: string;
  error?: string;
  helperText?: string;
  leadingIcon?: React.ReactNode;
  trailingElement?: React.ReactNode;
}

export const Input = forwardRef<HTMLInputElement, InputProps>(
  (
    {
      label,
      error,
      helperText,
      leadingIcon,
      trailingElement,
      className,
      id,
      disabled,
      ...props
    },
    ref
  ) => {
    const generatedId = useId();
    const inputId = id || generatedId;
    const errorId = `${inputId}-error`;
    const helperId = `${inputId}-helper`;

    return (
      <div className="w-full space-y-1.5">
        {label && (
          <label
            htmlFor={inputId}
            className="block text-sm font-medium text-content-primary select-none"
          >
            {label}
            {props.required && <span className="text-error ml-1">*</span>}
          </label>
        )}
        <div className="relative flex items-center">
          {leadingIcon && (
            <span
              className="pointer-events-none absolute left-3 flex items-center text-content-secondary"
              aria-hidden="true"
            >
              {leadingIcon}
            </span>
          )}
          <input
            ref={ref}
            id={inputId}
            disabled={disabled}
            aria-invalid={!!error}
            aria-describedby={error ? errorId : helperText ? helperId : undefined}
            className={twMerge(
              clsx(
                'w-full py-2 text-sm text-content-primary bg-surface border rounded-lg transition-colors shadow-sm',
                leadingIcon ? 'pl-10' : 'pl-3.5',
                trailingElement ? 'pr-10' : 'pr-3.5',
                'placeholder:text-content-secondary/70',
                'focus:outline-none focus:ring-2 focus:ring-offset-0',
                error
                  ? 'border-error focus:border-error focus:ring-error/25'
                  : 'border-line focus:border-primary focus:ring-primary/25',
                disabled &&
                  'bg-subtle text-content-secondary cursor-not-allowed opacity-75',
                className
              )
            )}
            {...props}
          />
          {trailingElement && (
            <span className="absolute right-2.5 flex items-center">
              {trailingElement}
            </span>
          )}
        </div>
        {error ? (
          <p id={errorId} className="text-xs text-error font-medium">
            {error}
          </p>
        ) : helperText ? (
          <p id={helperId} className="text-xs text-content-secondary">
            {helperText}
          </p>
        ) : null}
      </div>
    );
  }
);

Input.displayName = 'Input';
