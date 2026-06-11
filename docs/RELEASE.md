# Release Checklist

This checklist is for maintainers preparing a public release.

## macOS

1. Confirm version in `desktop/src-tauri/tauri.conf.json`.
2. Build:

   ```bash
   cd desktop
   npm run build
   ```

3. Notarize:

   ```bash
   source .env.notarize
   ./scripts/notarize-mac.sh
   ```

4. Verify:

   ```bash
   spctl -a -vvv -t open src-tauri/target/release/bundle/dmg/Droidmirr_0.1.0_aarch64.dmg
   ```

## Android

1. Confirm `versionCode` and `versionName` in `android/app/build.gradle.kts`.
2. Confirm `android/keystore.properties` exists locally and is not committed.
3. Build:

   ```bash
   cd android
   ./gradlew assembleRelease
   ```

4. Verify:

   ```bash
   apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
   ```

## Manual Smoke Test

- Install and open the macOS receiver.
- Install and open the Android sender.
- Scan QR code.
- Start screen sharing.
- Test Smooth, Standard, and High quality presets.
- Test fullscreen and exit fullscreen.
- Test stop sharing.
- Test English and Chinese UI.
- Test About dialog links.

## Release Notes

Include:

- Version number.
- Download links.
- Compatibility notes.
- Known limitations.
- Upgrade notes if signing identity or app identifiers changed.
