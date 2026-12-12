import { useState } from 'react';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, useNavigate } from 'react-router-dom';
import Swal from 'sweetalert2';
import { CourseFormModal } from '@/components/academic/CourseFormModal';
import { UniversityFormModal } from '@/components/central-academic/UniversityFormModal';
import { Sidebar } from '@/components/navigation/Sidebar';
import { requireSavedResponse } from '@/hooks/useFormFeedback';
import { ApiError } from '@/services/api';
import { useAuthStore } from '@/stores/authStore';
import { useAppStore } from '@/stores/appStore';
import type { CurrentUser } from '@/types';

vi.mock('@/hooks/useCentralAcademic', () => ({
  usePendingSubjectRequestCount: () => ({ data: 0 }),
}));

const owner: CurrentUser = {
  id: 11, email: 'owner@example.com', firstName: 'College', lastName: 'Owner',
  role: 'COLLEGE_OWNER', collegeId: 7, status: 'ACTIVE', collegeApprovalStatus: 'APPROVED',
  collegeStatus: 'ACTIVE', emailVerified: true, managementUnlocked: true,
};

beforeEach(() => {
  vi.clearAllMocks();
  useAuthStore.setState({ user: owner, isAuthenticated: true });
  useAppStore.setState({ sidebarCollapsed: false });
});

function UniversityForm({ save }: { save: () => Promise<void> }) {
  const [open, setOpen] = useState(false);
  return <>
    <button onClick={() => setOpen(true)}>Open University Form</button>
    <UniversityFormModal isOpen={open} onClose={() => setOpen(false)} onSubmit={save} isSubmitting={false} />
  </>;
}

describe('form completion feedback', () => {
  it('keeps University create locked through acknowledgement and restores trigger focus', async () => {
    let acknowledge: () => void = () => {};
    vi.mocked(Swal.fire).mockImplementationOnce(() => new Promise((resolve) => {
      acknowledge = () => resolve({ isConfirmed: true, isDenied: false, isDismissed: false });
    }));
    const save = vi.fn(async () => {});
    render(<UniversityForm save={save} />);
    const trigger = screen.getByRole('button', { name: 'Open University Form' });
    trigger.focus();
    fireEvent.click(trigger);
    const dialog = screen.getByRole('dialog');
    fireEvent.change(within(dialog).getByLabelText(/University Code/i), { target: { value: 'UTEST' } });
    fireEvent.change(within(dialog).getByLabelText(/University Legal Name/i), { target: { value: 'University Test' } });
    const form = dialog.querySelector('form')!;
    fireEvent.submit(form);
    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
      icon: 'success', titleText: 'University created successfully', keydownListenerCapture: true,
    })));
    expect(dialog).toBeInTheDocument();
    expect(within(dialog).getByRole('button', { name: 'Close modal' })).toBeDisabled();
    fireEvent.keyDown(window, { key: 'Escape' });
    fireEvent.submit(form);
    expect(save).toHaveBeenCalledOnce();
    await act(async () => acknowledge());
    await waitFor(() => expect(dialog).not.toBeInTheDocument());
    expect(trigger).toHaveFocus();
    expect(Swal.fire).toHaveBeenCalledOnce();
  });

  it.each([
    ['API rejection', new ApiError('Course code is already in use.', { status: 409 }), 'error', false],
    ['unverified success', null, 'warning', true],
  ] as const)('keeps the Course form intact after %s', async (_label, error, icon, blocked) => {
    const onClose = vi.fn();
    const save = vi.fn(async () => {
      if (error) throw error;
      requireSavedResponse(undefined);
    });
    render(<CourseFormModal isOpen course={null} onClose={onClose}
      onSubmitCreate={save} onSubmitUpdate={vi.fn()} isPending={false} />);
    fireEvent.change(screen.getByLabelText(/Course Code/i), { target: { value: 'TEST' } });
    fireEvent.change(screen.getByLabelText(/Course Name/i), { target: { value: 'Fictional Course' } });
    fireEvent.click(screen.getByRole('button', { name: 'Create Course' }));
    await waitFor(() => expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({ icon })));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(screen.getByLabelText(/Course Name/i)).toHaveValue('Fictional Course');
    expect(onClose).not.toHaveBeenCalled();
    if (blocked) {
      expect(await screen.findByText(/save could not be verified/i)).toBeInTheDocument();
      expect(screen.getByRole('button', { name: 'Create Course' })).toBeDisabled();
    } else {
      expect(await screen.findByText('Course code is already in use.')).toBeInTheDocument();
      expect(screen.getByRole('button', { name: 'Create Course' })).toBeEnabled();
    }
    expect(Swal.fire).toHaveBeenCalledOnce();
  });

  it('completes a University edit when success notification rendering fails', async () => {
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {});
    const save = vi.fn(async () => {});
    const close = vi.fn();
    vi.mocked(Swal.fire).mockRejectedValueOnce(new Error('Unavailable popup'));
    try {
      render(<UniversityFormModal isOpen onClose={close} onSubmit={save} isSubmitting={false}
        initialUniversity={{
          id: 1, code: 'UTEST', name: 'University Test', shortName: null, location: null,
          universityType: 'STATE', status: 'ACTIVE', version: 1, createdAt: '', updatedAt: '',
        }} />);
      expect(screen.getByLabelText(/University Code/i)).toBeDisabled();
      fireEvent.change(screen.getByLabelText(/University Legal Name/i), { target: { value: 'Updated University' } });
      fireEvent.click(screen.getByRole('button', { name: 'Save Changes' }));
      await waitFor(() => expect(close).toHaveBeenCalledOnce());
      expect(save).toHaveBeenCalledOnce();
      expect(Swal.fire).toHaveBeenCalledOnce();
      expect(Swal.fire).toHaveBeenCalledWith(expect.objectContaining({
        icon: 'success', titleText: 'University updated successfully',
      }));
    } finally {
      consoleError.mockRestore();
    }
  });
});

function HistoryButtons() {
  const navigate = useNavigate();
  return <>
    <button onClick={() => navigate(-1)}>Back in history</button>
    <button onClick={() => navigate(1)}>Forward in history</button>
  </>;
}

function expectStudentLink(label: string) {
  const labels = ['Student Directory', 'Register Student', 'Bulk Import', 'Semester Promotion', 'Lifecycle Management'];
  expect(labels.filter((name) => screen.getByRole('link', { name }).getAttribute('aria-current') === 'page'))
    .toEqual([label]);
}

describe('Sidebar route ownership', () => {
  it.each([
    ['/college/students', 'Student Directory'],
    ['/college/students/501', 'Student Directory'],
    ['/college/students/register', 'Register Student'],
    ['/college/students/register?studentId=501', 'Register Student'],
    ['/college/students/register?studentId=501&draftEnrollmentId=601', 'Register Student'],
    ['/college/students/import', 'Bulk Import'],
    ['/college/students/promotion', 'Semester Promotion'],
    ['/college/students/lifecycle', 'Lifecycle Management'],
  ])('assigns one current child on direct entry to %s', (route, label) => {
    render(<MemoryRouter initialEntries={[route]}><Sidebar /></MemoryRouter>);
    expectStudentLink(label);
  });

  it('follows back and forward history within the Students module', () => {
    render(<MemoryRouter initialEntries={['/college/students/501', '/college/students/register?studentId=501']}>
      <Sidebar /><HistoryButtons />
    </MemoryRouter>);
    expectStudentLink('Register Student');
    fireEvent.click(screen.getByRole('button', { name: 'Back in history' }));
    expectStudentLink('Student Directory');
    fireEvent.click(screen.getByRole('button', { name: 'Forward in history' }));
    expectStudentLink('Register Student');
  });

  it('retains active non-Student College and Super Admin navigation', () => {
    const college = render(<MemoryRouter initialEntries={['/college/academic/academic-years']}>
      <Sidebar />
    </MemoryRouter>);
    fireEvent.click(screen.getByRole('button', { name: 'Academic Structure' }));
    expect(screen.getByRole('link', { name: 'Academic Years' })).toHaveAttribute('aria-current', 'page');
    college.unmount();
    useAuthStore.setState({ user: { ...owner, role: 'SUPER_ADMIN', collegeId: null } });
    render(<MemoryRouter initialEntries={['/admin/central-catalog/courses']}>
      <Sidebar />
    </MemoryRouter>);
    expect(screen.getByRole('link', { name: 'Courses' })).toHaveAttribute('aria-current', 'page');
  });
});
