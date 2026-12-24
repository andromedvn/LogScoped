# Changelog

All notable changes to Log Scoped are documented here.
The format follows Keep a Changelog; versioning follows SemVer.

## [0.1.0] - 2026-12-24

First release.

### Added

- Installed-app picker with search, All / User / System filters, and a one-tap Live entry.
- Per-app and combined live log viewing with level pills, a searchable tag filter with a case-sensitive toggle, a pinned-right Filter button, jump-to-latest-error, pause with a resume pill, clear with UNDO, and per-line detail sheets.
- Shizuku foreground capture with an ADB `READ_LOGS` fallback and a clear error path.
- Crash, ANR, and native signal grouping with local history, bounded excerpts, and a red isolated crash recovery screen.
- File recording with no time limit, a selectable storage cap, interruption recovery, and plain or ZIP export with optional device info.
- Three-page onboarding, a nine-step guided tour, nine settings groups of controls, and a hidden developer screen behind five quick taps on the apps header.
- Offline, local-only operation: no `INTERNET` permission, no accounts, no analytics.

### Changed

- Saved and recorded cards on the Saved screen show full details as dotted rows: start time, elapsed time or duration, content size against the cap, status, and the active filter.
- The `Live` pill on the apps list is text only, matching the other filter pills.

### Fixed

- The `Live` pill now shows a calm `Waiting` state when no logs have arrived yet, and switches to pulsing `Live` on the first line.
- The apps, incidents, and saved screens remember scroll position, search text, and filter selection when you come back from another screen.
