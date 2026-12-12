import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Textarea } from '@/components/ui';
import { isApiError } from '@/services/api';
import {
  assignCollegeAdminSchema,
  type AssignCollegeAdminFormValues,
} from '@/schemas/collegeManagementSchema';
import { useAssignCollegeAdmin } from '@/hooks/useCollegeManagement';
import type {
  AssignCollegeAdminResponse,
  SuperAdminCollegeDetailResponse,
} from '@/types';

interface AssignCollegeAdminModalProps {
  isOpen: boolean;
  college: SuperAdminCollegeDetailResponse;
  onClose: () => void;
  onSuccess: (response: AssignCollegeAdminResponse) => void;
  onReloadRequired: () => void;
}

export const AssignCollegeAdminModal: React.FC<AssignCollegeAdminModalProps> = ({
  isOpen,
  college,
  onClose,
  onSuccess,
  onReloadRequired,
}) => {
  const feedback = useFormFeedback(isOpen);
  const mutation = useAssignCollegeAdmin(college.id);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<AssignCollegeAdminFormValues>({
    resolver: zodResolver(assignCollegeAdminSchema),
    defaultValues: {
      email: '',
      firstName: '',
      lastName: '',
      reason: '',
    },
  });

  useEffect(() => {
    if (isOpen) {
      setServerError(null);
      setIsStaleConflict(false);
      reset({ email: '', firstName: '', lastName: '', reason: '' });
    }
  }, [isOpen, reset]);

  const onSubmit = async (values: AssignCollegeAdminFormValues) => {
    if (mutation.isPending || !feedback.begin()) return;
    setServerError(null);
    setIsStaleConflict(false);

    try {
      const response = requireSavedResponse(await mutation.mutateAsync({
        email: values.email,
        firstName: values.firstName,
        lastName: values.lastName,
        reason: values.reason,
        expectedVersion: college.version,
      }));
      await feedback.saved('Administrator invitation sent');
      onSuccess(response);
      onClose();
    } catch (err) {
      if (!(await feedback.failed(err, 'Unable to send administrator invitation'))) return;
      if (isApiError(err)) {
        if (err.errorCode === 'STALE_COLLEGE_VERSION') {
          setIsStaleConflict(true);
        }
        setServerError(err.message);
      } else {
        setServerError('Failed to assign college administrator.');
      }
    } finally {
      feedback.end();
    }
  };

  return (
    <Modal formFeedback={feedback} isOpen={isOpen} onClose={onClose} title="Assign / Replace College Administrator">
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

        {college.activeAdmin && (
          <Alert variant="info">
            Assigning a new administrator will immediately deactivate{' '}
            <span className="font-semibold">{college.activeAdmin.email}</span> and
            revoke all their active sessions (ADR-05).
          </Alert>
        )}

        <Input
          label="Incoming Admin Email *"
          type="email"
          placeholder="new.admin@college.edu"
          {...register('email')}
          error={errors.email?.message}
        />

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
          <Input
            label="First Name *"
            {...register('firstName')}
            error={errors.firstName?.message}
          />
          <Input
            label="Last Name *"
            {...register('lastName')}
            error={errors.lastName?.message}
          />
        </div>

        <Textarea
          label="Assignment / Succession Reason *"
          placeholder="Reason for assigning or replacing administrator (min 5 chars)..."
          rows={3}
          {...register('reason')}
          error={errors.reason?.message}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={mutation.isPending || feedback.busy || Boolean(feedback.reconciliationMessage)}>
            {mutation.isPending || feedback.busy ? 'Assigning...' : 'Assign & Send Invitation'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
