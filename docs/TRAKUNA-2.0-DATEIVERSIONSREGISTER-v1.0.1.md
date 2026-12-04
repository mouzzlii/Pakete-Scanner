# TRAKUNA 2.0 – Dateiversionsregister v1.0.1

- **App-Linie:** 2.0 TEST
- **Debug-Paket:** `at.trakuna.app.test`
- **Android versionName:** `2.0-test`
- **Android versionCode:** 4
- **Arbeitszweig:** `trakuna-2.0-unified-2026-12-02`
- **Vorgänger:** v1.0.0 (unverändert)
- **Datum:** 2026-12-02

## Änderungen seit v1.0.0

| Datei | Änderung |
|---|---|
| `AndroidManifest.xml` | Kamera bleibt aus den App-Berechtigungen entfernt. Die Kamera-Hardware ist ausdrücklich optional (`required=false)); dadurch bleiben Geräte ohne Kamera installierbar und Android Lint ist korrekt bedient. |
| `app/build.gradle.kts` | Debug versionCode auf 4 erhöht; Paket-ID bleibt `at.trakuna.app.test`. |
| `trakuna-2.0.yml` | Prüft zusätzlich die optionale Kamera-Hardware und erwartet versionCode 4; Artefaktname v4. |

## CI-Abnahme

- CI-Lauf für v1.0.0: `testDebugUnitTest` erfolgreich.
- `assembleDebug` erfolgreich.
- `lintDebug` fehlgeschlagen: CAMERA-Entfernung ohne explizites optionales `uses-feature`.
- Korrektur ist implementiert; neuer CI-Lauf für versionCode 4 ausstehend.

Keine Änderung an `main`; Produktionsfreigabe bleibt ausstehend.
