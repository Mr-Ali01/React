import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { ResetPasswordPage } from '@/pages/auth/ResetPasswordPage';
import { authService } from '@/services/authService';
import { renderWithProviders } from './test-utils';

describe('8. Reset Password Client-Side Validation & DEF-AUTH-01 Alignment', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('rejects passwords shorter than 12 characters client-side without calling backend', async () => {
    const user = userEvent.setup();
    const resetSpy = vi.spyOn(authService, 'resetPassword');

    renderWithProviders(
      <MemoryRouter
        initialEntries={['/auth/reset-password?token=valid-test-token']}
      >
        <ResetPasswordPage />
      </MemoryRouter>
    );

    const newPassInput = screen.getByLabelText(/^New Password/i, {
      selector: 'input',
    });
    const confirmInput = screen.getByLabelText(/^Confirm Password/i, {
      selector: 'input',
    });
    const submitBtn = screen.getByRole('button', { name: /Reset Password/i });

    await user.type(newPassInput, 'Short1!');
    await user.type(confirmInput, 'Short1!');
    await user.click(submitBtn);

    await waitFor(() => {
      expect(
        screen.getByText(/password must be at least 12 characters/i)
      ).toBeInTheDocument();
    });

    expect(resetSpy).not.toHaveBeenCalled();
  });

  it('accepts valid 12+ character passphrases without uppercase, digit, or special character (DEF-AUTH-01)', async () => {
    const user = userEvent.setup();
    const resetSpy = vi
      .spyOn(authService, 'resetPassword')
      .mockResolvedValueOnce(undefined);

    renderWithProviders(
      <MemoryRouter
        initialEntries={['/auth/reset-password?token=valid-test-token-123456']}
      >
        <ResetPasswordPage />
      </MemoryRouter>
    );

    const newPassInput = screen.getByLabelText(/^New Password/i, {
      selector: 'input',
    });
    const confirmInput = screen.getByLabelText(/^Confirm Password/i, {
      selector: 'input',
    });
    const submitBtn = screen.getByRole('button', { name: /Reset Password/i });

    await user.type(newPassInput, 'correct horse battery staple');
    await user.type(confirmInput, 'correct horse battery staple');
    await user.click(submitBtn);

    await waitFor(() => {
      expect(resetSpy).toHaveBeenCalledWith({
        token: 'valid-test-token-123456',
        newPassword: 'correct horse battery staple',
      });
    });

    expect(
      await screen.findByText('Password reset successful')
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Sign In to Acadlytic/i })
    ).toHaveAttribute('href', '/auth/login');
  });

  it('rejects passwords where confirmation does not match', async () => {
    const user = userEvent.setup();
    const resetSpy = vi.spyOn(authService, 'resetPassword');

    renderWithProviders(
      <MemoryRouter
        initialEntries={['/auth/reset-password?token=valid-test-token']}
      >
        <ResetPasswordPage />
      </MemoryRouter>
    );

    const newPassInput = screen.getByLabelText(/^New Password/i, {
      selector: 'input',
    });
    const confirmInput = screen.getByLabelText(/^Confirm Password/i, {
      selector: 'input',
    });
    const submitBtn = screen.getByRole('button', { name: /Reset Password/i });

    await user.type(newPassInput, 'ValidPassword123!');
    await user.type(confirmInput, 'DifferentPassword456!');
    await user.click(submitBtn);

    await waitFor(() => {
      expect(screen.getByText(/passwords do not match/i)).toBeInTheDocument();
    });

    expect(resetSpy).not.toHaveBeenCalled();
  });
});
