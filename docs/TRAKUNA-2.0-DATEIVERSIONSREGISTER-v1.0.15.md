# TRAKUNA 2.0 – Dateiversionsregister v1.0.16

- Stand: 2026-12-06
- Aktualisierung: Nachfolgender PR-#38-Head und CI-Lauf
- Basis: `trakuna-2.0-unified-2026-12-02`
- Feature-Branch: `trakuna-2.0-settings-customer-workflows`
- Pull Request: [#38 – Shop-Einstellungen und Kundenaufgaben](https://github.com/mouzzlii/Pakete-Scanner/pull/38)
- Testpaket-Basis: `at.trakuna.app.test`, versionName `2.0-test`, versionCode `11`
- Geprüfter App-Code-Head: `4fa1ac1f35cfa5fe3312e20388f049573c286e08`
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
- Nach erfolgreicher QR-Erkennung ist der erkannte Paketdienst für diese Aufgabe gesperrt. Manuelle Änderung der Sendungsnummer oder Wechsel des Aufgabentyps setzt die Erkennung zurück; ein abgebrochener/ungültiger Folgescan übernimmt keine alte Sendungsnummer.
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

- GitHub Actions Run [#829](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598372531) für App-Code-Head `4fa1ac1f35cfa5fe3312e20388f049573c286e08`: **success**.
- Erfolgreiche Schritte: Scanner-/Testbuild-Konfiguration, Unit-Tests, Android Lint, APK-Build, APK-Prüfung und Artefaktbereitstellung.
- Artefakt: `TRAKUNA-2.0-TEST-v11-Android`, Artefakt-ID `15966155430`, 9.340.188 Bytes; ZIP-SHA-256 `dab72e9629a6ae3c91667b317f2c46c25296466f3bd315571808ea1b36e813b2`.
- Artefakt verfügbar bis 2027-01-05 (GitHub-Ablaufdatum).
- Enthaltene APK: `app-debug.apk`, 9.870.500 Bytes; SHA-256 `41d78a4e7aff4c78caf5640f37465697a8940d247d6cef8d80d0a5a293d7eedf`.
- Das heruntergeladene APK wurde lokal als Android-Paket erkannt und der ZIP-Inhaltstest war fehlerfrei.
- Kein physischer Android-Gerätetest durchgeführt.

## Aktualisierung nach v1.0.15

- PR #38 wurde nach dem ursprünglichen Run #829 weiter geändert. Der jetzt dokumentierte Head ist `4fa1ac1f35cfa5fe3312e20388f049573c286e08`.
- GitHub Actions Run [#47598372531](https://github.com/mouzzlii/Pakete-Scanner/actions/runs/47598372531) ist für genau diesen Head erfolgreich abgeschlossen (Build, Unit-Tests, Lint, APK-Prüfung und Artefaktbereitstellung).
- Der ältere Run #829 ist nur noch ein historischer Nachweis für den vorherigen Commit `d2a34d4814acc8b9318568a9c056d7c5efae8700`.
- GLS-Matrix-PR #18, Alpha-PR #20 und IPP-/Drucker-PR #29 basieren auf älteren Integrationszweigen und sind nicht Bestandteil dieses PR-#38-Heads. Sie wurden noch nicht in diese App-Version übernommen.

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
