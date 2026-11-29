# TRAKUNA – Drucker-Kompatibilitäts- und Abnahmetestplan

## Ziel

Herstellerunabhängige Druckerverwaltung für WLAN/LAN und Bluetooth vorbereiten. Dieser Testplan trennt Transport-Verbindung, Gerätefähigkeiten und spätere Druckfunktion.

## Testmatrix

| Verbindung | Basisweg | Was als erfolgreich gilt | Was nicht daraus folgt |
|---|---|---|---|
| WLAN/LAN | IPP/IPPS | IPP-Endpunkt antwortet und liefert lesbare Geräteattribute | Kein Beweis, dass ein Etikettenformat unterstützt wird |
| WLAN/LAN | DNS-SD/mDNS | Gerät kündigt passenden Druckdienst im lokalen Netz an | Kein Beweis, dass Verbindung oder Druckauftrag funktioniert |
| WLAN/LAN | Manuelle IP/Hostname | Host ist über den konfigurierten Dienst erreichbar | Kein Beweis, dass Port oder Protokoll korrekt ist |
| WLAN/LAN | RAW TCP/LPR | Nur mit explizitem Geräteprofil und erfolgreichem Protokolltest | Kein universeller Standard und keine automatische Formatwahl |
| Bluetooth Classic | Gekoppeltes SPP-Gerät | RFCOMM-Verbindung mit bekanntem UUID/Profil gelingt | Kein universeller Bluetooth-Druckstandard |
| Bluetooth BLE | Dokumentiertes GATT-Profil | Dienst und Characteristics stimmen mit Herstellerdokumentation überein | Nicht ohne Adapter auf andere Geräte übertragbar |

## Pflichtprüfungen vor Freigabe einer Geräteintegration

- Hersteller, Modell und Firmware dokumentieren.
- Verbindungstyp und verwendetes Protokoll dokumentieren.
- Erforderliche Android-Version und Berechtigungen prüfen.
- Gerät finden/konfigurieren, verbinden, Status abfragen und sauber trennen.
- Negativtests: Gerät ausgeschaltet, falsche IP, falscher Port, Bluetooth nicht gekoppelt, Berechtigung verweigert, WLAN-Wechsel.
- Prüfen, dass beim Verbinden oder Statusabfragen kein Druckauftrag ausgelöst wird.
- Keine Kennwörter oder Nutzdaten in Logs schreiben.
- Ergebnis pro Gerätemodell als getestet / teilweise getestet / nicht unterstützt kennzeichnen.

## Erste Implementierungsstufe (ohne Druck)

Abnahmekriterien:
1. Manuelles WLAN-Gerät hinzufügen.
2. Gekoppelte Bluetooth-Geräte anzeigen, ohne unaufgefordert zu koppeln.
3. Verbindung auf ausdrückliche Nutzeraktion testen.
4. Verbindungsstatus und Fehler verständlich anzeigen.
5. Keine Druckdaten senden, keine Labels erzeugen, keine Paketaktion ausführen.
6. Berechtigungen nur bei Nutzung anfragen.

## Nicht Teil dieser Freigabe

- Versandlabel erstellen, bestellen oder drucken.
- Paketannahme, Versand, Abholung oder sonstige Carrier-Aktion.
- Native Zebra-SDK- oder herstellerspezifische Integration ohne konkreten, freigegebenen Modell-/Protokollnachweis.
- Behauptung einer universellen Kompatibilität ohne reale Modelltests.

## Teststatus (Stand 28.11.2026)

- **Letzter vollständig erfolgreicher App-Build:** Commit `482bb82f88a4a660eba5b15c81593e13c2b90e9a`, GitHub Actions-Lauf [#46171975057](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/46171975057). Unit-Tests, Android Lint, `assembleDebug` und Artefakt-Upload waren erfolgreich.
- **APK-Artefakt:** `TRAKUNA-2.0-Android`, Artefakt-ID `15274775269`; GitHub-Artefakt ist verfügbar.
- **Im Android-Testbuild enthalten:** manuelle WLAN/LAN-TCP-Erreichbarkeitsprüfung mit Zeitlimit und Schutz vor öffentlichen Zieladressen; vom Nutzer gestartete DNS-SD/mDNS-Suche für `_ipp._tcp`, `_ipps._tcp`, `_printer._tcp` und `_pdl-datastream._tcp`; Anzeige gekoppelter Bluetooth-Geräte und ausdrücklicher Bluetooth-Classic-SPP-Verbindungsversuch.
- **IPP-Protokollkomponente:** Get-Printer-Attributes-Anfrage-Encoder, Parser für typisierte Antworten und ein lokaler IPP/IPPS-Probe sind implementiert und durch Unit-Tests abgedeckt. Der Probe stellt eine echte, vom Nutzer gestartete lokale Netzwerk-Anfrage, prüft HTTP-/IPP-Status und liest Geräteattribute; es wurde noch kein realer Drucker als Hardwareziel dokumentiert.
- **PDF-Druckübergabe:** Ein vom Nutzer ausgewähltes vorhandenes PDF (max. 20 MB, Prüfung der PDF-Signatur) wird unverändert an das Android Print Framework übergeben. Die Übergabe schreibt in Blöcken und prüft Abbruchsignale. Teilseiten-Auswahl wird derzeit ausdrücklich abgelehnt, statt versehentlich das vollständige PDF zu drucken; „Alle Seiten“ ist erforderlich. Android-Druckdienst übernimmt Druckerauswahl und Protokoll.
- **Build-Grenze:** CI bestätigt Kompilierung, Unit-Tests, statische Android-Lint-Prüfung und APK-Erstellung. Es bestätigt keine reale Kamera-, Browser-, Netzwerk-, WLAN-Multicast-, Bluetooth- oder Druckerhardware-Funktion.
- **Noch nicht implementiert:** direkte IPP-Print-Job-, RAW-TCP-, LPR- und Bluetooth-Druckaufträge, BLE/GATT und eigene Druckformatadapter. TRAKUNA sendet über diese gehaltenen Verbindungen keine Druckdaten.
- **Hardwaretests:** keine aktuellen physischen Druckertests dokumentiert.


## Zusätzliche Grenzen der aktuellen App

- Der Scan-/Tracking-Schritt wird über **„ANBIETER ERKENNEN & SENDUNG VERFOLGEN“** ausdrücklich ausgelöst. Bei erfolgreicher Erkennung öffnet die App die konfigurierte Business-Trackingseite. Für manuelle Auswahl stehen **„SENDUNGSNUMMER AN AUSGEWÄHLTEN ANBIETER ÜBERGEBEN“** und **„GESCHÄFTSKUNDEN-EINSTIEG ÖFFNEN“** zur Verfügung.
- Beim Sendungsnummern-Übergabeschritt wird die normalisierte Nummer vor dem Browseraufruf in die Android-Zwischenablage kopiert. Für keinen Anbieter wird ein nicht verifizierter Trackingpfad verwendet. Insbesondere bleibt Hermes auf dem Geschäftskundenportal; die öffentliche Hermes-Sendungsverfolgung ist keine B2B-Ansicht. Falls das Portal die Nummer nicht selbst übernimmt, muss sie dort nach der Anmeldung manuell eingefügt werden.
- Ein externer HID-/Tastatur-Scanner gibt Zeichen in das Eingabefeld ein. Der nächste Schritt wird ausdrücklich durch Antippen ausgelöst.
- GLS-Kandidat: acht alphanumerische Zeichen mit mindestens einem Buchstaben und einer Ziffer (z. B. `P3L11002`). Das ist eine Heuristik und keine definitive Zuordnung; 13-stellige `872…`-EAN-13-Mehrdeutigkeiten werden nicht als GLS-Regel verwendet.
- Ein erfolgreicher Build ist kein Laufzeit-, Kamera-, Browser-, Netzwerk- oder Bluetooth-Hardwaretest.

Die Matrix bleibt die Abnahmegrundlage für die weiteren Integrationsstufen.


### UI- und Thread-Sicherheit (28.11.2026)

- Drucker-Verbindungsoberfläche in `PrinterConnectionSection.kt` ausgelagert; die Activity übergibt Status und Aktionen über Callbacks.
- Bluetooth-SPP-Verbindungsversuche laufen in einem dedizierten Hintergrund-Thread innerhalb einer abbrechbaren Coroutine. Bei Abbruch wird der Socket geschlossen; es werden keine Nutzdaten oder Druckdaten gesendet.
- Bluetooth-Gerätenamen werden in der Druckeroberfläche nicht mehr direkt abgefragt, um einen unnötigen Zugriff auf die zur Laufzeit geschützte Geräteinformation zu vermeiden.
- Diese Codeänderungen sind erst nach erfolgreichem CI-Lauf als Build-validiert zu betrachten; ein realer Bluetooth-Druckertest bleibt erforderlich.


### Sicherheitsnachbesserung (28.11.2026)

- Der manuelle Drucker-TCP-Test blockiert öffentliche Zieladressen und Hostnamen, deren DNS-Antworten nicht ausschließlich lokal/privat sind.
- Die nach Prüfung aufgelöste IP-Adresse wird direkt verbunden, um eine erneute DNS-Auflösung zwischen Prüfung und Verbindung zu vermeiden.
- Ein Kamera-Scan öffnet das Carrier-Portal nicht mehr automatisch; der Mitarbeiter bestätigt den nächsten Schritt ausdrücklich über die Portal-Schaltfläche.
