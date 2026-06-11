# Security Policy

## Supported Versions

Droidmirr is currently in early public beta. Security fixes are generally applied to the latest release only.

## Reporting a Vulnerability

Please do not open a public issue for sensitive security reports.

Use a private channel controlled by the project maintainer. If no private contact is listed yet, open a GitHub issue with a minimal request for a private security contact and do not include exploit details.

Helpful information includes:

- Affected version.
- Platform and OS version.
- Steps to reproduce.
- Network conditions.
- Whether the issue requires same-LAN access.
- Expected impact.

## Security Model

Droidmirr is intended for trusted local-network environments:

- Pairing is initiated by scanning a QR code shown on the Mac receiver.
- The current MVP does not provide authentication beyond session token pairing.
- The current MVP is not designed to expose the receiver service to the public internet.

Do not port-forward the receiver port or expose it on untrusted networks.

## Sensitive Files

Never commit:

- Android release keystores.
- `android/keystore.properties`.
- Apple Developer certificates or private keys.
- App Store Connect `.p8` API keys.
- `desktop/.env.notarize`.
