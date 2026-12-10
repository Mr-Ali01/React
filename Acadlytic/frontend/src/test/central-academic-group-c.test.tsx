import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter } from 'react-router-dom';
import { RegisterCollegePage } from '@/pages/auth/RegisterCollegePage';
import { collegeRegistrationService } from '@/services/collegeRegistrationService';
import { ApiError } from '@/services/api';
import type { UniversityResponse } from '@/types/centralAcademic';

vi.mock('@/services/collegeRegistrationService', () => ({
  collegeRegistrationService: {
    listPublicUniversities: vi.fn(),
    registerCollege: vi.fn(),
  },
}));

const osmaniaUniversity: UniversityResponse = {
  id: 1,
  code: 'OU',
  name: 'Osmania University',
  shortName: 'OU',
  location: 'Hyderabad, Telangana',
  universityType: 'STATE',
  status: 'ACTIVE',
  version: 0,
  createdAt: '2026-12-06T00:00:00Z',
  updatedAt: '2026-12-06T00:00:00Z',
};

const jntuhUniversity: UniversityResponse = {
  id: 2,
  code: 'JNTUH',
  name: 'Jawaharlal Nehru Technological University Hyderabad',
  shortName: 'JNTUH',
  location: 'Hyderabad, Telangana',
  universityType: 'STATE',
  status: 'ACTIVE',
  version: 0,
  createdAt: '2026-12-06T00:00:00Z',
  updatedAt: '2026-12-06T00:00:00Z',
};

function renderRegisterPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <RegisterCollegePage />
      </MemoryRouter>
    </QueryClientProvider>
  );
}

async function fillSteps1To3AndSubmit(universityAction: () => Promise<void>) {
  fireEvent.change(screen.getByLabelText(/College Legal Name/i), {
    target: { value: 'Horizon College' },
  });
  fireEvent.change(screen.getByLabelText(/College Code/i), {
    target: { value: 'HORIZON-01' },
  });
  fireEvent.change(screen.getByLabelText(/Contact Phone/i), {
    target: { value: '+919876543210' },
  });

  await universityAction();

  fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));

  fireEvent.change(await screen.findByLabelText(/Address Line 1/i), {
    target: { value: '123 Campus Road' },
  });
  fireEvent.change(screen.getByLabelText(/City/i), { target: { value: 'Hyderabad' } });
  fireEvent.change(screen.getByLabelText(/State/i), { target: { value: 'Telangana' } });
  fireEvent.change(screen.getByLabelText(/Country/i), { target: { value: 'India' } });
  fireEvent.change(screen.getByLabelText(/postal/i), { target: { value: '500001' } });
  fireEvent.click(screen.getByRole('button', { name: /Continue to/i }));

  fireEvent.change(await screen.findByLabelText(/First Name/i), {
    target: { value: 'Sameer' },
  });
  fireEvent.change(screen.getByLabelText(/Last Name/i), { target: { value: 'Ali' } });
  fireEvent.change(screen.getByLabelText(/Email/i), {
    target: { value: 'admin@horizon.edu' },
  });
  fireEvent.change(screen.getByLabelText(/^Password/i), {
    target: { value: 'StrongPass#2026!' },
  });
  fireEvent.change(screen.getByLabelText(/Confirm Password/i), {
    target: { value: 'StrongPass#2026!' },
  });
  fireEvent.click(screen.getByRole('button', { name: /Continue to Review & Submit/i }));

  const submitBtn = await screen.findByRole('button', { name: /Submit Registration/i });
  fireEvent.click(submitBtn);
}

describe('Module 5.6C — Group C Registration & Onboarding Refinement', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(collegeRegistrationService.listPublicUniversities).mockResolvedValue([
      osmaniaUniversity,
      jntuhUniversity,
    ]);
    vi.mocked(collegeRegistrationService.registerCollege).mockResolvedValue({
      collegeId: 101,
      registrationId: 201,
      versionNumber: 1,
      collegeName: 'Horizon College',
      collegeCode: 'HORIZON-01',
      status: 'PENDING',
      adminEmail: 'admin@horizon.edu',
      submittedForReview: false,
      message: 'Registration created',
    });
  });

  it('C1: loads public universities, filters by search, and submits authoritative universityId', async () => {
    renderRegisterPage();

    const combobox = await screen.findByRole('combobox', { name: /Affiliated University/i });
    await waitFor(() => expect(combobox).not.toBeDisabled());
    fireEvent.focus(combobox);
    expect(await screen.findByRole('option', { name: /Osmania University/i })).toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: /Jawaharlal Nehru Technological University Hyderabad/i })
    ).toBeInTheDocument();

    fireEvent.change(combobox, { target: { value: 'JNTUH' } });
    expect(screen.queryByRole('option', { name: /Osmania University/i })).not.toBeInTheDocument();
    expect(
      screen.getByRole('option', { name: /Jawaharlal Nehru Technological University Hyderabad/i })
    ).toBeInTheDocument();

    await fillSteps1To3AndSubmit(async () => {
      fireEvent.click(
        screen.getByRole('option', { name: /Jawaharlal Nehru Technological University Hyderabad/i })
      );
    });

    await waitFor(() => {
      expect(collegeRegistrationService.registerCollege).toHaveBeenCalledWith(
        expect.objectContaining({
          universityId: 2,
          affiliatedUniversityName: 'Jawaharlal Nehru Technological University Hyderabad',
          affiliationRequestNote: null,
        })
      );
    });
  });

  it('C1: shows API error with Retry without auto-selecting fallback, and refreshes on university validation error', async () => {
    vi.mocked(collegeRegistrationService.listPublicUniversities).mockRejectedValueOnce(
      new Error('Network error')
    );

    renderRegisterPage();
    expect(await screen.findByText(/Failed to load active universities/i)).toBeInTheDocument();
    expect(screen.queryByLabelText(/Affiliation Request Note/i)).not.toBeInTheDocument();

    vi.mocked(collegeRegistrationService.listPublicUniversities).mockResolvedValue([
      osmaniaUniversity,
    ]);
    fireEvent.click(screen.getByRole('button', { name: /Retry/i }));

    const combobox = await screen.findByRole('combobox', { name: /Affiliated University/i });
    await waitFor(() => expect(combobox).not.toBeDisabled());

    // Inactive university rejection preserves form data and refreshes university options
    vi.mocked(collegeRegistrationService.registerCollege).mockRejectedValueOnce(
      new ApiError('Selected university is not active.', {
        status: 400,
        errorCode: 'VALIDATION_ERROR',
      })
    );
    await fillSteps1To3AndSubmit(async () => {
      fireEvent.focus(combobox);
      fireEvent.click(await screen.findByRole('option', { name: /Osmania University/i }));
    });

    expect(await screen.findByText(/Selected university is not active/i)).toBeInTheDocument();
    expect(collegeRegistrationService.listPublicUniversities).toHaveBeenCalledTimes(3);
  });

  it('C2: supports Other University fallback with searched-text prefill and clears stale universityId/notes on mode switch', async () => {
    vi.mocked(collegeRegistrationService.listPublicUniversities).mockResolvedValue([]);

    renderRegisterPage();
    const combobox = await screen.findByRole('combobox', { name: /Affiliated University/i });
    await waitFor(() => expect(combobox).not.toBeDisabled());
    fireEvent.focus(combobox);
    fireEvent.change(combobox, { target: { value: 'Custom Regional University' } });
    expect(await screen.findByText(/No matching universities found/i)).toBeInTheDocument();

    // Switch to Other University (Not Listed) and verify prefill
    fireEvent.click(screen.getByRole('option', { name: /Other University \(Not Listed\)/i }));
    expect(
      await screen.findByText(/Super Admin can reconcile the affiliation during or after review/i)
    ).toBeInTheDocument();
    expect(screen.getByLabelText(/Affiliated University Name/i)).toHaveValue(
      'Custom Regional University'
    );

    await fillSteps1To3AndSubmit(async () => {
      fireEvent.change(screen.getByLabelText(/Affiliation Request Note/i), {
        target: { value: 'State Act 2020' },
      });
    });

    await waitFor(() => {
      expect(collegeRegistrationService.registerCollege).toHaveBeenCalledWith(
        expect.objectContaining({
          universityId: null,
          affiliatedUniversityName: 'Custom Regional University',
          affiliationRequestNote: 'State Act 2020',
        })
      );
    });
  });
});
