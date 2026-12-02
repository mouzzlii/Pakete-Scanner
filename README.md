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
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Für GLS wird standardmäßig YourGLS als österreichisches Geschäftskundenportal verwendet. GLS beschreibt ShipIT als professionelle Lösung für regelmäßige Versandmengen über 30 Pakete pro Tag; ein Wechsel zu ShipIT benötigt eine eigene Freischaltung und wird daher nicht automatisch angenommen. GLS-ONE bleibt eine getrennte Kleinversender-Alternative. [GLS Österreich – Versandsysteme und Anbindungen](https://gls-group.eu/AT/de/pakete-versenden/versendinfos/versandsysteme-anbindungen/)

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


## Scanner-Grundlagen – Google Code Scanner + lokale Fotoanalyse (TRAKUNA 3.0 TEST ONLY)

- Der Live-Scan verwendet Googles standardisierte **Google Code Scanner**-Oberfläche über Google Play-Dienste. TRAKUNA startet keine eigene CameraX-Livekamera und fordert keine CAMERA-Berechtigung an.
- Ein Live-Scan liefert einen Code pro Scan. Mehrere Pakete werden nacheinander erfasst; jeder Code durchläuft die vorhandene Carrier-Prüfung und muss vor dem lokalen Speichern ausdrücklich bestätigt werden.
- Zugelassen sind Code 128, Code 39, QR, DataMatrix, PDF417 und Aztec. Retail-EAN/UPC, ITF und unbekannte Symbologien werden bereits bei der Formatzuordnung ausgeschlossen.
- Die Zuordnung bleibt in `CarrierCodeMatcher`: Mehrdeutige Nummern werden nicht allein anhand ihrer Länge einem Anbieter zugewiesen. GLS-TrackIDs und GLS-ParcelNumbers werden nur anhand der vorhandenen, dokumentierten Regeln erkannt; die abschließende Prüfung bleibt sichtbar.
- Der separate Foto-Mehrfachscan bleibt lokal und nutzt die gebündelten ML-Kit-Barcode-/OCR-Modelle. OCR-Hinweise aus einem Etikettenfoto können nur innerhalb der bestehenden räumlichen und formatbezogenen Evidenzregeln helfen; OCR allein darf keine Sendung zuordnen.
- Der Google-Scanner benötigt kompatible Google Play-Dienste. Die App fordert keine Kamera-Berechtigung an; die tatsächliche Verfügbarkeit der Google-Scannerkomponente muss auf dem Zielgerät geprüft werden. Der Foto-Mehrfachscan bleibt davon getrennt.
- Die Manifest-Merge-Regeln entfernen geerbte Internet-/Netzwerkstatus-Berechtigungen sowie WLAN-/Bluetooth-Berechtigungen. Der Testbuild führt keine Portal-, Versand- oder Druckaktion aus.

