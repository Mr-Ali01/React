import React, { useEffect, useCallback, useId } from 'react';
import { X } from 'lucide-react';
import { clsx } from 'clsx';
import { twMerge } from 'tailwind-merge';

export interface ModalProps {
  isOpen: boolean;
  onClose: () => void;
  title?: string;
  description?: string;
  children: React.ReactNode;
  footer?: React.ReactNode;
  size?: 'sm' | 'md' | 'lg' | 'xl';
  className?: string;
  formFeedback?: { busy: boolean; reconciliationMessage: string | null; isLocked: () => boolean };
}

export const Modal: React.FC<ModalProps> = ({
  isOpen,
  onClose,
  title,
  description,
  children,
  footer,
  size = 'md',
  className,
  formFeedback,
}) => {
  const titleId = useId();
  const descriptionId = useId();
  const busy = formFeedback?.busy ?? false;
  const restoresFormFocus = formFeedback !== undefined;
  const close = useCallback(() => {
    if (!busy) onClose();
  }, [busy, onClose]);

  useEffect(() => {
    if (!isOpen || !restoresFormFocus) return;
    const trigger = document.activeElement;
    return () => {
      if (trigger instanceof HTMLElement && trigger.isConnected) trigger.focus();
    };
  }, [isOpen, restoresFormFocus]);

  const handleKeyDown = useCallback(
    (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !e.defaultPrevented) {
        close();
      }
    },
    [close]
  );

  useEffect(() => {
    if (isOpen) {
      document.body.style.overflow = 'hidden';
      window.addEventListener('keydown', handleKeyDown);
    } else {
      document.body.style.overflow = 'unset';
    }

    return () => {
      document.body.style.overflow = 'unset';
      window.removeEventListener('keydown', handleKeyDown);
    };
  }, [isOpen, handleKeyDown]);

  if (!isOpen) return null;

  const sizeClasses = {
    sm: 'max-w-sm',
    md: 'max-w-md',
    lg: 'max-w-lg',
    xl: 'max-w-2xl',
  };

  return (
    <div
      className="fixed inset-0 z-50 overflow-y-auto"
      role="dialog"
      aria-modal="true"
      aria-labelledby={title ? titleId : undefined}
      aria-describedby={description ? descriptionId : undefined}
    >
      <div className="flex min-h-screen items-center justify-center p-4 text-center sm:p-0">
        {/* Backdrop */}
        <div
          className="fixed inset-0 bg-slate-900/50 backdrop-blur-sm transition-opacity"
          aria-hidden="true"
          onClick={close}
        />

        {/* Modal Card */}
        <div
          className={twMerge(
            clsx(
              'relative transform overflow-hidden rounded-xl bg-white text-left shadow-2xl transition-all sm:my-8 w-full z-10 border border-slate-200',
              sizeClasses[size],
              className
            )
          )}
        >
          {/* Header */}
          {(title || description) && (
            <div className="px-6 pt-5 pb-4 border-b border-slate-100 flex items-start justify-between">
              <div>
                {title && (
                  <h3
                    id={titleId}
                    className="text-lg font-semibold text-slate-900 tracking-tight"
                  >
                    {title}
                  </h3>
                )}
                {description && (
                  <p id={descriptionId} className="mt-1 text-sm text-slate-500">{description}</p>
                )}
              </div>
              <button
                type="button"
                onClick={close}
                disabled={busy}
                aria-label="Close modal"
                className="text-slate-400 hover:text-slate-600 rounded-lg p-1 transition-colors hover:bg-slate-100 focus:outline-none focus:ring-2 focus:ring-sky-500"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
          )}

          {/* Body */}
          <div className="px-6 py-4">
            {formFeedback?.reconciliationMessage && (
              <p role="alert" className="mb-4 rounded-lg bg-subtle p-3 text-sm text-content-primary">
                {formFeedback.reconciliationMessage}
              </p>
            )}
            {formFeedback ? (
              <fieldset
                disabled={busy}
                className="min-w-0"
                onSubmitCapture={(event) => {
                  if (formFeedback.isLocked()) {
                    event.preventDefault();
                    event.stopPropagation();
                  }
                }}
              >
                {children}
              </fieldset>
            ) : children}
          </div>

          {/* Footer */}
          {footer && (
            <div className="px-6 py-3 bg-slate-50 border-t border-slate-100 flex items-center justify-end gap-3">
              {footer}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
