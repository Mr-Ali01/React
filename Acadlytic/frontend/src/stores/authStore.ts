import { create } from 'zustand';
import { CurrentUser } from '@/types';

interface AuthState {
  user: CurrentUser | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  isInitialized: boolean;
  authGeneration: number;
  setUser: (user: CurrentUser | null) => void;
  clearAuth: () => void;
  bumpAuthGeneration: () => void;
  setLoading: (loading: boolean) => void;
  setInitialized: (isInitialized: boolean) => void;
  reset: () => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  isAuthenticated: false,
  isLoading: true, // Start with loading true until initial getMe check completes
  isInitialized: false, // Distinguishes initial application bootstrap from background refetches
  authGeneration: 1,
  setUser: (user: CurrentUser | null) =>
    set((state) => {
      const contextChanged =
        !state.user ||
        !user ||
        state.user.id !== user.id ||
        state.user.role !== user.role ||
        state.user.collegeId !== user.collegeId;
      return {
        user,
        isAuthenticated: !!user,
        isLoading: false,
        isInitialized: true,
        authGeneration: contextChanged ? state.authGeneration + 1 : state.authGeneration,
      };
    }),
  clearAuth: () =>
    set((state) => ({
      user: null,
      isAuthenticated: false,
      isLoading: false,
      isInitialized: true,
      authGeneration: state.authGeneration + 1,
    })),
  bumpAuthGeneration: () =>
    set((state) => ({
      authGeneration: state.authGeneration + 1,
    })),
  setLoading: (isLoading: boolean) =>
    set({
      isLoading,
    }),
  setInitialized: (isInitialized: boolean) =>
    set({
      isInitialized,
    }),
  reset: () =>
    set((state) => ({
      user: null,
      isAuthenticated: false,
      isLoading: true,
      isInitialized: false,
      authGeneration: state.authGeneration + 1,
    })),
}));
