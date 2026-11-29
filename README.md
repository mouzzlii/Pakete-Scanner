# TRAKUNA 3.0 – Android-Testversion

TRAKUNA 3.0 ist in dieser Teststufe ein schlanker Barcode-Scanner und Weiterleitungshelfer für ausgewählte Geschäftskunden-Einstiege von Paketdiensten.

## Markenauftritt

- App-Version: **TRAKUNA 3.0** (`versionCode` 3).
- Das originale W-Masteremblem in Gold auf Waldgrün wird unverändert verwendet; nur proportionale Skalierung ist zulässig.

## Ablauf

1. Barcode mit dem Smartphone-Kamera-Scanner erfassen oder über einen externen HID-/Keyboard-Wedge-Scanner in das Codefeld eingeben.
2. Bei einem Kamera-Scan öffnet TRAKUNA den Geschäftskunden-Einstieg nur, wenn der Barcode-Inhalt den Anbieter ausdrücklich nennt. Ein bloß passendes Nummernformat ist nur ein Kandidat und löst keine automatische Weiterleitung aus. Der Mitarbeiter bestätigt den Anbieter über **„ANBIETER ERKENNEN & SENDUNG VERFOLGEN“** oder wählt ihn manuell. Eine direkte Übergabe der Sendungsnummer ist derzeit für keinen Anbieter als B2B-Schnittstelle verifiziert; TRAKUNA kopiert die Nummer lokal in die Zwischenablage.
3. Hermes Österreich: Es wird ausschließlich das Geschäftskundenportal geöffnet. Die Sendungsnummer wird lokal in die Android-Zwischenablage kopiert; ein automatisches Einfügen in das Portal ist nicht bestätigt. Die öffentliche Hermes-Sendungsverfolgung ist eine Privatkundenansicht und wird deshalb nicht als Geschäftskundenportal verwendet.
4. Bei unbekannten oder mehrdeutigen Codes erfolgt keine automatische Anbieterzuordnung. In diesem Fall den Paketdienst über **„PAKETDIENST MANUELL AUSWÄHLEN“** auswählen und anschließend **„SENDUNGSNUMMER AN AUSGEWÄHLTEN ANBIETER ÜBERGEBEN“** oder **„GESCHÄFTSKUNDEN-EINSTIEG ÖFFNEN“** verwenden.
5. Anmeldung und weitere Geschäftsvorgänge erfolgen ausschließlich beim jeweiligen Anbieter.

**Wichtig:** TRAKUNA überträgt keine Sendungsnummer an einen TRAKUNA-Server. Für keinen Anbieter wird ein nicht verifizierter Tracking-URL-Parameter verwendet. Hermes öffnet das offizielle Geschäftskundenportal; die Nummer wird lokal kopiert. Die separate öffentliche Hermes-Sendungsverfolgung ist keine B2B-Portalansicht.

## Unterstützte Anbieter-Einstiege

- DPD Business
- GLS / YourGLS
- Hermes Geschäftskundenbereich
- UPS Business / CampusShip
- DHL Geschäftskunden
- Österreichische Post / ELLA

Die Portaladressen können sich ändern. Vor einem produktiven Einsatz müssen sie aktuell geprüft und auf den jeweiligen Shop-Prozess abgestimmt werden.

## Grenzen der automatischen Erkennung

Die aktuelle Implementierung verwendet bewusst begrenzte Kandidatenmuster. Sie dienen nur als Vorschlag für die manuelle Bestätigung. Automatische Weiterleitung erfolgt ausschließlich, wenn der Barcode-Inhalt den Anbieter ausdrücklich nennt. Anbieter-spezifische Muster werden vor dem allgemeinen GLS-Kandidaten geprüft:

- Hermes Österreich: `104` gefolgt von 19 Ziffern.
- DPD: `P` gefolgt von 12 Ziffern oder 14 Ziffern.
- UPS: `1Z` gefolgt von 16 alphanumerischen Zeichen.
- DHL Express: `JD` gefolgt von 18 Ziffern.
- Österreichische Post: 22 Ziffern beginnend mit `10` oder S10-Format mit zwei Buchstaben, neun Ziffern und `AT`.
- GLS ShipIT-TrackID: genau 8 alphanumerische Zeichen mit mindestens einem Buchstaben und einer Ziffer (z. B. `P3L11002` oder `ZDAJRXQ4`). Wenn der Scaninhalt zusätzlich eine numerische Paketnummer enthält, wird gezielt die alphanumerische TrackID extrahiert. Rein numerische 8-/12-stellige Werte werden nicht als TrackID ausgegeben.
- Klar erkennbare Anbieternamen im eingegebenen Text haben Vorrang vor den Formatmustern. Scanner-AIM-Präfixe wie `]C1` werden vor der Formaterkennung entfernt.

Die GLS-Regel ist eine Heuristik und kein Beweis der Paketzugehörigkeit: Andere Systeme können ebenfalls achtstellige gemischte Kennungen erzeugen. Beliebige längere alphanumerische Codes werden nicht pauschal GLS zugeordnet. Das frühere 13-stellige `872…`-Muster wird nicht als GLS verwendet, weil es mit EAN-13-Produktbarcodes kollidieren kann. Bei unbekannten oder mehrdeutigen Codes bitte den Anbieter manuell auswählen.

Die Muster decken nicht alle nationalen und internationalen Sendungsnummern ab. Auch ein passendes Format garantiert nicht, dass die Nummer beim Anbieter existiert oder zu einer konkreten Sendung gehört.

## Eingabeprüfung beim Drucker-Verbindungstest

Vor dem TCP-Verbindungsversuch prüft TRAKUNA die manuelle Host-/Port-Eingabe. Unterstützt werden Hostnamen sowie IPv4- und IPv6-Adressen. URL-Schemata, Pfade, ungültige Zeichen und Ports außerhalb von 1 bis 65535 werden abgewiesen. Die Prüfung selbst stellt noch keine Verbindung her.

Die Netzwerkprüfung läuft außerhalb des UI-Threads und verwendet ein Verbindungszeitlimit von fünf Sekunden. Aus Sicherheitsgründen werden ausschließlich lokale/private Zieladressen zugelassen; öffentliche IP-Adressen und Hostnamen, die auf öffentliche Adressen zeigen, werden abgewiesen. Die bereits geprüfte IP-Adresse wird direkt verbunden, damit keine zweite DNS-Auflösung dazwischenfunkt. Ein erfolgreicher TCP-Verbindungsaufbau bestätigt ausschließlich die Erreichbarkeit dieses Endpunkts – nicht IPP, IPPS oder die Druckbereitschaft des Geräts.

## Drucker – aktueller Umfang

- WLAN/LAN: automatische, vom Nutzer gestartete DNS-SD/mDNS-Erkennung für `_ipp._tcp`, `_ipps._tcp`, `_printer._tcp` und `_pdl-datastream._tcp`. Gefundene Dienste werden aufgelöst und nur mit erlaubter lokaler Netzwerkadresse angezeigt. Host und Dienstinformationen können übernommen werden. Nur beim expliziten PDL-Datastream-Dienst wird dessen Port als RAW-Datenport vorbelegt; IPP/IPPS- und LPR-Ports bleiben getrennt. Die Suche findet nur Geräte, die solche Dienste ankündigen; ein Fund beweist weder Druckfähigkeit noch Druckbereitschaft.
- WLAN/LAN: modellunabhängiger RAW-TCP-Transport. TRAKUNA baut nach manueller Host-/Port-Eingabe (oder Übernahme eines gefundenen Endpunkts) eine TCP-Verbindung auf (Standardport 9100) und hält den Socket bis zum manuellen Trennen bzw. bis zum Schließen der App offen. Der Drucker muss RAW-TCP unterstützen; Port 9100 ist verbreitet, aber nicht universell.
- Bluetooth: Anzeige bereits gekoppelter Geräte und Aufbau einer gehaltenen Bluetooth-Classic-SPP-Verbindung; der Nutzer kann sie in der App wieder trennen. Der Drucker muss ein serielles SPP-Profil anbieten.
- Die Transport-Schnittstelle ist herstellerunabhängig und benötigt kein bestimmtes Druckermodell. Sie kann aber nicht automatisch jedes Druckprotokoll oder jedes Bluetooth-Profil übersetzen.
- Es ist immer nur eine aktive Druckerverbindung vorgesehen; beim Wechsel wird die vorherige Verbindung geschlossen.
- Beim Verlassen/Beenden der Activity wird die aktive Verbindung geschlossen.
- Vorhandene Versandlabel-PDFs können vom Nutzer über die Android-Dateiauswahl an das Android Print Framework übergeben werden. Die PDF-Bytes werden unverändert weitergereicht; der Android-Systemdruckdienst übernimmt Druckerauswahl und Protokoll. Die Druckvorschau und Etikettengröße müssen vor dem Druck geprüft werden. Der PDF-Inhalt wird unverändert weitergereicht; TRAKUNA prüft Dateigröße und PDF-Signatur, ersetzt aber keinen vollständigen PDF-Parser oder Virenscanner.
- Kein direkter RAW-/IPP-/Bluetooth-Druckdatenversand aus TRAKUNA; die gehaltenen Verbindungen bleiben vorerst reine Verbindungstests.
- Eine gehaltene TCP-Verbindung oder erfolgreiche SPP-Verbindung beweist weder IPP-Unterstützung noch Druckbereitschaft. Port 631 allein ist kein Nachweis für eine vollständige IPP-Implementierung.
- Die Erkennung nutzt mDNS/DNS-SD-Ankündigungen. Ein vom Nutzer gestarteter IPP/IPPS-Get-Printer-Attributes-Test fragt Geräteinformationen, Status und unterstützte Formate ab; er sendet keine Druckaufträge. Ein vollständiger Druckclient, LPR, BLE/GATT und Druckformatadapter fehlen weiterhin.

## Fehlerprotokoll

- Diagnoseereignisse aus Scanner, Anbieterportal, Bluetooth-Berechtigung und Drucker-Verbindungstests werden lokal auf dem Android-Gerät protokolliert (maximal 150 Einträge).
- Das Protokoll zeigt Zeitstempel und Statusmeldungen, markiert erkannte Fehler/Warnungen und kann über die Android-Teilen-Funktion exportiert oder in der App gelöscht werden.
- IP-Adressen, Bluetooth-MAC-Adressen und lange reine Zahlencodes werden vor dem Speichern maskiert. Es werden keine Paketcodes, Passwörter, Druckdaten oder Etiketteninhalte absichtlich protokolliert.
- Das Protokoll ist ein begrenztes Ereignisprotokoll, kein vollständiges App-/Crash-Reporting und erfasst keine Abstürze, die vor einer Protokollierung auftreten.
- Automatische Diagnoseereignisse und Maskierung sind durch Unit-Tests abgesichert; reale Android-Geräte-/Hardwaretests stehen aus.

## Sicherheits- und Funktionsgrenzen

- Keine Passwörter oder Zugangsdaten in TRAKUNA.
- Die separate Paketverwaltung ist ausschließlich eine lokale, unverbindliche Demo mit SQLite. Sie löst keine echte Paketannahme, Abholung, Buchung oder Carrier-Aktion aus. Wegen unverschlüsselter Barcode-Speicherung ausschließlich synthetische Testcodes verwenden. Die lokale Demo bietet eine ausdrücklich bestätigungspflichtige Funktion zum Löschen aller Demo-Einträge auf diesem Gerät.
- Keine Versandlabel-Erstellung oder Etikettenbestellung. Ein bereits vom Anbieter heruntergeladenes PDF-Etikett kann nach ausdrücklicher Nutzeraktion über den Android-Systemdruckdienst gedruckt werden.
- Keine Speicherung gescannter Paketdaten auf einem TRAKUNA-Server.
- Die Android-App besitzt die INTERNET-Berechtigung ausschließlich für den vom Nutzer gestarteten TCP-Verbindungstest zum manuell eingegebenen Netzwerk-Endpunkt.
- Der externe HID-Scanner wird als Tastatureingabe unterstützt; es gibt keine native Zebra-SDK-Integration.
- Kein Produktivbetrieb und keine Produktivfreigabe durch den erfolgreichen Build.

## Android-Projekt lokal bauen

Der Android-Quellcode liegt jetzt als normales Gradle-Projekt im Repository und wird nicht mehr bei jedem CI-Lauf aus einem Workflow-Heredoc erzeugt.

Voraussetzungen: Android Studio (empfohlen), JDK 17 und Android SDK 35.

- Repository in Android Studio öffnen.
- Gradle-Synchronisierung abwarten.
- Für lokale Tests: `gradle testDebugUnitTest`.
- Für statische Android-Prüfungen: `gradle lintDebug`.
- Für eine Debug-APK: `gradle assembleDebug`.

GitHub Actions führt diese drei Schritte ebenfalls getrennt aus und veröffentlicht die Debug-APK als Build-Artefakt. Die Unit-Tests prüfen Carrier-Erkennung, Paketstatusregeln, lokale Datenbankoperationen einschließlich des expliziten Löschens der Demodaten, PDF-Eingabegrenzen sowie die Eingabe- und Netzwerkadressregeln. Sie ersetzen keine Kamera-, Browser-, Bluetooth-, Netzwerk- oder Gerätetests.

## Teststatus

- GitHub Actions Debug-APK: Build erfolgreich für den zuletzt dokumentierten Workflow-Lauf; siehe [GitHub Actions](https://github.com/mouzzlii/Pakete-Scanner/actions/workflows/trakuna-3.0.yml).
- Der Nutzer hat am 27.11.2026 einen realen Android-Gerätetest im Paketshop durchgeführt. Die konkreten Beobachtungen sind im derzeit zugänglichen Projektprotokoll nicht vollständig erfasst; daraus wird kein pauschales „bestanden“ abgeleitet.
- Weitere Kamera-/HID-Tests und konkrete Drucker-Hardwaretests müssen separat dokumentiert werden.
- Der CI-Build belegt nur Kompilierung und Artefakterstellung, nicht die Funktion auf einem konkreten Android-Gerät oder mit einem konkreten Druckermodell.
- Für einen kleinen internen Test gibt es die [Mitarbeiter-Testanleitung](docs/TRAKUNA-SHOP-MITARBEITERTEST.md).

## Rechte und Vertraulichkeit

Siehe [PROPRIETARY-NOTICE.md](PROPRIETARY-NOTICE.md). Keine unveröffentlichten Erfindungsdetails, Kundendaten, Passwörter, API-Schlüssel oder privaten Signaturschlüssel in dieses Repository eintragen.
