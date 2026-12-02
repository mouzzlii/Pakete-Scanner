# TRAKUNA 2.0

TRAKUNA ist ein schlanker Mehrfach-Paketscanner mit Sammel- und Partnerübergabe.

## Kernablauf – auf wenige Arbeitsschritte reduziert
1. **Scannen:** Paketcodes nacheinander erfassen. Vor dem Speichern kann die Sendungsnummer und der Anbieter bestätigt, bearbeitet oder verworfen werden.
2. **Auswählen:** In der Sammelliste einzelne Pakete markieren oder mit „Alle auswählen“ den gesamten Bestand übernehmen – auch bei aktiver Suche. Die Sendungsnummer und der Anbieter werden über eine gemeinsame Bearbeiten-Funktion geändert; doppelte Einzelaktionen wurden entfernt.
3. **Auftrag ausführen:** Eine gemeinsame Bestätigung für die gesamte Auswahl. Erst danach wird die Portal-Ebene freigeschaltet; die Sendungen werden automatisch nach Anbieter gruppiert.
4. **Etikett zurückgeben:** Nach dem Download im Anbieterportal das PDF/Bild über Android „Teilen → TRAKUNA“ zurückgeben. TRAKUNA wechselt nach erfolgreicher Übernahme direkt zur Druckebene.
5. **Drucken:** Die Etiketten werden gesammelt an Android Print Framework übergeben. Bei mehreren Sendungen muss das importierte PDF die ausgewählten Etiketten in passender Reihenfolge enthalten.

Der Ablauf ist derzeit **teilautomatisiert**: Auswahl, Gruppierung, Portalnavigation, Rückgabe-Import und Druckweitergabe sind unterstützt. Die eigentliche Versandbuchung und Etikettenrückgabe über Carrier-APIs ist noch nicht implementiert.

Es gibt **keine Sendungsverfolgung** in TRAKUNA und **keinen Lager-/Im-Lager-Bereich**. Das eigenständige Lagersystem ist ein späteres separates Projekt und gehört nicht zur aktuellen App.

## Partnerportale
| Partner | Geschäftskundenportal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT,de-AT&locale=de-AT |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/login.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Die Paketpartner-Zuordnung wird pro Paket ausdrücklich bestätigt und kann in der Sammelliste korrigiert werden. Bei einem Widerspruch zwischen einem eindeutigen Scan-Treffer und einer manuellen Auswahl blockiert TRAKUNA das Speichern, bis der Anbieter korrigiert wurde. Nummernformate sind nicht zuverlässig genug, um die Partnerzugehörigkeit ohne Bestätigung festzulegen. DHL und FedEx sind als zusätzliche Geschäftskunden-Einstiege enthalten; ihre Zuordnung erfolgt ebenfalls manuell.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. Das Öffnen aus einem Dateimanager per ACTION_VIEW ist derzeit nicht als Intent-Filter registriert. TRAKUNA übernimmt die Datei und reicht sie über Android Print Framework an den gewählten Druckdienst weiter. WLAN/Bluetooth hängt vom installierten Android-Druckdienst/Treiber und Druckermodell ab; universelle Kompatibilität mit jedem Drucker wird nicht zugesichert.

## Gestaltung und Bedienoberfläche
Die Hauptnavigation zeigt nur die gerade relevanten Ebenen: Start, Liste, Mehr; Portal erscheint erst nach bestätigter Auswahl und Druck erst nach Etiketteneingang. Das Interface nutzt eine zurückhaltende Farbverteilung statt einer gleichzeitigen Vollpalette: Waldgrün als Grundfläche, Gold für die primäre Aktion, Stahlgrau für neutrale Informationen, elektrisches Blau für einzelne Navigations-/Informationshinweise und Kupfer nur für Warnungen. Farbverläufe mit allen Markenfarben gleichzeitig werden vermieden. W-PHONE-Technologiesignatur: Das originale W-Symbol und die ursprüngliche Primärfarbe bleiben unverändert.

## Anbieter-APIs – geprüfter Stand und nächste Ausbaustufe
Die direkte Versandbuchung braucht einen eigenen Adapter pro Anbieter und vertraglich freigeschaltete Zugangsdaten. Die App darf keine erfolgreiche Buchung vortäuschen, solange die API nicht antwortet und ein Etikett nicht tatsächlich zurückgeliefert wurde.

- **GLS Österreich:** GLS nennt für ShipIT eine REST-/SOAP-Schnittstelle; Labels können als PDF, PNG oder ZPL zurückgegeben werden. Individuelle GLS-Zugangsdaten und Freischaltung sind erforderlich. [GLS Österreich – Versandsysteme](https://gls-group.eu/AT/en/sending-parcel/shiping-information/dispatch-system/) · [ShipIT REST-Dokumentation](https://shipit.gls-group.eu/documentation/webservices/5_2_5/WS-REST-API/index.html)
- **DPD:** DPD stellt Webservices für Paketscheindruck und Versandprozesse sowie ein Entwicklerportal bereit. Die konkrete Aktivierung für einen österreichischen Vertrag muss vor Implementierung bestätigt werden. [DPD Entwickler-Integration](https://www.dpd.com/de/de/entwickler-integration-in-ihre-versandloesung/) · [DPD Webservice-Dokumentation](https://esolutions.dpd.com/entwickler/dpdwebservices/dokumentationen.aspx)
- **Hermes:** Die offizielle HSI-REST-Schnittstelle ersetzt die alte ProPS-API. Ob die Freischaltung für das konkrete österreichische Geschäftskundenkonto gilt, ist noch offen. [Hermes HSI-FAQ](https://www.myhermes.de/geschaeftskunden/faq-umstellung-hsi/)
- **Österreichische Post:** Geschäftskunden nutzen Post-Labelcenter und Datenübertragungs-/Avisodatenformate. Eine öffentlich zugängliche Paketlabel-REST-API wurde in dieser Recherche nicht verifiziert; die Schnittstellenfreigabe muss mit der Post geklärt werden. [Post Geschäftskunden-Versandsoftware](https://www.post.at/g/c/paket-versandsoftware-geschaeftlich) · [Kunden-Versandsoftware und Datenformate](https://www.post.at/g/c/paket-kundensoftware-geschaeftlich)

**Wichtige Datenabhängigkeit:** Ein bereits vorhandener Trackingcode ist keine vollständige Versandbuchung. Neue Aufträge brauchen abhängig vom Anbieter u. a. Empfänger- und Absenderdaten, Gewicht, Produkt und Versandoptionen. Der nächste sichere Schritt ist deshalb eine Provider-Adapter-Architektur mit Status „nicht verbunden / verbunden / Test / produktiv“, ohne Zugangsdaten im Quellcode. Erst nach Freischaltung und Testzugang wird je Anbieter echte Buchung aktiviert.

## Datenschutz und Grenzen
- Paketliste bleibt lokal im App-Cache; keine Serverübertragung durch TRAKUNA.
- Übergabe erfolgt erst nach ausdrücklicher Bestätigung.
- Partnerportale erhalten die Daten über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- CI-Builds belegen keine reale Partnerportal- oder Drucker-Ende-zu-Ende-Funktion.


## Technischer Projektaufbau
Der Android-Quellcode liegt direkt unter `app/` und wird mit Gradle gebaut. Der GitHub-Actions-Workflow führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus. Der Workflow enthält keine eingebetteten App-Quelldateien mehr.


## Versionierte Anbietermatrix

Maßgeblich ist ausschließlich die unveränderliche Datei **[TRAKUNA 2.0 – Anbietermatrix v1.2.0](docs/TRAKUNA-2.0-ANBIETERMATRIX-v1.2.0.md)**. Ältere Matrixdateien bleiben als historische Fassungen erhalten. Die frühere, unversionierte Matching-Notiz ist archiviert und nicht mehr normativ. Der aktuelle konsolidierte Arbeitsstand ist TRAKUNA 2.0.4 (Android versionCode 6); ältere 3.x-Zweige sind historische Entwicklungsquellen, keine parallelen Produktversionen.

Die Suche in der Sendungsliste gleicht Sendungsnummern normalisiert ab und ignoriert Leerzeichen und Bindestriche; Paketdienstnamen können ebenfalls gesucht werden. Zu lange oder ungültige Suchanfragen liefern keine irreführenden Treffer. Die Erkennung zeigt Formatkandidaten im Prüfdialog. Ein Kandidat ist kein sicherer Identitätsnachweis: 11 Ziffern können GLS oder DHL sein; 12 Ziffern GLS, UPS oder FedEx; 14 Ziffern DPD oder FedEx. Die beobachtete 22-stellige Hermes-Nummer kann zugleich die österreichische Post-Prüfzifferregel erfüllen. In diesen Fällen muss der Mitarbeiter anhand des gesamten Etiketts entscheiden.

Bekannte vollständige Strukturen werden separat geparst: GLS Österreich AAT-Primary2D, die begrenzten lokal belegten DPD-CODE_128-Testvarianten, Hermes' ausdrücklich als beobachtet markierte QR-Familie und UPS 1Z. DPD-Aztec, FedEx-ASTRA/FDX1D/PDF417 und mehrere produktspezifische DHL-Formate sind noch nicht vollständig implementiert.

Der Google-Play-Code-Scanner erfasst Barcodes, liest aber nicht automatisch den gesamten Etikettentext. Die aktuelle TRAKUNA 2.0.2 bleibt deshalb bei mehrdeutigen Nummern bewusst im Prüf-/Manuellmodus. Android-Build und physischer Etikettentest für den aktuellen Branch müssen vor einer Freigabe erfolgreich abgeschlossen werden.
