# TRAKUNA 2.0 – Ein-Drucker-Integration v1.0.0

- Stand: 2026-12-06
- Basis: aktueller TRAKUNA-2.0-Stand in PR #36
- Geprüfte historische Quelle: Branch `fix/single-google-scanner-accuracy-2026-12-01` (Druckerprototyp)
- Status: technische Prüfung und Zielarchitektur; keine Druckfunktion implementiert.

## Ergebnis der Quellcodeprüfung

Der historische Prototyp enthält:
- DNS-SD/mDNS-Suche nach `_ipp._tcp`, `_ipps._tcp`, `_printer._tcp` und `_pdl-datastream._tcp`.
- IPP-Get-Printer-Attributes-Abfrage mit begrenztem HTTP-Parser, Antwortgrößenlimits und TLS-Hostname-Prüfung bei IPPS.
- Parser für IPP-Antworten und Drucker-Metadaten.
- UI mit mehreren Protokolloptionen, manueller Host-/Port-Eingabe und Bluetooth-SPP-Beschriftung.

Er enthält **keinen nachgewiesenen echten Druckauftrag**:
- `IppProtocolCodec` baut nur `Get-Printer-Attributes`, nicht `Print-Job`.
- `IppPrinterProbe` fragt nur Geräteeigenschaften ab.
- Die Drucksimulation ruft ausdrücklich nicht `PrintManager.print()` auf.
- Die UI allein belegt keine funktionierende Bluetooth-SPP-Verbindung oder einen erfolgreichen Ausdruck.
- Der Prototyp ist nicht Bestandteil des aktuellen PR-#36-App-Codes und wird nicht ungeprüft übernommen.

## Ziel: genau ein gespeicherter Drucker

TRAKUNA soll genau einen aktiven Etikettendrucker speichern. Keine Druckerlisten, keine Mehrdrucker-Warteschlange und keine automatische Wahl zwischen Geräten.

Gespeicherte Konfiguration:
- stabile Drucker-ID und Anzeigename
- Transport: IPP/IPPS über WLAN/LAN oder modellgeprüftes Bluetooth
- Host/IP und Port bei Netzwerkdruckern
- IPP-Ressourcenpfad
- IPPS/TLS-Status
- bestätigtes Druckermodell und unterstützte Dokumentformate
- letzter erfolgreicher Verbindungstest (Zeitpunkt und Ergebnis, keine Sendungsdaten)

Die Konfiguration liegt ausschließlich im privaten App-Speicher. Sendungsnummern, Empfänger- oder Etiketteninhalte gehören nicht in Druckerdiagnosen.

## Bevorzugter Netzwerkpfad

1. Nutzer startet die Suche ausdrücklich; kurze DNS-SD/mDNS-Suche nach IPP-/IPPS-Druckern.
2. Erkannte Dienste sind nur Vorschläge. Der Nutzer bestätigt genau ein Gerät.
3. Hostname wird aufgelöst; alle Zieladressen müssen private/lokale Netze sein. Keine beliebigen Internetziele und keine Weiterleitung auf fremde Hosts.
4. IPPS wird bevorzugt; TLS-Zertifikats- und Hostnamenprüfung sind Pflicht. Keine stillen Zertifikatsausnahmen.
5. Druckerfähigkeiten abfragen: PDF-Unterstützung, Papier-/Mediengrößen, Status und Annahme von Aufträgen.
6. Genau diesen Drucker als einzigen aktiven Drucker speichern.
7. Vor einem echten Druckauftrag Etikettvorschau, Seitenformat, Anzahl und Zielgerät sichtbar bestätigen.
8. Auftrag nur an den gespeicherten und erneut validierten Endpunkt senden. Status und Fehler verständlich anzeigen.

IPP-Discovery oder ein erfolgreicher Capability-Probe sind noch kein Beweis, dass ein PDF-Etikett korrekt gedruckt werden kann. Die Abnahme erfordert einen realen Testausdruck.

## Bluetooth-Grenze

Bluetooth Classic SPP ist kein universelles Druckformat. Geräte können ESC/POS, ZPL, CPCL oder proprietäre Befehle erwarten; PDF wird nicht automatisch unterstützt. BLE/GATT ist ein anderer Transport.

Daher:
- Kein generisches „Bluetooth verbunden = druckbereit“.
- Kein Versand von PDF-Bytes an einen beliebigen SPP-Port.
- Bluetooth wird erst nach Modell-/Protokollnachweis unterstützt.
- Falls der konkrete Drucker nur mit Hersteller-App oder Android-Print-Service arbeitet, muss dieser Treiber genutzt werden; TRAKUNA behauptet dann keine direkte Bluetooth-Kompatibilität.

## Druckauftrag und Rückfallweg

- Bevorzugt: standardisiertes IPP/IPPS `Print-Job` mit PDF, sofern der Drucker PDF als Dokumentformat meldet.
- Alternativ: Android Print Framework, wenn ein installierter Systemdruckdienst das konkrete Gerät unterstützt. Das öffnet den Systemdialog; eine appseitig fest erzwungene Druckerauswahl darf nicht behauptet werden.
- RAW-TCP/9100, LPD und proprietäre Bluetooth-Kommandos bleiben deaktiviert, bis Druckersprache, Authentisierung, TLS/Netzwerkgrenzen und Papierformat für das konkrete Modell geprüft sind.

## Sicherheits- und Abnahmekriterien

- Netzwerkzugriff nur auf explizit ausgewählten lokalen Drucker.
- IPPS-Zertifikat und Hostname müssen gültig sein; keine Redirects auf andere Hosts.
- Antwort-/Dokumentgrößen und Timeouts begrenzen; keine unbeschränkten Netzwerkreads.
- Druckjob darf nur nach ausdrücklicher Nutzerbestätigung gesendet werden.
- Testmodus bleibt vollständig ohne Druckauftrag.
- Unit-Tests für IPP-Request/Response, HTTP-Framing, TLS-Fehler, DNS-Rebinding/Adresswechsel, private Netzbereiche, Ressourcenpfade, PDF-Größe und Druckerfähigkeiten.
- Physischer Test: ein vollständiges Etikett in Originalgröße, Barcode-Scan vom Ausdruck, korrekte Orientierung und keine abgeschnittenen Ränder.
- Separater Bluetooth-Test nur mit genau dokumentiertem Modell und Protokoll.

## Nächste Umsetzungsschritte

1. Den IPP-Prototyp isoliert in einen Feature-Branch auf Basis von PR #36 portieren – nur Discovery und Capability-Probe, noch keine Druckjobs.
2. UI auf genau einen gespeicherten Drucker reduzieren.
3. Tests und CI für lokale Adressprüfung, IPPS und Discovery ergänzen.
4. Erst danach PDF-`Print-Job` hinzufügen und mit einem konkreten Gerät physisch abnehmen.
5. Bluetooth nur ergänzen, wenn das konkrete Modell und dessen Druckprotokoll bekannt sind.

## Schutzstatus

- Aktueller PR #36 bleibt Draft und ungemergt.
- `main` bleibt unverändert.
- Keine echten Druckaufträge, keine Portalaktionen und keine Produktionsfreigabe.
