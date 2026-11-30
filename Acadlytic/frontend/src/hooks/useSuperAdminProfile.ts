import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { superAdminProfileService } from '@/services/superAdminProfileService';
import { queryKeys } from '@/services/queryKeys';
import type { UpdateSuperAdminProfileRequest } from '@/types';

export function useSuperAdminProfile() {
  return useQuery({
    queryKey: queryKeys.auth.superAdminProfile(),
    queryFn: () => superAdminProfileService.getOwnProfile(),
  });
}

export function useUpdateSuperAdminProfile() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateSuperAdminProfileRequest) =>
      superAdminProfileService.updateOwnProfile(payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.auth.superAdminProfile(), updated);
      queryClient.invalidateQueries({
        queryKey: queryKeys.auth.superAdminProfile(),
      });
    },
  });
}
