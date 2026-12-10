# TRAKUNA Partner-Handover und Systembestätigung

## Verhalten der Beta 3.3.0-beta.5

- Ausgewählte Sendungen werden als Warteschlange im verschlüsselten lokalen Vault gespeichert.
- Die Warteschlange bleibt beim Wechsel in eine Partner-App und nach einem Prozessneustart erhalten.
- Pro Paketdienst kann das offizielle Portal geöffnet werden.
- Ein Mitarbeiter kopiert jeweils bewusst die nächste Sendungsnummer. TRAKUNA schreibt nicht unbemerkt in die Zwischenablage und kann fremde App-Eingabefelder nicht direkt befüllen.
- Nach dem Kopieren erhält der Eintrag den Status WAITING_FOR_PARTNER_CONFIRMATION. Lokal ist nur der monotone Übergang READY_TO_COPY → WAITING_FOR_PARTNER_CONFIRMATION erlaubt; wartende Einträge können nicht zurückgesetzt oder umdatiert werden. Neue Einträge starten immer in READY_TO_COPY.
- Solange ein Eintrag in der Warteschlange liegt, kann die Sendung nicht bearbeitet oder entfernt werden. Die Warteschlange selbst ist append-only: Einträge dürfen lokal weder gelöscht noch umsortiert werden.
- Es gibt bewusst keine manuelle Schaltfläche „Erledigt“.

## Verbindliche Bestätigungsregel

Kopieren, Einfügen, Portalöffnung, Klick auf „Absenden“ oder ein Druckdialog sind keine Partnerbestätigung. Eine Sendung darf erst abgeschlossen und archiviert werden, wenn eine verifizierte Rückmeldung des zuständigen Partners mit eindeutiger Auftrags-/Sendungsreferenz vorliegt und TRAKUNA diese dauerhaft gespeichert hat.

## Noch nicht implementiert

Die sechs Partner liefern derzeit keine in dieser Beta integrierte, verifizierte Rückmeldung. Die Warteschlange hält Sendungen daher offen. Für den Abschluss sind je Anbieter eine offiziell freigegebene API, ein signierter Webhook oder ein anderer nachweisbarer Rückkanal und dessen technische/vertragliche Freigabe erforderlich. Es wird keine Portal-Scraping- oder Login-Automation verwendet.


## Vault-Format und Downgrade

Die Warteschlange erweitert das verschlüsselte Vault-Format auf Schema-Version 2. Beta 3.3.0-beta.5 kann vorhandene Schema-1-Bestände lesen und schreibt bei der ersten Änderung Schema 2. Nach dem Speichern der Warteschlange darf nicht auf Beta 3.3.0-beta.3 oder älter zurückgestuft werden; diese Versionen kennen Schema 2 nicht.
