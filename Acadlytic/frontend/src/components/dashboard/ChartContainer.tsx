import React from 'react';
import { DashboardCard } from './DashboardCard';

export const CHART_THEME_TOKENS = {
  gridStroke: 'var(--color-chart-grid)',
  axisStroke: 'var(--color-chart-axis)',
  tooltipStyle: {
    backgroundColor: 'var(--color-bg-surface)',
    borderColor: 'var(--color-border)',
    color: 'var(--color-text-primary)',
    borderRadius: '8px',
    fontSize: '12px',
  },
} as const;

interface ChartContainerProps {
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
  children: React.ReactNode;
  heightClass?: string;
}

export const ChartContainer: React.FC<ChartContainerProps> = ({
  title,
  subtitle,
  action,
  children,
  heightClass = 'h-64',
}) => {
  return (
    <DashboardCard title={title} subtitle={subtitle} action={action}>
      <div className={`w-full ${heightClass}`}>{children}</div>
    </DashboardCard>
  );
};
