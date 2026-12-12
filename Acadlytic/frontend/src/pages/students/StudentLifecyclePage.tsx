import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  ArrowLeft,
  ArrowRightLeft,
  CheckCircle2,
  Eye,
  PauseCircle,
  RotateCcw,
  ShieldAlert,
  UserCheck,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Card,
  ErrorState,
  Input,
  LoadingSpinner,
  Modal,
  Select,
} from '@/components/ui';
import { useCourses } from '@/hooks/useAcademic';
import { useBatchSections, useCourseBatches } from '@/hooks/useBatchSectionMentor';
import {
  getStudentErrorMessage,
  useLifecycleRecords,
  useLifecycleSummary,
  useTransferSection,
  useTransitionLifecycle,
} from '@/hooks/useStudents';
import type { LifecycleRecordItemResponse, StudentLifecycleStatus } from '@/types/students';

const STATUS_FILTER_OPTIONS = [
  { value: '', label: 'All Lifecycle Statuses' },
  { value: 'ADMITTED', label: 'Admitted' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'ON_HOLD', label: 'On Hold' },
  { value: 'DISCONTINUED', label: 'Discontinued' },
  { value: 'TRANSFERRED', label: 'Transferred' },
  { value: 'COMPLETED', label: 'Completed' },
];

export const StudentLifecyclePage: React.FC = () => {
  const navigate = useNavigate();
  const [search, setSearch] = useState('');
  const [courseId, setCourseId] = useState('');
  const [batchId, setBatchId] = useState('');
  const [sectionId, setSectionId] = useState('');
  const [lifecycleStatus, setLifecycleStatus] = useState<StudentLifecycleStatus | ''>('');
  const [page, setPage] = useState(0);

  const [lifecycleTarget, setLifecycleTarget] = useState<LifecycleRecordItemResponse | null>(null);
  const [targetStatus, setTargetStatus] = useState<StudentLifecycleStatus | ''>('');
  const [transitionReason, setTransitionReason] = useState('');
  const [effectiveDate, setEffectiveDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [transitionError, setTransitionError] = useState<string | null>(null);

  const [transferTarget, setTransferTarget] = useState<LifecycleRecordItemResponse | null>(null);
  const [targetSectionId, setTargetSectionId] = useState('');
  const [transferReason, setTransferReason] = useState('');
  const [transferError, setTransferError] = useState<string | null>(null);

  const [bannerSuccess, setBannerSuccess] = useState<string | null>(null);

  const { data: summary, error: summaryError } = useLifecycleSummary();
  const { data: coursesPage } = useCourses({ page: 0, size: 100 });
  const { data: batchesPage } = useCourseBatches({
    courseId: courseId ? Number(courseId) : '',
    page: 0,
    size: 100,
  });
  const { data: sectionsPage } = useBatchSections({
    batchId: batchId ? Number(batchId) : '',
    page: 0,
    size: 100,
  });
  const { data: transferBatchSections } = useBatchSections({
    batchId: transferTarget ? transferTarget.batchId : '',
    status: 'ACTIVE',
    page: 0,
    size: 100,
  });

  const {
    data: recordsPage,
    isLoading,
    isError,
    error,
    refetch,
  } = useLifecycleRecords({
    search,
    courseId: courseId ? Number(courseId) : '',
    batchId: batchId ? Number(batchId) : '',
    sectionId: sectionId ? Number(sectionId) : '',
    lifecycleStatus,
    page,
    size: 10,
  });

  const transitionMutation = useTransitionLifecycle();
  const transferMutation = useTransferSection();

  const items = recordsPage?.content ?? [];
  const totalPages = recordsPage?.totalPages ?? 0;

  const openLifecycleModal = (rec: LifecycleRecordItemResponse) => {
    setLifecycleTarget(rec);
    setTargetStatus(rec.allowedTransitions[0] ?? '');
    setTransitionReason('');
    setTransitionError(null);
  };

  const openTransferModal = (rec: LifecycleRecordItemResponse) => {
    setTransferTarget(rec);
    setTargetSectionId(rec.sectionId ? String(rec.sectionId) : '');
    setTransferReason('');
    setTransferError(null);
  };

  const handleTransitionSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!lifecycleTarget || !targetStatus) return;
    setTransitionError(null);
    try {
      await transitionMutation.mutateAsync({
        enrollmentId: lifecycleTarget.enrollmentId,
        payload: {
          targetStatus,
          reason: transitionReason.trim() || null,
          effectiveDate: effectiveDate || null,
          expectedEnrollmentVersion: lifecycleTarget.enrollmentVersion,
        },
      });
      setBannerSuccess(
        `Updated ${lifecycleTarget.fullName} (${lifecycleTarget.courseCode}) lifecycle status to ${targetStatus}.`
      );
      setLifecycleTarget(null);
    } catch (err) {
      setTransitionError(getStudentErrorMessage(err, 'Unable to update lifecycle status.'));
    }
  };

  const handleTransferSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!transferTarget) return;
    setTransferError(null);
    try {
      await transferMutation.mutateAsync({
        enrollmentId: transferTarget.enrollmentId,
        payload: {
          targetSectionId: targetSectionId ? Number(targetSectionId) : null,
          reason: transferReason.trim(),
          expectedEnrollmentVersion: transferTarget.enrollmentVersion,
        },
      });
      setBannerSuccess(
        `Updated section assignment for ${transferTarget.fullName} (${transferTarget.courseCode}).`
      );
      setTransferTarget(null);
    } catch (err) {
      setTransferError(getStudentErrorMessage(err, 'Unable to transfer section.'));
    }
  };

  const statusBadgeVariant = useMemo(
    () => (s: StudentLifecycleStatus) => {
      if (s === 'ACTIVE' || s === 'COMPLETED') return 'success' as const;
      if (s === 'ON_HOLD') return 'warning' as const;
      if (s === 'DISCONTINUED' || s === 'TRANSFERRED') return 'error' as const;
      return 'info' as const;
    },
    []
  );

  return (
    <PageContainer
      title="Student Lifecycle Management"
      subtitle="Manage enrollment activation, hold/reactivation, discontinuation, transfer, completion, and section reassignments."
      breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Lifecycle Management' }]}
      actions={
        <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
          <ArrowLeft className="h-4 w-4 mr-1.5" />
          Student Directory
        </Button>
      }
    >
      <div className="space-y-6">
        {bannerSuccess && (
          <Alert variant="success">
            <div className="flex items-center justify-between gap-2">
              <span>{bannerSuccess}</span>
              <button type="button" className="text-xs underline" onClick={() => setBannerSuccess(null)}>
                Dismiss
              </button>
            </div>
          </Alert>
        )}

        {/* KPIs */}
        {summaryError && (
          <Alert variant="error">
            {getStudentErrorMessage(summaryError, 'Unable to load lifecycle summary.')}
          </Alert>
        )}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <KpiCard
            label="Active Enrollments"
            value={summary ? String(summary.activeCount) : null}
            helperText={summary ? `Admitted: ${summary.admittedCount}` : undefined}
            icon={UserCheck}
            tone="success"
          />
          <KpiCard
            label="On Hold"
            value={summary ? String(summary.onHoldCount) : null}
            helperText="Temporarily paused"
            icon={PauseCircle}
            tone="warning"
          />
          <KpiCard
            label="Discontinued / Transferred"
            value={summary ? String(summary.discontinuedCount + summary.transferredCount) : null}
            helperText="Terminal departures"
            icon={ShieldAlert}
            tone="info"
          />
          <KpiCard
            label="Completed"
            value={summary ? String(summary.completedCount) : null}
            helperText="Final semester completed"
            icon={CheckCircle2}
            tone="success"
          />
        </div>

        {/* Filters */}
        <Card title="Filter Student Enrollments">
          <div className="p-4 grid grid-cols-1 md:grid-cols-5 gap-3 items-end">
            <Input
              label="Search"
              placeholder="Student ID, Hall Ticket, or Name"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                setPage(0);
              }}
            />
            <Select
              label="Lifecycle Status"
              value={lifecycleStatus}
              onChange={(e) => {
                setLifecycleStatus(e.target.value as StudentLifecycleStatus | '');
                setPage(0);
              }}
              options={STATUS_FILTER_OPTIONS}
            />
            <Select
              label="Course"
              value={courseId}
              onChange={(e) => {
                setCourseId(e.target.value);
                setBatchId('');
                setSectionId('');
                setPage(0);
              }}
              options={[
                { value: '', label: 'All Courses' },
                ...(coursesPage?.content ?? []).map((c) => ({
                  value: String(c.id),
                  label: `${c.code} — ${c.name}`,
                })),
              ]}
            />
            <Select
              label="Batch"
              value={batchId}
              onChange={(e) => {
                setBatchId(e.target.value);
                setSectionId('');
                setPage(0);
              }}
              options={[
                { value: '', label: 'All Batches' },
                ...(batchesPage?.content ?? []).map((b) => ({
                  value: String(b.id),
                  label: b.code,
                })),
              ]}
            />
            <div className="flex gap-2">
              <div className="flex-1">
                <Select
                  label="Section"
                  value={sectionId}
                  onChange={(e) => {
                    setSectionId(e.target.value);
                    setPage(0);
                  }}
                  options={[
                    { value: '', label: 'All Sections' },
                    ...(sectionsPage?.content ?? []).map((s) => ({
                      value: String(s.id),
                      label: s.code,
                    })),
                  ]}
                />
              </div>
              <Button
                type="button"
                variant="secondary"
                onClick={() => {
                  setSearch('');
                  setCourseId('');
                  setBatchId('');
                  setSectionId('');
                  setLifecycleStatus('');
                  setPage(0);
                }}
              >
                <RotateCcw className="h-4 w-4" />
              </Button>
            </div>
          </div>
        </Card>

        {/* Records Table */}
        <Card title="Student Lifecycle Records">
          {isLoading ? (
            <div className="py-10 flex justify-center">
              <LoadingSpinner />
            </div>
          ) : isError ? (
            <ErrorState
              title="Unable to load lifecycle records"
              message={getStudentErrorMessage(error)}
              onRetry={() => refetch()}
            />
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No lifecycle records match filters"
                description="Register or import students first, or reset your filter selection."
              />
            </div>
          ) : (
            <div className="p-4 space-y-4">
              <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-lg">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 dark:bg-slate-900/60 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">Student ID</th>
                      <th className="px-3 py-2">Hall Ticket</th>
                      <th className="px-3 py-2">Student Name</th>
                      <th className="px-3 py-2">Course / Batch</th>
                      <th className="px-3 py-2">Section / Roll</th>
                      <th className="px-3 py-2">Semester</th>
                      <th className="px-3 py-2">Status</th>
                      <th className="px-3 py-2">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                    {items.map((rec) => {
                      const canTransfer =
                        rec.lifecycleStatus === 'ADMITTED' ||
                        rec.lifecycleStatus === 'ACTIVE' ||
                        rec.lifecycleStatus === 'ON_HOLD';
                      return (
                        <tr key={rec.enrollmentId}>
                          <td className="px-3 py-2 font-mono">{rec.studentCode ?? '—'}</td>
                          <td className="px-3 py-2 font-mono">{rec.hallTicketNumber ?? '—'}</td>
                          <td className="px-3 py-2 font-medium">{rec.fullName}</td>
                          <td className="px-3 py-2">
                            {rec.courseCode} · {rec.batchCode}
                          </td>
                          <td className="px-3 py-2">
                            {rec.sectionCode ?? '—'}{' '}
                            {rec.sectionRollNumber != null ? `(#${rec.sectionRollNumber})` : ''}
                          </td>
                          <td className="px-3 py-2">
                            Sem {rec.currentSemesterNumber} / {rec.durationSemesters}
                          </td>
                          <td className="px-3 py-2">
                            <StatusBadge
                              variant={statusBadgeVariant(rec.lifecycleStatus)}
                              label={rec.lifecycleStatus}
                            />
                          </td>
                          <td className="px-3 py-2">
                            <div className="flex flex-wrap gap-1.5">
                              {rec.allowedTransitions.length > 0 && (
                                <Button
                                  type="button"
                                  size="sm"
                                  onClick={() => openLifecycleModal(rec)}
                                >
                                  Manage Status
                                </Button>
                              )}
                              {canTransfer && (
                                <Button
                                  type="button"
                                  size="sm"
                                  variant="secondary"
                                  onClick={() => openTransferModal(rec)}
                                >
                                  <ArrowRightLeft className="h-3.5 w-3.5 mr-1" />
                                  Section
                                </Button>
                              )}
                              <Button
                                type="button"
                                size="sm"
                                variant="secondary"
                                onClick={() => navigate(`/college/students/${rec.studentId}`)}
                              >
                                <Eye className="h-3.5 w-3.5 mr-1" />
                                Profile
                              </Button>
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {totalPages > 1 && (
                <div className="flex justify-end gap-2">
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Previous
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="secondary"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                  </Button>
                </div>
              )}
            </div>
          )}
        </Card>
      </div>

      {/* Transition Lifecycle Modal */}
      <Modal
        isOpen={lifecycleTarget !== null}
        onClose={() => setLifecycleTarget(null)}
        title="Manage Enrollment Lifecycle"
        description={
          lifecycleTarget
            ? `${lifecycleTarget.fullName} — ${lifecycleTarget.courseCode} (${lifecycleTarget.lifecycleStatus})`
            : undefined
        }
        size="md"
      >
        <form onSubmit={handleTransitionSubmit} className="space-y-4">
          {transitionError && <Alert variant="error">{transitionError}</Alert>}
          <Select
            label="Target Lifecycle Status *"
            value={targetStatus}
            onChange={(e) => setTargetStatus(e.target.value as StudentLifecycleStatus)}
            options={(lifecycleTarget?.allowedTransitions ?? []).map((st) => ({
              value: st,
              label:
                lifecycleTarget?.lifecycleStatus === 'ADMITTED' && st === 'ACTIVE'
                  ? 'ACTIVE (Enroll into Initial Semester)'
                  : st,
            }))}
          />
          <Input
            label="Effective Date"
            type="date"
            value={effectiveDate}
            onChange={(e) => setEffectiveDate(e.target.value)}
          />
          <Input
            label={
              lifecycleTarget?.lifecycleStatus === 'ADMITTED'
                ? 'Remarks (Optional)'
                : 'Transition Reason *'
            }
            placeholder="e.g. Medical leave, orientation complete, transfer request"
            value={transitionReason}
            onChange={(e) => setTransitionReason(e.target.value)}
            required={lifecycleTarget?.lifecycleStatus !== 'ADMITTED'}
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setLifecycleTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={transitionMutation.isPending}>
              {transitionMutation.isPending ? 'Updating...' : 'Confirm Transition'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Section Transfer Modal */}
      <Modal
        isOpen={transferTarget !== null}
        onClose={() => setTransferTarget(null)}
        title="Transfer Section & Roll Number"
        description={
          transferTarget
            ? `${transferTarget.fullName} — ${transferTarget.courseCode} (${transferTarget.batchCode})`
            : undefined
        }
        size="md"
      >
        <form onSubmit={handleTransferSubmit} className="space-y-4">
          {transferError && <Alert variant="error">{transferError}</Alert>}
          <Select
            label="Target Section"
            value={targetSectionId}
            onChange={(e) => setTargetSectionId(e.target.value)}
            options={[
              { value: '', label: 'Unassigned (if section optional)' },
              ...(transferBatchSections?.content ?? []).map((s) => ({
                value: String(s.id),
                label: `${s.code} — ${s.name} (${s.currentStrength}/${s.capacity})`,
              })),
            ]}
          />
          <p className="text-sm text-content-secondary">
            {targetSectionId
              ? 'The destination Section Roll Number will be assigned automatically.'
              : 'Without a destination Section, the current Roll Number will be cleared.'}
          </p>
          <Input
            label="Reason for Transfer *"
            placeholder="e.g. Section capacity balancing"
            value={transferReason}
            onChange={(e) => setTransferReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setTransferTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={transferMutation.isPending}>
              {transferMutation.isPending ? 'Transferring...' : 'Confirm Transfer'}
            </Button>
          </div>
        </form>
      </Modal>
    </PageContainer>
  );
};
