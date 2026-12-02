# TRAKUNA 2.0 – Dateiversionsregister v1.2.2

- **Dateiversion:** 1.2.2
- **App-Version:** 2.0.4
- **Android versionCode:** 6
- **Anbietermatrix:** 1.2.0
- **Branch:** `trakuna-2.0-carrier-detection`
- **Stand:** 2026-12-02
- **Vorgänger:** v1.2.1 (unverändert archiviert)
- **Regel:** Dieses Register ist unveränderlich. Jede spätere Änderung erzeugt eine neue Datei.

## Dateiänderungen seit v1.2.1

| Datei | Version / Zielstand | Änderung |
|---|---:|---|
| `CarrierCodeMatcher.kt` | 2.0.4 | Z-präfixierte, gemischte GLS-TrackID wird nur bei CODE_128/CODE_39 als vorausgewählter Vorschlag geliefert. Rohtext/QR und numerische 8-Zeichen-Werte bleiben ausgeschlossen. |
| `CarrierAssignmentRules.kt` | 2.0.4 | Widersprüchliche manuelle Anbieterwahl blockiert das Speichern; unbekannte/mehrdeutige Erkennung bleibt manuell lösbar. |
| `ParcelSearchRules.kt` | 2.0.4 | Sendungsnummern werden unabhängig von Leerzeichen/Bindestrichen gefunden; Paketdienstnamen sind durchsuchbar; ungültig lange Eingaben werden verworfen. |
| `MainActivity.kt` | 2.0.4 | Integriert Konfliktprüfung und normalisierte Suche in den bestehenden Ablauf. |
| Neue Unit-Tests | 2.0.4 | Regressionstests für GLS-Vorauswahl, Anbieterwiderspruch und Suche ergänzt. |
| Gradle / GitHub Actions | 2.0.4 | Version auf 2.0.4 / versionCode 6 aktualisiert; APK-Prüfung und Artefaktname angepasst. |
| `README.md` | 2.0.4 | Verweist auf Anbietermatrix 1.2.0 und beschreibt den konsolidierten 2.0-Stand. |

## Unverändert

- Anbietermatrix **1.2.0**; die Matrixdatei wird nicht überschrieben.
- UTF-8-Rohpayload-Grenze von 4 KiB.
- Konservative DPD-, Hermes-, Österreichische-Post-, UPS-, FedEx- und DHL-Regeln.
- Business-Portal-Ziele und Android Print Framework.
- Keine Aktivierung von direktem IPP-Druck, Bluetooth-Verbindungen oder Backend-/Mehrbenutzerfunktionen.

## Prüfstatus

- Quelländerungen in diesem Register sind implementiert.
- Vollständiger Android-Unit-Testlauf, Lint, APK-Build und Signaturprüfung für den neuen Commit: **ausstehend**.
- Reale Scanner-, Portal- und Druckertests: **nicht nachgewiesen**.
- Produktionsfreigabe: **nicht erteilt**.

Ältere Registerdateien bleiben unverändert erhalten.
