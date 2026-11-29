# TRAKUNA 2.0

TRAKUNA ist bewusst auf genau einen Zweck reduziert: **Pakete suchen und an den zuständigen Paketdienst weiterleiten.**

## Ein Ablauf, zwei Suchziele

1. **Sendungsverfolgung** – öffnet die offizielle öffentliche Sendungssuche des ausgewählten Paketdienstes.
2. **Im Lager** – öffnet den Geschäftskunden-/Partnerbereich des ausgewählten Paketdienstes.

In beiden Fällen: Barcode scannen oder Sendungsnummer eingeben, Paketdienst auswählen, Suche weiterleiten. Die Sendungsnummer wird in die Zwischenablage kopiert, damit sie im Partnerportal eingefügt werden kann.

TRAKUNA führt selbst keine Sendungs-, Lager-, Abhol-, Retouren-, Druck- oder Versandverwaltung. Status, Aufträge und weitere Vorgänge bleiben vollständig beim jeweiligen Paketdienst.

## Sicherheitsregeln

- Paketdienst-Muster sind unverbindliche Hinweise, keine sichere Identität.
- 22-stellige Nummern werden nicht automatisch Post oder Hermes zugeordnet.
- Der Paketdienst muss vor dem Weiterleiten ausdrücklich ausgewählt werden.
- Es gibt keine automatische Buchung, Statusänderung oder Datenübertragung an Partnerdienste.
- `main` bleibt unverändert; Umsetzung und Tests erfolgen im Draft-PR #6.

Die aktive Android-Implementierung wird aus `.github/workflows/trakuna-2.0.yml` gebaut.
