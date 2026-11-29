# TRAKUNA 3.0 – Paketshop-Betrieb

TRAKUNA 3.0 wird als eigenständige, modulare Weiterentwicklung des bisherigen Paket-Scanners aufgebaut. Ziel ist eine schnelle Android-Arbeitsoberfläche für Kundenaufträge, Paketannahme, Abholung und Zustellerübergaben.

**Aktueller Entwicklungsstand:** Architekturgrundlage und erste plattformunabhängige Domain-Bausteine. Die vollständigen Shop-Abläufe, Anbieter-APIs und realen Druckerprozesse sind noch nicht fertig implementiert oder getestet.

## Arbeitsabläufe
1. Kunden-QR für eine neue Sendung
2. Annahme eines bereits etikettierten Pakets
3. Versandauftrag direkt am Schalter anlegen
4. Kundenausgabe / Paketabholung
5. Zusteller liefert Pakete an den Shop
6. Zusteller holt Pakete beim Shop ab

Die verbindliche Architektur, Statusmodelle, Integrationsgrenzen, Sicherheitsregeln und Umsetzungsreihenfolge stehen in [TRAKUNA-3.0-ARCHITECTURE.md](TRAKUNA-3.0-ARCHITECTURE.md).

## Grundprinzipien
- Ein gemeinsamer Paketbestand, Scanner, Suchfunktion, Anbieter-Adapter, Etiketten- und Druckmanager.
- Sechs klare Arbeitsabläufe statt einer überladenen Universalmaske.
- Jeder Scan wird geprüft: **Bestätigen · Bearbeiten · Abbrechen**.
- Sammelauswahl mit klarer Bestätigung vor Buchung, Druck und Übergabe.
- Anbieterfunktionen werden nur freigeschaltet, wenn API-Zugang und konkrete Berechtigung verifiziert sind.
- Keine erfolgreiche Buchung oder Übergabe ohne bestätigte Antwort des jeweiligen Systems.
- Lokale Verarbeitung als Standard; personenbezogene Daten und Ausweisdaten werden minimiert.
- Bestehende TRAKUNA-2.0-Funktionen und Tests werden geprüft und gezielt übernommen, nicht blind in die neue Struktur kopiert.

## Gestaltung
Waldgrün `#0B3D24` und Gold `#D6A53A` bilden die Hauptgestaltung. Elektrisches Blau `#397EAE` und Kupfer `#AD704B` sind gezielte, einzelne Akzente; Stahlgrau bleibt neutral. Keine gleichzeitige Vollpalette. Das originale W-Signatur-Asset bleibt unverändert.

## Entwicklungsstatus
- [x] 3.0-Architektur und sechs Workflows dokumentiert
- [x] Erste Domainmodelle und Workflow-Statusmaschine angelegt
- [x] Explizite Druckbestätigung vor Abschluss einer neu angelegten Sendung
- [x] Konservative Paketdienst-Erkennung und QR-Payload-Extraktion aus TRAKUNA 3.1.3 übernommen und mit Regressionstests ergänzt
- [x] Datenschutz-minimales Audit-Ereignismodell ergänzt
- [ ] Persistenz und dauerhafte Ereignisablage
- [ ] Serverseitige Benutzeranmeldung und Rollenprüfung
- [ ] Geräteübergreifende Synchronisierung und gemeinsame Druckwarteschlange
- [ ] Neue schlanke Bedienoberfläche
- [ ] Scanner-Anbindung an die neuen Workflows
- [ ] Etiketten- und Druckmanager
- [ ] Anbieteradapter einzeln mit verifiziertem Testzugang
- [ ] Physische Pixel- und Druckertests

TRAKUNA 2.0 bleibt als Referenz und separater Entwicklungsstand erhalten. Es gibt keine automatische Datenmigration oder Löschung.
