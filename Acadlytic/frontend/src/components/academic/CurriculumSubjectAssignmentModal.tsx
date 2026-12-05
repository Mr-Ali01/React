import React, { useEffect, useMemo, useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { Alert, Button, Input, Modal, Select } from '@/components/ui';
import { StatusBadge } from '@/components/dashboard';
import {
  curriculumSubjectFormSchema,
  type CurriculumSubjectFormInput,
  type CurriculumSubjectFormValues,
} from '@/schemas/academicSchemas';
import {
  getAcademicErrorMessage,
  isCurriculumRefreshError,
  isStaleVersionConflict,
  useSubjectsCatalog,
} from '@/hooks/useAcademic';
import type {
  AcademicUnitType,
  CourseDegreeType,
  CurriculumSubjectResponse,
  ElectiveGroupResponse,
} from '@/types/academic';

interface CurriculumSubjectAssignmentModalProps {
  isOpen: boolean;
  onClose: () => void;
  courseDegreeType: CourseDegreeType;
  semesterNumber: number;
  curriculumVersion: number;
  electiveGroups: ElectiveGroupResponse[];
  suggestedDisplayOrder: number;
  initialUnitType?: AcademicUnitType;
  assignment: CurriculumSubjectResponse | null;
  onSubmitCreate: (
    values: CurriculumSubjectFormValues,
    capturedCurriculumVersion: number
  ) => Promise<unknown>;
  onSubmitUpdate: (
    values: CurriculumSubjectFormValues,
    capturedCurriculumVersion: number,
    capturedAssignmentVersion: number
  ) => Promise<unknown>;
  onRefreshAuthoritative: () => Promise<unknown>;
  isPending: boolean;
}

const UNIT_OPTIONS = [
  { value: 'THEORY', label: 'Theory' },
  { value: 'LAB', label: 'Lab' },
  { value: 'PRACTICAL', label: 'Practical' },
  { value: 'PROJECT', label: 'Project' },
  { value: 'SEMINAR', label: 'Seminar' },
];

const REQUIREMENT_OPTIONS = [
  { value: 'CORE', label: 'CORE' },
  { value: 'ELECTIVE', label: 'ELECTIVE' },
  { value: 'NON_CREDIT', label: 'NON_CREDIT' },
];

function getDefaultCredits(degreeType: CourseDegreeType, unitType: AcademicUnitType): string {
  if (unitType === 'LAB') {
    return degreeType === 'PG' ? '4.00' : '2.00';
  }
  return '4.00';
}

export const CurriculumSubjectAssignmentModal: React.FC<CurriculumSubjectAssignmentModalProps> = ({
  isOpen,
  onClose,
  courseDegreeType,
  semesterNumber,
  curriculumVersion,
  electiveGroups,
  suggestedDisplayOrder,
  initialUnitType = 'THEORY',
  assignment,
  onSubmitCreate,
  onSubmitUpdate,
  onRefreshAuthoritative,
  isPending,
}) => {
  const isEdit = Boolean(assignment);
  const [catalogSearch, setCatalogSearch] = useState('');
  const [capturedCurriculumVersion, setCapturedCurriculumVersion] = useState(curriculumVersion);
  const [capturedAssignmentVersion, setCapturedAssignmentVersion] = useState(0);
  const [pendingReconcile, setPendingReconcile] = useState(false);
  const [creditsEdited, setCreditsEdited] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isStaleConflict, setIsStaleConflict] = useState(false);

  const { data: catalogPage, isLoading: catalogLoading } = useSubjectsCatalog({
    search: catalogSearch,
    status: 'ACTIVE',
    page: 0,
    size: 50,
  });

  const activeCatalogItems = useMemo(() => catalogPage?.content ?? [], [catalogPage]);

  const {
    register,
    handleSubmit,
    reset,
    watch,
    setValue,
    formState: { errors },
  } = useForm<CurriculumSubjectFormInput, unknown, CurriculumSubjectFormValues>({
    resolver: zodResolver(curriculumSubjectFormSchema) as never,
    defaultValues: {
      subjectId: 0,
      assignmentCode: '',
      unitType: initialUnitType,
      requirementType: 'CORE',
      electiveGroupId: '',
      credits: getDefaultCredits(courseDegreeType, initialUnitType),
      maxMarks: '',
      passingMarks: '',
      displayOrder: suggestedDisplayOrder,
    },
  });

  const selectedSubjectId = Number(watch('subjectId') || 0);
  const unitType = watch('unitType');
  const requirementType = watch('requirementType');

  const selectedCatalogItem = useMemo(
    () => activeCatalogItems.find((s) => s.id === selectedSubjectId) ?? null,
    [activeCatalogItems, selectedSubjectId]
  );

  useEffect(() => {
    if (isOpen) {
      setSubmitError(null);
      setIsStaleConflict(false);
      setPendingReconcile(false);
      setCatalogSearch('');
      setCapturedCurriculumVersion(curriculumVersion);
      if (assignment) {
        setCapturedAssignmentVersion(assignment.version);
        setCreditsEdited(true);
        reset({
          subjectId: assignment.subjectId,
          assignmentCode: assignment.assignmentCode ?? '',
          unitType: assignment.unitType,
          requirementType: assignment.requirementType,
          electiveGroupId: assignment.electiveGroupId ? String(assignment.electiveGroupId) : '',
          credits: assignment.credits.toFixed(2),
          maxMarks: assignment.maxMarks !== null ? String(assignment.maxMarks) : '',
          passingMarks: assignment.passingMarks !== null ? String(assignment.passingMarks) : '',
          displayOrder: assignment.displayOrder,
        });
      } else {
        setCapturedAssignmentVersion(0);
        setCreditsEdited(false);
        reset({
          subjectId: 0,
          assignmentCode: '',
          unitType: initialUnitType,
          requirementType: 'CORE',
          electiveGroupId: '',
          credits: getDefaultCredits(courseDegreeType, initialUnitType),
          maxMarks: '',
          passingMarks: '',
          displayOrder: suggestedDisplayOrder,
        });
      }
    }
    // Intentionally capture revisions on modal open only (IG-5.3-01, IG-5.3-05)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, assignment?.id, initialUnitType]);

  // Enforce NON_CREDIT => 0.00 credits and clear electiveGroupId when non-ELECTIVE
  useEffect(() => {
    if (!isOpen) return;
    if (requirementType === 'NON_CREDIT') {
      setValue('credits', '0.00', { shouldValidate: true });
      setValue('electiveGroupId', '', { shouldValidate: true });
    } else if (requirementType !== 'ELECTIVE') {
      setValue('electiveGroupId', '', { shouldValidate: true });
    }
  }, [isOpen, requirementType, setValue]);

  const handleSelectCatalog = (idValue: string) => {
    const idNum = Number(idValue);
    setValue('subjectId', idNum, { shouldValidate: true });
    const match = activeCatalogItems.find((item) => item.id === idNum);
    if (match && !isEdit) {
      setValue('unitType', match.defaultUnitType, { shouldValidate: true });
      if (!creditsEdited && requirementType !== 'NON_CREDIT') {
        setValue('credits', getDefaultCredits(courseDegreeType, match.defaultUnitType), {
          shouldValidate: true,
        });
      }
    }
  };

  useEffect(() => {
    if (isOpen && pendingReconcile) {
      setCapturedCurriculumVersion(curriculumVersion);
      if (assignment) {
        setCapturedAssignmentVersion(assignment.version);
        reset({
          subjectId: assignment.subjectId,
          assignmentCode: assignment.assignmentCode ?? '',
          unitType: assignment.unitType,
          requirementType: assignment.requirementType,
          electiveGroupId: assignment.electiveGroupId ? String(assignment.electiveGroupId) : '',
          credits: assignment.credits.toFixed(2),
          maxMarks: assignment.maxMarks !== null ? String(assignment.maxMarks) : '',
          passingMarks: assignment.passingMarks !== null ? String(assignment.passingMarks) : '',
          displayOrder: assignment.displayOrder,
        });
      }
      setPendingReconcile(false);
      setIsStaleConflict(false);
      setSubmitError(
        `Form reconciled with latest revision (v${curriculumVersion}). Review and re-apply your changes before saving.`
      );
    }
  }, [isOpen, pendingReconcile, curriculumVersion, assignment, reset]);

  const handleRefreshRevision = async () => {
    await onRefreshAuthoritative();
    setPendingReconcile(true);
  };

  const onSubmit = async (values: CurriculumSubjectFormValues) => {
    setSubmitError(null);
    setIsStaleConflict(false);
    try {
      if (isEdit) {
        await onSubmitUpdate(values, capturedCurriculumVersion, capturedAssignmentVersion);
      } else {
        await onSubmitCreate(values, capturedCurriculumVersion);
      }
      onClose();
    } catch (err) {
      if (isCurriculumRefreshError(err)) {
        onClose();
        return;
      }
      if (isStaleVersionConflict(err)) {
        setIsStaleConflict(true);
        await onRefreshAuthoritative();
      }
      setSubmitError(getAcademicErrorMessage(err, 'Unable to save assignment.'));
    }
  };

  const showPgLabPresets = courseDegreeType === 'PG' && unitType === 'LAB' && requirementType !== 'NON_CREDIT';

  return (
    <Modal
      isOpen={isOpen}
      onClose={isPending ? () => {} : onClose}
      title={
        isEdit
          ? `Edit Assignment — Semester ${semesterNumber}`
          : initialUnitType === 'LAB'
            ? `Add Lab Assignment — Semester ${semesterNumber}`
            : `Add Subject Assignment — Semester ${semesterNumber}`
      }
      description="Assign a catalog subject or lab to this curriculum semester and configure its academic settings."
      size="lg"
    >
      <form onSubmit={handleSubmit(onSubmit)} className="space-y-4">
        {submitError && (
          <Alert variant={isStaleConflict ? 'warning' : 'error'}>
            <div className="space-y-2">
              <p>{submitError}</p>
              {isStaleConflict && (
                <Button type="button" size="sm" variant="secondary" onClick={handleRefreshRevision}>
                  Use Latest Revision (v{curriculumVersion})
                </Button>
              )}
            </div>
          </Alert>
        )}

        {!isEdit ? (
          <div className="space-y-2">
            <Input
              label="Search Active Catalog Subject / Lab"
              value={catalogSearch}
              onChange={(e) => setCatalogSearch(e.target.value)}
              placeholder="Search by code or name..."
              disabled={isPending}
            />
            <Select
              label="Catalog Subject / Lab"
              required
              disabled={isPending || catalogLoading}
              placeholder={catalogLoading ? 'Loading active catalog...' : 'Select a subject or lab'}
              options={activeCatalogItems.map((item) => ({
                value: String(item.id),
                label: `${item.code} — ${item.name} (${item.defaultUnitType})`,
              }))}
              error={errors.subjectId?.message}
              value={selectedSubjectId ? String(selectedSubjectId) : ''}
              onChange={(e) => handleSelectCatalog(e.target.value)}
            />
            {selectedCatalogItem && (
              <div className="flex items-center justify-between rounded-lg border border-line bg-subtle/60 px-3 py-2 text-xs">
                <div>
                  <span className="text-content-secondary">Selected Catalog Item: </span>
                  <span className="font-semibold text-content-primary">
                    {selectedCatalogItem.code} — {selectedCatalogItem.name}
                  </span>
                </div>
                <StatusBadge label={selectedCatalogItem.defaultUnitType} variant="info" />
              </div>
            )}
          </div>
        ) : (
          <div className="flex items-center justify-between rounded-lg border border-line bg-subtle/60 px-3 py-2.5 text-xs">
            <div>
              <p className="text-content-secondary">Assigned Catalog Subject (Immutable)</p>
              <p className="font-semibold text-content-primary">
                {assignment?.snapshotSubjectCode} — {assignment?.snapshotSubjectName}
              </p>
            </div>
            <StatusBadge label={assignment?.unitType ?? 'THEORY'} variant="info" />
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <Input
            label="Assignment / Paper Code (Optional)"
            disabled={isPending}
            placeholder="Leave blank to use catalog code"
            error={errors.assignmentCode?.message}
            {...register('assignmentCode')}
          />

          <Select
            label="Academic Unit Type"
            required
            disabled={isPending}
            options={UNIT_OPTIONS}
            error={errors.unitType?.message}
            {...register('unitType')}
          />

          <Select
            label="Curriculum Requirement"
            required
            disabled={isPending}
            options={REQUIREMENT_OPTIONS}
            error={errors.requirementType?.message}
            {...register('requirementType')}
          />

          <Select
            label="Elective Group"
            required={requirementType === 'ELECTIVE'}
            disabled={isPending || requirementType !== 'ELECTIVE'}
            placeholder={
              requirementType === 'ELECTIVE'
                ? 'Select elective group'
                : 'Available for ELECTIVE requirement only'
            }
            options={electiveGroups.map((g) => ({
              value: String(g.id),
              label: `${g.code} — ${g.name}`,
            }))}
            error={errors.electiveGroupId?.message}
            {...register('electiveGroupId')}
          />
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-4 gap-4">
          <div className="space-y-1.5">
            <Input
              label="Credits"
              required
              disabled={isPending || requirementType === 'NON_CREDIT'}
              placeholder="e.g., 4.00"
              error={errors.credits?.message}
              {...register('credits', {
                onChange: () => setCreditsEdited(true),
              })}
            />
            {showPgLabPresets && (
              <div className="flex items-center gap-1.5 text-[11px]">
                <span className="text-content-secondary">PG Lab presets:</span>
                {['4.00', '1.50'].map((preset) => (
                  <button
                    key={preset}
                    type="button"
                    onClick={() => {
                      setCreditsEdited(true);
                      setValue('credits', preset, { shouldValidate: true });
                    }}
                    className="rounded border border-line bg-subtle px-1.5 py-0.5 font-medium text-content-primary hover:bg-line"
                  >
                    {preset}
                  </button>
                ))}
              </div>
            )}
          </div>

          <Input
            label="Maximum Marks (Optional)"
            disabled={isPending}
            placeholder="Optional"
            error={errors.maxMarks?.message}
            {...register('maxMarks')}
          />

          <Input
            label="Passing Marks (Optional)"
            disabled={isPending}
            placeholder="Optional"
            error={errors.passingMarks?.message}
            {...register('passingMarks')}
          />

          <Input
            label="Display Order"
            type="number"
            min={1}
            required
            disabled={isPending}
            error={errors.displayOrder?.message}
            {...register('displayOrder')}
          />
        </div>

        <Alert variant="info">
          <ul className="list-disc pl-4 space-y-0.5 text-xs">
            <li>NON_CREDIT assignments automatically require 0.00 credits.</li>
            <li>Marks are optional; if passing marks are set, maximum marks must be provided and greater than or equal to passing marks.</li>
          </ul>
        </Alert>

        <div className="flex justify-end gap-2 pt-2">
          <Button type="button" variant="secondary" onClick={onClose} disabled={isPending}>
            Cancel
          </Button>
          <Button type="submit" isLoading={isPending} disabled={isStaleConflict}>
            {isEdit ? 'Save Assignment' : 'Save Assignment'}
          </Button>
        </div>
      </form>
    </Modal>
  );
};
