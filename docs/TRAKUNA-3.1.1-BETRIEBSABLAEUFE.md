# TRAKUNA 3.1.1 – Betriebsabläufe und Anbieterintegration

Stand: 29.11.2026  
Status: verbindliche Produktanforderung; technische Integrationen sind einzeln zu verifizieren.

## Leitprinzip

TRAKUNA ist die zentrale, schlanke Arbeitsoberfläche für Paketshop und Zustell-/Abholbetrieb. Die fachliche Abwicklung, Sendungsbuchung, Tarif-/Marken-Erstellung, Annahmebestätigung, Tourenführung und Zustellquittierung erfolgen ausschließlich in den offiziellen Programmen des jeweils zuständigen Paketdienstes.

TRAKUNA ersetzt keine Lieferantenplattform, simuliert keine Anbieterfunktion und erzeugt keine eigenen, nicht autorisierten Versandlabels oder Sendungsnummern.

## Drei gleichwertige Betriebsbereiche

### 1. Kundenpakete annehmen und versandfertig machen

1. Mitarbeiter scannt den Kunden-QR-Code oder Barcode.
2. TRAKUNA liest die vollständige Payload und unterscheidet Sendungsnummer, Versand-/Abgabe-Token und sonstige Referenz.
3. Anbieter wird nur bei eindeutiger Zuordnung automatisch ausgewählt. Bei Mehrdeutigkeit erfolgt eine kurze manuelle Auswahl.
4. TRAKUNA öffnet das passende offizielle Anbieterprogramm (bevorzugt installierte offizielle App, andernfalls offizielles Geschäftskunden-Webportal).
5. Die eigentliche Annahme, QR-Einlösung, Buchung, Label-Erstellung und Annahmebestätigung erfolgen im Anbieterprogramm.
6. Etikettendruck erfolgt über den vom Anbieterprogramm unterstützten Android-Druck-/Freigabeweg oder dessen freigegebene Druckintegration.
7. TRAKUNA darf den Vorgang lokal als Arbeitsnotiz/Status erfassen, aber nur wenn klar erkennbar ist, dass die verbindliche Buchung im Anbietersystem stattgefunden hat.

Wichtig: Ein Shop2Shop-/Mobiler-Paketschein-QR kann ein Einlöse- oder Labeltoken statt einer Trackingnummer enthalten. TRAKUNA darf solche Tokens nicht als Sendungsnummer umdeuten.

### 2. Paketmarken erstellen

- Versanddienst, Produkt, Tarif, Maße/Gewicht, Absender-/Empfängerdaten und Zahlung werden im offiziellen Programm des Anbieters ausgewählt bzw. abgewickelt.
- TRAKUNA startet den passenden Anbieterprozess und kann – soweit offiziell unterstützt – Daten über Android Share/Intent, dokumentierte Deep Links oder autorisierte APIs übergeben.
- Ohne dokumentierte Schnittstelle keine Formular-Automatisierung, kein Scraping und kein automatisches Absenden.
- Label/Quittung werden vom Anbietersystem erzeugt. TRAKUNA darf diese nur über freigegebene Übergaben entgegennehmen oder drucken.

### 3. Lieferantenpakete abholen und zustellen

- Touren, Abholaufträge, Zustelllisten, Empfängeridentifikation, Zustellnachweis, Unterschrift/Fotobeleg, Fehlzustellung und Retouren werden im offiziellen Fahrer-/Zustellerprogramm des jeweiligen Lieferanten bearbeitet.
- TRAKUNA dient als Start-/Wechseloberfläche und optionaler neutraler Arbeitsüberblick.
- Verbindliche Statusänderungen und Nachweise müssen im jeweiligen Lieferantensystem bestätigt werden.
- Keine eigenständige Touren- oder Zustellbestätigung in TRAKUNA, wenn der Lieferant dafür eine offizielle App verlangt.

## Anbieterintegration – Reihenfolge

1. Vorhandene offizielle Android-App des Anbieters ermitteln und prüfen, ob sie den jeweiligen Geschäftsprozess unterstützt.
2. Wenn keine geeignete App verfügbar ist: offizielles Geschäftskunden-Webportal öffnen.
3. Dokumentierte Deep Links, Android Intents, Share-/Print-Schnittstellen oder offizielle APIs nur nach Verifikation einsetzen.
4. Fehlt eine unterstützte Übergabe, klarer manueller Wechsel mit vorausgefüllter Zwischenablage, ohne Erfolg oder Buchung vorzutäuschen.

Die Anbieterprogramme und ihre verfügbaren Funktionen unterscheiden sich nach Land, Vertrag und Geschäftskundenkonto. Jede Integration braucht einen getesteten Anbieter-/Länder-/Prozessnachweis.

## Drucker und Etiketten

- TRAKUNA kann einen zentralen Druckerbereich für kompatible, vom Anbieterprogramm unterstützte Druckwege anbieten.
- Ein Druckauftrag aus einer fremden Anbieter-App kann nicht pauschal von TRAKUNA abgefangen oder umgeleitet werden.
- Direkte Drucksteuerung nur über offiziell unterstützte Android-Druckdienste, freigegebene SDKs/APIs oder dokumentierte Dateifreigabe.
- Vor jedem Druck müssen Vorschau, Papierformat und Zielgerät nachvollziehbar sein; keine stillen Mehrfachdrucke.

## Sicherheit und Datenschutz

- Keine Lieferantenpasswörter in TRAKUNA speichern oder in Logs schreiben. Anmeldung bleibt in der offiziellen Anbieter-App bzw. im offiziellen Portal.
- QR-Rohpayloads und Kundendaten nicht unnötig dauerhaft speichern. Debug-Logs minimieren und personenbezogene Inhalte redigieren.
- Keine Buchung, Zahlung, Annahme oder Zustellung ohne ausdrückliche Bestätigung im offiziellen Anbieterprogramm.
- Keine nicht verifizierten APIs, Deep Links oder Webformularparameter erfinden.

## Abnahmekriterien

Für jeden Anbieter und jeden der drei Betriebsbereiche getrennt dokumentieren:
- offizielle App/Weboberfläche und Land/Vertrag;
- unterstützter Prozess und erforderliche Anmeldung;
- tatsächliche Übergabemethode (App-Link, Deep Link, Intent, Share/Print, API oder manueller Wechsel);
- Rückkehr-/Erfolgsbestätigung und Grenzen;
- Test mit Testkonto/Testsendung, ohne reale Buchung oder Zustellung auszulösen.

Ein Prozess gilt erst als umgesetzt, wenn die Übergabe technisch nachgewiesen und mit einem sicheren Test geprüft wurde. Reine Dokumentation oder das Öffnen einer Portal-URL gilt nicht als vollständige Integration.


## Österreichische Anbieterprogramme – Recherche 29.11.2026

Diese Angaben sind Recherchebefunde, keine Bestätigung eines Zugangs zum konkreten Partnerkonto.

### DPD Pickup

- DPD Österreich beschreibt den mobilen Paketschein: QR-Code im Pickup Paketshop scannen, Label wird vor Ort gedruckt.
- Das DPD Pickup-Partnerhandbuch (Stand Januar 2026) beschreibt die Shopannahme einschließlich Paketklassenprüfung, QR-Scan, Versandlabel und Annahmequittung sowie die spätere Fahrerabholung mit Scan und Gegenzeichnung.
- Die öffentlich auffindbare Beschreibung der Pickup-Paketshop-Anwendung „Doorman“ nennt Versandannahme, Barverkauf/Webpaket/Retoure, Bestandsführung, Abholscan durch DPD-Fahrer und digitale Gegenzeichnung.
- Konsequenz: DPD-Shopabläufe müssen über das vertraglich bereitgestellte Pickup-Partnerprogramm (Doorman bzw. vom DPD-Vertragspartner bestätigte aktuelle Anwendung) laufen, nicht über die myDPD-Endkunden-App.
- Quellen: https://www.dpd.com/wp-content/uploads/sites/227/2026/01/Pickup-Partner-Handbuch.pdf ; https://play.google.com/store/apps/details?id=at.itpro.doorman ; https://www.dpd.com/at/de/pickup-paketshops/

### GLS Österreich

- GLS bestätigt eine speziell für PaketShop-Partner entwickelte App und stellt laut Partnerinformationen Smartphone und Bluetooth-Drucker bereit.
- Die Partnerprozesse umfassen Paketannahme, Ausgabe gegen Ausweis und Retourenannahme. Für die Abwicklung ist die Partner-App vorgesehen, nicht die GLS-Endkunden-App.
- Konsequenz: TRAKUNA muss die tatsächliche, vom GLS-Partnerkonto bereitgestellte Shop-App starten bzw. mit GLS klären, welche offiziell freigegebenen Übergaben bestehen.
- Quellen: https://gls-group.com/AT/de/faq/paketshop-partner/ ; https://gls-group.com/AT/de/uber-us/unsere-partner/unsere-paketshop-partner/

### Österreichische Post

- Die Post unterscheidet Postpartner-Aufgaben (Paketannahme, -abgabe und weitere Postdienstleistungen) von Endkundenfunktionen der Post App.
- Öffentliche Informationen belegen Postpartner-Prozesse, aber noch nicht den Namen, die Android-Verfügbarkeit oder eine technische Integrationsschnittstelle der Postpartner-Anwendung.
- Konsequenz: Partner-Software und Gerätezugang müssen über die Postpartner-Unterlagen bzw. die Post bestätigt werden. Die Endkunden-Post-App ist kein Ersatz.
- Quelle: https://www.post.at/i/c/post-partner

### Hermes Österreich

- Öffentliche Hermes-Unterlagen belegen den mobilen Paketschein-QR-Prozess, jedoch nicht eindeutig eine österreichische PaketShop-Partner-App oder deren technische Schnittstelle.
- Die Hermes-Endkunden-App darf nicht als Partnerprogramm ausgegeben werden.
- Konsequenz: Vor Implementierung muss Hermes Österreich die konkrete Shop-/Partner-Anwendung, den Shop2Shop-QR-Ablauf, Labeldruck und Fahrerübergabe bestätigen.
- Quellen: https://www.myhermes.at/ ; https://www.myhermes.de/versenden/mobiler-paketschein/

## Nächste Integrationsschritte

1. DPD: Partnerhandbuch und Doorman-Ablauf gegen die im konkreten Shop eingesetzte Version prüfen.
2. GLS: Partner-App und Drucker-Workflow mit einem realen Partnergerät verifizieren.
3. Post und Hermes: offizielle Partnerprogramme und unterstützte Schnittstellen beim jeweiligen Geschäftskunden-/Partnerkontakt erfragen.
4. Erst danach Android-App-Wechsel, Deep Links, Share-/Print-Intents oder API-Verbindungen umsetzen. Bis dahin nur sichere, klare manuelle Übergabe.


## Aktualisierte Anbieterprüfung Österreich (29.11.2026)

### DPD Pickup – Partner-App Doorman (verifiziert)

Offizielle Google-Play-Beschreibung von DPD Austria, zuletzt aktualisiert am 15.09.2026:
https://play.google.com/store/apps/details?id=at.itpro.doorman

Die Partner-App „Doorman“ ist ausdrücklich für DPD Pickup Paketshop Partner. Beschriebene Funktionen:
- Empfängerabholung: Paket aus Bestand nehmen, Ausweis erfassen und Unterschrift einholen.
- Kundenversand: Versandlabel und Quittung über die App erzeugen; Barverkauf, Webpaket und Retoure abbilden.
- Fahrerabholung: Fahrer scannt die zum Versand abgegebenen Pakete; Bestand wird ausgebucht und Fahrer quittiert am Smartphone.
- Berichte: Bestand, Druckaufträge, Inventur, Umsatz und Leistung.

**Bewertung:** DPD hat öffentlich die klarste belegte End-to-End-Shop-App. TRAKUNA soll Doorman als offizielle DPD-Abwicklungsinstanz behandeln. Keine parallele DPD-Bestandsverwaltung und keine eigenen DPD-Labels erzeugen.

### GLS PaketShop – offizielle Partner-App (verifiziert)

Offizielle GLS-Partnerinformationen:
https://gls-group.com/AT/de/faq/paketshop-partner/
https://gls-group.com/AT/de/uber-us/unsere-partner/unsere-paketshop-partner/

GLS bestätigt eine eigens entwickelte PaketShop-App sowie Smartphone und Bluetooth-Drucker für Partner. Öffentlich beschriebene Partneraufgaben: Kundenpakete annehmen, Empfängerpakete gegen Ausweis ausgeben, Retouren annehmen. Die GLS-Schulungsmappe 07/2025 beschreibt zusätzlich:
- Paketübernahme vom Fahrer: Scan in Übernahmeliste, Abschluss und Shop-ID-Vorlage.
- Paketübergabe an Fahrer: separate „ZUM FAHRER“-Funktion und Scan der Sendungen.
- Die GLS-App führt Lager-/Übergabelisten und der Fahrerprozess wird abgeschlossen.

Quelle Schulungsmappe:
https://gls-group.com/AT/media/downloads/2025_1/GLS-Schulungsmappe-Normal-A5_AT_07-2025.pdf

**Bewertung:** GLS-Partner-App ist die verbindliche Shop-Instanz für Annahme, Ausgabe, Retouren sowie Fahrerübernahme/-übergabe. Die Endkunden-App oder GLS-ONE ist dafür kein Ersatz. Öffentliche Unterlagen bestätigen die Partner-App, aber nicht deren öffentlich verfügbare Installations-URL oder eine externe API.

### Hermes PaketShop – Aufgaben bestätigt, Partner-App/Schnittstelle offen

Offizielle Hermes-Partnerseite:
https://www.hermesworld.com/at/ueber-uns/hermes-gruppe/hermes-logistik-oesterreich/paketshop-partner/

Hermes Österreich beschreibt Partneraufgaben:
- Annahme privater Pakete und Kassieren des Beförderungsentgelts.
- Annahme kostenfreier Versandhaus-Retouren.
- Ausgabe angelieferter Pakete nach gültigem Ausweis.

**Nicht öffentlich verifiziert:** Name/Android-Verfügbarkeit einer aktuellen österreichischen Partner-App, konkreter Shop2Shop-QR-Einlöseworkflow, Etikettendruckintegration, digitale Fahrerübergabe oder externe Schnittstelle. Die Hermes-Endkunden-App ist ausdrücklich nicht als Partner-App anzunehmen.

**Bewertung:** Bis Hermes die Partner-Software und den konkreten Ablauf bestätigt, nur den offiziellen Hermes-Partnerprozess verwenden. TRAKUNA darf den Hermes-Prozess nicht durch einen Endkunden-Login oder eine erfundene URL ersetzen.

### Österreichische Post – Postpartner-EDV, konkrete Software nicht öffentlich spezifiziert

Offizielle Postpartner-Seite:
https://www.post.at/i/c/post-partner

Die Post bestätigt ein umfassendes Postpartner-Leistungsangebot, darunter Annahme und Abgabe von Briefen und Paketen inklusive Zusatzleistungen sowie EMS und weitere Filialservices. Ein Postpartner berichtet, dass die Post die EDV-Ausstattung für Dienstleistungen bereitstellt.

**Nicht öffentlich verifiziert:** Produktname/Android-App, externe Schnittstelle, Deep Links oder Druck-API für die Postpartner-EDV. Die Endkunden-Post-App und die Online-Paketmarke sind keine nachgewiesenen Ersatzsysteme für die Postpartner-Abwicklung.

**Bewertung:** Verbindliche Postpartner-EDV und die von der Post bereitgestellte Ausstattung nutzen. Paketmarke für Geschäftskund*innen ist ein separater offizieller Online-Prozess, aber keine nachgewiesene Partner-Terminalintegration.

## Konsequenz für die TRAKUNA-Architektur

TRAKUNA bekommt keinen eigenen, lieferantenübergreifenden „Buchen/Annehmen/Zustellen“-Ersatzprozess. Stattdessen:

1. **Startzentrale:** ein sauberer Anbieter- und Arbeitsbereichswechsel in die offizielle Partner-/Fahrer-App.
2. **DPD:** Doorman für Pickup-Shop-Bestand, Kundenversand, Quittung, Empfängerabholung und Fahrerabholung.
3. **GLS:** GLS PaketShop-App für Shopannahme/-ausgabe/Retouren und die dokumentierten Fahrerübergaben.
4. **Hermes:** Partnerprozess nach Hermes-Vorgabe; App und Schnittstellen vorerst ungeklärt.
5. **Post:** Postpartner-EDV nach Vorgabe der Post; konkrete technische Schnittstelle vorerst ungeklärt.
6. **Etikettendruck:** nur durch die offizielle Partner-App bzw. eine nachweislich freigegebene Druckübergabe. Ein einziger physischer Drucker für mehrere Anbieter ist nur dann möglich, wenn jede offizielle App denselben Drucker unterstützt oder eine vom Anbieter freigegebene gemeinsame Drucklösung existiert.
7. **Keine Scheinintegration:** Ein App-Start ist nur App-Start. Er bedeutet weder automatische Datenübergabe noch bestätigte Annahme, Buchung oder Zustellung.

## Konkrete nächste technische Aufgabe

Die offizielle DPD-App „Doorman“ und die GLS-PaketShop-App sind als externe, eigenständige Betriebsprogramme in der TRAKUNA-Startzentrale zu berücksichtigen. Vor einer Umsetzung sind die Android-Paketnamen/Installationswege auf Partnergeräten und erlaubte Start-/Rückkehrmöglichkeiten zu prüfen. Für Hermes und Post ist zunächst nur ein klar gekennzeichneter offizieller Prozess-Einstieg zulässig, bis der Partnerzugang belegt ist.
