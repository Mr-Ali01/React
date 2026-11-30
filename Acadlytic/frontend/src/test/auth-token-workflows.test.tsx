import React from 'react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {
  MemoryRouter,
  Route,
  Routes,
  useLocation,
} from 'react-router-dom';
import { AuthLayout } from '@/layouts/AuthLayout';
import { AcceptInvitationPage } from '@/pages/auth/AcceptInvitationPage';
import { VerifyEmailChangePage } from '@/pages/auth/VerifyEmailChangePage';
import { VerifyEmailPage } from '@/pages/auth/VerifyEmailPage';
import { ChangePasswordPage } from '@/pages/auth/ChangePasswordPage';
import { router } from '@/routes';
import { authService } from '@/services/authService';
import { ApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
import { renderWithProviders } from './test-utils';

const LocationTracker: React.FC = () => {
  const location = useLocation();
  return (
    <div data-testid="location-tracker">
      {location.pathname}
      {location.search}
    </div>
  );
};

describe('AUTH-UI-04 — Administrator Invitation, Email-Change & Deferred Verification', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    useAuthStore.setState({
      user: null,
      isAuthenticated: false,
      isLoading: false,
      isInitialized: true,
    });
  });

  describe('AcceptInvitationPage (DEF-AUTH-02)', () => {
    it('mounts at /auth/accept-invitation, scrubs token from URL, toggles password visibility, and accepts 12–128 char passphrases', async () => {
      const user = userEvent.setup();
      const acceptSpy = vi
        .spyOn(authService, 'acceptInvitation')
        .mockResolvedValueOnce(undefined);

      const routeTreeJson = JSON.stringify(router.routes);
      expect(routeTreeJson).toContain('accept-invitation');

      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/accept-invitation?token=inv-token-123']}>
          <Routes>
            <Route element={<AuthLayout />}>
              <Route
                path="/auth/accept-invitation"
                element={
                  <>
                    <AcceptInvitationPage />
                    <LocationTracker />
                  </>
                }
              />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(
        screen.getByRole('heading', { name: /Accept administrator invitation/i })
      ).toBeInTheDocument();

      await waitFor(() => {
        expect(screen.getByTestId('location-tracker')).toHaveTextContent(
          '/auth/accept-invitation'
        );
        expect(
          screen.getByTestId('location-tracker').textContent
        ).not.toContain('inv-token-123');
      });

      const passwordInput = screen.getByLabelText(/^Password/i, {
        selector: 'input',
      });
      const confirmInput = screen.getByLabelText(/Confirm Password/i, {
        selector: 'input',
      });

      expect(passwordInput).toHaveAttribute('type', 'password');
      const toggleButtons = screen.getAllByRole('button', {
        name: /Show password/i,
      });
      await user.click(toggleButtons[0]);
      expect(passwordInput).toHaveAttribute('type', 'text');

      // Passphrase without uppercase, numbers, or special characters (12-128 char policy)
      const passphrase = 'correct horse battery staple';
      await user.type(passwordInput, passphrase);
      await user.type(confirmInput, passphrase);

      const submitBtn = screen.getByRole('button', {
        name: /Accept Invitation & Activate Account/i,
      });
      await user.click(submitBtn);

      await waitFor(() => {
        expect(acceptSpy).toHaveBeenCalledTimes(1);
        expect(acceptSpy).toHaveBeenCalledWith({
          token: 'inv-token-123',
          password: passphrase,
        });
      });

      expect(
        await screen.findByText(/Invitation accepted successfully/i)
      ).toBeInTheDocument();
    });

    it('shows missing token state when ?token= is absent', () => {
      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/accept-invitation']}>
          <Routes>
            <Route element={<AuthLayout />}>
              <Route
                path="/auth/accept-invitation"
                element={<AcceptInvitationPage />}
              />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(screen.getByText(/No invitation token found/i)).toBeInTheDocument();
    });

    it('renders INVALID_OR_EXPIRED_TOKEN with 72-hour Super Admin guidance and no public resend button', async () => {
      const user = userEvent.setup();
      vi.spyOn(authService, 'acceptInvitation').mockRejectedValueOnce(
        new ApiError('Token expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/accept-invitation?token=expired-inv']}>
          <AcceptInvitationPage />
        </MemoryRouter>
      );

      const passwordInput = screen.getByLabelText(/^Password/i, {
        selector: 'input',
      });
      const confirmInput = screen.getByLabelText(/Confirm Password/i, {
        selector: 'input',
      });
      await user.type(passwordInput, 'valid passphrase twelve');
      await user.type(confirmInput, 'valid passphrase twelve');
      await user.click(
        screen.getByRole('button', {
          name: /Accept Invitation & Activate Account/i,
        })
      );

      expect(
        await screen.findByText(/Invitation link invalid or expired/i)
      ).toBeInTheDocument();
      expect(screen.getByText(/72 hours/i)).toBeInTheDocument();
      expect(screen.getByText(/College Owner/i)).toBeInTheDocument();
      expect(
        screen.queryByRole('button', { name: /resend/i })
      ).not.toBeInTheDocument();
    });

    it('preserves token and form on PASSWORD_POLICY_VIOLATION so user can adjust and resubmit', async () => {
      const user = userEvent.setup();
      const acceptSpy = vi
        .spyOn(authService, 'acceptInvitation')
        .mockRejectedValueOnce(
          new ApiError('Password violates policy', {
            status: 400,
            errorCode: 'PASSWORD_POLICY_VIOLATION',
          })
        )
        .mockResolvedValueOnce(undefined);

      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/accept-invitation?token=keep-tok']}>
          <AcceptInvitationPage />
        </MemoryRouter>
      );

      const passwordInput = screen.getByLabelText(/^Password/i, {
        selector: 'input',
      });
      const confirmInput = screen.getByLabelText(/Confirm Password/i, {
        selector: 'input',
      });
      await user.type(passwordInput, 'commonpassphrase1');
      await user.type(confirmInput, 'commonpassphrase1');
      await user.click(
        screen.getByRole('button', {
          name: /Accept Invitation & Activate Account/i,
        })
      );

      expect(
        await screen.findByText(/Password violates policy/i)
      ).toBeInTheDocument();

      await user.clear(passwordInput);
      await user.clear(confirmInput);
      await user.type(passwordInput, 'strong unique passphrase value');
      await user.type(confirmInput, 'strong unique passphrase value');
      await user.click(
        screen.getByRole('button', {
          name: /Accept Invitation & Activate Account/i,
        })
      );

      await waitFor(() => {
        expect(acceptSpy).toHaveBeenCalledTimes(2);
        expect(acceptSpy).toHaveBeenLastCalledWith({
          token: 'keep-tok',
          password: 'strong unique passphrase value',
        });
      });

      expect(
        await screen.findByText(/Invitation accepted successfully/i)
      ).toBeInTheDocument();
    });

    it('preserves unrelated authenticated session on invitation acceptance success', async () => {
      const user = userEvent.setup();
      useAuthStore.setState({
        user: {
          id: 99,
          email: 'super@acadlytic.edu',
          firstName: 'Super',
          lastName: 'Admin',
          role: 'SUPER_ADMIN',
          status: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'acceptInvitation').mockResolvedValueOnce(undefined);

      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/accept-invitation?token=other-admin']}>
          <AcceptInvitationPage />
        </MemoryRouter>
      );

      await user.type(
        screen.getByLabelText(/^Password/i, { selector: 'input' }),
        'another valid passphrase'
      );
      await user.type(
        screen.getByLabelText(/Confirm Password/i, { selector: 'input' }),
        'another valid passphrase'
      );
      await user.click(
        screen.getByRole('button', {
          name: /Accept Invitation & Activate Account/i,
        })
      );

      expect(
        await screen.findByText(/Invitation accepted successfully/i)
      ).toBeInTheDocument();
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().user?.email).toBe('super@acadlytic.edu');
    });
  });

  describe('VerifyEmailChangePage (DEF-AUTH-03)', () => {
    it('mounts at /verify-email-change and /auth/verify-email-change, scrubs token, and executes once in StrictMode', async () => {
      const verifySpy = vi
        .spyOn(authService, 'verifyEmailChange')
        .mockResolvedValue(undefined);
      const getMeSpy = vi.spyOn(authService, 'getMe');

      const routeTreeJson = JSON.stringify(router.routes);
      expect(routeTreeJson).toContain('verify-email-change');

      renderWithProviders(
        <React.StrictMode>
          <MemoryRouter initialEntries={['/verify-email-change?token=ec-123']}>
            <Routes>
              <Route element={<AuthLayout />}>
                <Route
                  path="/verify-email-change"
                  element={
                    <>
                      <VerifyEmailChangePage />
                      <LocationTracker />
                    </>
                  }
                />
              </Route>
            </Routes>
          </MemoryRouter>
        </React.StrictMode>
      );

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();
      expect(verifySpy).toHaveBeenCalledTimes(1);
      expect(verifySpy).toHaveBeenCalledWith({ token: 'ec-123' });
      expect(getMeSpy).not.toHaveBeenCalled();
      expect(
        screen.getByTestId('location-tracker').textContent
      ).not.toContain('ec-123');
    });

    it('mounts /auth/verify-email-change alias and syncs authStore via getMe when authenticated', async () => {
      useAuthStore.setState({
        user: {
          id: 5,
          email: 'old@college.edu',
          firstName: 'Admin',
          lastName: 'User',
          role: 'COLLEGE_ADMIN',
          status: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmailChange').mockResolvedValueOnce(undefined);
      const getMeSpy = vi.spyOn(authService, 'getMe').mockResolvedValueOnce({
        id: 5,
        email: 'new@college.edu',
        firstName: 'Admin',
        lastName: 'User',
        role: 'COLLEGE_ADMIN',
        status: 'ACTIVE',
        emailVerified: true,
        managementUnlocked: true,
      });

      const routeTreeJson = JSON.stringify(router.routes);
      expect(routeTreeJson).toContain('verify-email-change');

      renderWithProviders(
        <MemoryRouter initialEntries={['/auth/verify-email-change?token=ec-sync']}>
          <Routes>
            <Route element={<AuthLayout />}>
              <Route
                path="/auth/verify-email-change"
                element={<VerifyEmailChangePage />}
              />
            </Route>
          </Routes>
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();

      await waitFor(() => {
        expect(getMeSpy).toHaveBeenCalledTimes(1);
        expect(useAuthStore.getState().user?.email).toBe('new@college.edu');
        expect(useAuthStore.getState().isAuthenticated).toBe(true);
      });
    });

    it('clears authStore only on 401 session invalidation during getMe()', async () => {
      useAuthStore.setState({
        user: {
          id: 5,
          email: 'old@college.edu',
          firstName: 'Admin',
          lastName: 'User',
          role: 'COLLEGE_ADMIN',
          status: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmailChange').mockResolvedValueOnce(undefined);
      vi.spyOn(authService, 'getMe').mockRejectedValueOnce(
        new ApiError('Unauthorized', { status: 401 })
      );

      renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change?token=ec-401']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();

      await waitFor(() => {
        expect(useAuthStore.getState().isAuthenticated).toBe(false);
        expect(useAuthStore.getState().user).toBeNull();
      });
    });

    it('preserves authenticated session on transient non-401 getMe() error', async () => {
      useAuthStore.setState({
        user: {
          id: 5,
          email: 'old@college.edu',
          firstName: 'Admin',
          lastName: 'User',
          role: 'COLLEGE_ADMIN',
          status: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmailChange').mockResolvedValueOnce(undefined);
      vi.spyOn(authService, 'getMe').mockRejectedValueOnce(
        new ApiError('Server unavailable', { status: 503 })
      );

      renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change?token=ec-503']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();

      await waitFor(() => {
        expect(useAuthStore.getState().isAuthenticated).toBe(true);
        expect(useAuthStore.getState().user?.email).toBe('old@college.edu');
      });
    });

    it('renders INVALID_OR_EXPIRED_TOKEN, MISSING_TOKEN, and network error with retry', async () => {
      const user = userEvent.setup();

      // Missing token
      const { unmount } = renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );
      expect(
        screen.getByText(/No confirmation token found/i)
      ).toBeInTheDocument();
      unmount();

      // Invalid/expired token
      vi.spyOn(authService, 'verifyEmailChange').mockRejectedValueOnce(
        new ApiError('Expired token', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );
      const { unmount: unmount2 } = renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change?token=ec-expired']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );
      expect(
        await screen.findByText(/Email change link invalid or expired/i)
      ).toBeInTheDocument();
      unmount2();

      // Network error -> retry succeeds
      const retrySpy = vi
        .spyOn(authService, 'verifyEmailChange')
        .mockRejectedValueOnce(new ApiError('Network Error', { status: 0 }))
        .mockResolvedValueOnce(undefined);

      renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change?token=ec-retry']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Confirmation request failed/i)
      ).toBeInTheDocument();
      expect(
        screen.getByText(/could not confirm whether your email change completed/i)
      ).toBeInTheDocument();
      expect(retrySpy).toHaveBeenCalledTimes(1);

      await user.click(screen.getByRole('button', { name: /Try Again/i }));

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();
      expect(retrySpy).toHaveBeenCalledTimes(2);
    });

    it('preserves unrelated authenticated session identity during getMe() reconciliation', async () => {
      useAuthStore.setState({
        user: {
          id: 99,
          email: 'super@acadlytic.edu',
          firstName: 'Super',
          lastName: 'Admin',
          role: 'SUPER_ADMIN',
          userStatus: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmailChange').mockResolvedValueOnce(undefined);
      vi.spyOn(authService, 'getMe').mockResolvedValueOnce({
        id: 99,
        email: 'super@acadlytic.edu',
        firstName: 'Super',
        lastName: 'Admin',
        role: 'SUPER_ADMIN',
        userStatus: 'ACTIVE',
        emailVerified: true,
        managementUnlocked: true,
      });

      renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email-change?token=ec-other']}>
          <VerifyEmailChangePage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Email address updated successfully/i)
      ).toBeInTheDocument();
      expect(useAuthStore.getState().isAuthenticated).toBe(true);
      expect(useAuthStore.getState().user?.id).toBe(99);
      expect(useAuthStore.getState().user?.email).toBe('super@acadlytic.edu');
    });
  });

  describe('Deferred AUTH-UI-02 / AUTH-UI-03 Verification', () => {
    it('ChangePasswordPage rejects passwords containing user email and surfaces PASSWORD_POLICY_VIOLATION', async () => {
      const user = userEvent.setup();
      useAuthStore.setState({
        user: {
          id: 1,
          email: 'dean@horizon.edu',
          firstName: 'Dean',
          lastName: 'User',
          role: 'COLLEGE_ADMIN',
          status: 'ACTIVE',
          emailVerified: true,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      const changeSpy = vi
        .spyOn(authService, 'changePassword')
        .mockRejectedValueOnce(
          new ApiError('Common password rejected', {
            status: 400,
            errorCode: 'PASSWORD_POLICY_VIOLATION',
          })
        );

      renderWithProviders(
        <MemoryRouter initialEntries={['/settings/change-password']}>
          <ChangePasswordPage />
        </MemoryRouter>
      );

      const currentInput = screen.getByLabelText(/Current Password/i, {
        selector: 'input',
      });
      const newInput = screen.getByLabelText(/^New Password/i, {
        selector: 'input',
      });
      const confirmInput = screen.getByLabelText(/Confirm New Password/i, {
        selector: 'input',
      });

      await user.type(currentInput, 'current passphrase 1');
      await user.type(newInput, 'my dean@horizon.edu secret');
      await user.type(confirmInput, 'my dean@horizon.edu secret');
      await user.click(
        screen.getByRole('button', { name: /Change Password/i })
      );

      expect(
        await screen.findByText(/must not contain your email address/i)
      ).toBeInTheDocument();
      expect(changeSpy).not.toHaveBeenCalled();

      await user.clear(newInput);
      await user.clear(confirmInput);
      await user.type(newInput, 'password123456');
      await user.type(confirmInput, 'password123456');
      await user.click(
        screen.getByRole('button', { name: /Change Password/i })
      );

      expect(
        await screen.findByText(/Common password rejected/i)
      ).toBeInTheDocument();
      expect(changeSpy).toHaveBeenCalledTimes(1);
    });

    it('VerifyEmailPage gates resend UI fail-closed on COLLEGE_ADMIN + userStatus ACTIVE + emailVerified === false', async () => {
      // Case 1: SUPER_ADMIN should NOT see Resend button even on INVALID_OR_EXPIRED
      useAuthStore.setState({
        user: {
          id: 99,
          email: 'super@acadlytic.edu',
          firstName: 'Super',
          lastName: 'Admin',
          role: 'SUPER_ADMIN',
          userStatus: 'ACTIVE',
          emailVerified: false,
          managementUnlocked: true,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmail').mockRejectedValueOnce(
        new ApiError('Expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

      const { unmount } = renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email?token=bad-tok']}>
          <VerifyEmailPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Verification Link Invalid or Expired/i)
      ).toBeInTheDocument();
      expect(
        screen.queryByRole('button', { name: /Resend Verification/i })
      ).not.toBeInTheDocument();
      unmount();

      // Case 2: Missing userStatus must fail closed (no Resend button)
      useAuthStore.setState({
        user: {
          id: 3,
          email: 'missing-status@horizon.edu',
          firstName: 'College',
          lastName: 'Admin',
          role: 'COLLEGE_ADMIN',
          emailVerified: false,
          managementUnlocked: false,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmail').mockRejectedValueOnce(
        new ApiError('Expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

      const { unmount: unmountMissing } = renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email?token=bad-tok-missing']}>
          <VerifyEmailPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Verification Link Invalid or Expired/i)
      ).toBeInTheDocument();
      expect(
        screen.queryByRole('button', { name: /Send New Verification Link|Resend Verification/i })
      ).not.toBeInTheDocument();
      unmountMissing();

      // Case 3: INACTIVE userStatus must fail closed (no Resend button)
      useAuthStore.setState({
        user: {
          id: 4,
          email: 'inactive@horizon.edu',
          firstName: 'College',
          lastName: 'Admin',
          role: 'COLLEGE_ADMIN',
          userStatus: 'INACTIVE',
          emailVerified: false,
          managementUnlocked: false,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmail').mockRejectedValueOnce(
        new ApiError('Expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

      const { unmount: unmountInactive } = renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email?token=bad-tok-inactive']}>
          <VerifyEmailPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Verification Link Invalid or Expired/i)
      ).toBeInTheDocument();
      expect(
        screen.queryByRole('button', { name: /Send New Verification Link|Resend Verification/i })
      ).not.toBeInTheDocument();
      unmountInactive();

      // Case 4: COLLEGE_OWNER + userStatus ACTIVE + emailVerified === false SHOULD see Resend button
      useAuthStore.setState({
        user: {
          id: 2,
          email: 'owner@horizon.edu',
          firstName: 'College',
          lastName: 'Owner',
          role: 'COLLEGE_OWNER',
          userStatus: 'ACTIVE',
          emailVerified: false,
          managementUnlocked: false,
        },
        isAuthenticated: true,
        isLoading: false,
        isInitialized: true,
      });

      vi.spyOn(authService, 'verifyEmail').mockRejectedValueOnce(
        new ApiError('Expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

      renderWithProviders(
        <MemoryRouter initialEntries={['/verify-email?token=bad-tok-2']}>
          <VerifyEmailPage />
        </MemoryRouter>
      );

      expect(
        await screen.findByText(/Verification Link Invalid or Expired/i)
      ).toBeInTheDocument();
      expect(
        screen.getByRole('button', { name: /Send New Verification Link|Resend Verification/i })
      ).toBeInTheDocument();
    });
  });
});
