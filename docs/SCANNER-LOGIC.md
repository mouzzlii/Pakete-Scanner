# TRAKUNA scanner parsing – GS1 and carrier-safe intake

## GS1 SSCC handling

- AI `00` carries an 18-digit SSCC, including its GS1 Mod-10 check digit.
- The parser accepts the SSCC only when the payload begins with `]C1` (when supplied), AI `00`, or the human-readable `(00)` notation.
- The check digit is validated before the value is offered.
- A field boundary is required after the fixed-length SSCC: end of payload, FNC1/GS separator, or the next parenthesized human-readable AI.
- The SSCC is a logistics-unit identifier, not proof of a carrier-specific tracking number. TRAKUNA therefore sends it to manual review and does not infer a carrier or auto-save it.
- Opaque or malformed GS1 payloads remain unassigned. No attempt is made to concatenate arbitrary GS1 fields into a tracking number.

## Carrier-specific automatic acceptance

Automatic intake remains limited to complete, scanner-confirmed formats with an explicit parser:
- DPD: full standard or relabel Code 128 structure, then extraction of the tracking field.
- GLS: observed Austrian Primary1D Code 128 and the separately validated Austrian Primary2D TrackID layout. Twelve-digit Code 128 values remain in manual review because the format overlaps other providers.
- Hermes: QR payload must contain a complete Hermes/MyHermes context marker and exactly one valid Hermes identifier before automatic intake. A generic Shop2Shop marker may only propose a review, not identify the carrier automatically.
- A second plausible tracking token (including a token whose carrier format overlaps multiple providers) prevents Hermes auto-intake. Only complete bounded alphanumeric tokens are considered; a carrier-like substring inside a longer opaque token is not a tracking identifier.
- Repeated copies of the same identifier are deduplicated. A valid explicit Hermes context and a single identifier still support the existing quick intake.

## Regression evidence (2026-12-25)

Base PR #58 (`83dbd2bb716f6be6e2b9d486c36aa0a1bb5c4b12`); Kotlin JVM 2.0.21 + JUnit 4.13.2, actual matcher, intake rules and unchanged pure normalization/audit helpers from MainActivity. Four new integrity assertions failed on the exact base and pass after the correction; 60 tests pass in total (including the existing 54 and six targeted integrity tests). Synthetic fixtures only; CameraX, Android APK, physical Hermes Shop2Shop labels and carrier-system acceptance remain unverified.

Other carrier-shaped values are suggestions only. A number's length by itself never proves the carrier.

## Data minimization

Raw barcode/QR payloads must not be written to audit history or telemetry. Persist only the selected parcel identifier and carrier after the employee confirms a review item. No automatic partner booking or completion is implied by scanning.
