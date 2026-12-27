<div align="center">

<br/>

<img src="fastlane/metadata/android/en-US/images/icon.png" width="180" alt="Log Scoped Icon"/>

<h1>Log Scoped</h1>

*Per-app Android logcat viewer using Shizuku or ADB. Offline, no internet permission.*

<br/>

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-orange.svg?style=flat-square)](https://www.gnu.org/licenses/agpl-3.0) [![Android](https://img.shields.io/badge/Platform-Android_8.0%2B-orange.svg?style=flat-square&logo=android&logoColor=white)](https://developer.android.com) [![No Internet](https://img.shields.io/badge/Internet_Permission-NONE-brightgreen.svg?style=flat-square)](PRIVACY.md) [![Releases](https://img.shields.io/badge/Releases-GitHub-brightgreen.svg?style=flat-square)](../../releases)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-Support_Development-FF5E5B.svg?style=flat-square&logo=kofi&logoColor=white)](https://ko-fi.com/andromedvn)

<br/>

Log Scoped is free with no ads and no locked features. If it's been useful to you, your support is what keeps the updates and more projects coming: **[ko-fi.com/andromedvn](https://ko-fi.com/andromedvn)**, or alternatively tell a friend.

<br/>

[Privacy Policy](PRIVACY.md) · [Third-Party Notices](THIRD_PARTY_NOTICES.md) · [Report a Bug](../../issues) · [Request a Feature](../../issues) · [Releases](../../releases)

</div>

---

## What is Log Scoped?

Log Scoped reads the Android logcat stream for one app at a time, so you can see what that app is actually doing: crashes, ANRs, native signals, or ordinary debug lines. You can also watch a combined view of log activity across the whole phone, group repeated problems into incidents, and save any stretch of logs to a file.

Everything happens on the phone. The app has no internet permission, so log lines cannot leave the device, and there are no accounts, servers, or analytics to send them to anyway.

<p align="center">
  <table>
    <tr>
      <td align="center"><img src="docs/screenshots/01-apps.png" alt="Installed apps screen" width="220"><br><b>Installed apps</b></td>
      <td align="center"><img src="docs/screenshots/02-app-logs.png" alt="App logs screen" width="220"><br><b>App logs</b></td>
      <td align="center"><img src="docs/screenshots/03-live-logs.png" alt="Live logs screen" width="220"><br><b>Live logs</b></td>
    </tr>
    <tr>
      <td align="center"><img src="docs/screenshots/04-developer.png" alt="Developer diagnostics screen" width="220"><br><b>Developer diagnostics</b></td>
      <td align="center"><img src="docs/screenshots/05-settings.png" alt="Settings screen" width="220"><br><b>Settings</b></td>
    </tr>
  </table>
</p>

---

## Table of Contents

- [How It Works](#how-it-works)
- [Features](#features)
- [Data Model & Storage](#data-model--storage)
- [Verify the APK](#verify-the-apk)
- [Log Access Setup](#log-access-setup)
- [Building from Source](#building-from-source)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Contributing](#contributing)
- [FAQ](#faq)
- [License](#license)

---

## How It Works

Android writes app diagnostics to its system log, and Log Scoped parses that stream into plain rows on the phone. Each app you open gets its own rolling memory buffer (1,000, 2,000, or 5,000 lines per app, your choice in Settings), and a separate Live logs view shows system and app lines together across the whole phone. Save logs copies what is currently in memory, while Record writes the stream continuously to a file under a size cap you pick (32 to 256 MiB, 64 MiB by default), so nothing is lost when the buffer rolls over.

```text
Android logd -> LogcatStream -> LiveLogRepository / IncidentDetector / RecordingController -> UI & Saved
```

---

## Features

- **Per-app logs.** Open any installed app and read its log stream, with a `Waiting` state before the first line and a `Live` indicator once output starts.
- **Live logs.** A combined view of system and app lines from across the phone, with per-app memory limits and a global RAM cap.
- **Filters.** Level pills (`All`, `W+`, `Err`), jump to latest error, and a searchable tag filter with a case-sensitive toggle.
- **Feed controls.** Copy up to 180 KiB of the newest lines, pause with a backlog count, clear with a 5-second undo, and tap any line to inspect it (timestamp, PID/TID, UID).
- **Incidents.** Java crashes, native signals, and ANRs are grouped with bounded excerpts and stored locally in Room, capped at 10 occurrences per group, 100 groups, and a 16 MiB excerpt budget.
- **Recordings.** Capture a stream to a file for as long as you like, with a selectable size cap and automatic recovery of interrupted recordings after a restart.
- **Saved files.** A date-grouped list (`Today`, `Yesterday`, or the day) under file and disk-use totals, with active recordings pinned on top showing live elapsed time, size against the cap, and a progress tube. Tap any card to expand dotted detail rows (window, duration, content, status, filter), rename the file, and export as plain `.log` or a ZIP with optional device info (off by default). Import external `.log`, `.txt`, or `.zip` files with hard size and entry guards.
- **Saved log viewer.** Open any saved file in the app, with the same rows, filters, search, and copy behavior as the live feed; large files load in bounded chunks; select a range of lines to copy it or save it as a new snapshot; bookmark markers get their own jump control.
- **Privacy scrubber.** An optional redaction pass for exports and the Copy as Markdown button masks emails, auth headers, key-value secrets, and IP addresses, with a preview of the result before you share anything.
- **Capture controls.** A Quick Settings tile shows capture state and toggles it; a notification `Mark` action bookmarks the recording; an optional setting stops recording when the recorded app crashes; the logcat buffer whitelist (Main, System, Crash, Events, Radio) is enforced with strict `-b` flags.
- **Reading tools.** Hide noisy tags, save filter presets (up to 12), highlight-only search with match stepping, soft-wrap and compact toggles, a colored severity rail on long lists, pretty-printed JSON in log details, process-restart (PID change) markers, and a calm repeating-error banner.
- **Onboarding and tour.** A three-slide onboarding covers log access, and a nine-step tour walks through Apps, an app log screen, and Settings. Both replay from Settings.
- **Theme.** Dynamic Material You or a custom palette from any hex seed, `#FF8000` by default.
- **Developer diagnostics.** Five quick taps on the apps header open live capture diagnostics, PID/TID display, verbose local logs, exports, and a crash recovery test.

---

## Data Model & Storage

### Room database (incident history)

| Table | Stores |
|---|---|
| `incident_groups` | One row per deduplicated incident: type (Java, Native, ANR), signature, app, counters, timestamps |
| `incident_occurrences` | One row per time the incident happened, with a path to its bounded excerpt file |

### Files

| Path | Stores |
|---|---|
| `files/recordings/` | Raw captured log lines, one file per recording |
| `files/occurrences/` | Bounded incident excerpts, one file per occurrence |
| `files/diagnostics/`, `files/crash_logs/` | Local diagnostic logs and crash recovery logs |
| `files/installed-packages-v1.tsv` | Cached UID and package name mapping only (no app labels or system flags) |
| `shared_prefs/app_settings.xml` | Settings (theme, buffer size, caps, toggles) |

All paths are inside the app's private storage. Uninstalling removes everything. The crash recovery screen also offers a one-tap clear-all.

---

## Verify the APK

Check the release APK yourself. These commands assume `app-release.apk` from the [Releases](../../releases) page.

```text
aapt dump permissions app-release.apk
```

The full permission list of the signed release APK:

```text
android.permission.QUERY_ALL_PACKAGES
android.permission.READ_LOGS
android.permission.FOREGROUND_SERVICE
android.permission.FOREGROUND_SERVICE_SPECIAL_USE
android.permission.POST_NOTIFICATIONS
android.permission.WAKE_LOCK
andromedvn.logscoped.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
moe.shizuku.manager.permission.API_V23
```

There is no `INTERNET`, no `ACCESS_NETWORK_STATE`, and no `RECEIVE_BOOT_COMPLETED`.

| Permission | Why it is there |
|---|---|
| `QUERY_ALL_PACKAGES` | The installed-app picker is the product's core purpose |
| `READ_LOGS` | Used only by the optional ADB fallback. Shizuku runs logcat under its own privileges |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps capture running when you leave the app, for `Always on` mode and active recordings |
| `POST_NOTIFICATIONS` | The capture notification and incident alerts |
| `WAKE_LOCK` | Pulled in by AndroidX WorkManager for export jobs |
| `andromedvn.logscoped.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added automatically by AndroidX for broadcast receivers |
| `moe.shizuku.manager.permission.API_V23` | Talking to Shizuku, only if you use Shizuku |

```text
keytool -printcert -jarfile app-release.apk
```

The first signed release, `v0.1.0`, is published on the [Releases](../../releases) page as `LogScoped-0.1.0.apk`. Its signing certificate:

```text
Owner: CN=Log Scoped, OU=andromedvn, O=Log Scoped
SHA-256: 58:47:9A:34:92:A0:AE:C3:DE:5B:65:49:D3:01:8C:FD:67:48:9E:CF:36:9E:90:81:2D:64:DA:A7:C2:A3:6D:8A
```

```text
sha256sum app-release.apk
```

The APK SHA-256 is listed on each GitHub release page. Release assets are named `LogScoped-<version>.apk` (for example `LogScoped-0.1.0.apk`), matching the release workflow.

Or decompile and search: `jadx app-release.apk` (or `apktool d app-release.apk`) and search the sources for `android.permission.INTERNET`, `HttpURLConnection`, `okhttp`, `retrofit`, and `firebase`. There are zero hits, because there is no network stack in the APK.

`PRIVACY.md` has the short version. The data stays in the paths listed under [Data Model & Storage](#data-model--storage) and nowhere else.

---

## Log Access Setup

Log Scoped needs one of two log access paths before it can read anything.

**Shizuku (recommended).** Install [Shizuku](https://shizuku.rikka.app), start it (wireless debugging or a PC), grant Log Scoped inside Shizuku, then tap the Shizuku pill in the app. Capture then runs inside a foreground service through Shizuku.

**ADB.** Enable wireless debugging on the phone, pair with your computer, and grant the permission once:

```bash
adb shell pm grant andromedvn.logscoped android.permission.READ_LOGS
```

The in-app ADB screen walks through this with a verify step. Your choice between Shizuku and ADB is remembered between launches.

---

## Building from Source

Requirements: Android Studio (or just the SDK + JDK 17), minSdk 26, compileSdk and targetSdk 36.

```bash
git clone https://github.com/andromedvn/LogScoped
cd LogScoped
./gradlew :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`. For a signed release build, create a keystore named `logscoped-release.jks` and a gitignored `key.properties` at the repo root (copy `key.properties.example`). A release build without them fails on purpose.

Full gate (tests, lint, both APKs):

```bash
./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease -PallowDebugSignedRelease=true --max-workers=2
```

---

## Tech Stack

- Kotlin, Coroutines, Compose state
- Jetpack Compose (BOM 2025.10.01), Material 3 with dynamic color and a custom seed-palette engine
- Room 2.7.2 for incident history
- [Shizuku](https://shizuku.rikka.app) 13.1.5 for privileged logcat without root
- AndroidX WorkManager for ZIP exports
- JUnit 5 + kotlin.test for the 100+ JVM unit tests

---

## Project Structure

```text
app/src/main/kotlin/andromedvn/logscoped/
  access/        Capture service, Shizuku + ADB backends, notification policy
  apps/          Installed-app source, registry, filters
  dev/           Developer-mode gate (five quick taps on the apps header)
  incidents/     Detector, Room storage, notifications, summary
  logs/          Stream, parser, decoder, live repository, feed state
  recordings/    Recording controller, exporter, device info, export worker
  ui/            Screens, components, theme, tour, onboarding, settings
  utils/         Local logger, external link helper
  MainActivity.kt, LogScopedApp.kt, CrashRecoveryActivity.kt
app/src/test/    JVM unit tests (one file per module)
app/src/debug/   Debug-only incident button
app/src/release/ No-op stub of the same button
fastlane/        F-Droid / Play metadata
.github/         CI and release workflows
docs/            Screenshots
```

---

## Contributing

Log Scoped does not accept pull requests. If something is broken or missing, open an issue: bug reports and feature requests are both welcome.

---

## FAQ

**Does it need root?** No. Shizuku or a one-time ADB grant stand in for the root-only `READ_LOGS` permission.

**Which Android version?** 8.0 and up (minSdk 26).

**Where do my logs go?** Nowhere. They stay in the app's private storage on the phone. The app has no internet permission, so it cannot send them anywhere even if it wanted to.

**Why do I need Shizuku or ADB at all?** Android protects other apps' log lines behind the `READ_LOGS` permission, which the system does not grant to normal apps directly. Shizuku and ADB are the two sanctioned ways to get it.

**Does capture drain the battery?** Not much. The app reads a text stream that Android already produces, and the heaviest part is writing files when you record. There is a pause-on-low-battery setting if you want capture to stop when the battery is nearly empty.

**Why are the logs gone after a reboot?** Android keeps the system log buffer in memory, so a reboot empties it. Log Scoped's own in-memory buffers empty too, because they are also just memory. Files you saved or recorded survive, and incident history survives in the local database.

**Can it export data?** Yes. Recordings and incidents export as plain files or ZIPs through the system share sheet.

**Who built this?** dvn ([andromedvn](https://github.com/andromedvn)), working solo. Log Scoped follows the same approach as my other app, [HAT](https://github.com/andromedvn/HAT): one developer, local-first, offline, no accounts.

---

## License

Log Scoped is licensed under the [GNU Affero General Public License v3.0](LICENSE). Third-party library notices are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

### Licensing for organisations

The AGPL is not an obstacle for most people: if you modify Log Scoped for
yourself, or run it for yourself, you are fine. It becomes a problem when an
organisation wants to build on Log Scoped without releasing its own source, or
wants to run a modified version as a network service: the AGPL then obliges
them to publish their corresponding source under the same terms.

If that does not work for you, a **commercial licence** is available. It permits
use in closed-source products and internal network deployments without a
disclosure obligation, and includes support from the maintainer.

Commercial licensing is negotiated directly. There is no in-app purchase or
commercial store listing. Log Scoped is distributed through GitHub Releases,
with F-Droid inclusion in progress. If you want to talk business about
licensing or acquisition, open an issue on this repository describing your use
case, or use the contact method on my [GitHub profile](https://github.com/andromedvn).

The repository's `LICENSE` stays AGPL-3.0. A commercial licence is granted per
organisation, as a separate agreement; it is not a relicensing of the project.
