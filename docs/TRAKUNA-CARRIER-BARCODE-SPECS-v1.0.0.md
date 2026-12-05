# TRAKUNA – offizielles Barcode- und Labelregelwerk v1.0.0

- Stand: 2026-12-02
- Geltungsbereich: die in TRAKUNA 2.0 vorgesehenen Paketdienste in Österreich
- Zweck: Symbologie erkennen, vollständigen Payload lesen, anschließend erst den zum Dienst gehörenden Identifikator extrahieren
- Sicherheitsregel: ein Barcodeformat allein beweist keinen Paketdienst; unklare Nummern werden angezeigt und müssen manuell bestätigt werden

## 1. Grundprinzipien

Ein Versandetikett kann mehrere verschiedene Codes enthalten:
- den primären Sendungs-/Routingcode,
- einen zweiten 2D-Code mit Empfänger- oder Zusatzdaten,
- eine Kundenreferenz,
- einen Produkt-, Retouren- oder Abholcode.

Diese Codes dürfen nicht gleichgesetzt werden. TRAKUNA soll deshalb immer zuerst die Scanner-Symbologie und den vollständigen Inhalt auswerten. Erst danach wird eine konkrete Trackingnummer extrahiert. Eine zufällige Ziffernfolge oder ein Kundenreferenzcode darf nicht automatisch als Paketnummer gespeichert werden.

Die tatsächlich verwendeten Felder können je nach Land, Produkt, Route, Service und Geschäftskundenvertrag variieren. Es gibt daher keine universelle GLS-, DPD- oder DHL-Regel allein aufgrund einer festen Länge.

## 2. GLS – ShipIT

### Offiziell dokumentierte Struktur
Die GLS ShipIT REST-Dokumentation beschreibt je Paket unter anderem:
- `TrackID`: eindeutige Paketkennung; acht alphanumerische Zeichen.
- `ParcelNumber`: numerische Paketnummer; je nach Vorgang elf oder zwölf Ziffern.
- `Primary2D`, `Secondary2D`, `Primary1D` und weitere optionale Barcode-Felder.

GLS sagt ausdrücklich, dass der Inhalt des Barcode-Abschnitts abhängig von Versandursprung, Ziel und eingesetzten Services variiert.

Offizielle ShipIT-Beispiele:

```text
ADE 777DE 777abcdefghij2761234567YZ8YO127AA 3esa081538106 00560001001
AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001
```

Der TrackID steht in diesen Beispielen im Primary2D-Inhalt an unterschiedlicher Position. In beiden Fällen ist er der achtstellige alphanumerische Wert unmittelbar vor dem GLS-Marker `AA`.

### Wichtige Verwechslungsgefahr
Das GLS-ShipIT-Handbuch erlaubt im zusätzlichen vertikalen Etikettenbereich optional einen EAN-128- oder Code-39-Barcode. Dieser druckt die erste Paket- oder Sendungsreferenz, nicht zwingend die GLS-TrackID. Solche Referenzcodes dürfen nicht blind als GLS-Sendungsnummer interpretiert werden.

### TRAKUNA-Regeln
- Primär-2D: GLS-Länderkennzeichen wie `AAT` oder `ADE`, Routingfeld, danach genau ein achtstelliger alphanumerischer TrackID-Kandidat mit dem GLS-Feldmarker `AA`.
- Die Auswertung hängt nicht mehr an einem einzigen österreichischen Sieben-Felder-Beispiel.
- Die achtstellige alphanumerische Form wird nicht allein anhand der Länge automatisch zugeordnet; ohne verifizierten GLS-Kontext bleibt sie ein GLS-Kandidat.
- Der bekannte `Z`-präfixierte Code-128-Weg bleibt als eng begrenzte Kompatibilität für zuvor beobachtete GLS-TrackIDs bestehen. Das ist keine allgemeine Regel für jedes GLS-Etikett.
- Numerische elf-/zwölfstellige ParcelNumbers bleiben bei überlappenden Formaten manuell zu bestätigen.
- Sekundäre Empfänger-/Referenzdaten und optionale Code-39-/EAN-128-Referenzen werden nicht als primäre Sendungsnummer gespeichert.

## 3. DPD

### Offiziell dokumentierte Struktur
Die DPD Parcel Label Specification beschreibt:
- einen linearen Code 128,
- einen 2D-Aztec-Code,
- strukturierte 2D-Daten nach ISO/IEC 15434.

Der DPD-Code-128-Inhalt hat eine 28-Zeichen-Struktur:
- 1 Zeichen Routing-/Identifikationskennung aus der DPD-Routingdatenbank,
- 7 Zeichen Ziel-/Routingfeld,
- 14 Zeichen Sendungsnummer,
- 3 Zeichen Service,
- 3 Zeichen Länder-/Prozessfeld.

Die erste Kennung ist keine global feste Konstante. Daher darf TRAKUNA nicht nur einzelne zufällig beobachtete Anfangszeichen akzeptieren.

Der Aztec-Inhalt beginnt als ISO-15434-Nachricht mit `]> ` und den strukturellen Steuerzeichen RS/GS. Das 14-stellige alphanumerische ParcelNumber-Feld wird aus dem strukturierten Datensatz gelesen. Die Steuerzeichen sind hier Datenstruktur, kein Grund, den Payload pauschal abzulehnen.

### TRAKUNA-Regeln
- Code 128: vollständige 28-Zeichen-Struktur prüfen und nur das 14-stellige Sendungsnummernfeld übernehmen.
- Aztec: ISO-15434-Struktur vor Normalisierung lesen; nur ein passend aufgebautes DPD-Feld extrahieren.
- Eine DPD-PIN `P + 12 Ziffern` ist keine Sendungsnummer und wird abgewiesen.

## 4. Österreichische Post

### Offiziell dokumentierte IdentCode-Struktur
Das österreichische Post-Handbuch für Labeling und Pre-Advice beschreibt den 22-stelligen IdentCode:
- Stellen 1–2: Partnerkennung `10`
- Stellen 3–7: Kundenreferenz
- Stellen 8–15: laufende Kennung
- Stellen 16–17: Product/Process Code (PPC)
- Stellen 18–21: Ziel-PLZ/Länderfeld
- Stelle 22: Prüfziffer

Die Prüfziffer wird mit der dokumentierten alternierenden 3/1-Gewichtung modulo 10 geprüft. Die im Handbuch aufgeführten PPC-Werte werden von TRAKUNA gegen die freigegebene Liste validiert.

### TRAKUNA-Regeln
- Nur vollständiger 22-stelliger IdentCode mit Partnerkennung, gültigem PPC und passender Prüfziffer wird automatisch vorgeschlagen.
- Andere Post-Codes und zusätzliche Kundenbarcodes werden nicht aufgrund einer bloßen Ziffernlänge übernommen.

## 5. Hermes

Die offizielle Hermes-Geschäftskundenhilfe beschreibt die Sendungsnummer als:
- 14 Ziffern oder
- Buchstabe `H` gefolgt von 19 Ziffern.

Für QR-Payloads werden diese Nummern nur extrahiert, wenn der Inhalt zusätzlich eindeutigen Hermes-/Shop2Shop-Kontext enthält. Die öffentliche Geschäftsunterlagenlage beschreibt nicht alle Barcode-Symbologien und Payload-Varianten sämtlicher Hermes-Produkte. Unbekannte Formate werden daher nicht erraten.

## 6. UPS

UPS beschreibt die 1Z-Sendungsnummer als eindeutige Paketkennung. TRAKUNA kann die bekannte lineare Form `1Z` plus 16 alphanumerische Zeichen erkennen. Andere numerische UPS-Formate überschneiden sich mit anderen Paketdiensten und dürfen nicht allein nach Ziffernlänge automatisch zugeordnet werden.

UPS-Etiketten können zusätzlich MaxiCode enthalten. MaxiCode ist nicht in der offiziell unterstützten Symbologie-Liste von Google ML Kit enthalten. Für diese App wird daher der lineare 1Z-Code als Scanweg verwendet; MaxiCode wird nicht als unterstützt behauptet.

## 7. FedEx

Die offiziellen FedEx-Entwicklerunterlagen beschreiben unter anderem:
- PDF417 mit ANSI MH10.8.3-Daten für FedEx Express/Ground,
- FDX1D/Code-128-Varianten,
- weitere Produkt- und Länderkennungen.

Die Symbologie allein reicht nicht aus, um die Sendungsnummer aus jeder PDF417-Variante sicher abzuleiten. Solange die konkrete offizielle Feldzuordnung im jeweiligen Labeltyp nicht eindeutig belegt ist, wird der 2D-Inhalt nicht pauschal als Trackingnummer gespeichert. Zwölf- und vierzehnstellige Nummern bleiben wegen Überschneidungen mit anderen Transporteuren manuell zu bestätigen.

## 8. DHL

DHL verwendet abhängig von Produkt, Land und Versandart unterschiedliche Identifikatoren. DHL-Fracht-Routingbarcodes können beispielsweise Ziel-/Routingangaben statt der eigentlichen Sendungsnummer enthalten. Eine bloße Länge von zehn oder elf Ziffern ist deshalb kein sicherer DHL-Nachweis. TRAKUNA darf daraus keine automatische Dienstzuordnung ableiten.

## 9. Scanner-Technik in TRAKUNA

Der Google Code Scanner wird mit allen von Google ML Kit unterstützten Standardformaten konfiguriert:
- Code 128, Code 39, Code 93, Codabar
- EAN-13, EAN-8, ITF, UPC-A, UPC-E
- QR Code, Data Matrix, PDF417, Aztec

Google weist für Data Matrix auf eine wichtige Erkennungsbedingung hin: Der Code muss den Bildmittelpunkt schneiden. Bei einem Etikett mit mehreren 2D-Codes muss daher der gewünschte Code gezielt mittig in den Scanbereich gehalten werden. Der Google Code Scanner liefert einen Scan pro Vorgang; weitere Codes auf demselben Etikett werden bei Bedarf einzeln gescannt.

AIM-Symbologiekennungen wie ` ]C1`, ` ]d2`, ` ]z0`, ` ]L0`, ` ]G0` und weitere bekannte Kennungen können von manchen Scannern vorangestellt werden. TRAKUNA entfernt nur bekannte Kennungen, nicht beliebigen Text.

## 10. Grenzen und Prüfstatus

- Erweiterte Formatauswahl und die beschriebenen Parser-Regeln sind im Quellcode umgesetzt.
- Die Tests enthalten offizielle GLS-Primär-2D-Beispiele aus Deutschland und Österreich sowie einen strukturierten DPD-Aztec-Beispielfall.
- Nicht jede länder-/produktabhängige Labelvariante ist öffentlich vollständig spezifiziert.
- FedEx-PDF417, UPS-MaxiCode und nicht offengelegte Hermes-/DHL-Sonderformate sind nicht als vollständig dekodiert freigegeben.
- Ein erfolgreicher automatisierter Test ersetzt keinen Scan echter GLS-, DPD-, Hermes- und Post-Etiketten auf einem Android-Gerät.

## Offizielle Quellen

GLS:
- ShipIT REST API – Shipment Processing: https://shipit.gls-group.com/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html
- GLS ShipIT Benutzerhandbuch (Label-Einstellungen, optionaler EAN-128-/Code-39-Referenzbarcode): https://gls-group.com/AT/media/downloads/GLS_ShipIT_User_Manual_DE_V02-09_2021-12-08.pdf

DPD:
- DPD Parcel Label Specification v2.4.1: https://www.dpd.com/wp-content/uploads/sites/225/2021/01/DPD-Parcel-Label-Specification.pdf

Österreichische Post:
- Labelling and Pre-Advice Manual v6.2: https://www.post.at/g/c/geschaeftlich-versenden

Hermes:
- Hermes Geschäftskundenhilfe – Sendungsnummer: https://www.myhermes.de/geschaeftskunden/faq/

UPS:
- UPS WorldShip Glossary – 1Z Tracking Number: https://www.ups.com/us/en/support/shipping-support/worldship/worldship-glossary

FedEx:
- FedEx Developer – Shipping API / Barcode specifications: https://developer.fedex.com/api/en-us/catalog/ship/docs.html

Google:
- Google ML Kit – Barcode scanning on Android: https://developers.google.com/ml-kit/vision/barcode-scanning/android
- Google Code Scanner: https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner
