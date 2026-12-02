# TRAKUNA – GLS-Neustart

Stand: 2026-12-02

## Status: vollständig deaktiviert bis zur neuen Spezifikation

Die bisherige GLS-Erkennung wurde aus dem aktiven Erkennungs- und Zuordnungspfad entfernt. Alle alten GLS-Regeln, Regex-Formate, Primary2D-Parser und manuellen Kandidaten gelten als verworfen und dürfen nicht als Grundlage für eine neue Implementierung verwendet werden.

- GLS wird in TRAKUNA 2.0 derzeit nicht als auswählbarer Paketdienst angeboten.
- GLS-Barcodewerte werden nicht automatisch erkannt, nicht als GLS-Kandidat vorgeschlagen und können nicht manuell als GLS gespeichert werden.
- Es wird keine GLS-Sendungsnummer aus alten Testmustern, Präfixen, Längen oder Teilstrings abgeleitet.
- Andere Paketdienste und ihre bestehenden Regeln bleiben unverändert.
- Die frühere Dokumentation bleibt nur als historisches Audit-Artefakt erhalten und ist ausdrücklich nicht normativ.

## Neustart-Voraussetzungen

Eine neue GLS-Implementierung beginnt ohne Übernahme alter Parserannahmen. Erforderlich sind:
1. Verifizierte GLS-Unterlagen für Österreich und die tatsächlich verwendeten Versandprodukte.
2. Mindestens ein vollständiges, lesbares GLS-Etikett als Testreferenz mit getrennt dokumentierten 1D-/2D-Symbologien und Rohpayloads.
3. Bestätigung, welches Feld die echte Sendungsnummer für das Geschäftskundenportal enthält.
4. Eine neue, eigenständige Testsuite mit Positiv-, Negativ-, Mehrfachbarcode- und Kollisionsfällen.
5. Nachweis durch Unit-Tests, CI und reale Android-Scans, bevor GLS wieder freigeschaltet wird.

## Abnahmeprinzip

Bei fehlender oder widersprüchlicher Evidenz bleibt der Code unzugeordnet. Die GLS-Funktion wird erst nach erfolgreicher technischer und praktischer Abnahme wieder aktiviert.
