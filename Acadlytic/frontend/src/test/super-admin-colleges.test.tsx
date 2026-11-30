import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CollegeDirectoryPage } from '@/pages/admin/CollegeDirectoryPage';
import { SuperAdminCollegeDetailPage } from '@/pages/admin/SuperAdminCollegeDetailPage';
import { collegeManagementService } from '@/services/collegeManagementService';
import type {
  PageResponse,
  SuperAdminCollegeDetailResponse,
  SuperAdminCollegeSummaryResponse,
} from '@/types';

vi.mock('@/services/collegeManagementService', () => ({
  collegeManagementService: {
    listColleges: vi.fn(),
    getCollegeById: vi.fn(),
    updateCollegeStatus: vi.fn(),
  },
}));

const mockSummary: SuperAdminCollegeSummaryResponse = {
  id: 10,
  name: 'Apex Institute of Technology',
  code: 'APEX-101',
  approvalStatus: 'APPROVED',
  status: 'ACTIVE',
  city: 'Noida',
  state: 'Uttar Pradesh',
  affiliatedUniversityName: 'AKTU',
  activeAdminUserId: 100,
  activeAdminName: 'Dr. Rao',
  activeAdminEmail: 'rao@apex.edu',
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

const mockDetail: SuperAdminCollegeDetailResponse = {
  id: 10,
  name: 'Apex Institute of Technology',
  code: 'APEX-101',
  approvalStatus: 'APPROVED',
  status: 'ACTIVE',
  permanentlyRejected: false,
  archivedAt: null,
  version: 2,
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
  addressLine1: 'Plot 42, Knowledge Park',
  addressLine2: null,
  city: 'Noida',
  state: 'Uttar Pradesh',
  country: 'India',
  postalCode: '201310',
  contactPhone: '+91 9876543210',
  contactEmail: 'info@apex.edu',
  websiteUrl: 'https://apex.edu',
  affiliatedUniversityName: 'AKTU',
  establishedYear: 2005,
  accreditationDetails: 'NAAC A+',
  hasLogo: true,
  collegeOwner: {
    id: 100,
    userId: 100,
    firstName: 'Dr.',
    lastName: 'Rao',
    fullName: 'Dr. Rao',
    email: 'rao@apex.edu',
    status: 'ACTIVE',
    emailVerified: true,
  },
  activeAdmin: {
    id: 105,
    userId: 105,
    firstName: 'Priya',
    lastName: 'Sharma',
    fullName: 'Priya Sharma',
    email: 'priya@apex.edu',
    status: 'ACTIVE',
    emailVerified: true,
  },
  pendingInvitation: null,
};

function renderWithProviders(ui: React.ReactElement, initialEntries = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 4.5 / TO-04 — Super Admin College Management UI (Read-Only Ownership)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders College Directory with search, filters, and pagination', async () => {
    const pageResp: PageResponse<SuperAdminCollegeSummaryResponse> = {
      content: [mockSummary],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
      empty: false,
    };
    vi.mocked(collegeManagementService.listColleges).mockResolvedValue(pageResp);

    renderWithProviders(<CollegeDirectoryPage />);

    expect(await screen.findByText('Apex Institute of Technology')).toBeInTheDocument();
    expect(screen.getByText('APEX-101')).toBeInTheDocument();
    expect(screen.getByText('rao@apex.edu')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Search colleges'), {
      target: { value: 'Apex' },
    });

    await waitFor(() => {
      expect(collegeManagementService.listColleges).toHaveBeenLastCalledWith(
        expect.objectContaining({ search: 'Apex', page: 0 })
      );
    });
  });

  it('displays separate read-only College Owner and Delegated Administrator without Assign, Replace, Resend, or Edit Profile controls', async () => {
    vi.mocked(collegeManagementService.getCollegeById).mockResolvedValue(mockDetail);

    renderWithProviders(
      <Routes>
        <Route path="/admin/colleges/:collegeId" element={<SuperAdminCollegeDetailPage />} />
      </Routes>,
      ['/admin/colleges/10']
    );

    expect(await screen.findByText('Apex Institute of Technology')).toBeInTheDocument();
    expect(screen.getByText('Dr. Rao')).toBeInTheDocument();
    expect(screen.getByText('rao@apex.edu')).toBeInTheDocument();
    expect(screen.getByText('Priya Sharma')).toBeInTheDocument();
    expect(screen.getByText('priya@apex.edu')).toBeInTheDocument();

    expect(screen.queryByRole('button', { name: /Edit Profile/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Assign \/ Replace Admin/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Resend Pending Invitation/i })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Change Status/i })).toBeEnabled();
  });

  it('submits status transition with reason & expectedVersion and reflects updated status after refresh', async () => {
    vi.mocked(collegeManagementService.getCollegeById)
      .mockResolvedValueOnce(mockDetail)
      .mockResolvedValueOnce({ ...mockDetail, status: 'SUSPENDED', version: 3 });
    vi.mocked(collegeManagementService.updateCollegeStatus).mockResolvedValue({
      ...mockDetail,
      status: 'SUSPENDED',
      version: 3,
    });

    renderWithProviders(
      <Routes>
        <Route path="/admin/colleges/:collegeId" element={<SuperAdminCollegeDetailPage />} />
      </Routes>,
      ['/admin/colleges/10']
    );

    await screen.findByText('Apex Institute of Technology');
    fireEvent.click(screen.getByRole('button', { name: /Change Status/i }));
    fireEvent.change(screen.getByLabelText(/Target Operational Status/i), {
      target: { value: 'SUSPENDED' },
    });
    fireEvent.change(screen.getByLabelText(/Reason \*/i), {
      target: { value: 'Compliance audit hold' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Confirm Status Change/i }));

    await waitFor(() => {
      expect(collegeManagementService.updateCollegeStatus).toHaveBeenCalledWith(10, {
        targetStatus: 'SUSPENDED',
        reason: 'Compliance audit hold',
        expectedVersion: 2,
      });
    });

    expect(await screen.findByText('Status: SUSPENDED')).toBeInTheDocument();
  });
});
