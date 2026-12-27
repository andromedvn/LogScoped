# Privacy Policy

Log Scoped (package `andromedvn.logscoped`) reads Android logs on your phone and keeps everything local.

Contact: andromedvn@proton.me

## What Log Scoped does

Log Scoped reads `logcat` output for the apps you pick. Reading happens through Shizuku, or through an ADB `READ_LOGS` grant that you run yourself from a computer. Everything the app sees stays on the phone. There is no `INTERNET` permission and no `ACCESS_NETWORK_STATE` permission, so no code in the app can open a network connection.

## What is stored, and where

Everything below lives in the app's private storage (`/data/data/andromedvn.logscoped/`):

- `files/installed-packages-v1.tsv`: cached UID and package name mapping only (no app labels or system flags).
- In-memory buffers: recent log lines per app, RAM only. `Always on` capture keeps recent lines for active apps (up to 30 apps / 16 MiB total RAM) and for the combined Live logs stream. Nothing is written to storage until you save or record.
- `databases/incidents.db`: crash and ANR groups and occurrence records (Room).
- `files/occurrences/<uuid>.log`: one excerpt file per saved incident occurrence.
- `files/recordings/<id>.log` and `<id>.meta`: file recordings and their metadata.
- `shared_prefs/app_settings.xml`: your settings.
- `files/diagnostics/`: optional diagnostic event lines (off by default).
- `files/crash_logs/`: local crash log files for the recovery screen.

Backups are fully disabled: `android:allowBackup="false"`, `fullBackupContent="false"`, and `data_extraction_rules.xml` excludes every domain (including direct-boot `device_*` domains) for both cloud backup and device transfer.

## Permissions

Exact output of `aapt dump permissions` on the release build:

| Permission | Source | Why it is there |
|---|---|---|
| `QUERY_ALL_PACKAGES` | app manifest | The installed-app picker is the product's core purpose. |
| `READ_LOGS` | app manifest | Used only by the optional ADB fallback. Shizuku runs logcat under its own privileges. |
| `FOREGROUND_SERVICE` | app manifest | Keeps the capture service alive while you record. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | app manifest | The capture service uses the `specialUse` foreground type. |
| `POST_NOTIFICATIONS` | app manifest | Shows the capture notification and optional crash alerts. |
| `WAKE_LOCK` | merged from WorkManager | Keeps export work reliable while a ZIP is written. |
| `moe.shizuku.manager.permission.API_V23` | merged from the Shizuku SDK | Talk to the Shizuku server. |
| `andromedvn.logscoped.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | merged, signature-scoped | AndroidX internal guard for non-exported receivers. Other apps cannot request it. |

Two permissions that AndroidX libraries merge in are stripped with `tools:node="remove"` because Log Scoped never uses them: `ACCESS_NETWORK_STATE` and `RECEIVE_BOOT_COMPLETED`.

## Who can read the logs

Any app can write lines into the system log. Other apps' log lines can contain their own identifiers or secrets. When you export logs, review the content before you share it. The system log buffer itself is readable by Shizuku (which runs as shell or root, with your approval) and by ADB when you grant `READ_LOGS`.

## Device metadata in exports

ZIP exports can include device info (Android version, device model, Log Scoped version). This is off by default; changing it in Settings or the export dialog saves your preference for future ZIP exports.

## How to delete your data

All of these happen inside the app, instantly, on-device:

1. **Clear** in the top bar of App logs or Live logs wipes that app's memory buffer (with a 5 second UNDO pill).
2. **Delete** on a saved file in the Saved screen removes that recording.
3. **Delete saved files** in Settings removes every saved recording.
4. **Delete group** on an incident removes that group and its excerpt files.
5. **Delete all** on the Incidents screen removes every incident group and excerpt.
6. **Clear diagnostic logs** in Developer settings removes crash and diagnostic log files.
7. **Clear all app data** on the red crash recovery screen wipes every file listed above, the database, and your settings.

Uninstalling the app removes all of it as well.

Incident excerpts are pruned automatically so history cannot grow without limit: at most 10 occurrences per incident group, 100 groups in total, and a 16 MiB byte budget across all excerpt files. The oldest entries and their files are removed first.

## Why the data is not encrypted

Data at rest is stored as plaintext inside the app's private directory. That is a deliberate trade-off, not an oversight. Android sandboxes each app's private storage with per-app Linux user IDs, so no other app can read these files. Cloud backup, device transfer, and direct-boot extraction are disabled for this app in the manifest and backup rules. The app has no internet permission, so it cannot send data anywhere. And anyone who obtains the privileges needed to bypass all of that (root or adb) can read the system logcat buffer directly, which already contains everything Log Scoped stores, so encrypting the copies would add no real protection.

On Android 8 and 9 (API 28 and below), any app in the foreground can read the system clipboard, so log lines you copy out of Log Scoped could be observed by another app until you copy something else. Android 10 and later restrict clipboard reading to the app holding keyboard focus, which closes that gap.

## Imports, the Quick Settings tile, and redaction

Imported log files (`.log`, `.txt`, `.zip`) are read through the system document picker, kept inside the app's private storage, and never leave the phone. Zip archives are read in memory with hard caps (64 MiB uncompressed, 16 entries) and entry-name traversal is rejected, so a malicious archive cannot write outside the app or exhaust storage.

The Quick Settings tile only shows local capture state and starts, pauses, or stops capture. It stores nothing and talks to nothing but this app.

The optional redaction toggle in export dialogs and the Copy as Markdown button masks common secret patterns (emails, auth headers, `token=`-style values, IP addresses) before anything is written or copied. It runs on-device with fixed patterns, is honest about being a best-effort mask, and defaults to off so raw exports stay raw.

## Children

Log Scoped is a developer tool. It is not directed at children and collects nothing from anyone, child or adult.

## Changes

Any change to this policy will be described in the release notes of the version that ships it.
