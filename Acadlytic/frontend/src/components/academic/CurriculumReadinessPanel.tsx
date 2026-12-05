import React from 'react';
import { CheckCircle2, AlertCircle, Info } from 'lucide-react';
import { Card } from '@/components/ui';
import type { CurriculumDetailResponse } from '@/types/academic';

interface CurriculumReadinessPanelProps {
  curriculum: CurriculumDetailResponse;
}

export const CurriculumReadinessPanel: React.FC<CurriculumReadinessPanelProps> = ({
  curriculum,
}) => {
  const totalAssignments = curriculum.semesters.reduce((sum, s) => sum + s.subjects.length, 0);
  const labAssignments = curriculum.semesters.reduce(
    (sum, s) => sum + s.subjects.filter((sub) => sub.unitType === 'LAB').length,
    0
  );
  const totalElectiveGroups = curriculum.semesters.reduce(
    (sum, s) => sum + s.electiveGroups.length,
    0
  );

  const allSemestersConfigured =
    curriculum.semesters.length === curriculum.durationSemesters &&
    curriculum.semesters.every((s, idx) => s.semesterNumber === idx + 1);
  const everySemesterHasAssignment =
    curriculum.semesters.length > 0 && curriculum.semesters.every((s) => s.subjects.length > 0);
  const electiveBoundsReady = curriculum.semesters.every((s) =>
    s.electiveGroups.every(
      (g) => s.subjects.filter((sub) => sub.electiveGroupId === g.id).length >= g.maxSelectCount
    )
  );

  return (
    <div className="space-y-4">
      <Card title="Publication Checklist" subtitle="Advisory readiness before publishing">
        <ul className="space-y-2 text-xs">
          {[
            {
              ok: allSemestersConfigured,
              label: `All semesters configured (${curriculum.semesters.length}/${curriculum.durationSemesters})`,
            },
            {
              ok: everySemesterHasAssignment,
              label: 'Every semester has at least one assignment',
            },
            {
              ok: electiveBoundsReady,
              label: 'Elective groups satisfy selection option counts',
            },
          ].map((item) => (
            <li key={item.label} className="flex items-start gap-2">
              {item.ok ? (
                <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0 mt-0.5" />
              ) : (
                <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0 mt-0.5" />
              )}
              <span className="text-content-primary">{item.label}</span>
            </li>
          ))}
        </ul>
        <p className="mt-3 text-[11px] text-content-secondary">
          Exact elective credit feasibility is authoritatively validated by the server when publishing.
        </p>
      </Card>

      <Card title="Curriculum Summary">
        <dl className="space-y-2 text-xs">
          <div className="flex justify-between">
            <dt className="text-content-secondary">Semesters</dt>
            <dd className="font-semibold text-content-primary">{curriculum.semesters.length}</dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-content-secondary">Total Assignments</dt>
            <dd className="font-semibold text-content-primary">{totalAssignments}</dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-content-secondary">Lab Assignments</dt>
            <dd className="font-semibold text-content-primary">{labAssignments}</dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-content-secondary">Elective Groups</dt>
            <dd className="font-semibold text-content-primary">{totalElectiveGroups}</dd>
          </div>
          <div className="flex justify-between border-t border-line pt-2">
            <dt className="text-content-secondary">Total Required Credits</dt>
            <dd className="font-bold text-content-primary">
              {curriculum.creditSummary.totalRequiredCredits.toFixed(2)}
            </dd>
          </div>
          <div className="flex justify-between">
            <dt className="text-content-secondary">Available Elective Credits</dt>
            <dd className="font-semibold text-content-primary">
              {curriculum.creditSummary.totalAvailableElectiveCredits.toFixed(2)}
            </dd>
          </div>
        </dl>
      </Card>

      <Card title="Lifecycle Rules">
        <div className="space-y-2 text-xs text-content-secondary">
          <p className="flex items-start gap-1.5">
            <Info className="h-3.5 w-3.5 text-primary shrink-0 mt-0.5" />
            <span>
              <strong className="text-content-primary">Draft:</strong> Add, edit, or remove semesters, subjects, and elective groups freely.
            </span>
          </p>
          <p className="flex items-start gap-1.5">
            <Info className="h-3.5 w-3.5 text-primary shrink-0 mt-0.5" />
            <span>
              <strong className="text-content-primary">Published / Archived:</strong> Read-only historical snapshots. Clone into a new draft for structural changes.
            </span>
          </p>
        </div>
      </Card>
    </div>
  );
};
