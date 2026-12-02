# TRAKUNA 2.0 – Anbietermatrix v1.0.2

- **Dateiversion:** 1.0.2
- **Matrix-ID:** TRK-CARRIER-MATRIX
- **Erstellt:** 2026-12-02
- **Status:** fachliche Referenz / Spezifikation; noch nicht vollständig in die App integriert
- **Gilt für:** TRAKUNA 2.0
- **Ersetzt:** v1.0.1 (unverändert archiviert)
- **Quellbranch:** `trakuna-2.0-carrier-detection`
- **Schutz:** Diese Datei ist unveränderlich. Jede inhaltliche Änderung erzeugt eine neue Datei mit höherer Versionsnummer.

## 1. Zweck und verbindliche Grundregeln

Diese Matrix trennt echte Sendungskennungen von anderen Daten, die auf Versandetiketten vorkommen. Eine Nummernfolge allein ist kein ausreichender Beweis für einen Paketdienst.

TRAKUNA muss mindestens vier Dinge getrennt speichern und auswerten:

1. **Rohwert:** exakt vom Scanner gelieferte Payload einschließlich strukturierter Felder, solange diese für die Auswertung benötigt werden.
2. **Symbologie:** zum Beispiel CODE_128, CODE_39, QR, DATA_MATRIX, PDF417 oder AZTEC.
3. **Kennungstyp:** TrackID, ParcelNumber, ShipmentID, Auftragsnummer, PIN, Kundenreferenz, Retourencode oder unbekannter Wert.
4. **Kanonische Sendungsnummer:** die tatsächlich an den Paketdienst zu übergebende Paketkennung – niemals automatisch der gesamte Routing-/QR-Payload.

### Entscheidungsstufen

| Status | Bedeutung | Erlaubte Aktion |
|---|---|---|
| AUTO | Vollständiger, eindeutiger und belegter Formatparser; keine konkurrierende Regel | Paketdienst darf vorausgewählt werden; Mitarbeiter bestätigt vor Speicherung/Übergabe |
| REVIEW | Format passt zu mehreren Diensten oder benötigt Etikettenkontext | Paketnummer anzeigen; Paketdienst anhand des gesamten Etiketts auswählen |
| MANUAL | Format nicht belegt oder Payload nicht sicher interpretierbar | Manuelle Nummern- und Anbietereingabe |
| REJECT | Sicher als Produktcode, Kunden-/Bestell-/Retourencode oder unzulässiger Payload erkannt | Nicht als Sendung übernehmen |

**Verbotene Abkürzungen:** keine Zuordnung nur nach Ziffernlänge, Präfix, Barcode-Existenz oder einem einzelnen OCR-Wort. Keine automatische Gleichsetzung von TrackID, ParcelNumber, Auftragsnummer, PIN und Referenz.

OCR darf einen vorhandenen Formatkandidaten nur mit räumlich demselben Labelbereich verbinden. Ein Paketdienstlogo/Name auf einem benachbarten oder überlagerten Etikett darf keinen fremden Barcode übernehmen.

## 2. Paketdienst-Matrix

### 2.1 GLS Österreich / ShipIT

**Offiziell dokumentierte Identifikatoren**

| Feld | Aufbau | Bedeutung | Erkennungsregel |
|---|---|---|---|
| TrackID | exakt 8 alphanumerische Zeichen | Hauptkennung eines GLS-Pakets | Allein nicht automatisch freigeben; mit verlässlichem GLS-Labelkontext verknüpfen |
| ParcelNumber | 11 oder 12 Ziffern (ShipIT-Dokumentation nennt beide Varianten) | 1D-Barcode-/Paketnummer | Nicht allein anhand der Länge zuordnen |
| PartnerParcelNumber | bis 50 alphanumerische Zeichen | Referenz eines Netzwerkpartners | Nicht als GLS-TrackID behandeln |
| ShipmentReference / ShipmentUnitReference | bis 40 alphanumerische Zeichen | Kunden-/Sendungsreferenzen | Nicht als Paketnummer behandeln |

**Österreichischer Primary2D-Aufbau**

- Die österreichische ShipIT-Beispielform verwendet den Länder-/Partner-Marker `AAT`.
- Die dokumentierte Nutzlast ist ein Feldsatz mit sieben getrennten Feldern.
- Die achtstellige TrackID steht als eigenes Feld unmittelbar vor dem `AA`-Marker.
- Die daneben stehende Primary1D-ParcelNumber bleibt eine andere Kennung.
- Nur den vollständigen, strukturell gültigen österreichischen Feldsatz parsen; keine Teilstring-Suche in beliebigen QR-/DataMatrix-Inhalten.
- Ausländische Präfixe (z. B. `ADE`) nicht automatisch als österreichisches Format behandeln.

**TRAKUNA-Entscheidung**

- Vollständiger gültiger österreichischer AAT-Primary2D-Feldsatz mit genau einer TrackID: **AUTO → GLS TrackID**.
- Primary1D-CODE_128 mit passender GLS-Labelkontextinformation: **REVIEW/AUTO erst nach bestätigter Feldregel**.
- Isolierte 8-stellige alphanumerische Tokens, 11-stellige oder 12-stellige Zahlen: **REVIEW**, nicht nach Länge zuweisen.
- Zwölf Ziffern kollidieren u. a. mit UPS/FedEx; elf Ziffern dürfen nicht pauschal als GLS eingestuft werden.
- Die früher diskutierte 13-stellige Nummernform wird nicht verallgemeinert. Einzelne beobachtete Werte dürfen keine allgemeine 13-stellige Regel erzeugen.
- Die bekannte Fehlzuordnung `8721335813708` darf nicht durch eine pauschale 13-stellige GLS-Regel erneut entstehen.

Quellen:
- GLS ShipIT REST – Shipment Processing und Identifier-Felder: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html
- GLS ShipIT REST – Tracking und Identifier-Felder: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_tracking.html
- GLS ShipIT – Beispielanfragen und Barcode-Payloads: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html

### 2.2 DPD Österreich

**Offiziell dokumentierte Identifikatoren**

| Feld | Aufbau | Bedeutung | Erkennungsregel |
|---|---|---|---|
| Paketnummer | 14 Ziffern | DPD-Paketkennung | Allein ohne Etikettenkontext mehrdeutig; DPD Österreich zeigt 14-stellige Paketnummer |
| PIN | `P` + 12 Ziffern (Beispiel-/Benachrichtigungs-PIN) | Abhol-/Umleitungs- oder Benachrichtigungsmerkmal je Prozess | Niemals als Paketnummer speichern |
| vollständiger 1D-Code | in der Paketscheinspezifikation definierter 28-Zeichen-CODE_128-Datensatz | Routing-, Ziel-, Tracking-, Service- und Länderfelder | Nur mit CODE_128 und vollständiger Struktur parsen |
| Aztec 2D | ISO/IEC 15434-Datensatz; bis zu 1000 Zeichen laut Spezifikation | strukturierte Versanddaten | Kein generisches Zahlenmatching; ISO-15434-Envelope und dokumentiertes DPD-Feldschema parsen |

**28-Zeichen-CODE_128**

- Die Paketscheinspezifikation beschreibt einen 28-stelligen CODE_128-Inhalt mit einem Routing-/Barcode-Kennzeichen, sieben Zeichen Ziel-/Routingfeld, 14 Zeichen Trackingfeld, drei Zeichen Servicecode und drei Zeichen Ziellandcode.
- Das erste Routingkennzeichen ist an die DPD-Routendatenbank gebunden. Eine unvollständige lokale Allowlist ist kein Beleg aller gültigen DPD-Routen.
- Das eigentliche 14-stellige Trackingfeld wird nur nach erfolgreicher Validierung des gesamten Datensatzes extrahiert.
- Ein isolierter 14-stelliger Wert kann DPD sein, kollidiert jedoch mit anderen Diensten und darf ohne DPD-Kontext nicht automatisch zugeordnet werden.

**Aztec 2D**

- DPD beschreibt den Inhalt auf Basis von ISO 15434.
- Nur nach erfolgreicher Prüfung des vollständigen DPD-Nachrichtenrahmens und der korrekten Feldposition darf der DPD-ParcelNumber-Wert extrahiert werden.
- Beliebige 14-stellige Teilstrings innerhalb eines Aztec-Payloads sind keine Sendungsnummern.

**TRAKUNA-Entscheidung**

- Vollständiger 28-Zeichen-CODE_128 mit validiertem Routingkennzeichen und passendem Feldlayout: **AUTO → extrahierte DPD-Paketnummer**.
- Vollständiger DPD-Aztec-Datensatz mit eindeutigem ParcelNumber-Feld: **AUTO → extrahierte DPD-Paketnummer**.
- Isolierte 14 Ziffern: **REVIEW**.
- `P` + 12 Ziffern: eigener Typ **PIN**, nicht Trackingnummer.
- Unbekanntes Routingkennzeichen, abweichende Länge oder fehlerhaftes Feldlayout: **REVIEW/MANUAL**, niemals durch Längenheuristik erzwingen.

Quellen:
- DPD Österreich – Paketverfolgung, Paketnummer und PIN: https://www.dpd.com/at/de/empfangen/paketverfolgung/
- DPD Paketschein-Spezifikation 2.4.1 (19.01.2021): https://esolutions.dpd.com/dokumente/DPD_Paketschein_Spezifikation_2.4.1_DE.pdf

### 2.3 Hermes Österreich

**Öffentlich belegbarer Stand**

- Hermes Österreich nennt für die Verfolgung eine Auftragsnummer oder Sendungs-ID, die auf der Paketquittung steht.
- Die öffentlich erreichbaren österreichischen Unterlagen legen kein vollständiges, allgemeines Barcode-/QR-Payload-Schema für alle Geschäftskundenetiketten offen.
- Ein Shop2Shop-QR kann die Berechtigung zum Erstellen/Drucken eines Paketscheins enthalten. Er ist nicht automatisch die spätere Sendungs-ID.
- Eine deutsche Hermes-Formatbeschreibung darf nicht ohne Beleg auf Österreich übertragen werden.

**Beobachtete, aber nicht öffentlich spezifizierte Datenfamilie**

- In bisherigen TRAKUNA-Testetiketten wurde eine österreichische 22-stellige Zahlenfamilie mit Präfix `104160` als Hermes beobachtet.
- Diese Beobachtung ist kein Beleg dafür, dass jede Nummer dieses Präfixes Hermes ist.
- Die Struktur kann zugleich die offizielle 22-stellige IdentCode-Prüfzifferlogik der Österreichischen Post erfüllen. Dadurch besteht eine echte Hermes/Post-Kollision.

**TRAKUNA-Entscheidung**

- 22-stelliges `104160…` ohne weiteren Kontext: **REVIEW**, nicht automatisch Hermes und nicht automatisch Österreichische Post.
- Eindeutiger Hermes-Marker/Logo im selben Etikettenbereich plus passend erkannte Kennung: **REVIEW** und Mitarbeiterbestätigung; spätere AUTO-Freigabe erst nach mehreren anonymisierten echten Labelbelegen und belastbarer Hermes-Spezifikation.
- Shop2Shop-/Abgabe-QR ohne extrahierbare Sendungs-ID: **REJECT als Sendungsnummer**; als Abgabe-/Labeltoken separat kennzeichnen, falls der Arbeitsablauf es benötigt.
- 14-stellige oder `H`-präfixierte Nummern nicht als österreichweit gültige Hermes-Formate annehmen, solange keine Österreich-spezifische offizielle technische Quelle vorliegt.

Quellen:
- Hermes Österreich – Hilfe/FAQ, Auftragsnummer oder Sendungs-ID von der Paketquittung: https://www.myhermes.at/privatkunden/service/hilfefaq/
- Hermes Österreich – Sendungsverfolgung: https://www.myhermes.at/sendungsverfolgung/
- Hermes Österreich – Geschäftskunden-AGB: https://www.myhermes.at/metanavigation/agb/agb-geschaeftskunden/

### 2.4 Österreichische Post

**Offizieller Geschäftskunden-IdentCode**

| Position | Länge | Inhalt |
|---|---:|---|
| 1–2 | 2 | Ursprung/Länder-/Partnerkennung; `10` = Österreich |
| 3–7 | 5 | von der Post zugewiesene Kundenreferenz |
| 8–15 | 8 | laufende Paketnummer |
| 16–17 | 2 | Produkt-/Prozesscode |
| 18–21 | 4 | Empfänger-PLZ (national) bzw. Länder-/Zielcode gemäß Spezifikation |
| 22 | 1 | Prüfziffer |

- Gültige dokumentierte Produkt-/Prozesscodes in der verwendeten Spezifikationsversion: `12`, `10`, `30`, `39`, `08`, `01`, `02`, `07`.
- Die Prüfziffer wird aus den ersten 21 Stellen mit 3/1-Gewichtung und Modulo 10 berechnet.
- Länge, Partnerkennung, Produkt-/Prozesscode und Prüfziffer müssen gemeinsam geprüft werden.
- Die Prüfung belegt nur ein passendes Format, nicht die Existenz einer Sendung im Postsystem.
- Kundenreferenz und laufende Nummer dürfen nicht als getrennte Trackingnummern behandelt werden.

**Kritische Hermes-Kollision**

Die beobachtete Hermes-Familie `104160…` kann dieselbe äußere 22-Zeichenstruktur und eine gültige Post-Prüfziffer aufweisen. Deshalb darf die Post-Regel nicht ohne Kontext jede gültige 22-stellige Nummer beginnend mit `10` automatisch als Post klassifizieren. Umgekehrt darf die Hermes-Regel das Präfix `104160` nicht als allgemeingültiges Hermes-Merkmal behandeln.

**TRAKUNA-Entscheidung**

- Vollständiger 22-stelliger IdentCode mit gültigem PPC, gültiger Prüfziffer und eindeutigem Post-Labelkontext: **AUTO → Österreichische Post**.
- Gültiger IdentCode ohne eindeutigen Labelkontext und mit überlappender Hermes-Beobachtungsfamilie: **REVIEW**.
- Ungültige Prüfziffer oder nicht dokumentierter PPC: **REJECT als Post-IdentCode**; manueller Fallback bleibt möglich.

Quellen:
- Österreichische Post – Kunden-Versandsoftware / aktuelle Dokumentenübersicht (führt V6.3): https://www.post.at/g/c/paket-kundensoftware-geschaeftlich
- Österreichische Post – Belabelungs- und Avisodatenfibel V6.3, November 2025, Kapitel 4, Seiten 26–28 (Barcodefelder, PPC und Prüfziffer): https://assets.post.at/-/media/Dokumente/De/Geschaeftlich/Versenden/Paket/Belabelungs-und-Avisodatenfibel-V6-3.pdf

### 2.5 UPS

**Dokumentierte Trackingnummer-Familien**

| Format | Bewertung |
|---|---|
| `1Z` + 16 alphanumerische Zeichen | starkes UPS-Format; bei vollständigem Treffer UPS-Kandidat |
| 12 Ziffern | UPS-Kandidat, aber Mehrdeutigkeit mit GLS/FedEx |
| `T` + 10 Ziffern | UPS-Kandidat; Label-/Produktkontext prüfen |
| 9 Ziffern | UPS-Kandidat; nicht ohne Kontext als Paketkennung speichern |
| 7–20 Zeichen Referenz-/PRO-/House-AWB-Werte | nicht pauschal als UPS-Trackingnummer behandeln |

**TRAKUNA-Entscheidung**

- vollständiges `1Z`-Format: **AUTO-Kandidat UPS**, vor Speicherung Bestätigung.
- 12 Ziffern: **REVIEW** (UPS/GLS/FedEx-Kollision).
- `T` + 10 Ziffern oder 9 Ziffern: **REVIEW**, bis Labelkontext/Symbologie und österreichischer Produktbezug ausreichend abgesichert sind.
- Referenznummern nie mit einer UPS-Trackingnummer gleichsetzen.

Quellen:
- UPS – Tracking Support, offizielle allgemeine Formatliste (1Z+16, 12 Ziffern, T+10 Ziffern, 9 Ziffern): https://www.ups.com/us/en/support/tracking-support
- UPS Österreich – lokale Sendungsverfolgung / Hilfe (veröffentlicht keine eigene abweichende Formatliste): https://www.ups.com/at/de/support/tracking-support
- UPS WorldShip – Glossar/Trackingnummern: https://www.ups.com/worldshiphelp/WSA/ENG/AppHelp/mergedProjects/CORE/Glossary/Glossary.htm

### 2.6 FedEx

**Offiziell beschriebene Label-/Barcodevarianten**

- FedEx Express verwendet weiterhin eine 12-stellige Sendungsverfolgungsnummer.
- Beim ASTRA-Code befindet sich die 12-stellige Nummer an Position 17–28 eines 32-stelligen Barcodes.
- Beim FDX 1D Code 128 liegt das Sendungsnummernfeld an Position 21–34; die ersten beiden Stellen sind Nullen. Die fachliche Express-Sendungsnummer bleibt 12-stellig.
- Der 2D-Barcode kann Daten gemäß ANSI MH10.8.3 in PDF417 enthalten.
- FedEx Ground verwendet u. a. den FedEx-spezifischen Barcode `96`; je nach Produkt kann auch SSCC-18 mit AI `00` vorkommen.
- Ein 14-stelliges Feld auf einem Label ist nicht automatisch eine eigenständige 14-stellige Trackingnummer; Form-ID und Trackingnummer müssen auseinandergehalten werden.

**TRAKUNA-Entscheidung**

- vollständiger ASTRA-/FDX-Barcode mit bekannter Feldstruktur und gültigem FedEx-Kontext: **AUTO → extrahierte FedEx-Kennung**.
- isolierte 12 Ziffern: **REVIEW** (UPS/GLS/FedEx-Kollision).
- isolierte 14 Ziffern: **REVIEW**, nicht pauschal FedEx.
- PDF417 nur nach feldorientiertem Parsing und Abgrenzung von Form-ID/Referenzen.

Quelle:
- FedEx Developer Portal Österreich – Versand-API und Label-/Barcodebeschreibung: https://developer.fedex.com/api/de-at/catalog/ship/docs.html

### 2.7 DHL Express / DHL eCommerce / DHL Parcel

**DHL Express**

- Die MyDHL API definiert die Waybill-/AWB-Nummer mit maximal 11 Zeichen; die übliche DHL-Waybillnummer umfasst 10 Ziffern.
- Das ist keine universelle Regel für alle DHL-Geschäftsbereiche.

**DHL eCommerce, DHL Parcel und weitere Produkte**

- Länderspezifische und produktspezifische Formate können abweichen; eine einzige globale Zahlenlängenregel ist nicht belastbar.
- Referenzen, LP-Nummern und Sub-IDs müssen von einer eigentlichen AWB/Sendungsnummer unterschieden werden.

**TRAKUNA-Entscheidung**

- 10- bis 11-stellige Nummer allein: **REVIEW**, nicht automatisch DHL.
- Automatische DHL-Zuordnung erst bei erkanntem DHL-Express-Labelkontext und passendem AWB-Feld oder durch einen später belegten produktspezifischen Parser.
- DHL-eCommerce-/Parcel-Formate bleiben **MANUAL/REVIEW**, bis Österreich-spezifische Labelbeispiele und offizielle Schemas vorliegen.

Quelle:
- DHL Express MyDHL API SOAP Developer Guide v2.40 (Februar 2026), Abschnitt AWBNumber: https://developer.dhl.com/sites/default/files/2026-02/DHL%20EXPRESS%20-%20MyDHL%20API%20-%20SOAP%20Developer%20Guide%20-%20v2.40_0.pdf

## 3. Konfliktmatrix – Regeln, die nicht automatisch entscheiden dürfen

| Rohformat / Situation | Kollidierende Anbieter bzw. Bedeutungen | Verbindliches Verhalten |
|---|---|---|
| 8 alphanumerische Zeichen | GLS TrackID und andere Referenz-/TrackIDs | GLS-Kontext erforderlich |
| 11 Ziffern | GLS ParcelNumber, DHL AWB, andere Referenzen | REVIEW |
| 12 Ziffern | GLS ParcelNumber, UPS, FedEx Express | REVIEW |
| 14 Ziffern | DPD, beobachtete Hermes-Familien, FedEx-Form-/Trackingfeld | REVIEW ohne Struktur-/Labelkontext |
| 22 Ziffern ab `10` | Österreichische Post IdentCode; beobachtete Hermes-Familie | Prüfziffer + PPC + Labelkontext; sonst REVIEW |
| `P` + 12 Ziffern | DPD PIN | PIN, nicht Sendungsnummer |
| beliebiger QR-/DataMatrix-/Aztec-Text | Abgabe-, Retouren-, Kunden-, Auftrags- oder Labeltoken | vollständigen Payload parsen; unbekannte Inhalte nicht übernehmen |
| mehrere Barcodes / mehrere Paketdienstlogos | überlagerte oder benachbarte Etiketten | Barcode nur dem räumlich verbundenen Etikett zuordnen; Konflikt → REVIEW |

## 4. Technische Implementierungsvorgaben

1. Parser müssen die Symbologie als verpflichtenden Eingabeparameter erhalten.
2. Strukturierte 2D-Payloads werden vor einer allgemeinen Normalisierung geparst.
3. Parser liefern mindestens `carrierId`, `identifierType`, `canonicalTrackingNumber`, `rawPayloadHash`, `symbology`, `evidenceSource`, `parserVersion` und `decision`.
4. Ein Parser darf mehrere Kandidaten zurückgeben; die UI darf nicht stillschweigend den ersten Kandidaten wählen.
5. Rohpayloads mit personenbezogenen Adress-/Empfängerdaten gehören nicht in öffentliche Unit-Tests, Logs oder GitHub-Issues.
6. Regressionstests verwenden synthetische oder ausdrücklich anonymisierte vollständige Labelpayloads.
7. Ein gespeicherter Datensatz enthält die Matrixversion, mit der er erkannt wurde. Dadurch lässt sich ein späteres Fehlrouting exakt auf die damals aktive Regelversion zurückführen.
8. Erst nach eindeutiger Zuordnung darf TRAKUNA die passende österreichische Geschäftskundenseite öffnen. Die eigentliche Buchung und Formularbefüllung bleibt beim Anbieterportal und wird nicht als automatische TRAKUNA-Aktion ausgegeben.

## 5. Abnahmematrix

Vor einer Freigabe müssen für jeden Anbieter mindestens folgende Fälle getestet werden:

- echtes, anonymisiertes Label aus Österreich mit vollständigem 1D-Rohwert und tatsächlicher Symbologie;
- echtes, anonymisiertes 2D-Label, sofern der Anbieter es nutzt;
- identische/überlappende Zahlenlängen eines anderen Anbieters;
- Kundenreferenz, PIN, Retouren-/Shop2Shop-QR und sonstiger Nicht-Trackingcode;
- beschädigter, abgeschnittener und fehlerhaft strukturierter Payload;
- mehrere Etiketten im selben Kamerabild;
- OCR-Marker eines anderen Etiketts in unmittelbarer Nähe;
- manuelle Korrektur und erneutes Öffnen des richtigen Business-Portals.

**Status v1.0.0:** Die Formatmatrix ist recherchiert und dokumentiert. Sie ist noch keine Bestätigung, dass alle Parser, Android-Scans oder realen Paketshop-Abläufe implementiert und getestet sind. Insbesondere DPD-Routendatenbank, österreichische Hermes-QR-Schema und Varianten aller DHL-/FedEx-Produktlinien bleiben offene Verifikationspunkte.

## 6. Quellenhierarchie und Ablösung alter Regeln

Diese Matrix v1.0.1 ist die aktuelle fachliche Referenz für TRAKUNA 2.0. Die frühere, unversionierte Datei `TRAKUNA-2.0-CODE-MATCHING.md` ist **historisch und nicht mehr normativ**. Sie enthält ältere Heuristiken (unter anderem automatische GLS-Zuweisung aus isolierten 8-/11-stelligen Werten und pauschale Zuordnungen aus 14-stelligen Feldern), die durch diese Matrix ausdrücklich ersetzt werden.

Für zukünftige Änderungen gilt:
- Der neueste versionierte Matrixstand ist maßgeblich; ältere Matrixdateien bleiben nur aus Auditgründen bestehen.
- Code und Tests müssen eine Matrixversion nennen. Eine Datei ohne Versionsnummer ist keine aktuelle Regelquelle.
- Bei Widerspruch gilt: aktuelle offizielle Anbieterspezifikation → diese versionierte Matrix → implementierte Parser-/Regressionstests. Ein älterer Test allein darf eine nicht belegte Regel nicht legitimieren.

## 7. Versions- und Änderungsregeln

Diese Dokumentreihe wird versioniert, nicht überschrieben.

- Dateiname: `TRAKUNA-2.0-ANBIETERMATRIX-vMAJOR.MINOR.PATCH.md`
- **MAJOR:** Matrixschema oder Erkennungslogik grundlegend inkompatibel geändert.
- **MINOR:** neue verifizierte Anbieter-/Produkt-/Labelvariante oder neue Parserregel.
- **PATCH:** Quellenkorrektur, Klarstellung oder redaktionelle Korrektur ohne Änderung der Erkennungsentscheidung.
- Jede neue Datei nennt Erstellungsdatum, Version, Status, Vorgängerversion und vollständige Änderungsbeschreibung.
- Frühere Dateien bleiben erhalten. Keine Umbenennung oder stille Änderung bereits veröffentlichter Versionen.
- App-Code und Build-Metadaten müssen die verwendete Matrixversion explizit ausweisen; eine Matrixversion darf nicht mit der Android-`versionCode`-Nummer verwechselt werden.

### Änderungsprotokoll

| Matrixversion | Datum | Änderung | Status |
|---|---|---|---|
| 1.0.0 | 2026-12-02 | Erste versionierte Referenz; Anbieterformate getrennt, Kollisionen offengelegt, AUTO/REVIEW/MANUAL/REJECT definiert | archiviert |
| 1.0.1 | 2026-12-02 | Veraltete unversionierte Code-Matching-Datei ausdrücklich als historisch markiert; Quellenhierarchie klargestellt | archiviert; durch 1.0.2 ergänzt |
| 1.0.2 | 2026-12-02 | Österreichische Post auf aktuelle V6.3-Primärquelle aktualisiert; UPS-Formatliste mit offizieller UPS-Quelle präzisiert | aktuelle Referenz; App-Integration in Arbeit |
