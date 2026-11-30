import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Sidebar } from '@/components/navigation/Sidebar';
import { Header } from '@/components/navigation/Header';
import { ThemeSwitcher } from '@/components/navigation/ThemeSwitcher';
import { KpiCard, UnavailableState } from '@/components/dashboard';
import { useAuthStore } from '@/stores/authStore';
import { useAppStore } from '@/stores/appStore';
import {
  THEME_STORAGE_KEY,
  parseThemePreference,
  useThemeStore,
} from '@/stores/themeStore';
import type { CurrentUser } from '@/types';

const superAdminUser: CurrentUser = {
  id: 1,
  email: 'super@acadlytic.edu',
  firstName: 'Super',
  lastName: 'Admin',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  managementUnlocked: true,
};

const approvedCollegeAdmin: CurrentUser = {
  id: 2,
  email: 'admin@college.edu',
  firstName: 'College',
  lastName: 'Admin',
  role: 'COLLEGE_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  collegeId: 10,
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  managementUnlocked: true,
};

const restrictedCollegeAdmin: CurrentUser = {
  ...approvedCollegeAdmin,
  collegeApprovalStatus: 'PENDING',
  collegeStatus: 'PENDING_VERIFICATION',
  managementUnlocked: false,
};

function renderWithRouter(ui: React.ReactElement, initialEntries = ['/']) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={initialEntries}>{ui}</MemoryRouter>
    </QueryClientProvider>
  );
}

describe('UI-01 — Shared SaaS Dashboard Foundation', () => {
  beforeEach(() => {
    window.localStorage.clear();
    document.documentElement.classList.remove('dark');
    useAppStore.setState({ sidebarOpen: false, sidebarCollapsed: false });
    useAuthStore.setState({
      user: null,
      isAuthenticated: false,
      isLoading: false,
      isInitialized: true,
    });
    useThemeStore.setState({ preference: 'system', resolvedTheme: 'light' });
  });

  it('persists plain-string theme preferences and falls back to system for invalid/inaccessible storage', () => {
    expect(parseThemePreference('invalid-json-or-value')).toBe('system');
    expect(parseThemePreference(null)).toBe('system');

    useThemeStore.getState().setPreference('dark');
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);

    useThemeStore.getState().setPreference('light');
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('light');
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    const getItemSpy = vi
      .spyOn(Storage.prototype, 'getItem')
      .mockImplementation(() => {
        throw new Error('Storage blocked');
      });
    const cleanup = useThemeStore.getState().initTheme();
    expect(useThemeStore.getState().preference).toBe('system');
    cleanup();
    getItemSpy.mockRestore();
  });

  it('responds to system matchMedia changes and cleans up listener', () => {
    const listeners: Array<() => void> = [];
    const removeSpy = vi.fn();
    const matchMediaMock = vi.fn().mockImplementation(() => ({
      matches: false,
      addEventListener: (_event: string, cb: () => void) => {
        listeners.push(cb);
      },
      removeEventListener: removeSpy,
    }));
    vi.stubGlobal('matchMedia', matchMediaMock);

    const cleanup = useThemeStore.getState().initTheme();
    expect(useThemeStore.getState().resolvedTheme).toBe('light');

    matchMediaMock.mockImplementation(() => ({
      matches: true,
      addEventListener: vi.fn(),
      removeEventListener: removeSpy,
    }));
    listeners.forEach((fn) => fn());
    expect(useThemeStore.getState().resolvedTheme).toBe('dark');

    cleanup();
    expect(removeSpy).toHaveBeenCalled();
    vi.unstubAllGlobals();
  });

  it('switches theme via ThemeSwitcher buttons', () => {
    renderWithRouter(<ThemeSwitcher />);
    fireEvent.click(screen.getByRole('button', { name: /Dark theme/i }));
    expect(useThemeStore.getState().preference).toBe('dark');
    expect(document.documentElement.classList.contains('dark')).toBe(true);
  });

  it('renders SUPER_ADMIN navigation without obsolete dev UI and highlights Approval Queue on nested review routes', () => {
    useAuthStore.setState({ user: superAdminUser, isAuthenticated: true });
    renderWithRouter(<Sidebar />, ['/admin/colleges/reviews/42']);

    const approvalLink = screen.getByRole('link', { name: /Approval Queue/i });
    const directoryLink = screen.getByRole('link', { name: /College Directory/i });

    expect(approvalLink.className).toContain('bg-nav-active');
    expect(directoryLink.className).not.toContain('bg-nav-active');
    expect(screen.queryByText(/Home Overview/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/MVP Boundaries/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/Acadlytic Foundation/i)).not.toBeInTheDocument();
  });

  it('restricts pre-approval COLLEGE_OWNER navigation to onboarding and security', () => {
    useAuthStore.setState({ user: { ...restrictedCollegeAdmin, role: 'COLLEGE_OWNER' }, isAuthenticated: true });
    renderWithRouter(<Sidebar />, ['/onboarding-status']);

    expect(screen.getByRole('link', { name: /Approval Status/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Account Security/i })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /College Profile/i })).not.toBeInTheDocument();
  });

  it('supports desktop sidebar collapse, mobile drawer toggle, and AccountDropdown menu', () => {
    useAuthStore.setState({ user: superAdminUser, isAuthenticated: true });
    renderWithRouter(
      <>
        <Header />
        <Sidebar />
      </>
    );

    expect(screen.queryByText(/MVP v1\.0/i)).not.toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Acadlytic/i }).querySelector('.bg-btn-primary')
    ).toBeInTheDocument();

    const collapseBtn = screen.getByRole('button', { name: /Collapse Sidebar/i });
    fireEvent.click(collapseBtn);
    expect(useAppStore.getState().sidebarCollapsed).toBe(true);
    expect(screen.getByLabelText(/Primary Sidebar/i).className).toContain('md:w-[72px]');

    const mobileToggle = screen.getByRole('button', { name: /Toggle Navigation Sidebar/i });
    fireEvent.click(mobileToggle);
    expect(useAppStore.getState().sidebarOpen).toBe(true);

    fireEvent.click(screen.getByRole('button', { name: /Super Admin/i }));
    expect(screen.getByRole('menuitem', { name: /My Profile/i })).toHaveAttribute('href', '/admin/profile');
    expect(screen.getByRole('menuitem', { name: /Change Password/i })).toHaveAttribute('href', '/settings/change-password');
    expect(screen.getByRole('menuitem', { name: /Logout/i })).toBeInTheDocument();
  });

  it('renders reusable dashboard KpiCard and UnavailableState without dummy zero metrics', () => {
    renderWithRouter(
      <>
        <KpiCard label="Total Students" value={null} unavailableText="Unavailable" />
        <UnavailableState title="Analytics" phaseLabel="Phase 12" />
      </>
    );

    expect(screen.getByText('Total Students')).toBeInTheDocument();
    expect(screen.getByText('Unavailable')).toBeInTheDocument();
    expect(screen.getByText('Phase 12')).toBeInTheDocument();
  });
});
