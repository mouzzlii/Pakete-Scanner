# TRAKUNA 3.0 – Zusammengeführter Entwicklungsstand

**Kanonischer Arbeitszweig:** `feat/trakuna-camerax-multi-scan-2026-12-01`  
**Produktversion des Testbuilds:** `3.0`  
**Android versionCode:** `41`  
**Build-Kennung:** `TRAKUNA 3.0 TEST ONLY`  
**Arbeits-PR:** [#30](https://github.com/mouzzlii/Pakete-Scanner/pull/30)  
**main:** unverändert

## Zusammengeführte Grundlagen

### Operative Paketshop-Funktionen aus der 3.2.1.x-Linie
- Kundenannahme durch Barcode-/QR-Scan mit Prüfen, Bearbeiten und ausdrücklicher Bestätigung.
- Paket-Sammelliste, Gruppierung nach Paketpartner und normalisierte Suche.
- Optionales lokales Paketlager mit Lagerplatz und Abholstatus.
- Import von PDF-/Bildetiketten über Android Teilen.
- Lokale Etikettenprüfung und Drucksimulation mit PASS/FAIL/UNKNOWN.
- Österreichische GLS-ShipIT-Erkennungslogik und DPD-/Hermes-Parser mit Regressionstests.
- Google Code Scanner für Einzelscans und ML Kit für Foto-Mehrfachscans.

### Architekturgrundlagen aus TRAKUNA 3.0
- Sechs Workflow-Typen: Versand aus QR, Paketannahme, Versand am Schalter, Kundenausgabe, Zustellerlieferung und Zustellerabholung.
- Plattformunabhängige Paket- und Workflowmodelle mit expliziter Statusmaschine.
- Rollenmodell Administrator/Mitarbeiter mit getrennten Berechtigungen.
- Paketshop-Arbeitsbereich und explizite Zustände je Partnerverbindung.
- Anbieterfähigkeiten werden nur bei verifiziertem Test-/Produktivzugang freigeschaltet.
- Datensparsames Audit-Ereignismodell.
- Gemeinsamer Druckauftrag mit Idempotenzkennung und Gerätezuweisung.

## Was tatsächlich implementiert ist

Die Domainmodelle und ihre Unit-Tests liegen jetzt im gemeinsamen Android-Projekt. Die vorhandene Paketshop-Oberfläche und die Scanner-/Drucksimulation bleiben erhalten. Die Test-App wird als `at.trakuna.app.test` mit versionName `3.0` und versionCode `41` gebaut.

## Was noch nicht produktiv integriert ist

- Die neuen 3.0-Domainmodelle sind noch nicht vollständig mit der bestehenden Oberfläche und lokalen Datenhaltung verbunden.
- Die sechs Workflows sind noch nicht alle als durchgängige UI-Prozesse implementiert.
- Es gibt noch keine echte TRAKUNA-Anmeldung, keine serverseitige Rollenprüfung und keine Mehrgeräte-Synchronisierung.
- Die gemeinsame Druckwarteschlange ist ein getestetes Domainmodell, aber noch kein laufender Backend-Dienst.
- Partnerverbindungen und CarrierCapabilities sind noch keine aktiven Anbieter-API-Adapter.
- Live-Portalübergabe, Versandbuchung und reale Etikettenerstellung bleiben deaktiviert.
- Der Testbuild löst noch keinen physischen WLAN-/Bluetooth-Druck aus.

Das Neon-/Backend-Dokument ist eine Planungsentscheidung, kein Nachweis eines erstellten oder bereitgestellten Backends. Es wurde kein kostenpflichtiger Dienst eingerichtet.

## Scanner-Abnahme

- Nur Paketlabel-geeignete Symbologien und auflösbare Paketdienst-/Sendungsformate sollen in die Prüfansicht gelangen.
- Produkt-EAN/UPC, unbekannte Barcodes und fremde QR-/Retourencodes werden verworfen.
- Mehrdeutige Codes dürfen keinen Paketdienst automatisch erhalten.
- GLS-TrackIDs werden nicht allein anhand einer generischen achtstelligen Form geraten; bestätigte echte Beispiele sind explizit dokumentiert.
- Eine Code-Erkennung beweist nicht optisch, dass der Code zu einem bestimmten Paket gehört. Die Prüfansicht bleibt verpflichtend.

## Nächste technische Reihenfolge

1. Scanner-Ergebnis als typisierten ScanResult an die Domain-Workflow-Prüfung übergeben.
2. Paketannahme als ersten vollständigen Workflow implementieren und lokal dauerhaft speichern.
3. Bestehende Suche/Sammelliste mit dem gemeinsamen Parcel-Modell verbinden.
4. Kundenausgabe und Zustellerlieferung/-abholung schrittweise ergänzen.
5. Druck- und Partneradapter erst nach echten Geräte-/Partnernachweisen aktivieren.
6. Backend, Mehrbenutzerbetrieb und zentrale Druckwarteschlange erst nach Sicherheits-, EU-Daten- und Kostenprüfung.

## Nachweisgrenzen

CI-Tests und APK-Build belegen keine echte Kameraerkennung auf dem Pixel, keine Partnerportal-Automatisierung und keinen physischen Druck. Diese Praxistests bleiben offen. PR #30 bleibt Draft; es wird nichts nach `main` gemergt.
