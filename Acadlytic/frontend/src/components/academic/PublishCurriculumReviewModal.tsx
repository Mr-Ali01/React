import React, { useEffect, useState } from 'react';
import { CheckCircle2, AlertCircle } from 'lucide-react';
import { Alert, Button, Modal } from '@/components/ui';
import { getAcademicErrorMessage, isStaleVersionConflict } from '@/hooks/useAcademic';
import type { CurriculumDetailResponse } from '@/types/academic';

interface PublishCurriculumReviewModalProps {
  isOpen: boolean;
  onClose: () => void;
  curriculum: CurriculumDetailResponse;
  onConfirmPublish: (capturedCurriculumVersion: number) => Promise<unknown>;
  onRefreshAuthoritative: () => Promise<unknown>;
  isPending: boolean;
}

export const PublishCurriculumReviewModal: React.FC<PublishCurriculumReviewModalProps> = ({
  isOpen,
  onClose,
  curriculum,
  onConfirmPublish,
  onRefreshAuthoritative,
  isPending,
}) => {
  const [capturedVersion, setCapturedVersion] = useState(curriculum.version);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [serverError, setServerError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  useEffect(() => {
    if (isOpen) {
      setCapturedVersion(curriculum.version);
      setPendingReconcile(false);
      setServerError(null);
      setIsStaleConflict(false);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen]);

  const versionDrifted = isOpen && curriculum.version !== capturedVersion;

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

  useEffect(() => {
    if (isOpen && pendingReconcile) {
      setCapturedVersion(curriculum.version);
      setPendingReconcile(false);
      setServerError(null);
      setIsStaleConflict(false);
    }
  }, [isOpen, pendingReconcile, curriculum.version]);

  const handleRefreshReview = async () => {
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const handlePublish = async () => {
    if (versionDrifted) {
      setIsStaleConflict(true);
      setServerError('Curriculum changed while this review dialog was open. Refresh and re-review.');
      return;
    }
    setServerError(null);
    setIsStaleConflict(false);
    try {
      await onConfirmPublish(capturedVersion);
      onClose();
    } catch (err) {
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        await onRefreshAuthoritative();
      }
      setServerError(getAcademicErrorMessage(err, 'Curriculum publication failed.'));
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title="Publish Curriculum"
      description="Review the curriculum configuration before publishing. Final server validation will run again when you confirm."
      size="lg"
    >
      <div className="space-y-4">
        {(serverError || versionDrifted) && (
          <Alert variant={isStaleConflict || versionDrifted ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>
                {versionDrifted
                  ? `Curriculum changed from v${capturedVersion} to v${curriculum.version} while open.`
                  : serverError}
              </p>
              {(isStaleConflict || versionDrifted) && (
                <Button type="button" size="sm" variant="secondary" onClick={handleRefreshReview}>
                  Refresh & Re-Review (v{curriculum.version})
                </Button>
              )}
            </div>
          </Alert>
        )}

        <div className="rounded-lg border border-line bg-subtle/40 p-3 space-y-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-content-secondary">
            Curriculum Overview
          </p>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div>
              <span className="text-content-secondary block">Course</span>
              <span className="font-semibold text-content-primary">{curriculum.snapshotCourseName}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Version</span>
              <span className="font-semibold text-content-primary">
                {curriculum.versionLabel} (v{curriculum.versionNumber})
              </span>
            </div>
            <div>
              <span className="text-content-secondary block">Degree</span>
              <span className="font-semibold text-content-primary">{curriculum.snapshotDegreeType}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Duration</span>
              <span className="font-semibold text-content-primary">
                {curriculum.durationSemesters} Semesters
              </span>
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-line bg-subtle/40 p-3 space-y-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-content-secondary">
            Configuration Summary
          </p>
          <div className="grid grid-cols-2 sm:grid-cols-5 gap-3 text-xs">
            <div>
              <span className="text-content-secondary block">Semesters</span>
              <span className="text-base font-bold text-content-primary">{curriculum.semesters.length}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Assignments</span>
              <span className="text-base font-bold text-content-primary">{totalAssignments}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Lab Units</span>
              <span className="text-base font-bold text-content-primary">{labAssignments}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Elective Groups</span>
              <span className="text-base font-bold text-content-primary">{totalElectiveGroups}</span>
            </div>
            <div>
              <span className="text-content-secondary block">Required Credits</span>
              <span className="text-base font-bold text-content-primary">
                {curriculum.creditSummary.totalRequiredCredits.toFixed(2)}
              </span>
            </div>
          </div>
        </div>

        <div className="rounded-lg border border-line bg-surface p-3 space-y-2">
          <p className="text-xs font-semibold uppercase tracking-wide text-content-secondary">
            Advisory Publication Readiness
          </p>
          <ul className="space-y-1.5 text-xs">
            {[
              { ok: allSemestersConfigured, label: `All semesters configured (${curriculum.semesters.length}/${curriculum.durationSemesters})` },
              { ok: everySemesterHasAssignment, label: 'Each semester has at least one assignment' },
              { ok: electiveBoundsReady, label: 'Elective groups have sufficient options for selection counts (exact credit feasibility verified by server)' },
            ].map((item) => (
              <li key={item.label} className="flex items-center gap-2">
                {item.ok ? (
                  <CheckCircle2 className="h-4 w-4 text-emerald-600 dark:text-emerald-400 shrink-0" />
                ) : (
                  <AlertCircle className="h-4 w-4 text-amber-600 dark:text-amber-400 shrink-0" />
                )}
                <span className="text-content-primary">{item.label}</span>
              </li>
            ))}
          </ul>
          <p className="text-[11px] text-content-secondary pt-1">
            Marks are optional and may remain blank where not required.
          </p>
        </div>

        <Alert variant="warning">
          After publishing, this curriculum becomes read-only for structural edits. Future structural revisions will require cloning into a new draft version.
        </Alert>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button
            type="button"
            onClick={handlePublish}
            isLoading={isPending}
            disabled={isStaleConflict || versionDrifted}
          >
            Publish Curriculum
          </Button>
        </div>
      </div>
    </Modal>
  );
};
