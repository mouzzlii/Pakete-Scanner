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
