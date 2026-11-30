import React from 'react';
import { GraduationCap } from 'lucide-react';
import { clsx } from 'clsx';

export type BrandLogoVariant = 'header' | 'panel' | 'card' | 'compact';

interface BrandLogoProps {
  variant?: BrandLogoVariant;
  showSubtitle?: boolean;
  className?: string;
}

export const BrandLogo: React.FC<BrandLogoProps> = ({
  variant = 'header',
  showSubtitle,
  className,
}) => {
  const shouldShowSubtitle =
    showSubtitle !== undefined
      ? showSubtitle
      : variant === 'panel' || variant === 'card';

  if (variant === 'panel') {
    return (
      <div className={clsx('inline-flex flex-col', className)}>
        <div className="inline-flex items-center gap-3">
          <div
            style={{ backgroundColor: '#FFFFFF', color: '#0866ED' }}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl shadow-sm"
          >
            <GraduationCap className="h-6 w-6" aria-hidden="true" />
          </div>
          <span className="text-xl font-bold tracking-tight text-white">
            Acadlytic
          </span>
        </div>
        {shouldShowSubtitle && (
          <p className="mt-2 text-[11px] font-semibold uppercase tracking-wider text-blue-100">
            Academic Intelligence Platform
          </p>
        )}
      </div>
    );
  }

  if (variant === 'card') {
    return (
      <div
        className={clsx(
          'inline-flex flex-col items-center text-center',
          className
        )}
      >
        <div className="inline-flex items-center gap-2.5">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-btn-primary text-white shadow-sm">
            <GraduationCap className="h-5 w-5" aria-hidden="true" />
          </div>
          <span className="text-2xl font-bold tracking-tight text-content-primary">
            Acadlytic
          </span>
        </div>
        {shouldShowSubtitle && (
          <p className="mt-1.5 text-[11px] font-semibold uppercase tracking-wider text-content-secondary">
            Academic Intelligence Platform
          </p>
        )}
      </div>
    );
  }

  if (variant === 'compact') {
    return (
      <div className={clsx('inline-flex items-center gap-2.5', className)}>
        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-btn-primary text-white shadow-sm">
          <GraduationCap className="h-5 w-5" aria-hidden="true" />
        </div>
        <div className="flex flex-col">
          <span className="text-lg font-bold tracking-tight text-content-primary leading-tight">
            Acadlytic
          </span>
          {shouldShowSubtitle && (
            <span className="text-[10px] font-semibold uppercase tracking-wider text-content-secondary">
              Academic Intelligence Platform
            </span>
          )}
        </div>
      </div>
    );
  }

  // Default: 'header'
  return (
    <div className={clsx('inline-flex items-center gap-2.5', className)}>
      <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-btn-primary text-white shadow-sm">
        <GraduationCap className="h-[18px] w-[18px]" aria-hidden="true" />
      </div>
      <span className="text-base font-bold tracking-tight text-content-primary">
        Acadlytic
      </span>
    </div>
  );
};
