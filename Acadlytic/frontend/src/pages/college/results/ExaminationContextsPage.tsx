import React, { useState } from 'react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Input, LoadingSpinner, Select } from '@/components/ui';
import { Card, CardBody, CardHeader } from '@/components/results/ResultCard';
import { FeatureUnavailableState, ResultStatusBadge } from '@/components/results/ResultStatusBadge';
import {
  useAuthorities,
  useAuthorityScopes,
  useExamContexts,
  useExternalIdentifiers,
  useInvalidateResults,
  usePublicationReleases,
  useRegulations,
  useSubjectEquivalences,
} from '@/hooks/useResults';
import { notifyForm } from '@/lib/formNotifications';
import { isApiError } from '@/services/api';
import { isResultFeatureDisabledError, resultService } from '@/services/resultService';
import { useAuthStore } from '@/stores/authStore';

export const ExaminationContextsPage: React.FC = () => {
  const isOwner = useAuthStore((s) => s.user?.role === 'COLLEGE_OWNER');
  const authorities = useAuthorities();
  const [selectedAuthorityId, setSelectedAuthorityId] = useState<number | undefined>();
  const regulations = useRegulations(selectedAuthorityId);
  const scopes = useAuthorityScopes();
  const externalIds = useExternalIdentifiers();
  const equivalences = useSubjectEquivalences();
  const contexts = useExamContexts();
  const [selectedContextId, setSelectedContextId] = useState<number | undefined>();
  const releases = usePublicationReleases(selectedContextId);
  const inv = useInvalidateResults();

  const [tab, setTab] = useState<'contexts' | 'authorities' | 'identifiers' | 'equivalences'>(
    'contexts'
  );
  const [busy, setBusy] = useState(false);

  // Authority form
  const [authCode, setAuthCode] = useState('');
  const [authName, setAuthName] = useState('');
  const [authKind, setAuthKind] = useState<'AFFILIATED' | 'AUTONOMOUS' | 'INDEPENDENT'>('AFFILIATED');
  const [authEvidence, setAuthEvidence] = useState('');

  // FG-77-01: Regulation form
  const [regAuthorityId, setRegAuthorityId] = useState('');
  const [regCode, setRegCode] = useState('');
  const [regRevision, setRegRevision] = useState('1');
  const [regName, setRegName] = useState('');
  const [regEvidence, setRegEvidence] = useState('');

  // FG-77-02: Authority Scope form
  const [scopeRegulationId, setScopeRegulationId] = useState('');
  const [scopeCourseId, setScopeCourseId] = useState('');
  const [scopeCurriculumId, setScopeCurriculumId] = useState('');
  const [scopeBatchId, setScopeBatchId] = useState('');
  const [scopeYearId, setScopeYearId] = useState('');
  const [scopeValidFrom, setScopeValidFrom] = useState('');
  const [scopeValidTo, setScopeValidTo] = useState('');
  const [scopeEvidence, setScopeEvidence] = useState('');

  // FG-77-03: External Identifier form
  const [extAuthorityId, setExtAuthorityId] = useState('');
  const [extEnrollmentId, setExtEnrollmentId] = useState('');
  const [extContextId, setExtContextId] = useState('');
  const [extNamespace, setExtNamespace] = useState('UNIVERSITY_HT');
  const [extOriginalValue, setExtOriginalValue] = useState('');
  const [extAlias, setExtAlias] = useState('');
  const [extValidFrom, setExtValidFrom] = useState('');
  const [extEvidence, setExtEvidence] = useState('');

  // FG-77-04: Directional Subject Equivalence form
  const [eqScopeId, setEqScopeId] = useState('');
  const [eqSourceAssignId, setEqSourceAssignId] = useState('');
  const [eqTargetAssignId, setEqTargetAssignId] = useState('');
  const [eqValidFrom, setEqValidFrom] = useState('');
  const [eqEvidence, setEqEvidence] = useState('');

  // Exam Context form
  const [ctxBatchId, setCtxBatchId] = useState('');
  const [ctxSemId, setCtxSemId] = useState('');
  const [ctxYearId, setCtxYearId] = useState('');
  const [ctxSession, setCtxSession] = useState('');
  const [ctxKind, setCtxKind] = useState<'REGULAR' | 'SUPPLEMENTARY' | 'BACKLOG' | 'IMPROVEMENT'>('REGULAR');
  const [ctxDate, setCtxDate] = useState('');
  const [ctxEvidence, setCtxEvidence] = useState('');

  // FG-77-05: Publication Release form
  const [relCode, setRelCode] = useState('');
  const [relDate, setRelDate] = useState('');
  const [relCoverageKind, setRelCoverageKind] = useState<'FULL' | 'PARTIAL'>('FULL');
  const [relDeclaredCoverage, setRelDeclaredCoverage] = useState('{"allAllocatedSubjects": true}');
  const [relPrevId, setRelPrevId] = useState('');
  const [relEvidence, setRelEvidence] = useState('');

  if (contexts.isLoading || authorities.isLoading) {
    return (
      <PageContainer title="Examination Contexts">
        <div className="flex justify-center py-12">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isResultFeatureDisabledError(contexts.error)) {
    return (
      <PageContainer title="Examination Contexts">
        <FeatureUnavailableState />
      </PageContainer>
    );
  }

  const handleCreateAuthority = async () => {
    setBusy(true);
    try {
      await resultService.createAuthority({
        code: authCode.trim(),
        name: authName.trim(),
        kind: authKind,
        evidence: authEvidence.trim(),
      });
      inv.references();
      setAuthCode('');
      setAuthName('');
      setAuthEvidence('');
      await notifyForm('success', 'Authority created', 'Academic authority registered.');
    } catch (err) {
      await notifyForm('error', 'Failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateRegulation = async () => {
    if (!regAuthorityId || !regCode.trim() || !regName.trim() || !regEvidence.trim()) {
      await notifyForm('error', 'Missing fields', 'Authority, code, name, and evidence are required.');
      return;
    }
    setBusy(true);
    try {
      await resultService.createRegulation({
        authorityId: Number(regAuthorityId),
        code: regCode.trim(),
        revision: Number(regRevision) || 1,
        name: regName.trim(),
        evidence: regEvidence.trim(),
      });
      inv.references();
      setRegCode('');
      setRegName('');
      setRegEvidence('');
      await notifyForm('success', 'Regulation created', 'Academic regulation registered.');
    } catch (err) {
      await notifyForm('error', 'Failed to create regulation', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateAuthorityScope = async () => {
    if (!scopeRegulationId || !scopeCourseId || !scopeValidFrom || !scopeEvidence.trim()) {
      await notifyForm('error', 'Missing fields', 'Regulation, course, valid-from date, and evidence are required.');
      return;
    }
    setBusy(true);
    try {
      await resultService.createAuthorityScope({
        regulationId: Number(scopeRegulationId),
        courseId: Number(scopeCourseId),
        curriculumId: scopeCurriculumId ? Number(scopeCurriculumId) : null,
        batchId: scopeBatchId ? Number(scopeBatchId) : null,
        academicYearId: scopeYearId ? Number(scopeYearId) : null,
        validFrom: scopeValidFrom,
        validTo: scopeValidTo || null,
        evidence: scopeEvidence.trim(),
      });
      inv.references();
      setScopeEvidence('');
      await notifyForm('success', 'Authority scope created', 'Effective authority scope registered.');
    } catch (err) {
      await notifyForm('error', 'Failed to create scope', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateExternalIdentifier = async () => {
    if (!extAuthorityId || !extEnrollmentId || !extOriginalValue || !extValidFrom || !extEvidence.trim()) {
      await notifyForm('error', 'Missing fields', 'Authority, enrollment, value, valid-from, and evidence are required.');
      return;
    }
    setBusy(true);
    try {
      // Preserve leading zeros by passing raw string untouched
      await resultService.createExternalIdentifier({
        authorityId: Number(extAuthorityId),
        enrollmentId: Number(extEnrollmentId),
        examContextId: extContextId ? Number(extContextId) : null,
        namespace: extNamespace.trim(),
        originalValue: extOriginalValue,
        historicalAlias: extAlias.trim() || null,
        validFrom: extValidFrom,
        evidence: extEvidence.trim(),
      });
      inv.references();
      setExtOriginalValue('');
      setExtAlias('');
      setExtEvidence('');
      await notifyForm('success', 'External identifier saved', 'Issuer-scoped identifier registered.');
    } catch (err) {
      await notifyForm('error', 'Failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateSubjectEquivalence = async () => {
    if (!eqScopeId || !eqSourceAssignId || !eqTargetAssignId || !eqValidFrom || !eqEvidence.trim()) {
      await notifyForm('error', 'Missing fields', 'Scope, source/target assignments, valid-from, and evidence are required.');
      return;
    }
    setBusy(true);
    try {
      await resultService.createSubjectEquivalence({
        authorityScopeId: Number(eqScopeId),
        sourceAssignmentId: Number(eqSourceAssignId),
        targetAssignmentId: Number(eqTargetAssignId),
        validFrom: eqValidFrom,
        evidence: eqEvidence.trim(),
      });
      inv.references();
      setEqEvidence('');
      await notifyForm('success', 'Subject equivalence created', 'Directional equivalence registered.');
    } catch (err) {
      await notifyForm('error', 'Failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateExamContext = async () => {
    setBusy(true);
    try {
      await resultService.createExamContext({
        batchId: Number(ctxBatchId),
        semesterId: Number(ctxSemId),
        academicYearId: Number(ctxYearId),
        sessionCode: ctxSession.trim(),
        kind: ctxKind,
        examDate: ctxDate,
        evidence: ctxEvidence.trim(),
      });
      inv.references();
      setCtxSession('');
      setCtxEvidence('');
      await notifyForm('success', 'Examination context created', 'Context is now selectable for results.');
    } catch (err) {
      await notifyForm('error', 'Failed', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  const handleCreateRelease = async () => {
    if (!selectedContextId || !relCode.trim() || !relDate || !relEvidence.trim()) {
      await notifyForm('error', 'Missing fields', 'Select an exam context and enter release code, date, and evidence.');
      return;
    }
    let parsedCoverage: Record<string, unknown>;
    try {
      parsedCoverage = JSON.parse(relDeclaredCoverage || '{}') as Record<string, unknown>;
    } catch {
      await notifyForm('error', 'Invalid JSON', 'Declared coverage must be valid JSON.');
      return;
    }
    setBusy(true);
    try {
      await resultService.createRelease(selectedContextId, {
        previousReleaseId: relPrevId ? Number(relPrevId) : null,
        releaseCode: relCode.trim(),
        publishedOn: relDate,
        coverageKind: relCoverageKind,
        declaredCoverage: parsedCoverage,
        evidence: relEvidence.trim(),
      });
      inv.references();
      await releases.refetch();
      setRelCode('');
      setRelEvidence('');
      await notifyForm('success', 'Publication release created', 'Release and declared coverage saved.');
    } catch (err) {
      await notifyForm('error', 'Failed to create release', isApiError(err) ? err.message : 'Error');
    } finally {
      setBusy(false);
    }
  };

  return (
    <PageContainer
      title="Academic & Examination Contexts"
      subtitle="Manage independent academic authorities, regulations, effective scopes, issuer external identifiers, directional subject equivalences, and examination sittings."
      breadcrumbs={[
        { label: 'Result Management', href: '/college/results' },
        { label: 'Examination Contexts' },
      ]}
    >
      <div className="space-y-6">
        {!isOwner && (
          <Alert variant="info" title="Read-Only Academic Reference Mode">
            College Owner authorization is required to register or modify academic authorities,
            regulations, scopes, and examination contexts.
          </Alert>
        )}

        <div className="flex flex-wrap gap-2 border-b border-line pb-2">
          {(
            [
              ['contexts', 'Examination Contexts & Releases'],
              ['authorities', 'Authorities, Regulations & Scopes'],
              ['identifiers', 'External Identifiers'],
              ['equivalences', 'Subject Equivalences'],
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              type="button"
              onClick={() => setTab(key)}
              className={`rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
                tab === key
                  ? 'bg-primary text-white'
                  : 'bg-subtle text-content-secondary hover:text-content-primary'
              }`}
            >
              {label}
            </button>
          ))}
        </div>

        {tab === 'contexts' && (
          <div className="space-y-6">
            {isOwner && (
              <Card>
                <CardHeader title="Create Examination Context" />
                <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                  <Input
                    label="Batch ID"
                    type="number"
                    value={ctxBatchId}
                    onChange={(e) => setCtxBatchId(e.target.value)}
                  />
                  <Input
                    label="Semester ID"
                    type="number"
                    value={ctxSemId}
                    onChange={(e) => setCtxSemId(e.target.value)}
                  />
                  <Input
                    label="Academic Year ID"
                    type="number"
                    value={ctxYearId}
                    onChange={(e) => setCtxYearId(e.target.value)}
                  />
                  <Input
                    label="Session Code"
                    value={ctxSession}
                    onChange={(e) => setCtxSession(e.target.value)}
                    placeholder="e.g. NOV-2025-REG"
                  />
                  <Select
                    label="Context Kind"
                    value={ctxKind}
                    onChange={(e) => setCtxKind(e.target.value as typeof ctxKind)}
                    options={[
                      { value: 'REGULAR', label: 'Regular' },
                      { value: 'SUPPLEMENTARY', label: 'Supplementary' },
                      { value: 'BACKLOG', label: 'Backlog' },
                      { value: 'IMPROVEMENT', label: 'Improvement' },
                    ]}
                  />
                  <Input
                    label="Exam Date"
                    type="date"
                    value={ctxDate}
                    onChange={(e) => setCtxDate(e.target.value)}
                  />
                  <Input
                    label="Evidence Reference"
                    value={ctxEvidence}
                    onChange={(e) => setCtxEvidence(e.target.value)}
                    placeholder="Gazette / notification reference"
                  />
                  <div className="flex items-end">
                    <Button variant="primary" onClick={handleCreateExamContext} isLoading={busy}>
                      Create Context
                    </Button>
                  </div>
                </CardBody>
              </Card>
            )}

            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <Card>
                <CardHeader title="Examination Sittings" />
                <CardBody className="space-y-2">
                  {contexts.data?.length ? (
                    contexts.data.map((ctx) => (
                      <button
                        key={ctx.id}
                        type="button"
                        onClick={() => setSelectedContextId(ctx.id)}
                        className={`w-full text-left rounded-lg border px-3 py-2 text-sm transition-colors ${
                          selectedContextId === ctx.id
                            ? 'border-primary bg-primary/10'
                            : 'border-line hover:bg-subtle'
                        }`}
                      >
                        <div className="flex items-center justify-between">
                          <span className="font-semibold">{ctx.sessionCode}</span>
                          <ResultStatusBadge status="INFO" label={ctx.kind} />
                        </div>
                        <div className="text-xs text-content-secondary">
                          Date: {ctx.examDate} · Batch #{ctx.batchId} · Sem #{ctx.semesterId}
                        </div>
                      </button>
                    ))
                  ) : (
                    <p className="text-sm text-content-secondary">No examination contexts yet.</p>
                  )}
                </CardBody>
              </Card>

              <Card>
                <CardHeader title="Publication Releases & Declared Coverage" />
                <CardBody className="space-y-4">
                  {!selectedContextId ? (
                    <p className="text-sm text-content-secondary">
                      Select an examination sitting to view or create publication releases.
                    </p>
                  ) : (
                    <>
                      {isOwner && (
                        <div className="rounded-lg border border-line p-3 space-y-2">
                          <div className="text-xs font-semibold">Add Publication Release</div>
                          <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                            <Input
                              label="Release Code"
                              value={relCode}
                              onChange={(e) => setRelCode(e.target.value)}
                              placeholder="e.g. REL-2025-P1"
                            />
                            <Input
                              label="Published On"
                              type="date"
                              value={relDate}
                              onChange={(e) => setRelDate(e.target.value)}
                            />
                            <Select
                              label="Coverage Kind"
                              value={relCoverageKind}
                              onChange={(e) =>
                                setRelCoverageKind(e.target.value as 'FULL' | 'PARTIAL')
                              }
                              options={[
                                { value: 'FULL', label: 'Full Coverage' },
                                { value: 'PARTIAL', label: 'Partial Coverage' },
                              ]}
                            />
                            <Input
                              label="Previous Release ID"
                              type="number"
                              value={relPrevId}
                              onChange={(e) => setRelPrevId(e.target.value)}
                              placeholder="Optional"
                            />
                            <Input
                              label="Declared Coverage (JSON)"
                              value={relDeclaredCoverage}
                              onChange={(e) => setRelDeclaredCoverage(e.target.value)}
                            />
                            <Input
                              label="Release Evidence"
                              value={relEvidence}
                              onChange={(e) => setRelEvidence(e.target.value)}
                              placeholder="Gazette / portal release ref"
                            />
                          </div>
                          <Button
                            variant="primary"
                            size="sm"
                            onClick={handleCreateRelease}
                            isLoading={busy}
                          >
                            Create Publication Release
                          </Button>
                        </div>
                      )}

                      {releases.data?.length ? (
                        <div className="divide-y divide-line rounded-lg border border-line">
                          {releases.data.map((rel) => (
                            <div key={rel.id} className="p-3 text-sm">
                              <div className="flex items-center justify-between">
                                <span className="font-semibold">{rel.releaseCode}</span>
                                <ResultStatusBadge status="PREVIEWED" label={rel.coverageKind} />
                              </div>
                              <div className="text-xs text-content-secondary">
                                Published: {rel.publishedOn}
                              </div>
                            </div>
                          ))}
                        </div>
                      ) : (
                        <p className="text-sm text-content-secondary">
                          No publication releases for this sitting.
                        </p>
                      )}
                    </>
                  )}
                </CardBody>
              </Card>
            </div>
          </div>
        )}

        {tab === 'authorities' && (
          <div className="space-y-6">
            {isOwner && (
              <>
                <Card>
                  <CardHeader title="Register Academic Authority (Owner Only)" />
                  <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-4">
                    <Input label="Code" value={authCode} onChange={(e) => setAuthCode(e.target.value)} />
                    <Input label="Name" value={authName} onChange={(e) => setAuthName(e.target.value)} />
                    <Select
                      label="Kind"
                      value={authKind}
                      onChange={(e) => setAuthKind(e.target.value as typeof authKind)}
                      options={[
                        { value: 'AFFILIATED', label: 'Affiliated' },
                        { value: 'AUTONOMOUS', label: 'Autonomous' },
                        { value: 'INDEPENDENT', label: 'Independent' },
                      ]}
                    />
                    <Input
                      label="Evidence"
                      value={authEvidence}
                      onChange={(e) => setAuthEvidence(e.target.value)}
                    />
                    <div>
                      <Button variant="primary" onClick={handleCreateAuthority} isLoading={busy}>
                        Add Authority
                      </Button>
                    </div>
                  </CardBody>
                </Card>

                <Card>
                  <CardHeader title="Register Academic Regulation (FG-77-01)" />
                  <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-5">
                    <Select
                      label="Regulation Authority"
                      value={regAuthorityId}
                      onChange={(e) => setRegAuthorityId(e.target.value)}
                      options={[
                        { value: '', label: 'Select authority...' },
                        ...(authorities.data ?? []).map((a) => ({
                          value: String(a.id),
                          label: `${a.code} — ${a.name}`,
                        })),
                      ]}
                    />
                    <Input
                      label="Regulation Code"
                      value={regCode}
                      onChange={(e) => setRegCode(e.target.value)}
                      placeholder="e.g. R22"
                    />
                    <Input
                      label="Revision"
                      type="number"
                      value={regRevision}
                      onChange={(e) => setRegRevision(e.target.value)}
                    />
                    <Input
                      label="Regulation Name"
                      value={regName}
                      onChange={(e) => setRegName(e.target.value)}
                    />
                    <Input
                      label="Regulation Evidence"
                      value={regEvidence}
                      onChange={(e) => setRegEvidence(e.target.value)}
                    />
                    <div>
                      <Button variant="primary" onClick={handleCreateRegulation} isLoading={busy}>
                        Add Regulation
                      </Button>
                    </div>
                  </CardBody>
                </Card>

                <Card>
                  <CardHeader title="Create Effective Authority Scope (FG-77-02)" />
                  <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-4">
                    <Input
                      label="Regulation ID"
                      type="number"
                      value={scopeRegulationId}
                      onChange={(e) => setScopeRegulationId(e.target.value)}
                    />
                    <Input
                      label="Course ID"
                      type="number"
                      value={scopeCourseId}
                      onChange={(e) => setScopeCourseId(e.target.value)}
                    />
                    <Input
                      label="Curriculum ID (Optional)"
                      type="number"
                      value={scopeCurriculumId}
                      onChange={(e) => setScopeCurriculumId(e.target.value)}
                    />
                    <Input
                      label="Batch ID (Optional)"
                      type="number"
                      value={scopeBatchId}
                      onChange={(e) => setScopeBatchId(e.target.value)}
                    />
                    <Input
                      label="Academic Year ID (Optional)"
                      type="number"
                      value={scopeYearId}
                      onChange={(e) => setScopeYearId(e.target.value)}
                    />
                    <Input
                      label="Scope Valid From"
                      type="date"
                      value={scopeValidFrom}
                      onChange={(e) => setScopeValidFrom(e.target.value)}
                    />
                    <Input
                      label="Scope Valid To (Optional)"
                      type="date"
                      value={scopeValidTo}
                      onChange={(e) => setScopeValidTo(e.target.value)}
                    />
                    <Input
                      label="Scope Evidence"
                      value={scopeEvidence}
                      onChange={(e) => setScopeEvidence(e.target.value)}
                    />
                    <div>
                      <Button
                        variant="primary"
                        onClick={handleCreateAuthorityScope}
                        isLoading={busy}
                      >
                        Add Authority Scope
                      </Button>
                    </div>
                  </CardBody>
                </Card>
              </>
            )}

            <Card>
              <CardHeader
                title={`Authorities (${authorities.data?.length ?? 0}) & Scopes (${scopes.data?.length ?? 0})`}
              />
              <CardBody className="space-y-3">
                {authorities.data?.map((a) => (
                  <button
                    key={a.id}
                    type="button"
                    onClick={() => setSelectedAuthorityId(a.id)}
                    className="flex w-full items-center justify-between rounded-lg border border-line px-3 py-2 text-sm hover:bg-subtle"
                  >
                    <span>
                      <strong>{a.code}</strong> — {a.name}
                    </span>
                    <ResultStatusBadge status="INFO" label={a.kind} />
                  </button>
                ))}
                {regulations.data && regulations.data.length > 0 && (
                  <div className="rounded-lg bg-subtle p-3 text-xs">
                    Regulations:{' '}
                    {regulations.data.map((r) => `${r.code} (rev ${r.revision})`).join(', ')}
                  </div>
                )}
              </CardBody>
            </Card>
          </div>
        )}

        {tab === 'identifiers' && (
          <div className="space-y-6">
            {isOwner && (
              <Card>
                <CardHeader title="Register Issuer-Scoped External Identifier (FG-77-03)" />
                <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-4">
                  <Select
                    label="Identifier Authority"
                    value={extAuthorityId}
                    onChange={(e) => setExtAuthorityId(e.target.value)}
                    options={[
                      { value: '', label: 'Select authority...' },
                      ...(authorities.data ?? []).map((a) => ({
                        value: String(a.id),
                        label: `${a.code} — ${a.name}`,
                      })),
                    ]}
                  />
                  <Input
                    label="Enrollment ID"
                    type="number"
                    value={extEnrollmentId}
                    onChange={(e) => setExtEnrollmentId(e.target.value)}
                  />
                  <Input
                    label="Exam Context ID (Optional)"
                    type="number"
                    value={extContextId}
                    onChange={(e) => setExtContextId(e.target.value)}
                  />
                  <Input
                    label="Namespace"
                    value={extNamespace}
                    onChange={(e) => setExtNamespace(e.target.value)}
                  />
                  <Input
                    label="Identifier Value (Leading Zeros Preserved)"
                    value={extOriginalValue}
                    onChange={(e) => setExtOriginalValue(e.target.value)}
                    placeholder="e.g. 0026BCA001"
                  />
                  <Input
                    label="Historical Alias (Optional)"
                    value={extAlias}
                    onChange={(e) => setExtAlias(e.target.value)}
                  />
                  <Input
                    label="Identifier Valid From"
                    type="date"
                    value={extValidFrom}
                    onChange={(e) => setExtValidFrom(e.target.value)}
                  />
                  <Input
                    label="Identifier Evidence"
                    value={extEvidence}
                    onChange={(e) => setExtEvidence(e.target.value)}
                  />
                  <div>
                    <Button
                      variant="primary"
                      onClick={handleCreateExternalIdentifier}
                      isLoading={busy}
                    >
                      Add External Identifier
                    </Button>
                  </div>
                </CardBody>
              </Card>
            )}

            <Card>
              <CardHeader title="Issuer-Scoped External Identifiers" />
              <CardBody>
                {externalIds.data?.length ? (
                  <div className="divide-y divide-line rounded-lg border border-line text-sm">
                    {externalIds.data.map((ext) => (
                      <div key={ext.id} className="flex justify-between px-3 py-2">
                        <span className="font-mono">
                          <strong>{ext.namespace}</strong>: {ext.originalValue} (Enrollment #
                          {ext.enrollmentId})
                        </span>
                        <span className="text-xs text-content-secondary">
                          Valid from {ext.validFrom}
                        </span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-sm text-content-secondary">No external identifiers configured.</p>
                )}
              </CardBody>
            </Card>
          </div>
        )}

        {tab === 'equivalences' && (
          <div className="space-y-6">
            {isOwner && (
              <Card>
                <CardHeader title="Register Directional Subject Equivalence (FG-77-04)" />
                <CardBody className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                  <Input
                    label="Authority Scope ID"
                    type="number"
                    value={eqScopeId}
                    onChange={(e) => setEqScopeId(e.target.value)}
                  />
                  <Input
                    label="Source Assignment ID"
                    type="number"
                    value={eqSourceAssignId}
                    onChange={(e) => setEqSourceAssignId(e.target.value)}
                  />
                  <Input
                    label="Target Assignment ID"
                    type="number"
                    value={eqTargetAssignId}
                    onChange={(e) => setEqTargetAssignId(e.target.value)}
                  />
                  <Input
                    label="Equivalence Valid From"
                    type="date"
                    value={eqValidFrom}
                    onChange={(e) => setEqValidFrom(e.target.value)}
                  />
                  <Input
                    label="Equivalence Evidence"
                    value={eqEvidence}
                    onChange={(e) => setEqEvidence(e.target.value)}
                  />
                  <div className="flex items-end">
                    <Button
                      variant="primary"
                      onClick={handleCreateSubjectEquivalence}
                      isLoading={busy}
                    >
                      Add Directional Equivalence
                    </Button>
                  </div>
                </CardBody>
              </Card>
            )}

            <Card>
              <CardHeader title="Directional Subject Equivalences" />
              <CardBody>
                {equivalences.data?.length ? (
                  <div className="divide-y divide-line rounded-lg border border-line text-sm">
                    {equivalences.data.map((eq) => (
                      <div key={eq.id} className="flex justify-between px-3 py-2">
                        <span>
                          Source Assignment #{eq.sourceAssignmentId} → Target Assignment #
                          {eq.targetAssignmentId}
                        </span>
                        <span className="text-xs text-content-secondary">
                          Scope #{eq.authorityScopeId}
                        </span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-sm text-content-secondary">No subject equivalences configured.</p>
                )}
              </CardBody>
            </Card>
          </div>
        )}
      </div>
    </PageContainer>
  );
};
