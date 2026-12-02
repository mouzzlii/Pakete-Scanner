# TRAKUNA – offizielles Barcode- und Labelregelwerk v1.0.4

- Stand: 2026-12-02
- Vorgänger: v1.0.3 (unverändert; historische Momentaufnahme)
- Änderungsstand: Scanner-Formate auf unterstützte Paketlabel-Symbologien begrenzt; zufällige Retail-/Sortiercodes werden abgewiesen; GLS-Regeln sind durch das separate GLS-Regelwerk v1.0.6 ersetzt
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

## 2. GLS – separates maßgebliches Regelwerk

Für GLS ist ausschließlich das neuere [TRAKUNA-GLS-REGELWERK-v1.0.6](TRAKUNA-GLS-REGELWERK-v1.0.6.md) verbindlich. Es ersetzt alle GLS-Regeln in dieser allgemeinen Paketdienst-Dokumentation und trennt TrackID, ParcelNumber, Primary1D, Primary2D, Secondary2D und optionale Zusatzbarcodes. Isolierte 8-Zeichen-Codes oder Z-Präfixe sind kein automatischer GLS-Nachweis.

## 3. DPD

### Offiziell dokumentierte Struktur
Die DPD Parcel Label Specification beschreibt:
- einen linearen Code 128,
- einen 2D-Aztec-Code,
- strukturierte 2D-Daten nach ISO/IEC 15434. Die Nachrichtenkennung beginnt exakt mit `[)>` gefolgt von RS (0x1E), nicht mit einem verkürzten `]> `-Präfix.

Der DPD-Code-128-Inhalt hat eine 28-Zeichen-Struktur:
- 1 Zeichen Routing-/Identifikationskennung aus der DPD-Routingdatenbank,
- 7 Zeichen Ziel-/Routingfeld,
- 14 Zeichen Sendungsnummer,
- 3 Zeichen Service,
- 3 Zeichen Länder-/Prozessfeld.

Die erste Kennung (`BarcodeID`) stammt aus der DPD-Routingdatenbank und ist keine globale Konstante. Ohne die konkrete DPD-Routingtabelle darf TRAKUNA unbekannte IDs nicht automatisch zuweisen. Im aktuellen Build werden nur zuvor beobachtete und getestete BarcodeIDs automatisch verarbeitet; unbekannte IDs bleiben zur manuellen Prüfung.

Der Aztec-Inhalt beginnt als ISO-15434-Nachricht mit `[)>` + RS und den strukturellen Steuerzeichen RS/GS. Das 14-stellige alphanumerische ParcelNumber-Feld wird aus dem strukturierten Datensatz gelesen. Die Steuerzeichen sind hier Datenstruktur, kein Grund, den Payload pauschal abzulehnen.

### TRAKUNA-Regeln
- Code 128: vollständige 28-Zeichen-Struktur `BarcodeID(1) + Ziel-PLZ(7) + ParcelNumber(14) + Service(3) + Zielland/Prozess(3)` prüfen und nur das 14-stellige Sendungsnummernfeld übernehmen. Die ersten vier Zeichen der ParcelNumber sind alphanumerisch, die folgenden zehn numerisch.
- Die automatisch unterstützten BarcodeIDs sind bewusst begrenzt; eine nicht bekannte ID wird nicht stillschweigend als DPD klassifiziert. Wird DPD manuell bestätigt und die vollständige 28-Zeichen-Feldstruktur ist gültig, wird nur die 14-stellige ParcelNumber übernommen. Ein nicht parsebarer, kompletter 28-Zeichen-Wert wird nicht als Trackingnummer gespeichert.
- Aztec: ISO-15434-Struktur vor Normalisierung lesen. Die Felder nach `01 GS 02 GS` werden nach der DPD-Tabelle geprüft: Ziel-PLZ, Land, Service, 14-stellige ParcelNumber und SCAC `GEOP`. GS (`0x1D`), RS (`0x1E`), US (`0x1F`) und EOT (`0x04`) sind strukturelle Trenner und dürfen nicht pauschal als ungültige Zeichen verworfen werden.
- Ein nachfolgendes Format-/GeoPost-Segment ist nicht Teil der ParcelNumber; die ParcelNumber wird nicht durch Aneinanderhängen beliebiger QR-/Aztec-Felder geraten.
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

Die Prüfziffer wird anhand der ersten 21 Stellen mit alternierender 3/1-Gewichtung von links nach rechts modulo 10 berechnet (Rest 0 ergibt Prüfziffer 0, sonst 10 minus Rest). Die PPC-Werte werden gegen Tabelle 6 des aktuellen Manuals v6.3 geprüft.

### TRAKUNA-Regeln
- Nur ein vollständiger 22-stelliger IdentCode mit Partnerkennung `10`, gültigem PPC aus dem aktuellen Manual v6.3 und passender Prüfziffer wird automatisch vorgeschlagen.
- Fremde/zusätzliche Barcodes dürfen nach Post-Anleitung nicht mit dem postalischen IdentCode verwechselt werden; Geschäftskunden müssen sie als Fremdbarcode kennzeichnen und korrekt in der Voravisierung übermitteln.
- Andere Post-Codes und zusätzliche Kundenbarcodes werden nicht aufgrund einer bloßen Ziffernlänge übernommen.

## 5. Hermes

Die offizielle Hermes-Geschäftskundenhilfe beschreibt die Sendungsnummer als:
- 14 Ziffern oder
- Buchstabe `H` gefolgt von 19 Ziffern.

Hermes dokumentiert außerdem einen „97er-Barcode“ für den Fall, dass während der Zustellung ein Ersatzetikett erstellt wird. Dieser beginnt mit `97`, ersetzt den ursprünglichen Barcode und ist laut Hermes mit der ursprünglichen Sendung verknüpft. TRAKUNA darf Original- und Ersatznummer nicht als zwei verschiedene Pakete zählen. Solange ein linearer 97er-Code nicht durch Hermes-Kontext belegt ist, bleibt eine überlappende Nummernlänge manuell.

Für QR-Payloads werden diese Nummern nur extrahiert, wenn der Inhalt zusätzlich eindeutigen Hermes-/Shop2Shop-Kontext enthält. Die öffentliche Geschäftsunterlagenlage beschreibt nicht alle Barcode-Symbologien und Payload-Varianten sämtlicher Hermes-Produkte. Unbekannte Formate werden daher nicht erraten.

## 6. UPS

UPS beschreibt die 1Z-Sendungsnummer offiziell als eindeutige Paketkennung. Die konkrete Längen- und Aufbauvalidierung `1Z` plus 16 alphanumerische Zeichen ist eine enge TRAKUNA-Formatregel; die öffentliche Glossar-Seite beschreibt nicht alle denkbaren UPS-Sonder- und Altformate. Andere numerische UPS-Kandidaten überschneiden sich mit anderen Paketdiensten und werden daher nicht allein nach Ziffernlänge automatisch zugeordnet.

UPS-Etiketten können zusätzlich MaxiCode, Routing-Code, Postbarcode und den linearen Tracking-Barcode enthalten. MaxiCode ist nicht in der unterstützten Symbologie-Liste von Google ML Kit enthalten. TRAKUNA nutzt daher den linearen 1Z-Barcode als primären Scanweg; MaxiCode wird nicht als unterstützt behauptet. Die numerischen UPS-Formate 9 und 12 Ziffern bleiben wegen Überschneidungen manuell.

## 7. FedEx

Die offiziellen FedEx-Entwicklerunterlagen beschreiben unter anderem:
- PDF417 mit ANSI MH10.8.3-Daten für FedEx Express/Ground,
- ASTRA-Etiketten: 12-stellige Trackingnummer im linearen Barcodetext an Position 17–28,
- neuere FDX1D-/Code-128-Varianten: 12-stellige Trackingnummer an Position 21–34, mit führenden Nullen,
- weitere Produkt- und Länderkennungen.

Die Symbologie allein reicht nicht aus, um die Sendungsnummer aus jeder PDF417-Variante sicher abzuleiten. Solange die konkrete offizielle Feldzuordnung im jeweiligen Labeltyp nicht eindeutig belegt ist, wird der 2D-Inhalt nicht pauschal als Trackingnummer gespeichert. Zwölf- und vierzehnstellige Nummern bleiben wegen Überschneidungen mit anderen Transporteuren manuell zu bestätigen.

## 8. DHL

DHL verwendet abhängig von Produkt, Land und Versandart unterschiedliche Identifikatoren. Das offizielle DHL-Freight-API-Handbuch beschreibt License Plates nach ANSI/ASC MH10 bzw. GS1-128 (u. a. AI 00/SSCC) und getrennte Routingcodes (z. B. 2L bzw. AI 403). Diese Transport-/License-Plate-Kennungen dürfen nicht ohne passenden Parser mit einer Sendungsnummer oder einem Routingbarcode verwechselt werden. Der DHL-Freight-Barcodeparser ist in TRAKUNA noch nicht implementiert; diese Codes bleiben zur manuellen Prüfung. Eine bloße Länge von zehn oder elf Ziffern ist kein sicherer DHL-Nachweis.

## 9. Scanner-Technik und Freigabe von Paketlabel-Codes

Der Google Code Scanner wird bewusst nur mit diesen Formaten konfiguriert:
- Code 128
- Code 39 (nur manuelle Prüfung; kann eine GLS-TrackID oder eine Kunden-/Sendungsreferenz enthalten)
- QR Code
- Data Matrix
- PDF417
- Aztec

Nicht mehr als Scanformat angefordert werden Code 93, Codabar, ITF, EAN-13, EAN-8, UPC-A und UPC-E. Diese Formate erzeugen häufig Waren-, interne Sortier- oder Referenzcodes und sind kein ausreichender Nachweis einer Paketsendung. Werden sie dennoch über einen anderen Eingabeweg gemeldet, weist TRAKUNA sie zurück.

Zusätzliche Regeln:
- Ein 2D-Code wird nur akzeptiert, wenn ein dienstspezifischer Parser eine vollständige, gültige Versandlabel-Struktur erkennt. Ein QR-Code mit bloßer Ziffernfolge oder einem zufälligen TrackID-ähnlichen Token reicht nicht.
- Code 128 wird nur dann als Paketkandidat gezeigt, wenn der Inhalt zu einem unterstützten Carrier-Format passt. Mehrdeutige Nummern werden nicht gespeichert, bevor der passende Paketpartner ausdrücklich bestätigt wurde.
- Code 39 wird nie allein aufgrund der Symbologie automatisch einem Paketdienst zugewiesen. Nur eine achtstellige gemischte alphanumerische Form kann als GLS-Kandidat erscheinen; auch dann ist die manuelle Partnerbestätigung erforderlich.
- Beim Bestätigen eines zuvor gescannten Codes bleibt die ursprüngliche Scanner-Symbologie erhalten. Eine manuelle Auswahl darf einen unpassenden Waren-/Referenzbarcode nicht nachträglich in einen Versandcode verwandeln.
- Die freie manuelle Nummerneingabe bleibt möglich. Sie ist von einem gescannten Barcode getrennt und verlangt ausdrücklich eine Partnerauswahl.
- GLS-TrackID/Primary1D und die vollständige GLS-Primary2D-Erkennung sind im separaten GLS-Regelwerk v1.0.6 beschrieben.

Google weist für Data Matrix auf eine wichtige Erkennungsbedingung hin: Der Code muss den Bildmittelpunkt schneiden. Bei einem Etikett mit mehreren 2D-Codes muss daher der gewünschte Code gezielt mittig in den Scanbereich gehalten werden. Der Google Code Scanner liefert einen Scan pro Vorgang; weitere Codes auf demselben Etikett werden bei Bedarf einzeln gescannt.

AIM-Symbologiekennungen wie ` ]C1`, ` ]d2`, ` ]z0`, ` ]L0`, ` ]G0` und weitere bekannte Kennungen können von manchen Scannern vorangestellt werden. TRAKUNA entfernt nur bekannte Kennungen, nicht beliebigen Text.

## 10. Grenzen und Prüfstatus

- Erweiterte Formatauswahl und die beschriebenen GLS-/DPD-/Post-Parser-Regeln sind im Quellcode umgesetzt. Der DPD-Aztec-Parser verlangt den vollständigen `[)>`-Nachrichtenkopf und das SCAC-Feld `GEOP`.
- Hermes-, UPS-, FedEx- und DHL-Sonderfälle bleiben zum Teil manuell, wenn ein offiziell eindeutiges Feldmapping oder notwendige Routingdaten fehlen.
- Die Tests enthalten GLS-Primary2D-Beispiele aus DE/AT/CH/NL gemäß separatem GLS-Regelwerk, Negativtests für unpassende Symbologien und einen strukturierten DPD-Aztec-Beispielfall.
- Nicht jede länder-/produktabhängige Labelvariante ist öffentlich vollständig spezifiziert.
- FedEx-PDF417, UPS-MaxiCode und nicht offengelegte Hermes-/DHL-Sonderformate sind nicht als vollständig dekodiert freigegeben.
- Ein erfolgreicher automatisierter Test ersetzt keinen Scan echter GLS-, DPD-, Hermes- und Post-Etiketten auf einem Android-Gerät.

## Offizielle Quellen

GLS:
- ShipIT REST API – Shipment Processing: https://shipit.gls-group.com/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html
- GLS ShipIT Benutzerhandbuch (Label-Einstellungen, optionaler EAN-128-/Code-39-Referenzbarcode): https://gls-group.com/AT/media/downloads/GLS_ShipIT_User_Manual_DE_V02-09_2021-12-08.pdf

DPD:
- DPD Parcel Label Specification v2.4.1: https://esolutions.dpd.com/dokumente/DPD_Parcel_Label_Specification_2.4.1_EN.pdf

Österreichische Post:
- Labelling and Pre-Advice Manual v6.3 (current reviewed edition): https://assets.post.at/-/media/Dokumente/En/Geschaeftlich/Versenden/Paket/Labelling-and-Pre-Advice-Manual-V6-3_ENG.pdf

Hermes:
- Hermes Geschäftskundenhilfe – Sendungsnummer: https://business.myhermes.de/hilfebereich
- Hermes Geschäftskunden-FAQ – 97er-Ersatzbarcode: https://business.myhermes.de/faq

UPS:
- UPS WorldShip Glossary – 1Z Tracking Number: https://www.ups.com/worldshiphelp/WSA/ENU/AppHelp/mergedProjects/CORE/Glossary/Glossary.htm

FedEx:
- FedEx Developer – Shipping API / Barcode specifications: https://developer.fedex.com/api/en-us/catalog/ship/v1/docs.html

DHL:
- DHL Freight APIs Product Manual v2025/R07 (License plates and routing barcodes): https://developer.dhl.com/sites/default/files/2026-01/DHL%20Developer%20Portal%20-%20DHL%20Freight%20APIs%20Product%20Manual%20-%202025%20R07_3.pdf

Google:
- Google ML Kit – Barcode scanning on Android: https://developers.google.com/ml-kit/vision/barcode-scanning/android
- Google Code Scanner: https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner
