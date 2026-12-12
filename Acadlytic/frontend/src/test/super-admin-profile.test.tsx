import Swal from 'sweetalert2';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { SuperAdminProfilePage } from '@/pages/admin/SuperAdminProfilePage';
import { superAdminProfileService } from '@/services/superAdminProfileService';
import { ApiError } from '@/services/api';
import type { SuperAdminProfileResponse } from '@/types';

vi.mock('@/services/superAdminProfileService', () => ({
  superAdminProfileService: {
    getOwnProfile: vi.fn(),
    updateOwnProfile: vi.fn(),
  },
}));

const mockProfile: SuperAdminProfileResponse = {
  id: 1,
  email: 'super@acadlytic.edu',
  firstName: 'Platform',
  lastName: 'Admin',
  contactPhone: '+91 9876543210',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  createdAt: '2026-11-20T10:00:00Z',
  updatedAt: '2026-11-28T10:00:00Z',
};

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <SuperAdminProfilePage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

describe('SUPER_ADMIN My Profile UI', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('loads own profile with read-only email/role and editable name/phone', async () => {
    vi.mocked(superAdminProfileService.getOwnProfile).mockResolvedValueOnce(mockProfile);
    renderPage();

    expect(await screen.findByText('super@acadlytic.edu')).toBeInTheDocument();
    expect(screen.getByText('SUPER_ADMIN')).toBeInTheDocument();
    expect(screen.getByLabelText(/First Name/i)).toHaveValue('Platform');
    expect(screen.getByLabelText(/Last Name/i)).toHaveValue('Admin');
    expect(screen.getByLabelText(/Contact Phone/i)).toHaveValue('+91 9876543210');
  });

  it('updates name and phone and refreshes displayed data', async () => {
    const updated: SuperAdminProfileResponse = {
      ...mockProfile,
      firstName: 'Updated',
      contactPhone: '+91 9999900000',
    };
    vi.mocked(superAdminProfileService.getOwnProfile)
      .mockResolvedValueOnce(mockProfile)
      .mockResolvedValueOnce(updated);
    vi.mocked(superAdminProfileService.updateOwnProfile).mockResolvedValueOnce(updated);

    renderPage();
    await screen.findByText('super@acadlytic.edu');

    fireEvent.change(screen.getByLabelText(/First Name/i), { target: { value: 'Updated' } });
    fireEvent.change(screen.getByLabelText(/Contact Phone/i), { target: { value: '+91 9999900000' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    await waitFor(() => {
      expect(superAdminProfileService.updateOwnProfile).toHaveBeenCalledWith({
        firstName: 'Updated',
        lastName: 'Admin',
        contactPhone: '+91 9999900000',
      });
    });
    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'Profile updated successfully',
    })));
    expect(screen.getByLabelText(/First Name/i)).toHaveValue('Updated');
  });

  it('preserves entered form data and shows error when update fails', async () => {
    vi.mocked(superAdminProfileService.getOwnProfile).mockResolvedValueOnce(mockProfile);
    vi.mocked(superAdminProfileService.updateOwnProfile).mockRejectedValueOnce(
      new ApiError('Server error', { status: 500 })
    );

    renderPage();
    await screen.findByText('super@acadlytic.edu');

    fireEvent.change(screen.getByLabelText(/First Name/i), { target: { value: 'Preserved' } });
    fireEvent.click(screen.getByRole('button', { name: /Save Changes/i }));

    expect(await screen.findByText(/save could not be verified.*Server error/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Save Changes/i })).toBeDisabled();
    expect(screen.getByLabelText(/First Name/i)).toHaveValue('Preserved');
  });
});
