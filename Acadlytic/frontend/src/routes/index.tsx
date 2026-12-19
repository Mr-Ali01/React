import { createBrowserRouter } from 'react-router-dom';
import { RootLayout } from '@/layouts/RootLayout';
import { AppLayout } from '@/layouts/AppLayout';
import { AuthLayout } from '@/layouts/AuthLayout';

// Route Guards
import { ProtectedRoute } from './guards/ProtectedRoute';
import { RoleGuard } from './guards/RoleGuard';
import { CollegeApprovalGuard } from './guards/CollegeApprovalGuard';
import { PublicOnlyRoute } from './guards/PublicOnlyRoute';

// Pages
import { HomePage } from '@/pages/HomePage';
import { HealthCheckPage } from '@/pages/HealthCheckPage';
import { NotFoundPage } from '@/pages/NotFoundPage';
import { UnauthorizedPage } from '@/pages/UnauthorizedPage';
import { OnboardingStatusPage } from '@/pages/OnboardingStatusPage';
import { VerificationDocumentsPage } from '@/pages/VerificationDocumentsPage';
import { ApplicationStatusPage } from '@/pages/ApplicationStatusPage';
import { RequiredCorrectionsPage } from '@/pages/RequiredCorrectionsPage';
import { LoginPage } from '@/pages/auth/LoginPage';
import { ForgotPasswordPage } from '@/pages/auth/ForgotPasswordPage';
import { ResetPasswordPage } from '@/pages/auth/ResetPasswordPage';
import { RegisterCollegePage } from '@/pages/auth/RegisterCollegePage';
import { VerifyEmailPage } from '@/pages/auth/VerifyEmailPage';
import { VerifyEmailChangePage } from '@/pages/auth/VerifyEmailChangePage';
import { AcceptInvitationPage } from '@/pages/auth/AcceptInvitationPage';
import { ChangePasswordPage } from '@/pages/auth/ChangePasswordPage';
import { SuperAdminDashboardPage } from '@/pages/dashboard/SuperAdminDashboardPage';
import { CollegeAdminDashboardPage } from '@/pages/dashboard/CollegeAdminDashboardPage';
import { SuperAdminReviewQueuePage } from '@/pages/admin/SuperAdminReviewQueuePage';
import { CollegeReviewDetailPage } from '@/pages/admin/CollegeReviewDetailPage';
import { CollegeDirectoryPage } from '@/pages/admin/CollegeDirectoryPage';
import { SuperAdminCollegeDetailPage } from '@/pages/admin/SuperAdminCollegeDetailPage';
import { SuperAdminProfilePage } from '@/pages/admin/SuperAdminProfilePage';
import { UniversitiesManagementPage } from '@/pages/admin/academic/UniversitiesManagementPage';
import { UniversityDetailPage } from '@/pages/admin/academic/UniversityDetailPage';
import { CentralCoursesCatalogPage } from '@/pages/admin/academic/CentralCoursesCatalogPage';
import { CentralCourseDetailPage } from '@/pages/admin/academic/CentralCourseDetailPage';
import { CentralCurriculumBuilderPage } from '@/pages/admin/academic/CentralCurriculumBuilderPage';
import { CentralSubjectsCatalogPage } from '@/pages/admin/academic/CentralSubjectsCatalogPage';
import { CentralSubjectRequestsPage } from '@/pages/admin/academic/CentralSubjectRequestsPage';
import { AcademicDeviationsPage } from '@/pages/admin/academic/AcademicDeviationsPage';
import { CollegeProfilePage } from '@/pages/college/CollegeProfilePage';
import { CollegeAccountProfilePage } from '@/pages/college/CollegeAccountProfilePage';
import { CollegeAdministratorsPage } from '@/pages/college/CollegeAdministratorsPage';
import { CoursesManagementPage } from '@/pages/academic/CoursesManagementPage';
import { AcademicYearsPage } from '@/pages/academic/AcademicYearsPage';
import { BatchManagementPage } from '@/pages/academic/BatchManagementPage';
import { SectionManagementPage } from '@/pages/academic/SectionManagementPage';
import { MentorsDirectoryPage } from '@/pages/academic/MentorsDirectoryPage';
import { StudentDirectoryPage } from '@/pages/students/StudentDirectoryPage';
import { StudentProfilePage } from '@/pages/students/StudentProfilePage';
import { StudentRegistrationPage } from '@/pages/students/StudentRegistrationPage';
import { BulkStudentImportPage } from '@/pages/students/BulkStudentImportPage';
import { SemesterPromotionPage } from '@/pages/students/SemesterPromotionPage';
import { StudentLifecyclePage } from '@/pages/students/StudentLifecyclePage';
import { CourseDetailPage } from '@/pages/academic/CourseDetailPage';
import { CurriculumBuilderPage } from '@/pages/academic/CurriculumBuilderPage';
import { SubjectsCatalogPage } from '@/pages/academic/SubjectsCatalogPage';
import { ResultsOverviewPage } from '@/pages/college/results/ResultsOverviewPage';
import { ResultSystemSetupPage } from '@/pages/college/results/ResultSystemSetupPage';
import { PolicyLibraryPage } from '@/pages/college/results/PolicyLibraryPage';
import { PolicyAssignmentsPage } from '@/pages/college/results/PolicyAssignmentsPage';
import { ExaminationContextsPage } from '@/pages/college/results/ExaminationContextsPage';
import { BulkResultImportPage } from '@/pages/college/results/BulkResultImportPage';
import { MappingProfilesPage } from '@/pages/college/results/MappingProfilesPage';
import { ManualResultEntryPage } from '@/pages/college/results/ManualResultEntryPage';
import { DraftsAndStagedPage } from '@/pages/college/results/DraftsAndStagedPage';
import { CandidateDetailPage } from '@/pages/college/results/CandidateDetailPage';
import { GovernanceAuditPage } from '@/pages/college/results/GovernanceAuditPage';
import { ValidationDashboardPage } from '@/pages/college/results/validation/ValidationDashboardPage';
import { ValidationQueuePage } from '@/pages/college/results/validation/ValidationQueuePage';
import { CandidateValidationDetailPage } from '@/pages/college/results/validation/CandidateValidationDetailPage';
import { BulkCorrectionPage } from '@/pages/college/results/validation/BulkCorrectionPage';
import { ReimportReconciliationPage } from '@/pages/college/results/validation/ReimportReconciliationPage';
import { ProcessingReadinessQueuePage } from '@/pages/college/results/validation/ProcessingReadinessQueuePage';
import { ProcessingDashboardPage } from '@/pages/college/results/processing/ProcessingDashboardPage';
import { ProcessingQueuePage } from '@/pages/college/results/processing/ProcessingQueuePage';
import { ProcessingHistoryPage } from '@/pages/college/results/processing/ProcessingHistoryPage';
import { ProcessingReceiptDetailPage } from '@/pages/college/results/processing/ProcessingReceiptDetailPage';
import { DiscrepancyManagementPage } from '@/pages/college/results/processing/DiscrepancyManagementPage';
import { DiscrepancyDetailPage } from '@/pages/college/results/processing/DiscrepancyDetailPage';
import { StudentResultsDirectoryPage } from '@/pages/college/results/records/StudentResultsDirectoryPage';
import { StudentResultDetailPage } from '@/pages/college/results/records/StudentResultDetailPage';
import { SemesterResultsDirectoryPage } from '@/pages/college/results/records/SemesterResultsDirectoryPage';
import { AttemptHistoryPage } from '@/pages/college/results/records/AttemptHistoryPage';
import { RecalculationIntentsPage } from '@/pages/college/results/recalculation/RecalculationIntentsPage';
import { RecalculationImpactPreviewPage } from '@/pages/college/results/recalculation/RecalculationImpactPreviewPage';
import { RecalculationHistoryPage } from '@/pages/college/results/recalculation/RecalculationHistoryPage';
import { RecalculationDetailPage } from '@/pages/college/results/recalculation/RecalculationDetailPage';

export const router = createBrowserRouter([
  {
    path: '/',
    element: <RootLayout />,
    children: [
      // Public / Overview Routes
      {
        element: <AppLayout />,
        children: [
          {
            index: true,
            element: <HomePage />,
          },
          {
            path: 'health',
            element: <HealthCheckPage />,
          },
          {
            path: 'unauthorized',
            element: <UnauthorizedPage />,
          },
        ],
      },

      // Email Verification, Email-Change & Invitation Token Routes (accessible to BOTH Guest and Authenticated users)
      // Placed outside PublicOnlyRoute and ProtectedRoute, wrapped in AuthLayout
      {
        element: <AuthLayout />,
        children: [
          {
            path: 'verify-email',
            element: <VerifyEmailPage />,
          },
          {
            path: 'auth/verify-email',
            element: <VerifyEmailPage />,
          },
          {
            path: 'verify-email-change',
            element: <VerifyEmailChangePage />,
          },
          {
            path: 'auth/verify-email-change',
            element: <VerifyEmailChangePage />,
          },
          {
            path: 'auth/accept-invitation',
            element: <AcceptInvitationPage />,
          },
        ],
      },

      // Guest-Only Authentication Routes
      {
        path: 'auth',
        element: <PublicOnlyRoute />,
        children: [
          {
            element: <AuthLayout />,
            children: [
              {
                path: 'login',
                element: <LoginPage />,
              },
              {
                path: 'forgot-password',
                element: <ForgotPasswordPage />,
              },
              {
                path: 'reset-password',
                element: <ResetPasswordPage />,
              },
              {
                path: 'register-college',
                element: <RegisterCollegePage />,
              },
            ],
          },
        ],
      },

      // Protected Super Admin Portal Routes
      {
        path: 'settings',
        element: <ProtectedRoute />,
        children: [
          {
            element: <AppLayout />,
            children: [
              {
                path: 'change-password',
                element: <ChangePasswordPage />,
              },
            ],
          },
        ],
      },
      {
        path: 'admin',
        element: <ProtectedRoute />,
        children: [
          {
            element: <RoleGuard allowedRoles={['SUPER_ADMIN']} />,
            children: [
              {
                element: <AppLayout />,
                children: [
                  {
                    path: 'dashboard',
                    element: <SuperAdminDashboardPage />,
                  },
                  // Phase 03 Module 3.4 Canonical Review Workflow Routes
                  {
                    path: 'colleges/reviews',
                    element: <SuperAdminReviewQueuePage />,
                  },
                  {
                    path: 'colleges/reviews/:collegeId',
                    element: <CollegeReviewDetailPage />,
                  },
                  // Backward-compatible aliases for review routes
                  {
                    path: 'reviews',
                    element: <SuperAdminReviewQueuePage />,
                  },
                  {
                    path: 'reviews/:collegeId',
                    element: <CollegeReviewDetailPage />,
                  },
                  {
                    path: 'colleges',
                    element: <CollegeDirectoryPage />,
                  },
                  {
                    path: 'colleges/:collegeId',
                    element: <SuperAdminCollegeDetailPage />,
                  },
                  // Module 5.6A Super Admin Central Academic Management Routes
                  {
                    path: 'universities',
                    element: <UniversitiesManagementPage />,
                  },
                  {
                    path: 'universities/:universityId',
                    element: <UniversityDetailPage />,
                  },
                  {
                    path: 'central-catalog/courses',
                    element: <CentralCoursesCatalogPage />,
                  },
                  {
                    path: 'central-catalog/courses/:courseId',
                    element: <CentralCourseDetailPage />,
                  },
                  {
                    path: 'central-catalog/curricula/:curriculumId',
                    element: <CentralCurriculumBuilderPage />,
                  },
                  {
                    path: 'central-catalog/subjects',
                    element: <CentralSubjectsCatalogPage />,
                  },
                  {
                    path: 'central-catalog/subject-requests',
                    element: <CentralSubjectRequestsPage />,
                  },
                  {
                    path: 'academic-deviations',
                    element: <AcademicDeviationsPage />,
                  },
                  {
                    path: 'profile',
                    element: <SuperAdminProfilePage />,
                  },
                ],
              },
            ],
          },
        ],
      },

      // Protected College Owner Onboarding Status Route (Must be strictly outside CollegeApprovalGuard)
      {
        element: <ProtectedRoute />,
        children: [
          {
            element: <RoleGuard allowedRoles={['COLLEGE_OWNER']} />,
            children: [
              {
                element: <AppLayout />,
                children: [
                  {
                    path: 'onboarding-status',
                    element: <OnboardingStatusPage />,
                  },
                  {
                    path: 'onboarding-status/institution',
                    element: <OnboardingStatusPage section="institution" />,
                  },
                  {
                    path: 'onboarding-status/documents',
                    element: <VerificationDocumentsPage />,
                  },
                  {
                    path: 'onboarding-status/application-status',
                    element: <ApplicationStatusPage />,
                  },
                  {
                    path: 'onboarding-status/history',
                    element: <OnboardingStatusPage section="history" />,
                  },
                  {
                    path: 'onboarding-status/corrections',
                    element: <RequiredCorrectionsPage />,
                  },
                ],
              },
            ],
          },
        ],
      },

      // Shared College Personal Account Profile Route
      {
        element: <ProtectedRoute />,
        children: [
          {
            element: <RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']} />,
            children: [
              {
                element: <AppLayout />,
                children: [
                  {
                    path: 'college/settings/profile',
                    element: <CollegeAccountProfilePage />,
                  },
                ],
              },
            ],
          },
        ],
      },

      // Protected Shared College Portal Routes
      {
        path: 'college',
        element: <ProtectedRoute />,
        children: [
          {
            element: <RoleGuard allowedRoles={['COLLEGE_OWNER', 'COLLEGE_ADMIN']} />,
            children: [
              {
                element: <CollegeApprovalGuard />,
                children: [
                  {
                    element: <AppLayout />,
                    children: [
                      {
                        path: 'dashboard',
                        element: <CollegeAdminDashboardPage />,
                      },
                      {
                        path: 'profile',
                        element: <CollegeProfilePage />,
                      },
                      {
                        path: 'academic/academic-years',
                        element: <AcademicYearsPage />,
                      },
                      {
                        path: 'academic/batches',
                        element: <BatchManagementPage />,
                      },
                      {
                        path: 'academic/sections',
                        element: <SectionManagementPage />,
                      },
                      {
                        path: 'academic/mentors',
                        element: <MentorsDirectoryPage />,
                      },
                      {
                        path: 'students',
                        element: <StudentDirectoryPage />,
                      },
                      {
                        path: 'students/register',
                        element: <StudentRegistrationPage />,
                      },
                      {
                        path: 'students/import',
                        element: <BulkStudentImportPage />,
                      },
                      {
                        path: 'students/promotion',
                        element: <SemesterPromotionPage />,
                      },
                      {
                        path: 'students/lifecycle',
                        element: <StudentLifecyclePage />,
                      },
                      {
                        path: 'students/:studentId',
                        element: <StudentProfilePage />,
                      },
                      {
                        path: 'academic/courses',
                        element: <CoursesManagementPage />,
                      },
                      {
                        path: 'academic/courses/:courseId',
                        element: <CourseDetailPage />,
                      },
                      {
                        path: 'academic/courses/:courseId/curricula/:curriculumId',
                        element: <CurriculumBuilderPage />,
                      },
                      {
                        path: 'academic/subjects',
                        element: <SubjectsCatalogPage />,
                      },
                      {
                        path: 'results',
                        element: <ResultsOverviewPage />,
                      },
                      {
                        path: 'results/setup',
                        element: <ResultSystemSetupPage />,
                      },
                      {
                        path: 'results/policies',
                        element: <PolicyLibraryPage />,
                      },
                      {
                        path: 'results/policies/:policyId',
                        element: <PolicyLibraryPage />,
                      },
                      {
                        path: 'results/assignments',
                        element: <PolicyAssignmentsPage />,
                      },
                      {
                        path: 'results/contexts',
                        element: <ExaminationContextsPage />,
                      },
                      {
                        path: 'results/imports',
                        element: <BulkResultImportPage />,
                      },
                      {
                        path: 'results/mapping-profiles',
                        element: <MappingProfilesPage />,
                      },
                      {
                        path: 'results/manual-entry',
                        element: <ManualResultEntryPage />,
                      },
                      {
                        path: 'results/drafts',
                        element: <DraftsAndStagedPage />,
                      },
                      {
                        path: 'results/candidates/:candidateId',
                        element: <CandidateDetailPage />,
                      },
                      {
                        path: 'results/validation',
                        element: <ValidationDashboardPage />,
                      },
                      {
                        path: 'results/validation/queue',
                        element: <ValidationQueuePage />,
                      },
                      {
                        path: 'results/validation/candidates/:candidateId/partitions/:partitionKey',
                        element: <CandidateValidationDetailPage />,
                      },
                      {
                        path: 'results/validation/bulk',
                        element: <BulkCorrectionPage />,
                      },
                      {
                        path: 'results/validation/reimports',
                        element: <ReimportReconciliationPage />,
                      },
                      {
                        path: 'results/validation/readiness',
                        element: <ProcessingReadinessQueuePage />,
                      },
                      {
                        path: 'results/processing',
                        element: <ProcessingDashboardPage />,
                      },
                      {
                        path: 'results/processing/queue',
                        element: <ProcessingQueuePage />,
                      },
                      {
                        path: 'results/processing/history',
                        element: <ProcessingHistoryPage />,
                      },
                      {
                        path: 'results/processing/history/:requestId',
                        element: <ProcessingReceiptDetailPage />,
                      },
                      {
                        path: 'results/processing/discrepancies',
                        element: <DiscrepancyManagementPage />,
                      },
                      {
                        path: 'results/processing/discrepancies/:revisionId',
                        element: <DiscrepancyDetailPage />,
                      },
                      {
                        path: 'results/records/students',
                        element: <StudentResultsDirectoryPage />,
                      },
                      {
                        path: 'results/records/students/:enrollmentId',
                        element: <StudentResultDetailPage />,
                      },
                      {
                        path: 'results/records/students/:enrollmentId/attempts',
                        element: <AttemptHistoryPage />,
                      },
                      {
                        path: 'results/records/semesters',
                        element: <SemesterResultsDirectoryPage />,
                      },
                      {
                        path: 'results/recalculation/intents',
                        element: <RecalculationIntentsPage />,
                      },
                      {
                        path: 'results/recalculation/history',
                        element: <RecalculationHistoryPage />,
                      },
                      {
                        path: 'results/recalculation/history/:runId',
                        element: <RecalculationDetailPage />,
                      },
                      {
                        path: 'results/audit',
                        element: <GovernanceAuditPage />,
                      },
                    ],
                  },
                ],
              },
            ],
          },
          {
            element: <RoleGuard allowedRoles={['COLLEGE_OWNER']} />,
            children: [
              {
                element: <CollegeApprovalGuard />,
                children: [
                  {
                    element: <AppLayout />,
                    children: [
                      {
                        path: 'administrators',
                        element: <CollegeAdministratorsPage />,
                      },
                      {
                        path: 'results/recalculation/preview',
                        element: <RecalculationImpactPreviewPage />,
                      },
                    ],
                  },
                ],
              },
            ],
          },
        ],
      },

      // Fallback 404
      {
        element: <AppLayout />,
        children: [
          {
            path: '*',
            element: <NotFoundPage />,
          },
        ],
      },
    ],
  },
]);
