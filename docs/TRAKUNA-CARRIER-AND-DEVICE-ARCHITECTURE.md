# TRAKUNA 3.0 – Carrier-, Ereignis- und Gerätearchitektur

Stand: 06.12.2026

## 1. Carrier-Grundsatz

Eine gemeinsame TRAKUNA-App führt die Paketdienstprofile. Der lokale Auswahlwert ist keine Carrier-Bestätigung und keine Buchung.

### Startpriorität

| Carrier-ID | Anbieter | Erstes Ziel | Aktueller Status |
|---|---|---|---|
| `dpd` | DPD | Österreichischer Paketshop | `MANUAL_ONLY` |
| `gls` | GLS | Österreichischer Paketshop | `MANUAL_ONLY` |
| `hermes` | Hermes | Österreichischer Paketshop | `MANUAL_ONLY` |
| `ups` | UPS | Österreichischer Access Point | `MANUAL_ONLY` |

Österreichische Post ist gemäß Produktvorgabe ausgeschlossen. DHL Express, FedEx und LogoiX können später als weitere Profile ergänzt werden, sobald sie für den konkreten Standort relevant und freigegeben sind.

`MANUAL_ONLY` bedeutet: Der Paketdienst kann lokal ausgewählt und dokumentiert werden. Es besteht keine API-Verbindung, keine automatische Portalaktion und keine Carrier-Bestätigung.

## 2. Fähigkeiten getrennt behandeln

Die folgenden Fähigkeiten sind voneinander unabhängig und müssen je Paketdienst einzeln freigegeben werden:

- `tracking.read`
- `label.import`
- `label.print`
- `shipment.create`
- `shop.inbound.accept`
- `shop.pickup.handover`
- `shop.return.accept`
- `shop.courier.handover`

Ein Versandlabel-Service belegt keine Paketshop-Annahme oder Kundenausgabe. Ein Portal-Login belegt keine erlaubte API. Eine Carrier-Fähigkeit wird erst aktiviert, wenn Dokumentation, Betreiberberechtigung, Testzugang und reale Abnahme vorliegen.

## 3. Lokaler Vorgang versus externe Aktion

TRAKUNA 3.0 führt derzeit ausschließlich lokale Paketshop-Vorgänge. Diese werden im verschlüsselten Gerätebestand gespeichert. Die Startansicht stellt manuelle Browser-Links zu offiziellen Carrier-Geschäftsseiten bereit; es werden keine Zugangsdaten verwaltet, Sendungsdaten übertragen oder Portalaktionen automatisiert.

Späteres externes Ergebnis muss separat modelliert werden:

- `NOT_CONFIGURED`: keine freigegebene Konfiguration
- `UNSUPPORTED`: Capability nicht vorhanden
- `LOCAL_RECORDED`: nur lokal gespeichert
- `SUBMITTED`: Anfrage nachweislich an einen freigegebenen Carrier gesendet
- `PENDING`: asynchrone Bearbeitung gemeldet
- `CONFIRMED`: eindeutige Carrier-Bestätigung samt Referenz
- `REJECTED`: Carrier hat abgelehnt
- `UNKNOWN`: nach Timeout unklar; vor erneutem Versuch muss abgeglichen werden

Ein lokaler Speichervorgang darf nie als `SUBMITTED` oder `CONFIRMED` angezeigt werden. Ein Timeout darf nicht zu einer zweiten Buchung führen.

## 4. Scan und Carrier-Hinweise

- QR-/Barcode- und manuelle Eingabe führen in denselben Validierungspfad.
- Nur bekannte Barcode-Symbologiepräfixe am Anfang werden entfernt.
- QR-URLs werden nur über explizit erlaubte Tracking-Parameter ausgewertet.
- Widersprüchliche Tracking-Felder, fremde URI-Schemata oder mehrdeutige Payloads werden abgelehnt.
- Der GLS-Beispielwert `8721335813708` wird nur bei CODE_128 als exakter Vorschlag angezeigt und bleibt bestätigungspflichtig.
- Ein vollständiges österreichisches GLS-ShipIT-Primary2D-Etikett kann zusätzlich über den Ländermarker `AAT`, das siebenfeldrige Layout und das eigene achtstellige TrackID-Feld direkt vor `AA` erkannt werden. Das Ergebnis ist ausschließlich ein bestätigungspflichtiger GLS-Hinweis, keine automatische Carrier-Zuweisung.
- Der österreichische Parser akzeptiert nur die dokumentierte AAT-Feldstruktur und die 2D-Symbologien QR, Data Matrix, PDF417 oder Aztec. Deutsche/andere Ländermarker, fehlende oder zusätzliche Felder und fehlerhafte TrackID-Felder werden abgewiesen. Isolierte 8-stellige Tokens, 11-/12-stellige Zahlen und reine Nummernlängen werden nicht als GLS interpretiert. Vorhandene AIM-Präfixe werden nur akzeptiert, wenn sie zur gemeldeten Symbologie passen (`]Q` für QR, `]d` für Data Matrix, `]L` für PDF417, `]z` für Aztec); ein nicht passendes oder unbekanntes Präfix wird verworfen.
- Der Parser ist auf dem Koordinations-Branch `coord/trakuna-gls-austrian-shipit-primary2d-20261207` ergänzt; er ist noch nicht in PR #44 integriert und für diesen Stand noch nicht per Android-Build oder Testlauf verifiziert.
- Referenz: [GLS ShipIT 5.2.5 – Shipment processing](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html) und [GLS ShipIT 5.2.5 – Austria sample requests](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html).
- UPS-Format `1Z` ist ein bestätigungspflichtiger Hinweis, kein Beweis.
- DPD und Hermes bleiben manuell auswählbar, bis ausreichend freigegebene Testetiketten eine belastbare Matrix belegen.
- Keine automatische Zuordnung aufgrund bloßer Ziffernanzahl.
- Roh-QR-Payloads werden nicht gespeichert.

## 5. Verschlüsselter Offline-Datenbestand

- AES-GCM mit zufälligem IV und authentifizierter Verschlüsselung.
- AES-Schlüssel wird vom Android Keystore erzeugt und verwaltet.
- Paketbestand und Shop-Einstellungen werden gemeinsam verschlüsselt.
- Beschädigte oder nicht entschlüsselbare Daten führen in einen gesperrten Zustand. Sie werden nicht stillschweigend als leer behandelt.
- Portable Backups verwenden eine passphrase-abgeleitete AES-256-GCM-Verschlüsselung (PBKDF2-HMAC-SHA256 mit 600.000 Iterationen), frischen Zufallssalt und Nonce. Der authentifizierte Inhalt wird vor dem Import vollständig strukturell validiert; der Austausch des lokalen Bestands erfordert eine ausdrückliche Bestätigung.
- Die Passphrase wird nicht in der App gespeichert oder wiederhergestellt. Sie muss getrennt und sicher aufbewahrt werden; ohne sie ist die portable Sicherung nicht wiederherstellbar.
- Ereignishistorie ist zeitlich monoton. Kundenabholung und Zustellerübergabe werden als eigene Ereignisse gespeichert und nur für passende Ursprungsaufgaben zugelassen. Abgeschlossene oder abgebrochene Vorgänge müssen vor endgültigem Löschen archiviert werden.

## 6. Mehrgeräte-Synchronisierung – späterer sicherer Weg

Mehrere Android-Geräte dürfen später nicht per offenem HTTP-Server oder ungeschütztem Peer-to-Peer-Verkehr gekoppelt werden.

Zielweg:
1. Gerät erhält eine zufällige Geräte-ID.
2. Einmaliger, kurzlebiger Pairing-Code verbindet das Gerät mit einem Paketshop.
3. Mitarbeiter- und Geräteberechtigungen werden serverseitig geprüft.
4. Geräte senden verschlüsselt transportierte Ereignisse über HTTPS/TLS an einen authentifizierten Dienst.
5. Der Dienst validiert Paketshop, Rolle, Statusübergang und Idempotenz.
6. Bestätigte Änderungen werden anderen berechtigten Geräten bereitgestellt.
7. Konflikte werden sichtbar zur manuellen Prüfung gestellt; kein automatisches „last write wins“.

Diese Architektur ist dokumentiert, aber nicht implementiert. Ohne freigegebenen Backend-Dienst bleibt TRAKUNA 3.0 lokal auf einem Gerät.

## 7. Ein Drucker für alle Paketdienste – späterer sicherer Weg

Ziel ist ein gemeinsamer Etikettendrucker für alle freigegebenen Paketdienste; WLAN und Bluetooth sind als mögliche Transportwege vorgesehen. Der tatsächliche Weg hängt von Druckermodell, Firmware, Druckersprache, Android-Unterstützung und Carrier-Freigabe ab.

Vorgaben:
- Originaletiketten unverändert übernehmen; keine stillschweigende Größenänderung, Neucodierung oder Barcode-Modifikation.
- PDF-Seitengröße, Druckmaßstab, Rotation und Barcode-Lesbarkeit vor Freigabe prüfen.
- Pro Carrier und Etikettenformat echte freigegebene Testetiketten verwenden.
- Druckjob erhält lokale Korrelations-ID, Status und Ergebnis; „an Android-PrintService übergeben“ ist nicht gleich „physisch gedruckt“.
- Kein Drucker wird automatisch gekoppelt oder umkonfiguriert.
- Ein Druckerprofil in der aktuellen App ist nur eine lokale Einstellung; Netzwerk-/Bluetooth-Suche und Druckbefehle sind nicht implementiert.

## 8. Sicherheitsgrenzen

Keine Carrier-Zugangsdaten, Cookies, Tokens, Kundendaten oder privaten Signierschlüssel in Git, Logs oder öffentlichen Issues. Keine Login-Automation, kein Scraping und keine Änderung bestehender Carrier-Geräte ohne schriftliche Freigabe des Betreibers und des jeweiligen Paketdienstes.

## 9. Freigabekriterien

Vor einem Livebetrieb sind erforderlich:
- eindeutige Betreiber- und Carrier-Freigaben;
- echte Testkonten und Testsendungen;
- Android-Gerätetests für alle Scanformate;
- Mehrgeräte-Pairing, Rechteprüfung, Offline-Recovery und Konflikttests;
- Drucktests mit dem konkreten Etikettendrucker und unveränderten Originaletiketten;
- dokumentierte Backup-Wiederherstellung und Aufbewahrungs-/Löschfristen.
