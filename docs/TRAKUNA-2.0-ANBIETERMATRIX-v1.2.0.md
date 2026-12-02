# TRAKUNA 2.0 – Anbietermatrix v1.2.0

- **Dateiversion:** 1.2.0
- **Matrix-ID:** TRK-CARRIER-MATRIX
- **Erstellt:** 2026-12-02
- **Vorgänger:** v1.1.0 (unverändert archiviert)
- **App-Zielversion:** 2.0.3 (Android versionCode 5)
- **Status:** Parser-/Bedienintegration auf Branch implementiert; Android-Build und Gerätetest für diesen Stand noch ausstehend
- **Gilt für:** österreichische Geschäftskundenetiketten, soweit die jeweilige Variante durch Primärquelle oder ausdrücklich gekennzeichnete Testbelege gestützt ist

## 1. Zweck und verbindlicher Ablauf

Eine Sendungsnummer ist nicht gleichbedeutend mit einem Paketdienst. Etiketten enthalten außerdem Kundenreferenzen, PINs, Retouren-/Abgabetokens, Produktcodes und Routingfelder.

TRAKUNA behandelt deshalb getrennt:

1. **Rohpayload:** wird nur während des Scans verarbeitet. Er kann personenbezogene Daten enthalten.
2. **Symbologie:** CODE_128, CODE_39, QR_CODE, DATA_MATRIX, PDF417 oder AZTEC.
3. **Kennungstyp:** z. B. TrackID, ParcelNumber, IdentCode, PIN oder Referenz.
4. **Kanonische Kennung:** der Wert, der tatsächlich in die Sammelliste und später in das Anbieterportal gehört.
5. **Entscheidung:** AUTO, REVIEW, MANUAL oder REJECT.

**AUTO** bedeutet nur, dass der vollständige Payload strukturell einem Anbieterformat zugeordnet wurde. Vor dem Speichern ist weiterhin eine Mitarbeiterbestätigung erforderlich.

**REVIEW** bedeutet, dass mehrere Anbieter oder Kennungstypen passen können. TRAKUNA zeigt Kandidaten, wählt aber keinen Anbieter automatisch aus.

**MANUAL** bedeutet, dass keine belegte Regel zutrifft. Der Mitarbeiter gibt Nummer und Anbieter anhand des Etiketts ein.

**REJECT** bedeutet, dass der Wert nachweisbar kein Sendungsidentifikator ist, etwa die hier beschriebene DPD-PIN.

Keine automatische Zuordnung allein anhand von Ziffernlänge, Präfix, Barcode-Existenz oder einem einzelnen OCR-Wort.

## 2. Österreichische Anbietermatrix

### 2.1 GLS Österreich / ShipIT

| Kennung | Dokumentierter Aufbau | TRAKUNA-Regel |
|---|---|---|
| TrackID | exakt 8 alphanumerische Zeichen | Formatkandidat; bei isoliertem 1D-Code REVIEW |
| ParcelNumber | 11 oder 12 Ziffern laut ShipIT-Feldbeschreibung | REVIEW; kollidiert mit anderen Anbietern |
| PartnerParcelNumber | bis 50 alphanumerische Zeichen | keine TrackID |
| ShipmentReference / ShipmentUnitReference | bis 40 alphanumerische Zeichen | Referenz, keine TrackID |

Das offizielle österreichische ShipIT-Beispiel enthält einen Primary2D-Feldsatz mit sieben Feldern und beginnt mit `AAT`. Die achtstellige TrackID steht im Feld unmittelbar vor `AA`; die Primary1D-ParcelNumber ist davon getrennt.

TRAKUNA extrahiert die TrackID nur aus dem vollständigen, strukturell passenden AAT-Feldsatz. Ein isolierter achtstelliger Code wird als GLS-Kandidat angezeigt, nicht ungeprüft gespeichert. Die bekannte Fehlzuordnung `8721335813708` darf nicht als GLS interpretiert werden.

**Noch nicht vollständig abgedeckt:** Primary1D-/ParcelNumber-Varianten ohne verlässlichen Etikettenkontext. Die ShipIT-API benötigt Geschäftskunden-Zugangsdaten; sie ist nicht Bestandteil des lokalen Scanners.

Primärquellen:
- https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html
- https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_tracking.html
- https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html

### 2.2 DPD Österreich

| Kennung | Aufbau | TRAKUNA-Regel |
|---|---|---|
| Paketnummer im 1D-Datensatz | 14 Zeichen: 4 alphanumerische + 10 numerische Zeichen | nur aus vollständigem 28-Zeichen-CODE_128-Datensatz extrahieren |
| DPD-PIN | `P` + 12 Ziffern | REJECT als Sendungsnummer |
| Kunden-/Routing-/Servicefelder | Bestandteil des vollständigen Barcode-Datensatzes | nicht als Paketnummer speichern |

Die Paketschein-Spezifikation beschreibt den 28-Zeichen-CODE_128-Aufbau als BarcodeID + 7 Zeichen Routing/Ziel + 14 Zeichen Trackingfeld + 3 Zeichen Service + 3 Zeichen Zielland. Die BarcodeID muss gegen die DPD-ROUTES-Datenbank validiert werden.

Der Parser prüft den vollständigen 28-Zeichen-Aufbau und extrahiert das 14-stellige Trackingfeld als **DPD-Kandidatenwert**. Das führende BarcodeID-Zeichen wird nicht gegen eine unvollständige lokale Allowlist geprüft: Die offizielle Spezifikation verlangt dafür die kundenspezifische `ROUTES.TAB`, die TRAKUNA nicht vorliegt. Deshalb wird der Anbieter **nicht automatisch zugewiesen**. Der Mitarbeiter muss DPD anhand des Etiketts auswählen/bestätigen. Ein isolierter 14-stelliger Wert bleibt REVIEW.

DPD-Aztec-2D verwendet einen ISO-15434-basierten Datensatz. Der Parser dieser App-Version extrahiert daraus noch keine DPD-Sendungsnummer. Unbekannte Aztec-Payloads bleiben deshalb ungelöst; es wird nicht nach zufälligen 14-stelligen Teilstrings gesucht.

Primärquelle:
- https://esolutions.dpd.com/dokumente/DPD_Paketschein_Spezifikation_2.4.1_DE.pdf

### 2.3 Hermes Österreich

Hermes Österreich veröffentlicht eine Auftragsnummer bzw. Sendungs-ID für die Sendungsverfolgung. Ein vollständiges öffentliches österreichisches Barcode-/QR-Feldschema für alle Geschäftskundenprodukte ist in den zugänglichen Unterlagen nicht belegt.

In den TRAKUNA-Testdaten wurde die 22-stellige Nummer `1041606105947440140304` als Hermes beobachtet. Dieses Einzelbeispiel ist **kein allgemeingültiger Hermes-Formatnachweis**. Die Nummer erfüllt außerdem die Prüfzifferstruktur des österreichischen Post-IdentCodes.

TRAKUNA-Regel:
- 22-stellige `104160…`-Nummer allein: REVIEW, niemals automatisch Hermes.
- Der bekannte beobachtete Wert in einem QR-Payload mit eindeutigem Hermes-/myHermes-Kontext kann als Hermes-Kandidat extrahiert werden; Mitarbeiter bestätigt.
- Ein generischer Shop2Shop-QR ohne expliziten Hermes-/myHermes-Marker wird nicht als Trackingnummer gespeichert. `SHOP2SHOP` allein beweist den Anbieter nicht.
- Es wird keine allgemeine 14-stellige oder `H…`-Regel für Österreich behauptet.

Quellen:
- https://www.myhermes.at/geschaeftskunden/uebersicht/
- https://www.myhermes.at/privatkunden/service/hilfefaq/
- https://www.myhermes.at/sendungsverfolgung/

### 2.4 Österreichische Post

Der Geschäftskunden-IdentCode besteht aus 22 Ziffern:

| Position | Inhalt |
|---|---|
| 1–2 | Länder-/Partnerkennung; `10` = Österreich |
| 3–7 | zugewiesene Kundenreferenz |
| 8–15 | laufende Paketnummer |
| 16–17 | Produkt-/Prozesscode |
| 18–21 | Empfänger-PLZ bzw. Zielcode gemäß Spezifikation |
| 22 | Prüfziffer |

Die in V6.3 genannten PPC-Werte sind `12`, `10`, `30`, `39`, `08`, `01`, `02`, `07`. Die Prüfziffer wird aus den ersten 21 Stellen mit alternierender 3/1-Gewichtung und Modulo 10 ermittelt.

TRAKUNA validiert Länge, Startkennung, PPC und Prüfziffer. Das belegt nur ein passendes Format, nicht die tatsächliche Existenz einer Sendung. Bei der beobachteten Hermes-Kollisionsfamilie bleibt es REVIEW; kein automatischer Post-Vorrang.

Primärquelle:
- https://www.post.at/g/c/paket-kundensoftware-geschaeftlich
- https://assets.post.at/-/media/Dokumente/De/Geschaeftlich/Versenden/Paket/Belabelungs-und-Avisodatenfibel-V6-3.pdf

### 2.5 UPS

Dokumentierte Trackingnummer-Familien:
- `1Z` + 16 alphanumerische Zeichen
- 12 Ziffern
- `T` + 10 Ziffern
- 9 Ziffern

Das vollständige `1Z`-Muster ist der stärkste rein formatbasierte Kandidat und wird als UPS vorgeschlagen, muss aber vor Speicherung bestätigt werden. Die anderen Formen bleiben REVIEW; 12 Ziffern überschneiden sich mit GLS/FedEx. Freight-/PRO-/House-AWB-Referenzen werden nicht pauschal als Pakettrackingnummern behandelt.

Primärquelle:
- https://www.ups.com/at/de/support/tracking-support
- https://www.ups.com/worldshiphelp/WSA/ENG/AppHelp/mergedProjects/CORE/Glossary/Glossary.htm

### 2.6 FedEx

FedEx Express verwendet weiterhin eine 12-stellige Trackingnummer. Die offiziellen österreichischen Entwicklerunterlagen beschreiben:
- ASTRA: 12-stellige Trackingnummer an Position 17–28 eines 32-stelligen Barcodes.
- FDX 1D: 14-stelliges Feld an Position 21–34; die ersten zwei Stellen sind Nullen, die eigentliche Express-Trackingnummer bleibt 12-stellig.
- Der FedEx 1D Barcode wird als CODE_128C beschrieben.
- 2D-Daten können im PDF417-Format nach ANSI MH10.8.3 vorliegen.

TRAKUNA behandelt isolierte 12- und 14-stellige Werte als REVIEW. ASTRA (32 Zeichen) und FDX 1D (34 Zeichen) werden bei CODE_128 anhand der dokumentierten Positionen ausgewertet. Die 12-stellige Trackingnummer wird als FedEx-Kandidat extrahiert, aber nicht automatisch zugewiesen. Ein FedEx-PDF417-Feldparser ist noch nicht implementiert.

Primärquelle:
- https://developer.fedex.com/api/de-at/catalog/ship/docs.html

### 2.7 DHL

Diese Matrix behandelt DHL Express getrennt von DHL eCommerce/Parcel. Die MyDHL API spezifiziert für DHL Express eine Waybill-/AWB-Nummer mit höchstens 11 Zeichen; die übliche Express-Nummer besteht aus 10 Ziffern. Andere DHL-Produkte können abweichende Länder-/Produktformate haben.

Eine isolierte 10- oder 11-stellige Nummer ist nur ein DHL-Kandidat, kein sicherer Nachweis. Ohne ein vollständiges produktspezifisches Format oder klares Etikettenmerkmal bleibt der Anbieter manuell zu bestätigen. Eine universelle DHL-Regel wird nicht behauptet.

Primärquelle:
- https://developer.dhl.com/

## 3. Verbindliche Konfliktmatrix

| Rohformat | Mögliche Bedeutung | Verhalten |
|---|---|---|
| 8 alphanumerische Zeichen mit Buchstaben und Ziffern | GLS TrackID oder andere Referenz | GLS-Kandidat; prüfen |
| 11 Ziffern | GLS ParcelNumber, DHL AWB, andere Referenz | GLS/DHL anzeigen; manuell auswählen |
| 12 Ziffern | GLS ParcelNumber, UPS, FedEx | GLS/UPS/FedEx anzeigen; manuell auswählen |
| 14 Ziffern | DPD, FedEx-Label-Feld | DPD/FedEx anzeigen; manuell auswählen |
| 22 Ziffern mit `104160` | beobachteter Hermes-Wert; ggf. Post-IdentCode | Hermes/Post-Konflikt sichtbar halten |
| `P` + 12 Ziffern | DPD-PIN | als Sendungsnummer ablehnen |
| beliebiger QR-/DataMatrix-/PDF417-/Aztec-Text | Tracking, Retoure, Kunden-/Abgabetoken, strukturierte Versanddaten | nur vollständige bekannte Schemata parsen |
| Barcode auf einem von mehreren benachbarten Etiketten | Anbieterzuordnung möglicherweise räumlich getrennt | kein OCR-/Logo-Mix; Konflikt manuell lösen |

## 4. Was TRAKUNA 2.0.2 tatsächlich umsetzt

Auf Branch `trakuna-2.0-carrier-detection`:
- Der Scanner übergibt die tatsächliche Symbologie an den Parser.
- `CarrierCodeMatcher.candidates(raw, symbology)` wird im Prüfdialog verwendet. Der Mitarbeiter sieht Formatkandidaten und Mehrdeutigkeiten; Kandidaten sind keine behaupteten Identitäten.
- Die achtstellige GLS-Kandidatenregel verlangt Buchstaben **und** Ziffern; acht reine Ziffern werden nicht als GLS TrackID vorgeschlagen.
- Isolierte 14-stellige Werte werden als DPD/FedEx-Kandidaten, nicht als Hermes, dargestellt.
- DPD-PIN `P + 12 Ziffern` wird als Nicht-Sendungskennung abgewiesen.
- Unbekannte 2D-Payloads werden nicht durch Teilstring-Suche interpretiert.
- Der Rohpayload wird nicht im Paketdatensatz gespeichert. Für nachvollziehbare Fehlersuche wird nur sein SHA-256-Hash protokolliert.
- Jeder gespeicherte Datensatz enthält Kennungstyp, Symbologie, Matrixversion und Payload-Hash.
- Bereits vorhandene dreispaltige Paketdatensätze werden weiterhin gelesen und als `UNRECORDED` gekennzeichnet; neue Datensätze verwenden das erweiterte Format.

**Grenze:** Kandidatenanzeige plus manuelle Bestätigung ist keine automatische Etiketten-/Logoerkennung. Die Google-Play-Code-Scanner-Oberfläche liest Barcodes, nicht den gesamten Etikettentext. Für eine belastbare Auflösung überlappender Nummernformate braucht es entweder den vollständigen strukturierten Barcode oder einen gesondert getesteten Etiketten-Kontextleser.

## 5. Abnahmetests vor Freigabe

Für jeden Anbieter werden reale, anonymisierte österreichische Testetiketten mit vollständiger Rohpayload und Symbologie benötigt. Mindestens:
- regulärer 1D- und vorhandener 2D-Barcode,
- überlappender Zahlenwert eines anderen Anbieters,
- Kundenreferenz/PIN/Retouren-/Shop2Shop-Token,
- beschädigter oder abgeschnittener Barcode,
- zwei benachbarte Etiketten,
- Korrektur von Nummer und Anbieter,
- Portalübergabe mit genau der bestätigten kanonischen Sendungsnummer.

Ohne diese Etikettensätze darf eine Formatregel nicht von REVIEW auf AUTO hochgestuft werden.

## 6. Versionierung und Änderungsprotokoll

Die Matrix wird niemals überschrieben. Jede fachliche Änderung erzeugt eine neue Datei.

- **MAJOR:** inkompatible Änderung am Matrixschema.
- **MINOR:** neue verifizierte Anbieter-/Produktvariante oder geänderte Parser-/Entscheidungslogik.
- **PATCH:** Quellenkorrektur/Klarstellung ohne Änderung der Entscheidung.

Ältere Dateien bleiben unverändert archiviert. App-Version, Android versionCode und Matrixversion sind getrennte Kennungen.

| Version | Datum | Änderung | Status |
|---|---|---|---|
| 1.0.0 | 2026-12-02 | Erste getrennte Anbietermatrix und Entscheidungsklassen | archiviert |
| 1.0.1 | 2026-12-02 | Quellenhierarchie und Ablösung alter Matching-Heuristiken | archiviert |
| 1.0.2 | 2026-12-02 | Post V6.3 und UPS-Formatliste präzisiert | archiviert |
| 1.1.0 | 2026-12-02 | Kandidatenmatrix in Prüfdialog integriert; PIN-Abweisung und Datensatz-Metadaten/Legacy-Migration | archiviert |
| 1.2.0 | 2026-12-02 | DPD 28-Zeichen-Code ohne unvollständige BarcodeID-Allowlist als REVIEW-Kandidat extrahieren; FedEx ASTRA/FDX1D-Trackingfelder positionsgenau extrahieren; generisches SHOP2SHOP nicht mehr als Hermes-Kontext werten | Implementierung auf Branch; Android-Build noch ausstehend |
