# Architecture

Droidmirr has two primary runtime components.

## macOS Receiver

The desktop app is a Tauri application. It contains:

- A Rust local server.
- A web-based receiver UI served from the local server.
- WebSocket signaling.
- WebRTC viewer logic.
- macOS packaging, signing, and notarization configuration.

The receiver listens on port `39281`.

## Android Sender

The Android app contains:

- QR scanner flow.
- Session parsing.
- Android MediaProjection screen capture.
- WebRTC sender logic.
- Foreground service handling for screen sharing.

## Pairing Flow

1. macOS receiver creates a session ID and token.
2. macOS receiver displays a QR code containing the local signaling URL and session data.
3. Android scans the QR code.
4. Android joins the signaling session as sender.
5. macOS joins as viewer.
6. Android sends a WebRTC offer.
7. macOS answers and displays the incoming video track.

## Trust Boundary

The current MVP assumes devices are on a trusted local network. It is not designed as a public internet service.
