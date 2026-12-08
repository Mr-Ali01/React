import React, { useEffect, useMemo, useState } from 'react';
import { CheckCircle2, RefreshCw, ShieldCheck } from 'lucide-react';
import { StatusBadge } from '@/components/dashboard';
import { Alert, Button, ErrorState, Input, LoadingSpinner, Modal, Select } from '@/components/ui';
import {
  getAcademicErrorMessage,
  isAcademicRefreshError,
  useAdoptionMutations,
  useCentralCatalogCourses,
} from '@/hooks/useAcademic';
import type { CourseDetailResponse, CurriculumSummaryResponse } from '@/types/academic';

interface AdoptTemplateModalProps {
  isOpen: boolean;
  onClose: () => void;
  course: CourseDetailResponse;
  onAdopted: (curriculum: CurriculumSummaryResponse) => void;
}

export const AdoptTemplateModal: React.FC<AdoptTemplateModalProps> = ({
  isOpen,
  onClose,
  course,
  onAdopted,
}) => {
  const [selectedTemplateId, setSelectedTemplateId] = useState<string>('');
  const [versionLabel, setVersionLabel] = useState('');
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [committedRefreshPending, setCommittedRefreshPending] =
    useState<CurriculumSummaryResponse | null>(null);

  const {
    data: catalogEntries,
    isLoading,
    isError,
    error,
    refetch,
  } = useCentralCatalogCourses({}, isOpen);
  const { adoptTemplate } = useAdoptionMutations();

  const matchedEntry = useMemo(() => {
    const list = catalogEntries ?? [];
    return (
      list.find((entry) =>
        course.centralCourseId != null
          ? entry.course.id === course.centralCourseId
          : entry.course.adopted && entry.course.code.toUpperCase() === course.code.toUpperCase()
      ) ?? null
    );
  }, [catalogEntries, course.centralCourseId, course.code]);

  const directlyAdoptedTemplateIds = useMemo(
    () =>
      new Set(
        course.curricula
          .filter((c) => c.sourceCentralCurriculumId != null && c.clonedFromCurriculumId == null)
          .map((c) => c.sourceCentralCurriculumId as number)
      ),
    [course.curricula]
  );

  const templates = matchedEntry?.publishedTemplates ?? [];
  const availableTemplates = useMemo(
    () => templates.filter((t) => !directlyAdoptedTemplateIds.has(t.id)),
    [templates, directlyAdoptedTemplateIds]
  );

  useEffect(() => {
    if (!isOpen) {
      setSelectedTemplateId('');
      setVersionLabel('');
      setSubmitError(null);
      setCommittedRefreshPending(null);
    } else if (availableTemplates.length > 0 && !selectedTemplateId) {
      setSelectedTemplateId(String(availableTemplates[0].id));
    }
  }, [isOpen, availableTemplates, selectedTemplateId]);

  const selectedTemplate = useMemo(
    () =>
      availableTemplates.find((t) => String(t.id) === selectedTemplateId) ??
      availableTemplates[0] ??
      null,
    [availableTemplates, selectedTemplateId]
  );

  const handleConfirm = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedTemplate || adoptTemplate.isPending || committedRefreshPending) return;
    setSubmitError(null);
    try {
      const created = await adoptTemplate.mutateAsync({
        courseId: course.id,
        payload: {
          centralCurriculumId: selectedTemplate.id,
          versionLabel: versionLabel.trim() || null,
        },
      });
      onClose();
      onAdopted(created);
    } catch (err) {
      if (isAcademicRefreshError(err)) {
        setCommittedRefreshPending(err.committedResult as CurriculumSummaryResponse);
        return;
      }
      setSubmitError(
        getAcademicErrorMessage(err, 'Failed to adopt central curriculum template.')
      );
    }
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={() => {
        if (!adoptTemplate.isPending) onClose();
      }}
      title="Adopt New Central Curriculum Template"
      description={`Adopt an eligible verified template from the central catalog into ${course.code} — ${course.name}.`}
      size="lg"
    >
      {committedRefreshPending ? (
        <div className="space-y-4">
          <Alert variant="warning">
            <p className="text-xs font-semibold">
              Template &quot;{committedRefreshPending.versionLabel}&quot; was adopted as a new DRAFT
              curriculum, but refreshing the course detail failed. Do not submit a second adoption.
            </p>
          </Alert>
          <div className="flex justify-end">
            <Button
              type="button"
              onClick={() => {
                onClose();
                onAdopted(committedRefreshPending);
              }}
            >
              <RefreshCw className="h-4 w-4 mr-1.5" />
              Open Adopted Curriculum
            </Button>
          </div>
        </div>
      ) : isLoading ? (
        <div className="py-10 flex justify-center">
          <LoadingSpinner text="Loading eligible central templates..." />
        </div>
      ) : isError ? (
        <ErrorState
          message={getAcademicErrorMessage(error, 'Failed to load central templates.')}
          onRetry={() => refetch()}
        />
      ) : !matchedEntry || availableTemplates.length === 0 ? (
        <Alert variant="info">
          {templates.length > 0
            ? `All currently available verified central templates for ${course.code} have already been adopted directly. You can clone an existing curriculum version instead.`
            : `No eligible central curriculum templates are currently available for ${course.code}. Legacy courses without a central link continue to use standard curriculum creation and cloning.`}
        </Alert>
      ) : (
        <form onSubmit={handleConfirm} className="space-y-4">
          {submitError && <Alert variant="error">{submitError}</Alert>}

          <Select
            label="Eligible Verified Central Template *"
            value={String(selectedTemplate?.id ?? '')}
            disabled={adoptTemplate.isPending}
            options={availableTemplates.map((t) => ({
              value: String(t.id),
              label: `${t.versionLabel} (v${t.versionNumber}) · ${t.schemeLabel}${t.academicYearRef ? ` · AY ${t.academicYearRef}` : ''}`,
            }))}
            onChange={(e) => setSelectedTemplateId(e.target.value)}
          />

          {selectedTemplate && (
            <div className="rounded-xl border border-line bg-subtle/40 p-3 text-xs space-y-1.5">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold text-content-primary">
                  {selectedTemplate.versionLabel} (v{selectedTemplate.versionNumber})
                </span>
                <div className="flex items-center gap-1.5">
                  <StatusBadge label={selectedTemplate.verificationStatus} variant="success" />
                  <StatusBadge label={selectedTemplate.status} variant="info" />
                </div>
              </div>
              <div className="text-content-secondary">
                Scheme: {selectedTemplate.schemeLabel} · {selectedTemplate.durationSemesters}{' '}
                Semesters
              </div>
            </div>
          )}

          <Input
            label="Local Version Label (Optional)"
            placeholder="Leave blank to use template label"
            value={versionLabel}
            onChange={(e) => setVersionLabel(e.target.value)}
            maxLength={64}
            disabled={adoptTemplate.isPending}
          />

          <Alert variant="info">
            <div className="text-xs flex items-start gap-2">
              <CheckCircle2 className="h-4 w-4 text-primary shrink-0 mt-0.5" />
              <span>
                Adopting an additional template creates an independent <strong>DRAFT</strong>{' '}
                curriculum version without overwriting or archiving your existing curricula.
              </span>
            </div>
          </Alert>

          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button
              type="button"
              variant="secondary"
              disabled={adoptTemplate.isPending}
              onClick={onClose}
            >
              Cancel
            </Button>
            <Button
              type="submit"
              isLoading={adoptTemplate.isPending}
              disabled={!selectedTemplate || adoptTemplate.isPending}
            >
              <ShieldCheck className="h-4 w-4 mr-1.5" />
              Adopt Template as DRAFT
            </Button>
          </div>
        </form>
      )}
    </Modal>
  );
};
