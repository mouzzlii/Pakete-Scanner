# TRAKUNA 2.0 – Dateiversionsregister v1.0.8

- Datum: 2026-12-02
- Arbeitszweig: trakuna-2.0-unified-2026-12-02
- Vorgänger: v1.0.7 (unverändert)
- GLS-Regelwerk: docs/TRAKUNA-GLS-REGELWERK-v1.0.6.md
- Allgemeines Scanner-/Carrier-Regelwerk: docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.4.md
- Android-Testpaket: at.trakuna.app.test / 2.0-test
- versionCode: 9
- CI-Artefakt: TRAKUNA-2.0-TEST-v9-Android

## Änderungen seit v1.0.7

| Datei | Änderung |
|---|---|
| app/src/main/java/at/trakuna/app/MainActivity.kt | Kamera scannt nur Code 128, Code 39, QR, Data Matrix, PDF417 und Aztec. Retail-/allgemeine Codes werden nicht mehr angefordert. Ursprüngliche Scanner-Symbologie bleibt bis zur manuellen Partnerbestätigung erhalten. Kandidaten werden im Partnerauswahlfeld sichtbar markiert. |
| app/src/main/java/at/trakuna/app/CarrierAssignmentRules.kt | Code 93, Codabar und ITF als Paketquellen abgewiesen. Gescannte Werte können nur einem Partner zugewiesen werden, wenn Symbologie und Nutzlast zum Kandidaten passen. |
| app/src/main/java/at/trakuna/app/CarrierCodeMatcher.kt | GLS-TrackID-Kandidaten für isolierte lineare Codes erfordern acht Zeichen mit Buchstaben und Ziffern. Code 39 wird nie automatisch einem anderen Carrier zugeordnet; nicht unterstützte Symbologien erzeugen keine Carrierkandidaten. |
| app/src/test/java/at/trakuna/app/CarrierCodeMatcherTest.kt | Regressionen für GLS gemischte 8-Zeichen-Kandidaten sowie Ablehnung rein numerischer/rein alphabetischer 8-Zeichen-Codes. |
| app/src/test/java/at/trakuna/app/CarrierAssignmentRulesTest.kt | Tests für Code93/Codabar/ITF-Abweisung, GLS Primary1D manuelle Bestätigung, unpassende manuelle Providerwahl und Code39-Referenzen. |
| docs/TRAKUNA-CARRIER-BARCODE-SPECS-v1.0.4.md | Allgemeines Regelwerk um strikte Scanner-Whitelist, Kandidatenvalidierung und GLS-Regelwerksverweis ergänzt. |
| README.md | Scanner-Whitelist, neue GLS-Kandidatendarstellung und Testbuild v9 dokumentiert. |
| app/build.gradle.kts / .github/workflows/trakuna-2.0.yml | Testbuild auf versionCode 9; CI prüft Paketlabel-Whitelist und weist FORMAT_ALL_FORMATS zurück. |

## GLS-Zuordnung

- Die offizielle Primary2D-Struktur bleibt der zuverlässigste automatische GLS-Nachweis.
- 11-/12-stellige numerische Primary1D-Codes bleiben mehrdeutig; GLS wird sichtbar als möglicher Partner angeboten und muss bestätigt werden.
- Achtstellige lineare GLS-Kandidaten müssen Buchstaben und Ziffern enthalten und manuell bestätigt werden, solange Primary2D-Kontext fehlt.
- Ein zufälliger Code aus einer nicht unterstützten Symbologie kann nicht mehr durch bloße Auswahl eines Paketpartners gespeichert werden.

## Prüfstatus

- Änderungen und Regressionstests committed.
- CI muss den aktuellen v9-Head noch erfolgreich durchlaufen.
- Echte GLS-Etiketten am Android-Gerät weiterhin nicht praktisch abgenommen.
- main unverändert; PR #36 bleibt Draft.
