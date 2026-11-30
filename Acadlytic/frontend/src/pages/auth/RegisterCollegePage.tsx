import React from 'react';
import { RegistrationForm } from '@/components/registration/RegistrationForm';
import { RegistrationSuccessView } from '@/components/registration/RegistrationSuccessView';
import { CollegeRegistrationResponse } from '@/types';

export const RegisterCollegePage: React.FC = () => {
  const [successData, setSuccessData] =
    React.useState<CollegeRegistrationResponse | null>(null);

  if (successData) {
    return <RegistrationSuccessView registration={successData} />;
  }

  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h2 className="text-xl sm:text-2xl font-bold text-content-primary tracking-tight">
          College Registration
        </h2>
        <p className="text-sm text-content-secondary">
          Register your institution in 4 simple steps. It takes just a few
          minutes.
        </p>
      </div>

      <RegistrationForm onSuccess={(data) => setSuccessData(data)} />
    </div>
  );
};
