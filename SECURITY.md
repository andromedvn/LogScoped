# Security Policy

## Reporting

Email andromedvn@proton.me with the words "Log Scoped security" in the subject. Include the app version, the Android version, the device model, and steps to reproduce. Attach a redacted crash or diagnostic log if you have one; replace any text you do not want to share before sending.

## Scope

Log Scoped has no `INTERNET` permission and no `ACCESS_NETWORK_STATE` permission, so it exposes no network attack surface. The security-relevant boundaries are:

- The Shizuku connection (only the Shizuku server talks to the app).
- The ADB `READ_LOGS` grant you run yourself.
- Exported files you choose to share.

## What to expect

This is a personal project. Reports get a reply when possible, and fixes land in the next release. Please do not open public issues for anything that exposes other users' log content.
