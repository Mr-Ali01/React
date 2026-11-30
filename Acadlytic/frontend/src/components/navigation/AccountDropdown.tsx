import React, { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ChevronDown, KeyRound, LogOut, User as UserIcon } from 'lucide-react';
import { useAuthStore } from '@/stores/authStore';
import { useLogout } from '@/hooks/useAuth';

function getInitials(firstName?: string, lastName?: string, email?: string): string {
  const first = (firstName ?? '').trim().charAt(0);
  const last = (lastName ?? '').trim().charAt(0);
  if (first || last) {
    return `${first}${last}`.toUpperCase();
  }
  return (email ?? 'U').trim().charAt(0).toUpperCase();
}

export const AccountDropdown: React.FC = () => {
  const navigate = useNavigate();
  const { user } = useAuthStore();
  const logoutMutation = useLogout();
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (
        containerRef.current &&
        !containerRef.current.contains(event.target as Node)
      ) {
        setOpen(false);
      }
    };
    const handleEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleEscape);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleEscape);
    };
  }, []);

  if (!user) return null;

  const isSuperAdmin = user.role === 'SUPER_ADMIN';
  const isApprovedCollegeAdmin =
    (user.role === 'COLLEGE_OWNER' || user.role === 'COLLEGE_ADMIN') &&
    user.collegeApprovalStatus === 'APPROVED' &&
    user.collegeStatus === 'ACTIVE' &&
    user.managementUnlocked === true;

  const profileRoute = isSuperAdmin
    ? '/admin/profile'
    : '/college/settings/profile';

  const displayName =
    [user.firstName, user.lastName].filter(Boolean).join(' ').trim() ||
    user.email;

  const handleLogout = async () => {
    setOpen(false);
    await logoutMutation.mutateAsync();
    navigate('/auth/login');
  };

  return (
    <div ref={containerRef} className="relative">
      <button
        type="button"
        onClick={() => setOpen((prev) => !prev)}
        aria-haspopup="menu"
        aria-expanded={open}
        className="flex items-center gap-2.5 rounded-lg border border-line bg-surface px-2.5 py-1.5 text-left transition-colors hover:bg-subtle focus:outline-none focus:ring-2 focus:ring-primary"
      >
        <span className="flex h-7 w-7 items-center justify-center rounded-full bg-btn-primary text-xs font-semibold text-white">
          {getInitials(user.firstName, user.lastName, user.email)}
        </span>
        <span className="hidden sm:block max-w-[140px]">
          <span className="block truncate text-xs font-semibold text-content-primary">
            {displayName}
          </span>
          <span className="block truncate text-[11px] text-content-secondary">
            {user.role}
          </span>
        </span>
        <ChevronDown className="h-4 w-4 text-content-secondary" />
      </button>

      {open && (
        <div
          role="menu"
          className="absolute right-0 mt-2 w-56 rounded-card border border-line bg-surface p-1.5 shadow-lg z-50"
        >
          <div className="border-b border-line px-3 py-2 mb-1">
            <p className="truncate text-xs font-semibold text-content-primary">
              {displayName}
            </p>
            <p className="truncate text-[11px] text-content-secondary">
              {user.email}
            </p>
          </div>

          {profileRoute && (
            <Link
              to={profileRoute}
              role="menuitem"
              onClick={() => setOpen(false)}
              className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-content-primary hover:bg-subtle"
            >
              <UserIcon className="h-4 w-4 text-content-secondary" />
              <span>My Profile</span>
            </Link>
          )}
          {isApprovedCollegeAdmin && (
            <Link
              to="/college/profile"
              role="menuitem"
              onClick={() => setOpen(false)}
              className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-content-primary hover:bg-subtle"
            >
              <UserIcon className="h-4 w-4 text-content-secondary" />
              <span>College Profile</span>
            </Link>
          )}

          <Link
            to="/settings/change-password"
            role="menuitem"
            onClick={() => setOpen(false)}
            className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-content-primary hover:bg-subtle"
          >
            <KeyRound className="h-4 w-4 text-content-secondary" />
            <span>Change Password</span>
          </Link>

          <button
            type="button"
            role="menuitem"
            onClick={handleLogout}
            disabled={logoutMutation.isPending}
            className="mt-1 flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-error hover:bg-subtle disabled:opacity-50"
          >
            <LogOut className="h-4 w-4" />
            <span>{logoutMutation.isPending ? 'Signing out...' : 'Logout'}</span>
          </button>
        </div>
      )}
    </div>
  );
};
