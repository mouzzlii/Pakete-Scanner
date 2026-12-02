# Historische Entwicklungsbasis – TRAKUNA 3.2.1.x

> **Historisch, nicht die aktuelle Produktversion.** Dieses Dokument hält technische Entscheidungen der früheren 3.2.1.x-Basis fest. Die aktuelle Produktlinie ist TRAKUNA 2.0; der separate Testzweig ist V4 TEST ONLY. Aktueller Status: [TRAKUNA 2.0 – V4 TEST ONLY](TRAKUNA-2.0-V4-TEST-ONLY.md).

## Versionsfolge
Diese Version folgt auf TRAKUNA 3.2.1. Android versionCode: 36.

## Änderungen in 3.2.1.2

- Android-Version angehoben: `versionName 3.2.1.2`, `versionCode 37`.
- Startoberfläche neu geordnet: zwei getrennte Hauptabläufe „Kundenannahme“ und „Versandlabel erstellen“ statt aller Arbeitsaktionen auf einer Seite.
- Kundenannahme als eigener Ablauf: QR-Code, DataMatrix, PDF417, Aztec und lineare Paketlabel-Barcodes werden über Google Code Scanner gelesen; manuelle Eingabe bleibt verfügbar.
- Historische GLS-Erkennung anhand isolierter 8-stelliger TrackIDs bzw. 11-/12-stelliger ParcelNumbers; diese Heuristik wurde im separaten GLS-Matrix-Neubauzweig zur Vermeidung unbelegter Zuordnungen entfernt.
- GLS wird für automatische Erkennung nur aus einem vollständigen, validierten österreichischen ShipIT-Primary2D-Payload aufgelöst. Isolierte TrackID-/ParcelNumber-Werte bleiben ohne vollständigen Labelkontext unzugeordnet.
- Versandlabel-Ablauf: Anbieter auswählen und offizielles österreichisches Geschäftskundenportal öffnen. Nach dem Download kann das Label weiterhin über „Teilen → TRAKUNA“ importiert und gedruckt werden.
- Direkte Versandbuchung und Label-Erstellung über Carrier-APIs sind weiterhin nicht implementiert; TRAKUNA kennzeichnet die Portalübergabe ausdrücklich als manuellen Zwischenschritt.
- Keine Kundendaten werden für eine nicht verfügbare API zwischengespeichert oder an nicht freigegebene Endpunkte übertragen.

## Änderungen in 3.2.1.3 (in Prüfung)

- Android-Version: `versionName 3.2.1.3`, `versionCode 38`.
- Android-App-Label ist versionsneutral (`TRAKUNA`), damit keine alte Versionsnummer unter dem App-Symbol stehen bleibt.
- Die Versionsnummer auf der Startseite wird direkt aus `BuildConfig.VERSION_NAME` gelesen, statt als Text fest eingebaut zu sein.
- Sendungsliste nach Paketpartner gruppiert; Einträge innerhalb der Gruppe nach Sendungsnummer sortiert.
- Suchfeld normalisiert Leerzeichen und Bindestriche und durchsucht Sendungsnummern sowie Paketpartner; Trefferanzahl und kein-Treffer-Zustand werden angezeigt.
- Einzelaktionen „Bearbeiten“ und „Entfernen“ liegen in einem kompakten Zeilenmenü, damit die Liste weniger überladen wirkt.
- Optionales lokales Paketlager ergänzt: Lagerplatz (Regal/Fach) sowie Status EINGELAGERT, ABHOLBEREIT und ABGEHOLT. Das Modul ist standardmäßig deaktiviert und kann unter Einstellungen aktiviert werden.
- Lagerdaten werden getrennt in `filesDir/trakuna-warehouse-v1.tsv` gespeichert; Trackingnummern werden nicht zusätzlich in der Lagerdatei dupliziert. Das Lager bleibt mit internen Sendungs-IDs verknüpft.
- Die Lagerliste nutzt dieselbe sichere Sendungsnummernsuche und kann zusätzlich nach Lagerplatz suchen. Beim Entfernen einer Sendung wird ihr Lagerdatensatz mit entfernt.
- Ein externer Lagereditor/WMS ist nicht angebunden. Einbindung vorhandener Systeme bleibt eine spätere Option; keine kostenpflichtige oder nicht verifizierte Schnittstelle wird vorausgesetzt.

## Recherche – österreichische Geschäftskundenformate (30.11.2026)

### GLS Österreich / ShipIT – verbindliche Erkennungsbasis im Neubauzweig
- ShipIT führt `TrackID`, `ParcelNumber`, `Barcodes.Primary2D` und `Barcodes.Primary1D` als getrennte Felder. Diese Werte dürfen nicht gleichgesetzt oder aus ihrer Länge gegenseitig abgeleitet werden.
- Die offizielle Feldbeschreibung nennt für `TrackID` acht alphanumerische Zeichen; `ParcelNumber` ist ein separates numerisches Feld (die Dokumentation nennt 11/12 Stellen je nach Beschreibung/Beispiel). Das sind Felddefinitionen, aber allein keine ausreichenden Belege zur automatischen Erkennung eines isoliert gescannten Codes.
- Der offizielle österreichische ShipIT-Beispielpayload für `Primary2D` beginnt mit `AAT`; die TrackID steht als eigenes Feld unmittelbar vor dem `AA`-Marker (Beispiel: `TEST5678AA`). Die neue Erkennung akzeptiert ausschließlich die vollständige siebenfeldrige österreichische Beispielstruktur und extrahiert daraus die achtstellige TrackID.
- Ein isolierter 8-Zeichen-TrackID-Token oder GLS-Tracking-URL-Parameter wird nicht automatisch als GLS eingestuft. Die ShipIT-Primär-1D-Nummer (ParcelNumber) wird nur dann als GLS übernommen, wenn der Scanner sie ausdrücklich als Code 128 meldet und sie dem dokumentierten numerischen 11-/12-stelligen Feld entspricht. Ein bloßer Texteingabewert bleibt unzugeordnet.
- Die automatische Erkennung deckt bewusst den belegten österreichischen Primary2D-Aufbau ab; andere Länder-/Labelvarianten sind nicht freigegeben und werden nicht aus deutschen Beispielen abgeleitet.
- Offizielle Unterlagen: https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_shipment_processing.html ; https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/rest_web_service_requests_samples.html ; https://gls-group.eu/AT/en/sending-parcel/shiping-information/dispatch-system/

### DPD
- DPD Parcel Label Specification 2.4.1 beschreibt den primären Code-128-Barcode mit 28 Zeichen: Identifikationskennzeichen (1), Ziel-PLZ (7), Trackingnummer (14), Servicecode (3), Zielländercode (3). Die 14-stellige Trackingnummer liegt im vollständigen Barcode an Position 9–22.
- Das Identifikationskennzeichen stammt laut Spezifikation aus der DPD-Routingdatenbank. Da diese vollständige Tabelle nicht vorliegt, akzeptiert TRAKUNA derzeit ausschließlich die beiden in den verfügbaren Testetiketten beobachteten Kennzeichen `%` und `A`, zusammen mit Scanner-Typ CODE_128 und dem vollständigen 28-stelligen Feldlayout. Unbekannte Kennzeichen bleiben unzugeordnet; die Allowlist ist kein Nachweis aller DPD-Routen.
- Beim neu gelieferten Foto ist die gedruckte DPD-Klartextzeile lesbar: Ziel-PLZ `0006500`, Trackingnummer `06425410147007`, Service `136`, Zielland `100`, Klartext-Prüfzeichen `7`. Das Foto zeigt die Klartextzeile, nicht den maschinell decodierten Inhalt des Code-128-Symbols. Der Test für den vollständigen 28-stelligen Barcode nutzt deshalb eine strukturkonforme Testkennung und behauptet nicht, das echte Scanner-Rohdatum des Fotos ausgelesen zu haben.
- Das Format ist eine DPD-Gruppenspezifikation; die konkrete technische Freischaltung und die Schnittstelle für DPD Österreich müssen weiterhin mit DPD Österreich bestätigt werden. Deutsche Webservice-Angaben werden nicht ungeprüft auf Österreich übertragen.
- Offizielle Unterlagen: https://esolutions.dpd.com/dokumente/DPD_Paketschein_Spezifikation_2.4.1_DE.pdf ; https://www.dpd.com/at/de/support/kontakt/

### UPS
- Die offizielle UPS-Trackinghilfe nennt die üblichen Formate `1Z` + 16 Zeichen, 12 Ziffern, `T` + 10 Ziffern und 9 Ziffern. UPS weist zusätzlich darauf hin, dass weitere Referenznummern zwischen 7 und 20 Zeichen existieren können; solche Referenzen sind nicht automatisch Paketnummern.
- 12-stellige UPS-Nummern überschneiden sich mit GLS-ParcelNumber und FedEx-Express-Tracking. Ohne vollständigen Labelkontext keine automatische Zuordnung.
- Offizielle Unterlagen: https://www.ups.com/us/en/support/tracking-support ; https://developer.ups.com/api/reference/tracking/appendix

### DHL
- DHL Express: Der offizielle MyDHL-API-Leitfaden nennt eine maximale AWB-Länge von 11 Zeichen; die übliche DHL-Express-Waybillnummer umfasst 10 Ziffern.
- DHL eCommerce, DHL Parcel und weitere DHL-Geschäftsbereiche nutzen abweichende, teils alphanumerische und länderspezifische Formate. Diese werden nicht pauschal als DHL Express erkannt.
- Für TRAKUNA wird vorerst nur das klar dokumentierte 10-stellige DHL-Express-Waybill-Format automatisch als DHL-Kandidat erkannt.
- Offizielle Unterlagen: https://developer.dhl.com/sites/default/files/2026-02/DHL%20EXPRESS%20-%20MyDHL%20API%20-%20SOAP%20Developer%20Guide%20-%20v2.40_0.pdf ; https://www.dhl.com/at-en/home/tracking.html

### FedEx
- Die österreichische FedEx-Ship-API-Dokumentation beschreibt 12-stellige FedEx-Express-Sendungsnummern; im ASTRA-Barcode liegen sie an den Positionen 17–28 eines 32-stelligen Barcodes. Beim neuen FDX-1D-Barcode liegen 14 Stellen an den Positionen 21–34; die 12-stellige Expressnummer bleibt die fachliche Sendungsnummer.
- FedEx-Labelvalidierung kann eine 14-stellige Trackingnummer/Form-ID verlangen. 12-stellige Nummern überschneiden sich mit GLS und UPS; 14-stellige Nummern mit DPD/Hermes. Vollständiger Barcode-/Labelkontext hat Vorrang.
- Offizielle Unterlagen: https://developer.fedex.com/api/de-at/catalog/ship/docs.html ; https://developer.fedex.com/api/de-at/catalog/track/docs.html

### Österreichische Post
- Der Geschäftskunden-IdentCode ist kein beliebiger 22-stelliger Code: Position 1–2 Ursprung/Land bzw. Partner-ID (für Post Österreich `10`), 3–7 vertragliche Kundennummer, 8–15 fortlaufende Sendungsnummer, 16–17 Produkt-/Prozesscode, 18–21 Ziel-PLZ bzw. Zielland, 22 Prüfziffer.
- Das Geschäftskundenhandbuch dokumentiert Code 128 Subset C mit 22 Ziffern und eine zusätzliche interne Prüfziffer sowie die Prüfsumme nach Modulo 10 / Gewichtung 3:1. Die bestehende Prüfziffer-/Produktcode-Prüfung muss deshalb mit realen, freigegebenen Post-Testlabels validiert werden.
- Offizielle Unterlagen: https://www.post.at/g/c/paket-kundensoftware-geschaeftlich ; https://assets.post.at/-/media/Dokumente/En/Geschaeftlich/Versenden/Paket/Labelling_and_Pre_Advice_Manual_V6-1_ENG.pdf

### Hermes Österreich
- Die Hermes-Österreich-Geschäftskundenseite bestätigt Geschäftskundenportal, Webservice und individuelle Vollintegration bzw. Datenaustausch über Versandsoftwarepartner.
- Eine öffentlich zugängliche technische Feld-/Barcode-Spezifikation für die österreichische Business-Sendungsnummer konnte nicht verifiziert werden. Die beobachteten lokalen Muster (u. a. `104160...`) bleiben deshalb ausdrücklich empirische Testmuster, keine allgemein bestätigte Hermes-AT-Spezifikation.
- Offizielle Unterlagen: https://www.myhermes.at/geschaeftskunden/uebersicht/ ; https://www.myhermes.at/metanavigation/agb/agb-geschaeftskunden/

## Abgrenzung: Kundenannahme vs. Versandlabelerstellung
- **Kundenannahme:** Ein Kunde bringt ein bereits etikettiertes Paket. TRAKUNA scannt das vorhandene Label, extrahiert die verfügbaren Kennungen und sichert eine eindeutige Anbieterzuordnung bzw. fragt bei Mehrdeutigkeit nach.
- **Versandlabelerstellung:** Ein Kunde möchte ein neues Paket versenden. Dafür sind Absender, Empfänger, Paketdaten, Produkt und ggf. Zusatzleistungen nötig. TRAKUNA öffnet aktuell das ausgewählte Geschäftskundenportal; die Eingabe, Buchung und Labelerstellung finden dort statt. Das zurückgelieferte PDF/Bild kann in TRAKUNA importiert und gedruckt werden.
- Ein Kunden-Retouren-/Abgabe-QR, ein Berechtigungs-/Shopcode und ein bereits gebuchtes Versandlabel sind unterschiedliche Codearten. Opaque QR-Payloads dürfen nicht als Trackingnummer gespeichert oder an ein Carrier-Portal weitergereicht werden.
- **Nicht umgesetzt:** direkte API-Buchung, API-Labelabruf, vorausgefüllte Empfängerformulare, universelle Druckersteuerung oder bestätigte Paketannahme durch den Transporteur.

## Änderung in 3.2.1.1
- Android-Version angehoben: `versionName 3.2.1.1`, `versionCode 36`.
- Historischer Stand: DPD-Code-128 wurde zunächst mit den Kennzeichen `%` und `!` sowie ohne Bindung an den Scanner-Symbologietyp akzeptiert. Diese breite Erkennung ist durch die spätere konservative Prüfung ersetzt.
- Historische Implementierung: GLS-TrackIDs mit acht alphanumerischen Zeichen und elfstellige Nummern wurden isoliert erkannt. Diese Regeln sind durch den GLS-ShipIT-Matrix-Neubau überholt und dürfen nicht als aktuelles Verhalten verstanden werden.
- Historische Regressionstests für den Einzelcode Z4EIOR5P und generische QR-/URL-Extraktion wurden durch Tests des vollständigen österreichischen Primary2D-Payloads ersetzt.

## Unverändert und weiterhin verbindlich
- Mehrdeutige Sendungsnummern werden nicht automatisch einem Anbieter zugeordnet.
- Hermes Shop2Shop-Berechtigungs-/Abgabe-QRs dürfen nicht als Sendungsnummern behandelt werden, solange keine gültige Sendungsnummer eindeutig extrahiert wurde.
- Offizielle Partner-Apps und Geschäftskundenprozesse bleiben maßgeblich. Ein App-Start oder Kopieren in die Zwischenablage ist keine bestätigte Datenübergabe oder Buchung.
- Die Portalansicht gruppiert Sendungen nach Anbieter. Die Auswahl bleibt nach dem Portalstart erhalten; die eigentliche Verarbeitung muss der Mitarbeiter im Partnerportal durchführen.
- Paketshop-Annahme, Versandbuchung, Fahrerabholung und echte Zustelltour bleiben getrennte Prozesse.
- Keine Versandbuchung, Etikettenerstellung oder Zustellbestätigung vortäuschen, solange keine freigegebene Schnittstelle und echte Antwort vorliegt.
- Lokale Paketdaten und bestehende Schutzregeln bleiben erhalten.


## Österreichische Anbieter-Integrationen – Recherche 29.11.2026
- **DPD Österreich:** Die DPD-Partnerdokumentation unterscheidet den österreichischen „Webservice AT“ vom deutschen Cloud Webservice/WebConnect. Für Österreich werden Mandant, Benutzername und Passwort genannt. Das ist ein belastbarer Hinweis auf einen separaten österreichischen Integrationsweg, aber keine direkte Freigabe oder API-Spezifikation von DPD für TRAKUNA. Geschäftskunden müssen den Zugang und die technische Dokumentation über DPD Österreich bestätigen lassen. Offizieller Kontakt: https://www.dpd.com/at/de/support/kontakt/ . Sekundäre technische Integrationsbeschreibung: https://vendidero.de/doc/shiptastic/dpd-integration-einrichten
- **Hermes Österreich:** Die österreichische Geschäftskundenseite bestätigt Webservices für den Datenaustausch und Integration in Zusammenarbeit mit Versandsoftwaredienstleistern. Öffentlich zugängliche technische Details, Endpunkte oder konkrete Zugangsvoraussetzungen für den Paketshop sind nicht belegt. Hermes Deutschland HSI-Dokumentation ist kein Nachweis für eine österreichische HSI-Freigabe. Kontakt und Partnerklärung sind erforderlich: https://www.myhermes.at/geschaeftskunden/uebersicht/ und https://www.hermesworld.com/de/ueber-uns/hermes-gruppe/hermes-logistik-at/paketshop-partner/
- **GLS Österreich:** Offizielle ShipIT-Dokumentation beschreibt REST-/SOAP-Anbindung und Labelausgabe in PDF/PNG/ZPL. Individuelle Zugangsdaten und Freischaltung bleiben erforderlich: https://gls-group.com/AT/de/pakete-versenden/versendinfos/versandsysteme-anbindungen/ und https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/index.html

**Konsequenz:** Vor einer Implementierung braucht TRAKUNA je Anbieter eine schriftliche Freigabe, Testzugang, technische Spezifikation und geklärte Nutzungsrechte. Keine Portal-Automation, Credential-Speicherung oder API-Aufrufe auf Basis von Annahmen.

## Noch offen
1. Hermes: echten Berechtigungs-QR vom Sendungsnummern-QR anhand autorisierter Testdaten und Partnerbestätigung unterscheiden.
2. DPD/GLS: erlaubte Datenübergabe an offizielle Partnerprogramme mit dem Pilotshop/Anbieter verifizieren.
3. Paketannahme und Paketmarkenerstellung: nur über freigegebene Anbieter-API/Partner-Software aktivieren.
4. Gemeinsamer Drucker: Kompatibilität der offiziellen Partnerprogramme, Druckertreiber und Geräte praktisch testen.
5. Fahrerbetrieb: eigene Fahrerrolle und autorisierte Touren-/Zustellsoftware getrennt vom Paketshopbetrieb behandeln.

## Vorheriger CI-Build – 29.11.2026 (Version 3.2.1; historischer Nachweis)

- **Branch:** `integration/trakuna-3.2.1`
- **Commit:** `b8f955e738f2012825676e6b32d93e9ef44571a4`
- **GitHub Actions:** Build TRAKUNA 3.2.1, Lauf **#56**, Run-ID `46270856603`, Ergebnis **success**.
- **Ausgeführte Gradle-Aufgaben:** `testDebugUnitTest`, `lintDebug`, `assembleDebug`; Build erfolgreich.
- **APK-Prüfung im Workflow:** Application-ID `at.trakuna.app`, Version `3.2.1`, versionCode `35`; APK-Signatur mit v2 erfolgreich verifiziert.
- **Artefakt:** `TRAKUNA-3.2.1-Android`, Artefakt-ID `15313993526`, 9.514.598 Byte ZIP; Ablauf laut GitHub **29.12.2026 14:08 UTC**.
- **Extrahierte APK:** `TRAKUNA-3.2.1-GLS-AAT-test.apk`, 10.254.240 Byte; SHA-256 `c797a6f1b9828cd7ba088b45d5a127498a3bf0d88a78f70336db88776f5cea00`.
- **Zusätzlicher GLS-Regressionstest:** Österreichischer Primary2D-Payload mit Präfix `AAT` wird auf `GLS / TEST5678` aufgelöst.
- **Grenze des Nachweises:** CI belegt automatisierte Tests, Lint, Build und APK-Prüfung. Pixel-Installation, echte GLS-/Hermes-Scans, Partnerportalablauf und physischer Druckertest sind dadurch nicht belegt und bleiben offen.
- **Build-Typ:** Debug-/Test-APK; keine Produktionsfreigabe.

## Geschäftskundenportal-Übergabe – statische Integrationsprüfung 29.11.2026

- **Implementiert:** Die ausgewählten Sendungsnummern werden in die Zwischenablage kopiert; anschließend öffnet TRAKUNA die hinterlegte offizielle Partner-App (derzeit DPD Doorman) oder das Geschäftskundenportal.
- **Nicht implementiert:** Automatisches Einfügen/Autofill in die Webformulare der Anbieter. Die aktuelle Oberfläche weist den Mitarbeiter ausdrücklich an, die kopierten Nummern im Portal selbst einzufügen und die Verarbeitung dort abzuschließen.
- **Abgrenzung:** Portalstart und Zwischenablage sind keine bestätigte Übermittlung, Versandbuchung, Etikettenerstellung oder Paketannahme.
- **Besonders Hermes:** Die Nummer wird vorbereitet/kopiert und das Hermes-Geschäftskundenportal geöffnet; ein automatisches Eintragen in das Hermes-Formular ist im geprüften Stand nicht nachgewiesen. Das bleibt ein offener Praxistest bzw. eine mögliche, erst nach Partnerfreigabe zulässige Integration.

## Druckerpfad – statische Integrationsprüfung 29.11.2026

- **Aktiv im App-Ablauf:** Unter „MEHR“ öffnet „DRUCKER EINRICHTEN“ die Android-System-Druckeinstellungen. Eingehende PDF-/Bildetiketten werden über Android-Teilen importiert und über den Systemdruckdialog weitergegeben.
- **Noch nicht in den Hauptablauf integriert:** `PrinterConnectionSection`, `PrinterDiscovery`, `IppPrinterProbe` und `IppProtocolCodec` liegen als Quellcodedateien vor; die geprüfte `MainActivity.kt` bindet `PrinterConnectionSection` jedoch nicht ein. Der sichtbare Einstellungsbereich verwendet stattdessen die Android-Systemdruckeinstellungen.
- **Folge:** Direkte IPP-/IPPS-Fähigkeitsabfrage, eigene Netzwerkdruckersuche und direkte Bluetooth-SPP-Verbindung sind für diesen Build nicht als nutzbare TRAKUNA-Funktionen nachgewiesen. Derzeit ist der Android-Druckdienst der aktive Druckweg.
- **Manifest-Prüfung:** In `AndroidManifest.xml` sind keine eigenen Netzwerk- oder Bluetooth-Berechtigungen deklariert. Das passt dazu, dass die genannten Direktverbindungs-Komponenten noch nicht in den App-Ablauf integriert sind.
- **Offene Abnahme:** Ein echter WLAN-/Bluetooth-Drucker muss über den installierten Android-Druckdienst eingerichtet und mit einem realen Testetikett geprüft werden. Die Anforderung „genau ein von TRAKUNA kontrollierter Drucker“ ist damit noch nicht erfüllt.
- **Sicherer nächster Schritt:** Vor einer Integration zunächst das gewünschte Betriebsmodell sauber abgrenzen: Android-Systemdruckdienst als einzige Druckschnittstelle oder eine bewusst implementierte, eng begrenzte Direktverbindung. Keine ungenutzten Direktverbindungs-Komponenten als fertige Funktion ausgeben und keine Netzwerk-/Bluetooth-Berechtigungen hinzufügen, solange sie nicht tatsächlich benötigt werden.

## Abnahme 3.2.1.1
- Unit-Tests, Android Lint, APK-Build und APK-Signaturprüfung müssen im CI erfolgreich sein.
- APK muss versionName 3.2.1.1 und versionCode 36 ausweisen.
- Pixel-Installation, reale GLS-/Hermes-Testcodes, Partnerportal und Drucker sind separate Praxistests und dürfen nicht aus einem CI-Build abgeleitet werden.

## Praxistest – DPD (30.11.2026)
- Nutzer bestätigt: Beim letzten Scan wurde DPD erfolgreich erkannt.
- Status: manueller Praxistest laut Nutzer erfolgreich; die konkrete Test-APK-/Commit-Zuordnung ist noch nicht separat bestätigt.
- Die Bestätigung wird als DPD-Funktionstest dokumentiert; keine zusätzliche Versionsnummer allein für diese Statusnotiz.

## Praxistest – DPD Sendungsnummer (30.11.2026, Folgeprüfung)
- Nutzer bestätigt für den Scan mit dem DPD-Barcode: DPD wurde korrekt erkannt und die Sendungsnummer `06215303748826` extrahiert.
- DPD meldet diese Nummer bei der anschließenden Abfrage inzwischen als nicht (mehr) im System vorhanden.
- Bewertung: Barcode-/Anbietererkennung und Extraktion waren erfolgreich. Die aktuelle Existenz bzw. Trackbarkeit der Sendung bei DPD ist davon unabhängig und konnte nicht bestätigt werden.
- Dieser Befund ist kein Beleg für einen Fehler der DPD-Erkennung in TRAKUNA. Die Sendungsnummer kann veraltet/aus dem DPD-System entfernt sein; eine Ursache ist ohne DPD-Auskunft nicht feststellbar.
- Keine automatische Änderung der DPD-Erkennungslogik und keine neue App-Version allein aufgrund dieses Ergebnisses.


## GLS ShipIT Österreich – Matrix-Neubau (Branch-Prüfung 30.11.2026)
- Separater Branch: `fix/gls-shipit-austria-matrix-rebuild-2026-11-30`.
- Entfernt: automatische GLS-Kandidatenbildung aus isolierten 8-Zeichen-Codes und 11-/12-stelligen Zahlen sowie Extraktion aus beliebigen GLS-URL-Queryparametern.
- Neu: vollständige Prüfung des österreichischen `Primary2D`-Feldaufbaus mit `AAT`-Ländermarker, `NNNAT`-Folgefeld, separatem Datenfeld, achtstelliger TrackID direkt vor `AA` und den drei abschließenden numerischen Feldern.
- Die ShipIT-Felder `TrackID`, `ParcelNumber`, `Primary1D` und `Primary2D` bleiben fachlich getrennt. Ein 1D-Scan kann ohne GLS-Labelkontext mit anderen Anbietern überlappen und wird daher nicht als GLS geraten.
- Der bekannte offizielle österreichische Beispielpayload mit `TEST5678AA` bleibt als positive Regression enthalten. Unvollständige, fehlerhafte und nicht österreichische Beispielpayloads werden abgewiesen. Leerzeichen und Tabulatoren als Feldtrenner werden unterstützt.
- Fehlerhafte österreichische oder nicht unterstützte ausländische ShipIT-2D-Payloads werden vor der generischen Carrier-Token-Erkennung abgewiesen, damit eingebettete Fremdnummern keine falsche Partnerzuordnung auslösen.
- Build- und Testnachweise werden im zugehörigen Draft-PR dokumentiert. Keine Änderung an `main`, keine Zusammenführung.


## DPD/GLS Fehlzuordnung – zusätzliche Schutzkorrektur (30.11.2026)
- Anlass: Nutzer meldet, dass ein GLS-Etikett als DPD erkannt und eine falsche Sendungsnummer extrahiert wurde.
- Ursache im Code eingegrenzt: DPD wurde zuvor aus einem 28-stelligen Muster ohne Bindung an den tatsächlichen Scanner-Symbologietyp abgeleitet; beliebige alphanumerische Kennzeichen wurden akzeptiert.
- Korrektur im Branch: DPD-Extraktion verlangt `Barcode:CODE_128`, das vollständige 28-stellige Feldlayout und vorläufig die beiden beobachteten Kennzeichen `%` und `A`. Die 14-stellige DPD-Nummer wird ausschließlich aus dem vollständigen passenden Barcode extrahiert. Unbekannte Kennzeichen bleiben unzugeordnet.
- Veralteter GLS-Hinweis auf isolierte 11-/12-stellige ParcelNumbers aus der Prüfoberfläche entfernt.
- Die beobachtete 13-stellige GLS-Nummer `8721335813708` wird nur bei bestätigtem `Barcode:CODE_128` akzeptiert; andere 13-stellige Werte werden nicht pauschal als GLS eingestuft.
- CI des damaligen Branch-Standes: GitHub Actions Run `46565108205` erfolgreich; spätere Präzisierung der 13-stelligen Ausnahme wird separat erneut gebaut und getestet.
- Reale GLS-Etikettenvariante und der konkrete fehlerhafte Scaninhalt sind noch nicht verfügbar; deshalb ist die Ursache eingegrenzt, aber nicht anhand des Originalscans abschließend reproduziert.


## Foto-Regressionsfälle – GLS, DPD und Hermes (30.11.2026)
- GLS-Etikett: sichtbar beschriftete TrackID `Z7M8FBSZ`; sichtbare 1D-Barcode-Klartextnummer `38217720195`. ShipIT dokumentiert TrackID und ParcelNumber/Primary1D als getrennte Kennungen. TRAKUNA ordnet die 11-stellige numerische Kennung nur bei Scanner-Symbologie `Barcode:CODE_128` dem GLS-Primary1D-Feld zu; die isolierte TrackID wird nicht aus einem beliebigen 8-Zeichen-Token erraten.
- DPD-Etikett: Klartext-Trackingnummer `06425410147007`; diese Nummer gehört zum DPD-Etikett im Foto, nicht zum darunterliegenden GLS-Etikett. Sie wird nur aus dem vollständigen DPD-Code-128-Feld extrahiert, nicht aus einem isolierten 14-stelligen Zahlentext.
- Das Foto zeigt die DPD-Klartextzeile `0006 500 0642 5410 1470 07 136 100 7`. Der vollständige Barcode-Rohwert ist im Foto nicht direkt auslesbar; die 28-stellige Regression verwendet daher eine strukturkonforme Testkennung und ist kein Nachweis eines realen Scanner-Rohscans.
- Hermes Shop2Shop-Etikett: sichtbare untere Barcode-Klartextzeile `10 41606 10389135 01 4030 0`, zusammengezogen `1041606103891350140300`. Das Muster wird als beobachteter Hermes-Testfall aufgenommen; es ist keine öffentlich bestätigte allgemeine Hermes-AT-Feldspezifikation.
- Zusätzliche Regression: ein QR-Payload mit Hermes-Kontext und gleichzeitig einer UPS-Kennung darf nicht voreilig als Hermes angenommen werden; gemischte Trägerkennungen bleiben mehrdeutig.
- Quelle für GLS-Feldtrennung: offizielle ShipIT-Unterlagen und österreichisches Beispieletikett. Quelle für DPD-Feldlayout: DPD Parcel Label Specification 2.4.1. Die Fotos belegen die gedruckten Klartextwerte, nicht den decodierten Rohinhalt der 1D-/2D-Symbole.
