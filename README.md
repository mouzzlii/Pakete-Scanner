# TRAKUNA 2.0

TRAKUNA ist ein schlanker Mehrfach-Paketscanner mit Sammel- und Partnerübergabe.

## Kernablauf
1. Mehrere Paketbarcodes nacheinander scannen oder Nummern manuell ergänzen.
2. Erfasste Pakete lokal im App-Cache sammeln.
3. Eine gemeinsame Liste mit Paketnummer und manuell gewähltem Partner prüfen und korrigieren.
4. Die Sammelliste ausdrücklich bestätigen.
5. Die Pakete je Partnergruppe an das jeweilige Geschäftskundenportal weitergeben. Die Nummern der Gruppe werden gemeinsam in die Zwischenablage kopiert; das Portal wird geöffnet. Eine automatische Eingabe in fremde Webseiten wird nicht behauptet.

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
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. Das Öffnen aus einem Dateimanager per ACTION_VIEW ist derzeit nicht als Intent-Filter registriert. TRAKUNA übernimmt die Datei und reicht sie über Android Print Framework an den gewählten Druckdienst weiter. WLAN/Bluetooth hängt vom installierten Android-Druckdienst/Treiber und Druckermodell ab; universelle Kompatibilität mit jedem Drucker wird nicht zugesichert.

## Gestaltung und Bedienoberfläche
Die Oberfläche ist in die Ebenen Start, Sendungsliste, Geschäftskunden-Portal, Druck und Mehr aufgeteilt. Die Sendungsliste bietet eine Suche sowie „Alle auswählen“ für den gesamten gespeicherten Bestand; bei aktiver Suche wird nicht versehentlich nur die gefilterte Teilmenge ausgewählt. Die Oberfläche verwendet ausschließlich metallisches Waldgrün, Gold, elektrisches Blau, Kupfer und Stahlgrau mit gebürsteten/gradientartigen Materialakzenten. W-PHONE-Technologiesignatur: Das originale W-Symbol und die ursprüngliche Primärfarbe bleiben unverändert.

## Datenschutz und Grenzen
- Paketliste bleibt lokal im App-Cache; keine Serverübertragung durch TRAKUNA.
- Übergabe erfolgt erst nach ausdrücklicher Bestätigung.
- Partnerportale erhalten die Daten über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- CI-Builds belegen keine reale Partnerportal- oder Drucker-Ende-zu-Ende-Funktion.


## Technischer Projektaufbau
Der Android-Quellcode liegt direkt unter `app/` und wird mit Gradle gebaut. Der GitHub-Actions-Workflow führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus. Der Workflow enthält keine eingebetteten App-Quelldateien mehr.


## TRAKUNA 2.0 scanner update

- Google Code Scanner now accepts QR Code, Data Matrix, PDF417 and Aztec in addition to the existing linear barcode formats.
- Carrier assignment remains conservative: unrecognized or ambiguous QR payloads are retained for manual partner selection.
- The observed Hermes 22-digit business-label family beginning `104160` is prioritized over the Austrian Post checksum heuristic; this is based on the user's real test sample and requires validation against additional labels.
