# Design System & UI Specification — TableGuard

## 1. Visual Philosophy
- **True-Black Minimalism:** Built around pure `#000000` backgrounds and layered obsidian surfaces. High legibility, zero visual clutter, and low GPU overdraw on the Realme Pad.
- **Zero Heavy Effects:** No blur modifiers (`Modifier.blur`), no drop shadows/elevation scrims, no Lottie/GIF animations, and no gradients. Depth is communicated strictly through surface shade steps and crisp `1dp` hairline borders.
- **Tablet-First Responsiveness:** Designed for the 10.4" Realme Pad (2000×1200) in both portrait and landscape. Content is constrained to a centered max-width column (`560dp` for lists/forms, `520dp` for the fill-in-the-blanks table) so nothing stretches awkwardly across landscape screens.

---

## 2. Color Palette (Shades of Black + Semantic Accents)

| Token | Hex | Usage |
|---|---|---|
| `BgTrueBlack` | `#000000` | Primary screen canvas, overlay background |
| `Surface1` | `#0A0A0A` | Cards, schedule tiles, bottom sheets |
| `Surface2` | `#141414` | Active row fill, input fields, modal backgrounds |
| `Surface3` | `#1F1F1F` | Pressed states, secondary buttons |
| `BorderSubtle` | `#222222` | 1dp card & divider outlines |
| `BorderActive` | `#FFFFFF` | 1.5dp border on the currently active table row |
| `TextPrimary` | `#FFFFFF` | Headings, active multiplication row, primary buttons |
| `TextSecondary` | `#8E8E93` | Subtitles, schedule days, helper labels |
| `TextDimmed` | `#444444` | Upcoming/inactive table rows (`PENDING`) |
| `StatusCorrect` | `#22C55E` | Correct answer text & row indicator |
| `StatusCorrectBg` | `#0A1F12` | Subtle dark-emerald tint for completed green rows |
| `StatusIncorrect` | `#EF4444` | Wrong answer text & row indicator |
| `StatusIncorrectBg`| `#210B0B` | Subtle dark-crimson tint for wrong red rows |
| `StatusWarning` | `#F59E0B` | Active blocking badge / timer below 10s |

---

## 3. Typography
- **Font Family:** System default `Roboto` / `SansSerif` (zero bundled font asset overhead).
- **Tabular Numerals (`tnum`):** Mandatory `fontFeatureSettings = "tnum"` on all multiplication equations, spoken answers, timers, and schedule times so digits align vertically without jitter.

| Style | Size | Weight | Tracking | Usage |
|---|---|---|---|---|
| `DisplayRow` | `26sp` | SemiBold | `+0.5sp` | Active multiplication row (`7 × 3 = __`) |
| `TableRow` | `20sp` | Medium | `0sp` | Pending / completed multiplication rows |
| `ScreenTitle` | `22sp` | SemiBold | `-0.2sp` | Top app bar titles |
| `CardTitle` | `16sp` | Medium | `0sp` | App names, schedule names, setting labels |
| `BodyMuted` | `13sp` | Normal | `0sp` | Days of week, status hints, live transcript |
| `MonoBadge` | `12sp` | Medium | `+0.8sp` | Pill tags (`ACTIVE`, `TABLE 1 OF 2`, `RETRY`) |

---

## 4. Screen Layouts

### 4.1 Sister's Home Screen (`HomeScreen`)
- **Top App Bar (`#000000`, `1dp` bottom border `#222222`):**
  - Left: App title **TableGuard** + live status dot (`● ACTIVE` in green/amber or `○ IDLE` in grey).
  - Right: Minimal lock icon button labeled **"Brother Only"** (opens Brother Pass dialog).
- **Status Banner (Compact, `Surface1`):**
  - Shows active slot name & remaining time (e.g., *"Evening Study • Ends at 7:00 PM"*) or next scheduled slot.
  - If an active slot is running, displays a subtle note: *"Active slot: removing apps or disabling slots requires Brother Pass."*
- **Segmented Control (`Apps` | `Schedules`):**
  - Clean pill toggle inside `Surface2`.
- **Apps Tab:**
  - Slim search bar (`Surface2`).
  - LazyColumn of installed apps: `36dp` app icon, app name, right-aligned minimalist toggle switch (white thumb on active, `#2A2A2A` track on inactive).
- **Schedules Tab:**
  - List of schedule cards (`Surface1`, `12dp` radius, `1dp` `#222222` border):
    - Top row: Time range in bold (`04:00 PM — 07:00 PM`) + Toggle switch.
    - Bottom row: Day pills (`M T W T F` highlighted white, `S S` dimmed `#444444`).
  - Floating `+` button (pure white circle, black `+` icon) to add a new schedule slot.

### 4.2 Brother Only Page (`BrotherOnlyScreen`)
- **Top App Bar:** Back arrow + **"Brother Only Page"** + subtle lock indicator.
- **Sectioned Vertical Layout (Max width `560dp`, centered):**
  1. **Multiplication Tables Card (`Surface1`):**
     - Segmented toggle: `Manual` | `Random`.
     - If `Manual`: Row of 7 square selectable chips (`3`, `4`, `5`, `6`, `7`, `8`, `9`). Selected chips are solid `#FFFFFF` with `#000000` text; unselected are `Surface2` with `#8E8E93` text.
     - If `Random`: Stepper control (`1` to `7` tables per unlock).
  2. **Table Time Limit Card (`Surface1`):**
     - Row with toggle: *"Enforce time limit per table"* (Default: OFF).
     - When ON: Chip row (`20s`, `30s`, `45s`, `60s`, `90s`).
  3. **Unblock Duration Card (`Surface1`):**
     - Chip row: `Unlimited (Slot)` (Default), `15m`, `30m`, `45m`, `60m`.
  4. **Protection & Security Card (`Surface1`):**
     - Toggle: *Settings & App Info Guard* (Default: ON).
     - Toggle: *Prevent Uninstall (Device Admin)*.
     - Action row: *Change Brother Pass →*.

### 4.3 Intercept Overlay (`LockOverlayActivity`)
Full-screen true-black (`#000000`), centered column (`maxWidth = 520dp`, `padding = 20dp`), engineered so all 10 rows fit on screen simultaneously without scrolling in both portrait and landscape.

```text
┌──────────────────────────────────────────────────────────┐
│  [Icon] Chrome is locked          [TABLE 1 OF 2]         │
│  ━━━━━━━━━━━━━━━━━━━━░░░░░░░░░░░  (Optional Timer: 38s)  │
├──────────────────────────────────────────────────────────┤
│                                                          │
│   7  ×  1  =   7                        ✓   (Green tint) │
│   7  ×  2  =   15                       ✕   (Red tint)   │
│ ┏━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┓ │
│ ┃ 7  ×  3  =   ___                      ● Listening... ┃ │
│ ┗━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━┛ │
│   7  ×  4  =   ___                          (Dimmed)     │
│   7  ×  5  =   ___                          (Dimmed)     │
│   7  ×  6  =   ___                          (Dimmed)     │
│   7  ×  7  =   ___                          (Dimmed)     │
│   7  ×  8  =   ___                          (Dimmed)     │
│   7  ×  9  =   ___                          (Dimmed)     │
│   7  × 10  =   ___                          (Dimmed)     │
│                                                          │
├──────────────────────────────────────────────────────────┤
│  Heard: "twenty..."         [Reset]     [Brother Pass]   │
└──────────────────────────────────────────────────────────┘
```

- **Landscape Adaptation (Realme Pad):**
  - If screen height is compact (`< 640dp` in landscape), switch the 10 rows automatically into a **2-column × 5-row grid** (`×1..×5` on left, `×6..×10` on right) so every row stays large, readable, and completely scroll-free.
- **Row Visual States:**
  - `ACTIVE`: `Surface2` (`#141414`) fill, `1.5dp` `#FFFFFF` border, `26sp` white text, subtle pulsing `8dp` white dot on the right.
  - `PENDING`: `#000000` fill, `1dp` `#181818` border, `20sp` `#444444` text.
  - `CORRECT`: `StatusCorrectBg` (`#0A1F12`) fill, `1dp` `#14532D` border, `20sp` `#22C55E` text + checkmark.
  - `INCORRECT`: `StatusIncorrectBg` (`#210B0B`) fill, `1dp` `#7F1D1D` border, `20sp` `#EF4444` text + cross.
- **Retry Pass Banner:** When looping back through missed rows, display a crisp pill badge at the top: `RETRY MISSED ROWS (2 LEFT)`.

### 4.4 Brother Pass Modal (`BrotherPassDialog`)
- Compact `Surface2` (`#141414`) dialog with `1dp` `#2A2A2A` border.
- Masked password input field with auto-focus keyboard (or custom clean numeric keypad if PIN-only).
- Instant inline error shake/text (`"Incorrect Brother Pass"`) without dismissing the dialog.

---

## 5. Performance & Rendering Rules
- Mark all UI state data classes `@Immutable` to prevent unnecessary Jetpack Compose recompositions during live speech updates.
- Pass only stable lambdas to `TableGridView` rows; animate color transitions with lightweight `animateColorAsState(tween(150))` only.
- Cache installed app icons as resized `72×72px` bitmaps in an `LruCache` so scrolling the app list stays locked at 60fps.