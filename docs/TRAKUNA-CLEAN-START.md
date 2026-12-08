# TRAKUNA – clean start

This branch is a fresh Android application implementation created from the repository main branch. It does not import, copy, cherry-pick, or merge source files from the historical scanner apps or the earlier V2 feature branches.

## Product scope

- Android app for a parcel-shop counter, optimized for staff phones.
- Supported carriers in this first controlled scope: DPD, GLS, Hermes and UPS. Austrian Post is excluded.
- Workflows: customer parcel acceptance, customer returns, customer pickup, customer QR scan, new shipment intake, courier acceptance and courier handover.
- One local shop profile, device label, preferred carrier and printer profile.
- A locked test mode: no real carrier booking, no automated portal interaction, no external shipment state changes and no real print jobs.
- AES-GCM encrypted device-local storage with an Android Keystore key; raw QR payloads and customer personal details are not persisted. Backups use a portable passphrase-protected AES-GCM envelope; the passphrase is never stored by the app.
- Google Code Scanner handles barcode capture without the app declaring camera permission.

## Strict boundaries

- A detected number is not proof of its carrier. Only a narrowly defined sample rule may suggest a carrier; staff confirmation is required.
- The GLS sample 8721335813708 is accepted only as an exact CODE_128 sample and is still a suggestion, not an automatic carrier assignment. The common UPS 1Z format is also only a confirmation-required hint. No generic 13-digit GLS heuristic exists.
- A separate conservative Austrian GLS ShipIT Primary2D parser recognizes only the complete seven-field `AAT` structure and its eight-character TrackID field immediately before `AA`. It accepts QR, Data Matrix, PDF417 or Aztec input, returns only a confirmation-required GLS suggestion, and rejects malformed/foreign-country layouts and isolated number formats. This parser is currently on coordination branch `coord/trakuna-gls-austrian-shipit-primary2d-20261207`; it is not yet integrated into PR #44 and has not been built or tested on this branch.
- Official references: [GLS ShipIT shipment processing](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html) and [GLS Austria sample requests](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html).
- DPD and Hermes remain manual selection until the carrier matrix is backed by multiple verified label samples and tests.
- Operator role is currently a local UI profile, not authentication or authorization.
- Printer settings are stored as a profile only. No network/Bluetooth permissions, discovery, connection or print command is active.
- No server, third-party API key, paid service or cloud sync is required.

## Architecture

The domain package contains Android-independent models, carrier assessment and state transitions. The data package contains private device-local persistence. The UI package contains Compose screens and the Google Code Scanner adapter. Domain tests cover exact carrier sample matching, QR field extraction, unknown-code rejection and one-way workflow transitions.

## Build and verification

The repository Android workflow expects Java 17, Android SDK 36 and Gradle 8.11.1. The CI build, Android emulator Keystore tests and installable APK checks run as separate jobs so an emulator startup failure does not suppress a valid debug APK. The app targets Android 16 / API 36 with Android Gradle Plugin 8.10.1 and Gradle 8.11.1. No physical phone, carrier label set or printer has been tested by this commit.
