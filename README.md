# LogScope

Native Android per-app log inspection with Shizuku, deterministic incident
history, recording/export, and optional explicit-action AI reports.

**Status:** early implementation. The product direction, MVP specification,
mockups, and all four feasibility spikes are complete. This repository is not
yet a release.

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
