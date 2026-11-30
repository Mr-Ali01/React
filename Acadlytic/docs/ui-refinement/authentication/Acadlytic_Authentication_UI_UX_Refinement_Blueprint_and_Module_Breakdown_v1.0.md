# Acadlytic — Authentication & Institutional Registration UI/UX Refinement Blueprint & Module Breakdown v1.0

**Project:** Acadlytic — Academic Intelligence Platform  
**Milestone:** Authentication & Institutional Registration UI/UX Refinement  
**Document Version:** v1.0  
**Date:** 2026-11-30  
**Authorization:** `PLANNING ONLY`  
**Status:** `AUTHENTICATION_UI_REFINEMENT_BLUEPRINT_v1.0 — PENDING PROJECT OWNER REVIEW & APPROVAL`  

---

## 1. Executive Summary

Following formal closure of the **Dashboard UI Foundation & Navigation Architecture (`UI-01`–`UI-04`)** on `2026-11-29` and the project owner's decision to place **Phase 05 — Academic Structure** `ON HOLD`, this blueprint specifies the UI/UX refinement and targeted functional defect remediation for Acadlytic's public authentication, password recovery, four-step institutional registration, email verification, administrator invitation acceptance, and email-change confirmation flows.

Key inspection outcomes:
- **Zero Backend API Changes Required:** All required authentication, registration, password reset, email verification, resend verification, email-change confirmation, and invitation acceptance endpoints already exist in `AuthController.java` and `CollegeRegistrationController.java`.
- **Two Missing Public Frontend Routes Discovered:** The backend emits links for `/auth/accept-invitation?token=...` (`EmailTemplateRenderer.java:149`) and `/verify-email-change?token=...` (`EmailTemplateRenderer.java:43`), and `authService.ts` already defines `verifyEmailChange()`, yet `frontend/src/routes/index.tsx` currently has neither route nor page.
- **Confirmed Password Policy Mismatch Defect:** `ResetPasswordPage.tsx` (lines 20–33, 168) and `ChangePasswordPage.tsx` (lines 20–30) enforce uppercase, lowercase, digit, and special-character regexes that contradict `PasswordPolicyValidator.java` (12–128 characters, common-password denylist, and email-substring exclusion only) and `registrationSchema.ts`.
- **Theme & Brand Alignment:** `AuthLayout.tsx`, `Input.tsx`, and `Alert.tsx` still use hardcoded Slate/Sky Tailwind classes (`bg-slate-50`, `bg-white`, `bg-sky-600`) without `ThemeSwitcher` or native Light/Dark/System semantic tokens (`acadlytic-theme`).
- **Four-Module Delivery Structure:** `AUTH-UI-01` (Shared Public Auth Foundation), `AUTH-UI-02` (Login & Password Recovery), `AUTH-UI-03` (4-Step Institutional Registration & Email Verification), and `AUTH-UI-04` (Administrator Invitation, Email-Change Token & Consolidated Verification).

---

## 2. Existing Scope and Dependency Inspection

### 2.1 Inspected Documentation Baseline
- `docs/00-project-overview/ACADLYTIC_MASTER_CONTEXT.md` (Phase 03, Phase 04 + Permission Amendment, and `UI-01`–`UI-04` formally `APPROVED` 2026-11-29; Phase 05 `NOT_STARTED` / `ON HOLD`).
- `docs/ui-foundation/Acadlytic_Dashboard_UI_Foundation_and_Navigation_Blueprint_v1.1.md` (locked Light/Dark/System semantic tokens, `acadlytic-theme`, `12px` card radius, Inter font, Lucide icons).
- `docs/ui-foundation/Acadlytic_UI-01_Implementation_Report_v1.0.md`, `v1.1.md`, `v1.2.md`, `Acadlytic_UI-02_Implementation_Report_v1.0.md`, `Acadlytic_UI-03_Implementation_Report_v1.0.md`, `Acadlytic_UI-04_Consolidated_Verification_Report_v1.0.md`.

### 2.2 Inspected Frontend Dependencies
- **Routing & Guards:** `frontend/src/routes/index.tsx`, `PublicOnlyRoute.tsx`, `ProtectedRoute.tsx`, `RoleGuard.tsx`, `CollegeApprovalGuard.tsx`.
- **Layouts & UI Primitives:** `frontend/src/layouts/AuthLayout.tsx`, `frontend/src/components/ui/Input.tsx`, `Button.tsx`, `Alert.tsx`, `frontend/src/components/navigation/ThemeSwitcher.tsx`.
- **Auth & Registration Pages/Components:** `LoginPage.tsx`, `ForgotPasswordPage.tsx`, `ResetPasswordPage.tsx`, `RegisterCollegePage.tsx`, `VerifyEmailPage.tsx`, `ChangePasswordPage.tsx`, `RegistrationForm.tsx`, `RegistrationSuccessView.tsx`, `RegistrationSectionHeader.tsx`, `PasswordStrengthMeter.tsx`, `VerifyEmailStatusCard.tsx`, `ResendVerificationButton.tsx`.
- **State, Services & Schemas:** `frontend/src/stores/authStore.ts`, `themeStore.ts`, `frontend/src/hooks/useAuth.ts`, `useEmailVerification.ts`, `useCollegeRegistration.ts`, `frontend/src/services/api.ts`, `authService.ts`, `collegeRegistrationService.ts`, `frontend/src/schemas/registrationSchema.ts`, `verificationSchema.ts`.
- **Static Assets:** `frontend/src/assets/README.md` only (no campus illustration SVG/PNG asset exists yet).

### 2.3 Inspected Backend Dependencies
- **Controllers:** `AuthController.java` (`/api/v1/auth/*`), `CollegeRegistrationController.java` (`/api/v1/college-registrations`).
- **Services & Security:** `AuthService.java`, `AuthTokenService.java`, `PasswordPolicyValidator.java`, `LoginAttemptService.java`, `CollegeRegistrationService.java`, `IpRateLimiter.java`, `UserRateLimiter.java`, `SecurityConfig.java`, `SecurityProperties.java`, `CsrfCookieFilter.java`, `EmailTemplateRenderer.java`.
- **DTOs:** `LoginRequest.java`, `ForgotPasswordRequest.java`, `ResetPasswordRequest.java`, `VerifyEmailRequest.java`, `VerifyEmailResponse.java`, `AcceptInvitationRequest.java`, `VerifyEmailChangeRequest.java`, `RegisterCollegeRequest.java`.

---

## 3. Current Screen, Route and API Inventory

| # | Screen / State | Current Route | Existing Component(s) | Backend API Dependency | Current Status | Proposed UI / Functional Treatment | Target Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **A1** | Standard Login + Loading | `/auth/login` | `LoginPage.tsx` | `POST /api/v1/auth/login`, `GET /api/v1/auth/me` | Implemented (legacy Slate UI) | Split-screen `PublicAuthLayout`, password visibility toggle, autofill, disabled loading state | `AUTH-UI-02` |
| **A2** | Login Errors, Lockout (`5` attempts / `15m`), Suspended/Inactive/Rejected, Session Expiry | `/auth/login` | `LoginPage.tsx` (`getErrorMessage`) | `POST /api/v1/auth/login` | Implemented | Semantic `Alert` styling; preserve all error-code mappings + optional session-expiry notice | `AUTH-UI-02` |
| **B1** | Forgot Password Form | `/auth/forgot-password` | `ForgotPasswordPage.tsx` | `POST /api/v1/auth/forgot-password` | Implemented (title says `"Reset Password"`) | Split-screen layout; fix heading to `"Forgot Password"`; loading/disabled states | `AUTH-UI-02` |
| **B2** | Check Your Email Confirmation | `/auth/forgot-password` (internal state) | `ForgotPasswordPage.tsx` (`isSubmitted`) | `POST /api/v1/auth/forgot-password` | Implemented | Non-enumerating confirmation, inbox/spam guidance, accurate **1-hour (`60m`)** validity | `AUTH-UI-02` |
| **B3** | Set New Password Form | `/auth/reset-password?token=...` | `ResetPasswordPage.tsx` | `POST /api/v1/auth/reset-password` | Implemented (regex mismatch defect) | Fix Zod schema & helper text to match `PasswordPolicyValidator` (12–128 chars); dual Show/Hide; `PasswordStrengthMeter` | `AUTH-UI-02` |
| **B4** | Password Reset Successful | `/auth/reset-password` (internal state) | `ResetPasswordPage.tsx` (`isSuccess`) | `POST /api/v1/auth/reset-password` | Implemented (auto-redirect timer) | Confirm success & session revocation; remove unprompted timer or add cleanup; clear Sign In CTA | `AUTH-UI-02` |
| **B5** | Invalid / Expired / Missing Reset Token | `/auth/reset-password` (internal state) | `ResetPasswordPage.tsx` (`!hasToken` / `errorMessage`) | `POST /api/v1/auth/reset-password` | Implemented | Dedicated error state card with `Request New Reset Link` (`/auth/forgot-password`) & `Back to Sign In` | `AUTH-UI-02` |
| **C1–C4** | 4-Step College Registration Wizard (Institution Details, Campus Address, Admin Account, Review & Submit) | `/auth/register-college` | `RegisterCollegePage.tsx`, `RegistrationForm.tsx` | `POST /api/v1/college-registrations` | Implemented as single-page form | Convert to 4-step wizard (`RegistrationStepper`), step-wise validation, Review & Edit, route API errors to step & focus field | `AUTH-UI-03` |
| **C5–C7** | Registration Confirmation + Duplicate/Rate-Limit Errors | `/auth/register-college` (internal state) | `RegistrationSuccessView.tsx`, `RegistrationForm.tsx` | `POST /api/v1/college-registrations` | Implemented (legacy Slate UI) | Semantic tokens, accurate 48-hour verification + restricted onboarding framing, preserve `Retry-After` handling | `AUTH-UI-03` |
| **D1–D6** | Email Verification (Loading, Success, Invalid/Expired, Missing Token, Already Verified, Resend) | `/verify-email` & `/auth/verify-email` | `VerifyEmailPage.tsx`, `VerifyEmailStatusCard.tsx`, `ResendVerificationButton.tsx` | `POST /api/v1/auth/verify-email`, `POST /api/v1/auth/resend-verification` | Implemented (legacy Slate UI) | Semantic tokens + split-screen card; preserve dual-mount & URL token scrubbing; clarify onboarding next steps | `AUTH-UI-03` |
| **E1–E5** | Administrator Invitation (Form, Success, Invalid/Expired/Used/Revoked) | `/auth/accept-invitation?token=...` | **Missing** | `POST /api/v1/auth/accept-invitation` | **Missing in Frontend** (Backend & email link exist) | Add `AcceptInvitationPage`, `authService.acceptInvitation`, route outside `PublicOnlyRoute`; enforce 12–128 char policy; 72h copy | `AUTH-UI-04` |
| **F1** | Email-Change Confirmation Token | `/verify-email-change?token=...` | **Missing** (`authService.verifyEmailChange` exists) | `POST /api/v1/auth/verify-email-change` | **Missing Route/Page** | Add `VerifyEmailChangePage` & route `/verify-email-change` (plus `/auth/verify-email-change` alias) using `AuthStatusCard` | `AUTH-UI-04` |

---

## 4. Approved Design Reference Mapping

- **Shared Desktop Layout:** Branded split-screen layout with a left blue gradient panel (`BrandLogo`, context-specific headline & supporting summary, reusable institutional campus illustration, feature highlights) and a right content panel containing `ThemeSwitcher`, responsive `AuthFormCard` (`12px` radius / `rounded-card`, `bg-surface`, `border-line`), and customer-friendly `AuthFooter`.
- **Shared Responsive Behavior:** Desktop (`lg+`) split-screen; tablet adapted cleanly; mobile (`< lg`) single-column form with compact top brand header (decorative illustration hidden on small screens), zero horizontal overflow, clean vertical scrolling on long wizard/review screens, and accessible touch targets.
- **Design System Reuse:** Reuse `frontend/src/index.css`, `tailwind.config.js`, and `themeStore.ts` (`acadlytic-theme` plain-string `'light' | 'dark' | 'system'`, default `'system'`, pre-render `.dark` script in `index.html`). Do **not** create a second theme store.
- **Brand Consistency:** Reconcile `AuthLayout.tsx` (`GraduationCap` icon in blue rounded square) and `Header.tsx` (`"A"` monogram) via a shared `BrandLogo` component. Exact icon selection (GraduationCap vs `"A"` monogram) is logged in **Section 18 (Open Design Decisions)**.

---

## 5. Visual Reference Discrepancy Register

| Reference Discrepancy | Illustrative Reference Content | Authoritative Repository Reality | Blueprint Resolution |
| :--- | :--- | :--- | :--- |
| Password Complexity | Uppercase, lowercase, digit, special char | `PasswordPolicyValidator.java`: 12–128 chars, common-password denylist, no email substring | Enforce 12–128 chars + email exclusion only; show complexity as non-blocking advisory guidance |
| Reset Token Expiry | 30 minutes | `SecurityProperties.java:113`: `passwordResetExpiryMinutes = 60` (1 hour) | Display **1 hour** |
| Legal / Consent Links | Terms of Service & Privacy Policy links | No approved legal policy pages or consent endpoints exist | Omit dummy legal links and mandatory consent checkboxes |
| University Dropdown | Selectable university master list | `RegisterCollegeRequest.affiliatedUniversityName` is a required free-text string (`max 255`) | Keep text input; defer University Master to Phase 05 |
| Unauthenticated Invitation Resend | "Request New Invitation" public button | Resend (`POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`) is `SUPER_ADMIN`-only | Replace with guidance to contact the Platform / Super Admin |
| Unauthenticated Email Change | Public email-change control on verification error | `POST /api/v1/auth/change-email` requires authenticated session + current password | Do not add unauthenticated email change |
| Illustrative Data | Sample college names, emails, or "SOC2 / HIPAA" claims | No such claims or sample institutions exist | Use neutral institutional copy only |

---

## 6. Shared Public Authentication Architecture

### 6.1 Component Reuse vs. New Components
- **Existing Reusable Components:** `Button.tsx` (already uses semantic tokens), `ThemeSwitcher.tsx` (already integrated with `themeStore.ts`), `PasswordStrengthMeter.tsx` (enhance to use semantic dark-mode tokens), `ResendVerificationButton.tsx` (enhance to semantic tokens).
- **Components Requiring Enhancement:**
  - `Input.tsx`: Migrate hardcoded `bg-white`, `border-slate-300`, `text-slate-900` to semantic tokens (`bg-surface`, `border-line`, `text-content-primary`, `text-content-secondary`, `bg-subtle`).
  - `Alert.tsx`: Migrate hardcoded `bg-*-50` / `border-*-200` to semantic Light/Dark-compatible surface/border/text styles.
  - `AuthLayout.tsx`: Refactor into the responsive split-screen `PublicAuthLayout` (or wrap `AuthBrandPanel`, `AuthFormCard`, `AuthFooter`, `ThemeSwitcher`).
- **New Minimal Shared Components (`AUTH-UI-01`):**
  - `BrandLogo`: Shared brand mark + `"Acadlytic"` wordmark.
  - `AuthBrandPanel`: Left gradient panel with `BrandLogo`, context headline/subtitle (configurable per route), campus illustration asset, and security highlights.
  - `PasswordInput`: Extends `Input` with accessible Show/Hide toggle (`aria-label="Show password"` / `"Hide password"`, `type="button"`).
  - `AuthStatusCard`: Shared status presentation card for loading, success, invalid/expired token, and error states.
  - `RegistrationStepper` & `RegistrationReviewSection` (`AUTH-UI-03`): 4-step progress indicator and grouped review block with Edit actions.

### 6.2 Illustration Asset Strategy
- Store one clean, text-free static SVG/WebP institutional campus illustration locally under `frontend/src/assets/auth-campus-illustration.svg` (or `.webp`), bundled via Vite static import.
- Do **not** use screenshots containing embedded text/forms, do **not** hotlink external URLs, and do **not** add runtime image dependencies. If a custom illustrated asset is preferred over a clean inline/static vector SVG, flag it as a pre-implementation asset prerequisite (Section 18).

---

## 7. Login and Password Recovery Specification (`AUTH-UI-02`)

### 7.1 Login (`/auth/login`)
- **Preserved Behavior:** Single login page for `SUPER_ADMIN` and `COLLEGE_ADMIN`; stateful HTTP-only cookie (`ACADLYTIC_SID`) via `POST /api/v1/auth/login` + `GET /api/v1/auth/me` cache hydration; role-based redirect (`SUPER_ADMIN` -> `/admin/dashboard`, `COLLEGE_ADMIN` -> `/onboarding-status` if restricted or `/college/dashboard` if approved/active, or `fromLocation` if valid).
- **UI & Functional Additions:** `PasswordInput` Show/Hide toggle, `autoComplete="email"` / `"current-password"`, disabled/loading state preventing duplicate submission, `Forgot password?` (`/auth/forgot-password`) and `Register Your Institution` (`/auth/register-college`) links.
- **Preserved Error & Lockout States:** `AUTH_INVALID_CREDENTIALS`, `AUTH_ACCOUNT_LOCKED` (5 failed attempts -> 15-minute lockout in `LoginAttemptService.java`), `COLLEGE_SUSPENDED`, `COLLEGE_INACTIVE`, `REGISTRATION_PERMANENTLY_REJECTED`, `AUTH_ACCOUNT_SUSPENDED`, `AUTH_ACCOUNT_INACTIVE`, `AUTH_ROLE_NOT_SUPPORTED`, `CSRF_TOKEN_INVALID`.

### 7.2 Forgot Password & Check Your Email (`/auth/forgot-password`)
- Fix heading from `"Reset Password"` to `"Forgot Password"`.
- Submit `POST /api/v1/auth/forgot-password` with email; always transition to **Check Your Email** confirmation regardless of whether the email exists (strict non-enumeration).
- Confirmation copy: *"If an eligible account exists for the email address provided, password reset instructions will be sent. Please check your inbox and spam folder within 1 hour."*

### 7.3 Reset Password, Success & Invalid/Expired Token (`/auth/reset-password`)
- Scrub `?token=` from the browser URL into `tokenRef` on mount (`window.history.replaceState`).
- **Fix Password Policy Defect:** Replace the 4-regex requirement in `ResetPasswordPage.tsx` with the exact backend policy (`12–128` characters + confirmation match) and integrate `PasswordStrengthMeter` + dual `PasswordInput` Show/Hide controls.
- **Success State:** Show `Password Reset Successfully` only after `POST /api/v1/auth/reset-password` resolves `200 OK`; clear any uncleaned redirect timer (or rely on explicit `Sign In` button) and note all active sessions were revoked.
- **Invalid/Expired/Missing Token State:** Clear explanation with `Request New Reset Link` (`/auth/forgot-password`) and `Back to Sign In` (`/auth/login`). Do **not** add a new token-validation GET endpoint.

---

## 8. Four-Step Registration Wizard Specification (`AUTH-UI-03`)

Preserve `POST /api/v1/college-registrations` (`RegisterCollegeRequest`, exact 15-field payload via `toRegisterCollegeRequest()`, excluding `confirmPassword`).

| Step | Title | Fields (Exact `RegisterCollegeRequest` Mapping) | Validation Rules |
| :--- | :--- | :--- | :--- |
| **Step 1** | Institution Details | `legalName` (req, <=255), `code` (req, 2–50, `^[A-Za-z0-9_-]+$`, uppercased), `contactPhone` (req, <=50), `affiliatedUniversityName` (req, <=255, text input), `websiteUrl` (opt, <=255, blank -> `null`) | Step-wise `trigger([...step1Fields])` before advancing |
| **Step 2** | Campus Address | `addressLine1` (req, <=255), `addressLine2` (opt, <=255, blank -> `null`), `city` (req, <=100), `state` (req, <=100), `country` (req, <=100, text or compatible select), `postalCode` (req, <=30) | Step-wise `trigger([...step2Fields])`; no India-only rules |
| **Step 3** | Administrator Account | `adminFirstName` (req, <=100), `adminLastName` (req, <=100), `adminEmail` (req, email, <=255, lowercased), `password` (req, 12–128, != email), `confirmPassword` (client match) | Dual `PasswordInput` Show/Hide + `PasswordStrengthMeter` |
| **Step 4** | Review & Submit | Grouped summary of Steps 1–3 with `Edit` button per section; `password` rendered as neutral `"Password configured"` (never reveal value or length) | Optional accuracy confirmation checkbox (initially unchecked if included); no dummy legal links |

- **Wizard Behavior:** In-memory React Hook Form state only (no `localStorage`/`sessionStorage` PII or password persistence; no per-step backend drafts). Back navigation preserves values; prevent skipping invalid steps; re-validate before final submission; prevent duplicate submit (`isSubmitting || isPending`); map backend `VALIDATION_ERROR`, `PASSWORD_POLICY_VIOLATION`, `COLLEGE_CODE_ALREADY_EXISTS`, and `EMAIL_ALREADY_EXISTS` errors back to the owning step, navigate to that step, and focus the first invalid field; preserve `Retry-After` rate-limit handling (`429`).

---

## 9. Registration Confirmation and Email Verification Specification (`AUTH-UI-03`)

- **Registration Confirmation (`RegistrationSuccessView.tsx`):** Shown only after `201 Created` from `POST /api/v1/college-registrations`. Displays submitted `collegeName`, `collegeCode`, `adminEmail`, and `48-hour` verification link notice + inbox/spam guidance. Explicitly frames next steps as: (1) Verify Email -> (2) Sign In -> (3) Complete Institutional Details & Upload Required Documents -> (4) Submit for Super Admin Review. Never implies approval or active academic access.
- **Email Verification (`/verify-email`, `/auth/verify-email`):** Preserve dual-mount outside `PublicOnlyRoute` and `ProtectedRoute`, immediate `?token=` scrubbing, client length check (`20–255`), and single execution of `POST /api/v1/auth/verify-email`. Preserve states: `LOADING`, `SUCCESS`, `ALREADY_VERIFIED`, `INVALID_OR_EXPIRED`, `MISSING_TOKEN`, `ACCOUNT_INACTIVE`, `SERVER_ERROR`.
- **Resend Verification (`ResendVerificationButton.tsx`):** `POST /api/v1/auth/resend-verification` requires an authenticated `COLLEGE_ADMIN` session. When unauthenticated on `/verify-email`, guide user to Sign In to request a fresh verification link from their onboarding banner (no unauthenticated email-lookup resend or token-extraction).

---

## 10. Administrator Invitation Specification (`AUTH-UI-04`)

- **Route & Service Gap Resolution:** Add `/auth/accept-invitation` (outside `PublicOnlyRoute` so an authenticated browser session does not block viewing an invitation link) and `authService.acceptInvitation({ token, password })` calling `POST /api/v1/auth/accept-invitation`.
- **Invitation Acceptance Form:** Scrub `?token=` into memory on mount. Render `PasswordInput` + `Confirm Password` using exact `PasswordPolicyValidator` rules (`12–128` chars) + `PasswordStrengthMeter`. Primary CTA: `"Accept Invitation & Activate Account"`. Do not trust arbitrary college/user query params from the URL.
- **Success State:** Shown only after `200 OK`; provides `Sign In to Acadlytic` button and notes that institutional access remains subject to college operational status.
- **Invalid / Expired / Used / Revoked State:** Explains that the 72-hour single-use invitation link is invalid, expired, revoked, or already used, and instructs the user to contact their **Platform / Super Admin** to issue a new invitation (no unauthenticated invitation resend endpoint).

---

## 11. Additional Existing Token State Inventory (`AUTH-UI-04`)

- **Email-Change Confirmation (`/verify-email-change`):** `EmailTemplateRenderer.java:43` sends `frontendBaseUrl + "/verify-email-change?token=..."` and `authService.ts:88` already implements `verifyEmailChange({ token })` (`POST /api/v1/auth/verify-email-change`, 48-hour TTL). Add route `/verify-email-change` (and `/auth/verify-email-change` alias) outside `PublicOnlyRoute` using `AuthStatusCard` (`LOADING`, `SUCCESS`, `INVALID_OR_EXPIRED`, `MISSING_TOKEN`, `SERVER_ERROR`).

---

## 12. Security and Business Rule Guardrails

- **Session & CSRF:** Stateful HTTP-only `ACADLYTIC_SID` cookie (`SessionCreationPolicy.IF_REQUIRED`, 30m idle / 12h absolute); SPA Double-Submit CSRF (`XSRF-TOKEN` cookie + `X-XSRF-TOKEN` header via `api.ts`).
- **Token Hygiene:** SHA-256 hashed single-use tokens in `auth_tokens`; scrubbed from browser URL immediately on mount; never logged or stored in `localStorage`/`sessionStorage`.
- **Account & Tenant Protections:** 5-attempt / 15-minute lockout (`LoginAttemptService`), non-enumerating forgot-password response, IP/user rate limiters (`429` + `Retry-After`), `CollegeApprovalGuard` for restricted `COLLEGE_ADMIN` onboarding, and suspended/inactive/permanently-rejected access blocks.

---

## 13. Confirmed Functional Defect Register

| ID | Category | Source Evidence | Impact | Proposed Correction | Target Module | Owner Approval Required? |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **DEF-AUTH-01** | Category B (Frontend Defect) | `ResetPasswordPage.tsx:20-33,168` vs `PasswordPolicyValidator.java:18-69` | Rejects valid 12+ char passphrases lacking uppercase/digit/special char | Align `ResetPasswordPage.tsx` Zod schema & helper text to 12–128 chars (`PasswordPolicyValidator`) | `AUTH-UI-02` | No (restores backend contract) |
| **DEF-AUTH-02** | Category B (Frontend Gap/Defect) | `AuthController.java:141`, `EmailTemplateRenderer.java:149` vs `routes/index.tsx` | Invitation email links (`/auth/accept-invitation?token=...`) hit 404 | Add `AcceptInvitationPage`, `authService.acceptInvitation`, and `/auth/accept-invitation` route | `AUTH-UI-04` | No (wires existing Phase 04 API) |
| **DEF-AUTH-03** | Category B (Frontend Gap/Defect) | `AuthController.java:114`, `EmailTemplateRenderer.java:43`, `authService.ts:88` vs `routes/index.tsx` | Email-change links (`/verify-email-change?token=...`) hit 404 | Add `VerifyEmailChangePage` and `/verify-email-change` route | `AUTH-UI-04` | No (wires existing Phase 02 API) |
| **DEF-AUTH-04** | Category B (Frontend Defect) | `ChangePasswordPage.tsx:20-30` vs `PasswordPolicyValidator.java` | Authenticated change-password over-restricts valid passphrases | Align `ChangePasswordPage.tsx` Zod schema (or note for profile/settings alignment) | `AUTH-UI-02` (or Settings) | No |
| **DEF-AUTH-05** | Category A (UI/UX & Theme) | `AuthLayout.tsx:11-53`, `Input.tsx`, `Alert.tsx` | Hardcoded light Slate/Sky styles, no `ThemeSwitcher`, dev CSRF footer copy | Migrate to semantic tokens, add `ThemeSwitcher`, replace dev copy with `"Secure account access"` | `AUTH-UI-01` | No |
| **DEF-AUTH-06** | Category A/B (Copy & Timer) | `ForgotPasswordPage.tsx:50`, `ResetPasswordPage.tsx:100-102` | `"Reset Password"` heading on Forgot Password; uncleaned `setTimeout` redirect | Rename heading to `"Forgot Password"`; clean up or remove auto-redirect timer | `AUTH-UI-02` | No |

*(No Category C backend functional defects were identified in the inspected auth/registration code.)*

---

## 14. Final Module Breakdown

Retain the four-module structure (`AUTH-UI-01` through `AUTH-UI-04`):
1. **`AUTH-UI-01` — Shared Public Authentication Foundation:** `PublicAuthLayout` (split-screen + responsive), `AuthBrandPanel`, `BrandLogo`, campus illustration asset, `AuthFormCard`, `AuthFooter`, `ThemeSwitcher` integration, `PasswordInput`, `AuthStatusCard`, and semantic token migration for `Input.tsx` and `Alert.tsx`.
2. **`AUTH-UI-02` — Login & Password Recovery:** `LoginPage`, `ForgotPasswordPage` (including Check Your Email state), `ResetPasswordPage` (including `DEF-AUTH-01` password policy fix, Success, and Invalid/Expired token states).
3. **`AUTH-UI-03` — Institutional Registration & Email Verification:** 4-step `RegisterCollegePage` / `RegistrationForm` wizard (`RegistrationStepper`, `RegistrationReviewSection`, step validation, API field-error step routing & focus), `RegistrationSuccessView`, `VerifyEmailPage`, `VerifyEmailStatusCard`, `ResendVerificationButton`.
4. **`AUTH-UI-04` — Administrator Invitation, Email-Change Token & Consolidated Verification:** `AcceptInvitationPage` (`/auth/accept-invitation`), `VerifyEmailChangePage` (`/verify-email-change`), `authService.acceptInvitation`, cross-workflow Light/Dark/System & responsive verification, and consolidated corrections.

---

## 15. Dependency Matrix and Implementation Order

```text
AUTH-UI-01 (Shared Public Auth Foundation)
   ├──▶ AUTH-UI-02 (Login & Password Recovery)
   ├──▶ AUTH-UI-03 (4-Step Registration & Email Verification)
   └──▶ AUTH-UI-04 (Invitation Acceptance, Email-Change Token & Consolidated Verification)
          [Depends on AUTH-UI-01, AUTH-UI-02, AUTH-UI-03]
```

Recommended execution order: `AUTH-UI-01` -> `AUTH-UI-02` & `AUTH-UI-03` (sequential or parallel after `AUTH-UI-01`) -> `AUTH-UI-04`.

---

## 16. Focused Automated Verification Strategy

- **Frontend (Vitest + RTL + `tsc -b` + `vite build`):**
  - `AUTH-UI-01`: Split-screen layout rendering, `ThemeSwitcher` (`acadlytic-theme`), `PasswordInput` toggle & aria attributes.
  - `AUTH-UI-02`: Extend `login-errors.test.tsx`, `login-success.test.tsx`, `reset-password-validation.test.tsx`, `auth-form-state-persistence.test.tsx` (12–128 char passphrase acceptance, forgot-password non-enumeration, expired reset token recovery).
  - `AUTH-UI-03`: Extend `register-college.test.tsx` & `email-verification.test.tsx` (4-step navigation, step validation blocking, review Edit buttons, password masking, API error routing to step, final 15-field payload, verification outcomes).
  - `AUTH-UI-04`: Add focused tests for `AcceptInvitationPage` (success, invalid/expired, 12–128 char policy) and `VerifyEmailChangePage`.
- **Backend:** No backend code changes are planned; therefore no repeated full-project backend suite is prescribed. Essential backend guarantees remain covered by existing focused tests (`AuthEndToEndIntegrationTest`, `EmailVerificationIntegrationTest`, `CollegeRegistrationIntegrationTest`, `CollegeAdminSuccessionIntegrationTest`). Existing Phase 04 combined-JVM CSRF caveat (`STANDALONE_VERIFIED — COMBINED_JVM_TEST_ISOLATION_PENDING`) remains deferred to Phase 13.

---

## 17. Manual Acceptance Criteria

1. **Login & Redirection:** Sign in as `SUPER_ADMIN` -> `/admin/dashboard`; `COLLEGE_ADMIN` (restricted) -> `/onboarding-status`; `COLLEGE_ADMIN` (approved/active) -> `/college/dashboard`; invalid credentials, lockout, and suspended college errors display clearly; password Show/Hide works.
2. **Password Recovery:** Forgot Password displays `"Forgot Password"` and non-enumerating Check Your Email guidance (1-hour validity); Reset Password accepts 12+ character passphrases without forcing special characters, shows Reset Successful, and handles invalid/expired tokens with `Request New Reset Link`.
3. **4-Step Registration:** Step-wise validation blocks invalid advance; Back & Review `Edit` preserve values; Review hides password (`"Password configured"`); API duplicate code/email errors route back to the relevant step; confirmation shows 48-hour verification + onboarding next steps.
4. **Email Verification:** `/verify-email?token=...` scrubs URL token, handles success/already-verified/invalid-expired states, and directs user to Sign In.
5. **Administrator Invitation & Email Change:** `/auth/accept-invitation?token=...` activates account with 12+ char password and handles invalid/expired/revoked tokens with Super Admin contact guidance; `/verify-email-change?token=...` confirms or rejects cleanly.
6. **Theme & Responsiveness:** Light, Dark, and System modes (`acadlytic-theme`) render with readable contrast across Desktop, Tablet, and Mobile; keyboard navigation works; zero horizontal scroll; zero fabricated data or dummy links.

---

## 18. Consolidated Open Business or Design Decisions

1. **Brand Logo Unification (`BrandLogo`):** `AuthLayout.tsx` and the auth visual references use `<GraduationCap />`, whereas `Header.tsx` (UI-01) uses an `"A"` monogram. Confirm whether public auth screens should retain `<GraduationCap />` (and optionally align `Header.tsx` later) or standardize both on one mark.
2. **Campus Illustration Asset:** Confirm whether a custom SVG/WebP institutional campus illustration will be supplied before `AUTH-UI-01` implementation or whether `AUTH-UI-01` should include a clean bespoke geometric/vector campus SVG.
3. **Reset Password Success Auto-Redirect:** Confirm removing the 3-second `setTimeout` auto-redirect on `ResetPasswordPage.tsx` in favor of an explicit `"Sign In"` CTA (matching the reference success card).

---

## 19. Scope Exclusions

Explicitly excluded from `AUTH-UI-01`–`AUTH-UI-04`: Phase 05 Academic Structure, University Master, Student Management, Academic modules, Dashboard redesign, Restricted Onboarding / Approval Queue / College Directory / Institutional Profile redesigns, new roles, Social/SSO login, Remember Me, Terms/Privacy legal policies, email template redesign, new DB migrations, and new authentication architecture.

---

## 20. Recommended Implementation Readiness Verdict

**Verdict:** **`READY_FOR_PROJECT_OWNER_APPROVAL`**

All backend contracts and security guardrails are already in place and verified. Subject to project owner approval of this blueprint and the three minor design decisions in Section 18, `AUTH-UI-01` can begin immediately with zero backend or database risk.

`AUTHENTICATION_UI_REFINEMENT_BLUEPRINT_v1.0 — PENDING PROJECT OWNER REVIEW & APPROVAL`
