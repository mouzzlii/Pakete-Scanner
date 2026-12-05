# TRAKUNA – zentrales Konsolidierungsregister v1.0.1

- **Gültig ab:** 2026-12-02
- **Maßgebliche Produktlinie:** TRAKUNA 2.0
- **Arbeitszweig:** `trakuna-2.0-unified-2026-12-02`
- **Basis:** `trakuna-2.0-hardening`
- **Testpaket:** `at.trakuna.app.test`
- **Produktionsfreigabe:** nicht erteilt
- **main:** unverändert
- **Vorgänger:** Konsolidierungsregister v1.0.0 (historisch unverändert)

## Ziel und Architekturentscheidungen
Eine einzige, schlanke Paketshop-App. Die 3.x-Zweige sind historische Entwicklungsquellen, keine parallelen Produktversionen. Es werden nur Funktionen übernommen, die in die aktuelle Hardening-Basis passen und überprüfbar sind.

| Historische Quelle | Prüfergebnis | Entscheidung |
|---|---|---|
| 2.0 Hardening | Schlanker Google-Scanner, lokale Sammelliste, zentrale Zuweisungsregeln, Business-Portale, Etikettenimport und Android Print Framework. | Verbindliche technische Basis. |
| 3.0 Multiuser | Keine produktive Anmeldung, Backend-Synchronisierung oder gemeinsame Druckwarteschlange belegt. | Architekturideen dokumentieren; keine unvollständige Mehrbenutzerfunktion aufnehmen. |
| 3.1 Drucker | IPP-/IPPS-Probe, Netzwerk- und Bluetooth-Komponenten nicht als vollständig getesteter, sicherer Ablauf belegt. | Nicht blind integrieren; erst mit konkretem Druckermodell, Berechtigungsprüfung, TLS und echtem Ausdruck abnehmen. |
| 3.2.1 | Listen-/Suchverbesserungen und optionales Lager. | Normalisierte Suche übernommen; Lager bleibt außerhalb des App-Kernumfangs. |
| Google-Scanner-Experimente | Google Play-Dienste Scanneroberfläche bereits in 2.0 eingebunden. | Ein einheitlicher Scanner; keine zusätzliche Kamera-OCR-Komplexität. |
| Beta / V4 TEST ONLY | Kein Nachweis einer physischen Druckabnahme. | Keine parallele Beta-App; TEST ONLY als getrennte Testidentität. |

## Umgesetzt im aktuellen Arbeitsstand
- Rohpayload-Grenze 4 KiB UTF-8-Bytes; extrahierte Sendungsnummer maximal 120 Zeichen.
- Strukturierte 2D-Payloads werden vor der Begrenzung der kanonischen Sendungsnummer geparst.
- GLS-Z-TrackID erfordert mindestens einen Buchstaben und eine Ziffer sowie eine unterstützte lineare Scanner-Symbologie.
- DPD-PIN `P + 12 Ziffern` wird als Nicht-Sendungskennung abgewiesen.
- Sendungsliste nach Nummer (Leerzeichen/Bindestriche normalisiert) und Paketdienst durchsuchbar.
- Paketliste wird aus dem alten Cache in den privaten dauerhaften App-Speicher migriert; die alte Datei bleibt als Rückfallkopie erhalten.
- Zentrale CarrierAssignmentRules-Logik verhindert widersprüchliche erkannte und manuelle Anbieterzuordnungen.
- Testpaket: `at.trakuna.app.test`, versionName `2.0-test`, versionCode `5`.

## Verifizierter CI-Status
GitHub Actions Run [#46953728577](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/46953728577) für Commit `a2451adbc971d1bba002278d6e675ad60722c586` ist erfolgreich abgeschlossen:
- Unit-Tests: bestanden
- Android Lint: bestanden
- Debug-APK-Build und APK-Prüfung: bestanden
- Artefaktbereitstellung: bestanden

## Noch nicht als fertig abgenommen
| Bereich | Status |
|---|---|
| CI-Abnahme des Commits a2451ad | Erfolgreich |
| CI-Abnahme der nachfolgenden reinen Dokumentationskorrektur | Noch nicht gelaufen |
| Scanner auf echtem Android-Gerät | Nicht nachgewiesen |
| Reale GLS-, Hermes-, DPD- und Post-Scans | Noch offen |
| Geschäftskundenportalabläufe | Manuell/external; keine automatische Buchung |
| Genau ein TRAKUNA-Drucker über WLAN/Bluetooth | Nicht implementiert und nicht physisch getestet |
| Backend / Mehrbenutzer | Nicht implementiert |
| Produktionsfreigabe / main | Nicht erteilt |

## Änderungsregeln
- Neue App-Funktionen gehen ausschließlich in diesen konsolidierten 2.0-Arbeitszweig.
- Alte 3.x-, Beta-, Kamera- und Druckerzweige bleiben als Rückfallebene bestehen.
- Kein Merge nach `main` ohne vollständige Abnahme und ausdrückliche Freigabe.
- Jeder weitere Code-Schritt erhält ein neues unveränderliches Dateiversionsregister.
