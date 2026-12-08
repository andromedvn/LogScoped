# LogScope

Native Android per-app log inspection with Shizuku, deterministic incident
history, recording/export, and optional explicit-action AI reports.

**Status:** MVP implementation and local verification are complete. The debug
and release suites each have 66 passing JVM tests, both lint variants are clean,
and an unsigned minified release APK builds successfully. Physical-device QA is
in progress. This repository is not yet a published release.

## Implemented

- Installed-app picker with isolated per-UID live feeds and composed filters.
- Shizuku foreground capture, ADB-grant fallback, and explicit error states.
- Java/native crash and ANR grouping with Room history and bounded excerpts.
- Bounded recording, interruption recovery, deletion, and plain/ZIP SAF export.
- Optional AI reports with exact redacted previews, Keystore credentials,
  one-shot HTTPS requests, saved reports, and deterministic offline summaries.

## Build constraints

- Kotlin, Jetpack Compose, Material 3, API 26+.
- Shizuku is the primary log-access path; an ADB `READ_LOGS` grant is a separate
  fallback and must not be presented as equivalent on Android 13+.
- Shizuku API is pinned to 13.1.5 because the device-validated direct-process
  path relies on its deprecated private `newProcess` method via reflection.
  The executor boundary isolates this compatibility constraint; reassess before
  upgrading Shizuku.
- No LogFox code/assets, analytics, background AI upload, or HAT release key.

## Verification

Run `gradlew :app:testDebugUnitTest` and `gradlew :app:lintDebug` before each
local commit. Physical-device QA is performed only with the owner's phone; no
emulator is used.
