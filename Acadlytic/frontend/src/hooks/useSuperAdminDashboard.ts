import { useQuery } from '@tanstack/react-query';
import { superAdminDashboardService } from '@/services/superAdminDashboardService';
import { queryKeys } from '@/services/queryKeys';

export function useSuperAdminDashboardSummary() {
  return useQuery({
    queryKey: queryKeys.colleges.dashboardSummary(),
    queryFn: () => superAdminDashboardService.getSummary(),
  });
}
