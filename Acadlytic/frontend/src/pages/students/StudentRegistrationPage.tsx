import React, { useEffect, useMemo, useRef, useState } from 'react';
import { StudentResponseContractError } from '@/services/studentService';
import { isApiError } from '@/services/api';
import { notifyForm } from '@/lib/formNotifications';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, GraduationCap, Save, UserPlus } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Input,
  LoadingSpinner,
  Select,
} from '@/components/ui';
import { useCourses } from '@/hooks/useAcademic';
import { useBatchSections, useCourseBatches } from '@/hooks/useBatchSectionMentor';
import {
  getStudentErrorMessage,
  useSemesterAllocationPreview,
  useStudentProfile,
  useSubmitStudentRegistration,
} from '@/hooks/useStudents';
import type { RegistrationMode, StudentGender } from '@/types/students';

function isRegistrationMode(value: string): value is RegistrationMode {
  return value === 'SAVE_DRAFT' || value === 'REGISTER' || value === 'REGISTER_AND_ENROLL';
}

const GENDER_OPTIONS: Array<{ value: '' | StudentGender; label: string }> = [
  { value: '', label: 'Select Gender' },
  { value: 'MALE', label: 'Male' },
  { value: 'FEMALE', label: 'Female' },
  { value: 'OTHER', label: 'Other' },
  { value: 'PREFER_NOT_TO_SAY', label: 'Prefer not to say' },
];

export const StudentRegistrationPage: React.FC = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const existingStudentIdParam = searchParams.get('studentId');
  const draftEnrollmentIdParam = searchParams.get('draftEnrollmentId');
  const existingStudentId = existingStudentIdParam ? Number(existingStudentIdParam) : null;
  const draftEnrollmentId = draftEnrollmentIdParam ? Number(draftEnrollmentIdParam) : null;
  const registrationBreadcrumb = draftEnrollmentId
    ? 'Complete Draft'
    : existingStudentId ? 'New Course Enrollment' : 'Register Student';

  const { data: existingProfile, isLoading: profileLoading } = useStudentProfile(existingStudentId);
  const { data: coursesPage } = useCourses({ page: 0, size: 100 });

  const [fullName, setFullName] = useState('');
  const [dateOfBirth, setDateOfBirth] = useState('');
  const [gender, setGender] = useState<'' | StudentGender>('');
  const [email, setEmail] = useState('');
  const [phone, setPhone] = useState('');
  const [universityRegistrationNumber, setUniversityRegistrationNumber] = useState('');
  const [guardianName, setGuardianName] = useState('');
  const [guardianPhone, setGuardianPhone] = useState('');
  const [addressLine, setAddressLine] = useState('');

  const [courseId, setCourseId] = useState<string>('');
  const [batchId, setBatchId] = useState<string>('');
  const [sectionId, setSectionId] = useState<string>('');
  const [hallTicketNumber, setHallTicketNumber] = useState('');
  const [admissionDate, setAdmissionDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [startingSemesterNumber, setStartingSemesterNumber] = useState('1');
  const [selectedElectiveIds, setSelectedElectiveIds] = useState<number[]>([]);
  const [hydratedKey, setHydratedKey] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [requiresReconciliation, setRequiresReconciliation] = useState(false);
  const [awaitingFeedback, setAwaitingFeedback] = useState(false);
  const submissionLocked = useRef(false);

  const parsedCourseId = courseId ? Number(courseId) : null;
  const parsedBatchId = batchId ? Number(batchId) : null;
  const parsedSemester = Number(startingSemesterNumber);

  const { data: batchesPage } = useCourseBatches({
    courseId: parsedCourseId ?? '',
    status: 'ACTIVE',
    page: 0,
    size: 100,
  });
  const { data: sectionsPage } = useBatchSections({
    batchId: parsedBatchId ?? '',
    status: 'ACTIVE',
    page: 0,
    size: 100,
  });
  const submitMutation = useSubmitStudentRegistration();

  const activeCourses = useMemo(
    () => (coursesPage?.content ?? []).filter((c) => c.status === 'ACTIVE'),
    [coursesPage]
  );
  const selectedCourse = useMemo(
    () => activeCourses.find((c) => c.id === parsedCourseId) ?? null,
    [activeCourses, parsedCourseId]
  );
  const selectedBatch = useMemo(
    () => (batchesPage?.content ?? []).find((b) => b.id === parsedBatchId) ?? null,
    [batchesPage, parsedBatchId]
  );
  const validSemester =
    Number.isInteger(parsedSemester) && parsedSemester >= 1 &&
    selectedCourse !== null && parsedSemester <= selectedCourse.durationSemesters;
  const previewQuery = useSemesterAllocationPreview(
    selectedBatch?.id ?? null,
    validSemester ? parsedSemester : null
  );
  const allocationPreview = previewQuery.data;
  const previewMatchesScope =
    allocationPreview !== undefined &&
    selectedBatch !== null &&
    allocationPreview.batchId === selectedBatch.id &&
    allocationPreview.curriculumId === selectedBatch.curriculumId &&
    allocationPreview.semesterNumber === parsedSemester;

  const draftEnrollment = useMemo(() => {
    if (!existingProfile || !draftEnrollmentId) return null;
    return existingProfile.enrollments.find((e) => e.id === draftEnrollmentId) ?? null;
  }, [existingProfile, draftEnrollmentId]);

  useEffect(() => {
    if (!existingProfile) return;
    const key = `${existingProfile.id}-${draftEnrollment?.id ?? 'new'}`;
    if (hydratedKey === key) return;
    setSelectedElectiveIds([]);
    setFullName(existingProfile.fullName ?? '');
    setDateOfBirth(existingProfile.dateOfBirth ?? '');
    setGender(existingProfile.gender ?? '');
    setEmail(existingProfile.email ?? '');
    setPhone(existingProfile.phone ?? '');
    setUniversityRegistrationNumber(existingProfile.universityRegistrationNumber ?? '');
    setGuardianName(existingProfile.guardianName ?? '');
    setGuardianPhone(existingProfile.guardianPhone ?? '');
    setAddressLine(existingProfile.addressLine ?? '');
    if (draftEnrollment) {
      setCourseId(String(draftEnrollment.courseId));
      setBatchId(String(draftEnrollment.batchId));
      setSectionId(draftEnrollment.sectionId ? String(draftEnrollment.sectionId) : '');
      setHallTicketNumber(draftEnrollment.hallTicketNumber ?? '');
      setAdmissionDate(draftEnrollment.admissionDate ?? new Date().toISOString().slice(0, 10));
      setStartingSemesterNumber(String(draftEnrollment.startingSemesterNumber || 1));
    }
    setHydratedKey(key);
  }, [existingProfile, draftEnrollment, hydratedKey]);

  const toggleElective = (curriculumSubjectId: number) => {
    setSelectedElectiveIds((prev) =>
      prev.includes(curriculumSubjectId)
        ? prev.filter((id) => id !== curriculumSubjectId)
        : [...prev, curriculumSubjectId]
    );
  };

  const handleSubmit = async (mode: RegistrationMode) => {
    if (submissionLocked.current || submitMutation.isPending) return;
    setFormError(null);
    if (!fullName.trim()) {
      setFormError('Full name is required.');
      return;
    }
    if (!parsedCourseId || !selectedBatch) {
      setFormError('Please select a Course and Batch.');
      return;
    }
    if ((existingStudentId && !existingProfile) ||
        (draftEnrollmentId && draftEnrollment?.lifecycleStatus !== 'DRAFT')) {
      setFormError('Open Student Directory to verify the profile and draft before submitting.');
      return;
    }
    if (!validSemester) {
      setFormError('Select a starting semester within the course duration.');
      return;
    }
    if (mode !== 'SAVE_DRAFT') {
      const required = [
        ['Date of Birth', dateOfBirth], ['Gender', gender], ['Email', email.trim()],
        ['Mobile Number', phone.trim()], ['Guardian Name', guardianName.trim()],
        ['Guardian Mobile Number', guardianPhone.trim()], ['Residential Address', addressLine.trim()],
        ['Admission Date', admissionDate], ['Hall Ticket Number', hallTicketNumber.trim()],
        ...(selectedBatch.sectionRequired ? [['Section', sectionId]] : []),
      ];
      const missing = required.filter(([, value]) => !value).map(([label]) => label);
      if (missing.length) {
        setFormError(`Complete these fields for final registration: ${missing.join(', ')}.`);
        return;
      }
    }
    if (mode === 'REGISTER_AND_ENROLL' && selectedElectiveIds.length > 0 &&
        (!previewMatchesScope || previewQuery.isError || !selectedElectiveIds.every((id) =>
          allocationPreview.electiveGroups.some((group) =>
            group.options.some((option) => option.curriculumSubjectId === id)
          )
        ))) {
      setFormError('Review elective selections for the current Batch and Semester before submitting.');
      return;
    }
    submissionLocked.current = true;
    setAwaitingFeedback(true);
    let responseReceived = false;
    try {
      const result = await submitMutation.mutateAsync({
        mode,
        existingStudentId: existingProfile?.id ?? null,
        draftEnrollmentId: draftEnrollment?.id ?? null,
        expectedStudentVersion: existingProfile?.version ?? null,
        expectedEnrollmentVersion: draftEnrollment?.version ?? null,
        fullName: fullName.trim(),
        dateOfBirth: dateOfBirth || null,
        gender: gender || null,
        email: email.trim() || null,
        phone: phone.trim() || null,
        guardianName: guardianName.trim() || null,
        guardianPhone: guardianPhone.trim() || null,
        addressLine: addressLine.trim() || null,
        universityRegistrationNumber: universityRegistrationNumber.trim() || null,
        courseId: parsedCourseId,
        batchId: selectedBatch.id,
        sectionId: sectionId ? Number(sectionId) : null,
        hallTicketNumber: hallTicketNumber.trim() || null,
        admissionDate: admissionDate || null,
        startingSemesterNumber: parsedSemester,
        selectedElectiveCurriculumSubjectIds:
          mode === 'REGISTER_AND_ENROLL' ? selectedElectiveIds : undefined,
      });
      responseReceived = true;
      const registrationMessage = result.enrollment.lifecycleStatus === 'DRAFT'
        ? 'Student draft saved successfully'
        : draftEnrollment
          ? 'Student registration completed successfully'
          : existingProfile
            ? 'Additional course enrollment created successfully'
            : result.enrollment.lifecycleStatus === 'ACTIVE'
              ? 'Student registered and enrolled successfully'
              : 'Student registered successfully';
      await notifyForm('success', registrationMessage);
      navigate(`/college/students/${result.student.id}`, {
        replace: true,
      });
    } catch (err) {
      if (responseReceived || err instanceof StudentResponseContractError ||
          (isApiError(err) && (!err.status || err.status >= 500))) {
        setRequiresReconciliation(true);
        const message = 'Open Student Directory and verify the saved profile and enrollment before submitting again.';
        setFormError(message);
        await notifyForm('warning', 'Check the registration outcome', message);
        return;
      }
      const message = getStudentErrorMessage(err, 'Unable to submit student registration.');
      setFormError(message);
      await notifyForm('error', 'Unable to submit student registration', message);
      submissionLocked.current = false;
    } finally {
      setAwaitingFeedback(false);
    }
  };

  if (existingStudentId && profileLoading) {
    return (
      <PageContainer
        title="New Student Admission"
        breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: registrationBreadcrumb }]}
      >
        <div className="py-12 flex justify-center">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  return (
    <PageContainer
      title={
        draftEnrollment
          ? 'Complete Draft Admission'
          : existingProfile
            ? `New Course Enrollment — ${existingProfile.fullName}`
            : 'New Student Admission'
      }
      subtitle="Register a student, assign Course/Batch/Section placement, and complete initial semester enrollment."
      breadcrumbs={[
        { label: 'Students', href: '/college/students' },
        { label: registrationBreadcrumb },
      ]}
      actions={
        <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
          <ArrowLeft className="h-4 w-4 mr-1.5" />
          Back to Directory
        </Button>
      }
    >
      <form
        aria-label="Student registration"
        aria-describedby={formError ? 'registration-error' : undefined}
        noValidate
        onSubmit={(event) => {
          event.preventDefault();
          const submitter = (event.nativeEvent as SubmitEvent).submitter;
          if (submitter instanceof HTMLButtonElement && isRegistrationMode(submitter.value)) {
            void handleSubmit(submitter.value);
          }
        }}
        onKeyDown={(event) => {
          if (event.key === 'Enter' && event.target instanceof HTMLInputElement) event.preventDefault();
        }}
        className="divide-y divide-line rounded-xl border border-line bg-surface px-4 sm:px-6"
      >

          <section className="py-5">
            <h2 className="text-base font-semibold text-content-primary">Personal Information</h2>
            <div className="mt-4 grid grid-cols-1 md:grid-cols-2 gap-4">
              <Input
                label="Full Name *"
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="e.g. Ayesha Rahman"
                required
              />
              <Input
                label="Date of Birth *"
                type="date"
                value={dateOfBirth}
                onChange={(e) => setDateOfBirth(e.target.value)}
              />
              <Select
                label="Gender *"
                value={gender}
                onChange={(e) => setGender(e.target.value as '' | StudentGender)}
                options={GENDER_OPTIONS}
              />
              <Input
                label="University Registration No."
                value={universityRegistrationNumber}
                onChange={(e) => setUniversityRegistrationNumber(e.target.value)}
                placeholder="Optional university reg. number"
              />
            </div>
          </section>

          <section className="py-5">
            <h2 className="text-base font-semibold text-content-primary">Contact &amp; Guardian Information</h2>
            <div className="mt-4 grid grid-cols-1 md:grid-cols-2 gap-4">
              <Input
                label="Email *"
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="student@college.edu"
              />
              <Input
                label="Mobile Number *"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
                placeholder="+91 98765 43210"
              />

              <Input
                label="Guardian Name *"
                value={guardianName}
                onChange={(e) => setGuardianName(e.target.value)}
                placeholder="Parent / Guardian name"
              />
              <Input
                label="Guardian Mobile *"
                value={guardianPhone}
                onChange={(e) => setGuardianPhone(e.target.value)}
                placeholder="+91 98765 43211"
              />
              <div className="md:col-span-2">
                <Input
                  label="Residential Address *"
                  value={addressLine}
                  onChange={(e) => setAddressLine(e.target.value)}
                  placeholder="House no., street, city, PIN"
                />
              </div>
            </div>
          </section>

          <section className="py-5">
            <h2 className="text-base font-semibold text-content-primary">Academic &amp; Admission Details</h2>
            <div className="mt-4 grid grid-cols-1 md:grid-cols-2 gap-4">
              <Select
                label="Course *"
                value={courseId}
                onChange={(e) => {
                  setCourseId(e.target.value);
                  setBatchId('');
                  setSectionId('');
                  setSelectedElectiveIds([]);
                }}
                options={[
                  { value: '', label: 'Select Active Course' },
                  ...activeCourses.map((c) => ({
                    value: String(c.id),
                    label: `${c.code} — ${c.name}`,
                  })),
                ]}
              />
              <Select
                label="Batch *"
                value={batchId}
                onChange={(e) => {
                  setBatchId(e.target.value);
                  setSectionId('');
                  setSelectedElectiveIds([]);
                }}
                options={[
                  { value: '', label: parsedCourseId ? 'Select Active Batch' : 'Select Course first' },
                  ...(batchesPage?.content ?? []).map((b) => ({
                    value: String(b.id),
                    label: `${b.code} (${b.academicYearCode})`,
                  })),
                ]}
              />
              <Select
                label={selectedBatch?.sectionRequired ? 'Section *' : 'Section (Optional)'}
                value={sectionId}
                onChange={(e) => setSectionId(e.target.value)}
                options={[
                  {
                    value: '',
                    label: parsedBatchId
                      ? selectedBatch?.sectionRequired
                        ? 'Select Required Section'
                        : 'No Section Assigned'
                      : 'Select Batch first',
                  },
                  ...(sectionsPage?.content ?? []).map((s) => ({
                    value: String(s.id),
                    label: `${s.code} — ${s.name} (${s.currentStrength}/${s.capacity})`,
                  })),
                ]}
              />
              <Input
                label="Hall Ticket Number *"
                value={hallTicketNumber}
                onChange={(e) => setHallTicketNumber(e.target.value)}
                placeholder="e.g. HT2026BCA001"
              />
              <div className="text-sm text-content-secondary">
                <p className="font-medium text-content-primary">Section Roll Number</p>
                <p>{!sectionId
                  ? 'No Section assigned — Roll Number not applicable.'
                  : draftEnrollment
                    ? 'Roll Number will be assigned when registration is completed.'
                    : 'Section Roll Number will be assigned automatically upon registration. Saving a draft reserves no roll.'}</p>
              </div>
              <Input
                label="Admission Date *"
                type="date"
                value={admissionDate}
                onChange={(e) => setAdmissionDate(e.target.value)}
              />
              <Input
                label="Starting Semester *"
                type="number"
                min={1}
                max={selectedCourse?.durationSemesters ?? 12}
                value={startingSemesterNumber}
                onChange={(e) => {
                  setStartingSemesterNumber(e.target.value);
                  setSelectedElectiveIds([]);
                }}
              />
              {validSemester && parsedSemester > 1 && (
                <p className="md:col-span-2 text-sm text-content-secondary">
                  Senior Entry starts this enrollment in Semester {parsedSemester}. Earlier Semester records will not be created automatically.
                </p>
              )}
              {selectedBatch && (
                <div className="flex items-end pb-1 text-xs text-slate-600 dark:text-slate-300">
                  <span>
                    Pinned Curriculum:{' '}
                    <strong>
                      v{selectedBatch.curriculumVersionNumber} ({selectedBatch.curriculumVersionLabel})
                    </strong>{' '}
                    · Academic Year: <strong>{selectedBatch.academicYearCode}</strong>
                  </span>
                </div>
              )}
            </div>
          </section>

          <section className="py-5">
            <h2 className="text-base font-semibold text-content-primary">Subject &amp; Lab Allocation Preview</h2>
              <div className="mt-4 space-y-4">
                {!selectedBatch ? (
                  <p className="text-sm text-content-secondary">Select a Course and Batch to see subjects and electives.</p>
                ) : !validSemester ? (
                  <Alert variant="warning">Select a starting semester within the course duration.</Alert>
                ) : previewQuery.isLoading ? (
                  <LoadingSpinner />
                ) : previewQuery.isError ? (
                  <Alert variant="error">
                    {getStudentErrorMessage(previewQuery.error, 'Unable to load allocation preview.')}
                  </Alert>
                ) : !previewMatchesScope ? (
                  <Alert variant="warning">
                    No published curriculum semester preview found for Semester {parsedSemester}.
                  </Alert>
                ) : (
                  <>
                    <div className="flex flex-wrap items-center justify-between gap-2 text-sm text-slate-600 dark:text-slate-300">
                      <span>
                        Semester {allocationPreview.semesterNumber}:{' '}
                        <strong>{allocationPreview.semesterName}</strong>
                      </span>
                      <span>
                        {allocationPreview.mandatorySubjects.length} mandatory subject(s) ·{' '}
                        {allocationPreview.electiveGroups.length} elective group(s)
                      </span>
                    </div>

                    {allocationPreview.mandatorySubjects.length > 0 && (
                      <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-lg">
                        <table className="w-full text-sm text-left">
                          <thead className="bg-slate-50 dark:bg-slate-900/60 text-xs uppercase text-slate-500">
                            <tr>
                              <th className="px-3 py-2">Code</th>
                              <th className="px-3 py-2">Subject / Lab</th>
                              <th className="px-3 py-2">Type</th>
                              <th className="px-3 py-2">Credits</th>
                              <th className="px-3 py-2">Allocation</th>
                            </tr>
                          </thead>
                          <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                            {allocationPreview.mandatorySubjects.map((sub) => (
                              <tr key={sub.curriculumSubjectId}>
                                <td className="px-3 py-2 font-mono">{sub.effectiveCode}</td>
                                <td className="px-3 py-2 font-medium">{sub.effectiveName}</td>
                                <td className="px-3 py-2">{sub.unitType}</td>
                                <td className="px-3 py-2">{sub.credits}</td>
                                <td className="px-3 py-2">
                                  <StatusBadge variant="info" label="AUTO MANDATORY" />
                                </td>
                              </tr>
                            ))}
                          </tbody>
                        </table>
                      </div>
                    )}

                    {allocationPreview.electiveGroups.length > 0 && (
                      <div className="space-y-3">
                        <div className="text-sm font-medium text-slate-800 dark:text-slate-200">
                          Elective selections can stay blank to leave allocation pending. If you choose electives, meet the selection and credit requirements for each group.
                        </div>
                        {allocationPreview.electiveGroups.map((group) => (
                          <div
                            key={group.electiveGroupId}
                            className="rounded-lg border border-slate-200 dark:border-slate-800 p-3 space-y-2"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2 text-sm">
                              <strong>
                                {group.code} — {group.name}
                              </strong>
                              <span className="text-xs text-slate-500">
                                Select {group.minSelectCount}–{group.maxSelectCount} · Min{' '}
                                {group.requiredCredits} credits
                              </span>
                            </div>
                            <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
                              {group.options.map((opt) => {
                                const checked = selectedElectiveIds.includes(opt.curriculumSubjectId);
                                return (
                                  <label
                                    key={opt.curriculumSubjectId}
                                    className="flex items-center gap-2 rounded border border-slate-200 dark:border-slate-800 px-3 py-2 text-sm cursor-pointer hover:bg-slate-50 dark:hover:bg-slate-900/40"
                                  >
                                    <input
                                      type="checkbox"
                                      checked={checked}
                                      onChange={() => toggleElective(opt.curriculumSubjectId)}
                                    />
                                    <span className="font-mono text-xs">{opt.effectiveCode}</span>
                                    <span className="flex-1">{opt.effectiveName}</span>
                                    <span className="text-xs text-slate-500">{opt.credits} cr</span>
                                  </label>
                                );
                              })}
                            </div>
                          </div>
                        ))}
                      </div>
                    )}
                  </>
                )}
              </div>
            </section>

          <section className="py-5 space-y-3">
            <h2 className="text-base font-semibold text-content-primary">Registration actions</h2>
            <p className="text-sm text-content-secondary">
              Register Student creates an admitted enrollment. Register &amp; Enroll also allocates the starting Semester.
            </p>
            <p className="text-sm text-content-secondary">
              Upload documents from the Student Profile after saving a Draft or completing registration.
            </p>
            {formError && <div id="registration-error"><Alert variant="error">{formError}</Alert></div>}
            <div className="flex flex-wrap justify-end gap-3">
              <Button type="submit" value="SAVE_DRAFT" variant="secondary" disabled={awaitingFeedback || requiresReconciliation}>
                <Save className="h-4 w-4 mr-1.5" />
                Save Draft
              </Button>
              <Button type="submit" value="REGISTER" variant="secondary" disabled={awaitingFeedback || requiresReconciliation}>
                <UserPlus className="h-4 w-4 mr-1.5" />
                Register Student
              </Button>
              <Button type="submit" value="REGISTER_AND_ENROLL" disabled={awaitingFeedback || requiresReconciliation}>
                <GraduationCap className="h-4 w-4 mr-1.5" />
                Register &amp; Enroll
              </Button>
            </div>
          </section>
      </form>
    </PageContainer>
  );
};
