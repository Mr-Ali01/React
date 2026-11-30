import { create } from 'zustand';

export type ThemePreference = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

export const THEME_STORAGE_KEY = 'acadlytic-theme';

export function parseThemePreference(raw: string | null): ThemePreference {
  if (raw === 'light' || raw === 'dark' || raw === 'system') {
    return raw;
  }
  return 'system';
}

export function readStoredThemePreference(): ThemePreference {
  try {
    return parseThemePreference(window.localStorage.getItem(THEME_STORAGE_KEY));
  } catch {
    return 'system';
  }
}

export function resolveTheme(preference: ThemePreference): ResolvedTheme {
  if (preference === 'light' || preference === 'dark') {
    return preference;
  }
  if (
    typeof window !== 'undefined' &&
    typeof window.matchMedia === 'function' &&
    window.matchMedia('(prefers-color-scheme: dark)').matches
  ) {
    return 'dark';
  }
  return 'light';
}

export function applyThemeToDocument(resolved: ResolvedTheme): void {
  if (typeof document !== 'undefined') {
    document.documentElement.classList.toggle('dark', resolved === 'dark');
  }
}

interface ThemeState {
  preference: ThemePreference;
  resolvedTheme: ResolvedTheme;
  setPreference: (preference: ThemePreference) => void;
  initTheme: () => () => void;
}

export const useThemeStore = create<ThemeState>((set, get) => {
  const initialPreference =
    typeof window !== 'undefined' ? readStoredThemePreference() : 'system';
  const initialResolved = resolveTheme(initialPreference);

  return {
    preference: initialPreference,
    resolvedTheme: initialResolved,

    setPreference: (preference: ThemePreference) => {
      const validPref = parseThemePreference(preference);
      try {
        window.localStorage.setItem(THEME_STORAGE_KEY, validPref);
      } catch {
        // Ignore storage errors (e.g. private mode / blocked storage)
      }
      const resolved = resolveTheme(validPref);
      applyThemeToDocument(resolved);
      set({ preference: validPref, resolvedTheme: resolved });
    },

    initTheme: () => {
      const stored = readStoredThemePreference();
      const resolved = resolveTheme(stored);
      applyThemeToDocument(resolved);
      set({ preference: stored, resolvedTheme: resolved });

      if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
        return () => {};
      }

      const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)');
      const handleChange = () => {
        if (get().preference === 'system') {
          const nextResolved = resolveTheme('system');
          applyThemeToDocument(nextResolved);
          set({ resolvedTheme: nextResolved });
        }
      };

      mediaQuery.addEventListener('change', handleChange);
      return () => {
        mediaQuery.removeEventListener('change', handleChange);
      };
    },
  };
});
