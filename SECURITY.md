# Security Policy

## Reporting

Email andromedvn@proton.me with the words "Log Scoped security" in the subject. Include the app version, the Android version, the device model, and steps to reproduce. Attach a redacted crash or diagnostic log if you have one; replace any text you do not want to share before sending.

## Scope

Log Scoped has no `INTERNET` permission and no `ACCESS_NETWORK_STATE` permission, so it exposes no network attack surface. The security-relevant boundaries are:

- The Shizuku connection (only the Shizuku server talks to the app).
- The ADB `READ_LOGS` grant you run yourself.
- Exported files you choose to share.

## Data at rest

Stored data (the incident database and excerpt files) is plaintext inside the app's private directory, and that is deliberate. Android's per-app sandbox already blocks other apps from reading it, cloud backup and device transfer are disabled, and the app has no internet permission so it cannot send anything anywhere. Encryption would not raise the bar against root or adb, because either of those can read the system logcat buffer directly, which already contains everything the app stores. Incident history is also bounded (10 occurrences per group, 100 groups, a 16 MiB excerpt budget), so a hostile app cannot inflate local storage indefinitely through the log stream.

## Surface area notes

- The Quick Settings tile service is exported (Android requires it) but is protected by the system's `BIND_QUICK_SETTINGS_TILE` permission and only toggles local capture or opens the app. It stores and transmits nothing.
- Imported files (`.log`, `.txt`, `.zip`) are read through the system document picker, stay on-device, and pass hard guards: 64 MiB total uncompressed cap, 16 archive entries max, entry-name path traversal rejected, and mid-read abort when an archive inflates past the cap.
- The optional redaction pass for exports and Markdown copies runs entirely on-device with fixed patterns (emails, auth headers, key-value secrets, IP addresses). It masks common patterns only; review anything before sharing it.

## What to expect

This is a personal project. Reports get a reply when possible, and fixes land in the next release. Please do not open public issues for anything that exposes other users' log content.
