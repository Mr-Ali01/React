import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BookOpen,
  Download,
  Edit3,
  Eye,
  FileText,
  GraduationCap,
  History,
  Plus,
  Trash2,
  Upload,
  User as UserIcon,
} from 'lucide-react';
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
import { studentService } from '@/services/studentService';
import { canPreviewStudentDocument, StudentDocumentPreviewModal } from '@/components/students/StudentDocumentPreviewModal';
import {
  getStudentErrorMessage,
  useAllocateSemesterElectives,
  useCorrectHallTicket,
  useDeleteStudentDocument,
  useEnrollmentSemesters,
  useSemesterAllocationPreview,
  useStudentProfile,
  useUpdateStudentProfile,
  useUploadStudentDocument,
} from '@/hooks/useStudents';
import type { StudentEnrollmentSummaryResponse, StudentGender } from '@/types/students';

type ProfileTab = 'personal' | 'enrollments' | 'documents' | 'timeline';

const GENDER_OPTIONS = [
  { value: '', label: 'Not specified' },
  { value: 'MALE', label: 'Male' },
  { value: 'FEMALE', label: 'Female' },
  { value: 'OTHER', label: 'Other' },
  { value: 'PREFER_NOT_TO_SAY', label: 'Prefer not to say' },
];

export const StudentProfilePage: React.FC = () => {
  const { studentId } = useParams<{ studentId: string }>();
  const navigate = useNavigate();
  const parsedId = Number(studentId) || 0;

  const { data: profile, isLoading, isError, error, refetch } = useStudentProfile(parsedId);

  const [activeTab, setActiveTab] = useState<ProfileTab>('personal');
  const [bannerMsg, setBannerMsg] = useState<string | null>(null);
  const [editOpen, setEditOpen] = useState(false);

  // Edit profile state
  const [fullName, setFullName] = useState('');
  const [dateOfBirth, setDateOfBirth] = useState('');
  const [gender, setGender] = useState<StudentGender | ''>('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [guardianName, setGuardianName] = useState('');
  const [guardianPhone, setGuardianPhone] = useState('');
  const [addressLine, setAddressLine] = useState('');
  const [univRegNo, setUnivRegNo] = useState('');
  const [editError, setEditError] = useState<string | null>(null);

  // Hall Ticket correction state
  const [htTarget, setHtTarget] = useState<StudentEnrollmentSummaryResponse | null>(null);
  const [newHallTicket, setNewHallTicket] = useState('');
  const [htReason, setHtReason] = useState('');
  const [htError, setHtError] = useState<string | null>(null);

  // Semester subject & elective modal state
  const [subjectsTarget, setSubjectsTarget] = useState<StudentEnrollmentSummaryResponse | null>(null);
  const [selectedElectiveIds, setSelectedElectiveIds] = useState<number[]>([]);
  const [electiveError, setElectiveError] = useState<string | null>(null);

  // Document upload state
  const [docType, setDocType] = useState('ID_PROOF');
  const [docFile, setDocFile] = useState<File | null>(null);
  const [docError, setDocError] = useState<string | null>(null);
  const [previewDocumentId, setPreviewDocumentId] = useState<number | null>(null);
  const docInput = useRef<HTMLInputElement>(null);
  const uploadFeedback = useFormFeedback();
  const previewDocument = activeTab === 'documents'
    ? profile?.documents.find((doc) => doc.id === previewDocumentId)
    : undefined;

  useEffect(() => setPreviewDocumentId(null), [parsedId, activeTab]);

  const updateMutation = useUpdateStudentProfile();
  const correctHtMutation = useCorrectHallTicket();
  const uploadDocMutation = useUploadStudentDocument();
  const deleteDocMutation = useDeleteStudentDocument();
  const allocateElectivesMutation = useAllocateSemesterElectives();
  const { data: enrollmentSemesters, isLoading: semestersLoading, error: semestersError } = useEnrollmentSemesters(
    subjectsTarget?.id ?? null
  );
  const activeSemesterEnrollment = enrollmentSemesters?.[enrollmentSemesters.length - 1] ?? null;
  const { data: electivePreview, error: electivePreviewError } = useSemesterAllocationPreview(
    subjectsTarget?.batchId ?? null,
    activeSemesterEnrollment?.semesterNumber ?? null
  );

  useEffect(() => {
    if (profile) {
      setFullName(profile.fullName);
      setDateOfBirth(profile.dateOfBirth ?? '');
      setGender(profile.gender ?? '');
      setEmail(profile.email ?? '');
      setPhone(profile.phone ?? '');
      setGuardianName(profile.guardianName ?? '');
      setGuardianPhone(profile.guardianPhone ?? '');
      setAddressLine(profile.addressLine ?? '');
      setUnivRegNo(profile.universityRegistrationNumber ?? '');
    }
  }, [profile]);

  const feedback = useFormFeedback(editOpen || htTarget !== null);

  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile) return;
    setEditError(null);
    if (!fullName.trim()) {
      setEditError('Full name is required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      requireSavedResponse(await updateMutation.mutateAsync({
        studentId: profile.id,
        payload: {
          fullName: fullName.trim(),
          dateOfBirth: dateOfBirth || null,
          gender: (gender || null) as StudentGender | null,
          email: email.trim() || null,
          phone: phone.trim() || null,
          guardianName: guardianName.trim() || null,
          guardianPhone: guardianPhone.trim() || null,
          addressLine: addressLine.trim() || null,
          universityRegistrationNumber: univRegNo.trim() || null,
          expectedVersion: profile.version,
        },
      }));
      await feedback.saved('Student profile updated successfully');
      setEditOpen(false);
    } catch (err) {
      const message = getStudentErrorMessage(err, 'Failed to update student profile.');
      if (await feedback.failed(err, 'Unable to update student profile', message)) setEditError(message);
    } finally {
      feedback.end();
    }
  };

  const handleCorrectHallTicket = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!htTarget) return;
    setHtError(null);
    if (!newHallTicket.trim() || !htReason.trim()) {
      setHtError('New Hall Ticket Number and correction reason are required.');
      return;
    }
    if (!feedback.begin()) return;
    try {
      const updated = requireSavedResponse(await correctHtMutation.mutateAsync({
        enrollmentId: htTarget.id,
        payload: {
          hallTicketNumber: newHallTicket,
          reason: htReason.trim(),
          expectedVersion: htTarget.version,
        },
      }));
      await feedback.saved('Hall Ticket Number corrected', updated.hallTicketNumber ?? undefined);
      setHtTarget(null);
    } catch (err) {
      const message = getStudentErrorMessage(err, 'Failed to correct Hall Ticket Number.');
      if (await feedback.failed(err, 'Unable to correct Hall Ticket Number', message)) setHtError(message);
    } finally {
      feedback.end();
    }
  };

  const handleUploadDoc = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!profile) return;
    setDocError(null);
    if (!docFile || !docType.trim()) {
      setDocError('Document type and file are required.');
      return;
    }
    if (!uploadFeedback.begin()) return;
    try {
      requireSavedResponse(await uploadDocMutation.mutateAsync({
        studentId: profile.id,
        documentType: docType.trim(),
        file: docFile,
      }));
      setDocFile(null);
      if (docInput.current) docInput.current.value = '';
      await uploadFeedback.saved('Document uploaded successfully');
    } catch (err) {
      const message = getStudentErrorMessage(err, 'Failed to upload document.');
      if (await uploadFeedback.failed(err, 'Unable to upload document', message)) setDocError(message);
    } finally {
      uploadFeedback.end();
    }
  };

  const handleDeleteDoc = async (documentId: number) => {
    if (!profile) return;
    setDocError(null);
    try {
      await deleteDocMutation.mutateAsync({ studentId: profile.id, documentId });
      setBannerMsg('Document removed.');
    } catch (err) {
      setDocError(getStudentErrorMessage(err, 'Failed to remove document.'));
    }
  };

  if (isLoading) {
    return (
      <PageContainer title="Student Profile" breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Student Profile' }]}>
        <div className="py-12 flex justify-center">
          <LoadingSpinner text="Loading student profile..." />
        </div>
      </PageContainer>
    );
  }

  if (isError || !profile) {
    return (
      <PageContainer title="Student Profile" breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Student Profile' }]}>
        <ErrorState
          title="Unable to load student profile"
          message={getStudentErrorMessage(error, 'Student profile not found.')}
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const primaryEnrollment = profile.enrollments[0] ?? null;

  return (
    <PageContainer
      title="Student Profile"
      subtitle="Personal details, guardian information, academic placement, documents, and audit timeline."
      breadcrumbs={[
        { label: 'Students', href: '/college/students' },
        { label: profile.studentCode ? `Student Profile (${profile.studentCode})` : 'Student Profile' },
      ]}
      actions={
        <div className="flex items-center gap-2">
          <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
            <ArrowLeft className="h-4 w-4 mr-1.5" />
            Back to Directory
          </Button>
          <Button type="button" onClick={() => setEditOpen(true)}>
            <Edit3 className="h-4 w-4 mr-1.5" />
            Edit Profile
          </Button>
        </div>
      }
    >
      <div className="space-y-6">
        {bannerMsg && (
          <Alert variant="success">
            <div className="flex items-center justify-between gap-2">
              <span>{bannerMsg}</span>
              <button type="button" onClick={() => setBannerMsg(null)} className="text-xs underline">
                Dismiss
              </button>
            </div>
          </Alert>
        )}

        {/* Header Summary Card */}
        <Card>
          <div className="p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4">
            <div className="space-y-1.5">
              <div className="flex flex-wrap items-center gap-2">
                <h2 className="text-xl font-semibold text-slate-900 dark:text-slate-100">
                  {profile.fullName}
                </h2>
                <StatusBadge
                  variant={profile.status === 'ACTIVE' ? 'success' : 'neutral'}
                  label={profile.status}
                />
              </div>
              <div className="flex flex-wrap gap-x-6 gap-y-1 text-sm text-slate-600 dark:text-slate-300">
                <span>
                  Student ID:{' '}
                  <strong className="font-mono">{profile.studentCode ?? 'Pending Final Registration'}</strong>
                </span>
                <span>
                  Hall Ticket No.:{' '}
                  <strong className="font-mono">{primaryEnrollment?.hallTicketNumber ?? '—'}</strong>
                </span>
                {profile.email && <span>Email: {profile.email}</span>}
                {profile.phone && <span>Phone: {profile.phone}</span>}
              </div>
            </div>

            {primaryEnrollment && (
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-sm border-t lg:border-t-0 lg:border-l border-slate-200 dark:border-slate-800 pt-3 lg:pt-0 lg:pl-6">
                <div>
                  <div className="text-xs text-slate-500">Course</div>
                  <div className="font-semibold">{primaryEnrollment.courseCode}</div>
                </div>
                <div>
                  <div className="text-xs text-slate-500">Batch</div>
                  <div className="font-semibold">{primaryEnrollment.batchCode}</div>
                </div>
                <div>
                  <div className="text-xs text-slate-500">Section</div>
                  <div className="font-semibold">{primaryEnrollment.sectionCode ?? '—'}</div>
                </div>
                <div>
                  <div className="text-xs text-slate-500">Current Semester</div>
                  <div className="font-semibold">Semester {primaryEnrollment.currentSemesterNumber}</div>
                </div>
              </div>
            )}
          </div>
        </Card>

        {/* Navigation Tabs */}
        <div className="flex flex-wrap gap-2 border-b border-slate-200 dark:border-slate-800 pb-2">
          {(
            [
              { id: 'personal', label: 'Personal & Guardians', icon: UserIcon },
              { id: 'enrollments', label: `Academic Placement (${profile.enrollments.length})`, icon: GraduationCap },
              { id: 'documents', label: `Documents (${profile.documents.length})`, icon: FileText },
              { id: 'timeline', label: `Activity Timeline (${profile.lifecycleEvents.length})`, icon: History },
            ] as const
          ).map((t) => {
            const Icon = t.icon;
            const active = activeTab === t.id;
            return (
              <Button
                key={t.id}
                type="button"
                variant={active ? 'primary' : 'secondary'}
                size="sm"
                onClick={() => setActiveTab(t.id)}
              >
                <Icon className="h-3.5 w-3.5 mr-1.5" />
                {t.label}
              </Button>
            );
          })}
        </div>

        {/* Personal & Guardians Tab */}
        {activeTab === 'personal' && (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <Card title="Personal & Contact Information">
              <dl className="p-4 grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
                <div>
                  <dt className="text-xs text-slate-500">Full Name</dt>
                  <dd className="font-medium">{profile.fullName}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">Date of Birth</dt>
                  <dd className="font-medium">{profile.dateOfBirth ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">Gender</dt>
                  <dd className="font-medium">{profile.gender ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">University Reg. No.</dt>
                  <dd className="font-mono font-medium">{profile.universityRegistrationNumber ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">Email</dt>
                  <dd className="font-medium">{profile.email ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">Mobile / Phone</dt>
                  <dd className="font-medium">{profile.phone ?? '—'}</dd>
                </div>
              </dl>
            </Card>

            <Card title="Guardian & Address Information">
              <dl className="p-4 grid grid-cols-1 sm:grid-cols-2 gap-4 text-sm">
                <div>
                  <dt className="text-xs text-slate-500">Guardian Name</dt>
                  <dd className="font-medium">{profile.guardianName ?? '—'}</dd>
                </div>
                <div>
                  <dt className="text-xs text-slate-500">Guardian Phone</dt>
                  <dd className="font-medium">{profile.guardianPhone ?? '—'}</dd>
                </div>
                <div className="sm:col-span-2">
                  <dt className="text-xs text-slate-500">Address</dt>
                  <dd className="font-medium">{profile.addressLine ?? '—'}</dd>
                </div>
              </dl>
            </Card>
          </div>
        )}

        {/* Academic Placement & Enrollments Tab */}
        {activeTab === 'enrollments' && (
          <Card title="Course Enrollments & Hall Ticket Numbers">
            <div className="px-4 pt-3 flex justify-end">
              <Button
                type="button"
                size="sm"
                onClick={() => navigate(`/college/students/register?studentId=${profile.id}`)}
              >
                <Plus className="h-4 w-4 mr-1" />
                Add Course Enrollment
              </Button>
            </div>
            {profile.enrollments.length === 0 ? (
              <div className="p-6">
                <EmptyState
                  title="No course enrollments yet"
                  description="Start a new course enrollment for this student using the Add Course Enrollment button."
                />
              </div>
            ) : (
              <div className="p-4 space-y-4">
                {profile.enrollments.map((enr) => (
                  <div
                    key={enr.id}
                    className="rounded-lg border border-slate-200 dark:border-slate-800 p-4 flex flex-col md:flex-row md:items-center justify-between gap-4"
                  >
                    <div className="space-y-1 text-sm">
                      <div className="flex flex-wrap items-center gap-2">
                        <span className="font-semibold text-base">
                          {enr.courseCode} — {enr.courseName}
                        </span>
                        <StatusBadge
                          variant={enr.lifecycleStatus === 'ACTIVE' ? 'success' : 'neutral'}
                          label={enr.lifecycleStatus}
                        />
                      </div>
                      <div className="text-slate-600 dark:text-slate-300 flex flex-wrap gap-x-5 gap-y-1">
                        <span>
                          Hall Ticket: <strong className="font-mono">{enr.hallTicketNumber ?? '—'}</strong>
                        </span>
                        <span>Batch: {enr.batchCode}</span>
                        <span>Section: {enr.sectionCode ?? 'Unassigned'}</span>
                        <span>Roll No.: {enr.sectionRollNumber ?? '—'}</span>
                        <span>Academic Year: {enr.academicYearCode}</span>
                        <span>
                          Curriculum: v{enr.curriculumVersionNumber} ({enr.curriculumVersionLabel})
                        </span>
                        <span>Current Semester: {enr.currentSemesterNumber}</span>
                      </div>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {enr.lifecycleStatus === 'DRAFT' ? (
                        <Button
                          type="button"
                          size="sm"
                          onClick={() =>
                            navigate(
                              `/college/students/register?studentId=${profile.id}&draftEnrollmentId=${enr.id}`
                            )
                          }
                        >
                          Complete Draft
                        </Button>
                      ) : (
                        <>
                          <Button
                            type="button"
                            variant="secondary"
                            size="sm"
                            onClick={() => {
                              setSubjectsTarget(enr);
                              setSelectedElectiveIds([]);
                              setElectiveError(null);
                            }}
                          >
                            <BookOpen className="h-4 w-4 mr-1" />
                            Semester Subjects
                          </Button>
                          <Button
                            type="button"
                            variant="secondary"
                            size="sm"
                            onClick={() => {
                              setHtTarget(enr);
                              setNewHallTicket(enr.hallTicketNumber ?? '');
                              setHtReason('');
                              setHtError(null);
                            }}
                          >
                            Correct Hall Ticket
                          </Button>
                        </>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        )}

        {/* Documents Tab */}
        {activeTab === 'documents' && (
          <div className="space-y-4">
            <Card title="Upload Student Document">
              <form onSubmit={handleUploadDoc} className="p-4 space-y-3">
                {docError && <Alert variant="error">{docError}</Alert>}
                {uploadFeedback.reconciliationMessage && <Alert variant="warning">{uploadFeedback.reconciliationMessage}</Alert>}
                <div className="grid grid-cols-1 md:grid-cols-3 gap-3 items-end">
                  <Input
                    label="Document Type"
                    placeholder="e.g. ID_PROOF, MARKSHEET, TC"
                    value={docType}
                    onChange={(e) => setDocType(e.target.value)}
                    required
                  />
                  <div>
                    <label htmlFor="student-document-file" className="block text-xs font-medium text-slate-600 dark:text-slate-300 mb-1">
                      File (PDF, JPG, PNG — max 10 MB)
                    </label>
                    <input
                      id="student-document-file"
                      ref={docInput}
                      type="file"
                      accept=".pdf,.jpg,.jpeg,.png"
                      onChange={(e) => setDocFile(e.target.files?.[0] ?? null)}
                      className="block w-full text-sm text-slate-600 dark:text-slate-300"
                    />
                  </div>
                  <div className="flex justify-end">
                    <Button type="submit" disabled={uploadFeedback.busy || !!uploadFeedback.reconciliationMessage}>
                      <Upload className="h-4 w-4 mr-1.5" />
                      {uploadDocMutation.isPending ? 'Uploading...' : 'Upload Document'}
                    </Button>
                  </div>
                </div>
              </form>
            </Card>

            <Card title="Uploaded Documents">
              {profile.documents.length === 0 ? (
                <div className="p-6">
                  <EmptyState
                    title="No documents uploaded"
                    description="Upload verified student identity or academic documents above."
                  />
                </div>
              ) : (
                <div className="divide-y divide-slate-200 dark:divide-slate-800">
                  {profile.documents.map((doc) => (
                    <div
                      key={doc.id}
                      className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-sm"
                    >
                      <div>
                        <div className="font-medium">{doc.originalFilename}</div>
                        <div className="text-xs text-slate-500">
                          {doc.documentType} • {Math.round(doc.fileSizeBytes / 1024)} KB • {doc.mimeType}
                        </div>
                      </div>
                       <div className="flex flex-wrap items-center gap-2">
                         {canPreviewStudentDocument(doc.mimeType) && (
                           <Button type="button" size="sm" onClick={() => setPreviewDocumentId(doc.id)}
                             aria-label={`View Document: ${doc.originalFilename}`}>
                             <Eye className="h-3.5 w-3.5 mr-1" />
                             View Document
                           </Button>
                         )}
                        <a
                          href={studentService.getDocumentDownloadUrl(profile.id, doc.id)}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center rounded-md border border-slate-300 dark:border-slate-700 px-2.5 py-1.5 text-xs font-medium hover:bg-slate-50 dark:hover:bg-slate-800"
                        >
                          <Download className="h-3.5 w-3.5 mr-1" />
                          Download
                        </a>
                        <Button
                          type="button"
                          variant="secondary"
                          size="sm"
                          disabled={deleteDocMutation.isPending}
                          onClick={() => handleDeleteDoc(doc.id)}
                        >
                          <Trash2 className="h-3.5 w-3.5 mr-1" />
                          Remove
                        </Button>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </Card>
            {previewDocument && (
              <StudentDocumentPreviewModal document={previewDocument} onClose={() => setPreviewDocumentId(null)} />
            )}
          </div>
        )}

        {/* Activity Timeline Tab */}
        {activeTab === 'timeline' && (
          <Card title="Lifecycle & Audit Activity">
            {profile.lifecycleEvents.length === 0 ? (
              <div className="p-6">
                <EmptyState
                  title="No lifecycle activity recorded yet"
                  description="Profile updates, Hall Ticket corrections, and enrollment transitions appear here."
                />
              </div>
            ) : (
              <div className="divide-y divide-slate-200 dark:divide-slate-800">
                {profile.lifecycleEvents.map((ev) => (
                  <div key={ev.id} className="p-4 text-sm flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                    <div>
                      <div className="font-medium">{ev.eventType}</div>
                      {(ev.fromValue || ev.toValue) && (
                        <div className="text-xs font-mono text-slate-500">
                          {ev.fromValue ?? '—'} → {ev.toValue ?? '—'}
                        </div>
                      )}
                      {ev.reason && <div className="text-xs text-slate-600 dark:text-slate-300">{ev.reason}</div>}
                    </div>
                    <div className="text-xs text-slate-400">{ev.createdAt}</div>
                  </div>
                ))}
              </div>
            )}
          </Card>
        )}
      </div>

      {/* Edit Profile Modal */}
      <Modal
        isOpen={editOpen}
        onClose={() => setEditOpen(false)}
        formFeedback={feedback}
        title="Edit Student Profile"
        description="Update personal, contact, guardian, and address information."
        size="lg"
      >
        <form onSubmit={handleUpdateSubmit} className="space-y-4">
          {editError && <Alert variant="error">{editError}</Alert>}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Full Name"
              value={fullName}
              onChange={(e) => setFullName(e.target.value)}
              required
            />
            <Input
              label="University Registration No."
              value={univRegNo}
              onChange={(e) => setUnivRegNo(e.target.value)}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Date of Birth"
              type="date"
              value={dateOfBirth}
              onChange={(e) => setDateOfBirth(e.target.value)}
            />
            <Select
              label="Gender"
              options={GENDER_OPTIONS}
              value={gender}
              onChange={(e) => setGender(e.target.value as StudentGender | '')}
            />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
            <Input label="Phone" value={phone} onChange={(e) => setPhone(e.target.value)} />
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <Input
              label="Guardian Name"
              value={guardianName}
              onChange={(e) => setGuardianName(e.target.value)}
            />
            <Input
              label="Guardian Phone"
              value={guardianPhone}
              onChange={(e) => setGuardianPhone(e.target.value)}
            />
          </div>
          <Input
            label="Address"
            value={addressLine}
            onChange={(e) => setAddressLine(e.target.value)}
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setEditOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={updateMutation.isPending || feedback.busy} disabled={Boolean(feedback.reconciliationMessage)}>
              {updateMutation.isPending ? 'Saving...' : 'Save Changes'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Audited Hall Ticket Correction Modal */}
      <Modal
        isOpen={htTarget !== null}
        onClose={() => setHtTarget(null)}
        formFeedback={feedback}
        title="Correct Hall Ticket Number"
        description={
          htTarget
            ? `Enrollment: ${htTarget.courseCode} (${htTarget.batchCode}). Corrections are audited.`
            : undefined
        }
        size="md"
      >
        <form onSubmit={handleCorrectHallTicket} className="space-y-4">
          {htError && <Alert variant="error">{htError}</Alert>}
          <Input
            label="New Hall Ticket Number"
            value={newHallTicket}
            onChange={(e) => setNewHallTicket(e.target.value)}
            required
          />
          <Input
            label="Reason for Correction"
            placeholder="e.g. Typo in admission register"
            value={htReason}
            onChange={(e) => setHtReason(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="secondary" onClick={() => setHtTarget(null)}>
              Cancel
            </Button>
            <Button type="submit" isLoading={correctHtMutation.isPending || feedback.busy} disabled={Boolean(feedback.reconciliationMessage)}>
              {correctHtMutation.isPending ? 'Updating...' : 'Confirm Correction'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Semester Subjects & Elective Completion Modal */}
      <Modal
        isOpen={subjectsTarget !== null}
        onClose={() => setSubjectsTarget(null)}
        title="Semester Subject Allocations"
        description={
          subjectsTarget
            ? `${subjectsTarget.courseCode} — Batch ${subjectsTarget.batchCode}`
            : undefined
        }
        size="lg"
      >
        {semestersLoading ? (
          <div className="py-8 flex justify-center">
            <LoadingSpinner />
          </div>
        ) : semestersError ? (
          <Alert variant="error">
            {getStudentErrorMessage(semestersError, 'Unable to load semester subject allocations.')}
          </Alert>
        ) : !enrollmentSemesters || enrollmentSemesters.length === 0 ? (
          <EmptyState
            title="No semester subject allocations yet"
            description="Admitted students without initial semester enrollment receive subject allocations once enrolled."
          />
        ) : (
          <div className="space-y-4">
            {electiveError && <Alert variant="error">{electiveError}</Alert>}
            {activeSemesterEnrollment?.electiveSelectionStatus === 'PENDING_SELECTION' && electivePreviewError && (
              <Alert variant="error">
                {getStudentErrorMessage(electivePreviewError, 'Unable to load elective options.')}
              </Alert>
            )}
            {enrollmentSemesters.map((sem) => (
              <div key={sem.id} className="rounded-lg border border-slate-200 dark:border-slate-800 p-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="font-semibold">
                    Semester {sem.semesterNumber} ({sem.academicYearCode ?? '—'})
                  </div>
                  <StatusBadge
                    variant={sem.electiveSelectionStatus === 'COMPLETED' ? 'success' : 'warning'}
                    label={`Electives: ${sem.electiveSelectionStatus}`}
                  />
                </div>
                <div className="overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="text-xs uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800">
                      <tr>
                        <th className="py-1.5 pr-3">Code</th>
                        <th className="py-1.5 pr-3">Subject</th>
                        <th className="py-1.5 pr-3">Credits</th>
                        <th className="py-1.5">Source</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                      {sem.subjectAllocations.map((sub) => (
                        <tr key={sub.id}>
                          <td className="py-1.5 pr-3 font-mono">{sub.subjectCode}</td>
                          <td className="py-1.5 pr-3">{sub.subjectName}</td>
                          <td className="py-1.5 pr-3">{sub.credits}</td>
                          <td className="py-1.5 text-xs">{sub.allocationSource}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            ))}

            {activeSemesterEnrollment &&
              activeSemesterEnrollment.electiveSelectionStatus === 'PENDING_SELECTION' &&
              electivePreview &&
              electivePreview.electiveGroups.length > 0 && (
                <div className="rounded-lg border border-amber-200 dark:border-amber-900/50 bg-amber-50/50 dark:bg-amber-950/20 p-4 space-y-3">
                  <div className="font-medium text-sm">
                    Complete Elective Selection for Semester {activeSemesterEnrollment.semesterNumber}
                  </div>
                  {electivePreview.electiveGroups.map((group) => (
                    <div key={group.electiveGroupId} className="space-y-1.5">
                      <div className="text-xs font-semibold">
                        {group.code} — {group.name} (Select {group.minSelectCount}–{group.maxSelectCount})
                      </div>
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                        {group.options.map((opt) => (
                          <label
                            key={opt.curriculumSubjectId}
                            className="flex items-center gap-2 text-sm rounded border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 px-2.5 py-1.5 cursor-pointer"
                          >
                            <input
                              type="checkbox"
                              checked={selectedElectiveIds.includes(opt.curriculumSubjectId)}
                              onChange={() =>
                                setSelectedElectiveIds((prev) =>
                                  prev.includes(opt.curriculumSubjectId)
                                    ? prev.filter((id) => id !== opt.curriculumSubjectId)
                                    : [...prev, opt.curriculumSubjectId]
                                )
                              }
                            />
                            <span className="font-mono text-xs">{opt.effectiveCode}</span>
                            <span className="flex-1">{opt.effectiveName}</span>
                          </label>
                        ))}
                      </div>
                    </div>
                  ))}
                  <div className="flex justify-end">
                    <Button
                      type="button"
                      disabled={allocateElectivesMutation.isPending}
                      onClick={async () => {
                        if (!subjectsTarget || !activeSemesterEnrollment) return;
                        setElectiveError(null);
                        try {
                          await allocateElectivesMutation.mutateAsync({
                            enrollmentId: subjectsTarget.id,
                            semesterNumber: activeSemesterEnrollment.semesterNumber,
                            payload: {
                              selectedElectiveCurriculumSubjectIds: selectedElectiveIds,
                              expectedSemesterEnrollmentVersion: activeSemesterEnrollment.version,
                            },
                          });
                          setBannerMsg('Elective subjects allocated successfully.');
                        } catch (err) {
                          setElectiveError(getStudentErrorMessage(err, 'Unable to allocate electives.'));
                        }
                      }}
                    >
                      Save Elective Selection
                    </Button>
                  </div>
                </div>
              )}
          </div>
        )}
      </Modal>
    </PageContainer>
  );
};
