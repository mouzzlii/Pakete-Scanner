# TRAKUNA – Dateiversionsregister v1.0.4

- Datum: 2026-12-02
- Arbeitszweig: `trakuna-2.0-unified-2026-12-02`
- Vorgänger: Dateiversionsregister v1.0.3 (unverändert)
- Zweck: Nachvollziehbare Ablösung veralteter GLS-Erkennungsannahmen durch aktuelle offizielle ShipIT-Feldsemantik.

## Änderungen

| Datei | Änderung |
|---|---|
| `docs/TRAKUNA-GLS-REGELWERK-v1.0.4.md` | Neues maßgebliches GLS-Regelwerk: TrackID, ParcelNumber, Primary1D, Primary2D, Secondary2D und optionale Referenzbarcodes getrennt; offizielle Layoutvarianten und verbotene Altannahmen dokumentiert. |
| `README.md` | Verweist ausdrücklich auf GLS-Regelwerk v1.0.4 als allein maßgebliche GLS-Regelquelle; ältere widersprechende GLS-Regeln sind damit übersteuert. |

## Zentrale fachliche Korrekturen

- TrackID ist eine achtstellige alphanumerische Kennung; ParcelNumber ist ein separater Identifikator.
- ParcelNumber nicht mehr als zwingend 11/12 numerische Stellen definieren; offizielle API dokumentiert 12 alphanumerische Zeichen.
- Primary2D-Layout ist abhängig von Ursprung, Ziel und Service; keine starre Tokenanzahl oder feste Position voraussetzen.
- TrackID aus dem vollständigen GLS-Primary2D-Kontext extrahieren; offizielle Beispiele belegen Marker-Suffixvarianten `AA`, `AAo`, `AAq`, `AAz`, `AAGE`.
- Secondary2D mit Empfänger-/Adressdaten nicht als Trackingkennung behandeln.
- Optionale Code-39-/EAN-128-Zusatzcodes können laut ShipIT-Handbuch je nach Konfiguration Referenznummer oder TrackID enthalten; nicht pauschal als nur Referenz und nicht pauschal als Tracking-ID werten.
- Historische Annahme „GLS beginnt mit Z“ ausdrücklich als nicht-offizielle Altregel markiert.

## Prüfstatus

- Dokumentation und README sind committed.
- Keine Änderung am App-Code in diesem Dokumentationsschritt.
- Keine neue CI-Abnahme behauptet.
- Vorhandene Parseränderung ist separat zu betrachten; Parserkonformität gegen das neue Regelwerk und echte GLS-Etiketten müssen noch geprüft werden.
- `main` unverändert; PR #36 bleibt Draft.
