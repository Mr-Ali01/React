import React from 'react';
import { optionalDecimalTextSchema } from '@/schemas/results';

interface DecimalTextInputProps {
  id?: string;
  label?: string;
  value: string;
  onChange: (next: string) => void;
  disabled?: boolean;
  placeholder?: string;
  ariaLabel?: string;
}

/**
 * Preserves exact decimal strings without JavaScript Number/float conversion.
 */
export const DecimalTextInput: React.FC<DecimalTextInputProps> = ({
  id,
  label,
  value,
  onChange,
  disabled = false,
  placeholder = 'e.g. 85.50',
  ariaLabel,
}) => {
  const parsed = optionalDecimalTextSchema.safeParse(value);
  const errorMsg = parsed.success ? null : parsed.error.issues[0]?.message;

  return (
    <div className="space-y-1">
      {label && (
        <label htmlFor={id} className="block text-xs font-medium text-content-secondary">
          {label}
        </label>
      )}
      <input
        id={id}
        type="text"
        inputMode="decimal"
        value={value}
        disabled={disabled}
        placeholder={placeholder}
        aria-label={ariaLabel ?? label}
        onChange={(e) => onChange(e.target.value)}
        className={`w-full rounded-lg border px-3 py-1.5 text-sm font-mono bg-surface text-content-primary focus:outline-none focus:ring-2 ${
          errorMsg
            ? 'border-rose-500 focus:ring-rose-500/30'
            : 'border-line focus:ring-primary/30'
        } disabled:opacity-60`}
      />
      {errorMsg && <p className="text-xs text-rose-600 dark:text-rose-400">{errorMsg}</p>}
    </div>
  );
};
