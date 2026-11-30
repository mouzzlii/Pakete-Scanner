# TRAKUNA 3.2.1.1 – Entwicklungsstand

## Versionsfolge
Diese Version folgt auf TRAKUNA 3.2.1. Android versionCode: 36.

## Änderung in 3.2.1.1
- Android-Version angehoben: `versionName 3.2.1.1`, `versionCode 36`.
- DPD-Code-128: reservierte Kennzeichen `%` und `!` werden als gültige DPD-Identifikatoren akzeptiert; die 14-stellige Sendungsnummer wird aus dem 28-stelligen Barcode extrahiert.
- Regressionstests decken beide Kennzeichen sowie einen Scanner-AIM-Präfix ab.
- GLS TrackID mit acht Zeichen wird nur dann automatisch als GLS erkannt, wenn mindestens ein Buchstabe und mindestens eine Ziffer vorkommen.
- Reine achtstellige Zahlenfolgen und reine Buchstabenfolgen werden nicht mehr als GLS TrackID fehlklassifiziert.
- Die GLS-QR-Extraktion verwendet dieselbe strenge Regel wie die direkte Codeerkennung.
- Bestehende GLS-Sendungsnummern mit elf Ziffern bleiben als separates Format erhalten.
- Regressionstests decken gemischte TrackIDs, reine Zahlen-/Buchstabenfolgen, QR-Payloads und den bekannten Testcode Z4EIOR5P ab.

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


## TRAKUNA V4 – 3.2.1.4 TEST ONLY (abgeleitet vom eingefrorenen V.3)

- Ausgangspunkt ist ausschließlich der eingefrorene Commit `ea58b6a318539ed6c0c114792378783bd8620237` (V.3 / 3.2.1.1). Diese Version und `main` werden nicht verändert.
- V.4 ist ein separater Feature-Branch und eine Testversion. Keine Produktionsfreigabe und kein Merge in `main`.
- Der Portalablauf ist hart simuliert: kein Kopieren von Sendungsdaten in die Zwischenablage, kein Start einer Carrier-App und kein Öffnen eines Live-Geschäftskundenportals.
- Der Druckablauf ist hart simuliert: `PrintManager.print()` wird nicht aufgerufen; es werden keine Netzwerk- oder Bluetooth-Druckaufträge ausgelöst.
- `PrintSimulation` prüft Dateivorhandensein, Dateigröße und PDF-Signatur. Paketdienst-/Sendungszuordnung, genau ein ausgewählter Drucker, aktiver Android-Druckdienst, Geräteverbindung und Seitenanzahl werden als UNKNOWN behandelt, solange diese Nachweise fehlen.
- Ein PASS aus vollständigen Testdaten bedeutet ausschließlich bestandene Simulation. Er ist keine Bestätigung eines echten Drucks. Im aktuellen V.4-Stand muss die reale Druckweiterleitung und das physische Druckergebnis offen bleiben.
- Regressionstests decken PASS mit vollständig gelieferten Testdaten, UNKNOWN bei fehlendem Drucker-/Etikettennachweis sowie FAIL bei falschem Paketdienst, falscher Seitenzahl und ungültiger PDF-Signatur ab.
- Version: `versionName 3.2.1.4`, `versionCode 39`. APK-Artefakt muss eindeutig als TEST ONLY benannt sein.


## TRAKUNA V4 – 3.2.1.5 TEST ONLY: PDF-Seitenzählung

- Build `3.2.1.5`, `versionCode 40`, bleibt ausschließlich TEST ONLY.
- `PdfRenderer` liest die tatsächliche Seitenzahl des importierten PDFs lokal aus. Es wird kein Druckdienst gestartet und kein Druckauftrag ausgelöst.
- Eine Seitenzahl ist nicht gleichbedeutend mit einer Etikettenanzahl: Anbieter können mehrere Etiketten auf einem Blatt oder mehrere Seiten pro Sendung verwenden. Ohne bestätigtes Anbieterlayout wird deshalb keine erwartete Seitenzahl aus der Paketanzahl abgeleitet.
- Die Simulation zeigt eine ausgelesene Seitenzahl an, lässt den Abgleich von Anbieter, Sendung und Etikett sowie das Druckergebnis aber UNKNOWN, bis belastbare Zuordnungsdaten vorliegen.
- Regressionstests decken eine lesbare Seitenzahl ohne bekanntes Anbieterlayout sowie eine nicht auslesbare PDF-Seitenzahl ab.
- Der lokale PDF-Parser ist über Android `PdfRenderer` integriert; CI-Build/Unit-Tests prüfen die Statuslogik. Ein physischer Druckertest ist ausdrücklich nicht Teil dieses Builds.