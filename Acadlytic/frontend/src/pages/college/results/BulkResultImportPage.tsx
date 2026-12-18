import React, { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import {
  useExamContexts,
  useImportJobDetail,
  useImportJobs,
  useInvalidateResults,
  useMappingProfiles,
} from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import {
  generateIdempotencyKey,
  isResultFeatureDisabledError,
  resultService,
} from '@/services/resultService';
import type { CandidateDetailView, ImportLayoutKind, MappingTargetConfig } from '@/types/results';

const TARGET_OPTIONS: Array<{ value: MappingTargetConfig['targetCategory']; label: string }> = [
  { value: 'IGNORE', label: 'Ignore Column' },
  { value: 'STUDENT_ID', label: 'Student ID' },
  { value: 'HALL_TICKET', label: 'Hall Ticket Number' },
  { value: 'EXTERNAL_ID', label: 'Issuer External ID' },
  { value: 'COURSE_CODE', label: 'Course Code' },
  { value: 'BATCH_CODE', label: 'Batch Code' },
  { value: 'SEMESTER', label: 'Semester' },
  { value: 'EXAM_CONTEXT', label: 'Examination Context' },
  { value: 'PUBLICATION_RELEASE', label: 'Publication Release' },
  { value: 'SUBJECT_CODE', label: 'Subject Code' },
  { value: 'COMPONENT_CODE', label: 'Component Code' },
  { value: 'MARKS', label: 'Marks' },
  { value: 'MAX_MARKS', label: 'Max Marks' },
  { value: 'GRADE', label: 'Grade' },
  { value: 'GRADE_POINT', label: 'Grade Point' },
  { value: 'CREDITS', label: 'Credits' },
  { value: 'OFFICIAL_METRIC', label: 'Official Aggregate Metric' },
  { value: 'EXCEPTIONAL_STATUS', label: 'Exceptional Status' },
];

export const BulkResultImportPage: React.FC = () => {
  const [page, setPage] = useState(0);
  const [selectedJobId, setSelectedJobId] = useState<number | undefined>();
  const [previousJobId, setPreviousJobId] = useState<number | undefined>();

  const jobs = useImportJobs({ page, size: 10 });
  const jobDetail = useImportJobDetail(selectedJobId);
  const profiles = useMappingProfiles();
  const contexts = useExamContexts();
  const inv = useInvalidateResults();

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [uploadProgress, setUploadProgress] = useState<number>(0);
  const [busy, setBusy] = useState(false);

  // Mapping state
  const [sheetName, setSheetName] = useState('');
  const [headerRowIndex, setHeaderRowIndex] = useState(0);
  const [layoutKind, setLayoutKind] = useState<ImportLayoutKind>('LONG');
  const [selectedProfileVersionId, setSelectedProfileVersionId] = useState<number | ''>('');
  const [defaultExamContextId, setDefaultExamContextId] = useState<number | ''>('');
  const [columns, setColumns] = useState<MappingTargetConfig[]>([]);

  // Candidate partitions loaded for previewed job
  const [previewCandidates, setPreviewCandidates] = useState<CandidateDetailView[]>([]);
  const [selectedCandidateIds, setSelectedCandidateIds] = useState<number[]>([]);
  const [idempotencyKey, setIdempotencyKey] = useState(() => generateIdempotencyKey('imp'));

  const detail = jobDetail.data;
  const sheets = detail?.inspection?.sheets ?? [];
  const activeSheet = useMemo(
    () => sheets.find((s) => s.name === (sheetName || sheets[0]?.name)),
    [sheets, sheetName]
  );

  if (jobs.isLoading) {
    return (
      <PageContainer title="Bulk Result Import">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(jobs.error)) {
    return (
      <PageContainer title="Bulk Result Import">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleFileChange = (file: File | null) => {
    if (!file) {
      setSelectedFile(null);
      return;
    }
    const lower = file.name.toLowerCase();
    if (!lower.endsWith('.xlsx') && !lower.endsWith('.csv')) {
      void notifyForm('error', 'Unsupported file format', 'Only .xlsx and .csv files are supported.');
      return;
    }
    setSelectedFile(file);
  };

  const handleUpload = async () => {
    if (!selectedFile) return;
    setBusy(true);
    setUploadProgress(0);
    try {
      const uploaded = await resultService.uploadImportFile(
        selectedFile,
        previousJobId,
        setUploadProgress
      );
      inv.imports(uploaded.job.id);
      setSelectedJobId(uploaded.job.id);
      setSelectedFile(null);
      const firstSheet = uploaded.inspection?.sheets?.[0];
      if (firstSheet) {
        setSheetName(firstSheet.name);
      }
      const headers = uploaded.inspection?.headerRows?.[0] ?? [];
      setColumns(
        headers.map((h, idx) => ({
          sourceColumnIndex: idx,
          headerPath: h,
          targetCategory: 'IGNORE',
        }))
      );
      await notifyForm(
        'success',
        'Spreadsheet uploaded & inspected',
        `Import Job #${uploaded.job.id} (${uploaded.job.fileFormat}) is ready for mapping.`
      );
    } catch (err) {
      await notifyForm('error', 'Upload failed', isApiError(err) ? err.message : 'Unable to parse file.');
    } finally {
      setBusy(false);
    }
  };

  const loadCandidatesForPreview = async (candidateIds: number[]) => {
    if (!candidateIds.length) {
      setPreviewCandidates([]);
      setSelectedCandidateIds([]);
      return;
    }
    const loaded = await Promise.all(candidateIds.map((id) => resultService.getCandidateDetail(id)));
    setPreviewCandidates(loaded);
    const eligibleIds = loaded
      .filter(
        (c) =>
          c.candidate.lifecycleState !== 'CONFIRMED' &&
          c.candidate.confirmationBlockerCount === 0 &&
          Boolean(c.candidate.currentPreviewDigest)
      )
      .map((c) => c.candidate.id);
    setSelectedCandidateIds(eligibleIds);
  };

  const handleGeneratePreview = async () => {
    if (!detail) return;
    setBusy(true);
    try {
      const preview = await resultService.previewImportJob(detail.job.id, {
        expectedJobVersion: detail.job.version,
        mappingProfileVersionId: selectedProfileVersionId ? Number(selectedProfileVersionId) : null,
        mapping: selectedProfileVersionId
          ? null
          : {
              sheetName: activeSheet?.name ?? sheetName,
              headerRowIndex,
              layoutKind,
              defaultExamContextId: defaultExamContextId ? Number(defaultExamContextId) : null,
              columns,
            },
      });
      inv.imports(detail.job.id);
      await jobDetail.refetch();
      await loadCandidatesForPreview(preview.candidateIds ?? []);
      setIdempotencyKey(generateIdempotencyKey('imp'));
      await notifyForm(
        'success',
        'Import preview generated',
        `${preview.eligiblePartitions} eligible, ${preview.blockedPartitions} blocked.`
      );
    } catch (err) {
      await notifyForm('error', 'Preview failed', isApiError(err) ? err.message : 'Unexpected error');
    } finally {
      setBusy(false);
    }
  };

  const handleConfirmSelected = async () => {
    if (!detail?.previewSummary) return;
    setBusy(true);
    try {
      const selections = previewCandidates
        .filter((c) => selectedCandidateIds.includes(c.candidate.id) && c.candidate.currentPreviewDigest)
        .map((c) => ({
          candidateId: c.candidate.id,
          expectedRevision: c.candidate.currentRevision,
          expectedVersion: c.candidate.version,
          previewDigest: c.candidate.currentPreviewDigest!,
        }));

      const res = await resultService.confirmImportJob(detail.job.id, {
        expectedJobVersion: detail.job.version,
        idempotencyKey,
        selections,
      });
      inv.imports(detail.job.id);
      inv.candidates();
      await jobDetail.refetch();
      await notifyForm(
        'success',
        'Staging confirmation complete',
        `Confirmed: ${res.confirmedPartitions}, Blocked: ${res.blockedPartitions}, Skipped: ${res.skippedPartitions}.`
      );
    } catch (err) {
      if (isApiError(err) && err.status === 409) {
        await notifyForm(
          'warning',
          'Stale preview or conflict',
          'Mapping or dependencies changed. Regenerate preview before confirming.'
        );
      } else {
        await notifyForm('error', 'Confirmation failed', isApiError(err) ? err.message : 'Error');
      }
    } finally {
      setBusy(false);
    }
  };

  const handleDiscardJob = async (jobId: number, version: number) => {
    setBusy(true);
    try {
      await resultService.discardImportJob(jobId, version);
      inv.imports(jobId);
      if (selectedJobId === jobId) setSelectedJobId(undefined);
      await notifyForm('success', 'Import job discarded', `Job #${jobId} discarded.`);
    } catch (err) {
      await notifyForm('error', 'Discard failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const toggleCandidate = (candidateId: number) => {
    setSelectedCandidateIds((prev) => {
      const next = prev.includes(candidateId)
        ? prev.filter((x) => x !== candidateId)
        : [...prev, candidateId];
      setIdempotencyKey(generateIdempotencyKey('imp'));
      return next;
    });
  };

  return (
    <PageContainer
      title="Bulk Result Import"
      subtitle="Upload XLSX/CSV result files, map long or wide layouts, review preliminary issues, and confirm eligible partitions into common staging."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Bulk Result Import' },
      ]}
      actions={
        <div className="flex gap-2">
          <Button variant="secondary" size="sm" onClick={() => void resultService.downloadImportTemplate()}>
            Download CSV Template
          </Button>
          <Link
            to="/college/results/mapping-profiles"
            className="rounded-lg border border-line bg-surface px-3 py-1.5 text-xs font-medium text-content-primary hover:bg-subtle"
          >
            Mapping Profiles
          </Link>
        </div>
      }
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Upload & Inspect Spreadsheet (.xlsx / .csv)" />
          <CardBody className="space-y-4">
            <div
              onDragOver={(e) => e.preventDefault()}
              onDrop={(e) => {
                e.preventDefault();
                handleFileChange(e.dataTransfer.files?.[0] ?? null);
              }}
              className="rounded-lg border-2 border-dashed border-line p-6 text-center"
            >
              <p className="text-sm font-medium text-content-primary">
                Drag and drop an XLSX or CSV file here, or choose a file
              </p>
              <p className="mt-1 text-xs text-content-secondary">
                Server parser enforces strict resource, ZIP-bomb, shared-string, and formula-cache safeguards (DV-06-05).
              </p>
              <div className="mt-3 flex flex-wrap items-center justify-center gap-3">
                <input
                  type="file"
                  accept=".xlsx,.csv"
                  aria-label="Select result spreadsheet"
                  onChange={(e) => handleFileChange(e.target.files?.[0] ?? null)}
                  className="text-xs"
                />
                {selectedFile && (
                  <Button variant="secondary" size="sm" onClick={() => setSelectedFile(null)}>
                    Remove
                  </Button>
                )}
              </div>
              {selectedFile && (
                <p className="mt-2 text-xs font-mono text-primary">
                  Selected: {selectedFile.name} ({selectedFile.size} bytes)
                </p>
              )}
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
              <Input
                label="Previous Job ID (Corrected Reimport)"
                type="number"
                value={previousJobId ? String(previousJobId) : ''}
                onChange={(e) => setPreviousJobId(e.target.value ? Number(e.target.value) : undefined)}
                placeholder="Optional link to prior job"
              />
              <div className="flex items-end">
                <Button
                  variant="primary"
                  onClick={handleUpload}
                  disabled={!selectedFile || busy}
                  isLoading={busy}
                >
                  Upload & Inspect
                </Button>
              </div>
              {uploadProgress > 0 && busy && (
                <div className="flex items-end text-xs text-content-secondary">
                  Upload progress: {uploadProgress}%
                </div>
              )}
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Import Jobs" />
          <CardBody>
            {jobs.data?.content.length ? (
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead>
                    <tr className="text-left text-xs font-semibold text-content-secondary">
                      <th className="py-2 pr-4">ID</th>
                      <th className="py-2 pr-4">Source</th>
                      <th className="py-2 pr-4">Status</th>
                      <th className="py-2 pr-4">Revision</th>
                      <th className="py-2">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {jobs.data.content.map((j) => (
                      <tr key={j.id}>
                        <td className="py-2 pr-4 font-mono text-xs">#{j.id}</td>
                        <td className="py-2 pr-4 font-medium">
                          {j.sourceFilename ?? `Source #${j.sourceId} (${j.fileFormat})`}
                          {j.previousJobId ? (
                            <span className="ml-2 text-xs text-content-secondary">
                              (Reimport of #{j.previousJobId})
                            </span>
                          ) : null}
                        </td>
                        <td className="py-2 pr-4">
                          <ResultStatusBadge status={j.jobStatus} />
                        </td>
                        <td className="py-2 pr-4 text-xs text-content-secondary">
                          Rev {j.jobRevision} · {j.layoutKind ?? 'Unmapped'}
                        </td>
                        <td className="py-2 flex flex-wrap gap-2">
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => setSelectedJobId(j.id)}
                          >
                            Inspect
                          </Button>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => void resultService.downloadImportDiagnostics(j.id)}
                          >
                            Diagnostics CSV
                          </Button>
                          {j.jobStatus !== 'CONFIRMED' && j.jobStatus !== 'DISCARDED' && (
                            <Button
                              variant="danger"
                              size="sm"
                              onClick={() => handleDiscardJob(j.id, j.version)}
                              disabled={busy}
                            >
                              Discard
                            </Button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <p className="text-sm text-content-secondary">No import jobs uploaded yet.</p>
            )}
            <div className="mt-3 flex justify-end gap-2">
              <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                Previous
              </Button>
              <Button
                variant="secondary"
                size="sm"
                disabled={jobs.data?.last ?? true}
                onClick={() => setPage((p) => p + 1)}
              >
                Next
              </Button>
            </div>
          </CardBody>
        </Card>

        {detail && (
          <Card>
            <CardHeader
              title={`Job #${detail.job.id} (${detail.job.fileFormat})`}
              action={<ResultStatusBadge status={detail.job.jobStatus} />}
            />
            <CardBody className="space-y-6">
              {detail.inspection?.diagnostics && detail.inspection.diagnostics.length > 0 && (
                <Alert variant="info" title="Parser Diagnostics">
                  <ul className="list-disc pl-5 text-xs">
                    {detail.inspection.diagnostics.map((d, i) => (
                      <li key={i}>{d}</li>
                    ))}
                  </ul>
                </Alert>
              )}

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-4">
                <Select
                  label="Worksheet"
                  value={sheetName || sheets[0]?.name || ''}
                  onChange={(e) => setSheetName(e.target.value)}
                  options={sheets.map((s) => ({
                    value: s.name,
                    label: `${s.name} (~${s.rowCountEstimate} rows)`,
                  }))}
                />
                <Select
                  label="Layout"
                  value={layoutKind}
                  onChange={(e) => setLayoutKind(e.target.value as ImportLayoutKind)}
                  options={[
                    { value: 'LONG', label: 'Long Format (Row per unit/observation)' },
                    { value: 'WIDE', label: 'Wide Format (Dynamic Subject columns)' },
                  ]}
                />
                <Select
                  label="Saved Mapping Profile (Optional)"
                  value={selectedProfileVersionId ? String(selectedProfileVersionId) : ''}
                  onChange={(e) =>
                    setSelectedProfileVersionId(e.target.value ? Number(e.target.value) : '')
                  }
                  options={[
                    { value: '', label: 'One-time custom mapping' },
                    ...(profiles.data ?? [])
                      .filter((p) => !p.archived)
                      .map((p) => ({
                        value: String(p.latestVersionId),
                        label: `${p.code} v${p.latestVersionNumber} (${p.layoutKind})`,
                      })),
                  ]}
                />
                <Select
                  label="Default Exam Context"
                  value={defaultExamContextId ? String(defaultExamContextId) : ''}
                  onChange={(e) =>
                    setDefaultExamContextId(e.target.value ? Number(e.target.value) : '')
                  }
                  options={[
                    { value: '', label: 'From file / none' },
                    ...(contexts.data ?? []).map((c) => ({
                      value: String(c.id),
                      label: `${c.sessionCode} (${c.kind})`,
                    })),
                  ]}
                />
              </div>

              {!selectedProfileVersionId && columns.length > 0 && (
                <div className="space-y-2">
                  <h4 className="text-xs font-semibold text-content-secondary">
                    Column Mapping (Header Row #{headerRowIndex + 1})
                  </h4>
                  <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 lg:grid-cols-3">
                    {columns.map((col, idx) => (
                      <div key={idx} className="rounded-lg border border-line p-2.5 text-xs space-y-1.5">
                        <div className="font-mono font-semibold truncate" title={col.headerPath}>
                          Col {col.sourceColumnIndex + 1}: {col.headerPath}
                        </div>
                        <select
                          aria-label={`Map column ${col.headerPath}`}
                          value={col.targetCategory}
                          onChange={(e) => {
                            const next = [...columns];
                            next[idx] = {
                              ...next[idx],
                              targetCategory: e.target.value as MappingTargetConfig['targetCategory'],
                            };
                            setColumns(next);
                          }}
                          className="w-full rounded border border-line bg-surface px-2 py-1 text-xs"
                        >
                          {TARGET_OPTIONS.map((opt) => (
                            <option key={opt.value} value={opt.value}>
                              {opt.label}
                            </option>
                          ))}
                        </select>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <div className="flex flex-wrap gap-2">
                <Button variant="primary" onClick={handleGeneratePreview} isLoading={busy}>
                  Generate Staging Preview
                </Button>
                <Input
                  value={String(headerRowIndex)}
                  onChange={(e) => setHeaderRowIndex(Math.max(0, Number(e.target.value) || 0))}
                  aria-label="Header Row Index"
                  className="w-24"
                />
              </div>

              {detail.previewSummary && (
                <div className="space-y-4 border-t border-line pt-4">
                  <div className="grid grid-cols-2 gap-3 sm:grid-cols-5 text-center">
                    <div className="rounded border border-line p-2">
                      <div className="font-bold">{detail.previewSummary.sourceRows}</div>
                      <div className="text-xs text-content-secondary">Source Rows</div>
                    </div>
                    <div className="rounded border border-line p-2">
                      <div className="font-bold">{detail.previewSummary.distinctStudents}</div>
                      <div className="text-xs text-content-secondary">Distinct Students</div>
                    </div>
                    <div className="rounded border border-line p-2">
                      <div className="font-bold">{detail.previewSummary.eligiblePartitions}</div>
                      <div className="text-xs text-content-secondary">Eligible Partitions</div>
                    </div>
                    <div className="rounded border border-line p-2">
                      <div className="font-bold">{detail.previewSummary.blockedPartitions}</div>
                      <div className="text-xs text-content-secondary">Blocked Partitions</div>
                    </div>
                    <div className="rounded border border-line p-2">
                      <div className="font-bold">{detail.previewSummary.conflictCount}</div>
                      <div className="text-xs text-content-secondary">Conflicts</div>
                    </div>
                  </div>

                  {detail.previewSummary.reimportComparison?.countsByDisposition && (
                    <div className="rounded-lg border border-line bg-subtle/40 p-3 text-xs">
                      <strong>Corrected Reimport Comparison: </strong>
                      {Object.entries(detail.previewSummary.reimportComparison.countsByDisposition)
                        .map(([k, v]) => `${k}: ${v}`)
                        .join(' · ')}
                    </div>
                  )}

                  {previewCandidates.length > 0 && (
                    <div className="divide-y divide-line rounded-lg border border-line">
                      {previewCandidates.map((cd) => {
                        const c = cd.candidate;
                        const confirmed = c.lifecycleState === 'CONFIRMED';
                        const selectable =
                          !confirmed &&
                          c.confirmationBlockerCount === 0 &&
                          Boolean(c.currentPreviewDigest);
                        return (
                          <label
                            key={c.id}
                            className="flex items-center justify-between px-3 py-2 text-xs"
                          >
                            <div className="flex items-center gap-2">
                              <input
                                type="checkbox"
                                checked={confirmed || selectedCandidateIds.includes(c.id)}
                                disabled={!selectable || busy}
                                onChange={() => selectable && toggleCandidate(c.id)}
                              />
                              <span className="font-medium">
                                Candidate #{c.id} ({c.provisionalKey ?? 'Unresolved Key'})
                              </span>
                            </div>
                            <ResultStatusBadge
                              status={confirmed ? 'CONFIRMED' : selectable ? 'PREVIEWED' : 'BLOCKED'}
                              label={
                                confirmed
                                  ? 'Confirmed (Locked)'
                                  : selectable
                                  ? 'Eligible'
                                  : 'Blocked'
                              }
                            />
                          </label>
                        );
                      })}
                    </div>
                  )}

                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs text-content-secondary">
                      Idempotency Key: {idempotencyKey}
                    </span>
                    <Button
                      variant="primary"
                      onClick={handleConfirmSelected}
                      disabled={busy || selectedCandidateIds.length === 0}
                      isLoading={busy}
                    >
                      Confirm Eligible Partitions ({selectedCandidateIds.length})
                    </Button>
                  </div>
                </div>
              )}
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
