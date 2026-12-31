# Plumb (Android)

Private-first personal budget and expense tracker built natively with **Kotlin** and **Jetpack Compose**.

> **Sanitized public source export (`v1.0.0-beta.1` / `versionCode = 5`).**
> All API keys, client IDs, `google-services.json`, `.env`, keystores, real ledger data, and private git history are intentionally excluded. Guest/local mode compiles and passes 105 unit and Compose tests with zero cloud credentials. Hardware smoke testing has not yet been completed. No public APK is available yet; the connected build requires backend isolation and device verification.

---

## Features
- **Overview, Activity & Budgets:** Net balance hero, monthly pace & health score, 50/30/20 mix, category limits, savings goals, swipe actions, and spotlight search.
- **Accounts, Splits & Offline UPI QR:** Bank/cash/investment/card/debt tracking, credit utilization, group splits, and local offline UPI QR encoder.
- **On-Device Imports:** Password-protected PDF bank statement parsing (`pdfbox-android`, zeroes password buffers in `finally`), CSV/SMS bulk import, learnable auto-rules, and opt-in device SMS review inbox.
- **Finance-Themed Motion & Feedback (`v4+`):** Lightweight Compose `Canvas` loading illustrations (rupee coin, wallet, cloud sync, receipt, chart) respecting reduced motion and host lifecycle, non-blocking save confirmation burst, optional haptics, and optional short non-musical UI tone (auto-muted in Silent & DND).
- **Month-End Spending Comparison Notification (`v4+`):** Opt-in local-only notification on the 1st morning comparing completed calendar month true expenses (excluding income and transfers) vs. the previous month, with January/year rollover handling, persistent `WorkManager` catch-up (no exact-alarm permission), and lock-screen privacy (`VISIBILITY_PRIVATE`) by default.
- **Optional Cloud Sync:** Firebase Auth/Firestore owner-isolated ledger and optional Supabase encrypted cloud vault sync (`AES-256-GCM` / `PBKDF2WithHmacSHA256`, 150,000 iterations) with hardened exact-code-only `SECURITY DEFINER` RPC share lookups.

---

## Prerequisites
- **JDK:** 17 or 21
- **Android SDK:** `platforms;android-36.1`, `build-tools;36.0.0` (or matching newer build tools)
- **Gradle:** Uses the included wrapper (`./gradlew`, Gradle `9.3.1`, AGP `9.1.1`, Kotlin `2.4.21`)

---

## Quick Start (Local / Offline Mode)

1. Point Gradle at your Android SDK in `local.properties`:
   ```properties
   sdk.dir=/path/to/your/android-sdk
   ```
2. Generate your own local debug keystore (never commit it):
   ```sh
   keytool -genkeypair -v -keystore debug.keystore \
     -storepass android -alias androiddebugkey -keypass android \
     -keyalg RSA -keysize 2048 -validity 10000 \
     -dname "CN=Android Debug,O=Android,C=US"
   ```
3. Run all unit & Compose tests:
   ```sh
   ./gradlew :app:testDebugUnitTest
   ```
4. Build a debug APK:
   ```sh
   ./gradlew :app:assembleDebug
   ```
5. Build a non-debuggable release APK (supply your own signing key via env vars):
   ```sh
   KEYSTORE_PATH=/path/to/upload-key.jks \
   STORE_PASSWORD=*** \
   KEY_ALIAS=upload \
   KEY_PASSWORD=*** \
   ./gradlew :app:assembleRelease
   ```

> **Note:** When `app/google-services.json` is absent, `app/build.gradle.kts` supplies a compile-time placeholder for `R.string.default_web_client_id` so clean checkouts compile and pass tests without secrets. Dropping in your own `app/google-services.json` overrides it cleanly with zero duplicate-resource conflicts.

---

## Optional Backend Configuration (Bring Your Own Firebase & Supabase)

### 1. Supabase (Encrypted Cloud Vault & Share Codes)
1. Create a Supabase project and copy `.env.example` to `.env` (gitignored):
   ```properties
   SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
   SUPABASE_PUBLISHABLE_KEY=YOUR_SUPABASE_PUBLISHABLE_KEY
   ```
   Never use a `service_role` or `sb_secret_*` key in an Android client.
2. Run [`supabase/setup.sql`](supabase/setup.sql) in your Supabase SQL Editor. It creates:
   - `public.plumb_vault` with owner-only RLS (`auth.uid() = user_id`).
   - `public.plumb_shares` with owner-only RLS (**no blanket `SELECT` policy**).
   - `public.get_plumb_share_by_code(p_code text)` — an exact-code-only `SECURITY DEFINER` RPC with explicit `search_path = public, pg_temp`, authenticated-only execution, regex validation (`^[A-Z0-9]{6,12}$`), expiration check (`expires_at > now()`), and minimal returned columns (`code`, `payload`, `expires_at`).
3. Enable **Google** under **Authentication → Providers → Google**, include your Web OAuth Client ID (`default_web_client_id`) in **Client IDs**, and keep nonce checks **enabled** (the app sends a SHA-256 hashed nonce to Google and raw nonce to Supabase).
4. Set `PLUMB_PC_WEB_URL` in `app/src/main/java/com/example/domain/SupabaseSyncClient.kt` to your own web client URL if using PC Web sync.

### 2. Firebase (Google Sign-In & Firestore)
1. Create a Firebase project and register Android package `com.aistudio.fintrack.glcrvx` (or change `applicationId` in `app/build.gradle.kts`).
2. Add your signing certificate's **SHA-1** and **SHA-256** fingerprints in Firebase Console.
3. Download your `google-services.json` to `app/google-services.json` (gitignored; see `app/google-services.json.example` for format).
4. Deploy [`firestore.rules`](firestore.rules) to your Firestore database and update `firestore_database_id` in `app/src/main/res/values/firebase_applet_config.xml` (default `(default)`).
5. Optionally test Firestore rules locally against the Firebase Emulator Suite using `firestore.test.js` (`@firebase/rules-unit-testing`).

---

## Privacy & Permissions
- `INTERNET` / `ACCESS_NETWORK_STATE` — used only for optional Firebase Auth/Firestore and Supabase sync.
- `POST_NOTIFICATIONS` — runtime opt-in (Android 13+) for optional reminders and the month-end spending comparison. Month-end notifications set `VISIBILITY_PRIVATE` with a neutral lock-screen public version (amounts hidden on lock screen by default).
- `READ_SMS` — strictly opt-in when tapping **Scan my messages** inside the SMS Inbox screen; parsed drafts require manual confirmation before entering the ledger.
- `RECEIVE_BOOT_COMPLETED` / `WAKE_LOCK` — added by AndroidX `WorkManager` for persistent reminder scheduling across reboot/Doze. **No exact-alarm permissions** (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`) are requested.
- **Backup exclusions:** `backup_rules.xml` and `data_extraction_rules.xml` exclude `plumb_supabase_sync_v3.xml` (Supabase session tokens) from Android Auto Backup and device-to-device transfer.
- **Release logging:** `FirestoreErrorHandler` omits user email/UID/provider details from `Log.e` when `BuildConfig.DEBUG` is `false`.
- **Debug PDF fixtures:** `app/src/release/java/com/example/pdf/DebugPdfFixtureProvider.kt` is a no-op stub; synthetic test PDFs and sample passwords do not exist in release builds.

---

## Version History
- **`1.0.0-beta.1` (`versionCode = 5`)** — Non-debuggable release candidate: backup token exclusion, release log redaction, What's New v5 entry, and hardened `plumb_shares` exact-code-only `SECURITY DEFINER` RPC (source-side fix; deploy `supabase/setup.sql` before enabling public share codes).
- **`1.0` (`versionCode = 4`)** — Finance-themed loading micro-animations, reduced-motion & lifecycle awareness, save confirmation & optional haptics/non-musical UI tone, extensible What's New modal, and opt-in month-end spending comparison notification.
- **`1.0` (`versionCode = 3`)** — Updated Supabase publishable client key configuration and verified signing continuity.
- **`1.0` (`versionCode = 2`)** — Enabled local `BuildConfig` Supabase sync wiring and Google link button readiness test.
- **`1.0` (`versionCode = 1`)** — Initial native Kotlin Compose Android release.

---

## Known Limitations & Pre-Release Security Notes
- Live deployed Supabase RLS policies and live deployed Firestore rules are **not** verified by this repository alone — run two-account isolation tests against your own staging/production projects before launching publicly.
- The `plumb_shares` fix in `supabase/setup.sql` **must be applied server-side** before public users use share codes; otherwise legacy blanket `SELECT` policies would remain active on an older database.
- `isMinifyEnabled` is currently `false` in `app/build.gradle.kts` (`release`).
- Always use a dedicated private production upload keystore for public store/GitHub Releases distribution (never a default debug keystore).
- See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) for open-source library and font attributions.
