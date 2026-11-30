import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthLayout } from '@/layouts/AuthLayout';
import { BrandLogo } from '@/components/brand/BrandLogo';
import { PasswordInput } from '@/components/ui/PasswordInput';
import { Alert } from '@/components/ui/Alert';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';
import { Button } from '@/components/ui/Button';
import { THEME_STORAGE_KEY, useThemeStore } from '@/stores/themeStore';

describe('AUTH-UI-01 — Shared Public Authentication Foundation', () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.classList.remove('dark');
    useThemeStore.setState({ preference: 'system', resolvedTheme: 'light' });
  });

  it('renders BrandLogo variants with GraduationCap and Acadlytic wordmark', () => {
    const { rerender } = render(<BrandLogo variant="header" />);
    expect(screen.getByText('Acadlytic')).toBeInTheDocument();

    rerender(<BrandLogo variant="panel" />);
    expect(screen.getByText('Acadlytic')).toBeInTheDocument();
    expect(
      screen.getByText('Academic Intelligence Platform')
    ).toBeInTheDocument();

    rerender(<BrandLogo variant="card" />);
    expect(screen.getByText('Acadlytic')).toBeInTheDocument();

    rerender(<BrandLogo variant="compact" />);
    expect(screen.getByText('Acadlytic')).toBeInTheDocument();
  });

  it('renders split-screen AuthLayout with campus illustration, ThemeSwitcher, and customer-friendly footer', () => {
    render(
      <MemoryRouter initialEntries={['/auth/login']}>
        <Routes>
          <Route element={<AuthLayout />}>
            <Route path="/auth/login" element={<div>Login Outlet</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Login Outlet')).toBeInTheDocument();
    expect(
      screen.getByText('Academic Intelligence for Colleges')
    ).toBeInTheDocument();

    const illustration = screen.getByAltText('Institutional campus illustration');
    expect(illustration).toBeInTheDocument();
    expect(illustration.getAttribute('src')).toBeTruthy();

    expect(screen.getByText('Secure account access')).toBeInTheDocument();
    expect(
      screen.queryByText(/Stateful HTTP-only session cookies with CSRF defense/i)
    ).not.toBeInTheDocument();
    expect(screen.getByText('Light')).toBeInTheDocument();
    expect(screen.getByText('Dark')).toBeInTheDocument();
    expect(screen.getByText('System')).toBeInTheDocument();

    // ThemeSwitcher works on public auth layout and persists plain-string acadlytic-theme
    fireEvent.click(screen.getByRole('button', { name: /Dark/i }));
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);
  });

  it('toggles PasswordInput visibility while preserving entered value and accessible labels', () => {
    render(
      <PasswordInput
        label="Password"
        defaultValue="CorrectHorseBatteryStaple!"
        autoComplete="current-password"
        required
      />
    );

    const input = screen.getByLabelText(/^Password/i, {
      selector: 'input',
    }) as HTMLInputElement;
    expect(input.type).toBe('password');
    expect(input.value).toBe('CorrectHorseBatteryStaple!');

    const toggle = screen.getByRole('button', { name: 'Show password' });
    expect(toggle).toHaveAttribute('type', 'button');
    expect(toggle).toHaveAttribute('aria-pressed', 'false');

    fireEvent.click(toggle);
    expect(input.type).toBe('text');
    expect(input.value).toBe('CorrectHorseBatteryStaple!');
    expect(
      screen.getByRole('button', { name: 'Hide password' })
    ).toHaveAttribute('aria-pressed', 'true');

    fireEvent.click(screen.getByRole('button', { name: 'Hide password' }));
    expect(input.type).toBe('password');
  });

  it('renders semantic Alert variants and AuthStatusCard states', () => {
    const { rerender } = render(
      <Alert variant="error" title="Auth Error">
        Invalid credentials
      </Alert>
    );
    expect(screen.getByRole('alert')).toHaveTextContent('Auth Error');
    expect(screen.getByRole('alert')).toHaveTextContent('Invalid credentials');

    rerender(
      <AuthStatusCard
        variant="success"
        title="Action Complete"
        description="Your request succeeded."
        primaryAction={<Button>Continue</Button>}
      />
    );
    expect(screen.getByRole('status')).toHaveTextContent('Action Complete');
    expect(screen.getByRole('button', { name: 'Continue' })).toBeInTheDocument();
  });
});
