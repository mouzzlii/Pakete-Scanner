# TRAKUNA 2.0 – Dateiversionsregister v1.0.15

- Stand: 2026-12-06
- Basis: `trakuna-2.0-unified-2026-12-02`
- Feature-Branch: `trakuna-2.0-settings-customer-workflows`
- Pull Request: [#38 – Shop-Einstellungen und Kundenaufgaben](https://github.com/mouzzlii/Pakete-Scanner/pull/38)
- Testpaket-Basis: `at.trakuna.app.test`, versionName `2.0-test`, versionCode `11`
- Geprüfter App-Code-Head: `a24c0cb50aea8b27524439a82c4d41c70c20d6be`
- Status: Draft; nicht gemergt; keine Produktionsfreigabe

## Ergänzte App-Oberfläche

- Startseite mit getrennten Einstiegen zu Kundenaufgaben, Paketverwaltung/Scanner und Einstellungen.
- Kundenaufgaben:
  - Frankiertes Kundenpaket annehmen.
  - Kundenretoure annehmen.
  - Paket zur Abholung erfassen und Ausgabe erst nach simuliertem Freigabeschritt dokumentieren.
  - Kunden-QR im Kunden-Versandablauf mit dem Google-Play-Services-Code-Scanner scannen.
  - Neuen Versand am Schalter mit Empfänger und Adresse erfassen.
  - Pakete vom Zusteller übernehmen und an Zusteller übergeben.
- Beim Kunden-QR-Scan werden nur eindeutig erkannte Paketdienst-Sendungsnummern und der zugehörige Carrier übernommen. Die QR-Rohdaten werden nicht als Aufgabe persistiert; mehrdeutige und unbekannte QR-Payloads werden abgewiesen. Manuelle Eingabe bleibt möglich.
- Aufgaben werden lokal auf dem Gerät gespeichert; zulässige Statusübergänge werden durch `WorkflowStateMachine` geprüft.
- Shop-Einstellungen: Shopname, Mitarbeiter-/Gerätebezeichnung, lokale Ansichtsrolle, bevorzugter Paketdienst und Druckerbezeichnung.
- Paketdienstauswahl im aktuellen Stand: DPD, GLS, Hermes, UPS, DHL und FedEx. Österreichische Post ist aus der UI und dem internen CarrierId-Modell entfernt.
- Der gespeicherte bevorzugte Paketdienst wird beim Anlegen neuer Kundenaufgaben als vorausgewählter Dienst übernommen; ungültige/fehlende Werte fallen auf DPD zurück.

## Domänenmodell und Regressionstests

- Rollen-/Berechtigungsmodell für Administrator und Mitarbeiter.
- Shop-Arbeitsbereich mit Partnerverbindungen und genau einem zugeordneten Drucker.
- Getrennte Workflows für Versand, Annahme, Kundenabholung, Retoure und Zustellerübergabe.
- Tests für unzulässige Statuswechsel, Rollenberechtigungen, inaktive Mitglieder und doppelte Partnerverbindungen ergänzt.
- Die Carrier-Code-Regeln behandeln die unterstützten Paketdienste weiter konservativ; generische numerische Längenmuster sind kein automatischer Beweis für einen Carrier.

## CI / Build-Nachweis

- GitHub Actions Run [#827](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47597045421) für App-Code-Head `a24c0cb50aea8b27524439a82c4d41c70c20d6be`: **success**.
- Erfolgreiche Schritte: Scanner-/Testbuild-Konfiguration, Unit-Tests, Android Lint, APK-Build, APK-Prüfung und Artefaktbereitstellung.
- Code-Head-Artefakt: `TRAKUNA-2.0-TEST-v11-Android`, Artefakt-ID `15965850299`, 9.338.688 Bytes; ZIP-SHA-256 `969617d62e35431e4d9085193efbb6e509e57279627c4a1bd35dae77595b2e13`.
- Artefakt verfügbar bis 2027-01-05 (GitHub-Ablaufdatum).
- Enthaltene APK: `app-debug.apk`, 9.870.500 Bytes; SHA-256 `ec5fa4022635d3b8e1e93e8c109a8732e0c5a668d2b9f18618eb59e180cf4fd1`.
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
