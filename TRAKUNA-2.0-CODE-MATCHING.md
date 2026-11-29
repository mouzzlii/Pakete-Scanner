# TRAKUNA 2.0 – Mehrfachscanner, Erkennung und Partnerübergabe

## Verbindlicher Umfang
- Mehrere Paketbarcodes nacheinander erfassen; manuelle Eingabe als Ergänzung.
- Pakete lokal im App-Cache sammeln.
- Gemeinsame Liste mit Nummer und ausdrücklich ausgewähltem Partner anzeigen.
- Pakete aus der Liste entfernen/korrigieren können.
- Erst nach ausdrücklicher Bestätigung die Übergabe freischalten.
- Übergabe gruppiert nach Partner: alle Nummern einer Gruppe gemeinsam kopieren und die passende österreichische Geschäftskundenseite öffnen.
- Nummern müssen auf der geöffneten Partnerseite manuell eingefügt werden. Keine automatische Formularbefüllung oder Buchung.
- Partneretiketten aus Partnerprogrammen (PDF/Bild) über Android Teilen (ACTION_SEND) annehmen und über Android Print Framework drucken.

## Erkennungsregeln – konservativ
Die Erkennung liefert nur dann eine automatische Vorauswahl, wenn genau ein Anbieterformat passt. Überlappende Nummern bleiben unzugeordnet und müssen manuell zugewiesen werden.

| Anbieter | Format / Regel | Automatik |
|---|---|---|
| GLS | 8-stellige alphanumerische TrackID mit mindestens einem Buchstaben und einer Ziffer; 11- oder 12-stellige numerische ParcelNumber | TrackID und 11 Ziffern automatisch; 12 Ziffern bleiben wegen FedEx-Überschneidung manuell |
| GLS | 7-stellige Zahl beginnend mit 8 | Ja, vorläufige Regel aus einem realen Nutzertest; nicht als vollständige offizielle GLS-Spezifikation behandeln |
| GLS | 8-stellige reine Zahl | Nein, wegen früherer Fehlzuordnung |
| DPD | 28-stelliger Code-128-Datensatz: Kennzeichen + Ziel-PLZ + Trackingfeld (4 alphanumerisch + 10 numerisch) + Servicecode + Zielland | Ja; die App extrahiert das 14-stellige Trackingfeld |
| DPD | 14-stellige reine Zahl allein | Keine automatische Auswahl, weil sie mit Hermes und FedEx kollidiert |
| DPD | 14-stelliges Feld A4 + N10 mit Buchstaben im A4-Anteil | Eindeutig DPD; automatisch zuordenbar |
| Hermes | 14 Ziffern oder H + 19 Ziffern | H + 19 ist eindeutig; 14 Ziffern kollidieren mit DPD und FedEx |
| Hermes | beobachtetes 22-stelliges Muster 104160 + 16 Ziffern | Nur Kandidat; kann mit dem 22-stelligen IdentCode der Österreichischen Post kollidieren |
| Österreichische Post | 22-stelliger IdentCode, Partnerkennung 10, Prüfziffer Modulo 10 mit Gewichtung 3/1 | Ja, wenn Prüfziffer stimmt und kein weiteres Format passt |
| UPS | 1Z + 16 alphanumerische Zeichen | Ja |
| FedEx | 12- oder 14-stellige Trackingnummern | Keine automatische Auswahl: 12 Ziffern kollidieren mit GLS, 14 Ziffern mit DPD/Hermes |
| DHL | Express häufig 10 Ziffern; eCommerce-/Partnerformate können alphanumerisch sein | Manuelle Auswahl, bis ein eindeutiges österreichisches Geschäftskundenformat erkannt wird |

Wichtig:
- Der 13-stellige Fehlertreffer 8721335813708 darf nicht als GLS erkannt werden.
- 14-stellige rein numerische Werte bleiben wegen DPD/Hermes-Überschneidung unzugeordnet.
- Der bekannte Hermes-Beispielcode 1041606105947440140304 erfüllt zugleich die österreichische Post-Prüfzifferregel. TRAKUNA darf diesen Code daher nicht automatisch einem Anbieter zuordnen.
- Unbekannte oder mehrdeutige Nummern bleiben erhalten; keine erzwungene Zuordnung.
- QR-Codes werden beim Paket-Scan ignoriert, damit Retouren-/Service-QR-Codes nicht den linearen Paketbarcode ersetzen.

## Österreichische Geschäftskundenseiten
| Partner | Ziel |
|---|---|
| Österreichische Post | https://plc.post.at/ |
| Hermes | https://www.myhermes.at/geschaeftskunden/uebersicht/ |
| DPD | https://business.dpd.at/ |
| GLS | https://gls-group.eu/authenticate?allowed_locales=en-AT,de-AT&locale=de-AT |
| UPS | https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship |
| DHL | https://www.dhl.com/at-de/home/login.html |
| FedEx | https://www.fedex.com/de-at/shipping-tools/gsm.html |

Hermes: Die verifizierte öffentliche Zielseite ist die offizielle Geschäftskunden-Übersicht. Der dortige Login im Kopfbereich ist der allgemeine myHermes-Login und darf nicht als bestätigter Geschäftskunden-Login ausgegeben werden.

## Datenfluss und Sicherheit
- Zwischenspeicherung lokal im App-Cache.
- Paketpartner pro Paket manuell auswählen; Mustererkennung ist kein sicherer Identitätsnachweis.
- Die Sammelliste wird nicht ohne Nutzerbestätigung übergeben.
- Bei Übergabe werden die Nummern partnerweise in die Zwischenablage kopiert und die offizielle Geschäftskundenseite geöffnet. Der Nutzer fügt sie dort selbst ein.
- Keine echten Sendungsnummern in Tests, Quellcode oder Logs.

## TRAKUNA-Farb- und Logo-Kodex
- Bestehende TRAKUNA-Farben unverändert verwenden: Waldgrün #0B3D24, Gold #D6A53A, elektrisches Blau #397EAE und Kupfer #AD704B.
- Waldgrün und Gold bilden die primäre App-Fläche; Blau und Kupfer bleiben Akzente.
- Dachmarke W-Signatur bleibt in Form und Proportion unverändert; sie wird nicht neu gestaltet.
- Das Originalasset liegt in CHRONOS als `app/src/main/res/drawable-nodpi/w_signature.jpg`. Für TRAKUNA wurde der im Original-JPG eingebettete SVG-Vektorpfad übernommen; damit bleibt die originale weiße Signatur auf schwarzem Grund erhalten, ohne das JPG zu verändern oder eine neue Form zu zeichnen.
- Das Launcher-Symbol verwendet eine schwarze Kreisfläche mit dem originalen weißen W-Symbol. Die Android-Maske rundet das adaptive Icon; die Symbolgeometrie bleibt unverändert.
- Die TRAKUNA-Appfarben bleiben Waldgrün #0B3D24, Gold #D6A53A, elektrisches Blau #397EAE und Kupfer #AD704B; sie werden nicht auf das Originalsymbol übertragen.
- Android erhält adaptive und explizit runde Launcher-Ressourcen, monochrome Ebene sowie eine Legacy-Kreisvariante.

## Explizit ausgeschlossen
- Keine Sendungsverfolgung, keine Tracking-Ansicht und keine Tracking-Portale.
- Kein Lager, kein „Im Lager“-Modus, keine Lagerverwaltung und keine Lager-Menüpunkte.
- Das Lagersystem wird später separat entwickelt und bleibt aus TRAKUNA heraus.
- Keine automatische Buchung, Statusänderung oder automatische Formularbefüllung in Partnerportalen.

## Druckgrenzen
- Partnerprogramm muss PDF/Bild via Android Teilen/Öffnen übergeben.
- Android Print Service/Treiber ist für konkrete WLAN-/Bluetooth-Drucker erforderlich.
- Universelle Hardwarekompatibilität und automatische Partnerportal-Rückgabe werden nicht behauptet.
