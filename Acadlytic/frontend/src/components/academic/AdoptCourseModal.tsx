import React, { useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  ArrowLeft,
  ArrowRight,
  Building2,
  CheckCircle2,
  Clock,
  ExternalLink,
  GraduationCap,
  Lock,
  RefreshCw,
  Search,
  ShieldCheck,
} from 'lucide-react';
import { EmptyState, StatusBadge } from '@/components/dashboard';
import { Alert, Button, ErrorState, Input, LoadingSpinner, Modal, Select } from '@/components/ui';
import { isApiError } from '@/services/api';
import {
  getAcademicErrorMessage,
  isAcademicRefreshError,
  useAdoptionMutations,
  useCentralCatalogCourses,
  useCentralCurriculumPreview,
} from '@/hooks/useAcademic';
import { useOwnCollegeProfile } from '@/hooks/useCollegeProfile';
import type {
  CentralCatalogDiscoveryResponse,
  CourseDegreeType,
  CourseDetailResponse,
  CourseSummaryResponse,
} from '@/types/academic';
import type { CentralCurriculumSummaryResponse } from '@/types/centralAcademic';

interface AdoptCourseModalProps {
  isOpen: boolean;
  onClose: () => void;
  existingCourses?: CourseSummaryResponse[];
  onAdopted: (course: CourseDetailResponse) => void;
  onManageExisting?: (courseId: number) => void;
}

const DEGREE_FILTER_OPTIONS = [
  { value: '', label: 'All Degree Levels' },
  { value: 'UG', label: 'Undergraduate (UG)' },
  { value: 'PG', label: 'Postgraduate (PG)' },
  { value: 'DIPLOMA', label: 'Diploma' },
  { value: 'CERTIFICATE', label: 'Certificate' },
];

const DEGREE_LABELS: Record<CourseDegreeType, string> = {
  UG: 'Undergraduate',
  PG: 'Postgraduate',
  DIPLOMA: 'Diploma',
  CERTIFICATE: 'Certificate',
};

function formatDuration(semesters: number): string {
  if (semesters % 2 === 0 && semesters >= 2) {
    const years = semesters / 2;
    return `${semesters} Semesters (${years} ${years === 1 ? 'Year' : 'Years'})`;
  }
  return `${semesters} ${semesters === 1 ? 'Semester' : 'Semesters'}`;
}

export const AdoptCourseModal: React.FC<AdoptCourseModalProps> = ({
  isOpen,
  onClose,
  existingCourses = [],
  onAdopted,
  onManageExisting,
}) => {
  const [step, setStep] = useState<'select' | 'preview'>('select');
  const [search, setSearch] = useState('');
  const [degreeType, setDegreeType] = useState<CourseDegreeType | ''>('');
  const [courseFamily, setCourseFamily] = useState('');
  const [selectedEntry, setSelectedEntry] = useState<CentralCatalogDiscoveryResponse | null>(null);
  const [selectedTemplateId, setSelectedTemplateId] = useState<number | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [committedRefreshPending, setCommittedRefreshPending] =
    useState<CourseDetailResponse | null>(null);

  const { data: collegeProfile } = useOwnCollegeProfile();
  const {
    data: catalogEntries,
    isLoading,
    isError,
    error,
    refetch,
  } = useCentralCatalogCourses({ search, degreeType, courseFamily }, isOpen);
  const { adoptCourse } = useAdoptionMutations();

  useEffect(() => {
    if (!isOpen) {
      setStep('select');
      setSearch('');
      setDegreeType('');
      setCourseFamily('');
      setSelectedEntry(null);
      setSelectedTemplateId(null);
      setSubmitError(null);
      setCommittedRefreshPending(null);
    }
  }, [isOpen]);

  const isUnreconciledError =
    isError &&
    isApiError(error) &&
    (error.errorCode === 'COLLEGE_UNIVERSITY_NOT_RECONCILED' ||
      error.errorCode === 'AFFILIATION_RECONCILIATION_REQUIRED');

  const entries = catalogEntries ?? [];
  const allAdopted =
    entries.length > 0 && entries.every((item) => Boolean(item.course.adopted));

  const selectedTemplate: CentralCurriculumSummaryResponse | null = useMemo(() => {
    if (!selectedEntry) return null;
    const list = selectedEntry.publishedTemplates ?? [];
    if (selectedTemplateId) {
      return list.find((t) => t.id === selectedTemplateId) ?? list[0] ?? null;
    }
    return list[0] ?? null;
  }, [selectedEntry, selectedTemplateId]);

  const {
    data: curriculumPreview,
    isLoading: previewLoading,
    isError: previewIsError,
    error: previewError,
    refetch: refetchPreview,
  } = useCentralCurriculumPreview(
    selectedTemplate?.id ?? null,
    isOpen && step === 'preview' && Boolean(selectedTemplate)
  );

  const handleChooseCourse = (entry: CentralCatalogDiscoveryResponse) => {
    if (entry.course.adopted || !entry.course.curriculumReady || entry.publishedTemplates.length === 0) {
      return;
    }
    setSelectedEntry(entry);
    setSelectedTemplateId(entry.publishedTemplates[0]?.id ?? null);
    setSubmitError(null);
    setStep('preview');
  };

  const handleConfirmAdoption = async () => {
    if (!selectedEntry || !selectedTemplate || adoptCourse.isPending || committedRefreshPending) {
      return;
    }
    setSubmitError(null);
    try {
      const adopted = await adoptCourse.mutateAsync({
        centralCourseId: selectedEntry.course.id,
        centralCurriculumId: selectedTemplate.id,
      });
      onClose();
      onAdopted(adopted);
    } catch (err) {
      if (isAcademicRefreshError(err)) {
        setCommittedRefreshPending(err.committedResult as CourseDetailResponse);
        return;
      }
      setSubmitError(getAcademicErrorMessage(err, 'Failed to adopt central course.'));
    }
  };

  const handleRetryRefreshAfterCommit = async () => {
    if (!committedRefreshPending) return;
    await refetch();
    onClose();
    onAdopted(committedRefreshPending);
  };

  return (
    <Modal
      isOpen={isOpen}
      onClose={() => {
        if (!adoptCourse.isPending) onClose();
      }}
      title={step === 'select' ? 'Add Course from University Catalog' : 'Curriculum Preview & Adoption'}
      description={
        step === 'select'
          ? 'Search and adopt a central catalog course or university-associated offering.'
          : 'Review the central curriculum template details and confirm course adoption for your college.'
      }
      size="xl"
    >
      {committedRefreshPending ? (
        <div className="space-y-4">
          <Alert variant="warning">
            <div className="space-y-2">
              <p className="font-semibold">
                Course adoption was saved ({committedRefreshPending.code} — {committedRefreshPending.name}),
                but refreshing the catalog and course lists failed.
              </p>
              <p className="text-xs">
                Do not submit a second adoption request. Click below to refresh and open your new
                adopted course.
              </p>
            </div>
          </Alert>
          <div className="flex justify-end gap-2">
            <Button type="button" onClick={handleRetryRefreshAfterCommit}>
              <RefreshCw className="h-4 w-4 mr-1.5" />
              Continue to Adopted Course
            </Button>
          </div>
        </div>
      ) : step === 'select' ? (
        <div className="space-y-4">
          {collegeProfile?.affiliatedUniversityName && (
            <div className="flex items-center justify-between rounded-xl border border-line bg-subtle/40 px-4 py-2.5 text-xs">
              <div className="flex items-center gap-2 text-content-secondary">
                <Building2 className="h-4 w-4 text-primary" />
                <span>Affiliated University Context (Read-Only):</span>
                <span className="font-semibold text-content-primary">
                  {collegeProfile.affiliatedUniversityName}
                </span>
              </div>
              <span className="text-[11px] text-content-secondary">
                Includes published official &amp; reference templates
              </span>
            </div>
          )}

          {!isLoading &&
            !isError &&
            entries.length > 0 &&
            entries.every((e) => !e.course.universityMapped) &&
            collegeProfile?.affiliatedUniversityName && (
              <Alert variant="warning">
                Structured university affiliation reconciliation is pending for{' '}
                <strong>{collegeProfile.affiliatedUniversityName}</strong>. University-associated
                templates will remain unavailable until a Platform Admin reconciles your college&apos;s
                university affiliation.
              </Alert>
            )}

          {isUnreconciledError ? (
            <div className="rounded-xl border border-warning/30 bg-subtle/40 p-6 space-y-3">
              <div className="flex items-start gap-3">
                <Lock className="h-5 w-5 text-warning mt-0.5 shrink-0" />
                <div className="space-y-1.5">
                  <h3 className="text-sm font-semibold text-content-primary">
                    University affiliation reconciliation required before adopting courses
                  </h3>
                  <p className="text-xs text-content-secondary leading-relaxed">
                    Your college&apos;s structured university affiliation has not yet been
                    reconciled by Acadlytic administration. Existing legacy courses and academic
                    records remain accessible, and central course adoption will unlock automatically
                    once reconciliation is completed.
                  </p>
                </div>
              </div>
            </div>
          ) : (
            <>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                <Input
                  label="Search Central Courses"
                  placeholder="Name, code, family, or variant..."
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  leadingIcon={<Search className="h-4 w-4" />}
                />
                <Select
                  label="Degree Level"
                  options={DEGREE_FILTER_OPTIONS}
                  value={degreeType}
                  onChange={(e) => setDegreeType(e.target.value as CourseDegreeType | '')}
                />
                <Input
                  label="Course Family"
                  placeholder="e.g. BCA, BCOM, BSC..."
                  value={courseFamily}
                  onChange={(e) => setCourseFamily(e.target.value)}
                />
              </div>

              {isLoading ? (
                <div className="py-12 flex justify-center">
                  <LoadingSpinner text="Loading central university courses..." />
                </div>
              ) : isError ? (
                <ErrorState
                  message={getAcademicErrorMessage(error, 'Failed to load central catalog courses.')}
                  onRetry={() => refetch()}
                />
              ) : entries.length === 0 ? (
                <EmptyState
                  title="No eligible central courses found"
                  description="Your affiliated university has no active central courses matching the current filters yet. An empty catalog is expected until central offerings are published."
                />
              ) : (
                <div className="space-y-2.5 max-h-96 overflow-y-auto pr-1">
                  {allAdopted && (
                    <Alert variant="info">
                      All eligible central courses currently returned by your filters have already
                      been adopted by your college.
                    </Alert>
                  )}
                  {entries.map((entry) => {
                    const { course, publishedTemplates } = entry;
                    const isAdopted = Boolean(course.adopted);
                    const isReady = Boolean(course.curriculumReady) && publishedTemplates.length > 0;
                    const matchedLocal = isAdopted
                      ? existingCourses.find((c) =>
                          c.centralCourseId != null
                            ? c.centralCourseId === course.id
                            : c.code.toUpperCase() === course.code.toUpperCase()
                        )
                      : undefined;

                    return (
                      <div
                        key={course.id}
                        className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-xl border border-line bg-surface p-3.5 hover:bg-subtle/30 transition-colors"
                      >
                        <div className="space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-mono text-xs font-semibold text-primary">
                              {course.code}
                            </span>
                            <span className="text-sm font-semibold text-content-primary">
                              {course.name}
                            </span>
                            {course.variantName && (
                              <StatusBadge label={course.variantName} variant="neutral" />
                            )}
                            <StatusBadge label={DEGREE_LABELS[course.degreeType]} variant="info" />
                            {course.universityMapped && (
                              <StatusBadge label="University-Mapped" variant="success" />
                            )}
                          </div>
                          <div className="flex flex-wrap items-center gap-3 text-xs text-content-secondary">
                            <span className="inline-flex items-center gap-1">
                              <GraduationCap className="h-3.5 w-3.5" />
                              Family: {course.courseFamily}
                            </span>
                            <span className="inline-flex items-center gap-1">
                              <Clock className="h-3.5 w-3.5" />
                              {formatDuration(course.durationSemesters)}
                            </span>
                            <span>
                              {publishedTemplates.length} eligible{' '}
                              {publishedTemplates.length === 1 ? 'template' : 'templates'}
                            </span>
                          </div>
                        </div>

                        <div className="flex items-center gap-2 shrink-0">
                          {isAdopted ? (
                            <>
                              <StatusBadge label="Already Added" variant="success" />
                              {matchedLocal && onManageExisting && (
                                <Button
                                  type="button"
                                  size="sm"
                                  variant="secondary"
                                  onClick={() => {
                                    onClose();
                                    onManageExisting(matchedLocal.id);
                                  }}
                                >
                                  Manage
                                </Button>
                              )}
                            </>
                          ) : isReady ? (
                            <>
                              <StatusBadge label="Ready to Adopt" variant="success" />
                              <Button
                                type="button"
                                size="sm"
                                onClick={() => handleChooseCourse(entry)}
                              >
                                Preview &amp; Adopt
                                <ArrowRight className="h-3.5 w-3.5 ml-1" />
                              </Button>
                            </>
                          ) : (
                            <StatusBadge label="Curriculum Pending" variant="warning" />
                          )}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </>
          )}
        </div>
      ) : selectedEntry && selectedTemplate ? (
        <div className="space-y-4">
          <div className="flex items-center justify-between">
            <Button
              type="button"
              size="sm"
              variant="secondary"
              disabled={adoptCourse.isPending}
              onClick={() => {
                setStep('select');
                setSubmitError(null);
              }}
            >
              <ArrowLeft className="h-3.5 w-3.5 mr-1" />
              Back to Course Selector
            </Button>
            <StatusBadge
              label={
                selectedTemplate.verificationStatus === 'PLATFORM_DEFAULT'
                  ? 'Platform Default (Reference Template)'
                  : 'Verified Official Template'
              }
              variant={selectedTemplate.verificationStatus === 'PLATFORM_DEFAULT' ? 'info' : 'success'}
            />
          </div>

          {submitError && <Alert variant="error">{submitError}</Alert>}

          <div className="rounded-xl border border-line bg-subtle/40 p-4 space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="font-mono text-xs font-semibold text-primary">
                {selectedEntry.course.code}
              </span>
              <h3 className="text-base font-bold text-content-primary">
                {selectedEntry.course.name}
              </h3>
              {selectedEntry.course.variantName && (
                <StatusBadge label={selectedEntry.course.variantName} variant="neutral" />
              )}
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
              <div>
                <div className="text-content-secondary">Degree Level</div>
                <div className="font-semibold text-content-primary">
                  {DEGREE_LABELS[selectedEntry.course.degreeType]}
                </div>
              </div>
              <div>
                <div className="text-content-secondary">Course Family</div>
                <div className="font-semibold text-content-primary">
                  {selectedEntry.course.courseFamily}
                </div>
              </div>
              <div>
                <div className="text-content-secondary">Duration</div>
                <div className="font-semibold text-content-primary">
                  {formatDuration(selectedEntry.course.durationSemesters)}
                </div>
              </div>
              <div>
                <div className="text-content-secondary">University Source</div>
                <div className="font-semibold text-content-primary">
                  {collegeProfile?.affiliatedUniversityName ??
                    `University #${selectedEntry.course.universityId}`}
                </div>
              </div>
            </div>
          </div>

          <Select
            label="Select Official Curriculum Template *"
            value={String(selectedTemplate.id)}
            disabled={adoptCourse.isPending}
            options={selectedEntry.publishedTemplates.map((t) => ({
              value: String(t.id),
              label: `${t.versionLabel} (v${t.versionNumber}) · ${t.schemeLabel}${t.academicYearRef ? ` · AY ${t.academicYearRef}` : ''}`,
            }))}
            onChange={(e) => setSelectedTemplateId(Number(e.target.value))}
          />

          <div className="rounded-xl border border-line bg-surface p-4 space-y-2 text-xs">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="font-semibold text-content-primary">
                Template Summary: {selectedTemplate.versionLabel} (v{selectedTemplate.versionNumber})
              </span>
              <div className="flex items-center gap-1.5">
                <StatusBadge label={selectedTemplate.verificationStatus} variant="success" />
                <StatusBadge label={selectedTemplate.status} variant="info" />
              </div>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 text-content-secondary">
              <div>
                Scheme: <strong className="text-content-primary">{selectedTemplate.schemeLabel}</strong>
              </div>
              <div>
                Semesters:{' '}
                <strong className="text-content-primary">
                  {selectedTemplate.durationSemesters}
                </strong>
              </div>
              <div>
                Academic Year:{' '}
                <strong className="text-content-primary">
                  {selectedTemplate.academicYearRef || 'General'}
                </strong>
              </div>
            </div>
            {selectedTemplate.syllabusSourceTitle && (
              <div className="pt-1 text-content-secondary">
                Official Syllabus Source:{' '}
                {selectedTemplate.syllabusSourceUrl ? (
                  <a
                    href={selectedTemplate.syllabusSourceUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="inline-flex items-center gap-1 text-primary underline"
                  >
                    {selectedTemplate.syllabusSourceTitle}
                    <ExternalLink className="h-3 w-3" />
                  </a>
                ) : (
                  <span className="font-medium text-content-primary">
                    {selectedTemplate.syllabusSourceTitle}
                  </span>
                )}
              </div>
            )}
          </div>

          <Alert variant="info">
            <div className="space-y-1 text-xs">
              <p className="font-semibold flex items-center gap-1.5">
                <CheckCircle2 className="h-4 w-4 text-primary" />
                What adoption does:
              </p>
              <ul className="list-disc pl-5 space-y-0.5">
                <li>Creates this Course offering in your college catalog.</li>
                <li>Creates an independent DRAFT College Curriculum populated with official semesters, subjects, labs, and elective groups.</li>
                <li>Preserves official university source identity without modifying the central university template.</li>
              </ul>
            </div>
          </Alert>

          {/* Authoritative Semester / Subject / Lab / Elective Group Preview Tree */}
          <div className="rounded-xl border border-line bg-surface p-4 space-y-3">
            <div className="flex items-center justify-between">
              <h4 className="text-xs font-semibold uppercase tracking-wide text-content-secondary">
                Official Semester &amp; Subject Structure Preview
              </h4>
              {curriculumPreview && (
                <span className="text-xs text-content-secondary">
                  {curriculumPreview.semesters.length} Semesters ·{' '}
                  {curriculumPreview.semesters.reduce((sum, s) => sum + s.subjects.length, 0)} Official
                  Assignments
                </span>
              )}
            </div>

            {previewLoading ? (
              <div className="py-6 flex justify-center">
                <LoadingSpinner text="Loading official curriculum structure..." />
              </div>
            ) : previewIsError ? (
              <ErrorState
                message={getAcademicErrorMessage(
                  previewError,
                  'Failed to load official curriculum preview. Adoption is disabled until preview succeeds.'
                )}
                onRetry={() => refetchPreview()}
              />
            ) : !curriculumPreview ? (
              <div className="text-xs text-content-secondary flex items-center gap-1.5">
                <AlertTriangle className="h-3.5 w-3.5 text-warning shrink-0" />
                Select a template to preview its official curriculum structure.
              </div>
            ) : (
              <div className="space-y-3 max-h-64 overflow-y-auto pr-1">
                {curriculumPreview.semesters.map((sem) => (
                  <div
                    key={sem.id}
                    className="rounded-lg border border-line bg-subtle/30 p-3 space-y-2 text-xs"
                  >
                    <div className="flex items-center justify-between font-semibold text-content-primary">
                      <span>
                        Semester {sem.semesterNumber}: {sem.name}
                      </span>
                      <span className="text-content-secondary">
                        {sem.subjects.length} items · {sem.electiveGroups.length} elective groups
                      </span>
                    </div>
                    {sem.electiveGroups.length > 0 && (
                      <div className="flex flex-wrap gap-1.5">
                        {sem.electiveGroups.map((eg) => (
                          <span
                            key={eg.id}
                            className="inline-flex items-center rounded-md border border-line bg-surface px-2 py-0.5 text-[11px] text-content-secondary"
                          >
                            {eg.code}: {eg.name} (Select {eg.minSelectCount}–{eg.maxSelectCount},{' '}
                            {Number(eg.requiredCredits).toFixed(2)} cr)
                          </span>
                        ))}
                      </div>
                    )}
                    <div className="divide-y divide-line/60">
                      {sem.subjects.map((sub) => (
                        <div
                          key={sub.id}
                          className="py-1.5 flex flex-wrap items-center justify-between gap-2"
                        >
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="font-mono font-semibold text-primary">
                              {sub.officialSubjectCode}
                            </span>
                            <span className="text-content-primary">{sub.officialSubjectName}</span>
                            <StatusBadge label={sub.unitType} variant="info" />
                            <StatusBadge label={sub.requirementType} variant="neutral" />
                            {sub.isMandatoryOfficial && (
                              <StatusBadge label="Mandatory" variant="warning" />
                            )}
                          </div>
                          <div className="font-mono text-content-secondary">
                            {Number(sub.credits).toFixed(2)} cr
                            {sub.maxMarks !== null
                              ? ` · ${sub.passingMarks ?? '—'}/${sub.maxMarks} marks`
                              : ''}
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="flex justify-end gap-2 pt-2 border-t border-line">
            <Button
              type="button"
              variant="secondary"
              disabled={adoptCourse.isPending}
              onClick={onClose}
            >
              Cancel
            </Button>
            <Button
              type="button"
              isLoading={adoptCourse.isPending}
              disabled={
                adoptCourse.isPending ||
                previewLoading ||
                previewIsError ||
                !curriculumPreview
              }
              onClick={handleConfirmAdoption}
            >
              <ShieldCheck className="h-4 w-4 mr-1.5" />
              Adopt Course &amp; Template
            </Button>
          </div>
        </div>
      ) : null}
    </Modal>
  );
};
