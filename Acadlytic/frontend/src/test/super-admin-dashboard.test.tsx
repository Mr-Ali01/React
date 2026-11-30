import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { SuperAdminDashboardPage } from '@/pages/dashboard/SuperAdminDashboardPage';
import { superAdminDashboardService } from '@/services/superAdminDashboardService';
import { reviewService } from '@/services/reviewService';
import { healthService } from '@/services/healthService';
import { ApiError } from '@/services/api';
import type {
  HealthStatus,
  PageResponse,
  ReviewQueueItemResponse,
  SuperAdminDashboardSummaryResponse,
} from '@/types';

vi.mock('@/services/superAdminDashboardService', () => ({
  superAdminDashboardService: {
    getSummary: vi.fn(),
  },
}));

vi.mock('@/services/reviewService', () => ({
  reviewService: {
    getReviewQueue: vi.fn(),
  },
}));

vi.mock('@/services/healthService', () => ({
  healthService: {
    getHealth: vi.fn(),
  },
}));

const mockSummary: SuperAdminDashboardSummaryResponse = {
  totalColleges: 12,
  activeColleges: 9,
  suspendedColleges: 2,
  inactiveColleges: 1,
  pendingApprovals: 3,
  pendingAdminInvitations: 1,
  actionRequiredApplications: 2,
  totalApplications: 18,
  activeAdministrators: 11,
  statusDistribution: { active: 9, suspended: 2, inactive: 1 },
};

const mockQueue: PageResponse<ReviewQueueItemResponse> = {
  content: [
    {
      collegeId: 10,
      collegeCode: 'APEX-101',
      legalName: 'Apex Institute of Technology',
      registrationId: 100,
      versionNumber: 1,
      status: 'PENDING',
      submittedForReviewAt: '2026-11-28T10:00:00Z',
      adminName: 'Dr. Rao',
      adminEmail: 'rao@apex.edu',
      resubmissionCount: 0,
      actionRequiredCount: 0,
      documentCount: 3,
    },
  ],
  page: 0,
  size: 5,
  totalElements: 1,
  totalPages: 1,
  first: true,
  last: true,
};

const mockHealth: HealthStatus = {
  status: 'UP',
  application: 'acadlytic-backend',
  version: '1.0.0',
  environment: 'dev',
  timestamp: '2026-11-29T10:00:00Z',
  database: 'CONNECTED',
};

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <SuperAdminDashboardPage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('UI-02 — Super Admin Platform Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    globalThis.ResizeObserver = class ResizeObserver {
      observe() {}
      unobserve() {}
      disconnect() {}
    };
  });

  it('renders authoritative KPIs, Platform Summary, Pending Actions, Recent Applications, System Health, Quick Actions, and unavailable states', async () => {
    vi.mocked(superAdminDashboardService.getSummary).mockResolvedValueOnce(mockSummary);
    vi.mocked(reviewService.getReviewQueue).mockResolvedValueOnce(mockQueue);
    vi.mocked(healthService.getHealth).mockResolvedValueOnce(mockHealth);

    renderPage();

    expect(await screen.findByText('Platform Dashboard')).toBeInTheDocument();
    expect((await screen.findAllByText('12')).length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('18')).toBeInTheDocument();
    expect(screen.getByText('Apex Institute of Technology')).toBeInTheDocument();
    expect(screen.getByText('CONNECTED')).toBeInTheDocument();
    expect(screen.getByText('Trend Data Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Usage Analytics Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Activity Feed Unavailable')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Review Applications/i })).toHaveAttribute('href', '/admin/colleges/reviews');
    expect(screen.getByRole('link', { name: /Manage Colleges/i })).toHaveAttribute('href', '/admin/colleges');
  });

  it('shows unavailable KPIs (not zero) when summary API errors', async () => {
    vi.mocked(superAdminDashboardService.getSummary).mockRejectedValueOnce(
      new ApiError('Summary API down', { status: 500 })
    );
    vi.mocked(reviewService.getReviewQueue).mockResolvedValueOnce(mockQueue);
    vi.mocked(healthService.getHealth).mockResolvedValueOnce(mockHealth);

    renderPage();

    expect(await screen.findByText('Summary API down')).toBeInTheDocument();
    expect(screen.getAllByText('Unavailable').length).toBeGreaterThanOrEqual(4);
  });

  it('renders genuine zero dataset empty state in College Status Distribution', async () => {
    vi.mocked(superAdminDashboardService.getSummary).mockResolvedValueOnce({
      totalColleges: 0,
      activeColleges: 0,
      suspendedColleges: 0,
      inactiveColleges: 0,
      pendingApprovals: 0,
      pendingAdminInvitations: 0,
      actionRequiredApplications: 0,
      totalApplications: 0,
      activeAdministrators: 0,
      statusDistribution: { active: 0, suspended: 0, inactive: 0 },
    });
    vi.mocked(reviewService.getReviewQueue).mockResolvedValueOnce({
      ...mockQueue,
      content: [],
      totalElements: 0,
    });
    vi.mocked(healthService.getHealth).mockResolvedValueOnce(mockHealth);

    renderPage();

    expect(await screen.findByText('No Approved Colleges')).toBeInTheDocument();
    expect(screen.getByText('No Pending Applications')).toBeInTheDocument();
  });
});
