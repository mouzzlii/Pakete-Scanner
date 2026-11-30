# TRAKUNA 3.2.1.5 – TEST ONLY

V.3 (3.2.1.1) bleibt als unveränderter Ausgangspunkt erhalten. V.4 ist ausschließlich eine Testversion (Build 3.2.1.5). Entwicklungsstand und CI-Nachweis: [docs/TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md](docs/TRAKUNA-3.2.1-ENTWICKLUNGSSTAND.md).

TRAKUNA ist ein schlanker Mehrfach-Paketscanner mit Sammel- und Partnerübergabe.

## Kernablauf – auf wenige Arbeitsschritte reduziert
1. **Scannen:** Paketcodes nacheinander erfassen. Vor dem Speichern kann die Sendungsnummer und der Anbieter bestätigt, bearbeitet oder verworfen werden.
2. **Auswählen:** In der Sammelliste einzelne Pakete markieren oder mit „Alle auswählen“ den gesamten Bestand übernehmen – auch bei aktiver Suche. Die Sendungsnummer und der Anbieter werden über eine gemeinsame Bearbeiten-Funktion geändert; doppelte Einzelaktionen wurden entfernt.
3. **Portale auswählen:** Eine gemeinsame Bestätigung zeigt die ausgewählten Sendungen nach Anbieter gruppiert.
4. **Portalablauf simulieren:** In V.4 zeigt TRAKUNA nur, welches offizielle Geschäftskundenportal für die Auswahl vorgesehen wäre. Es werden weder Sendungsnummern kopiert noch Portale oder Partner-Apps geöffnet; es werden keine Daten übertragen und keine Buchungen ausgeführt.
5. **Etikett zurückgeben:** Nach dem Download im Anbieterportal das PDF/Bild über Android „Teilen → TRAKUNA“ zurückgeben. TRAKUNA wechselt nach erfolgreicher Übernahme direkt zur Druckebene.
6. **Druck simulieren:** V.4 liest zusätzlich die tatsächliche PDF-Seitenzahl lokal mit Android PdfRenderer aus. Da Anbieter unterschiedliche Etikettenlayouts (eine Seite je Paket oder mehrere Etiketten je Blatt) verwenden können, wird kein Seiten-pro-Paket-Verhältnis unterstellt. Ohne bestätigtes Anbieterlayout und auslesbare Sendungszuordnung bleibt der Etikettenabgleich UNKNOWN. Es wird kein Druckauftrag an Android Print Framework, WLAN- oder Bluetooth-Drucker gesendet. Druckerverbindung, Etikettenzuordnung und physische Ausgabe bleiben ohne belastbare Nachweise UNKNOWN.

V.4 ist **vollständig test-only**: Auswahl, Gruppierung, Portalablauf und Druckablauf werden simuliert. Keine Live-Portale, keine Provider-API-Aufrufe und keine Druckaufträge. Die Drucksimulation meldet PASS/FAIL/UNKNOWN; die gelesene PDF-Seitenzahl allein belegt weder das Anbieterlayout noch die Paket-/Etikettenzuordnung. Ohne nachgewiesene Druckerverbindung und bestätigtes Etikettenlayout darf sie keinen erfolgreichen realen Druck behaupten.

Es gibt **keine Sendungsverfolgung** in TRAKUNA und **keinen Lager-/Im-Lager-Bereich**. Das eigenständige Lagersystem ist ein späteres separates Projekt und gehört nicht zur aktuellen App.

## Partnerportale
| Partner | Geschäftskundenportal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/AT/de/home |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Die Paketpartner-Zuordnung wird pro Paket ausdrücklich ausgewählt und kann in der Sammelliste korrigiert werden. Nummernformate sind nicht zuverlässig genug, um die Partnerzugehörigkeit ohne Bestätigung festzulegen. DHL und FedEx sind als zusätzliche Geschäftskunden-Einstiege enthalten; ihre Zuordnung erfolgt ebenfalls manuell.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. In V.4 wird die Datei nur lokal importiert und geprüft. Die Weiterleitung an Android Print Framework sowie WLAN-/Bluetooth-Drucker ist absichtlich deaktiviert. Eine reale Druckerkompatibilität oder fehlerfreie Etikettenausgabe ist damit nicht bewiesen.

## Gestaltung und Bedienoberfläche
Die Hauptnavigation zeigt nur die gerade relevanten Ebenen: Start, Liste, Mehr; Portal erscheint erst nach bestätigter Auswahl und Druck erst nach Etiketteneingang. Das Interface nutzt eine zurückhaltende Farbverteilung statt einer gleichzeitigen Vollpalette: Waldgrün als Grundfläche, Gold für die primäre Aktion, Stahlgrau für neutrale Informationen, elektrisches Blau für einzelne Navigations-/Informationshinweise und Kupfer nur für Warnungen. Farbverläufe mit allen Markenfarben gleichzeitig werden vermieden. W-PHONE-Technologiesignatur: Das originale W-Symbol und die ursprüngliche Primärfarbe bleiben unverändert.

## Anbieter-APIs – geprüfter Stand und nächste Ausbaustufe
Die direkte Versandbuchung braucht einen eigenen Adapter pro Anbieter und vertraglich freigeschaltete Zugangsdaten. Die App darf keine erfolgreiche Buchung vortäuschen, solange die API nicht antwortet und ein Etikett nicht tatsächlich zurückgeliefert wurde.

- **GLS Österreich:** GLS nennt für ShipIT eine REST-/SOAP-Schnittstelle; Labels können als PDF, PNG oder ZPL zurückgegeben werden. Individuelle GLS-Zugangsdaten und Freischaltung sind erforderlich. [GLS Österreich – Versandsysteme](https://gls-group.eu/AT/en/sending-parcel/shiping-information/dispatch-system/) · [ShipIT REST-Dokumentation](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/index.html)
- **DPD Österreich:** Für österreichische Geschäftskunden wird in der Integrationsdokumentation der DPD-Partnerlösung die separate Schnittstelle „Webservice AT“ von Gebrüder Weiss Paketdienst beschrieben; sie verwendet Mandant, Benutzername und Passwort. Zugang und genaue technische Unterlagen sind direkt mit DPD Österreich zu klären. Die DPD-Deutschland-Webservices sind nicht automatisch auf Österreich übertragbar. [DPD Österreich – Businesskontakt](https://www.dpd.com/at/de/support/kontakt/) · [Integrationshinweise zur österreichischen Webservice-AT-Schnittstelle](https://vendidero.de/doc/shiptastic/dpd-integration-einrichten)
- **Hermes Österreich:** Hermes Österreich bestätigt Geschäftskunden-Webservices und Integrationen über Versandsoftware-Partner. Öffentlich zugängliche technische API-Dokumentation oder eine konkrete Freischaltung für unseren Paketshop wurde nicht verifiziert. Die deutsche HSI-Dokumentation darf nicht als Nachweis für die österreichische Schnittstelle verwendet werden. [Hermes Österreich – Geschäftskunden](https://www.myhermes.at/geschaeftskunden/uebersicht/) · [Hermes Österreich – PaketShop-Partner](https://www.hermesworld.com/de/ueber-uns/hermes-gruppe/hermes-logistik-at/paketshop-partner/)
- **Österreichische Post:** Geschäftskunden nutzen Post-Labelcenter und Datenübertragungs-/Avisodatenformate. Eine öffentlich zugängliche Paketlabel-REST-API wurde in dieser Recherche nicht verifiziert; die Schnittstellenfreigabe muss mit der Post geklärt werden. [Post Geschäftskunden-Versandsoftware](https://www.post.at/g/c/paket-versandsoftware-geschaeftlich) · [Kunden-Versandsoftware und Datenformate](https://www.post.at/g/c/paket-kundensoftware-geschaeftlich)

**Wichtige Datenabhängigkeit:** Ein bereits vorhandener Trackingcode ist keine vollständige Versandbuchung. Neue Aufträge brauchen abhängig vom Anbieter u. a. Empfänger- und Absenderdaten, Gewicht, Produkt und Versandoptionen. Der nächste sichere Schritt ist deshalb eine Provider-Adapter-Architektur mit Status „nicht verbunden / verbunden / Test / produktiv“, ohne Zugangsdaten im Quellcode. Erst nach Freischaltung und Testzugang wird je Anbieter echte Buchung aktiviert.

## Datenschutz und Grenzen
- Paketliste bleibt lokal im App-Cache; keine Serverübertragung durch TRAKUNA.
- Übergabe erfolgt erst nach ausdrücklicher Bestätigung.
- Partnerportale erhalten die Daten über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- CI-Builds belegen keine reale Partnerportal- oder Drucker-Ende-zu-Ende-Funktion.


## Technischer Projektaufbau
Der Android-Quellcode liegt direkt unter `app/` und wird mit Gradle gebaut. Der GitHub-Actions-Workflow führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus. Der Workflow enthält keine eingebetteten App-Quelldateien mehr.


## Scanner-Grundlagen – fortgeführt in 3.2.1

- Google Code Scanner now accepts QR Code, Data Matrix, PDF417 and Aztec in addition to the existing linear barcode formats.
- Carrier assignment remains conservative: unrecognized or ambiguous QR payloads are retained for manual partner selection.
- The observed Hermes 22-digit business-label family beginning `104160` is prioritized over the Austrian Post checksum heuristic; this is based on the user's real test sample and requires validation against additional labels.
