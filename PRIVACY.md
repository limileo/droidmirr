# Privacy

Droidmirr is designed for local Android-to-Mac screen sharing.

## Current Data Flow

- The Mac receiver starts a local service on the user's machine.
- The Android sender scans a QR code displayed by the Mac receiver.
- Screen video is sent from Android to the Mac receiver over the local network using WebRTC.
- No cloud relay is required for the current MVP.
- No account is required.

## Permissions

### Android

The Android app may request:

- Camera permission: used only to scan the receiver QR code.
- Screen capture permission: requested through Android's system MediaProjection dialog.
- Foreground service notification permission or behavior, depending on Android version.
- Network access: required for local WebSocket signaling and WebRTC transport.

### macOS

The macOS receiver may require:

- Local network access.
- Firewall permission to accept incoming local connections.

## What Is Not Collected

The current open-source MVP does not include:

- User accounts.
- Cloud analytics.
- Remote screen relay.
- Persistent screen recording storage.
- Remote control input capture.

## Logs and Diagnostics

Droidmirr includes local diagnostics to help users understand connection state, such as whether the Mac viewer, Android sender, and video track are connected. These diagnostics are local UI state and are not uploaded by the app.

## Future Changes

If future versions add update checks, crash reporting, telemetry, cloud relay, or account features, this document should be updated before release.
