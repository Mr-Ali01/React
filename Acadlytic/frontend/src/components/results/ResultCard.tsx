import React from 'react';
import { Card } from '@/components/ui';

export { Card };

export const CardHeader: React.FC<{
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
}> = ({ title, subtitle, action }) => (
  <div className="mb-4 flex flex-wrap items-center justify-between gap-2 border-b border-line pb-3">
    <div>
      <h3 className="text-base font-semibold text-content-primary">{title}</h3>
      {subtitle && <p className="text-xs text-content-secondary mt-0.5">{subtitle}</p>}
    </div>
    {action && <div className="flex items-center gap-2">{action}</div>}
  </div>
);

export const CardBody: React.FC<{
  children: React.ReactNode;
  className?: string;
}> = ({ children, className = '' }) => <div className={className}>{children}</div>;
