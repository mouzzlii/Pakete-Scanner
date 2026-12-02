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
- Ein gemeinsamer CameraX-Live-Scanner für Einzel- und Mehrfacherfassung mit gebündeltem ML Kit für Barcode- und lateinische Texterkennung.
- Carrier-OCR löst mehrdeutige Nummern nur auf, wenn ein eindeutiger Paketdienstmarker und ein Versandhinweis räumlich mit dem Barcode auf demselben Etikett verbunden sind; widersprüchliche Hinweise werden verworfen.
- Retail-EAN/UPC und generische Formate werden nicht als Sendungscodes behandelt. Jeder gefundene Code durchläuft weiterhin die manuelle Einzelprüfung.
- Live-Kandidaten werden nach 1,5 Sekunden ohne erneute Barcode-Erkennung verworfen, damit keine veraltete Nummer im Kamerabild zur Übernahme bereit bleibt.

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

- Nur Paketlabel-Symbologien gelangen in die Kandidatenliste; Retail-EAN/UPC werden bereits beim Scan ausgeschlossen.
- Mehrdeutige lineare Nummern können nur durch einen kompatiblen Codeformat-Kandidaten plus eindeutige räumliche OCR-Evidenz aufgelöst werden. Ein achtstelliges GLS-TrackID-Format mit Buchstaben und Ziffern wird nur zusammen mit einem räumlich verbundenen GLS-Marker und Versandhinweis akzeptiert; die Form allein genügt nicht.
- Paketdienstmarker und Versandhinweis müssen räumlich zum Barcode passen. Widersprüchliche oder zu weit entfernte Marker bleiben UNKNOWN.
- QR-/DataMatrix-/PDF417-/Aztec-Payloads benötigen weiterhin einen carrier-spezifischen Parser; OCR allein darf keine Kunden-/Retourencodes als Sendung übernehmen.
- Jeder Vorschlag bleibt vor der Speicherung manuell zu bestätigen.
- Unit-Tests für die Evidence-Regeln sind committed. Ein separater lokaler Kotlin-Test des OCR-Evidence-Analyzers bestand 8/8 Prüffälle. Ein Android-Gradle-Test, Android-Lint und APK-Build für den aktuellen PR-Head sind noch nicht ausgeführt; der ältere erfolgreiche CI-Lauf betrifft einen früheren Commit. Die tatsächliche Kamera-/OCR-Leistung auf einem Pixel und Testetiketten müssen weiterhin auf einem realen Gerät geprüft werden.

## Nächste technische Reihenfolge

1. Scanner-Ergebnis als typisierten ScanResult an die Domain-Workflow-Prüfung übergeben.
2. Paketannahme als ersten vollständigen Workflow implementieren und lokal dauerhaft speichern.
3. Bestehende Suche/Sammelliste mit dem gemeinsamen Parcel-Modell verbinden.
4. Kundenausgabe und Zustellerlieferung/-abholung schrittweise ergänzen.
5. Druck- und Partneradapter erst nach echten Geräte-/Partnernachweisen aktivieren.
6. Backend, Mehrbenutzerbetrieb und zentrale Druckwarteschlange erst nach Sicherheits-, EU-Daten- und Kostenprüfung.

## Nachweisgrenzen

CI-Tests und APK-Build belegen keine echte Kameraerkennung auf dem Pixel, keine Partnerportal-Automatisierung und keinen physischen Druck. Diese Praxistests bleiben offen. PR #30 bleibt Draft; es wird nichts nach `main` gemergt.
