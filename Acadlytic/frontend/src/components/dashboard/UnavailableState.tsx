import React from 'react';
import { Clock } from 'lucide-react';

interface UnavailableStateProps {
  title: string;
  description?: string;
  phaseLabel?: string;
}

export const UnavailableState: React.FC<UnavailableStateProps> = ({
  title,
  description = 'This module is not yet active and will become available soon.',
  phaseLabel,
}) => {
  return (
    <div className="flex flex-col items-center justify-center rounded-card border border-line bg-subtle/50 px-5 py-6 text-center">
      <Clock className="h-7 w-7 text-content-secondary" />
      <h3 className="mt-2.5 text-sm font-semibold text-content-primary">
        {title}
      </h3>
      <p className="mt-1 max-w-sm text-xs text-content-secondary">
        {description}
      </p>
      {phaseLabel && (
        <span className="mt-2.5 inline-flex items-center rounded-full border border-line bg-surface px-2.5 py-0.5 text-[11px] font-medium text-content-secondary">
          {phaseLabel}
        </span>
      )}
    </div>
  );
};
