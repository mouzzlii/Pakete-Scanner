# TRAKUNA 3.0 – Testcheckliste für die Debug-APK

Stand: 06.12.2026

## Testdatei

- App: TRAKUNA 3.0 TEST ONLY
- Paketkennung: `at.trakuna.app.test`
- Version: `3.0.1-test`, Buildnummer `42`
- Mindestversion: Android 8.0 / API 26
- Testmodus: fest aktiv; keine echten Buchungen, Carrier-Portalaktionen oder Druckaufträge

Die APK ist ein Debug-Testbuild. Sie ist nicht produktionsreif und ersetzt keine autorisierten Paketdienstsysteme.

## 1. Installation und Rollenansichten

1. APK auf ein eigenes Android-Testgerät laden und die Installation bestätigen, falls Android die Installation aus dieser Quelle ausdrücklich freigeben lässt.
2. TRAKUNA öffnen und prüfen, ob die Mitarbeiteransicht mit Aufgaben, Erfassen und Pakete erscheint.
3. Im Kopfbereich auf Administratoransicht wechseln. Jetzt muss zusätzlich der Bereich Einstellungen erscheinen.
4. Zur Mitarbeiteransicht zurückwechseln. Die Einstellungen müssen wieder aus der Navigation verschwinden.
5. In der Administratoransicht Shopname und Gerätebezeichnung setzen und speichern.
6. App vollständig schließen und erneut starten. Prüfen, ob Einstellungen und die gewählte Ansicht erhalten bleiben.

Die Rollenumschaltung ist ausschließlich eine lokale Testansicht und keine Anmeldung. Jeder Gerätebenutzer kann sie umstellen; sie darf nicht als Sicherheitsgrenze verwendet werden.

Keine echten Kundendaten, Adressen oder aktiven Sendungsnummern verwenden.

## 2. Offizielle Paketdienst-Portale

1. Im Aufgabenbereich die vier Portal-Schaltflächen DPD Business, GLS YourGLS, Hermes und UPS Business öffnen.
2. Prüfen, ob jeweils der externe Browser mit der offiziellen Carrier-Domain geöffnet wird.
3. Keine Zugangsdaten in TRAKUNA eingeben oder speichern.
4. Keine Sendungsnummer aus TRAKUNA wird automatisch an diese Webseiten übermittelt.
5. Ohne bewusste manuelle Aktion im Browser darf keine Buchung oder Statusänderung erfolgen.


## 3. Aufgaben und lokale Paketabläufe

Mit selbst erfundenen Testnummern arbeiten, die dem allgemeinen Eingabeformat entsprechen. Jede Sendungsnummer nur einmal als offene Aufgabe verwenden.

| Test | Aktion | Erwartetes Ergebnis |
|---|---|---|
| A | Kundenpaket annehmen | Paketdienst ausdrücklich auswählen; lokaler Vorgang erscheint in der Paketliste |
| B | Kundenretoure | Lokaler Retourenvorgang wird gespeichert |
| C | Neuer Versand | Lokaler Vorgang wird gespeichert; es wird kein Carrier-Auftrag ausgelöst |
| D | Zustellerannahme | Lokaler Eingangsvorgang wird gespeichert |
| E | Kundenabholung ohne passende Zustellerannahme | Wird abgelehnt; kein neuer Vorgang entsteht |
| F | Zuerst Zustellerannahme speichern, danach Kundenabholung mit gleicher Nummer | Bestehender Eingangsvorgang wird lokal abgeschlossen; Historie nennt Kundenabholung |
| G | Zustellerübergabe ohne passende offene Ausgangssendung | Wird abgelehnt; kein neuer Vorgang entsteht |
| H | Kundenannahme oder Retoure anlegen, danach Zustellerübergabe mit gleicher Nummer | Bestehender Vorgang wird lokal abgeschlossen; Historie nennt Zustellerübergabe |
| I | Kunden-QR scannen oder QR-Trackingwert erfassen | Es erfolgt nur die Suche im lokalen Bestand; kein neuer Paketdatensatz entsteht |
| J | Eine bereits offene Sendungsnummer ein zweites Mal speichern | Doppelte offene Sendung wird abgelehnt |

## 4. Scan und Carrier-Hinweise

- QR-Code: nur explizite Tracking-Felder bzw. ein kompakter Trackingwert werden übernommen.
- Unbekannte oder mehrdeutige QR-Inhalte müssen abgelehnt werden.
- Ein fremdes URI-Schema wie `ftp:` darf nicht als Tracking-URL ausgewertet werden.
- GLS-Beispiel `8721335813708`: nur ein exakter CODE_128-Treffer darf einen bestätigungspflichtigen GLS-Hinweis erzeugen.
- UPS-Format `1Z`: nur ein bestätigungspflichtiger Hinweis, kein automatischer Beweis.
- DPD und Hermes bleiben manuelle Auswahl.
- Eine beliebige 13-stellige Nummer darf nicht automatisch als GLS erkannt werden.
- Scannerfehler müssen weiterhin manuelle Eingabe erlauben.
- Österreichisches GLS-ShipIT-Primary2D-Testmuster: nur das vollständige siebenfeldrige AAT-Layout mit gültigem TrackID-Feld darf einen GLS-Hinweis erzeugen; QR, Data Matrix, PDF417 und Aztec nur mit passendem AIM-Präfix (falls vorhanden: `]Q`, `]d`, `]L`, `]z`).
- Fehlendes/falsches AIM-Präfix, falscher Symbologie-Typ, ausländischer Ländermarker, unvollständige oder zusätzliche Felder müssen fail-closed bleiben.
- Der erkannte TrackID-/GLS-Wert bleibt ausdrücklich bestätigungspflichtig. Es darf keine Buchung, Portalaktion, Statusänderung oder Druckaktion ausgelöst werden.

Die genannten Testwerte sind keine Carrier-Buchung und dürfen nicht als produktive Testsendungen bei Paketdiensten verwendet werden.

## 5. Verschlüsselte Speicherung und Backup

1. Testpaket speichern, App schließen und neu starten. Prüfen, ob der Vorgang erhalten bleibt.
2. In Einstellungen eine verschlüsselte Sicherung erstellen.
3. Eine eigene Passphrase mit mindestens 12 Zeichen vergeben und die Wiederholung bestätigen.
4. Sicherungsdatei mit Endung `.trakuna` exportieren.
5. Nicht die Passphrase neben der Sicherungsdatei ablegen.
6. Import mit falscher Passphrase versuchen. Die Sicherung muss abgelehnt werden; der aktuelle Bestand darf unverändert bleiben.
7. Import mit korrekter Passphrase prüfen. Vor dem Ersetzen des Paketbestands muss eine ausdrückliche Bestätigung erscheinen.
8. Erst nach bewusster Bestätigung wiederherstellen und prüfen, ob Pakete und Einstellungen wieder vorhanden sind.
9. Eine Kopie der Sicherungsdatei verändern und erneut importieren. Die Integritätsprüfung muss die Datei ablehnen.

Wichtig: Ohne Passphrase ist eine verschlüsselte Sicherung nicht wiederherstellbar. Die App speichert diese Passphrase nicht.

## 6. Paketliste, Historie und Archiv

- Paketliste nach Sendungsnummer und Aufgabe durchsuchen.
- Ereignishistorie öffnen und Zeitstempel sowie Aktion prüfen.
- Offene Vorgänge dürfen nicht direkt endgültig gelöscht werden.
- Abgeschlossene oder abgebrochene Vorgänge müssen zuerst archiviert werden.
- Archivierte Vorgänge können wiederhergestellt werden.
- Beim endgültigen Löschen eines archivierten Vorgangs muss eine zusätzliche Bestätigungsabfrage erscheinen.
- Abbrechen in dieser Abfrage darf den Paketbestand nicht verändern.
- Erst die ausdrückliche Bestätigung darf den archivierten Vorgang endgültig entfernen.
- Endgültiges Löschen ist nur für archivierte, abgeschlossene Vorgänge möglich.

## 7. Bewusste Grenzen dieses Testbuilds

- Keine echte Anmeldung oder sichere Administrator-/Mitarbeiter-Zugriffskontrolle.
- Rollenwahl ist eine lokale Ansichtsoption.
- Keine Cloud- oder Mehrgeräte-Synchronisierung.
- Keine DPD-/GLS-/Hermes-/UPS-API oder Portalautomation.
- Kein echtes WLAN-/Bluetooth-Pairing und kein Druckjob.
- Keine Veränderung bestehender Carrier-Handgeräte oder Drucker.
- Keine externe Carrier-Bestätigung oder Buchung.

## 8. Rückmeldung

Bei einem Fehler notieren:

- Android-Version und Gerätemodell;
- genaue Aufgabe und Reihenfolge der Schritte;
- erwartetes und tatsächliches Ergebnis;
- sichtbare Fehlermeldung;
- ob der Fehler reproduzierbar ist.

Keine vollständigen Kundendaten, Zugangsdaten, Tokens oder echten Etiketten mit persönlichen Daten weitergeben.
