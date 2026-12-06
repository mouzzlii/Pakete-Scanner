# TRAKUNA 2.0 – Dateiversionsregister v1.0.15

- Stand: 2026-12-06
- Basis: `trakuna-2.0-unified-2026-12-02`
- Feature-Branch: `trakuna-2.0-settings-customer-workflows`
- Pull Request: [#38 – Shop-Einstellungen und Kundenaufgaben](https://github.com/mouzzlii/Pakete-Scanner/pull/38)
- Testpaket-Basis: `at.trakuna.app.test`, versionName `2.0-test`, versionCode `11`
- Status: Draft; nicht gemergt; keine Produktionsfreigabe

## Ergänzte App-Oberfläche

- Startseite mit getrennten Einstiegen zu Kundenaufgaben, Paketverwaltung/Scanner und Einstellungen.
- Kundenaufgaben:
  - Frankiertes Kundenpaket annehmen.
  - Kundenretoure annehmen.
  - Paket zur Abholung erfassen und Ausgabe erst nach simuliertem Freigabeschritt dokumentieren.
  - Versandlabel aus einem Kunden-QR starten (derzeit manuelle Texteingabe, kein Kamera-QR-Scan).
  - Neuen Versand am Schalter mit Empfänger und Adresse erfassen.
  - Pakete vom Zusteller übernehmen und an Zusteller übergeben.
- Aufgaben werden lokal auf dem Gerät gespeichert; zulässige Statusübergänge werden durch `WorkflowStateMachine` geprüft.
- Shop-Einstellungen: Shopname, Mitarbeiter-/Gerätebezeichnung, lokale Ansichtsrolle, bevorzugter Paketdienst und Druckerbezeichnung.
- Paketdienstauswahl im aktuellen Stand: DPD, GLS, Hermes, UPS, DHL und FedEx. Österreichische Post ist ausgeschlossen.

## Domänenmodell und Regressionstests

- Rollen-/Berechtigungsmodell für Administrator und Mitarbeiter.
- Shop-Arbeitsbereich mit Partnerverbindungen und genau einem zugeordneten Drucker.
- Getrennte Workflows für Versand, Annahme, Kundenabholung, Retoure und Zustellerübergabe.
- Tests für unzulässige Statuswechsel, Rollenberechtigungen, inaktive Mitglieder und doppelte Partnerverbindungen ergänzt.

## CI / Build-Nachweis

- GitHub Actions Run [#818](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47586741647) für Head `a6cf50b26e8f4a547c27b37bb0e760c29e4fdd80`: **success**.
- Erfolgreiche Schritte: Scanner-/Testbuild-Konfiguration, Unit-Tests, Android Lint, APK-Build, APK-Prüfung und Artefaktbereitstellung.
- Aktuelles Artefakt: `TRAKUNA-2.0-TEST-v11-Android`, 9.331.644 Bytes; SHA-256 `08185a37fa381dba5a91a6c83b6ed42a81193ce278b3e9686cccb2e4bdcfc7ad`.
- Artefakt-ID: `15960104324`; verfügbar bis 2027-01-05 (GitHub-Ablaufdatum).
- Kein physischer Android-Gerätetest durchgeführt.

## Grenzen / nicht als fertig ausgeben

- Rollenumschaltung ist in dieser UI-Ausbaustufe nur eine lokale Ansichts-Vorschau; keine echte Anmeldung, Benutzerverwaltung oder serverseitige Autorisierung.
- Aufgaben und Einstellungen sind lokal; keine Synchronisierung zwischen Mitarbeitergeräten und keine zentrale Shop-Datenbank.
- Kundenidentität und Abholberechtigung werden nicht technisch geprüft; die Freigabe ist nur ein Testschritt.
- Keine echte Carrier-Buchung, kein Portalaufruf und keine automatische Übermittlung von QR-/Sendungsdaten.
- Druckername ist eine lokale Notiz; keine WLAN-/IPPS-Erkennung, Bluetooth-Kopplung oder echte Druckfunktion.
- Der Testmodus bleibt zwingend aktiv.

## Schutzregeln

- PR #38 bleibt Draft und ungemergt.
- PR #36 bleibt unverändert.
- `main` bleibt unverändert.
- Keine Produktionsaktion und keine kostenpflichtige CI-Auslösung.
