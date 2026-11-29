# TRAKUNA 2.0 – Mehrfachscanner und Partnerübergabe

## Verbindlicher Umfang
- Mehrere Paketbarcodes nacheinander erfassen; manuelle Eingabe als Ergänzung.
- Pakete lokal im App-Cache sammeln.
- Gemeinsame Liste mit Nummer und ausdrücklich ausgewähltem Partner anzeigen.
- Pakete aus der Liste entfernen/korrigieren können.
- Erst nach ausdrücklicher Bestätigung die Übergabe freischalten.
- Übergabe gruppiert nach Partner: alle Nummern einer Gruppe gemeinsam kopieren und das zugehörige Geschäftskundenportal öffnen.
- Partneretiketten aus Partnerprogrammen (PDF/Bild) über Android Teilen (ACTION_SEND) annehmen und über Android Print Framework drucken.

## Explizit ausgeschlossen
- Keine Sendungsverfolgung, keine Tracking-Ansicht und keine Tracking-Portale.
- Kein Lager, kein „Im Lager“-Modus, keine Lagerverwaltung und keine Lager-Menüpunkte.
- Das Lagersystem wird später separat entwickelt und bleibt aus TRAKUNA heraus.
- Keine automatische Buchung, Statusänderung oder automatische Formularbefüllung in Partnerportalen.

## Partnerziele
| Partner | Geschäftskundenportal |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.com/authenticate?allowed_locales=de-AT&locale=de-AT (YourGLS Login) |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/anmelden.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/online-shipping.html |

## Datenfluss und Sicherheit
- Zwischenspeicherung lokal im App-Cache.
- Paketpartner pro Paket manuell auswählen; Mustererkennung ist kein sicherer Identitätsnachweis.
- Die Sammelliste wird nicht ohne Nutzerbestätigung übergeben.
- Bei Übergabe werden die Nummern partnerweise in die Zwischenablage kopiert und das Portal geöffnet. Eine automatische Annahme durch das Portal ist davon unabhängig.
- Keine echten Sendungsnummern in Tests, Quellcode oder Logs.

## W-PHONE Designsystem
- Originales W-Symbol und ursprüngliche W-PHONE-Primärfarbe unverändert lassen; keine Neugenerierung und keine neue Primärfarbe festlegen.
- Metallisches Waldgrün, Gold, elektrisches Blitzblau und Kupfer sind ergänzende Material-/UI-Akzente; sie ersetzen nicht die originale Primärfarbe.
- Gebürstete/polierte Metallwirkung und realistische Reflexionen statt Neon- oder flacher Effektfarben.

## Druckgrenzen
- Partnerprogramm muss PDF/Bild via Android Teilen/Öffnen übergeben.
- Android Print Service/Treiber ist für konkrete WLAN-/Bluetooth-Drucker erforderlich.
- Universelle Hardwarekompatibilität und automatische Partnerportal-Rückgabe werden nicht behauptet.
