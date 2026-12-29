# Project Instructions

This project is a **native Android application (Kotlin + Jetpack Compose + Material 3)** targeting the **Pixel 10 Pro (Android 16 / API 36)**, built and released via **GitHub Actions** (do NOT run Docker on `RPIZelda`).

## Build & Release Workflow

- **CI Verification**: Every push to `master` runs `.github/workflows/android-release.yml` on `ubuntu-latest` (`gradle testDebugUnitTest lintDebug` + signed `assembleRelease` + `apksigner verify`).
- **Publishing a New APK Release (In-App OTA)**:
  1. Bump and push a semantic version tag (e.g., `git tag v1.0.1 && git push origin v1.0.1`).
  2. GitHub Actions automatically builds, signs, verifies, and publishes `IntervalTimer-v1.0.1.apk` to GitHub Releases.
  3. The Android app checks `https://api.github.com/repos/rudyscoggins/intervaltimer/releases/latest` and offers one-tap in-app download & installation.

## Adding or Updating OTA Workouts

Workouts are synced over-the-air from [`workouts/presets.json`](workouts/presets.json) on the `master` branch:
1. Add a new workout entry (or increment `presetVersion` on an existing workout to push an update to the phone).
2. Commit and push to `master` — CI validates JSON schema and unit tests automatically.
3. No APK rebuild is required for workout-only updates; open the app (or tap the Sync button) to pull the latest workouts.

## Signing Keystore

- Release signing uses GitHub Actions secrets (`SIGNING_KEYSTORE_BASE64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`).
- Never commit `.p12`, `.jks`, `.keystore`, or password files to the repository.
