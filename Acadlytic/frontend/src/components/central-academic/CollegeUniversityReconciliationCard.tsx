import React, { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { GraduationCap, Lock, Scale, Search, ShieldCheck } from 'lucide-react';
import { Alert, Button, Card, Input, Select } from '@/components/ui';
import { CentralConfirmModal } from './CentralConfirmModal';
import { getCentralAcademicErrorMessage } from './centralAcademicLabels';
import { useReconcileCollegeUniversity, useUniversities } from '@/hooks/useCentralAcademic';
import type { SuperAdminCollegeDetailResponse } from '@/types';

interface CollegeUniversityReconciliationCardProps {
  college: SuperAdminCollegeDetailResponse;
}

export const CollegeUniversityReconciliationCard: React.FC<
  CollegeUniversityReconciliationCardProps
> = ({ college }) => {
  const [univSearch, setUnivSearch] = useState('');
  const [selectedUniversityId, setSelectedUniversityId] = useState(
    college.universityId ? String(college.universityId) : ''
  );
  const [reason, setReason] = useState('');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [feedback, setFeedback] = useState<{ type: 'success' | 'error'; message: string } | null>(
    null
  );

  useEffect(() => {
    setSelectedUniversityId(college.universityId ? String(college.universityId) : '');
  }, [college.id, college.universityId]);

  const { data: universitiesPage, isLoading: univLoading } = useUniversities({
    status: 'ACTIVE',
    page: 0,
    size: 100,
  });

  const reconcileMutation = useReconcileCollegeUniversity();

  const eligibleUniversities = useMemo(() => {
    const list = universitiesPage?.content ?? [];
    if (!univSearch.trim()) return list;
    const q = univSearch.trim().toLowerCase();
    return list.filter(
      (u) =>
        u.name.toLowerCase().includes(q) ||
        u.code.toLowerCase().includes(q) ||
        (u.shortName && u.shortName.toLowerCase().includes(q))
    );
  }, [universitiesPage?.content, univSearch]);

  const isLifecycleDisabled = college.permanentlyRejected || Boolean(college.archivedAt);
  const isLockedByAdoptedCourses = Boolean(college.affiliationLockedByAdoptedCourses);
  const selectedUniversity = eligibleUniversities.find(
    (u) => String(u.id) === selectedUniversityId
  );

  const handleOpenConfirm = (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    if (!selectedUniversityId || !reason.trim()) {
      setFeedback({
        type: 'error',
        message: 'Select an active university and provide a reconciliation reason.',
      });
      return;
    }
    setConfirmOpen(true);
  };

  const handleConfirmReconcile = async () => {
    setFeedback(null);
    try {
      const result = await reconcileMutation.mutateAsync({
        collegeId: college.id,
        payload: {
          universityId: Number(selectedUniversityId),
          reason: reason.trim(),
          expectedVersion: college.version,
        },
      });
      setConfirmOpen(false);
      setReason('');
      setFeedback({
        type: 'success',
        message: `Reconciled ${college.name} to ${result.universityName} (${result.universityCode}).`,
      });
    } catch (err) {
      setConfirmOpen(false);
      setFeedback({
        type: 'error',
        message: getCentralAcademicErrorMessage(err, 'Failed to reconcile university affiliation.'),
      });
    }
  };

  return (
    <Card className="p-5 space-y-4">
      <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between border-b border-line pb-3">
        <div className="flex items-center gap-2.5">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-primary/10 text-primary">
            <GraduationCap className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-semibold text-content-primary">
              University Affiliation Reconciliation
            </h2>
            <p className="text-xs text-content-secondary">
              Assign or reconcile this college&apos;s official university (expected version v
              {college.version}). Locked once central courses are adopted.
            </p>
          </div>
        </div>
        <Link
          to={`/admin/academic-deviations?collegeId=${college.id}`}
          className="inline-flex items-center gap-1.5 rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle transition-colors"
        >
          <Scale className="h-3.5 w-3.5 text-primary" />
          <span>Deviation Authorizations</span>
        </Link>
      </div>

      {feedback && (
        <Alert variant={feedback.type} onClose={() => setFeedback(null)}>
          {feedback.message}
        </Alert>
      )}

      <div className="grid grid-cols-1 gap-4 rounded-xl border border-line bg-subtle/40 p-4 sm:grid-cols-2 text-xs">
        <div>
          <div className="text-content-secondary">
            Legacy Registration Affiliation Text (Non-Authoritative)
          </div>
          <div className="mt-0.5 font-semibold text-content-primary">
            {college.affiliatedUniversityName || 'Not provided'}
          </div>
        </div>
        <div>
          <div className="text-content-secondary">Persisted Structured University Link</div>
          <div className="mt-0.5 font-semibold text-content-primary">
            {college.universityId ? (
              <span>
                {college.universityName ?? 'University'} (
                {college.universityCode ?? `#${college.universityId}`})
                {college.affiliationReconciledAt
                  ? ` · Reconciled ${new Date(college.affiliationReconciledAt).toLocaleDateString()}`
                  : ''}
              </span>
            ) : (
              'Not yet reconciled to a structured university'
            )}
          </div>
          {isLockedByAdoptedCourses && (
            <div className="mt-1 inline-flex items-center gap-1 text-[11px] font-medium text-amber-700">
              <Lock className="h-3 w-3" />
              Locked by adopted central courses
            </div>
          )}
        </div>
      </div>

      {isLifecycleDisabled ? (
        <Alert variant="warning">
          Affiliation reconciliation is disabled for permanently rejected or archived colleges.
        </Alert>
      ) : isLockedByAdoptedCourses ? (
        <Alert variant="warning">
          University affiliation reassignment is locked because this college has already adopted
          central courses.
        </Alert>
      ) : (
        <form onSubmit={handleOpenConfirm} className="space-y-3">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div className="relative">
              <Search className="pointer-events-none absolute left-3 top-9 h-3.5 w-3.5 text-content-secondary" />
              <Input
                label="Filter Eligible Active Universities"
                placeholder="Filter by name or code..."
                value={univSearch}
                onChange={(e) => setUnivSearch(e.target.value)}
                className="pl-8"
                disabled={univLoading || reconcileMutation.isPending}
              />
            </div>
            <Select
              label="Target Official University *"
              value={selectedUniversityId}
              options={[
                { value: '', label: 'Select Active University...' },
                ...eligibleUniversities.map((u) => ({
                  value: String(u.id),
                  label: `${u.name} (${u.code})`,
                })),
              ]}
              onChange={(e) => setSelectedUniversityId(e.target.value)}
              disabled={univLoading || reconcileMutation.isPending}
            />
          </div>

          <Input
            label="Reconciliation Reason *"
            placeholder="e.g. Verified official affiliation certificate"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            maxLength={255}
            disabled={reconcileMutation.isPending}
          />

          <div className="flex justify-end">
            <Button
              type="submit"
              disabled={!selectedUniversityId || !reason.trim() || reconcileMutation.isPending}
            >
              <ShieldCheck className="mr-1.5 h-4 w-4" />
              Reconcile University Affiliation
            </Button>
          </div>
        </form>
      )}

      <CentralConfirmModal
        isOpen={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={handleConfirmReconcile}
        title="Confirm University Affiliation Reconciliation?"
        message={`This will bind "${college.name}" to "${selectedUniversity?.name ?? 'selected university'}" and update the college's affiliated university name. If central courses have already been adopted, the server will reject reassignment.`}
        confirmLabel="Confirm Reconciliation"
        isLoading={reconcileMutation.isPending}
      />
    </Card>
  );
};
