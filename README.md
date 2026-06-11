# Droidmirr Screen

Wireless Android screen sharing to macOS, built for local demos, meetings, classrooms, and product walkthroughs.

Droidmirr keeps the workflow intentionally small: open the Mac receiver, scan a QR code on Android, approve screen sharing, and present. No account, no cloud relay, no remote control.

> Current status: early public beta. The core Android-to-Mac screen sharing flow works, but compatibility and polish are still improving.

## Highlights

- Android screen sharing to a native macOS desktop receiver.
- Local Wi-Fi transport with QR-code pairing.
- No remote account and no cloud relay.
- Quality presets for different network conditions.
- macOS fullscreen presentation mode.
- Receiver address selection for Macs with multiple network interfaces.
- Diagnostics panel for pairing and connection status.
- Dark/light mode and English/Chinese UI.
- Signed release workflow for macOS and Android.

## What Droidmirr Is Not

- Not a remote-control tool.
- Not a cloud meeting service.
- Not an audio streaming product yet.
- Not designed for public internet traversal or cross-network NAT scenarios.

## Project Structure

```text
.
├── android/       Android sender app using MediaProjection + WebRTC
└── desktop/       Tauri macOS receiver app and local signaling server
```

The desktop app starts a local receiver service on port `39281`. The Android app scans the QR code, joins the session, and sends the captured screen as a WebRTC video track.

## Quick Start

### macOS Receiver

Requirements:

- macOS 12+
- Rust toolchain
- Node.js
- Xcode command line tools

```bash
cd desktop
npm install
npm run dev
```

The receiver UI opens as a Tauri app and listens on port `39281`.

If files under `desktop/public/` change, restart `npm run dev`. These assets are embedded into the Rust server with `include_str!`.

### Android Sender

Requirements:

- Android Studio
- Android device, Android 8.0+

Open `android/` in Android Studio, sync Gradle, and run the `app` target on a real device. A real device is required because Android screen capture uses the system `MediaProjection` permission flow.

## Recommended Demo Network

For the most reliable demo:

1. Enable hotspot on the Android phone.
2. Connect the Mac to that hotspot.
3. Start Droidmirr on macOS.
4. Select the active Wi-Fi/hotspot receiver address.
5. Scan the QR code with the Android app.

Guest, hotel, school, and corporate Wi-Fi networks often block device-to-device traffic.

## Release Builds

### macOS

```bash
cd desktop
npm run build
```

Release output:

```text
desktop/src-tauri/target/release/bundle/macos/Droidmirr.app
desktop/src-tauri/target/release/bundle/dmg/Droidmirr_0.1.0_aarch64.dmg
```

For public distribution, use a Developer ID Application certificate and Apple notarization.

The helper script is included:

```bash
cd desktop
cp .env.notarize.example .env.notarize
# Fill in your Apple notarization credentials.
./scripts/notarize-mac.sh
```

Do not commit `.env.notarize`, Apple API keys, certificates, or private signing material.

### Android

Debug builds are for local testing only.

For release signing:

```bash
cd android
cp keystore.properties.example keystore.properties
# Fill in your local signing values.
./gradlew assembleRelease
```

Release APK output:

```text
android/app/build/outputs/apk/release/app-release.apk
```

Do not commit `keystore.properties`, `.jks`, or `.keystore` files.

## Privacy Model

Droidmirr is designed around local-network screen sharing:

- No account is required.
- No remote server is required for the current MVP.
- Screen video is sent from the Android device to the Mac receiver on the local network.
- The Android app requests camera permission only for QR scanning.
- The Android app requests screen capture permission through Android's system MediaProjection dialog.

See [PRIVACY.md](PRIVACY.md) for details.

## Roadmap

- Improve Android device compatibility.
- Add clearer connection recovery states.
- Add release update checks.
- Add Windows receiver exploration.
- Investigate internal audio capture as an optional experimental feature.
- Improve automated tests around signaling and session lifecycle.

## Contributing

Issues and focused pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md) first.

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
