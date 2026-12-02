# TRAKUNA 2.0 – Dateiversionsregister v1.2.0

- **Dateiversion:** 1.2.0
- **App-Version:** 2.0.3
- **Android versionCode:** 5
- **Anbietermatrix:** 1.2.0
- **Branch:** `trakuna-2.0-carrier-detection`
- **Stand:** 2026-12-02
- **Regel:** Dieses Register ist unveränderlich. Jede spätere Änderung erzeugt eine neue Registerdatei. Geänderte Dateien erhalten einen neuen Versionsstand und einen eigenen Commit; frühere Stände bleiben in der Git-Historie erhalten.

## Aktueller Datei- und Versionsstand

| Datei | Dateiversion / Zielstand | Commit | Änderung |
|---|---:|---|---|
| `docs/TRAKUNA-2.0-ANBIETERMATRIX-v1.2.0.md` | 1.2.0 | `4be1bc078c16a7ccd3459713d7bfa80758c414c5` | DPD-/FedEx-Parserregeln und Hermes-Kontext präzisiert |
| `app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt` | 1.2.0 | `99b3eecd46053750b1c36b4edb6465789f19b6c9` | DPD-/FedEx-Feldparser, REVIEW-Kandidaten, Hermes-Marker |
| `app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt` | 1.2.0 | `ca1107df09d31213653f83ceda9e4a5f0a29c6fe` | Regressionstests für DPD, FedEx und Hermes |
| `app/src/main/java/at/trakuna/app/MainActivity.kt` | 2.0.3 | `529cc343dcd8fd9af21c9d324c2144e2f5e04e30` | Kanonische Kandidatennummer im Prüfdialog vorbefüllen |
| `app/build.gradle.kts` | 2.0.3 / Matrix 1.2.0 | `9af7cc052c05d3a532b10b16a1b5e0a70768cff6` | App-Version, Android versionCode und BuildConfig aktualisiert |
| `.github/workflows/trakuna-2.0.yml` | 2.0.3 / Matrix 1.2.0 | `9fa4ee20e0b89d9e052070209c170e0196a6780b` | Build-Prüfwerte und Artefaktname aktualisiert |

## Versionsregeln

- **App-Version** kennzeichnet die installierbare App. Bei einer neuen installierbaren Ausgabe wird `versionCode` erhöht.
- **Matrix-Version** kennzeichnet die fachlichen Erkennungsregeln. Patch = Klarstellung/Quellenkorrektur, Minor = neue verifizierte Parser-/Entscheidungslogik, Major = inkompatibles Matrixschema.
- **Dateiversion** wird in diesem Register für jede geänderte Projektdatei geführt. Ein Quellcode-Commit ohne aktualisierte Versionszuordnung ist nicht als abgeschlossener Release-Stand zu behandeln.
- Versionierte Matrix- und Registerdateien werden nie überschrieben.
- Ein Versionsstand ist erst freigabefähig, wenn Android-Build, Unit-Tests, Lint, APK-Signatur und Gerätetest nachweislich erfolgreich sind.

## Prüfstatus dieses Stands

- Kotlin-Compiler-Smoke-Test der Parserlogik (separate Harness-Kopie der aktuellen Implementierung): **20/20 Assertions bestanden**.
- Vollständiger Android-Gradle-/JUnit-Build: **nicht ausgeführt / nicht bestätigt**.
- Android-Lint und APK-Signaturprüfung: **nicht ausgeführt / nicht bestätigt**.
- GitHub Actions für den aktuellen Branch-Head: **kein Lauf vorhanden**.
- Physischer Kameratest: **offen**.
- Produktionsfreigabe: **nicht erteilt**.
