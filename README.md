# RAZABERRY LIFEOS (Native Android)

Native Kotlin + Jetpack Compose Personal Development Operating System built for Android (`minSdk 24`, `compileSdk 37`, `targetSdk 37`, `applicationId = com.aistudio.razaberry.kxmpzq`).

## Key Modules (Phases 1–8)
- **Dashboard & Universal Command Centre**: Live Streak/XP/Rank pills, Priority Panel, 6 independent domain progress indicators, Morning Briefing & Evening Summary, customizable layout switcher, and Friend View toggle.
- **AI My Day & Adaptive Replanner (Phase 8)**: Chronological Day/Week/Month/Academic timelines auto-arranged around locked fixed commitments (classes, exams, confirmed meetings), prep buffers, rest breaks, disruption diff-review replanning, and missed-task recovery.
- **Import & Connect + AI Assistant (Phase 8)**: Multi-format SAF document/PDF/CSV/image/screenshot import, Android Share intake (including WhatsApp share), extracted draft verification with duplicate & uncertainty checks, honest 10-provider status centre (zero fake OAuth links), and a conversational AI Scheduling Assistant with confirmation cards.
- **Tasks & Inbox + Exam Prep Intelligence (Phase 8)**: Dynamic priority scoring (`CRITICAL`–`LOW`) with manual overrides, categorized notification inbox with WorkManager reminders & opt-in Android 13+ `POST_NOTIFICATIONS` permission, 7-day syllabus-based exam revision plans, and opt-in productivity calibration.
- **Daily Routine & Universal Calendar**: 17 conflict-free A-to-Z schedule blocks protecting college hours & sleep, Day/3-Day/Week/Month/Year calendar projections, non-punitive Skip smart slot recovery, and Planned Pause mode.
- **Focus Studio & Knowledge Vault**: Distraction-tracked focus timer with evidence-verified XP only, private Vault folders/notes with AI study/flashcard synthesis, and SM-2 conversion.
- **Study & Academics**: Gemini AI timetable & exam schedule parser, Academic 8-Step Protocol, Error Notebook, SM-2 spaced reviews, UMPIRE struggle timer, and 4-Year CSE Roadmap.
- **Fitness Centre**: 5 weekly splits, bodyweight templates, RPE 7–8 + Deload week, pain/fatigue safety gate, and Exercise Library.
- **Harada Open Window 64, Resolutions & Life Map**: 9x9/8-pillar grid, 30-day check matrix, Year-isolated SMART resolutions with explicit Accept/Reject AI drafts, and Vision-to-Action Life Map.
- **Personal Finance & Automation Lab**: Private `REAL_LOG` ledger strictly isolated from Educational Sandbox, monthly budgets, savings goals, SAF receipt picker, and loop-guarded `IF → CONDITION → THEN` rule builder with undo history.
- **Digital Wellbeing & Security Centre**: Opt-in read-only `UsageStatsManager` tracking (manual fallback), per-account lock preference flags, device sessions, AI memory least-privilege controls, encrypted local backup snapshots + JSON/CSV/PDF SAF exports, and **Live QA & Integrity Diagnostics** (`QaAuditEngine`).
- **RAZABERRY CONNECT, Community & Groups**: Real user search, invite codes, side-by-side schedule compare, private study groups with isolated drafts, blocking/unblocking, moderation reporting, and live leaderboard.
- **RAZABERRY HER (Strictly Gender-Gated)**: Mounted only when `gender == FEMALE`, 100% isolated in owner-only `her_data`.

## Ready-to-Upload Android APK Builder Files Included
- `gradlew`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/libs.versions.toml`
- `app/google-services.json` (configured for `com.aistudio.razaberry.kxmpzq`) & `app/src/main/res/values/firebase_applet_config.xml`
- `debug.keystore.base64` (decoded automatically by CI workflows or once locally)
- `app/proguard-rules.pro` (complete keep rules for Firestore models, Room, Firebase, and Credential Manager)
- `app/src/main/res/xml/data_extraction_rules.xml` & `app/src/main/res/xml/backup_rules.xml` (excludes Keystore-encrypted DB, security prefs, and local snapshot cache from Auto Backup)
- `codemagic.yaml` (`android-native-debug` + `android-native-release` workflows)
- `.github/workflows/android-apk.yml` (GitHub Actions workflow building & uploading `app-debug.apk`)

## Building an APK Locally or on a CI Builder
1. **Debug Keystore (local CLI only — CI decodes automatically)**:
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
2. **Debug APK + Unit Tests**:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
3. **Signed Release APK / AAB (optional)**:
   Provide `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` (key alias `upload`) as builder secret environment variables, then run `./gradlew :app:assembleRelease :app:bundleRelease` (or trigger `android-native-release` in Codemagic).
4. **Firebase Console & App Check Setup (Required for GitHub / Android Studio Builds)**:
   - If you build with a different keystore than `debug.keystore.base64`, register that keystore's **SHA-1** fingerprint under `com.aistudio.razaberry.kxmpzq` in Firebase Console and replace `app/google-services.json`.
   - **Debug builds (`BuildConfig.DEBUG == true`)**: `configureAppCheck(this, intent)` installs `DebugAppCheckProviderFactory` (App Check is never disabled). When launched outside Google AI Studio without a `FIREBASE_APPCHECK_DEBUG_TOKEN` intent extra, Firebase prints a per-device debug secret to local Logcat. Register that secret in **Firebase Console → App Check → Apps → `com.aistudio.razaberry.kxmpzq` → Manage debug tokens** (or pass it via `adb shell am start -e FIREBASE_APPCHECK_DEBUG_TOKEN <your_token>`). Never commit debug tokens or API keys to GitHub.
   - **Release builds (`BuildConfig.DEBUG == false`)**: `configureAppCheck(this, intent)` installs `RecaptchaAppCheckProviderFactory` using `recaptcha_site_key` from `app/src/main/res/values/firebase_applet_config.xml`. Ensure the release key matches your Firebase Android app and reCAPTCHA Enterprise Android configuration.
   - **Testing File Upload & AI Timetable Analysis**: Open **Study → Timetable & Exams** (or **Import & Connect → Upload Timetable & Exam Docs**), pick a PDF/CSV/TXT/image (max 12 MB) or paste schedule text, confirm no App Check error appears in the snackbar/Logcat tag `AppCheckInit`, review extracted drafts, and tap **Confirm & Inject**.

## Live Connectors & External Apps
- **Instant Zero-OAuth Live Sync (Works Immediately)**:
  - **All Universities, Canvas LMS, Moodle, Blackboard, Google Calendar, Outlook & Apple Calendar**: Paste any `https://` or `webcal://` `.ics` subscription feed URL inside **Import & Connect → Live University & Calendar Sync (.ics)** to fetch and parse real RFC 5545 events directly over HTTPS.
  - **WhatsApp (Authorized Share Sheet)**: Share any message **text OR screenshot** directly from WhatsApp into Razaberry (encryption is never bypassed; zero broad storage permissions used).
  - **Calendar `.ics` File Share**: Share any `.ics` invite directly into Razaberry or pick it with the system file picker.
- **Optional OAuth 2.0 PKCE Live APIs** (configured in `.env` / AI Studio Secrets Panel — **never** hardcoded or entered by end users):
  - `MICROSOFT_CLIENT_ID=` (Microsoft Outlook Mail/Calendar + Microsoft Teams Online Meetings via Microsoft Graph)
  - `GOOGLE_OAUTH_CLIENT_ID=` (Google Calendar, Google Classroom & Gmail read-only)
  - `ZOOM_CLIENT_ID=` (Zoom upcoming meetings)
  - `NOTION_CLIENT_ID=` (Notion OAuth launch; public PKCE may require a confidential server-side token exchange)
  - Register redirect URI `razaberry://oauth/callback` in each provider console.
  - No `GEMINI_API_KEY` is needed (Firebase AI Logic uses App Check attestation).
  - **Security note**: Never commit private client secrets or server API keys into `.env` or client APKs — keep only public OAuth PKCE Client IDs in `.env`.

