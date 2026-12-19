import React from 'react';
import { Alert } from '@/components/ui';

const TONE_MAP: Record<string, string> = {
  CONFIRMED: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  COMPLETED: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  PROCESSED: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  READY_FOR_PROCESSING: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  SEALED: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  PARTIALLY_CONFIRMED: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  PARTIAL: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  STALE: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  REVIEW_REQUIRED: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  RESOLVED: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  ACCEPTABLE: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  PROVISIONAL: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  FINAL: 'bg-emerald-500/15 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
  SUPERSEDED: 'bg-slate-500/15 text-slate-600 dark:text-slate-400 border-slate-500/30',
  CANCELLED: 'bg-rose-500/15 text-rose-700 dark:text-rose-300 border-rose-500/30',
  DISCREPANCY_REVIEW_REQUIRED: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  IN_PROGRESS: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  IDEMPOTENT_REPLAY: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  DEFERRED: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  PREVIEWED: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  INSPECTED: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  DRAFT: 'bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30',
  UPLOADED: 'bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30',
  PENDING: 'bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30',
  BLOCKED: 'bg-rose-500/15 text-rose-700 dark:text-rose-300 border-rose-500/30',
  NOT_READY: 'bg-rose-500/15 text-rose-700 dark:text-rose-300 border-rose-500/30',
  FAILED: 'bg-rose-500/15 text-rose-700 dark:text-rose-300 border-rose-500/30',
  STAGING_BLOCKER: 'bg-rose-500/15 text-rose-700 dark:text-rose-300 border-rose-500/30',
  PHASE_08_BLOCKER: 'bg-orange-500/15 text-orange-700 dark:text-orange-300 border-orange-500/30',
  WARNING: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  SKIPPED: 'bg-slate-500/15 text-slate-600 dark:text-slate-400 border-slate-500/30',
  DISCARDED: 'bg-slate-500/15 text-slate-500 dark:text-slate-400 border-slate-500/30',
  INFO: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  INHERITED: 'bg-sky-500/15 text-sky-700 dark:text-sky-300 border-sky-500/30',
  CUSTOM: 'bg-indigo-500/15 text-indigo-700 dark:text-indigo-300 border-indigo-500/30',
  RETAINED: 'bg-amber-500/15 text-amber-700 dark:text-amber-300 border-amber-500/30',
  HISTORICAL: 'bg-purple-500/15 text-purple-700 dark:text-purple-300 border-purple-500/30',
};

export const ResultStatusBadge: React.FC<{ status: string; label?: string }> = ({
  status,
  label,
}) => {
  const cls =
    TONE_MAP[status] ??
    'bg-slate-500/15 text-slate-700 dark:text-slate-300 border-slate-500/30';
  return (
    <span
      className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-medium ${cls}`}
    >
      {label ?? status.replace(/_/g, ' ')}
    </span>
  );
};

export const FeatureUnavailableState: React.FC<{ title?: string; detail?: string }> = ({
  title = 'Result Management Not Enabled',
  detail = 'Result staging and configuration endpoints are disabled on the current database baseline (V17). Academic and Student Management remain fully operational.',
}) => (
  <Alert variant="warning" title={title}>
    <p className="text-sm">{detail}</p>
  </Alert>
);
