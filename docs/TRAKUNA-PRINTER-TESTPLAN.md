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

- **Letzter vollständig erfolgreicher App-Build:** Commit `8496634877cddd255ce60408262b41c5ccd1aa2e`, GitHub Actions-Lauf [#46163482211](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/46163482211). Unit-Tests, Android Lint, `assembleDebug` und Artefakt-Upload waren erfolgreich.
- **APK-Artefakt:** `TRAKUNA-2.0-Android`, Artefakt-ID `15269754351`, 9.329.895 Bytes; laut GitHub bis 28.12.2026 verfügbar.
- **Im Android-Testbuild enthalten:** manuelle WLAN/LAN-TCP-Erreichbarkeitsprüfung mit Zeitlimit und Schutz vor öffentlichen Zieladressen; vom Nutzer gestartete DNS-SD/mDNS-Suche für `_ipp._tcp`, `_ipps._tcp`, `_printer._tcp` und `_pdl-datastream._tcp`; Anzeige gekoppelter Bluetooth-Geräte und ausdrücklicher Bluetooth-Classic-SPP-Verbindungsversuch.
- **IPP-Protokollkomponente:** Get-Printer-Attributes-Anfrage-Encoder und Parser für typisierte Antworten sind implementiert und durch Unit-Tests abgedeckt. Es erfolgt noch keine Live-IPP/IPPS-Anfrage an einen Drucker.
- **Build-Grenze:** CI bestätigt Kompilierung, Unit-Tests, statische Android-Lint-Prüfung und APK-Erstellung. Es bestätigt keine reale Kamera-, Browser-, Netzwerk-, WLAN-Multicast-, Bluetooth- oder Druckerhardware-Funktion.
- **Noch nicht implementiert:** Live-IPP/IPPS-Geräteabfrage, LPR, BLE/GATT und Druckformatadapter. Es werden keine Etiketten- oder sonstigen Druckdaten gesendet.
- **Hardwaretests:** keine aktuellen physischen Druckertests dokumentiert.


## Zusätzliche Grenzen der aktuellen App

- Der Scan-/Tracking-Schritt wird über **„ANBIETER ERKENNEN & SENDUNG VERFOLGEN“** ausdrücklich ausgelöst. Bei erfolgreicher Erkennung öffnet die App die konfigurierte Business-Trackingseite. Für manuelle Auswahl stehen **„SENDUNGSNUMMER AN AUSGEWÄHLTEN ANBIETER ÜBERGEBEN“** und **„GESCHÄFTSKUNDEN-EINSTIEG ÖFFNEN“** zur Verfügung.
- Beim Sendungsnummern-Übergabeschritt wird die normalisierte Nummer vor dem Browseraufruf in die Android-Zwischenablage kopiert. Nicht unterstützte oder undokumentierte URL-Parameter werden nicht erfunden. Falls das Portal die Nummer nicht selbst übernimmt, muss sie dort manuell eingefügt werden.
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
