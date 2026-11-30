import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { collegeAccountProfileService } from '@/services/collegeAccountProfileService';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import type { UpdateCollegeAccountProfileRequest } from '@/types';

export function useCollegeAccountProfile() {
  return useQuery({
    queryKey: queryKeys.auth.collegeAccountProfile(),
    queryFn: () => collegeAccountProfileService.getOwnAccountProfile(),
  });
}

export function useUpdateCollegeAccountProfile() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateCollegeAccountProfileRequest) =>
      collegeAccountProfileService.updateOwnAccountProfile(payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(
        queryKeys.auth.collegeAccountProfile(),
        updated
      );
      queryClient.invalidateQueries({
        queryKey: queryKeys.auth.collegeAccountProfile(),
      });
      queryClient.invalidateQueries({
        queryKey: queryKeys.auth.currentUser(),
      });
      const currentUser = useAuthStore.getState().user;
      if (currentUser) {
        useAuthStore.getState().setUser({
          ...currentUser,
          firstName: updated.firstName,
          lastName: updated.lastName,
        });
      }
    },
  });
}
