# Contributing

Thanks for your interest in Droidmirr.

This project is intentionally small and presentation-focused. Contributions that improve reliability, device compatibility, diagnostics, packaging, or documentation are especially welcome.

## Before You Start

Please check existing issues first. If the change is large, open an issue to discuss the direction before sending a pull request.

## Development Setup

### Desktop

```bash
cd desktop
npm install
npm run dev
```

### Android

Open `android/` in Android Studio and run the `app` target on a real Android device.

## Pull Request Guidelines

- Keep changes focused.
- Avoid broad refactors unless they are necessary for the issue.
- Do not commit build artifacts.
- Do not commit signing keys, passwords, profiles, certificates, or local machine paths.
- Include a short description of how you tested the change.

## Areas That Need Help

- Android device compatibility.
- WebRTC connection reliability.
- Better diagnostics and user-facing recovery states.
- macOS packaging and release automation.
- Accessibility and localization improvements.
- Documentation and reproducible test cases.

## Code Style

Prefer the existing style in each subproject:

- Android: Kotlin + Android platform APIs.
- Desktop: Rust backend with Tauri, HTML/CSS/JS frontend.
