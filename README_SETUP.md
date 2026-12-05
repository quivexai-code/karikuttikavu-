# Thattanpadi Sree Karinkuttikkavu Temple Kuri — Setup & Architecture Guide

## 1. Overview
This is a native Android application built with **Kotlin, Jetpack Compose, Material 3, Firebase Firestore & Google Auth (Credential Manager), Room SQLite Offline Sync, Android Keystore AES-256-GCM encryption, BiometricPrompt, and ZXing QR Receipt Verification** for **Thattanpadi Sree Karinkuttikkavu Temple, Edappal, Malappuram, Kerala**.

---

## 2. Honest Platform & Integration Disclosure
1. **Runtime Stack**: This repository is a native Android Kotlin/Compose project provisioned with Firebase (`ai-studio-android-templeku-...`) and Room SQLite. It does **not** run Expo React Native or produce iOS builds in this Android build environment.
2. **Supabase PostgreSQL Migration Artifact**: Because Firebase Firestore + Google Auth are the active cloud backend in this workspace, the full production PostgreSQL schema, zero-trust Row Level Security (`RLS`) policies, and atomic RPC functions (`claim_admin_invite`, etc.) are provided cleanly in `docs/supabase/001_schema_and_rls.sql` for future migration. No Supabase `service_role` or `sb_secret_...` key is stored anywhere in source code or `.env.example`.
3. **Unsupported External Services**:
   - **Clerk Phone SMS OTP**: Not bundled or enabled on this backend; authentication uses Google Sign-In via Android `CredentialManager` paired with single-use SHA-256 Committee Invite Codes (`adminInvites`) and Biometric/Device Lock (`BiometricPrompt`).
   - **Live Payment Gateway / WhatsApp API**: Payment recording logs verified Counter Cash, UPI UTR, and Bank Transfer entries with screenshot proof attachment via Android Photo Picker; receipt sharing and payment reminders use Android `Intent.ACTION_SEND` so committee staff can send via installed messaging apps without storing gateway credentials.

---

## 3. Bootstrapped Super Admin & Committee Onboarding
- **Initial Super Admin**: Verified Google Sign-In for `quivexai@gmail.com` automatically activates the `super_admin` record in `adminUsers`.
- **Single-Use Committee Invite Flow (Zero Public Privilege Escalation)**:
  1. Public registration (`userProfiles`) is strictly locked by `firestore.rules` to `role == "member"` and `approvalStatus == "pending"`.
  2. To onboard additional Treasurers, Clerks, or Super Admins, open **Settings -> Open No-Code Super Admin Studio -> Roles & Invites -> Issue Invite Code**.
  3. Only the SHA-256 hash of the invite code (`KKT-...`) is written to Firestore `adminInvites`.
  4. The invited officer signs in with Google, clicks **"Have an Invited Committee Setup Code?"** on the Registration or Pending Approval screen, and enters the code. `firestore.rules` validates the invite hash and single-use flag atomically.

---

## 4. Building & Running Tests
- Compile Kotlin & APK: `gradle :app:compileDebugKotlin` (or `compile_applet`)
- Run JVM Unit + Robolectric UI Tests: `gradle :app:testDebugUnitTest`
- Run Firestore Security Rules Emulator Tests:
  ```bash
  NODE_PATH=/usr/local/lib/node_modules FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
