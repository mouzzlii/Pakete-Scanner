# TRAKUNA 2.0 – Paket suchen und Partneretiketten drucken

## Produktumfang

TRAKUNA hat zwei klar begrenzte Aufgaben:

1. Paket suchen: Barcode/Sendungsnummer erfassen, **Sendungsverfolgung** oder **Im Lager** wählen, Paketdienst auswählen und an dessen Portal weiterleiten.
2. Etikett drucken: PDF-/Bild-Druckauftrag des Partnerprogramms übernehmen und über TRAKUNA an den ausgewählten Android-Druckdienst/Drucker weitergeben.

Keine eigene Sendungsverwaltung, Lagerverwaltung, Annahme, Abholung, Retoure, Versandauftragsverwaltung oder Drucker-/Etikettenerstellung.

## Partnerportale

| Paketdienst | Sendungsverfolgung | Geschäftskunden-/Partnerbereich |
|---|---|---|
| Österreichische Post | https://www.post.at/v2/tnt/sendungssuche | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/privatkunden/kundenservice/wo-ist-meine-sendung/ | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://www.dpd.com/at/de/empfangen/paketverfolgung/ | https://business.dpd.at/ |
| GLS | https://gls-group.eu/AT/de/paket-verfolgen | https://gls-group.com/AT/de/password-reset |
| UPS | https://www.ups.com/at/de/support/tracking-support/where-is-my-package | https://www.campusship.ups.com/ |

Die Sendungsnummer wird in die Zwischenablage kopiert; automatisches Einfügen in externe Portalformulare ist nicht implementiert.

## Druckweg

- Android-Intent-Empfang für PDF und Bild ist vorgesehen (ACTION_SEND/ACTION_VIEW).
- TRAKUNA übernimmt den übergebenen Inhalt in den App-Cache.
- PDF wird an Androids Print Framework übergeben; Bilder werden in ein PDF umgewandelt.
- Über Android-Druckdialog wählt der Nutzer Druckdienst und Drucker.
- WLAN oder Bluetooth hängt vom installierten Android-Druckdienst/Treiber und vom konkreten Druckermodell ab. Beispiele sind Mopria- bzw. Hersteller-Druckdienste.
- Nicht jedes Druckermodell ist ohne passenden Treiber/Druckdienst universell ansprechbar. Eine solche Kompatibilität wird nicht vorgetäuscht.
- Eine automatische Partnerportal-Rückgabe funktioniert nur, wenn das Partnerprogramm PDF/Bild per Teilen/Öffnen an TRAKUNA übergeben kann. Sonst ist die Übergabe aus dem Download-/Teilen-Menü nötig.

## Erkennung und Sicherheit

- 22-stellige Nummern werden nicht automatisch Post oder Hermes zugeordnet.
- UPS-, DPD- und GLS-Formate liefern höchstens unverbindliche Hinweise.
- Unbekannte oder mehrdeutige Nummern bleiben ohne automatische Paketdienstzuordnung.
- Vor der Weiterleitung ist eine bewusste Auswahl erforderlich.
- Keine automatische Buchung, Statusänderung oder Carrier-API-Übertragung.
- Tests verwenden ausschließlich synthetische Nummern.

## Testgrenzen

CI-Build ist kein Nachweis für reale Android-Installation, Partnerportal-Rückgabe oder erfolgreichen Druck auf WLAN-/Bluetooth-Geräten. Diese Ende-zu-Ende-Tests müssen mit echten Partnerprogrammen und konkreten Druckern erfolgen.
