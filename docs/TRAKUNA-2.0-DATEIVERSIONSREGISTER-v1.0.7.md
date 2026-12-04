# TRAKUNA 2.0 – Dateiversionsregister v1.0.7

- Datum: 2026-12-02
- Arbeitszweig: trakuna-2.0-unified-2026-12-02
- Vorgänger: v1.0.6 (unverändert)
- Maßgebliche GLS-Regelquelle: docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md
- Android-Testpaket: at.trakuna.app.test
- versionName: 2.0-test
- versionCode: 8
- CI-Artefakt: TRAKUNA-2.0-TEST-v8-Android

## Änderungen

| Datei | Änderung |
|---|---|
| CarrierCodeMatcher.kt | Z-Präfix-Automatik und generischer GLS-Textfallback entfernt; Primary2D-TrackID am Feldende verankert; Marker AA inklusive belegter Suffixvarianten und eigenständiger Marker CC unterstützt. |
| CarrierAssignmentRules.kt | Manuelle Bestätigung für numerische GLS-Primary1D-Kandidaten eindeutiger formuliert. |
| CarrierAssignmentRulesTest.kt | Carrier-Konflikt testet nun einen echten strukturierten GLS-Primary2D-Payload statt eines isolierten Z-Codes. |
| CarrierCodeMatcherTest.kt | Offizielle DE-/AT-/CH-/NL-Primary2D-Beispiele; Negativtests für Z-/Nicht-Z-Einzelcodes, generische GLS-Texte, fehlerhafte Marker und noch nicht unterstützte Speziallayouts. |
| TRAKUNA-GLS-REGELWERK-v1.0.6.md | Offizielle CC-Markerbeispiele aus CH/NL, uneinheitliche ParcelNumber-Feldangaben und eng begrenzte automatische Parsergrammatik dokumentiert. |
| README.md | Regelwerksreferenz, GLS-Grenzen, Testländer und Testbuild-Informationen aktualisiert. |
| app/build.gradle.kts | Testversion auf versionCode 8 erhöht. |
| .github/workflows/trakuna-2.0.yml | APK-Prüfung und Artefaktname auf v8 umgestellt. |

## Fachliche Leitentscheidung

- Kein isolierter Z-Code und kein beliebiger achtstelliger Code wird automatisch GLS.
- Automatische GLS-Zuweisung erfolgt nur aus einer unterstützten, strukturell validen Primary2D-Nutzlast mit eindeutigem TrackID-Feld.
- AA und CC werden nur in den belegten Varianten akzeptiert; unbekannte Marker/Layouts werden nicht erraten.
- Numerische Primary1D-Werte bleiben manuell, wenn sie sich mit anderen Anbietern überschneiden.
- Optionale EAN-128-/Code-39-Zusatzcodes können laut GLS API TrackID oder ShipmentReference enthalten; ohne unabhängige Zuordnung erfolgt kein automatischer Treffer.

## Prüfstatus

- Quellcode, Tests, Regelwerk, Build-Konfiguration und CI-Prüfung committed.
- CI-Lauf für aktuellen Head noch auszuwerten.
- Reale GLS-Etiketten am Android-Gerät nicht getestet/abgenommen.
- main unverändert; PR #36 bleibt Draft.
