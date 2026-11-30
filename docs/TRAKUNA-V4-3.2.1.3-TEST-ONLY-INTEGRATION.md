# TRAKUNA V4 – 3.2.1.3 TEST ONLY integration

## Basis and protection
- Derived from `feature/trakuna-list-search-warehouse-foundation-3.2.1.3` (3.2.1.3, versionCode 38).
- This branch preserves the grouped parcel list, search and optional local warehouse from that feature base.
- V4 portal and print simulation barriers are ported from the separate V4 test-only implementation.
- No changes to `main`, no merges, and no modification of the source PR branches.

## Test-only guarantees
- Parcel handoff is simulated. No tracking numbers are copied to the clipboard, no partner app is launched, and no live business portal is opened.
- Label-creation portal entry is simulated; no provider API or booking action is performed.
- Imported PDF/image files are retained locally for inspection only.
- PDF signature and page count are inspected locally. A page count alone does not establish provider identity or parcel-to-label matching.
- The Android Print Framework is not invoked. No Wi-Fi, Bluetooth, network, or physical printer job is sent.
- Printer configuration, printer connection, carrier-to-label association and physical output remain UNKNOWN unless independently evidenced.
- The simulation's PASS status is not a real-world booking or print confirmation.

## Build identity
- Keep `versionName 3.2.1.3` and `versionCode 38` until the integrated branch passes CI and its contents have been reviewed.
- Build artifact must be labeled TEST ONLY.
- CI must run unit tests, Android lint, debug APK build, manifest identity/version checks and APK signature verification.

## Validation boundary
- CI does not prove installation on the user's Pixel, live provider behavior, or physical printer compatibility. Those require separate practical tests.
