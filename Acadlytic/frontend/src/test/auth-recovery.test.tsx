import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { ForgotPasswordPage } from '@/pages/auth/ForgotPasswordPage';
import { ResetPasswordPage } from '@/pages/auth/ResetPasswordPage';
import { ChangePasswordPage } from '@/pages/auth/ChangePasswordPage';
import { authService } from '@/services/authService';
import { ApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
import { renderWithProviders } from './test-utils';

describe('AUTH-UI-02 — Password Recovery & Policy Alignment', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    useAuthStore.setState({
      user: {
        id: 1,
        email: 'admin@college.edu',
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
  });

  it('ForgotPassword shows "Forgot your password?", shows Check your email only on 200 OK, and surfaces 429 errors safely', async () => {
    const user = userEvent.setup();
    const forgotSpy = vi
      .spyOn(authService, 'forgotPassword')
      .mockRejectedValueOnce(
        new ApiError('Too many requests', {
          status: 429,
          errorCode: 'RATE_LIMIT_EXCEEDED',
          retryAfter: 45,
        })
      )
      .mockResolvedValueOnce(undefined);

    renderWithProviders(
      <MemoryRouter initialEntries={['/auth/forgot-password']}>
        <ForgotPasswordPage />
      </MemoryRouter>
    );

    expect(screen.getByText('Forgot your password?')).toBeInTheDocument();
    const emailInput = screen.getByLabelText(/Email Address/i, {
      selector: 'input',
    });
    const submitBtn = screen.getByRole('button', { name: /Send reset link/i });

    await user.type(emailInput, 'admin@college.edu');
    await user.click(submitBtn);

    // 429 must NOT transition to Check your email
    expect(
      await screen.findByText(/wait 45 seconds before trying again/i)
    ).toBeInTheDocument();
    expect(screen.queryByText('Check your email')).not.toBeInTheDocument();

    // Retry succeeds -> transitions to Check your email with 60-minute validity
    await user.click(submitBtn);
    expect(await screen.findByText('Check your email')).toBeInTheDocument();
    expect(
      screen.getByText(/If an eligible account exists for admin@college\.edu/i)
    ).toBeInTheDocument();
    expect(screen.getByText(/60 minutes \(1 hour\)/i)).toBeInTheDocument();
    expect(forgotSpy).toHaveBeenCalledTimes(2);
  });

  it('ResetPassword handles missing and INVALID_OR_EXPIRED_TOKEN with recovery links without consuming token on mount', async () => {
    const user = userEvent.setup();
    const resetSpy = vi
      .spyOn(authService, 'resetPassword')
      .mockRejectedValueOnce(
        new ApiError('Token expired', {
          status: 400,
          errorCode: 'INVALID_OR_EXPIRED_TOKEN',
        })
      );

    renderWithProviders(
      <MemoryRouter
        initialEntries={['/auth/reset-password?token=expired-token-123456']}
      >
        <ResetPasswordPage />
      </MemoryRouter>
    );

    expect(resetSpy).not.toHaveBeenCalled();

    await user.type(
      screen.getByLabelText(/^New Password/i, { selector: 'input' }),
      'valid passphrase twelve'
    );
    await user.type(
      screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }),
      'valid passphrase twelve'
    );
    await user.click(screen.getByRole('button', { name: /Reset Password/i }));

    expect(
      await screen.findByText('Password reset link invalid or expired')
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Request new reset link/i })
    ).toHaveAttribute('href', '/auth/forgot-password');
  });

  it('ChangePasswordPage accepts valid 12+ char passphrases without special chars (DEF-AUTH-04)', async () => {
    const user = userEvent.setup();
    const changeSpy = vi
      .spyOn(authService, 'changePassword')
      .mockResolvedValueOnce(undefined);

    renderWithProviders(
      <MemoryRouter initialEntries={['/settings/change-password']}>
        <ChangePasswordPage />
      </MemoryRouter>
    );

    await user.type(
      screen.getByLabelText(/^Current Password/i, { selector: 'input' }),
      'old-password-123'
    );
    await user.type(
      screen.getByLabelText(/^New Password/i, { selector: 'input' }),
      'another valid passphrase'
    );
    await user.type(
      screen.getByLabelText(/^Confirm New Password/i, { selector: 'input' }),
      'another valid passphrase'
    );
    await user.click(screen.getByRole('button', { name: /Change Password/i }));

    await waitFor(() => {
      expect(changeSpy).toHaveBeenCalledWith({
        currentPassword: 'old-password-123',
        newPassword: 'another valid passphrase',
      });
    });

    expect(
      await screen.findByText(/Your password has been changed successfully/i)
    ).toBeInTheDocument();
  });
});
