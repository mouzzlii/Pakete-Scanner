# TRAKUNA – offizielles Barcode- und Labelregelwerk v1.0.6

- Stand: 2026-12-02
- Vorgänger: v1.0.5 (unverändert)
- Geltungsbereich: Scanner-Eingang und Paketpartner-Vorschläge in TRAKUNA 2.0
- Sicherheitsprinzip: Erkanntes Barcodeformat und passender Versanddatensatz müssen zusammenpassen. Die bloße Länge einer Zahl ist kein Nachweis eines Paketdienstes.

## 1. Kamera-Whitelist

Google Code Scanner wird ausschließlich mit folgenden Formaten gestartet:
- Code 128
- Code 39
- QR Code
- Data Matrix
- PDF417
- Aztec

EAN-8/13, UPC-A/E, ITF, Codabar und Code 93 werden nicht mehr angefordert. Diese Symbologien werden häufig für Waren, interne Logistik, Regale, Sortierung oder Referenzen genutzt und sind in dieser App nicht ausreichend carrier-spezifisch.

## 2. Scanner-Payload: Rohdaten und Beweiswert

- Die Symbologie wird beim Scan gespeichert und bis zur Partnerbestätigung beibehalten.
- Ein später ausgewählter Partner darf einen unpassenden gescannten Code nicht nachträglich in eine Sendungsnummer umwandeln.
- Retail-/Referenzsymbologien sind nicht als Versandbarcodes zugelassen.
- Ein AIM-Präfix `]C1` ist kein Partnernachweis. Ein optionaler GLS-EAN-128-Code kann aber laut ShipIT entweder TrackID oder ShipmentReference enthalten. Deshalb darf ein `]C1`-Payload nur dann GLS-Kandidat werden, wenn der normalisierte Inhalt exakt einer bekannten GLS-Kandidatenform entspricht: gemischte 8-Zeichen-TrackID oder 11-/12-stellige numerische Primary1D. Alle anderen `]C1`-Payloads bleiben abgewiesen; keine generische Carriererkennung aus GS1-Text.
- Ein 2D-Code wird nur akzeptiert, wenn sein vollständiger Payload eine unterstützte carrier-spezifische Struktur erfüllt. Eine zufällige Ziffernfolge im QR-/DataMatrix-Code reicht nicht.
- Der Google Code Scanner liefert einen Barcode pro Vorgang. Mehrere Codes auf einem Etikett müssen gezielt einzeln gescannt werden. Data Matrix muss den Bildmittelpunkt schneiden.

## 3. GLS – maßgebliche Spezialregeln

Für GLS ist ausschließlich [TRAKUNA-GLS-REGELWERK-v1.0.6](TRAKUNA-GLS-REGELWERK-v1.0.6.md) verbindlich. Die 8-stellige alphanumerische TrackID, Primary1D/ParcelNumber, Primary2D, Secondary2D und optionale Zusatzbarcodes bleiben getrennt.

Bei linearen Codes ohne strukturiertes Primary2D darf GLS lediglich als manueller Kandidat angeboten werden:
- 8 Zeichen, Buchstaben und Ziffern gemischt: möglicher GLS-TrackID-Kandidat; manuelle Bestätigung erforderlich.
- 11 oder 12 Ziffern im Code 128: möglicher GLS-Primary1D-/ParcelNumber-Kandidat; manuelle Bestätigung erforderlich.
- Rein numerische oder rein alphabetische 8-Zeichen-Codes werden nicht als GLS-Kandidat behandelt.
- Code 39 wird nie automatisch als GLS behandelt; eine gemischte 8-Zeichen-Form kann nur manuell geprüft werden.
- Eine strukturierte, unterstützte GLS-Primary2D-Nutzlast bleibt die stärkste Grundlage für eine automatische Zuordnung.

## 4. Strenge Kandidatenregeln für lineare Barcodes

### Code 128
Ein Partnerkandidat wird nur bei folgender konkreter Evidenz angeboten:
- GLS: gemischte 8-Zeichen-TrackID-Form oder 11-/12-stellige numerische Primary1D-Form; manuell bestätigen.
- UPS: vollständige 1Z+16 alphanumerische Form oder dokumentierte T+10-Ziffern-Form.
- Hermes: H+19 Ziffern oder 104160+16 Ziffern.
- Österreichische Post: vollständiger 22-stelliger IdentCode mit unterstütztem PPC und gültiger Prüfziffer.
- DPD: vollständige 28-Zeichen-Feldstruktur, bei manueller Bestätigung auch mit unbekannter Routingkennung; niemals ein beliebiger 14-stelliger Teilstring.
- Generische 9-, 10- oder 14-stellige Nummern werden nicht allein anhand ihrer Länge als UPS, DHL, FedEx, DPD oder Hermes vorgeschlagen.
- DHL und FedEx bleiben im Scanpfad unzugeordnet, solange kein eindeutig belegtes Feldmapping/Format vorhanden ist; die freie manuelle Nummerneingabe bleibt möglich.

### Code 39
- Keine automatische Carrierzuordnung.
- Nur die 8-stellige gemischte GLS-Kandidatenform kann manuell zur Prüfung angeboten werden.
- Alle anderen Inhalte bleiben abgewiesen.

## 5. Manuelle Bestätigung und Sicherheit

- Für einen gescannten Barcode ist eine Partnerauswahl nur zulässig, wenn Barcode-Symbologie und Payload zu einem der oben genannten Kandidaten passen.
- Eine Konfliktauswahl wird nicht gespeichert.
- Unpassende Waren-, Regal-, Sortier- oder Referenzcodes werden abgewiesen und nicht in die Paketliste übernommen.
- Freie manuelle Eingabe ist ein eigener Vorgang ohne Scanner-Symbologie und verlangt eine ausdrückliche Partnerauswahl. Sie darf nicht als erfolgreicher Barcode-Scan ausgegeben werden.

## 6. Prüfkriterien

- Unit-Tests für positive Formate und Negativtests für beliebige 9-/10-/14-stellige Code-128-Nummern.
- Negativtests für GS1-128-Referenzen und nicht unterstützte Symbologien.
- GLS-TrackID/Primary1D-Kandidaten werden sichtbar, aber nicht ohne Bestätigung gespeichert.
- Falsche Partnerauswahl für einen gescannten Code wird zurückgewiesen.
- CI prüft die Scanner-Whitelist, Unit-Tests, Lint, APK und Berechtigungen.
- Die CI-Abnahme ersetzt keine realen Android-Scans auf GLS-Etiketten.

## Offizielle Spezifikationsbezüge

- GLS ShipIT REST API und Samples: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html
- GLS TrackID-/ParcelNumber-Feldvarianten: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html
- Google Code Scanner: https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner
- Google ML Kit Barcode Scanning: https://developers.google.com/ml-kit/vision/barcode-scanning/android


## Ergänzung v1.0.6 – GLS-EAN-128 TrackID vs. Referenz

Die GLS ShipIT API erlaubt für optionale EAN-128-/Code-39-Zusatzbarcodes die Auswahl `TRACK_ID` oder `SHIPMENT_REFERENCE`; das GLS-Handbuch bestätigt, dass abhängig von der Labelkonfiguration die TrackID oder eine Referenz gedruckt wird. Ein pauschaler Ausschluss jedes `]C1`-Payloads würde deshalb einen legitimen GLS-TrackID-Zusatzbarcode übersehen. TRAKUNA prüft nun den normalisierten Payload: Nur die gemischte 8-Zeichen-TrackID-Form oder die 11-/12-stellige numerische Primary1D-Form wird als GLS-Kandidat angeboten und muss manuell bestätigt werden. Beliebige GS1-128-Referenzen, Waren- oder Sortierdaten bleiben ausgeschlossen.
