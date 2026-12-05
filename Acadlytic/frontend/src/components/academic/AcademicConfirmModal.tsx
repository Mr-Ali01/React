import React, { useEffect, useState } from 'react';
import { Alert, Button, Modal } from '@/components/ui';
import {
  getAcademicErrorMessage,
  isCurriculumRefreshError,
  isStaleVersionConflict,
} from '@/hooks/useAcademic';

interface AcademicConfirmModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  description: string;
  confirmLabel: string;
  confirmVariant?: 'primary' | 'danger' | 'secondary';
  capturedVersion: number;
  latestVersion: number;
  onConfirm: (capturedVersion: number) => Promise<unknown>;
  onRefreshAuthoritative?: () => Promise<unknown>;
  isPending: boolean;
}

export const AcademicConfirmModal: React.FC<AcademicConfirmModalProps> = ({
  isOpen,
  onClose,
  title,
  description,
  confirmLabel,
  confirmVariant = 'primary',
  capturedVersion,
  latestVersion,
  onConfirm,
  onRefreshAuthoritative,
  isPending,
}) => {
  const [lockedVersion, setLockedVersion] = useState(capturedVersion);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [isStale, setIsStale] = useState(false);

  useEffect(() => {
    if (isOpen) {
      setLockedVersion(capturedVersion);
      setPendingReconcile(false);
      setError(null);
      setIsStale(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen]);

  useEffect(() => {
    if (isOpen && pendingReconcile) {
      setLockedVersion(latestVersion);
      setPendingReconcile(false);
      setIsStale(false);
      setError(`Latest revision (v${latestVersion}) loaded. Confirm again to proceed.`);
    }
  }, [isOpen, pendingReconcile, latestVersion]);

  const handleRefresh = async () => {
    if (onRefreshAuthoritative) {
      await onRefreshAuthoritative();
    }
    setPendingReconcile(true);
  };

  const handleConfirm = async () => {
    setError(null);
    setIsStale(false);
    try {
      await onConfirm(lockedVersion);
      onClose();
    } catch (err) {
      if (isCurriculumRefreshError(err)) {
        onClose();
        return;
      }
      if (isStaleVersionConflict(err)) {
        setIsStale(true);
        if (onRefreshAuthoritative) {
          await onRefreshAuthoritative();
        }
      }
      setError(getAcademicErrorMessage(err, 'Action failed.'));
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={title}
      description={description}
      size="sm"
    >
      <div className="space-y-4">
        {error && (
          <Alert variant={isStale ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{error}</p>
              {isStale && (
                <Button type="button" size="sm" variant="secondary" onClick={handleRefresh}>
                  Use Latest Revision (v{latestVersion})
                </Button>
              )}
            </div>
          </Alert>
        )}

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button
            type="button"
            variant={confirmVariant}
            onClick={handleConfirm}
            isLoading={isPending}
            disabled={isStale}
          >
            {confirmLabel}
          </Button>
        </div>
      </div>
    </Modal>
  );
};
