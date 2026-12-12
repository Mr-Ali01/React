import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useState } from 'react';
import { Eye, Plus, RotateCcw } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, StatusBadge } from '@/components/dashboard';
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
import {
  getBatchSectionMentorError,
  useCreateMentor,
  useMentors,
  useUpdateMentor,
} from '@/hooks/useBatchSectionMentor';
import type { MentorResponse, MentorStatus } from '@/types/batchSectionMentor';

const STATUS_OPTIONS = [
  { value: '', label: 'All Statuses' },
  { value: 'ACTIVE', label: 'Active' },
  { value: 'INACTIVE', label: 'Inactive' },
];

export const MentorsDirectoryPage: React.FC = () => {
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<MentorStatus | ''>('');
  const [page, setPage] = useState(0);
  const pageSize = 20;

  const { data: mentorsPage, isLoading, isError, error, refetch } = useMentors({
    search,
    status: statusFilter,
    page,
    size: pageSize,
  });

  const [createOpen, setCreateOpen] = useState(false);
  const [selectedMentor, setSelectedMentor] = useState<MentorResponse | null>(null);

  // Create form
  const [staffCode, setStaffCode] = useState('');
  const [fullName, setFullName] = useState('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [department, setDepartment] = useState('');
  const [createError, setCreateError] = useState<string | null>(null);

  // Edit form
  const [editStaffCode, setEditStaffCode] = useState('');
  const [editFullName, setEditFullName] = useState('');
  const [editEmail, setEditEmail] = useState('');
  const [editPhone, setEditPhone] = useState('');
  const [editDepartment, setEditDepartment] = useState('');
  const [editStatus, setEditStatus] = useState<MentorStatus>('ACTIVE');
  const [editError, setEditError] = useState<string | null>(null);

  const createMutation = useCreateMentor();
  const updateMutation = useUpdateMentor();

  useEffect(() => {
    if (selectedMentor) {
      setEditStaffCode(selectedMentor.staffCode);
      setEditFullName(selectedMentor.fullName);
      setEditEmail(selectedMentor.email ?? '');
      setEditPhone(selectedMentor.phone ?? '');
      setEditDepartment(selectedMentor.department ?? '');
      setEditStatus(selectedMentor.status);
      setEditError(null);
    }
  }, [selectedMentor]);

  const feedback = useFormFeedback(createOpen || Boolean(selectedMentor));

  const handleCreateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCreateError(null);
    if (!staffCode.trim() || !fullName.trim()) {
      setCreateError('Staff code and full name are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const created = requireSavedResponse(await createMutation.mutateAsync({
        staffCode: staffCode.trim(),
        fullName: fullName.trim(),
        email: email.trim() || null,
        phone: phone.trim() || null,
        department: department.trim() || null,
      }));
      await feedback.saved('Mentor created successfully', created.fullName);
      setCreateOpen(false);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to create mentor.');
      if (await feedback.failed(err, 'Unable to save mentor', message)) {
        setCreateError(message);
      }
    } finally {
      feedback.end();
    }
  };

  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedMentor) return;
    setEditError(null);
    if (!editStaffCode.trim() || !editFullName.trim()) {
      setEditError('Staff code and full name are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const updated = requireSavedResponse(await updateMutation.mutateAsync({
        mentorId: selectedMentor.id,
        payload: {
          staffCode: editStaffCode.trim(),
          fullName: editFullName.trim(),
          email: editEmail.trim() || null,
          phone: editPhone.trim() || null,
          department: editDepartment.trim() || null,
          status: editStatus,
          expectedVersion: selectedMentor.version,
        },
      }));
      await feedback.saved('Mentor updated successfully', updated.fullName);
      setSelectedMentor(null);
    } catch (err) {
      const message = getBatchSectionMentorError(err, 'Failed to update mentor.');
      if (await feedback.failed(err, 'Unable to save mentor', message)) {
        setEditError(message);
      }
    } finally {
      feedback.end();
    }
  };

  const items = mentorsPage?.content ?? [];
  const totalPages = mentorsPage?.totalPages ?? 0;

  return (
    <PageContainer
      title="Mentor Directory"
      subtitle="Manage college-scoped faculty mentors reusable across sections and batches."
      breadcrumbs={[{ label: 'Academic Management' }, { label: 'Mentors' }]}
      actions={
        <Button
          type="button"
          onClick={() => {
            setStaffCode('');
            setFullName('');
            setEmail('');
            setPhone('');
            setDepartment('');
            setCreateError(null);
            setCreateOpen(true);
          }}
        >
          <Plus className="h-4 w-4 mr-1.5" />
          Add Mentor
        </Button>
      }
    >
      <div className="space-y-6">
        <Card>
          <div className="p-4 flex flex-col md:flex-row gap-3 items-stretch md:items-end justify-between border-b border-slate-200 dark:border-slate-800">
            <div className="flex-1 min-w-[220px]">
              <Input
                label="Search Mentors"
                placeholder="Search by staff code, name, or department..."
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(0);
                }}
              />
            </div>
            <div className="w-full md:w-52">
              <Select
                label="Status"
                options={STATUS_OPTIONS}
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as MentorStatus | '');
                  setPage(0);
                }}
              />
            </div>
            <Button
              type="button"
              variant="secondary"
              onClick={() => {
                setSearch('');
                setStatusFilter('');
                setPage(0);
              }}
            >
              <RotateCcw className="h-4 w-4 mr-1.5" />
              Reset
            </Button>
          </div>

          {isLoading ? (
            <div className="p-10 flex justify-center">
              <LoadingSpinner text="Loading mentors..." />
            </div>
          ) : isError ? (
            <div className="p-6">
              <ErrorState
                title="Unable to load mentors"
                message={getBatchSectionMentorError(error, 'Failed to fetch mentors.')}
                onRetry={() => refetch()}
              />
            </div>
          ) : items.length === 0 ? (
            <div className="p-6">
              <EmptyState
                title="No mentors found"
                description="Add faculty mentors to allocate them across section roll number ranges."
              />
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800 text-sm">
                <thead className="bg-slate-50 dark:bg-slate-900/50">
                  <tr>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Staff Code</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Name</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Department</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Contact</th>
                    <th className="px-4 py-3 text-left font-medium text-slate-600 dark:text-slate-300">Status</th>
                    <th className="px-4 py-3 text-right font-medium text-slate-600 dark:text-slate-300">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                  {items.map((m) => (
                    <tr key={m.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                      <td className="px-4 py-3 font-mono font-medium">{m.staffCode}</td>
                      <td className="px-4 py-3 font-medium">{m.fullName}</td>
                      <td className="px-4 py-3 text-slate-600 dark:text-slate-300">{m.department ?? '—'}</td>
                      <td className="px-4 py-3 text-xs text-slate-500">
                        <div>{m.email ?? '—'}</div>
                        <div>{m.phone ?? ''}</div>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge variant={m.status === 'ACTIVE' ? 'success' : 'neutral'} label={m.status} />
                      </td>
                      <td className="px-4 py-3 text-right">
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          onClick={() => setSelectedMentor(m)}
                        >
                          <Eye className="h-3.5 w-3.5 mr-1" />
                          View
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {totalPages > 1 && (
            <div className="px-4 py-3 flex items-center justify-between border-t border-slate-200 dark:border-slate-800 text-sm">
              <span className="text-slate-500 dark:text-slate-400">
                Page {page + 1} of {totalPages} ({mentorsPage?.totalElements ?? 0} total)
              </span>
              <div className="flex items-center gap-2">
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={page === 0}
                  onClick={() => setPage((p) => Math.max(0, p - 1))}
                >
                  Previous
                </Button>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  disabled={page + 1 >= totalPages}
                  onClick={() => setPage((p) => p + 1)}
                >
                  Next
                </Button>
              </div>
            </div>
          )}
        </Card>
      </div>

      {/* Add Mentor Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Add Mentor"
        description="Register a faculty mentor in the college directory."
        size="md"
      >
        <form onSubmit={handleCreateSubmit} className="space-y-4">
          {createError && <Alert variant="error">{createError}</Alert>}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Staff Code"
              placeholder="e.g. FAC-101"
              value={staffCode}
              onChange={(e) => setStaffCode(e.target.value)}
              required
            />
            <Input
              label="Department"
              placeholder="e.g. Computer Science"
              value={department}
              onChange={(e) => setDepartment(e.target.value)}
            />
          </div>
          <Input
            label="Full Name"
            placeholder="e.g. Dr. Ananya Rao"
            value={fullName}
            onChange={(e) => setFullName(e.target.value)}
            required
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
            <Input
              label="Phone"
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || createMutation.isPending}>
              {createMutation.isPending ? 'Saving...' : 'Add Mentor'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Edit Mentor Modal */}
      <Modal
        formFeedback={feedback}
        isOpen={selectedMentor !== null}
        onClose={() => setSelectedMentor(null)}
        title={selectedMentor ? `Mentor — ${selectedMentor.staffCode}` : 'Mentor Details'}
        size="md"
      >
        <form onSubmit={handleUpdateSubmit} className="space-y-4">
          {editError && <Alert variant="error">{editError}</Alert>}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Staff Code"
              value={editStaffCode}
              onChange={(e) => setEditStaffCode(e.target.value)}
              required
            />
            <Select
              label="Status"
              options={[
                { value: 'ACTIVE', label: 'Active' },
                { value: 'INACTIVE', label: 'Inactive' },
              ]}
              value={editStatus}
              onChange={(e) => setEditStatus(e.target.value as MentorStatus)}
            />
          </div>
          <Input
            label="Full Name"
            value={editFullName}
            onChange={(e) => setEditFullName(e.target.value)}
            required
          />
          <Input
            label="Department"
            value={editDepartment}
            onChange={(e) => setEditDepartment(e.target.value)}
          />
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              value={editEmail}
              onChange={(e) => setEditEmail(e.target.value)}
            />
            <Input
              label="Phone"
              value={editPhone}
              onChange={(e) => setEditPhone(e.target.value)}
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setSelectedMentor(null)}>
              Cancel
            </Button>
            <Button type="submit" disabled={feedback.busy || Boolean(feedback.reconciliationMessage) || updateMutation.isPending}>
              {updateMutation.isPending ? 'Saving...' : 'Save Changes'}
            </Button>
          </div>
        </form>
      </Modal>
    </PageContainer>
  );
};
