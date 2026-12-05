# TRAKUNA 2.0 – Dateiversionsregister v1.0.0

- **App-Linie:** 2.0 TEST
- **Debug-Paket:** `at.trakuna.app.test`
- **Android versionName:** `2.0-test`
- **Android versionCode:** 3
- **Arbeitszweig:** `trakuna-2.0-unified-2026-12-02`
- **Basis:** `trakuna-2.0-hardening`
- **Datum:** 2026-12-02

## Änderungen in dieser Konsolidierungsstufe

| Datei | Änderung |
|---|---|
| `CarrierCodeMatcher.kt` | Zentraler 4-KiB-UTF-8-Rohpayload-Grenzwert, DPD-PIN-Ablehnung, strenge GLS-Bedingung mit Buchstaben und Ziffern. |
| `CarrierAssignmentRules.kt` | Erst vollständige Barcode-/QR-Struktur parsen, danach nur die extrahierte Sendungsnummer auf 120 Zeichen begrenzen. Widerspruchs- und manuelle Prüfregeln bleiben erhalten. |
| `ParcelSearchRules.kt` | Neue sichere Suche nach Sendungsnummer und Paketdienst. |
| `MainActivity.kt` | Normalisierte Suche in die bestehende Sammelliste integriert. |
| Unit-Tests | 4-KiB-Grenzen, lange strukturierte Hermes-QR-Payloads, DPD-PIN, GLS und Suche abgedeckt. |
| Gradle / CI | versionCode 3; APK-Prüfung und Artefaktname angepasst. |

## Prüfstatus

- Quelländerungen: implementiert.
- Vollständige GitHub-Actions-Abnahme des exakten neuen Commits: ausstehend.
- Android-Gerät, reale Etiketten, Business-Portale und physischer Druck: noch nicht abgenommen.
- `main`: unverändert.
