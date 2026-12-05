# TRAKUNA 2.0 – Dateiversionsregister v1.0.6

- Datum: 2026-12-02
- Arbeitszweig: `trakuna-2.0-unified-2026-12-02`
- Vorgänger: v1.0.5 (unverändert)
- Maßgebliche GLS-Regelquelle: `docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md`

## Änderungen seit v1.0.5

| Datei | Änderung |
|---|---|
| `app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt` | Zusätzlich zum dokumentierten `AA`-Marker wird `CC` als eigenständiger, am Feldende stehender TrackID-Marker unterstützt. |
| `app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt` | Offizielle GLS-Primary2D-Beispiele für Schweiz (`TEST5678CC`) und Niederlande (`TEST0258CC`) als Regressionstests ergänzt. |
| `app/src/main/java/at/trakuna/app/CarrierAssignmentRules.kt` | Rückmeldung präzisiert: numerische GLS-Primary1D-Kandidaten müssen manuell bestätigt werden. |
| `docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md` | Offizielle `CC`-Variante, belegte CH-/NL-Layouts und genaue Markergrenzen dokumentiert. |
| `README.md` | Verweist auf v1.0.6 und führt die geprüften GLS-Beispielländer auf. |

## Prüfstatus

- Code und Regressionstests committed.
- Der aktuelle GitHub-Actions-Lauf muss noch abgeschlossen und ausgewertet werden.
- Reale GLS-Etiketten am Android-Gerät weiterhin nicht getestet/abgenommen.
- `main` unverändert; PR #36 bleibt Draft.
