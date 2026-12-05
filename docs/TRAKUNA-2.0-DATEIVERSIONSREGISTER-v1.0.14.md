# TRAKUNA 2.0 – Dateiversionsregister v1.0.14

- Stand: 2026-12-06
- Vorgänger: v1.0.11
- Branch: `trakuna-2.0-unified-2026-12-02`
- Testpaket: `at.trakuna.app.test`
- versionName: `2.0-test`
- versionCode: `11`
- Status: TEST ONLY; keine Produktionsfreigabe

## Änderung gegenüber v1.0.12

- CI-Prüfstatus für den aktuellen Head `e12ce0189014400447b6bb632da0833f588ba22a` aktualisiert.
- README an den tatsächlichen Testmodus angepasst: keine echte Portalübergabe, keine Zwischenablage-Aktion und kein echter Druckauftrag.
- Dokumentiert, dass Etiketten derzeit nur per ACTION_SEND übernommen werden; die Dateiannahme ist noch keine Druckfunktion.
- Die technische Grenze des aktuellen Google Code Scanners ausdrücklich festgehalten: ein Barcode pro Scanvorgang; weitere Codes eines Etiketts müssen einzeln gescannt werden.
- Keine App-Logik oder Produktionsfunktion geändert.

## Änderung gegenüber v1.0.12

- CI #803 ist inzwischen vollständig erfolgreich abgeschlossen.
- Scanner-/OCR-Integration von PR #24 geprüft; keine direkte Übernahme wegen inkompatibler Quelltypen, Symbologie-Whitelist und stark divergenter Branch-Historie.
- Separaten Integrationsplan erstellt: `TRAKUNA-2.0-OCR-ETIKETTENSCANNER-INTEGRATIONSPLAN-v1.0.0.md`.
- Keine App-Logik geändert; der bestehende Google Play Services Scanner bleibt unverändert.

## Drucker-Integrationsprüfung

- Historischen Druckerprototyp geprüft: DNS-SD/mDNS-Discovery und IPP-Get-Printer-Attributes sind vorhanden.
- Kein echter IPP-Print-Job und kein nachgewiesener Bluetooth-SPP-Druckpfad im geprüften Prototyp.
- Ein-Drucker-Architektur und Sicherheits-/Abnahmekriterien dokumentiert: `TRAKUNA-2.0-DRUCKER-INTEGRATIONSPLAN-v1.0.0.md`.
- Keine Druckerimplementierung in diesem Versionsschritt.

## Verifizierter CI-Status

GitHub Actions Run [#800](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47362613146) für den aktuellen Head `e12ce0189014400447b6bb632da0833f588ba22a` ist erfolgreich abgeschlossen:
- Scanner- und Testbuild-Konfigurationsprüfung: SUCCESS
- Unit-Tests: SUCCESS
- Android Lint: SUCCESS
- Debug-APK-Build: SUCCESS
- APK-Paket-ID, Versionsname und versionCode geprüft: SUCCESS
- Berechtigungsprüfung: SUCCESS
- APK-Signaturprüfung: SUCCESS
- Artefaktbereitstellung: SUCCESS

Artefakt:
- Name: `TRAKUNA-2.0-TEST-v11-Android`
- Artifact ID: `15854797548`
- ZIP-SHA-256: `5b96a9c56ed56e759cad2b44bb338cc94bf846244659f80f5a3dde5a3f647525`
- Ablaufdatum: 2027-01-03

## Funktions- und Abnahmegrenzen

| Bereich | Status |
|---|---|
| Scanner-Whitelist und konservative Carrierregeln | Durch CI/Unit-Tests geprüft |
| GLS-Primary2D-Parser und Negativfälle | Durch Unit-Tests geprüft |
| Ein Barcode pro Scanvorgang | Implementiert |
| Mehrere Codes pro Etikett automatisch gruppieren | Nicht implementiert |
| OCR und räumliche Etikett-Gruppierung | Nicht implementiert |
| Echte Partnerportalöffnung / Nummernübergabe | Im Testbuild deaktiviert |
| Automatisches Ausfüllen von Partnerwebseiten | Nicht implementiert |
| PDF-/Bildannahme über ACTION_SEND | Implementiert |
| Echter Druckauftrag / Ein-Drucker-WLAN-/Bluetooth-Verbindung | Nicht implementiert |
| Physischer Android-Test mit Originaletiketten | Noch offen |
| Portal- und Drucker-Ende-zu-Ende-Test | Noch offen |
| Produktionsfreigabe | Nicht erteilt |

## Scanner-Integration

- Analyse von PR #24 abgeschlossen; keine direkte Übernahme wegen divergenter Branch-Historie und inkompatibler Symbologie-/OCR-Regeln.
- Integrationsplan: [TRAKUNA-2.0-OCR-ETIKETTENSCANNER-INTEGRATIONSPLAN-v1.0.0.md](TRAKUNA-2.0-OCR-ETIKETTENSCANNER-INTEGRATIONSPLAN-v1.0.0.md).
- Keine OCR- oder Kamera-Implementierung in v1.0.14; bestehender Google Play Services Scanner bleibt unverändert.

## Schutzregeln

- PR #36 bleibt Draft und ungemergt.
- `main` bleibt unverändert.
- Keine realen Portalaktionen, Buchungen oder Druckaufträge im Testbuild.
- Weitere Funktionsänderungen benötigen eigene Tests und eine neue Versionsregistrierung.
