import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { academicYearService } from '@/services/academicYearService';
import { AcademicYearsPage } from '@/pages/academic/AcademicYearsPage';
import {
  COLLEGE_ADMIN_APPROVED_NAV_GROUPS,
  SUPER_ADMIN_NAV_GROUPS,
} from '@/config/navigation';
import type { CurrentUser } from '@/types';
import type { AcademicYearResponse } from '@/types/academicYears';

vi.mock('@/services/academicYearService', () => ({
  academicYearService: {
    getSummary: vi.fn(),
    list: vi.fn(),
    getById: vi.fn(),
    create: vi.fn(),
    update: vi.fn(),
    setCurrent: vi.fn(),
    close: vi.fn(),
  },
}));

const collegeAdmin: CurrentUser = {
  id: 21,
  email: 'admin@college.test',
  firstName: 'College',
  lastName: 'Admin',
  role: 'COLLEGE_ADMIN',
  collegeId: 7,
  status: 'ACTIVE',
  collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE',
  emailVerified: true,
  managementUnlocked: true,
};

function renderPage() {
  const qc = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={qc}>
      <MemoryRouter>
        <AcademicYearsPage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

const ay2026: AcademicYearResponse = {
  id: 1,
  collegeId: 7,
  code: 'AY-2026-27',
  name: 'Academic Year 2026-27',
  startDate: '2026-06-01',
  endDate: '2027-05-31',
  current: true,
  status: 'ACTIVE',
  hasOperationalReferences: true,
  closedAt: null,
  version: 2,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

const ay2025: AcademicYearResponse = {
  id: 2,
  collegeId: 7,
  code: 'AY-2025-26',
  name: 'Academic Year 2025-26',
  startDate: '2025-06-01',
  endDate: '2026-05-31',
  current: false,
  status: 'ACTIVE',
  hasOperationalReferences: false,
  closedAt: null,
  version: 1,
  createdAt: '2025-01-01T00:00:00Z',
  updatedAt: '2025-01-01T00:00:00Z',
};

describe('AcademicYearsPage (Module 6.1)', () => {
  beforeEach(() => {
    cleanup();
    vi.clearAllMocks();
    useAuthStore.setState({ user: collegeAdmin, isAuthenticated: true });
    vi.mocked(academicYearService.getSummary).mockResolvedValue({
      totalCount: 2,
      activeCount: 2,
      closedCount: 0,
      currentAcademicYearId: 1,
      currentAcademicYearCode: 'AY-2026-27',
      currentAcademicYearName: 'Academic Year 2026-27',
    });
    vi.mocked(academicYearService.list).mockResolvedValue({
      content: [ay2026, ay2025],
      page: 0,
      size: 10,
      totalElements: 2,
      totalPages: 1,
      last: true,
    });
  });

  it('renders summary cards and view-only listing actions', async () => {
    renderPage();
    await waitFor(() => {
      expect(screen.getAllByText('AY-2026-27').length).toBeGreaterThanOrEqual(1);
    });
    expect(screen.getByText('Total Academic Years')).toBeInTheDocument();
    expect(screen.getByText('Active Years')).toBeInTheDocument();
    expect(screen.getByText('Current Academic Year')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /view/i })).toHaveLength(2);
  });

  it('validates create form dates and submits valid academic year', async () => {
    vi.mocked(academicYearService.create).mockResolvedValue(ay2025);
    renderPage();
    await waitFor(() => expect(screen.getByText('AY-2025-26')).toBeInTheDocument());

    fireEvent.click(screen.getByRole('button', { name: /create academic year/i }));
    fireEvent.change(screen.getByPlaceholderText(/AY-2026-27/i), { target: { value: 'AY-2027-28' } });
    fireEvent.change(screen.getByPlaceholderText(/Academic Year 2026/i), {
      target: { value: 'Academic Year 2027-28' },
    });

    const dateInputs = document.querySelectorAll('input[type="date"]');
    fireEvent.change(dateInputs[0], { target: { value: '2027-06-01' } });
    fireEvent.change(dateInputs[1], { target: { value: '2027-05-01' } });

    const submitBtn = screen.getAllByRole('button', { name: /create academic year/i }).pop()!;
    fireEvent.click(submitBtn);
    await waitFor(() => {
      expect(screen.getByText(/End date must be on or after start date/i)).toBeInTheDocument();
    });
    expect(academicYearService.create).not.toHaveBeenCalled();

    fireEvent.change(dateInputs[1], { target: { value: '2028-05-31' } });
    fireEvent.click(submitBtn);
    await waitFor(() => {
      expect(academicYearService.create).toHaveBeenCalledWith({
        code: 'AY-2027-28',
        name: 'Academic Year 2027-28',
        startDate: '2027-06-01',
        endDate: '2028-05-31',
        setAsCurrent: false,
      });
    });
  });

  it('opens details panel via View and supports Set as Current and Close confirmation', async () => {
    vi.mocked(academicYearService.getById).mockResolvedValue(ay2025);
    vi.mocked(academicYearService.setCurrent).mockResolvedValue({ ...ay2025, current: true, version: 2 });
    vi.mocked(academicYearService.close).mockResolvedValue({ ...ay2025, status: 'CLOSED', version: 2 });

    renderPage();
    await waitFor(() => expect(screen.getByText('AY-2025-26')).toBeInTheDocument());

    const viewButtons = screen.getAllByRole('button', { name: /view/i });
    fireEvent.click(viewButtons[1]);

    await waitFor(() => {
      expect(screen.getByText(/Academic Year — AY-2025-26/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /set as current/i }));
    await waitFor(() => {
      expect(academicYearService.setCurrent).toHaveBeenCalledWith(2, { expectedVersion: 1 });
    });

    fireEvent.click(screen.getByRole('button', { name: /close academic year/i }));
    fireEvent.click(screen.getByRole('button', { name: /confirm close/i }));
    await waitFor(() => {
      expect(academicYearService.close).toHaveBeenCalledWith(2, { expectedVersion: 1 });
    });
  });

  it('registers Academic Years in College navigation only and not Super Admin navigation', () => {
    const collegeChildren = COLLEGE_ADMIN_APPROVED_NAV_GROUPS.flatMap((g) => g.items).flatMap(
      (i) => i.children ?? []
    );
    expect(collegeChildren.some((c) => c.to === '/college/academic/academic-years' && c.available)).toBe(true);

    const saAll = SUPER_ADMIN_NAV_GROUPS.flatMap((g) => g.items).flatMap((i) => [
      i,
      ...(i.children ?? []),
    ]);
    expect(saAll.some((i) => i.to?.includes('academic-years'))).toBe(false);
  });
});
