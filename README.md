# RAZABERRY LIFEOS (Native Android)

Native Kotlin + Jetpack Compose Personal Development Operating System built for Android (`minSdk 24`, `targetSdk 37`, `applicationId = com.aistudio.razaberry.kxmpzq`).

## Key Modules
- **Dashboard (11 Outlets + Top 4 KPIs)**: Live Streak/XP/Rank pills, AI/Premade/Custom template switcher, Friend View toggle, Share modal.
- **Daily Routine & Timeline**: 17 A-to-Z conflict-free schedule blocks protecting college hours and 7.5h sleep, Standard/Minimum/High-Performance modes, non-punitive Skip smart slot rescheduling, 5-step Recovery Protocol, Planned Pause exclusion, and Multi-Week/Month/Quarter Timeline.
- **Study & Academics**: Gemini AI Timetable & Exam Schedule parser (PDF, CSV, JSON, TXT, Image) landing plans on the exact chosen date, Academic 8-Step Protocol, 3m Error Notebook, SM-2 Spaced Reviews (D1->D3->D7->D14->D30), UMPIRE Protocol with 20-minute struggle timer, and 4-Year CSE Roadmap.
- **Fitness Centre**: 5 weekly splits, Beginner A/B bodyweight templates, RPE 7–8 + Week 4 Deload, 12-week Cardio & 8-min Daily Mobility, and 7-Group Exercise Library.
- **Harada Open Window 64 & Resolutions**: Interactive 9x9/8-pillar grid, 30-day check matrix, and Year-Isolated 2027–2030+ SMART Annual Resolutions with AI draft proposals requiring explicit Accept/Edit/Reject.
- **RAZABERRY CONNECT & Community**: Real registered user search, invite codes, Side-by-Side Compare Schedules (User `#F97316` vs Friend `#3B82F6`), Mutual Free Time & mutually-approved Shared Activities, Granular Privacy controls, Live XP Leaderboard, and reactions.
- **Journal, Analytics, AI Mentor & Worksheets**: Private nightly Win/Leak, 5 Character Questions, Ethical Dilemma & Steelman, 90s pause & Tele-MANAS 14416, 12-dimension Analytics with 5 evidence tiers & 60-day Staleness, Grounded AI Mentor, Hypothetical Fintech Calculators, and Worksheets WS 1–24.
- **RAZABERRY HER (Strictly Gender-Gated)**: Mounted only when `gender == Female`, 100% isolated from Connect/Community, with skippable onboarding, Period Calendar separating recorded dates from estimates, confirmation-gated schedule/workout adjustments, and full delete controls.

## Building & Running Locally (Android Studio / CLI)
1. **Debug Keystore**:
   If `${rootDir}/debug.keystore` is not present locally yet, decode the tracked base64 keystore once before running Gradle:
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
   *(AI Studio and Codemagic decode `debug.keystore.base64` automatically via the `android-native-debug` workflow.)*
2. **Firebase Configuration (`app/google-services.json`)**:
   - Package name: `com.aistudio.razaberry.kxmpzq`
   - Ensure `app/google-services.json` includes your Android OAuth client (`SHA-1` & `SHA-256` fingerprints registered in Firebase Console) AND a Web OAuth client (`client_type: 3`) so Google Services generates `R.string.default_web_client_id` for Credential Manager Google Sign-In.
   - Ensure Firestore & App Check (`reCAPTCHA Enterprise` for release, `DebugAppCheckProviderFactory` for debug) are enabled in the Firebase project.
3. **Build & Test**:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
