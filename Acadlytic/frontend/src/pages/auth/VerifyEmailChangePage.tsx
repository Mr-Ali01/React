import React, { useCallback, useEffect, useRef, useState } from 'react';
import { Link, useLocation, useSearchParams } from 'react-router-dom';
import { useQueryClient } from '@tanstack/react-query';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  Clock,
  RefreshCw,
} from 'lucide-react';
import { authService } from '@/services/authService';
import { isApiError } from '@/services/api';
import { queryKeys } from '@/services/queryKeys';
import { useAuthStore } from '@/stores/authStore';
import { Button } from '@/components/ui/Button';
import { AuthStatusCard } from '@/components/auth/AuthStatusCard';

type EmailChangeUIState =
  | 'LOADING'
  | 'SUCCESS'
  | 'INVALID_OR_EXPIRED'
  | 'CONFLICT'
  | 'MISSING_TOKEN'
  | 'SERVER_ERROR';

export const VerifyEmailChangePage: React.FC = () => {
  const [searchParams, setSearchParams] = useSearchParams();
  const location = useLocation();
  const queryClient = useQueryClient();
  const { isAuthenticated, user, setUser, clearAuth } = useAuthStore();

  const initialToken = searchParams.get('token');
  const tokenRef = useRef<string | null>(initialToken);
  const hasExecutedRef = useRef<boolean>(false);

  const [uiState, setUiState] = useState<EmailChangeUIState>(() =>
    initialToken && initialToken.trim().length > 0 ? 'LOADING' : 'MISSING_TOKEN'
  );
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [sessionReconciled, setSessionReconciled] = useState<boolean>(false);

  const reconcileSessionAfterEmailChange = useCallback(async () => {
    if (!useAuthStore.getState().isAuthenticated) {
      return;
    }
    try {
      const freshUser = await authService.getMe();
      queryClient.setQueryData(queryKeys.auth.currentUser(), freshUser);
      setUser(freshUser);
      setSessionReconciled(true);
    } catch (meErr) {
      // Clear auth ONLY on confirmed 401 unauthenticated; never on transient 5xx/network errors
      if (isApiError(meErr) && meErr.status === 401) {
        clearAuth();
        queryClient.removeQueries({ queryKey: queryKeys.auth.currentUser() });
      }
    }
  }, [queryClient, setUser, clearAuth]);

  const executeConfirmation = useCallback(
    async (rawToken: string) => {
      const trimmed = rawToken.trim();
      if (trimmed.length === 0 || trimmed.length > 256) {
        setUiState('INVALID_OR_EXPIRED');
        setErrorMessage('The email change confirmation token is invalid.');
        return;
      }

      setUiState('LOADING');
      setErrorMessage(null);

      try {
        await authService.verifyEmailChange({ token: trimmed });
        await reconcileSessionAfterEmailChange();
        setUiState('SUCCESS');
      } catch (err) {
        if (isApiError(err)) {
          if (err.errorCode === 'INVALID_OR_EXPIRED_TOKEN') {
            setUiState('INVALID_OR_EXPIRED');
            setErrorMessage(
              err.message ||
                'This email change confirmation link is invalid, has expired, or has already been used.'
            );
            return;
          }
          if (err.errorCode === 'EMAIL_ALREADY_EXISTS' || err.status === 409) {
            setUiState('CONFLICT');
            setErrorMessage(
              err.message ||
                'An active account with this email address already exists.'
            );
            return;
          }
          setUiState('SERVER_ERROR');
          setErrorMessage(
            err.message ||
              'Unable to confirm your email change right now. Please try again.'
          );
          return;
        }

        setUiState('SERVER_ERROR');
        setErrorMessage(
          'Unable to reach Acadlytic. Please check your connection and try again.'
        );
      }
    },
    [reconcileSessionAfterEmailChange]
  );

  useEffect(() => {
    const rawToken = tokenRef.current;
    if (rawToken && rawToken.trim().length > 0 && !hasExecutedRef.current) {
      hasExecutedRef.current = true;

      const nextParams = new URLSearchParams(searchParams);
      nextParams.delete('token');
      setSearchParams(nextParams, {
        replace: true,
        state: location.state,
      });

      void executeConfirmation(rawToken);
    }
  }, [searchParams, setSearchParams, location.state, executeConfirmation]);

  if (uiState === 'LOADING') {
    return (
      <AuthStatusCard
        variant="loading"
        title="Confirming your email change"
        description="Please wait while we validate your single-use 48-hour confirmation token..."
      />
    );
  }

  if (uiState === 'SUCCESS') {
    const dashboardPath =
      user?.role === 'SUPER_ADMIN'
        ? '/admin/dashboard'
        : user?.managementUnlocked
          ? '/college/dashboard'
          : '/onboarding-status';

    return (
      <AuthStatusCard
        variant="success"
        icon={<CheckCircle2 className="h-7 w-7" aria-hidden="true" />}
        title="Email address updated successfully"
        description="The email address change has been confirmed and other active sessions for that account have been revoked."
        guidance={
          <div className="space-y-1.5 text-content-secondary">
            <p className="font-semibold text-content-primary">
              Session Information:
            </p>
            <p>
              {isAuthenticated && sessionReconciled
                ? 'Your active session has been synchronized with the latest account details.'
                : 'Please sign in with your updated email address to continue.'}
            </p>
          </div>
        }
        primaryAction={
          isAuthenticated && user ? (
            <Link to={dashboardPath} className="w-full">
              <Button className="w-full gap-2">
                Continue to Portal
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          ) : (
            <Link to="/auth/login" className="w-full">
              <Button className="w-full gap-2">
                Sign In to Acadlytic
                <ArrowRight className="h-4 w-4" />
              </Button>
            </Link>
          )
        }
      />
    );
  }

  if (uiState === 'MISSING_TOKEN') {
    return (
      <AuthStatusCard
        variant="warning"
        icon={<AlertCircle className="h-7 w-7" aria-hidden="true" />}
        title="No confirmation token found"
        description="The URL did not include an email-change confirmation token. Please open the full link from your confirmation email."
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button className="w-full">Sign In to Acadlytic</Button>
          </Link>
        }
      />
    );
  }

  if (uiState === 'INVALID_OR_EXPIRED' || uiState === 'CONFLICT') {
    return (
      <AuthStatusCard
        variant="warning"
        icon={<Clock className="h-7 w-7" aria-hidden="true" />}
        title={
          uiState === 'CONFLICT'
            ? 'Email address unavailable'
            : 'Email change link invalid or expired'
        }
        description={
          errorMessage ||
          'This email change confirmation link is invalid, has expired (links are valid for 48 hours), or has already been used.'
        }
        guidance={
          <p className="text-content-secondary">
            To request a new email change, sign in to your account and use your
            authorized account workflow.
          </p>
        }
        primaryAction={
          <Link to="/auth/login" className="w-full">
            <Button className="w-full">Sign In to Acadlytic</Button>
          </Link>
        }
      />
    );
  }

  return (
    <AuthStatusCard
      variant="error"
      icon={<AlertTriangle className="h-7 w-7" aria-hidden="true" />}
      title="Confirmation request failed"
      description={
        errorMessage ||
        'The confirmation request could not be completed due to a network or server error.'
      }
      guidance={
        <p className="text-content-secondary">
          We could not confirm whether your email change completed. If retrying
          reports that the link has already been used, try signing in with your
          new email address.
        </p>
      }
      primaryAction={
        tokenRef.current ? (
          <Button
            onClick={() => void executeConfirmation(tokenRef.current!)}
            className="w-full gap-2"
          >
            <RefreshCw className="h-4 w-4" />
            Try Again
          </Button>
        ) : undefined
      }
      secondaryAction={
        <Link to="/auth/login" className="w-full">
          <Button variant="outline" className="w-full">
            Back to Sign In
          </Button>
        </Link>
      }
    />
  );
};
