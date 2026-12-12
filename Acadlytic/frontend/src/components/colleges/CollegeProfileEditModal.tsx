import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal } from '@/components/ui';
import { isApiError } from '@/services/api';
import {
  updateCollegeProfileSchema,
  type UpdateCollegeProfileFormValues,
} from '@/schemas/collegeManagementSchema';
import { useUpdateCollegeProfile } from '@/hooks/useCollegeManagement';
import type { SuperAdminCollegeDetailResponse } from '@/types';

interface CollegeProfileEditModalProps {
  isOpen: boolean;
  college: SuperAdminCollegeDetailResponse;
  onClose: () => void;
  onReloadRequired: () => void;
}

export const CollegeProfileEditModal: React.FC<CollegeProfileEditModalProps> = ({
  isOpen,
  college,
  onClose,
  onReloadRequired,
}) => {
  const feedback = useFormFeedback(isOpen);
  const mutation = useUpdateCollegeProfile(college.id);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<UpdateCollegeProfileFormValues>({
    resolver: zodResolver(updateCollegeProfileSchema),
    defaultValues: {
      name: college.name,
      addressLine1: college.addressLine1 ?? '',
      addressLine2: college.addressLine2 ?? '',
      city: college.city ?? '',
      state: college.state ?? '',
      country: college.country ?? '',
      postalCode: college.postalCode ?? '',
      contactPhone: college.contactPhone ?? '',
      contactEmail: college.contactEmail ?? '',
      websiteUrl: college.websiteUrl ?? '',
      affiliatedUniversityName: college.affiliatedUniversityName ?? '',
      establishedYear: college.establishedYear ?? '',
      accreditationDetails: college.accreditationDetails ?? '',
    },
  });

  useEffect(() => {
    if (isOpen) {
      setServerError(null);
      setIsStaleConflict(false);
      reset({
        name: college.name,
        addressLine1: college.addressLine1 ?? '',
        addressLine2: college.addressLine2 ?? '',
        city: college.city ?? '',
        state: college.state ?? '',
        country: college.country ?? '',
        postalCode: college.postalCode ?? '',
        contactPhone: college.contactPhone ?? '',
        contactEmail: college.contactEmail ?? '',
        websiteUrl: college.websiteUrl ?? '',
        affiliatedUniversityName: college.affiliatedUniversityName ?? '',
        establishedYear: college.establishedYear ?? '',
        accreditationDetails: college.accreditationDetails ?? '',
      });
    }
  }, [isOpen, college, reset]);

  const onSubmit = async (values: UpdateCollegeProfileFormValues) => {
    if (mutation.isPending || !feedback.begin()) return;
    setServerError(null);
    setIsStaleConflict(false);

    try {
      requireSavedResponse(await mutation.mutateAsync({
        name: values.name,
        code: college.code,
        addressLine1: values.addressLine1,
        addressLine2: values.addressLine2 || null,
        city: values.city,
        state: values.state,
        country: values.country,
        postalCode: values.postalCode,
        contactPhone: values.contactPhone || null,
        contactEmail: values.contactEmail || null,
        websiteUrl: values.websiteUrl || null,
        affiliatedUniversityName: values.affiliatedUniversityName || null,
        establishedYear:
          values.establishedYear === '' || values.establishedYear === undefined
            ? null
            : Number(values.establishedYear),
        accreditationDetails: values.accreditationDetails || null,
        version: college.version,
      }));
      await feedback.saved('College profile updated successfully');
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to update college profile'))) return;
      if (isApiError(err)) {
        if (err.errorCode === 'STALE_COLLEGE_VERSION') {
          setIsStaleConflict(true);
        }
        setServerError(err.message);
      } else {
        setServerError('Failed to update college profile.');
      }
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal formFeedback={feedback} isOpen={isOpen} onClose={onClose} title="Edit College Operational Profile">
      <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
        {serverError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{serverError}</p>
              {isStaleConflict && (
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={() => {
                    onReloadRequired();
                    onClose();
                  }}
                >
                  Reload Latest College Details
                </Button>
              )}
            </div>
          </Alert>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="College Name *"
            {...register('name')}
            error={errors.name?.message}
          />
          <Input
            label="College Code (Immutable)"
            value={college.code}
            disabled
            readOnly
          />
        </div>

        <Input
          label="Address Line 1 *"
          {...register('addressLine1')}
          error={errors.addressLine1?.message}
        />

        <Input
          label="Address Line 2"
          {...register('addressLine2')}
          error={errors.addressLine2?.message}
        />

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input label="City *" {...register('city')} error={errors.city?.message} />
          <Input label="State *" {...register('state')} error={errors.state?.message} />
          <Input label="Country *" {...register('country')} error={errors.country?.message} />
          <Input
            label="Postal Code *"
            {...register('postalCode')}
            error={errors.postalCode?.message}
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="Contact Phone"
            {...register('contactPhone')}
            error={errors.contactPhone?.message}
          />
          <Input
            label="Contact Email"
            type="email"
            {...register('contactEmail')}
            error={errors.contactEmail?.message}
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="Website URL"
            {...register('websiteUrl')}
            error={errors.websiteUrl?.message}
          />
          <Input
            label="Established Year"
            type="number"
            {...register('establishedYear')}
            error={errors.establishedYear?.message}
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="Affiliated University"
            {...register('affiliatedUniversityName')}
            error={errors.affiliatedUniversityName?.message}
          />
          <Input
            label="Accreditation Details"
            {...register('accreditationDetails')}
            error={errors.accreditationDetails?.message}
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={mutation.isPending || feedback.busy || Boolean(feedback.reconciliationMessage)}>
            {mutation.isPending || feedback.busy ? 'Saving...' : 'Save Changes'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
