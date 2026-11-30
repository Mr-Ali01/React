import React from 'react';
import { LucideIcon } from 'lucide-react';
import { BrandLogo } from '@/components/brand/BrandLogo';
import campusIllustration from '@/assets/auth-campus-illustration.webp';

export interface AuthBrandFeature {
  icon: LucideIcon;
  title: string;
  description: string;
}

export interface AuthBrandPanelProps {
  heading: string;
  description: string;
  features: AuthBrandFeature[];
}

export const AuthBrandPanel: React.FC<AuthBrandPanelProps> = ({
  heading,
  description,
  features,
}) => {
  return (
    <aside
      aria-label="Acadlytic Platform Overview"
      className="relative hidden lg:flex lg:w-[400px] xl:w-[440px] lg:shrink-0 flex-col justify-between overflow-hidden bg-gradient-to-b from-[#0D67EF] via-[#0753C9] to-[#04398E] text-white"
    >
      {/* Decorative organic wave and glow accents */}
      <svg
        aria-hidden="true"
        viewBox="0 0 440 220"
        fill="none"
        className="pointer-events-none absolute top-0 right-0 w-full opacity-20"
      >
        <path
          d="M120 0C190 70 290 40 440 120V0H120Z"
          fill="white"
        />
      </svg>
      <svg
        aria-hidden="true"
        viewBox="0 0 440 180"
        fill="none"
        preserveAspectRatio="none"
        className="pointer-events-none absolute bottom-32 left-0 w-full h-36 opacity-15"
      >
        <path
          d="M0 90C110 20 260 150 440 60V180H0V90Z"
          fill="white"
        />
      </svg>

      {/* Top Brand & Contextual Copy */}
      <div className="relative z-10 px-8 pt-8 xl:px-9 xl:pt-9 space-y-5">
        <BrandLogo variant="panel" />

        <div className="space-y-2 pt-1">
          <h1 className="text-[26px] xl:text-[30px] font-bold tracking-tight leading-[1.18] text-white">
            {heading}
          </h1>
          <p className="text-sm leading-relaxed text-blue-100/95">
            {description}
          </p>
        </div>

        <ul className="space-y-3.5 pt-2">
          {features.map((feature) => {
            const Icon = feature.icon;
            return (
              <li key={feature.title} className="flex items-start gap-3">
                <div className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-white/15 ring-1 ring-white/25 backdrop-blur-sm">
                  <Icon className="h-4 w-4 text-white" aria-hidden="true" />
                </div>
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-white leading-snug">
                    {feature.title}
                  </p>
                  <p className="mt-0.5 text-xs leading-relaxed text-blue-100/90">
                    {feature.description}
                  </p>
                </div>
              </li>
            );
          })}
        </ul>
      </div>

      {/* Bottom Anchored Full-Width Institutional Campus Illustration */}
      <div className="relative z-10 mt-6 w-full flex justify-center items-end pointer-events-none select-none">
        <img
          src={campusIllustration}
          alt="Institutional campus illustration"
          className="w-full h-auto max-h-56 xl:max-h-64 object-contain object-bottom opacity-95 drop-shadow-md"
        />
      </div>
    </aside>
  );
};
