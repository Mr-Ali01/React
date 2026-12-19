import type { ComponentType } from 'react';
import {
  Activity,
  AlertCircle,
  Award,
  BarChart3,
  BookOpen,
  Building2,
  ClipboardCheck,
  Clock,
  FileCheck2,
  FileSpreadsheet,
  FileText,
  GraduationCap,
  History,
  LayoutDashboard,
  Layers,
  ListChecks,
  Scale,
  Settings,
  ShieldCheck,
  User as UserIcon,
  Users,
} from 'lucide-react';
import type { CurrentUser } from '@/types';

export interface NavChildItem {
  id: string;
  label: string;
  to: string;
  available: boolean;
  end?: boolean;
  isActivePath?: (pathname: string) => boolean;
}

export interface NavItem {
  id: string;
  label: string;
  to?: string;
  end?: boolean;
  icon: ComponentType<{ className?: string }>;
  available: boolean;
  children?: NavChildItem[];
  isActivePath?: (pathname: string) => boolean;
}

export interface NavGroup {
  id: string;
  label: string;
  items: NavItem[];
}

export const SUPER_ADMIN_NAV_GROUPS: NavGroup[] = [
  {
    id: 'overview',
    label: 'Overview',
    items: [
      {
        id: 'sa-dashboard',
        label: 'Dashboard',
        to: '/admin/dashboard',
        end: true,
        icon: LayoutDashboard,
        available: true,
      },
    ],
  },
  {
    id: 'college-management',
    label: 'College Management',
    items: [
      {
        id: 'sa-approval-queue',
        label: 'Approval Queue',
        to: '/admin/colleges/reviews',
        icon: ClipboardCheck,
        available: true,
        isActivePath: (pathname) =>
          pathname.startsWith('/admin/colleges/reviews') ||
          pathname.startsWith('/admin/reviews'),
      },
      {
        id: 'sa-college-directory',
        label: 'College Directory',
        to: '/admin/colleges',
        icon: Building2,
        available: true,
        isActivePath: (pathname) =>
          pathname === '/admin/colleges' ||
          (pathname.startsWith('/admin/colleges/') &&
            !pathname.startsWith('/admin/colleges/reviews')),
      },
    ],
  },
  {
    id: 'academic-management',
    label: 'Academic Management',
    items: [
      {
        id: 'sa-universities',
        label: 'Universities',
        to: '/admin/universities',
        icon: GraduationCap,
        available: true,
        isActivePath: (pathname) => pathname.startsWith('/admin/universities'),
      },
      {
        id: 'sa-academic-catalog',
        label: 'Academic Catalog',
        icon: BookOpen,
        available: true,
        children: [
          {
            id: 'sa-central-courses',
            label: 'Courses',
            to: '/admin/central-catalog/courses',
            available: true,
          },
          {
            id: 'sa-central-subjects',
            label: 'Subjects & Credits',
            to: '/admin/central-catalog/subjects',
            available: true,
          },
          {
            id: 'sa-central-subject-requests',
            label: 'Subject Requests',
            to: '/admin/central-catalog/subject-requests',
            available: true,
          },
          {
            id: 'sa-regulations',
            label: 'Regulations',
            to: '/admin/academic-catalog/regulations',
            available: false,
          },
          {
            id: 'sa-grading',
            label: 'Grading Systems',
            to: '/admin/academic-catalog/grading',
            available: false,
          },
        ],
      },
      {
        id: 'sa-academic-deviations',
        label: 'Academic Deviations',
        to: '/admin/academic-deviations',
        icon: Scale,
        available: true,
        isActivePath: (pathname) => pathname.startsWith('/admin/academic-deviations'),
      },
    ],
  },
  {
    id: 'platform-management',
    label: 'Platform Management',
    items: [
      {
        id: 'sa-analytics',
        label: 'Platform Analytics',
        icon: BarChart3,
        available: false,
      },
      {
        id: 'sa-system-health',
        label: 'System Health',
        to: '/health',
        icon: Activity,
        available: true,
      },
      {
        id: 'sa-audit-logs',
        label: 'Audit Logs',
        icon: ShieldCheck,
        available: false,
      },
    ],
  },
  {
    id: 'preferences',
    label: 'Preferences',
    items: [
      {
        id: 'sa-settings',
        label: 'Settings',
        icon: Settings,
        available: true,
        children: [
          { id: 'sa-my-profile', label: 'My Profile', to: '/admin/profile', available: true },
          { id: 'sa-account-security', label: 'Account Security', to: '/settings/change-password', available: true },
        ],
      },
    ],
  },
];

export const COLLEGE_ADMIN_RESTRICTED_NAV_GROUPS: NavGroup[] = [
  {
    id: 'application',
    label: 'Application',
    items: [
      {
        id: 'ca-onboarding-setup',
        label: 'Onboarding & Setup',
        to: '/onboarding-status',
        end: true,
        icon: ClipboardCheck,
        available: true,
      },
      {
        id: 'ca-institutional-info',
        label: 'Institutional Information',
        to: '/onboarding-status/institution',
        icon: Building2,
        available: true,
      },
      {
        id: 'ca-verification-documents',
        label: 'Verification Documents',
        to: '/onboarding-status/documents',
        icon: FileCheck2,
        available: true,
      },
      {
        id: 'ca-application-status',
        label: 'Application Status',
        to: '/onboarding-status/application-status',
        icon: Clock,
        available: true,
      },
      {
        id: 'ca-review-history',
        label: 'Review & History',
        to: '/onboarding-status/history',
        icon: History,
        available: true,
      },
      {
        id: 'ca-required-corrections',
        label: 'Required Corrections',
        to: '/onboarding-status/corrections',
        icon: AlertCircle,
        available: true,
      },
    ],
  },
  {
    id: 'preferences',
    label: 'Preferences',
    items: [
      {
        id: 'ca-restricted-settings',
        label: 'Settings',
        icon: Settings,
        available: true,
        children: [
          { id: 'ca-restricted-my-profile', label: 'My Profile', to: '/college/settings/profile', available: true },
          { id: 'ca-security', label: 'Account Security', to: '/settings/change-password', available: true },
        ],
      },
    ],
  },
];

export const COLLEGE_ADMIN_APPROVED_NAV_GROUPS: NavGroup[] = [
  {
    id: 'overview',
    label: 'Overview',
    items: [
      {
        id: 'ca-dashboard',
        label: 'Dashboard',
        to: '/college/dashboard',
        end: true,
        icon: LayoutDashboard,
        available: true,
      },
    ],
  },
  {
    id: 'academic-management',
    label: 'Academic Management',
    items: [
      {
        id: 'ca-academic-structure',
        label: 'Academic Structure',
        icon: Layers,
        available: true,
        children: [
          { id: 'ca-academic-years', label: 'Academic Years', to: '/college/academic/academic-years', available: true },
          { id: 'ca-courses', label: 'Courses', to: '/college/academic/courses', available: true },
          { id: 'ca-subjects', label: 'Subjects & Labs', to: '/college/academic/subjects', available: true },
          { id: 'ca-regulations', label: 'Regulations', to: '/college/academic/regulations', available: false },
        ],
      },
      {
        id: 'ca-academic-operations',
        label: 'Academic Operations',
        icon: GraduationCap,
        available: true,
        children: [
          { id: 'ca-batches', label: 'Batches', to: '/college/academic/batches', available: true },
          { id: 'ca-sections', label: 'Sections', to: '/college/academic/sections', available: true },
          { id: 'ca-mentors', label: 'Mentors', to: '/college/academic/mentors', available: true },
        ],
      },
      {
        id: 'ca-students',
        label: 'Students',
        icon: Users,
        available: true,
        children: [
          {
            id: 'ca-student-directory',
            label: 'Student Directory',
            to: '/college/students',
            available: true,
            isActivePath: (pathname) => /^\/college\/students(?:\/\d+)?\/?$/i.test(pathname),
          },
          { id: 'ca-register-student', label: 'Register Student', to: '/college/students/register', end: true, available: true },
          { id: 'ca-bulk-import', label: 'Bulk Import', to: '/college/students/import', end: true, available: true },
          { id: 'ca-semester-promotion', label: 'Semester Promotion', to: '/college/students/promotion', end: true, available: true },
          { id: 'ca-lifecycle-management', label: 'Lifecycle Management', to: '/college/students/lifecycle', end: true, available: true },
          { id: 'ca-enrollments', label: 'Enrollments', to: '/college/students/enrollments', available: false },
        ],
      },
    ],
  },
  {
    id: 'examination-management',
    label: 'Examination Management',
    items: [
      {
        id: 'ca-results',
        label: 'Result Management',
        icon: FileSpreadsheet,
        available: true,
        children: [
          { id: 'ca-results-overview', label: 'Overview', to: '/college/results', end: true, available: true },
          { id: 'ca-results-setup', label: 'Result System Setup', to: '/college/results/setup', end: true, available: true },
          {
            id: 'ca-results-policies',
            label: 'Policy Library',
            to: '/college/results/policies',
            available: true,
            isActivePath: (pathname) => pathname.startsWith('/college/results/policies'),
          },
          { id: 'ca-results-assignments', label: 'Policy Assignments', to: '/college/results/assignments', end: true, available: true },
          { id: 'ca-results-contexts', label: 'Examination Contexts', to: '/college/results/contexts', end: true, available: true },
          {
            id: 'ca-results-imports',
            label: 'Bulk Result Import',
            to: '/college/results/imports',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/imports') ||
              pathname.startsWith('/college/results/mapping-profiles'),
          },
          { id: 'ca-results-manual', label: 'Manual Result Entry', to: '/college/results/manual-entry', end: true, available: true },
          {
            id: 'ca-results-drafts',
            label: 'Drafts & Staged Results',
            to: '/college/results/drafts',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/drafts') ||
              pathname.startsWith('/college/results/candidates'),
          },
          { id: 'ca-results-audit', label: 'Governance Audit', to: '/college/results/audit', end: true, available: true },
        ],
      },
      {
        id: 'ca-result-validation',
        label: 'Validation & Correction',
        to: '/college/results/validation',
        icon: ListChecks,
        available: true,
        isActivePath: (pathname) =>
          pathname.startsWith('/college/results/validation'),
      },
      {
        id: 'ca-result-processing',
        label: 'Result Processing',
        icon: ClipboardCheck,
        available: true,
        children: [
          {
            id: 'ca-result-processing-dashboard',
            label: 'Dashboard',
            to: '/college/results/processing',
            end: true,
            available: true,
          },
          {
            id: 'ca-result-processing-queue',
            label: 'Queue',
            to: '/college/results/processing/queue',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/processing/queue'),
          },
          {
            id: 'ca-result-processing-history',
            label: 'History',
            to: '/college/results/processing/history',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/processing/history'),
          },
          {
            id: 'ca-result-processing-discrepancies',
            label: 'Discrepancy Management',
            to: '/college/results/processing/discrepancies',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/processing/discrepancies'),
          },
        ],
      },
      {
        id: 'ca-result-records',
        label: 'Result Records',
        icon: FileText,
        available: true,
        children: [
          {
            id: 'ca-result-records-students',
            label: 'Student Results',
            to: '/college/results/records/students',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/records/students'),
          },
          {
            id: 'ca-result-records-semesters',
            label: 'Semester Results',
            to: '/college/results/records/semesters',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/records/semesters'),
          },
        ],
      },
      {
        id: 'ca-historical-recalculation',
        label: 'Historical Recalculation',
        icon: History,
        available: true,
        children: [
          {
            id: 'ca-recalculation-intents',
            label: 'Recalculation Intents',
            to: '/college/results/recalculation/intents',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/recalculation/intents') ||
              pathname.startsWith('/college/results/recalculation/preview'),
          },
          {
            id: 'ca-recalculation-history',
            label: 'Recalculation History',
            to: '/college/results/recalculation/history',
            available: true,
            isActivePath: (pathname) =>
              pathname.startsWith('/college/results/recalculation/history'),
          },
        ],
      },
      { id: 'ca-backlogs', label: 'Backlog Management', icon: BookOpen, available: false },
    ],
  },
  {
    id: 'academic-intelligence',
    label: 'Academic Intelligence',
    items: [
      { id: 'ca-academic-passport', label: 'Academic Passport', icon: Award, available: false },
      { id: 'ca-analytics', label: 'Analytics', icon: BarChart3, available: false },
    ],
  },
  {
    id: 'administration',
    label: 'Administration',
    items: [
      {
        id: 'ca-college-profile',
        label: 'College Profile',
        to: '/college/profile',
        icon: Building2,
        available: true,
      },
      {
        id: 'ca-settings',
        label: 'Settings',
        icon: Settings,
        available: true,
        children: [
          { id: 'ca-my-profile', label: 'My Profile', to: '/college/settings/profile', available: true },
          { id: 'ca-account-security', label: 'Account Security', to: '/settings/change-password', available: true },
        ],
      },
    ],
  },
];

export function getNavigationGroupsForUser(user: CurrentUser | null): NavGroup[] {
  if (!user) return [];
  if (user.role === 'SUPER_ADMIN') {
    return SUPER_ADMIN_NAV_GROUPS;
  }
  if (user.role === 'COLLEGE_OWNER' || user.role === 'COLLEGE_ADMIN') {
    const isApprovedAndActive =
      user.collegeApprovalStatus === 'APPROVED' &&
      user.collegeStatus === 'ACTIVE' &&
      user.managementUnlocked === true;
    if (isApprovedAndActive) {
      if (user.role === 'COLLEGE_OWNER') {
        return COLLEGE_ADMIN_APPROVED_NAV_GROUPS.map((group) =>
          group.id === 'administration'
            ? {
                ...group,
                items: [
                  ...group.items,
                  {
                    id: 'co-administrators',
                    label: 'Administrators',
                    to: '/college/administrators',
                    icon: Users,
                    available: true,
                  },
                ],
              }
            : group
        );
      }
      return COLLEGE_ADMIN_APPROVED_NAV_GROUPS;
    }
    if (user.role === 'COLLEGE_OWNER') {
      const hasCorrectionsStage =
        user.collegeApprovalStatus === 'ACTION_REQUIRED' ||
        user.collegeApprovalStatus === 'REJECTED';
      return COLLEGE_ADMIN_RESTRICTED_NAV_GROUPS.map((group) =>
        group.id === 'application'
          ? {
              ...group,
              items: group.items.filter(
                (item) =>
                  item.id !== 'ca-required-corrections' || hasCorrectionsStage
              ),
            }
          : group
      );
    }
    return [];
  }
  return [];
}

export { UserIcon };
