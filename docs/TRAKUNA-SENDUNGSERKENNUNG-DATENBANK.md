# TRAKUNA – Sendungserkennungs-Datenbank

Stand: 29.11.2026  
Zweck: nachvollziehbare, konservative Erkennung von Paketdienst-IDs und QR-/Barcode-Payloads. Diese Datei ist die zentrale technische Referenz für TRAKUNA 3.1. Sie trennt offizielle Formate, beobachtete Testdaten und noch nicht verifizierte Annahmen.

## Grundregeln

1. Nie einen Paketdienst allein aus einer beliebigen Ziffernfolge erraten.
2. Vollständige QR-/DataMatrix-Payloads vor dem Normalisieren auswerten. Symbologie-Präfixe wie `]Q3` dürfen entfernt werden, aber Nutzdaten nicht blind abschneiden.
3. Den tatsächlichen Tracking-Identifier aus strukturierten Versanddaten extrahieren – nicht automatisch die gesamte Routing-Payload kopieren.
4. Wenn mehrere Anbieter dieselbe Länge/Zeichenklasse verwenden, bleibt die Zuordnung mehrdeutig. Dann muss der Nutzer den Anbieter einmal bestätigen.
5. QR-Versand-/Abgabecoupons sind nicht automatisch Trackingnummern. Erst unterscheiden, ob die Payload eine Sendungs-ID oder nur eine Abgabe-/Labelberechtigung enthält.
6. Die Übergabe bleibt wie TRAKUNA 3.0: Nummer(n) in die Zwischenablage kopieren und das Geschäftskundenportal öffnen. Kein unbestätigtes automatisches Einfügen in fremde Webformulare.

## Verifizierte bzw. dokumentierte Formate

### GLS

Quelle: [GLS ShipIT REST – Track your parcels](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_tracking.html)

- `TrackID`: exakt 8 alphanumerische Zeichen.
- `ParcelNumber`: 11 oder 12 Ziffern.
- GLS-Labels können eine strukturierte `Primary2D`-Payload, eine `Secondary2D`-Payload und einen separaten `Primary1D`-Barcode enthalten.
- Die offizielle ShipIT-Dokumentation zeigt in `Primary2D` die TrackID und getrennt davon `Primary1D` als 1D-Barcodeinhalt.
- 12-stellige Nummern sind nicht automatisch GLS: sie überschneiden sich mit UPS- und FedEx-Formaten. Ohne eindeutigen GLS-Kontext nicht automatisch zuordnen.
- Ein GLS-Primary2D-Payload beginnt in den dokumentierten Beispielen mit `ADE `; die 8-stellige TrackID steht unmittelbar vor dem `AA`-Marker.

Beobachtete TRAKUNA-Testdaten (vom Nutzer):
- `Z4EIOR5P` → GLS TrackID.
- `31220879741` → GLS-Nummer, 11-stellig.
- `8721335813708` → darf nicht als GLS fehlzugeordnet werden.

### Hermes

Quellen:
- [Hermes Business-Portal – Sendungsrecherche](https://business.myhermes.de/hilfebereich)
- [Hermes Österreich – Sendungsverfolgung](https://www.myhermes.at/sendungsverfolgung/)
- [Hermes Mobiler Paketschein](https://www.myhermes.de/versenden/mobiler-paketschein/)

Dokumentiert im Hermes-Business-Hilfebereich:
- 14-stellige Sendungsnummer oder `H` gefolgt von 19 Ziffern.
- Weitere Suchmerkmale wie Kundenreferenz, Quittungsnummer und Barcode der Benachrichtigungskarte existieren; sie sind nicht automatisch gleichbedeutend mit einer Sendungsnummer.
- Hermes Österreich verweist auf Auftragsnummer/Sendungs-ID aus Paketquittung oder Rechnung.

Mobiler Paketschein / QR:
- Hermes beschreibt einen QR-Code, den der PaketShop scannt, um den Paketschein zu drucken.
- Die öffentlich auffindbare Anleitung veröffentlicht kein vollständiges technisches QR-Payload-Schema.
- Deshalb darf TRAKUNA einen unbekannten Shop2Shop-QR nicht einfach als 14-/20-stellige Trackingnummer behandeln. Nur einen im Payload eindeutig identifizierten Hermes-Identifier extrahieren. Ist es ein Abgabe-/Labeltoken ohne Sendungs-ID, muss die App diesen Zustand anzeigen statt eine falsche Nummer weiterzuleiten.
- Eine QR-Payload mit explizitem Hermes-/myHermes-/Shop2Shop-Kontext und genau einem passenden Identifier kann zu Hermes aufgelöst werden. Ein 14-stelliger Wert ohne Hermes-Kontext bleibt wegen Formatüberschneidungen unzugeordnet.

Beobachtete TRAKUNA-Testdaten (vom Nutzer):
- `1041606105947440140304` → Hermes, 22-stellige beobachtete österreichische Geschäftskundenfamilie. Nicht als allgemeingültig offiziell dokumentiertes Format ausgeben.
- Hermes Shop2Shop QR: reale Payload-Struktur noch nicht öffentlich belegt; Parser benötigt einen echten anonymisierten Scanwert für einen verifizierten Regressionstest.

### DPD

Quelle: [DPD Austria – FAQ Paketnummer](https://www.dpd.com/at/en/support/faq/faq-receiving-parcels/)

- DPD Austria nennt eine 14-stellige Paketnummer.
- Vollständige 28-stellige Code-128-Labelpayloads können zusätzliche Präfix-, Routing-, Service- und Länderfelder enthalten. Die aktuelle TRAKUNA-Regel extrahiert daraus das 14-stellige Trackingfeld nur bei passender Gesamtstruktur.
- Eine isolierte 14-stellige Zahl ist nicht eindeutig genug, um DPD automatisch auszuwählen: Überschneidung mit Hermes und FedEx.

### UPS

Quelle: [UPS Tracking Support – Tracking number formats](https://www.ups.com/us/en/support/tracking-support)

Veröffentlichte Formate:
- `1Z` + 16 alphanumerische Zeichen.
- 12 Ziffern.
- `T` + 10 Ziffern.
- 9 Ziffern.
- Weitere 7–20-stellige Referenzarten existieren, sind aber nicht pauschal als Paketnummer zu behandeln.

12-stellige Nummern überschneiden sich mit GLS und FedEx. Deshalb keine automatische Zuordnung allein anhand der Länge.

### FedEx

Quelle: [FedEx – Identifying service type / tracking formats](https://www.fedex.com/en-pl/customer-support/faq/fedex-account/identify-service-type.html)

- FedEx Express: 12-stellige Trackingnummer.
- FedEx Domestic FDS 2.0 (Polen): 13-stellige Trackingnummer.
- Formate können je Land und Produkt abweichen. Die 12-stellige Variante ist in TRAKUNA mehrdeutig (auch GLS/UPS); 13-stellig wird ohne weiteren Beleg nicht pauschal einem Anbieter zugeordnet.

### Österreichische Post

Quelle: [Austrian Post – Labelling and Pre-Advice Manual v6.2, July 2025](https://assets.post.at/-/media/Dokumente/En/Geschaeftlich/Versenden/Paket/Labelling-and-Pre-Advice-Manual-V6-2_ENG.pdf)

- Der Paket-IdentCode besteht aus 22 Ziffern.
- Struktur: Partnerkennung (Position 1–2; Österreich = `10`), Kundennummer (3–7), laufende Nummer (8–15), Produkt-/Prozesscode (16–17), Ziel-PLZ/-Land (18–21), Prüfziffer (22).
- Dokumentierte PPC-Werte: `12`, `10`, `30`, `39`, `08`, `01`, `02`, `07`.
- Prüfziffer: Modulo 10 mit 3/1-Gewichtung. Der Code muss zusätzlich die Barcode-Spezifikation erfüllen.
- Die aktuelle Erkennung prüft Länge, Partnerkennung, PPC und Prüfziffer. Das ist eine Formatprüfung, keine Online-Validierung der tatsächlichen Sendung.

## Was „zuverlässig“ bei TRAKUNA bedeutet

- Formatvalidierung und tatsächliche Existenz einer Sendung sind zwei verschiedene Dinge.
- Ohne authentifizierte Carrier-API oder Anbieterabfrage kann TRAKUNA nicht beweisen, dass eine Nummer im Carrier-System existiert.
- GLS ShipIT Tracking-API ist laut Dokumentation an kundenspezifische Endpunkte und Zugangsdaten gebunden; diese sind nicht im Projekt hinterlegt.
- Deshalb ist der verlässliche Offline-Modus: Payload parsen, Kandidaten bilden, Mehrdeutigkeiten offen anzeigen, falsche automatische Zuweisung verhindern, Nutzerkorrektur speichern und anschließend den 3.0-Portalablauf ausführen.

## Offene Verifikation

1. Hermes Shop2Shop QR: anonymisierten Rohwert aus einem echten Scan erfassen (keine Empfängeradresse oder personenbezogenen Angaben mitsenden). Ohne dieses Beispiel wäre ein exakter Parser geraten.
2. GLS: mit realen 8-stelligen TrackIDs, 11-stelligen ParcelNumbers, 12-stelligen ParcelNumbers und vollständigen Primary2D-Codes testen.
3. Carrier-Formatdaten laufend gegen offizielle Anbieterunterlagen aktualisieren; Drittanbieter-Formatlisten nur als Hinweise, nicht als maßgebliche Quelle verwenden.

## Implementierungsort

- Parser: `app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt`
- Regressionstests: `app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt`
- Diese Datei ist die zentrale, versionierte Referenz der Erkennungsregeln für TRAKUNA 3.1.

## TRAKUNA 3.1 Parser- und UI-Schutzregeln

- Scanner-Payloads bis 4 KB werden angenommen, damit umfangreichere QR-/DataMatrix-Daten nicht schon vor dem Parser verworfen werden.
- GS1-Trennzeichen (Group Separator) sowie Tab/CR/LF werden beim Eingangscheck toleriert; unbekannte Steuerzeichen werden abgewiesen.
- Scanquelle (QR-Code, DataMatrix, PDF417 oder normaler Barcode) wird intern unterschieden.
- Wenn ein 2D-Code keinen eindeutigen Tracking-Identifier enthält, wird kein kompletter Routing-/Coupon-Text als Sendungsnummer gespeichert oder weitergeleitet.
- Die Scan-Prüfansicht ist sofort editierbar; ein zusätzlicher „Bearbeiten“-Schritt vor der Korrektur entfällt.
- Die 3.1-Oberfläche nutzt den metallischen Graphit-/Stahl-Look mit Waldgrün, Gold, Kupfer und Electric Blue. Die originale W-Signatur-Grafik wird unverändert aus 3.0 übernommen.
