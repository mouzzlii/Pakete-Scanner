# TRAKUNA 2.0 – Dateiversionsregister v1.2.1

- **Dateiversion:** 1.2.1
- **App-Version:** 2.0.3
- **Android versionCode:** 5
- **Anbietermatrix:** 1.2.0
- **Branch:** `trakuna-2.0-carrier-detection`
- **Stand:** 2026-12-02
- **Vorgänger:** v1.2.0 (unverändert archiviert)
- **Regel:** Dieses Register ist unveränderlich. Jede spätere Änderung erzeugt eine neue Datei.

## Dateiänderungen seit v1.2.0

| Datei | Version / Zielstand | Commit | Änderung |
|---|---:|---|---|
| `app/src/main/java/at/trakuna/app/MainActivity.kt` | 2.0.3 / Payload-Schutz | `2e231b39343894914fc6c385e18a64ed1953671f` | Normalisierung begrenzt Eingaben in UTF-8-Bytes auf 4 KiB statt nur Zeichen zu zählen |
| `app/src/test/java/at/trakuna/app/ParcelCodeNormalizerTest.kt` | Teststand 1.2.1 | `2e231b39343894914fc6c385e18a64ed1953671f` | Veraltete 160-Zeichen-Erwartung entfernt; 4-KiB-Grenze, Überlauf und Mehrbyte-UTF-8 getestet |

## Unverändert

- App-Version **2.0.3**, Android `versionCode 5`.
- Anbietermatrix **1.2.0**; die Matrixdatei wird nicht überschrieben.
- Die Parser- und Kandidatenlogik für GLS, DPD, Hermes, Österreichische Post, UPS, FedEx und DHL bleibt unverändert.
- CI-Workflow: `.github/workflows/trakuna-2.0.yml`, Android SDK Setup v4, Java 17, Gradle 8.9, Unit-Tests, Android Lint und APK-Integritätsprüfung.

## Prüfstatus

- Vorheriger GitHub-Actions-Lauf #570: Android-SDK-Einrichtung und Gradle-Konfiguration erfolgreich; 35 von 36 Unit-Tests bestanden. Der einzige fehlgeschlagene Test war die nicht mehr zur 4-KiB-Implementierung passende alte 160-Zeichen-Erwartung.
- Die Erwartung wurde im aktuellen Branch korrigiert und die Eingabeprüfung auf UTF-8-Bytes vereinheitlicht.
- **Prüfung des neuen Commits:** CI-Lauf noch ausstehend.
- APK-Artefakt, APK-Signatur und physischer Gerätetest: noch nicht bestätigt.
- Produktionsfreigabe: nicht erteilt.

Ältere Registerdateien bleiben unverändert erhalten.
