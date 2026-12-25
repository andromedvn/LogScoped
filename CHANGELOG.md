# Changelog

All notable changes to Log Scoped are documented here.
The format follows Keep a Changelog; versioning follows SemVer.

## [0.1.0] - 2026-12-25

First release.

### Added

- Installed-app list covering all installed packages with search, `All`, `User`, and `System` filters, buffered line counts, and active recording pins.
- Combined `Live` view showing system and app log lines together across the whole phone.
- Per-app log view with a `Waiting` status until the first line arrives and a `Live` indicator once output starts.
- Level filter pills (`All`, `W+`, `Err`), jump to latest error, searchable tag filter modal with case-sensitive toggle, safe clipboard copy (up to `180 KiB` newest lines), pause with backlog count, clear with 5-second `UNDO`, and tap-to-inspect log details (`HH:mm:ss.SSS`, `PID / TID`, `UID`).
- Remembers scroll position, search text, and filter selection when navigating back from app logs or incident details.
- Shizuku log capture (primary) and ADB `READ_LOGS` fallback with guided setup and real `logcat -g` buffer-size readout.
- Save logs (instant snapshot of current memory) and continuous file recording with a selectable size cap (`32` / `64` / `128` / `256 MiB`) and interruption recovery after restart.
- Saved files list showing timestamps, elapsed time or duration, line count, file size, status, and applied filter, with plain `.log` or `.zip` export (optional device info, off by default) and confirmation before delete.
- Local crash, ANR, and native signal grouping in Room with bounded excerpts (`127` lines / `64 KiB` max), real app icons, optional private alerts, and delete confirmation dialogs.
- Three-slide onboarding (with inline ADB fallback setup) and a nine-step guided tour across Apps, App logs, and Settings, both replayable from Settings.
- Settings for Dynamic Material You or custom hex theme (`#FF8000` default), background capture (`Always on` or `While open`), pause on low battery, per-app memory line limit (`1,000` / `2,000` / `5,000`), max recording size, crash notifications, device info in exports, and storage cleanup.
- Developer screen opened with five quick taps on the `Log Scoped` header (live capture diagnostics, `PID / TID` toggle, verbose local diagnostics, exports, and crash recovery test).
- Isolated dark-red crash recovery screen with `Share crash log`, `Restart Log Scoped`, and confirmed `Clear all app data`.
- Zero `INTERNET`, `ACCESS_NETWORK_STATE`, or `RECEIVE_BOOT_COMPLETED` permissions.
