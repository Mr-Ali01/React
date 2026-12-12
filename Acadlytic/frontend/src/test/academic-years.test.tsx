import Swal from 'sweetalert2';
import { ApiError } from '@/services/api';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent, cleanup, act, within } from '@testing-library/react';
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
    expect(dateInputs[1]).toBeDisabled();
    fireEvent.change(dateInputs[0], { target: { value: '2027-06-01' } });
    expect(dateInputs[1]).toBeEnabled();
    fireEvent.change(dateInputs[1], { target: { value: '2027-05-01' } });

    const submitBtn = screen.getAllByRole('button', { name: /create academic year/i }).pop()!;
    expect(dateInputs[1]).toHaveAttribute('min', '2028-06-01');
    fireEvent.submit(submitBtn.closest('form')!);
    await waitFor(() => {
      expect(screen.getByText(/End date must be on or after start date/i)).toBeInTheDocument();
    });
    expect(academicYearService.create).not.toHaveBeenCalled();

    fireEvent.change(dateInputs[1], { target: { value: '2028-05-31' } });
    expect(screen.getByText(/at least one calendar year/i)).toBeInTheDocument();
    fireEvent.submit(submitBtn.closest('form')!);
    expect(academicYearService.create).not.toHaveBeenCalled();
    fireEvent.change(dateInputs[1], { target: { value: '2028-06-01' } });
    fireEvent.click(submitBtn);
    await waitFor(() => {
      expect(academicYearService.create).toHaveBeenCalledWith({
        code: 'AY-2027-28',
        name: 'Academic Year 2027-28',
        startDate: '2027-06-01',
        endDate: '2028-06-01',
        setAsCurrent: false,
      });
    });
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'Academic year created successfully',
    }));
  });

  it('closes Academic Year details after a name-only edit preserves legacy dates', async () => {
    vi.mocked(academicYearService.getById).mockResolvedValue(ay2025);
    vi.mocked(academicYearService.update).mockResolvedValue({ ...ay2025, name: 'Updated term' });
    renderPage();
    fireEvent.click((await screen.findAllByRole('button', { name: /^view$/i }))[0]);
    const dialog = await screen.findByRole('dialog');
    const name = await screen.findByDisplayValue(ay2025.name);
    fireEvent.change(name, { target: { value: 'Updated term' } });
    const end = within(dialog).getByLabelText(/End Date/i) as HTMLInputElement;
    expect(end.validity.rangeUnderflow).toBe(false);
    fireEvent.click(screen.getByRole('button', { name: /save changes/i }));
    await waitFor(() => expect(dialog).not.toBeInTheDocument());
    expect(academicYearService.update).toHaveBeenCalledWith(
      expect.any(Number), expect.objectContaining({
        name: 'Updated term', startDate: ay2025.startDate, endDate: ay2025.endDate,
      })
    );
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'Academic year updated successfully',
    }));
  });

  it('uses the leap fallback and reevaluates the selected end when the start changes', async () => {
    vi.mocked(academicYearService.create).mockResolvedValue(ay2025);
    renderPage();
    fireEvent.click(await screen.findByRole('button', { name: /create academic year/i }));
    const dialog = within(screen.getByRole('dialog'));
    const start = dialog.getByLabelText(/Start Date/i);
    const end = dialog.getByLabelText(/End Date/i);
    fireEvent.change(dialog.getByPlaceholderText(/AY-2026-27/i), { target: { value: 'LEAP-TEST' } });
    fireEvent.change(dialog.getByPlaceholderText(/Academic Year 2026/i), { target: { value: 'Leap term' } });
    fireEvent.change(start, { target: { value: '2028-02-29' } });
    expect(end).toHaveAttribute('min', '2029-02-28');
    fireEvent.change(end, { target: { value: '2029-02-27' } });
    const submit = dialog.getByRole('button', { name: /create academic year/i });
    fireEvent.submit(submit.closest('form')!);
    expect(academicYearService.create).not.toHaveBeenCalled();
    fireEvent.change(end, { target: { value: '2029-02-28' } });
    fireEvent.change(start, { target: { value: '2028-03-01' } });
    expect(end).toHaveValue('2029-02-28');
    expect(dialog.getByText(/2029-03-01 or later/i)).toBeInTheDocument();
    fireEvent.change(start, { target: { value: '2028-02-28' } });
    expect(end).toHaveValue('2029-02-28');
    expect(dialog.queryByText(/at least one calendar year/i)).not.toBeInTheDocument();
    fireEvent.change(start, { target: { value: '2028-02-29' } });
    fireEvent.click(submit);
    await waitFor(() => expect(academicYearService.create).toHaveBeenCalledWith(expect.objectContaining({
      startDate: '2028-02-29', endDate: '2029-02-28',
    })));
  });

  it('activates the minimum on legacy date modification and permits restoring the saved dates', async () => {
    vi.mocked(academicYearService.getById).mockResolvedValue(ay2025);
    vi.mocked(academicYearService.update).mockResolvedValue(ay2025);
    renderPage();
    fireEvent.click((await screen.findAllByRole('button', { name: /^view$/i }))[0]);
    const end = await screen.findByDisplayValue(ay2025.endDate);
    const start = screen.getByLabelText(/Start Date/i);
    const submit = screen.getByRole('button', { name: /save changes/i });
    fireEvent.change(end, { target: { value: '2026-05-30' } });
    expect(end).toHaveAttribute('min', '2026-06-01');
    fireEvent.submit(submit.closest('form')!);
    expect(academicYearService.update).not.toHaveBeenCalled();
    fireEvent.change(start, { target: { value: '2025-06-02' } });
    expect(screen.getByText(/2026-06-02 or later/i)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: /restore saved dates/i }));
    expect(start).toHaveValue(ay2025.startDate);
    expect(end).toHaveValue(ay2025.endDate);
    expect(end).not.toHaveAttribute('aria-invalid', 'true');
    expect(screen.getByText(/the saved range can stay as-is/i)).toBeInTheDocument();
    fireEvent.change(end, { target: { value: '2026-06-01' } });
    fireEvent.click(submit);
    await waitFor(() => expect(academicYearService.update).toHaveBeenCalledWith(
      expect.any(Number), expect.objectContaining({ endDate: '2026-06-01' })
    ));
  });

  it('retains values after API rejection and locks an accepted save until acknowledgement', async () => {
    vi.mocked(academicYearService.getById).mockResolvedValue(ay2025);
    vi.mocked(academicYearService.update)
      .mockRejectedValueOnce(new ApiError('Code is already in use.', { status: 409 }))
      .mockResolvedValueOnce(ay2025);
    renderPage();
    fireEvent.click((await screen.findAllByRole('button', { name: /^view$/i }))[0]);
    const name = await screen.findByDisplayValue(ay2025.name);
    fireEvent.change(name, { target: { value: 'Retained name' } });
    fireEvent.click(screen.getByRole('button', { name: /save changes/i }));
    expect(await screen.findByText('Code is already in use.')).toBeInTheDocument();
    expect(name).toHaveValue('Retained name');
    expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ icon: 'error' }));
    let acknowledge = () => {};
    vi.mocked(Swal.fire).mockImplementationOnce(() => new Promise((resolve) => {
      acknowledge = () => resolve({ isConfirmed: true, isDenied: false, isDismissed: false });
    }));
    const submit = screen.getByRole('button', { name: /save changes/i });
    const form = submit.closest('form')!;
    fireEvent.click(submit);
    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ icon: 'success' })));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(submit).toBeDisabled();
    fireEvent.submit(form);
    await act(async () => acknowledge());
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(academicYearService.update).toHaveBeenCalledTimes(2);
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
