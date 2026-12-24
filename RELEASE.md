# Release Guide (owner)

## 1. Create a dedicated release key

Never reuse the HAT key. Run this from the repository root:

```bash
keytool -genkeypair -v -keystore logscoped-release.jks -alias logscoped -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Log Scoped, OU=andromedvn, O=Log Scoped"
```

Back up `logscoped-release.jks` and both passwords in two offline places. Losing the key means no ever update for existing installs.

## 2. Add key.properties (never commit it)

Copy `key.properties.example` to `key.properties` at the repo root and fill in the real passwords. The file is gitignored. Without it, `assembleRelease` fails closed with a clear error; a debug-signed release APK cannot be updated later (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`).

## 3. Build and verify

```bash
./gradlew :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease --max-workers=2
aapt dump permissions app/build/outputs/apk/release/app-release.apk
keytool -printcert -jarfile app/build/outputs/apk/release/app-release.apk
sha256sum app/build/outputs/apk/release/app-release.apk
```

On Windows PowerShell, `sha256sum` can be replaced with `certutil -hashfile app/build/outputs/apk/release/app-release.apk SHA256`.

Confirm the permission list matches the table in `README.md` and `PRIVACY.md`, and that `INTERNET`, `ACCESS_NETWORK_STATE`, and `RECEIVE_BOOT_COMPLETED` are absent.

## 4. Device QA first

Install the signed release APK on your phone. A signed release APK cannot install over an existing debug APK: uninstall the debug build once first. Then walk the full app: onboarding, tour, access screens, feed, filter modal, incidents, saved, settings, developer screen, and the crash recovery screen.

## 5. Publish

Put the real SHA-256 fingerprint of the release certificate into `README.md`, then create a GitHub Release with the APK and the changelog text from `CHANGELOG.md`. Only publish after device QA passes.

## 6. CI

`.github/workflows/ci.yml` runs the full gate with `-PallowDebugSignedRelease=true` on every push to `main` and every pull request, then fails if the release APK gains `INTERNET`, `ACCESS_NETWORK_STATE`, or `RECEIVE_BOOT_COMPLETED`.
