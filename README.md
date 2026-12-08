# TableGuard (Brolock)

Lightweight, 100% offline-first, true-black Android app blocker built for sideloaded use on a **Realme Pad (10.4", Android 11+ / Realme UI for Pad)**. Enforces scheduled app-blocking windows and unlocks blocked apps via a voice-verified, fill-in-the-blanks multiplication table challenge (tables 3–9).

## Highlights
- **Zero Network / Zero Bloat:** No `INTERNET` permission in the merged manifest; pure native Android `SpeechRecognizer` (`EXTRA_PREFER_OFFLINE = true`), Room, Preferences DataStore, and Jetpack Compose Material 3.
- **Two Permission Zones:**
  - **Main App (Sister's View):** Manage blocked apps and recurring schedule slots; active-slot edit lock protects against unblocking apps or disabling/editing/deleting active schedules without **Brother Pass**.
  - **Brother Only Page:** Protected by PBKDF2-HMAC-SHA256 salted **Brother Pass** to configure manual/random tables (`3..9`), optional per-table timer, unblock duration cap, Settings/App Info tamper guard, and Device Admin uninstall protection.
- **Voice Fill-in-the-Blanks Overlay:** Zero-scroll adaptive layout (1×10 in portrait, 2×5 in compact landscape), 450ms multi-digit debounce with instant exact-match fast-path, 250ms post-advance cooldown, and retry-missed-rows loop.
- **Release APK Size:** ~2.4 MB (R8 minified + resource shrunk).

## Build & Test Commands
Ensure JDK 17–21 (`JAVA_HOME`) and Android SDK (`ANDROID_HOME`) are configured (e.g., Android Studio's bundled JBR on macOS):

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export ANDROID_HOME="$HOME/Library/Android/sdk"

# Run all unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug & optimized release APKs
./gradlew assembleDebug assembleRelease
```

The release APK is written to:
`app/build/outputs/apk/release/app-release.apk`

### Optional: Custom Release Keystore (Not Committed to Git)
By default `assembleRelease` signs with the local Android debug key so it can be sideloaded immediately. To sign with your own release keystore, create a local `keystore.properties` (gitignored) in the project root:

```properties
storeFile=tableguard-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=tableguard
keyPassword=YOUR_KEY_PASSWORD
```

## Sideloading on Realme Pad
1. Copy `app/build/outputs/apk/release/app-release.apk` to the Realme Pad (or install via USB):
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
2. Complete the one-time on-device setup from [CHECKLIST.md](CHECKLIST.md) (download offline English speech pack, enable TableGuard Accessibility Service, grant Display Over Other Apps & Microphone, set Battery to Unrestricted, enable Auto-launch, and optionally lock TableGuard in Recents + enable Device Admin).
