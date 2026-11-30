import React from 'react';
import { clsx } from 'clsx';
import { BrandLogo } from '@/components/brand/BrandLogo';

export interface AuthFormCardProps {
  children: React.ReactNode;
  maxWidth?: 'sm' | 'lg';
  showCardBrand?: boolean;
  className?: string;
}

export const AuthFormCard: React.FC<AuthFormCardProps> = ({
  children,
  maxWidth = 'sm',
  showCardBrand = false,
  className,
}) => {
  return (
    <div
      className={clsx(
        'w-full mx-auto transition-all duration-200',
        maxWidth === 'lg' ? 'sm:max-w-3xl' : 'sm:max-w-md',
        className
      )}
    >
      <div className="bg-surface border border-line rounded-card shadow-sm p-6 sm:p-8">
        {showCardBrand && (
          <div className="hidden lg:flex justify-center pb-5 mb-5 border-b border-line/60">
            <BrandLogo variant="card" />
          </div>
        )}
        {children}
      </div>
    </div>
  );
};
