import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { tenantAdminService } from '@/services/tenantAdminService';
import type {
  InviteCollegeAdminRequest,
  TargetAdminActionRequest,
} from '@/types';

export const TENANT_ADMIN_QUERY_KEY = ['college', 'administrators'] as const;

export function useTenantAdministrators(enabled = true) {
  return useQuery({
    queryKey: TENANT_ADMIN_QUERY_KEY,
    queryFn: () => tenantAdminService.getAdministratorState(),
    enabled,
  });
}

export function useInviteAdministrator() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: InviteCollegeAdminRequest) =>
      tenantAdminService.inviteAdministrator(payload),
    onSuccess: (data) => {
      queryClient.setQueryData(TENANT_ADMIN_QUERY_KEY, data);
    },
  });
}

export function useResendPendingInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: TargetAdminActionRequest) =>
      tenantAdminService.resendPendingInvitation(payload),
    onSuccess: (data) => {
      queryClient.setQueryData(TENANT_ADMIN_QUERY_KEY, data);
    },
  });
}

export function useCancelPendingInvitation() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      expectedCollegeVersion,
      expectedTargetUserId,
    }: {
      expectedCollegeVersion: number;
      expectedTargetUserId: number;
    }) =>
      tenantAdminService.cancelPendingInvitation(
        expectedCollegeVersion,
        expectedTargetUserId
      ),
    onSuccess: (data) => {
      queryClient.setQueryData(TENANT_ADMIN_QUERY_KEY, data);
    },
  });
}

export function useRevokeAdministrator() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: TargetAdminActionRequest) =>
      tenantAdminService.revokeActiveAdministrator(payload),
    onSuccess: (data) => {
      queryClient.setQueryData(TENANT_ADMIN_QUERY_KEY, data);
    },
  });
}
