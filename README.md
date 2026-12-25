# TRAKUNA Beta 3.3.0-beta.7

Aktueller Beta-Stand 3.3.0-beta.7: [docs/TRAKUNA-BETA-ARCHITECTURE.md](docs/TRAKUNA-BETA-ARCHITECTURE.md). Historische Entwicklungsnotizen 3.2.1.3: [docs/TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md](docs/TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md).

TRAKUNA ist ein schlanker Paketshop-Arbeitsplatz mit getrennten Abläufen für Kundenannahme und Versandlabelerstellung.

## Hauptbereiche

- **Kundenannahme:** QR-Code, DataMatrix oder Paketaufkleber scannen; erkannte Sendungsnummer und Anbieter prüfen und zur Sendungsliste hinzufügen.
- **Versandlabel erstellen:** Versandpartner wählen und dessen offizielles österreichisches Geschäftskundenportal öffnen. Versandauftrag und gültiges Etikett werden derzeit dort erstellt; danach PDF/Bild über „Teilen → TRAKUNA“ importieren.
- **Sendungsliste:** Sendungen werden übersichtlich nach Paketpartner gruppiert und innerhalb der Gruppen nach Sendungsnummer sortiert. Die normalisierte Suche findet Nummern und Paketpartner; bei aktiver Suche bezieht sich die Auswahl nur auf sichtbare, noch nicht übergebene Sendungen. Ganze Paketdienst-Gruppen lassen sich mit einem Schritt auswählen.
- **Optionales Paketlager:** In Einstellungen zuschaltbar. Lokaler Editor für Regal-/Fachplatz und die Status EINGELAGERT, ABHOLBEREIT und ABGEHOLT. Paketliste, Lagerdaten und Verlauf liegen gemeinsam im verschlüsselten lokalen Vault. Beim Entfernen einer Sendung wird der zugehörige Lagerplatz im selben Vault-Schreibvorgang bereinigt. Keine externe Lagerintegration.
- **Etikettendruck:** Importierte Etiketten prüfen und über Android-Druckdienst ausgeben.
- **Einstellungen:** Druckdienste und Verlauf separat, nicht zwischen den täglichen Arbeitsaktionen.

## Kernablauf – auf wenige Arbeitsschritte reduziert
1. **Scannen:** Paketcodes nacheinander erfassen. Eindeutig formatverifizierte Scans werden direkt gespeichert; mehrdeutige oder manuelle Eingaben werden vor dem Speichern geprüft.
2. **Auswählen:** In der Sammelliste einzelne Pakete, alle sichtbaren Treffer oder eine Paketdienst-Gruppe auswählen. Bereits in der Partnerwarteschlange befindliche Sendungen sind nicht erneut auswählbar; nach dem Einreihen wird die Auswahl geleert. Die Sendungsnummer und der Anbieter werden über eine gemeinsame Bearbeiten-Funktion geändert; doppelte Einzelaktionen wurden entfernt.
3. **Portale auswählen:** Eine gemeinsame Bestätigung zeigt die ausgewählten Sendungen nach Anbieter gruppiert.
4. **Manuell im Partnerportal arbeiten:** Beim ersten Schritt öffnet TRAKUNA das offizielle Geschäftskundenportal und kopiert die erste Nummer. Weitere Nummern desselben Anbieters werden nach ausdrücklichem Tastendruck nur noch kopiert; die Portalsitzung wird nicht jedes Mal neu geöffnet. Ein erneutes Öffnen bleibt ausdrücklich möglich. Nach dem Einfügen und der manuellen Bearbeitung im Portal wird die nächste Nummer angefordert. Es gibt keine automatische oder unbemerkte Zwischenablageänderung; Kopieren, Portalöffnung und manuelle Verarbeitung sind keine bestätigte Buchung oder Übergabe.
5. **Etikett zurückgeben:** Nach dem Download im Anbieterportal das Original-PDF über Android „Teilen → TRAKUNA“ zurückgeben. TRAKUNA archiviert jede Datei separat und löscht keine vorherige Etikette beim nächsten Import.
6. **Zuordnen und drucken:** Für jede PDF-Seite muss der Mitarbeiter ausdrücklich eine Sendung desselben Paketdienstes auswählen. Gleiche Seiten- und Paketanzahl wird niemals automatisch als Zuordnung interpretiert. Die Zuordnung wird verschlüsselt gespeichert; das Original-PDF bleibt unverändert und kann bei Bedarf erneut gedruckt werden.

Der Ablauf ist derzeit **teilautomatisiert**: Auswahl, Gruppierung, Portalnavigation, Rückgabe-Import und Druckweitergabe sind unterstützt. Die eigentliche Versandbuchung und Etikettenrückgabe über Carrier-APIs ist noch nicht implementiert.

TRAKUNA bietet keine Live-Sendungsverfolgung. Ab Version 3.2.1.3 ist ein **optionales lokales Paketlager** vorgesehen: Lagerplatz und Abholstatus werden direkt am angenommenen Paket verwaltet. Das Modul ist standardmäßig deaktiviert und benötigt keinen externen Dienst. Eine Anbindung an ein externes Warenwirtschafts- oder Lagerverwaltungssystem ist nicht enthalten.

## Zeitsparender Scanablauf (Beta 3.3.0-beta.7)

- Der fortlaufende Scan-Modus ist optional und standardmäßig ausgeschaltet. CameraX und ML Kit analysieren lokal; nur nach erfolgreicher automatischer Speicherung kann die aktive Kamera bei eingeschaltetem Fortlauf-Modus ohne neue Vorschau fortgesetzt werden. Kamera-Verweigerung lässt manuelle Eingaben zu.
- Automatisch gespeichert werden nur streng geprüfte DPD-Code-128-Standard-/Relabel-Strukturen, eindeutige GLS-Code-128-ParcelNumbers mit 11 Ziffern, validierte GLS Austrian Primary2D und Hermes-QR mit vollständigem Hermes-/MyHermes-Kontext und eindeutigem Identifier. GLS-12-Ziffern überlappen andere Anbieter, generischer Shop2Shop-Kontext allein ist nicht ausreichend. EAN/UPC wird nicht als Paketnummer akzeptiert. Mehrere verschiedene Paketkandidaten verlangen bewusste Auswahl und Review. Mehrdeutigkeit, Duplikate oder Fehler unterbrechen statt blind weiterzuspeichern.
- Die Original-PDF-Zuordnung besitzt einen eigenen Dialog, unabhängig von der Versand-Auswahl. Bereits wartende Pakete können dort zugeordnet werden, ohne erneut in die Portal-Warteschlange aufgenommen oder bestätigt zu werden. Die Vorschau jeder PDF-Seite muss ausdrücklich gegen Nummer und Paketdienst geprüft werden.
- Ein PDF-Fingerabdruck bindet die Originalbytes, die Zuordnung bindet die jeweilige Sendungsidentität einschließlich Nummer und Paketdienst. Veränderungen blockieren den Wiederholungsdruck. Der Druckadapter übergibt nur das vollständige Original; Teilseiten-Anfragen werden gesperrt. Kein tatsächlicher Carrier-Abschluss wird durch Druck angenommen.


## Partnerportale
Unter **Mehr → Partnerportale** sind die offiziellen österreichischen Geschäftskunden-Einstiege direkt erreichbar – unabhängig davon, ob gerade Sendungen ausgewählt sind.

| Partner | Geschäftskundenportal |
|---|---|
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/AT/de/home |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools |
| DHL | https://www.dhl.com/at-de/home/login.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Die österreichische Post ist gemäß Produktvorgabe nicht Bestandteil der unterstützten Paketpartner. Historische Post-Einträge aus älteren Beta-Versionen bleiben zur Datenkontinuität sichtbar, können aber nicht neu angelegt oder an ein Portal übergeben werden.

Die Paketpartner-Zuordnung wird pro Paket ausdrücklich ausgewählt und kann in der Sammelliste korrigiert werden. Nummernformate sind nicht zuverlässig genug, um die Partnerzugehörigkeit ohne Bestätigung festzulegen. DHL und FedEx sind als zusätzliche Geschäftskunden-Einstiege enthalten; ihre Zuordnung erfolgt ebenfalls manuell.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. Das Öffnen aus einem Dateimanager per ACTION_VIEW ist derzeit nicht als Intent-Filter registriert. TRAKUNA übernimmt die Datei und reicht sie über Android Print Framework an den gewählten Druckdienst weiter. WLAN/Bluetooth hängt vom installierten Android-Druckdienst/Treiber und Druckermodell ab; universelle Kompatibilität mit jedem Drucker wird nicht zugesichert.

## Gestaltung und Bedienoberfläche
Die Hauptnavigation zeigt nur die gerade relevanten Ebenen: Start, Liste, Mehr. Unter Mehr gibt es einen eigenen Partnerportal-Bereich; die Portalansicht für ausgewählte Sendungen bleibt davon getrennt. Druck erscheint erst nach Etiketteneingang. Das Interface nutzt eine zurückhaltende Farbverteilung statt einer gleichzeitigen Vollpalette: Waldgrün als Grundfläche, Gold für die primäre Aktion, Stahlgrau für neutrale Informationen, elektrisches Blau für einzelne Navigations-/Informationshinweise und Kupfer nur für Warnungen. Farbverläufe mit allen Markenfarben gleichzeitig werden vermieden. W-PHONE-Technologiesignatur: Das originale W-Symbol und die ursprüngliche Primärfarbe bleiben unverändert.

## Anbieter-APIs – geprüfter Stand und nächste Ausbaustufe
Die direkte Versandbuchung braucht einen eigenen Adapter pro Anbieter und vertraglich freigeschaltete Zugangsdaten. Die App darf keine erfolgreiche Buchung vortäuschen, solange die API nicht antwortet und ein Etikett nicht tatsächlich zurückgeliefert wurde.

- **GLS Österreich:** GLS nennt für ShipIT eine REST-/SOAP-Schnittstelle; Labels können als PDF, PNG oder ZPL zurückgegeben werden. Individuelle GLS-Zugangsdaten und Freischaltung sind erforderlich. [GLS Österreich – Versandsysteme](https://gls-group.eu/AT/en/sending-parcel/shiping-information/dispatch-system/) · [ShipIT REST-Dokumentation](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/index.html)
- **DPD Österreich:** Für österreichische Geschäftskunden wird in der Integrationsdokumentation der DPD-Partnerlösung die separate Schnittstelle „Webservice AT“ von Gebrüder Weiss Paketdienst beschrieben; sie verwendet Mandant, Benutzername und Passwort. Zugang und genaue technische Unterlagen sind direkt mit DPD Österreich zu klären. Die DPD-Deutschland-Webservices sind nicht automatisch auf Österreich übertragbar. [DPD Österreich – Businesskontakt](https://www.dpd.com/at/de/support/kontakt/) · [Integrationshinweise zur österreichischen Webservice-AT-Schnittstelle](https://vendidero.de/doc/shiptastic/dpd-integration-einrichten)
- **Hermes Österreich:** Hermes Österreich bestätigt Geschäftskunden-Webservices und Integrationen über Versandsoftware-Partner. Öffentlich zugängliche technische API-Dokumentation oder eine konkrete Freischaltung für unseren Paketshop wurde nicht verifiziert. Die deutsche HSI-Dokumentation darf nicht als Nachweis für die österreichische Schnittstelle verwendet werden. [Hermes Österreich – Geschäftskunden](https://www.myhermes.at/geschaeftskunden/uebersicht/) · [Hermes Österreich – PaketShop-Partner](https://www.hermesworld.com/de/ueber-uns/hermes-gruppe/hermes-logistik-at/paketshop-partner/)

**Wichtige Datenabhängigkeit:** Ein bereits vorhandener Trackingcode ist keine vollständige Versandbuchung. Neue Aufträge brauchen abhängig vom Anbieter u. a. Empfänger- und Absenderdaten, Gewicht, Produkt und Versandoptionen. Der nächste sichere Schritt ist deshalb eine Provider-Adapter-Architektur mit Status „nicht verbunden / verbunden / Test / produktiv“, ohne Zugangsdaten im Quellcode. Erst nach Freischaltung und Testzugang wird je Anbieter echte Buchung aktiviert.

## Datenschutz und Grenzen
- Beta 3.3.0-beta.7 führt Paketliste, optionales Paketlager, Audit-Verlauf, Partnerwarteschlange und Etikettenmetadaten in einem gemeinsamen AES-GCM-verschlüsselten lokalen Vault zusammen. Der 256-Bit-Schlüssel liegt im Android Keystore; jede Speicherung verwendet eine neue GCM-Nonce.
- Die Migration der bisherigen Klartextdateien ist idempotent. Alte Quelldateien werden erst nach erfolgreichem Verschlüsseln, erneutem Öffnen und Validieren entfernt. Bei beschädigtem Vault, fehlendem Schlüssel oder fehlerhaften Quelldaten wird der Bestand gesperrt statt als leer angezeigt oder überschrieben.
- Die Android-App ist noch nicht mit dem Supabase-Backend verbunden. Es gibt daher noch keine Benutzeranmeldung, Rollenprüfung oder Paketdaten-Synchronisierung zwischen Geräten.
- Das separate Supabase-Projekt **TRAKUNA** und seine Datenbank-Grundlage sind vorbereitet; die Android-Integration folgt erst nach erfolgreicher Prüfung des lokalen Vaults.
- Bis Android-Instrumentierungstests, vollständiger Build und reale Geräte-/Originaletikettentests erfolgreich sind, ausschließlich synthetische Testdaten verwenden. Nach erfolgreicher Migration nicht auf Beta 3.3.0-beta.2 oder älter zurückstufen; ältere Versionen lesen den verschlüsselten Vault nicht.
- Partnerportale bleiben getrennte externe Anmeldungen: Browser-Sitzung und Passwortverwaltung liegen beim jeweiligen Anbieter. TRAKUNA übernimmt keine Partnerpasswörter und automatisiert keine Portal-Anmeldung oder Formulare.
- Übergabe an Partnerportale erfolgt erst nach ausdrücklicher Bestätigung. Das Öffnen eines Portals oder Kopieren einer Nummer ist keine Buchungsbestätigung.
- Der lokale Vault ist derzeit gerätegebunden; es gibt noch keinen verschlüsselten Export/Restore und kein Cloud-Backup. Bei Deinstallation oder Gerätewechsel ist der Bestand nicht automatisch übertragbar.
- Hersteller-PDFs bleiben im privaten App-Speicher; es findet keine Cloud-Synchronisierung dieser Dateien statt.
- Ein erfolgreicher App-Build oder Unit-Test wäre kein Nachweis einer realen Partnerportal-, Scanner- oder Drucker-Ende-zu-Ende-Funktion.


## Technischer Projektaufbau
Der Android-Quellcode liegt direkt unter `app/` und wird mit Gradle gebaut. Der GitHub-Actions-Workflow führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus. Der Workflow enthält keine eingebetteten App-Quelldateien mehr.


## Scanner-Grundlagen – aktuelle Beta

- Google Code Scanner now accepts QR Code, Data Matrix, PDF417 and Aztec in addition to the existing linear barcode formats.
- GLS ShipIT TrackID uses eight alphanumeric characters; GLS ParcelNumber uses 11/12 numeric digits. The Austrian seven-field Primary2D structure is parsed after removing recognized AIM prefixes for Data Matrix, QR, PDF417 and Aztec. A bare 12-digit number remains ambiguous where carrier formats overlap and is confirmed against the label.
- DPD's standard 28-character Code 128 payload and the 27-character Relabel payload (without the leading identification tag) are parsed to the 14-character tracking field; both require scanner-confirmed Code 128.
- DHL Express 10-digit AWBs are recognized; variable DHL eCommerce formats are not guessed.
- UPS and FedEx numeric overlaps are kept for confirmation rather than force-assigned.
- Carrier assignment remains conservative: unrecognized or ambiguous QR payloads are retained for manual partner selection.
- The observed Hermes 22-digit business-label family beginning `104160` is based on the user's real test sample and requires validation against additional labels.


## Partner-Handover (Beta 3.3.0-beta.7)

Die Partner-Handover-Warteschlange speichert ausgewählte Sendungen verschlüsselt, kopiert Trackingnummern einzeln auf ausdrückliche Mitarbeiteraktion in die Android-Zwischenablage und hält jeden Eintrag bis zu einer verifizierten Partner-Systembestätigung offen. Die Warteschlange ist append-only: bestehende Einträge können lokal weder entfernt noch umsortiert oder zurückgesetzt werden; der einzige lokale Fortschritt ist READY_TO_COPY → WAITING_FOR_PARTNER_CONFIRMATION. Die Beta enthält noch keine Partner-Bestätigungsadapter; Kopieren, Einfügen oder Portalbedienung schließen keinen Auftrag ab. Details: docs/PARTNER-HANDOVER.md.


## Schnellere Stapelauswahl und Portalfolge (Beta 3.3.0-beta.7)

- „Sichtbare Pakete auswählen“ berücksichtigt aktive Suchfilter und lässt bereits übergebene Sendungen aus.
- Jede Paketdienst-Gruppe besitzt eine eigene Ein-Klick-Auswahl. Andere bereits gewählte Gruppen bleiben ausgewählt.
- Wartende Partnerübergaben sind in der Sammelliste nicht erneut auswählbar; nach erfolgreichem Einreihen wird die Auswahl zurückgesetzt.
- Das Partnerportal wird pro Anbieter und App-Sitzung beim ersten Übergabeschritt geöffnet. Weitere Sendungsnummern werden nur kopiert; ein erneutes Öffnen ist separat möglich.


## Original-Etikettenarchiv (Beta 3.3.0-beta.7)

- Jedes importierte Hersteller-PDF wird als eigene Datei im privaten App-Speicher archiviert. Ein neuer Import überschreibt oder löscht keine ältere Datei.
- Dateiname und Seitenmetadaten werden im AES-GCM-verschlüsselten Vault gespeichert; Schema 3 liest die bisherigen Schema-1/2-Bestände weiter.
- Maximal 20 MB pro PDF, maximal 100 Seiten pro Dokument und 250 MB gesamtes Archiv. Bei Erreichen der Grenze wird ein weiterer Import abgewiesen; bestehende Originale werden nicht automatisch gelöscht.
- Vor dem Druck muss jede PDF-Seite manuell genau einer Sendung zugeordnet werden. Die Auswahl muss genau so viele Sendungen wie Seiten enthalten und alle müssen demselben Paketdienst angehören. Die Seitenanzahl allein und die Listenreihenfolge erzeugen keine Zuordnung.
- Zuordnungen sind lokal verschlüsselt gespeichert und können ausdrücklich korrigiert werden. Sendungen können nicht mehreren Etikettenseiten zugeordnet werden.
- Druck wird gesperrt, wenn Originaldatei, Seitenzahl oder eine zugeordnete Sendung fehlt. Android Print Framework erhält das Hersteller-PDF unverändert; die reale Ausgabe muss am Drucker geprüft werden.
- Die Zuordnung dokumentiert nur die manuelle Zuordnung. Sie bestätigt weder einen erfolgreichen Druck noch eine Partnerannahme oder Versandbuchung.

### Schutz lokaler Paket- und Etikettendaten
Android-Systembackups und Geräteübertragungen sind durch `allowBackup=false`, `fullBackupContent=false` sowie explizite Android-12+-Ausschlussregeln für sämtliche privaten Datenbereiche deaktiviert. Der Keystore-Bestand ist gerätegebunden. Ein eigener verschlüsselter Export/Restore bleibt separat offen; eine Gerätewechsel-/OEM-Praxiskontrolle ist noch erforderlich.
