# Changelog

All notable changes to Log Scoped are documented here.
The format follows Keep a Changelog; versioning follows SemVer.

## [0.1.0] - 2026-12-24

First release.

### Added

**Apps**

- Installed-app list showing every launchable app on the device, with search and All / User / System filters.
- One-tap Live entry from any app card.
- Per-card status: recording state, memory-buffer indicator, and access pill.
- A text-only `Live` pill with a calm `Waiting` state until the first log line arrives, then a pulsing `Live`.
- A hidden developer screen behind five quick taps on the apps header.

**Live logs**

- Per-app and combined log viewing with severity level pills (V, D, I, W, E, F, A).
- A pinned Filter button opening a searchable tag filter with a case-sensitive toggle.
- Jump to latest error, pause with resume, clear with UNDO, and a detail sheet for every line.
- A live status card showing app identity, capture backend, storage state, and content size.
- Scroll position, search text, and filter selection remembered when you come back.

**Capture**

- Shizuku-based foreground capture service (special-use foreground service).
- ADB `READ_LOGS` fallback with a guided setup and help screen.
- Memory-buffer-only mode when no elevated access is granted.
- Selectable ring-buffer sizes in settings.

**Incidents**

- Crash, ANR, and native signal detection with grouping and local history.
- Bounded excerpts per incident, stable notification identity, and an optional notification toggle.
- A crash recovery screen with Share crash log, Restart, and Clear all app data.

**Recordings**

- File recording with no time limit and a selectable size cap.
- Interruption recovery when the app restarts.
- Plain text or ZIP export with optional device info.
- Saved recordings and incident groups shown as dotted detail rows: start time, elapsed time or duration, content size against the cap, status, and the active filter.

**Onboarding & settings**

- Three-page onboarding and a nine-step guided tour.
- Settings for theme (Dynamic or Custom Material), background capture, pause on low battery, buffer size, max recording size, crash and ANR notifications, device-info export, and log access.
- About & help with How Log Scoped Works, Tutorial, Privacy Policy, and Open Source Licenses.

**Local only**

- No `INTERNET` permission, no accounts, no analytics. Everything stays on your phone.
