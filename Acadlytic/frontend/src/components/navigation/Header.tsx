import React from 'react';
import { Link } from 'react-router-dom';
import { Menu, PanelLeftClose, PanelLeftOpen } from 'lucide-react';
import { useAuthStore } from '@/stores/authStore';
import { useAppStore } from '@/stores/appStore';
import { Button } from '@/components/ui/Button';
import { ThemeSwitcher } from './ThemeSwitcher';
import { AccountDropdown } from './AccountDropdown';
import { BrandLogo } from '@/components/brand/BrandLogo';

export const Header: React.FC = () => {
  const { isAuthenticated } = useAuthStore();
  const { toggleSidebar, sidebarCollapsed, toggleSidebarCollapsed } =
    useAppStore();

  return (
    <header className="h-16 shrink-0 z-40 border-b border-line bg-surface">
      <div className="flex h-full w-full items-center justify-between px-4 sm:px-6">
        <div className="flex items-center gap-3">
          {isAuthenticated && (
            <>
              <button
                type="button"
                onClick={toggleSidebar}
                aria-label="Toggle Navigation Sidebar"
                className="rounded-lg p-2 -ml-1 text-content-secondary hover:bg-subtle hover:text-content-primary focus:outline-none focus:ring-2 focus:ring-primary md:hidden"
              >
                <Menu className="h-5 w-5" />
              </button>
              <button
                type="button"
                onClick={toggleSidebarCollapsed}
                aria-label={
                  sidebarCollapsed ? 'Expand Sidebar' : 'Collapse Sidebar'
                }
                title={sidebarCollapsed ? 'Expand Sidebar' : 'Collapse Sidebar'}
                className="hidden md:inline-flex rounded-lg p-2 -ml-1 text-content-secondary hover:bg-subtle hover:text-content-primary focus:outline-none focus:ring-2 focus:ring-primary"
              >
                {sidebarCollapsed ? (
                  <PanelLeftOpen className="h-5 w-5" />
                ) : (
                  <PanelLeftClose className="h-5 w-5" />
                )}
              </button>
            </>
          )}

          <Link to="/" className="flex items-center group focus:outline-none focus:ring-2 focus:ring-primary rounded-lg">
            <BrandLogo variant="header" />
          </Link>
        </div>

        <div className="flex items-center gap-3">
          <ThemeSwitcher />

          {isAuthenticated ? (
            <AccountDropdown />
          ) : (
            <div className="flex items-center gap-2">
              <Link to="/auth/login">
                <Button variant="outline" size="sm">
                  Sign in
                </Button>
              </Link>
              <Link to="/auth/register-college">
                <Button variant="primary" size="sm">
                  Register College
                </Button>
              </Link>
            </div>
          )}
        </div>
      </div>
    </header>
  );
};
