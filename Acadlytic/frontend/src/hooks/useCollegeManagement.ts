import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { collegeManagementService } from '@/services/collegeManagementService';
import { queryKeys } from '@/services/queryKeys';
import type {
  AssignCollegeAdminRequest,
  CollegeListParams,
  UpdateCollegeProfileRequest,
  UpdateCollegeStatusRequest,
} from '@/types';

export function useColleges(params: CollegeListParams) {
  return useQuery({
    queryKey: queryKeys.colleges.list(params),
    queryFn: () => collegeManagementService.listColleges(params),
    placeholderData: keepPreviousData,
  });
}

export function useCollegeDetail(id: number, enabled = true) {
  return useQuery({
    queryKey: queryKeys.colleges.detail(id),
    queryFn: () => collegeManagementService.getCollegeById(id),
    enabled: enabled && Number.isInteger(id) && id > 0,
  });
}

export function useUpdateCollegeStatus(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateCollegeStatusRequest) =>
      collegeManagementService.updateCollegeStatus(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.listRoot() });
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.detail(id) });
    },
  });
}

export function useUpdateCollegeProfile(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: UpdateCollegeProfileRequest) =>
      collegeManagementService.updateCollegeProfile(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.listRoot() });
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.detail(id) });
    },
  });
}

export function useAssignCollegeAdmin(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: AssignCollegeAdminRequest) =>
      collegeManagementService.assignCollegeAdmin(id, payload),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.listRoot() });
      queryClient.invalidateQueries({ queryKey: queryKeys.colleges.detail(id) });
    },
  });
}

export function useResendAdminInvitation(id: number) {
  return useMutation({
    mutationFn: () => collegeManagementService.resendAdminInvitation(id),
  });
}
