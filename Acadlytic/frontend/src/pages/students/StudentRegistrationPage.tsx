import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, BookOpen, CheckCircle2, GraduationCap, Save, UserPlus } from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Card,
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
  const [sectionRollNumber, setSectionRollNumber] = useState('');
  const [admissionDate, setAdmissionDate] = useState(() => new Date().toISOString().slice(0, 10));
  const [startingSemesterNumber, setStartingSemesterNumber] = useState('1');
  const [selectedElectiveIds, setSelectedElectiveIds] = useState<number[]>([]);
  const [hydratedKey, setHydratedKey] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);

  const parsedCourseId = courseId ? Number(courseId) : null;
  const parsedBatchId = batchId ? Number(batchId) : null;
  const parsedSemester = Math.max(1, Number(startingSemesterNumber) || 1);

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
  const {
    data: allocationPreview,
    isLoading: previewLoading,
    isError: previewError,
  } = useSemesterAllocationPreview(parsedBatchId, parsedSemester);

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

  const draftEnrollment = useMemo(() => {
    if (!existingProfile || !draftEnrollmentId) return null;
    return existingProfile.enrollments.find((e) => e.id === draftEnrollmentId) ?? null;
  }, [existingProfile, draftEnrollmentId]);

  useEffect(() => {
    if (!existingProfile) return;
    const key = `${existingProfile.id}-${draftEnrollment?.id ?? 'new'}`;
    if (hydratedKey === key) return;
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
      setSectionRollNumber(
        draftEnrollment.sectionRollNumber != null ? String(draftEnrollment.sectionRollNumber) : ''
      );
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
    setFormError(null);
    if (!fullName.trim()) {
      setFormError('Full name is required.');
      return;
    }
    if (!parsedCourseId || !parsedBatchId) {
      setFormError('Please select a Course and Batch.');
      return;
    }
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
        batchId: parsedBatchId,
        sectionId: sectionId ? Number(sectionId) : null,
        hallTicketNumber: hallTicketNumber.trim() || null,
        sectionRollNumber: sectionRollNumber ? Number(sectionRollNumber) : null,
        admissionDate: admissionDate || null,
        startingSemesterNumber: parsedSemester,
        selectedElectiveCurriculumSubjectIds:
          mode === 'REGISTER_AND_ENROLL' ? selectedElectiveIds : undefined,
      });
      navigate(`/college/students/${result.student.id}`);
    } catch (err) {
      setFormError(getStudentErrorMessage(err, 'Unable to submit student registration.'));
    }
  };

  if (existingStudentId && profileLoading) {
    return (
      <PageContainer
        title="New Student Admission"
        breadcrumbs={[{ label: 'Students' }, { label: 'Register Student' }]}
      >
        <div className="py-12 flex justify-center">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  const readinessItems = [
    { label: 'Full name & personal details', ok: Boolean(fullName.trim() && dateOfBirth && gender) },
    { label: 'Contact & address information', ok: Boolean(email.trim() && phone.trim() && addressLine.trim()) },
    { label: 'Guardian details', ok: Boolean(guardianName.trim() && guardianPhone.trim()) },
    {
      label: 'Course, Batch & Placement',
      ok: Boolean(
        parsedCourseId &&
          parsedBatchId &&
          hallTicketNumber.trim() &&
          admissionDate &&
          (!selectedBatch?.sectionRequired || sectionId)
      ),
    },
  ];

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
        { label: 'Students' },
        { label: draftEnrollment ? 'Complete Draft' : 'Register Student' },
      ]}
      actions={
        <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
          <ArrowLeft className="h-4 w-4 mr-1.5" />
          Back to Directory
        </Button>
      }
    >
      <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
        <div className="xl:col-span-2 space-y-6">
          {formError && <Alert variant="error">{formError}</Alert>}

          {/* 1. Personal Details */}
          <Card title="1. Personal Details">
            <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-4">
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
            </div>
          </Card>

          {/* 2. Guardian & Address */}
          <Card title="2. Guardian & Contact Information">
            <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-4">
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
          </Card>

          {/* 3. Academic Placement */}
          <Card title="3. Course, Batch, Section & Intake Placement">
            <div className="p-4 grid grid-cols-1 md:grid-cols-2 gap-4">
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
              <Input
                label="Section Roll Number"
                type="number"
                min={1}
                value={sectionRollNumber}
                onChange={(e) => setSectionRollNumber(e.target.value)}
                placeholder="Optional roll number"
              />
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
          </Card>

          {/* 4. Automatic Subject & Lab Allocation Preview */}
          {parsedBatchId && (
            <Card title="4. Automatic Subject & Lab Allocation Preview">
              <div className="p-4 space-y-4">
                {previewLoading ? (
                  <LoadingSpinner />
                ) : previewError || !allocationPreview ? (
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
                          Elective Selections (optional now — or leave unselected as Pending Selection)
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
            </Card>
          )}

          {/* Action Buttons */}
          <div className="flex flex-wrap justify-end gap-3">
            <Button
              type="button"
              variant="secondary"
              disabled={submitMutation.isPending}
              onClick={() => handleSubmit('SAVE_DRAFT')}
            >
              <Save className="h-4 w-4 mr-1.5" />
              Save Draft
            </Button>
            <Button
              type="button"
              variant="secondary"
              disabled={submitMutation.isPending}
              onClick={() => handleSubmit('REGISTER')}
            >
              <UserPlus className="h-4 w-4 mr-1.5" />
              Register Student
            </Button>
            <Button
              type="button"
              disabled={submitMutation.isPending}
              onClick={() => handleSubmit('REGISTER_AND_ENROLL')}
            >
              <GraduationCap className="h-4 w-4 mr-1.5" />
              Register &amp; Enroll
            </Button>
          </div>
        </div>

        {/* Right Summary Rail */}
        <div className="space-y-6">
          <Card title="Admission Summary">
            <div className="p-4 space-y-3 text-sm">
              <div className="flex justify-between gap-2">
                <span className="text-slate-500">Student ID</span>
                <strong className="font-mono">
                  {existingProfile?.studentCode ?? 'Generated on Registration'}
                </strong>
              </div>
              <div className="flex justify-between gap-2">
                <span className="text-slate-500">Course</span>
                <strong>{selectedCourse ? selectedCourse.code : '—'}</strong>
              </div>
              <div className="flex justify-between gap-2">
                <span className="text-slate-500">Batch</span>
                <strong>{selectedBatch ? selectedBatch.code : '—'}</strong>
              </div>
              <div className="flex justify-between gap-2">
                <span className="text-slate-500">Starting Semester</span>
                <strong>Semester {parsedSemester}</strong>
              </div>
              <div className="flex justify-between gap-2">
                <span className="text-slate-500">Section Required</span>
                <strong>{selectedBatch ? (selectedBatch.sectionRequired ? 'Yes' : 'No') : '—'}</strong>
              </div>
            </div>
          </Card>

          <Card title="Enrollment Readiness">
            <div className="p-4 space-y-2.5 text-sm">
              {readinessItems.map((item) => (
                <div key={item.label} className="flex items-center gap-2">
                  <CheckCircle2
                    className={`h-4 w-4 shrink-0 ${
                      item.ok ? 'text-emerald-600' : 'text-slate-300 dark:text-slate-600'
                    }`}
                  />
                  <span className={item.ok ? 'text-slate-800 dark:text-slate-200' : 'text-slate-500'}>
                    {item.label}
                  </span>
                </div>
              ))}
              <div className="pt-2 border-t border-slate-200 dark:border-slate-800 text-xs text-slate-500 flex items-start gap-2">
                <BookOpen className="h-4 w-4 shrink-0 mt-0.5" />
                <span>
                  Use <strong>Register Student</strong> for ADMITTED status without semester subjects, or{' '}
                  <strong>Register &amp; Enroll</strong> to allocate Semester {parsedSemester} subjects immediately.
                </span>
              </div>
            </div>
          </Card>
        </div>
      </div>
    </PageContainer>
  );
};
