import React from 'react';
import { Monitor, Moon, Sun } from 'lucide-react';
import { clsx } from 'clsx';
import { ThemePreference, useThemeStore } from '@/stores/themeStore';

const THEME_OPTIONS: {
  value: ThemePreference;
  label: string;
  shortLabel: string;
  Icon: React.ComponentType<{ className?: string }>;
}[] = [
  { value: 'light', label: 'Light theme', shortLabel: 'Light', Icon: Sun },
  { value: 'dark', label: 'Dark theme', shortLabel: 'Dark', Icon: Moon },
  {
    value: 'system',
    label: 'System theme',
    shortLabel: 'System',
    Icon: Monitor,
  },
];

interface ThemeSwitcherProps {
  showLabels?: boolean;
}

export const ThemeSwitcher: React.FC<ThemeSwitcherProps> = ({
  showLabels = false,
}) => {
  const { preference, setPreference } = useThemeStore();

  return (
    <div
      role="group"
      aria-label="Theme preference"
      className="inline-flex items-center rounded-lg border border-line bg-surface p-0.5 shadow-sm"
    >
      {THEME_OPTIONS.map(({ value, label, shortLabel, Icon }) => {
        const active = preference === value;
        return (
          <button
            key={value}
            type="button"
            onClick={() => setPreference(value)}
            aria-label={label}
            aria-pressed={active}
            title={label}
            className={clsx(
              'inline-flex items-center justify-center rounded-md text-xs font-medium transition-colors focus:outline-none focus:ring-2 focus:ring-primary',
              showLabels ? 'gap-1.5 px-2 sm:px-2.5 py-1.5' : 'p-1.5',
              active
                ? 'bg-nav-active text-nav-active-text ring-1 ring-primary/30 shadow-sm'
                : 'text-content-secondary hover:text-content-primary hover:bg-subtle/60'
            )}
          >
            <Icon className="h-3.5 w-3.5 sm:h-4 sm:w-4" aria-hidden="true" />
            {showLabels && (
              <span className="hidden sm:inline">{shortLabel}</span>
            )}
          </button>
        );
      })}
    </div>
  );
};
