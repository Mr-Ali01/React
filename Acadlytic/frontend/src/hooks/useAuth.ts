import { useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { authService } from '@/services/authService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import { useAcademicMutationLockStore } from '@/hooks/useAcademic';
import { CurrentUser, LoginRequest } from '@/types';

/**
 * Hook to fetch and synchronize current user authentication state.
 * Uses HTTP-only cookie-based session verification with TanStack Query and Zustand.
 * Stale time is set to 1 minute with window focus refetching to detect session revocation or status change promptly.
 */
export const useCurrentUser = () => {
  const queryClient = useQueryClient();
  const { setUser, clearAuth, setLoading, isInitialized, isLoading } =
    useAuthStore();

  const query = useQuery<CurrentUser, Error>({
    queryKey: queryKeys.auth.currentUser(),
    queryFn: authService.getMe,
    retry: false,
    staleTime: 60 * 1000, // 1 minute per ADR / requirements
    refetchOnWindowFocus: true,
  });

  // Initial bootstrap is active ONLY before initial getMe check completes
  const isInitializing =
    (!isInitialized && isLoading) || (!isInitialized && query.isLoading);

  useEffect(() => {
    // Only synchronize loading flag during initial application bootstrap
    if (!isInitialized) {
      setLoading(query.isLoading);
    }
    if (query.data) {
      setUser(query.data);
    } else if (query.isError) {
      clearAuth();
      useAcademicMutationLockStore.getState().resetAll();
      queryClient.removeQueries({ queryKey: queryKeys.academic.all });
    }
  }, [
    query.data,
    query.isError,
    query.isLoading,
    isInitialized,
    setUser,
    clearAuth,
    setLoading,
    queryClient,
  ]);

  return {
    ...query,
    isInitializing,
  };
};

/**
 * Mutation hook for logging in.
 * Updates query cache and auth store on successful session establishment,
 * then triggers an authoritative refetch of /auth/me.
 */
export const useLogin = () => {
  const queryClient = useQueryClient();
  const { setUser } = useAuthStore();

  return useMutation({
    mutationFn: (credentials: LoginRequest) => authService.login(credentials),
    onSuccess: async (user: CurrentUser) => {
      useAcademicMutationLockStore.getState().resetAll();
      queryClient.removeQueries({ queryKey: queryKeys.academic.all });
      queryClient.setQueryData(queryKeys.auth.currentUser(), user);
      setUser(user);
      // Ensure fresh authoritative state from GET /api/v1/auth/me
      await queryClient.invalidateQueries({
        queryKey: queryKeys.auth.currentUser(),
      });
    },
  });
};

/**
 * Mutation hook for logging out.
 * Clears session cookies on backend and purges local query and store cache.
 */
export const useLogout = () => {
  const queryClient = useQueryClient();
  const { clearAuth } = useAuthStore();

  return useMutation({
    mutationFn: () => authService.logout(),
    onSettled: () => {
      clearAuth();
      useAcademicMutationLockStore.getState().resetAll();
      queryClient.clear();
    },
  });
};
