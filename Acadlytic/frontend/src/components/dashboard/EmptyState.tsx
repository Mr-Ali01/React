import React from 'react';
import { Inbox } from 'lucide-react';

interface EmptyStateProps {
  title: string;
  description?: string;
  action?: React.ReactNode;
}

export const EmptyState: React.FC<EmptyStateProps> = ({
  title,
  description,
  action,
}) => {
  return (
    <div className="flex flex-col items-center justify-center rounded-card border border-dashed border-line bg-subtle/40 px-6 py-10 text-center">
      <Inbox className="h-8 w-8 text-content-secondary" />
      <h3 className="mt-3 text-sm font-semibold text-content-primary">
        {title}
      </h3>
      {description && (
        <p className="mt-1 max-w-sm text-xs text-content-secondary">
          {description}
        </p>
      )}
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
};
