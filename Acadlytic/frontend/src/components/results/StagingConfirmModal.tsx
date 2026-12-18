import React from 'react';
import { Button, Modal } from '@/components/ui';
import type { CandidatePartitionView } from '@/types/results';
import { ResultStatusBadge } from './ResultStatusBadge';

interface StagingConfirmModalProps {
  isOpen: boolean;
  onClose: () => void;
  title: string;
  partitions: CandidatePartitionView[];
  selectedPartitions: string[];
  onTogglePartition: (key: string) => void;
  idempotencyKey: string;
  busy: boolean;
  onConfirm: () => void;
}

export const StagingConfirmModal: React.FC<StagingConfirmModalProps> = ({
  isOpen,
  onClose,
  title,
  partitions,
  selectedPartitions,
  onTogglePartition,
  idempotencyKey,
  busy,
  onConfirm,
}) => {
  const eligibleUnconfirmed = partitions.filter((p) => p.eligible && !p.confirmed);

  return (
    <Modal isOpen={isOpen} onClose={onClose} title={title} size="lg">
      <div className="space-y-4">
        <p className="text-sm text-content-secondary">
          Select eligible unconfirmed partitions to stage. Already confirmed partitions are immutable
          and cannot be selected again. Staging preserves evidence without executing final
          calculations or student promotions.
        </p>

        <div className="max-h-64 overflow-y-auto divide-y divide-line rounded-lg border border-line">
          {partitions.map((p) => {
            const checked = selectedPartitions.includes(p.partitionKey);
            const selectable = p.eligible && !p.confirmed;
            return (
              <label
                key={p.partitionKey}
                className={`flex items-center justify-between gap-3 px-3 py-2.5 text-sm ${
                  selectable ? 'cursor-pointer hover:bg-subtle/50' : 'opacity-70 cursor-not-allowed'
                }`}
              >
                <div className="flex items-center gap-2.5 min-w-0">
                  <input
                    type="checkbox"
                    checked={p.confirmed || checked}
                    disabled={!selectable || busy}
                    onChange={() => selectable && onTogglePartition(p.partitionKey)}
                    className="h-4 w-4 rounded border-line"
                  />
                  <div className="min-w-0">
                    <div className="font-medium text-content-primary truncate">
                      {p.label ?? p.partitionKey}
                    </div>
                    {p.blockingReason && (
                      <div className="text-xs text-rose-600 dark:text-rose-400">
                        {p.blockingReason}
                      </div>
                    )}
                  </div>
                </div>
                <ResultStatusBadge
                  status={p.confirmed ? 'CONFIRMED' : p.eligible ? 'PREVIEWED' : 'BLOCKED'}
                  label={p.confirmed ? 'Confirmed (Locked)' : p.eligible ? 'Eligible' : 'Blocked'}
                />
              </label>
            );
          })}
        </div>

        <div className="rounded-md bg-subtle px-3 py-2 text-xs text-content-secondary font-mono">
          Idempotency Key: {idempotencyKey}
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Button variant="secondary" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button
            variant="primary"
            onClick={onConfirm}
            disabled={busy || (eligibleUnconfirmed.length > 0 && selectedPartitions.length === 0)}
            isLoading={busy}
          >
            Confirm Staging ({selectedPartitions.length})
          </Button>
        </div>
      </div>
    </Modal>
  );
};
