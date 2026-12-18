import React, { useState } from 'react';
import { Link, matchPath, NavLink, useLocation } from 'react-router-dom';
import { ChevronDown, ChevronLeft, ChevronRight } from 'lucide-react';
import { clsx } from 'clsx';
import { useAuthStore } from '@/stores/authStore';
import { useAppStore } from '@/stores/appStore';
import { getNavigationGroupsForUser, NavItem } from '@/config/navigation';
import { usePendingSubjectRequestCount } from '@/hooks/useCentralAcademic';

export const Sidebar: React.FC = () => {
  const { user, isAuthenticated } = useAuthStore();
  const { sidebarOpen, setSidebarOpen, sidebarCollapsed } = useAppStore();
  const location = useLocation();
  const { data: pendingSubjectRequests = 0 } = usePendingSubjectRequestCount();
  const [expandedGroups, setExpandedGroups] = useState<Record<string, boolean>>({
    'sa-settings': true,
    'sa-academic-catalog': true,
    'ca-settings': true,
    'ca-restricted-settings': true,
  });

  if (!isAuthenticated || !user) {
    return null;
  }

  const navGroups = getNavigationGroupsForUser(user);

  const toggleGroup = (id: string, isExpanded: boolean) => {
    setExpandedGroups((prev) => ({ ...prev, [id]: !isExpanded }));
  };

  const renderItem = (item: NavItem) => {
    const Icon = item.icon;
    const hasChildren = Boolean(item.children && item.children.length > 0);
    const studentsActive = item.id === 'ca-students' &&
      Boolean(matchPath({ path: '/college/students', end: false }, location.pathname));
    const resultsActive = item.id === 'ca-results' &&
      Boolean(matchPath({ path: '/college/results', end: false }, location.pathname));
    const isExpanded = expandedGroups[item.id] ?? (studentsActive || resultsActive);

    if (hasChildren) {
      return (
        <div key={item.id} className="space-y-1">
          <button
            type="button"
            onClick={() => toggleGroup(item.id, isExpanded)}
            title={sidebarCollapsed ? item.label : undefined}
            aria-expanded={isExpanded}
            className={clsx(
              'flex w-full items-center justify-between rounded-lg px-3 py-2 text-sm font-medium transition-colors focus:outline-none focus:ring-2 focus:ring-primary',
              (studentsActive || resultsActive)
                ? 'bg-nav-active text-nav-active-text'
                : item.available
                ? 'text-content-secondary hover:bg-subtle hover:text-content-primary'
                : 'cursor-not-allowed text-content-secondary/60'
            )}
          >
            <span className="flex items-center gap-3 min-w-0">
              <Icon className="h-4 w-4 shrink-0" />
              {!sidebarCollapsed && (
                <span className="truncate">{item.label}</span>
              )}
            </span>
            {!sidebarCollapsed &&
              (isExpanded ? (
                <ChevronDown className="h-4 w-4 shrink-0" />
              ) : (
                <ChevronRight className="h-4 w-4 shrink-0" />
              ))}
          </button>

          {!sidebarCollapsed && isExpanded && (
            <div className="ml-6 space-y-1 border-l border-line pl-3">
              {item.children!.map((child) => {
                const active = child.isActivePath?.(location.pathname) ??
                  Boolean(matchPath({ path: child.to, end: child.end ?? false }, location.pathname));
                return child.available ? (
                  <Link
                    key={child.id}
                    to={child.to}
                    aria-current={active ? 'page' : undefined}
                    onClick={() => setSidebarOpen(false)}
                    className={clsx(
                        'flex items-center justify-between rounded-lg px-2.5 py-1.5 text-xs font-medium transition-colors',
                        active
                          ? 'bg-nav-active text-nav-active-text font-semibold'
                          : 'text-content-secondary hover:bg-subtle hover:text-content-primary'
                    )}
                  >
                    <span>{child.label}</span>
                    {child.id === 'sa-central-subject-requests' && pendingSubjectRequests > 0 && (
                      <span className="ml-1.5 rounded-full bg-amber-500/20 px-1.5 py-0.5 text-[10px] font-semibold text-amber-500">
                        {pendingSubjectRequests}
                      </span>
                    )}
                  </Link>
                ) : (
                  <span
                    key={child.id}
                    aria-disabled="true"
                    className="flex items-center justify-between rounded-lg px-2.5 py-1.5 text-xs text-content-secondary/60 cursor-not-allowed"
                  >
                    <span>{child.label}</span>
                    <span className="text-[10px] uppercase tracking-wide opacity-75">
                      Soon
                    </span>
                  </span>
                );
              })}
            </div>
          )}
        </div>
      );
    }

    if (!item.available || !item.to) {
      return (
        <span
          key={item.id}
          aria-disabled="true"
          title={sidebarCollapsed ? `${item.label} (Coming Soon)` : item.label}
          className={clsx(
            'flex items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-[13px] font-medium text-content-secondary/60 cursor-not-allowed',
            sidebarCollapsed && 'justify-center px-2'
          )}
        >
          <span className="flex items-center gap-2.5 min-w-0">
            <Icon className="h-4 w-4 shrink-0" />
            {!sidebarCollapsed && (
              <span className="truncate">{item.label}</span>
            )}
          </span>
          {!sidebarCollapsed && (
            <span className="shrink-0 rounded bg-subtle px-1.5 py-0.5 text-[9px] font-semibold uppercase tracking-wide opacity-80">
              Soon
            </span>
          )}
        </span>
      );
    }

    return (
      <NavLink
        key={item.id}
        to={item.to}
        end={item.end}
        onClick={() => setSidebarOpen(false)}
        title={sidebarCollapsed ? item.label : undefined}
        className={({ isActive }) => {
          const active = item.isActivePath
            ? item.isActivePath(location.pathname)
            : isActive;
          return clsx(
            'flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-[13px] font-medium transition-colors focus:outline-none focus:ring-2 focus:ring-primary',
            sidebarCollapsed && 'justify-center px-2',
            active
              ? 'bg-nav-active text-nav-active-text font-semibold'
              : 'text-content-secondary hover:bg-subtle hover:text-content-primary'
          );
        }}
      >
        <Icon className="h-4 w-4 shrink-0" />
        {!sidebarCollapsed && <span className="truncate">{item.label}</span>}
      </NavLink>
    );
  };

  return (
    <>
      {sidebarOpen && (
        <div
          className="fixed inset-0 z-40 bg-slate-900/50 backdrop-blur-sm md:hidden"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        aria-label="Primary Sidebar"
        className={clsx(
          'fixed inset-y-0 left-0 z-50 flex h-full shrink-0 flex-col border-r border-line bg-surface transition-all duration-200 ease-in-out md:static md:inset-auto md:z-auto md:translate-x-0',
          sidebarOpen ? 'translate-x-0' : '-translate-x-full',
          sidebarCollapsed ? 'md:w-[72px]' : 'w-[248px]'
        )}
      >
        <div className="flex h-16 items-center justify-between border-b border-line px-4 md:hidden">
          <span className="text-sm font-semibold text-content-primary">
            Navigation
          </span>
          <button
            type="button"
            onClick={() => setSidebarOpen(false)}
            className="rounded-md p-1 text-content-secondary hover:text-content-primary"
            aria-label="Close sidebar"
          >
            <ChevronLeft className="h-5 w-5" />
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto p-3 space-y-5">
          {navGroups.map((group) => (
            <div key={group.id} className="space-y-1">
              {!sidebarCollapsed && (
                <p className="px-3 pb-1 text-[11px] font-semibold uppercase tracking-wider text-content-secondary">
                  {group.label}
                </p>
              )}
              {group.items.map(renderItem)}
            </div>
          ))}
        </nav>
      </aside>
    </>
  );
};
