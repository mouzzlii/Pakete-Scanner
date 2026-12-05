# TRAKUNA 2.0

TRAKUNA ist eine Android-Test-App für Paketshops. Sie erfasst Sendungsnummern lokal, schlägt Paketdienste anhand konservativer Barcode-Regeln vor und ermöglicht eine manuelle Prüfung der Sammelliste.

## Aktueller Funktionsumfang – TEST ONLY

1. Paketnummern einzeln mit Google Code Scanner erfassen oder manuell eingeben.
2. Paketdienst anhand unterstützter Barcode-Strukturen erkennen; mehrdeutige Treffer bleiben bestätigungspflichtig.
3. Sendungen lokal im privaten App-Speicher sammeln, suchen und nach Paketdienst gruppieren.
4. Sammelliste ausdrücklich bestätigen und die jeweilige Partnerübergabe ausschließlich simulieren.
5. PDF-/Bildetiketten aus anderen Apps über Android-Teilen (ACTION_SEND) entgegennehmen und für eine spätere Druckfunktion vorbereiten.

**Wichtig:** Der sichtbare Testmodus führt keine echten Partneraktionen aus. Es werden keine Sendungsnummern in die Zwischenablage kopiert, keine Partnerportale geöffnet, keine Buchungen ausgeführt und keine Druckaufträge gesendet. Die Etikettenannahme ist noch keine Druckfunktion.

## Geschäftskundenportale (derzeit nur Simulationsziele)

| Partner | Zielportal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Die URLs werden im Testmodus lediglich angezeigt. Automatisches Ausfüllen fremder Webseiten ist nicht implementiert.

## Scanner und Zuordnung

Google Code Scanner wird auf Code 128, Code 39, QR, Data Matrix, PDF417 und Aztec begrenzt. EAN-/UPC-Warenbarcodes, Code 93, Codabar und ITF werden nicht angefordert.

- Eine unterstützte GLS-Primary2D-Struktur kann die TrackID automatisch liefern.
- Mehrdeutige GLS-1D-Kennungen bleiben manuell bestätigungspflichtig.
- DPD wird nur anhand einer strukturell passenden vollständigen Kennung erkannt.
- Hermes und Österreichische Post verwenden dokumentierte Format- und Prüfziffernregeln.
- Eine manuelle Partnerauswahl darf einen widersprüchlichen Scan nicht in eine Sendung umwandeln.
- Der Google Code Scanner liefert derzeit **einen Code pro Scanvorgang**. Mehrere Codes auf einem Etikett werden einzeln gescannt; eine automatische räumliche Etikett-Gruppierung und OCR-Feldkorrelation sind noch nicht implementiert.

Für GLS ist ausschließlich [TRAKUNA-GLS-REGELWERK-v1.0.6](docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md) maßgeblich. Das allgemeine Regelwerk steht in [TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.6](docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.6.md).

## Noch nicht implementiert

- Echte Portalübergabe oder automatisches Eintragen von Sendungsnummern
- Ein einzelner konfigurierbarer WLAN-/Bluetooth-Drucker und echte Druckaufträge
- Automatische Erkennung und Gruppierung aller Codes eines vollständigen Etiketts
- OCR mit Zuordnung von Tracking-ID, ParcelNumber und Referenzfeldern
- Sendungsverfolgung und Lagerverwaltung

## Testbuild und Prüfstatus

- Paket-ID: `at.trakuna.app.test`
- Versionsname: `2.0-test`
- versionCode: `11`
- CI-Run [#800](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47362613146): erfolgreich (Unit-Tests, Android Lint, APK-Build, APK-Manifest-/Berechtigungsprüfung und Signaturprüfung).
- Artefakt: `TRAKUNA-2.0-TEST-v11-Android`; SHA-256 des ZIP-Artefakts: `5b96a9c56ed56e759cad2b44bb338cc94bf846244659f80f5a3dde5a3f647525`.
- Ein CI-Erfolg belegt keine reale Geräte-, Portal- oder Drucker-Ende-zu-Ende-Abnahme.
- Ein physischer Android-Scan mit Originaletiketten ist noch offen.

## Datenschutz und Schutzstatus

- Die Sammelliste bleibt lokal im privaten App-Speicher; TRAKUNA synchronisiert sie nicht mit einem Server.
- Lange 2D-Payloads mit möglichen Empfänger-/Adressdaten werden bei abgewiesenen Scans nicht in der Oberfläche angezeigt.
- PR #36 bleibt Draft und ungemergt. `main` bleibt unverändert.
- Keine Produktionsfreigabe und keine echten Portal- oder Druckaktionen.
