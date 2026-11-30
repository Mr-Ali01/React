import React from 'react';
import { Outlet } from 'react-router-dom';
import { Header } from '@/components/navigation/Header';
import { Sidebar } from '@/components/navigation/Sidebar';
import { useAuthStore } from '@/stores/authStore';

export const AppLayout: React.FC = () => {
  const { isAuthenticated } = useAuthStore();

  return (
    <div className="h-screen flex flex-col overflow-hidden bg-app text-content-primary">
      <Header />

      <div className="flex flex-1 min-h-0 overflow-hidden">
        {isAuthenticated && <Sidebar />}

        <main className="flex-1 min-w-0 h-full overflow-y-auto flex flex-col">
          <div className="flex-1 py-6">
            <Outlet />
          </div>

          <footer className="mt-auto border-t border-line bg-surface py-4 text-center text-xs text-content-secondary shrink-0">
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
              &copy; {new Date().getFullYear()} Acadlytic. Academic Intelligence Platform.
            </div>
          </footer>
        </main>
      </div>
    </div>
  );
};
