import Swal from 'sweetalert2';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CollegeProfilePage } from '@/pages/college/CollegeProfilePage';
import { collegeProfileService } from '@/services/collegeProfileService';
import { ApiError } from '@/services/api';
import type { CollegeAdminProfileResponse } from '@/types';

vi.mock('@/services/collegeProfileService', () => ({
  collegeProfileService: {
    getOwnProfile: vi.fn(),
    updateOwnProfile: vi.fn(),
  },
}));

const mockProfile: CollegeAdminProfileResponse = {
  id: 10,
  name: 'Apex Institute of Technology',
  code: 'APEX-101',
  approvalStatus: 'APPROVED',
  status: 'ACTIVE',
  addressLine1: 'Plot 42, Knowledge Park',
  addressLine2: 'Sector 62',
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
  version: 3,
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <CollegeProfilePage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('Module 4.6 — College Admin College Profile UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders loading state then read-only governance and editable operational fields', async () => {
    vi.mocked(collegeProfileService.getOwnProfile).mockResolvedValueOnce(
      mockProfile
    );

    renderPage();
    expect(screen.getByText(/Loading college profile/i)).toBeInTheDocument();

    expect(
      await screen.findByText('Apex Institute of Technology')
    ).toBeInTheDocument();
    expect(screen.getByText('APEX-101')).toBeInTheDocument();
    expect(screen.getByText('AKTU')).toBeInTheDocument();
    expect(screen.getByText('NAAC A+')).toBeInTheDocument();
    expect(screen.getByText('Logo on file')).toBeInTheDocument();
    expect(screen.getByLabelText(/Address Line 1/i)).toHaveValue(
      'Plot 42, Knowledge Park'
    );
    expect(screen.getByLabelText(/Postal Code/i)).toHaveValue('201310');
  });

  it('renders error state and retries on button click', async () => {
    vi.mocked(collegeProfileService.getOwnProfile)
      .mockRejectedValueOnce(new ApiError('Failed to fetch profile', { status: 500 }))
      .mockResolvedValueOnce(mockProfile);

    renderPage();

    expect(
      await screen.findByText(/Unable to load college profile/i)
    ).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));

    expect(
      await screen.findByText('Apex Institute of Technology')
    ).toBeInTheDocument();
  });

  it('validates required fields and invalid optional inputs client-side', async () => {
    vi.mocked(collegeProfileService.getOwnProfile).mockResolvedValueOnce(
      mockProfile
    );
    renderPage();

    await screen.findByText('Apex Institute of Technology');

    fireEvent.change(screen.getByLabelText(/Address Line 1/i), {
      target: { value: '   ' },
    });
    fireEvent.change(screen.getByLabelText(/Contact Email/i), {
      target: { value: 'not-an-email' },
    });
    fireEvent.change(screen.getByLabelText(/Website URL/i), {
      target: { value: 'ftp://invalid.edu' },
    });
    fireEvent.change(screen.getByLabelText(/Established Year/i), {
      target: { value: '1700' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    expect(
      await screen.findByText(/Address line 1 is required/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Contact email must be a valid email address/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Website URL must be a valid http:\/\/ or https:\/\/ URL/i)
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Established year must be between 1800/i)
    ).toBeInTheDocument();
    expect(collegeProfileService.updateOwnProfile).not.toHaveBeenCalled();
  });

  it('submits PUT with latest version, omits immutable fields, sends null for cleared optional fields, and refreshes query', async () => {
    const updatedProfile: CollegeAdminProfileResponse = {
      ...mockProfile,
      addressLine2: null,
      contactPhone: null,
      version: 4,
    };
    vi.mocked(collegeProfileService.getOwnProfile)
      .mockResolvedValueOnce(mockProfile)
      .mockResolvedValueOnce(updatedProfile);
    vi.mocked(collegeProfileService.updateOwnProfile).mockResolvedValueOnce(
      updatedProfile
    );

    renderPage();
    await screen.findByText('Apex Institute of Technology');

    fireEvent.change(screen.getByLabelText(/Address Line 2/i), {
      target: { value: '' },
    });
    fireEvent.change(screen.getByLabelText(/Contact Phone/i), {
      target: { value: '   ' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(collegeProfileService.updateOwnProfile).toHaveBeenCalledTimes(1);
    });

    const sentPayload = vi.mocked(collegeProfileService.updateOwnProfile).mock
      .calls[0][0] as unknown as Record<string, unknown>;

    expect(sentPayload).toEqual({
      addressLine1: 'Plot 42, Knowledge Park',
      addressLine2: null,
      city: 'Noida',
      state: 'Uttar Pradesh',
      country: 'India',
      postalCode: '201310',
      contactPhone: null,
      contactEmail: 'info@apex.edu',
      websiteUrl: 'https://apex.edu',
      establishedYear: 2005,
      version: 3,
    });
    expect(sentPayload).not.toHaveProperty('name');
    expect(sentPayload).not.toHaveProperty('code');
    expect(sentPayload).not.toHaveProperty('affiliatedUniversityName');
    expect(sentPayload).not.toHaveProperty('accreditationDetails');
    expect(sentPayload).not.toHaveProperty('collegeId');

    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'College operational profile updated successfully',
    })));
    expect(screen.getByText('Version 4')).toBeInTheDocument();
  });

  it('handles 409 STALE_COLLEGE_VERSION without silent retry and reloads latest profile on user action', async () => {
    const latestProfile: CollegeAdminProfileResponse = {
      ...mockProfile,
      city: 'Greater Noida',
      version: 5,
    };
    vi.mocked(collegeProfileService.getOwnProfile)
      .mockResolvedValueOnce(mockProfile)
      .mockResolvedValueOnce(latestProfile);
    vi.mocked(collegeProfileService.updateOwnProfile).mockRejectedValueOnce(
      new ApiError('Version mismatch', {
        status: 409,
        errorCode: 'STALE_COLLEGE_VERSION',
      })
    );

    renderPage();
    await screen.findByText('Apex Institute of Technology');

    fireEvent.change(screen.getByLabelText(/City/i), {
      target: { value: 'Delhi' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    expect(
      await screen.findByText(/Version Conflict Detected/i)
    ).toBeInTheDocument();
    expect(collegeProfileService.updateOwnProfile).toHaveBeenCalledTimes(1);

    fireEvent.click(
      screen.getByRole('button', { name: /Reload Latest Profile/i })
    );

    await waitFor(() => {
      expect(screen.getByLabelText(/City/i)).toHaveValue('Greater Noida');
    });
    expect(screen.getByText('Version 5')).toBeInTheDocument();
  });
});
