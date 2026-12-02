# TRAKUNA 2.0

TRAKUNA ist ein schlanker Mehrfach-Paketscanner mit Sammel- und Partnerübergabe.

## Kernablauf
1. Mehrere Paketbarcodes nacheinander scannen oder Nummern manuell ergänzen.
2. Erfasste Pakete lokal und dauerhaft im privaten App-Speicher sammeln.
3. Die Paketdienstzuordnung aus Barcodeformat und eindeutigen Nummernregeln automatisch vorschlagen; mehrdeutige Nummern bleiben offen und werden manuell zugeordnet.
4. Die Sammelliste ausdrücklich bestätigen.
5. Die Sendungen in der Liste suchen, prüfen und je Partnergruppe an das jeweilige Geschäftskundenportal übergeben. Die Nummern der Gruppe werden gemeinsam in die Zwischenablage kopiert; das Portal wird geöffnet. Eine automatische Eingabe in fremde Webseiten wird nicht behauptet.

Es gibt **keine Sendungsverfolgung** in TRAKUNA und **keinen Lager-/Im-Lager-Bereich**. Das eigenständige Lagersystem ist ein späteres separates Projekt und gehört nicht zur aktuellen App.

## Sendungsliste durchsuchen\nSendungsnummern werden auch dann gefunden, wenn Leerzeichen oder Bindestriche unterschiedlich gesetzt sind. Paketdienstnamen können ebenfalls gesucht werden. Überlange oder ungültige Suchanfragen werden verworfen.\n\n## Partnerportale
| Partner | Geschäftskundenportal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT (YourGLS Login) |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

Eindeutige GLS-TrackID-, Hermes-, DPD- und Post-Formate können automatisch vorgeschlagen werden. Überlappende numerische Längen bleiben bewusst unzugeordnet und benötigen die manuelle Auswahl. Widerspricht eine manuelle Auswahl einem eindeutigen Scanner-Treffer, wird nichts gespeichert. Vor der Partnerübergabe bleibt die Sammelliste sichtbar und muss ausdrücklich bestätigt werden.

## Etikettendruck
Partnerprogramme können PDF-/Bildetiketten über Android Teilen (ACTION_SEND) an TRAKUNA übergeben. Das Öffnen aus einem Dateimanager per ACTION_VIEW ist derzeit nicht als Intent-Filter registriert. TRAKUNA übernimmt die Datei und reicht sie über Android Print Framework an den gewählten Druckdienst weiter. WLAN/Bluetooth hängt vom installierten Android-Druckdienst/Treiber und Druckermodell ab; universelle Kompatibilität mit jedem Drucker wird nicht zugesichert.

## Gestaltung
W-PHONE-Technologiesignatur: Das originale W-Symbol und die ursprüngliche Primärfarbe bleiben unverändert. Metallisches Waldgrün, Gold, Blitzblau und Kupfer dienen als abgestimmte ergänzende Material- und UI-Akzente.

## Testbuild
- Debug-Paket-ID: `at.trakuna.app.test`; Versionsname: `2.0-test`; versionCode 4. Die Testversion überschreibt keine installierte Produktions-App.
- Live-Scan über Google Code Scanner/Google Play-Dienste; TRAKUNA fordert keine CAMERA-Berechtigung an.

## Datenschutz und Grenzen
- Paketliste bleibt lokal im privaten App-Speicher; keine Serverübertragung durch TRAKUNA. Ältere Cache-Daten werden beim ersten Start verlustfrei übernommen.
- Übergabe erfolgt erst nach ausdrücklicher Bestätigung.
- Partnerportale erhalten die Daten über den normalen Portalzugriff; automatisches Formular-Ausfüllen ist nicht implementiert.
- CI-Builds belegen keine reale Partnerportal- oder Drucker-Ende-zu-Ende-Funktion.


## Technischer Projektaufbau
Der Android-Quellcode liegt direkt unter `app/` und wird mit Gradle gebaut. Der GitHub-Actions-Workflow führt Unit-Tests, Android Lint, APK-Build und APK-Integritätsprüfung aus. Der Workflow enthält keine eingebetteten App-Quelldateien mehr.
