import React from 'react';
import { ShieldCheck } from 'lucide-react';

export const AuthFooter: React.FC = () => {
  return (
    <footer className="mt-6 text-center text-xs text-content-secondary">
      <div className="inline-flex flex-wrap items-center justify-center gap-x-2 gap-y-1">
        <span className="inline-flex items-center gap-1.5">
          <ShieldCheck className="h-3.5 w-3.5 text-success" aria-hidden="true" />
          <span>Secure account access</span>
        </span>
        <span aria-hidden="true" className="text-line">
          |
        </span>
        <span>&copy; {new Date().getFullYear()} Acadlytic. All rights reserved.</span>
      </div>
    </footer>
  );
};
