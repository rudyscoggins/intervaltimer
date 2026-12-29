# Interval Timer (Android Native)

A native Android interval timer built with **Kotlin**, **Jetpack Compose**, and **Material 3** (Dynamic Color) tailored for **Pixel 10 Pro (Android 16 / API 36)**.

> The previous Next.js / Docker web app is archived on the [`legacy-web`](https://github.com/rudyscoggins/intervaltimer/tree/legacy-web) branch (`v0-legacy-web` tag).

## Features

- **Standard & Custom Step Timers**:
  - Standard intervals: warmup, reps, exercise, rest, loops (skips final rest automatically).
  - Custom step sequences: edit/add/reorder/delete individual `Warmup`, `Exercise`, and `Rest` steps with stage labels (pre-seeded with **Nov 2026 Shoulder PT**).
- **Android 16 Live Updates Notification**:
  - Foreground Service (`specialUse`) anchored to monotonic `SystemClock.elapsedRealtime()` with a partial `WakeLock` while running.
  - Persistent **status bar header chip** (e.g., `EX 1:24`, `RS 10s`, `PAUSED`) using Android 16's promoted ongoing notification API (`NotificationCompat.ProgressStyle` + `setRequestPromotedOngoing` + `setShortCriticalText`).
  - Lock-screen progress bar with **Pause / Resume** and **Stop** actions.
  - Transitions to a dismissible `"Workout Complete!"` notification when finished.
- **Audio Cues & 💪 Bro Mode**:
  - Exact synthesized PCM tones (Beep 880 Hz, Tick 440 Hz, Ding 1320 Hz) + bundled `.wav` voice cues preloaded in `SoundPool`.
  - Transient audio focus ducking so background music/podcasts smoothly dip during cues.
  - Bro Mode toggle (30% chance of bro clip / 70% standard clip for halfway & next exercise cues).
- **OTA Workout Sync**:
  - Automatically syncs presets from [`workouts/presets.json`](workouts/presets.json) on launch and via the toolbar Sync button.
  - Update or add workouts by editing `workouts/presets.json` on `master` (increment `presetVersion` to update an existing preset on-device).
- **In-App OTA APK Updates**:
  - Checks GitHub Releases (`rudyscoggins/intervaltimer`) for newer signed `.apk` releases.
  - Downloads in-app with live progress bar and launches the Android package installer via `FileProvider`.

## Installing on Your Pixel 10 Pro

1. Download the latest `IntervalTimer-vX.Y.Z.apk` from the [Releases](https://github.com/rudyscoggins/intervaltimer/releases/latest) page.
2. Open the downloaded `.apk` and allow installation from your browser (and later from Interval Timer itself for seamless in-app updates).
3. Grant notification permission when prompted.
4. For the status bar header chip on Android 16, ensure **Live updates** are enabled for Interval Timer in Settings if prompted inside the app.

## Project Structure

- `app/` — Android application module (Kotlin + Jetpack Compose)
- `workouts/presets.json` — Canonical OTA workout presets synced by the app
- `.github/workflows/android-release.yml` — CI unit tests, Android Lint, signed release APK build, and automated GitHub Releases

## Building & Releasing

```bash
# Run unit tests & lint (requires JDK 17 + Gradle 8.13 + Android SDK 36)
gradle testDebugUnitTest lintDebug

# Build signed release APK (with SIGNING_* env vars set)
gradle assembleRelease -PversionName=1.0.0 -PversionCode=10000

# Publish a new OTA release via GitHub Actions
git tag v1.0.1 && git push origin v1.0.1
```
