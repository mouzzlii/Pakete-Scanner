# TRAKUNA Partner-Handover und Systembestätigung

## Verhalten der Beta 3.3.0-beta.7

- Ausgewählte Sendungen werden als Warteschlange im verschlüsselten lokalen Vault gespeichert.
- Die Warteschlange bleibt beim Wechsel in eine Partner-App und nach einem Prozessneustart erhalten.
- Das offizielle Portal wird pro Paketdienst und App-Sitzung beim ersten Übergabeschritt geöffnet. Weitere Nummern werden nur kopiert; ein erneutes Öffnen ist bei Bedarf ausdrücklich möglich.
- Ein Mitarbeiter kopiert jeweils bewusst die nächste Sendungsnummer. TRAKUNA schreibt nicht unbemerkt in die Zwischenablage und kann fremde App-Eingabefelder nicht direkt befüllen.
- Nach dem Kopieren erhält der Eintrag den Status WAITING_FOR_PARTNER_CONFIRMATION. Lokal ist nur der monotone Übergang READY_TO_COPY → WAITING_FOR_PARTNER_CONFIRMATION erlaubt; wartende Einträge können nicht zurückgesetzt oder umdatiert werden. Neue Einträge starten immer in READY_TO_COPY.
- Solange ein Eintrag in der Warteschlange liegt, kann die Sendung nicht bearbeitet oder entfernt werden. Die Warteschlange selbst ist append-only: Einträge dürfen lokal weder gelöscht noch umsortiert werden.
- Es gibt bewusst keine manuelle Schaltfläche „Erledigt“.

## Verbindliche Bestätigungsregel

Kopieren, Einfügen, Portalöffnung, Klick auf „Absenden“ oder ein Druckdialog sind keine Partnerbestätigung. Eine Sendung darf erst abgeschlossen und archiviert werden, wenn eine verifizierte Rückmeldung des zuständigen Partners mit eindeutiger Auftrags-/Sendungsreferenz vorliegt und TRAKUNA diese dauerhaft gespeichert hat.

## Noch nicht implementiert

Die sechs Partner liefern derzeit keine in dieser Beta integrierte, verifizierte Rückmeldung. Die Warteschlange hält Sendungen daher offen. Für den Abschluss sind je Anbieter eine offiziell freigegebene API, ein signierter Webhook oder ein anderer nachweisbarer Rückkanal und dessen technische/vertragliche Freigabe erforderlich. Es wird keine Portal-Scraping- oder Login-Automation verwendet.


## Vault-Format und Downgrade

Der erweiterte Etikettenbestand schreibt Schema-Version 4 (liest Schema 1–3 weiterhin). Frühere Versionen dürfen nach dem Schreiben von Schema 4 nicht mehr verwendet werden: sie kennen die verbindlichen PDF-Fingerabdrücke und Seitenidentitäten nicht. Alte Archivzuordnungen bleiben sichtbar, benötigen aber eine erneute ausdrückliche Zuordnung mit Vorschauprüfung vor dem Druck.

## Schnellere Bedienung (Beta 3.3.0-beta.7)

- Die Sammelliste unterstützt eine filterbewusste Auswahl sichtbarer Sendungen und eine Ein-Klick-Auswahl je Paketdienst.
- Bereits in der Partnerwarteschlange befindliche Sendungen können nicht erneut ausgewählt werden.
- Nach erfolgreicher Übergabe wird die Auswahl geleert.
- Die erste Nummer öffnet das Anbieterportal; weitere Nummern werden kopiert, ohne das Portal erneut zu öffnen. Der Mitarbeiter kann in derselben Portalsitzung bleiben.


## Original-Etikettenarchiv (Beta 3.3.0-beta.7)

- Original-PDFs werden separat archiviert; ein neuer Import löscht keine früheren Etiketten.
- Metadaten und Seitenzuordnungen liegen im verschlüsselten Vault (Schema 3).
- Vor dem Druck muss jede Seite manuell einer Sendung zugeordnet werden; Seitenzahl und Listenreihenfolge erzeugen keine automatische Zuordnung.
- Nur Sendungen desselben Paketdienstes können in einem PDF gruppiert werden. Unvollständige Zuordnungen sperren den Druck.
- Das Original-PDF wird unverändert übergeben. Die Zuordnung ist kein Druck- oder Partnerbestätigungsnachweis.

## Geprüfter Originaldruck (Schema 4)

- Die Zuordnung läuft direkt im Archiv, unabhängig von der Übergabeauswahl. Auch bereits kopierte/wartende Sendungen sind auswählbar, ohne sie erneut in die Partnerwarteschlange aufzunehmen oder ihren Status zu ändern.
- Jede PDF-Seite muss in der lokalen Vorschau mit Paketdienst und Sendungsnummer abgeglichen und bestätigt werden. Neue Zuordnungen speichern die bestätigten Identitäten einschließlich Code und Carrier im verschlüsselten Vault. Änderungen, fehlende Pakete oder unvollständige alte Zuordnungen sperren den Wiederholungsdruck, bis eine korrekte Zuordnung geprüft wurde.
- SHA-256 bindet die unveränderten PDF-Bytes an die Archivmetadaten. Layout und Schreibvorgang prüfen vor Übergabe den Fingerabdruck; eine geänderte Datei kann nicht unter der alten Zuordnung gedruckt werden. Der Fingerabdruck belegt die lokalen Bytes, nicht die Herkunft beim Hersteller. Originale bleiben lokal. Kein Druckdialog oder manueller Abgleich ersetzt eine echte Partnerbestätigung.

- Der Android-Druckadapter akzeptiert nur eine ausdrückliche Auswahl aller Seiten. Teilseiten werden vor dem Schreiben abgewiesen, statt versehentlich das vollständige Original zu drucken. Für einzelne Etiketten separat ein Original-PDF aus dem Herstellerportal beziehen.
