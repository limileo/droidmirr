#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DMG_PATH="${1:-$ROOT_DIR/src-tauri/target/release/bundle/dmg/Droidmirr_0.1.0_aarch64.dmg}"

if [[ ! -f "$DMG_PATH" ]]; then
  echo "DMG not found: $DMG_PATH" >&2
  echo "Run npm run build first." >&2
  exit 1
fi

echo "Submitting for notarization:"
echo "$DMG_PATH"

if [[ -n "${DROIDMIRR_NOTARY_PROFILE:-}" ]]; then
  xcrun notarytool submit "$DMG_PATH" \
    --keychain-profile "$DROIDMIRR_NOTARY_PROFILE" \
    --wait
elif [[ -n "${APPLE_API_KEY_PATH:-}" && -n "${APPLE_API_KEY:-}" && -n "${APPLE_API_ISSUER:-}" ]]; then
  xcrun notarytool submit "$DMG_PATH" \
    --key "$APPLE_API_KEY_PATH" \
    --key-id "$APPLE_API_KEY" \
    --issuer "$APPLE_API_ISSUER" \
    --wait
elif [[ -n "${APPLE_ID:-}" && -n "${APPLE_PASSWORD:-}" && -n "${APPLE_TEAM_ID:-}" ]]; then
  xcrun notarytool submit "$DMG_PATH" \
    --apple-id "$APPLE_ID" \
    --password "$APPLE_PASSWORD" \
    --team-id "$APPLE_TEAM_ID" \
    --wait
else
  cat >&2 <<'EOF'
Missing notarization credentials.

Use one of these options:

1. Keychain profile:
   export DROIDMIRR_NOTARY_PROFILE=droidmirr-notary

2. App Store Connect API key:
   export APPLE_API_KEY_PATH=/absolute/path/AuthKey_XXXXXXXXXX.p8
   export APPLE_API_KEY=XXXXXXXXXX
   export APPLE_API_ISSUER=xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx

3. Apple ID app-specific password:
   export APPLE_ID=you@example.com
   export APPLE_PASSWORD=xxxx-xxxx-xxxx-xxxx
   export APPLE_TEAM_ID=YOURTEAMID
EOF
  exit 1
fi

echo "Stapling notarization ticket..."
xcrun stapler staple "$DMG_PATH"

echo "Validating stapled ticket..."
xcrun stapler validate "$DMG_PATH"

echo "Checking Gatekeeper assessment..."
spctl -a -vvv -t open "$DMG_PATH"

echo "Notarization finished."
