# TRAKUNA 2.0 – Dateiversionsregister v1.0.5

- Datum: 2026-12-02
- Arbeitszweig: `trakuna-2.0-unified-2026-12-02`
- Vorgänger: v1.0.4 (unverändert)
- Maßgebliche GLS-Regelquelle: `docs/TRAKUNA-GLS-REGELWERK-v1.0.5.md`

## Änderungen

| Datei | Änderung |
|---|---|
| `app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt` | Z-Präfix-GLS-Autofallback entfernt; generischen GLS-/ShipIT-Textfallback entfernt; Primary2D Markerprüfung feldgebunden und am Feldende verankert. |
| `app/src/test/java/at/trakuna/app/CarrierAssignmentRulesTest.kt` | Isolierter Z-TrackID-Code darf ohne Primary2D-Kontext nicht mehr automatisch GLS zugeordnet werden. |
| `app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt` | Z-, nicht-Z-, rein alphabetische und numerische 8-Zeichenwerte, falsche GLS-Textpayloads, nicht abschließende Marker und ein nicht unterstütztes internationales Layout als Regressionstests ergänzt. |
| `docs/TRAKUNA-GLS-REGELWERK-v1.0.5.md` | Offizielle Feldsemantik und widersprüchliche ParcelNumber-Angaben der API präzisiert; automatische Erkennung bewusst auf belegte Primary2D-Layouts begrenzt. |
| `README.md` | v1.0.5 als allein maßgebliche GLS-Regelquelle festgelegt. |

## Fachliche Entscheidung

- TrackID bleibt 8-stellig alphanumerisch.
- Create-Parcels-Beispiele dokumentieren numerische 11-/12-stellige ParcelNumber/Primary1D-Werte.
- Die GLS-REST-Dokumentation unterscheidet sich bei ParcelNumber-Formaten zwischen Operationen; TRAKUNA leitet daraus keine universelle alphanumerische Trackingnummernregel ab.
- Isolierte 8-Zeichen-Codes, auch mit Z-Präfix, sind manuelle Kandidaten.
- Nur strukturierte, unterstützte Primary2D-Layouts führen zu automatischer GLS-Extraktion.
- Code-39-/EAN-128-Zusatzbarcode kann `TRACK_ID` oder `SHIPMENT_REFERENCE` enthalten; ohne unabhängigen Kontext keine automatische Zuordnung.

## Prüfstatus

- Code und Dokumentation committed.
- GitHub Actions muss die aktuellen Unit-Tests, Lint und APK-Build noch abschließen.
- Reale GLS-Etiketten in Österreich am Android-Gerät weiterhin nicht getestet/abgenommen.
- `main` unverändert; PR #36 bleibt Draft.
