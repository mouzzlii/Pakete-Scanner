# TRAKUNA 3.0 – V4 TEST ONLY

Aktueller Entwicklungsstand: [V4 TEST ONLY](docs/TRAKUNA-2.0-V4-TEST-ONLY.md). Architektur: [TRAKUNA 3.0](docs/TRAKUNA-3.0-ARCHITECTURE.md) · [Mehrbenutzerbetrieb](docs/TRAKUNA-3.0-MULTIUSER.md) · [Backend-Entscheidung](docs/TRAKUNA-3.0-BACKEND-DECISION.md).

Die Entwicklungsbasis führt die operativen Paketshop-Funktionen aus 3.2.1.3 mit den Domain- und Mehrbenutzergrundlagen aus TRAKUNA 3.0 zusammen. Die Domainmodelle sind ergänzt, aber noch nicht vollständig mit UI, Persistenz und Backend verbunden. Dieser Build bleibt ausdrücklich ein TEST ONLY-Build. [Zusammengeführter Entwicklungsstand](docs/TRAKUNA-3.0-INTEGRATION-STATUS.md). TRAKUNA ist ein schlanker Paketshop-Arbeitsplatz mit getrennten Abläufen für Kundenannahme und Versandlabelerstellung.

## Hauptbereiche

- **Kundenannahme:** QR-Code, DataMatrix oder Paketaufkleber scannen; erkannte Sendungsnummer und Anbieter prüfen und zur Sendungsliste hinzufügen.
- **Versandlabel erstellen:** Im V4-TEST-ONLY-Build wird nur der geplante Ablauf simuliert. Es wird kein echtes Geschäftskundenportal geöffnet, keine Sendungsnummer kopiert und kein Versandauftrag übermittelt.
- **Sendungsliste:** Sendungen werden übersichtlich nach Paketpartner gruppiert und innerhalb der Gruppen nach Sendungsnummer sortiert. Die normalisierte Suche findet Nummern und Paketpartner; Auswahl bleibt auch bei aktiver Suche über den gesamten Bestand möglich.
- **Optionales Paketlager:** In Einstellungen zuschaltbar. Lokaler Editor für Regal-/Fachplatz und die Status EINGELAGERT, ABHOLBEREIT und ABGEHOLT. Die Lagerdaten werden getrennt von den Sendungsdaten lokal gespeichert und beim Entfernen einer Sendung bereinigt. Keine externe Lagerintegration.
- **Etikettendruck:** Importierte Etiketten lokal prüfen und die Druckfreigabe ausschließlich simulieren. Es wird kein Druckdienst und kein physischer Drucker angesprochen.
- **Einstellungen:** Druckdienste und Verlauf separat, nicht zwischen den täglichen Arbeitsaktionen.

## Kernablauf – auf wenige Arbeitsschritte reduziert
1. **Scannen:** Paketcodes nacheinander erfassen. Vor dem Speichern kann die Sendungsnummer und der Anbieter bestätigt, bearbeitet oder verworfen werden.
2. **Auswählen:** In der Sammelliste einzelne Pakete markieren oder mit „Alle auswählen“ den gesamten Bestand übernehmen – auch bei aktiver Suche. Die Sendungsnummer und der Anbieter werden über eine gemeinsame Bearbeiten-Funktion geändert; doppelte Einzelaktionen wurden entfernt.
3. **Portale auswählen:** Eine gemeinsame Bestätigung zeigt die ausgewählten Sendungen nach Anbieter gruppiert.
4. **Partnerablauf simulieren:** Die ausgewählten Sendungen werden nach Paketdienst gruppiert. V4 zeigt nur an, welches Geschäftskundenportal später verwendet würde. Es werden keine Nummern kopiert, keine Portale geöffnet und keine Aufträge übermittelt.
5. **Etikett lokal importieren:** Ein vorhandenes PDF/Bild kann über Android „Teilen → TRAKUNA“ lokal zur Prüfung übergeben werden. Es wird nicht automatisch einem Auftrag zugeordnet.
6. **Drucksimulation:** TRAKUNA prüft die verfügbaren Testdaten und zeigt PASS, FAIL oder UNKNOWN. Kein Android-Druckdienst, keine Druckersuche und kein physischer Druckauftrag.

Der aktuelle V4-Build ist ausdrücklich ein **lokaler Testmodus**: Scan, manuelle Partnerbestätigung, Sammelliste, lokale Etikettenprüfung und Drucksimulation. Live-Portalnavigation, automatische Versandbuchung, Carrier-APIs und realer Druck sind nicht aktiviert.

TRAKUNA bietet keine Live-Sendungsverfolgung. Ein **optionales lokales Paketlager** ist verfügbar: Lagerplatz und Abholstatus werden direkt am angenommenen Paket verwaltet. Das Modul ist standardmäßig deaktiviert und benötigt keinen externen Dienst. Eine Anbindung an ein externes Warenwirtschafts- oder Lagerverwaltungssystem ist nicht enthalten.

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

Die aufgeführten URLs sind Referenzziele für eine spätere, separat freizugebende Produktivversion. Der V4-TEST-ONLY-Build öffnet sie nicht. Die Paketpartner-Zuordnung wird pro Paket ausdrücklich ausgewählt und kann in der Sammelliste korrigiert werden. Nummernformate sind nicht zuverlässig genug, um die Partnerzugehörigkeit ohne Bestätigung festzulegen.

## Etikettendruck
PDF-/Bildetiketten können über Android Teilen (ACTION_SEND) lokal an TRAKUNA übergeben werden. V4 prüft sie nur und führt eine Simulation aus; ein echter Android-Print-Framework-Aufruf, Druckerzugriff oder Druckauftrag wird nicht ausgelöst. Das spätere Produktziel bleibt ein einzelner modellunabhängiger Drucker über WLAN oder Bluetooth; Treiber- und Gerätekompatibilität sind noch nicht abgenommen.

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


## Scanner-Grundlagen – CameraX + ML Kit (TRAKUNA 3.0 TEST ONLY)

- CameraX zeigt das vollständige Etikett als Live-Vorschau und markiert erkannte Codes. Live-Scan und Foto-Mehrfachscan nutzen den lokalen Barcode-/OCR-Prüfpfad.
- Gebündeltes ML Kit liest Code 128, Code 39, QR, DataMatrix, PDF417 und Aztec. Retail-EAN/UPC, ITF und andere Produktcode-Formate werden ausgeschlossen.
- Die lateinische Texterkennung sucht Paketdienstmarker und Versandhinweise. Ein OCR-Hinweis darf eine mehrdeutige Nummer nur auflösen, wenn der Anbieter bereits zur Format-Kandidatenmenge gehört und die Textbereiche räumlich zum Barcode passen.
- Widersprüchliche, zu weit entfernte oder unvollständige Hinweise bleiben unzugeordnet. QR-/DataMatrix-/PDF417-/Aztec-Inhalte benötigen weiterhin einen carrier-spezifischen Parser; OCR allein darf keine Kunden-/Retourencodes annehmen.
- Jede erkannte Sendungsnummer und der Anbieter werden vor dem lokalen Speichern einzeln bestätigt. Live-Kandidaten verfallen nach 1,5 Sekunden ohne Barcode-Erkennung, damit kein alter Scan stehen bleibt. Manuelle Eingabe bleibt als Fallback.
- GLS ShipIT TrackID uses eight alphanumeric characters; GLS ParcelNumber uses 11/12 numeric digits. A bare 12-digit number remains ambiguous where carrier formats overlap and is confirmed against the label.
- DPD's 28-character Code 128 payload is parsed to its 14-character tracking field.
- DHL Express 10-digit AWBs are recognized; variable DHL eCommerce formats are not guessed.
- UPS and FedEx numeric overlaps are kept for confirmation rather than force-assigned.
- The observed Hermes 22-digit business-label family beginning `104160` is prioritized over the Austrian Post checksum heuristic; this is based on the user's real test sample and requires validation against additional labels.
- Die Kamera-Berechtigung wird nur für den CameraX-Livescan benötigt. Das Manifest enthält keine Netzwerk-, Internet-, WLAN-Scan- oder Bluetooth-Berechtigungen; die fertige APK muss dies in CI zusätzlich bestätigen.
