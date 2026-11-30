import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CollegeAdminDashboardPage } from '@/pages/dashboard/CollegeAdminDashboardPage';
import { collegeProfileService } from '@/services/collegeProfileService';
import { onboardingService } from '@/services/onboardingService';
import { useAuthStore } from '@/stores/authStore';
import type { CollegeAdminProfileResponse, CurrentUser } from '@/types';

vi.mock('@/services/collegeProfileService', () => ({
  collegeProfileService: {
    getOwnProfile: vi.fn(),
  },
}));

vi.mock('@/services/onboardingService', () => ({
  onboardingService: {
    getMyApplication: vi.fn(),
  },
}));

const mockProfile: CollegeAdminProfileResponse = {
  id: 10,
  name: 'Aster Valley College of Arts & Science',
  code: 'AVCAS-TEST-001',
  approvalStatus: 'APPROVED',
  status: 'ACTIVE',
  addressLine1: 'Plot 1',
  city: 'Hyderabad',
  state: 'Telangana',
  country: 'India',
  postalCode: '500001',
  affiliatedUniversityName: 'Osmania University',
  hasLogo: false,
  version: 2,
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

const mockUser: CurrentUser = {
  id: 2,
  email: 'qa.acadlytic@example.com',
  firstName: 'Samir',
  lastName: 'Ali',
  role: 'COLLEGE_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 10,
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <CollegeAdminDashboardPage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('UI-03 — College Admin Dashboard', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuthStore.setState({
      user: mockUser,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });
  });

  it('renders dynamic College Identity Banner and honest unavailable states for future academic widgets', async () => {
    vi.mocked(collegeProfileService.getOwnProfile).mockResolvedValueOnce(mockProfile);
    vi.mocked(onboardingService.getMyApplication).mockResolvedValueOnce(null as never);

    renderPage();

    expect(await screen.findByText('College Dashboard')).toBeInTheDocument();
    expect(
      await screen.findByText('Aster Valley College of Arts & Science')
    ).toBeInTheDocument();
    expect(screen.getByText('Osmania University')).toBeInTheDocument();
    expect(screen.getByText(/AVCAS-TEST-001/)).toBeInTheDocument();
    expect(screen.getByText('Performance Trend Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Backlog Distribution Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Enrollment Trend Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Result Imports Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Activity Feed Unavailable')).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Manage College Profile/i })
    ).toHaveAttribute('href', '/college/profile');
    expect(
      screen.getByRole('button', { name: /Approved Dossier/i })
    ).toBeInTheDocument();
  });
});
