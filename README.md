<div align="center">

<br/>

<img src="fastlane/metadata/android/en-US/images/icon.png" width="180" alt="Log Scoped Icon"/>

# Log Scoped

*Per-app Android logcat viewer using Shizuku or ADB. Offline, no internet permission.*

<br/>

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-orange.svg?style=flat-square)](https://www.gnu.org/licenses/agpl-3.0) [![Android](https://img.shields.io/badge/Platform-Android_8.0%2B-orange.svg?style=flat-square&logo=android&logoColor=white)](https://developer.android.com) [![Kotlin](https://img.shields.io/badge/Language-Kotlin-orange.svg?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org) [![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-orange.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![No Internet](https://img.shields.io/badge/Internet_Permission-NONE-brightgreen.svg?style=flat-square)](PRIVACY.md) [![No Tracking](https://img.shields.io/badge/Tracking-ZERO-brightgreen.svg?style=flat-square)](PRIVACY.md) [![No Cloud](https://img.shields.io/badge/Cloud-NONE-brightgreen.svg?style=flat-square)](PRIVACY.md) [![Releases](https://img.shields.io/badge/Releases-GitHub-brightgreen.svg?style=flat-square)](../../releases)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-Support_Development-FF5E5B.svg?style=flat-square&logo=kofi&logoColor=white)](https://ko-fi.com/andromedvn)

<br/>

Log Scoped will always be free with no ads and no locked features. If it's been useful to you, your support is what keeps the updates and more projects coming: **[ko-fi.com/andromedvn](https://ko-fi.com/andromedvn)**, or alternatively tell a friend.

<br/>

[Privacy Policy](PRIVACY.md) · [Third-Party Notices](THIRD_PARTY_NOTICES.md) · [Report a Bug](../../issues) · [Request a Feature](../../issues) · [Releases](../../releases)

</div>

---

## What is Log Scoped?

Log Scoped shows you what an app is doing right now, in its own words. Pick an installed app and read its live logcat stream: crashes, ANRs, native signals, or plain debug lines. Incidents are grouped and stored locally, and any stretch of logs can be recorded to a file or exported as a ZIP.

There are no accounts. No servers. No analytics. Log Scoped has no internet permission at all, so logs can not leave the device even by accident. Everything lives in local files and a local database. You own it completely.

This is the full source code.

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
- [What Was Removed and Why](#what-was-removed-and-why)
- [Data Model & Storage](#data-model--storage)
- [Privacy & Security](#privacy--security)
- [Log Access Setup](#log-access-setup)
- [Building from Source](#building-from-source)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Contributing](#contributing)
- [FAQ](#faq)
- [License](#license)

---

## How It Works

Android already writes every app's diagnostics to its system log. Log Scoped reads that stream for the one app you picked, decodes it into plain rows, and keeps a rolling in-memory buffer for the live view. A detector watches the same stream for crash, ANR, and native signal patterns, and files what it finds into local incident groups. A recorder can copy the stream to a file for as long as you let it.

The flow looks like this:

```text
Android logd -> LogcatStream -> LiveLogRepository / IncidentDetector / RecordingController -> UI & Saved
```

Capture runs through [Shizuku](https://shizuku.rikka.app) when available, or through the ADB `READ_LOGS` grant when it is not. Both paths run `logcat` locally and parse the output on the phone. Nothing is uploaded, because nothing can be: the app has no `INTERNET` permission.

---

## Features

**Per-app live logs.** Open any installed app and watch its log lines arrive in real time, with a calm `Waiting` state before the first line and a pulsing `Live` pill once the stream is moving. Level pills (`All`, `W+`, `Err`) and jump-to-latest-error get you to the interesting lines.

**Searchable filter modal.** Filter by tag (with search), free text, and a case-sensitive toggle. The Filter button is pinned to the right side of the console row so it never moves.

**Incident grouping.** Java crashes, native signals, and ANRs are detected, deduplicated, and grouped with bounded excerpts. History is stored locally in a Room database. A debug-only button on developer builds can create a synthetic incident for testing.

**Recording with no time limit.** Record a stream to a file for minutes or hours. A storage cap (selectable in Settings, 64 MiB by default) is the only ceiling, and interrupted recordings are recovered after a restart.

**Export.** Export any recording or incident as a plain `.log`/`.txt` or as a ZIP with a manifest, the incident excerpt, and optional device info.

**Onboarding and tour.** A three-page onboarding explains log access, and a nine-step guided tour walks through the apps screen on first run.

**Theme.** Dynamic Material You on Android 12+, or a custom palette derived from any hex seed. The default seed is `#FF8000`.

---

## What Was Removed and Why

Log Scoped shipped with features it no longer has. They are listed here so nobody goes looking for them, and so the reasoning stays on the record.

**AI upload (OpenAiReportClient).** An early build could send incident text to an AI service for a summary. It is gone because the whole point of the app is that logs never leave the phone. The `INTERNET` permission was removed with it.

**Access simulator.** A policy that generated fake log lines and fake incidents to demo the UI. It is gone because demo data looked real. A debug-only incident button covers the same testing need honestly.

**Active filter chip.** The apps list had a fifth chip for apps with active recordings. The recording pill on each card already showed that, so the chip said nothing new.

**Redundant USER badge.** App cards carried a badge restating that the list was user apps. The list is already filtered by the chips above it.

**Time chip inside rolling memory.** The live feed had a time-range chip. The in-memory buffer keeps only recent lines by design, so a time range had almost nothing to act on and the results were misleading.

**Generic incident summary fallback.** Incident details used to show a generic generated paragraph when no excerpt existed. Now they show the real lines, or nothing.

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
| `files/installed-packages-v1.tsv` | Cached installed-app list |
| `shared_prefs/app_settings.xml` | Settings (theme, buffer size, caps, toggles) |

All paths are inside the app's private storage. Uninstalling removes everything. The crash recovery screen also offers a one-tap clear-all.

---

## Privacy & Security

### Don't take my word for it.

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
android.permission.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
moe.shizuku.manager.permission.API_V23
```

There is no `INTERNET`, no `ACCESS_NETWORK_STATE`, and no `RECEIVE_BOOT_COMPLETED`. `QUERY_ALL_PACKAGES` is the installed-app picker doing its job; `READ_LOGS` is what lets `logcat` read other apps' lines; the Shizuku permission is only used if you use Shizuku.

```text
keytool -printcert -jarfile app-release.apk
```

SHA-256 certificate fingerprint of the release signature:

```text
<INSERT_REAL_SHA256_AFTER_SIGNING>
```

```text
sha256sum app-release.apk
```

The APK SHA-256 is listed on each GitHub release page.

Or decompile and search: `jadx app-release.apk` (or `apktool d app-release.apk`) and search the sources for `INTERNET`, `okhttp`, `retrofit`, and `firebase`. There are zero hits, because there is no network stack in the APK.

### What each permission does

| Permission | Why it is there |
|---|---|
| `QUERY_ALL_PACKAGES` | The installed-app picker is the product's core purpose |
| `READ_LOGS` | Grants `logcat` access to other apps' lines (via Shizuku or ADB) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps capture running while you read the feed |
| `POST_NOTIFICATIONS` | The capture notification and incident alerts |
| `WAKE_LOCK` | Pulled in by AndroidX WorkManager for export jobs |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Added automatically by AndroidX for broadcast receivers |
| `moe.shizuku.manager.permission.API_V23` | Talking to Shizuku, only if you use Shizuku |

`PRIVACY.md` has the short version. The data stays in the paths listed under [Data Model & Storage](#data-model--storage) and nowhere else.

---

## Log Access Setup

Log Scoped needs one of two log access paths before it can read anything.

**Shizuku (recommended).** Install [Shizuku](https://shizuku.rikka.app), start it (wireless debugging or a PC), grant Log Scoped inside Shizuku, then tap the Shizuku pill in the app. Capture then runs inside a foreground service through Shizuku.

**ADB.** Enable wireless debugging on the phone, pair with your computer, and grant the permission once:

```bash
adb shell pm grant andromedvn.logscoped android.permission.READ_LOGS
```

The in-app ADB screen walks through this with a verify step.

---

## Building from Source

Requirements: Android Studio (or just the SDK + JDK 17), minSdk 26, targetSdk from the build files.

```bash
git clone https://github.com/andromedvn/LogScoped
cd LogScoped
./gradlew :app:assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`. For a signed release build, create a keystore and `key.properties` as described in [RELEASE.md](RELEASE.md). A release build without a keystore fails on purpose.

Full gate (tests, lint, both APKs):

```bash
./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease -PallowDebugSignedRelease=true --max-workers=2
```

---

## Tech Stack

- Kotlin, Coroutines, Flow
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
  utils/         Local logger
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

**Can it export data?** Yes. Recordings and incidents export as plain files or ZIPs through the system share sheet.

**Who built this?** dvn ([andromedvn](https://github.com/andromedvn)). Log Scoped is built the same way as [HAT](https://github.com/andromedvn/HAT): local-first, offline, no accounts.

---

## License

Log Scoped is licensed under the [GNU Affero General Public License v3.0](LICENSE). Third-party library notices are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
