# TRAKUNA 2.0 – Erkennung und Weiterleitung

## Produktumfang

TRAKUNA hat nur noch eine Funktion: **Paket suchen und an den Paketdienst weiterleiten.**

- Suchziel **Sendungsverfolgung**: öffnet die öffentliche Sendungssuche.
- Suchziel **Im Lager**: öffnet den Geschäftskunden-/Partnerbereich.
- Barcode scannen oder Nummer manuell eingeben.
- Paketdienst ausdrücklich auswählen.
- Die normalisierte Nummer wird in die Zwischenablage kopiert; anschließend öffnet TRAKUNA das offizielle Portal.

TRAKUNA speichert keine Sendungen und verwaltet keine Lagerbestände, Annahmen, Abholungen, Retouren, Versandaufträge, Etiketten oder Drucker. Die eigentliche Suche und jeder weitere Vorgang laufen beim jeweiligen Partnerprogramm.

## Paketdienste und Portale

| Paketdienst | Sendungsverfolgung | Geschäftskunden-/Partnerbereich |
|---|---|---|
| Österreichische Post | https://www.post.at/v2/tnt/sendungssuche | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/privatkunden/kundenservice/wo-ist-meine-sendung/ | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://www.dpd.com/at/de/empfangen/paketverfolgung/ | https://business.dpd.at/ |
| GLS | https://gls-group.eu/AT/de/paket-verfolgen | https://gls-group.com/AT/de/password-reset |
| UPS | https://www.ups.com/at/de/support/tracking-support/where-is-my-package | https://www.campusship.ups.com/ |

Die Portale werden als offizielle Einstiegspunkte geöffnet. Ein automatisches Einfügen in deren Suchfelder ist nicht implementiert; die Nummer wird kopiert und muss im Portal eingefügt werden. Zugänge und Berechtigungen bleiben beim jeweiligen Partner.

## Erkennung und Sicherheit

- Scannerpräfixe und Trennzeichen werden für die Anzeige/Übergabe normalisiert.
- 22-stellige Nummern werden nicht automatisch Österreichischer Post oder Hermes zugeordnet: das Format allein unterscheidet beide nicht sicher.
- UPS-, DPD- und GLS-Formate liefern höchstens unverbindliche Hinweise.
- Unbekannte oder mehrdeutige Nummern bleiben ohne automatische Paketdienstzuordnung.
- Vor jeder Weiterleitung ist eine bewusste Auswahl des Paketdienstes erforderlich.
- Es gibt keine automatische Buchung, Sendungserstellung, Abholung, Statusänderung oder Übermittlung an eine Carrier-API.

## Tests und Grenzen

Der Android-Workflow führt Resolver-JUnit-Tests aus und baut eine Debug-APK. Ein erfolgreicher CI-Build belegt weder die Installation auf einem realen Android-Gerät noch Kamera-/Barcode-Erkennung auf echten Etiketten oder das Verhalten der externen Portale. Diese Tests müssen am Gerät erfolgen.

Die aktiven Tests verwenden ausschließlich synthetische Nummern. Echte Sendungsnummern gehören nicht in Quellcode, Tests oder öffentliche Logs.
