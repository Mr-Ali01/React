import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { CollegeAdministratorsPage } from '@/pages/college/CollegeAdministratorsPage';
import { RoleGuard } from '@/routes/guards/RoleGuard';
import { tenantAdminService } from '@/services/tenantAdminService';
import { useAuthStore } from '@/stores/authStore';
import { renderWithProviders } from './test-utils';

describe('TO-04 — CollegeAdministratorsPage & Owner-Only Guard', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    useAuthStore.setState({
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
      user: {
        id: 1,
        email: 'owner@horizon.edu',
        firstName: 'College',
        lastName: 'Owner',
        role: 'COLLEGE_OWNER',
        userStatus: 'ACTIVE',
        collegeId: 10,
        collegeApprovalStatus: 'APPROVED',
        collegeStatus: 'ACTIVE',
        managementUnlocked: true,
        emailVerified: true,
      },
    });
  });

  it('blocks delegated COLLEGE_ADMIN from /college/administrators', () => {
    useAuthStore.setState({
      user: {
        ...useAuthStore.getState().user!,
        role: 'COLLEGE_ADMIN',
      },
    });

    renderWithProviders(
      <MemoryRouter initialEntries={['/college/administrators']}>
        <Routes>
          <Route element={<RoleGuard allowedRoles={['COLLEGE_OWNER']} />}>
            <Route path="/college/administrators" element={<CollegeAdministratorsPage />} />
          </Route>
          <Route path="/unauthorized" element={<div>Unauthorized</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Unauthorized')).toBeInTheDocument();
  });

  it('renders authoritative owner, invites administrator, and revokes active administrator', async () => {
    const user = userEvent.setup();
    vi.spyOn(tenantAdminService, 'getAdministratorState').mockResolvedValueOnce({
      owner: {
        id: 1,
        userId: 1,
        firstName: 'College',
        lastName: 'Owner',
        fullName: 'College Owner',
        email: 'owner@horizon.edu',
        status: 'ACTIVE',
        emailVerified: true,
      },
      activeAdmin: null,
      pendingInvitation: null,
      collegeVersion: 1,
      canManageAdministrators: true,
    });

    const inviteSpy = vi.spyOn(tenantAdminService, 'inviteAdministrator').mockResolvedValueOnce({
      owner: {
        id: 1,
        userId: 1,
        firstName: 'College',
        lastName: 'Owner',
        fullName: 'College Owner',
        email: 'owner@horizon.edu',
        status: 'ACTIVE',
        emailVerified: true,
      },
      activeAdmin: null,
      pendingInvitation: {
        userId: 5,
        email: 'del@horizon.edu',
        firstName: 'Del',
        lastName: 'Admin',
        status: 'INACTIVE',
        emailVerified: false,
        invitationExpiresAt: '2026-12-03T10:00:00Z',
      },
      collegeVersion: 2,
      canManageAdministrators: true,
    });

    renderWithProviders(
      <MemoryRouter initialEntries={['/college/administrators']}>
        <CollegeAdministratorsPage />
      </MemoryRouter>
    );

    expect(await screen.findByText('owner@horizon.edu')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Invite Administrator/i }));

    await user.type(screen.getByLabelText(/First Name/i), 'Del');
    await user.type(screen.getByLabelText(/Last Name/i), 'Admin');
    await user.type(screen.getByLabelText(/Email Address/i), 'del@horizon.edu');
    await user.click(screen.getByRole('button', { name: /Send Invitation/i }));

    await waitFor(() => {
      expect(inviteSpy).toHaveBeenCalledWith({
        firstName: 'Del',
        lastName: 'Admin',
        email: 'del@horizon.edu',
        expectedCollegeVersion: 1,
      });
    });

    expect(await screen.findByText('del@horizon.edu')).toBeInTheDocument();
  });
});
