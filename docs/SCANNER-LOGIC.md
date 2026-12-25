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

## Live scanner frame decisions and operator review (2026-12-25)

- Identical observations are deduplicated by payload **and symbology**. Conflicting formats for the same value stop the frame and request a new aligned scan; scanner order cannot convert an EAN into Code 128 evidence.
- EAN-13, EAN-8, UPC-A and UPC-E are retail/product identifiers, not automatic package-intake evidence. A retail-only frame is paused with an explanation and a rescan/manual-entry path. An unrelated retail code does not obstruct the only remaining shipment candidate.
- Two or more distinct shipment candidates pause the frame and show an explicit choice (up to 12 bounded candidates) with source/masked identifier and transparent possible carriers; raw opaque QR credentials are not shown. Choosing one always requires manual review, even if its format would otherwise be eligible for automatic intake. Invalid/oversized frames are rejected rather than silently selecting a neighbour.
- A 12-digit Code 128 value may correspond to multiple carriers (GLS, UPS, FedEx); review does not preselect GLS. Generic Shop2Shop context with a 14-digit overlapping number similarly does not preselect Hermes. Unverified 13-digit Code 128 values remain manual review; the same number decoded as EAN is not evidence for GLS. Editing a review number clears any old carrier selection.
- After a genuinely successful automatic save with continuous scanning enabled, CameraX stays mounted and the resume token reopens analysis. Duplicate, failed persistence, unknown and manual-review paths stop/close the scanner explicitly. A held identical label is ignored until another candidate or a fresh dialog; late callbacks of a disposed camera session are rejected.

Verification: 73 Kotlin JVM/JUnit tests pass on the matcher, frame rules, intake decisions and unchanged pure normalization/audit helpers (60 prior + 13 frame/review tests). Kotlin PSI parsing found zero syntax errors in the scanner, MainActivity and the three rule/matcher files. Synthetic source/label tests only: CameraX, Android Compose UI, native APK and real carrier/Pixel 10 Pro shop tests remain separate gates.
