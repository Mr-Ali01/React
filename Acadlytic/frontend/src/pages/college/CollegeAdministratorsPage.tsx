import { requireSavedResponse, useFormFeedback } from '@/hooks/useFormFeedback';
import React, { useState } from 'react';
import {
  AlertTriangle,
  Clock,
  Mail,
  RefreshCw,
  ShieldCheck,
  Trash2,
  UserCheck,
  UserPlus,
  UserX,
} from 'lucide-react';
import { PageContainer } from '@/components/layout/PageContainer';
import { Alert, Button, Card, ErrorState, Input, LoadingSpinner, Modal } from '@/components/ui';
import {
  useCancelPendingInvitation,
  useInviteAdministrator,
  useResendPendingInvitation,
  useRevokeAdministrator,
  useTenantAdministrators,
} from '@/hooks/useTenantAdministrators';
import { isApiError, parseRetryAfter } from '@/services/api';

export const CollegeAdministratorsPage: React.FC = () => {
  const { data, isLoading, isError, refetch } = useTenantAdministrators();
  const inviteMutation = useInviteAdministrator();
  const resendMutation = useResendPendingInvitation();
  const cancelMutation = useCancelPendingInvitation();
  const revokeMutation = useRevokeAdministrator();

  const [isInviteOpen, setIsInviteOpen] = useState(false);
  const [confirmAction, setConfirmAction] = useState<'RESEND' | 'CANCEL' | 'REVOKE' | null>(null);
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [email, setEmail] = useState('');
  const [feedback, setFeedback] = useState<{
    type: 'success' | 'error' | 'warning';
    message: string;
  } | null>(null);

  const formSubmission = useFormFeedback(isInviteOpen);

  if (isLoading) {
    return (
      <PageContainer title="Administrators" subtitle="Manage delegated institutional administration">
        <div className="py-12 flex justify-center">
          <LoadingSpinner />
        </div>
      </PageContainer>
    );
  }

  if (isError || !data) {
    return (
      <PageContainer title="Administrators" subtitle="Manage delegated institutional administration">
        <ErrorState
          title="Unable to load administrator settings"
          message="Could not retrieve institutional ownership and administrator details."
          onRetry={() => refetch()}
        />
      </PageContainer>
    );
  }

  const handleApiError = (err: unknown, fallback: string) => {
    if (isApiError(err)) {
      if (err.errorCode === 'STALE_COLLEGE_VERSION' || err.errorCode === 'STALE_ADMIN_STATE') {
        void refetch();
      }
      const retrySeconds = err.retryAfter ?? parseRetryAfter(String(err.retryAfter ?? ''));
      if (err.errorCode === 'INVITATION_RESEND_COOLDOWN' || err.errorCode === 'RATE_LIMIT_EXCEEDED') {
        setFeedback({
          type: 'warning',
          message: retrySeconds ? `${err.message} Please retry after ${retrySeconds} seconds.` : err.message,
        });
        return;
      }
      setFeedback({ type: 'error', message: err.message });
    } else {
      setFeedback({ type: 'error', message: fallback });
    }
  };

  const handleInviteSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (inviteMutation.isPending || !formSubmission.begin()) return;
    setFeedback(null);
    try {
      requireSavedResponse(await inviteMutation.mutateAsync({
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        email: email.trim(),
        expectedCollegeVersion: data.collegeVersion,
      }));
      await formSubmission.saved('Administrator invitation sent successfully');
      setIsInviteOpen(false);
      setFirstName('');
      setLastName('');
      setEmail('');
    } catch (err) {
      if (await formSubmission.failed(err, 'Unable to send administrator invitation')) {
        handleApiError(err, 'Failed to send administrator invitation.');
      }
    } finally {
      formSubmission.end();
    }
  };

  const handleConfirmedAction = async () => {
    setFeedback(null);
    try {
      if (confirmAction === 'RESEND' && data.pendingInvitation) {
        await resendMutation.mutateAsync({
          expectedCollegeVersion: data.collegeVersion,
          expectedTargetUserId: data.pendingInvitation.userId,
        });
        setFeedback({ type: 'success', message: 'Pending invitation resent. The previous link has been superseded.' });
      } else if (confirmAction === 'CANCEL' && data.pendingInvitation) {
        await cancelMutation.mutateAsync({
          expectedCollegeVersion: data.collegeVersion,
          expectedTargetUserId: data.pendingInvitation.userId,
        });
        setFeedback({ type: 'success', message: 'Pending invitation cancelled.' });
      } else if (confirmAction === 'REVOKE' && data.activeAdmin) {
        await revokeMutation.mutateAsync({
          expectedCollegeVersion: data.collegeVersion,
          expectedTargetUserId: data.activeAdmin.userId,
        });
        setFeedback({ type: 'success', message: 'Administrator access revoked and active sessions terminated.' });
      }
      setConfirmAction(null);
    } catch (err) {
      setConfirmAction(null);
      handleApiError(err, 'Action could not be completed.');
    }
  };

  const isExpired = Boolean(
    data.pendingInvitation?.invitationExpiresAt &&
      new Date(data.pendingInvitation.invitationExpiresAt).getTime() < Date.now()
  );
  const canInvite = data.canManageAdministrators && !data.activeAdmin && !data.pendingInvitation;

  return (
    <PageContainer
      title="Administrators"
      subtitle="Manage your institution's delegated administrator and pending invitations"
      maxWidth="5xl"
    >
      <div className="space-y-6">
        {feedback && <Alert variant={feedback.type}>{feedback.message}</Alert>}

        {/* Institutional Owner */}
        <Card className="p-6 space-y-4">
          <div className="flex items-center gap-2.5">
            <ShieldCheck className="h-5 w-5 text-primary" />
            <h2 className="text-lg font-semibold text-content-primary">Institutional Owner</h2>
          </div>
          {data.owner ? (
            <div className="rounded-lg border border-line bg-subtle/50 p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
              <div>
                <p className="font-semibold text-content-primary">{data.owner.fullName}</p>
                <p className="text-sm text-content-secondary">{data.owner.email}</p>
              </div>
              <div className="text-xs text-content-secondary">
                Role: <span className="font-medium text-content-primary">College Owner</span> • Status:{' '}
                <span className="font-medium text-content-primary">{data.owner.status}</span>
              </div>
            </div>
          ) : (
            <p className="text-sm text-content-secondary">Owner details unavailable.</p>
          )}
        </Card>

        {/* Delegated Administrator */}
        <Card className="p-6 space-y-4">
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-2.5">
              <UserCheck className="h-5 w-5 text-primary" />
              <h2 className="text-lg font-semibold text-content-primary">Delegated Administrator</h2>
            </div>
            {canInvite && (
              <Button size="sm" onClick={() => setIsInviteOpen(true)}>
                <UserPlus className="h-4 w-4 mr-1.5" />
                Invite Administrator
              </Button>
            )}
          </div>

          {data.activeAdmin ? (
            <div className="rounded-lg border border-line bg-subtle/50 p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
              <div>
                <p className="font-semibold text-content-primary">{data.activeAdmin.fullName}</p>
                <p className="text-sm text-content-secondary">{data.activeAdmin.email}</p>
                <p className="text-xs text-content-secondary mt-1">
                  Status: <span className="font-medium text-content-primary">{data.activeAdmin.status}</span>
                </p>
              </div>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setConfirmAction('REVOKE')}
                disabled={revokeMutation.isPending}
              >
                <UserX className="h-4 w-4 mr-1.5" />
                Revoke Access
              </Button>
            </div>
          ) : (
            <p className="text-sm text-content-secondary">
              No delegated College Administrator is currently assigned.
            </p>
          )}
        </Card>

        {/* Pending Invitation */}
        {data.pendingInvitation && (
          <Card className="p-6 space-y-4">
            <div className="flex items-center gap-2.5">
              <Clock className="h-5 w-5 text-warning" />
              <h2 className="text-lg font-semibold text-content-primary">Pending Invitation</h2>
            </div>
            <div className="rounded-lg border border-line bg-subtle/50 p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
              <div className="space-y-1">
                <p className="font-semibold text-content-primary">
                  {data.pendingInvitation.firstName} {data.pendingInvitation.lastName}
                </p>
                <p className="text-sm text-content-secondary">{data.pendingInvitation.email}</p>
                <p className="text-xs text-content-secondary">
                  Status: {isExpired ? 'Expired' : 'Pending Acceptance'}
                  {data.pendingInvitation.invitationExpiresAt &&
                    ` • Expires: ${new Date(data.pendingInvitation.invitationExpiresAt).toLocaleString()}`}
                </p>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setConfirmAction('RESEND')}
                  disabled={resendMutation.isPending}
                >
                  <Mail className="h-4 w-4 mr-1.5" />
                  Resend Invitation
                </Button>
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => setConfirmAction('CANCEL')}
                  disabled={cancelMutation.isPending}
                >
                  <Trash2 className="h-4 w-4 mr-1.5" />
                  Cancel Invitation
                </Button>
              </div>
            </div>
          </Card>
        )}
      </div>

      {/* Invite Modal */}
      <Modal
        isOpen={isInviteOpen}
        formFeedback={formSubmission}
        onClose={() => setIsInviteOpen(false)}
        title="Invite Delegated Administrator"
      >
        <form onSubmit={handleInviteSubmit} className="space-y-4">
          <Alert variant="info">
            The invitee will receive an email valid for 72 hours to set their own password. Access is granted only after acceptance, and you retain institutional ownership.
          </Alert>
          <Input
            label="First Name"
            value={firstName}
            onChange={(e) => setFirstName(e.target.value)}
            required
          />
          <Input
            label="Last Name"
            value={lastName}
            onChange={(e) => setLastName(e.target.value)}
            required
          />
          <Input
            label="Email Address"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="outline" onClick={() => setIsInviteOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={inviteMutation.isPending || formSubmission.busy || Boolean(formSubmission.reconciliationMessage)}>
              {inviteMutation.isPending ? 'Sending...' : 'Send Invitation'}
            </Button>
          </div>
        </form>
      </Modal>

      {/* Confirmation Modal */}
      <Modal
        isOpen={confirmAction !== null}
        onClose={() => setConfirmAction(null)}
        title={
          confirmAction === 'RESEND'
            ? 'Resend Pending Invitation'
            : confirmAction === 'CANCEL'
              ? 'Cancel Pending Invitation'
              : 'Revoke Administrator Access'
        }
      >
        <div className="space-y-4">
          <div className="flex items-start gap-3 text-sm text-content-secondary">
            <AlertTriangle className="h-5 w-5 text-warning shrink-0 mt-0.5" />
            <p>
              {confirmAction === 'RESEND' &&
                'Sending a new invitation will immediately supersede and invalidate the previous invitation link.'}
              {confirmAction === 'CANCEL' &&
                'Cancelling this invitation will immediately invalidate the pending invitation link.'}
              {confirmAction === 'REVOKE' &&
                'The administrator will immediately lose institutional access and all active sessions will be revoked. Historical records remain preserved, and future reinstatement requires a fresh invitation.'}
            </p>
          </div>
          <div className="flex justify-end gap-2">
            <Button type="button" variant="outline" onClick={() => setConfirmAction(null)}>
              Close
            </Button>
            <Button
              type="button"
              onClick={handleConfirmedAction}
              disabled={resendMutation.isPending || cancelMutation.isPending || revokeMutation.isPending}
            >
              {(resendMutation.isPending || cancelMutation.isPending || revokeMutation.isPending) && (
                <RefreshCw className="h-4 w-4 mr-1.5 animate-spin" />
              )}
              Confirm
            </Button>
          </div>
        </div>
      </Modal>
    </PageContainer>
  );
};
