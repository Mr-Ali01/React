import React, { useEffect, useState } from 'react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import {
  useInvalidateResults,
  useMappingProfileDetail,
  useMappingProfiles,
} from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError, resultService } from '@/services/resultService';
import type { ImportLayoutKind, MappingTargetConfig } from '@/types/results';

export const MappingProfilesPage: React.FC = () => {
  const profiles = useMappingProfiles();
  const [selectedProfileId, setSelectedProfileId] = useState<number | undefined>();
  const profileDetail = useMappingProfileDetail(selectedProfileId);
  const inv = useInvalidateResults();

  const [code, setCode] = useState('');
  const [name, setName] = useState('');
  const [layoutKind, setLayoutKind] = useState<ImportLayoutKind>('LONG');
  const [fileFormat, setFileFormat] = useState<'XLSX' | 'CSV'>('XLSX');
  const [busy, setBusy] = useState(false);

  // Version editor state (FG-77-06)
  const [sheetName, setSheetName] = useState('Sheet1');
  const [headerRowIndex, setHeaderRowIndex] = useState('0');
  const [headerPathsText, setHeaderPathsText] = useState('');
  const [columns, setColumns] = useState<MappingTargetConfig[]>([]);

  const detail = profileDetail.data;
  const summary = detail?.profile;
  const latest = detail?.latestVersion;

  useEffect(() => {
    const cfg = latest?.config ?? detail?.config;
    if (cfg) {
      setSheetName(cfg.sheetName || 'Sheet1');
      setHeaderRowIndex(String(cfg.headerRowIndex ?? 0));
      setColumns(cfg.columns ?? []);
      setHeaderPathsText((cfg.columns ?? []).map((c) => c.headerPath).join(', '));
    }
  }, [latest, detail?.config]);

  if (profiles.isLoading) {
    return (
      <PageContainer title="Mapping Profiles">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(profiles.error)) {
    return (
      <PageContainer title="Mapping Profiles">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleCreate = async () => {
    if (!code.trim() || !name.trim()) return;
    setBusy(true);
    try {
      const created = await resultService.createMappingProfile({
        code: code.trim(),
        name: name.trim(),
        layoutKind,
        fileFormat,
        headerPaths: [],
        config: {
          sheetName: 'Sheet1',
          headerRowIndex: 0,
          layoutKind,
          columns: [],
        },
      });
      inv.imports();
      setCode('');
      setName('');
      setSelectedProfileId(created.profile?.id ?? created.id);
      await notifyForm('success', 'Mapping profile created', 'Reusable profile saved.');
    } catch (err) {
      await notifyForm('error', 'Failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateVersion = async () => {
    const profileId = summary?.id ?? detail?.id;
    const expectedVersion = summary?.version ?? detail?.version ?? 0;
    const currentLayout = summary?.layoutKind ?? detail?.layoutKind ?? 'LONG';
    if (!profileId) return;

    const headerPaths = headerPathsText
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);

    setBusy(true);
    try {
      const updated = await resultService.createMappingProfileVersion(profileId, {
        expectedVersion,
        headerPaths,
        config: {
          sheetName: sheetName.trim() || 'Sheet1',
          headerRowIndex: Math.max(0, Number(headerRowIndex) || 0),
          layoutKind: currentLayout,
          columns,
        },
      });
      inv.imports();
      await profileDetail.refetch();
      await notifyForm(
        'success',
        'New profile version created',
        `Saved version v${updated.latestVersion?.versionNumber ?? updated.latestVersionNumber ?? ''}. Prior versions remain immutable.`
      );
    } catch (err) {
      await notifyForm(
        'error',
        isApiError(err) && err.status === 409 ? 'Stale profile version' : 'Version creation failed',
        isApiError(err) ? err.message : 'Reload profile and retry.'
      );
    } finally {
      setBusy(false);
    }
  };

  const handleArchive = async (id: number, version: number) => {
    setBusy(true);
    try {
      await resultService.archiveMappingProfile(id, version);
      inv.imports();
      await notifyForm(
        'success',
        'Profile archived',
        'Archived profiles remain reproducible for historical previews.'
      );
    } catch (err) {
      await notifyForm('error', 'Failed to archive', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title="Reusable Mapping Profiles"
      subtitle="Manage versioned spreadsheet mapping profiles. Creating a new version preserves prior versions referenced by historical imports."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Bulk Result Import', href: '/college/results/imports' },
        { label: 'Mapping Profiles' },
      ]}
    >
      <div className="space-y-6">
        <Card>
          <CardHeader title="Create Mapping Profile" />
          <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-5">
            <Input label="Code" value={code} onChange={(e) => setCode(e.target.value)} />
            <Input label="Name" value={name} onChange={(e) => setName(e.target.value)} />
            <Select
              label="Layout"
              value={layoutKind}
              onChange={(e) => setLayoutKind(e.target.value as ImportLayoutKind)}
              options={[
                { value: 'LONG', label: 'Long Format' },
                { value: 'WIDE', label: 'Wide Format' },
              ]}
            />
            <Select
              label="Format"
              value={fileFormat}
              onChange={(e) => setFileFormat(e.target.value as 'XLSX' | 'CSV')}
              options={[
                { value: 'XLSX', label: 'XLSX' },
                { value: 'CSV', label: 'CSV' },
              ]}
            />
            <div className="flex items-end">
              <Button variant="primary" onClick={handleCreate} isLoading={busy}>
                Create Profile
              </Button>
            </div>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Saved Profiles" />
          <CardBody>
            {profiles.data?.length ? (
              <div className="divide-y divide-line rounded-lg border border-line">
                {profiles.data.map((p) => {
                  const archived = p.archived || p.status === 'ARCHIVED';
                  const verNum = p.currentVersion ?? p.latestVersionNumber ?? 1;
                  return (
                    <div key={p.id} className="flex items-center justify-between px-3 py-2.5 text-sm">
                      <div>
                        <span className="font-semibold">{p.code}</span> — {p.name}
                        <span className="ml-2 text-xs text-content-secondary">
                          v{verNum} · {p.layoutKind} · {p.fileFormat}
                        </span>
                      </div>
                      <div className="flex items-center gap-2">
                        <ResultStatusBadge
                          status={archived ? 'DISCARDED' : 'CONFIRMED'}
                          label={archived ? 'Archived' : 'Active'}
                        />
                        <Button
                          variant="secondary"
                          size="sm"
                          onClick={() => setSelectedProfileId(p.id)}
                        >
                          Manage Versions
                        </Button>
                        {!archived && (
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => handleArchive(p.id, p.version)}
                            disabled={busy}
                          >
                            Archive
                          </Button>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>
            ) : (
              <p className="text-sm text-content-secondary">No mapping profiles saved yet.</p>
            )}
          </CardBody>
        </Card>

        {selectedProfileId && detail && (
          <Card>
            <CardHeader
              title={`Profile Versioning (FG-77-06): ${summary?.code ?? detail.code ?? `#${selectedProfileId}`}`}
              action={
                <ResultStatusBadge
                  status="INFO"
                  label={`Current v${latest?.versionNumber ?? summary?.currentVersion ?? 1}`}
                />
              }
            />
            <CardBody className="space-y-4">
              {detail.compatibilityWarnings && detail.compatibilityWarnings.length > 0 && (
                <Alert variant="warning" title="Header Compatibility Warnings">
                  {detail.compatibilityWarnings.join('; ')}
                </Alert>
              )}

              <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                <Input
                  label="Worksheet Name"
                  value={sheetName}
                  onChange={(e) => setSheetName(e.target.value)}
                />
                <Input
                  label="Header Row Index"
                  type="number"
                  value={headerRowIndex}
                  onChange={(e) => setHeaderRowIndex(e.target.value)}
                />
                <Input
                  label="Expected Header Paths (comma-separated)"
                  value={headerPathsText}
                  onChange={(e) => setHeaderPathsText(e.target.value)}
                  placeholder="HT, SUBJECT_CODE, MARKS"
                />
              </div>

              <div className="flex items-center justify-between border-t border-line pt-3">
                <span className="text-xs text-content-secondary font-mono">
                  Digest: {latest?.mappingDigest ?? '—'} · Prior versions remain immutable
                </span>
                <Button variant="primary" onClick={handleCreateVersion} isLoading={busy}>
                  Create New Profile Version
                </Button>
              </div>
            </CardBody>
          </Card>
        )}
      </div>
    </PageContainer>
  );
};
