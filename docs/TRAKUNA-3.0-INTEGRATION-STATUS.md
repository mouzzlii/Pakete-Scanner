# TRAKUNA 3.0 – Zusammengeführter Entwicklungsstand

**Kanonischer Arbeitszweig:** `feat/trakuna-google-code-scanner-test-2026-12-02`  
**Produktversion des Testbuilds:** `3.0`  
**Android versionCode:** `41`  
**Build-Kennung:** `TRAKUNA 3.0 TEST ONLY`  
**Arbeits-PR:** [#32](https://github.com/mouzzlii/Pakete-Scanner/pull/32)  
**main:** unverändert

## Zusammengeführte Grundlagen

### Operative Paketshop-Funktionen aus der 3.2.1.x-Linie
- Kundenannahme durch Barcode-/QR-Scan mit Prüfen, Bearbeiten und ausdrücklicher Bestätigung.
- Paket-Sammelliste, Gruppierung nach Paketpartner und normalisierte Suche.
- Optionales lokales Paketlager mit Lagerplatz und Abholstatus.
- Import von PDF-/Bildetiketten über Android Teilen.
- Lokale Etikettenprüfung und Drucksimulation mit PASS/FAIL/UNKNOWN.
- Österreichische GLS-ShipIT-Erkennungslogik und DPD-/Hermes-Parser mit Regressionstests.
- Der Live-Scan verwendet Googles standardisierte Google-Code-Scanner-Oberfläche über Google Play-Dienste. Ein Live-Scan liefert einen Code; mehrere Pakete werden nacheinander erfasst.
- Die App fordert keine CAMERA-Berechtigung an und enthält keinen eigenen CameraX-Live-Scanner. Der separate Foto-Mehrfachscan nutzt weiterhin gebündeltes ML Kit für Barcode- und lateinische Texterkennung.
- Carrier-OCR darf mehrdeutige Nummern nur im Foto-Mehrfachscan auflösen, wenn Paketdienstmarker und Versandhinweis räumlich mit dem Barcode auf demselben Etikett verbunden sind; widersprüchliche Hinweise werden verworfen.
- Retail-EAN/UPC, ITF und generische Formate werden nicht als Sendungscodes behandelt. Jeder gefundene Code durchläuft weiterhin die manuelle Einzelprüfung.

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

## CI-Infrastruktur – 02.12.2026

- Der bisherige Workflow auf main enthielt keinen Pull-Request-Trigger für den aktuellen TRAKUNA-Arbeitszweig und führte keine Unit-Tests bzw. Android-Lint-Prüfung aus.
- PR #33 wurde in main übernommen; Merge-Commit: bbbfe032ffaf33335a5ddbc7577156982a830e68.
- Der zentrale Workflow löst jetzt Android-Unit-Tests, Lint, APK-Build und für TEST ONLY eine Prüfung der effektiven APK-Berechtigungen sowie der aktiven Drucker-/Bluetooth-Aufrufpfade aus.
- Nach Merge des CI-Workflows wurde der Testzweig auf Commit 3b9a93ea8591afcc025b0482aee25e65c2cfea19 aktualisiert. GitHub meldet dafür derzeit weder einen Push- noch einen Pull-Request-Workflow-Lauf; auch die Run-Liste des Branches ist leer.
- Die verbundene GitHub-Schnittstelle kann Workflow-Läufe lesen, stellt aber keine Aktion zum manuellen Workflow-Dispatch bereit. Deshalb ist der vollständige Android-Gradle-Lauf aktuell ein externer Ausführungsblocker; der Workflow selbst ist auf main vorhanden.
- Ein früherer grüner Lauf auf dem CameraX-Stand wird nicht als aktueller Nachweis gewertet.

## Scanner-Abnahme

- Live-Scan: Google Code Scanner über Google Play-Dienste; unterstützte Symbologien sind Code 128, Code 39, QR, DataMatrix, PDF417 und Aztec.
- Ein Live-Scan liefert genau einen Code. Die App verarbeitet Mehrfachsendungen daher über wiederholte Einzel-Scans und nicht über eine eigene Kamera-Mehrfacherkennung.
- Die Symbologie wird auf ein internes Quellenlabel abgebildet. Retail-EAN/UPC, ITF und unbekannte Formate werden verworfen.
- Der Scanner selbst schlägt keinen Paketdienst vor. CarrierCodeMatcher prüft den Rohcode; mehrdeutige Nummern bleiben offen. Nummer und Anbieter müssen vor dem Speichern ausdrücklich bestätigt werden.
- Der separate Foto-Mehrfachscan verwendet weiterhin die gebündelten ML-Kit-Modelle. Nur dort kann räumliche OCR-Evidenz eine kompatible, bereits mögliche Anbieterzuordnung unterstützen. OCR allein darf keine Kunden-/Retourencodes als Sendung übernehmen.
- Google Code Scanner delegiert Kamerazugriff an Google Play-Dienste; die TRAKUNA-App selbst enthält keine CAMERA-Berechtigung. Verfügbarkeit und tatsächliches Scanverhalten müssen auf dem Zielgerät geprüft werden.
- Neue Unit-Tests decken die Zuordnung unterstützter Symbologien sowie den Ausschluss von Retail-/unbekannten Formaten ab. Der Android-Gradle-Test, Android-Lint und APK-Build für den aktuellen Head stehen nach den Scanneränderungen noch aus. Ein früherer CI-Erfolg betrifft einen älteren Commit und gilt nicht als Nachweis für diesen Stand.

## Businessportal-Übergabe

- Für alle sieben Anbieter ist ein österreichisches HTTPS-Geschäftskundenziel in PartnerPortalDirectory hinterlegt und durch Unit-Tests abgesichert.
- Die TEST-ONLY-Übergabe prüft vor der Simulation, dass alle Pakete derselben Anbietergruppe zugeordnet sind, die Sendungsnummern nicht leer sind und ein gültiges HTTPS-Businessziel existiert.
- Die Statusmeldung zeigt das Zielportal an; es werden weiterhin weder Portal geöffnet noch Sendungsnummern kopiert oder Buchungen ausgeführt.
- GLS verwendet standardmäßig YourGLS als Geschäftskundenportal. ShipIT ist die separate professionelle Lösung für regelmäßige Versandmengen über 30 Pakete pro Tag und benötigt eine eigene Freischaltung; GLS-ONE wird nicht als Ersatz für das Businessportal verwendet.
- Lokaler Kotlin-Harness: fünf Portal-Routing-Prüfungen über alle sieben Anbieter bestanden. Ein vollständiger Android-Gradle-Test bleibt wegen des fehlenden Workflow-Dispatch-Zugriffs offen.

## Nächste technische Reihenfolge

1. Scanner-Ergebnis als typisierten ScanResult an die Domain-Workflow-Prüfung übergeben.
2. Paketannahme als ersten vollständigen Workflow implementieren und lokal dauerhaft speichern.
3. Bestehende Suche/Sammelliste mit dem gemeinsamen Parcel-Modell verbinden.
4. Kundenausgabe und Zustellerlieferung/-abholung schrittweise ergänzen.
5. Druck- und Partneradapter erst nach echten Geräte-/Partnernachweisen aktivieren.
6. Backend, Mehrbenutzerbetrieb und zentrale Druckwarteschlange erst nach Sicherheits-, EU-Daten- und Kostenprüfung.

## Nachweisgrenzen

CI-Tests und APK-Build belegen keine echte Kameraerkennung auf dem Pixel, keine Partnerportal-Automatisierung und keinen physischen Druck. Diese Praxistests bleiben offen. PR #32 bleibt Draft; PR #30 wurde als überholte CameraX-Variante geschlossen. Es wurde nichts nach `main` gemergt.
