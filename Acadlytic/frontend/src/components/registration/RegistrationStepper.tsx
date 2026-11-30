import React from 'react';
import { Check } from 'lucide-react';
import { clsx } from 'clsx';

export type RegistrationStepNumber = 1 | 2 | 3 | 4;

export interface RegistrationStepDef {
  step: RegistrationStepNumber;
  label: string;
}

export const REGISTRATION_STEPS: RegistrationStepDef[] = [
  { step: 1, label: 'Institution Details' },
  { step: 2, label: 'Campus Address' },
  { step: 3, label: 'College Owner Account' },
  { step: 4, label: 'Review & Submit' },
];

interface RegistrationStepperProps {
  currentStep: RegistrationStepNumber;
  onSelectStep?: (step: RegistrationStepNumber) => void;
}

export const RegistrationStepper: React.FC<RegistrationStepperProps> = ({
  currentStep,
  onSelectStep,
}) => {
  const currentDef =
    REGISTRATION_STEPS.find((s) => s.step === currentStep) ||
    REGISTRATION_STEPS[0];

  return (
    <nav aria-label="Registration Progress" className="w-full">
      {/* Mobile Compact Stepper */}
      <div className="sm:hidden space-y-2 rounded-xl border border-line bg-subtle/50 p-3">
        <div className="flex items-center justify-between text-xs">
          <span className="font-semibold text-primary">
            Step {currentStep} of 4
          </span>
          <span className="font-medium text-content-primary">
            {currentDef.label}
          </span>
        </div>
        <div className="h-1.5 w-full overflow-hidden rounded-full bg-line">
          <div
            className="h-full rounded-full bg-btn-primary transition-all duration-300"
            style={{ width: `${(currentStep / 4) * 100}%` }}
          />
        </div>
      </div>

      {/* Desktop / Tablet 4-Step Stepper */}
      <ol className="hidden sm:grid grid-cols-4 gap-2">
        {REGISTRATION_STEPS.map(({ step, label }, index) => {
          const isCompleted = step < currentStep;
          const isActive = step === currentStep;
          const canNavigate = isCompleted && Boolean(onSelectStep);

          return (
            <li
              key={step}
              aria-current={isActive ? 'step' : undefined}
              className="relative flex flex-col items-center text-center"
            >
              {/* Connector Line */}
              {index < REGISTRATION_STEPS.length - 1 && (
                <div
                  aria-hidden="true"
                  className={clsx(
                    'absolute top-4 left-1/2 w-full h-0.5 -z-0 transition-colors',
                    isCompleted ? 'bg-success' : 'bg-line'
                  )}
                />
              )}

              <button
                type="button"
                disabled={!canNavigate}
                onClick={() => canNavigate && onSelectStep?.(step)}
                className={clsx(
                  'relative z-10 flex h-8 w-8 items-center justify-center rounded-full text-xs font-bold transition-all focus:outline-none focus:ring-2 focus:ring-primary',
                  isCompleted &&
                    'bg-success text-white hover:opacity-90 cursor-pointer',
                  isActive &&
                    'bg-btn-primary text-white ring-4 ring-primary/15',
                  !isCompleted &&
                    !isActive &&
                    'bg-subtle text-content-secondary border border-line cursor-not-allowed'
                )}
                aria-label={`Step ${step}: ${label}`}
              >
                {isCompleted ? (
                  <Check className="h-4 w-4" aria-hidden="true" />
                ) : (
                  step
                )}
              </button>

              <span
                className={clsx(
                  'mt-2 text-xs leading-tight px-1',
                  isActive
                    ? 'font-semibold text-primary'
                    : isCompleted
                      ? 'font-medium text-content-primary'
                      : 'text-content-secondary'
                )}
              >
                {label}
              </span>
            </li>
          );
        })}
      </ol>
    </nav>
  );
};
