import React, { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  Download,
  FileSpreadsheet,
  History,
  Play,
  RefreshCw,
  Upload,
  Users,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { EmptyState, KpiCard, StatusBadge } from '@/components/dashboard';
import {
  Alert,
  Button,
  Card,
  Input,
  LoadingSpinner,
  Select,
} from '@/components/ui';
import { studentService } from '@/services/studentService';
import {
  getStudentErrorMessage,
  useConfirmBulkImport,
  useImportJobs,
  useImportTemplateMetadata,
  usePreviewBulkImport,
  useResumeBulkImport,
} from '@/hooks/useStudents';
import type { RegistrationMode, StudentImportJobResponse } from '@/types/students';

const normalizedSourceHeader = (value: string) => value.toLowerCase().replace(/[^a-z0-9]+/g, '');

export const BulkStudentImportPage: React.FC = () => {
  const navigate = useNavigate();
  const { data: metadata, isLoading: metadataLoading, error: metadataError } = useImportTemplateMetadata();
  const { data: historyJobs, isLoading: jobsLoading, error: jobsError } = useImportJobs();
  const previewMutation = usePreviewBulkImport();
  const confirmMutation = useConfirmBulkImport();
  const resumeMutation = useResumeBulkImport();

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);
  const [dragOver, setDragOver] = useState(false);
  const [showCustomMapping, setShowCustomMapping] = useState(false);
  const [customMapping, setCustomMapping] = useState<Record<string, string>>({});
  const [admissionMode, setAdmissionMode] = useState<RegistrationMode>('REGISTER_AND_ENROLL');
  const [result, setResult] = useState<{
    source: 'candidate' | 'history';
    revision: number;
    job: StudentImportJobResponse;
  } | null>(null);
  const activeJob = result?.job;
  const [showHistory, setShowHistory] = useState(false);
  const [bannerError, setBannerError] = useState<string | null>(null);
  const [bannerSuccess, setBannerSuccess] = useState<string | null>(null);
  const [needsPreview, setNeedsPreview] = useState(false);
  const [previewing, setPreviewing] = useState(false);
  const requestRevision = useRef(0);
  const pendingPreview = useRef<number | null>(null);
  const executionLock = useRef(false);
  const [executing, setExecuting] = useState(false);
  const expired = activeJob?.status === 'EXPIRED' ||
    (activeJob?.status === 'PREVIEWED' && Date.parse(activeJob.expiresAt) <= Date.now());
  const canConfirm = activeJob?.status === 'PREVIEWED' && activeJob.validRows > 0 && !expired;

  const invalidateCandidate = () => {
    ++requestRevision.current;
    if (result?.source === 'candidate' || pendingPreview.current !== null) setNeedsPreview(true);
    pendingPreview.current = null;
    setPreviewing(false);
    setResult(null);
    setBannerError(null);
    setBannerSuccess(null);
  };

  const selectFiles = (files: FileList | null) => {
    if (executionLock.current || !files?.length) return;
    invalidateCandidate();
    setSelectedFile(null);
    if (files.length !== 1) {
      setBannerError('Select one CSV or XLSX file at a time.');
      return;
    }
    const file = files[0];
    if (!/\.(csv|xlsx)$/i.test(file.name)) {
      setBannerError('Unsupported file format. Choose a CSV or XLSX file.');
    } else if (file.size === 0) {
      setBannerError('The selected file is empty.');
    } else if (file.size > 5 * 1024 * 1024) {
      setBannerError('The selected file exceeds 5 MiB.');
    } else {
      setSelectedFile(file);
    }
  };

  const handlePreview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (executionLock.current || pendingPreview.current !== null) return;
    const revision = ++requestRevision.current;
    setResult(null);
    setBannerError(null);
    setBannerSuccess(null);
    if (!selectedFile) {
      setBannerError('Choose a CSV or XLSX file to validate.');
      return;
    }
    const cleanedMapping: Record<string, string> = {};
    const sourceHeaders = new Set<string>();
    for (const [key, value] of Object.entries(customMapping)) {
      if (!value.trim()) continue;
      const field = metadata?.columns.find((col) => col.key === key);
      const source = normalizedSourceHeader(value);
      if (!field || !source) {
        setBannerError(`Enter a recognizable uploaded column header for ${field?.label ?? key}.`);
        return;
      }
      if (sourceHeaders.has(source)) {
        setBannerError(`Uploaded column "${value.trim()}" is mapped to multiple application fields.`);
        return;
      }
      cleanedMapping[key] = value.trim();
      sourceHeaders.add(source);
    }
    pendingPreview.current = revision;
    setPreviewing(true);
    try {
      const job = await previewMutation.mutateAsync({ file: selectedFile, columnMapping: cleanedMapping });
      if (revision !== requestRevision.current) return;
      setResult({ source: 'candidate', revision, job });
      setNeedsPreview(false);
      setShowHistory(false);
      setBannerSuccess(`Preview ready: ${job.validRows} valid row(s), ${job.invalidRows} invalid row(s).`);
    } catch (err) {
      if (revision === requestRevision.current) {
        setBannerError(getStudentErrorMessage(err, 'Unable to parse and validate import file.'));
      }
    } finally {
      if (pendingPreview.current === revision) {
        pendingPreview.current = null;
        setPreviewing(false);
      }
    }
  };

  const handleExecution = async (resume: boolean) => {
    if (!result || result.revision !== requestRevision.current || executionLock.current) return;
    const { job } = result;
    if (resume ? job.status !== 'EXECUTING' : !canConfirm || Date.parse(job.expiresAt) <= Date.now()) return;
    executionLock.current = true;
    setExecuting(true);
    setBannerError(null);
    setBannerSuccess(null);
    try {
      const mutation = resume ? resumeMutation : confirmMutation;
      const updated = await mutation.mutateAsync({
        jobId: job.id, payload: { mode: admissionMode, expectedVersion: job.version },
      });
      setResult({ ...result, job: updated });
      setBannerSuccess(`${resume ? 'Resumed import' : 'Import finished'} (${updated.status}): ${updated.succeededRows} succeeded, ${updated.failedRows} failed.`);
    } catch (err) {
      const message = getStudentErrorMessage(err, 'Unable to verify the import outcome.');
      setBannerError(`${message} Inspect Job #${job.id} in Import History before attempting another execution.`);
      setShowHistory(true);
      setResult(null);
    } finally {
      executionLock.current = false;
      setExecuting(false);
    }
  };

  const handleInspectHistoryJob = async (jobId: number) => {
    if (executionLock.current) return;
    const revision = ++requestRevision.current;
    pendingPreview.current = null;
    setPreviewing(false);
    setResult(null);
    setBannerError(null);
    setBannerSuccess(null);
    try {
      const job = await studentService.getImportJob(jobId);
      if (revision !== requestRevision.current) return;
      setResult({ source: 'history', revision, job });
      setShowHistory(false);
    } catch (err) {
      if (revision === requestRevision.current) {
        setBannerError(getStudentErrorMessage(err, 'Unable to load import job details.'));
      }
    }
  };

  return (
    <PageContainer
      title="Bulk Student Import"
      subtitle="Import students into Acadlytic through an Excel (.xlsx) or CSV (.csv) file using validated templates."
      breadcrumbs={[{ label: 'Students', href: '/college/students' }, { label: 'Bulk Import' }]}
      actions={
        <div className="flex flex-wrap items-center gap-2">
          <Button type="button" variant="secondary" onClick={() => navigate('/college/students')}>
            <ArrowLeft className="h-4 w-4 mr-1.5" />
            Student Directory
          </Button>
          <a
            href={studentService.getImportTemplateDownloadUrl('XLSX')}
            className="inline-flex items-center justify-center rounded-lg px-3 py-2 text-sm font-medium border border-line bg-surface hover:bg-subtle text-content-primary"
          >
            <Download className="h-4 w-4 mr-1.5" />
            XLSX Template
          </a>
          <a
            href={studentService.getImportTemplateDownloadUrl('CSV')}
            className="inline-flex items-center justify-center rounded-lg px-3 py-2 text-sm font-medium border border-line bg-surface hover:bg-subtle text-content-primary"
          >
            <Download className="h-4 w-4 mr-1.5" />
            CSV Template
          </a>
          <Button
            type="button"
            variant="secondary"
            onClick={() => setShowHistory((prev) => !prev)}
          >
            <History className="h-4 w-4 mr-1.5" />
            Import History
          </Button>
        </div>
      }
    >
      <div className="space-y-6">
        {bannerError && <Alert variant="error">{bannerError}</Alert>}
        {bannerSuccess && <Alert variant="success">{bannerSuccess}</Alert>}

        {/* KPI Cards */}
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
          <KpiCard
            label="Template Columns"
            value={metadata ? String(metadata.columns.length) : null}
            helperText="Required + optional fields"
            icon={FileSpreadsheet}
            tone="info"
          />
          <KpiCard
            label="Ready to Import"
            value={activeJob ? String(activeJob.validRows) : '0'}
            helperText="Valid rows in preview"
            icon={CheckCircle2}
            tone="success"
          />
          <KpiCard
            label="Validation Errors"
            value={activeJob ? String(activeJob.invalidRows) : '0'}
            helperText="Rows with issues or duplicates"
            icon={AlertTriangle}
            tone="warning"
          />
          <KpiCard
            label="Imported Students"
            value={activeJob ? String(activeJob.succeededRows) : '0'}
            helperText="Committed in current job"
            icon={Users}
            tone="info"
          />
        </div>

        {/* 5-Step Workflow Guide */}
        <Card title="Import Workflow: From Template to Students">
          <div className="p-4 grid grid-cols-1 sm:grid-cols-5 gap-3 text-xs">
            {[
              { step: '1. Download Template', desc: 'Get official XLSX (text-formatted Hall Tickets) or CSV.' },
              { step: '2. Fill Data', desc: 'Use active Course, Batch, Section codes and YYYY-MM-DD dates.' },
              { step: '3. Select File', desc: 'Choose XLSX or CSV (max 5 MiB / 2,000 rows).' },
              { step: '4. Validate Preview', desc: 'Review valid, duplicate, and error rows before creating Student records.' },
              { step: '5. Confirm Import', desc: 'Admit valid rows atomically via the shared admission engine.' },
            ].map((item) => (
              <div
                key={item.step}
                className="rounded-lg border border-slate-200 dark:border-slate-800 p-3 space-y-1"
              >
                <div className="font-semibold text-sm">{item.step}</div>
                <div className="text-slate-500">{item.desc}</div>
              </div>
            ))}
          </div>
        </Card>

        {/* Import History Drawer/Card */}
        {showHistory && (
          <Card title="Recent Bulk Import Jobs">
            <div className="p-4">
              {jobsLoading ? (
                <LoadingSpinner />
              ) : jobsError ? (
                <Alert variant="error">{getStudentErrorMessage(jobsError, 'Unable to load import jobs.')}</Alert>
              ) : !historyJobs || historyJobs.length === 0 ? (
                <EmptyState
                  title="No import jobs yet"
                  description="Upload a spreadsheet below to create your first validated import preview."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full text-sm text-left">
                    <thead className="text-xs uppercase text-slate-500 border-b border-slate-200 dark:border-slate-800">
                      <tr>
                        <th className="py-2 pr-3">Job</th>
                        <th className="py-2 pr-3">File</th>
                        <th className="py-2 pr-3">Status</th>
                        <th className="py-2 pr-3">Valid / Invalid</th>
                        <th className="py-2 pr-3">Succeeded / Failed</th>
                        <th className="py-2">Action</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                      {historyJobs.map((job) => (
                        <tr key={job.id}>
                          <td className="py-2 pr-3 font-mono">#{job.id}</td>
                          <td className="py-2 pr-3">{job.sourceFilename}</td>
                          <td className="py-2 pr-3">
                            <StatusBadge
                              variant={job.status === 'COMPLETED' ? 'success' : 'info'}
                              label={job.status}
                            />
                          </td>
                          <td className="py-2 pr-3">
                            {job.validRows} / {job.invalidRows}
                          </td>
                          <td className="py-2 pr-3">
                            {job.succeededRows} / {job.failedRows}
                          </td>
                          <td className="py-2">
                            <Button
                              type="button"
                              size="sm"
                              variant="secondary"
                              disabled={executing}
                              onClick={() => handleInspectHistoryJob(job.id)}
                            >
                              Inspect
                            </Button>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          </Card>
        )}

        {/* Upload & Mapping Form */}
        <Card title="Upload Spreadsheet & Validate">
          <form onSubmit={handlePreview} className="p-4 space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4 items-end">
              <div
                className={`md:col-span-2 space-y-3 rounded-lg border-2 border-dashed p-4 ${dragOver ? 'border-primary bg-primary/5' : 'border-line'}`}
                role="group"
                aria-label="Spreadsheet file selection"
                onDragOver={(event) => {
                  event.preventDefault();
                  event.dataTransfer.dropEffect = executing ? 'none' : 'copy';
                  if (!executing) setDragOver(true);
                }}
                onDragLeave={(event) => {
                  if (!(event.relatedTarget instanceof Node) || !event.currentTarget.contains(event.relatedTarget)) {
                    setDragOver(false);
                  }
                }}
                onDrop={(event) => {
                  event.preventDefault();
                  setDragOver(false);
                  selectFiles(event.dataTransfer.files);
                }}
              >
                <p className="text-sm text-content-secondary">Drop one CSV or XLSX file here, up to 5 MiB and 2,000 data rows.</p>
                {selectedFile && (
                  <p className="break-all text-sm" aria-live="polite">
                    <strong>{selectedFile.name}</strong> · {selectedFile.name.toLowerCase().endsWith('.xlsx') ? 'XLSX' : 'CSV'} · {selectedFile.size.toLocaleString()} bytes
                  </p>
                )}
                <input
                  ref={fileInput}
                  type="file"
                  accept=".xlsx,.csv"
                  aria-label="Import Spreadsheet File"
                  disabled={executing}
                  className="hidden"
                  onChange={(event) => {
                    selectFiles(event.currentTarget.files);
                    event.currentTarget.value = '';
                  }}
                />
                <div className="flex flex-wrap gap-2">
                  <Button type="button" variant="secondary" disabled={executing} onClick={() => fileInput.current?.click()}>
                    {selectedFile ? 'Replace File' : 'Browse Files'}
                  </Button>
                  {selectedFile && (
                    <Button type="button" variant="secondary" disabled={executing} onClick={() => {
                      if (executionLock.current) return;
                      invalidateCandidate();
                      setSelectedFile(null);
                    }}>Remove File</Button>
                  )}
                </div>
              </div>
              <div className="flex flex-wrap justify-end gap-2">
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => setShowCustomMapping((prev) => !prev)}
                >
                  {showCustomMapping ? 'Hide Column Mapping' : 'Custom Column Mapping'}
                </Button>
                <Button type="submit" disabled={!selectedFile || previewing || executing}>
                  <Upload className="h-4 w-4 mr-1.5" />
                  {previewing ? 'Validating...' : 'Validate & Preview'}
                </Button>
              </div>
            </div>

            {needsPreview && <p role="status" className="text-sm text-content-secondary">The candidate changed. Validate &amp; Preview again before importing it.</p>}
            {showCustomMapping && metadata && (
              <div className="rounded-lg border border-slate-200 dark:border-slate-800 p-4 space-y-3">
                <div className="text-xs text-slate-500">
                  Enter the uploaded spreadsheet column beside its application field. Leave it blank to use the canonical header or key. Required columns are marked with an asterisk.
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                  {metadata.columns.map((col) => (
                    <Input
                      key={col.key}
                      label={col.label}
                      placeholder={`Canonical header: ${col.label}`}
                      helperText={`Application key: ${col.key}${col.required ? ' · Required' : ' · Optional'}`}
                      disabled={executing}
                      value={customMapping[col.key] ?? ''}
                      onChange={(e) => {
                        if (executionLock.current) return;
                        const value = e.target.value;
                        if (normalizedSourceHeader(value) !== normalizedSourceHeader(customMapping[col.key] ?? '') ||
                            Boolean(value.trim()) !== Boolean(customMapping[col.key]?.trim())) {
                          invalidateCandidate();
                        }
                        setCustomMapping((prev) => ({ ...prev, [col.key]: value }));
                      }}
                    />
                  ))}
                </div>
              </div>
            )}
          </form>
        </Card>

        {/* Template Rules & College Reference */}
        {metadataLoading ? (
          <LoadingSpinner />
        ) : metadataError ? (
          <Alert variant="error">
            {getStudentErrorMessage(metadataError, 'Unable to load import template metadata.')}
          </Alert>
        ) : (
          metadata && (
            <Card title="Import Rules & College Reference Data">
              <div className="p-4 grid grid-cols-1 lg:grid-cols-2 gap-4 text-sm">
                <ul className="space-y-1.5 text-slate-600 dark:text-slate-300 list-disc pl-5">
                  <li>Date of Birth and Admission Date text must use <strong>YYYY-MM-DD</strong> (for example, 2026-12-12). Native XLSX date cells are also accepted.</li>
                  <li>Gender accepts <strong>MALE</strong>, <strong>FEMALE</strong>, <strong>OTHER</strong>, or <strong>PREFER_NOT_TO_SAY</strong>.</li>
                  <li>XLSX Hall Ticket Number cells must be <strong>text-formatted</strong>; numeric/formula cells are rejected to protect leading zeros.</li>
                  <li>Leave Section Roll No. blank for automatic allocation in the selected Section. Valid explicit rolls are processed first. Preview reserves no rolls; availability is checked at import.</li>
                  <li>Preview runs <strong>zero operational database writes</strong>; students are admitted only after explicit confirmation.</li>
                </ul>
                <div className="space-y-2 text-xs text-slate-600 dark:text-slate-300">
                  <div>
                    <strong>Active Courses ({metadata.courses.length}):</strong>{' '}
                    {metadata.courses.map((c) => c.code).join(', ') || 'None'}
                  </div>
                  <div>
                    <strong>Active Batches ({metadata.batches.length}):</strong>{' '}
                    {metadata.batches
                      .map((b) => `${b.code} [${b.courseCode}${b.sectionRequired ? ', Sec Req' : ''}]`)
                      .join(', ') || 'None'}
                  </div>
                  <div>
                    <strong>Active Sections ({metadata.sections.length}):</strong>{' '}
                    {metadata.sections.map((s) => `${s.batchCode}:${s.code}`).join(', ') || 'None'}
                  </div>
                </div>
              </div>
            </Card>
          )
        )}

        {/* Active Job Preview & Execution Results */}
        {activeJob && (
          <Card title={`${result?.source === 'history' ? 'Historical Import Job' : 'Current Candidate Preview'} — Job #${activeJob.id} (${activeJob.sourceFilename})`}>
            <div className="p-4 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex flex-wrap items-center gap-3 text-sm">
                  <StatusBadge
                    variant={
                      activeJob.status === 'COMPLETED'
                        ? 'success'
                        : activeJob.status === 'PREVIEWED'
                          ? 'info'
                          : 'warning'
                    }
                    label={activeJob.status}
                  />
                  <span>
                    Total: <strong>{activeJob.totalRows}</strong> · Valid:{' '}
                    <strong className="text-emerald-600">{activeJob.validRows}</strong> · Invalid:{' '}
                    <strong className="text-rose-600">{activeJob.invalidRows}</strong> · Duplicates:{' '}
                    <strong>{activeJob.duplicateRows}</strong>
                  </span>
                  <span>
                    Succeeded: <strong>{activeJob.succeededRows}</strong> · Failed:{' '}
                    <strong>{activeJob.failedRows}</strong> · Skipped:{' '}
                    <strong>{activeJob.skippedRows}</strong> · Pending:{' '}
                    <strong>{activeJob.pendingRows}</strong>
                  </span>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <a
                    href={studentService.getImportReportDownloadUrl(activeJob.id, 'CSV')}
                    className="inline-flex items-center rounded-lg px-3 py-1.5 text-xs font-medium border border-line bg-surface hover:bg-subtle"
                  >
                    <Download className="h-3.5 w-3.5 mr-1" />
                    Export CSV Report
                  </a>
                  <a
                    href={studentService.getImportReportDownloadUrl(activeJob.id, 'XLSX')}
                    className="inline-flex items-center rounded-lg px-3 py-1.5 text-xs font-medium border border-line bg-surface hover:bg-subtle"
                  >
                    <Download className="h-3.5 w-3.5 mr-1" />
                    Export XLSX Report
                  </a>
                </div>
              </div>

              <div className="overflow-x-auto border border-slate-200 dark:border-slate-800 rounded-lg">
                <table className="w-full text-sm text-left">
                  <thead className="bg-slate-50 dark:bg-slate-900/60 text-xs uppercase text-slate-500">
                    <tr>
                      <th className="px-3 py-2">#</th>
                      <th className="px-3 py-2">Hall Ticket No.</th>
                      <th className="px-3 py-2">Student Name</th>
                      <th className="px-3 py-2">Course</th>
                      <th className="px-3 py-2">Batch</th>
                      <th className="px-3 py-2">Section</th>
                      <th className="px-3 py-2">Validation</th>
                      <th className="px-3 py-2">Execution</th>
                      <th className="px-3 py-2">Message</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                    {activeJob.rows.map((row) => (
                      <tr key={row.id}>
                        <td className="px-3 py-2 font-mono">{row.importRowNumber}</td>
                        <td className="px-3 py-2 font-mono">{row.hallTicketNumber ?? '—'}</td>
                        <td className="px-3 py-2">{row.fullName || '—'}</td>
                        <td className="px-3 py-2">{row.courseCode || '—'}</td>
                        <td className="px-3 py-2">{row.batchCode || '—'}</td>
                        <td className="px-3 py-2">{row.sectionCode || '—'}</td>
                        <td className="px-3 py-2">
                          <StatusBadge
                            variant={row.validationStatus === 'VALID' ? 'success' : 'error'}
                            label={
                              row.duplicateInFile || row.duplicateInDatabase
                                ? 'DUPLICATE'
                                : row.validationStatus
                            }
                          />
                        </td>
                        <td className="px-3 py-2">
                          <StatusBadge
                            variant={
                              row.executionStatus === 'SUCCEEDED'
                                ? 'success'
                                : row.executionStatus === 'FAILED'
                                  ? 'error'
                                  : 'neutral'
                            }
                            label={row.executionStatus}
                          />
                        </td>
                        <td className="px-3 py-2 text-xs text-slate-600 dark:text-slate-300">
                          {row.errorMessage ?? (row.executionStatus === 'SUCCEEDED' ? 'Imported' : '—')}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              {expired && <Alert variant="warning">This preview has expired. Select the spreadsheet and run Validate &amp; Preview again.</Alert>}
              {result?.source === 'history' && (
                <p className="text-sm text-content-secondary">Actions here apply to historical Job #{activeJob.id} only.</p>
              )}
              {/* Execution Controls */}
              <div className="flex flex-wrap items-end justify-between gap-4 pt-2 border-t border-slate-200 dark:border-slate-800">
                <div className="w-full sm:w-72">
                  <Select
                    label="Admission Mode for Valid Rows"
                    value={admissionMode}
                    disabled={executing}
                    onChange={(e) => setAdmissionMode(e.target.value as RegistrationMode)}
                    options={[
                      { value: 'REGISTER_AND_ENROLL', label: 'Register & Enroll (ACTIVE + Subjects)' },
                      { value: 'REGISTER', label: 'Register Only (ADMITTED)' },
                    ]}
                  />
                </div>
                <div className="flex flex-wrap gap-2">
                  {canConfirm && (
                    <Button
                      type="button"
                      disabled={executing}
                      onClick={() => handleExecution(false)}
                    >
                      <Play className="h-4 w-4 mr-1.5" />
                      {confirmMutation.isPending
                        ? 'Importing...'
                        : `Import ${activeJob.validRows} Valid Students`}
                    </Button>
                  )}
                  {activeJob.status === 'EXECUTING' && (
                    <Button
                      type="button"
                      variant="secondary"
                      disabled={executing}
                      onClick={() => handleExecution(true)}
                    >
                      <RefreshCw className="h-4 w-4 mr-1.5" />
                      {resumeMutation.isPending ? 'Resuming...' : 'Resume Interrupted Import'}
                    </Button>
                  )}
                  {(activeJob.status === 'COMPLETED' ||
                    activeJob.status === 'COMPLETED_WITH_ERRORS') && (
                    <Button
                      type="button"
                      variant="secondary"
                      onClick={() => navigate('/college/students')}
                    >
                      View Student Directory
                    </Button>
                  )}
                </div>
              </div>
            </div>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
