# Changelog

All notable changes to Log Scoped are documented here.
The format follows Keep a Changelog; versioning follows SemVer.

## [0.2.0] - 2026-12-27

### Added

- In-app saved log viewer: open any saved file without exporting, with the same rows, filters, and copy behavior as the live feed; large files load in bounded chunks so a 64 MiB recording stays safe; select a range of lines and copy it or save it as a new snapshot; search with match stepping; jump between bookmark markers.
- Rename saved files (display name shown in Saved and in the viewer header; blank falls back to the app label).
- Import external `.log` / `.txt` / `.zip` files from the Saved header, with hard guards: 64 MiB total uncompressed cap, 16 entries max, entry-name path traversal rejected, and mid-read abort on zip bombs.
- Privacy scrubber: an optional redaction pass for exports and the new Markdown copy that masks emails, `Authorization`/`Cookie`/`Bearer` headers, `token=`/`password=`/`secret=`/`api_key=`/`access_token=` values, and IP addresses; export dialogs show a redaction switch with a review-before-sharing note and a preview of the first 200 lines.
- Copy crash as GitHub issue Markdown from the incident detail screen (honors the redaction toggle).
- Surrounding context: crashes now store the preceding log lines (bounded, 100 lines / within the 64 KiB excerpt cap) separated by a `--- PRECEDING LOGS ---` section, so a crash excerpt shows what happened right before.
- Notification `Mark` action while recording: appends a `# --- BOOKMARK HH:mm:ss ---` marker to every active recording; the viewer highlights markers and jumps between them.
- Auto-stop recording on crash (off by default): when a recorded app crashes, recording stops after a 2 second grace so trailing stack frames flush.
- Logcat buffer selector (Main, System, Crash, Events, Radio; default Main + System + Crash, never empty): strict `-b` whitelist in the capture command, capture restarts when changed.
- Quick Settings tile: shows Active / Paused / Off / Access needed and toggles pause/resume, starts capture, or opens the app when access is missing.
- Repeat-error notice: a calm banner appears when an error tag repeats 20+ times in 60 seconds or StrictMode fires; tapping filters to that tag. No notifications.
- Colored severity rail on the right edge of log lists (40+ lines): coral error ticks, ochre warning ticks, and the current scroll position.
- Highlight-only search mode in the filter modal: keep surrounding rows visible, tint matches, and step through matches.
- Soft wrap and compact view toggles (persisted, surfaced in the filter modal): turn wrapping off to keep stack frames aligned; compact hides timestamps to widen the message column.
- Hide or mute noisy tags: `Hide tag` in the log details sheet and a Hidden tags section with dismissible chips in the filter modal; hidden tags persist per filter and in saved presets.
- Pretty-printed JSON in log details: messages containing valid JSON get a Raw/Formatted toggle.
- Saved filter presets (up to 12, stored locally): save the current filter with a name, apply in one tap, delete; plus `Filter from this line` in the log details sheet.
- Process restart markers: when a single-app log stream changes PID, a quiet `Process PID changed` divider row appears (interleaved multi-process tagging is ignored).
- Incident records keep the app label and app version from crash time (Room migration 1 to 2, non-destructive), even if the app is later uninstalled; incidents first seen in the current app version with 3 or fewer occurrences get a `NEW` badge.

### Changed

- Saved screen cards: row layout with time window, line count and filter summary, bare expand chevron, and an always-visible `View` / `Export` / `Delete` action row.
- Settings storage card: single hero card with a split hollow tube showing saved vs incident bytes and counts.
- Release build command now reads the buffer whitelist from Settings; logcat runs with explicit validated `-b` flags when a non-default set is chosen.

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
- Saved screen with `Today` / `Yesterday` / day section headers, file and disk-use totals, active recordings pinned on top with a live 2x2 status grid (`STARTED`, `ELAPSED`, `SIZE`, `LINES` or `FILTER`) and a size tube, expandable cards with dotted detail rows (window, duration, content, status, filter), and plain `.log` or `.zip` export (optional device info, off by default) with confirmation before delete.
- Local crash, ANR, and native signal grouping in Room with bounded excerpts (`127` lines / `64 KiB` max), real app icons, optional private alerts, and delete confirmation dialogs.
- Three-slide onboarding (with inline ADB fallback setup) and a nine-step guided tour across Apps, App logs, and Settings, both replayable from Settings.
- Settings for Dynamic Material You or custom hex theme (`#FF8000` default), background capture (`Always on` or `While open`), pause on low battery, per-app memory line limit (`1,000` / `2,000` / `5,000`), max recording size, crash notifications, device info in exports, and storage cleanup.
- Developer screen opened with five quick taps on the `Log Scoped` header (live capture diagnostics, `PID / TID` toggle, verbose local diagnostics, exports, and crash recovery test).
- Isolated dark-red crash recovery screen with `Share crash log`, `Restart Log Scoped`, and confirmed `Clear all app data`.
- Zero `INTERNET`, `ACCESS_NETWORK_STATE`, or `RECEIVE_BOOT_COMPLETED` permissions.
