import React, { useMemo, useState } from 'react';
import { Alert, Button, Card, Input, Modal, Select } from '@/components/ui';
import { EmptyState, PageHeader, StatusBadge } from '@/components/dashboard';
import {
  useApproveCentralSubjectRequest,
  useCentralSubjectRequests,
  useCentralSubjects,
  useMatchCentralSubjectRequest,
  usePendingSubjectRequestCount,
  useRejectCentralSubjectRequest,
} from '@/hooks/useCentralAcademic';
import { getAcademicErrorMessage } from '@/hooks/useAcademic';
import type { AcademicUnitType } from '@/types/academic';
import type {
  CentralSubjectRequestResponse,
  CentralSubjectRequestStatus,
} from '@/types/centralAcademic';

const STATUS_FILTERS: Array<{ value: CentralSubjectRequestStatus | ''; label: string }> = [
  { value: '', label: 'All Statuses' },
  { value: 'PENDING', label: 'Pending' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'MATCHED', label: 'Matched' },
  { value: 'REJECTED', label: 'Rejected' },
];

const UNIT_FILTERS: Array<{ value: AcademicUnitType | ''; label: string }> = [
  { value: '', label: 'All Unit Types' },
  { value: 'THEORY', label: 'Theory' },
  { value: 'LAB', label: 'Lab' },
  { value: 'PRACTICAL', label: 'Practical' },
  { value: 'PROJECT', label: 'Project' },
  { value: 'SEMINAR', label: 'Seminar' },
];

const STATUS_BADGE_VARIANT: Record<CentralSubjectRequestStatus, 'warning' | 'success' | 'info' | 'error'> = {
  PENDING: 'warning',
  APPROVED: 'success',
  MATCHED: 'info',
  REJECTED: 'error',
};

export const CentralSubjectRequestsPage: React.FC = () => {
  const [statusFilter, setStatusFilter] = useState<CentralSubjectRequestStatus | ''>('PENDING');
  const [unitTypeFilter, setUnitTypeFilter] = useState<AcademicUnitType | ''>('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [banner, setBanner] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  const [approveTarget, setApproveTarget] = useState<CentralSubjectRequestResponse | null>(null);
  const [approveCode, setApproveCode] = useState('');
  const [approveName, setApproveName] = useState('');
  const [approveContext, setApproveContext] = useState('COMMON');
  const [approveUnitType, setApproveUnitType] = useState<AcademicUnitType>('THEORY');
  const [approveNote, setApproveNote] = useState('');

  const [matchTarget, setMatchTarget] = useState<CentralSubjectRequestResponse | null>(null);
  const [matchSearch, setMatchSearch] = useState('');
  const [matchSubjectId, setMatchSubjectId] = useState('');
  const [matchNote, setMatchNote] = useState('');

  const [rejectTarget, setRejectTarget] = useState<CentralSubjectRequestResponse | null>(null);
  const [rejectReason, setRejectReason] = useState('');

  const { data: pendingCount = 0 } = usePendingSubjectRequestCount();
  const { data, isLoading, error, refetch } = useCentralSubjectRequests({
    status: statusFilter,
    unitType: unitTypeFilter,
    search,
    page,
    size: 20,
  });

  const { data: globalSubjectsPage } = useCentralSubjects({
    search: matchSearch,
    status: 'ACTIVE',
    page: 0,
    size: 50,
  });

  const approveMutation = useApproveCentralSubjectRequest();
  const matchMutation = useMatchCentralSubjectRequest();
  const rejectMutation = useRejectCentralSubjectRequest();

  const requests = useMemo(() => data?.content ?? [], [data]);
  const globalSubjects = useMemo(() => globalSubjectsPage?.content ?? [], [globalSubjectsPage]);

  const openApprove = (item: CentralSubjectRequestResponse) => {
    setActionError(null);
    setApproveTarget(item);
    setApproveCode(item.requestedCode);
    setApproveName(item.requestedName);
    setApproveContext(item.contextKey || 'COMMON');
    setApproveUnitType(item.unitType);
    setApproveNote('');
  };

  const openMatch = (item: CentralSubjectRequestResponse) => {
    setActionError(null);
    setMatchTarget(item);
    setMatchSearch(item.requestedCode);
    setMatchSubjectId('');
    setMatchNote('');
  };

  const openReject = (item: CentralSubjectRequestResponse) => {
    setActionError(null);
    setRejectTarget(item);
    setRejectReason('');
  };

  const handleApprove = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!approveTarget) return;
    setActionError(null);
    try {
      await approveMutation.mutateAsync({
        id: approveTarget.id,
        payload: {
          officialCode: approveCode.trim(),
          officialName: approveName.trim(),
          contextKey: approveContext.trim() || 'COMMON',
          defaultUnitType: approveUnitType,
          decisionNote: approveNote.trim() || null,
          expectedVersion: approveTarget.version,
        },
      });
      setBanner(`Approved request "${approveTarget.requestedCode}" and created global central subject.`);
      setApproveTarget(null);
    } catch (err) {
      setActionError(getAcademicErrorMessage(err, 'Unable to approve subject request.'));
    }
  };

  const handleMatch = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!matchTarget || !matchSubjectId) return;
    setActionError(null);
    try {
      await matchMutation.mutateAsync({
        id: matchTarget.id,
        payload: {
          centralSubjectId: Number(matchSubjectId),
          decisionNote: matchNote.trim() || null,
          expectedVersion: matchTarget.version,
        },
      });
      setBanner(`Matched request "${matchTarget.requestedCode}" to existing global subject.`);
      setMatchTarget(null);
    } catch (err) {
      setActionError(getAcademicErrorMessage(err, 'Unable to match subject request.'));
    }
  };

  const handleReject = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rejectTarget) return;
    setActionError(null);
    try {
      await rejectMutation.mutateAsync({
        id: rejectTarget.id,
        payload: {
          rejectionReason: rejectReason.trim(),
          expectedVersion: rejectTarget.version,
        },
      });
      setBanner(`Rejected request "${rejectTarget.requestedCode}".`);
      setRejectTarget(null);
    } catch (err) {
      setActionError(getAcademicErrorMessage(err, 'Unable to reject subject request.'));
    }
  };

  return (
    <div className="space-y-6">
      <PageHeader
        title="Global Subject Contribution Requests"
        subtitle="Review local subject and lab suggestions contributed by colleges. Approval adds a reusable global subject without altering existing college records or implying official university syllabus certification."
        actions={
          <div className="flex items-center gap-2">
            <StatusBadge
              label={`${pendingCount} Pending`}
              variant={pendingCount > 0 ? 'warning' : 'success'}
            />
            <Button type="button" variant="secondary" size="sm" onClick={() => refetch()}>
              Refresh
            </Button>
          </div>
        }
      />

      {banner && <Alert variant="success">{banner}</Alert>}
      {error && <Alert variant="error">{getAcademicErrorMessage(error, 'Failed to load subject requests.')}</Alert>}

      <Card>
        <div className="grid grid-cols-1 md:grid-cols-3 gap-4 mb-4">
          <Input
            label="Search Code or Name"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
            placeholder="Search requested code or name..."
          />
          <Select
            label="Status"
            value={statusFilter}
            onChange={(e) => {
              setStatusFilter(e.target.value as CentralSubjectRequestStatus | '');
              setPage(0);
            }}
            options={STATUS_FILTERS}
          />
          <Select
            label="Unit Type"
            value={unitTypeFilter}
            onChange={(e) => {
              setUnitTypeFilter(e.target.value as AcademicUnitType | '');
              setPage(0);
            }}
            options={UNIT_FILTERS}
          />
        </div>

        {isLoading ? (
          <p className="text-sm text-content-secondary py-6 text-center">Loading subject requests...</p>
        ) : requests.length === 0 ? (
          <EmptyState
            title="No subject requests found"
            description="No global catalog contribution requests match the current filters."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-line text-content-secondary uppercase">
                <tr>
                  <th className="py-2.5 pr-3">Requested Subject / Lab</th>
                  <th className="py-2.5 pr-3">Code</th>
                  <th className="py-2.5 pr-3">Unit</th>
                  <th className="py-2.5 pr-3">Originating College</th>
                  <th className="py-2.5 pr-3">Requests</th>
                  <th className="py-2.5 pr-3">Status</th>
                  <th className="py-2.5 pr-3">Resolution / Reviewer</th>
                  <th className="py-2.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {requests.map((item) => (
                  <tr key={item.id}>
                    <td className="py-2.5 pr-3">
                      <div className="font-semibold text-content-primary">{item.requestedName}</div>
                      <div className="text-[11px] text-content-secondary">
                        Submitted {new Date(item.createdAt).toLocaleDateString()}
                      </div>
                    </td>
                    <td className="py-2.5 pr-3 font-mono text-content-primary">{item.requestedCode}</td>
                    <td className="py-2.5 pr-3">
                      <StatusBadge label={item.unitType} variant="info" />
                    </td>
                    <td className="py-2.5 pr-3">
                      <div className="text-content-primary">
                        {item.originatingCollegeName ?? `College #${item.originatingCollegeId}`}
                      </div>
                      {item.originatingCollegeCode && (
                        <div className="text-[11px] font-mono text-content-secondary">
                          {item.originatingCollegeCode}
                        </div>
                      )}
                    </td>
                    <td className="py-2.5 pr-3 font-semibold text-content-primary">
                      {item.requestCount}
                    </td>
                    <td className="py-2.5 pr-3">
                      <StatusBadge label={item.status} variant={STATUS_BADGE_VARIANT[item.status]} />
                    </td>
                    <td className="py-2.5 pr-3 text-content-secondary">
                      {item.status === 'PENDING' ? (
                        <span>Awaiting Super Admin review</span>
                      ) : (
                        <div className="space-y-0.5">
                          {item.resolvedCentralSubjectCode && (
                            <div className="font-medium text-content-primary">
                              {item.resolvedCentralSubjectCode} — {item.resolvedCentralSubjectName}
                            </div>
                          )}
                          {item.rejectionReason && (
                            <div className="text-rose-400">Reason: {item.rejectionReason}</div>
                          )}
                          {item.decisionNote && <div>Note: {item.decisionNote}</div>}
                          <div className="text-[11px]">
                            {item.reviewedByEmail ?? `User #${item.reviewedByUserId}`}{' '}
                            {item.reviewedAt ? `• ${new Date(item.reviewedAt).toLocaleDateString()}` : ''}
                          </div>
                        </div>
                      )}
                    </td>
                    <td className="py-2.5 text-right whitespace-nowrap space-x-1.5">
                      {item.status === 'PENDING' && (
                        <>
                          <Button type="button" size="sm" onClick={() => openApprove(item)}>
                            Approve &amp; Create
                          </Button>
                          <Button
                            type="button"
                            size="sm"
                            variant="secondary"
                            onClick={() => openMatch(item)}
                          >
                            Match Existing
                          </Button>
                          <Button
                            type="button"
                            size="sm"
                            variant="danger"
                            onClick={() => openReject(item)}
                          >
                            Reject
                          </Button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        {data && data.totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between text-xs text-content-secondary">
            <span>
              Page {data.page + 1} of {data.totalPages} ({data.totalElements} total)
            </span>
            <div className="flex gap-2">
              <Button
                type="button"
                size="sm"
                variant="secondary"
                disabled={data.first}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </Button>
              <Button
                type="button"
                size="sm"
                variant="secondary"
                disabled={data.last}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </Button>
            </div>
          </div>
        )}
      </Card>

      <Modal
        isOpen={Boolean(approveTarget)}
        onClose={() => setApproveTarget(null)}
        title="Approve & Create Global Subject"
        description="Creates a global central subject without altering existing college records."
        size="md"
      >
        <form onSubmit={handleApprove} className="space-y-4">
          {actionError && <Alert variant="error">{actionError}</Alert>}
          <Input
            label="Global Code"
            required
            value={approveCode}
            onChange={(e) => setApproveCode(e.target.value)}
          />
          <Input
            label="Global Name"
            required
            value={approveName}
            onChange={(e) => setApproveName(e.target.value)}
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <Input
              label="Context Key"
              required
              value={approveContext}
              onChange={(e) => setApproveContext(e.target.value)}
            />
            <Select
              label="Default Unit Type"
              required
              value={approveUnitType}
              onChange={(e) => setApproveUnitType(e.target.value as AcademicUnitType)}
              options={UNIT_FILTERS.filter((u) => u.value !== '')}
            />
          </div>
          <Input
            label="Decision Note (Optional)"
            value={approveNote}
            onChange={(e) => setApproveNote(e.target.value)}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setApproveTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={approveMutation.isPending}>
              Approve &amp; Create Global
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(matchTarget)}
        onClose={() => setMatchTarget(null)}
        title="Match to Existing Global Subject"
        description="Links this contribution request to an existing global subject without altering college records."
        size="md"
      >
        <form onSubmit={handleMatch} className="space-y-4">
          {actionError && <Alert variant="error">{actionError}</Alert>}
          <Input
            label="Search Global Subjects"
            value={matchSearch}
            onChange={(e) => setMatchSearch(e.target.value)}
            placeholder="Search by code or name..."
          />
          <Select
            label="Target Global Subject"
            required
            value={matchSubjectId}
            onChange={(e) => setMatchSubjectId(e.target.value)}
            placeholder="Select an existing global subject"
            options={globalSubjects.map((s) => ({
              value: String(s.id),
              label: `${s.officialCode} — ${s.officialName} (${s.contextKey})`,
            }))}
          />
          <Input
            label="Decision Note (Optional)"
            value={matchNote}
            onChange={(e) => setMatchNote(e.target.value)}
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setMatchTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={matchMutation.isPending}>
              Match Subject
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        isOpen={Boolean(rejectTarget)}
        onClose={() => setRejectTarget(null)}
        title="Reject Subject Request"
        description="Provide a reason for rejecting this global catalog contribution request."
        size="md"
      >
        <form onSubmit={handleReject} className="space-y-4">
          {actionError && <Alert variant="error">{actionError}</Alert>}
          <Input
            label="Rejection Reason"
            required
            value={rejectReason}
            onChange={(e) => setRejectReason(e.target.value)}
            placeholder="Explain why this suggestion is not added to the global catalog..."
          />
          <div className="flex justify-end gap-2">
            <Button type="button" variant="secondary" onClick={() => setRejectTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="danger" isLoading={rejectMutation.isPending}>
              Reject Request
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
};
