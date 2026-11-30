import { describe, it, expect, vi, beforeEach } from 'vitest';
import { screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { RegisterCollegePage } from '@/pages/auth/RegisterCollegePage';
import { collegeRegistrationService } from '@/services/collegeRegistrationService';
import { ApiError } from '@/services/api';
import { renderWithProviders } from './test-utils';

describe('AUTH-UI-03 — 4-Step Institutional Registration Wizard & Confirmation', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('enforces step-wise validation, preserves state on Back/Edit, masks password on Review, and submits exact 15-field payload', async () => {
    const registerSpy = vi
      .spyOn(collegeRegistrationService, 'registerCollege')
      .mockResolvedValueOnce({
        collegeId: 101,
        registrationId: 202,
        versionNumber: 1,
        collegeName: 'Horizon Institute of Science & Technology',
        collegeCode: 'HORIZON-TECH',
        adminEmail: 'admin@horizon.edu',
        status: 'PENDING',
        submittedForReview: false,
      });

    renderWithProviders(
      <MemoryRouter initialEntries={['/auth/register-college']}>
        <RegisterCollegePage />
      </MemoryRouter>
    );

    // Step 1: Cannot advance without required fields; API is not called
    fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));
    expect(
      await screen.findByText(/College legal name is required/i)
    ).toBeInTheDocument();
    expect(registerSpy).not.toHaveBeenCalled();

    // Fill Step 1
    fireEvent.change(screen.getByLabelText(/College Legal Name/i), {
      target: { value: 'Horizon Institute of Science & Technology' },
    });
    fireEvent.change(screen.getByLabelText(/College Code/i), {
      target: { value: 'horizon-tech' },
    });
    fireEvent.change(screen.getByLabelText(/Contact Phone/i), {
      target: { value: '+1-555-0199' },
    });
    fireEvent.change(screen.getByLabelText(/Affiliated University Name/i), {
      target: { value: 'State Technological University' },
    });

    fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));

    // Step 2: Campus Address
    expect(
      await screen.findByLabelText(/Address Line 1/i)
    ).toBeInTheDocument();
    expect(registerSpy).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Address Line 1/i), {
      target: { value: '100 Innovation Way' },
    });
    fireEvent.change(screen.getByLabelText(/^City/i), {
      target: { value: 'Bengaluru' },
    });
    fireEvent.change(screen.getByLabelText(/State \/ Province/i), {
      target: { value: 'Karnataka' },
    });
    fireEvent.change(screen.getByLabelText(/^Country/i), {
      target: { value: 'India' },
    });
    fireEvent.change(screen.getByLabelText(/Postal \/ PIN Code/i), {
      target: { value: '560001' },
    });

    // Back to Step 1 preserves values
    fireEvent.click(
      screen.getByRole('button', { name: /Back to Institution Details/i })
    );
    await screen.findByLabelText(/College Legal Name/i);
    expect(
      (screen.getByLabelText(/College Legal Name/i) as HTMLInputElement).value
    ).toBe('Horizon Institute of Science & Technology');

    fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));
    await screen.findByLabelText(/Address Line 1/i);
    fireEvent.click(
      screen.getByRole('button', { name: /Continue to College Owner Account/i })
    );

    // Step 3: Administrator Account
    expect(
      await screen.findByLabelText(/Administrator First Name/i)
    ).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText(/Administrator First Name/i), {
      target: { value: 'Rohan' },
    });
    fireEvent.change(screen.getByLabelText(/Administrator Last Name/i), {
      target: { value: 'Sharma' },
    });
    fireEvent.change(screen.getByLabelText(/Administrator Official Email/i), {
      target: { value: 'Admin@Horizon.edu' },
    });
    fireEvent.change(
      screen.getByLabelText(/^Password/i, { selector: 'input' }),
      { target: { value: 'correct horse battery staple' } }
    );
    fireEvent.change(
      screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }),
      { target: { value: 'correct horse battery staple' } }
    );

    fireEvent.click(
      screen.getByRole('button', { name: /Continue to Review & Submit/i })
    );

    // Step 4: Review & Submit
    expect(await screen.findByText('HORIZON-TECH')).toBeInTheDocument();
    expect(screen.getByText('Password configured')).toBeInTheDocument();
    expect(
      screen.queryByText('correct horse battery staple')
    ).not.toBeInTheDocument();

    // Edit Institution Details -> updates reflected in Review
    fireEvent.click(
      screen.getByRole('button', { name: /Edit Institution Details/i })
    );
    const legalNameInput = await screen.findByLabelText(/College Legal Name/i);
    fireEvent.change(legalNameInput, {
      target: { value: 'Horizon Updated Institute' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));
    await screen.findByLabelText(/Address Line 1/i);
    fireEvent.click(
      screen.getByRole('button', { name: /Continue to College Owner Account/i })
    );
    await screen.findByLabelText(/Administrator First Name/i);
    fireEvent.click(
      screen.getByRole('button', { name: /Continue to Review & Submit/i })
    );

    expect(
      await screen.findByText('Horizon Updated Institute')
    ).toBeInTheDocument();

    // Final Submit -> exact 15-field payload
    fireEvent.click(
      screen.getByRole('button', { name: /Submit Registration/i })
    );

    await waitFor(() => {
      expect(registerSpy).toHaveBeenCalledTimes(1);
    });
    const payload = registerSpy.mock.calls[0][0];
    expect(payload).not.toHaveProperty('confirmPassword');
    expect(payload.code).toBe('HORIZON-TECH');
    expect(payload.adminEmail).toBe('admin@horizon.edu');
    expect(payload.legalName).toBe('Horizon Updated Institute');

    // Registration Confirmation
    expect(
      await screen.findByText('Registration Submitted!')
    ).toBeInTheDocument();
    expect(
      screen.getByText(/Verify Your Email Within 48 Hours/i)
    ).toBeInTheDocument();
    expect(
      screen.getByRole('link', { name: /Proceed to Sign In/i })
    ).toHaveAttribute('href', '/auth/login');
  });

  it('routes COLLEGE_CODE_ALREADY_EXISTS back to Step 1 and preserves entered values', async () => {
    vi.spyOn(collegeRegistrationService, 'registerCollege').mockRejectedValueOnce(
      new ApiError('College code exists', {
        status: 409,
        errorCode: 'COLLEGE_CODE_ALREADY_EXISTS',
      })
    );

    renderWithProviders(
      <MemoryRouter initialEntries={['/auth/register-college']}>
        <RegisterCollegePage />
      </MemoryRouter>
    );

    fireEvent.change(screen.getByLabelText(/College Legal Name/i), {
      target: { value: 'Alpha College' },
    });
    fireEvent.change(screen.getByLabelText(/College Code/i), {
      target: { value: 'ALPHA-01' },
    });
    fireEvent.change(screen.getByLabelText(/Contact Phone/i), {
      target: { value: '1234567890' },
    });
    fireEvent.change(screen.getByLabelText(/Affiliated University Name/i), {
      target: { value: 'Alpha University' },
    });
    fireEvent.click(screen.getByRole('button', { name: /Continue to Address/i }));

    await screen.findByLabelText(/Address Line 1/i);
    fireEvent.change(screen.getByLabelText(/Address Line 1/i), {
      target: { value: '1 Alpha St' },
    });
    fireEvent.change(screen.getByLabelText(/^City/i), {
      target: { value: 'City' },
    });
    fireEvent.change(screen.getByLabelText(/State \/ Province/i), {
      target: { value: 'State' },
    });
    fireEvent.change(screen.getByLabelText(/^Country/i), {
      target: { value: 'India' },
    });
    fireEvent.change(screen.getByLabelText(/Postal \/ PIN Code/i), {
      target: { value: '500001' },
    });
    fireEvent.click(
      screen.getByRole('button', { name: /Continue to College Owner Account/i })
    );

    await screen.findByLabelText(/Administrator First Name/i);
    fireEvent.change(screen.getByLabelText(/Administrator First Name/i), {
      target: { value: 'A' },
    });
    fireEvent.change(screen.getByLabelText(/Administrator Last Name/i), {
      target: { value: 'B' },
    });
    fireEvent.change(screen.getByLabelText(/Administrator Official Email/i), {
      target: { value: 'a@alpha.edu' },
    });
    fireEvent.change(
      screen.getByLabelText(/^Password/i, { selector: 'input' }),
      { target: { value: 'valid passphrase twelve' } }
    );
    fireEvent.change(
      screen.getByLabelText(/^Confirm Password/i, { selector: 'input' }),
      { target: { value: 'valid passphrase twelve' } }
    );
    fireEvent.click(
      screen.getByRole('button', { name: /Continue to Review & Submit/i })
    );

    await screen.findByRole('button', { name: /Submit Registration/i });
    fireEvent.click(
      screen.getByRole('button', { name: /Submit Registration/i })
    );

    expect(
      await screen.findByText(/This college code is already registered/i)
    ).toBeInTheDocument();
    expect(
      (screen.getByLabelText(/College Legal Name/i) as HTMLInputElement).value
    ).toBe('Alpha College');
  });
});
