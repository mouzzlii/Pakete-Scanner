# TRAKUNA – zentrales Konsolidierungsregister v1.0.0

- **Gültig ab:** 2026-12-02
- **Maßgebliche Produktlinie:** TRAKUNA 2.0
- **Arbeitszweig:** `trakuna-2.0-unified-2026-12-02`
- **Basis:** `trakuna-2.0-hardening`
- **Testpaket:** `at.trakuna.app.test`
- **Produktionsfreigabe:** nicht erteilt
- **main:** unverändert

## Ziel

Eine einzige, schlanke Paketshop-App. Die 3.x-Zweige sind historische Entwicklungsquellen, keine parallelen Produktversionen. Es werden nur Funktionen übernommen, die in den aktuellen Hardening-Code passen, einen klaren Nutzen haben und automatisiert oder auf Geräten überprüfbar sind.

## Entscheidungen

| Historische Quelle | Prüfergebnis | Entscheidung |
|---|---|---|
| 2.0 Hardening | Enthält bereits den schlanken Google-Scanner, lokale Sammelliste, zentrale Zuweisungsregeln, Business-Portale, Etikettenimport und Android Print Framework. | **Verbindliche technische Basis.** |
| 3.0 Multiuser | Rollen- und Workflow-Domain vorhanden, aber keine produktive Anmeldung, Backend-Synchronisierung oder gemeinsame Druckwarteschlange. | Architekturideen dokumentieren; keine unvollständige Mehrbenutzerfunktion in die App aufnehmen. |
| 3.1 Drucker | IPP-/IPPS-Probe, Netzwerk- und Bluetooth-Komponenten sind nicht als vollständig getesteter, sicherer App-Ablauf belegt. | Nicht blind integrieren; erst mit konkretem Druckermodell, Berechtigungsprüfung, TLS und echtem Ausdruck abnehmen. |
| 3.2.1 | Listen-/Suchverbesserungen und optionales Lager wurden entwickelt. | Normalisierte Suche wird übernommen. Lokales Lager bleibt außerhalb des App-Kernumfangs. |
| Google-Scanner-Experimente | Die Google Play-Dienste Scanneroberfläche ist bereits in 2.0 eingebunden. Kamera-OCR und Mehrfachscan erhöhen Komplexität. | Ein einheitlicher Scanner und eine Sendung pro Prüfung. |
| Beta / V4 TEST ONLY | Separates App-Paket bzw. Simulation. Kein Nachweis einer physischen Druckabnahme. | Keine parallele Beta-App; TEST ONLY als getrennte Testidentität und als Schutzkonzept beibehalten. |

## Im aktuellen Arbeitsstand umgesetzt

- Rohpayload-Grenze 4 KiB UTF-8-Bytes; die extrahierte kanonische Sendungsnummer bleibt auf 120 Zeichen begrenzt.
- Strukturierte 2D-Payloads werden vor der Begrenzung der kanonischen Sendungsnummer geparst.
- GLS-Z-TrackID erfordert mindestens einen Buchstaben und eine Ziffer und eine unterstützte lineare Scanner-Symbologie.
- DPD-PIN `P + 12 Ziffern` wird als Nicht-Sendungskennung abgewiesen.
- Sendungsliste ist nach Nummer (mit/ohne Leerzeichen/Bindestriche) und Paketdienst durchsuchbar.
- Die zentrale CarrierAssignmentRules-Logik verhindert widersprüchliche manuelle und erkannte Anbieterzuordnungen.
- Testpaket bleibt unter `at.trakuna.app.test`; es ersetzt keine Produktiv-App.

## Nicht als fertig freigegeben

| Bereich | Status |
|---|---|
| Android-Unit-Tests, Lint, APK-Build und Signaturprüfung des neuen Commits | CI-Abnahme ausstehend |
| Scanner auf echtem Android-Gerät | Nicht nachgewiesen |
| Reale Etiketten pro Anbieter | Noch nicht vollständig abgenommen |
| Business-Portale und Login | Manuell/external; keine automatische Buchung |
| Genau ein TRAKUNA-Drucker über WLAN/Bluetooth | Nicht implementiert und nicht physisch getestet |
| Backend / Mehrbenutzer | Nicht implementiert |
| Produktionsfreigabe / main | Nicht erteilt |

## Änderungsregeln

- Neue App-Funktionen gehen ausschließlich in diesen konsolidierten 2.0-Arbeitszweig.
- Alte 3.x-, Beta-, Kamera- und Druckerzweige bleiben als Rückfallebene bestehen, werden aber nicht parallel weiterentwickelt.
- Kein Merge nach `main` ohne vollständige Abnahme und ausdrückliche Freigabe.
- Jeder weitere Code-Schritt bekommt ein neues unveränderliches Dateiversionsregister.
