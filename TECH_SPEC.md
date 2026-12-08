# Technical Specification — TableGuard

## 1. Tech Stack & Dependencies
- **Language:** Kotlin 2.0+
- **Min SDK / Target SDK:** `minSdk = 29` (Android 10), `targetSdk = 34` (Android 14) — fully covers Realme Pad (Android 11–13).
- **UI Framework:** Jetpack Compose + Material 3 (strictly custom true-black color scheme, zero heavy shadows/blurs).
- **Architecture:** Single-Activity MVVM + Clean StateFlow architecture.
- **Local Persistence:**
  - **Room Database:** Blocked apps, schedule slots, active unlock sessions.
  - **Preferences DataStore:** Brother Only settings (table mode, selected tables, random count, time limit, unblock duration, tamper flags, salted password hash).
- **Speech Recognition:** Native `android.speech.SpeechRecognizer` with `RecognizerIntent.EXTRA_PREFER_OFFLINE = true`.
- **Background & Blocking:**
  - `AccessibilityService` (`TYPE_WINDOW_STATE_CHANGED`) for zero-polling foreground app detection.
  - `SYSTEM_ALERT_WINDOW` / Full-screen singleInstance `LockOverlayActivity` for instant interception.
  - `ForegroundService` (type `specialUse`) to keep the process alive on Realme UI.
  - `DeviceAdminReceiver` for uninstall protection.
  - `BroadcastReceiver` (`BOOT_COMPLETED`) to restore schedules/service after reboot.

---

## 2. Package Structure
```text
com.tableguard.app/
├── TableGuardApp.kt                  # Application class, DI container (manual lightweight DI, no Hilt bloat)
├── data/
│   ├── db/
│   │   ├── AppDatabase.kt            # Room DB
│   │   ├── BlockedAppEntity.kt       # packageName, label, isBlocked
│   │   ├── ScheduleSlotEntity.kt     # id, label, daysMask (bitmask), startMin, endMin, isEnabled
│   │   ├── UnlockSessionEntity.kt    # packageName, unlockedUntilEpochMs (-1 = until slot ends), slotId
│   │   └── Daos.kt
│   ├── prefs/
│   │   └── AdminSettingsStore.kt     # DataStore for Brother Only settings + password hash
│   └── repository/
│       └── GuardRepository.kt        # Single source of truth for UI & AccessibilityService
├── domain/
│   ├── ScheduleEvaluator.kt          # Pure Kotlin: checks if current time falls in any active slot
│   ├── TableChallengeEngine.kt       # Pure Kotlin state machine for fill-in-the-blanks & retry-missed logic
│   ├── SpeechNumberParser.kt         # Normalizes STT strings/homophones into candidate integers
│   └── SecurityHasher.kt             # PBKDF2WithHmacSHA256 + 16-byte random salt
├── service/
│   ├── GuardAccessibilityService.kt  # Intercepts blocked apps + Settings tamper attempts
│   ├── GuardForegroundService.kt     # Minimal persistent notification for Realme UI keep-alive
│   ├── GuardDeviceAdminReceiver.kt   # Prevents uninstallation
│   └── BootReceiver.kt               # Restarts service on device boot
└── ui/
    ├── theme/
    │   ├── Color.kt                  # True-black token palette
    │   ├── Type.kt                   # Tabular numeral typography
    │   └── Theme.kt
    ├── components/
    │   ├── BrotherPassDialog.kt      # Reusable PIN/password prompt
    │   └── PermissionSetupBanner.kt  # Guides one-time Realme Pad permissions
    ├── main/
    │   ├── MainActivity.kt           # Hosts Sister's Home + Navigation to Brother Only Page
    │   ├── HomeScreen.kt             # Status card, Apps tab, Schedules tab
    │   └── BrotherOnlyScreen.kt      # Admin config screen
    └── overlay/
        ├── LockOverlayActivity.kt    # Full-screen intercept activity
        ├── ChallengeViewModel.kt     # Bridges SpeechRecognizer + TableChallengeEngine + Timer
        └── TableGridView.kt          # Fill-in-the-blanks 10-row UI
```

---

## 3. Data Schemas

### 3.1 Room Entities
- **`BlockedAppEntity`**
  - `packageName: String` (Primary Key)
  - `appName: String`
  - `isBlocked: Boolean`
- **`ScheduleSlotEntity`**
  - `id: Long` (Primary Key, autoGenerate)
  - `label: String`
  - `daysBitmask: Int` (Bit 0 = Mon … Bit 6 = Sun; e.g., `0b0011111` = Mon–Fri)
  - `startMinuteOfDay: Int` (0–1439, e.g., 16:00 = 960)
  - `endMinuteOfDay: Int` (0–1439, e.g., 19:00 = 1140)
  - `isEnabled: Boolean`
- **`UnlockSessionEntity`**
  - `packageName: String` (Primary Key)
  - `unlockedUntilMs: Long` (`-1L` means valid until current active slot ends; positive epoch ms means timed cap)
  - `slotEndEpochMs: Long` (computed end timestamp of the slot when unlocked, used to auto-expire `-1L` sessions)

### 3.2 DataStore (`AdminSettings`)
```kotlin
data class AdminSettings(
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val tableSelectionMode: TableMode = TableMode.MANUAL, // MANUAL or RANDOM
    val manualTables: Set<Int> = setOf(3),                // Subset of 3..9
    val randomTableCount: Int = 1,                        // 1..7
    val timeLimitEnabled: Boolean = false,
    val timeLimitSeconds: Int = 45,
    val unblockDurationMinutes: Int = 0,                  // 0 = Unlimited for active slot
    val settingsGuardEnabled: Boolean = true,
    val lastTamperBypassUntilMs: Long = 0L                // 2-min grace window after Brother Pass in Settings
)
```

---

## 4. Blocking & Tamper Protection Engine

### 4.1 Foreground Detection (`GuardAccessibilityService`)
- Configured with `accessibilityEventTypes="typeWindowStateChanged"` and `accessibilityFeedbackType="feedbackGeneric"`.
- Maintain an in-memory cache of blocked package names and active schedules via `StateFlow` collectors (zero DB queries on the main accessibility thread).
- On `onAccessibilityEvent(event)`:
  1. Extract `packageName = event.packageName?.toString() ?: return`.
  2. Ignore self (`com.tableguard.app`), SystemUI (`com.android.systemui`), and default launcher.
  3. **Tamper Check (if `settingsGuardEnabled` and `now > lastTamperBypassUntilMs`):**
     - If `packageName == "com.android.settings"`: inspect `event.className` and root window text/contentDescription for `"TableGuard"`, `"Accessibility"`, or `"App info"`.
     - If matched, launch `LockOverlayActivity` with `MODE = TAMPER_GUARD` (shows only the Brother Pass prompt; unlocking grants a 2-minute `lastTamperBypassUntilMs` window).
  4. **App Block Check:**
     - Check if `packageName` is in `blockedPackages`.
     - Run `ScheduleEvaluator.getActiveSlot(now)`. If null, allow.
     - Check `UnlockSessionEntity` for `packageName`. If valid (`now < slotEndEpochMs` and (`unlockedUntilMs == -1L` or `now < unlockedUntilMs`)), allow.
     - Otherwise, immediately launch `LockOverlayActivity` with flags `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP | FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS` passing `EXTRA_TARGET_PACKAGE`.

### 4.2 Realme UI / ColorOS Keep-Alive Strategy
- Run `GuardForegroundService` with a low-priority silent notification channel (`IMPORTANCE_MIN`) displaying *"TableGuard active"*.
- Include a one-time onboarding checklist screen in the app that deep-links directly to:
  1. Accessibility Service toggle
  2. Display over other apps (`ACTION_MANAGE_OVERLAY_PERMISSION`)
  3. Ignore Battery Optimizations (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
  4. Microphone permission (`RECORD_AUDIO`)
  5. Optional Device Admin activation (`ACTION_ADD_DEVICE_ADMIN`)

---

## 5. Fill-in-the-Blanks & STT Verification Engine

### 5.1 State Machine (`TableChallengeEngine`)
```kotlin
enum class RowStatus { PENDING, ACTIVE, CORRECT, INCORRECT }

data class TableRowState(
    val multiplier: Int,          // 1..10
    val expectedAnswer: Int,      // table * multiplier
    val spokenAnswer: Int? = null,
    val status: RowStatus = RowStatus.PENDING
)

data class ChallengeUiState(
    val tableQueue: List<Int>,          // e.g., [7, 4]
    val currentTableIndex: Int = 0,
    val rows: List<TableRowState>,      // 10 rows
    val activeRowIndex: Int = 0,        // 0..9
    val isRetryPass: Boolean = false,   // True when looping back through red rows
    val remainingSeconds: Int? = null,  // Null if time limit is disabled
    val isListening: Boolean = false,
    val liveTranscript: String = "",
    val isComplete: Boolean = false
)
```

### 5.2 Progression & Retry-Missed Algorithm
When an answer `spokenInt` is committed for `activeRowIndex`:
1. Compare `spokenInt == rows[activeRowIndex].expectedAnswer`.
2. Update `rows[activeRowIndex]` with `spokenAnswer = spokenInt` and `status = CORRECT` or `INCORRECT`.
3. **Find Next Row:**
   - If `isRetryPass == false`:
     - If `activeRowIndex < 9`, advance to `activeRowIndex + 1` and mark it `ACTIVE`.
     - If `activeRowIndex == 9`, scan `rows` for any `RowStatus.INCORRECT`.
       - If none exist → current table is **passed**.
       - If any exist → set `isRetryPass = true`, set `activeRowIndex` to the **first `INCORRECT` row**, clear its `spokenAnswer`, and mark it `ACTIVE`.
   - If `isRetryPass == true`:
     - Find the next row after `activeRowIndex` with `RowStatus.INCORRECT`.
     - If none exist after it, scan from index `0` for any remaining `RowStatus.INCORRECT`.
     - If still none exist → current table is **passed**.
     - Otherwise, move `activeRowIndex` to that row, clear its `spokenAnswer`, and mark it `ACTIVE`.
4. **On Table Passed:**
   - If `currentTableIndex + 1 < tableQueue.size`, increment `currentTableIndex`, generate fresh 10 rows for the next table, reset `isRetryPass = false`, reset optional timer.
   - Else → set `isComplete = true`, write `UnlockSessionEntity` to Room, and finish `LockOverlayActivity`.

### 5.3 Speech Normalization & 450ms Multi-Digit Debounce
Android's `SpeechRecognizer` frequently splits compound numbers (e.g., `"twenty"` → 200ms later → `"twenty one"`).

1. **Normalization (`SpeechNumberParser`):**
   - Lowercase and strip punctuation.
   - Replace common STT homophones: `"won"→"1"`, `"to"/"too"→"2"`, `"tree"/"free"→"3"`, `"for"/"fore"→"4"`, `"ate"→"8"`, `"sex"/"sicks"→"6"`.
   - Parse spoken number words (`"twenty one"` → `21`, `"forty two"` → `42`, etc., up to `90`).
   - Extract the **last valid integer** in the current utterance.
2. **Debounce Commit Rule (inside `ChallengeViewModel`):**
   - On `onPartialResults(text)`:
     - Parse `candidateInt`. If `null`, ignore.
     - **Fast Path:** If `candidateInt == currentRow.expectedAnswer`, cancel any pending debounce job and **commit immediately** (instant green feedback!).
     - **Safe Path:** Otherwise, start/restart a **450ms coroutine debounce job**. If 450ms passes with no updated partial result, commit `candidateInt` (which marks the row Red and advances).
   - On `onResults(text)`:
     - Cancel pending debounce job. If a new integer was spoken and not yet committed for this row, commit it immediately.
     - Immediately restart `SpeechRecognizer.startListening(intent)` if `!isComplete`.
   - On `onError(error)`:
     - For recoverable errors (`ERROR_NO_MATCH`, `ERROR_SPEECH_TIMEOUT`, `ERROR_CLIENT`), restart listening after a 150ms delay without losing row progress.
   - **Auto-reset buffer per row:** When `activeRowIndex` changes, ignore any trailing duplicate tokens from the previous utterance for 250ms so a slow `onResults` callback doesn't accidentally fill the next row.

---

## 6. Security Implementation
- **Brother Pass Hashing:** Never store plaintext PIN/password. On creation, generate a 16-byte `SecureRandom` salt and hash using `PBKDF2WithHmacSHA256` (10,000 iterations).
- **Constant-Time Verification:** Use `MessageDigest.isEqual()` when comparing computed hash against stored hash.
- **No Cloud / No Analytics:** Zero internet permission (`INTERNET` is not declared in `AndroidManifest.xml` at all, guaranteeing 100% privacy and zero background network drain).

---

## 7. Required `AndroidManifest.xml` Permissions
- `android.permission.SYSTEM_ALERT_WINDOW`
- `android.permission.RECORD_AUDIO`
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- `android.permission.QUERY_ALL_PACKAGES` (for listing installed apps to block; allowed freely in sideloaded APKs)
- `android.permission.BIND_ACCESSIBILITY_SERVICE` (on service declaration)
- `android.permission.BIND_DEVICE_ADMIN` (on receiver declaration)