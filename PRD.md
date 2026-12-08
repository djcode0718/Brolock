# Product Requirements Document (PRD) — TableGuard

## 1. Overview
**TableGuard** is a lightweight, offline-first Android app blocker built specifically for sideloaded use on a **Realme Pad (10.4", Android 11+ / Realme UI for Pad)**. It enforces scheduled app-blocking windows and requires the user to complete a voice-verified, fill-in-the-blanks multiplication table challenge (tables 3–9) to unlock blocked apps.

The app is split into two distinct permission zones:
1. **Main App (Sister's View):** Manage blocked apps and schedule time slots.
2. **Brother Only Page (Admin View):** Protected by a master password (**Brother Pass**) to configure challenge rules, timers, unblock durations, and tamper protection.

---

## 2. Target Hardware & Distribution
- **Primary Device:** Realme Pad (10.4" display, 2000×1200 resolution, portrait and landscape orientations).
- **Distribution:** Direct sideloaded `.apk` (no Google Play Store distribution; unrestricted use of Accessibility Service, System Overlay, and Device Admin APIs).
- **Connectivity:** 100% functional offline using on-device speech recognition.

---

## 3. User Roles & Access Rules

### 3.1 Sister (Standard User)
- **Can do anytime:**
  - View blocking status (Active / Scheduled / Idle).
  - Add new apps to the blocklist.
  - Create new schedule slots.
  - Attempt the voice multiplication table challenge to unlock a blocked app.
- **Restricted during an active schedule slot:**
  - Cannot remove an app from the blocklist without entering the **Brother Pass**.
  - Cannot disable, edit, or delete an actively running schedule slot without entering the **Brother Pass**.

### 3.2 Brother (Admin)
- Holds the **Brother Pass** (master security PIN/password).
- Can enter the **Brother Only Page** anytime.
- Can tap **Brother Pass** directly on any blocked-app overlay to bypass the table challenge immediately and use the app.
- Can override active schedule/app-list edit locks.
- Can bypass Settings/Uninstall tamper protection.

---

## 4. Core Functional Requirements

### 4.1 Blocked Apps Management
- Display a searchable list of launchable user-installed apps (excluding TableGuard itself and critical system launchers/UI).
- Each row shows app icon, app name, and a toggle switch.
- Toggling an app **ON** is always allowed.
- Toggling an app **OFF** while any schedule slot is currently active triggers the **Brother Pass** prompt.

### 4.2 Schedule Slots Management
- Create multiple recurring time slots (e.g., *Mon–Fri, 16:00–19:00*; *Sat–Sun, 10:00–13:00*).
- Each slot contains:
  - Optional label (e.g., "Evening Study").
  - Days of the week selector (Mon–Sun).
  - Start time and End time (supports overnight slots if needed, though primarily daytime).
  - Active/Inactive toggle.
- Creating a slot or toggling a slot **ON** is always allowed.
- Editing, deleting, or toggling **OFF** a slot that is currently active requires the **Brother Pass**.

### 4.3 App Blocking & Intercept Overlay
- Real-time detection when a blocked app enters the foreground during an active schedule slot.
- Immediately launches a full-screen, true-black blocking overlay that prevents interaction with the underlying app.
- Back button, Home gesture, and Recents behavior:
  - Back button is intercepted (does not dismiss overlay into the blocked app).
  - Pressing Home exits cleanly to the tablet launcher.
- Overlay displays:
  - Blocked app icon and name (e.g., *"Chrome is locked"*).
  - Table queue progress (e.g., *"Table 1 of 2 — Table of 7"*).
  - Optional countdown timer (visible only if a time limit is configured).
  - Fill-in-the-blanks multiplication table (`N × 1 = __` through `N × 10 = __`).
  - Live microphone listening indicator + spoken text preview.
  - Secondary **"Brother Pass"** button for immediate admin bypass.

### 4.4 Fill-in-the-Blanks Voice Challenge
- Displays all 10 rows (`N × 1` to `N × 10`) on screen at once without scrolling (optimized for tablet screen real estate).
- **Visual Pacing:**
  - The current active row is highlighted in crisp white with a subtle border and active cursor/blank.
  - Upcoming rows are dimmed/greyed out.
  - Completed rows display the spoken answer and turn **Green** (correct) or **Red** (incorrect).
- **Answer Flow:**
  - Sister speaks only the numeric answer for the highlighted row (e.g., for `7 × 3 = __`, she says *"21"*).
  - System validates the integer match, marks the row Green or Red, and automatically advances the highlight to the next row.
- **Retry Missed Rows Logic:**
  - After reaching row 10, if all 10 rows are Green, the table is complete.
  - If any rows are Red, the challenge does **not** reset the whole table; instead, it loops back and highlights **only the Red rows** in order, clearing their previous wrong answer, until all 10 rows are Green.
- **Multi-Table Queue:**
  - If multiple tables are configured (e.g., 2 tables), completing Table 1 automatically transitions to Table 2.
  - The app unlocks only after every table in the queue reaches 10/10 Green.
- **Optional Time Limit:**
  - Disabled by default.
  - If enabled in the Brother Only Page (e.g., 45 seconds per table), a slim linear progress bar counts down. If time expires before all 10 rows are Green, the current table resets to row 1 and restarts.

### 4.5 Unblock Duration & Session Rules
- **Default behavior:** Once unlocked (via table completion or Brother Pass), the app stays unlocked for the **entire remainder of the active schedule slot** (unlimited duration).
- **Optional duration cap:** Configurable in the Brother Only Page (e.g., 15m, 30m, 45m, 60m, or Unlimited). When the cap expires, the app re-locks immediately if the schedule slot is still active.
- **Brother Pass bypass:** Unlocks the app for the configured duration (or offers a quick choice on unlock: *Until slot ends* vs. *30 mins*).

### 4.6 Brother Only Page
- Accessible via a lock icon in the top app bar; requires **Brother Pass** to enter.
- **First-Time Setup:** On initial app launch, prompt to set up the **Brother Pass** (4–8 digit PIN or alphanumeric password) before enabling protection.
- **Settings available:**
  1. **Table Selection Mode:**
     - *Manual:* Multi-select specific tables from `{3, 4, 5, 6, 7, 8, 9}` (at least 1 selected).
     - *Random:* Choose how many tables to recite per unlock (1 to 7) randomly drawn without replacement from `{3, 4, 5, 6, 7, 8, 9}`.
  2. **Time Limit per Table:** Toggle OFF (default) / ON with duration selector (20s, 30s, 45s, 60s, 90s).
  3. **Unblock Duration:** Unlimited for active slot (default), or fixed cap (10m, 15m, 30m, 60m).
  4. **Tamper Protection:**
     - Toggle Settings/App Info guard (blocks opening TableGuard's App Info or Accessibility settings without Brother Pass).
     - Toggle Device Admin uninstall protection.
  5. **Security:** Change Brother Pass.

### 4.7 Tamper Protection
- **Settings Guard:** Accessibility Service detects if the user navigates to Android Settings → Accessibility or TableGuard's App Info page (to prevent Force Stop or disabling the service) and immediately overlays the **Brother Pass** screen.
- **Uninstall Guard:** Registers a minimal `DeviceAdminReceiver` so Android disables the "Uninstall" button until deactivated via the Brother Only Page.

---

## 5. Non-Functional Requirements
- **APK Size:** Target under 8 MB (no bundled ML models, no Lottie, no heavy media assets).
- **Battery Impact:** Under 1–2% daily battery drain (event-driven `AccessibilityService`, no polling loops).
- **RAM Footprint:** Under 40 MB background memory usage.
- **Latency:** Overlay appears in under 200ms after a blocked app is tapped.
- **Visual Polish:** Minimalist true-black (`#000000`) OLED-style aesthetic, high contrast, responsive across Realme Pad portrait and landscape modes.