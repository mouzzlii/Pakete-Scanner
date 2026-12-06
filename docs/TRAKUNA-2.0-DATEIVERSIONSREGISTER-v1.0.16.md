# TRAKUNA 2.0 – Dateiversionsregister v1.0.16

- Stand: 2026-12-06
- Basis: `trakuna-2.0-unified-2026-12-02`
- Feature-Branch: `trakuna-2.0-settings-customer-workflows`
- Pull Request: [#38 – Shop-Einstellungen und Kundenaufgaben](https://github.com/mouzzlii/Pakete-Scanner/pull/38)
- Testpaket: `at.trakuna.app.test`, versionName `2.0-test`, versionCode `11`
- Aktueller PR-Head: `2258991f3a6b6e9ecef2cbcca46ef77f62c8ef36`
- Aktueller App-Code-Head: `d2a34d4814acc8b9318568a9c056d7c5efae8700`
- Status: Draft; nicht gemergt; keine Produktionsfreigabe

## Ergänzte App-Oberfläche

- Startseite mit getrennten Einstiegen zu Kundenaufgaben, Paketverwaltung/Scanner und Einstellungen.
- Kundenaufgaben: frankiertes Kundenpaket annehmen, Kundenretoure, Kundenabholung mit Testfreigabe, Kunden-QR-Versand, neuer Versand am Schalter, Zusteller-Annahme und Zusteller-Übergabe.
- Kunden-QR: Google-Play-Services-Code-Scanner im QR-Versandablauf. Nur eindeutig extrahierte Sendungsnummer und Carrier werden übernommen; QR-Rohdaten werden nicht als Aufgabe persistiert. Unbekannte oder mehrdeutige Payloads werden abgewiesen.
- Nach QR-Erkennung bleibt der erkannte Carrier für diese Aufgabe gesperrt. Manuelle Nummernänderung, Aufgabenwechsel und ein neuer/abgebrochener/ungültiger Scan setzen alte Erkennungsdaten zurück.
- Aufgaben werden lokal gespeichert; Statuswechsel laufen durch `WorkflowStateMachine`.
- Shop-Einstellungen: Shopname, Mitarbeiter-/Gerätebezeichnung, lokale Ansichtsrolle, bevorzugter Paketdienst und Druckerbezeichnung.
- Carrier-Auswahl: DPD, GLS, Hermes, UPS, DHL und FedEx. Österreichische Post ist aus UI und internem CarrierId-Modell entfernt.
- Bevorzugter Carrier wird für neue Aufgaben vorausgewählt; ungültige/fehlende Werte fallen auf DPD zurück.

## Domänenmodell und Regressionstests

- Rollen-/Berechtigungsmodell für Administrator und Mitarbeiter.
- Shop-Arbeitsbereich mit Partnerverbindungen und genau einem zugeordneten Drucker.
- Getrennte Workflows für Versand, Annahme, Kundenabholung, Retoure und Zustellerübergabe.
- Tests für unzulässige Statuswechsel, Rollenberechtigungen, inaktive Mitglieder und doppelte Partnerverbindungen.
- Carrier-Erkennung bleibt konservativ: Barcode-Länge allein ist kein Carrier-Beweis; mehrdeutige Formate bleiben manuell zu prüfen.

## CI / Build-Nachweise

Die drei erfolgreichen Läufe gehören zu unterschiedlichen PR-Heads. Die Run-Nummern, Commits und Artefakte sind ausdrücklich getrennt:

1. **Run #829** – [47597446422](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47597446422), App-Code-Head `d2a34d4814acc8b9318568a9c056d7c5efae8700`: success. Unit-Tests, Android Lint, APK-Build, APK-Prüfung und Artefaktbereitstellung erfolgreich. Artefakt-ID `15966155430`, ZIP 9.340.188 Bytes, ZIP-SHA-256 `dab72e9629a6ae3c91667b317f2c46c25296466f3bd315571808ea1b36e813b2`; APK 9.870.500 Bytes, SHA-256 `41d78a4e7aff4c78caf5640f37465697a8940d247d6cef8d80d0a5a293d7eedf`.

2. **Run #831** – [47598372531](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598372531), PR-Head `4fa1ac1f35cfa5fe3312e20388f049573c286e08`: success. Dieser Lauf baut denselben App-Code-Stand nach einer nachfolgenden Register-/Dokumentationsänderung. Artefakt-ID `15965239230`, ZIP 9.340.189 Bytes, ZIP-SHA-256 `ed135d70d94ce0cdeae164590b0116e836abdfe3f7049e0f9046335c685bb197`; APK 9.870.500 Bytes, SHA-256 `4fa014adaf900a8c5773d1932e39c97dded32179bf8c841a1a911099c6bedf91`.

3. **Run #832** – [47598719380](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598719380), aktueller PR-Head `2258991f3a6b6e9ecef2cbcca46ef77f62c8ef36`: **success**. Alle Schritte einschließlich Unit-Tests, Android Lint, APK-Build, APK-Prüfung und Artefaktbereitstellung erfolgreich. Artefakt-ID `15965843752`, ZIP 9.340.185 Bytes, ZIP-SHA-256 `7c9792fc35797e90286f437ed2c63ab15a93894776ff807633e4c0cf7275df44`; enthaltene APK 9.870.500 Bytes, SHA-256 `d743151026eefd053832307258ea646a4c808551ccd573420228e4ee0d5656ca`.

- Das APK aus Run #832 wurde heruntergeladen, als Android-Paket erkannt und die ZIP-Integrität lokal geprüft.
- Kein physischer Android-Gerätetest durchgeführt.

## Grenzen / nicht als fertig ausgeben

- Rollenumschaltung ist nur eine lokale Ansichts-Vorschau; keine echte Anmeldung, Benutzerverwaltung oder serverseitige Autorisierung.
- Aufgaben und Einstellungen sind lokal; keine Synchronisierung zwischen Mitarbeitergeräten und keine zentrale Shop-Datenbank.
- Kundenidentität und Abholberechtigung werden nicht technisch geprüft; die Freigabe ist nur ein Testschritt.
- Keine echte Carrier-Buchung, kein Portalaufruf und keine automatische Übermittlung von QR-/Sendungsdaten.
- Druckername ist eine lokale Notiz; keine WLAN-/IPPS-Erkennung, Bluetooth-Kopplung oder echte Druckfunktion.
- Testmodus bleibt zwingend aktiv.

## Nächster sicher abgegrenzter Integrationsschritt

Issue [#40 – GLS-Matrix und Ein-Drucker-Integration sicher in V2 portieren](https://github.com/mouzzlii/Pakete-Scanner/issues/40) verfolgt die gezielte Übernahme von GLS-/DPD-Regressionen sowie read-only DNS-SD/mDNS- und IPP-/IPPS-Erkennung.

- Ältere PRs #18/#19/#20/#29 sind Vergleichsquellen, keine direkt zu mergenden V2-Änderungen.
- Insbesondere wird kein alter `MainActivity`-Stand und kein `Print-Job`-Sender übernommen.
- Der alte Druckerzweig enthält einen tatsächlichen IPP-Print-Job-Aufruf. Für den verpflichtenden Testmodus werden zunächst ausschließlich sichere lokale Erkennung, Endpoint-Validierung und read-only Fähigkeitsabfragen portiert.
- Genau ein Shopdruckerprofil; Originaletiketten-Seitenformat und Geometrie bleiben erhalten. Keine pauschale Skalierung auf 100 × 150 mm.
- Bluetooth-Kopplung allein wird nicht als Druckfähigkeit ausgegeben. SPP/BLE und Herstellerprotokolle benötigen eine separate, modellbezogene Prüfung.

## Schutzregeln

- PR #38 bleibt Draft und ungemergt.
- PR #36 bleibt unverändert.
- `main` bleibt unverändert.
- Keine Produktionsaktion und keine kostenpflichtige CI-Auslösung.
