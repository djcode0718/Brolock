# Implementation & Verification Checklist — TableGuard

## Phase 0: Project Setup & Configuration
- [x] Initialize Kotlin + Jetpack Compose Android project (`minSdk = 29`, `targetSdk = 34`, `compileSdk = 34`).
- [x] Add dependencies: Compose BOM, Material 3, Room (`ksp`), Preferences DataStore, Coroutines. (Verify `INTERNET` permission is **not** added).
- [x] Configure `AndroidManifest.xml` with all required permissions, `GuardAccessibilityService` metadata XML, `GuardDeviceAdminReceiver` policy XML, `GuardForegroundService`, `BootReceiver`, and `LockOverlayActivity` (`launchMode="singleInstance"`, `excludeFromRecents="true"`).
- [x] Configure R8/ProGuard shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) in `build.gradle.kts` to keep release APK under 8 MB.

## Phase 1: Data Layer & Security
- [x] Implement `SecurityHasher.kt` (PBKDF2WithHmacSHA256 + 16-byte salt + constant-time verify).
- [x] Implement `AdminSettingsStore.kt` with Preferences DataStore (default: Manual Table 3, Time Limit OFF, Unblock Duration Unlimited, Settings Guard ON).
- [x] Implement Room entities (`BlockedAppEntity`, `ScheduleSlotEntity`, `UnlockSessionEntity`), DAOs, and `AppDatabase`.
- [x] Implement `ScheduleEvaluator.kt` with unit tests covering day bitmasks, boundary minutes (`startMin <= now < endMin`), and disabled slots.
- [x] Implement `GuardRepository.kt` exposing reactive `StateFlow`s for both UI and background service.

## Phase 2: Blocking Engine & Tamper Guard
- [x] Implement `GuardForegroundService.kt` with `IMPORTANCE_MIN` silent notification channel.
- [x] Implement `BootReceiver.kt` to restart foreground service on reboot.
- [x] Implement `GuardAccessibilityService.kt`:
  - [x] Maintain in-memory cache of blocked packages and active slots.
  - [x] Detect blocked foreground apps and launch `LockOverlayActivity` in <200ms.
  - [x] Respect active `UnlockSessionEntity` records (unlimited for slot vs. timed cap).
  - [x] Implement Settings/App Info tamper detection with 2-minute Brother Pass grace window.
- [x] Implement `GuardDeviceAdminReceiver.kt` for uninstall protection.

## Phase 3: Fill-in-the-Blanks & Offline STT Engine
- [x] Implement `SpeechNumberParser.kt` with homophone mapping (`to/too→2`, `for→4`, `ate→8`, etc.) and word-to-number conversion (`1..90`).
- [x] Write unit tests for `SpeechNumberParser` covering messy STT outputs (`"twenty one"`, `"for"`, `"ate"`, `"72"`).
- [x] Implement `TableChallengeEngine.kt`:
  - [x] 10-row state progression (`×1` to `×10`).
  - [x] Retry-missed-rows loop (only re-highlights `INCORRECT` rows after row 10 until all 10 are `CORRECT`).
  - [x] Multi-table queue builder (Manual selection and Random without replacement from `3..9`).
- [x] Write unit tests for `TableChallengeEngine` (perfect run, 2 missed rows retry pass, multi-table queue completion).
- [x] Implement `ChallengeViewModel.kt`:
  - [x] Integrate native `SpeechRecognizer` with `EXTRA_PREFER_OFFLINE = true` and `EXTRA_PARTIAL_RESULTS = true`.
  - [x] Implement fast-path immediate commit on exact match + 450ms debounce for non-matching partials.
  - [x] Auto-restart recognizer seamlessly on `onResults` and recoverable `onError` codes.
  - [x] Add 250ms post-advance cooldown to prevent stale utterance bleed into the next row.
  - [x] Wire optional per-table countdown timer (resets current table on timeout).

## Phase 4: True-Black UI & Tablet Layout
- [x] Implement `Color.kt`, `Type.kt` (with `tnum`), and `Theme.kt` strictly enforcing true black (`#000000`) and zero shadows/blurs.
- [x] Build First-Time Setup screen (create initial Brother Pass + guided permission checklist).
- [x] Build `HomeScreen.kt`:
  - [x] Top bar with live status dot and **Brother Only** button.
  - [x] Apps tab with search, cached icons, and active-slot edit lock (removing app during active slot triggers Brother Pass).
  - [x] Schedules tab with add/edit dialog, day pills, and active-slot edit lock (disabling/editing/deleting active slot triggers Brother Pass).
- [x] Build `BrotherOnlyScreen.kt` (Manual/Random tables, Time Limit toggle + presets, Unblock Duration presets, Tamper toggles, Change Brother Pass).
- [x] Build `LockOverlayActivity.kt` & `TableGridView.kt`:
  - [x] 1-column layout in portrait, auto 2-column × 5-row layout in compact landscape (no scrolling).
  - [x] Clear row states (`ACTIVE` white border, `PENDING` dimmed, `CORRECT` green, `INCORRECT` red).
  - [x] Retry banner when looping missed rows.
  - [x] **Brother Pass** bypass button + `TAMPER_GUARD` mode for Settings interception.
  - [x] Back-press interception so overlay cannot be dismissed into the blocked app.

## Phase 5: Realme Pad Sideloading & Device QA
- [ ] Build signed release APK (`./gradlew assembleRelease`) and verify APK size is under 8 MB.
- [ ] Transfer APK to Realme Pad and install (enable *Install unknown apps* for Files/Browser).
- [ ] **One-Time Realme Pad Configuration:**
  - [ ] Download offline English voice pack: *Settings → System → Languages & input → On-device speech recognition → English (India / US)*.
  - [ ] Enable **TableGuard** in *Settings → Accessibility*.
  - [ ] Grant *Display over other apps* permission.
  - [ ] Set Battery usage to *Allow background activity* / *Unrestricted* and enable *Auto-launch* in Realme App Management.
  - [ ] Lock TableGuard in Recents screen (tap 3 dots on app card in Recents → Lock) for extra Realme UI persistence.
  - [ ] Enable Device Admin in Brother Only Page (optional).
- [ ] **End-to-End Verification on Device:**
  - [ ] Turn Wi-Fi OFF and verify offline STT recognizes numbers 3 through 90 accurately.
  - [ ] Test multi-digit answers (`21`, `36`, `48`, `64`) to confirm 450ms debounce does not prematurely fail them.
  - [ ] Intentionally miss 2 rows, verify they turn red, and confirm the retry pass highlights only those 2 rows.
  - [ ] Test multi-table queue (2 random tables) and verify unlock happens only after both finish.
  - [ ] Test **Brother Pass** bypass on a locked app and inside Brother Only Page.
  - [ ] Verify sister cannot untoggle a blocked app or disable an active schedule without Brother Pass.
  - [ ] Test portrait and landscape rotation on the Realme Pad during an active challenge.
  - [ ] Reboot Realme Pad and verify blocking resumes automatically without opening the app.