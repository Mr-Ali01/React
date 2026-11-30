import React from 'react';
import { LucideIcon, Pencil } from 'lucide-react';
import { Button } from '@/components/ui/Button';

export interface ReviewItem {
  label: string;
  value: string;
  isMono?: boolean;
}

interface RegistrationReviewSectionProps {
  title: string;
  icon: LucideIcon;
  items: ReviewItem[];
  onEdit: () => void;
  editLabel?: string;
}

export const RegistrationReviewSection: React.FC<
  RegistrationReviewSectionProps
> = ({ title, icon: Icon, items, onEdit, editLabel = 'Edit' }) => {
  return (
    <section className="rounded-xl border border-line bg-subtle/40 p-4 space-y-3">
      <div className="flex items-center justify-between gap-2 pb-2 border-b border-line/70">
        <div className="flex items-center gap-2.5 min-w-0">
          <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-nav-active text-nav-active-text">
            <Icon className="h-4 w-4" aria-hidden="true" />
          </div>
          <h3 className="text-sm font-semibold text-content-primary truncate">
            {title}
          </h3>
        </div>
        <Button
          type="button"
          variant="outline"
          size="sm"
          onClick={onEdit}
          className="gap-1.5 shrink-0"
          aria-label={`Edit ${title}`}
        >
          <Pencil className="h-3 w-3" aria-hidden="true" />
          {editLabel}
        </Button>
      </div>

      <dl className="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-2.5 text-xs">
        {items.map((item) => (
          <div key={item.label} className="min-w-0">
            <dt className="text-content-secondary font-medium">{item.label}</dt>
            <dd
              className={`mt-0.5 text-content-primary break-words ${
                item.isMono ? 'font-mono font-semibold' : 'font-medium'
              }`}
            >
              {item.value}
            </dd>
          </div>
        ))}
      </dl>
    </section>
  );
};
