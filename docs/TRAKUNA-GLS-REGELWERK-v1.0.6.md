# TRAKUNA – offizielles GLS-Barcode- und Labelregelwerk v1.0.6

- Stand: 2026-12-02
- Ersetzt für GLS: v1.0.4 und alle älteren GLS-Aussagen in allgemeinen Carrier-Dokumenten.
- Maßgebliche offizielle technische Basis: GLS ShipIT REST API 5.2.5 und GLS ShipIT Benutzerhandbuch DE V03-04 (21.02.2024).
- Geltungsbereich der automatischen Erkennung: nur GLS-Payload-Strukturen, deren Feldaufbau anhand offizieller Beispiele ausreichend belegt ist.
- Leitprinzip: TrackID, ParcelNumber, Kundenreferenz und optionale Zusatzbarcodes bleiben unterschiedliche Datenarten. Bei fehlender eindeutiger Struktur wird nichts automatisch GLS zugeordnet.

## 1. Offizielle Feldsemantik

GLS ShipIT dokumentiert im ParcelData-Kontext:
- `TrackID`: acht alphanumerische Zeichen, Hauptkennung eines Pakets.
- `ParcelNumber`: separater Paketidentifikator / 1D-Barcodewert.
- `Primary2D`, `Secondary2D`, `Primary1D` und weitere Barcodedaten. Welche Felder befüllt sind, hängt unter anderem von Versandursprung, Ziel und genutzten Services ab.

**Wichtige Korrektur zur Feldlänge:** Die offizielle ShipIT-Dokumentation ist bei ParcelNumber-Angaben nicht durchgehend einheitlich:
- Create-Parcels-Beispiele zeigen eine numerische ParcelNumber / Primary1D mit 11 oder 12 Ziffern.
- Die Tabelle zur Update-Parcel-Weight-Operation beschreibt ParcelNumber als numerisch und nennt 11 oder 12 Stellen.
- Die Reprint-Parcel-Tabelle beschreibt das 1D-Barcodefeld ParcelNumber dagegen als 12 Zeichen alphanumerisch.
- Ein Beispielkörper im Update-Parcel-Weight-Abschnitt weicht zudem von dessen Tabellenbeschreibung ab.

Daher darf TRAKUNA daraus **keine universelle GLS-Regex** für jeden Auftrag und jedes Land ableiten. Im derzeit belegten Create-Parcels-/Primary1D-Pfad sind 11-/12-stellige numerische Werte lediglich GLS-Kandidaten für manuelle Bestätigung. Sie werden wegen Überschneidungen niemals allein anhand der Länge automatisch GLS zugewiesen. Andere ParcelNumber-Formen benötigen einen verifizierten konkreten Feldkontext.

## 2. Primary2D – TrackID-Erkennung

### 2.1 Offiziell belegte Beispiele

Die aktuelle offizielle ShipIT-Beispielsammlung enthält unter anderem:

```text
ADE 777DE 7771234567890 1234567890 TEST1234AA 3esa123465760 02320001001
ADE 777CH 2341234567890 1234567890 TEST5678CC 2 02013963 02320001001 1234567890
AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001
ADE 777NL 1231234567890 1234567890 TEST0258CC 2 02005656 AG02320001001 01053042466616
```

Weitere offizielle Antworten enthalten:
- ein kompaktes Routingfeld ohne Ländersuffix, z. B. `ADE 777 ...`;
- TrackID am Ende eines längeren Primary2D-Feldes;
- Marker-/Servicevarianten wie `AA`, `AAGE`, `AAf`, `AAw`, `AAz` sowie der eigenständige Marker `CC`.

Die Beispiele belegen verschiedene Layouts; sie begründen keine universelle Feldposition oder feste Anzahl von Tokens.

### 2.2 Aktuell erlaubte Parserregel

TRAKUNA darf den TrackID automatisch nur dann aus Primary2D extrahieren, wenn die gesamte bekannte Feldstruktur zusammenpasst:
1. Der erste Token ist ein GLS-Länder-/Datensatzpräfix im bekannten Stil, z. B. `ADE` oder `AAT`.
2. Der folgende Routingtoken entspricht einem belegten Muster: drei Ziffern, optional gefolgt von einem zweistelligen Ländercode (z. B. `777`, `777DE`, `520AT`).
3. In genau einem späteren Payloadfeld steht ein achtstelliger alphanumerischer Wert direkt vor einem der offiziell belegten Marker `AA` oder `CC`.
4. Für `AA` sind in offiziellen Beispielen kein Suffix und ein Buchstaben-Suffix von bis zu zwei Zeichen belegt. `CC` wird in den ausgewerteten offiziellen Beispielen ohne weiteren Suffix verwendet. Der jeweilige Marker samt zulässigem Suffix muss das Feld beenden.
5. Es muss genau ein Kandidat gefunden werden. Kein Treffer oder mehrere Treffer bedeutet: keine automatische GLS-Zuweisung.

Dies ist eine **bewusst begrenzte Grammatik für belegte Primary2D-Varianten**, keine Behauptung, alle weltweiten GLS-Formate abzudecken. Andere offizielle Länder-/Serviceformate bleiben unzugeordnet, bis ihr konkretes Feldmapping dokumentiert und getestet ist.

### 2.3 Nicht unterstützte offizielle Speziallayouts

Die offizielle internationale Beispielsammlung enthält auch abweichende Datenformen, etwa das deutsche Versandbeispiel nach Argentinien mit Routingtoken `500DEEFDX...`. Dieses Layout passt nicht zur aktuell implementierten TrackID-Grammatik. TRAKUNA darf darin keine achtstellige Teilzeichenfolge erraten. Es bleibt bis zur gesonderten Analyse manuell/unaufgelöst.

## 3. Primary1D / ParcelNumber

- `Primary1D` ist in den Create-Parcels-Beispielen der lineare Paketnummernbarcode und entspricht dort der ParcelNumber.
- Die bekannten österreichischen/deutschen Beispiele liefern 11-/12-stellige numerische Werte.
- Solche Zahlen sind wegen Formatüberschneidungen lediglich GLS-Kandidaten; Anbieterbestätigung erforderlich.
- Eine beliebige 8-stellige alphanumerische Zahl oder ein 12-/14-stelliger alphanumerischer String wird nicht allein durch Länge oder Präfix zur GLS-ParcelNumber.
- Kein alphanumerischer ParcelNumber-Parser wird aktiviert, bis die konkrete Label-/Servicevariante anhand eines offiziellen Beispiels sicher zugeordnet ist.

## 4. Secondary2D

- Offizielle Beispiele enthalten dort Empfänger-/Adressdaten und Referenzen.
- Secondary2D darf nicht als Primary2D behandelt werden.
- Es wird keine TrackID aus beliebigen achtstelligen Teilstrings der Empfänger- oder Referenzdaten extrahiert.

## 5. Optionale EAN-128- / Code-39-Zusatzbarcodes

Die offizielle ShipIT API beschreibt `BarcodeContentType` mit zwei möglichen Inhalten:
- `TRACK_ID`
- `SHIPMENT_REFERENCE`

Das GLS-Benutzerhandbuch bestätigt, dass ein optionaler EAN-128- oder Code-39-Zusatzbarcode auf dem Etikett eine Referenznummer **oder** die Track-ID enthalten kann.

Folgerung:
- Code 39 oder EAN-128 allein beweist weder TrackID noch Kundenreferenz.
- Eine isolierte achtstellige lineare Kennung bleibt ein manueller GLS-Kandidat; auch ein führendes `Z` ändert daran nichts.
- Wenn ein unabhängig und strukturell erkannter Primary2D-Datensatz vorliegt und der Zusatzbarcode exakt mit dessen TrackID übereinstimmt, kann die Identität als übereinstimmend dokumentiert werden.
- Ein abweichender Zusatzcode wird nicht automatisch als zweite Sendung gespeichert; er bleibt eine Referenz/ein zusätzlicher Identifier bis zur manuellen Prüfung.

## 6. Verbotene Altannahmen

Folgende Heuristiken sind keine allgemeinen GLS-Regeln und dürfen nicht automatisch zuordnen:
- `GLS beginnt mit Z`.
- jeder isolierte 8-stellige alphanumerische Code ist eine GLS-TrackID;
- jede 11-/12-stellige Zahl ist eine GLS-Paketnummer;
- jedes GLS-2D-Etikett verwendet dieselbe Symbologie oder dieselbe Tokenanzahl;
- das erste erkannte Barcodeelement ist die Trackingnummer;
- jeder optionale Code-39-/EAN-128-Code ist ausschließlich Referenz oder ausschließlich TrackID;
- ein beliebiger Text mit dem Wort `GLS` oder `ShipIT` macht eine enthaltene achtstellige Zeichenfolge zur TrackID.

## 7. Scanner- und App-Regeln

- Rohpayload, Symbologie und AIM-Präfix getrennt erfassen; Rohdaten nicht vor dem Parsing normalisieren oder abschneiden.
- GLS Primary2D nur mit obiger Strukturregel automatisch auflösen.
- Isolierte 8-Zeichen-TrackID-Formen (auch `Z...`) und numerische Primary1D-Kandidaten manuell bestätigen lassen.
- Wenn die Scannerbibliothek nur einen Code pro Scan liefert, die übrigen Codes auf dem Label einzeln erfassen können; Scanreihenfolge darf keine Providerzuordnung bestimmen.
- Nicht erkannte oder nicht unterstützte internationale Layouts bleiben unzugeordnet statt heuristisch ausgelesen zu werden.

## 8. Umsetzung und Prüfstatus in TRAKUNA 2.0

- Codeanpassung v1.0.6: die automatische Z-Präfix-Compat-Regel wurde entfernt.
- Die allgemeine 2D-Fallbackregel, die bloß nach `GLS`/`ShipIT`-Text und einem achtstelligen Token suchte, wurde entfernt.
- Der Primary2D-TrackID-Marker muss am Ende des betreffenden Feldes stehen; mehrere Treffer werden abgewiesen.
- Offizielle DE-/AT-/CH-/NL-Primary2D-Layouts einschließlich `AA`-/`CC`-Markern und dokumentierter `AA`-Suffixvarianten bleiben als Positivtests hinterlegt.
- Negativtests decken isolierte Z-Kennungen, generische GLS-Textpayloads, fehlerhafte Markersuffixe und ein noch nicht unterstütztes internationales Layout ab.
- Die Änderungen sind committed; CI muss den aktuellen Code-Head noch erfolgreich durchlaufen.
- Erfolgreiche Unit-Tests allein ersetzen keine realen GLS-Etiketten-Scans auf Android.

## 9. Offizielle Quellen

**GLS ShipIT REST API – Processing shipments (Version 5.2.5; Dokumentationsgeneration 27.08.2026):**
https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html

**GLS ShipIT REST API – Webservices Requests Samples (Create parcel, DE/AT/CH/NL und weitere Länder-/Servicebeispiele):**
https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html

**GLS ShipIT Benutzerhandbuch DE V03-04 (21.02.2024), Label-Einstellungen – optionale EAN-128-/Code-39-Ausgabe als TRACK_ID oder SHIPMENT_REFERENCE:**
https://shipit-download.gls-group.eu/documentation/GLS%20ShipIT_User%20Manual_DE.pdf


## Ergänzung v1.0.6 – offizielle `CC`-Variante

Die aktuelle GLS-Beispielsammlung enthält für Sendungen nach Schweiz und Niederlande ebenfalls achtstellige TrackIDs, diesmal unmittelbar vor `CC` statt `AA`. Der Parser unterstützt deshalb nun `CC` als eigenständigen, am Feldende stehenden Marker. Positivtests verwenden die offiziellen CH- und NL-Beispiele. Für `CC` wird kein zusätzlicher Suffix angenommen, weil dafür in den geprüften Beispielen kein Beleg vorliegt.
