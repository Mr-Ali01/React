import Swal from 'sweetalert2';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { CollegeAccountProfilePage } from '@/pages/college/CollegeAccountProfilePage';
import { collegeAccountProfileService } from '@/services/collegeAccountProfileService';
import { useAuthStore } from '@/stores/authStore';
import { ApiError } from '@/services/api';
import type { CollegeAccountProfileResponse, CurrentUser } from '@/types';

vi.mock('@/services/collegeAccountProfileService', () => ({
  collegeAccountProfileService: {
    getOwnAccountProfile: vi.fn(),
    updateOwnAccountProfile: vi.fn(),
  },
}));

const mockProfile: CollegeAccountProfileResponse = {
  id: 2,
  email: 'samir@college.edu',
  firstName: 'Samir',
  lastName: 'Ali',
  contactPhone: '+91 9876543210',
  role: 'COLLEGE_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 10,
  collegeName: 'Aster Valley College',
  collegeCode: 'AVCAS-01',
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

const mockUser: CurrentUser = {
  id: 2,
  email: 'samir@college.edu',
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
        <CollegeAccountProfilePage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('UI-03 — College Admin Personal My Profile UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    useAuthStore.setState({
      user: mockUser,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });
  });

  it('loads own personal profile with read-only identity and updates name/phone + authStore', async () => {
    const updated: CollegeAccountProfileResponse = {
      ...mockProfile,
      firstName: 'Updated',
      contactPhone: '+91 9999900000',
    };
    vi.mocked(collegeAccountProfileService.getOwnAccountProfile)
      .mockResolvedValueOnce(mockProfile)
      .mockResolvedValueOnce(updated);
    vi.mocked(collegeAccountProfileService.updateOwnAccountProfile).mockResolvedValueOnce(
      updated
    );

    renderPage();

    expect(await screen.findByText('samir@college.edu')).toBeInTheDocument();
    expect(screen.getByText('Aster Valley College (AVCAS-01)')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/First Name/i), {
      target: { value: 'Updated' },
    });
    fireEvent.change(screen.getByLabelText(/Contact Phone/i), {
      target: { value: '+91 9999900000' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(
        collegeAccountProfileService.updateOwnAccountProfile
      ).toHaveBeenCalledWith({
        firstName: 'Updated',
        lastName: 'Ali',
        contactPhone: '+91 9999900000',
      });
    });

    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'Profile updated successfully',
    })));
    expect(useAuthStore.getState().user?.firstName).toBe('Updated');
  });

  it('preserves entered form values on update error', async () => {
    vi.mocked(collegeAccountProfileService.getOwnAccountProfile).mockResolvedValueOnce(
      mockProfile
    );
    vi.mocked(collegeAccountProfileService.updateOwnAccountProfile).mockRejectedValueOnce(
      new ApiError('Update failed', { status: 500 })
    );

    renderPage();
    await screen.findByText('samir@college.edu');

    fireEvent.change(screen.getByLabelText(/First Name/i), {
      target: { value: 'Preserved' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    expect(await screen.findByText(/save could not be verified.*Update failed/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Save Changes/i })).toBeDisabled();
    expect(screen.getByLabelText(/First Name/i)).toHaveValue('Preserved');
  });
});
