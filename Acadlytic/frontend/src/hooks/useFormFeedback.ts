import { useEffect, useRef, useState } from 'react';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';

export function requireSavedResponse<T>(value: T): NonNullable<T> {
  if (value == null) {
    const error = new Error('The server returned no saved record.');
    error.name = 'UnconfirmedFormResponseError';
    throw error;
  }
  return value;
}

export function useFormFeedback(isOpen = true) {
  const phase = useRef<'idle' | 'submitting' | 'saved' | 'blocked'>('idle');
  const [busy, setBusy] = useState(false);
  const [reconciliationMessage, setReconciliationMessage] = useState<string | null>(null);

  useEffect(() => {
    if (!isOpen) {
      phase.current = 'idle';
      setBusy(false);
      setReconciliationMessage(null);
    }
  }, [isOpen]);

  return {
    busy,
    reconciliationMessage,
    isLocked: () => phase.current !== 'idle',
    begin() {
      if (phase.current !== 'idle') return false;
      phase.current = 'submitting';
      setBusy(true);
      return true;
    },
    async saved(title: string, text?: string) {
      phase.current = 'saved';
      await notifyForm('success', title, text);
    },
    async failed(error: unknown, title: string, text?: string) {
      const saved = phase.current === 'saved';
      const uncertain = error instanceof TypeError || (error instanceof Error &&
        ['UnconfirmedFormResponseError', 'StudentResponseContractError'].includes(error.name));
      if (saved || uncertain || (isApiError(error) && (!error.status || error.status >= 500))) {
        phase.current = 'blocked';
        const guidance = saved
          ? 'The record was saved. Reload the current record before trying another update.'
          : 'The save could not be verified. Reload the current record before submitting again.';
        const message = !saved && isApiError(error) && error.message
          ? `${guidance} ${error.message}`
          : guidance;
        setReconciliationMessage(message);
        await notifyForm('warning', saved ? 'Saved, but the screen could not update' : 'Check the saved record', message);
        return false;
      }
      await notifyForm('error', title, text ?? (error instanceof Error ? error.message : 'Please review the form and try again.'));
      return true;
    },
    end() {
      if (phase.current !== 'blocked') phase.current = 'idle';
      setBusy(false);
    },
  };
}
