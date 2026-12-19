import React, { useState } from 'react';
import Swal from 'sweetalert2';
import { PageContainer } from '@/components/layout/PageContainer';
import { Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState } from '@/components/results/ResultStatusBadge';
import {
  useCandidateDetail,
  useImportJobs,
  useMappingProfiles,
  useResultCandidates,
} from '@/hooks/useResults';
import {
  useConfirmReimportReconciliation,
  usePreviewReimportReconciliation,
} from '@/hooks/useResultValidation';
import { isApiError } from '@/services/api';
import {
  generateIdempotencyKey,
  isResultFeatureDisabledError,
  resultService,
} from '@/services/resultService';
import type {
  ImportJobDetail,
  ImportPreviewSummary,
  MappingProfileDetail,
} from '@/types/results';
import type {
  ReconcileDisposition,
  ReimportReconcilePreviewResult,
} from '@/types/resultValidation';

function dispositionBadgeClass(d: ReconcileDisposition): string {
  switch (d) {
    case 'CHANGED':
    case 'ADDED':
      return 'bg-blue-100 text-blue-800';
    case 'OMITTED':
      return 'bg-amber-100 text-amber-800';
    case 'CONFLICT':
    case 'AMBIGUOUS':
      return 'bg-rose-100 text-rose-800';
    default:
      return 'bg-slate-100 text-slate-700';
  }
}

export const ReimportReconciliationPage: React.FC = () => {
  const importsQuery = useImportJobs({ page: 0, size: 20 });
  const profilesQuery = useMappingProfiles();
  const confirmedCandidatesQuery = useResultCandidates({ page: 0, size: 50 });

  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [uploading, setUploading] = useState(false);
  const [uploadedJob, setUploadedJob] = useState<ImportJobDetail | null>(null);
  const [selectedProfileId, setSelectedProfileId] = useState('');
  const [profileDetail, setProfileDetail] = useState<MappingProfileDetail | null>(null);
  const [selectedProfileVersionId, setSelectedProfileVersionId] = useState('');
  const [mappingPreview, setMappingPreview] = useState<ImportPreviewSummary | null>(null);
  const [previewingImport, setPreviewingImport] = useState(false);

  const [correctedJobIdText, setCorrectedJobIdText] = useState('');
  const [targetCandidateIdText, setTargetCandidateIdText] = useState('');
  const [partitionKey, setPartitionKey] = useState('PART-A');
  const [reason, setReason] = useState('');
  const [preview, setPreview] = useState<ReimportReconcilePreviewResult | null>(null);
  const [selectedKeys, setSelectedKeys] = useState<string[]>([]);
  const [idemKey, setIdemKey] = useState(() => generateIdempotencyKey('reimp'));

  const targetCandidateId = Number(targetCandidateIdText || 0);
  const targetCandQuery = useCandidateDetail(targetCandidateId);
  const previewMutation = usePreviewReimportReconciliation();
  const confirmMutation = useConfirmReimportReconciliation();

  if (isResultFeatureDisabledError(importsQuery.error)) {
    return (
      <PageContainer title="Corrected File Reimport & Reconciliation">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleUploadCorrectedFile = async () => {
    if (!selectedFile) {
      await Swal.fire({
        icon: 'warning',
        title: 'File required',
        text: 'Select a corrected XLSX or CSV file first.',
      });
      return;
    }
    setUploading(true);
    try {
      const detail = await resultService.uploadImportFile(selectedFile);
      setUploadedJob(detail);
      setCorrectedJobIdText(String(detail.job.id));
      setMappingPreview(null);
      setPreview(null);
      await Swal.fire({
        icon: 'success',
        title: 'Corrected file uploaded & inspected',
        text: `Import Job #${detail.job.id} (${detail.job.sourceFilename ?? 'corrected file'}) created under DV-06-05 parser safeguards.`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Upload rejected',
        text: err instanceof Error ? err.message : 'Unable to upload corrected file.',
      });
    } finally {
      setUploading(false);
    }
  };

  const handleProfileChange = async (profileIdStr: string) => {
    setSelectedProfileId(profileIdStr);
    setSelectedProfileVersionId('');
    setProfileDetail(null);
    if (!profileIdStr) return;
    try {
      const detail = await resultService.getMappingProfileDetail(Number(profileIdStr));
      setProfileDetail(detail);
      if (detail.latestVersion) {
        setSelectedProfileVersionId(String(detail.latestVersion.id));
      }
    } catch {
      setProfileDetail(null);
    }
  };

  const handleMappingPreview = async () => {
    const jobId = Number(correctedJobIdText);
    if (!jobId) {
      await Swal.fire({
        icon: 'warning',
        title: 'Import job required',
        text: 'Upload or select a corrected import job first.',
      });
      return;
    }
    setPreviewingImport(true);
    try {
      const jobDetail =
        uploadedJob && uploadedJob.job.id === jobId
          ? uploadedJob
          : await resultService.getImportJobDetail(jobId);
      const res = await resultService.previewImportJob(jobId, {
        expectedJobVersion: jobDetail.job.version,
        mappingProfileVersionId: selectedProfileVersionId
          ? Number(selectedProfileVersionId)
          : undefined,
      });
      setMappingPreview(res);
      await Swal.fire({
        icon: 'success',
        title: 'Mapping preview generated',
        text: `Job #${jobId} previewed (${res.sourceRows} row(s), ${res.eligiblePartitions} eligible partition(s)).`,
      });
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Mapping preview failed',
        text: err instanceof Error ? err.message : 'Unable to preview import mapping.',
      });
    } finally {
      setPreviewingImport(false);
    }
  };

  const handlePreview = async () => {
    const correctedImportJobId = Number(correctedJobIdText);
    if (!correctedImportJobId || !targetCandidateId || !partitionKey.trim()) {
      await Swal.fire({
        icon: 'warning',
        title: 'Missing fields',
        text: 'Select a corrected import job ID, target confirmed candidate ID, and partition key.',
      });
      return;
    }
    try {
      const res = await previewMutation.mutateAsync({
        correctedImportJobId,
        targetCandidateId,
        partitionKey: partitionKey.trim(),
      });
      setPreview(res);
      setSelectedKeys(
        res.items
          .filter((i) => i.disposition === 'CHANGED' || i.disposition === 'ADDED')
          .map((i) => i.canonicalKey)
      );
      setIdemKey(generateIdempotencyKey('reimp'));
    } catch (err: unknown) {
      await Swal.fire({
        icon: 'error',
        title: 'Preview failed',
        text: err instanceof Error ? err.message : 'Unable to generate reimport reconciliation preview.',
      });
    }
  };

  const handleConfirm = async () => {
    if (!preview || !targetCandQuery.data) return;
    if (!reason.trim() || selectedKeys.length === 0) {
      await Swal.fire({
        icon: 'warning',
        title: 'Selection and reason required',
        text: 'Select at least one eligible CHANGED/ADDED item and provide a mandatory reason.',
      });
      return;
    }
    try {
      const res = await confirmMutation.mutateAsync({
        correctedImportJobId: preview.correctedImportJobId,
        targetCandidateId: preview.targetCandidateId,
        partitionKey: preview.partitionKey,
        expectedCandidateRevision: preview.candidateRevision,
        expectedCorrectionRevision: preview.currentCorrectionRevision,
        expectedCandidateVersion: targetCandQuery.data.candidate.version,
        previewDigest: preview.previewDigest,
        idempotencyKey: idemKey,
        reason: reason.trim(),
        selectedCanonicalKeys: selectedKeys,
      });
      await Swal.fire({
        icon: 'success',
        title: 'Reimport reconciliation confirmed',
        text: `Applied ${res.appliedCount} observation(s); new correction revision ${res.newCorrectionRevision ?? 'unchanged'}.`,
      });
      setPreview(null);
      setReason('');
    } catch (err: unknown) {
      const isStale = isApiError(err) && err.status === 409;
      await Swal.fire({
        icon: isStale ? 'warning' : 'error',
        title: isStale ? 'Stale preview or excluded conflict (selection preserved)' : 'Confirmation failed',
        text: err instanceof Error ? err.message : 'Unable to confirm reimport reconciliation.',
      });
    }
  };

  const eligibleCandidates = (confirmedCandidatesQuery.data?.content ?? []).filter(
    (c) => c.lifecycleState === 'CONFIRMED' || c.lifecycleState === 'PARTIALLY_CONFIRMED'
  );

  return (
    <PageContainer
      title="Corrected File Reimport & Reconciliation"
      subtitle="Upload → Inspect → Mapping Profile & Preview → Corrected-File Reconciliation → Explicit Confirmation."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Validation & Correction', href: '/college/results/validation' },
        { label: 'Reimport Reconciliation' },
      ]}
    >
      <div className="space-y-6">
        <Card>
          <CardHeader
            title="Step 1 & 2: Upload Corrected XLSX/CSV, Mapping Profile & Preview (UI-87-07)"
            subtitle="Enforces DV-06-05 parser safeguards and immutable mapping profile versions."
          />
          <CardBody className="space-y-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Corrected File (XLSX / CSV)
                </label>
                <input
                  type="file"
                  accept=".xlsx,.csv"
                  aria-label="Corrected result file"
                  onChange={(e) => setSelectedFile(e.target.files?.[0] ?? null)}
                  className="block w-full text-xs text-content-secondary"
                />
              </div>
              <div className="flex items-end">
                <Button
                  variant="secondary"
                  disabled={uploading || !selectedFile}
                  onClick={handleUploadCorrectedFile}
                >
                  {uploading ? 'Uploading…' : 'Upload & Inspect File'}
                </Button>
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Corrected Import Job ID
                </label>
                <Input
                  value={correctedJobIdText}
                  onChange={(e) => setCorrectedJobIdText(e.target.value)}
                  placeholder="e.g. 12"
                />
              </div>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Mapping Profile
                </label>
                <Select
                  value={selectedProfileId}
                  onChange={(e) => handleProfileChange(e.target.value)}
                  options={[
                    { value: '', label: 'Select saved profile (optional)' },
                    ...(profilesQuery.data ?? []).map((p) => ({
                      value: String(p.id),
                      label: `${p.name} (${p.layoutKind})`,
                    })),
                  ]}
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Immutable Profile Version
                </label>
                <Select
                  value={selectedProfileVersionId}
                  onChange={(e) => setSelectedProfileVersionId(e.target.value)}
                  options={[
                    { value: '', label: 'Default / job mapping' },
                    ...(profileDetail?.latestVersion
                      ? [
                          {
                            value: String(profileDetail.latestVersion.id),
                            label: `v${profileDetail.latestVersion.versionNumber} (${profileDetail.latestVersion.createdAt ?? 'latest'})`,
                          },
                        ]
                      : []),
                  ]}
                />
              </div>
              <div className="flex items-end">
                <Button
                  variant="secondary"
                  disabled={previewingImport || !correctedJobIdText}
                  onClick={handleMappingPreview}
                >
                  {previewingImport ? 'Previewing Mapping…' : 'Run Mapping Preview'}
                </Button>
              </div>
            </div>

            {mappingPreview && (
              <p className="rounded bg-subtle px-3 py-2 text-xs text-content-primary">
                Mapping Preview Ready: {mappingPreview.sourceRows} row(s), {mappingPreview.eligiblePartitions} eligible partition(s), {mappingPreview.blockedPartitions} blocked.
              </p>
            )}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Confirmed Target Candidate
                </label>
                <Select
                  value={targetCandidateIdText}
                  onChange={(e) => setTargetCandidateIdText(e.target.value)}
                  options={[
                    { value: '', label: 'Select confirmed candidate or enter ID' },
                    ...eligibleCandidates.map((c) => ({
                      value: String(c.id),
                      label: `C-${c.id} (${c.lifecycleState} · Rev ${c.confirmedRevision ?? c.currentRevision})`,
                    })),
                  ]}
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Target Confirmed Candidate ID
                </label>
                <Input
                  value={targetCandidateIdText}
                  onChange={(e) => setTargetCandidateIdText(e.target.value)}
                  placeholder="e.g. 18"
                />
              </div>
              <div>
                <label className="mb-1 block text-xs font-semibold text-content-secondary">
                  Confirmed Partition Key
                </label>
                <Input
                  value={partitionKey}
                  onChange={(e) => setPartitionKey(e.target.value)}
                  placeholder="e.g. PART-A"
                />
              </div>
            </div>

            {importsQuery.isLoading || profilesQuery.isLoading ? (
              <LoadingSpinner />
            ) : (
              <p className="text-xs text-content-secondary">
                Available Phase 07 import jobs: {importsQuery.data?.content.length ?? 0} · Immutable mapping profiles: {profilesQuery.data?.length ?? 0}
              </p>
            )}

            <div className="flex justify-end">
              <Button
                variant="primary"
                disabled={previewMutation.isPending}
                onClick={handlePreview}
              >
                {previewMutation.isPending ? 'Comparing…' : 'Generate Reconciliation Preview'}
              </Button>
            </div>
          </CardBody>
        </Card>

        {preview && (
          <Card>
            <CardHeader
              title="Step 3 & 4: Reimport Reconciliation Preview & Confirmation (UI-87-08)"
              subtitle={`Preview Digest: ${preview.previewDigest.slice(0, 16)}… · UNCHANGED ${preview.unchangedCount} · CHANGED ${preview.changedCount} · ADDED ${preview.addedCount} · OMITTED ${preview.omittedCount} · CONFLICT ${preview.conflictCount} · AMBIGUOUS ${preview.ambiguousCount}`}
            />
            <CardBody className="space-y-4">
              <div className="overflow-x-auto">
                <table className="min-w-full divide-y divide-line text-sm">
                  <thead className="bg-subtle">
                    <tr>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Sel</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Canonical Key</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Current Effective</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Incoming</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Disposition</th>
                      <th className="px-3 py-2 text-left text-xs font-semibold">Operation / Note</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {preview.items.map((item) => {
                      const selectable =
                        item.disposition === 'CHANGED' || item.disposition === 'ADDED';
                      return (
                        <tr key={item.canonicalKey}>
                          <td className="px-3 py-2">
                            <input
                              type="checkbox"
                              disabled={!selectable}
                              checked={selectedKeys.includes(item.canonicalKey)}
                              onChange={(e) =>
                                setSelectedKeys((prev) =>
                                  e.target.checked
                                    ? [...prev, item.canonicalKey]
                                    : prev.filter((k) => k !== item.canonicalKey)
                                )
                              }
                            />
                          </td>
                          <td className="px-3 py-2 font-mono text-xs">{item.canonicalKey}</td>
                          <td className="px-3 py-2 font-mono text-xs">{item.currentEffectiveValue ?? '—'}</td>
                          <td className="px-3 py-2 font-mono text-xs">{item.incomingValue ?? '—'}</td>
                          <td className="px-3 py-2">
                            <span className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-semibold ${dispositionBadgeClass(item.disposition)}`}>
                              {item.disposition}
                            </span>
                          </td>
                          <td className="px-3 py-2 text-xs text-content-secondary">
                            {item.disposition === 'CONFLICT'
                              ? item.currentEffectiveValue === 'EXCLUDED'
                                ? 'Blocked (Excluded observation protected)'
                                : `Reviewable conflict — reconcile via Candidate Detail (${item.targetEffectiveKey ?? item.canonicalKey})`
                              : item.proposedOperation ?? 'Protected / Preserved'}{' '}
                            {item.message ? `· ${item.message}` : ''}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
                <div className="flex-1">
                  <label className="mb-1 block text-xs font-semibold text-content-secondary">
                    Mandatory Reconciliation Reason
                  </label>
                  <Input
                    value={reason}
                    onChange={(e) => setReason(e.target.value)}
                    placeholder="Reason for applying selected reimport changes"
                  />
                </div>
                <Button
                  variant="primary"
                  disabled={confirmMutation.isPending || selectedKeys.length === 0}
                  onClick={handleConfirm}
                >
                  {confirmMutation.isPending
                    ? 'Confirming…'
                    : `Confirm Selected (${selectedKeys.length})`}
                </Button>
              </div>
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
