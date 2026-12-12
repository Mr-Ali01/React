import React, { useState } from 'react';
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

export const BulkStudentImportPage: React.FC = () => {
  const navigate = useNavigate();
  const { data: metadata, isLoading: metadataLoading } = useImportTemplateMetadata();
  const { data: historyJobs } = useImportJobs();
  const previewMutation = usePreviewBulkImport();
  const confirmMutation = useConfirmBulkImport();
  const resumeMutation = useResumeBulkImport();

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [showCustomMapping, setShowCustomMapping] = useState(false);
  const [customMapping, setCustomMapping] = useState<Record<string, string>>({});
  const [admissionMode, setAdmissionMode] = useState<RegistrationMode>('REGISTER_AND_ENROLL');
  const [activeJob, setActiveJob] = useState<StudentImportJobResponse | null>(null);
  const [showHistory, setShowHistory] = useState(false);
  const [bannerError, setBannerError] = useState<string | null>(null);
  const [bannerSuccess, setBannerSuccess] = useState<string | null>(null);

  const handlePreview = async (e: React.FormEvent) => {
    e.preventDefault();
    setBannerError(null);
    setBannerSuccess(null);
    if (!selectedFile) {
      setBannerError('Please select a .xlsx or .csv file to validate.');
      return;
    }
    try {
      const cleanedMapping: Record<string, string> = {};
      Object.entries(customMapping).forEach(([k, v]) => {
        if (v.trim()) cleanedMapping[k] = v.trim();
      });
      const result = await previewMutation.mutateAsync({
        file: selectedFile,
        columnMapping: cleanedMapping,
      });
      setActiveJob(result);
      setShowHistory(false);
      setBannerSuccess(
        `Preview ready: ${result.validRows} valid row(s), ${result.invalidRows} invalid row(s).`
      );
    } catch (err) {
      setBannerError(getStudentErrorMessage(err, 'Unable to parse and validate import file.'));
    }
  };

  const handleConfirm = async () => {
    if (!activeJob) return;
    setBannerError(null);
    setBannerSuccess(null);
    try {
      const result = await confirmMutation.mutateAsync({
        jobId: activeJob.id,
        payload: {
          mode: admissionMode,
          expectedVersion: activeJob.version,
        },
      });
      setActiveJob(result);
      setBannerSuccess(
        `Import finished (${result.status}): ${result.succeededRows} student(s) imported, ${result.failedRows} failed.`
      );
    } catch (err) {
      setBannerError(getStudentErrorMessage(err, 'Unable to execute bulk import.'));
    }
  };

  const handleResume = async () => {
    if (!activeJob) return;
    setBannerError(null);
    setBannerSuccess(null);
    try {
      const result = await resumeMutation.mutateAsync({
        jobId: activeJob.id,
        payload: {
          mode: admissionMode,
          expectedVersion: activeJob.version,
        },
      });
      setActiveJob(result);
      setBannerSuccess(
        `Resumed import (${result.status}): ${result.succeededRows} succeeded, ${result.failedRows} failed.`
      );
    } catch (err) {
      setBannerError(getStudentErrorMessage(err, 'Unable to resume interrupted import job.'));
    }
  };

  const handleInspectHistoryJob = async (jobId: number) => {
    setBannerError(null);
    try {
      const full = await studentService.getImportJob(jobId);
      setActiveJob(full);
      setShowHistory(false);
    } catch (err) {
      setBannerError(getStudentErrorMessage(err, 'Unable to load import job details.'));
    }
  };

  const totalColumns = metadata?.columns.length ?? 17;

  return (
    <PageContainer
      title="Bulk Student Import"
      subtitle="Import students into Acadlytic through an Excel (.xlsx) or CSV (.csv) file using validated templates."
      breadcrumbs={[{ label: 'Students' }, { label: 'Bulk Import' }]}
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
            value={String(totalColumns)}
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
              { step: '3. Upload File', desc: 'Upload .xlsx or .csv (max 5 MB / 2,000 rows).' },
              { step: '4. Validate Preview', desc: 'Review valid, duplicate, and error rows with zero DB writes.' },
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
              {!historyJobs || historyJobs.length === 0 ? (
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
              <div className="md:col-span-2">
                <label className="block text-xs font-medium text-slate-600 dark:text-slate-300 mb-1">
                  Select Excel (.xlsx) or CSV (.csv) File *
                </label>
                <input
                  type="file"
                  accept=".xlsx,.csv"
                  aria-label="Import Spreadsheet File"
                  onChange={(e) => setSelectedFile(e.target.files?.[0] ?? null)}
                  className="block w-full text-sm text-slate-600 dark:text-slate-300"
                />
              </div>
              <div className="flex flex-wrap justify-end gap-2">
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => setShowCustomMapping((prev) => !prev)}
                >
                  {showCustomMapping ? 'Hide Column Mapping' : 'Custom Column Mapping'}
                </Button>
                <Button type="submit" disabled={previewMutation.isPending}>
                  <Upload className="h-4 w-4 mr-1.5" />
                  {previewMutation.isPending ? 'Validating...' : 'Validate & Preview'}
                </Button>
              </div>
            </div>

            {showCustomMapping && metadata && (
              <div className="rounded-lg border border-slate-200 dark:border-slate-800 p-4 space-y-3">
                <div className="text-xs text-slate-500">
                  Optional: if your spreadsheet uses different column headers, enter your file&apos;s header name beside each canonical field.
                </div>
                <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
                  {metadata.columns.map((col) => (
                    <Input
                      key={col.key}
                      label={col.label}
                      placeholder={`Default: ${col.label}`}
                      value={customMapping[col.key] ?? ''}
                      onChange={(e) =>
                        setCustomMapping((prev) => ({ ...prev, [col.key]: e.target.value }))
                      }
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
        ) : (
          metadata && (
            <Card title="Import Rules & College Reference Data">
              <div className="p-4 grid grid-cols-1 lg:grid-cols-2 gap-4 text-sm">
                <ul className="space-y-1.5 text-slate-600 dark:text-slate-300 list-disc pl-5">
                  <li>Dates must use <strong>YYYY-MM-DD</strong> format (e.g. 2006-07-15).</li>
                  <li>Gender accepts <strong>MALE</strong>, <strong>FEMALE</strong>, <strong>OTHER</strong>, or <strong>PREFER_NOT_TO_SAY</strong>.</li>
                  <li>XLSX Hall Ticket Number cells must be <strong>text-formatted</strong>; numeric/formula cells are rejected to protect leading zeros.</li>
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
          <Card title={`Validation & Execution Preview — Job #${activeJob.id} (${activeJob.sourceFilename})`}>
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

              {/* Execution Controls */}
              <div className="flex flex-wrap items-end justify-between gap-4 pt-2 border-t border-slate-200 dark:border-slate-800">
                <div className="w-full sm:w-72">
                  <Select
                    label="Admission Mode for Valid Rows"
                    value={admissionMode}
                    onChange={(e) => setAdmissionMode(e.target.value as RegistrationMode)}
                    options={[
                      { value: 'REGISTER_AND_ENROLL', label: 'Register & Enroll (ACTIVE + Subjects)' },
                      { value: 'REGISTER', label: 'Register Only (ADMITTED)' },
                    ]}
                  />
                </div>
                <div className="flex flex-wrap gap-2">
                  {activeJob.status === 'PREVIEWED' && activeJob.validRows > 0 && (
                    <Button
                      type="button"
                      disabled={confirmMutation.isPending}
                      onClick={handleConfirm}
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
                      disabled={resumeMutation.isPending}
                      onClick={handleResume}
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
