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
- Ein 2D-Code wird nur akzeptiert, wenn sein vollständiger Payload eine unterstützte carrier-spezifische Struktur erfüllt. Eine zufällige Ziffernfolge im QR-/DataMatrix-Code reicht nicht.
- Der eigene CameraX-/ML-Kit-Scanner sammelt mehrere decodierte Barcodes aus aufeinanderfolgenden Kameraframes (bis zu 10 Treffer pro ML-Kit-Bildanalyse-Aufruf). Rohwert, Symbologie und Bildkoordinaten bleiben je Kandidat getrennt; der Nutzer wählt den zu prüfenden Code aus. Nicht decodierte potenzielle Barcodes werden nicht als Sendungsnummer übernommen.

## 3. GLS – vorübergehend deaktiviert

GLS ist bis zum vollständigen Neustart nicht Bestandteil der aktiven Erkennung. Es gibt keine GLS-Kandidaten, keinen GLS-Parser und keine manuelle GLS-Zuordnung. Historische GLS-Dokumente sind außer Kraft. Maßgeblich ist [TRAKUNA-GLS-RESET-v1.0.md](TRAKUNA-GLS-RESET-v1.0.md).

## 4. Strenge Kandidatenregeln für lineare Barcodes

### Code 128
Ein Partnerkandidat wird nur bei folgender konkreter Evidenz angeboten:
- UPS: vollständige 1Z+16 alphanumerische Form oder dokumentierte T+10-Ziffern-Form.
- Hermes: H+19 Ziffern oder 104160+16 Ziffern.
- Österreichische Post: vollständiger 22-stelliger IdentCode mit unterstütztem PPC und gültiger Prüfziffer.
- DPD: vollständige 28-Zeichen-Feldstruktur, bei manueller Bestätigung auch mit unbekannter Routingkennung; niemals ein beliebiger 14-stelliger Teilstring.
- Generische 9-, 10- oder 14-stellige Nummern werden nicht allein anhand ihrer Länge als UPS, DHL, FedEx, DPD oder Hermes vorgeschlagen.
- DHL und FedEx bleiben im Scanpfad unzugeordnet, solange kein eindeutig belegtes Feldmapping/Format vorhanden ist; die freie manuelle Nummerneingabe bleibt möglich.

### Code 39
- Keine automatische Carrierzuordnung.
- Alle anderen Inhalte bleiben abgewiesen.

## 5. Manuelle Bestätigung und Sicherheit

- Für einen gescannten Barcode ist eine Partnerauswahl nur zulässig, wenn Barcode-Symbologie und Payload zu einem der oben genannten Kandidaten passen.
- Eine Konfliktauswahl wird nicht gespeichert.
- Unpassende Waren-, Regal-, Sortier- oder Referenzcodes werden abgewiesen und nicht in die Paketliste übernommen.
- Freie manuelle Eingabe ist ein eigener Vorgang ohne Scanner-Symbologie und verlangt eine ausdrückliche Partnerauswahl. Sie darf nicht als erfolgreicher Barcode-Scan ausgegeben werden.

## 6. Prüfkriterien

- Unit-Tests für positive Formate und Negativtests für beliebige 9-/10-/14-stellige Code-128-Nummern.
- Negativtests für GS1-128-Referenzen und nicht unterstützte Symbologien.
- Falsche Partnerauswahl für einen gescannten Code wird zurückgewiesen.
- CI prüft die Scanner-Whitelist, Unit-Tests, Lint, APK und Berechtigungen.
- Die CI-Abnahme ersetzt keine realen Android-Scans auf den jeweils aktivierten Paketpartner-Etiketten.

## Offizielle Spezifikationsbezüge

- ML Kit Barcode Scanning (gebündeltes Modell): https://developers.google.com/ml-kit/vision/barcode-scanning/android
- CameraX Release Notes: https://developer.android.com/jetpack/androidx/releases/camera
- Google ML Kit Barcode Scanning: https://developers.google.com/ml-kit/vision/barcode-scanning/android

## Neustart-Hinweis

GLS bleibt bis zur neuen, unabhängig verifizierten Spezifikation vollständig deaktiviert. Frühere GLS-Formate und Beispiele sind nicht mehr Bestandteil dieses Dokuments.
