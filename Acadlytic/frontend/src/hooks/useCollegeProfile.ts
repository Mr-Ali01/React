import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { collegeProfileService } from '@/services/collegeProfileService';
import { queryKeys } from '@/services/queryKeys';
import type { UpdateOwnCollegeProfileRequest } from '@/types';

export function useOwnCollegeProfile() {
  return useQuery({
    queryKey: queryKeys.colleges.ownProfile(),
    queryFn: () => collegeProfileService.getOwnProfile(),
  });
}

export function useUpdateOwnCollegeProfile() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateOwnCollegeProfileRequest) =>
      collegeProfileService.updateOwnProfile(payload),
    onSuccess: (updatedProfile) => {
      queryClient.setQueryData(queryKeys.colleges.ownProfile(), updatedProfile);
      queryClient.invalidateQueries({
        queryKey: queryKeys.colleges.ownProfile(),
      });
    },
  });
}
