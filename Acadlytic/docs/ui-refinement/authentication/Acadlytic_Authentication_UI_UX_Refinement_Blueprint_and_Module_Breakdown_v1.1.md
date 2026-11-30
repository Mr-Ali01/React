# Acadlytic — Authentication & Institutional Registration UI/UX Refinement Blueprint & Module Breakdown v1.1

**Project:** Acadlytic — Academic Intelligence Platform  
**Milestone:** Authentication & Institutional Registration UI/UX Refinement  
**Document Version:** v1.1 (Final Consolidated Revision)  
**Baseline:** `docs/ui-refinement/authentication/Acadlytic_Authentication_UI_UX_Refinement_Blueprint_and_Module_Breakdown_v1.0.md`  
**Date:** 2026-11-30  
**Authorization:** `PLANNING ONLY`  
**Status:** `AUTHENTICATION_UI_REFINEMENT_BLUEPRINT_v1.1 — READY FOR PROJECT OWNER REVIEW & APPROVAL`  

---

## 1. Revision History & Executive Summary

| Version | Date | Summary of Changes |
| :--- | :--- | :--- |
| **v1.0** | 2026-11-30 | Initial non-mutating repository inspection, screen/API inventory, confirmed defect register, and 4-module breakdown. |
| **v1.1** | 2026-11-30 | Incorporated Project Owner design decisions (`BrandLogo` GraduationCap, local WebP campus illustration prerequisite, explicit Sign In on reset success), 14 mandatory technical corrections (including `DEF-AUTH-04` assigned to `AUTH-UI-02`, exact password policy & denylist boundaries, StrictMode token handling, session/auth-store sync for email change & invitation acceptance, authenticated-page regressions), and full visual inspection of all 15 attached reference images. |

This blueprint governs the UI/UX refinement and targeted frontend defect remediation for Acadlytic's authentication, password recovery, four-step institutional registration, email verification, administrator invitation acceptance, and email-change confirmation workflows. Existing backend API contracts, security controls, and database schemas remain unchanged. *(Note: Backend contracts and token lifetimes documented here are derived from source inspection and existing focused integration tests; they are not claimed as newly executed end-to-end tests in this planning revision.)*

---

## 2. Resolved Project Owner Design Decisions

1. **Brand Logo (`BrandLogo`):** Standardize on the **`GraduationCap`** brand mark inside the approved primary blue rounded-square container (`bg-btn-primary text-white`). Extract one reusable `BrandLogo` component and reuse it across all public authentication pages and the existing dashboard `Header.tsx` (replacing the `"A"` monogram without redesigning the dashboard layout).
2. **Campus Illustration Asset:** Use a separately supplied, clean, text-free institutional campus illustration stored as a local WebP asset (e.g., `frontend/src/assets/auth-campus-illustration.webp`). **Recorded as a mandatory `AUTH-UI-01` implementation prerequisite** (if unavailable at `AUTH-UI-01` start, implementation must pause or request the asset rather than embedding screenshots or hotlinking external URLs).
3. **Password Reset Success Action:** Remove the 3-second `setTimeout` automatic redirect in `ResetPasswordPage.tsx` and provide an explicit **`Sign In to Acadlytic`** action button.

---

## 3. Visual Reference Inspection & Discrepancy Register (15 Attached Images)

### 3.1 Inspected Visual Design Family
Inspection of all 15 attached reference images confirms a unified institutional B2B SaaS split-screen design family:
- **Left Branded Panel (Desktop `lg+`):** Deep blue gradient panel with white rounded-square `GraduationCap` + `"Acadlytic"` / `"ACADEMIC INTELLIGENCE PLATFORM"`, context-specific white headline & subtitle, 3 translucent icon-box feature highlights, and the monochrome blue-tinted neoclassical campus building illustration anchored at the bottom.
- **Right Content Area:** Top-right segmented `Light | Dark | System` pill (`ThemeSwitcher`), centered `AuthFormCard` (`12px` / `rounded-card`, `bg-surface`, `border-line`, subtle elevation), leading icons inside inputs (`Mail`, `Lock`, `Building2`, `Link`, `User`, `MapPin`, `Globe`), trailing Show/Hide `Eye` toggle on password fields, and bottom `AuthFooter` (`ShieldCheck` + `"Secure account access"` | `© 2026 Acadlytic. All rights reserved.`).
- **Responsive Behavior:** On `< lg` viewports, the decorative left panel collapses/hides (retaining compact `BrandLogo` inside the card header), forms stack to single-column with full-width touch targets, and long wizard/review cards scroll cleanly without horizontal overflow.

### 3.2 Visual Reference Discrepancy Register (Business Rules Override Images)

| Attached Reference Screen | Illustrative Discrepancy Observed | Authoritative Repository Rule (`Source`) | Required Blueprint Correction |
| :--- | :--- | :--- | :--- |
| **All Auth Screens** | Login & Registration Step 1 show `Light \| Dark` only | `themeStore.ts` supports `'light' \| 'dark' \| 'system'` (`acadlytic-theme`) | Render the 3-option `Light \| Dark \| System` `ThemeSwitcher` consistently on all public auth screens |
| **Login** | Footer reads `"Stateful HTTP-only session cookies with CSRF defense"` | Customer-facing copy rule | Replace with `"Secure account access"` across all screens |
| **Forgot Password / Check Your Email** | States `"reset link will expire in 30 minutes"` | `SecurityProperties.java:113`: `passwordResetExpiryMinutes = 60` | Display **1 hour (`60 minutes`)**; `"Resend Reset Link"` triggers explicit recovery request only within rate limits |
| **Set a New Password** | Shows `12 to 128 characters` + common/breached password check | `PasswordPolicyValidator.java:36-69` also rejects passwords containing the user's email | Include `Must not contain your email address` where applicable; clarify denylist is server-enforced |
| **Registration Step 2** | `Country` rendered as `"Select country"` dropdown | `RegisterCollegeRequest.country`: `@NotBlank @Size(max=100)` string | Keep compatible with string contract (text input or country selector submitting country name string) |
| **Registration Step 3** | Lists blocking `"uppercase"`, `"lowercase"`, `"number"` rules | `PasswordPolicyValidator.java`: 12–128 chars, denylist, email-substring exclusion only | Enforce **only** `12–128` chars + email-substring exclusion; render composition indicators in `PasswordStrengthMeter` as **advisory only** |
| **Registration Step 4 (Review)** | (a) Password shown as `•••••••••••`; (b) Mandatory `"Terms of Service and Privacy Policy"` checkbox | No approved legal policies; password length must never be exposed | (a) Display neutral `"Password configured"`; (b) **Omit** dummy legal links and mandatory consent/accuracy checkbox |
| **Registration Submitted / Verify Your Email** | Mentions `"24 hours"`, `"no-reply@acadlytic.com"`, `"Change email address"` link, `"under verification"`, `"Access Your Dashboard After Approval"` | `SecurityProperties.java:115`: **48 hours**; `change-email` is authenticated-only; registration precedes onboarding & submission | State **48 hours**; omit hardcoded sender email and unauthenticated email-change link; clarify resend requires authenticated `COLLEGE_ADMIN` session or guide to Sign In; distinguish registration from application submission & approval |
| **Email Verified Successfully** | One variant states `"registration is now complete for review"` + `"Go to Onboarding Dashboard"` | Phase 03 lifecycle requires Sign In -> Onboarding Details -> Document Upload -> Submit | Use the second reference variant (`1. Sign in`, `2. Complete institutional onboarding details`, `3. Upload required documents`, `4. Submit for review`) with `"Sign In to Acadlytic"` |
| **Invitation Expired / Invalid** | Shows `"Request New Invitation"` primary button | Resend (`POST /api/v1/super-admin/colleges/{id}/admin/resend-invitation`) is `SUPER_ADMIN`-only | Replace button with guidance to contact the **Super Admin** + `"Back to Sign In"` (preserve **72-hour** validity copy) |

---

## 4. Shared Public Authentication Architecture (`AUTH-UI-01`)

- **Shared Components:**
  - `BrandLogo`: Standardized `GraduationCap` in `bg-btn-primary text-white` rounded-square + `"Acadlytic"` wordmark (reused in `AuthLayout` / `AuthBrandPanel` and dashboard `Header.tsx`).
  - `PublicAuthLayout` (refactored `AuthLayout.tsx`), `AuthBrandPanel` (with context-specific copy + local WebP campus illustration), `AuthFormCard` (`rounded-card`, `bg-surface`, `border-line`), `AuthFooter` (`"Secure account access"`), and existing `ThemeSwitcher` (`acadlytic-theme`).
  - `PasswordInput`: Extends `Input` with accessible Show/Hide toggle (`type="button"`, `aria-label`, trailing `Eye`/`EyeOff`).
  - `AuthStatusCard`: Unified status card for loading, success, invalid/expired/used, missing-token, rate-limit, and server/network error states.
- **UI Primitive Token Migration:** Update `Input.tsx` and `Alert.tsx` to native semantic tokens (`bg-surface`, `bg-subtle`, `border-line`, `text-content-primary`, `text-content-secondary`, semantic `success`/`warning`/`error`/`info` surfaces) so both public auth pages and authenticated pages render cleanly in Light, Dark, and System modes.

---

## 5. Precise Password Policy & Token Lifecycle Specifications

### 5.1 Authoritative Password Policy (`PasswordPolicyValidator.java`)
- **Length:** `12` to `128` characters (non-blank).
- **Email-Substring Exclusion:** Normalized password (`trim().toLowerCase()`) must not equal or contain the normalized email address (`normalized.equals(normalizedEmail) || normalized.contains(normalizedEmail)`). *(Distinct from mere inequality.)*
- **Common/Breached Password Denylist:** Backend `PasswordPolicyValidator` checks `security/common-passwords.txt` and returns `400 PASSWORD_POLICY_VIOLATION`. Frontend **must not** claim to reproduce the backend denylist check client-side; it surfaces `PASSWORD_POLICY_VIOLATION` messages returned by the backend.
- **Advisory Meter (`PasswordStrengthMeter`):** Strictly advisory complexity feedback; never blocks valid 12–128 character passphrases.
- **Confirmation Matching:** Client-side `confirmPassword === password` on Reset Password, Registration Step 3, Change Password, and Accept Invitation.

### 5.2 Authoritative Token Lifetimes (`SecurityProperties.java`) & Client Hygiene
| Token Flow | Backend Endpoint | Configured Lifetime | Client Hygiene & StrictMode Safety |
| :--- | :--- | :--- | :--- |
| Password Reset | `POST /api/v1/auth/reset-password` | **60 minutes** | Read `?token=` once into `useRef`; scrub URL via `replaceState`; no `localStorage`/`sessionStorage`; handle `INVALID_OR_EXPIRED_TOKEN`, `PASSWORD_POLICY_VIOLATION`, server/network errors |
| Email Verification | `POST /api/v1/auth/verify-email` | **48 hours** | Guard single execution under React StrictMode (`hasExecutedRef`); scrub `token` param; handle `MISSING_TOKEN`, `INVALID_OR_EXPIRED_TOKEN`, `EMAIL_ALREADY_VERIFIED`, `AUTH_ACCOUNT_INACTIVE`, `CSRF_TOKEN_INVALID`, `SERVER_ERROR` / network failure |
| Admin Invitation | `POST /api/v1/auth/accept-invitation` | **72 hours** | Read `?token=` once into `useRef`; scrub URL; handle `MISSING_TOKEN`, `INVALID_OR_EXPIRED_TOKEN`, `PASSWORD_POLICY_VIOLATION`, `ROLE_INCOMPATIBLE`, server/network errors |
| Email-Change Confirm | `POST /api/v1/auth/verify-email-change` | **48 hours** | Guard single execution under StrictMode (`hasExecutedRef`); scrub `token` param; handle `MISSING_TOKEN`, `INVALID_OR_EXPIRED_TOKEN`, `EMAIL_ALREADY_EXISTS` (`409`), server/network errors |

---

## 6. Screen-Specific & Session Interaction Specifications

- **Login (`AUTH-UI-02`):** Single login page (`/auth/login`) for `SUPER_ADMIN` and `COLLEGE_ADMIN`; `PasswordInput`, `autoComplete`, duplicate-submit prevention, preserved role/restricted redirection and error mappings.
- **Forgot Password (`AUTH-UI-02`):** Heading `"Forgot Password"`. Transition to **Check Your Email** confirmation *only* after `POST /api/v1/auth/forgot-password` resolves with a successful generic backend response (`200 OK`). Rate-limit (`429`), network, and `5xx` server errors must surface clear, non-enumerating retry/error alerts rather than falsely claiming instructions were sent.
- **Reset Password & Change Password (`AUTH-UI-02`):** Align both `ResetPasswordPage.tsx` and `ChangePasswordPage.tsx` Zod schemas to the exact `12–128` char policy (`DEF-AUTH-01`, `DEF-AUTH-04`). Remove auto-redirect timer on Reset Password success; render explicit `Sign In to Acadlytic` button.
- **4-Step Registration & Email Verification (`AUTH-UI-03`):** Convert `RegistrationForm.tsx` into a 4-step wizard (`Institution Details` -> `Campus Address` -> `Administrator Account` -> `Review & Submit`) keeping in-memory form state only, step-wise `trigger()` validation, `Edit` buttons per review section, neutral `"Password configured"` display, API error step routing & field focus, and `201 Created` confirmation. Keep `ResendVerificationButton` strictly for authenticated eligible `COLLEGE_ADMIN` sessions; unauthenticated users on confirmation/error views are guided to Sign In.
- **Administrator Invitation & Email-Change Confirmation (`AUTH-UI-04`):**
  - Mount `/auth/accept-invitation` and `/verify-email-change` (plus `/auth/verify-email-change`) **outside `PublicOnlyRoute`** so an active browser session does not block viewing token links, while **never** silently replacing an unrelated current user's session or trusting URL-supplied college/user identity.
  - **Invitation Acceptance (`AuthService.java:798`):** Does not create a session; on `200 OK`, show `Invitation Accepted Successfully` with `Sign In to Acadlytic` (noting college operational status rules still apply).
  - **Email-Change Confirmation (`AuthService.java:509-552`):** Backend revokes all other sessions and rotates the current session *if* the caller is logged in as the same user (`currentPrincipal.getUserId().equals(user.getId())`); otherwise it revokes all sessions of the target user. On `200 OK`: if `isAuthenticated` in `authStore`, invalidate `queryKeys.auth.currentUser()` (so `authStore` / `Header` / `AccountDropdown` either sync to the new email if same user, or clear auth if the unrelated/target session was invalidated); if unauthenticated, display `Sign In to Acadlytic`.

---

## 7. Corrected Functional Defect Register

| ID | Category | Source Evidence | Proposed Correction | Target Module |
| :--- | :--- | :--- | :--- | :--- |
| **DEF-AUTH-01** | Category B (Frontend Defect) | `ResetPasswordPage.tsx:20-33,168` vs `PasswordPolicyValidator.java` | Remove blocking uppercase/lowercase/digit/special regexes; enforce 12–128 chars + confirmation match | `AUTH-UI-02` |
| **DEF-AUTH-02** | Category B (Frontend Gap) | `AuthController.java:141`, `EmailTemplateRenderer.java:149` vs `routes/index.tsx` | Add `AcceptInvitationPage`, `authService.acceptInvitation`, and `/auth/accept-invitation` route | `AUTH-UI-04` |
| **DEF-AUTH-03** | Category B (Frontend Gap) | `AuthController.java:114`, `EmailTemplateRenderer.java:43`, `authService.ts:88` vs `routes/index.tsx` | Add `VerifyEmailChangePage` and `/verify-email-change` (+ `/auth/verify-email-change`) route | `AUTH-UI-04` |
| **DEF-AUTH-04** | Category B (Frontend Defect) | `ChangePasswordPage.tsx:20-30` vs `PasswordPolicyValidator.java` | Align `ChangePasswordPage.tsx` Zod schema to 12–128 chars (keep full settings redesign out of scope) | `AUTH-UI-02` |
| **DEF-AUTH-05** | Category A (UI/UX & Theme) | `AuthLayout.tsx:11-53`, `Input.tsx`, `Alert.tsx`, `Header.tsx` | Semantic token migration, `ThemeSwitcher`, unified `BrandLogo`, replace dev CSRF footer copy | `AUTH-UI-01` |
| **DEF-AUTH-06** | Category A/B (Copy & Timer) | `ForgotPasswordPage.tsx:50`, `ResetPasswordPage.tsx:100-102` | Rename heading to `"Forgot Password"`; remove auto-redirect timer; gate Check Your Email on `200 OK` | `AUTH-UI-02` |

---

## 8. Final Module Breakdown & Implementation Order

| Module | Name | Scope Summary | Dependencies |
| :--- | :--- | :--- | :--- |
| **`AUTH-UI-01`** | Shared Public Authentication Foundation | `PublicAuthLayout`, `AuthBrandPanel`, `BrandLogo` (reused in `Header.tsx`), local WebP campus illustration, `AuthFormCard`, `AuthFooter`, `ThemeSwitcher`, `PasswordInput`, `AuthStatusCard`, semantic token migration for `Input.tsx` & `Alert.tsx` | Campus WebP asset prerequisite |
| **`AUTH-UI-02`** | Login, Password Recovery & Password Policy Alignment | `LoginPage`, `ForgotPasswordPage` (rate-limit/error-safe confirmation), `ResetPasswordPage` (`DEF-AUTH-01`, explicit Sign In, invalid/expired recovery), `ChangePasswordPage` policy alignment (`DEF-AUTH-04`) | `AUTH-UI-01` |
| **`AUTH-UI-03`** | Institutional Registration & Email Verification | 4-step `RegisterCollegePage` / `RegistrationForm` wizard (`RegistrationStepper`, `RegistrationReviewSection`, step validation, API error step routing & focus), `RegistrationSuccessView` (48h), `VerifyEmailPage`, `VerifyEmailStatusCard`, `ResendVerificationButton` | `AUTH-UI-01` |
| **`AUTH-UI-04`** | Administrator Invitation, Email-Change Confirmation & Consolidated Verification | `AcceptInvitationPage` (`/auth/accept-invitation`, 72h), `VerifyEmailChangePage` (`/verify-email-change`, 48h, authStore sync), `authService.acceptInvitation`, cross-workflow theme/responsive & security regression verification | `AUTH-UI-01`, `AUTH-UI-02`, `AUTH-UI-03` |

---

## 9. Focused Verification Strategy, Acceptance Criteria & Remaining Blockers

- **Focused Frontend Verification (Vitest + RTL + `tsc -b` + `vite build`):**
  - Cover all public auth flows (`ui-foundation.test.tsx`, `login-errors.test.tsx`, `login-success.test.tsx`, `reset-password-validation.test.tsx`, `auth-form-state-persistence.test.tsx`, `register-college.test.tsx`, `email-verification.test.tsx`, plus new focused tests for `AcceptInvitationPage`, `VerifyEmailChangePage`, and `ChangePasswordPage` policy alignment).
  - **Essential Authenticated-Page Regressions:** Because `AUTH-UI-01` modifies shared `Input.tsx`, `Alert.tsx`, and `BrandLogo` (reused in `Header.tsx`), run `ui-foundation.test.tsx`, `super-admin-dashboard.test.tsx`, `college-dashboard.test.tsx`, `super-admin-colleges.test.tsx`, `super-admin-profile.test.tsx`, `college-profile.test.tsx`, and `college-account-profile.test.tsx` to verify zero visual/functional regressions on authenticated pages.
- **Backend Verification:** No backend edits are planned; existing focused integration suites (`AuthEndToEndIntegrationTest`, `EmailVerificationIntegrationTest`, `CollegeRegistrationIntegrationTest`, `CollegeAdminSuccessionIntegrationTest`) remain authoritative. Existing Phase 04 combined-JVM CSRF caveat (`STANDALONE_VERIFIED — COMBINED_JVM_TEST_ISOLATION_PENDING`) remains deferred to Phase 13.
- **Manual Acceptance Criteria:** Login & role redirection, Forgot Password non-enumeration & error handling, Reset/Change Password 12–128 char passphrase acceptance & explicit Sign In, 4-step Registration validation/Back/Edit/error-routing/confirmation, Email Verification StrictMode & states, Invitation Acceptance (72h) & Email-Change Confirmation (48h) session-safe behavior, and Light/Dark/System responsiveness across Desktop/Tablet/Mobile.
- **Remaining Material Blocker / Prerequisite:**
  - **Campus Illustration WebP Asset:** Clean, text-free institutional campus WebP illustration must be supplied/confirmed prior to `AUTH-UI-01` implementation.
- **Scope Exclusions:** Phase 05 Academic Structure, University Master, Student Management, Academic modules, Dashboard redesign, Restricted Onboarding / Approval Queue / College Directory / Institutional Profile / Settings redesigns, new roles, Social/SSO login, Remember Me, Terms/Privacy legal policies, email template redesign, new DB migrations, and new authentication architecture.

`AUTHENTICATION_UI_REFINEMENT_BLUEPRINT_v1.1 — READY FOR PROJECT OWNER REVIEW & APPROVAL`
