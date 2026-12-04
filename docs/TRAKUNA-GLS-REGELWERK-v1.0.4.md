# TRAKUNA – offizielles Barcode- und Labelregelwerk v1.0.4

- Stand: 2026-12-02
- Vorgänger: v1.0.3 (unverändert, historische Momentaufnahme)
- Geltungsbereich: TRAKUNA 2.0, Paketdienste in Österreich
- Zweck: Symbologie erfassen, vollständige Nutzdaten unverändert sichern, den dienstspezifischen Datensatz parsen und erst danach eine Trackingkennung speichern.
- Leitprinzip: Offizielle aktuelle Spezifikation und vollständige Feldstruktur haben Vorrang vor alten Projektmustern, Beispielen aus Einzelpaketen und bloßen Längen-/Präfixannahmen.

## 1. Verbindliche Grundregeln

1. **Rohdaten zuerst:** Original-Payload einschließlich AIM-Kennung und Steuerzeichen unverändert für Diagnose/Parser verfügbar halten. Normalisierung erst in einer Parserkopie durchführen.
2. **Symbologie getrennt vom Inhalt:** Data Matrix, QR, PDF417, Aztec, Code 128 und Code 39 sind Codierungsarten, keine Paketdienstnachweise.
3. **Alle Codes eines Etiketts:** Ein Etikett kann mehrere lineare und 2D-Codes enthalten. Erfassung muss jeden decodierbaren Code mit Position, Symbologie und Rohpayload erfassen. Nicht den ersten Treffer als den richtigen voraussetzen.
4. **Rollen trennen:** TrackID, ParcelNumber, Routingdaten, Empfängerinformationen und Kundenreferenzen sind verschiedene Datenfelder.
5. **Kontext vor Form:** Land, Produkt, Service, GLS-Feldmarker und vollständige Struktur sind aussagekräftiger als ein einzelnes Präfix oder eine Zeichenlänge.
6. **Fail closed:** Wenn die vollständige Struktur nicht eindeutig zuordenbar ist, Kandidaten anzeigen und manuelle Auswahl verlangen. Keine automatische Fehlzuordnung.
7. **Keine Altregel-Vererbung:** Ein historisches TRAKUNA-Muster (z. B. GLS beginnt mit Z) ist keine offizielle Regel. Alte Muster dürfen nur als ausdrücklich gekennzeichnete Kompatibilität und niemals als allgemeine GLS-Erkennung fortbestehen.
8. **Versionierte Evidenz:** Jede automatische Regel muss auf eine offizielle Spezifikation oder ein offizielles Herstellerbeispiel zurückführbar und durch Positiv- und Negativtests abgesichert sein.

## 2. GLS – maßgebliche ShipIT-Regeln (aktualisiert)

### 2.1 Offizielle Feldsemantik

Die GLS ShipIT REST API beschreibt im ParcelData-Objekt unter anderem:
- `TrackID`: eindeutige Paketkennung, genau 8 alphanumerische Zeichen.
- `ParcelNumber`: separate Paketnummer; für Reprint/Identifikation dokumentiert die API das Feld als 12 alphanumerische Zeichen. Nicht pauschal als ausschließlich numerisch behandeln.
- `Barcodes.Primary2D`: primärer strukturierter 2D-Payload.
- `Barcodes.Secondary2D`: sekundärer Payload, in offiziellen Beispielen mit Empfänger-/Adress- und Referenzdaten.
- `Barcodes.Primary1D`: separater Wert für den linearen Primärcode.
- `Primary1DPrint`: zeigt, ob der Primär-1D-Code gedruckt wird.
- Je nach Produkt, Ursprung, Ziel und Service können weitere Felder wie NDI1, NDI2 und UniShip befüllt sein.

Die API sagt ausdrücklich, dass der Inhalt des Barcode-Abschnitts abhängig von Versandursprung, Ziel und verwendeten Services variiert. Es gibt deshalb **kein einziges festes GLS-Payloadlayout**, das für alle Länder und Services angenommen werden darf.

### 2.2 GLS Primary2D – TrackID extrahieren

Offizielle GLS-Beispiele zeigen unterschiedliche Feldlayouts, z. B.:

```text
ADE 777DE 777abcdefghij2761234567YZ8YO127AA 3esa081538106 00560001001
AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001
ADE 777DE 77712345678901234567890TEST0258AAo 3esa123465760 02320001001
ADE 330DE 5012760305783276a45eCBdZ5K6M3VEAAGE 4 000150351 00377001001
```

Daraus gelten folgende belastbare Regeln:
- Die GLS-TrackID ist im offiziellen Primary2D-Datensatz als eigenes Feld/Token enthalten und besteht aus genau 8 alphanumerischen Zeichen.
- Die offiziellen Beispiele zeigen den TrackID-Wert unmittelbar vor dem Marker `AA`; nach `AA` kann ein service-/labelabhängiger Buchstaben-Suffix folgen. Offizielle Beispiele enthalten u. a. `AA`, `AAo`, `AAq`, `AAz` und `AAGE`.
- Parser müssen den achtstelligen TrackID-Kandidaten vom Marker und dessen Suffix trennen. Nicht den gesamten Token inklusive Marker/Suffix speichern.
- Die Extraktion muss auf Token-/Feldgrenzen und den umgebenden GLS-Primary2D-Kontext achten. Keine beliebige achtstellige Teilzeichenfolge aus einem unbekannten QR-Code herausziehen.
- Die Beispiele sind Belege für Varianten, keine vollständige Grammatik. Bei unbekannten Feldern/Services nicht starre Tokenanzahl oder feste Feldpositionen erzwingen.
- Ein GLS-Primär-2D-Payload darf nicht allein aufgrund der Symbologie als Data Matrix klassifiziert werden. Die API beschreibt das Feld Primary2D, aber keine universell verbindliche Symbologie für alle Labelvarianten.

### 2.3 GLS Primary1D / ParcelNumber

- `Primary1D` und `ParcelNumber` sind von `TrackID` getrennte Identifikatoren.
- Die offizielle API beschreibt `ParcelNumber` mit einer Länge von 12 alphanumerischen Zeichen; daher alte Regeln „11/12 Ziffern“ nicht als allgemeingültige GLS-Definition weiterverwenden.
- Eine decodierte lineare Nummer darf nur als GLS-ParcelNumber gelten, wenn die konkrete GLS-Label-/Feldzuordnung oder ein verlässlicher GLS-Kontext dies belegt.
- Ein alleinstehender numerischer Code, der auch zu UPS/DHL/anderen Anbietern passen könnte, bleibt unzugeordnet.

### 2.4 GLS Secondary2D

- Offizielle Beispiele zeigen Namen, Adresse, Ort, Referenzen und weitere Empfängerinformationen.
- Secondary2D ist nicht automatisch die Sendungsnummer.
- Niemals die erste achtstellige Zeichenfolge aus Empfänger-/Adressdaten als TrackID extrahieren.
- Empfänger- und Referenzinformationen dürfen nicht in das Trackingnummernfeld gelangen.

### 2.5 Zusätzliche GLS Code-39-/EAN-128-Codes

Das GLS ShipIT Benutzerhandbuch (deutsche Ausgabe 2024) beschreibt optionale Code-39- oder EAN-128-Barcodes im zusätzlichen Etikettenbereich. Je nach Konfiguration kann dort eine Referenznummer **oder die Track-ID** ausgegeben werden. Daher ist die ältere pauschale Aussage „dieser Code ist immer nur eine Kundenreferenz“ falsch.

Regel:
- Ein optionaler Code-39-/EAN-128-Code ist ein GLS-Kandidat, aber nicht allein aufgrund der Symbologie sicher als TrackID klassifiziert.
- Wenn der decodierte Wert exakt der achtstelligen TrackID eines unabhängig erkannten GLS-Primary2D-Datensatzes entspricht, ist die Zuordnung bestätigt.
- Wenn ein verlässlicher GLS-Kontext besteht, der Code aber nicht mit der TrackID übereinstimmt, als optionale Referenz/zusätzlichen Identifikator führen, nicht als zweite Sendung.
- Ohne GLS-Kontext oder sichere Feldzuordnung manuell bestätigen lassen.

### 2.6 GLS-Verbotene Altannahmen

Folgende Regeln sind **keine allgemeingültigen offiziellen GLS-Regeln** und dürfen nicht als automatische Erkennung verwendet werden:
- „GLS beginnt mit Z“.
- „GLS ist immer ein 8-stelliger Code 128“.
- „Jede 11-/12-stellige Zahl ist GLS“.
- „Jeder 2D-Code auf einem GLS-Etikett ist Data Matrix“.
- „Das GLS-Primary2D hat immer dieselbe Anzahl Tokens/Felder“.
- „Der erste 2D-Code oder erste Barcode auf dem Etikett ist immer die Trackingnummer“.
- „Jeder optionale Code 39/EAN-128 ist ausschließlich eine Referenznummer“.

Ein historischer Z-Präfix-Fallback darf nur als temporäre, separat dokumentierte Kompatibilitätsregel behandelt werden. Er ist nicht die Grundlage der GLS-Erkennung und darf eine offizielle Primary2D-/Primary1D-Auswertung nicht übersteuern.

## 3. Scannerverhalten für GLS und alle Anbieter

- Bevorzugt alle auf dem Etikett sichtbaren Codes in einem Scanvorgang erfassen (multi-barcode capability), sofern die Scannerbibliothek das unterstützt.
- Für jeden Treffer speichern: Rohpayload, erkannte Symbologie, Bildposition/BoundingBox, Scanzeit und ggf. AIM-Kennung.
- Bei mehreren GLS-Codes den Primary2D-Datensatz anhand seiner Struktur und nicht anhand der Reihenfolge identifizieren.
- Data Matrix kann je nach Scannerengine spezielle Erfassungsbedingungen haben; ein Scanner, der nur einen Code mittig erfasst, ist für dicht bedruckte Mehrfachcode-Etiketten eine Einschränkung. UI muss dann gezieltes Scannen der einzelnen Codes ermöglichen.
- Unscharfe, beschädigte oder teilweise abgeschnittene Codes nicht durch OCR/Heuristiken automatisch zu Trackingnummern machen.
- Rohpayload darf bei der Analyse nicht vorzeitig auf 120 Zeichen gekürzt werden; zuerst vollständigen Datensatz parsen, danach die kanonische Kennung validieren.

## 4. Andere Paketdienste

Die vorhandenen Anbieterregeln bleiben bis zu einer separaten Prüfung ihrer jeweils aktuellen offiziellen Spezifikationen unverändert. Für keinen anderen Anbieter werden GLS-Feldmarker, GLS-Längen oder GLS-Parserlogik wiederverwendet. Insbesondere DPD-Aztec/Code-128, Österreichische Post IdentCode, Hermes, UPS, FedEx und DHL brauchen jeweils eigene dokumentierte Parser und Tests.

## 5. Abnahmekriterien für jede GLS-Regeländerung

Eine Änderung ist erst dann als umgesetzt/abgenommen zu markieren, wenn:
1. Quelle und Versionsstand des offiziellen GLS-Dokuments dokumentiert sind.
2. Alle offiziellen Primary2D-Beispiele für AT und DE, einschließlich der dokumentierten Marker-Suffixvarianten, als Positivtests bestehen.
3. Secondary2D-Empfängerbeispiele und optionale Referenzcodes als Negativ-/Abgrenzungstests enthalten sind.
4. TrackID und ParcelNumber in Tests getrennt bleiben.
5. Zufällige achtstellige Werte, beliebige Z-Präfixe und fremde QR-Payloads nicht automatisch als GLS zugeordnet werden.
6. Mehrere Codes auf einem Etikett nicht dazu führen, dass der erste beliebige Treffer als Sendungsnummer gespeichert wird.
7. CI erfolgreich ist und echte GLS-Etiketten aus Österreich auf dem Android-Gerät praktisch getestet wurden.

## 6. Offizielle Quellen

GLS ShipIT REST API – Shipment Processing (TrackID, ParcelData, Barcodes, Feldvarianten und offizielle Beispielantworten):
https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html

GLS ShipIT REST API – Webservice Request Samples (Österreich, Deutschland, Inbound, mehrere Services und konkrete Primary2D-/Secondary2D-/Primary1D-Beispiele):
https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html

GLS ShipIT Barcodes class (offizielle Felder Primary2D, Secondary2D, Primary1D, Primary1DPrint, NDI1, NDI2, UniShip):
https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/classeu_1_1glsgroup_1_1fpcs_1_1datatypes_1_1soap_1_1v2_1_1shipmentprocessing_1_1_barcodes.html

GLS ShipIT Benutzerhandbuch DE 2024 (optionale EAN-128-/Code-39-Ausgabe als Referenznummer oder Track-ID):
https://shipit-download.gls-group.eu/documentation/GLS%20ShipIT_User%20Manual_DE%20V03-04%202024-02-21.pdf

Google ML Kit Barcode Scanning for Android:
https://developers.google.com/ml-kit/vision/barcode-scanning/android

Google Code Scanner:
https://developers.google.com/ml-kit/vision/barcode-scanning/code-scanner
