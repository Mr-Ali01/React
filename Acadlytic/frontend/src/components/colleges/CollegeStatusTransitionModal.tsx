import React, { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Modal, Select, Textarea } from '@/components/ui';
import { isApiError } from '@/services/api';
import {
  updateCollegeStatusSchema,
  type UpdateCollegeStatusFormValues,
} from '@/schemas/collegeManagementSchema';
import { useUpdateCollegeStatus } from '@/hooks/useCollegeManagement';
import type { CollegeStatus, SuperAdminCollegeDetailResponse } from '@/types';

interface CollegeStatusTransitionModalProps {
  isOpen: boolean;
  college: SuperAdminCollegeDetailResponse;
  onClose: () => void;
  onReloadRequired: () => void;
}

const STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'Active',
  SUSPENDED: 'Suspended',
  INACTIVE: 'Inactive',
  PENDING_VERIFICATION: 'Pending Verification',
};

export function getAllowedTargetStatuses(
  currentStatus: CollegeStatus
): CollegeStatus[] {
  switch (currentStatus) {
    case 'ACTIVE':
      return ['SUSPENDED', 'INACTIVE'];
    case 'SUSPENDED':
      return ['ACTIVE', 'INACTIVE'];
    case 'INACTIVE':
      return ['ACTIVE'];
    default:
      return [];
  }
}

export const CollegeStatusTransitionModal: React.FC<
  CollegeStatusTransitionModalProps
> = ({ isOpen, college, onClose, onReloadRequired }) => {
  const allowedTargets = getAllowedTargetStatuses(college.status);
  const mutation = useUpdateCollegeStatus(college.id);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const {
    register,
    handleSubmit,
    watch,
    reset,
    formState: { errors },
  } = useForm<UpdateCollegeStatusFormValues>({
    resolver: zodResolver(updateCollegeStatusSchema),
    defaultValues: {
      targetStatus: (allowedTargets[0] ?? 'ACTIVE') as 'ACTIVE' | 'SUSPENDED' | 'INACTIVE',
      reason: '',
    },
  });

  useEffect(() => {
    if (isOpen) {
      setServerError(null);
      setIsStaleConflict(false);
      reset({
        targetStatus: (allowedTargets[0] ?? 'ACTIVE') as 'ACTIVE' | 'SUSPENDED' | 'INACTIVE',
        reason: '',
      });
    }
  }, [isOpen, college.status, reset]);

  const selectedTarget = watch('targetStatus');

  const onSubmit = async (values: UpdateCollegeStatusFormValues) => {
    if (mutation.isPending) return;
    setServerError(null);
    setIsStaleConflict(false);

    try {
      await mutation.mutateAsync({
        targetStatus: values.targetStatus,
        reason: values.reason,
        expectedVersion: college.version,
      });
      onClose();
    } catch (err) {
      if (isApiError(err)) {
        if (err.errorCode === 'STALE_COLLEGE_VERSION') {
          setIsStaleConflict(true);
        }
        setServerError(err.message);
      } else {
        setServerError('Failed to update college status.');
      }
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} title="Update College Operational Status">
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

        <div className="text-sm text-content-secondary flex items-center gap-2">
          <span>Current Status:</span>
          <span className="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold bg-subtle border border-line text-content-primary">
            {STATUS_LABELS[college.status] || college.status.replace(/_/g, ' ')}
          </span>
        </div>

        <Select
          label="Target Operational Status *"
          {...register('targetStatus')}
          error={errors.targetStatus?.message}
          options={allowedTargets.map((s) => ({
            value: s,
            label: STATUS_LABELS[s] || s,
          }))}
        />

        {(selectedTarget === 'SUSPENDED' || selectedTarget === 'INACTIVE') && (
          <Alert variant="warning">
            Transitioning to {selectedTarget} will immediately revoke all active
            user sessions for this college (ADR-10) and block logins until
            reactivated.
          </Alert>
        )}

        <Textarea
          label="Reason *"
          placeholder="Provide administrative reason for this status transition..."
          rows={3}
          {...register('reason')}
          error={errors.reason?.message}
        />

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={mutation.isPending || allowedTargets.length === 0}>
            {mutation.isPending ? 'Updating...' : 'Confirm Status Change'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
