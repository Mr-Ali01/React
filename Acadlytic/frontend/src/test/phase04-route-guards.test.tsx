import { describe, it, expect, beforeEach } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from '@/routes/guards/ProtectedRoute';
import { RoleGuard } from '@/routes/guards/RoleGuard';
import { CollegeApprovalGuard } from '@/routes/guards/CollegeApprovalGuard';
import { useAuthStore } from '@/stores/authStore';
import type { CurrentUser } from '@/types';

function renderProtectedRoutes(initialPath: string) {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <Routes>
        <Route path="/auth/login" element={<div>Login Page</div>} />
        <Route path="/unauthorized" element={<div>Unauthorized Page</div>} />
        <Route path="/onboarding-status" element={<div>Onboarding Status Page</div>} />

        <Route path="/admin" element={<ProtectedRoute />}>
          <Route element={<RoleGuard allowedRoles={['SUPER_ADMIN']} />}>
            <Route path="colleges" element={<div>Super Admin Colleges</div>} />
            <Route path="colleges/:collegeId" element={<div>Super Admin College Detail</div>} />
          </Route>
        </Route>

        <Route path="/college" element={<ProtectedRoute />}>
          <Route element={<RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']} />}>
            <Route element={<CollegeApprovalGuard />}>
              <Route path="profile" element={<div>College Profile Page</div>} />
            </Route>
          </Route>
        </Route>
      </Routes>
    </MemoryRouter>
  );
}

const baseCollegeAdmin: CurrentUser = {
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

const baseSuperAdmin: CurrentUser = {
  id: 1,
  email: 'super@acadlytic.edu',
  firstName: 'Super',
  lastName: 'Admin',
  role: 'SUPER_ADMIN',
  status: 'ACTIVE',
  emailVerified: true,
  managementUnlocked: true,
};

describe('Module 4.7 — Phase 04 Route Guard Verification', () => {
  beforeEach(() => {
    useAuthStore.setState({
      user: null,
      isAuthenticated: false,
      isLoading: false,
      isInitialized: true,
    });
  });

  it('redirects unauthenticated users from /admin/colleges and /college/profile to /auth/login', () => {
    renderProtectedRoutes('/admin/colleges');
    expect(screen.getByText('Login Page')).toBeInTheDocument();

    renderProtectedRoutes('/college/profile');
    expect(screen.getAllByText('Login Page').length).toBeGreaterThanOrEqual(1);
  });

  it('blocks COLLEGE_ADMIN from /admin/colleges and /admin/colleges/10 with /unauthorized', () => {
    useAuthStore.setState({
      user: baseCollegeAdmin,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });

    renderProtectedRoutes('/admin/colleges');
    expect(screen.getByText('Unauthorized Page')).toBeInTheDocument();

    renderProtectedRoutes('/admin/colleges/10');
    expect(screen.getAllByText('Unauthorized Page').length).toBeGreaterThanOrEqual(1);
  });

  it('blocks SUPER_ADMIN from /college/profile with /unauthorized', () => {
    useAuthStore.setState({
      user: baseSuperAdmin,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });

    renderProtectedRoutes('/college/profile');
    expect(screen.getByText('Unauthorized Page')).toBeInTheDocument();
  });

  it('redirects non-active or non-approved COLLEGE_OWNER from /college/profile to /onboarding-status', () => {
    useAuthStore.setState({
      user: { ...baseCollegeAdmin, role: 'COLLEGE_OWNER', collegeStatus: 'SUSPENDED', managementUnlocked: false },
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });

    renderProtectedRoutes('/college/profile');
    expect(screen.getByText('Onboarding Status Page')).toBeInTheDocument();
  });

  it('allows approved & active COLLEGE_ADMIN to access /college/profile', () => {
    useAuthStore.setState({
      user: baseCollegeAdmin,
      isAuthenticated: true,
      isLoading: false,
      isInitialized: true,
    });

    renderProtectedRoutes('/college/profile');
    expect(screen.getByText('College Profile Page')).toBeInTheDocument();
  });
});
